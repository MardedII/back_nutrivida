package cl.nutrivida;

import static cl.nutrivida.comun.Reglas.*;

import cl.nutrivida.comun.Cuentas;
import cl.nutrivida.comun.Cuentas.*;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class Autenticacion {
  public record Login(String correo, String clave) {}

  public record Sesion(String token, Usuario usuario, String sid, long expiresIn) {}

  private final Cuentas cuentas;
  private final JdbcTemplate db;
  private final JwtEncoder encoder;
  private final SecureRandom random = new SecureRandom();
  private final boolean segura;
  private final long segundos;

  public Autenticacion(
      Cuentas cuentas,
      JdbcTemplate db,
      SecretKeySpec llave,
      @Value("${nutri.segura}") boolean segura,
      @Value("${nutri.segundos}") long segundos) {
    this.cuentas = cuentas;
    this.db = db;
    this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(llave));
    this.segura = segura;
    this.segundos = segundos;
    if (segundos < 1 || segundos > 3600)
      throw new IllegalArgumentException("JWT_SECONDS debe estar entre 1 y 3600");
  }

  private String huella(String valor) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private void cookie(HttpServletResponse res, String sid, String valor) {
    var c =
        ResponseCookie.from("nv_" + sid, valor)
            .httpOnly(true)
            .secure(segura)
            .path("/api/auth")
            .sameSite("Strict")
            .maxAge(valor.isEmpty() ? 0 : 28800)
            .build();
    res.addHeader(HttpHeaders.SET_COOKIE, c.toString());
  }

  private ResponseStatusException vencida() {
    return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión expirada o revocada");
  }

  private String leer(HttpServletRequest req, String sid) {
    return Arrays.stream(Optional.ofNullable(req.getCookies()).orElse(new Cookie[0]))
        .filter(c -> c.getName().equals("nv_" + sid))
        .map(Cookie::getValue)
        .findFirst()
        .orElseThrow(this::vencida);
  }

  private Sesion emitir(Usuario u, String sid, HttpServletResponse res, boolean nueva) {
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    if (nueva)
      db.update(
          "INSERT INTO sesiones(sid,usuario_id,huella,vence) VALUES(?,?,?,DATE_ADD(NOW(),INTERVAL 8"
              + " HOUR))",
          sid,
          u.id(),
          huella(refresh));
    else db.update("UPDATE sesiones SET huella=? WHERE sid=?", huella(refresh), sid);
    var ahora = Instant.now();
    var claims =
        JwtClaimsSet.builder()
            .issuer("nutrivida")
            .audience(List.of("nutrivida-api"))
            .subject(Long.toString(u.id()))
            .issuedAt(ahora)
            .expiresAt(ahora.plusSeconds(segundos))
            .id(UUID.randomUUID().toString())
            .claim("rol", u.rol())
            .claim("sid", sid);
    if (u.perfilId() != null) claims.claim("perfilId", u.perfilId());
    String token =
        encoder
            .encode(
                JwtEncoderParameters.from(
                    JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
            .getTokenValue();
    cookie(res, sid, refresh);
    return new Sesion(token, u, sid, segundos);
  }

  @PostMapping("/registro")
  @ResponseStatus(HttpStatus.CREATED)
  @SecurityRequirements
  @Operation(summary = "Registro público de pacientes. El rol se fija en el servidor")
  public Usuario registro(@RequestBody Datos d) {
    return cuentas.guardar(null, d, "paciente", true);
  }

  @PostMapping(value = "/login", consumes = "application/json")
  @Transactional
  @SecurityRequirements
  @Operation(summary = "Ingresar con correo y clave. Devuelve JWT y cookie de renovación")
  public Sesion login(@RequestBody Login d, HttpServletResponse res) {
    db.update("DELETE FROM sesiones WHERE vence<=NOW()");
    return emitir(
        cuentas.autenticar(d.correo(), d.clave()), UUID.randomUUID().toString(), res, true);
  }

  @PostMapping("/refresh")
  @Transactional
  @SecurityRequirements
  @Operation(summary = "Rotar la cookie HttpOnly y renovar el JWT con el sid recibido al ingresar")
  public Sesion renovar(
      @RequestHeader("X-Session") UUID id, HttpServletRequest req, HttpServletResponse res) {
    String sid = id.toString();
    var ids =
        db.queryForList(
            """
            SELECT s.usuario_id FROM sesiones s JOIN usuarios u ON u.id=s.usuario_id
            WHERE s.sid=? AND s.huella=? AND s.vence>NOW() AND u.activo FOR UPDATE
            """,
            Long.class,
            sid,
            huella(leer(req, sid)));
    if (ids.isEmpty()) throw vencida();
    return emitir(cuentas.buscar(ids.get(0)), sid, res, false);
  }

  @PostMapping("/logout")
  @Transactional
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @SecurityRequirements
  @Operation(summary = "Cerrar la sesión y revocar los tokens de esta pestaña")
  public void salir(
      @RequestHeader("X-Session") UUID id, HttpServletRequest req, HttpServletResponse res) {
    String sid = id.toString();
    db.update("DELETE FROM sesiones WHERE sid=? AND huella=?", sid, huella(leer(req, sid)));
    cookie(res, sid, "");
  }

  @GetMapping("/me")
  @Operation(summary = "Consultar la identidad validada por el servidor")
  public Usuario me() {
    return cuentas.buscar(actor());
  }
}

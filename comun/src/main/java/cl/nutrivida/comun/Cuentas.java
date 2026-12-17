package cl.nutrivida.comun;

import static cl.nutrivida.comun.Reglas.*;

import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class Cuentas {
  public record Datos(
      String nombre,
      String rut,
      String correo,
      String telefono,
      String rol,
      String clave,
      String confirmarClave,
      Boolean activo,
      LocalDate fechaNac,
      String genero,
      String especialidad,
      String imagen,
      Boolean aceptoTerminos) {}

  public record Usuario(
      long id,
      String nombre,
      String rut,
      String correo,
      String telefono,
      String rol,
      boolean activo,
      Long perfilId,
      LocalDate fechaNac,
      String genero,
      String especialidad,
      String imagen,
      LocalDateTime fechaCreacion,
      LocalDateTime fechaActualizacion) {}

  private static final String SELECT =
      """
      SELECT u.id,u.nombre,u.rut,u.correo,u.telefono,u.rol,u.activo,
        COALESCE(p.id,n.id) perfil_id,p.fecha_nac,p.genero,n.especialidad,n.imagen,
        u.fecha_creacion,u.fecha_actualizacion
      FROM usuarios u LEFT JOIN pacientes p ON u.id=p.usuario_id AND u.rol='paciente'
      LEFT JOIN nutricionistas n ON u.id=n.usuario_id AND u.rol='nutricionista'
      """;
  private final JdbcTemplate db;
  private final RowMapper<Usuario> mapper = new DataClassRowMapper<>(Usuario.class);
  private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(11);
  private final String falso = bcrypt.encode(UUID.randomUUID().toString());

  public Cuentas(JdbcTemplate db) {
    this.db = db;
  }

  public Usuario buscar(long id) {
    return db.queryForObject(SELECT + " WHERE u.id=?", mapper, id);
  }

  public List<Usuario> listar(String rol) {
    if (rol == null) return db.query(SELECT + " ORDER BY u.id", mapper);
    return db.query(SELECT + " WHERE u.rol=? ORDER BY u.id", mapper, rol);
  }

  public List<Usuario> asignados(long profesional) {
    return db.query(
        SELECT
            + """
            WHERE u.rol='paciente' AND EXISTS (SELECT 1 FROM citas c WHERE c.paciente_id=u.id
            AND c.nutricionista_id=? AND c.estado IN ('Confirmada','Completada')) ORDER BY u.nombre
            """,
        mapper,
        profesional);
  }

  public Usuario autenticar(String correo, String clave) {
    record Credencial(long id, String hash) {}
    var encontrados =
        db.query(
            "SELECT id,clave_hash FROM usuarios WHERE correo=? AND activo FOR UPDATE",
            (rs, i) -> new Credencial(rs.getLong(1), rs.getString(2)),
            limpiar(correo).toLowerCase(Locale.ROOT));
    var cred = encontrados.isEmpty() ? new Credencial(0, falso) : encontrados.get(0);
    if (clave == null
        || clave.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
        || !bcrypt.matches(clave, cred.hash())
        || cred.id() == 0)
      throw new ResponseStatusException(
          HttpStatus.UNAUTHORIZED, "Credenciales inválidas o cuenta inactiva");
    return buscar(cred.id());
  }

  private static String limpiar(String valor) {
    return valor == null ? "" : valor.trim();
  }

  public static boolean rutValido(String rut) {
    if (!rut.matches("[1-9][0-9]{6,7}[0-9K]")) return false;
    int suma = 0, m = 2;
    for (int i = rut.length() - 2; i >= 0; i--) {
      suma += (rut.charAt(i) - '0') * m;
      m = m == 7 ? 2 : m + 1;
    }
    return rut.charAt(rut.length() - 1) == "0K987654321".charAt(suma % 11);
  }

  @Transactional
  public Usuario guardar(Long id, Datos d, String rolFijo, boolean registro) {
    String rol = rolFijo == null ? limpiar(d.rol()).toLowerCase(Locale.ROOT) : rolFijo;
    String nombre = limpiar(d.nombre()), correo = limpiar(d.correo()).toLowerCase(Locale.ROOT);
    String rut = limpiar(d.rut()).replaceAll("[.\\s-]", "").toUpperCase(Locale.ROOT);
    String tel = limpiar(d.telefono()).replaceAll("[+()\\s-]", "").replaceFirst("^56", "");
    boolean activo = registro || !Boolean.FALSE.equals(d.activo());
    validar(Set.of("paciente", "admin", "nutricionista").contains(rol), "Rol inválido");
    validar(nombre.length() >= 3 && nombre.length() <= 150, "Revisa el nombre");
    validar(rutValido(rut), "RUT inválido");
    validar(
        correo.length() <= 254 && correo.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"),
        "Correo inválido");
    validar(tel.matches("9\\d{8}"), "Revisa el celular chileno");
    if (registro) validar(Boolean.TRUE.equals(d.aceptoTerminos()), "Debes aceptar los términos");
    if ("paciente".equals(rol)) {
      validar(
          d.fechaNac() != null && !d.fechaNac().isAfter(LocalDate.now(CHILE).minusYears(14)),
          "Edad mínima de 14 años");
      validar(
          Set.of("Femenino", "Masculino", "Otro").contains(limpiar(d.genero())), "Género inválido");
    }
    if ("nutricionista".equals(rol)) {
      validar(
          !limpiar(d.especialidad()).isEmpty() && d.especialidad().length() <= 150,
          "Revisa la especialidad");
      validar(
          limpiar(d.imagen()).isEmpty()
              || (d.imagen().length() <= 255 && d.imagen().matches("/img/[\\w.-]+")),
          "Imagen local inválida");
    }
    String hash = null;
    if (id == null || !limpiar(d.clave()).isEmpty()) {
      validar(
          limpiar(d.clave()).length() >= 8
              && d.clave().getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72,
          "Contraseña de al menos 8 caracteres y máximo 72 bytes");
      validar(d.clave().equals(d.confirmarClave()), "Las contraseñas no coinciden");
      hash = bcrypt.encode(d.clave());
    }
    if (id == null) {
      db.update(
          "INSERT INTO usuarios(nombre,rut,correo,telefono,rol,activo,clave_hash)"
              + " VALUES(?,?,?,?,?,?,?)",
          nombre,
          rut,
          correo,
          "+56 " + tel,
          rol,
          activo,
          hash);
      id = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    } else {
      db.queryForObject("SELECT id FROM usuarios WHERE id=? FOR UPDATE", Long.class, id);
      Usuario antes = buscar(id);
      if (rolFijo != null) permitir(rolFijo.equals(antes.rol()));
      if (d.activo() == null) activo = antes.activo();
      boolean cambio = !antes.rol().equals(rol);
      validar(id != actor() || (activo && !cambio), "No puedes desactivar o cambiar tu propio rol");
      if (cambio || !activo)
        disponible(
            db.queryForObject(
                    """
                    SELECT COUNT(*) FROM citas WHERE (paciente_id=? OR nutricionista_id=?)
                    AND estado IN ('Confirmada','Pendiente','Reprogramación solicitada')
                    """,
                    Integer.class,
                    id,
                    id)
                == 0,
            "Resuelve primero las citas abiertas de esta cuenta");
      db.update(
          """
          UPDATE usuarios SET nombre=?,rut=?,correo=?,telefono=?,rol=?,activo=?,
          clave_hash=COALESCE(?,clave_hash),fecha_actualizacion=NOW(3) WHERE id=?
          """,
          nombre,
          rut,
          correo,
          "+56 " + tel,
          rol,
          activo,
          hash,
          id);
      if (cambio || !activo || hash != null)
        db.update("DELETE FROM sesiones WHERE usuario_id=?", id);
    }
    if ("paciente".equals(rol))
      db.update(
          """
          INSERT INTO pacientes(id,usuario_id,fecha_nac,genero) VALUES(?,?,?,?)
          ON DUPLICATE KEY UPDATE fecha_nac=VALUES(fecha_nac),genero=VALUES(genero)
          """,
          id,
          id,
          d.fechaNac(),
          d.genero().trim());
    if ("nutricionista".equals(rol))
      db.update(
          """
          INSERT INTO nutricionistas(id,usuario_id,especialidad,imagen) VALUES(?,?,?,?)
          ON DUPLICATE KEY UPDATE especialidad=VALUES(especialidad),imagen=VALUES(imagen)
          """,
          id,
          id,
          d.especialidad().trim(),
          limpiar(d.imagen()));
    return buscar(id);
  }

  @Transactional
  public void eliminarDefinitivo(long id, String rolEsperado) {
    permitir(admin());
    long solicitante = actor();
    validar(id != solicitante, "No puedes eliminar tu propia cuenta");

    // Bloquear en orden y volver a verificar al administrador evita bajas recíprocas.
    var roles = new HashMap<Long, String>();
    db.query(
        "SELECT id,rol,activo FROM usuarios WHERE id IN (?,?) ORDER BY id FOR UPDATE",
        rs -> {
          long usuario = rs.getLong("id");
          if (usuario != solicitante || rs.getBoolean("activo"))
            roles.put(usuario, rs.getString("rol"));
        },
        solicitante,
        id);
    permitir("admin".equals(roles.get(solicitante)));
    if (!roles.containsKey(id))
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La cuenta ya no existe");
    disponible(roles.get(id).equals(rolEsperado), "El rol cambió. Vuelve a revisar la cuenta");
    disponible(
        db.queryForObject(
            """
            SELECT COUNT(*) FROM citas WHERE (paciente_id=? OR nutricionista_id=?)
            AND estado IN ('Confirmada','Pendiente','Reprogramación solicitada')
            """,
            Integer.class,
            id,
            id) == 0,
        "Primero cancela o finaliza las citas abiertas de esta cuenta en Gestión de Solicitudes y Citas.");

    db.update("DELETE FROM sesiones WHERE usuario_id=?", id);
    // Una cuenta puede haber tenido ambos roles. Solo se mantiene la referencia
    // de un perfil si existen registros que dependen de ella.
    db.update(
        """
        DELETE FROM pacientes WHERE usuario_id=?
        AND NOT EXISTS (SELECT 1 FROM citas WHERE paciente_id=pacientes.id)
        AND NOT EXISTS (SELECT 1 FROM fichas WHERE paciente_id=pacientes.id)
        """, id);
    db.update(
        """
        DELETE FROM nutricionistas WHERE usuario_id=?
        AND NOT EXISTS (SELECT 1 FROM citas WHERE nutricionista_id=nutricionistas.id)
        AND NOT EXISTS (SELECT 1 FROM fichas WHERE nutricionista_id=nutricionistas.id)
        AND NOT EXISTS (SELECT 1 FROM permisos WHERE nutricionista_id=nutricionistas.id)
        AND NOT EXISTS (SELECT 1 FROM faltas WHERE nutricionista_id=nutricionistas.id)
        """, id);
    db.update("UPDATE pacientes SET fecha_nac=NULL,genero=NULL WHERE usuario_id=?", id);
    db.update("UPDATE nutricionistas SET especialidad=NULL,imagen=NULL WHERE usuario_id=?", id);
    db.update("DELETE FROM usuarios WHERE id=?", id);
  }

  @Transactional
  public void desactivar(long id, String rol) {
    var u = buscar(id);
    guardar(
        id,
        new Datos(
            u.nombre(),
            u.rut(),
            u.correo(),
            u.telefono(),
            u.rol(),
            null,
            null,
            false,
            u.fechaNac(),
            u.genero(),
            u.especialidad(),
            u.imagen(),
            null),
        rol,
        false);
  }
}

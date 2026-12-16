package cl.nutrivida.comun;

import static org.springframework.http.HttpStatus.*;

import java.time.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

public final class Reglas {
  private Reglas() {}

  public static final ZoneId CHILE = ZoneId.of("America/Santiago");

  public static Jwt token() {
    return (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
  }

  public static long actor() {
    return Long.parseLong(token().getSubject());
  }

  public static boolean es(String rol) {
    return rol.equals(token().getClaimAsString("rol"));
  }

  public static boolean admin() {
    return es("admin");
  }

  public static void permitir(boolean valido) {
    if (!valido) throw new ResponseStatusException(FORBIDDEN, "Operación no autorizada");
  }

  public static void validar(boolean valido, String detalle) {
    if (!valido) throw new ResponseStatusException(BAD_REQUEST, detalle);
  }

  public static void disponible(boolean valido, String detalle) {
    if (!valido) throw new ResponseStatusException(CONFLICT, detalle);
  }
}

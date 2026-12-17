package cl.nutrivida;

import cl.nutrivida.comun.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/nutricionistas")
public class Nutricionistas extends Directorio {
  private final JdbcTemplate db;

  public Nutricionistas(Cuentas cuentas, JdbcTemplate db) {
    super(cuentas, "nutricionista");
    this.db = db;
  }

  public record Profesional(long id, String nombre, String especialidad, String imagen) {}

  @GetMapping("/catalogo")
  @io.swagger.v3.oas.annotations.Operation(
      summary = "Profesionales activos para agendar, sin datos privados")
  public java.util.List<Profesional> catalogo() {
    return db.query(
        """
SELECT u.id,u.nombre,n.especialidad,n.imagen FROM usuarios u JOIN nutricionistas n ON n.usuario_id=u.id
WHERE u.activo AND u.rol='nutricionista' ORDER BY u.id
""",
        (r, i) -> new Profesional(r.getLong(1), r.getString(2), r.getString(3), r.getString(4)));
  }
}

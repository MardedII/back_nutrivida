package cl.nutrivida;

import static cl.nutrivida.comun.Reglas.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/nutricionistas")
public class Asistencia {
  public record Solicitud(
      @NotNull LocalDate fechaInicio,
      @NotNull LocalDate fechaFin,
      @NotBlank @Size(max = 2000) String justificativo) {}

  public record Resolucion(@NotBlank String estado) {}

  public record Registro(
      @Positive long nutricionistaId,
      @NotNull LocalDate fecha,
      @NotBlank String tipo,
      @NotBlank @Size(max = 2000) String motivo) {}

  public record Permiso(
      long id,
      long nutricionistaId,
      String nombre,
      String correo,
      LocalDate fechaInicio,
      LocalDate fechaFin,
      String justificativo,
      String estado,
      LocalDateTime fechaSolicitud,
      LocalDateTime fechaResolucion) {}

  public record Falta(
      long id,
      long nutricionistaId,
      String nombre,
      String correo,
      LocalDate fecha,
      String tipo,
      String motivo,
      LocalDateTime fechaRegistro) {}

  private static final String HISTORIAL =
      """
      SELECT a.*,COALESCE(u.nombre,CONCAT('Exprofesional #',a.nutricionista_id)) nombre,
        COALESCE(u.correo,'') correo FROM %s a LEFT JOIN usuarios u ON u.id=a.nutricionista_id
      """;
  private static final String PERMISOS = HISTORIAL.formatted("permisos");
  private static final String FALTAS = HISTORIAL.formatted("faltas");
  private final JdbcTemplate db;

  public Asistencia(JdbcTemplate db) {
    this.db = db;
  }

  private <T> List<T> listar(String sql, Class<T> tipo) {
    var mapa = new DataClassRowMapper<>(tipo);
    if (admin()) return db.query(sql + " ORDER BY a.id DESC", mapa);
    permitir(es("nutricionista"));
    return db.query(sql + " WHERE a.nutricionista_id=? ORDER BY a.id DESC", mapa, actor());
  }

  private void bloquear(long id) {
    db.queryForObject(
        "SELECT id FROM usuarios WHERE id=? AND rol='nutricionista' AND activo FOR UPDATE",
        Long.class,
        id);
  }

  @GetMapping("/permisos")
  public List<Permiso> permisos() {
    return listar(PERMISOS, Permiso.class);
  }

  @GetMapping("/faltas")
  public List<Falta> faltas() {
    return listar(FALTAS, Falta.class);
  }

  @PostMapping("/permisos")
  @Transactional
  @ResponseStatus(HttpStatus.CREATED)
  public Permiso solicitar(@Valid @RequestBody Solicitud s) {
    permitir(es("nutricionista"));
    validar(!s.fechaFin().isBefore(s.fechaInicio()), "Intervalo inválido");
    bloquear(actor());
    disponible(
        db.queryForObject(
                """
                SELECT COUNT(*) FROM permisos WHERE nutricionista_id=? AND estado<>'Rechazado'
                AND fecha_inicio<=? AND fecha_fin>=?
                """,
                Integer.class,
                actor(),
                s.fechaFin(),
                s.fechaInicio())
            == 0,
        "Ya existe una solicitud para esas fechas");
    db.update(
        "INSERT INTO permisos(nutricionista_id,fecha_inicio,fecha_fin,justificativo)"
            + " VALUES(?,?,?,?)",
        actor(),
        s.fechaInicio(),
        s.fechaFin(),
        s.justificativo().trim());
    return permisos().get(0);
  }

  @PutMapping("/permisos/{id}")
  @Transactional
  public Permiso resolver(@PathVariable long id, @Valid @RequestBody Resolucion s) {
    permitir(admin());
    validar(Set.of("Aprobado", "Rechazado").contains(s.estado()), "Resolución inválida");
    var p =
        db.queryForObject(
            PERMISOS + " WHERE a.id=? FOR UPDATE", new DataClassRowMapper<>(Permiso.class), id);
    disponible("Pendiente".equals(p.estado()), "Solicitud ya resuelta");
    if ("Aprobado".equals(s.estado())) {
      bloquear(p.nutricionistaId());
      disponible(
          db.queryForObject(
                  """
SELECT COUNT(*) FROM citas WHERE nutricionista_id=? AND DATE(inicio) BETWEEN ? AND ?
AND estado IN ('Pendiente','Confirmada','Reprogramación solicitada')
""",
                  Integer.class,
                  p.nutricionistaId(),
                  p.fechaInicio(),
                  p.fechaFin())
              == 0,
          "Reprograma o cancela primero las citas abiertas");
      disponible(
          db.queryForObject(
                  "SELECT COUNT(*) FROM faltas WHERE nutricionista_id=? AND fecha BETWEEN ? AND ?",
                  Integer.class,
                  p.nutricionistaId(),
                  p.fechaInicio(),
                  p.fechaFin())
              == 0,
          "Existe una falta para ese período");
    }
    db.update("UPDATE permisos SET estado=?,fecha_resolucion=NOW() WHERE id=?", s.estado(), id);
    return db.queryForObject(
        PERMISOS + " WHERE a.id=?", new DataClassRowMapper<>(Permiso.class), id);
  }

  @PostMapping("/faltas")
  @Transactional
  @ResponseStatus(HttpStatus.CREATED)
  public Falta registrar(@Valid @RequestBody Registro r) {
    permitir(admin());
    validar(Set.of("Justificada", "Injustificada").contains(r.tipo()), "Tipo de falta inválido");
    bloquear(r.nutricionistaId());
    disponible(
        db.queryForObject(
                """
SELECT COUNT(*) FROM permisos WHERE nutricionista_id=? AND estado='Aprobado' AND ? BETWEEN fecha_inicio AND fecha_fin
""",
                Integer.class,
                r.nutricionistaId(),
                r.fecha())
            == 0,
        "Tiene permiso aprobado");
    db.update(
        "INSERT INTO faltas(nutricionista_id,fecha,tipo,motivo) VALUES(?,?,?,?)",
        r.nutricionistaId(),
        r.fecha(),
        r.tipo(),
        r.motivo().trim());
    return db.queryForObject(
        FALTAS + " WHERE a.id=LAST_INSERT_ID()", new DataClassRowMapper<>(Falta.class));
  }

  @DeleteMapping("/faltas/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void eliminar(@PathVariable long id) {
    permitir(admin());
    if (db.update("DELETE FROM faltas WHERE id=?", id) == 0)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Falta no encontrada");
  }
}

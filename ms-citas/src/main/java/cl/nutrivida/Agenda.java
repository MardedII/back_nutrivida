package cl.nutrivida;

import static cl.nutrivida.comun.Reglas.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/citas")
public class Agenda {
  public record Solicitud(
      @Positive long nutricionistaId,
      @NotNull LocalDateTime inicio,
      @NotBlank @Size(max = 500) String motivo) {}

  public record Accion(
      @NotBlank
          @Schema(
              allowableValues = {
                "cancelar",
                "confirmar",
                "asistencia",
                "reprogramar",
                "aprobarReprogramacion",
                "completar",
                "inasistencia"
              })
          String accion,
      LocalDateTime inicio) {}

  public record Propuesta(LocalDate fecha, LocalTime hora) {}

  public record Cita(
      long id,
      long pacienteId,
      long nutricionistaId,
      String paciente,
      String correoPaciente,
      String nutricionista,
      LocalDateTime inicio,
      LocalDateTime fin,
      String motivo,
      String estado,
      boolean asistenciaConfirmada,
      LocalDateTime fechaSolicitud,
      Propuesta propuestaReprogramacion) {}

  private static final String SELECT =
      """
      SELECT c.*,COALESCE(p.nombre,CONCAT('Paciente eliminado #',c.paciente_id)) paciente,
        COALESCE(p.correo,'') correo_paciente,
        COALESCE(n.nombre,CONCAT('Exprofesional #',c.nutricionista_id)) nutricionista
      FROM citas c LEFT JOIN usuarios p ON c.paciente_id=p.id
      LEFT JOIN usuarios n ON c.nutricionista_id=n.id
      """;
  private static final RowMapper<Cita> mapper =
      (r, i) -> {
        var p = r.getObject("propuesta", LocalDateTime.class);
        var inicio = r.getObject("inicio", LocalDateTime.class);
        return new Cita(
            r.getLong("id"),
            r.getLong("paciente_id"),
            r.getLong("nutricionista_id"),
            r.getString("paciente"),
            r.getString("correo_paciente"),
            r.getString("nutricionista"),
            inicio,
            inicio.plusMinutes(45),
            r.getString("motivo"),
            r.getString("estado"),
            r.getBoolean("asistencia_confirmada"),
            r.getObject("fecha_solicitud", LocalDateTime.class),
            p == null ? null : new Propuesta(p.toLocalDate(), p.toLocalTime()));
      };
  private final JdbcTemplate db;

  public Agenda(JdbcTemplate db) {
    this.db = db;
  }

  @GetMapping
  @Operation(summary = "Agenda del usuario autenticado o de toda la clínica para administración")
  public List<Cita> listar() {
    if (admin()) return db.query(SELECT + " ORDER BY c.inicio DESC", mapper);
    return es("paciente") ? paciente(actor()) : profesional(actor());
  }

  @GetMapping("/paciente/{id}")
  public List<Cita> paciente(@PathVariable long id) {
    permitir(admin() || (es("paciente") && id == actor()));
    return db.query(SELECT + " WHERE c.paciente_id=? ORDER BY c.inicio DESC", mapper, id);
  }

  @GetMapping("/nutricionista/{id}")
  public List<Cita> profesional(@PathVariable long id) {
    permitir(admin() || (es("nutricionista") && id == actor()));
    return db.query(SELECT + " WHERE c.nutricionista_id=? ORDER BY c.inicio", mapper, id);
  }

  @GetMapping("/{id}")
  public Cita buscar(@PathVariable long id) {
    var c = db.queryForObject(SELECT + " WHERE c.id=?", mapper, id);
    permitir(
        admin()
            || (es("paciente") && c.pacienteId() == actor())
            || (es("nutricionista") && c.nutricionistaId() == actor()));
    return c;
  }

  private boolean ausente(long nutri, LocalDate fecha) {
    return db.queryForObject(
        """
        SELECT EXISTS(SELECT 1 FROM permisos WHERE nutricionista_id=? AND estado='Aprobado'
            AND ? BETWEEN fecha_inicio AND fecha_fin)
        """,
        Boolean.class,
        nutri,
        fecha);
  }

  @GetMapping("/ocupados")
  @Operation(summary = "Horas ocupadas del paciente o profesional, sin identidades")
  public List<String> ocupados(@RequestParam long nutricionistaId, @RequestParam LocalDate fecha) {
    permitir(es("paciente"));
    if (ausente(nutricionistaId, fecha))
      return List.of(
          "09:00", "10:00", "11:00", "12:00", "13:00", "14:00", "15:00", "16:00", "17:00");
    return db.queryForList(
        """
        SELECT DISTINCT TIME_FORMAT(turno,'%H:%i') hora FROM citas WHERE
        (nutricionista_id=? OR paciente_id=?) AND turno>=? AND turno<? ORDER BY hora
        """,
        String.class, nutricionistaId, actor(), fecha, fecha.plusDays(1));
  }

  public static void validarHorario(LocalDateTime inicio, LocalDateTime ahora) {
    validar(inicio != null && inicio.isAfter(ahora), "La cita debe ser futura");
    validar(
        inicio.getDayOfWeek().getValue() <= 5
            && inicio.getHour() >= 9
            && inicio.getHour() <= 17
            && inicio.getMinute() == 0
            && inicio.getSecond() == 0
            && inicio.getNano() == 0,
        "Elige una hora completa de lunes a viernes, de 09:00 a 17:00 (Chile)");
  }

  private void verificar(long paciente, long nutri, LocalDateTime inicio, long actual) {
    validarHorario(inicio, LocalDateTime.now(CHILE));
    var activos =
        db.queryForList(
            """
SELECT id FROM usuarios WHERE activo AND ((id=? AND rol='nutricionista') OR (id=? AND rol='paciente'))
ORDER BY id FOR UPDATE
""",
            Long.class,
            nutri,
            paciente);
    validar(activos.size() == 2, "El paciente y el profesional deben estar activos");
    disponible(!ausente(nutri, inicio.toLocalDate()), "El profesional tiene permiso ese día");
    disponible(
        db.queryForObject(
                """
SELECT COUNT(*) FROM citas WHERE (paciente_id=? OR nutricionista_id=?) AND turno=? AND id<>?
""",
                Integer.class,
                paciente,
                nutri,
                inicio,
                actual)
            == 0,
        "Horario ocupado para el paciente o profesional");
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Transactional
  @Operation(summary = "Solicitar un turno de 45 minutos como paciente")
  public Cita crear(@Valid @RequestBody Solicitud s) {
    permitir(es("paciente"));
    verificar(actor(), s.nutricionistaId(), s.inicio(), 0);
    db.update(
        "INSERT INTO citas(paciente_id,nutricionista_id,inicio,motivo) VALUES(?,?,?,?)",
        actor(),
        s.nutricionistaId(),
        s.inicio(),
        s.motivo().trim());
    return buscar(db.queryForObject("SELECT LAST_INSERT_ID()", Long.class));
  }

  @PutMapping("/{id}")
  @Transactional
  @Operation(summary = "Modificar la solicitud pendiente del paciente")
  public Cita editar(@PathVariable long id, @Valid @RequestBody Solicitud s) {
    permitir(es("paciente"));
    var c = bloquear(id);
    validar(c.estado().equals("Pendiente"), "Solo se puede editar una cita pendiente");
    verificar(c.pacienteId(), s.nutricionistaId(), s.inicio(), id);
    db.update(
        "UPDATE citas SET nutricionista_id=?,inicio=?,motivo=? WHERE id=?",
        s.nutricionistaId(),
        s.inicio(),
        s.motivo().trim(),
        id);
    return buscar(id);
  }

  private Cita bloquear(long id) {
    db.queryForObject("SELECT id FROM citas WHERE id=? FOR UPDATE", Long.class, id);
    return buscar(id);
  }

  @DeleteMapping("/{id}")
  @Transactional
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Cancelar sin borrar el historial y liberar el turno")
  public void eliminar(@PathVariable long id) {
    accion(id, new Accion("cancelar", null));
  }

  @PatchMapping("/{id}/accion")
  @Transactional
  @Operation(summary = "Cambiar estado según rol. Para reprogramar se requiere inicio")
  public Cita accion(@PathVariable long id, @Valid @RequestBody Accion a) {
    var c = bloquear(id);
    var inicio = c.inicio();
    var estado = c.estado();
    LocalDateTime propuesta = null;
    boolean futura = inicio.isAfter(LocalDateTime.now(CHILE));
    boolean asistencia = false;
    switch (a.accion()) {
      case "cancelar" -> {
        permitir(admin() || es("paciente"));
        validar(
            Set.of("Pendiente", "Confirmada", "Reprogramación solicitada").contains(estado),
            "Cita finalizada");
        estado = "Cancelada";
      }
      case "confirmar" -> {
        permitir(admin() || es("nutricionista"));
        validar(estado.equals("Pendiente"), "Se requiere una cita pendiente");
        verificar(c.pacienteId(), c.nutricionistaId(), inicio, id);
        estado = "Confirmada";
      }
      case "asistencia" -> {
        permitir(es("paciente"));
        validar(estado.equals("Confirmada") && futura, "Se requiere una cita confirmada futura");
        asistencia = true;
      }
      case "reprogramar" -> {
        permitir(es("paciente"));
        validar(
            futura
                && Set.of("Pendiente", "Confirmada").contains(estado)
                && !inicio.equals(a.inicio()),
            "Selecciona un horario distinto para una cita futura");
        propuesta = a.inicio();
        verificar(c.pacienteId(), c.nutricionistaId(), propuesta, id);
        estado = "Reprogramación solicitada";
      }
      case "aprobarReprogramacion" -> {
        permitir(admin());
        var p = c.propuestaReprogramacion();
        validar(p != null, "No hay reprogramación pendiente");
        inicio = LocalDateTime.of(p.fecha(), p.hora());
        verificar(c.pacienteId(), c.nutricionistaId(), inicio, id);
        estado = "Confirmada";
      }
      case "completar", "inasistencia" -> {
        permitir(admin() || es("nutricionista"));
        validar(!futura && estado.equals("Confirmada"), "Espera a que comience la cita confirmada");
        estado = a.accion().equals("completar") ? "Completada" : "Inasistencia";
        asistencia = c.asistenciaConfirmada();
      }
      default -> validar(false, "Acción desconocida");
    }
    db.update(
        "UPDATE citas SET estado=?,inicio=?,propuesta=?,asistencia_confirmada=? WHERE id=?",
        estado,
        inicio,
        propuesta,
        asistencia,
        id);
    return buscar(id);
  }
}

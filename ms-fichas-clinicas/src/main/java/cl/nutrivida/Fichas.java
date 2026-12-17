package cl.nutrivida;

import static cl.nutrivida.comun.Reglas.*;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/fichas-clinicas")
public class Fichas {
  public record Medicion(
      @Positive long pacienteId,
      Long nutricionistaId,
      LocalDate fecha,
      @NotNull @DecimalMin("0.1") @Max(700) BigDecimal pesoKg,
      @NotNull @Min(20) @Max(280) BigDecimal tallaCm,
      @Min(1) @Max(350) BigDecimal cinturaCm,
      @NotBlank @Size(max = 4000) String planAlimenticio,
      @Size(max = 2000) String observaciones) {}

  public record Ficha(
      long id,
      long pacienteId,
      long nutricionistaId,
      LocalDate fecha,
      BigDecimal pesoKg,
      BigDecimal tallaCm,
      BigDecimal cinturaCm,
      BigDecimal imc,
      String planAlimenticio,
      String observaciones,
      String paciente,
      String nutricionista) {}

  private static final String SELECT =
      """
      SELECT f.*,ROUND(f.peso_kg*10000/(f.talla_cm*f.talla_cm),1) imc,
        COALESCE(p.nombre,CONCAT('Paciente eliminado #',f.paciente_id)) paciente,
        COALESCE(n.nombre,CONCAT('Exprofesional #',f.nutricionista_id)) nutricionista
      FROM fichas f LEFT JOIN usuarios p ON f.paciente_id=p.id
      LEFT JOIN usuarios n ON f.nutricionista_id=n.id
      """;
  private static final String ASIGNADO =
      """
      EXISTS(SELECT 1 FROM citas c WHERE c.paciente_id=f.paciente_id AND
        c.nutricionista_id=f.nutricionista_id AND c.estado IN ('Confirmada','Completada'))
      """;
  private final JdbcTemplate db;
  private final RowMapper<Ficha> mapper = new DataClassRowMapper<>(Ficha.class);

  public Fichas(JdbcTemplate db) {
    this.db = db;
  }

  private List<Ficha> consultar(String filtro, Object... args) {
    var parametros = new ArrayList<Object>(Arrays.asList(args));
    if (!admin()) {
      filtro +=
          es("paciente") ? " AND f.paciente_id=?" : " AND f.nutricionista_id=? AND " + ASIGNADO;
      parametros.add(actor());
    }
    return db.query(
        SELECT + " WHERE " + filtro + " ORDER BY f.fecha DESC,f.id DESC",
        mapper,
        parametros.toArray());
  }

  @GetMapping
  @Operation(summary = "Historial visible para la cuenta actual, del más reciente al más antiguo")
  public List<Ficha> listar() {
    return consultar("1=1");
  }

  @GetMapping("/{id}")
  @Operation(summary = "Consultar una ficha autorizada")
  public Ficha buscar(@PathVariable long id) {
    return consultar("f.id=?", id).stream()
        .findFirst()
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ficha no disponible"));
  }

  @GetMapping("/paciente/{id}")
  public List<Ficha> paciente(@PathVariable long id) {
    permitir(!es("paciente") || actor() == id);
    return consultar("f.paciente_id=?", id);
  }

  @GetMapping("/nutricionista/{id}")
  public List<Ficha> profesional(@PathVariable long id) {
    permitir(admin() || (es("nutricionista") && id == actor()));
    return consultar("f.nutricionista_id=?", id);
  }

  private LocalDate fecha(LocalDate fecha) {
    var hoy = LocalDate.now(CHILE);
    validar(fecha == null || !fecha.isAfter(hoy), "Fecha clínica futura");
    return fecha == null ? hoy : fecha;
  }

  @PostMapping
  @Transactional
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Registrar control y plan para un paciente asignado")
  public Ficha crear(@Valid @RequestBody Medicion d) {
    permitir(admin() || es("nutricionista"));
    validar(!admin() || d.nutricionistaId() != null, "Indica el profesional a cargo");
    long nutri = admin() ? d.nutricionistaId() : actor();
    var cuentas = db.queryForList(
        """
        SELECT id FROM usuarios WHERE activo AND ((id=? AND rol='paciente')
          OR (id=? AND rol='nutricionista')) ORDER BY id FOR UPDATE
        """, Long.class, d.pacienteId(), nutri);
    disponible(cuentas.size() == 2, "El paciente y el profesional deben estar activos");
    permitir(
        db.queryForObject(
            """
            SELECT EXISTS(SELECT 1 FROM citas WHERE paciente_id=? AND nutricionista_id=?
                AND estado IN ('Confirmada','Completada'))
            """,
            Boolean.class,
            d.pacienteId(),
            nutri));
    db.update(
        """
INSERT INTO fichas(paciente_id,nutricionista_id,fecha,peso_kg,talla_cm,cintura_cm,plan_alimenticio,observaciones)
VALUES(?,?,?,?,?,?,?,?)
""",
        d.pacienteId(),
        nutri,
        fecha(d.fecha()),
        d.pesoKg(),
        d.tallaCm(),
        d.cinturaCm(),
        d.planAlimenticio().trim(),
        d.observaciones());
    return buscar(db.queryForObject("SELECT LAST_INSERT_ID()", Long.class));
  }

  @PutMapping("/{id}")
  @Transactional
  @Operation(summary = "Corregir mediciones sin cambiar el paciente ni el autor")
  public Ficha editar(@PathVariable long id, @Valid @RequestBody Medicion d) {
    permitir(admin() || es("nutricionista"));
    var original = buscar(id);
    validar(original.pacienteId() == d.pacienteId(), "El paciente es inmutable");
    db.update(
        """
UPDATE fichas SET fecha=?,peso_kg=?,talla_cm=?,cintura_cm=?,plan_alimenticio=?,observaciones=?
WHERE id=?
""",
        d.fecha() == null ? original.fecha() : fecha(d.fecha()),
        d.pesoKg(),
        d.tallaCm(),
        d.cinturaCm(),
        d.planAlimenticio().trim(),
        d.observaciones(),
        id);
    return buscar(id);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Borrar una ficha errónea · administrador")
  public void eliminar(@PathVariable long id) {
    permitir(admin());
    if (db.update("DELETE FROM fichas WHERE id=?", id) == 0)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ficha no encontrada");
  }
}

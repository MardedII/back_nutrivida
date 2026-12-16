package cl.nutrivida;

import cl.nutrivida.comun.Cuentas;
import cl.nutrivida.comun.Cuentas.Datos;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class Inicial implements ApplicationRunner {
  private final JdbcTemplate db;
  private final Cuentas cuentas;

  @Value("${ADMIN_PASSWORD:}")
  private String admin;

  @Value("${DEMO_PASSWORD:}")
  private String demo;

  public Inicial(JdbcTemplate db, Cuentas cuentas) {
    this.db = db;
    this.cuentas = cuentas;
  }

  @Transactional
  public void run(ApplicationArguments args) {
    if (db.queryForObject("SELECT COUNT(*) FROM usuarios", Integer.class) > 0) return;
    if (admin.length() < 12)
      throw new IllegalArgumentException("Configure ADMIN_PASSWORD de 12 o más caracteres");
    crear("Administración Local", "admin", "admin", "100000008", admin, null, null);
    if (demo.isBlank()) return;
    crear(
        "Elena Ríos",
        "nutri",
        "nutricionista",
        "100000016",
        demo,
        "Nutrición clínica",
        "/img/1nutri.jpg");
    crear(
        "Marco Díaz",
        "nutri2",
        "nutricionista",
        "100000024",
        demo,
        "Nutrición deportiva",
        "/img/2nutri.png");
    crear("Ana Pérez", "paciente", "paciente", "100000032", demo, null, null);
  }

  private void crear(
      String nombre,
      String alias,
      String rol,
      String rut,
      String clave,
      String especialidad,
      String imagen) {
    cuentas.guardar(
        null,
        new Datos(
            nombre,
            rut,
            alias + "@nutrivida.test",
            "912345678",
            rol,
            clave,
            clave,
            true,
            LocalDate.of(1995, 1, 1),
            "Otro",
            especialidad,
            imagen,
            null),
        rol,
        false);
  }
}

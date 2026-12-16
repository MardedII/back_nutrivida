package cl.nutrivida;

import static org.junit.jupiter.api.Assertions.*;

import cl.nutrivida.comun.Cuentas;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ReglasTest {
  private final LocalDateTime lunes = LocalDateTime.of(2030, 1, 7, 9, 0);

  @Test
  void validaRut() {
    assertTrue(Cuentas.rutValido("123456785"));
    assertFalse(Cuentas.rutValido("123456789"));
  }

  @Test
  void permiteExtremos() {
    Agenda.validarHorario(lunes, lunes.minusMinutes(1));
    Agenda.validarHorario(lunes.plusHours(8), lunes);
  }

  @Test
  void rechazaPasadoFinDeSemanaYFracciones() {
    for (var fecha :
        new LocalDateTime[] {lunes, lunes.plusDays(5), lunes.plusMinutes(30), lunes.plusHours(9)})
      assertThrows(ResponseStatusException.class, () -> Agenda.validarHorario(fecha, lunes));
  }
}

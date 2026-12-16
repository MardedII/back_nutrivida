package cl.nutrivida;

import cl.nutrivida.comun.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pacientes")
public class Pacientes extends Directorio {
  public Pacientes(Cuentas cuentas) {
    super(cuentas, "paciente");
  }
}

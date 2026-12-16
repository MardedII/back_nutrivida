package cl.nutrivida;

import cl.nutrivida.comun.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/usuarios")
public class Usuarios extends Directorio {
  public Usuarios(Cuentas cuentas) {
    super(cuentas, null);
  }
}

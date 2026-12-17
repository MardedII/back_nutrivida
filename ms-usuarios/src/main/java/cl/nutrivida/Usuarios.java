package cl.nutrivida;

import static cl.nutrivida.comun.Reglas.admin;
import static cl.nutrivida.comun.Reglas.permitir;

import cl.nutrivida.comun.Cuentas;
import cl.nutrivida.comun.Directorio;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/usuarios")
public class Usuarios extends Directorio {
  private final Cuentas cuentas;

  public Usuarios(Cuentas cuentas) {
    super(cuentas, null);
    this.cuentas = cuentas;
  }

  @DeleteMapping("/{id}/definitivo")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Borrar la cuenta y revocar todas sus sesiones conservando el historial")
  public void eliminarDefinitivo(@PathVariable long id, @RequestParam String rol) {
    permitir(admin());
    cuentas.eliminarDefinitivo(id, rol);
  }
}

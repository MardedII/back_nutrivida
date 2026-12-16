package cl.nutrivida.comun;

import static cl.nutrivida.comun.Reglas.*;

import cl.nutrivida.comun.Cuentas.*;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

public abstract class Directorio {
  private final Cuentas cuentas;
  private final String rol;

  protected Directorio(Cuentas cuentas, String rol) {
    this.cuentas = cuentas;
    this.rol = rol;
  }

  @GetMapping
  @Operation(summary = "Listar cuentas. El profesional solo ve sus pacientes asignados")
  public List<Usuario> listar() {
    if (admin()) return cuentas.listar(rol);
    if ("paciente".equals(rol) && es("nutricionista")) return cuentas.asignados(actor());
    permitir(rol != null && es(rol));
    return List.of(cuentas.buscar(actor()));
  }

  @GetMapping("/{id}")
  @Operation(summary = "Consultar perfil por ID dentro de los permisos del usuario")
  public Usuario buscar(@PathVariable long id) {
    if (!admin()) permitir(listar().stream().anyMatch(u -> u.id() == id));
    var u = cuentas.buscar(id);
    permitir(rol == null || u.rol().equals(rol));
    return u;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Crear cuenta y perfil · administrador")
  public Usuario crear(@RequestBody Datos d) {
    permitir(admin());
    return cuentas.guardar(null, d, rol, false);
  }

  @PutMapping("/{id}")
  @Operation(summary = "Actualizar cuenta completa · administrador")
  public Usuario actualizar(@PathVariable long id, @RequestBody Datos d) {
    permitir(admin());
    return cuentas.guardar(id, d, rol, false);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Desactivar cuenta y revocar sesiones · administrador")
  public void eliminar(@PathVariable long id) {
    permitir(admin());
    cuentas.desactivar(id, rol);
  }
}

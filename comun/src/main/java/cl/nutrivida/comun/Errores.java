package cl.nutrivida.comun;

import java.util.Map;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class Errores {
  private ResponseEntity<?> error(int status, String detalle) {
    return ResponseEntity.status(status).body(Map.of("status", status, "message", detalle));
  }

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<?> negocio(ResponseStatusException e) {
    return error(
        e.getStatusCode().value(), e.getReason() == null ? "Solicitud inválida" : e.getReason());
  }

  @ExceptionHandler(EmptyResultDataAccessException.class)
  ResponseEntity<?> ausente() {
    return error(404, "Registro no encontrado");
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<?> duplicado() {
    return error(409, "Registro duplicado u horario ocupado");
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<?> validacion(MethodArgumentNotValidException e) {
    var f = e.getBindingResult().getFieldError();
    return error(400, f == null ? "Revisa el formulario" : "Valor inválido en " + f.getField());
  }

  @ExceptionHandler({
    org.springframework.http.converter.HttpMessageNotReadableException.class,
    org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
    org.springframework.web.bind.ServletRequestBindingException.class
  })
  ResponseEntity<?> entrada() {
    return error(400, "Revisa los campos y el formato de la solicitud");
  }
}

package cl.hype.tienda;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestControllerAdvice
class Errores {
    @ExceptionHandler(DataIntegrityViolationException.class) @ResponseStatus(HttpStatus.CONFLICT)
    Map<String,String> conflicto() {
        return Map.of("message", "El registro está repetido o tiene datos relacionados.");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String,String> invalido(MethodArgumentNotValidException e) {
        var campo = e.getBindingResult().getFieldError();
        return Map.of("message", campo == null ? "Datos inválidos" : "Revisa el campo " + campo.getField());
    }
}

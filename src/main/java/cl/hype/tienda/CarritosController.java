package cl.hype.tienda;

import java.math.BigDecimal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("carritos")
@RequestMapping("/api/v1/carritos/propio")
class CarritosController {
    record Linea(@NotBlank @Size(max = 80) String id, @Positive Long idProducto,
                 @NotBlank @Size(max = 160) String nombre, @Size(max = 16) String talla,
                 @NotNull @DecimalMin("0") @Digits(integer = 9, fraction = 2) BigDecimal precio, @Min(1) @Max(999) int cantidad, @Positive Integer cupoMax,
                 @Pattern(regexp = "clase|plan") String tipoAcademia, @Positive Long idAcademia) {}

    record Actualizacion(@Min(-1) long revision, @NotNull @Size(max = 100) List<@NotNull @Valid Linea> items) {}

    private final EntityManager datos;
    private final ObjectMapper json;

    CarritosController(EntityManager datos, ObjectMapper json) {
        this.datos = datos;
        this.json = json;
    }

    @GetMapping
    @Transactional(readOnly = true)
    Actualizacion consultar(@AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil) throws JsonProcessingException {
        var carrito = datos.find(CarritoCuenta.class, perfil.getName());
        return carrito == null ? new Actualizacion(-1, List.of())
            : new Actualizacion(carrito.revision, json.readValue(carrito.contenido, new TypeReference<List<Linea>>() {}));
    }

    record Alta(@Min(-1) long revision, @NotNull @Valid Linea linea) {}

    @PostMapping("/lineas")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional(rollbackFor = JsonProcessingException.class)
    Actualizacion agregar(@AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil,
                           @Valid @RequestBody Alta entrada) throws JsonProcessingException {
        var actual = consultar(perfil);
        var filas = new java.util.ArrayList<>(actual.items());
        if (filas.size() >= 100 || filas.stream().anyMatch(fila -> fila.id().equals(entrada.linea().id()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La línea ya existe o el carrito alcanzó su límite.");
        }
        filas.add(entrada.linea());
        return guardar(perfil, new Actualizacion(entrada.revision(), filas));
    }

    @DeleteMapping("/lineas/{id}")
    @Transactional(rollbackFor = JsonProcessingException.class)
    Actualizacion eliminar(@AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil,
                            @PathVariable String id, @RequestParam long revision) throws JsonProcessingException {
        var actual = consultar(perfil);
        return guardar(perfil, new Actualizacion(revision,
            actual.items().stream().filter(fila -> !fila.id().equals(id)).toList()));
    }

    @DeleteMapping("/lineas")
    @Transactional(rollbackFor = JsonProcessingException.class)
    Actualizacion vaciar(@AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil,
                          @RequestParam long revision) throws JsonProcessingException {
        return guardar(perfil, new Actualizacion(revision, List.of()));
    }

    @PutMapping
    @Transactional
    Actualizacion guardar(@AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil,
                           @Valid @RequestBody Actualizacion entrada) throws JsonProcessingException {
        var carrito = datos.find(CarritoCuenta.class, perfil.getName());
        long actual = carrito == null ? -1 : carrito.revision;
        if (actual != entrada.revision()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El carrito cambió en otra sesión.");
        }
        String contenido = json.writeValueAsString(entrada.items());
        if (carrito == null) {
            carrito = new CarritoCuenta();
            carrito.titular = perfil.getName();
            carrito.contenido = contenido;
            datos.persist(carrito);
        } else {
            carrito.contenido = contenido;
        }
        datos.flush();
        return new Actualizacion(carrito.revision, entrada.items());
    }

    @ExceptionHandler({org.springframework.dao.OptimisticLockingFailureException.class,
                       jakarta.persistence.OptimisticLockException.class,
                       org.springframework.dao.DataIntegrityViolationException.class,
                       org.hibernate.exception.ConstraintViolationException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    void conflicto() {}
}
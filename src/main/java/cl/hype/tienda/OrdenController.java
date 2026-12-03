package cl.hype.tienda;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/ordenes")
class OrdenController {
    private final Ordenes ordenes;
    private final CompraService servicio;
    OrdenController(Ordenes ordenes, CompraService servicio) {
        this.ordenes = ordenes;
        this.servicio = servicio; }

    @GetMapping List<Orden> listar() { return ordenes.findAll(); }
    @GetMapping("/{id}") Orden obtener(@PathVariable long id) {
        return ordenes.findById(id).orElseThrow(CatalogoService::falta);
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    Orden comprar(@Valid @RequestBody CompraService.Compra compra, Principal actor) {
        return servicio.comprar(compra, actor == null ? null : actor.getName());
    }

    record Estado(@NotBlank @Pattern(regexp="Pagada|Pendiente|Cancelada") String estado) {}
    @PatchMapping("/{id}") Orden editar(@PathVariable long id, @Valid @RequestBody Estado datos) {
        Orden orden = obtener(id);
        orden.estado = datos.estado();
        return ordenes.save(orden);
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void borrar(@PathVariable long id) { ordenes.delete(obtener(id)); }
}

package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import java.util.List;

@RestController
@Profile({"tienda", "integrado"})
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
    Orden comprar(@Valid @RequestBody CompraService.Compra compra, @AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil) {
        return servicio.comprar(compra, perfil);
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

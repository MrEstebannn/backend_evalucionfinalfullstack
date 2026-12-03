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
    private static final List<String> VISIBLES = List.of("Pagada", "Pendiente", "Cancelada");
    private final ConfirmacionVenta confirmacion;

    OrdenController(Ordenes ordenes, CompraService servicio, ConfirmacionVenta confirmacion) {
        this.ordenes = ordenes;
        this.servicio = servicio;
        this.confirmacion = confirmacion;
    }

    @GetMapping List<Orden> listar() { return ordenes.findByEstadoIn(VISIBLES); }
    @GetMapping("/{id}") Orden obtener(@PathVariable long id) {
        return ordenes.findById(id).filter(o -> VISIBLES.contains(o.estado)).orElseThrow(CatalogoService::falta);
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    Orden comprar(@Valid @RequestBody CompraService.Compra compra, @AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil) {
        Orden preparada;
        try {
            preparada = servicio.preparar(compra, perfil);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            String titular = perfil == null ? "—" : perfil.getName();
            preparada = ordenes.findBySolicitud(compra.solicitud()).filter(o -> titular.equals(o.cliente.run))
                .orElseThrow(() -> e);
        }
        var confirmada = confirmacion.confirmar(preparada.id);
        if ("Rechazada".equals(confirmada.estado))
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.CONFLICT, confirmada.motivoRechazo);
        return confirmada;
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

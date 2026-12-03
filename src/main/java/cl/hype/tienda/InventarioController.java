package cl.hype.tienda;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile({"inventario", "integrado"})
@RequestMapping("/api/v1/inventario")
class InventarioController {
    record Existencias(long productoId, int stock, int stockCritico, long version) {}

    private final Productos productos;
    private final MovimientosStock movimientos;
    private final InventarioService inventario;

    InventarioController(Productos productos, MovimientosStock movimientos, InventarioService inventario) {
        this.productos = productos;
        this.movimientos = movimientos;
        this.inventario = inventario;
    }

    @GetMapping("/{id}")
    Existencias consultar(@PathVariable long id) {
        var p = productos.findById(id).orElseThrow(CatalogoService::falta);
        return new Existencias(id, p.stock, p.stockCritico, p.version);
    }

    @GetMapping("/{id}/movimientos/{solicitud}")
    MovimientoStock consultarMovimiento(@PathVariable long id, @PathVariable UUID solicitud) {
        return movimientos.findByProductoIdAndSolicitud(id, solicitud).orElseThrow(CatalogoService::falta);
    }

    @PostMapping("/{id}/movimientos")
    MovimientoStock mover(@PathVariable long id, @Valid @RequestBody InventarioService.Solicitud solicitud) {
        return inventario.registrar(id, solicitud);
    }
}

package cl.hype.tienda;

import java.math.BigDecimal;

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
    private final ReservaCompraClase clases;

    OrdenController(Ordenes ordenes, CompraService servicio, ConfirmacionVenta confirmacion, ReservaCompraClase clases) {
        this.clases = clases;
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
    @PatchMapping("/{id}")
    @org.springframework.transaction.annotation.Transactional
    Orden editar(@PathVariable long id, @Valid @RequestBody Estado datos) {
        Orden orden = ordenes.bloquear(id).filter(o -> VISIBLES.contains(o.estado)).orElseThrow(CatalogoService::falta);
        if (orden.items.stream().anyMatch(i -> "clase".equals(i.tipoAcademia)) && !orden.estado.equals(datos.estado())) {
            if (!"Cancelada".equals(datos.estado())) {
                throw new org.springframework.web.server.ResponseStatusException(HttpStatus.CONFLICT,
                    "Una venta de clase solo permite la cancelación de su cupo.");
            }
            clases.cancelar(id);
        }
        orden.estado = datos.estado();
        return ordenes.save(orden);
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void borrar(@PathVariable long id) { ordenes.delete(obtener(id)); }
}

@RestController @Profile("tienda")
class LecturaInternaVenta {
    record LineaVenta(Long idProducto,String nombre,BigDecimal precio,int cantidad){}
    record VentaInterna(Long id,String solicitud,String estado,BigDecimal subtotal,long descuento,long envio,BigDecimal total,
                        String clienteRun,List<LineaVenta> items){}
    private final Ordenes ordenes; private final byte[] clave;
    LecturaInternaVenta(Ordenes ordenes,@org.springframework.beans.factory.annotation.Value("${hype.clave-interna:}") String clave){this.ordenes=ordenes;this.clave=clave.getBytes(java.nio.charset.StandardCharsets.UTF_8);}
    record PlanComprado(long orden, int linea, long plan, String tipo, String nombre, java.time.Instant fecha, int dias, int reservasSemana) {}

    @GetMapping("/interno/ventas/planes")
    List<PlanComprado> planes(@RequestParam String titular,
                             @RequestHeader(value = "X-Hype-Servicio", defaultValue = "") String credencial) {
        autorizar(credencial);
        var compras = new java.util.ArrayList<PlanComprado>();
        for (var orden : ordenes.findByClienteRunAndEstadoOrderByFechaDesc(titular, "Pagada")) {
            for (int indice = 0; indice < orden.items.size(); indice++) {
                var item = orden.items.get(indice);
                if (item.tipoAcademia != null && item.idAcademia != null) {
                    compras.add(new PlanComprado(orden.id, indice, item.idAcademia, item.tipoAcademia, item.nombre, orden.fecha, item.diasAcademia == null ? 0 : item.diasAcademia,
                        item.reservasSemanaAcademia == null ? PlanAcademia.limiteOriginal(item.nombre) : item.reservasSemanaAcademia));
                }
            }
        }
        return compras;
    }

    private void autorizar(String credencial) {
        var recibido = credencial.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (clave.length == 0 || !java.security.MessageDigest.isEqual(clave, recibido)) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }

    @GetMapping("/interno/ventas/{id}") VentaInterna obtener(@PathVariable long id,@RequestHeader(value="X-Hype-Servicio",defaultValue="") String credencial){
        autorizar(credencial);
        var o=ordenes.findById(id).orElseThrow(CatalogoService::falta);
        return new VentaInterna(o.id,o.solicitud.toString(),o.estado,o.subtotal,o.descuento,o.envio,o.total,o.cliente.run,
            o.items.stream().map(i->new LineaVenta(i.idProducto,i.nombre,i.precio,i.cantidad)).toList());
    }
}

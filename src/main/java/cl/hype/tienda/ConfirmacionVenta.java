package cl.hype.tienda;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile({"tienda", "integrado"})
class ConfirmacionVenta {
    private final Ordenes ordenes;
    private final ReservasDeVenta inventario;

    ConfirmacionVenta(Ordenes ordenes, ReservasDeVenta inventario) {
        this.ordenes = ordenes;
        this.inventario = inventario;
    }

    @Transactional
    Orden confirmar(long id) {
        var orden = ordenes.bloquear(id).orElseThrow(CatalogoService::falta);
        if (!"Reservando".equals(orden.estado)) return orden;
        List<ReservasDeVenta.Linea> lineas = orden.items.stream().filter(l -> l.idProducto != null)
            .map(l -> new ReservasDeVenta.Linea(l.idProducto, l.cantidad)).toList();
        try {
            if (!lineas.isEmpty()) inventario.reservar(new ReservasDeVenta.Lote(orden.solicitud, lineas));
            orden.estado = "Pagada";
        } catch (ResponseStatusException e) {
            if (e.getStatusCode().value() != 409 && e.getStatusCode().value() != 404) throw e;
            orden.estado = "Rechazada";
            orden.motivoRechazo = e.getReason();
        }
        return orden;
    }
}

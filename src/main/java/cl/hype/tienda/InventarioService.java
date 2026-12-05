package cl.hype.tienda;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@Profile({"inventario", "integrado"})
@Transactional
class InventarioService {
    record Solicitud(@NotNull UUID solicitud, @NotNull MovimientoStock.Tipo tipo,
                     @Min(1) @Max(1000000) int cantidad, UUID referencia) {}

    private final Productos productos;
    private final MovimientosStock movimientos;

    InventarioService(Productos productos, MovimientosStock movimientos) {
        this.productos = productos;
        this.movimientos = movimientos;
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void reservarCompra(ReservasDeVenta.Lote lote) {
        Map<Long,Integer> unidades = new TreeMap<>();
        for (var linea : lote.lineas()) unidades.merge(linea.productoId(), linea.cantidad(), Math::addExact);
        unidades.forEach((id, cantidad) -> registrar(id, new Solicitud(
            lote.solicitud(), MovimientoStock.Tipo.RESERVA, cantidad, null)));
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void importarHistorico(ReservasDeVenta.Historico lote) {
        Map<Long,Integer> unidades = new TreeMap<>();
        for (var linea : lote.lineas()) unidades.merge(linea.productoId(),linea.cantidad(),Math::addExact);
        unidades.forEach((id,cantidad)->{
            if(movimientos.findByProductoIdAndSolicitud(id,lote.solicitud()).isPresent())return;
            var registro=new MovimientoStock();registro.productoId=id;registro.solicitud=lote.solicitud();
            registro.tipo=MovimientoStock.Tipo.RESERVA;registro.cantidad=cantidad;registro.fecha=lote.fecha();
            registro.saldoPosterior=productos.findById(id).map(p->p.stock).orElse(null);movimientos.save(registro);
        });
    }

    MovimientoStock registrar(long productoId, Solicitud cambio) {
        var producto = productos.bloquear(productoId).orElseThrow(CatalogoService::falta);
        var anterior = movimientos.findByProductoIdAndSolicitud(productoId, cambio.solicitud());
        if (anterior.isPresent()) {
            var registro = anterior.get();
            if (registro.tipo != cambio.tipo() || registro.cantidad != cambio.cantidad()
                    || !Objects.equals(registro.referencia, cambio.referencia()))
                throw new ResponseStatusException(CONFLICT, "La solicitud ya corresponde a otro movimiento");
            return registro;
        }
        boolean reintegro = cambio.tipo() == MovimientoStock.Tipo.LIBERACION
                         || cambio.tipo() == MovimientoStock.Tipo.DEVOLUCION;
        if (reintegro != (cambio.referencia() != null))
            throw new ResponseStatusException(BAD_REQUEST, "Revisa la referencia a la reserva original");
        if (reintegro) {
            var reserva = movimientos.findByProductoIdAndSolicitud(productoId, cambio.referencia())
                .filter(m -> m.tipo == MovimientoStock.Tipo.RESERVA)
                .orElseThrow(() -> new ResponseStatusException(CONFLICT, "Reserva desconocida para el producto"));
            long devuelto = movimientos.cantidadReintegrada(productoId, cambio.referencia());
            if (cambio.cantidad() > reserva.cantidad - devuelto)
                throw new ResponseStatusException(CONFLICT, "La cantidad supera el saldo de la reserva");
        }
        long delta = cambio.tipo() == MovimientoStock.Tipo.RESERVA ? -cambio.cantidad() : cambio.cantidad();
        long nuevo = producto.stock + delta;
        if (nuevo < 0) throw new ResponseStatusException(CONFLICT, "Stock insuficiente para " + producto.nombre);
        if (nuevo > Integer.MAX_VALUE) throw new ResponseStatusException(CONFLICT, "Stock fuera de rango");
        producto.stock = (int) nuevo;
        var registro = new MovimientoStock();
        registro.productoId = productoId;
        registro.solicitud = cambio.solicitud();
        registro.tipo = cambio.tipo();
        registro.cantidad = cambio.cantidad();
        registro.referencia = cambio.referencia();
        registro.saldoPosterior = producto.stock;
        registro.fecha = Instant.now();
        return movimientos.save(registro);
    }
}

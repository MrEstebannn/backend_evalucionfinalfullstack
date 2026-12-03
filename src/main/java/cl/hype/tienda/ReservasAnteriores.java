package cl.hype.tienda;

import java.util.*;
import org.springframework.boot.*;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile({"tienda", "integrado"})
class ReservasAnteriores implements ApplicationRunner {
    private final Ordenes ordenes;
    private final MovimientosStock movimientos;
    private final Instalaciones instalaciones;

    ReservasAnteriores(Ordenes ordenes, MovimientosStock movimientos, Instalaciones instalaciones) {
        this.ordenes = ordenes;
        this.movimientos = movimientos;
        this.instalaciones = instalaciones;
    }

    @Override @Transactional
    public void run(ApplicationArguments args) {
        String clave = "reservas-historicas-v1";
        if (instalaciones.existsById(clave)) return;
        Pageable pagina = PageRequest.of(0, 100, Sort.by("id"));
        while (true) {
            var lote = ordenes.findAll(pagina);
            lote.forEach(this::importar);
            if (!lote.hasNext()) break;
            pagina = lote.nextPageable();
        }
        var marca = new Instalacion();
        marca.nombre = clave;
        instalaciones.save(marca);
    }

    private void importar(Orden orden) {
        if ("Reservando".equals(orden.estado) || "Rechazada".equals(orden.estado)) return;
        Map<Long,Integer> cantidades = new HashMap<>();
        for (var linea : orden.items) {
            if (linea.idProducto != null) cantidades.merge(linea.idProducto, linea.cantidad, Integer::sum);
        }
        cantidades.forEach((id, cantidad) -> {
            if (movimientos.findByProductoIdAndSolicitud(id, orden.solicitud).isPresent()) return;
            var registro = new MovimientoStock();
            registro.productoId = id;
            registro.tipo = MovimientoStock.Tipo.RESERVA;
            registro.solicitud = orden.solicitud;
            registro.cantidad = cantidad;
            registro.fecha = orden.fecha;
            movimientos.save(registro);
        });
    }
}

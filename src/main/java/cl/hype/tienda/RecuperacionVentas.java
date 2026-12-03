package cl.hype.tienda;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;

@Component
@Profile("tienda")
@EnableScheduling
class RecuperacionVentas {
    private static final Logger log = LoggerFactory.getLogger(RecuperacionVentas.class);
    private final Ordenes ordenes;
    private final ConfirmacionVenta confirmacion;

    RecuperacionVentas(Ordenes ordenes, ConfirmacionVenta confirmacion) {
        this.ordenes = ordenes;
        this.confirmacion = confirmacion;
    }

    @Scheduled(fixedDelay = 30000, initialDelay = 30000)
    void confirmarPendientes() {
        for (var orden : ordenes.findTop20ByEstadoOrderById("Reservando")) {
            try { confirmacion.confirmar(orden.id); }
            catch (RuntimeException e) {
                log.warn("Confirmación pendiente para la orden {}", orden.id, e);
                break;
            }
        }
    }
}

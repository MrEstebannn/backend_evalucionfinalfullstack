package cl.hype.tienda;

import org.springframework.context.annotation.*;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;

@Configuration
class EntidadesPorServicio {
    @Bean @Profile("identidad")
    PersistenceManagedTypes cuentas() {
        return PersistenceManagedTypes.of(Usuario.class.getName(), Sesion.class.getName());
    }

    @Bean @Profile("tienda")
    PersistenceManagedTypes ventas() {
        return PersistenceManagedTypes.of(Producto.class.getName(), Categoria.class.getName(),
            Orden.class.getName(), Instalacion.class.getName());
    }
}

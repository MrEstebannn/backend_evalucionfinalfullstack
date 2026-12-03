package cl.hype.tienda;

import org.springframework.context.annotation.*;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;

@Configuration
class EntidadesPorServicio {
    @Bean @Profile("identidad")
    PersistenceManagedTypes modeloSesiones() {
        return PersistenceManagedTypes.of(Usuario.class.getName(), Sesion.class.getName());
    }

    @Bean @Profile("cuentas")
    PersistenceManagedTypes modeloCuentas() {
        return PersistenceManagedTypes.of(Usuario.class.getName());
    }

    @Bean @Profile("categorias")
    PersistenceManagedTypes modeloCategorias() {
        return PersistenceManagedTypes.of(Categoria.class.getName(), Instalacion.class.getName());
    }

    @Bean @Profile("productos")
    PersistenceManagedTypes modeloCatalogo() {
        return PersistenceManagedTypes.of(Producto.class.getName(), Categoria.class.getName(), Instalacion.class.getName());
    }

    @Bean @Profile("inventario")
    PersistenceManagedTypes modeloInventario() {
        return PersistenceManagedTypes.of(Producto.class.getName(), Categoria.class.getName(), MovimientoStock.class.getName());
    }

    @Bean @Profile("tienda")
    PersistenceManagedTypes modeloVentas() {
        return PersistenceManagedTypes.of(Producto.class.getName(), Categoria.class.getName(),
            Orden.class.getName(), MovimientoStock.class.getName(), Instalacion.class.getName());
    }
}

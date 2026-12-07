package cl.hype.tienda;

import org.springframework.context.annotation.*;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;

@Configuration
class EntidadesPorServicio {
    @Bean @Profile("inscripciones")
    PersistenceManagedTypes modeloInscripciones() {
        return PersistenceManagedTypes.of(InscripcionAcademia.class.getName(), ControlCupos.class.getName());
    }
    @Bean @Profile("membresias")
    PersistenceManagedTypes modeloPlanAcademia() {
        return PersistenceManagedTypes.of(PlanAcademia.class.getName(), Instalacion.class.getName());
    }
    @Bean @Profile("clases")
    PersistenceManagedTypes modeloClaseDanza() {
        return PersistenceManagedTypes.of(ClaseDanza.class.getName(), Instalacion.class.getName());
    }
    @Bean @Profile("carritos")
    PersistenceManagedTypes modeloCarritos() {
        return PersistenceManagedTypes.of(CarritoCuenta.class.getName());
    }
    @Bean @Profile("publicaciones")
    PersistenceManagedTypes modeloPublicaciones() {
        return PersistenceManagedTypes.of(Publicacion.class.getName(), Instalacion.class.getName());
    }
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
        return PersistenceManagedTypes.of(Orden.class.getName(), Instalacion.class.getName());
    }

    @Bean @Profile("cupones")
    PersistenceManagedTypes modeloCupones() {
        return PersistenceManagedTypes.of(Cupon.class.getName(), Instalacion.class.getName());
    }

    @Bean @Profile("despachos")
    PersistenceManagedTypes modeloDespachos() {
        return PersistenceManagedTypes.of(ModalidadDespacho.class.getName(), Despacho.class.getName());
    }

    @Bean @Profile("devoluciones")
    PersistenceManagedTypes modeloDevoluciones() {
        return PersistenceManagedTypes.of(Devolucion.class.getName());
    }

    @Bean @Profile("reportes")
    PersistenceManagedTypes modeloReportes() {
        return PersistenceManagedTypes.of(EventoReporte.class.getName());
    }
}

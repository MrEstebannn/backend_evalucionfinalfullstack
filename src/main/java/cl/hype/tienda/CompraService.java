package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@Service
@Profile({"tienda", "integrado"})
@Transactional
class CompraService {
    record Item(Long idProducto, @Size(max=120) String nombre, @Size(max=16) String talla,
                @Min(1) @Max(1000) int cantidad) {}
    record Entrega(@NotBlank @Size(max=50) String nombre, @NotBlank @Size(max=100) String apellidos,
                   @NotBlank @Email @Size(max=100) String correo, @NotBlank String opcionEntrega,
                   @Size(max=255) String calle, @Size(max=20) String depto, @Size(max=100) String region,
                   @Size(max=100) String comuna, @Size(max=255) String indicaciones) {}
    record Compra(@NotNull UUID solicitud, @NotNull @Valid Entrega entrega, String cupon,
                  @NotEmpty @Size(max=100) List<@NotNull @Valid Item> items) {}
    private record Servicio(int precio, int maximo) {}
    private static final Map<String,Servicio> SERVICIOS = Map.of(
        "Ballet Principiante", new Servicio(25000,15), "Salsa Avanzado", new Servicio(20000,20),
        "Hip-Hop Intermedio", new Servicio(22000,20), "Danza Contemporánea", new Servicio(28000,15),
        "Zumba Fitness", new Servicio(18000,25), "Membresía Básica", new Servicio(60000,50),
        "Membresía Estándar", new Servicio(90000,50), "Membresía Premium", new Servicio(120000,50),
        "Clase Suelta", new Servicio(25000,20));
    private final Ordenes ordenes;
    private final Productos productos;
    CompraService(Ordenes ordenes, Productos productos) {
        this.ordenes = ordenes;
        this.productos = productos;
    }

    Orden comprar(Compra compra, org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal perfil) {
        String titular = perfil == null ? "—" : perfil.getName();
        var previa = ordenes.findBySolicitud(compra.solicitud());
        if (previa.isPresent()) {
            if (!titular.equals(previa.get().cliente.run)) throw new ResponseStatusException(CONFLICT);
            return previa.get();
        }
        Orden orden = new Orden();
        orden.solicitud = compra.solicitud();
        orden.estado = "Pagada";
        orden.fecha = Instant.now();
        orden.cliente = comprador(compra.entrega(), perfil);
        orden.envio = switch (compra.entrega().opcionEntrega()) {
            case "retiro" -> 0;
            case "domicilio" -> 3990;
            case "express" -> 6990;
            default -> throw new ResponseStatusException(BAD_REQUEST, "Entrega desconocida");
        };
        if (orden.envio > 0 && (vacio(compra.entrega().calle()) || vacio(compra.entrega().region()) || vacio(compra.entrega().comuna())))
            throw new ResponseStatusException(BAD_REQUEST, "Completa la dirección de entrega");
        Map<Long,Producto> inventario = new HashMap<>();
        compra.items().stream().map(Item::idProducto).filter(Objects::nonNull).distinct().sorted()
            .forEach(id -> inventario.put(id, productos.bloquear(id).orElseThrow(CatalogoService::falta)));
        Map<String,Integer> cantidades = new HashMap<>();
        for (Item item : compra.items()) {
            Orden.Linea linea = new Orden.Linea();
            linea.cantidad = item.cantidad();
            if (item.idProducto() != null) {
                Producto p = inventario.get(item.idProducto());
                if (p.stock < item.cantidad()) throw new ResponseStatusException(CONFLICT, "Stock insuficiente para " + p.nombre);
                p.stock -= item.cantidad();
                linea.idProducto = p.id;
                linea.precio = p.precioFinal();
                linea.nombre = p.nombre;
                if (!vacio(item.talla())) {
                    if (!p.tallas.contains(item.talla())) throw new ResponseStatusException(BAD_REQUEST, "Talla inválida");
                    linea.nombre += " (Talla " + item.talla() + ")";
                }
            } else {
                Servicio servicio = item.nombre() == null ? null : SERVICIOS.get(item.nombre());
                if (servicio == null || cantidades.merge(item.nombre(), item.cantidad(), Integer::sum) > servicio.maximo())
                    throw new ResponseStatusException(BAD_REQUEST, "Servicio o cantidad inválidos");
                linea.nombre = item.nombre();
                linea.precio = servicio.precio();
            }
            orden.items.add(linea);
            orden.subtotal += (long) linea.precio * linea.cantidad;
        }
        if (!vacio(compra.cupon())) {
            if (!Set.of("HYPE10","DESCUENTO10","SEPTIEMBRE10").contains(compra.cupon()))
                throw new ResponseStatusException(BAD_REQUEST, "Cupón inválido");
            orden.descuento = Math.min(5000, orden.subtotal);
        }
        orden.total = orden.subtotal - orden.descuento + orden.envio;
        return ordenes.save(orden);
    }

    private boolean vacio(String s) { return s == null || s.isBlank(); }

    private Orden.Comprador comprador(Entrega e, org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal perfil) {
        Orden.Despacho d = new Orden.Despacho();
        d.nombre = e.nombre(); d.apellidos = e.apellidos(); d.correo = e.correo();
        d.opcionEntrega = e.opcionEntrega(); d.calle = e.calle(); d.depto = e.depto();
        d.region = e.region(); d.comuna = e.comuna(); d.indicaciones = e.indicaciones();
        Orden.Comprador c = new Orden.Comprador();
        c.entrega = d;
        c.run = perfil == null ? "—" : perfil.getName();
        c.nombre = e.nombre() + " " + e.apellidos();
        c.correo = e.correo();
        if (perfil != null) {
            c.nombre = perfil.getAttribute("nombre") + " " + perfil.getAttribute("apellidos");
            c.correo = perfil.getAttribute("correo");
        }
        return c;
    }
}

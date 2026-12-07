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
                @Min(1) @Max(1000) int cantidad,
                @Pattern(regexp = "clase|plan") String tipoAcademia,
                @Positive Long idAcademia) {}
    record Entrega(@NotBlank @Size(max=50) String nombre, @NotBlank @Size(max=100) String apellidos,
                   @NotBlank @Email @jakarta.validation.constraints.Pattern(regexp = CorreoInstitucional.PATRON, message = CorreoInstitucional.MENSAJE) @Size(max=100) String correo, @NotBlank String opcionEntrega,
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
    private final CatalogoVenta productos;
    private final ReglasComerciales reglas;
    private final CatalogoAcademiaVenta academia;

    CompraService(Ordenes ordenes, CatalogoVenta productos, ReglasComerciales reglas, CatalogoAcademiaVenta academia) {
        this.academia = academia;
        this.ordenes = ordenes;
        this.productos = productos;
        this.reglas = reglas;
    }

    Orden preparar(Compra compra, org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal perfil) {
        String titular = perfil == null ? "—" : perfil.getName();
        var previa = ordenes.findBySolicitud(compra.solicitud());
        if (previa.isPresent()) {
            if (!titular.equals(previa.get().cliente.run)) throw new ResponseStatusException(CONFLICT);
            return previa.get();
        }
        var directas = compra.items().stream().filter(item -> "clase".equals(item.tipoAcademia())).toList();
        if (!directas.isEmpty() && (compra.items().size() != 1 || directas.getFirst().cantidad() != 1)) {
            throw new ResponseStatusException(BAD_REQUEST, "Compra una clase por separado para confirmar su cupo.");
        }
        Orden orden = new Orden();
        orden.solicitud = compra.solicitud();
        orden.estado = "Reservando";
        orden.fecha = Instant.now();
        orden.cliente = comprador(compra.entrega(), perfil);
        orden.envio = directas.isEmpty() ? reglas.tarifa(compra.entrega()) : 0;
        Map<Long,CatalogoVenta.Ficha> inventario = new HashMap<>();
        compra.items().stream().map(Item::idProducto).filter(Objects::nonNull).distinct().sorted()
            .forEach(id -> inventario.put(id, productos.obtener(id)));
        Map<String,Integer> cantidades = new HashMap<>();
        for (Item item : compra.items()) {
            if ((item.tipoAcademia() == null) != (item.idAcademia() == null)
                || item.idProducto() != null && item.idAcademia() != null) {
                throw new ResponseStatusException(BAD_REQUEST, "Identificador de artículo inválido.");
            }
            Orden.Linea linea = new Orden.Linea();
            linea.cantidad = item.cantidad();
            if (item.idProducto() != null) {
                CatalogoVenta.Ficha p = inventario.get(item.idProducto());
                linea.idProducto = p.id();
                linea.precio = p.precioFinal();
                linea.nombre = p.nombre();
                if (!vacio(item.talla())) {
                    if (p.tallas()==null || !p.tallas().contains(item.talla())) throw new ResponseStatusException(BAD_REQUEST, "Talla inválida");
                    linea.nombre += " (Talla " + item.talla() + ")";
                }
            } else {
                if (item.idAcademia() != null) {
                    if (perfil == null) {
                        throw new ResponseStatusException(FORBIDDEN, "Ingresa a tu cuenta para comprar clases o membresías.");
                    }
                    var ficha = academia.obtener(item.tipoAcademia(), item.idAcademia());
                    boolean clase = "clase".equals(item.tipoAcademia());
                    String clave = item.tipoAcademia() + ":" + item.idAcademia();
                    if (cantidades.merge(clave, item.cantidad(), Integer::sum) > (clase ? ficha.cupos() : ficha.cupoMax())) {
                        throw new ResponseStatusException(BAD_REQUEST, "Cantidad fuera del límite de la oferta.");
                    }
                    linea.nombre = clase ? ficha.nombre() : ficha.tituloItem();
                    linea.precio = ficha.precio();
                    linea.tipoAcademia = item.tipoAcademia();
                    linea.idAcademia = item.idAcademia();
                    linea.diasAcademia = clase ? null : ficha.dias();
                    linea.reservasSemanaAcademia = ficha.reservasSemana();
                    orden.items.add(linea);
                    orden.subtotal += (long) linea.precio * linea.cantidad;
                    continue;
                }
                Servicio servicio = item.nombre() == null ? null : SERVICIOS.get(item.nombre());
                if (servicio == null || cantidades.merge(item.nombre(), item.cantidad(), Integer::sum) > servicio.maximo())
                    throw new ResponseStatusException(BAD_REQUEST, "Servicio o cantidad inválidos");
                linea.nombre = item.nombre();
                linea.precio = servicio.precio();
            }
            orden.items.add(linea);
            orden.subtotal += (long) linea.precio * linea.cantidad;
        }
        if (!vacio(compra.cupon())) orden.descuento = reglas.descuento(compra.cupon(),orden.subtotal);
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

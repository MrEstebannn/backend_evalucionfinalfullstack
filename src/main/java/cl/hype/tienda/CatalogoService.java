package cl.hype.tienda;

import java.math.BigDecimal;

import org.springframework.context.annotation.Profile;

import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
@Profile({"productos", "integrado"})
@Transactional
class CatalogoService {
    private final Categorias categorias;
    private final Productos productos;

    CatalogoService(Categorias categorias, Productos productos) {
        this.categorias = categorias;
        this.productos = productos;
    }

    record Ficha(Long version, @NotBlank @Size(max=64) String codigo, @NotBlank @Size(max=100) String nombre,
                 @NotBlank String categoria, @NotNull @DecimalMin("0") @DecimalMax("100000000") @Digits(integer = 9, fraction = 2) BigDecimal precio,
                 @DecimalMin("0") @DecimalMax("100000000") @Digits(integer = 9, fraction = 2) BigDecimal precioOferta, @Min(0) @Max(90) int descuento,
                 @NotNull @Min(0) Integer stock, @Min(0) int stockCritico,
                 @Size(max=255) String imagen, @Size(max=500) String desc, List<@Size(max=16) String> tallas) {}

    static ResponseStatusException falta() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro no encontrado");
    }

    Producto guardar(Long id, Ficha datos) {
        Producto p = id == null ? new Producto() : productos.bloquear(id).orElseThrow(CatalogoService::falta);
        if (id != null && datos.version() != null && datos.version() != p.version)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Otro cambio modificó el producto. Recarga el catálogo.");
        p.grupo = categorias.findByNombreIgnoreCase(datos.categoria()).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.BAD_REQUEST, "Categoría desconocida"));
        p.codigo = datos.codigo().trim();
        p.nombre = datos.nombre().trim();
        p.precio = datos.precio();
        p.precioOferta = datos.precioOferta();
        p.descuento = datos.descuento();
        p.stock = datos.stock();
        p.stockCritico = datos.stockCritico();
        p.imagen = datos.imagen() == null ? "/img/logo-promocional.png" : datos.imagen();
        p.desc = datos.desc();
        if (datos.tallas() != null) p.tallas = new ArrayList<>(datos.tallas());
        return productos.save(p);
    }
}

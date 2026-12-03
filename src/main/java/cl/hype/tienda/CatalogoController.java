package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
@Profile({"tienda", "integrado"})
@RequestMapping("/api/v1")
class CatalogoController {
    private final Categorias categorias;
    private final Productos productos;
    private final CatalogoService catalogo;
    CatalogoController(Categorias categorias, Productos productos, CatalogoService catalogo) {
        this.categorias = categorias;
        this.productos = productos;
        this.catalogo = catalogo; }

    @GetMapping("/productos")
    List<Producto> productos() { return productos.findAll(); }

    @GetMapping("/productos/{id}")
    Producto producto(@PathVariable long id) {
        return productos.findById(id).orElseThrow(CatalogoService::falta);
    }

    @PostMapping("/productos") @ResponseStatus(HttpStatus.CREATED)
    Producto crear(@Valid @RequestBody CatalogoService.Ficha datos) { return catalogo.guardar(null, datos); }

    @PutMapping("/productos/{id}")
    Producto editar(@PathVariable long id, @Valid @RequestBody CatalogoService.Ficha datos) { return catalogo.guardar(id, datos); }

    @DeleteMapping("/productos/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void borrar(@PathVariable long id) { productos.delete(producto(id)); }

    @GetMapping("/categorias")
    List<Categoria> categorias() { return categorias.findAll(); }

    @GetMapping("/categorias/{id}")
    Categoria categoria(@PathVariable long id) { return categorias.findById(id).orElseThrow(CatalogoService::falta); }

    @PostMapping("/categorias") @ResponseStatus(HttpStatus.CREATED)
    Categoria crearCategoria(@Valid @RequestBody Categoria datos) {
        datos.id = null;
        return categorias.save(datos);
    }

    @PutMapping("/categorias/{id}")
    Categoria editarCategoria(@PathVariable long id, @Valid @RequestBody Categoria datos) {
        Categoria actual = categoria(id);
        actual.nombre = datos.nombre;
        actual.descripcion = datos.descripcion;
        return categorias.save(actual);
    }

    @DeleteMapping("/categorias/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void borrarCategoria(@PathVariable long id) { categorias.delete(categoria(id)); }
}

package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
@Profile({"productos", "integrado"})
@RequestMapping("/api/v1")
class ProductosController {
    private final Productos productos;
    private final CatalogoService catalogo;
    ProductosController(Productos productos, CatalogoService catalogo) {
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

}

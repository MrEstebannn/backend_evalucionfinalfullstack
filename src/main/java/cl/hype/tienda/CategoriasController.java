package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
@Profile({"categorias", "integrado"})
@RequestMapping("/api/v1")
class CategoriasController {
    private final Categorias categorias;

    CategoriasController(Categorias categorias) { this.categorias = categorias; }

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

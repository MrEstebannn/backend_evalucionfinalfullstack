package cl.hype.tienda;

import jakarta.persistence.EntityManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("publicaciones")
@RequestMapping("/api/v1/publicaciones")
class PublicacionesController {
    record Entrada(@NotBlank @Size(max = 160) String titulo,
                   @NotBlank @Size(max = 500) String resumen,
                   @NotBlank @Size(max = 1000) @Pattern(regexp = "(?:/img/|https://).+") String imagen,
                   @NotBlank @Size(max = 20000) String texto,
                   boolean publicada) {}

    record Articulo(Long id, String titulo, String resumen, String imagen, String texto, boolean publicada) {
        Articulo(Publicacion p) {
            this(p.id, p.titulo, p.resumen, p.imagen, p.texto, p.publicada);
        }
    }

    private final EntityManager datos;

    PublicacionesController(EntityManager datos) {
        this.datos = datos;
    }

    @GetMapping
    List<Articulo> publicadas() {
        return listado(" where p.publicada = true");
    }

    @GetMapping("/gestion")
    List<Articulo> gestion() {
        return listado("");
    }

    private List<Articulo> listado(String filtro) {
        return datos.createQuery("select p from Publicacion p" + filtro + " order by p.id", Publicacion.class)
            .getResultList().stream().map(Articulo::new).toList();
    }

    @GetMapping("/{id}")
    Articulo detalle(@PathVariable long id) {
        var publicacion = buscar(id);
        if (!publicacion.publicada) throw noEncontrada();
        return new Articulo(publicacion);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Articulo crear(@Valid @RequestBody Entrada entrada) {
        var publicacion = new Publicacion();
        aplicar(publicacion, entrada);
        datos.persist(publicacion);
        return new Articulo(publicacion);
    }

    @PutMapping("/{id}")
    @Transactional
    Articulo editar(@PathVariable long id, @Valid @RequestBody Entrada entrada) {
        var publicacion = buscar(id);
        aplicar(publicacion, entrada);
        return new Articulo(publicacion);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void eliminar(@PathVariable long id) {
        datos.remove(buscar(id));
    }

    private Publicacion buscar(long id) {
        var publicacion = datos.find(Publicacion.class, id);
        if (publicacion == null) throw noEncontrada();
        return publicacion;
    }

    private ResponseStatusException noEncontrada() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Publicación no encontrada");
    }

    private void aplicar(Publicacion p, Entrada entrada) {
        p.titulo = entrada.titulo().trim();
        p.resumen = entrada.resumen().trim();
        p.imagen = entrada.imagen();
        p.texto = entrada.texto().trim();
        p.publicada = entrada.publicada();
    }
}
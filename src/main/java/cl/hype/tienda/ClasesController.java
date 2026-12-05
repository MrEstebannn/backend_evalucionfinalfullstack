package cl.hype.tienda;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("clases")
@RequestMapping("/api/v1/clases")
class ClasesController {
    record Entrada(
        @NotBlank @Size(max = 120) String nombre,
        @NotBlank @Size(max = 80) String estilo,
        @NotBlank @Size(max = 500) @Pattern(regexp = "(?:/img/|https://).+") String imagen,
        @Min(1) @Max(1440) int duracion,
        @Min(1) @Max(999) int cupos,
        @Min(0) int precio,
        @NotBlank @Pattern(regexp = "#[0-9a-fA-F]{6}") String color,
        @NotBlank @Size(max = 120) String horario,
        boolean publicada) {}

    record Ficha(Long id, String nombre, String estilo, String imagen, int duracion, int cupos, int precio, String color, String horario, boolean publicada) {
        Ficha(ClaseDanza dato) {
            this(dato.id, dato.nombre, dato.estilo, dato.imagen, dato.duracion, dato.cupos, dato.precio, dato.color, dato.horario, dato.publicada);
        }
    }

    private final EntityManager datos;

    ClasesController(EntityManager datos) {
        this.datos = datos;
    }

    @GetMapping
    List<Ficha> publicadas() {
        return datos.createQuery("select d from ClaseDanza d where d.publicada = true order by d.id", ClaseDanza.class)
            .getResultList().stream().map(Ficha::new).toList();
    }

    @GetMapping("/gestion")
    List<Ficha> gestion() {
        return datos.createQuery("select d from ClaseDanza d order by d.id", ClaseDanza.class)
            .getResultList().stream().map(Ficha::new).toList();
    }

    @GetMapping("/{id}")
    Ficha detalle(@PathVariable long id) {
        var entidad = buscar(id);
        if (!entidad.publicada) throw noEncontrada();
        return new Ficha(entidad);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Ficha crear(@Valid @RequestBody Entrada entrada) {
        var entidad = new ClaseDanza();
        entidad.actualizar(entrada);
        datos.persist(entidad);
        return new Ficha(entidad);
    }

    @PutMapping("/{id}")
    @Transactional
    Ficha editar(@PathVariable long id, @Valid @RequestBody Entrada entrada) {
        var entidad = datos.find(ClaseDanza.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (entidad == null) throw noEncontrada();
        if (entrada.cupos() < entidad.cupos) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La capacidad vigente no puede reducirse. Retira la oferta y crea una nueva.");
        }
        entidad.actualizar(entrada);
        return new Ficha(entidad);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void retirar(@PathVariable long id) {
        buscar(id).publicada = false;
    }

    private ClaseDanza buscar(long id) {
        var entidad = datos.find(ClaseDanza.class, id);
        if (entidad == null) throw noEncontrada();
        return entidad;
    }

    private ResponseStatusException noEncontrada() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}

@Component
@Profile("clases")
class SemillaClaseDanza implements ApplicationRunner {
    private final EntityManager datos;
    private final ClasesController catalogo;
    private final ObjectMapper json;

    SemillaClaseDanza(EntityManager datos, ClasesController catalogo, ObjectMapper json) {
        this.datos = datos;
        this.catalogo = catalogo;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        boolean instalada = datos.find(Instalacion.class, "clases") != null;
        try (var archivo = new ClassPathResource("clases.json").getInputStream()) {
            for (var entrada : json.readValue(archivo, ClasesController.Entrada[].class)) {
                if (!instalada) {
                    catalogo.crear(entrada);
                } else {
                    datos.createQuery("update ClaseDanza c set c.horario = :horario where c.nombre = :nombre and c.horario = :pendiente")
                        .setParameter("horario", entrada.horario()).setParameter("nombre", entrada.nombre())
                        .setParameter("pendiente", "Por confirmar").executeUpdate();
                }
            }
        }
        if (instalada) return;
        var marca = new Instalacion();
        marca.nombre = "clases";
        datos.persist(marca);
    }
}
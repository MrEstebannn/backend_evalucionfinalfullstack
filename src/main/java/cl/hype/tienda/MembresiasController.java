package cl.hype.tienda;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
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
@Profile("membresias")
@RequestMapping("/api/v1/membresias")
class MembresiasController {
    record Entrada(
        @NotBlank @Size(max = 120) String nombre,
        @NotBlank @Size(max = 500) String descripcion,
        @Min(0) int precio,
        @NotBlank @Size(max = 40) String unidad,
        @Pattern(regexp = "#[0-9a-fA-F]{6}") String color,
        @Min(1) @Max(999) int cupoMax,
        @NotBlank @Size(max = 120) String tituloItem,
        @Min(1) @Max(366) int dias,
        @Min(0) @Max(99) Integer reservasSemana,
        boolean publicada) {}

    record Ficha(Long id, String nombre, String descripcion, int precio, String unidad, String color, int cupoMax, String tituloItem, int dias, int reservasSemana, boolean publicada) {
        Ficha(PlanAcademia dato) {
            this(dato.id, dato.nombre, dato.descripcion, dato.precio, dato.unidad, dato.color, dato.cupoMax, dato.tituloItem, dato.dias, dato.limiteSemanal(), dato.publicada);
        }
    }

    private final EntityManager datos;

    MembresiasController(EntityManager datos) {
        this.datos = datos;
    }

    @GetMapping
    List<Ficha> publicadas() {
        return datos.createQuery("select d from PlanAcademia d where d.publicada = true order by d.id", PlanAcademia.class)
            .getResultList().stream().map(Ficha::new).toList();
    }

    @GetMapping("/gestion")
    List<Ficha> gestion() {
        return datos.createQuery("select d from PlanAcademia d order by d.id", PlanAcademia.class)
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
        var entidad = new PlanAcademia();
        entidad.actualizar(entrada);
        datos.persist(entidad);
        return new Ficha(entidad);
    }

    @PutMapping("/{id}")
    @Transactional
    Ficha editar(@PathVariable long id, @Valid @RequestBody Entrada entrada) {
        var entidad = buscar(id);
        entidad.actualizar(entrada);
        return new Ficha(entidad);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void retirar(@PathVariable long id) {
        buscar(id).publicada = false;
    }

    private PlanAcademia buscar(long id) {
        var entidad = datos.find(PlanAcademia.class, id);
        if (entidad == null) throw noEncontrada();
        return entidad;
    }

    private ResponseStatusException noEncontrada() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}

@Component
@Profile("membresias")
class SemillaPlanAcademia implements ApplicationRunner {
    private final EntityManager datos;
    private final MembresiasController catalogo;
    private final ObjectMapper json;

    SemillaPlanAcademia(EntityManager datos, MembresiasController catalogo, ObjectMapper json) {
        this.datos = datos;
        this.catalogo = catalogo;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (datos.find(Instalacion.class, "membresias") != null) return;
        try (var archivo = new ClassPathResource("membresias.json").getInputStream()) {
            for (var entrada : json.readValue(archivo, MembresiasController.Entrada[].class)) {
                catalogo.crear(entrada);
            }
        }
        var marca = new Instalacion();
        marca.nombre = "membresias";
        datos.persist(marca);
    }
}
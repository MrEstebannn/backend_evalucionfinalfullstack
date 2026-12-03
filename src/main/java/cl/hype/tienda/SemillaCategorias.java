package cl.hype.tienda;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.*;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(1)
@Profile({"categorias", "integrado"})
class SemillaCategorias implements ApplicationRunner {
    private final Categorias categorias;
    private final Instalaciones instalaciones;
    private final ObjectMapper json;

    SemillaCategorias(Categorias categorias, Instalaciones instalaciones, ObjectMapper json) {
        this.categorias = categorias;
        this.instalaciones = instalaciones;
        this.json = json;
    }

    @Override @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (instalaciones.existsById("categorias") || instalaciones.existsById("catalogo")) return;
        try (var archivo = new ClassPathResource("catalogo.json").getInputStream()) {
            for (var fila : json.readTree(archivo).get("categorias")) {
                var categoria = json.treeToValue(fila, Categoria.class);
                categoria.id = null;
                categorias.save(categoria);
            }
        }
        var marca = new Instalacion();
        marca.nombre = "categorias";
        instalaciones.save(marca);
    }
}

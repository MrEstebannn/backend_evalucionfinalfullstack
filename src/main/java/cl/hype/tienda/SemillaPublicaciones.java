package cl.hype.tienda;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("publicaciones")
class SemillaPublicaciones implements ApplicationRunner {
    private final Instalaciones instalaciones;
    private final PublicacionesController publicaciones;
    private final ObjectMapper json;

    SemillaPublicaciones(Instalaciones instalaciones, PublicacionesController publicaciones, ObjectMapper json) {
        this.instalaciones = instalaciones;
        this.publicaciones = publicaciones;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (instalaciones.existsById("publicaciones")) return;
        try (var archivo = new ClassPathResource("publicaciones.json").getInputStream()) {
            for (var entrada : json.readValue(archivo, PublicacionesController.Entrada[].class)) {
                publicaciones.crear(entrada);
            }
        }
        var marca = new Instalacion();
        marca.nombre = "publicaciones";
        instalaciones.save(marca);
    }
}
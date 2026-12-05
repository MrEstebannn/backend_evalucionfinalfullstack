package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.*;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
class Instalacion {
    @Id public String nombre;
}
@org.springframework.context.annotation.Profile({"categorias", "productos", "tienda", "publicaciones", "integrado"})
interface Instalaciones extends JpaRepository<Instalacion,String> {}

@org.springframework.core.annotation.Order(2)
@Component
@Profile({"productos", "integrado"})
class SemillaCatalogo implements ApplicationRunner {
    private final Instalaciones instalaciones;
    private final CatalogoService catalogo;
    private final ObjectMapper json;

    SemillaCatalogo(Instalaciones instalaciones, CatalogoService catalogo, ObjectMapper json) {

        this.instalaciones = instalaciones;
        this.catalogo = catalogo;
        this.json = json;
    }

    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (instalaciones.existsById("catalogo")) return;
        var datos = json.readTree(new ClassPathResource("catalogo.json").getInputStream());
        for (var fila : datos.get("productos")) {
            catalogo.guardar(null, json.treeToValue(fila, CatalogoService.Ficha.class));
        }
        var marca = new Instalacion();
        marca.nombre = "catalogo";
        instalaciones.save(marca);
    }
}

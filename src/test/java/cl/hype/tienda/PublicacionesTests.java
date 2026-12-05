package cl.hype.tienda;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:pruebas-publicaciones;MODE=MySQL",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "hype.identidad-url=http://127.0.0.1:8081"
})
@ActiveProfiles("publicaciones")
@AutoConfigureMockMvc
class PublicacionesTests {
    @Autowired MockMvc mvc;

    @Test
    void administraBorradoresYPublicaParaVisitantes() throws Exception {
        String ruta = "/api/v1/publicaciones";
        String entrada = """
            {"titulo":"Ensayo abierto","resumen":"Noticias de danza","imagen":"/img/foto-salsa.jpg",
             "texto":"Abrimos las puertas del próximo ensayo.","publicada":false}
            """;
        var admin = user("admin").roles("Administrador");
        mvc.perform(get(ruta)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get(ruta + "/gestion").with(user("vendedor").roles("Vendedor")))
            .andExpect(status().isForbidden());
        var creado = mvc.perform(post(ruta).with(admin).contentType("application/json").content(entrada))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.publicada").value(false))
            .andReturn();
        var id = com.jayway.jsonpath.JsonPath.read(creado.getResponse().getContentAsString(), "$.id");
        mvc.perform(get(ruta + "/" + id)).andExpect(status().isNotFound());
        mvc.perform(put(ruta + "/" + id).with(admin).contentType("application/json")
                .content(entrada.replace("false", "true")))
            .andExpect(status().isOk());
        mvc.perform(get(ruta + "/" + id)).andExpect(status().isOk())
            .andExpect(jsonPath("$.titulo").value("Ensayo abierto"));
        mvc.perform(delete(ruta + "/" + id).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get(ruta + "/" + id)).andExpect(status().isNotFound());
    }
}
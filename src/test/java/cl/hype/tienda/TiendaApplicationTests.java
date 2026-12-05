package cl.hype.tienda;

import com.fasterxml.jackson.databind.*;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@org.springframework.test.context.ActiveProfiles("integrado")
@SpringBootTest
@AutoConfigureMockMvc
class TiendaApplicationTests {
    @Autowired MockMvc http;
    @Autowired ObjectMapper json;
    private static final String BASE = "/api/v1";

    MvcResult login(String correo, String password) throws Exception {
        return http.perform(post(BASE + "/auth/login").contentType("application/json")
            .content(json.writeValueAsBytes(Map.of("correo",correo,"password",password))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.usuario.hash").doesNotExist()).andReturn();
    }
    String bearer(MvcResult login) throws Exception {
        return "Bearer " + json.readTree(login.getResponse().getContentAsByteArray()).get("accessToken").asText();
    }
    Cookie cookie(MvcResult login) {
        return login.getResponse().getCookie("hype_refresh");
    }

    @Test void rotaLaSesionYRevocaElAccesoAlSalir() throws Exception {
        var acceso = login("vendedor@duocuc.cl","PruebaVen42");
        Cookie anterior = cookie(acceso);
        assertThat(anterior.isHttpOnly()).isTrue();
        assertThat(anterior.getPath()).isEqualTo("/api/v1/sesion");
        var renovado = http.perform(post(BASE+"/auth/renovar").header("X-Hype-Sesion","1").cookie(anterior))
            .andExpect(status().isOk()).andReturn();
        http.perform(post(BASE+"/auth/renovar").header("X-Hype-Sesion","1").cookie(anterior)).andExpect(status().isUnauthorized());
        http.perform(get(BASE+"/auth/me").header("Authorization",bearer(renovado)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.tipo").value("Vendedor"));
        http.perform(post(BASE+"/auth/salir").header("X-Hype-Sesion","1").cookie(cookie(renovado))).andExpect(status().isNoContent());
        http.perform(get(BASE+"/auth/me").header("Authorization",bearer(renovado))).andExpect(status().isUnauthorized());
    }

    @Test void aplicaRolesYCompletaElCrud() throws Exception {
        String ruta = BASE + "/categorias";
        String datos = "{\"nombre\":\"Ensayo\",\"descripcion\":\"Estudio\"}";
        String admin = bearer(login("admin@duocuc.cl","PruebaAdm42"));
        String vendedor = bearer(login("vendedor@duocuc.cl","PruebaVen42"));
        http.perform(get(BASE+"/ordenes")).andExpect(status().isUnauthorized());
        http.perform(get(BASE+"/ordenes").header("Authorization",vendedor)).andExpect(status().isOk());
        http.perform(get(BASE+"/usuarios").header("Authorization",vendedor)).andExpect(status().isForbidden());
        http.perform(post(ruta).header("Authorization",vendedor).contentType("application/json").content(datos)).andExpect(status().isForbidden());
        var alta = http.perform(post(ruta).header("Authorization",admin).contentType("application/json").content(datos))
            .andExpect(status().isCreated()).andReturn();
        String recurso = ruta + "/" + json.readTree(alta.getResponse().getContentAsByteArray()).get("id");
        http.perform(get(recurso)).andExpect(status().isOk());
        http.perform(put(recurso).header("Authorization",admin).contentType("application/json").content(datos.replace("Ensayo","Escena")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Escena"));
        http.perform(delete(recurso).header("Authorization",admin)).andExpect(status().isNoContent());
        http.perform(get(recurso)).andExpect(status().isNotFound());
        http.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(jsonPath("$.paths").exists());
    }

    @Test void restringeDevolucionesYCambiosDeDespachoAlAdministrador() throws Exception {
        String admin = bearer(login("admin@duocuc.cl", "PruebaAdm42"));
        String vendedor = bearer(login("vendedor@duocuc.cl", "PruebaVen42"));
        String registro = """
            {"run":"299999991","nombre":"Cliente","apellidos":"Prueba","correo":"roles-%s@example.cl",
             "password":"PruebaCli42","tipo":"Administrador"}
            """.formatted(UUID.randomUUID());
        http.perform(post(BASE + "/usuarios/registro").contentType("application/json").content(registro))
            .andExpect(status().isCreated());
        String correo = json.readTree(registro).get("correo").asText();
        String cliente = bearer(login(correo, "PruebaCli42"));
        String devolucion = BASE + "/ventas/999/devoluciones";
        String estado = "{\"estado\":\"Preparando\"}";
        http.perform(post(devolucion).header("Authorization", vendedor).contentType("application/json").content("{}"))
            .andExpect(status().isForbidden());
        http.perform(post(devolucion).header("Authorization", cliente).contentType("application/json").content("{}"))
            .andExpect(status().isForbidden());
        http.perform(post(devolucion).header("Authorization", admin).contentType("application/json").content("{}"))
            .andExpect(status().isNotFound());
        http.perform(patch(BASE + "/despachos/999/estado").header("Authorization", vendedor).contentType("application/json").content(estado))
            .andExpect(status().isForbidden());
        http.perform(patch(BASE + "/despachos/999/estado").header("Authorization", cliente).contentType("application/json").content(estado))
            .andExpect(status().isForbidden());
        http.perform(patch(BASE + "/despachos/999/estado").header("Authorization", admin).contentType("application/json").content(estado))
            .andExpect(status().isNotFound());
    }

    @Test void elRegistroPublicoCreaClienteYProtegeElPanel() throws Exception {
        String datos = """
            {"run":"212345670","nombre":"Ana","apellidos":"Soto","correo":"ana@gmail.com",
             "password":"PruebaCli42","tipo":"Administrador"}
            """;
        http.perform(post(BASE+"/usuarios/registro").contentType("application/json").content(datos))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.tipo").value("Cliente"));
        var acceso = login("ana@gmail.com","PruebaCli42");
        http.perform(get(BASE+"/ordenes").header("Authorization",bearer(acceso))).andExpect(status().isForbidden());
        http.perform(post(BASE+"/usuarios/registro").contentType("application/json").content(datos)).andExpect(status().isConflict());
    }

    JsonNode producto() throws Exception {
        var respuesta = http.perform(get(BASE+"/productos/101")).andExpect(status().isOk()).andReturn();
        return json.readTree(respuesta.getResponse().getContentAsByteArray());
    }

    @Test void compraUnaVezYRevierteStockSiFallaOtraLinea() throws Exception {
        int anterior = producto().get("stock").asInt();
        var compra = json.createObjectNode();
        compra.put("solicitud",UUID.randomUUID().toString()).put("cupon","HYPE10");
        compra.putObject("entrega").put("nombre","Ana").put("apellidos","Soto")
            .put("correo","ana@gmail.com").put("opcionEntrega","retiro");
        var items = compra.putArray("items");
        items.addObject().put("idProducto",101).put("cantidad",1).put("precio",1);
        for (int i=0; i<2; i++) {
            http.perform(post(BASE+"/ordenes").contentType("application/json").content(compra.toString()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(24990))
                .andExpect(jsonPath("$.items[0].precio").value(29990));
        }
        assertThat(producto().get("stock").asInt()).isEqualTo(anterior-1);
        compra.put("solicitud",UUID.randomUUID().toString());
        items.addObject().put("idProducto",101).put("cantidad",999);
        http.perform(post(BASE+"/ordenes").contentType("application/json").content(compra.toString())).andExpect(status().isConflict());
        assertThat(producto().get("stock").asInt()).isEqualTo(anterior-1);
    }

    @Test void dosReintentosSimultaneosAplicanUnaSolaReposicion() throws Exception {
        String admin = bearer(login("admin@duocuc.cl", "PruebaAdm42"));
        String ruta = BASE + "/inventario/102/movimientos";
        UUID solicitud = UUID.randomUUID();
        String cuerpo = json.writeValueAsString(Map.of("solicitud", solicitud, "tipo", "REPOSICION", "cantidad", 2));
        int antes = json.readTree(http.perform(get(BASE + "/productos/102")).andReturn()
            .getResponse().getContentAsByteArray()).get("stock").asInt();
        var inicio = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.Callable<Integer> intento = () -> {
            inicio.await();
            return http.perform(post(ruta).header("Authorization", admin).contentType("application/json").content(cuerpo))
                .andReturn().getResponse().getStatus();
        };
        try (var hilos = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var primero = hilos.submit(intento);
            var segundo = hilos.submit(intento);
            inicio.countDown();
            assertThat(primero.get()).isEqualTo(200);
            assertThat(segundo.get()).isEqualTo(200);
        }
        http.perform(get(BASE + "/inventario/102").header("Authorization", admin))
            .andExpect(jsonPath("$.stock").value(antes + 2));
        http.perform(get(ruta + "/" + solicitud).header("Authorization", admin))
            .andExpect(jsonPath("$.saldoPosterior").value(antes + 2));
    }

    @Test void controlaLasReposicionesYElSaldoDeUnaReserva() throws Exception {
        String admin = bearer(login("admin@duocuc.cl", "PruebaAdm42"));
        String vendedor = bearer(login("vendedor@duocuc.cl", "PruebaVen42"));
        String ruta = BASE + "/inventario/103/movimientos";
        UUID reserva = UUID.randomUUID();
        String cuerpo = json.writeValueAsString(Map.of("solicitud", reserva, "tipo", "RESERVA", "cantidad", 2));
        http.perform(post(ruta).header("Authorization", vendedor).contentType("application/json").content(cuerpo))
            .andExpect(status().isForbidden());
        http.perform(post(ruta).header("Authorization", admin).contentType("application/json").content(cuerpo))
            .andExpect(status().isOk());
        for (int cantidad : List.of(1, 2)) {
            String devolucion = json.writeValueAsString(Map.of("solicitud", UUID.randomUUID(), "tipo", "DEVOLUCION",
                "cantidad", cantidad, "referencia", reserva));
            http.perform(post(ruta).header("Authorization", admin).contentType("application/json").content(devolucion))
                .andExpect(status().is(cantidad == 1 ? 200 : 409));
        }
    }
}

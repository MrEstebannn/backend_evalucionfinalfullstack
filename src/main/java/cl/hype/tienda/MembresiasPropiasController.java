package cl.hype.tienda;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("membresias")
class MembresiasPropiasController {
    record Vigencia(String identificador, long plan, String nombre, Instant desde, Instant hasta, boolean activa) {}

    private final RestClient ventas;
    private final String clave;

    MembresiasPropiasController(@Value("${hype.ventas-url:http://127.0.0.1:8082}") String url,
                               @Value("${hype.clave-interna:}") String clave) {
        var tiempos = new SimpleClientHttpRequestFactory();
        tiempos.setConnectTimeout(Duration.ofSeconds(2));
        tiempos.setReadTimeout(Duration.ofSeconds(4));
        ventas = RestClient.builder().baseUrl(url).requestFactory(tiempos).build();
        this.clave = clave;
    }

    @GetMapping("/api/v1/membresias/propias")
    List<Vigencia> consultar(@AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil) {
        List<LecturaInternaVenta.PlanComprado> planes;
        try {
            planes = ventas.get().uri(uri -> uri.path("/interno/ventas/planes").queryParam("titular", perfil.getName()).build())
                .header("X-Hype-Servicio", clave).retrieve()
                .body(new ParameterizedTypeReference<List<LecturaInternaVenta.PlanComprado>>() {});
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Las vigencias no están disponibles temporalmente.", error);
        }
        if (planes == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        Instant ahora = Instant.now();
        return planes.stream().filter(plan -> "plan".equals(plan.tipo())).map(plan -> {
            Instant hasta = plan.fecha().plus(plan.dias(), ChronoUnit.DAYS);
            return new Vigencia(plan.orden() + ":" + plan.linea(), plan.plan(), plan.nombre(), plan.fecha(), hasta, ahora.isBefore(hasta));
        }).toList();
    }
}
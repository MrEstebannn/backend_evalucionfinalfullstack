package cl.hype.tienda;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

@Component
@Profile({"tienda", "integrado"})
class CatalogoAcademiaVenta {
    record Ficha(String nombre, String tituloItem, int precio, int cupos, int cupoMax, int dias, Integer reservasSemana) {}

    private final RestClient clases;
    private final RestClient planes;

    CatalogoAcademiaVenta(
        @Value("${hype.clases-url:http://127.0.0.1:8091}") String clasesUrl,
        @Value("${hype.membresias-url:http://127.0.0.1:8092}") String planesUrl) {
        clases = cliente(clasesUrl);
        planes = cliente(planesUrl);
    }

    Ficha obtener(String tipo, long id) {
        try {
            boolean clase = "clase".equals(tipo);
            var ficha = (clase ? clases : planes).get()
                .uri((clase ? "/api/v1/clases/" : "/api/v1/membresias/") + id).retrieve().body(Ficha.class);
            if (ficha == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
            return ficha;
        } catch (HttpClientErrorException.NotFound error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La oferta de academia ya no está disponible.");
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El catálogo de academia no está disponible.", error);
        }
    }

    private RestClient cliente(String origen) {
        var tiempos = new SimpleClientHttpRequestFactory();
        tiempos.setConnectTimeout(Duration.ofSeconds(2));
        tiempos.setReadTimeout(Duration.ofSeconds(3));
        return RestClient.builder().baseUrl(origen).requestFactory(tiempos).build();
    }
}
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
class ReservaCompraClase {
    private final RestClient cliente;
    private final String clave;

    ReservaCompraClase(@Value("${INSCRIPCIONES_URL:http://127.0.0.1:8093}") String url,
                       @Value("${hype.clave-interna:}") String clave) {
        var tiempos = new SimpleClientHttpRequestFactory();
        tiempos.setConnectTimeout(Duration.ofSeconds(2));
        tiempos.setReadTimeout(Duration.ofSeconds(5));
        cliente = RestClient.builder().baseUrl(url).requestFactory(tiempos).build();
        this.clave = clave;
    }

    void cancelar(long orden) {
        try {
            cliente.delete().uri("/api/v1/inscripciones/compra-interna/{orden}", orden)
                .header("X-Hype-Servicio", clave).retrieve().toBodilessEntity();
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo liberar el cupo. Reintenta la cancelación.", error);
        }
    }

    void reservar(Orden orden, long clase) {
        try {
            cliente.post().uri("/api/v1/inscripciones/compra-interna")
                .header("X-Hype-Servicio", clave)
                .body(new InscripcionesController.CompraDirecta(orden.solicitud, clase, orden.cliente.run, orden.id))
                .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.Conflict error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La clase está llena o ya tienes una inscripción activa.", error);
        } catch (HttpClientErrorException.NotFound error) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La clase ya no está disponible.", error);
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo confirmar el cupo. Reintenta la misma compra.", error);
        }
    }
}
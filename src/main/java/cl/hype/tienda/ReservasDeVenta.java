package cl.hype.tienda;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

interface ReservasDeVenta {
    record Linea(@Positive long productoId, @Min(1) @Max(100000) int cantidad) {}
    record Lote(@NotNull UUID solicitud, @NotEmpty @Size(max=100) List<@NotNull @Valid Linea> lineas) {}
    record Historico(@NotNull UUID solicitud, @NotNull java.time.Instant fecha, @NotEmpty @Size(max=100) List<@NotNull @Valid Linea> lineas) {}
    void reservar(Lote lote);
    void importarHistorico(Historico lote);
}

@Configuration
class ConexionInventario {
    @Bean @Profile("integrado")
    ReservasDeVenta reservaLocal(InventarioService inventario) {
        return new ReservasDeVenta() {
            public void reservar(Lote lote) { inventario.reservarCompra(lote); }
            public void importarHistorico(Historico lote) { inventario.importarHistorico(lote); }
        };
    }

    @Bean @Profile("tienda")
    ReservasDeVenta reservaRemota(@Value("${hype.inventario-url}") String url,
                                   @Value("${hype.clave-interna}") String clave) {
        var tiempos = new SimpleClientHttpRequestFactory();
        tiempos.setConnectTimeout(Duration.ofSeconds(2));
        tiempos.setReadTimeout(Duration.ofSeconds(6));
        var cliente = RestClient.builder().baseUrl(url).requestFactory(tiempos).build();
        return new ReservasDeVenta() {
          public void reservar(Lote lote) {
            try {
                cliente.post().uri("/interno/inventario/reservas").header("X-Hype-Servicio", clave)
                    .contentType(MediaType.APPLICATION_JSON).body(lote).retrieve().toBodilessEntity();
            } catch (HttpClientErrorException e) {
                if (e.getStatusCode().value() == 409 || e.getStatusCode().value() == 404)
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Stock insuficiente o producto no disponible");
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Inventario no disponible", e);
            } catch (RestClientException e) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Compra pendiente de confirmación. Reintenta con la misma solicitud.", e);
            }
          }
          public void importarHistorico(Historico lote) {
            try { cliente.post().uri("/interno/inventario/reservas-historicas").header("X-Hype-Servicio", clave)
                .contentType(MediaType.APPLICATION_JSON).body(lote).retrieve().toBodilessEntity(); }
            catch (RestClientException e) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Inventario no pudo reconstruir las boletas históricas",e); }
          }
        };
    }
}

@RestController
@Profile("inventario")
class ReservasInternasController {
    private final InventarioService stock;
    private final byte[] clave;

    ReservasInternasController(InventarioService stock, @Value("${hype.clave-interna}") String clave) {
        this.stock = stock;
        this.clave = clave.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/interno/inventario/reservas") @ResponseStatus(HttpStatus.NO_CONTENT)
    void reservar(@RequestHeader(value="X-Hype-Servicio", defaultValue="") String credencial,
                  @Valid @RequestBody ReservasDeVenta.Lote lote) {
        if (clave.length == 0 || !MessageDigest.isEqual(clave, credencial.getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        stock.reservarCompra(lote);
    }

    @PostMapping("/interno/inventario/reservas-historicas") @ResponseStatus(HttpStatus.NO_CONTENT)
    void importar(@RequestHeader(value="X-Hype-Servicio",defaultValue="") String credencial,@Valid @RequestBody ReservasDeVenta.Historico lote){
        if(clave.length==0||!MessageDigest.isEqual(clave,credencial.getBytes(StandardCharsets.UTF_8)))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        stock.importarHistorico(lote);
    }
}

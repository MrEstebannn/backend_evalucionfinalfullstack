package cl.hype.tienda;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("inscripciones")
@RequestMapping("/api/v1/inscripciones")
class InscripcionesController {
    record Entrada(@NotNull UUID solicitud, @Positive long clase) {}
    record Oferta(String nombre, int cupos) {}
    record CompraDirecta(@NotNull UUID solicitud, @Positive long clase, @NotBlank String titular, @Positive long orden) {}
    record Confirmacion(UUID solicitud, long clase, String nombreClase, String titular,
                        String derecho, Instant fecha, boolean cancelada) {
        Confirmacion(InscripcionAcademia dato) {
            this(dato.solicitud, dato.clase, dato.nombreClase, dato.titular, dato.derecho, dato.fecha, dato.cancelada);
        }
    }

    private final EntityManager datos;
    private final RestClient clases;
    private final RestClient ventas;
    private final String clave;

    InscripcionesController(EntityManager datos,
        @Value("${hype.clases-url:http://127.0.0.1:8091}") String clasesUrl,
        @Value("${hype.ventas-url:http://127.0.0.1:8082}") String ventasUrl,
        @Value("${hype.clave-interna:}") String clave) {
        this.datos = datos;
        this.clave = clave;
        clases = cliente(clasesUrl);
        ventas = cliente(ventasUrl);
    }

    @GetMapping("/propias")
    List<Confirmacion> propias(@AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil) {
        return datos.createQuery("select i from InscripcionAcademia i where i.titular = :run order by i.fecha desc", InscripcionAcademia.class)
            .setParameter("run", perfil.getName()).getResultList().stream().map(Confirmacion::new).toList();
    }

    @GetMapping("/gestion")
    List<Confirmacion> gestion() {
        return datos.createQuery("select i from InscripcionAcademia i order by i.fecha desc", InscripcionAcademia.class)
            .getResultList().stream().map(Confirmacion::new).toList();
    }

    @PostMapping("/propias")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Confirmacion reservar(@AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil, @Valid @RequestBody Entrada entrada) {
        bloquearCupos();
        String titular = perfil.getName();
        var previa = datos.find(InscripcionAcademia.class, entrada.solicitud());
        if (previa != null) {
            if (!previa.titular.equals(titular) || previa.clase != entrada.clase()) throw conflicto("Identificador ya utilizado.");
            return new Confirmacion(previa);
        }
        var existente = datos.createQuery("select i from InscripcionAcademia i where i.clase = :clase and i.titular = :run and i.cancelada = false",
                InscripcionAcademia.class).setParameter("clase", entrada.clase()).setParameter("run", titular).getResultList();
        if (!existente.isEmpty()) return new Confirmacion(existente.getFirst());

        var oferta = consultarOferta(entrada.clase());
        long ocupados = datos.createQuery("select count(i) from InscripcionAcademia i where i.clase = :clase and i.cancelada = false",
            Long.class).setParameter("clase", entrada.clase()).getSingleResult();
        if (ocupados >= oferta.cupos()) throw conflicto("La clase está llena.");
        var derecho = comprobarDerecho(titular, entrada.clase());
        var reserva = new InscripcionAcademia();
        reserva.solicitud = entrada.solicitud();
        reserva.clase = entrada.clase();
        reserva.nombreClase = oferta.nombre();
        reserva.titular = titular;
        reserva.derecho = derecho.orden() + ":" + derecho.linea();
        reserva.fecha = Instant.now();
        datos.persist(reserva);
        return new Confirmacion(reserva);
    }

    @PostMapping("/compra-interna")
    @Transactional
    Confirmacion reservarCompra(@RequestHeader(value = "X-Hype-Servicio", defaultValue = "") String credencial,
                                 @Valid @RequestBody CompraDirecta compra) {
        autorizarServicio(credencial);
        bloquearCupos();
        String derecho = compra.orden() + ":0";
        var anterior = datos.find(InscripcionAcademia.class, compra.solicitud());
        if (anterior != null) {
            if (anterior.clase != compra.clase() || !anterior.titular.equals(compra.titular()) || !anterior.derecho.equals(derecho)) {
                throw conflicto("Identificador de compra ya utilizado.");
            }
            return new Confirmacion(anterior);
        }
        var oferta = consultarOferta(compra.clase());
        var activas = datos.createQuery("select i from InscripcionAcademia i where i.clase = :clase and i.cancelada = false", InscripcionAcademia.class)
            .setParameter("clase", compra.clase()).getResultList();
        if (activas.size() >= oferta.cupos() || activas.stream().anyMatch(i -> i.titular.equals(compra.titular()))) {
            throw conflicto("La clase está llena o ya tienes una inscripción activa.");
        }
        var reserva = new InscripcionAcademia();
        reserva.solicitud = compra.solicitud();
        reserva.clase = compra.clase();
        reserva.nombreClase = oferta.nombre();
        reserva.titular = compra.titular();
        reserva.derecho = derecho;
        reserva.fecha = Instant.now();
        datos.persist(reserva);
        return new Confirmacion(reserva);
    }

    @DeleteMapping("/compra-interna/{orden}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void cancelarCompra(@RequestHeader(value = "X-Hype-Servicio", defaultValue = "") String credencial,
                        @PathVariable long orden) {
        autorizarServicio(credencial);
        bloquearCupos();
        datos.createQuery("update InscripcionAcademia i set i.cancelada = true where i.derecho = :derecho and i.cancelada = false")
            .setParameter("derecho", orden + ":0").executeUpdate();
    }

    @DeleteMapping("/propias/{solicitud}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void cancelar(@AuthenticationPrincipal OAuth2AuthenticatedPrincipal perfil, @PathVariable UUID solicitud) {
        bloquearCupos();
        var reserva = datos.find(InscripcionAcademia.class, solicitud);
        if (reserva == null || !reserva.titular.equals(perfil.getName())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        reserva.cancelada = true;
    }

    private void autorizarServicio(String credencial) {
        var caracteres = java.nio.charset.StandardCharsets.UTF_8;
        if (clave.isBlank() || !java.security.MessageDigest.isEqual(clave.getBytes(caracteres), credencial.getBytes(caracteres))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }

    private void bloquearCupos() {
        if (datos.find(ControlCupos.class, 1, LockModeType.PESSIMISTIC_WRITE) == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private Oferta consultarOferta(long id) {
        try {
            var oferta = clases.get().uri("/api/v1/clases/{id}", id).retrieve().body(Oferta.class);
            if (oferta != null) return oferta;
        } catch (HttpClientErrorException.NotFound error) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La clase no está publicada.");
        } catch (RestClientException error) {
            throw noDisponible(error);
        }
        throw noDisponible(null);
    }

    private LecturaInternaVenta.PlanComprado comprobarDerecho(String titular, long clase) {
        try {
            var compras = ventas.get().uri(uri -> uri.path("/interno/ventas/planes").queryParam("titular", titular).build())
                .header("X-Hype-Servicio", clave).retrieve()
                .body(new ParameterizedTypeReference<List<LecturaInternaVenta.PlanComprado>>() {});
            if (compras == null) throw noDisponible(null);
            Instant ahora = Instant.now();
            var compraClase = compras.stream().filter(c -> "clase".equals(c.tipo()) && c.plan() == clase).findFirst();
            if (compraClase.isPresent()) return compraClase.get();

            var planes = compras.stream().filter(c -> "plan".equals(c.tipo())
                && ahora.isBefore(c.fecha().plus(c.dias(), ChronoUnit.DAYS))).toList();
            if (planes.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Necesitas una compra de esta clase o una membresía vigente.");
            }
            var zona = java.time.ZoneId.of("America/Santiago");
            var lunes = ahora.atZone(zona).toLocalDate().with(java.time.DayOfWeek.MONDAY);
            var inicio = lunes.atStartOfDay(zona).toInstant();
            for (var plan : planes) {
                if (plan.reservasSemana() == 0) return plan;
                long usadas = datos.createQuery(
                    "select count(i) from InscripcionAcademia i where i.titular = :run and i.derecho = :derecho and i.fecha >= :inicio and i.cancelada = false",
                    Long.class).setParameter("run", titular).setParameter("derecho", plan.orden() + ":" + plan.linea())
                    .setParameter("inicio", inicio).getSingleResult();
                if (usadas < plan.reservasSemana()) return plan;
            }
            throw conflicto("Alcanzaste el límite de reservas de tu membresía para esta semana.");
        } catch (RestClientException error) {
            throw noDisponible(error);
        }
    }

    private ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }

    private ResponseStatusException noDisponible(Throwable causa) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se puede verificar el cupo o la compra en este momento.", causa);
    }

    private RestClient cliente(String origen) {
        var tiempos = new SimpleClientHttpRequestFactory();
        tiempos.setConnectTimeout(Duration.ofSeconds(2));
        tiempos.setReadTimeout(Duration.ofSeconds(3));
        return RestClient.builder().baseUrl(origen).requestFactory(tiempos).build();
    }
}

@Component
@Profile("inscripciones")
class SemillaControlCupos implements ApplicationRunner {
    private final EntityManager datos;

    SemillaControlCupos(EntityManager datos) {
        this.datos = datos;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (datos.find(ControlCupos.class, 1) != null) return;
        var control = new ControlCupos();
        control.id = 1;
        datos.persist(control);
    }
}
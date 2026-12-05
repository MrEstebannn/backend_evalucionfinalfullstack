package cl.hype.tienda;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OAuth2IntrospectionException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.*;

@Configuration
@Profile({"tienda", "cuentas", "categorias", "productos", "inventario", "cupones", "despachos", "devoluciones", "reportes", "publicaciones", "clases", "membresias", "inscripciones", "carritos"})
class SeguridadTienda {
    record Perfil(String run, String nombre, String apellidos, String correo, String tipo) {}

    @Bean OpaqueTokenIntrospector consultarIdentidad(@Value("${hype.identidad-url}") String origen) {
        var tiempos = new SimpleClientHttpRequestFactory();
        tiempos.setConnectTimeout(Duration.ofSeconds(2));
        tiempos.setReadTimeout(Duration.ofSeconds(4));
        var cliente = RestClient.builder().baseUrl(origen).requestFactory(tiempos).build();
        return token -> {
            Perfil perfil;
            try {
                perfil = cliente.get().uri("/api/v1/auth/me").headers(h -> h.setBearerAuth(token))
                    .retrieve().body(Perfil.class);
            } catch (HttpClientErrorException.Unauthorized e) {
                throw new BadOpaqueTokenException("Sesión vencida o revocada");
            } catch (RestClientException e) {
                throw new OAuth2IntrospectionException("Identidad no disponible", e);
            }
            if (perfil == null) throw new OAuth2IntrospectionException("Identidad devolvió una respuesta vacía");
            return new DefaultOAuth2AuthenticatedPrincipal(perfil.run(),
                Map.of("nombre", perfil.nombre(), "apellidos", perfil.apellidos(), "correo", perfil.correo()),
                List.of(new SimpleGrantedAuthority("ROLE_" + perfil.tipo())));
        };
    }

    @Bean SecurityFilterChain tienda(HttpSecurity http, OpaqueTokenIntrospector identidad) throws Exception {
        return ReglasAcceso.aplicar(http)
            .oauth2ResourceServer(s -> s.opaqueToken(t -> t.introspector(identidad))).build();
    }
}

package cl.hype.tienda;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

@Configuration
class Seguridad {
    @Bean PasswordEncoder passwords() { return new BCryptPasswordEncoder(); }
    @Bean SecretKey claveJwt() throws Exception {
        var generador = KeyGenerator.getInstance("HmacSHA256");
        generador.init(256);
        return generador.generateKey();
    }
    @Bean JwtEncoder encoder(SecretKey clave) { return new NimbusJwtEncoder(new ImmutableSecret<>(clave)); }
    @Bean JwtDecoder decoder(SecretKey clave) {
        var decoder = NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("hype-academic"));
        return decoder;
    }

    @Bean SecurityFilterChain filtros(HttpSecurity http, Sesiones sesiones) throws Exception {
        String api = "/api/v1";
        return http.csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(r -> r
                .requestMatchers("/error", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                .requestMatchers(HttpMethod.POST, api+"/auth/login", api+"/auth/registro", api+"/auth/renovar", api+"/auth/salir").permitAll()
                .requestMatchers(HttpMethod.GET, api+"/auth/me").authenticated()
                .requestMatchers(HttpMethod.GET, api+"/productos/**", api+"/categorias/**").permitAll()
                .requestMatchers(HttpMethod.GET, api+"/ordenes/**").hasAnyRole("Administrador","Vendedor")
                .requestMatchers(HttpMethod.POST, api+"/ordenes").access(new org.springframework.security.web.access.expression.WebExpressionAuthorizationManager("isAnonymous() or hasAnyRole('Cliente','Administrador')"))
                .requestMatchers(api+"/**").hasRole("Administrador").anyRequest().denyAll())
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwt -> {
                Sesion s = sesiones.findById(jwt.getClaimAsString("sid"))
                    .filter(v -> v.vence.isAfter(Instant.now()) && v.usuario.run.equals(jwt.getSubject()))
                    .orElseThrow(() -> new OAuth2AuthenticationException("invalid_token"));
                var usuario = s.usuario;
                var roles = List.of(new SimpleGrantedAuthority("ROLE_" + usuario.tipo));
                var perfil = new DefaultOAuth2AuthenticatedPrincipal(usuario.run,
                    Map.of("nombre", usuario.nombre, "apellidos", usuario.apellidos, "correo", usuario.correo), roles);
                return UsernamePasswordAuthenticationToken.authenticated(perfil, null, roles);
            }))).build();
    }
}


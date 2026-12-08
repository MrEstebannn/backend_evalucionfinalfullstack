package cl.hype.tienda;

import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

final class ReglasAcceso {
    private ReglasAcceso() {}

    static HttpSecurity aplicar(HttpSecurity http) throws Exception {
        String api = "/api/v1";
        return http.csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(r -> r
                .requestMatchers("/error", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/interno/inventario/reservas").permitAll()
                .requestMatchers(HttpMethod.POST, "/interno/inventario/reservas-historicas").permitAll()
                .requestMatchers(HttpMethod.POST, "/interno/inventario/*/movimientos").permitAll()
                .requestMatchers(HttpMethod.GET, "/interno/ventas/*").permitAll()
                .requestMatchers(HttpMethod.POST, "/interno/despachos").permitAll()
                .requestMatchers(HttpMethod.POST, api+"/auth/login", api+"/usuarios/registro", api+"/auth/renovar", api+"/auth/salir").permitAll()
                .requestMatchers(HttpMethod.GET, api+"/auth/me").authenticated()
                .requestMatchers(HttpMethod.GET, api+"/productos/**", api+"/categorias/**").permitAll()
                .requestMatchers(HttpMethod.GET, api+"/inventario/*").hasAnyRole("Administrador","Vendedor")
                .requestMatchers(HttpMethod.GET, api+"/ordenes/**").hasAnyRole("Administrador","Vendedor")
                .requestMatchers(HttpMethod.POST, api+"/ordenes").access(new org.springframework.security.web.access.expression.WebExpressionAuthorizationManager("isAnonymous() or hasAnyRole('Cliente','Administrador')"))
                .requestMatchers(HttpMethod.POST, api+"/cupones/validaciones", api+"/despachos/validaciones").permitAll()
                .requestMatchers(HttpMethod.GET, api+"/despachos/modalidades").permitAll()
                .requestMatchers(HttpMethod.GET, api+"/despachos").hasAnyRole("Administrador","Vendedor")
                .requestMatchers(HttpMethod.PATCH, api+"/despachos/*/estado").hasRole("Administrador")
                .requestMatchers(HttpMethod.GET, api+"/devoluciones").hasAnyRole("Administrador","Vendedor","Cliente")
                .requestMatchers(HttpMethod.POST, api+"/ventas/*/devoluciones").hasRole("Administrador")
                .requestMatchers(HttpMethod.GET, api+"/reportes/**").hasRole("Administrador")
                .requestMatchers(HttpMethod.POST, api+"/reportes/**").hasRole("Administrador")
                .requestMatchers(HttpMethod.GET, api+"/cupones/**", api+"/despachos/**").hasRole("Administrador")
                .requestMatchers(api+"/cupones/**", api+"/despachos/**").hasRole("Administrador")
                .requestMatchers(HttpMethod.POST, api+"/inscripciones/compra-interna").permitAll()
                .requestMatchers(HttpMethod.DELETE, api+"/inscripciones/compra-interna/*").permitAll()
                .requestMatchers(api+"/inscripciones/propias", api+"/inscripciones/propias/*").hasRole("Cliente")
                .requestMatchers(api+"/carritos/propio", api+"/carritos/propio/**").hasRole("Cliente")
                .requestMatchers(HttpMethod.GET, api+"/clases/gestion").hasRole("Administrador")
                .requestMatchers(HttpMethod.GET, api+"/clases/**").permitAll()
                .requestMatchers(HttpMethod.GET, api+"/membresias/gestion").hasRole("Administrador")
                .requestMatchers(HttpMethod.GET, api+"/membresias/propias").hasRole("Cliente")
                .requestMatchers(HttpMethod.GET, api+"/membresias/**").permitAll()
                .requestMatchers(HttpMethod.GET, api+"/publicaciones/gestion").hasRole("Administrador")
                .requestMatchers(HttpMethod.GET, api+"/publicaciones/**").permitAll()
                .requestMatchers(api+"/**").hasRole("Administrador").anyRequest().denyAll());
    }
}

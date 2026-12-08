package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController
@Profile({"identidad", "integrado"})
@RequestMapping("/api/v1/auth")
class AuthController {
    private final Usuarios repositorio;
    private final AuthService auth;
    private final boolean segura;
    private final String rutaCookie;
    AuthController(Usuarios repositorio, AuthService auth, @Value("${hype.cookie-secure}") boolean segura,
                   @Value("${hype.cookie-path:/api/v1/sesion}") String rutaCookie) {
        this.repositorio = repositorio;

        this.auth = auth;
        this.segura = segura;
        this.rutaCookie = rutaCookie;
    }
    record Login(@NotBlank @Email @jakarta.validation.constraints.Pattern(regexp = CorreoInstitucional.PATRON, message = CorreoInstitucional.MENSAJE) String correo, @NotBlank @Size(min = 4, max = 10) String password) {}
    record Acceso(String accessToken, Usuario usuario) {}

    @PostMapping(value="/login", consumes="application/json")
    ResponseEntity<Acceso> ingresar(@Valid @RequestBody Login datos) {
        return respuesta(auth.ingresar(datos.correo(), datos.password()));
    }

    @PostMapping(value="/renovar", headers="X-Hype-Sesion=1")
    ResponseEntity<Acceso> renovar(@CookieValue(name="hype_refresh", defaultValue="") String token) {
        return respuesta(auth.renovar(token));
    }

    @PostMapping(value="/salir", headers="X-Hype-Sesion=1")
    ResponseEntity<Void> salir(@CookieValue(name="hype_refresh", defaultValue="") String token) {
        auth.salir(token);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", 0)).build();
    }

    @GetMapping("/me") Usuario perfil(Principal actor) { return repositorio.findById(actor.getName()).orElseThrow(); }

    private ResponseEntity<Acceso> respuesta(AuthService.Tokens tokens) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .header(HttpHeaders.SET_COOKIE, cookie(tokens.renovacion(), 28800))
            .body(new Acceso(tokens.accessToken(), tokens.usuario()));
    }

    private String cookie(String valor, int edad) {
        return ResponseCookie.from("hype_refresh", valor).httpOnly(true).secure(segura).sameSite("Strict")
            .path(rutaCookie).maxAge(edad).build().toString();
    }
}

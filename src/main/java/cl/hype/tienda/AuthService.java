package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Service
@Profile({"identidad", "integrado"})
@Transactional
class AuthService {
    private final Usuarios usuarios;
    private final Sesiones sesiones;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final SecureRandom random = new SecureRandom();

    AuthService(Usuarios usuarios, Sesiones sesiones, PasswordEncoder passwords, JwtEncoder encoder) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.passwords = passwords;
        this.encoder = encoder;
    }

    record Tokens(String accessToken, Usuario usuario, String renovacion) {}

    Tokens ingresar(String correo, String password) {
        Usuario u = usuarios.findByCorreoIgnoreCase(correo.trim()).filter(v -> passwords.matches(password, v.hash))
            .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Correo o contraseña incorrectos"));
        Sesion s = new Sesion();
        s.id = UUID.randomUUID().toString();
        s.usuario = u;
        s.vence = Instant.now().plus(Duration.ofHours(8));
        return emitir(s);
    }

    Tokens renovar(String cookie) {
        Sesion s = sesiones.bloquear(huella(cookie)).filter(v -> v.vence.isAfter(Instant.now()))
            .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "La sesión ha vencido"));
        return emitir(s);
    }

    void salir(String cookie) { sesiones.bloquear(huella(cookie)).ifPresent(sesiones::delete); }

    private Tokens emitir(Sesion s) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        s.huella = huella(token);
        sesiones.save(s);
        Instant ahora = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("hype-academic").subject(s.usuario.run)
            .issuedAt(ahora).expiresAt(ahora.plusSeconds(300)).claim("sid", s.id).build();
        var cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        return new Tokens(encoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue(), s.usuario, token);
    }

    private String huella(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}

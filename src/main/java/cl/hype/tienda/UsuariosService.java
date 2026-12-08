package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import jakarta.validation.constraints.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@Profile({"cuentas", "integrado"})
@Transactional
class UsuariosService {
    private final Usuarios usuarios;
    private final jakarta.persistence.EntityManager entidades;
    private final PasswordEncoder passwords;
    UsuariosService(Usuarios usuarios, PasswordEncoder passwords, jakarta.persistence.EntityManager entidades) {
        this.entidades = entidades;
        this.usuarios = usuarios;
        this.passwords = passwords;
    }

    record Datos(@NotBlank @Pattern(regexp="[0-9]{8}[0-9Kk]") String run,
                 @NotBlank @Size(max=50) String nombre, @NotBlank @Size(max=100) String apellidos,
                 @NotBlank @Email @jakarta.validation.constraints.Pattern(regexp = CorreoInstitucional.PATRON, message = CorreoInstitucional.MENSAJE) @Size(max=100) String correo, @Size(max=10) String password,
                 @Pattern(regexp="Administrador|Vendedor|Cliente") String tipo,
                 String region, String comuna, @Size(max=300) String direccion, String fechaNacimiento) {}

    Usuario crear(Datos d, String rol) {
        String run = d.run().toUpperCase();
        if (usuarios.existsById(run)) throw new ResponseStatusException(CONFLICT, "El RUN ya está registrado");
        if (d.password() == null || d.password().isBlank() || d.password().length() < 4 ||
            d.password().length() > 10)
            throw new ResponseStatusException(BAD_REQUEST, "Contraseña inválida");
        Usuario u = new Usuario();
        u.run = run;
        u.hash = passwords.encode(d.password());
        asignar(u, d, rol);
        entidades.persist(u);
        return u;
    }

    Usuario guardar(Usuario u, Datos d, String rol) {
        if (d.password() != null && !d.password().isBlank()) {
            if (d.password().length() < 4 || d.password().length() > 10) {
                throw new ResponseStatusException(BAD_REQUEST, "La contraseña debe tener entre 4 y 10 caracteres.");
            }
            u.hash = passwords.encode(d.password());
        }
        asignar(u, d, rol);
        return usuarios.save(u);
    }

    private void asignar(Usuario u, Datos d, String rol) {
        u.nombre = d.nombre().trim();
        u.apellidos = d.apellidos().trim();
        u.correo = d.correo().trim().toLowerCase(java.util.Locale.ROOT);
        u.tipo = rol == null ? "Cliente" : rol;
        u.region = d.region();
        u.comuna = d.comuna();
        u.direccion = d.direccion();
        u.fechaNacimiento = d.fechaNacimiento();
    }
}

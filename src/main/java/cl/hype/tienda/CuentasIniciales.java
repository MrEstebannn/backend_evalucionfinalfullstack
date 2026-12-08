package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.stereotype.Component;

@Component
@Profile({"cuentas", "integrado"})
class CuentasIniciales implements ApplicationRunner {
    private final Usuarios usuarios;
    private final UsuariosService servicio;
    private final org.springframework.security.crypto.password.PasswordEncoder passwords;
    private final String admin;
    private final String vendedor;
    CuentasIniciales(Usuarios usuarios, UsuariosService servicio, org.springframework.security.crypto.password.PasswordEncoder passwords, @Value("${hype.admin-password}") String admin,
                     @Value("${hype.seller-password}") String vendedor) {
        this.usuarios = usuarios;
        this.passwords = passwords;

        this.servicio = servicio;
        this.admin = admin;
        this.vendedor = vendedor;
    }
    public void run(ApplicationArguments args) {
        crear("176543210", "Administrador", "admin@duoc.cl", admin);
        crear("182345678", "Vendedor", "vendedor@duoc.cl", vendedor);
    }
    private void crear(String run, String tipo, String correo, String clave) {
        String vigente = clave.substring(0, Math.min(10, clave.length()));
        var existente = usuarios.findById(run);
        if (existente.isPresent()) {
            var cuenta = existente.get();
            if (cuenta.correo.equalsIgnoreCase(correo.replace("@duoc.cl", "@duocuc.cl")) && usuarios.findByCorreoIgnoreCase(correo).isEmpty()) {
                cuenta.correo = correo;
            }
            if (clave.length() > 10 && passwords.matches(clave, cuenta.hash)) {
                cuenta.hash = passwords.encode(vigente);
            }
            usuarios.save(cuenta);
            return;
        }
        if (clave.isBlank()) return;
        servicio.crear(new UsuariosService.Datos(run, tipo, "Hype", correo, vigente, tipo,
            "Región Metropolitana de Santiago", "Santiago", "", ""), tipo);
    }
}

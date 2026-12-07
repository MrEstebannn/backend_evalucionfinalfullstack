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
    private final String admin;
    private final String vendedor;
    CuentasIniciales(Usuarios usuarios, UsuariosService servicio, @Value("${hype.admin-password}") String admin,
                     @Value("${hype.seller-password}") String vendedor) {
        this.usuarios = usuarios;

        this.servicio = servicio;
        this.admin = admin;
        this.vendedor = vendedor;
    }
    public void run(ApplicationArguments args) {
        crear("176543210", "Administrador", "admin@duoc.cl", admin);
        crear("182345678", "Vendedor", "vendedor@duoc.cl", vendedor);
    }
    private void crear(String run, String tipo, String correo, String clave) {
        var existente = usuarios.findById(run);
        if (existente.isPresent()) {
            var cuenta = existente.get();
            if (cuenta.correo.equalsIgnoreCase(correo.replace("@duoc.cl", "@duocuc.cl")) && usuarios.findByCorreoIgnoreCase(correo).isEmpty()) {
                cuenta.correo = correo;
                usuarios.save(cuenta);
            }
            return;
        }
        if (clave.isBlank()) return;
        servicio.crear(new UsuariosService.Datos(run, tipo, "Hype", correo, clave, tipo,
            "Región Metropolitana de Santiago", "Santiago", "", ""), tipo);
    }
}

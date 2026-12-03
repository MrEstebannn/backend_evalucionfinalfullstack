package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.stereotype.Component;

@Component
@Profile({"identidad", "integrado"})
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
        crear("176543210", "Administrador", "admin@duocuc.cl", admin);
        crear("182345678", "Vendedor", "vendedor@duocuc.cl", vendedor);
    }
    private void crear(String run, String tipo, String correo, String clave) {
        if (clave.isBlank() || usuarios.existsById(run)) return;
        servicio.crear(new UsuariosService.Datos(run, tipo, "Hype", correo, clave, tipo,
            "Región Metropolitana de Santiago", "Santiago", "", ""), tipo);
    }
}

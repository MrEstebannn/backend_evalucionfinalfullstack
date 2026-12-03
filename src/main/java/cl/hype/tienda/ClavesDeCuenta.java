package cl.hype.tienda;

import org.springframework.context.annotation.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@Profile({"identidad", "cuentas", "integrado"})
class ClavesDeCuenta {
    @Bean PasswordEncoder passwords() { return new BCryptPasswordEncoder(); }
}

package cl.hype.tienda;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
public class Usuario {
    @Id public String run;
    public String nombre;
    public String apellidos;
    @Column(unique=true, nullable=false) public String correo;
    public String tipo;
    public String region;
    public String comuna;
    @Column(length=300) public String direccion;
    public String fechaNacimiento;
    @JsonIgnore public String hash;
}
@org.springframework.context.annotation.Profile({"identidad", "cuentas", "integrado"})
interface Usuarios extends JpaRepository<Usuario,String> {
    Optional<Usuario> findByCorreoIgnoreCase(String correo);
}

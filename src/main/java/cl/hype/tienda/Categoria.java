package cl.hype.tienda;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;

@Entity
public class Categoria {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false, unique = true) @NotBlank @Size(min = 2, max = 40)
    public String nombre;
    @Size(max = 200)
    public String descripcion;
}

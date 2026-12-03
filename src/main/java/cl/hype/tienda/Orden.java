package cl.hype.tienda;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
public class Orden {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(unique=true, nullable=false) @JsonIgnore public UUID solicitud;
    public Instant fecha;
    public String estado;
    public long subtotal;
    public long descuento;
    public long envio;
    public long total;
    @ManyToOne @JsonIgnore
    @org.hibernate.annotations.OnDelete(action=org.hibernate.annotations.OnDeleteAction.SET_NULL)
    public Usuario usuario;
    @Embedded public Comprador cliente;
    @ElementCollection(fetch=FetchType.EAGER) @OrderColumn public List<Linea> items = new ArrayList<>();
    public String getNumero() { return String.format("%08d", id); }

    @Embeddable public static class Comprador {
        public String run;
        public String nombre;
        public String correo;
        @Embedded public Despacho entrega;
    }
    @Embeddable public static class Despacho {
        public String opcionEntrega;
        public String calle;
        public String depto;
        public String region;
        public String comuna;
        public String indicaciones;
        @Column(name="receptor") public String nombre;
        public String apellidos;
        @Column(name="correo_entrega") public String correo;
    }
    @Embeddable public static class Linea {
        public String nombre;
        public Long idProducto;
        public int precio;
        public int cantidad;
    }
}
interface Ordenes extends JpaRepository<Orden,Long> {
    Optional<Orden> findBySolicitud(UUID solicitud);
}

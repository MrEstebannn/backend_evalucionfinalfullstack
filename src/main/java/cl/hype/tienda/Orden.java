package cl.hype.tienda;

import java.math.BigDecimal;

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
    @JsonIgnore public String motivoRechazo;
    @Column(precision = 18, scale = 2) public BigDecimal subtotal = BigDecimal.ZERO;
    public long descuento;
    public long envio;
    @Column(precision = 18, scale = 2) public BigDecimal total = BigDecimal.ZERO;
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
        public String tipoAcademia;
        public Long idAcademia;
        public Integer diasAcademia;
        public Integer reservasSemanaAcademia;
        @Column(precision = 12, scale = 2) public BigDecimal precio;
        public int cantidad;
    }
}
@org.springframework.context.annotation.Profile({"tienda", "integrado"})
interface Ordenes extends JpaRepository<Orden,Long> {
    @org.springframework.data.jpa.repository.Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from Orden o where o.id = :id")
    Optional<Orden> bloquear(long id);
    List<Orden> findByEstadoIn(Collection<String> estados);
    List<Orden> findByClienteRunAndEstadoOrderByFechaDesc(String run, String estado);
    List<Orden> findTop20ByEstadoOrderById(String estado);
    Optional<Orden> findBySolicitud(UUID solicitud);
}

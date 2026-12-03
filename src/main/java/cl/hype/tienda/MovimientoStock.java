package cl.hype.tienda;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"producto_id", "solicitud"}))
class MovimientoStock {
    enum Tipo { RESERVA, LIBERACION, DEVOLUCION, REPOSICION }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "producto_id", nullable = false) public Long productoId;
    @Column(nullable = false) public UUID solicitud;
    public UUID referencia;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public Tipo tipo;
    public int cantidad;
    public Integer saldoPosterior;
    public Instant fecha;
}

@Profile({"inventario", "tienda", "integrado"})
interface MovimientosStock extends JpaRepository<MovimientoStock, Long> {
    Optional<MovimientoStock> findByProductoIdAndSolicitud(long productoId, UUID solicitud);

    @Query("select coalesce(sum(m.cantidad), 0) from MovimientoStock m where m.productoId = :productoId and m.referencia = :reserva")
    long cantidadReintegrada(long productoId, UUID reserva);
}

package cl.hype.tienda;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;

@Entity
@Table(name = "academia_inscripciones")
class InscripcionAcademia {
    @Id
    UUID solicitud;

    @Column(nullable = false)
    long clase;

    @Column(nullable = false)
    String nombreClase;

    @Column(nullable = false)
    String titular;

    @Column(nullable = false)
    String derecho;

    @Column(nullable = false)
    Instant fecha;

    boolean cancelada;
}

@Entity
@Table(name = "academia_control_cupos")
class ControlCupos {
    @Id
    int id;
}
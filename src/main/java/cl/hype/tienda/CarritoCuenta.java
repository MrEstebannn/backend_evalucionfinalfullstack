package cl.hype.tienda;

import jakarta.persistence.*;

@Entity
@Table(name = "carritos_cuenta")
class CarritoCuenta {
    @Id
    String titular;

    @Lob
    @Column(nullable = false, length = 1000000)
    String contenido;

    @Version
    long revision;
}
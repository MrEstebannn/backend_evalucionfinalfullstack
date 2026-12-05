package cl.hype.tienda;

import jakarta.persistence.*;

@Entity
@Table(name = "academia_publicaciones")
class Publicacion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, length = 160)
    String titulo;

    @Column(nullable = false, length = 500)
    String resumen;

    @Column(nullable = false, length = 1000)
    String imagen;

    @Lob @Column(nullable = false, length = 1000000)
    String texto;

    @Column(nullable = false)
    boolean publicada;
}
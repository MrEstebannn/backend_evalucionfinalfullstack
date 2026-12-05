package cl.hype.tienda;

import jakarta.persistence.*;

@Entity
@Table(name = "academia_clases")
class ClaseDanza {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(length = 120)
    String nombre;

    @Column(length = 80)
    String estilo;

    @Column(length = 500)
    String imagen;

    @Column(nullable = false)
    int duracion;

    @Column(nullable = false)
    int cupos;

    @Column(nullable = false)
    int precio;

    @Column(length = 7)
    String color;

    @Column(length = 120)
    String horario;

    boolean publicada;

    void actualizar(ClasesController.Entrada entrada) {
        nombre = entrada.nombre();
        estilo = entrada.estilo();
        imagen = entrada.imagen();
        duracion = entrada.duracion();
        cupos = entrada.cupos();
        precio = entrada.precio();
        color = entrada.color();
        horario = entrada.horario();
        publicada = entrada.publicada();
    }
}
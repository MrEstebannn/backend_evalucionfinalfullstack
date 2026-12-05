package cl.hype.tienda;

import jakarta.persistence.*;

@Entity
@Table(name = "academia_membresias")
class PlanAcademia {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(length = 120)
    String nombre;

    @Column(length = 500)
    String descripcion;

    @Column(nullable = false)
    int precio;

    @Column(length = 40)
    String unidad;

    @Column(length = 7)
    String color;

    @Column(nullable = false)
    int cupoMax;

    @Column(length = 120)
    String tituloItem;

    @Column(nullable = false)
    int dias;

    boolean publicada;

    void actualizar(MembresiasController.Entrada entrada) {
        nombre = entrada.nombre();
        descripcion = entrada.descripcion();
        precio = entrada.precio();
        unidad = entrada.unidad();
        color = entrada.color();
        cupoMax = entrada.cupoMax();
        tituloItem = entrada.tituloItem();
        dias = entrada.dias();
        publicada = entrada.publicada();
    }
}
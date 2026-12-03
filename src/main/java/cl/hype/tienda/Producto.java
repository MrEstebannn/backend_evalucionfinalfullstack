package cl.hype.tienda;

import com.fasterxml.jackson.annotation.*;
import jakarta.persistence.*;
import java.util.*;

@Entity
public class Producto {
    @Id @GeneratedValue(strategy = GenerationType.AUTO, generator = "productos_seq")
    @SequenceGenerator(name = "productos_seq", initialValue = 101, allocationSize = 1)
    public Long id;
    @Version public long version;
    @Column(nullable = false, unique = true)
    public String codigo;
    public String nombre;
    @ManyToOne(optional = false) @JsonIgnore
    public Categoria grupo;
    public int precio;
    public Integer precioOferta;
    public int descuento;
    public int stock;
    public int stockCritico;
    public String imagen;
    @Column(name = "descripcion", length = 500)
    public String desc;
    @ElementCollection(fetch = FetchType.EAGER) @OrderColumn
    public List<String> tallas = new ArrayList<>();

    public String getCategoria() { return grupo.nombre; }

    public int precioFinal() {
        if (precioOferta != null && precioOferta > 0 && precioOferta < precio) return precioOferta;
        return Math.round(precio * (100 - descuento) / 100f);
    }
}

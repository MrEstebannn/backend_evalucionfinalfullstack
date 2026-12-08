package cl.hype.tienda;

import java.math.BigDecimal;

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
    @Column(precision = 12, scale = 2) public BigDecimal precio;
    @Column(precision = 12, scale = 2) public BigDecimal precioOferta;
    public int descuento;
    public int stock;
    public int stockCritico;
    public String imagen;
    @Column(name = "descripcion", length = 500)
    public String desc;
    @ElementCollection(fetch = FetchType.EAGER) @OrderColumn
    public List<String> tallas = new ArrayList<>();

    public String getCategoria() { return grupo.nombre; }


}

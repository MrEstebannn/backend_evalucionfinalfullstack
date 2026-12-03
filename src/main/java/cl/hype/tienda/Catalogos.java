package cl.hype.tienda;

import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.util.Optional;

@org.springframework.context.annotation.Profile({"categorias", "productos", "integrado"})
interface Categorias extends JpaRepository<Categoria, Long> {
    Optional<Categoria> findByNombreIgnoreCase(String nombre);
}

@org.springframework.context.annotation.Profile({"tienda", "productos", "inventario", "integrado"})
interface Productos extends JpaRepository<Producto, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id = :id")
    Optional<Producto> bloquear(long id);
}

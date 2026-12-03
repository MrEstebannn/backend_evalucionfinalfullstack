package cl.hype.tienda;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;

@Entity
class Sesion {
    @Id public String id;
    @ManyToOne(optional=false) @org.hibernate.annotations.OnDelete(action=org.hibernate.annotations.OnDeleteAction.CASCADE)
    public Usuario usuario;
    @Column(unique=true, length=64) public String huella;
    public Instant vence;
}
@org.springframework.context.annotation.Profile({"identidad", "integrado"})
interface Sesiones extends JpaRepository<Sesion,String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sesion s where s.huella = :huella")
    Optional<Sesion> bloquear(String huella);
}

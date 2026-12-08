package cl.hype.tienda;

import java.math.BigDecimal;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Entity @Table(uniqueConstraints=@UniqueConstraint(columnNames="codigo"))
class Cupon {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false,unique=true,length=40) public String codigo;
    @Column(nullable=false) public long descuento;
    @Column(nullable=false) public boolean activo=true;
    public LocalDate vence;
}
@Profile("cupones") interface Cupones extends JpaRepository<Cupon,Long> { Optional<Cupon> findByCodigoIgnoreCase(String codigo); }

@Component @Profile("cupones")
class SemillaCupones implements org.springframework.boot.ApplicationRunner {
    private final Cupones repo;
    private final EntityManager datos;
    SemillaCupones(Cupones repo, EntityManager datos) {
        this.repo = repo;
        this.datos = datos;
    }
    @org.springframework.transaction.annotation.Transactional
    public void run(org.springframework.boot.ApplicationArguments args){
        if (datos.find(Instalacion.class, "cupones") != null) return;
        if (repo.count() == 0) {
            seed("HYPE10",5000,true,LocalDate.of(2030,12,31));
            seed("DESCUENTO10",5000,true,LocalDate.of(2030,12,31));
            seed("SEPTIEMBRE10",5000,true,LocalDate.of(2030,12,31));
            seed("VENCIDO",5000,true,LocalDate.of(2020,1,1));
            seed("INACTIVO",5000,false,LocalDate.of(2030,12,31));
        }
        var marca = new Instalacion();
        marca.nombre = "cupones";
        datos.persist(marca);
    }
    private void seed(String codigo,long descuento,boolean activo,LocalDate vence){if(repo.findByCodigoIgnoreCase(codigo).isEmpty()){var c=new Cupon();c.codigo=codigo;c.descuento=descuento;c.activo=activo;c.vence=vence;repo.save(c);}}
}

@RestController @Profile("cupones") @RequestMapping("/api/v1/cupones")
class CuponesController {
    record Datos(@NotBlank @Size(max=40) String codigo,@Positive long descuento,boolean activo,LocalDate vence){}
    record Validacion(@NotBlank String codigo,@NotNull @PositiveOrZero BigDecimal subtotal){}
    record Resultado(boolean valido,long descuento,String motivo){}
    private final Cupones repo;
    CuponesController(Cupones repo){this.repo=repo;}
    @GetMapping List<Cupon> listar(){return repo.findAll();}
    @GetMapping("/{id}") Cupon obtener(@PathVariable long id){return repo.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) Cupon crear(@Valid @RequestBody Datos d){var c=new Cupon();copiar(c,d);return repo.save(c);}
    @PutMapping("/{id}") Cupon editar(@PathVariable long id,@Valid @RequestBody Datos d){var c=obtener(id);copiar(c,d);return repo.save(c);}
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) void borrar(@PathVariable long id){repo.delete(obtener(id));}
    @PostMapping("/validaciones") Resultado validar(@Valid @RequestBody Validacion v){
        var c=repo.findByCodigoIgnoreCase(v.codigo().trim()).orElse(null);
        if(c==null)return new Resultado(false,0,"Cupón inexistente");
        if(!c.activo)return new Resultado(false,0,"Cupón inactivo");
        if(c.vence!=null&&c.vence.isBefore(LocalDate.now()))return new Resultado(false,0,"Cupón vencido");
        if(v.subtotal().compareTo(BigDecimal.valueOf(c.descuento)) < 0)return new Resultado(false,0,"El subtotal debe cubrir el descuento");
        return new Resultado(true,c.descuento,"Cupón aplicado");
    }
    private void copiar(Cupon c,Datos d){c.codigo=d.codigo().trim().toUpperCase(Locale.ROOT);c.descuento=d.descuento();c.activo=d.activo();c.vence=d.vence();}
}

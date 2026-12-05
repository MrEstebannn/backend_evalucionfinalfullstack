package cl.hype.tienda;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Entity @Table(uniqueConstraints=@UniqueConstraint(columnNames="codigo"))
class ModalidadDespacho {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false,unique=true) public String codigo;
    @Column(nullable=false) public long tarifa;
    @Column(nullable=false) public boolean activa=true;
}
@Entity @Table(uniqueConstraints=@UniqueConstraint(columnNames="ventaId"))
class Despacho {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false,unique=true) public Long ventaId;
    @Column(nullable=false) public String modalidad;
    @Column(nullable=false) public long tarifaHistorica;
    public String direccion;
    @Column(nullable=false) public String estado="Pendiente";
}
@Profile("despachos") interface ModalidadesDespacho extends JpaRepository<ModalidadDespacho,Long>{Optional<ModalidadDespacho> findByCodigoIgnoreCase(String codigo);}
@Profile("despachos") interface Despachos extends JpaRepository<Despacho,Long>{Optional<Despacho> findByVentaId(long ventaId);}

@Component @Profile("despachos")
class SemillaDespachos implements org.springframework.boot.ApplicationRunner {
    private final ModalidadesDespacho repo; SemillaDespachos(ModalidadesDespacho repo){this.repo=repo;}
    public void run(org.springframework.boot.ApplicationArguments a){seed("retiro",0);seed("domicilio",3990);seed("express",6990);}
    private void seed(String codigo,long tarifa){if(repo.findByCodigoIgnoreCase(codigo).isEmpty()){var m=new ModalidadDespacho();m.codigo=codigo;m.tarifa=tarifa;m.activa=true;repo.save(m);}}
}

@RestController @Profile("despachos") @RequestMapping("/api/v1/despachos")
class DespachosController {
    record Datos(@NotBlank String codigo,@PositiveOrZero long tarifa,boolean activa){}
    record Validar(@NotBlank String modalidad,String direccion){}
    record Precio(boolean valido,String modalidad,long tarifa,String motivo){}
    record Estado(@NotBlank @Pattern(regexp="Pendiente|Preparando|En tránsito|Entregado|Retirado|Cancelado") String estado){}
    private final ModalidadesDespacho modalidades; private final Despachos despachos;
    DespachosController(ModalidadesDespacho modalidades,Despachos despachos){this.modalidades=modalidades;this.despachos=despachos;}
    @GetMapping("/modalidades") List<ModalidadDespacho> listar(){return modalidades.findAll();}
    @PostMapping("/modalidades") @ResponseStatus(HttpStatus.CREATED) ModalidadDespacho crear(@Valid @RequestBody Datos d){var m=new ModalidadDespacho();copiar(m,d);return modalidades.save(m);}
    @PutMapping("/modalidades/{id}") ModalidadDespacho editar(@PathVariable long id,@Valid @RequestBody Datos d){var m=modalidades.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));copiar(m,d);return modalidades.save(m);}
    @DeleteMapping("/modalidades/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) void borrar(@PathVariable long id){modalidades.deleteById(id);}
    @PostMapping("/validaciones") Precio validar(@Valid @RequestBody Validar v){
        var m=modalidades.findByCodigoIgnoreCase(v.modalidad()).orElse(null);
        if(m==null||!m.activa)return new Precio(false,v.modalidad(),0,"Modalidad no disponible");
        if(!m.codigo.equalsIgnoreCase("retiro")&&(v.direccion()==null||v.direccion().isBlank()))return new Precio(false,m.codigo,m.tarifa,"La dirección es obligatoria");
        return new Precio(true,m.codigo,m.tarifa,"Entrega disponible");
    }
    @GetMapping List<Despacho> historial(){return despachos.findAll();}
    @PatchMapping("/{ventaId}/estado") Despacho estado(@PathVariable long ventaId,@Valid @RequestBody Estado e){var d=despachos.findByVentaId(ventaId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));d.estado=e.estado();return despachos.save(d);}
    private void copiar(ModalidadDespacho m,Datos d){
        String codigo=d.codigo().trim().toLowerCase(Locale.ROOT);
        if(!Set.of("retiro","domicilio","express").contains(codigo))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Modalidad desconocida");
        if(codigo.equals("retiro")&&d.tarifa()!=0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"El retiro debe ser gratuito");
        m.codigo=codigo;m.tarifa=d.tarifa();m.activa=d.activa();
    }
}

@org.springframework.context.annotation.Configuration @Profile("despachos")
class SeguridadInternaDespachos { }

@RestController @Profile("despachos")
class DespachosInternosController {
 record Registro(@Positive long ventaId,@NotBlank String modalidad,@PositiveOrZero long tarifa,String direccion){}
 private final Despachos repo;private final byte[] clave;
 DespachosInternosController(Despachos repo,@org.springframework.beans.factory.annotation.Value("${hype.clave-interna:}") String clave){this.repo=repo;this.clave=clave.getBytes(java.nio.charset.StandardCharsets.UTF_8);}
 @PostMapping("/interno/despachos") Despacho registrar(@RequestHeader(value="X-Hype-Servicio",defaultValue="") String token,@Valid @RequestBody Registro r){
  if(clave.length==0||!java.security.MessageDigest.isEqual(clave,token.getBytes(java.nio.charset.StandardCharsets.UTF_8)))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
  var d=repo.findByVentaId(r.ventaId()).orElseGet(Despacho::new);
  if(d.id!=null&&(!d.modalidad.equals(r.modalidad())||d.tarifaHistorica!=r.tarifa()))throw new ResponseStatusException(HttpStatus.CONFLICT,"El despacho ya fue registrado con otra tarifa");
  d.ventaId=r.ventaId();d.modalidad=r.modalidad();d.tarifaHistorica=r.tarifa();d.direccion=r.direccion();return repo.save(d);
 }
}

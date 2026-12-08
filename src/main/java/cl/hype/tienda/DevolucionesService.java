package cl.hype.tienda;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;

@Entity @Table(uniqueConstraints=@UniqueConstraint(columnNames="solicitud"))
class Devolucion {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false,unique=true) public UUID solicitud;
    @Column(nullable=false) public long ventaId;
    @Column(nullable=false) public int linea;
    @Column(nullable=false) public int cantidad;
    @Column(nullable=false, precision=18, scale=2) public BigDecimal monto;
    @Column(nullable=false) public long productoId;
    @Column(nullable=false) public UUID reservaOriginal;
    @Column(nullable=false) public String clienteRun;
    @Column(nullable=false) public String estado="Pendiente";
    @Column(nullable=false) public Instant creada=Instant.now();
}
@Profile("devoluciones") interface Devoluciones extends JpaRepository<Devolucion,Long> {
 Optional<Devolucion> findBySolicitud(UUID solicitud);
 List<Devolucion> findByVentaIdAndLineaAndEstadoInOrderById(long ventaId,int linea,Collection<String> estados);
 List<Devolucion> findByEstadoOrderByIdDesc(String estado);
 List<Devolucion> findByClienteRunAndEstadoOrderByIdDesc(String run,String estado);
}

@Service @Profile("devoluciones")
class DevolucionService {
 record Solicitud(@NotNull UUID solicitudId,@Min(0) int linea,@Min(1) @Max(100000) int cantidad){}
 record Linea(Long idProducto,String nombre,BigDecimal precio,int cantidad){}
 record Venta(long id,String solicitud,String estado,BigDecimal subtotal,long descuento,long envio,BigDecimal total,String clienteRun,List<Linea> items){}
 record Inventario(int cantidad,String tipo,UUID solicitud,UUID referencia){}
 private final Devoluciones devoluciones; private final PrepararDevolucion preparar; private final FinalizarDevolucion finalizar; private final RestClient inventario; private final String clave;
 DevolucionService(Devoluciones devoluciones,PrepararDevolucion preparar,FinalizarDevolucion finalizar,@Value("${hype.inventario-url}") String inventarioUrl,@Value("${hype.clave-interna}") String clave){
  this.devoluciones=devoluciones;this.preparar=preparar;this.finalizar=finalizar;this.clave=clave;
  this.inventario=RestClient.builder().baseUrl(inventarioUrl).build();
 }
 Devolucion devolver(long id,Solicitud s,String run,boolean personalAutorizado){
  Devolucion d;
  try { d=preparar.preparar(id,s,run,personalAutorizado); }
  catch(org.springframework.dao.DataIntegrityViolationException e){d=devoluciones.findBySolicitud(s.solicitudId()).orElseThrow(()->e);}
  if(d.ventaId!=id||d.linea!=s.linea()||d.cantidad!=s.cantidad())throw new ResponseStatusException(HttpStatus.CONFLICT,"UUID reutilizado con otros datos");
  if("Confirmada".equals(d.estado))return d;
  if("Rechazada".equals(d.estado))throw new ResponseStatusException(HttpStatus.CONFLICT,"La devolución fue rechazada previamente");
  UUID movimiento=UUID.nameUUIDFromBytes((s.solicitudId()+":"+s.linea()+":"+d.productoId).getBytes(StandardCharsets.UTF_8));
  try{inventario.post().uri("/interno/inventario/{id}/movimientos",d.productoId).header("X-Hype-Servicio",clave).contentType(MediaType.APPLICATION_JSON)
      .body(new Inventario(d.cantidad,"DEVOLUCION",movimiento,d.reservaOriginal)).retrieve().toBodilessEntity();}
  catch(HttpClientErrorException e){if(e.getStatusCode().is4xxClientError()){finalizar.rechazar(d.id);throw new ResponseStatusException(HttpStatus.CONFLICT,"No se pudo reponer el inventario: revisa el saldo de la reserva",e);}throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Inventario no está disponible",e);}
  catch(RestClientException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Inventario no está disponible. Reintenta con el mismo UUID.",e);}
  return finalizar.confirmar(d.id);
 }
}

@Service @Profile("devoluciones") class PrepararDevolucion {
 private final Devoluciones devoluciones;private final RestClient ventas;private final String clave;
 PrepararDevolucion(Devoluciones devoluciones,@Value("${hype.ventas-url}") String ventasUrl,@Value("${hype.clave-interna}") String clave){this.devoluciones=devoluciones;this.ventas=RestClient.builder().baseUrl(ventasUrl).build();this.clave=clave;}
 @Transactional
 Devolucion preparar(long id,DevolucionService.Solicitud s,String run,boolean staff){
  var previa=devoluciones.findBySolicitud(s.solicitudId());if(previa.isPresent())return previa.get();
  DevolucionService.Venta v;
  try{v=ventas.get().uri("/interno/ventas/{id}",id).header("X-Hype-Servicio",clave).retrieve().body(DevolucionService.Venta.class);}
  catch(RestClientException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Ventas no está disponible",e);}
  if(v==null||!"Pagada".equals(v.estado()))throw new ResponseStatusException(HttpStatus.CONFLICT,"La orden no está pagada");
  if(!staff&&!run.equals(v.clienteRun()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"La compra pertenece a otro cliente");
  if(s.linea()<0||s.linea()>=v.items().size())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Línea de boleta inexistente");
  DevolucionService.Linea l=v.items().get(s.linea()); if(l.idProducto()==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"La línea no corresponde a un producto físico");
  var previas=devoluciones.findByVentaIdAndLineaAndEstadoInOrderById(id,s.linea(),List.of("Pendiente","Confirmada"));int unidades=previas.stream().mapToInt(x->x.cantidad).sum();
  if(unidades+s.cantidad()>l.cantidad())throw new ResponseStatusException(HttpStatus.CONFLICT,"La cantidad supera el saldo devolvible");
  BigDecimal netoLinea=netoLinea(v,s.linea());BigDecimal monto=proporcion(netoLinea,unidades+s.cantidad(),l.cantidad()).subtract(proporcion(netoLinea,unidades,l.cantidad()));
  var d=new Devolucion();d.solicitud=s.solicitudId();d.ventaId=id;d.linea=s.linea();d.cantidad=s.cantidad();d.monto=monto;d.productoId=l.idProducto();d.reservaOriginal=UUID.fromString(v.solicitud());d.clienteRun=v.clienteRun();d.estado="Pendiente";return devoluciones.save(d);
 }
 private BigDecimal netoLinea(DevolucionService.Venta venta, int indice) {
  var brutos = venta.items().stream().map(linea -> linea.precio().multiply(BigDecimal.valueOf(linea.cantidad()))).toList();
  var total = brutos.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
  if (total.signum() == 0) return BigDecimal.ZERO;
  var descuento = BigDecimal.valueOf(venta.descuento());
  var acumulado = BigDecimal.ZERO;
  for (int i = 0; i <= indice; i++) {
   var bruto = brutos.get(i);
   var parte = i == brutos.size() - 1 ? descuento.subtract(acumulado)
      : descuento.multiply(bruto).divide(total, 2, RoundingMode.DOWN);
   if (i == indice) return bruto.subtract(parte).max(BigDecimal.ZERO);
   acumulado = acumulado.add(parte);
  }
  throw new IllegalArgumentException("Línea fuera de la boleta");
 }
 private BigDecimal proporcion(BigDecimal total, int cantidad, int unidades) {
  return total.multiply(BigDecimal.valueOf(cantidad)).divide(BigDecimal.valueOf(unidades), 2, RoundingMode.HALF_UP);
 }
}

@Service @Profile("devoluciones") class FinalizarDevolucion {
 private final Devoluciones repo;FinalizarDevolucion(Devoluciones repo){this.repo=repo;}
 @Transactional Devolucion confirmar(long id){var d=repo.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));d.estado="Confirmada";return repo.save(d);}
 @Transactional void rechazar(long id){var d=repo.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));d.estado="Rechazada";repo.save(d);}
}

@RestController @Profile("devoluciones") @RequestMapping("/api/v1")
class DevolucionesController {
 private final DevolucionService service;private final Devoluciones repo;
 DevolucionesController(DevolucionService service,Devoluciones repo){this.service=service;this.repo=repo;}
 @PostMapping("/ventas/{id}/devoluciones") @ResponseStatus(HttpStatus.CREATED)
 Devolucion crear(@PathVariable long id,@Valid @RequestBody DevolucionService.Solicitud s,@AuthenticationPrincipal OAuth2AuthenticatedPrincipal p){
  boolean staff=p.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_Administrador")||a.getAuthority().equals("ROLE_Vendedor"));
  return service.devolver(id,s,p.getName(),staff);
 }
 @GetMapping("/devoluciones") List<Devolucion> historial(@AuthenticationPrincipal OAuth2AuthenticatedPrincipal p){
  boolean personal=p.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_Cliente"));
  return personal?repo.findByClienteRunAndEstadoOrderByIdDesc(p.getName(),"Confirmada"):repo.findByEstadoOrderByIdDesc("Confirmada");
 }
}

package cl.hype.tienda;

import java.math.BigDecimal;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.HttpServletRequest;

@Entity class EventoReporte {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public long ventaId;
 @Column(nullable=false) public String tipo;
 @Column(nullable=false) public long monto;
 @Column(nullable=false) public long descuento;
 @Column(nullable=false) public Instant creada;
}
@Profile("reportes") interface EventosReporte extends JpaRepository<EventoReporte,Long>{}

@Service @Profile("reportes") class ReporteService {
 record Venta(long id,Instant fecha,String estado,BigDecimal subtotal,long descuento,long envio,BigDecimal total){}
 record Devolucion(long id,long ventaId,int linea,int cantidad,BigDecimal monto,String estado,Instant creada){}
 record Resumen(LocalDate desde,LocalDate hasta,BigDecimal ventasBrutas,BigDecimal montosDevueltos,BigDecimal ventasNetas,long cantidadDescuentos,long ordenesCanceladas){}
 private final RestClient ventas,devoluciones;
 ReporteService(@Value("${hype.ventas-url}") String vu,@Value("${hype.devoluciones-url}") String du){ventas=RestClient.builder().baseUrl(vu).build();devoluciones=RestClient.builder().baseUrl(du).build();}
 Resumen calcular(LocalDate desde,LocalDate hasta,String bearer){
  if(desde.isAfter(hasta))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"El inicio del período debe ser anterior al término");
  try{
   Venta[] vs=ventas.get().uri("/api/v1/ordenes").header(HttpHeaders.AUTHORIZATION,bearer).retrieve().body(Venta[].class);
   Devolucion[] ds=devoluciones.get().uri("/api/v1/devoluciones").header(HttpHeaders.AUTHORIZATION,bearer).retrieve().body(Devolucion[].class);
   var zona=ZoneId.of("America/Santiago");var inicio=desde.atStartOfDay(zona).toInstant();var fin=hasta.plusDays(1).atStartOfDay(zona).toInstant();
   var periodo=Arrays.stream(Optional.ofNullable(vs).orElse(new Venta[0])).filter(v->v.fecha()!=null&&!v.fecha().isBefore(inicio)&&v.fecha().isBefore(fin)).toList();
   Set<Long> ids=periodo.stream().filter(v->"Pagada".equals(v.estado())).map(Venta::id).collect(java.util.stream.Collectors.toSet());
   var bruto=periodo.stream().filter(v->"Pagada".equals(v.estado())).map(Venta::total).reduce(BigDecimal.ZERO,BigDecimal::add);
   long descuentos=periodo.stream().filter(v->"Pagada".equals(v.estado())&&v.descuento()>0).count();
   long canceladas=periodo.stream().filter(v->"Cancelada".equals(v.estado())).count();
   var dev=Arrays.stream(Optional.ofNullable(ds).orElse(new Devolucion[0])).filter(d->"Confirmada".equals(d.estado())&&d.creada()!=null&&!d.creada().isBefore(inicio)&&d.creada().isBefore(fin)).map(Devolucion::monto).reduce(BigDecimal.ZERO,BigDecimal::add);
   return new Resumen(desde,hasta,bruto,dev,bruto.subtract(dev),descuentos,canceladas);
  }catch(org.springframework.web.client.RestClientException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Ventas o devoluciones no está disponible",e);}
 }
}

@RestController @Profile("reportes") @RequestMapping("/api/v1/reportes") class ReportesController {
 private final ReporteService service;ReportesController(ReporteService s){service=s;}
 @GetMapping ReporteService.Resumen resumen(@RequestParam LocalDate desde,@RequestParam LocalDate hasta,HttpServletRequest request){return service.calcular(desde,hasta,request.getHeader(HttpHeaders.AUTHORIZATION));}
 @GetMapping(value="/csv",produces="text/csv;charset=UTF-8") ResponseEntity<String> csv(@RequestParam LocalDate desde,@RequestParam LocalDate hasta,HttpServletRequest request){
  var r=service.calcular(desde,hasta,request.getHeader(HttpHeaders.AUTHORIZATION));
  String body="desde,hasta,ventas_brutas,montos_devueltos,ventas_netas,cantidad_descuentos,ordenes_canceladas\n"+
    r.desde()+","+r.hasta()+","+r.ventasBrutas().stripTrailingZeros().toPlainString()+","+r.montosDevueltos().stripTrailingZeros().toPlainString()+","+r.ventasNetas().stripTrailingZeros().toPlainString()+","+r.cantidadDescuentos()+","+r.ordenesCanceladas()+"\n";
  return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=reporte-ventas.csv").contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).body("\uFEFF"+body);
 }
}

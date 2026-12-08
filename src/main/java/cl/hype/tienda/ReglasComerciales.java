package cl.hype.tienda;

import java.math.BigDecimal;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

interface ReglasComerciales {
 long tarifa(CompraService.Entrega entrega);
 long descuento(String codigo,BigDecimal subtotal);
}

@Configuration @Profile("integrado") class ReglasComercialesIntegradas {
 @Bean ReglasComerciales reglasIntegradas(){return new ReglasComerciales(){
  public long tarifa(CompraService.Entrega e){return switch(e.opcionEntrega()){case "retiro"->0;case "domicilio"->3990;case "express"->6990;default->throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Entrega desconocida");};}
  public long descuento(String codigo,BigDecimal subtotal){if(!java.util.Set.of("HYPE10","DESCUENTO10","SEPTIEMBRE10").contains(codigo))throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Cupón inválido");long d=5000;if(subtotal.compareTo(BigDecimal.valueOf(d)) < 0)throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Subtotal insuficiente");return d;}
 };}
}

@Configuration @Profile("tienda") class ClientesComerciales {
 @Bean ReglasComerciales reglasComerciales(@Value("${hype.despachos-url}") String du,@Value("${hype.cupones-url}") String cu){
  var tiempos=new org.springframework.http.client.SimpleClientHttpRequestFactory();tiempos.setConnectTimeout(Duration.ofSeconds(2));tiempos.setReadTimeout(Duration.ofSeconds(5));
  var desp=RestClient.builder().baseUrl(du).requestFactory(tiempos).build();var cup=RestClient.builder().baseUrl(cu).requestFactory(tiempos).build();
  return new ReglasComerciales(){
   record Precio(boolean valido,String modalidad,long tarifa,String motivo){}
   record Descuento(boolean valido,long descuento,String motivo){}
   public long tarifa(CompraService.Entrega e){
    String direccion=String.join(", ",java.util.stream.Stream.of(e.calle(),e.comuna(),e.region()).filter(x->x!=null&&!x.isBlank()).toList());
    try{var p=desp.post().uri("/api/v1/despachos/validaciones").contentType(MediaType.APPLICATION_JSON).body(java.util.Map.of("modalidad",e.opcionEntrega(),"direccion",direccion)).retrieve().body(Precio.class);
     if(p==null||!p.valido())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,p==null?"No se pudo validar el despacho":p.motivo());return p.tarifa();
    }catch(HttpClientErrorException e1){throw new ResponseStatusException(e1.getStatusCode(),"La modalidad de despacho no es válida",e1);}catch(RestClientException e1){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Despachos no está disponible",e1);}
   }
   public long descuento(String codigo,BigDecimal subtotal){
    try{var d=cup.post().uri("/api/v1/cupones/validaciones").contentType(MediaType.APPLICATION_JSON).body(java.util.Map.of("codigo",codigo,"subtotal",subtotal)).retrieve().body(Descuento.class);
     if(d==null||!d.valido())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,d==null?"No se pudo validar el cupón":d.motivo());return d.descuento();
    }catch(HttpClientErrorException e1){throw new ResponseStatusException(e1.getStatusCode(),"Cupón no válido",e1);}catch(RestClientException e1){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Cupones no está disponible",e1);}
   }
  };
 }
}

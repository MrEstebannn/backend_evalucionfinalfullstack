package cl.hype.tienda;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

interface RegistrarDespacho { void registrar(Orden orden); }
@Configuration @Profile("integrado") class DespachoPruebasIntegradas {
 @Bean RegistrarDespacho despachoEnPruebas(){return orden->{};}
}
@Configuration @Profile("tienda") class ConexionDespachos {
 record Registro(long ventaId,String modalidad,long tarifa,String direccion){}
 @Bean RegistrarDespacho clienteDespachos(@Value("${hype.despachos-url}") String url,@Value("${hype.clave-interna}") String clave){
  var f=new org.springframework.http.client.SimpleClientHttpRequestFactory();f.setConnectTimeout(Duration.ofSeconds(2));f.setReadTimeout(Duration.ofSeconds(5));var c=RestClient.builder().baseUrl(url).requestFactory(f).build();
  return orden->{var e=orden.cliente.entrega;String direccion=String.join(", ",java.util.stream.Stream.of(e.calle,e.comuna,e.region).filter(x->x!=null&&!x.isBlank()).toList());
   try{c.post().uri("/interno/despachos").header("X-Hype-Servicio",clave).contentType(MediaType.APPLICATION_JSON).body(new Registro(orden.id,e.opcionEntrega,orden.envio,direccion)).retrieve().toBodilessEntity();}
   catch(org.springframework.web.client.RestClientException ex){throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Despachos no pudo registrar el envío. Reintenta con la misma solicitud.",ex);}
  };
 }
}

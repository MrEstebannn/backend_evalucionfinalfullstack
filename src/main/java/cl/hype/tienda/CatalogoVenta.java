package cl.hype.tienda;

import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

interface CatalogoVenta {
 record Ficha(long id,String nombre,int precio,Integer precioOferta,int descuento,List<String> tallas){
  int precioFinal(){if(precioOferta!=null&&precioOferta>0&&precioOferta<precio)return precioOferta;return Math.round(precio*(100-descuento)/100f);}
 }
 Ficha obtener(long id);
}

@Component @Profile("tienda") class CatalogoVentaRemoto implements CatalogoVenta {
 private final RestClient cliente;
 CatalogoVentaRemoto(@Value("${hype.productos-url}") String url){cliente=RestClient.builder().baseUrl(url).build();}
 public Ficha obtener(long id){try{var f=cliente.get().uri("/api/v1/productos/{id}",id).retrieve().body(Ficha.class);if(f==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Producto no encontrado");return f;}
  catch(HttpClientErrorException.NotFound e){throw CatalogoService.falta();}
  catch(RestClientException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Productos no está disponible. Reintenta con la misma solicitud.",e);}}
}

@Configuration @Profile("integrado") class CatalogoVentaIntegrado {
 @Bean CatalogoVenta catalogoVentaLocal(Productos productos){return id->{var p=productos.findById(id).orElseThrow(CatalogoService::falta);return new CatalogoVenta.Ficha(p.id,p.nombre,p.precio,p.precioOferta,p.descuento,p.tallas);};}
}

import http from 'node:http';
import { pathToFileURL } from 'node:url';
import { resolverRuta } from './rutas.mjs';

function error(respuesta, estado, mensaje) {
  if (respuesta.headersSent) return respuesta.destroy();
  respuesta.writeHead(estado, { 'content-type': 'application/json; charset=utf-8' });
  respuesta.end(JSON.stringify({ message: mensaje }));
}

export function crearGateway(origenes) {
  return http.createServer((entrada, salida) => {
    const destino = resolverRuta(entrada.url);
    if (!destino) return error(salida, 404, 'Ruta pública desconocida');
    const headers = {};
    for (const nombre of ['content-type', 'accept', 'authorization', 'x-hype-sesion']) {
      if (entrada.headers[nombre]) headers[nombre] = entrada.headers[nombre];
    }
    if (destino.ruta.startsWith('/api/v1/auth/') && entrada.headers.cookie) {
      headers.cookie = entrada.headers.cookie;
    }
    const solicitud = http.request(new URL(destino.ruta, origenes[destino.servicio]), {
      method: entrada.method, headers, timeout: 15000,
    }, interna => {
      const cabeceras = {};
      for (const nombre of ['content-type', 'content-disposition', 'set-cookie', 'cache-control', 'www-authenticate']) {
        if (interna.headers[nombre]) cabeceras[nombre] = interna.headers[nombre];
      }
      salida.writeHead(interna.statusCode, cabeceras);
      interna.on('error', () => salida.destroy());
      interna.pipe(salida);
    });
    solicitud.on('timeout', () => {
      error(salida, 504, 'El servicio tardó en responder');
      solicitud.destroy();
    });
    solicitud.on('error', () => {
      if (!salida.writableEnded) error(salida, 502, 'El servicio no está disponible');
    });
    salida.on('close', () => { if (!salida.writableEnded) solicitud.destroy(); });
    entrada.pipe(solicitud);
  });
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const gateway = crearGateway({
    inscripciones: process.env.INSCRIPCIONES_URL || 'http://127.0.0.1:8093',
    membresias: process.env.MEMBRESIAS_URL || 'http://127.0.0.1:8092',
    clases: process.env.CLASES_URL || 'http://127.0.0.1:8091',
    carritos: process.env.CARRITOS_URL || 'http://127.0.0.1:8094',
    publicaciones: process.env.PUBLICACIONES_URL || 'http://127.0.0.1:8095',
    identidad: process.env.IDENTIDAD_URL || 'http://127.0.0.1:8081',
    cuentas: process.env.CUENTAS_URL || 'http://127.0.0.1:8083',
    categorias: process.env.CATEGORIAS_URL || 'http://127.0.0.1:8084',
    productos: process.env.PRODUCTOS_URL || 'http://127.0.0.1:8085',
    inventario: process.env.INVENTARIO_URL || 'http://127.0.0.1:8086',
    tienda: process.env.TIENDA_URL || 'http://127.0.0.1:8082',
    devoluciones: process.env.DEVOLUCIONES_URL || 'http://127.0.0.1:8087',
    cupones: process.env.CUPONES_URL || 'http://127.0.0.1:8088',
    despachos: process.env.DESPACHOS_URL || 'http://127.0.0.1:8089',
    reportes: process.env.REPORTES_URL || 'http://127.0.0.1:8090',
  });
  gateway.listen(Number(process.env.GATEWAY_PORT || 8080), '127.0.0.1');
}

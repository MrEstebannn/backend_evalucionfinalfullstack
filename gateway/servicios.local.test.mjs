import { test } from 'node:test';
import assert from 'node:assert/strict';

const servicios = [
  ['identidad', 8081, '/api/v1/auth'],
  ['cuentas', 8083, '/api/v1/usuarios'],
  ['categorias', 8084, '/api/v1/categorias'],
  ['productos', 8085, '/api/v1/productos'],
  ['inventario', 8086, '/api/v1/inventario'],
  ['tienda', 8082, '/api/v1/ordenes'],
  ['devoluciones', 8087, '/api/v1/ventas'],
  ['cupones', 8088, '/api/v1/cupones'],
  ['despachos', 8089, '/api/v1/despachos'],
  ['reportes', 8090, '/api/v1/reportes'],
  ['clases', 8091, '/api/v1/clases'],
  ['membresias', 8092, '/api/v1/membresias'],
  ['inscripciones', 8093, '/api/v1/inscripciones'],
  ['carritos', 8094, '/api/v1/carritos'],
  ['publicaciones', 8095, '/api/v1/publicaciones'],
];

for (const [nombre, puerto, recurso] of servicios) {
  test(nombre + ' publica su contrato en su propio puerto', async () => {
    const respuesta = await fetch('http://127.0.0.1:' + puerto + '/v3/api-docs');
    assert.equal(respuesta.status, 200);
    const contrato = await respuesta.json();
    assert.equal(contrato.info.title, 'Hype Academic · hype-' + nombre);
    const rutas = Object.keys(contrato.paths);
    assert.ok(rutas.length > 0);
    const rutasPublicas = rutas.filter(ruta => !ruta.startsWith('/interno/'));
    assert.ok(rutasPublicas.length > 0);
    assert.ok(rutasPublicas.every(ruta => ruta === recurso || ruta.startsWith(recurso + '/') || (nombre === 'devoluciones' && ruta.startsWith('/api/v1/devoluciones'))), rutas.join(', '));
  });
}

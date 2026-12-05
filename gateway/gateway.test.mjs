import { test } from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import { once } from 'node:events';
import { crearGateway } from './servidor.mjs';
import { resolverRuta } from './rutas.mjs';

async function iniciar(servidor, t) {
  servidor.listen(0, '127.0.0.1');
  await once(servidor, 'listening');
  t.after(() => new Promise(resolve => servidor.close(resolve)));
  return 'http://127.0.0.1:' + servidor.address().port;
}

test('resuelve los alias públicos y conserva el recurso y la consulta', () => {
  for (const [alias, servicio, ruta] of [
    ['sesion/registro', 'cuentas', 'usuarios/registro'],
    ['existencias/4/movimientos', 'inventario', 'inventario/4/movimientos'],
    ['sesion/renovar', 'identidad', 'auth/renovar'],
    ['cuentas/12345678K', 'cuentas', 'usuarios/12345678K'],
    ['articulos/5', 'productos', 'productos/5'],
    ['familias', 'categorias', 'categorias'],
    ['ventas/2/devoluciones', 'devoluciones', 'ventas/2/devoluciones'],
    ['ventas', 'tienda', 'ordenes'],
    ['devoluciones', 'devoluciones', 'devoluciones'],
    ['cupones/validaciones', 'cupones', 'cupones/validaciones'],
    ['despachos/modalidades', 'despachos', 'despachos/modalidades'],
    ['reportes/csv', 'reportes', 'reportes/csv'],
  ]) {
    assert.deepEqual(resolverRuta('/api/v1/' + alias + '?pagina=1'),
      { servicio, ruta: '/api/v1/' + ruta + '?pagina=1' });
  }
  assert.equal(resolverRuta('/api/v1/productos'), null);
});

test('transporta la sesión, el estado HTTP y las cabeceras de renovación', async t => {
  let recibido;
  const identidad = await iniciar(http.createServer(async (req, res) => {
    let cuerpo = '';
    for await (const fragmento of req) cuerpo += fragmento;
    recibido = { metodo: req.method, ruta: req.url, cookie: req.headers.cookie, cuerpo };
    res.writeHead(200, { 'Set-Cookie': 'hype_refresh=nueva; Path=/api/v1/sesion; HttpOnly', 'Cache-Control': 'no-store' });
    res.end('ok');
  }), t);
  const api = await iniciar(crearGateway({ identidad }), t);
  const res = await fetch(api + '/api/v1/sesion/renovar', {
    method: 'POST', headers: { Cookie: 'hype_refresh=prueba' }, body: '{}',
  });
  assert.equal(await res.text(), 'ok');
  assert.equal(res.headers.get('cache-control'), 'no-store');
  assert.match(res.headers.get('set-cookie'), /HttpOnly/);
  assert.deepEqual(recibido, { metodo: 'POST', ruta: '/api/v1/auth/renovar', cookie: 'hype_refresh=prueba', cuerpo: '{}' });
});

test('propaga los cuatro verbos del CRUD y las respuestas del servicio', async t => {
  const tienda = await iniciar(http.createServer((req, res) => {
    assert.equal(req.headers.authorization, 'Bearer prueba');
    assert.equal(req.headers.cookie, undefined);
    res.writeHead(req.method === 'DELETE' ? 204 : 200);
    res.end(req.method);
  }), t);
  const api = await iniciar(crearGateway({ productos: tienda }), t);
  for (const method of ['GET', 'POST', 'PUT', 'DELETE']) {
    const res = await fetch(api + '/api/v1/articulos/3', {
      method, headers: { Authorization: 'Bearer prueba', Cookie: 'hype_refresh=privada' },
    });
    assert.equal(res.status, method === 'DELETE' ? 204 : 200);
    assert.equal(await res.text(), method === 'DELETE' ? '' : method);
  }
  assert.equal((await fetch(api + '/api/v1/productos')).status, 404);
});

test('noticias traduce el alias público y limita el conjunto de rutas', async () => {
  const { resolverRuta } = await import('./rutas.mjs');
  assert.deepEqual(resolverRuta('/api/v1/noticias/gestion'), {
    servicio: 'publicaciones', ruta: '/api/v1/publicaciones/gestion',
  });
  assert.deepEqual(resolverRuta('/api/v1/noticias/42'), {
    servicio: 'publicaciones', ruta: '/api/v1/publicaciones/42',
  });
  assert.equal(resolverRuta('/api/v1/publicaciones'), null);
});
test('enmascara los contratos de los cuatro servicios de academia', async () => {
  const { resolverRuta } = await import('./rutas.mjs');
  for (const [alias, servicio, sufijo] of [
    ['agenda', 'clases', '/gestion'], ['planes', 'membresias', '/propias'],
    ['reservas', 'inscripciones', '/propias'], ['cesta', 'carritos', '/propio'],
  ]) {
    assert.deepEqual(resolverRuta('/api/v1/' + alias + sufijo), {
      servicio, ruta: '/api/v1/' + servicio + sufijo,
    });
    assert.equal(resolverRuta('/api/v1/' + servicio + sufijo), null);
  }
});
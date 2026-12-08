import assert from 'node:assert/strict';
import { randomInt, randomUUID } from 'node:crypto';
import { readFile } from 'node:fs/promises';

const base = 'http://127.0.0.1:8080/api/v1/';
const claves = JSON.parse((await readFile(new URL('../data/cuentas-locales.json', import.meta.url), 'utf8')).replace(/^\uFEFF/, ''));
const password = 'Academia42';

async function api(ruta, { method = 'GET', token, body, status = 200 } = {}) {
  const respuesta = await fetch(base + ruta, {
    method,
    headers: {
      'X-Hype-Sesion': '1',
      ...(token ? { Authorization: 'Bearer ' + token } : {}),
      ...(body ? { 'Content-Type': 'application/json' } : {}),
    },
    body: JSON.stringify(body),
  });
  const texto = await respuesta.text();
  assert.equal(respuesta.status, status, method + ' ' + ruta + ' ' + (respuesta.ok ? '' : texto));
  return texto && JSON.parse(texto);
}

async function sesion(correo, clave) {
  return (await api('sesion/login', { method: 'POST', body: { correo, password: clave } })).accessToken;
}

async function nuevoCliente() {
  const run = String(randomInt(210000000, 220000000));
  const correo = 'academia-' + run + '@gmail.com';
  await api('sesion/registro', {
    method: 'POST', status: 201,
    body: { run, correo, nombre: 'Cliente', apellidos: 'Academia', password, region: 'Región Metropolitana de Santiago', comuna: 'Santiago', direccion: '' },
  });
  return { correo, token: await sesion(correo, password) };
}

const admin = await sesion('admin@duoc.cl', claves.administrador);
const cliente = await nuevoCliente();
const segundo = await nuevoCliente();
const clase = await api('agenda', {
  method: 'POST', status: 201, token: admin,
  body: { nombre: 'Taller de prueba', estilo: 'Ballet', imagen: '/img/foto-ballet.jpg', horario: 'Sábado 10:00', duracion: 60, cupos: 1, precio: 5000, color: '#ec4899', publicada: true },
});
const [plan] = await api('planes');
assert.ok(plan.id);
for (const titular of [cliente, segundo]) {
  const body = {
    solicitud: randomUUID(), entrega: { opcionEntrega: 'retiro', correo: titular.correo, nombre: 'Cliente', apellidos: 'Academia' },
    items: [{ nombre: plan.tituloItem, tipoAcademia: 'plan', idAcademia: plan.id, cantidad: 1 }],
  };
  const compra = await api('ventas', { method: 'POST', token: titular.token, body, status: 201 });
  const repetida = await api('ventas', { method: 'POST', token: titular.token, body, status: 201 });
  assert.equal(compra.id, repetida.id);
  assert.equal(compra.total, plan.precio);
  const membresias = await api('planes/propias', { token: titular.token });
  assert.equal(membresias.length, 1);
  assert.ok(membresias[0].activa);
}

const solicitud = { solicitud: randomUUID(), clase: clase.id };
const primera = await api('reservas/propias', { method: 'POST', token: cliente.token, body: solicitud, status: 201 });
const repetida = await api('reservas/propias', { method: 'POST', token: cliente.token, body: solicitud, status: 201 });
assert.equal(primera.solicitud, repetida.solicitud);
if (plan.reservasSemana === 2) {
  const otras = (await api('agenda')).filter(oferta => oferta.id !== clase.id);
  const segunda = await api('reservas/propias', { method: 'POST', token: cliente.token, body: { solicitud: randomUUID(), clase: otras[0].id }, status: 201 });
  await api('reservas/propias', { method: 'POST', token: cliente.token, body: { solicitud: randomUUID(), clase: otras[1].id }, status: 409 });
  await api('reservas/propias/' + segunda.solicitud, { method: 'DELETE', token: cliente.token, status: 204 });
  await api('reservas/propias', { method: 'POST', token: cliente.token, body: { solicitud: randomUUID(), clase: otras[1].id }, status: 201 });
}
const reservaSegundo = { ...solicitud, solicitud: randomUUID() };
await api('reservas/propias', { method: 'POST', token: segundo.token, body: reservaSegundo, status: 409 });
await api('reservas/propias/' + primera.solicitud, { method: 'DELETE', token: segundo.token, status: 404 });
await api('reservas/propias/' + primera.solicitud, { method: 'DELETE', token: cliente.token, status: 204 });
await api('reservas/propias', { method: 'POST', token: segundo.token, body: reservaSegundo, status: 201 });

const inicial = await api('cesta/propio', { token: cliente.token });
const items = [{ id: 'demostracion', nombre: clase.nombre, precio: clase.precio, cantidad: 1, tipoAcademia: 'clase', idAcademia: clase.id }];
const alta = await api('cesta/propio/lineas', { method: 'POST', token: cliente.token, body: { revision: inicial.revision, linea: items[0] }, status: 201 });
const cesta = await api('cesta/propio', { method: 'PUT', token: cliente.token, body: { revision: alta.revision, items: [{ ...items[0], cantidad: 2 }] } });
const nuevaSesion = await sesion(cliente.correo, password);
assert.equal((await api('cesta/propio', { token: nuevaSesion })).items[0].idAcademia, clase.id);
assert.equal((await api('cesta/propio', { token: segundo.token })).items.length, 0);
await api('cesta/propio', { method: 'PUT', token: cliente.token, body: inicial, status: 409 });
const baja = await api('cesta/propio/lineas/demostracion?revision=' + cesta.revision, { method: 'DELETE', token: nuevaSesion });
assert.equal(baja.items.length, 0);

const taller = await api('agenda', {
  method: 'POST', status: 201, token: admin,
  body: { nombre: 'Compra directa de prueba', estilo: 'Ballet', imagen: '/img/foto-ballet.jpg', horario: 'Sábado 12:00', duracion: 60, cupos: 1, precio: 5000, color: '#ec4899', publicada: true },
});
const compradores = [cliente, segundo].map(titular => ({
  titular,
  body: {
    solicitud: randomUUID(), entrega: { opcionEntrega: 'retiro', correo: titular.correo, nombre: 'Cliente', apellidos: 'Academia' },
    items: [{ tipoAcademia: 'clase', idAcademia: taller.id, cantidad: 1 }],
  },
}));
const respuestas = await Promise.all(compradores.map(({ titular, body }) => fetch(base + 'ventas', {
  method: 'POST', headers: { Authorization: 'Bearer ' + titular.token, 'Content-Type': 'application/json' },
  body: JSON.stringify(body),
})));
assert.deepEqual(respuestas.map(r => r.status).sort(), [201, 409]);
const ganador = respuestas.findIndex(r => r.status === 201);
const ordenDirecta = await respuestas[ganador].json();
assert.equal(ordenDirecta.estado, 'Pagada');
assert.equal(ordenDirecta.total, 5000);
const mismoPago = await api('ventas', { method: 'POST', token: compradores[ganador].titular.token, body: compradores[ganador].body, status: 201 });
assert.equal(mismoPago.id, ordenDirecta.id);
const pagadas = (await api('ventas', { token: admin })).filter(o => o.estado === 'Pagada' && o.items.some(i => i.tipoAcademia === 'clase' && i.idAcademia === taller.id));
assert.equal(pagadas.length, 1);
const plazas = (await api('reservas/gestion', { token: admin })).filter(r => r.clase === taller.id && !r.cancelada);
assert.equal(plazas.length, 1);
assert.equal(plazas[0].solicitud, compradores[ganador].body.solicitud);
await api('ventas/' + ordenDirecta.id, { method: 'PATCH', token: admin, body: { estado: 'Cancelada' } });
await api('ventas/' + ordenDirecta.id, { method: 'PATCH', token: admin, body: { estado: 'Cancelada' } });
const cancelada = (await api('reservas/gestion', { token: admin })).find(r => r.solicitud === plazas[0].solicitud);
assert.equal(cancelada.cancelada, true);
const otroCliente = compradores[1 - ganador];
const nuevoPago = await api('ventas', {
  method: 'POST', token: otroCliente.titular.token, status: 201,
  body: { ...otroCliente.body, solicitud: randomUUID() },
});
assert.equal(nuevoPago.estado, 'Pagada');
await api('agenda/' + taller.id, { method: 'DELETE', token: admin, status: 204 });
console.log('Cancelar la venta libera el cupo para otro cliente.');

const productoDecimal = await api('articulos', {
  method: 'POST', token: admin, status: 201,
  body: { codigo: 'DEC-' + randomUUID().slice(0, 8), nombre: 'Precio decimal', categoria: 'Vestuario', precio: 1500.75, stock: 5, stockCritico: 1, tallas: [] },
});
assert.equal((await api('articulos/' + productoDecimal.id)).precio, 1500.75);
const boletaDecimal = await api('ventas', {
  method: 'POST', token: cliente.token, status: 201,
  body: { solicitud: randomUUID(), entrega: compradores[0].body.entrega, items: [{ idProducto: productoDecimal.id, cantidad: 2 }] },
});
assert.equal(boletaDecimal.total, 3001.5);
const reintegroDecimal = await api('ventas/' + boletaDecimal.id + '/devoluciones', {
  method: 'POST', token: admin, status: 201,
  body: { solicitudId: randomUUID(), linea: 0, cantidad: 1 },
});
assert.equal(reintegroDecimal.monto, 1500.75);
console.log('Precio decimal conservado en catálogo, boleta y devolución.');
console.log('Último cupo: una boleta pagada, una plaza y un 409, incluso al reintentar.');

const borrador = { titulo: 'Ensayo de academia', resumen: 'Ensayo', imagen: '/img/foto-ballet.jpg', texto: 'Texto de prueba', publicada: false };
const noticia = await api('noticias', { method: 'POST', token: admin, body: borrador, status: 201 });
const detalle = 'noticias/' + noticia.id;
await api(detalle, { status: 404 });
await api(detalle, { method: 'PUT', token: admin, body: { ...borrador, publicada: true } });
assert.equal((await api(detalle)).titulo, borrador.titulo);
await api(detalle, { method: 'DELETE', token: admin, status: 204 });
await api('agenda/' + clase.id, { method: 'DELETE', token: admin, status: 204 });
assert.equal((await api('reservas/propias', { token: segundo.token }))[0].cancelada, false);

console.log('Academia: membresía y reintento, último cupo, cancelación, titularidad, cesta y publicación verificados.');
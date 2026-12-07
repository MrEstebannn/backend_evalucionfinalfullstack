import assert from 'node:assert/strict';
import { mkdir, writeFile } from 'node:fs/promises';

const perfiles = [
  'identidad', 'tienda', 'cuentas', 'categorias', 'productos',
  'inventario', 'devoluciones', 'cupones', 'despachos', 'reportes',
  'clases', 'membresias', 'inscripciones', 'carritos', 'publicaciones',
];

const destino = new URL('./openapi/', import.meta.url);
const documentos = await Promise.all(perfiles.map(async (perfil, indice) => {
  const respuesta = await fetch('http://127.0.0.1:' + (8081 + indice) + '/v3/api-docs', {
    signal: AbortSignal.timeout(20000),
  });
  assert.equal(respuesta.status, 200, perfil);
  const contrato = await respuesta.json();
  assert.equal(contrato.info.title, 'Hype Academic · hype-' + perfil);
  assert.ok(Object.keys(contrato.paths).length, perfil);
  return { perfil, contrato };
}));
await mkdir(destino, { recursive: true });
await Promise.all(documentos.map(({ perfil, contrato }) =>
  writeFile(new URL(perfil + '.json', destino), JSON.stringify(contrato, null, 2) + '\n'),
));
console.log(documentos.length + ' contratos OpenAPI exportados.');
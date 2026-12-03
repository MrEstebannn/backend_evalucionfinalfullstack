const recursos = [
  { patron: /^sesion\/registro$/, servicio: 'cuentas', interno: 'usuarios' },
  { patron: /^existencias\/\d+(?:\/movimientos(?:\/[0-9a-fA-F-]{36})?)?$/, servicio: 'inventario', interno: 'inventario' },
  { patron: /^sesion\/(login|renovar|salir|me)$/, servicio: 'identidad', interno: 'auth' },
  { patron: /^cuentas(?:\/[0-9]+[0-9Kk])?$/, servicio: 'cuentas', interno: 'usuarios' },
  { patron: /^articulos(?:\/\d+)?$/, servicio: 'productos', interno: 'productos' },
  { patron: /^familias(?:\/\d+)?$/, servicio: 'categorias', interno: 'categorias' },
  { patron: /^ventas(?:\/\d+(?:\/devoluciones)?)?$/, servicio: 'tienda', interno: 'ordenes' },
];

export function resolverRuta(url) {
  const prefijo = '/api/v1/';
  if (!url.startsWith(prefijo)) return null;
  const inicioConsulta = url.indexOf('?');
  const recurso = url.slice(prefijo.length, inicioConsulta < 0 ? undefined : inicioConsulta);
  const regla = recursos.find(({ patron }) => patron.test(recurso));
  if (!regla) return null;
  const sufijo = recurso.split('/').slice(1).join('/');
  const consulta = inicioConsulta < 0 ? '' : url.slice(inicioConsulta);
  return {
    servicio: regla.servicio,
    ruta: prefijo + regla.interno + (sufijo ? '/' + sufijo : '') + consulta,
  };
}

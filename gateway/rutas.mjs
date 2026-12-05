const recursos = [
  { patron: /^reservas\/(?:gestion|propias(?:\/[0-9a-fA-F-]{36})?)$/, servicio: 'inscripciones', interno: 'inscripciones' },
  { patron: /^planes(?:\/\d+|\/gestion|\/propias)?$/, servicio: 'membresias', interno: 'membresias' },
  { patron: /^agenda(?:\/\d+|\/gestion)?$/, servicio: 'clases', interno: 'clases' },
  { patron: /^cesta\/propio(?:\/lineas(?:\/[\w-]{1,80})?)?$/, servicio: 'carritos', interno: 'carritos' },
  { patron: /^noticias(?:\/\d+|\/gestion)?$/, servicio: 'publicaciones', interno: 'publicaciones' },
  { patron: /^sesion\/registro$/, servicio: 'cuentas', interno: 'usuarios' },
  { patron: /^existencias\/\d+(?:\/movimientos(?:\/[0-9a-fA-F-]{36})?)?$/, servicio: 'inventario', interno: 'inventario' },
  { patron: /^sesion\/(login|renovar|salir|me)$/, servicio: 'identidad', interno: 'auth' },
  { patron: /^cuentas(?:\/[0-9]+[0-9Kk])?$/, servicio: 'cuentas', interno: 'usuarios' },
  { patron: /^articulos(?:\/\d+)?$/, servicio: 'productos', interno: 'productos' },
  { patron: /^familias(?:\/\d+)?$/, servicio: 'categorias', interno: 'categorias' },
  { patron: /^ventas\/\d+\/devoluciones$/, servicio: 'devoluciones', interno: 'ventas' },
  { patron: /^devoluciones$/, servicio: 'devoluciones', interno: 'devoluciones' },
  { patron: /^ventas(?:\/\d+)?$/, servicio: 'tienda', interno: 'ordenes' },
  { patron: /^cupones(?:\/\d+|\/validaciones)?$/, servicio: 'cupones', interno: 'cupones' },
  { patron: /^despachos(?:\/modalidades(?:\/\d+)?|\/validaciones|\/\d+\/estado)?$/, servicio: 'despachos', interno: 'despachos' },
  { patron: /^reportes(?:\/csv)?$/, servicio: 'reportes', interno: 'reportes' },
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

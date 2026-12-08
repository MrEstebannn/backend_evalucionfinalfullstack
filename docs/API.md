# Contratos REST de Hype Academic

React usa /api/v1 en el Gateway local (8080). Cada puerto publica /swagger-ui/index.html y /v3/api-docs con los esquemas de solicitud y respuesta. Los cambios protegidos llevan Authorization: Bearer JWT. Las rutas internas usan la credencial de servicio y quedan fuera del Gateway.

| Servicio | Puerto | Alias público | Operaciones y acceso |
| --- | --- | --- | --- |
| Identidad | 8081 | sesion | POST login, renovar y salir. GET me con sesión. |
| Cuentas | 8083 | sesion/registro, cuentas | POST registro público. GET, POST, PUT y DELETE de cuentas para administrador. |
| Categorías | 8084 | familias | GET público. POST, PUT y DELETE para administrador. |
| Productos | 8085 | articulos | GET público. POST, PUT y DELETE para administrador. |
| Inventario | 8086 | existencias | GET stock para personal. POST movimientos de reposición y GET movimiento para administrador. |
| Ventas y boletas | 8082 | ventas | POST checkout para visitante o cliente autorizado según los artículos. GET boletas para personal. PATCH y DELETE para administrador. |
| Devoluciones | 8087 | ventas/{id}/devoluciones, devoluciones | POST autorizado al administrador. GET historial para personal y consulta propia para cliente. |
| Cupones | 8088 | cupones | POST validaciones público. GET, POST, PUT y DELETE del recurso para administrador. |
| Despachos | 8089 | despachos | GET modalidades y POST validaciones públicos. GET seguimiento para personal. Mantenimiento y PATCH estado para administrador. |
| Reportes | 8090 | reportes, reportes/csv | GET JSON o CSV por fechas para administrador. |
| Clases | 8091 | agenda | GET oferta y detalle público. GET gestión, POST, PUT y DELETE para administrador. |
| Membresías | 8092 | planes | GET planes y detalle público. GET gestión, POST, PUT y DELETE para administrador. GET propias para cliente. |
| Inscripciones | 8093 | reservas | GET y POST propias, DELETE propias/{solicitud} para cliente. GET gestión para administrador. |
| Carritos | 8094 | cesta | GET y PUT propio, POST propio/lineas, DELETE propio/lineas y propio/lineas/{id}, para cliente. |
| Publicaciones | 8095 | noticias | GET publicado y detalle público. GET gestión, POST, PUT y DELETE para administrador. |

## Ejemplos de academia

- Una ficha de clase recibe nombre, estilo, imagen, horario, duración en minutos, cupos, precio CLP, color hexadecimal y estado publicado. El alta devuelve 201 y la edición 200. El retiro devuelve 204 y conserva las reservas existentes. Una reducción de capacidad devuelve 409.
- Un plan recibe nombre, descripción, precio CLP, unidad, color opcional, máximo por compra, título de carrito, días, reservas semanales (0 sin límite) y estado publicado. El alta devuelve 201. La consulta propia devuelve el identificador estable venta:línea, nombre, fechas y estado de la vigencia.
- Una inscripción recibe solicitud UUID y clase. Devuelve 201 y la confirmación con el titular, derecho de compra y estado. Repetir la misma solicitud devuelve el mismo identificador. Una clase llena o un límite semanal alcanzado devuelve 409, falta de compra válida 403 y una clase retirada 404.
- Un carrito devuelve revision e items. Una primera lectura devuelve revision -1. PUT acepta la revisión leída y la cesta completa. POST propio/lineas recibe revision y linea y devuelve 201. DELETE propio/lineas/{id} quita una línea y DELETE propio/lineas vacía la cesta. Ambas bajas reciben revision como parámetro y devuelven 200 con la cesta resultante. Una revisión anterior devuelve 409.
- El contrato de noticias usa título, resumen, imagen, texto y estado publicado. Las respuestas y la demostración están en [Publicaciones](PUBLICACIONES.md).

Las entradas inválidas devuelven 400. Las rutas protegidas devuelven 401 o 403 según sesión y permisos. Las dependencias internas caídas pueden devolver 503. Las rutas se verifican con `node --test gateway/servicios.local.test.mjs` sobre el entorno arrancado.
## Contratos descargables

- [identidad](openapi/identidad.json)
- [tienda](openapi/tienda.json)
- [cuentas](openapi/cuentas.json)
- [categorias](openapi/categorias.json)
- [productos](openapi/productos.json)
- [inventario](openapi/inventario.json)
- [devoluciones](openapi/devoluciones.json)
- [cupones](openapi/cupones.json)
- [despachos](openapi/despachos.json)
- [reportes](openapi/reportes.json)
- [clases](openapi/clases.json)
- [membresias](openapi/membresias.json)
- [inscripciones](openapi/inscripciones.json)
- [carritos](openapi/carritos.json)
- [publicaciones](openapi/publicaciones.json)

Regenera los contratos con node docs/exportar-openapi.mjs con los servicios locales activos.

La compra directa de una clase usa POST ventas y requiere una clase de una unidad por orden. Devuelve 201 con boleta pagada si Inscripciones confirma el cupo; una clase llena devuelve 409. La ruta interna de inscripción no se publica en el Gateway.

PATCH ventas/{id} con estado Cancelada libera la inscripción de una compra directa de clase antes de confirmar el cambio. Si Inscripciones está temporalmente indisponible devuelve 503 y permite reintentar. Los precios y montos monetarios de catálogo, boleta y devolución se representan como números con hasta dos decimales. POST sesion/login acepta una clave de 4 a 10 caracteres.

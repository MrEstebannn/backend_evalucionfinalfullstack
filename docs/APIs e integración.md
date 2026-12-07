# APIs e Integración · Hype Academic

## Arquitectura y responsabilidades

React se ejecuta en Vite (5173) y llama a /api/v1. Vite reenvía al Gateway (8080), que traduce los alias y conserva el método, el cuerpo y el estado HTTP. El Gateway es adicional a los quince procesos de negocio. No almacena datos. Cada proceso Spring Boot publica su contrato en /v3/api-docs y su interfaz en /swagger-ui/index.html.

| Servicio | Puerto | Responsable | Alias del Gateway | Datos que administra |
| --- | --- | --- | --- | --- |
| Identidad | 8081 | Esteban | sesion/login, renovar, salir, me | Sesiones, renovación y revocación de credenciales. Consulta la cuenta y sus roles. |
| Cuentas | 8083 | Esteban | sesion/registro, cuentas | Datos de cuenta, credenciales y roles. |
| Categorías | 8084 | Esteban | familias | Familias del catálogo. |
| Productos | 8085 | Esteban | articulos | Fichas, precios y variantes del catálogo. |
| Inventario | 8086 | Esteban | existencias | Stock, reservas, reposiciones y movimientos de reintegro. |
| Ventas y boletas | 8082 | Matías | ventas | Órdenes, líneas, titular, importes confirmados e identificadores de compra. |
| Devoluciones | 8087 | Matías | devoluciones, ventas/{id}/devoluciones | Solicitudes, cantidades y montos reintegrados por línea. |
| Cupones | 8088 | Matías | cupones | Códigos, descuentos y vigencias. |
| Despachos | 8089 | Matías | despachos | Modalidades, tarifas y estados de seguimiento. |
| Reportes | 8090 | Matías | reportes, reportes/csv | Eventos y agregados de ventas y devoluciones por período. |
| Clases de danza | 8091 | Millaray | agenda | Oferta, horarios, precios, capacidad y estado de publicación. |
| Membresías | 8092 | Millaray | planes | Planes, beneficios, precios, vigencia y límites. Calcula las vigencias adquiridas a partir de las líneas pagadas de Ventas. |
| Inscripciones | 8093 | Millaray | reservas | Reservas, titular, derecho de compra y cancelaciones. |
| Carritos | 8094 | Millaray | cesta | Cesta y revisión por cuenta. |
| Publicaciones | 8095 | Millaray | noticias | Borradores, texto, resumen, imagen y visibilidad. |

Esteban mantiene el Gateway. Los esquemas de identidad y comercio conservan las relaciones y los datos históricos. Los servicios de academia usan tablas propias y aceptan URLs JDBC específicas por proceso. Los permisos y los cuerpos de cada operación se describen en la [documentación de APIs](API.md).

## Compra, devolución y reporte

1. React identifica la compra con un UUID y conserva el identificador y la huella del pedido para reintentar tras una recarga. El Gateway lleva el checkout a Ventas, que valida la oferta y calcula los importes en el servidor.
2. Ventas registra la orden y solicita la reserva de las líneas físicas a Inventario. Inventario verifica las existencias y registra el movimiento. Ventas confirma la boleta cuando termina la operación.
3. El administrador registra la devolución por la ruta ventas/{id}/devoluciones. Devoluciones valida el saldo de la línea y solicita a Inventario el reintegro asociado a la reserva original.
4. Reportes agrega la venta y el reintegro confirmados. El panel y la descarga CSV consultan el mismo período. El vendedor puede consultar la boleta y el administrador puede registrar el reintegro.

Sobre una base limpia con **MySQL Community Server 8.4.13**, la boleta **00000001** registró dos unidades de **$10.000** con retiro y sin cupón.

| Indicador | Inicio | Después de comprar | Después de devolver una unidad | Después de reiniciar MySQL y reintentar |
| --- | ---: | ---: | ---: | ---: |
| Stock | 5 | 3 | 4 | 4 |
| Venta bruta | $0 | $20.000 | $20.000 | $20.000 |
| Monto devuelto | $0 | $0 | $10.000 | $10.000 |
| Venta neta | $0 | $20.000 | $10.000 | $10.000 |

El CSV devolvió 20000, 10000 y 10000 en las columnas de venta bruta, devolución y venta neta. Los reintentos usaron los mismos identificadores de compra y devolución.

### Figura 1. Boleta del caso de compra y devolución con MySQL

![Boleta 00000001 con $10.000 devueltos y una unidad disponible para devolución](boleta-caso-mysql.png)

**Nota.** Captura real de Chrome con la cuenta administradora, después de recargar la boleta. Muestra $10.000 devueltos y una unidad física por devolver.

## Integración de la academia

Ventas consulta Clases o Membresías por identificador para confirmar el precio de la oferta. Para los planes guarda los días y el límite semanal de la línea adquirida. Inscripciones comprueba el derecho del titular y usa un bloqueo transaccional al asignar el cupo. Repetir la solicitud conserva la reserva y cancelar libera el cupo. Retirar una clase conserva las reservas confirmadas. Los límites semanales se calculan con el calendario de Santiago.

El invitado conserva la cesta local. Al entrar con una cuenta, se fusionan las líneas por variante y se conserva la mayor cantidad. La cesta autenticada usa GET, POST, PUT y DELETE. Publicaciones entrega solo artículos visibles al visitante y reserva la gestión de borradores al administrador.

## Evidencia y reproducción

| Comprobación | Resultado |
| --- | --- |
| Spring Boot y MockMvc | 8 pruebas aprobadas. |
| Gateway | 5 pruebas aprobadas de enrutamiento y transporte HTTP. |
| Servicios en MySQL | 15 contratos Swagger comprobados y recorrido de compra, devolución, reintento y reinicio. |
| Jasmine/Karma | 285 pruebas aprobadas con API simulada. |
| Chrome con servicios reales | Boleta y CSV, publicaciones, cesta, reserva y cancelación, permisos y revisión de móvil y escritorio. |

Los comandos de arranque y las credenciales de demostración están en el [README del backend](../README.md). El [caso oficial](PRUEBA_OFICIAL.md) permite reproducir la compra y la devolución. El [recorrido de academia](prueba-academia.mjs) comprueba los servicios reales. Las demás capturas y el desglose de pruebas están en el [manual de usuario](https://github.com/MrEstebannn/frontend_evalucionfinalfullstack/blob/main/docs/MANUAL.md) y el [informe de cobertura](https://github.com/MrEstebannn/frontend_evalucionfinalfullstack/blob/main/docs/COBERTURA.md).

En una compra directa de clase, Inscripciones confirma el cupo con el UUID de la orden antes de que Ventas marque la boleta como Pagada. Una plaza ocupada rechaza la compra con 409. El checkout procesa una clase por orden y conserva el identificador en los reintentos.

La comprobación de cierre con H2 persistente envió en paralelo dos compras directas de una clase de un cupo a $5.000. Una devolvió 201 con boleta Pagada y una inscripción. La segunda devolvió 409. Repetir el UUID de la compra confirmada conservó la misma boleta y plaza. Tras eliminar INACTIVO se reinició solo Cupones y el código continuó ausente.

## Modelo de datos

### Figura 2. Relaciones de datos entre servicios

![Figura 2. Relaciones de datos entre servicios](figuras/modelo-datos.png)

**Nota.** Las líneas continuas indican relaciones JPA. Las líneas discontinuas representan referencias por identificador entre servicios.

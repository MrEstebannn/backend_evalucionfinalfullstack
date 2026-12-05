# APIs e integración · Hype Academic

## Servicios y rutas públicas

React llama a /api/v1 en Vite (5173). Vite reenvía al Gateway (8080), que traduce los alias y conserva el método, el cuerpo y el estado HTTP. Cada servicio Spring se ejecuta en su propio proceso y publica su contrato en /v3/api-docs y /swagger-ui/index.html.

Servicio | Puerto | Contrato público y función
--- | --- | ---
Autenticación | 8081 | /sesion/login, renovar, salir y me. Emite el JWT y renueva o revoca la sesión.
Cuentas | 8083 | /sesion/registro y /cuentas. Registro público con rol Cliente y CRUD de cuentas desde el panel.
Categorías | 8084 | /familias. Gestión de categorías y protección de las que tienen productos asociados.
Productos | 8085 | /articulos. Fichas, variantes, precios, categorías y edición con control de versión.
Inventario | 8086 | /existencias/{id} y /existencias/{id}/movimientos. Consulta, reservas, reposiciones y reintegros.
Compra heredada | 8082 | /ventas. Compra y boletas mientras se desarrolla la parte comercial de Matías.

### Identidad y permisos

El JWT vive en memoria del navegador. La cookie HttpOnly rota por /api/v1/sesion y permite recuperar la cuenta después de una recarga. Los servicios consultan la identidad autenticada y comprueban el rol. El vendedor consulta el saldo. El administrador puede registrar movimientos desde el Gateway.

### Persistencia y compatibilidad

Se conservan los esquemas de identidad y comercio. Cada proceso activa sus propios controladores. Las tablas compartidas mantienen las claves foráneas, las cuentas y los IDs anteriores. La compra llama a inventario por HTTP para reservar el lote. La ejecución local se verificó con H2 persistente. El proyecto también admite configuración JDBC para MySQL.

## Confirmación de una compra

Paso | Qué ocurre
--- | ---
1. Abrir la solicitud | React identifica el intento con un UUID. En la sesión de la pestaña conserva el identificador y una huella del pedido para reintentar tras una recarga.
2. Preparar la orden | Ventas valida precios, entrega y cantidades, guarda los datos originales de las líneas y deja la orden en estado interno Reservando.
3. Reservar inventario | La compra llama a POST /interno/inventario/reservas con credencial de servicio. Inventario bloquea los productos en orden, valida el stock y registra las cantidades como una sola transacción.
4. Confirmar la boleta | Al confirmar la reserva, la orden pasa a Pagada. Una falta de stock rechaza la operación. Si se pierde una respuesta, se retoma la solicitud con el mismo UUID. El servidor revisa las confirmaciones pendientes cada 30 segundos.

### Ejemplo de reposición

En el panel de stock crítico, un administrador suma 2 unidades a un artículo que tiene 5. React envía tipo REPOSICION, cantidad 2 y un UUID a POST /api/v1/existencias/{id}/movimientos. La respuesta incluye el ID del movimiento y saldoPosterior 7. Al repetir la misma solicitud, devuelve el mismo movimiento y conserva las 7 unidades.

Prueba de interrupción en una instalación limpia. Se detuvo inventario con el artículo 101 en stock 12. La compra devolvió 503 y el stock permaneció en 12. Al reiniciar inventario, el servidor confirmó la boleta 00000002 y el stock bajó a 11. Dos reintentos recuperaron la misma boleta con stock 11.

### Datos y movimientos anteriores

usuario y sesion conservan la cuenta y su sesión. categoria, producto y producto_tallas conservan el catálogo. orden y orden_items guardan la boleta. movimiento_stock conserva cantidades, tipo, UUID, referencia y saldo posterior cuando se conoce. Al arrancar por primera vez, la compra anterior reconstruye las reservas históricas sin tocar el stock. En la copia anterior, la boleta 00000004 siguió mostrando $20.000 y el artículo 111 conservó sus 3 unidades.

### Integración pendiente de Matías y Millaray

La devolución comercial se diseñó bajo POST /api/v1/ventas/{id}/devoluciones. Matías valida boleta, línea, cantidades y monto. Millaray conecta la pantalla y el reporte. El reintegro de inventario ya recibe la referencia al UUID de reserva y permite comprobar el saldo disponible.

## Pruebas y evidencia

Prueba | Resultado
--- | ---
Spring Boot / MockMvc | 6 de 6. Roles, registro, renovación, CRUD, compra y reversión, reintentos simultáneos y límite de reintegro.
Gateway / HTTP | 3 de 3. Traducción, cabeceras de sesión, respuesta y verbos CRUD.
Contratos en ejecución | 6 de 6. Cada uno de los cinco servicios de Esteban y el servicio de compra anterior publica sus rutas en un puerto distinto.
Jasmine / Karma | 272 de 272. Cobertura de líneas 88,36 %, ramas 80,59 %, funciones 83,83 % y sentencias 86,34 %.
Chrome / Playwright | 2 de 2. Compra con tres roles, recarga, boleta, CRUD desde el panel, reposición de stock y repetición del mismo movimiento.

### Figura 1. Boleta de la tienda de danza

![Figura 1. Boleta de la tienda de danza](boleta.png)

Nota. Captura de referencia de la evaluación anterior. Los datos de prueba son ficticios. El recorrido se volvió a ejecutar contra los servicios de esta versión.

### Reproducción en Windows

Desde el backend, ejecutar iniciar.ps1. Desde el frontend, npm ci y npm run dev. El README indica cómo probar un servicio por separado, inspeccionar Swagger y reproducir las pruebas con las credenciales locales.

## Procesos de la academia

Los cinco procesos de Millaray se ejecutan junto a los cinco de Esteban, los cinco de Matías y el Gateway adicional. La [matriz REST](API.md) incluye sus puertos, propietarios funcionales y alias. Clases mantiene oferta, horarios y cupos máximos. Inscripciones mantiene cupos ocupados y cancelaciones. Membresías almacena y administra planes. La vigencia se obtiene de cada línea pagada de Ventas y queda determinada por su fecha y duración registrada. Retirar un plan conserva las vigencias ya adquiridas. Carritos separa cestas por RUN. Publicaciones conserva los borradores y artículos visibles.

Una compra de academia sigue el recorrido React → Gateway → Ventas → catálogo de clases o planes. Ventas conserva el precio y los días confirmados en la línea. Inscripciones consulta la oferta publicada y los derechos vigentes para el RUN autenticado. Un bloqueo transaccional en la base de inscripciones serializa la asignación y la cancelación de cupos. El retiro conserva reservas confirmadas. Para reducir capacidad se retira la oferta y se crea otra.

La compra comercial del caso oficial usa retiro, sin cupón, stock inicial 5 y dos unidades a $10.000. Al confirmar baja a 3. Devolver una unidad suma $10.000 de reembolso, deja stock 4 y lleva la venta neta a $10.000. Ejecuta [el caso oficial](PRUEBA_OFICIAL.md) sobre una base limpia y compáralo con el CSV. El recorrido [de academia](prueba-academia.mjs) verifica el reintento de pago, la conservación del último cupo, la cancelación, el carrito y noticias por Gateway.
## Resultado comprobado en MySQL

Motor MySQL Community Server 8.4.13. Los quince perfiles publicaron sus contratos Swagger. Sobre un esquema limpio, el caso principal generó la boleta 00000001 con un total de $20.000. Inventario pasó de 5 a 3 al comprar y a 4 al devolver una unidad. La devolución confirmó $10.000 y reportes calculó una venta neta de $10.000. El CSV devolvió 20000,10000,10000 en las columnas de ventas brutas, montos devueltos y ventas netas. Tras reiniciar MySQL y repetir ambos identificadores la boleta mantuvo los resultados.

Las capturas de boleta, reportes y vendedor están en el [manual de usuario](https://github.com/MrEstebannn/frontend_evalucionfinalfullstack/blob/main/docs/MANUAL.md).
La vigencia de un plan usa los días y el límite semanal guardados al comprar. Las reservas activas se cuentan desde el lunes a las 00:00 de America/Santiago. Cancelar libera el cupo de la clase y recupera la disponibilidad del plan para la semana. Una clase pagada individualmente permite reservar su propia oferta. El carrito expone GET, POST, PUT y DELETE bajo el alias cesta.
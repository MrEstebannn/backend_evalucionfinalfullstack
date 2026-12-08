# Hype Academic · Backend de la evaluación final

La parte de Esteban comprende autenticación y sesiones, cuentas y roles, categorías, productos e inventario. Cada servicio se ejecuta como un proceso Spring Boot con su puerto, perfil y contrato OpenAPI. Se despliegan desde el mismo JAR. Los cinco servicios comerciales de Matías y los cinco de Millaray están integrados. El Gateway se cuenta por separado.

## Inicio local en Windows

Con Node.js 22 o superior y un JDK 21 o superior, abre la terminal de VS Code en este repositorio y ejecuta:

~~~
.\iniciar.ps1
~~~

El lanzador reconoce el JDK de Android Studio, compila con Maven Wrapper e inicia los servicios y el Gateway. Deja abierta la terminal y arranca el [frontend](https://github.com/MrEstebannn/frontend_evalucionfinalfullstack) en otra. Ctrl+C detiene los procesos iniciados por ese lanzador.

| Componente | Puerto local | Responsabilidad |
| --- | --- | --- |
| Gateway | 8080 | Traducción de alias y transporte HTTP |
| Identidad | 8081 | Ingreso, JWT, renovación, revocación y perfil actual |
| Cuentas | 8083 | Registro público, permisos y mantenimiento de usuarios |
| Categorías | 8084 | Catálogo de familias y validación al eliminar una categoría en uso |
| Productos | 8085 | Fichas, precios, variantes y edición del catálogo |
| Inventario | 8086 | Existencias, reservas, reposiciones y control de cantidades reintegradas |
| Ventas y boletas | 8082 | Conserva órdenes históricas; consulta Productos, Cupones, Despachos e Inventario por HTTP |
| Devoluciones | 8087 | Reintegros idempotentes y consulta de historial por rol |
| Cupones | 8088 | Validación y administración de descuentos |
| Despachos | 8089 | Modalidades, tarifas históricas y seguimiento |
| Reportes | 8090 | Agregados de ventas/devoluciones y CSV |
| Clases | 8091 | Oferta, horarios y capacidad |
| Membresías | 8092 | Planes y vigencias de las compras |
| Inscripciones | 8093 | Cupos, reservas y cancelaciones |
| Carritos | 8094 | Cesta persistente por cliente |
| Publicaciones | 8095 | Noticias y borradores |

En cada puerto Spring puedes abrir /swagger-ui/index.html y /v3/api-docs. Para arrancar un proceso por separado, por ejemplo inventario, ejecuta `.\iniciar.ps1 -Servicio inventario`. Las opciones son identidad, cuentas, categorias, productos, inventario, tienda, devoluciones, cupones, despachos, reportes, clases, membresias, inscripciones, carritos, publicaciones y gateway. Para una instalación nueva, usa primero el arranque completo que carga las categorías antes que sus productos. Cada perfil corre en un proceso separado desde el mismo JAR. Inicia el conjunto completo para que compra tenga Cupones y Despachos disponibles. Los servicios protegidos validan Bearer contra identidad.

## Datos y credenciales

Por defecto los servicios crean bases H2 persistentes en data/. Identidad y cuentas comparten el esquema de identidad. Categorías, productos, inventario y la compra anterior comparten el esquema comercial de la evaluación 3. H2 usa modo AUTO_SERVER de acceso local. El esquema compartido conserva las claves foráneas y los datos anteriores. La compra guarda primero su solicitud y llama a inventario por HTTP. La reserva completa y sus movimientos se confirman juntos en la transacción del servicio de inventario. El catálogo se inicializa una vez. El lanzador local guarda allí las claves iniciales del administrador y del vendedor. Usa admin@duoc.cl o vendedor@duoc.cl según el rol. El registro público crea una cuenta Cliente. Los archivos de data/ quedan excluidos de Git.

Para MySQL, compose.yaml inicia un servidor local en 3307 con la variable DB_PASSWORD. Define DB_USER y las URLs JDBC con IDENTIDAD_DB_URL y TIENDA_DB_URL si usas dos esquemas existentes. DB_URL permite reutilizar un esquema MySQL compartido de la evaluación 3. El lanzador también reconoce el archivo local data/mysql-local.json de esa instalación. Las pruebas Spring usan H2. El informe de integración incluye el recorrido de compra y devolución en MySQL 8.4.13, con reintento después de reiniciar.

## Contrato del Gateway

| Alias bajo /api/v1 | Servicio | Recurso interno |
| --- | --- | --- |
| sesion/login, sesion/renovar, sesion/salir, sesion/me | Identidad | auth |
| sesion/registro | Cuentas | usuarios/registro |
| cuentas | Cuentas | usuarios |
| articulos | Productos | productos |
| familias | Categorías | categorias |
| existencias | Inventario | inventario |
| ventas | Ventas | ordenes |
| ventas/{id}/devoluciones | Devoluciones | ventas/{id}/devoluciones |
| devoluciones | Devoluciones | devoluciones |
| cupones | Cupones | cupones |
| despachos | Despachos | despachos |
| reportes | Reportes | reportes |
| agenda | Clases | clases |
| planes | Membresías | membresias |
| reservas | Inscripciones | inscripciones |
| cesta | Carritos | carritos |
| noticias | Publicaciones | publicaciones |

Las llamadas comerciales con Bearer se validan con el perfil vigente en identidad. El comprador queda registrado como una copia de sus datos en la boleta. La cookie HttpOnly tiene el path /api/v1/sesion. En HTTPS configura COOKIE_SECURE=true. La ruta concreta de devoluciones se enruta antes del alias general ventas.

## Inventario y boletas anteriores

GET /api/v1/existencias/{id} devuelve stock, mínimo y versión al administrador o vendedor. Para reponer desde el panel de stock crítico, el administrador envía POST /api/v1/existencias/{id}/movimientos con tipo REPOSICION, cantidad positiva y solicitud UUID. Reintentar con el mismo producto, UUID y contenido devuelve el mismo movimiento. Una solicitud con contenido distinto devuelve 409.

RESERVA descuenta unidades. LIBERACION y DEVOLUCION reponen unidades y requieren referencia al UUID de la reserva del producto. Los reintegros acumulados no pueden superar la cantidad reservada. El administrador puede consultar un movimiento por GET /api/v1/existencias/{id}/movimientos/{solicitud}. La compra anterior llama por HTTP a POST /interno/inventario/reservas con todas sus líneas físicas y el UUID original. El lanzador genera la credencial de servicio en data/clave-servicios.txt. Para ejecutar por separado en otra máquina, configura la misma variable HYPE_CLAVE_INTERNA e INVENTARIO_URL en los procesos correspondientes. El Gateway expone únicamente las rutas públicas.

Si inventario tarda o está detenido, la compra queda en estado interno Reservando y el usuario puede reintentar con el mismo UUID. El servicio de órdenes también retoma las operaciones pendientes cada 30 segundos. El inventario bloquea los artículos en orden estable y reconoce reintentos, incluso si se perdió la primera respuesta. Las boletas confirmadas pasan a Pagada y se muestran en el panel. Una reserva rechazada por falta de unidades queda fuera de las ventas. En compras con varias líneas del mismo producto se reservan juntas. Al primer arranque de tienda se reconstruyen las reservas de las boletas anteriores sin modificar las existencias. Una devolución comercial, su monto y sus efectos sobre los reportes se gestionan mediante Devoluciones y Reportes.

## Pruebas

~~~
.\mvnw.cmd test
node --test gateway/gateway.test.mjs
~~~

Las pruebas Maven usan el perfil integrado con H2 en memoria. Las del Gateway prueban transporte HTTP con servicios controlados. Con los procesos locales activos, `node --test gateway/servicios.local.test.mjs` comprueba que cada puerto publica exclusivamente su contrato de negocio. La suite Playwright del frontend verifica los procesos reales a través del navegador.

## Trabajo compartido

Esteban mantiene sus cinco servicios y el Gateway. Matías mantiene ventas, devoluciones, cupones, despachos y reportes. Millaray mantiene clases, membresías, inscripciones, carritos y publicaciones. Millaray cierra los cinco documentos y los README con las pruebas y contratos entregados por el equipo.

El [informe de integración vigente](docs/APIs%20e%20integraci%C3%B3n.md) documenta los quince servicios. El ERS se conserva en el frontend. Matías implementó los cinco servicios comerciales. Los quince contratos vigentes se descargan desde [Documentación de APIs](docs/API.md). El borrador comercial de Matías queda como referencia en [OpenAPI](docs/CONTRATOS_MATIAS.openapi.yaml); la carga MySQL está en [matias-init.sql](database/matias-init.sql), y el [caso oficial](docs/PRUEBA_OFICIAL.md) incluye compra, reintentos, devolución e informe tras reiniciar. Las bases independientes se configuran mediante CUPONES_DB_URL, DESPACHOS_DB_URL, DEVOLUCIONES_DB_URL y REPORTES_DB_URL. El histórico de boletas sigue en TIENDA_DB_URL.

El servicio de [publicaciones](docs/PUBLICACIONES.md) se inicia con el perfil publicaciones (8095) y se expone mediante el alias noticias.

## Academia

El lanzador completo inicia quince procesos de negocio más el Gateway. Para arrancar por separado usa los perfiles clases (8091), membresias (8092), inscripciones (8093), carritos (8094) y publicaciones (8095). Se pueden configurar CLASES_DB_URL, MEMBRESIAS_DB_URL, INSCRIPCIONES_DB_URL, CARRITOS_DB_URL y PUBLICACIONES_DB_URL para apuntar a esquemas MySQL. Si defines DB_URL los perfiles de academia reutilizan ese esquema con tablas propias. Las URLs de servicios del Gateway se pueden configurar con CLASES_URL, MEMBRESIAS_URL, INSCRIPCIONES_URL, CARRITOS_URL y PUBLICACIONES_URL.

Ejecuta `node docs/prueba-academia.mjs` desde el backend con todos los procesos activos. Para obtener las cifras de la prueba comercial oficial, ejecuta primero `./docs/prueba-oficial.ps1` sobre datos limpios.

Consulta [Documentación de APIs](docs/API.md), [Publicaciones](docs/PUBLICACIONES.md) y [APIs e Integración](docs/APIs%20e%20integraci%C3%B3n.md).
En PowerShell, configura las URLs MySQL de Cupones, Despachos, Devoluciones y Reportes mediante CUPONES_DB_URL, DESPACHOS_DB_URL, DEVOLUCIONES_DB_URL y REPORTES_DB_URL. Usa esquemas propios o la URL de un esquema local de prueba. Configura DB_USER y DB_PASSWORD para esos esquemas. Inicia desde una base limpia si deseas reproducir totales exactos.

Para la cifra de la pauta en pantalla, usa `./docs/prueba-oficial.ps1 -SoloPrincipal`. La ruta mixta incluye una segunda compra con cupón y cambia los agregados. Ejecuta `./docs/prueba-oficial.ps1 -SoloPrincipal -Reintentar` tras el reinicio antes de adquirir membresías en la misma fecha.
La semilla de cupones se ejecuta una vez. Las bajas posteriores se conservan al reiniciar. La compra individual de una clase confirma un cupo antes de emitir la boleta pagada. La suite Maven usa H2 y la comprobación anterior de la entrega incluye MySQL 8.4.13. Consulta el [informe vigente en PDF](docs/APIs%20e%20integraci%C3%B3n.pdf).

El ingreso acepta contraseñas de 4 a 10 caracteres. El lanzador adecúa las claves de las cuentas locales preexistentes cuando coinciden con sus hashes. Las cuentas creadas con claves más largas pueden recibir una nueva contraseña desde administración. Los importes de catálogo, boletas y devoluciones conservan dos decimales. Cancelar la orden de una clase libera su cupo antes de guardar el estado Cancelada.

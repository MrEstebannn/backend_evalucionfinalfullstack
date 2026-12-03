# Hype Academic · Backend de la evaluación final

La parte de Esteban comprende autenticación y sesiones, cuentas y roles, categorías, productos e inventario. Cada servicio se ejecuta como un proceso Spring Boot con su puerto, perfil y contrato OpenAPI. Se despliegan desde el mismo JAR. El servicio de compras anterior sigue atendiendo las órdenes mientras Matías desarrolla su parte. El Gateway se cuenta por separado.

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
| Tienda anterior | 8082 | Compra transaccional, órdenes y consulta de boletas |

En cada puerto Spring puedes abrir /swagger-ui/index.html y /v3/api-docs. Para arrancar un proceso por separado, por ejemplo inventario, ejecuta `.\iniciar.ps1 -Servicio inventario`. Las opciones son identidad, cuentas, categorias, productos, inventario, tienda y gateway. Para una instalación nueva, usa primero el arranque completo que carga las categorías antes que sus productos. Los servicios con operaciones restringidas validan el Bearer contra identidad. El registro de clientes pasa por cuentas.

## Datos y credenciales

Por defecto se crean dos bases H2 persistentes en data/. Identidad y cuentas comparten el esquema de identidad. Categorías, productos, inventario y la compra anterior comparten el esquema comercial de la evaluación 3. H2 usa modo AUTO_SERVER de acceso local. El esquema compartido conserva las claves foráneas y los datos anteriores. La compra guarda primero su solicitud y llama a inventario por HTTP. La reserva completa y sus movimientos se confirman juntos en la transacción del servicio de inventario. El catálogo se inicializa una vez. El lanzador local guarda allí las claves iniciales del administrador y del vendedor. Usa admin@duocuc.cl o vendedor@duocuc.cl según el rol. El registro público crea una cuenta Cliente. Los archivos de data/ quedan excluidos de Git.

Para MySQL, compose.yaml inicia un servidor local en 3307 con la variable DB_PASSWORD. Define DB_USER y las URLs JDBC con IDENTIDAD_DB_URL y TIENDA_DB_URL si usas dos esquemas existentes. DB_URL permite reutilizar un esquema MySQL compartido de la evaluación 3. El lanzador también reconoce el archivo local data/mysql-local.json de esa instalación. La verificación documentada de esta versión usa H2.

## Contrato del Gateway

| Alias bajo /api/v1 | Servicio | Recurso interno |
| --- | --- | --- |
| sesion/login, sesion/renovar, sesion/salir, sesion/me | Identidad | auth |
| sesion/registro | Cuentas | usuarios/registro |
| cuentas | Cuentas | usuarios |
| articulos | Productos | productos |
| familias | Categorías | categorias |
| existencias | Inventario | inventario |
| ventas | Tienda anterior | ordenes |

Las llamadas de tienda con Bearer se validan con el perfil vigente en identidad. El comprador queda registrado como una copia de sus datos en la boleta. La cookie HttpOnly tiene el path /api/v1/sesion. En HTTPS configura COOKIE_SECURE=true.

## Inventario y boletas anteriores

GET /api/v1/existencias/{id} devuelve stock, mínimo y versión al administrador o vendedor. Para reponer desde el panel de stock crítico, el administrador envía POST /api/v1/existencias/{id}/movimientos con tipo REPOSICION, cantidad positiva y solicitud UUID. Reintentar con el mismo producto, UUID y contenido devuelve el mismo movimiento. Una solicitud con contenido distinto devuelve 409.

RESERVA descuenta unidades. LIBERACION y DEVOLUCION reponen unidades y requieren referencia al UUID de la reserva del producto. Los reintegros acumulados no pueden superar la cantidad reservada. El administrador puede consultar un movimiento por GET /api/v1/existencias/{id}/movimientos/{solicitud}. La compra anterior llama por HTTP a POST /interno/inventario/reservas con todas sus líneas físicas y el UUID original. El lanzador genera la credencial de servicio en data/clave-servicios.txt. Para ejecutar por separado en otra máquina, configura la misma variable HYPE_CLAVE_INTERNA e INVENTARIO_URL en los procesos correspondientes. El Gateway expone únicamente las rutas públicas.

Si inventario tarda o está detenido, la compra queda en estado interno Reservando y el usuario puede reintentar con el mismo UUID. El servicio de órdenes también retoma las operaciones pendientes cada 30 segundos. El inventario bloquea los artículos en orden estable y reconoce reintentos, incluso si se perdió la primera respuesta. Las boletas confirmadas pasan a Pagada y se muestran en el panel. Una reserva rechazada por falta de unidades queda fuera de las ventas. En compras con varias líneas del mismo producto se reservan juntas. Al primer arranque de tienda se reconstruyen las reservas de las boletas anteriores sin modificar las existencias. Una devolución comercial, su monto y sus efectos sobre los reportes corresponden al servicio que desarrollará Matías.

## Pruebas

~~~
.\mvnw.cmd test
node --test gateway/gateway.test.mjs
~~~

Las pruebas Maven usan el perfil integrado con H2 en memoria. Las del Gateway prueban transporte HTTP con servicios controlados. Con los procesos locales activos, `node --test gateway/servicios.local.test.mjs` comprueba que cada puerto publica exclusivamente su contrato de negocio. La suite Playwright del frontend verifica los procesos reales a través del navegador.

## Trabajo compartido

Esteban mantiene sus cinco servicios y el Gateway. Matías desarrolla ventas, devoluciones, cupones, despachos y reportes. Millaray desarrolla clases, membresías, inscripciones, carritos y publicaciones. Millaray cierra los cinco documentos y los README con las pruebas y contratos entregados por el equipo.

El [informe de integración](docs/APIs%20e%20integraci%C3%B3n.pdf) tiene una [versión editable](docs/APIs%20e%20integraci%C3%B3n.md). El ERS se conserva en el frontend. El contrato reservado para Matías y Millaray es POST /api/v1/ventas/{id}/devoluciones. El adaptador React recibe la línea original, la cantidad y el UUID estable de la solicitud.

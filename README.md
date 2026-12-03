# Hype Academic · Backend de la evaluación final

La tienda y el servicio de identidad se ejecutan en dos procesos Spring Boot con el mismo JAR y perfiles distintos. Cada perfil registra sus propios controladores, repositorios y entidades. Un Gateway HTTP en Node publica el contrato que consume React.

## Inicio local en Windows

Con Node.js 22 o superior y un JDK 21 o superior, abre la terminal de VS Code en este repositorio y ejecuta:

~~~
.\iniciar.ps1
~~~

El lanzador reconoce el JDK de Android Studio, compila con Maven Wrapper y espera a que ambos servicios respondan antes de iniciar el Gateway. Mantén abierta la terminal. Ctrl+C detiene los procesos. Abre el [frontend](https://github.com/MrEstebannn/frontend_evalucionfinalfullstack) en una segunda terminal.

| Componente | Dirección local | Responsabilidad |
| --- | --- | --- |
| Gateway | http://127.0.0.1:8080/api/v1 | Entradas públicas del frontend |
| Identidad | http://127.0.0.1:8081/swagger-ui/index.html | Cuentas, login, renovación y revocación |
| Tienda | http://127.0.0.1:8082/swagger-ui/index.html | Catálogo, inventario y órdenes |

Los dos contratos OpenAPI están en /v3/api-docs de cada servicio. En Swagger de identidad utiliza POST /api/v1/auth/login. Con el accessToken puedes usar **Authorize** en la documentación de cualquiera de los dos servicios. La renovación de la cookie se demuestra desde React por el alias público.

## Datos y credenciales

Por defecto se crean dos bases H2 persistentes en data/. El catálogo se inicializa una vez. El lanzador local guarda allí las claves iniciales del administrador y del vendedor. Usa admin@duocuc.cl o vendedor@duocuc.cl según el rol. El registro público crea una cuenta Cliente. Los archivos de data/ quedan excluidos de Git.

Para MySQL, compose.yaml inicia un servidor local en 3307 con la variable DB_PASSWORD. Define DB_USER y las URLs JDBC con IDENTIDAD_DB_URL y TIENDA_DB_URL si usas dos esquemas existentes. DB_URL permite reutilizar un esquema MySQL compartido de la evaluación 3. El lanzador también reconoce el archivo local data/mysql-local.json de esa instalación. La verificación documentada de esta versión usa H2.

## Contrato del Gateway

| Alias bajo /api/v1 | Servicio | Recurso interno |
| --- | --- | --- |
| sesion | Identidad | auth |
| cuentas | Identidad | usuarios |
| articulos | Tienda | productos |
| familias | Tienda | categorias |
| ventas | Tienda | ordenes |

Las llamadas de tienda con Bearer se validan con el perfil vigente en identidad. El comprador queda registrado como una copia de sus datos en la boleta. La cookie HttpOnly tiene el path /api/v1/sesion. En HTTPS configura COOKIE_SECURE=true.

## Pruebas

~~~
.\mvnw.cmd test
node --test gateway/gateway.test.mjs
~~~

Las pruebas Maven usan el perfil integrado con H2 en memoria. Las del Gateway prueban transporte HTTP con servicios controlados. La suite Playwright del frontend verifica los procesos reales a través del navegador.

## Trabajo compartido

Esteban mantiene la integración y el documento de APIs e Integración. El ERS está en el frontend. Matías trabaja en la lógica de ventas y la documentación de APIs. El contrato reservado para su devolución es POST /api/v1/ventas/{id}/devoluciones. Recibe solicitud (UUID para reintentos), linea (posición desde cero en la boleta original) y cantidad. La respuesta acordada para el frontend es la boleta actualizada. La implementación de esa operación y sus reglas de negocio corresponde a la siguiente integración del equipo.

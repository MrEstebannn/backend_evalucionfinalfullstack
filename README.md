# Hype Academic · Backend

API REST de la tienda de danza. Incluye catálogo, usuarios, órdenes, control de inventario y autenticación con Spring Security.

## Ejecutar en Windows

Desde esta carpeta, con un JDK 21 o superior:

```powershell
.\iniciar.ps1
```

El script también reconoce el JDK incluido con Android Studio. En la primera ejecución crea dos claves aleatorias en `data/cuentas-locales.json`. Los correos iniciales son `admin@duocuc.cl` y `vendedor@duocuc.cl`. Las variables `HYPE_ADMIN_PASSWORD` y `HYPE_SELLER_PASSWORD` permiten elegir sus claves antes del primer arranque. El registro de la tienda crea cuentas de cliente.

El servidor escucha en `http://127.0.0.1:8080`. Abre [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html) para probar los endpoints de `/api/v1`. Ejecuta `POST /api/v1/auth/login` y copia `accessToken` al botón **Authorize** para realizar operaciones con el rol de esa cuenta.

## Base de datos

Esta copia admite MySQL mediante `DB_URL`, `DB_USER` y `DB_PASSWORD`. En el equipo de desarrollo, el lanzador reconoce los ajustes privados de la instancia MySQL local en `data/mysql-local.json`. Un clon nuevo sin configuración utiliza H2 persistente en `data/`.

Para iniciar MySQL 8.4 en otro equipo con Docker Compose:

```powershell
$env:DB_PASSWORD = [Guid]::NewGuid().ToString('N')
docker compose up -d --wait
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3307/hype?allowPublicKeyRetrieval=true&sslMode=PREFERRED'
$env:DB_USER = 'hype'
.\iniciar.ps1
```

Guarda la contraseña de MySQL de la primera ejecución para reutilizarla con ese volumen. Para usar un servidor MySQL existente, crea la base y configura las mismas variables con sus datos de conexión. Los datos de la aplicación se inicializan al primer arranque.

## Pruebas

```powershell
.\mvnw.cmd test
```

Las pruebas usan una base H2 en memoria, independiente de la tienda. Cubren las operaciones REST, roles, renovación y revocación de sesión, precios, reintentos y reversión del descuento de stock cuando se rechaza una compra.

## Sesión y compra

El JWT de acceso dura cinco minutos. Una cookie HttpOnly de renovación rota con cada uso y la sesión dura hasta ocho horas. El frontend y la API comparten origen mediante el proxy de Vite. En un despliegue HTTPS configura `COOKIE_SECURE=true` y sirve `/api` en el mismo origen que la web.

La compra admite clientes registrados e invitados. El servidor calcula precios, descuentos y envío, guarda la boleta y descuenta stock dentro de una transacción. La tarjeta se simula en el frontend.

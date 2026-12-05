# Caso oficial de Matías

## Preparación

1. Requiere JDK 21, Node 22 y MySQL 8.4. Desde `backend`, inicia MySQL con `docker compose up -d`; carga `database/matias-init.sql` con `mysql -h 127.0.0.1 -P 3307 -u hype -p hype < database/matias-init.sql`.
2. Antes de iniciar el backend, define `$env:DB_URL='jdbc:mysql://127.0.0.1:3307/hype?allowPublicKeyRetrieval=true&sslMode=PREFERRED'`, `$env:DB_USER='hype'`, `$env:DB_PASSWORD='tu-clave-local'` y asigna esa misma URL a `CUPONES_DB_URL`, `DESPACHOS_DB_URL`, `DEVOLUCIONES_DB_URL` y `REPORTES_DB_URL`. Conserva el esquema `hype`: allí permanecen las boletas anteriores; Ventas obtiene precios actuales de Productos por API.
3. Ejecuta `./iniciar.ps1` en una terminal y `npm ci; npm run dev` en otra. El gateway queda en 8080, el cliente en 5173. Las URL Swagger de Matías son `http://localhost:{8082,8087,8088,8089,8090}/swagger-ui/index.html`.
4. En un esquema de prueba sin otras ventas del día, ejecuta `./docs/prueba-oficial.ps1` desde la carpeta backend. Crea producto de $10.000 con stock 5 y Cliente; compra 2 con retiro; devuelve 1; comprueba stock 3→4, boleta $20.000 e informe $20.000 bruto, $10.000 devuelto y $10.000 neto. Luego prueba compra con HYPE10 y devuelve una unidad; el monto prorrateado es $7.500 y el stock queda 3. Conserva UUID en `data/matias-caso.json`.
5. Detén el lanzador con Ctrl+C, vuelve a iniciarlo y ejecuta `./docs/prueba-oficial.ps1 -Reintentar`. Repite ambos pedidos y reembolsos; las cifras siguen iguales, el neto del período queda $17.500 y el stock final sigue 3.

## Aserciones adicionales

- El script valida cupón HYPE10, vencido, inactivo y subtotal insuficiente; retiro $0 y domicilio sin dirección; rechazo de cantidad excesiva y permiso de Cliente para el reporte.
- Para permisos, solo el Administrador puede registrar devoluciones y cambiar el estado de un despacho. Administrador y Vendedor consultan el historial completo de devoluciones; Cliente consulta solo las propias.
- Para recuperar Inventario: detén solo ese proceso después de que la venta quede en `Reservando`; el servicio de ventas reintenta cada 30 segundos. Restáuralo y reenvía el mismo UUID de venta dos veces. Inventario conserva la reserva única por `solicitud` y producto.
- Para comprobar devolución con cupón, compra una línea con cupón HYPE10, reembolsa sus unidades de una en una y verifica que la suma no exceda el neto histórico de esa línea. La regla usa prorrateo por monto bruto de línea: división entera hacia abajo en las primeras líneas y residuo en la última. El reembolso de unidades aplica redondeo HALF_UP acumulado; la última unidad recibe el residuo exacto.

El caso está automatizado como script y documentado. La ejecución real depende de servicios/MySQL locales. Ver las respuestas y salidas en la consola; la boleta conserva su precio y tarifa originales aunque cambien Productos o Despachos.

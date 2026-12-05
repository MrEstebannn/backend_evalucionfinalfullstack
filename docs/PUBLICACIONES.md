# Publicaciones de la academia

El perfil de Spring Boot `publicaciones` se inicia en 8095 con `.\iniciar.ps1 -Servicio publicaciones`. El Swagger del proceso está en http://127.0.0.1:8095/swagger-ui/index.html. Para utilizar la tienda, inicia también identidad, cuentas y Gateway o ejecuta el lanzador completo.

| Método | Alias del Gateway | Permiso | Resultado |
| --- | --- | --- | --- |
| GET | /api/v1/noticias | Público | 200, listado publicado |
| GET | /api/v1/noticias/{id} | Público | 200, artículo publicado |
| GET | /api/v1/noticias/gestion | Administrador | 200, borradores y publicaciones |
| POST | /api/v1/noticias | Administrador | 201, artículo creado |
| PUT | /api/v1/noticias/{id} | Administrador | 200, artículo actualizado |
| DELETE | /api/v1/noticias/{id} | Administrador | 204 |

POST y PUT reciben `titulo`, `resumen`, `imagen` (ruta /img/ o HTTPS), `texto` y `publicada`. Una entrada inválida da 400. Las rutas protegidas exigen sesión y rol. Un borrador solicitado desde la tienda devuelve 404, igual que un artículo inexistente.

El servicio posee la tabla `academia_publicaciones`. En local usa H2 persistente y admite MySQL con `PUBLICACIONES_DB_URL`, `DB_USER` y `DB_PASSWORD`. En la primera instalación incorpora los dos artículos originales.

Para demostrar el CRUD, ingresa como administrador, abre Publicaciones, crea un borrador y comprueba que figura en el panel. Edítalo, marca Visible en la tienda y abre Noticias & Blogs. Recarga el listado y abre el artículo. Elimínalo desde el panel y vuelve a cargar la tienda.
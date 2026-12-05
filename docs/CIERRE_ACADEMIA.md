# Plan de integración de la academia

Los repositorios parten de dafa5de en backend y f42efeb en frontend. El anexo de evaluación admite tres integrantes y exige dos enlaces públicos, dos archivos comprimidos, cinco documentos y una defensa de 15 minutos seguida de 5 minutos de preguntas. La observación del profesor admite ejecución local y exige que cada CRUD use GET, POST, PUT y DELETE desde React mediante alias del Gateway.

| Orden | Módulo | Criterio de aceptación |
| --- | --- | --- |
| 1 | Publicaciones | Crear borrador, publicar, recargar, retirar el artículo y verificar permisos |
| 2 | Clases | Mantener oferta, horario y capacidad desde el panel, con consulta pública de la oferta |
| 3 | Membresías | Mantener planes y activar una sola vigencia por compra confirmada pese a reintentos |
| 4 | Inscripciones | Verificar titular y derecho de inscripción, cancelar y asegurar el último cupo ante concurrencia |
| 5 | Carritos | Recuperar artículos al iniciar sesión, combinar con el carrito invitado sin repetir la fusión y usar los precios de Ventas al pagar |

Para clases, inscripciones debe conservar la propiedad de las reservas y coordinar cualquier reducción o retiro con el servicio de clases. Para membresías e inscripciones debe fijarse con Ventas el identificador estable de compra y línea, la titularidad, el precio confirmado y la recuperación ante fallos. El Gateway debe publicar alias distintos de los recursos internos. El carrito necesita una política de fusión al iniciar sesión y enviar cantidades e identificadores de artículos al checkout.

Boletas y reportes deben reutilizar el contrato comercial existente. El caso de aceptación compra dos unidades de $10.000 con stock inicial 5, retiro y sin cupón. Al devolver una unidad, el stock debe quedar en 4, el monto devuelto en $10.000 y la venta neta en $10.000 tanto en pantalla como en CSV. Repetir el mismo identificador y recargar la boleta debe conservar esas cifras.

El cierre requiere un recorrido integrado con MySQL, reinicio para verificar persistencia, pruebas Jasmine/Karma, cobertura, compilación y Chrome en escritorio y móvil. A partir de esa misma versión se actualizan ERS, manual con capturas, cobertura, documentación de APIs, APIs e Integración y ambos README. Cada figura lleva número, título, borde negro de 1 px y nota. Los ZIP se generan desde los commits probados.
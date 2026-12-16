# Documentación técnica

| Guía | Contenido |
| --- | --- |
| [Desarrollo local](DESARROLLO.md) | Requisitos, conexión con PostgreSQL, variables de entorno y ejecución en VS Code o terminal. |
| [API](API.md) | Endpoints implementados, objetos JSON, permisos y reglas de inventario. |
| [Sesiones](SESIONES.md) | Cookies, CSRF, alcance de laboratorio y configuración de acceso. |
| [Instalación y respaldo](../despliegue/README.md) | Construcción desde el repositorio, base limpia, cuenta inicial y respaldo. |
| [Cambios de esquema](../backend/src/main/resources/db/manual/README.md) | Scripts manuales para actualizar una base existente. |
| [Verificación](VERIFICACION.md) | Pruebas automatizadas, comprobaciones realizadas y aceptación de una instalación. |

La definición OpenAPI está en [openapi.yaml](../backend/src/main/resources/META-INF/openapi.yaml) y el cliente HTTP de React en [api.js](../src/services/api.js). Las guías describen el código incluido en este repositorio.

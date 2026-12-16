# Sesiones y cookies del sistema

El backend integrado utiliza sesiones de servidor con cookies y protección CSRF. La implementación está en `backend/src/main/java/sv/edu/uso/inventario/security/`; el cliente React la utiliza desde `src/services/api.js`.

## Desarrollo local

La guía de integración utiliza el frontend en `http://127.0.0.1:5173` y la API en `http://127.0.0.1:8081/api`, con `PORT=8081` en el backend. Configure ambos puertos de forma coherente siguiendo [INTEGRACION.md](INTEGRACION.md).

Todas las solicitudes del cliente incluyen `credentials: "include"`. El navegador conserva las cookies enviadas por el servidor. El frontend mantiene el usuario autenticado en su estado y no guarda el identificador de sesión en `localStorage`.

## Cookies establecidas al iniciar sesión

| Cookie | Configuración | Uso |
| --- | --- | --- |
| `INVENTARIO_SESSION` | `HttpOnly`, `SameSite=Lax`, `Path=/api` | Identificar la sesión autenticada; JavaScript no la lee. |
| `XSRF-TOKEN` | Sin `HttpOnly`, `SameSite=Lax`, `Path=/` | Permitir que el cliente envíe `X-XSRF-TOKEN` en las escrituras. |

Las cookies no declaran `Domain`. La sesión y sus cookies tienen una duración de ocho horas. Los identificadores se generan de forma aleatoria al autenticar. Cerrar sesión invalida la sesión y expira ambas cookies.

Las sesiones se conservan en memoria del proceso Quarkus. Reiniciar el servicio cierra las sesiones existentes y requiere iniciar sesión nuevamente; la instalación actual utiliza una sola instancia del servicio.

## Escrituras y CSRF

El login no requiere un token CSRF previo. En las demás escrituras del cliente, `src/services/api.js` lee `XSRF-TOKEN` y agrega su valor como `X-XSRF-TOKEN`.

El servidor compara el token de la cookie, el encabezado y el valor asociado a la sesión. Una sesión ausente o no válida recibe `401`; un token CSRF incorrecto recibe `403`. El frontend detiene la operación si falta el token y solicita iniciar sesión nuevamente.

## CORS y publicación

En desarrollo, `backend/src/main/resources/application.properties` permite los orígenes `http://127.0.0.1:5173` y `http://localhost:5173` con credenciales. Use el mismo nombre de host para frontend y API durante una sesión; cambiar entre `localhost` y `127.0.0.1` cambia el host de las cookies.

En Docker, Nginx sirve la aplicación y reenvía `/api/` al servicio, de modo que ambos se consultan desde el mismo origen. La configuración de prueba escucha únicamente en el servidor local y utiliza un túnel SSH con `SESSION_COOKIE_SECURE=false`. Para publicar acceso HTTPS directo, la configuración corresponde a cookies seguras y al alcance de red autorizado. Consulte [la guía de instalación](../despliegue/README.md).

## Verificación

1. Iniciar sesión desde el navegador y recargar la página.
2. Comprobar que `/auth/me` recupera la cuenta autenticada.
3. Revisar que las cookies tengan los atributos indicados y que una escritura envíe `X-XSRF-TOKEN`.
4. Confirmar que la operación actualiza el inventario y el historial.
5. Cerrar sesión y comprobar que `/auth/me` devuelve `401`.

El contrato de rutas y permisos está en [README-frontend-integracion.md](README-frontend-integracion.md).

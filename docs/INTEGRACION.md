# Integración del frontend con el backend

El backend Quarkus ya existe por separado. Esta guía describe el cliente actual implementado en `src/services/api.js`; la referencia detallada del contrato está en `README-frontend-integracion.md`.

Para los requisitos de cookies de sesión, CSRF y CORS del backend, consulta [README-sesion-y-cookies.md](./README-sesion-y-cookies.md).

## Archivos a revisar primero

- `src/services/api.js`: todas las solicitudes HTTP y su URL base.
- `src/services/index.js`: selecciona modo `demo` o `api`.
- `src/context.jsx`: recupera la sesión y carga el snapshot tras autenticarse.
- `src/data/seed.js`: ejemplo completo de los objetos que usan las pantallas y catálogos de interfaz.
- `src/domain/permissions.js`: roles que interpreta la interfaz.

## Configuración local

Copiar `.env.example` a `.env.local`, establecer `VITE_DATA_MODE=api` y ajustar `VITE_API_URL` al prefijo real del servidor. Reiniciar Vite. Las variables `VITE_` son públicas en el navegador; no colocar allí credenciales de PostgreSQL ni secretos.

## Solicitudes actuales

Todas las rutas son relativas a `VITE_API_URL`.

| Método | Ruta | Uso |
| --- | --- | --- |
| GET | `/auth/me` | Recupera el usuario autenticado; 401 si no hay sesión |
| POST | `/auth/login` | Recibe `{ email, password }`, devuelve el usuario |
| POST | `/auth/logout` | Cierra la sesión; admite respuesta 204 |
| PUT | `/auth/profile` | Recibe `{ name, email, photoUrl }`, devuelve usuario actualizado |
| GET | `/inventory/snapshot` | Devuelve `{ labs, items, movements, users }` |
| POST | `/items` | Recibe los datos del artículo y devuelve el artículo creado con `id` |
| POST | `/movements` | Registra el movimiento y devuelve el resultado confirmado |
| POST | `/users` | Registra un instructor y devuelve el usuario público |

El navegador guarda automáticamente las cookies enviadas por Quarkus porque todas las solicitudes usan `credentials: "include"`. La cookie `INVENTARIO_SESSION` debe ser `HttpOnly` y la configura el backend; `XSRF-TOKEN` debe poder leerse desde el frontend para enviarse como `X-XSRF-TOKEN` en escrituras. El cliente muestra un error explícito si falta ese token.

Vite escucha por defecto en `http://127.0.0.1:5173`; usa también `127.0.0.1` en `VITE_API_URL` para que las cookies pertenezcan al mismo host. No mezcles `localhost` con `127.0.0.1`.

Si las rutas difieren, ajustar el adaptador `api.js`. Si hay endpoints separados para laboratorios, productos y movimientos, `snapshot()` puede consultarlos y construir el objeto que esperan las pantallas.

## Formato para las pantallas

Los IDs se comparan con valores de las rutas del navegador. Convertir a strings todos los IDs y sus referencias (`id`, `labId`, `itemId`, etc.) si el backend devuelve números. Las cantidades deben ser números.

Usuario de sesión y respuesta del login:

```json
{
  "id": "1",
  "name": "Nombre del administrador",
  "email": "correo@universidad.edu.sv",
  "role": "admin",
  "active": true,
  "photoUrl": ""
}
```

`role` debe ser `admin` o `instructor`. Mapear los nombres o códigos del backend cuando sean diferentes. No devolver contraseñas ni hashes.

El snapshot utiliza cuatro arrays: `labs`, `items`, `movements` y `users`. Usar arrays vacíos cuando no haya registros. `users` corresponde a la administración de instructores; para un instructor se puede devolver vacío. La forma completa de laboratorios, artículos y movimientos está en `src/data/seed.js` y en el contrato adjunto.

Los laboratorios tienen `locations` como array de nombres y `storageType` (`bodega` o `uso_directo`). El cuarto laboratorio mantiene inventario aunque no tenga bodega. La interfaz muestra Laboratorios.

Los artículos incluyen `area`, `category`, `capacity`, `material` y, para kits, `kitKind` y `kitContents`. Un kit se contabiliza completo con unidad `kit`. Estados persistentes permitidos: `Disponible`, `Dañado`, `Dado de baja`. Las alertas de mínimo y vencimiento las calcula la interfaz.

## Autenticación y CORS

El cliente actual envía `credentials: include` y está preparado para sesión con cookies. Si el backend usa JWT, adaptar la autenticación, restauración de sesión y encabezados en `api.js` según su implementación.

Cuando los orígenes son distintos, el servidor debe aceptar el origen exacto que muestre Vite y, para cookies, permitir credenciales. No combinar credenciales con origen `*`. Usar el mismo nombre de host durante la prueba (`localhost` o `127.0.0.1`) y verificar la política de cookies del servidor.

Los errores se esperan en JSON con `{ "message": "Descripción del error" }`. Adaptar su lectura si el backend usa otro formato.

## Operaciones y permisos

El administrador gestiona artículos, movimientos y registro de instructores. El instructor actualmente consulta y registra consumos. El backend debe validar los permisos de todas las solicitudes y resolver las operaciones de stock de forma transaccional.

Las reglas locales del modo demo orientan la interfaz; la autorización y la integridad del inventario corresponden al servidor.

## Recorrido de comprobación

1. Iniciar sesión con una cuenta real del backend y recargar la página para comprobar la restauración de la sesión.
2. Consultar los cuatro laboratorios y recorrerlos con las flechas; cada uno muestra sus propios artículos.
3. Registrar un artículo y un movimiento. Comprobar el saldo actualizado y el historial.
4. Revisar faltantes bajo el mínimo y exportar un CSV.
5. Editar el perfil y registrar un instructor como administrador.
6. Iniciar sesión como instructor y confirmar sus permisos en el servidor.
7. Cerrar sesión y comprobar que se pierde el acceso a las pantallas privadas.

La conexión debe validarse contra el backend y PostgreSQL reales antes de considerarla aprobada. Ejecutar el recorrido de comprobación de esta guía y resolver cualquier diferencia de DTO observada.

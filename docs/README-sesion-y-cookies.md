# Integración de sesión y cookies: requisitos para el backend

Este documento define lo que debe implementar el backend Quarkus para que el frontend React/Vite pueda iniciar sesión, conservarla y enviar solicitudes protegidas de forma segura.

## Configuración local del frontend

El frontend usa por defecto `http://127.0.0.1:5173` y apunta la API a `http://127.0.0.1:8080/api`:

```dotenv
VITE_DATA_MODE=api
VITE_API_URL=http://127.0.0.1:8080/api
```

En desarrollo, abre el frontend con el mismo host que usa la API: `127.0.0.1`. No mezcles `localhost` y `127.0.0.1`, porque el navegador trata sus cookies por host.

El cliente envía `credentials: "include"` en sus solicitudes, almacena el usuario de sesión en el estado de la aplicación y lee la cookie CSRF para agregar el encabezado `X-XSRF-TOKEN`. No guarda el identificador de sesión en `localStorage` ni intenta crear cookies `HttpOnly`.

## Cookies que debe establecer el backend

Después de autenticar correctamente, `POST /api/auth/login` debe responder con el usuario público y enviar ambas cookies usando encabezados `Set-Cookie`. El navegador las guarda automáticamente porque el cliente usa `credentials: "include"`.

| Cookie | Atributos requeridos | Propósito |
|---|---|---|
| `INVENTARIO_SESSION` | `HttpOnly; SameSite=Lax; Path=/api` | Identifica la sesión. El frontend no debe poder leerla. |
| `XSRF-TOKEN` | Sin `HttpOnly`; `SameSite=Lax; Path=/` | Permite que el frontend obtenga el token y lo copie al encabezado de protección CSRF. |

Para ambas cookies:

- No establecer `Domain`; usar cookies host-only para el host que recibió la solicitud.
- En desarrollo por HTTP, no establecer `Secure`. En producción, usar HTTPS y establecer `Secure`.
- Definir una expiración coherente con la sesión. El contrato actual contempla una duración máxima de ocho horas.
- El valor CSRF debe ser aleatorio, difícil de predecir y vinculado a la sesión autenticada. No debe ser un valor fijo ni compartido entre usuarios.

`HttpOnly` solo puede establecerlo el servidor en `Set-Cookie`; JavaScript no puede agregarlo ni leer una cookie que tenga ese atributo. Por eso `INVENTARIO_SESSION` debe ser `HttpOnly`, pero `XSRF-TOKEN` debe permanecer accesible al frontend.

## Protección CSRF

El backend debe:

1. Exigir `X-XSRF-TOKEN` en las solicitudes autenticadas que modifican datos (`POST`, `PUT`, `PATCH` y `DELETE`).
2. Verificar que el valor del encabezado corresponda al token CSRF de la cookie y a la sesión activa. La presencia del encabezado por sí sola no es suficiente.
3. Eximir `POST /api/auth/login`, ya que todavía no existe una sesión autenticada que proteger.
4. Proteger `POST /api/auth/logout` con CSRF, invalidar la sesión en el servidor y expirar ambas cookies con los mismos nombres y rutas.
5. Rechazar solicitudes sin sesión con `401` y solicitudes con CSRF inválido con `403`, usando respuestas JSON.

El frontend ya agrega el encabezado en las escrituras. Si no puede leer `XSRF-TOKEN`, detiene la solicitud y muestra un error explícito; no debe intentar guardar el token como `HttpOnly`.

## CORS y credenciales

Para desarrollo, permitir explícitamente el origen:

```text
http://127.0.0.1:5173
```

Si también se va a abrir el frontend con `http://localhost:5173`, agregar ese origen por separado. El backend debe:

- Responder con el origen exacto permitido en `Access-Control-Allow-Origin`, nunca `*`.
- Enviar `Access-Control-Allow-Credentials: true`.
- Permitir los métodos usados por la API y las solicitudes `OPTIONS` de preflight.
- Permitir los encabezados `Accept`, `Content-Type` y `X-XSRF-TOKEN`.
- Incluir las cabeceras CORS también en las respuestas de error.

Los puertos distintos no impiden usar cookies si frontend y API usan el mismo host y esquema. Si en producción frontend y API quedan en sitios distintos, se debe acordar una configuración de cookies y despliegue específica; es preferible publicarlos bajo un mismo origen mediante un proxy HTTPS.

## Contrato de sesión para el frontend

| Solicitud | Comportamiento esperado |
|---|---|
| `POST /api/auth/login` | Recibe `{ "email": "...", "password": "..." }`. Si autentica, devuelve el usuario público y establece ambas cookies. Credenciales incorrectas: `401`. |
| `GET /api/auth/me` | Devuelve el usuario público para una sesión válida; si no existe o expiró, responde `401` JSON. |
| `POST /api/auth/logout` | Requiere sesión y CSRF; invalida la sesión, expira las cookies y devuelve `204` sin cuerpo. |
| Rutas protegidas de inventario | Requieren la cookie de sesión y autorización de backend; las escrituras requieren además CSRF. |

El usuario público puede incluir `id`, `name`, `email`, `role` o `roles`, `permissions`, `laboratoryIds`, `active` y `photoUrl` según el contrato de la API. Nunca debe incluir contraseña, hash ni identificador de sesión. El servidor es la autoridad para permisos y alcance de laboratorios.

## Sesiones en producción

El servidor debe invalidar la sesión al cerrar sesión y al expirar. Al autenticar, debe crear o rotar el identificador de sesión para evitar reutilizar una sesión previa al login. No registrar contraseñas, cookies, tokens CSRF ni identificadores de sesión en logs.

El almacenamiento en memoria puede servir para desarrollo con una sola instancia. En un despliegue con varias instancias, usar almacenamiento compartido de sesiones o una arquitectura equivalente para que cualquier instancia pueda validar la sesión.

## Verificación en navegador

1. Reiniciar Quarkus y Vite después de cambiar la configuración.
2. Abrir `http://127.0.0.1:5173` e iniciar sesión con una cuenta real del backend.
3. En las herramientas del navegador, revisar **Application/Storage → Cookies** para `http://127.0.0.1`.
4. Confirmar que `INVENTARIO_SESSION` existe y tiene `HttpOnly`, y que `XSRF-TOKEN` existe sin `HttpOnly`.
5. Confirmar en **Network** que `GET /api/auth/me` envía la cookie de sesión y responde `200`.
6. Confirmar que una escritura incluye `X-XSRF-TOKEN` y que al completarse actualiza los datos.
7. Cerrar sesión y comprobar que la siguiente llamada a `/api/auth/me` responde `401`.

Postman puede servir para probar el contrato y las cookies, pero no verifica por sí solo el comportamiento de CORS ni las restricciones de cookies del navegador. La validación final de sesión debe hacerse desde el frontend en el navegador.

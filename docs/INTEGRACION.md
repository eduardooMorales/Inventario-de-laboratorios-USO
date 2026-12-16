# Desarrollo e integración del sistema

Este repositorio contiene el frontend React en `src/` y el servicio Quarkus en `backend/`. PostgreSQL conserva los usuarios, catálogos, artículos y movimientos. El cliente HTTP actual está en `src/services/api.js`.

## Ejecución local en Windows

Requiere Node.js compatible con `package.json`, JDK 21, Maven 3.9 o posterior y una base PostgreSQL con el esquema del proyecto.

En una terminal, desde la raíz del repositorio:

```powershell
cd backend
```

Copie `backend/.env.example` a `backend/.env` y complete la contraseña local de PostgreSQL. El ejemplo del backend utiliza `PORT=8081`. Ejecute:

```powershell
mvn quarkus:dev
```

En otra terminal, desde la raíz del repositorio, copie `.env.example` a `.env.local` y configure:

```dotenv
VITE_DATA_MODE=api
VITE_API_URL=http://127.0.0.1:8081/api
```

```powershell
npm ci
npm run dev
```

Abra `http://127.0.0.1:5173`. Mantenga el mismo host (`127.0.0.1`) para la aplicación y la API; sus puertos pueden ser distintos. Reinicie Vite si cambia `.env.local`.

Si configura otro `PORT` en Quarkus, actualice `VITE_API_URL` con ese mismo puerto. Sin configurar `PORT`, el backend usa 8080. Las variables `VITE_` son públicas en el navegador y no deben contener credenciales de PostgreSQL.

## Datos y modo de ejecución

`VITE_DATA_MODE=api` utiliza la sesión y los datos del backend. Los errores de conexión se muestran al usuario; el cliente no sustituye una respuesta fallida por datos de demostración.

`VITE_DATA_MODE=demo` utiliza datos de ejemplo del navegador y permite recorrer las pantallas sin la base de datos. Las credenciales de demostración no corresponden al administrador de una instalación real.

## Solicitudes implementadas

Todas las rutas son relativas a `VITE_API_URL`.

| Método | Ruta | Uso |
| --- | --- | --- |
| GET | `/health` | Comprobación básica de respuesta del servicio. |
| POST | `/auth/login` | Autenticar y establecer las cookies de sesión. |
| GET | `/auth/me` | Recuperar el usuario autenticado. |
| POST | `/auth/logout` | Invalidar la sesión. |
| PUT | `/auth/profile` | Actualizar nombre, correo y fotografía del perfil. |
| GET | `/inventory/snapshot` | Consultar laboratorios, artículos, movimientos y usuarios según permisos. |
| GET | `/catalogs/inventory` | Obtener los catálogos del formulario de artículos. |
| POST | `/items` | Registrar un artículo y su existencia inicial. |
| POST | `/movements` | Registrar una operación del inventario. |
| POST | `/users` | Registrar una cuenta; la pantalla de administración crea instructores. |

El backend devuelve códigos de rol como `ADMIN` e `INSTRUCTOR`, además de `roles`, `permissions` y `laboratoryIds`. El cliente normaliza el rol para las pantallas. La autorización y el alcance de laboratorios se verifican en el servidor.

## Características persistentes

- `brand` representa la marca/modelo y se almacena en `articulos.marca_modelo` (hasta 100 caracteres).
- `photoUrl` del perfil admite una imagen PNG, JPEG o WebP en data URL, hasta 1 MB, y se almacena en `usuarios.foto_perfil`. Una cadena vacía elimina la fotografía.
- El snapshot incluye `tracksLots`, `tracksExpiration`, `usableQuantity` y `expiredQuantity` para interpretar las existencias y sus lotes.
- Los artículos se consultan por laboratorio. Las operaciones confirmadas se reflejan en sus existencias y en el historial.

Las columnas de marca/modelo y fotografía están incluidas en la instalación limpia y tienen scripts para una base existente en `backend/src/main/resources/db/manual/`.

## Referencias

- [Contrato detallado](README-frontend-integracion.md).
- [Sesiones y cookies](README-sesion-y-cookies.md).
- [Instalación nueva en Ubuntu](../despliegue/README.md).
- [Comprobaciones y estado de la instalación](ESTADO_DEL_PROYECTO.md).

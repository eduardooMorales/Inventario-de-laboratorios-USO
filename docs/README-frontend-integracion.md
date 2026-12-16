# Integración del frontend con Inventario API

Este documento describe el contrato que implementa actualmente el backend Quarkus. Es la referencia para conectar React/Vite; no asumir rutas adicionales a las enumeradas aquí. En desarrollo, la especificación OpenAPI está disponible en `GET /api/q/openapi`. El proxy de la instalación Docker bloquea `/api/q/` y deshabilita Swagger UI.

## 1. Ejecutar y configurar

Requisitos: JDK 21, Maven 3.9 o superior y PostgreSQL configurado con el esquema y los permisos del proyecto. La instalación limpia y el alta del administrador están documentadas en [despliegue/README.md](../despliegue/README.md).

Desde PowerShell, iniciar el backend con las variables de conexión de la instalación local:

```powershell
# Cambia a la carpeta del backend que contiene pom.xml.
cd C:\ruta\al\backend
$env:DB_URL = "jdbc:postgresql://localhost:5432/inventario_laboratorios"
$env:DB_USERNAME = "inventario_app"
$env:PORT = "8081"
$env:DB_PASSWORD = "<contraseña-local>"
mvn quarkus:dev
```

Con `PORT=8081`, la aplicación escucha en `http://127.0.0.1:8081` y publica la API bajo `/api`. Sin configurar `PORT`, el valor predeterminado es 8080.

En el proyecto React/Vite:

```dotenv
VITE_DATA_MODE=api
VITE_API_URL=http://127.0.0.1:8081/api
```

Reiniciar Vite después de modificar el `.env`. Swagger UI está en `http://127.0.0.1:8081/api/q/swagger-ui/`; el documento OpenAPI está en `http://127.0.0.1:8081/api/q/openapi`.

`GET /api/health` solo comprueba que la aplicación responde; no confirma por sí mismo que la base de datos esté disponible. La primera llamada autenticada a `/api/inventory/snapshot` también valida conexión, sesión y permisos.

Las rutas de negocio reciben y devuelven JSON UTF-8. Enviar `Content-Type: application/json` cuando haya cuerpo. Los identificadores que aparecen como `id`, `labId` o `laboratoryIds` son cadenas, aunque su contenido sea numérico; cantidades son números JSON decimales con hasta seis decimales y fechas sin hora usan `AAAA-MM-DD`. Las fechas de movimiento se devuelven en ISO 8601.

## 2. Sesión, cookies, CSRF y CORS

La autenticación es una sesión de servidor, no un JWT ni un bearer token:

- `POST /api/auth/login` devuelve el usuario y establece las cookies `INVENTARIO_SESSION` y `XSRF-TOKEN`.
- `INVENTARIO_SESSION` es `HttpOnly`; el navegador la envía automáticamente y el JavaScript del frontend no debe intentar leerla.
- `XSRF-TOKEN` no es `HttpOnly`. En cada solicitud de escritura protegida, copiar su valor al encabezado `X-XSRF-TOKEN`.
- La sesión dura hasta 8 horas. Se guarda en memoria: reiniciar Quarkus invalida las sesiones y el backend debe ejecutarse como una sola instancia.
- En desarrollo, las cookies no requieren `Secure`. En producción se habilita `Secure` y el frontend debe usar HTTPS.
- En el flujo local documentado, abrir Vite en `http://127.0.0.1:5173` y usar `http://127.0.0.1:8081/api` para la API; no alternar entre `localhost` y `127.0.0.1`.

El backend exige `credentials: "include"` en `fetch`. CORS está habilitado para `http://localhost:5173` y `http://127.0.0.1:5173`, con credenciales. Si Vite utiliza otro origen/puerto, debe agregarse ese origen explícitamente en `quarkus.http.cors.origins`; no usar `*` con cookies.

Ejemplo mínimo de lectura y escritura:

```javascript
const API = import.meta.env.VITE_API_URL;

function readCookie(name) {
  const entry = document.cookie
    .split("; ")
    .find((cookie) => cookie.startsWith(`${name}=`));
  return entry ? decodeURIComponent(entry.slice(name.length + 1)) : null;
}

async function apiRequest(path, { method = "GET", body } = {}) {
  const headers = new Headers({ Accept: "application/json" });
  const write = !["GET", "HEAD", "OPTIONS"].includes(method.toUpperCase());

  if (body !== undefined) headers.set("Content-Type", "application/json");
  if (write && path !== "/auth/login") {
    const csrf = readCookie("XSRF-TOKEN");
    if (!csrf) throw new Error("Falta la cookie XSRF-TOKEN; inicia sesión nuevamente.");
    headers.set("X-XSRF-TOKEN", csrf);
  }

  const response = await fetch(`${API}${path}`, {
    method,
    headers,
    credentials: "include",
    body: body === undefined ? undefined : JSON.stringify(body),
  });

  if (response.status === 204) return null;
  const contentType = response.headers.get("content-type") ?? "";
  const data = contentType.includes("application/json")
    ? await response.json()
    : await response.text();
  if (!response.ok) {
    const message = typeof data === "object" && data !== null && "message" in data
      ? data.message
      : `Error HTTP ${response.status}`;
    const error = new Error(message);
    error.status = response.status;
    throw error;
  }
  return data;
}
```

El ejemplo propaga los errores para que la interfaz pueda mostrarlos; no se debe convertir una respuesta fallida en datos vacíos ni activar silenciosamente datos demo como si la API hubiera respondido. Si la respuesta de login es `200` pero una llamada posterior da `401`, comprueba que las cookies estén guardadas, que las llamadas usen el mismo host y que la sesión no haya expirado o se haya invalidado al reiniciar el backend.

## 3. Identidad, roles y permisos

Los roles son datos de negocio de PostgreSQL, distintos del rol técnico `inventario_app`. La API convierte los nombres guardados en `roles` a estos códigos:

| Código devuelto | Nombre usual en la base |
|---|---|
| `ADMIN` | `Administrador` |
| `INSTRUCTOR` | `Instructor` |
| `ENCARGADO_INVENTARIO` | `Encargado de inventario` |
| `AUDITOR` | `Auditor` |

Un usuario puede tener varios roles y laboratorios. El objeto de usuario incluye:

```json
{
  "id": "1",
  "name": "Nombre Apellido",
  "email": "persona@example.com",
  "role": "INSTRUCTOR",
  "roles": ["INSTRUCTOR"],
  "permissions": ["CONSULTAR", "TRAZABILIDAD"],
  "laboratoryIds": ["1"],
  "active": true,
  "photoUrl": ""
}
```

Usar `roles`, `permissions` y `laboratoryIds` para navegación y visibilidad, pero nunca como sustituto de la autorización del servidor. El backend vuelve a consultar los permisos y el alcance de laboratorios en cada operación.
`role` es un campo de compatibilidad que contiene un rol principal; usar `roles` para representar todas las asignaciones.

En la carga inicial del SQL de ejemplo, los permisos por rol son:

| Rol | Permisos asignados en el SQL de ejemplo |
|---|---|
| `ADMIN` | Todos los permisos existentes en `permisos` |
| `INSTRUCTOR` | `CONSULTAR`, `PRACTICAS`, `CONSUMOS`, `SOLICITAR`, `TRAZABILIDAD` |
| `ENCARGADO_INVENTARIO` | `CONSULTAR`, `ARTICULOS`, `CONSUMOS`, `ENTREGAR`, `DEVOLVER`, `AJUSTAR`, `TRAZABILIDAD` |
| `AUDITOR` | `CONSULTAR`, `TRAZABILIDAD` |

Esta tabla describe únicamente los datos semilla. Los permisos efectivos siempre son los que existan en `roles_permisos` y se devuelvan en `permissions`; pueden cambiar en otra instalación.

| Acción | Permiso que exige el backend |
|---|---|
| Leer snapshot | `CONSULTAR` |
| Incluir historial en snapshot | `TRAZABILIDAD` |
| Ver usuarios en snapshot, crear usuarios o actualizar perfil | `USUARIOS` |
| Crear artículos o registrar entrada | `ARTICULOS` |
| Registrar consumo | `CONSUMOS` |
| Traslado, baja o ajuste por conteo | `AJUSTAR` |

`ADMIN` tiene alcance global de laboratorios. Los demás usuarios solo consultan y operan en sus laboratorios asignados. La creación de usuarios no permite asignar `ADMIN`.

## 4. Endpoints disponibles

Todas las rutas son relativas a `VITE_API_URL`. Los cuerpos y respuestas usan JSON, salvo logout (`204`, sin cuerpo).

| Método y ruta | Sesión | CSRF | Permiso | Respuesta correcta |
|---|---:|---:|---|---:|
| `GET /health` | No | No | — | `200` |
| `POST /auth/login` | No | No | — | `200` |
| `GET /auth/me` | Sí | No | Sesión válida | `200` |
| `POST /auth/logout` | Sí | Sí | Sesión válida | `204` |
| `PUT /auth/profile` | Sí | Sí | `USUARIOS` | `200` |
| `POST /users` | Sí | Sí | `USUARIOS` | `201` |
| `GET /inventory/snapshot` | Sí | No | `CONSULTAR` | `200` |
| `GET /catalogs/inventory` | Sí | No | `ARTICULOS` | `200` |
| `POST /items` | Sí | Sí | `ARTICULOS` | `201` |
| `POST /movements` | Sí | Sí | Depende de la operación | `201` |

No están implementadas rutas para consultar, editar o eliminar un usuario/artículo individual. No hay `GET /users`: los usuarios públicos se devuelven en `snapshot.users` solamente cuando la sesión tiene `USUARIOS`. Tampoco hay endpoints de préstamos o devoluciones en esta versión.

### `GET /health`

Público, sin cuerpo de solicitud ni permiso. Respuesta `200`:

```json
{
  "status": "UP"
}
```

### Iniciar y consultar sesión

`POST /auth/login`:

```json
{
  "email": "persona@example.com",
  "password": "contraseña"
}
```

Devuelve el objeto público de usuario descrito arriba y establece las cookies. Las credenciales incorrectas o cuenta inactiva dan `401`.

Respuesta `200` (los permisos, roles e IDs dependen de la cuenta y de la base):

```json
{
  "id": "1",
  "name": "Admin Demo",
  "email": "admin@example.invalid",
  "role": "ADMIN",
  "roles": ["ADMIN"],
  "permissions": [
    "AJUSTAR",
    "ARTICULOS",
    "CONSULTAR",
    "CONSUMOS",
    "DEVOLVER",
    "ENTREGAR",
    "PRACTICAS",
    "SOLICITAR",
    "TRAZABILIDAD",
    "USUARIOS"
  ],
  "laboratoryIds": [],
  "active": true,
  "photoUrl": ""
}
```

La respuesta no incluye la contraseña, su hash ni el identificador de sesión. El identificador de sesión solo se envía en la cookie HttpOnly.

`GET /auth/me` devuelve el mismo objeto para la sesión actual. Usarlo al cargar/reabrir la aplicación para recuperar roles y permisos. `POST /auth/logout` invalida la sesión y vence ambas cookies; requiere `X-XSRF-TOKEN`.

### Actualizar perfil

`PUT /auth/profile`, permiso `USUARIOS`:

```json
{
  "name": "Nombre Apellido",
  "email": "persona@example.com",
  "photoUrl": ""
}
```

Devuelve el usuario público actualizado. `name` y `email` son obligatorios; el email debe ser único. `photoUrl` admite una imagen PNG, JPEG o WebP en data URL de hasta 1 MB y se conserva en `usuarios.foto_perfil`. Una cadena vacía elimina la fotografía; omitir el campo conserva la existente. El servidor valida formato, firma y tamaño de la imagen.

Respuesta `200`: mismo esquema `PublicUserDto` de `/auth/me`.

### Crear usuario

`POST /users`, permiso `USUARIOS`:

```json
{
  "name": "Instructor de prueba",
  "email": "instructor@example.com",
  "password": "ContraseñaSegura10",
  "roles": ["INSTRUCTOR"],
  "laboratoryIds": ["1"]
}
```

`roles` es obligatorio y no vacío; puede incluir `INSTRUCTOR`, `ENCARGADO_INVENTARIO` y/o `AUDITOR`, pero no `ADMIN`. `laboratoryIds` es opcional, con identificadores de laboratorio como cadenas numéricas. Un usuario no administrador solo puede asignar laboratorios de su propio alcance. El nombre tiene máximo 201 caracteres, el correo 150 y la contraseña de 10 a 200 caracteres; bcrypt limita además la contraseña a 72 bytes UTF-8. Devuelve `201` y el usuario público creado.

Respuesta `201`: mismo esquema `PublicUserDto` que se devuelve en login, con el usuario recién creado.

### Leer snapshot

`GET /inventory/snapshot`, permiso `CONSULTAR`:

```json
{
  "labs": [],
  "items": [],
  "movements": [],
  "users": []
}
```

Las listas se filtran según alcance y permisos:

- `labs` e `items`: laboratorios asignados, excepto para `ADMIN`, que ve todos.
- `movements`: vacía si no tiene `TRAZABILIDAD`.
- `users`: vacía si no tiene `USUARIOS`.
- Un usuario no `ADMIN` sin laboratorios asignados recibe un snapshot vacío.

Cada laboratorio tiene `id`, `name`, `code`, `description`, `storageName`, `storageType` (`bodega` o `uso_directo`) y `locations` (lista de nombres de ubicación).

Ejemplo de elemento de `labs`:

```json
{
  "id": "1",
  "name": "Laboratorio 01 LATI",
  "code": "LAB-01",
  "description": null,
  "storageName": "Bodega 1",
  "storageType": "bodega",
  "locations": ["Bodega 1"]
}
```

Cada artículo tiene:

```json
{
  "id": "inv-12",
  "code": "QUI-010",
  "name": "Alcohol etílico",
  "type": "Consumible",
  "area": "Química",
  "category": "Disolventes",
  "capacity": "",
  "material": "",
  "kitKind": null,
  "kitContents": "",
  "mode": "cantidad",
  "labId": "1",
  "location": "Bodega 1",
  "quantity": 4550,
  "unit": "mililitro",
  "minimum": 500,
  "status": "Disponible",
  "lot": "LOT-001",
  "expiration": "2027-06-15",
  "serial": "",
  "brand": "",
  "description": ""
}
```

Los IDs de artículo son cadenas: `inv-<id>` para una existencia y `individual-<id>` para un bien serializado. `labId` es el identificador de laboratorio convertido a cadena. `category` corresponde a la subcategoría. `brand` conserva la marca/modelo almacenada en `articulos.marca_modelo`.

El DTO también incluye `tracksLots`, `tracksExpiration`, `usableQuantity` y `expiredQuantity`. Para artículos con lotes, `usableQuantity` suma las cantidades de lotes activos sin vencer y `expiredQuantity` las de lotes vencidos. `quantity` es el saldo total. Los campos `lot` y `expiration` representan un lote de referencia, priorizando lotes activos con saldo utilizable y vencimiento más próximo; no representan una lista completa de lotes.

Cada movimiento contiene `id`, `code`, `date` (ISO 8601), `operation`, `itemId`, `itemName`, `labId`, `labName`, `location`, `quantity`, `delta`, `unit`, `previous`, `next`, `reason`, `user`, `destinationLabId`, `destinationLocation` y `destinationItemId`. Los campos de destino pueden ser `null` para operaciones que no son traslados o cuando el destino queda fuera del alcance visible. No recalcular ni usar el historial como saldo: el saldo vigente es `items[].quantity`.

Ejemplo de elemento de `movements`:

```json
{
  "id": "42",
  "code": "MOV-0123456789abcdef0123456789abcdef",
  "date": "2026-12-01T16:30:00Z",
  "operation": "Consumo",
  "itemId": "inv-12",
  "itemName": "Alcohol etílico",
  "labId": "1",
  "labName": "Laboratorio 1",
  "location": "Bodega 1",
  "quantity": 2,
  "delta": -2,
  "unit": "mililitro",
  "previous": 100,
  "next": 98,
  "reason": "Práctica de laboratorio",
  "user": "Admin Demo",
  "destinationLabId": null,
  "destinationLocation": null,
  "destinationItemId": null
}
```

### Leer catálogos de artículos

`GET /catalogs/inventory` requiere sesión válida y permiso `ARTICULOS`; no requiere CSRF porque es una lectura. Devuelve las áreas con sus categorías y subcategorías activas relacionadas, los atributos activos configurados para cada subcategoría, tipos de artículo y unidades. No recibe cuerpo.

La respuesta tiene esta estructura:

```json
{
  "areas": [
    {
      "id": "1",
      "name": "Química",
      "categories": [
        {
          "id": "1",
          "name": "Material de laboratorio",
          "subcategories": [
            {
              "id": "1",
              "name": "Cristalería",
              "attributes": [
                {
                  "id": "1",
                  "name": "Capacidad",
                  "dataType": "NUMERICO",
                  "required": true,
                  "unit": {
                    "id": "5",
                    "name": "Mililitro",
                    "abbreviation": "mL"
                  }
                },
                {
                  "id": "2",
                  "name": "Material",
                  "dataType": "TEXTO",
                  "required": true,
                  "unit": null
                }
              ]
            }
          ]
        }
      ]
    }
  ],
  "articleTypes": [
    {
      "id": "2",
      "name": "Equipo",
      "allowsLoans": true,
      "consumable": false
    },
    {
      "id": "1",
      "name": "Herramienta",
      "allowsLoans": true,
      "consumable": false
    }
  ],
  "units": [
    {
      "id": "1",
      "name": "Unidad",
      "abbreviation": "UND",
      "allowsDecimals": false
    },
    {
      "id": "5",
      "name": "Mililitro",
      "abbreviation": "mL",
      "allowsDecimals": true
    }
  ]
}
```

Los arreglos del ejemplo están recortados; el endpoint devuelve todos los registros disponibles con la misma forma. Los IDs son cadenas. `dataType` refleja `atributos.tipo_dato` (por ejemplo, `NUMERICO` o `TEXTO`), `required` corresponde a `subcategorias_atributos.obligatorio` y `unit` es `null` cuando el atributo no tiene unidad asociada. Se omiten áreas/categorías sin subcategorías activas. La tabla SQL no tiene campo de estado para `tipos_articulo` ni `unidades_medida`; por eso se devuelven todos esos registros.

### Crear artículo

`POST /items`, permiso `ARTICULOS`. El alta, la existencia inicial, el lote (si aplica) y el movimiento inicial se guardan en una transacción.

Ejemplo válido con catálogos del SQL de muestra:

```json
{
  "name": "Reactivo de prueba",
  "code": "POSTMAN-TEST-001",
  "type": "Producto consumible",
  "area": "Química",
  "category": "Disolventes",
  "capacity": "",
  "material": "",
  "mode": "cantidad",
  "unit": "mL",
  "quantity": 100,
  "minimum": 10,
  "labId": "LAB-01",
  "location": "Bodega 1",
  "status": "Disponible",
  "lot": "LOTE-TEST-001",
  "expiration": "2027-12-31",
  "description": ""
}
```

Campos requeridos: `name`, `code`, `type`, `area`, `category`, `mode`, `unit`, `quantity`, `minimum`, `labId`, `location`, `status`. `category` debe ser el nombre de una **subcategoría** que pertenezca al área indicada (por ejemplo, `Química` + `Disolventes`). Se aceptan un ID numérico o un código como `LAB-01` para `labId`; `location` debe coincidir con una ubicación activa del laboratorio.

| Campo | Tipo JSON | Requerido | Notas |
|---|---|---:|---|
| `name`, `code`, `type`, `area`, `category`, `mode`, `unit`, `labId`, `location`, `status` | string | Sí | `code` máximo 40; `name` máximo 150. |
| `quantity`, `minimum` | number | Sí | No negativos; máximo seis decimales; cantidad inicial mayor que cero para `mode: "cantidad"`. |
| `capacity`, `material`, `kitKind`, `kitContents`, `serial`, `brand`, `lot`, `expiration`, `description` | string o `null` | No | `description` máximo 1000; `brand` máximo 100; vencimiento `AAAA-MM-DD`. |

Reglas relevantes:

- `mode`: `cantidad` o `individual`. Bien individual: cantidad exactamente `1` y unidad `unidad`.
- Para bienes individuales, usar `mode: "individual"`; no enviar un número de serie para un artículo en modo `cantidad`.
- `status` inicial debe ser `Disponible`.
- Tipos usuales del catálogo: `Herramienta`, `Equipo`, `Material reutilizable`, `Producto consumible`, `Kit consumible`, `Kit reutilizable`. También se acepta `Consumible` como alias de `Producto consumible`.
- Para kits, enviar `kitKind` (`Consumible` o `Reutilizable`) y `kitContents`; se contabilizan como kits completos.
- Unidades disponibles dependen del catálogo SQL: `unidad`/`UND`, `kit`/`KIT`, `caja`/`CJA`, `litro`/`L`, `mililitro`/`mL`, `kilogramo`/`kg`, `gramo`/`g`, `metro`/`m` y otras unidades que existan en `unidades_medida`.
- Máximo seis decimales; el backend rechaza fracciones si la unidad no las permite.
- Para controlar lote, enviar `lot`. Para controlar vencimiento, enviar también `expiration` con formato `AAAA-MM-DD`; vencimiento sin lote no es válido.
- `brand` es opcional y conserva la marca/modelo del artículo. La fotografía pertenece al perfil del usuario y se actualiza mediante `/auth/profile`.

Devuelve `201` con el siguiente esquema `ItemDto` y el `id` que debe reutilizarse como `itemId` en movimientos:

```json
{
  "id": "inv-12",
  "code": "POSTMAN-TEST-001",
  "name": "Reactivo de prueba",
  "type": "Consumible",
  "area": "Química",
  "category": "Disolventes",
  "capacity": "",
  "material": "",
  "kitKind": null,
  "kitContents": "",
  "mode": "cantidad",
  "labId": "1",
  "location": "Bodega 1",
  "quantity": 100,
  "unit": "mililitro",
  "minimum": 10,
  "status": "Disponible",
  "lot": "LOTE-TEST-001",
  "expiration": "2027-12-31",
  "serial": "",
  "brand": "",
  "description": ""
}
```

### Registrar movimiento

`POST /movements`. Permiso requerido según `operation`:

| `operation` | Permiso | Regla específica |
|---|---|---|
| `Entrada` | `ARTICULOS` | Aumenta saldo; artículos individuales no admiten entradas. |
| `Consumo` | `CONSUMOS` | Solo consumibles; no puede superar el saldo ni consumir lotes vencidos/inactivos. |
| `Traslado` | `AJUSTAR` | Requiere `destinationLabId` y `destinationLocation`; el usuario debe acceder al origen y al destino. |
| `Baja` | `AJUSTAR` | Descuenta saldo; bien individual requiere su ID individual. |
| `Ajuste por conteo` | `AJUSTAR` | `quantity` es el nuevo conteo físico, no la diferencia; no aplica a bienes individuales ni al total de artículos con lotes. |

Contrato completo de solicitud (los únicos campos requeridos son `itemId`, `operation`, `quantity` y `reason`; destino, lote y vencimiento aplican según la operación y el artículo):

```json
{
  "itemId": "inv-12",
  "operation": "Entrada",
  "quantity": 5,
  "reason": "Reposición",
  "destinationLabId": null,
  "destinationLocation": null,
  "lot": null,
  "expiration": null
}
```

| Campo | Tipo JSON | Requerido | Notas |
|---|---|---:|---|
| `itemId` | string | Sí | ID devuelto por snapshot/alta: `inv-<id>` o `individual-<id>`. |
| `operation` | string | Sí | `Entrada`, `Consumo`, `Traslado`, `Baja` o `Ajuste por conteo`. |
| `quantity` | number | Sí | Conteo final en ajuste; cantidad positiva para las demás operaciones. |
| `reason` | string | Sí | Motivo no vacío. |
| `destinationLabId` | string o `null` | No | Requerido en traslado; admite ID o código de laboratorio. |
| `destinationLocation` | string o `null` | No | Requerido en traslado; nombre exacto de una ubicación activa del destino. |
| `lot` | string o `null` | No | Requerido en entrada si el artículo controla lotes. |
| `expiration` | string o `null` | No | Fecha `AAAA-MM-DD`; requerida en entrada si el artículo controla vencimiento. |

Ejemplo de consumo:

```json
{
  "itemId": "inv-12",
  "operation": "Consumo",
  "quantity": 2,
  "reason": "Práctica de laboratorio"
}
```

Ejemplo de traslado:

```json
{
  "itemId": "inv-12",
  "operation": "Traslado",
  "quantity": 5,
  "reason": "Reubicación",
  "destinationLabId": "LAB-02",
  "destinationLocation": "Bodega 2"
}
```

Ejemplo de baja:

```json
{
  "itemId": "inv-12",
  "operation": "Baja",
  "quantity": 1,
  "reason": "Material dañado"
}
```

Ejemplo de ajuste para un artículo **sin control de lotes**: `quantity` es el nuevo saldo contado. En este ejemplo, después de contar se registra un saldo final de 90:

```json
{
  "itemId": "inv-13",
  "operation": "Ajuste por conteo",
  "quantity": 90,
  "reason": "Ajuste por inventario físico"
}
```

Para una entrada de artículo con lote, agregar `lot` y, si el artículo controla vencimiento, `expiration`. Si no controla lotes, no enviar valores no vacíos en esos campos. `quantity` debe ser positiva, excepto el conteo que puede ser cero; máximo seis decimales y respetar la precisión permitida por la unidad. El motivo es obligatorio. Devuelve `201` con un `MovementDto`; refrescar el snapshot para sincronizar saldos.

Respuesta `201`:

```json
{
  "id": "43",
  "code": "MOV-abcdef0123456789abcdef0123456789",
  "date": "2026-12-01T16:35:00Z",
  "operation": "Entrada",
  "itemId": "inv-12",
  "itemName": "Reactivo de prueba",
  "labId": "1",
  "labName": "Laboratorio 1",
  "location": "Bodega 1",
  "quantity": 5,
  "delta": 5,
  "unit": "mililitro",
  "previous": 100,
  "next": 105,
  "reason": "Reposición",
  "user": "Admin Demo",
  "destinationLabId": null,
  "destinationLocation": null,
  "destinationItemId": null
}
```

## 5. Errores y manejo en UI

Las respuestas de error contienen un campo `message`:

```json
{
  "message": "La cantidad supera las existencias disponibles."
}
```

| Estado | Interpretación / comportamiento sugerido |
|---:|---|
| `400` | JSON o solicitud mal formada; permitir corregir datos. |
| `401` | Sesión ausente, expirada, usuario inactivo o credenciales inválidas; en llamadas protegidas, limpiar estado local y volver a login. |
| `403` | Falta permiso, alcance de laboratorio o encabezado CSRF correcto. |
| `404` | Artículo, laboratorio o ubicación no encontrados. |
| `409` | Código/correo duplicado o conflicto de saldo; mostrar el mensaje del servidor y refrescar datos si aplica. |
| `422` | Validación de campos o regla de negocio; mostrar `message` junto al formulario. |
| `500` | Error no recuperable de servidor/base de datos; mostrar mensaje genérico y conservar el error para diagnóstico, sin mostrar SQL al usuario. |

No deducir éxito de una respuesta HTTP fallida: `fetch` solo rechaza por errores de red, no por estados `4xx`/`5xx`. Tratar `204` como respuesta sin cuerpo.

## 6. Flujo recomendado de integración

1. Al iniciar, llamar `GET /auth/me`. Si responde `401`, mostrar login.
2. Al iniciar sesión, llamar `POST /auth/login` con `credentials: "include"`; conservar el usuario devuelto en estado de UI.
3. Cargar `GET /inventory/snapshot`; usar sus IDs y listas de ubicaciones para la interfaz.
4. Ocultar acciones si falta el permiso correspondiente, pero conservar el manejo de `403` porque el servidor es la autoridad final.
5. Para altas/actualizaciones, enviar JSON, cookie de sesión automática y `X-XSRF-TOKEN`.
6. Después de una escritura correcta, usar el DTO de respuesta para confirmación y volver a cargar el snapshot para sincronizar.
7. Al cerrar sesión, llamar `POST /auth/logout` con CSRF y limpiar el estado local aunque la respuesta sea `204`.

## 7. Alcance y configuración

- La base conserva marca/modelo de artículos y fotografía de perfil. Las columnas están incluidas en la instalación limpia; para una base anterior están disponibles los scripts manuales en `backend/src/main/resources/db/manual/`.
- Los préstamos/devoluciones no tienen endpoints en esta versión.
- `GET /catalogs/inventory` es el catálogo de lectura para el formulario de artículos; no hay endpoints separados de detalle individual.
- Los catálogos válidos (áreas, subcategorías, tipos, unidades y ubicaciones) deben coincidir con la base configurada.
- La cuenta de conexión `inventario_app` es técnica; no usarla como usuario de la aplicación ni concederle permisos adicionales desde el frontend.
- El backend no ejecuta migraciones ni crea/modifica el esquema al arrancar.

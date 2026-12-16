# Contrato propuesto para integrar el frontend con Quarkus

> Documento histórico: para la integración actual usa `README-frontend-integracion.md`. Ese documento
> refleja el contrato implementado por el backend y prevalece sobre los ejemplos anteriores de este archivo.

## Actualización de alcance: bodegas, clasificación, kits y roles

### Navegación y perfil del administrador

En la interfaz se muestran únicamente «Laboratorios» y sus nombres (Laboratorio 01–04). La distinción física entre almacenamiento y uso diario se conserva en los datos. La sección «Usuarios» se reemplazó por «Administrador», con «Mi perfil» e «Instructores».

`PUT /auth/profile`, exclusivo del administrador: `{ name, email, photoUrl }`. Devuelve el usuario público actualizado, incluyendo `photoUrl`. Para esta primera integración `photoUrl` es una imagen en data URL PNG/JPEG/WebP de hasta 1 MB o cadena vacía para quitarla; Quarkus debe validar su contenido, tamaño y formato, y puede convertirla en una URL permanente. El cliente debe adaptarse si se acuerda un endpoint de carga multipart. El servidor obtiene el usuario de la sesión, no acepta cambios de rol, exige correo único y conserva las credenciales al cambiar nombre, correo o foto.

Esta actualización prevalece sobre los ejemplos anteriores del documento.

- Laboratorios 1, 2 y 3: una bodega cada uno. Laboratorio 4: sin bodega, inventario de uso diario. El inventario siempre pertenece al laboratorio y tiene ubicación; no requiere que exista una bodega.
- Cada laboratorio agrega `storageName` (Bodega 01/02/03 o Área de uso diario) y `storageType` (`bodega` o `uso_directo`).
- Artículos: `area`, `category` (subcategoría dentro del área), `capacity` y `material`. Ejemplo: Química → Cristalería, capacidad 100 mL, material vidrio. Capacidad y material son características; la unidad de inventario de esa probeta sigue siendo unidad.
- Tipo `Kit`: `mode: cantidad`, `unit: kit`, `kitKind: Consumible | Reutilizable`, `kitContents` descriptivo. Se cuentan kits completos, sin descontar componentes individuales. Un kit consumible puede consumirse y genera alertas de mínimo. El reutilizable admite entradas, traslados y bajas.
- Usuarios: exactamente un `admin`; las nuevas cuentas solo admiten rol `instructor`. El backend debe garantizar esta unicidad incluso ante solicitudes simultáneas y no confiar en el rol enviado por el navegador.
- Usuario de sesión: `{ id, name, email, role, active }`. El snapshot agrega `users: [{ id, name, email, role, active }]` solo para el administrador, sin hashes ni contraseñas.
- `POST /users`, exclusivo del admin: `{ name, email, password, role: "instructor" }`, respuesta 201 con usuario público. Correo único sin distinguir mayúsculas. El backend almacena únicamente un hash seguro de contraseña y aplica su política de credenciales.

Permisos asumidos para esta entrega: administrador gestiona altas, movimientos y usuarios; instructor consulta inventario, historial y reportes, y registra únicamente consumos. Todos consultan los cuatro laboratorios. Deben confirmarse con el equipo y aplicarse en Quarkus. La interfaz oculta las opciones que no corresponden, pero esto no sustituye autorización en el servidor.

En modo demostración, el único administrador inicial es `admin@usonsonate.edu.sv`; hay un instructor inicial `instructor1@usonsonate.edu.sv`. Las cuentas adicionales de instructor pueden iniciar sesión con su contraseña de prueba. Sus contraseñas se derivan localmente con PBKDF2 y una sal aleatoria; toda esta simulación sigue siendo editable desde el navegador y no se considera seguridad de producción. La migración de datos de ejemplo conserva artículos y movimientos previos.

Este contrato describe lo que consume `src/services/api.js`. Es una propuesta para acordar con el responsable del backend; no crea tablas ni modifica el SQL existente. Los DTO pueden mapearse al esquema de PostgreSQL sin compartir sus nombres de columnas con la interfaz.

## Transporte y sesión

Base local: `http://localhost:8080/api`. JSON UTF-8, IDs tratados como strings, fechas ISO 8601 y cantidades numéricas con hasta seis decimales.

El cliente usa `credentials: include`, pensado para una sesión con cookie HttpOnly. Quarkus debe validar acceso y permisos, obtener el usuario desde la sesión y aplicar protección CSRF en operaciones de escritura. Si frontend y backend están en orígenes distintos, configurar CORS con el origen exacto de Vite y credenciales; no usar `*`. En producción preferir un mismo origen. Si se elige JWT, adaptar este servicio al mecanismo acordado.

| Método | Ruta | Respuesta |
| --- | --- | --- |
| POST | `/auth/login` | Usuario autenticado y cookie de sesión |
| GET | `/auth/me` | Usuario autenticado; 401 cuando no hay sesión |
| POST | `/auth/logout` | 204 y sesión invalidada |
| GET | `/inventory/snapshot` | Laboratorios, existencias e historial para la primera versión |
| POST | `/items` | Artículo creado, con `id` |
| POST | `/movements` | Movimiento confirmado, con saldos resultantes |

Errores HTTP: `{ "message": "La cantidad supera las existencias disponibles." }`. Usar 400/422 para validación, 401 para sesión ausente, 403 para permisos, 404 para recursos inexistentes y 409 para conflictos de existencias/códigos. No devolver errores internos SQL a la interfaz.

## Inicio de sesión

```json
{ "email": "catedratico@usonsonate.edu.sv", "password": "contraseña" }
```

Respuesta de login y de `/auth/me`:

```json
{ "id": "1", "name": "Nombre del catedrático", "email": "catedratico@usonsonate.edu.sv", "role": "admin", "active": true, "photoUrl": "" }
```

La API no debe aceptar las cuentas/contraseña públicas de demostración como credenciales de producción.

## Datos para las pantallas

Respuesta de `/inventory/snapshot`:

```json
{
  "labs": [{
    "id": "1", "name": "Laboratorio 01", "code": "LAB / 01",
    "description": "Descripción", "locations": ["Estante A", "Mesa 01"]
  }],
  "items": [{
    "id": "101", "code": "CO-001", "name": "Guantes de nitrilo",
    "type": "Consumible", "category": "Material de protección",
    "mode": "cantidad", "labId": "1", "location": "Estante A",
    "quantity": 8, "unit": "caja", "minimum": 10,
    "status": "Disponible", "lot": "GN-2026-08", "expiration": "2028-08-30",
    "serial": "", "brand": "", "description": "Talla M"
  }],
  "movements": [{
    "id": "42", "code": "MOV-0042", "date": "2026-11-26T18:30:00Z",
    "operation": "Consumo", "itemId": "101", "itemName": "Guantes de nitrilo",
    "labId": "1", "labName": "Laboratorio 01", "location": "Estante A",
    "quantity": 2, "delta": -2, "unit": "caja", "previous": 8, "next": 6,
    "reason": "Práctica del grupo A", "user": "Nombre del catedrático",
    "destinationLabId": null, "destinationLocation": null, "destinationItemId": null
  }]
}
```

Cada elemento de `items` representa una existencia en ubicación/lote o un bien individual. Al trasladar parcialmente una existencia, el código del catálogo puede repetirse en otra ubicación, pero el `id` de la existencia debe ser distinto. Para un bien individual se conserva su identidad y código al cambiar ubicación. Los IDs de ubicaciones pueden incorporarse en una segunda revisión del DTO; actualmente las opciones son nombres únicos dentro del laboratorio.

Valores de interfaz: tipos `Equipo`, `Herramienta`, `Consumible`, `Kit`, `Mobiliario`; modos `individual`, `cantidad`; estados persistentes `Disponible`, `Dañado`, `Dado de baja`. `Bajo mínimo` y `Vencido` son indicadores calculados. Unidades: `unidad`, `kit`, `caja`, `litro`, `mililitro`, `kilogramo`, `gramo`, `metro`.

## Alta de artículo

`POST /items`: los campos del artículo anterior excepto `id`. `quantity` es la existencia inicial. La API registra el alta y el movimiento inicial en una sola transacción y devuelve el artículo creado.

## Movimiento

```json
{
  "itemId": "101", "operation": "Consumo", "quantity": 2,
  "reason": "Práctica del grupo A"
}
```

Operaciones: `Entrada`, `Consumo`, `Traslado`, `Baja`, `Ajuste por conteo`. En un ajuste, `quantity` es el conteo final, no la diferencia. Un traslado agrega `destinationLabId` y `destinationLocation`. Respuesta: movimiento con la forma mostrada arriba. En un traslado, `delta` corresponde al origen (cero para bien individual que cambia de ubicación) y `quantity` indica cuánto se trasladó.

El backend debe validar cantidades, unidades, lotes, vencimientos y estado; impedir saldos negativos; bloquear o actualizar condicionalmente las existencias para evitar consumos simultáneos; confirmar ambos extremos de un traslado en la misma transacción; registrar al catedrático desde la sesión; conservar el historial y rechazar su edición directa. La validación del frontend es una ayuda de uso y nunca sustituye estas comprobaciones.

El snapshot completo simplifica esta primera entrega. Si el volumen crece, se puede sustituir por endpoints paginados y de resumen cambiando la capa de servicios y las cargas de las pantallas. No se requiere conectar React directamente a PostgreSQL ni exponer credenciales de base de datos en variables `VITE_`.

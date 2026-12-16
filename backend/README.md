# Servicio de inventario

API Quarkus 3.20.3 con Java 21 y PostgreSQL. La raíz del repositorio contiene `src/` para el frontend y `backend/` para este servicio.

## Pruebas y compilación

Requiere JDK 21 y Maven 3.9 o posterior.

```bash
mvn -B -ntp test
mvn -B -ntp package
```

## Desarrollo local

La base debe estar creada con el esquema y permisos del proyecto. Copiar `.env.example` a `.env` y completar la contraseña de la base local. El ejemplo configura `PORT=8081`. Iniciar con `mvn quarkus:dev`; la API queda en `http://127.0.0.1:8081/api` y la comprobación básica en `/api/health`. Configurar el frontend con ese mismo puerto, siguiendo [INTEGRACION.md](../docs/INTEGRACION.md).

El alta del administrador y la inicialización de una instalación nueva están documentadas en [despliegue](../despliegue/README.md). Los cambios de esquema manuales están en `src/main/resources/db/manual` y ya se incluyen en la instalación limpia.

Para una base existente, respaldar antes de aplicar cambios de esquema. No ejecutar la inicialización limpia sobre una base con datos.

## Procedencia

La base del servicio corresponde al repositorio de integración registrado en [ORIGEN.md](ORIGEN.md). Esta copia incluye las correcciones locales comprobadas durante las pruebas del sistema. No reemplaza ni modifica el repositorio de origen.

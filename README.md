# Inventario de laboratorios USO

Sistema web de inventario de la Universidad de Sonsonate para registrar y consultar equipos, herramientas, materiales, consumibles y kits de cuatro laboratorios. Reúne frontend, backend, pruebas y archivos de instalación en un mismo repositorio.

## Funciones

- Inventario separado por laboratorio, con búsquedas, filtros y detalle del artículo.
- Clasificación por área y subcategoría; características, marca/modelo y control individual o por cantidad.
- Entradas, consumos, traslados, bajas y ajustes por conteo con historial de operaciones.
- Alertas de existencia mínima y consulta de cantidades utilizables y vencidas.
- Reportes y exportación CSV.
- Acceso por cuenta, perfil con fotografía y registro de instructores desde el administrador.

| Laboratorio | Nombre | Actividad |
| --- | --- | --- |
| 01 | LATI | Visores Meta Quest. |
| 02 | LABIOT | Electrónica. |
| 03 | LABI40 | Máquinas CNC y herramientas. |
| 04 | LABSTEAM | Prácticas de química. |

## Estructura

```text
src/                    Aplicación React y cliente HTTP
tests/                  Pruebas del frontend
backend/                Servicio Quarkus, pruebas Java y cambios de esquema
despliegue/             Dockerfiles, Docker Compose e inicialización de PostgreSQL
docs/                   Guías de desarrollo, API, sesiones y verificación
```

## Requisitos

| Entorno | Requisitos |
| --- | --- |
| Desarrollo local | Node.js compatible con `^20.19.0 || >=22.12.0`, npm, JDK 21, Maven 3.9 o posterior y PostgreSQL configurado. |
| Instalación con contenedores | Ubuntu 24.04, Git, OpenSSL, Docker Engine con Buildx y Docker Compose. Las imágenes de Java, Node.js, Nginx y PostgreSQL están definidas en `despliegue/`. |

## Ejecutar en desarrollo

Desde la raíz del repositorio:

1. Configure PostgreSQL y complete `backend/.env` a partir de `backend/.env.example`. El ejemplo del backend utiliza el puerto 8081.
2. En una terminal, inicie el servicio:

   ```bash
   cd backend
   mvn quarkus:dev
   ```

3. En otra terminal, desde la raíz del repositorio, copie `.env.example` a `.env.local` y configure:

   ```dotenv
   VITE_DATA_MODE=api
   VITE_API_URL=http://127.0.0.1:8081/api
   ```

4. Inicie la aplicación:

   ```bash
   npm ci
   npm run dev
   ```

Abra `http://127.0.0.1:5173`. La cuenta inicial se crea siguiendo [la guía de instalación](despliegue/README.md#crear-el-administrador). Los pasos detallados y el modo de demostración están en [Desarrollo local](docs/DESARROLLO.md).

## Instalar en Ubuntu

Siga [Instalación y respaldo](despliegue/README.md). La guía construye las imágenes desde el código, inicializa una base limpia y permite crear el administrador. Una instalación existente requiere su propio procedimiento de actualización y respaldo; no se debe reinicializar su base.

## Verificar

```bash
npm test
npm run build
cd backend
mvn -B -ntp verify
```

Consulte [Verificación](docs/VERIFICACION.md) para conocer el alcance de las comprobaciones y el recorrido de aceptación de una instalación nueva.

## Documentación

El [índice técnico](docs/README.md) reúne las guías vigentes:

- [Desarrollo local](docs/DESARROLLO.md).
- [Contrato de API](docs/API.md).
- [Sesiones y cookies](docs/SESIONES.md).
- [Instalación y respaldo](despliegue/README.md).
- [Cambios de esquema de una base existente](backend/src/main/resources/db/manual/README.md).
- [Verificación](docs/VERIFICACION.md).
- [Procedencia del servicio integrado](backend/ORIGEN.md).

Las contraseñas, configuraciones privadas, respaldos, archivos compilados y datos institucionales se mantienen fuera de Git. Los ejemplos del modo demostración son independientes de los datos de una instalación real.

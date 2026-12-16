# Sistema de inventario de laboratorios de la Universidad de Sonsonate

Aplicación web para consultar y registrar recursos de cuatro laboratorios. Este repositorio reúne el frontend, el servicio de inventario, los scripts de una base limpia y las instrucciones de instalación de prueba en Ubuntu.

El repositorio **Inventario-de-laboratorios-USO** reúne los componentes del sistema y la documentación para su instalación y mantenimiento.

## Laboratorios y funciones

| Laboratorio | Nombre | Actividad de referencia |
| --- | --- | --- |
| 01 | LATI | Visores Meta Quest |
| 02 | LABIOT | Electrónica |
| 03 | LABI40 | Máquinas CNC y herramientas |
| 04 | LABSTEAM | Prácticas de química |

El sistema incluye inicio de sesión, un administrador e instructores, inventario por laboratorio, clasificación por área y subcategoría, artículos individuales o por cantidad y kits. Permite registrar entradas, consumos, traslados, bajas y ajustes por conteo, revisar historiales y exportar reportes CSV. El perfil y el registro de instructores se encuentran en el menú superior de la cuenta.

## Organización del repositorio

```text
src/                    Frontend React
tests/                  Pruebas del frontend
backend/                API Quarkus y pruebas Java
despliegue/             Docker Compose, Dockerfiles y base limpia
docs/                   Documentación del proyecto y contratos de integración
package.json            Dependencias y comandos del frontend
package-lock.json       Versiones registradas por npm
```

## Instalación en Ubuntu

Consultar [la guía de instalación](despliegue/README.md). Las imágenes se construyen desde los fuentes. La guía incluye la inicialización de una base limpia, la creación del administrador, la comprobación de servicios y el acceso inicial mediante túnel SSH.

Las instrucciones de una instalación nueva no deben aplicarse directamente sobre un VPS ya instalado sin revisar sus datos y configuración. El entorno de prueba desplegado y la versión construida desde los fuentes deben contrastarse antes de una actualización.

## Frontend en desarrollo

Requiere Node.js compatible con `^20.19.0 || >=22.12.0` y npm.

```bash
npm ci
npm test
npm run dev
```

El modo predeterminado permite una demostración local. Para trabajar con la API, copiar `.env.example` a `.env.local` y establecer:

```dotenv
VITE_DATA_MODE=api
VITE_API_URL=http://127.0.0.1:8081/api
```

El backend local debe estar disponible en ese puerto. Reiniciar Vite después de cambiar estas variables. En modo API, la aplicación consulta PostgreSQL a través del servicio y no utiliza los datos de demostración como respaldo.

La contraseña pública de demostración `DemoUSO2026!` corresponde únicamente a la simulación local. No es la contraseña del administrador creado en PostgreSQL ni la del servidor.

## Backend y verificación

Consultar [backend/README.md](backend/README.md). Requiere Java 21 y Maven 3.9 o posterior.

```bash
npm test
npm run build
cd backend
mvn -B -ntp test
mvn -B -ntp package
```

Las modificaciones de esquema para marca/modelo y fotografía de perfil están incluidas en `backend/src/main/resources/db/manual` y en la instalación limpia.

## Documentación y estado

- [Estado del proyecto y alcance de las pruebas](docs/ESTADO_DEL_PROYECTO.md).
- [Guía de instalación y respaldo](despliegue/README.md).
- [Ejecución local e integración](docs/INTEGRACION.md).
- [Contrato HTTP detallado](docs/README-frontend-integracion.md).
- [Contrato de API](docs/contrato-api.md).
- [Procedencia del servicio integrado](backend/ORIGEN.md).

Las capturas y los datos de demostración no representan la distribución final del inventario institucional. La clasificación de los registros reales y la validación de la instalación institucional permanecen pendientes. Este repositorio no incluye contraseñas locales, bases de datos, respaldos, fotografías de usuarios ni el Excel con inventario real.

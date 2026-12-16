# Cambios de esquema para una base existente

Estos scripts conservan las actualizaciones manuales de instalaciones anteriores. Sus fechas identifican el cambio y no indican que el archivo esté obsoleto. Una instalación nueva utiliza `despliegue/db/init/`, que ya incluye los nombres y las columnas actuales.

| Script | Cambio |
| --- | --- |
| [20261202_01_nombres_laboratorios.sql](20261202_01_nombres_laboratorios.sql) | Actualiza los nombres de LATI, LABIOT, LABI40 y LABSTEAM, conservando identificadores y códigos. |
| [20261214_01_marca_modelo.sql](20261214_01_marca_modelo.sql) | Agrega el almacenamiento de marca/modelo del artículo. |
| [20261214_02_foto_perfil.sql](20261214_02_foto_perfil.sql) | Agrega el almacenamiento de la fotografía de perfil. |

Antes de aplicar un cambio, respalde la base y revise que corresponda a su versión y conexión. Los scripts contienen sus instrucciones de ejecución. No se ejecutan automáticamente al iniciar Quarkus.

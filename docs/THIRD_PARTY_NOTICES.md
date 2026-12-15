# LaserPlan — Avisos de terceros

## JTS Topology Suite (jts-core 1.20.0)

- Módulo Gradle: `org.locationtech.jts:jts-core:1.20.0`, usado exclusivamente
  en `:geometry` a través de un adaptador interno.
- Proyecto: https://github.com/locationtech/jts
- Licencia dual: Eclipse Public License 2.0 (EPL-2.0) o Eclipse Distribution
  License 1.0 (EDL-1.0, licencia estilo BSD). Consulte `LICENSES.md`,
  `LICENSE_EPLv2.txt` y `LICENSE_EDLv1.txt` en el repositorio de JTS.
- El jar contiene 732 clases (class version 52 / Java 8) y no declara
  dependencias runtime en su POM. Incluye paquetes `org.locationtech.jts.awt.*`
  y parsers XML no usados por el motor RAW_UNION; deben validarse en Android/R8.
- Pendiente antes de publicación: revisión legal de la licencia elegida,
  inclusión de avisos/texto de licencia en la distribución APK y verificación
  de tamaño/R8 en CI y dispositivo real.

# LaserPlan — Avisos de terceros

## JTS Topology Suite (jts-core 1.20.0)

- Módulo Gradle: `org.locationtech.jts:jts-core:1.20.0`, usado exclusivamente
  en `:geometry` a través de un adaptador interno.
- Proyecto: https://github.com/locationtech/jts
- Distribución Maven: `org.locationtech.jts:jts-core:1.20.0`; sin
  dependencias runtime transitivas declaradas en su POM.
- Licencia dual: Eclipse Public License 2.0 (EPL-2.0) o Eclipse Distribution
  License 1.0 (EDL-1.0, licencia estilo BSD). Textos de referencia:
  https://raw.githubusercontent.com/locationtech/jts/master/LICENSE_EDLv1.txt,
  https://raw.githubusercontent.com/locationtech/jts/master/LICENSE_EPLv2.txt
  y https://raw.githubusercontent.com/locationtech/jts/master/LICENSES.md
- **Opción declarada para esta distribución: EDL-1.0.** Se incluyen también
  los textos completos de EDL-1.0 y EPL-2.0 en
  `app/src/main/assets/third_party/` para su empaquetado en el APK. Copyright
  (c) 2007, Eclipse Foundation, Inc. and its licensors. Se conserva el aviso
  de terceros contenido en el `LICENSES.md` de JTS (código de GeoTools bajo
  OSGeo BSD).
- El jar contiene 732 clases (class version 52 / Java 8). Incluye paquetes
  `org.locationtech.jts.awt.*` y parsers XML no usados por el motor RAW_UNION;
  R8/minificación release los descarta/valida mediante las reglas acotadas de
  `app/proguard-rules.pro`.
- **Obligación legal aún no concluida:** la selección EDL-1.0 y la inclusión
  de textos/avisos en el APK deben ser revisadas por el responsable legal
  antes de la distribución pública. No se afirma aquí un dictamen jurídico.
- Estrategia de trabajo (2026-12-15): durante el desarrollo el artefacto
  habitual de CI es el APK Debug; la configuración R8/Release y las reglas
  acotadas de `app/proguard-rules.pro` se conservan para la primera Release.
  La compatibilidad definitiva de JTS 1.20.0 con R8, la presencia de los 4
  assets de licencias/avisos en el APK y esta documentación deben revalidarse
  antes de la primera Release (ver `docs/RELEASE_STRATEGY.md`).
- Pendiente de validación: revisión legal final de la selección EDL-1.0 y
  avisos, y prueba física en dispositivo Android real con el APK Release
  firmado que se genere fuera de CI. El APK release histórico de CI es
  unsigned y no satisface esa validación.

## Filament (filament-android y gltfio-android 1.82.0)

- Uso: motor de dibujo de la vista 3D (decisión D8), en `:app` tras la interfaz
  `SpatialRenderer`. Sin conexión ni servicios.
- Proyecto: https://github.com/google/filament
- Licencia: Apache-2.0 (https://www.apache.org/licenses/LICENSE-2.0).
- Texto y aviso incluidos en `app/src/main/assets/third_party/`.
- Pendiente antes de una Release: validar R8 y la revisión legal.

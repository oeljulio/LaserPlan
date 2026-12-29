# BIM-2.1 — Cierre de implementación e integración

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** CERRADA a nivel de implementación e integración. La aceptación
física de esta versión permanece pendiente.

## Alcance entregado

Herramientas de precisión 2D sobre la única fuente de verdad `BimDocument`:
Snap a nodos BIM y primitivas gráficas (extremos, vértices, puntos medios,
centros, cuadrantes y puntos de referencia), intersecciones en planta,
perpendicular, paralela y extensión; Orto 90°; Polar 15°/30°/45°/90°;
ajuste a rejilla adaptativa; marcador visual y entrada opcional de longitud
exacta en mm.

El motor es Kotlin/JVM en `:geometry`; consulta el documento, no crea un
modelo geométrico paralelo, no persiste candidatos y no modifica topología.
Las intersecciones en planta no implican unión 3D ni división de muros.
Las mutaciones siguen bajo comandos BIM y validación transaccional.

## Integración

- PR #6: https://github.com/oeljulio/LaserPlan/pull/6
- Rama: `bim/2.1-precision-tools`
- Código HEAD validado por CI PR: `b59cea8c2bd697370efd9a4781d4d80ea3a78631`
- Commit de integración squash en `main`:
  `7a0f3cff18bf666dad40e257fe7f202761c86c56`.

## Verificación CI

- CI PR #6 run `51379201204`: **SUCCESS** sobre el código HEAD.
- CI post-merge run `51380765893`: **SUCCESS** sobre el commit integrado.
- Tareas completadas en ambos: `:geometry:test`, `:app:testDebugUnitTest`,
  `:app:lintDebug`, `:app:assembleDebug`.
- Informes JUnit de geometría post-merge: 60 suites, 551 pruebas, 0 fallos,
  0 errores, 0 omitidas. `BimSnapEngineTest`: 15 pruebas, todas correctas.
- `:app:testDebugUnitTest` terminó SUCCESS; el workflow no publica sus XML
  en el artefacto de informes de geometría, por lo que no se atribuye un
  recuento no verificado de pruebas Android.

## APK oficial post-merge

- GitHub Actions run: https://github.com/oeljulio/LaserPlan/actions/runs/51380765893
- Artefacto `LaserPlan-debug` ID `17683657065`, ZIP 14.439.702 bytes,
  SHA-256 ZIP:
  `954c96803ed75ae6b4ebce0e9ac76bd8b6799f69aeb4b0cb170ea15f9adc2164`.
- APK extraída: 15.181.924 bytes, SHA-256:
  `d7f700786d64f3d696dd8231bc920bf661d7bc1c72cb5670ce75c823d9e06337`.
- Informes post-merge, artefacto ID `17683243289`, ZIP 210.590 bytes,
  SHA-256:
  `15029d4e9e685c0b12d33c4ac1c64b164baed8de050ea1ebdea830bf6877b895`.

## Aceptación física

Pendiente: instalar esta APK en un dispositivo Android real y comprobar
visualmente el marcador Snap, captura de primitivas, Orto/Polar, rejilla,
longitud dinámica, persistencia y Undo/Redo. El usuario confirmó que la APK
BIM-2 base funciona en su dispositivo; eso no sustituye la aceptación física
de esta nueva versión.

## Límites

No implementa operaciones topológicas generales, cotas asociativas,
Offset/Trim/Extend como operaciones de edición, chaflán, empalme, secciones,
alzado, sólidos 3D ni renderer. No modifica la fuente de verdad, el formato
nativo, los contratos de persistencia ni introduce módulos/dependencias.


## Addendum — accesibilidad móvil de herramientas (2026-12-23)

La aceptación inicial de BIM-2.1 quedó bloqueada por una limitación de presentación: las herramientas estaban dentro de una fila horizontal desplazable, por lo que el usuario no encontraba los controles de precisión en pantalla. La causa fue de composición UI, no de ausencia de los estados o métodos del ViewModel.

La corrección está implementada en PR #7 (rama `fix/mobile-bim-toolbar`), todavía abierta y sin merge. Se reemplaza la fila horizontal por filas visibles, controles de precisión con estado seleccionado, selector del paso Polar accesible y objetivos táctiles de al menos 48 dp. Los campos Longitud/Espesor/Altura Z se redistribuyen para móviles estrechos.

CI run `51386230813` terminó SUCCESS sobre `c526f9e3bbb2db7ec34fb772baa5651f6b5304b6`; completó tests de geometría y app, lint, assembleDebug y publicación de artefactos. APK `LaserPlan-debug` ID `17685656882` (ZIP 14.446.376 bytes; digest SHA-256 `4ce8da506cb4854f59d480e5f6da36bade803fc9b5945ad943d565a85996df1c`). Informes geometry ID `17685482206`.

**Aceptación pendiente:** instalar esta APK en el dispositivo y verificar que las herramientas se ven y se manejan cómodamente, que el lienzo conserva espacio suficiente, y que propiedades y teclado no ocultan acciones. No declarar resuelto el problema de usabilidad hasta esa comprobación física.


## Corrección de edición de propiedades y dibujo por arrastre — 2026-12-23

- **Creación interactiva:** el modo Muro ahora distingue el toque del primer punto del arrastre del extremo final. `detectDragGestures` actualiza la previsualización temporal del extremo y confirma la operación BIM al soltar; el toque simple del segundo punto se conserva. El detector de pan/zoom no compite con el arrastre en modo Muro; las transformaciones de cámara siguen disponibles en Selección.
- **Integridad:** la previsualización sigue siendo estado temporal. La creación se confirma únicamente mediante `BimWallEditorCommands.create` y `BimDocumentSession`; no se persiste ni muta topología durante el arrastre.
- **Edición de propiedades/teclado:** se añade `imePadding` a la pantalla y desplazamiento vertical al panel de propiedades para que el teclado no tape los campos ni la acción Aplicar. Se añaden pruebas Compose para introducir y aplicar longitud, espesor y altura, y para crear un muro arrastrando el segundo extremo.
- **Cierre inesperado reportado en dispositivo:** el repositorio no contiene el logcat/stack trace del teléfono, por lo que no se atribuye una causa de crash que no se haya reproducido. La prueba automatizada cubre la ruta de edición; si la nueva APK siguiera cerrándose, el stack trace será necesario para identificar la excepción exacta del dispositivo.
- **Estado:** cambios en PR #7, rama `fix/mobile-bim-toolbar`; CI oficial de esta revisión pendiente. No integrado en `main`.

## Incidencia de verificación posterior — CI #191 (2026-12-23)

- Run `51391297315` terminó FAILURE en `:app:compileDebugUnitTestKotlin`; no se generó APK.
- El log identifica errores exclusivamente en el nuevo test Compose: `click` no resuelto, `moveTo` llamado con `durationMillis` en vez de `delayMillis`, y llamadas de entrada de texto encadenadas sobre el resultado Unit de `performTextClearance`.
- Corregido en commit `d3f20120efe378c888b5a8c877b80eb4fe208957`; test de arrastre activa modo Muro y utiliza secuencia `down/up` + movimiento. Entrada de propiedades usa llamadas independientes.
- **Estado de cierre:** bloqueado hasta CI verde sobre el nuevo HEAD y aceptación física. PR #7 abierta; sin integración en `main`.


## Incidencia CI #192 — corrección de test (2026-12-23)

- Run `51393763482` ejecutó 440 tests y falló solo el test de propiedades, línea 96: el selector buscaba el texto `2000.0` después de eliminarlo.
- Se añadieron tags estables a los tres campos de propiedades y el test ahora los utiliza para entrada de texto.
- Commits correctivos `57a606f0454b08f8b8419a1dd0a6eb2d9456fc9d` y `f6408bb7927f8b4686b2f9c3bbfa026583f22764`.
- Cierre bloqueado hasta CI verde y aceptación física. PR #7 abierta; sin merge.


## Cierre de verificación — CI #193 (2026-12-23)

- Run 51396345388 terminó SUCCESS. El job Build, tests and APK y todos sus pasos concluyeron correctamente, incluidos tests, lint, assembleDebug y publicación de artefactos.
- Commit de código probado: f6408bb7927f8b4686b2f9c3bbfa026583f22764.
- Artefactos: APK LaserPlan-debug ID 17688733588; informes de geometría ID 17690640656.
- Esta ejecución reemplaza el estado pendiente de #192. La PR #7 sigue abierta, sin integrar en main.
- Aceptación física pendiente: verificar en el teléfono que longitud, espesor y altura se editan/aplican sin cierre y que el muro se crea arrastrando el extremo con previsualización. El éxito CI no sustituye esta comprobación.


## Corrección de teclado Android — CI #195 (2026-12-23)

- Disparador confirmado por el usuario: cierre al tocar un campo de propiedades y abrir el teclado, antes de aplicar el valor.
- Se elimina `imePadding()` de la raíz del editor, que ya usa `safeDrawingPadding()` para gestionar los insets, y se añade `android:windowSoftInputMode="adjustResize"` a `MainActivity`. El panel mantiene su scroll vertical.
- Se añade test de configuración de ventana `SOFT_INPUT_ADJUST_RESIZE`. Esto verifica la configuración declarada, no sustituye la prueba del teclado real ni demuestra por sí solo que el crash del dispositivo esté resuelto.
- CI #195 (`51401418936`) SUCCESS sobre `2e8f46e2394e10b115cf8055dc7ee754ecb4717e`; job completo con tests, lint, `assembleDebug` y artefactos. APK `LaserPlan-debug` ID `17690319805`, ZIP 14.447.292 bytes; informes geometry ID `17692886043`, ZIP 210.648 bytes.
- PR #7 sigue abierta y sin merge; `main` intacta. Aceptación física pendiente: probar apertura del teclado en Longitud, Espesor y Altura Z, edición/aplicación y creación de muro por arrastre. Si vuelve a cerrarse, obtener logcat/stack trace.


### Evidencia materializada de CI #195

- Informes JUnit geometry descargados e inspeccionados: 60 suites, 551 pruebas, 0 fallos, 0 errores y 0 omitidas. ZIP `LaserPlan-CI195-geometry-reports.zip`, SHA-256 `c697310ad69a7a1d15d31293cb61e2b4c1f3b7e1a2c6bbada717d024b77e7721`.
- APK extraída del artefacto oficial `LaserPlan-debug`: 15.198.340 bytes; SHA-256 `37886a0a0f4df5630221d3e0033bc27b47a25de3a749eac8e39e830cd81d4522`. ZIP del artefacto: 14.447.292 bytes; SHA-256 `de0d1dfb5a9c91b5c3aa60b3c225ae2c0a457a3c8e65b6b3ccc2132b1c03d76f`.


## Investigación de cierre al abrir el teclado — revisión posterior a CI #195

La comparación de la PR #7 con CI #185 encontró dos cambios nuevos en el camino de ventana/panel: `windowSoftInputMode="adjustResize"` y `verticalScroll()` en el contenedor interno de propiedades. La PR retira ambos y restaura el modo soft-input predeterminado y el panel sin scroll interno de CI #185. Se conserva la distribución de los tres campos en dos filas para evitar compresión horizontal. El test de ventana se actualiza para comprobar el modo predeterminado.

Esta corrección es una reversión controlada para reducir el área de regresión; no constituye prueba de que el cierre esté resuelto. Pendientes CI sobre el nuevo HEAD y aceptación física al abrir el teclado. PR #7 sigue abierta y `main` permanece intacta.


## CI #206 y aceptación física inicial — 2026-12-23

- Run `51422885895` terminó `SUCCESS` sobre HEAD `afd535b0607ab675905a54697f038c4b7c47d122`. El job completo pasó configuración Android, tests, lint, `:app:assembleDebug` y publicación de artefactos.
- Informes JUnit de `:geometry:test`: 60 suites, 551 pruebas, 0 fallos, 0 errores y 0 omitidas. Artefacto `G0.1-geometry-test-reports` ID `17699713956`.
- APK oficial `LaserPlan-debug`, artefacto ID `17701685667`. ZIP 14.447.309 bytes, SHA-256 `9116df04b9345a90d8e46790e17a905f96d8ad33298fa93d0ed6509f68a2798f`. APK extraída 15.198.308 bytes, SHA-256 `2e1b084c9bc15906765735406b06618771641993501a2e6b1d7d44b0d2204a24`.
- **Aceptación física inicial:** el usuario instaló/probó la APK de esta ejecución y confirma que ya no se cierra al editar propiedades/abrir el teclado. Esto confirma el síntoma principal para esta prueba, no la causa exacta de la excepción ni la aceptación completa de todos los gestos y operaciones.
- La protección omite el dibujo mientras el lienzo no tiene dimensiones positivas y finitas, evitando ejecutar transformaciones de cámara durante una posible reducción temporal a cero por el IME. Se mantiene la validación estricta de dimensiones en las operaciones geométricas normales.
- PR #7 continúa abierta y sin merge; `main` no se ha modificado. Pendiente completar aceptación de edición/aplicación de los tres parámetros y creación de muro mediante arrastre con previsualización antes de cerrar la incidencia de usabilidad.


### Seguimiento posterior — aplicación de propiedades (2026-12-23)
- Se añadió cierre de foco/IME previo a aplicar cambios de propiedades, formato de hasta tres decimales solo para presentación y preservación de precisión interna.
- El cambio de longitud ahora puede mover el extremo libre alternativo cuando el extremo final está compartido; rechaza solo si ambos extremos están compartidos.
- Pruebas de regresión añadidas para formato y topología. Pendiente CI y aceptación en dispositivo. Este seguimiento no modifica el estado de cierre histórico de BIM-2.1 ni autoriza merge.


## Cierre de la corrección móvil BIM-2.1 — 2026-12-23

- **Aceptación física:** el usuario confirma que la aplicación funciona correctamente en el dispositivo tras instalar la APK de la rama `fix/mobile-bim-toolbar`.
- **CI oficial:** ejecución #213, run `51436782874`, SUCCESS sobre el HEAD exacto `9b249b6ef421fd117ff37af714b6d4b85436110e`. El job completo terminó correctamente: `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` y publicación de artefactos.
- **Artefactos:** APK `LaserPlan-debug`, ID `17707336226`; informes de geometría ID `17707646391`.
- **Cambios aceptados:** herramientas de precisión accesibles en móvil; creación de muro mediante toque y arrastre con previsualización, conservando el segundo toque; protección del lienzo ante dimensiones no renderizables; edición de longitud/espesor/altura; presentación con máximo tres decimales; preservación de nodos compartidos al modificar longitud.
- **Integridad:** previsualización temporal sin mutación del documento; confirmación por comandos BIM transaccionales. No se crea un modelo editable paralelo.
- **Estado de integración en esta revisión documental:** PR #7 lista para integración, pendiente de merge y CI post-merge. No declarar esta rama integrada hasta verificar el commit y la ejecución sobre `main`.


## Integración en main — PR #7 (2026-12-23)

- PR #7 fusionada mediante squash el 2026-12-23; commit de integración `642e8421c29f01a42791662963a8a5f962cc88c5`.
- La revisión de código fue validada por GitHub Actions #213 (`51436782874`), SUCCESS sobre el código `9b249b6ef421fd117ff37af714b6d4b85436110e`; los commits documentales posteriores usan `[skip ci]`.
- El usuario confirma que la aplicación funciona correctamente en el dispositivo.
- **CI post-merge:** ejecución #214 (`51438967454`) sobre el commit de integración `642e8421c29f01a42791662963a8a5f962cc88c5`: **SUCCESS**. Job completo y todos sus pasos en verde, incluidas `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` y publicación de artefactos.
- **Artefactos post-merge:** APK `LaserPlan-debug`, ID `17708770107` (ZIP 14.447.991 bytes); informes geometry ID `17706913037` (ZIP 211.365 bytes).

## Addendum de continuidad paramétrica (2026-12-23)

El cierre BIM-2.1 no se reabre. La evolución futura del inspector de propiedades y de los comandos debe consumir el contrato paramétrico nativo y ChangeSet ampliado, sin trasladar reglas o dependencias a la UI. Referencias: `BIM_PARAMETRIC_OBJECT_CONTRACT.md`, `BIM_NATIVE_PARAMETER_MATRIX.md` y `BIM_PARAMETRIC_ROADMAP.md`.

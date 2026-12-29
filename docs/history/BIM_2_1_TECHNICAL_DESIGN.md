# BIM-2.1 — Herramientas de precisión del editor de planta

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** integrada en `main` por PR #6, squash `7a0f3cff18bf666dad40e257fe7f202761c86c56`. CI PR `51379201204` y post-merge `51380765893` SUCCESS. Aceptación física pendiente.

## 1. Objetivo

Añadir herramientas de captura y restricciones de dirección al editor BIM-2 sin reactivar el editor CAD heredado ni introducir una segunda geometría editable. Toda coordenada resuelta procede de `BimDocument`; los cambios confirmados siguen entrando por `BimWallEditorCommands` y `BimDocumentSession`.

## 2. Alcance

- Snap a nodos BIM y primitivas gráficas del documento: extremos, vértices,
  puntos medios, centros, cuadrantes, puntos de dibujo, intersecciones en planta,
  perpendicular, paralela y extensión.
- Orto horizontal/vertical (incrementos de 90°).
- Rastreo polar configurable en incrementos 15°, 30°, 45° y 90°.
- Snap a rejilla con tamaño inicial de 100 mm; la rejilla visible sigue siendo adaptativa al zoom.
- Tolerancia de captura expresada en píxeles de pantalla y convertida a mm mediante la escala vigente del viewport.
- Indicador visual del candidato capturado.
- Entrada opcional de longitud exacta en mm durante la creación de muros.
- Controles independientes para Snap, Orto, rejilla y Polar.

## 3. Fronteras e invariantes

- `BimSnapEngine` vive en `:geometry`, consulta nodos, muros y primitivas
  gráficas de `BimDocument`; no depende de Android, Compose, JTS ni
  `GeometryModel`.
- Candidatos y ajustes son estado temporal de interacción: no se persisten ni crean entidades.
- Los candidatos conservan los IDs BIM de origen. Solo un candidato de tipo nodo puede reutilizar un `BimNodeId`.
- La intersección es una referencia de proyección en planta: no afirma contacto
  3D ni divide muros. Capturar una intersección interior no crea conectividad;
  si el comando no es topológicamente válido, el núcleo BIM lo rechaza
  atómicamente. La división general de muros pertenece a una fase posterior.
- Prioridad determinista: nodo/punto de referencia, vértice, extremo, intersección,
  punto medio, centro, cuadrante, perpendicular, extensión y paralela; después
  alineación polar y rejilla. Dentro de prioridad: menor distancia y, en empate,
  IDs ordenados; el orden de evaluación de pares de muros se normaliza por ID.
- Snap geométrico explícito prevalece sobre Orto/Polar; los fallbacks de alineación/rejilla sí se proyectan sobre la dirección restringida.
- Orto y Polar son mutuamente excluyentes en la interfaz. Orto fija 90°; Polar utiliza el paso seleccionado.
- La longitud dinámica modifica únicamente la previsualización y el punto enviado al comando. Si la longitud cambia el punto capturado, no se reutiliza el ID del nodo capturado.
- No se redondean coordenadas BIM ni se aplica tolerancia global a la geometría persistida.

## 4. Contrato de interacción

1. El viewport convierte el puntero de pantalla a XY en mm.
2. La tolerancia de pantalla se convierte a mm con `toleranceMm = tolerancePx / scaleForViewport`.
3. `BimSnapEngine` consulta candidatos del nivel activo.
4. `BimAngularConstraint` aplica Orto/Polar respetando la prioridad de las referencias explícitas.
5. La previsualización muestra el punto resultante y el marcador del candidato.
6. Al confirmar, el ViewModel crea un comando BIM; la sesión y el validador deciden si la operación es válida.
7. El Undo/Redo y el guardado permanecen bajo la sesión BIM-2 existente.

## 5. Rendimiento y determinismo

La primera implementación utiliza barrido determinista de nodos y muros del nivel activo; las intersecciones se buscan únicamente entre ejes próximos al puntero. No se añade índice espacial ni dependencia adicional sin evidencia de que el coste real lo requiera. Las pruebas deben cubrir empates, orden de inserción, segmentos finitos y límites de tolerancia.

## 6. Pruebas y aceptación

- Captura de nodo y conservación de identidad BIM.
- Extremos y puntos de dibujo; vértices, puntos medios, centros y cuadrantes
  de primitivas gráficas; intersección en planta y rechazo de rectas infinitas.
- Perpendicular y paralela respecto del punto de referencia.
- Rejilla apagada/encendida y fallback correcto.
- Orto 90° y pasos polares configurables, incluidos empates angulares.
- Precedencia de Snap explícito frente a Orto/Polar.
- Longitud dinámica, coma decimal y valores inválidos sin mutación.
- Conversión px↔mm estable con zoom y pan.
- Previsualización sin incrementar la revisión; confirmación por comando; Undo/Redo y persistencia sin cambios de contrato.
- Compose/UI: toggles, marcador y campo numérico utilizables en dispositivo.
- CI PR #6 run `51379201204` SUCCESS: `:geometry:test` (551 pruebas/60 suites),
  `:app:testDebugUnitTest`, `:app:lintDebug` y `:app:assembleDebug`.
  Informes y APK inspeccionados; hashes en `docs/BIM_2_1_CLOSEOUT.md`.
- Actualización de `AGENTS.md`, `docs/PROJECT_STATUS.md`, `docs/PLAN_EDITOR_2D.md`, diseño y cierre BIM-2.1.

## 7. Fuera de alcance

Offset, recortar, extender como operaciones de edición, chaflán, empalme, cotas asociativas completas, edición de primitivas, topología general L/T/cruz/oblicua, secciones/alzados, sólidos 3D y renderer. Estas capacidades se planifican para BIM-2.2, BIM-3 y BIM-4 según corresponda.

## 8. Referencias de investigación

- Autodesk, *Object Snaps*: extremos, puntos medios, centros, cuadrantes,
  intersecciones, extensiones, perpendicular y paralela:
  https://help.autodesk.com/cloudhelp/ENU/AutoCAD-Web-Help/files/Drafting-and-Creating/AutoCAD_Web_Help_Drafting_and_Creating_Osnap_html.html
- Autodesk, *Object Snap Tracking*: puntos de referencia y trayectorias de
  alineación: https://help.autodesk.com/cloudhelp/2025/ENU/AutoCAD-DidYouKnow/files/GUID-6FB309A8-2696-4383-8277-950E9E2756A8.htm
- Autodesk, *Create Objects with Precision and Accuracy*: Polar, entrada directa
  de distancia, Orto y ajuste a rejilla:
  https://help.autodesk.com/view/ACD/2027/ENU/?guid=ACD_FOUNDATIONS_MAIN6
- LocationTech JTS 1.20.0, *STRtree*: referencia para evaluar un índice espacial 2D si futuras mediciones demuestran que el barrido lineal no alcanza el presupuesto de interacción. No se integra ni se usa en esta fase: https://locationtech.github.io/jts/javadoc/org/locationtech/jts/index/strtree/STRtree.html

Estas referencias documentan convenciones y opciones técnicas; no implican compatibilidad con AutoCAD ni incorporación de código de terceros.


## 9. Accesibilidad de herramientas en pantalla móvil — corrección 2026-12-23

La implementación inicial colocaba todas las acciones y herramientas en una fila horizontal desplazable. Aunque las acciones existían, en anchos móviles reducidos las opciones Snap, Orto, Rejilla y Polar no quedaban visibles de inmediato. La corrección de PR #7 sustituye esa fila por una composición vertical de filas: acciones de edición/archivo y controles de precisión agrupados en dos filas de chips, con estado seleccionado explícito. El paso Polar se presenta como acción accesible junto al chip Polar. Los controles principales reservan al menos 48 dp de altura. En propiedades de muro, Longitud y Espesor comparten una fila y Altura Z ocupa otra para preservar anchura de entrada.

La prueba Compose usa ancho de referencia de 360 dp y verifica visibilidad inicial de todas las herramientas, estado de Snap, exclusión mutua Orto/Polar y ciclo de ángulos. La prueba automatizada no sustituye la validación en dispositivo: área útil del lienzo, legibilidad, interacción táctil, teclado y scroll vertical deben comprobarse físicamente.

La corrección se entrega en PR #7, rama `fix/mobile-bim-toolbar`; CI run `51386230813` terminó SUCCESS sobre código `c526f9e3bbb2db7ec34fb772baa5651f6b5304b6`. La integración en `main` y la aceptación física permanecen pendientes.


## Corrección de edición de propiedades y dibujo por arrastre — 2026-12-23

- **Creación interactiva:** el modo Muro ahora distingue el toque del primer punto del arrastre del extremo final. `detectDragGestures` actualiza la previsualización temporal del extremo y confirma la operación BIM al soltar; el toque simple del segundo punto se conserva. El detector de pan/zoom no compite con el arrastre en modo Muro; las transformaciones de cámara siguen disponibles en Selección.
- **Integridad:** la previsualización sigue siendo estado temporal. La creación se confirma únicamente mediante `BimWallEditorCommands.create` y `BimDocumentSession`; no se persiste ni muta topología durante el arrastre.
- **Edición de propiedades/teclado:** se añade `imePadding` a la pantalla y desplazamiento vertical al panel de propiedades para que el teclado no tape los campos ni la acción Aplicar. Se añaden pruebas Compose para introducir y aplicar longitud, espesor y altura, y para crear un muro arrastrando el segundo extremo.
- **Cierre inesperado reportado en dispositivo:** el repositorio no contiene el logcat/stack trace del teléfono, por lo que no se atribuye una causa de crash que no se haya reproducido. La prueba automatizada cubre la ruta de edición; si la nueva APK siguiera cerrándose, el stack trace será necesario para identificar la excepción exacta del dispositivo.
- **Estado:** cambios en PR #7, rama `fix/mobile-bim-toolbar`; CI oficial de esta revisión pendiente. No integrado en `main`.

## Corrección de CI #191 — pruebas de interacción Compose (2026-12-23)

El run `51391297315` detectó errores de compilación en el test UI, no en la implementación productiva: símbolo `click` inexistente, parámetro `durationMillis` incompatible con `moveTo` (la API expone `delayMillis`) y encadenamiento de `performTextClearance` con `performTextInput` pese a que la primera operación devuelve `Unit`. La prueba ahora activa la herramienta Muro, usa `down/up` para el punto inicial, arrastra el extremo con `delayMillis` y separa limpieza e introducción de cada campo. Commit correctivo: `d3f20120efe378c888b5a8c877b80eb4fe208957`. La CI del nuevo HEAD sigue pendiente; no se considera validada esta revisión.


## CI #192 — estabilidad de pruebas de propiedades

El run `51393763482` completó compilación y 440 pruebas, con un único fallo en `wallPropertiesRemainEditableAndApplyThroughTheBimDocument`, línea 96. La prueba buscaba el valor `2000.0` tras borrarlo, por lo que el selector no podía resolver el nodo. Se incorporaron tags explícitos para longitud, espesor y altura y se cambió la prueba para usar identificadores estables. Commits `57a606f0454b08f8b8419a1dd0a6eb2d9456fc9d` y `f6408bb7927f8b4686b2f9c3bbfa026583f22764`. Verificación posterior pendiente.


## Verificación de la corrección — CI #193 (2026-12-23)

La ejecución 51396345388 terminó SUCCESS sobre el commit de código f6408bb7927f8b4686b2f9c3bbfa026583f22764. El job Build, tests and APK completó correctamente las pruebas unitarias, lint, compilación Debug y publicación de artefactos. APK LaserPlan-debug ID 17688733588; informes geometry ID 17690640656. Este resultado supera el estado pendiente de CI #192. La aceptación en dispositivo sigue pendiente: probar edición de longitud/espesor/altura y creación por arrastre con previsualización; si el cierre persiste, hace falta logcat/stack trace para determinar su causa.


## Incidencia de teclado — corrección CI #195 (2026-12-23)

El usuario precisó que el cierre sucede al tocar un campo y abrir el teclado, no al aplicar la propiedad. En PR #7 se elimina el `imePadding()` redundante de la raíz, se mantiene `safeDrawingPadding()` como única frontera raíz de insets, se declara `windowSoftInputMode="adjustResize"` en `MainActivity` y se conserva el scroll del panel. Se añade test Compose que verifica `SOFT_INPUT_ADJUST_RESIZE`. CI #195 `51401418936` terminó SUCCESS sobre `2e8f46e2394e10b115cf8055dc7ee754ecb4717e`; tests, lint y APK completados. La corrección requiere aceptación física antes de cerrar la incidencia.


### Gestión IME del editor — regresión investigada el 2026-12-23

Para aislar el cierre reportado al enfocar Longitud/Espesor/Altura Z, la PR #7 restaura respecto a CI #185 el modo soft-input predeterminado de `MainActivity` y elimina el `verticalScroll()` interno del panel de propiedades. No se modifica `BimEditorViewModel.updateSelectedWall`, los comandos BIM ni la persistencia. El test verifica el modo de ventana esperado. Esta medida reduce diferencias frente a la base conocida, pero no identifica la excepción del dispositivo ni sustituye la aceptación física.


## CI #206 y aceptación física inicial — 2026-12-23

- Run `51422885895` terminó `SUCCESS` sobre HEAD `afd535b0607ab675905a54697f038c4b7c47d122`. El job completo pasó configuración Android, tests, lint, `:app:assembleDebug` y publicación de artefactos.
- Informes JUnit de `:geometry:test`: 60 suites, 551 pruebas, 0 fallos, 0 errores y 0 omitidas. Artefacto `G0.1-geometry-test-reports` ID `17699713956`.
- APK oficial `LaserPlan-debug`, artefacto ID `17701685667`. ZIP 14.447.309 bytes, SHA-256 `9116df04b9345a90d8e46790e17a905f96d8ad33298fa93d0ed6509f68a2798f`. APK extraída 15.198.308 bytes, SHA-256 `2e1b084c9bc15906765735406b06618771641993501a2e6b1d7d44b0d2204a24`.
- **Aceptación física inicial:** el usuario instaló/probó la APK de esta ejecución y confirma que ya no se cierra al editar propiedades/abrir el teclado. Esto confirma el síntoma principal para esta prueba, no la causa exacta de la excepción ni la aceptación completa de todos los gestos y operaciones.
- La protección omite el dibujo mientras el lienzo no tiene dimensiones positivas y finitas, evitando ejecutar transformaciones de cámara durante una posible reducción temporal a cero por el IME. Se mantiene la validación estricta de dimensiones en las operaciones geométricas normales.
- PR #7 continúa abierta y sin merge; `main` no se ha modificado. Pendiente completar aceptación de edición/aplicación de los tres parámetros y creación de muro mediante arrastre con previsualización antes de cerrar la incidencia de usabilidad.


### Actualización de propiedades y formato de presentación (2026-12-23)
- La interfaz libera foco y oculta el IME antes de ejecutar la transacción de actualización del muro.
- Longitud, espesor y altura se formatean con hasta tres decimales solo en la UI. La persistencia y geometría conservan la precisión numérica original; el parser admite coma y punto.
- El comando de longitud selecciona el extremo libre para el desplazamiento y preserva el nodo compartido. Cuando ambos extremos están referenciados por otros elementos, la operación se rechaza sin mutación.
- Esta corrección está pendiente de CI y validación física; no hay evidencia de aceptación todavía.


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

BIM-2.1 permanece cerrada. Snap/Orto/Polar/rejilla y edición de propiedades actuales son herramientas de interacción, no restricciones persistentes ni un evaluador paramétrico general. La evolución del inspector y los comandos deberá seguir `BIM_PARAMETRIC_OBJECT_CONTRACT.md` y `BIM_NATIVE_PARAMETER_MATRIX.md`; no se reabre la fase.

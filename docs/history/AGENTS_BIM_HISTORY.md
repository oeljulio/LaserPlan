# Notas BIM retiradas de AGENTS.md (históricas)

> Registro cronológico, no normativo. Varias afirmaciones quedaron superadas
> (ramas «sin merge», CI pendiente, kernel «sin iniciar»). Vigente: `../../AGENTS.md`.

- **BIM-3 P2 EN DESARROLLO**: PR #9 (`bim/3-p2-wall-kernel`), kernel JVM de muros con perfiles/bandas Z, recortes host-scoped, atribución planar, grupos topológicos explícitos, diagnósticos de calidad, conectividad prismática y B-rep poligonal candidata. CI #292 (run `51599956375`) validó exactamente el HEAD `299b45e9bc7546ba5b370373133e8b6f5f2d8ebb`: 62 suites / 597 pruebas geométricas, 0 fallos, 0 errores y 0 omitidas; `Bim3WallSolidKernelTest` 18/18 y `Bim3WallKernelTest` 21/21. Incluye pruebas seleccionadas de cruce casi coplanar, cara degenerada rechazada y contacto vértice-arista sin vértice compartido. Tests app, lint, `assembleDebug` y publicación de artefactos correctos; APK artefacto `17773018678`, informes `17772934004`. Los predicados de intersección coplanar usan SAT/orientación/intersección de segmentos con `BigDecimal` sobre las representaciones decimales canónicas de los `Double` almacenados; JTS permanece para triangulación restringida. Auditoría posterior a #292 detectó que la B-rep actual usa igualdad de coordenadas como proxy de identidad topológica en aristas, vértices, autointersecciones y conformado de aristas. Esto no satisface el contrato de conectividad explícita; existe una propuesta pendiente de aprobación en `docs/BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md`. Hasta resolverla, las comprobaciones actuales no demuestran manifold topológico. La detección tampoco está certificada para todo el dominio: faltan corpus adversarial ampliado, pruebas independientes de degeneraciones/escala, validación volumétrica completa y evaluación de escalabilidad espacial. `isClosedManifold=false` e `isValidForQuantities=false`; no se autorizan cantidades BIM. Véase `docs/BIM_3_P2_WALL_KERNEL.md`.
- **BIM-3 P2, actualizaciones del 2026-12-24 (historial y estado vigente; sin CI oficial):** corregidos `nodeRing()` (`pointOnSourceSegment`), los filtros de noding de tapas y `vertexFeatureContext` en `upperOnly`; geometría 614/614, app 446/446, lint sin errores y APK Debug compilada. El usuario confirmó el funcionamiento básico de la APK en dispositivo (no valida el kernel). El contrato de identidad topológica está aprobado e integrado en kernel y validador (actualiza la viñeta anterior): conectividad por IDs, subdivisión explícita y rechazo de contactos sin nodo compartido; geometría 625/625, app 446/446, lint sin errores. P2 permanece abierta: unión triple oblicua rechazada por coordenadas de intersección divergentes, contactos entre cuerpos, corpus adversarial y validación volumétrica; sin manifold ni cantidades. Actualización posterior el mismo día: intersecciones calculadas una sola vez en un arreglo planar exacto; geometría 630/630; la unión triple oblicua ya cierra, pero los muros casi colineales quedan `INVALID` (pendiente de decisión). Continuidad al final de `docs/BIM_3_P2_WALL_KERNEL.md`. Actualización posterior: posiciones exactas en toda la cadena de cuerpos; los muros casi colineales ya cierran con diagnóstico `SOLID_DOUBLE_PROJECTION_DEGENERATE` cuando solo colapsa la proyección `Double`; geometría 634/634. P2 sigue abierta. Auditoría posterior: la malla `Double` solo se ofrece vía `doubleMesh()` si supera sus propias comprobaciones; cobertura y volumen exactos; contactos entre cuerpos diagnosticados; geometría 640/640. **Vigente:** publicada en PR #9 con `[skip ci]`, sin CI oficial. Política aprobada: contacto de cara/arista entre cuerpos permitido e informativo (`SOLID_BODY_FACE_CONTACT`), sin unión automática; solape volumétrico positivo invalida los cuerpos afectados. Geometría 641/641. P2 abierta y cantidades deshabilitadas.
## Corrección de usabilidad móvil BIM-2.1 — 2026-12-23

- **Estado:** corrección implementada en la rama `fix/mobile-bim-toolbar`, PR #7 abierta; no fusionada en `main`.
- **Causa raíz:** la pantalla agrupaba Muro, Deshacer, Rehacer, Guardar, Snap, Orto, Rejilla, Polar, ángulo y Ajustar en una única `Row` con desplazamiento horizontal. En móviles estrechos, las herramientas de precisión quedaban fuera del área inicialmente visible.
- **Corrección:** se elimina el desplazamiento horizontal como mecanismo para descubrir herramientas. Acciones principales y herramientas de precisión se distribuyen en filas visibles; Snap, Orto, Rejilla y Polar muestran su selección mediante `FilterChip`; el paso angular queda accesible junto a Polar. Los controles principales tienen altura mínima de 48 dp. El panel de propiedades distribuye Longitud y Espesor en una fila y Altura Z en otra para evitar comprimir tres campos en pantallas estrechas.
- **Pruebas añadidas:** prueba Compose con ancho de referencia 360 dp para comprobar que Muro, Deshacer, Rehacer, Guardar, Ajustar, Snap, Orto, Rejilla, Polar y el paso angular están visibles; prueba de estado seleccionado de Snap, exclusión mutua Orto/Polar y avance del paso Polar.
- **CI oficial:** run [51386230813](https://github.com/oeljulio/LaserPlan/actions/runs/51386230813), SUCCESS sobre el commit de código `c526f9e3bbb2db7ec34fb772baa5651f6b5304b6`. Pasaron `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` y la publicación de artefactos.
- **Artefactos:** APK `LaserPlan-debug`, ID `17685656882`, ZIP 14.446.376 bytes, digest `sha256:4ce8da506cb4854f59d480e5f6da36bade803fc9b5945ad943d565a85996df1c`. Informes de geometría ID `17685482206`, ZIP 210.578 bytes, digest `sha256:9f4131911fb0f4b9bf731d9d6e63667bf8b6e0b8d3549b648f2c886184ff6886`.
- **Pendiente:** aceptación física de esta APK en un teléfono real, especialmente accesibilidad de todos los controles, legibilidad, área útil del lienzo, teclado/entrada de medidas y panel de propiedades. CI verde acredita compilación y pruebas automatizadas, no la ergonomía real. PR #7 debe revisarse antes de integrar; `main` permanece sin cambios.


## Corrección de edición de propiedades y dibujo por arrastre — 2026-12-23

- **Creación interactiva:** el modo Muro ahora distingue el toque del primer punto del arrastre del extremo final. `detectDragGestures` actualiza la previsualización temporal del extremo y confirma la operación BIM al soltar; el toque simple del segundo punto se conserva. El detector de pan/zoom no compite con el arrastre en modo Muro; las transformaciones de cámara siguen disponibles en Selección.
- **Integridad:** la previsualización sigue siendo estado temporal. La creación se confirma únicamente mediante `BimWallEditorCommands.create` y `BimDocumentSession`; no se persiste ni muta topología durante el arrastre.
- **Edición de propiedades/teclado:** se añade `imePadding` a la pantalla y desplazamiento vertical al panel de propiedades para que el teclado no tape los campos ni la acción Aplicar. Se añaden pruebas Compose para introducir y aplicar longitud, espesor y altura, y para crear un muro arrastrando el segundo extremo.
- **Cierre inesperado reportado en dispositivo:** el repositorio no contiene el logcat/stack trace del teléfono, por lo que no se atribuye una causa de crash que no se haya reproducido. La prueba automatizada cubre la ruta de edición; si la nueva APK siguiera cerrándose, el stack trace será necesario para identificar la excepción exacta del dispositivo.
- **Estado:** cambios en PR #7, rama `fix/mobile-bim-toolbar`; CI oficial de esta revisión pendiente. No integrado en `main`.

## Corrección de pruebas Compose tras CI #191 — 2026-12-23

- Run #191 (`51391297315`) falló en `:app:compileDebugUnitTestKotlin`, no en código de producción. Causas confirmadas por log: uso inexistente de `click` en `performTouchInput`, parámetro incorrecto `durationMillis` (la API usa `delayMillis`) y encadenamiento de `performTextClearance()` (devuelve `Unit`) con `performTextInput()`.
- Corrección en PR #7: el test activa primero la herramienta Muro, simula el primer toque con `down/up`, arrastra el segundo extremo usando `delayMillis` y separa limpieza e introducción de texto en llamadas distintas.
- Commit de corrección: `d3f20120efe378c888b5a8c877b80eb4fe208957`.
- Estado: nueva CI disparada por el commit pendiente; no hay APK válida de esta revisión hasta CI verde. PR #7 sigue abierta y `main` no se modifica.


## CI #192 — estabilización de selectores de propiedades (2026-12-23)

- Run `51393763482` compiló correctamente y ejecutó 440 tests; falló únicamente `BimEditorScreenTest.wallPropertiesRemainEditableAndApplyThroughTheBimDocument`, en la línea 96.
- Causa: la prueba borraba el texto `2000.0` y volvía a localizar el campo por ese valor ya eliminado. No demuestra un fallo de la mutación BIM.
- Corrección: tags semánticos estables `wall-length-field`, `wall-thickness-field` y `wall-height-field` en los tres `OutlinedTextField`; la prueba localiza por tag y ya no depende del valor transitorio.
- Commits de corrección: `57a606f0454b08f8b8419a1dd0a6eb2d9456fc9d` y `f6408bb7927f8b4686b2f9c3bbfa026583f22764`.
- CI del nuevo HEAD pendiente. No hay APK validada de run #192; PR #7 abierta y `main` intacta.


## CI #193 — corrección de propiedades y arrastre (2026-12-23)

- Run 51396345388 terminó SUCCESS. El job completo pasó checkout, JDK/SDK, verificación de entorno, tests geometry/app, lint, assembleDebug y publicación de artefactos.
- Código probado: commit f6408bb7927f8b4686b2f9c3bbfa026583f22764. APK LaserPlan-debug, artefacto ID 17688733588; informes de geometría ID 17690640656.
- Este resultado sustituye el estado «CI pendiente» registrado tras #192. PR #7 continúa abierta, sin merge; main no se ha modificado.
- Pendiente de aceptación física: instalar esta APK y comprobar edición/aplicación de longitud, espesor y altura sin cierre, además del arrastre con previsualización dinámica. El CI verde no acredita por sí solo el comportamiento en el dispositivo.


## Corrección de teclado Android — CI #195 (2026-12-23)

- El usuario reprodujo el cierre al tocar un campo y abrir el teclado, antes de aplicar cambios. Se acotó la incidencia a la ruta de apertura/gestión del IME; no se atribuye una excepción concreta porque no hay logcat del dispositivo.
- Corrección en PR #7: `MainActivity` declara `android:windowSoftInputMode="adjustResize"`; se elimina el `imePadding()` añadido en la raíz del editor, manteniendo `safeDrawingPadding()` como frontera única de insets y el scroll del panel. Se evita combinar dos mecanismos de ajuste del IME.
- Test Compose añadido para comprobar `SOFT_INPUT_ADJUST_RESIZE` en la ventana de la actividad. No demuestra por sí solo ausencia de crash en el teléfono.
- CI #195 (`51401418936`) SUCCESS sobre `2e8f46e2394e10b115cf8055dc7ee754ecb4717e`; tests, lint, `assembleDebug` y publicación de artefactos completados. APK `LaserPlan-debug` artefacto `17690319805` (ZIP 14.447.292 bytes); informes de geometría artefacto `17692886043` (210.648 bytes).
- PR #7 continúa abierta y sin merge. Aceptación física pendiente: instalar esta APK y abrir cada campo con el teclado, editar/aplicar los tres valores y comprobar el arrastre con previsualización. Si persiste el cierre, recopilar logcat/stack trace.


### Evidencia materializada de CI #195

- Informes JUnit geometry descargados e inspeccionados: 60 suites, 551 pruebas, 0 fallos, 0 errores y 0 omitidas. ZIP `LaserPlan-CI195-geometry-reports.zip`, SHA-256 `c697310ad69a7a1d15d31293cb61e2b4c1f3b7e1a2c6bbada717d024b77e7721`.
- APK extraída del artefacto oficial `LaserPlan-debug`: 15.198.340 bytes; SHA-256 `37886a0a0f4df5630221d3e0033bc27b47a25de3a749eac8e39e830cd81d4522`. ZIP del artefacto: 14.447.292 bytes; SHA-256 `de0d1dfb5a9c91b5c3aa60b3c225ae2c0a457a3c8e65b6b3ccc2132b1c03d76f`.


### Incidencia de cierre al abrir el teclado — revisión posterior a CI #195

La PR #7 revierte dos diferencias de gestión de ventana respecto a la referencia funcional CI #185: elimina `android:windowSoftInputMode="adjustResize"` de `MainActivity` y retira `verticalScroll()` del contenedor interno de propiedades. Se conserva `safeDrawingPadding()` en la raíz y se mantienen los campos Longitud/Espesor y Altura Z en filas separadas para móviles. La prueba de configuración vuelve a exigir el modo soft-input predeterminado de la referencia. Esta reversión es una hipótesis de aislamiento basada en la comparación de revisiones; no demuestra por sí sola que el cierre del dispositivo esté resuelto. CI y aceptación en dispositivo pendientes.


## Protección del lienzo durante la apertura del teclado — 2026-12-23

- **Hallazgo de código:** el `Canvas` del editor calcula inmediatamente la escala de cámara mediante `BimViewportTransform.scaleFor(width, height)`, que exige dimensiones estrictamente positivas. La raíz usa un `Column` con un `Box(weight(1f))` para el lienzo; al abrir el IME, la altura disponible puede reducirse hasta dejar temporalmente el lienzo sin área medible. Si Compose entrega altura cero, la precondición de `scaleFor` lanza una excepción durante el dibujo. Es una ruta de fallo reproducible por contrato del código y coherente con el momento del cierre, pero no se dispone del stack trace del teléfono para afirmar que sea la excepción observada.
- **Corrección defensiva:** antes de cualquier transformación geométrica, `BimEditorScreen` omite el frame si ancho o alto no son positivos o finitos. `BimViewportTransform.hasRenderableArea` centraliza esa condición; las transformaciones normales conservan su precondición estricta.
- **Regresión:** prueba JVM para lienzo cero, ancho cero, dimensión no finita y dimensiones válidas. Pendiente CI del HEAD y nueva aceptación física en Android.
- **Estado:** PR #7 abierta en `fix/mobile-bim-toolbar`; `main` intacta. Esta mitigación no se declara causa raíz confirmada hasta disponer de logcat o de una reproducción instrumentada equivalente.


## CI #206 y aceptación física inicial — 2026-12-23

- Run `51422885895` terminó `SUCCESS` sobre HEAD `afd535b0607ab675905a54697f038c4b7c47d122`. El job completo pasó configuración Android, tests, lint, `:app:assembleDebug` y publicación de artefactos.
- Informes JUnit de `:geometry:test`: 60 suites, 551 pruebas, 0 fallos, 0 errores y 0 omitidas. Artefacto `G0.1-geometry-test-reports` ID `17699713956`.
- APK oficial `LaserPlan-debug`, artefacto ID `17701685667`. ZIP 14.447.309 bytes, SHA-256 `9116df04b9345a90d8e46790e17a905f96d8ad33298fa93d0ed6509f68a2798f`. APK extraída 15.198.308 bytes, SHA-256 `2e1b084c9bc15906765735406b06618771641993501a2e6b1d7d44b0d2204a24`.
- **Aceptación física inicial:** el usuario instaló/probó la APK de esta ejecución y confirma que ya no se cierra al editar propiedades/abrir el teclado. Esto confirma el síntoma principal para esta prueba, no la causa exacta de la excepción ni la aceptación completa de todos los gestos y operaciones.
- La protección omite el dibujo mientras el lienzo no tiene dimensiones positivas y finitas, evitando ejecutar transformaciones de cámara durante una posible reducción temporal a cero por el IME. Se mantiene la validación estricta de dimensiones en las operaciones geométricas normales.
- PR #7 continúa abierta y sin merge; `main` no se ha modificado. Pendiente completar aceptación de edición/aplicación de los tres parámetros y creación de muro mediante arrastre con previsualización antes de cerrar la incidencia de usabilidad.


### Ajuste de edición de propiedades BIM-2.1 (2026-12-23)
- La edición de propiedades cierra el foco y oculta el teclado antes de publicar cambios en el documento, evitando sustituir el valor controlado de un campo mientras el IME mantiene la sesión de composición. La causa histórica del cierre no se considera demostrada sin stack trace.
- Longitud, espesor y altura se presentan con un máximo de tres decimales; el modelo conserva la precisión Double original y la entrada acepta coma o punto decimal.
- El cambio de longitud desplaza un extremo libre y conserva el nodo compartido. Solo se rechaza si ambos extremos están compartidos, para no alterar topología ajena.
- Añadidas pruebas Compose de formato y pruebas geométricas de extremos compartidos. Pendiente resultado de GitHub Actions y aceptación física.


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

## Especificación paramétrica y preparación BIM-3 (2026-12-23)

- Se publicaron tres diseños técnicos previos a implementación: `docs/BIM_PARAMETRIC_OBJECT_CONTRACT.md`, `docs/BIM_NATIVE_FORMAT_EVOLUTION.md` y `docs/BIM_3_PARAMETRIC_DESIGN.md`.
- El contrato paramétrico distingue objetos nativos tipados, definiciones/tipos/instancias cuando proceda, parámetros fuente/derivados, relaciones, restricciones, evaluación determinista y geometría reconstruible. No se fuerza a todos los objetos nativos a ser familias D7 ni se sustituye el tipado por mapas genéricos.
- Estado histórico previo a P1: el formato nativo era v1 y la evolución v2 estaba sin decidir. P1 ya ha incorporado v2 con lectura v1 y migración explícita; la exclusión de importación legacy `laserplan-plan` permanece.
- BIM-3 está en preparación de implementación: P1 (schema v2 y migración nativa) se desarrolla en PR #8; el kernel constructivo de muros verticales, huecos y espacios todavía no ha comenzado. D7, BIM-4 y las categorías BIM-5 quedan fuera de esta entrega.
- El código P1 está autorizado y en revisión en PR #8. No iniciar el kernel constructivo hasta cerrar P1 y completar las puertas de contratos, topología, perfiles, bandas Z, huecos y corpus de aceptación. No añadir dependencias/módulos ni modificar Gradle sin justificación y autorización.
- Auditoría directa adicional del código publicada en `docs/BIM_PARAMETRIC_TECHNICAL_DECISIONS.md`: confirma modelo nativo tipado, comandos Put/Remove/Batch, ChangeSet limitado a IDs directos, restricciones Orto/Polar temporales y codec v1 sin metamodelo general. Recomendaciones R1–R9: no usar mapas genéricos para nativos, no duplicar relaciones ya tipadas, no introducir solver universal, ampliar ChangeSet y respetar los límites D7.
- Nueva especificación `docs/BIM_NATIVE_PARAMETER_MATRIX.md`: matriz real/propuesta de parámetros fuente y derivados para Level/Node/Wall/Opening/Space, dependencias reconstruibles, evaluación incremental y ChangeSet objetivo. No duplicar valores ni relaciones tipadas.
- Nueva especificación `docs/BIM_D7_NATIVE_INTEGRATION.md`: frontera entre objetos BIM nativos y D7, composición DAG, hosting raíz y capacidades v1 exclusivamente `HOST_ATTACH`/`HOST_OPENING`; BIM-3 no implementa D7.
- Roadmap de cierre técnico y puertas BIM-3: `docs/BIM_PARAMETRIC_ROADMAP.md`. P0 contrato nativo, P1 persistencia nativa, P2 geometría BIM-3, P3 frontera D7; la implementación propuesta empieza solo después de cerrar y revisar estos entregables.
- Contrato de publicación conjunta de documento y geometría: `docs/BIM_TRANSACTION_DERIVATION_CONTRACT.md`; corpus geométrico de aceptación: `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`; revisión del esquema nativo: `docs/BIM_NATIVE_FORMAT_REVIEW.md`. No reabrir fases cerradas.
- BIM-3 debe respetar contratos ya ratificados en BIM-0: perfil rectangular centrado en eje con extremos perpendiculares; bandas Z y unión física; huecos recortan solo la contribución del anfitrión; `UNSET` no produce corte 3D; espacios simples sin islas/puentes. Consultar `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`.
- G0.1: el modelo/codec v1 no conservaba procedencia numérica. P1 implementa registros tipados en v2 y migración explícita desde v1; CI #242 validó el código. Nunca inferir decimal, resolución o exactitud históricos.
- La matriz G0.4 de comandos y derivaciones obligatorias está en `docs/BIM_COMMAND_DERIVATION_MATRIX.md`. No asumir que todas las ediciones requieren geometría 3D completa; cerrar la política VALID/DEGRADED/INVALID por intención antes de implementar el coordinador.
- BIM-3: los encuentros T/cruz requieren división semántica explícita de muros y nodo compartido; no inferir topología desde cruces XY. Revisar la propuesta SplitWall/ReverseWall y remapeo de huecos en `docs/BIM_3_PARAMETRIC_DESIGN.md` antes de aprobar el alcance de comandos.
- La herramienta de muro aún no conecta topológicamente un extremo aceptado en el interior de un eje: revisar el contrato de snap tipado, preview y SplitWall en `docs/BIM_3_PARAMETRIC_DESIGN.md` antes de declarar encuentros T/cruz funcionales.
- La conectividad BIM requiere también `JoinNodes` explícito para identidades coincidentes distintas; no fusionar por coordenadas/proximidad. Contrato y pruebas en `docs/BIM_3_PARAMETRIC_DESIGN.md` y `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`.
- No permitir que `PutWall` genérico cambie extremos/orientación/nivel de un muro existente; BIM-3 requiere comandos tipados ReverseWall/SplitWall/JoinNodes y remapeo explícito de huecos.
- Antes de BIM-3, resolver la semántica de `OPENINGS_OVERLAP`: el validador actual compara solo offsets/anchos; revisar la propuesta de solape 2D local y los casos O-014–O-019 en la documentación BIM-3.
- JTS 1.20: `OverlayNGRobust` no garantiza por sí solo preservar rasgos G0.1; Polygonizer requiere linework noded; `STRtree` es 2D, no BVH 3D. Consultar BIM_3_PARAMETRIC_DESIGN.md y la matriz de aceptación antes de seleccionar estrategia.
- Documento consolidado de revisión y puerta de entrada a BIM-3: `docs/BIM_3_ENTRY_REVIEW.md`. Consultarlo antes de proponer o iniciar implementación.

## Resolución contractual BIM-3 — 2026-12-23

- Referencia normativa: `docs/BIM_3_CONTRACTS_RESOLVED.md`; prevalece sobre propuestas/addenda anteriores de matrices, topología, huecos, bandas, fallback y tolerancias.
- Corpus semilla: `docs/bim3-corpus/v1/` (20 fixtures; 14 oráculos matemáticos independientes y 6 verificaciones contractuales). No equivale a ejecución de JTS ni del kernel productivo.
- P1 de persistencia nativa v1→v2 para metadatos de procedencia numérica G0.1 es obligatorio antes de BIM-3. Migración legacy `laserplan-plan` continúa excluida.
- P1 schema v2/migración está CERRADA e integrada en main por PR #8. El kernel geométrico BIM-3 (P2) permanece sin iniciar; no confundir cierre de P1 con aceptación de sólidos productivos.
- No inventar tolerancias métricas: sin rejilla fija global ni epsilon universal. D5 usa `VERTICAL_MATCH_MM = 0.0001 mm` exclusivamente para warning no bloqueante. Tolerancias de overlay/área/volumen/Hausdorff se calibran con corpus completo y ejecución del kernel.


## Evolución nativa BIM-3 — P1 cerrada (2026-12-24)

- PR #8, rama `bim/3-native-v2-migration`: implementación de `laserplan-bim` schema v2 y migración explícita v1→v2.
- v2 conserva los campos fuente tipados en las entidades y añade únicamente metadatos de procedencia por `elementId + parameterId`; no duplica el valor BIM efectivo.
- Lectura v1 permanece disponible y no modifica archivos. Guardar un documento v1 exige ejecutar primero la migración explícita.
- La migración conserva IDs y Double históricos, asigna `MIGRATED_UNKNOWN` sin inferir decimal/resolución/exactitud y conserva el original como backup atómico.
- Las modificaciones de un parámetro invalidan su procedencia en la misma transacción; Undo/Redo debe restaurarla coherentemente.
- La aceptación depende de GitHub Actions sobre el SHA exacto. No se requiere OpenCode para compilar ni probar.
- No se ha iniciado todavía el kernel geométrico BIM-3 ni se han añadido módulos/dependencias.


## Principio paramétrico aprobado (2026-12-24)

Respetar la separación vinculante entre definición/tipo e instancia, la clasificación de parámetros (tipo, instancia, derivado, heredado, restringido y sobrescribible autorizado), los materiales tipados reutilizables y la edición transaccional de tipos con análisis de impacto. No implementar propiedades de tipo como campos libres de instancia ni duplicar valores derivados. Consultar `docs/BIM_PARAMETRIC_OBJECT_CONTRACT.md` y `docs/BIM_PARAMETRIC_ROADMAP.md`; la aprobación del principio no equivale a aprobación de detalles aún pendientes ni a implementación existente.


### Cierre BIM-3 P1 — 2026-12-24

- PR #8 integrada en `main` mediante squash commit `abadd813480dfea91e07825f1e7efc507b80b7b9`.
- CI PR #242 (`51482563715`) SUCCESS sobre el SHA de código `d0ac4cfadf9dc3f99e5265fb88ff82d8ad39d38d`: 60 suites / 558 pruebas de geometría, sin fallos, errores ni omitidas; tests Android, lint y APK correctos.
- El commit squash conserva el mismo árbol de código validado por #242; CI post-merge #244 está ejecutándose sobre el commit de integración y debe verificarse antes de declarar aceptación post-merge.
- P1 incluye schema v2, procedencia numérica tipada, lectura compatible v1, migración explícita v1→v2, backup original, sustitución atómica y flujo Android de migración confirmada.
- No incluye kernel geométrico productivo, sólidos constructivos, renderer 3D ni sistema general de tipos/materiales.


## BIM-3 P2 (kernel de muros) — estado 2026-12-25

Prevalece sobre las notas anteriores de P2. Alcance acordado para cerrar la PR
#9: **solo el kernel de muros**; espacios, comandos topológicos, BVH, picking,
snapping y proyecciones siguen pendientes dentro de BIM-3. Política confirmada
por el usuario: todo contacto sin nodo compartido dentro de un grupo se rechaza.
`isClosedManifold` es true solo tras todas las comprobaciones exactas;
`isValidForQuantities` sigue false. Detalle y límites en
`docs/BIM_3_P2_WALL_KERNEL.md`.

## Contrato de identidad topológica aprobado — 2026-12-24

El contrato de `docs/BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md` está aprobado y es vinculante para BIM-3 P2. La identidad topológica nunca se infiere de coordenadas: usar IDs tipados de vértices/aristas, usos orientados, registro canónico con procedencia determinista y subdivisión explícita propagada a todas las incidencias. IDs distintos en una misma coordenada permanecen distintos; un ID reutilizado con coordenadas distintas invalida la derivación. Manifold, enlaces de vértices y características compartidas en autointersecciones se validan por IDs; las coordenadas se usan solo en predicados geométricos. Los IDs derivados deben quedar ligados a documentId, revisión y versión de algoritmo, sin persistirlos en schema v2 si se regeneran determinísticamente. La aprobación autoriza implementación dentro de PR #9, no su merge. No habilita cantidades, manifold certificado, picking/snapping 3D ni edición geométrica hasta superar todas las puertas de validación.

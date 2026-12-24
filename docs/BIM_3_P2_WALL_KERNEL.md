# BIM-3 P2 — kernel constructivo de muros

**Estado: EN DESARROLLO.** La evidencia siguiente valida el HEAD de PR #9; no cierra BIM-3 P2 ni amplía los contratos aprobados en `BIM_3_CONTRACTS_RESOLVED.md`.

## Alcance implementado

El kernel JVM deriva, sin mutar ni persistir el documento:

- Perfiles de muros desde `BimDocument`, con bandas Z semiabiertas formadas por cotas críticas exactas.
- Recortes de huecos exclusivamente sobre su muro anfitrión y en bandas completamente contenidas en el intervalo vertical del hueco.
- Conservación de huecos heredados con alféizar `UNSET`, sin inventar cota; se emite `OPENING_SILL_UNSET` y se degrada el grupo.
- Partición planar mediante el adaptador JTS encapsulado, con atribución por `BimWallId`.
- Agrupación topológica solo por referencias explícitas al mismo `BimNodeId`; coincidencia geométrica no crea conectividad.
- Diagnósticos de oclusión, solape entre grupos desconectados y fallos de derivación; calidad `VALID/DEGRADED/INVALID` por grupo y global.
- Conectividad prismática provisional por contacto de cara de área positiva, con contacto puntual o lineal no conectivo.
- B-rep poligonal candidata: tapas horizontales, retornos de interfaces, caras verticales y anillos interiores; conformado de aristas para eliminar T-junctions.
- Validación de incidencia doble orientada de aristas y enlace local de vértices como ciclo único. La segunda comprobación conserva multiplicidad para no colapsar incidencias distintas.
- Orientación volumétrica global mediante suma algebraica de determinantes de las caras; clasifica OUTWARD, INWARD o DEGENERATE sin publicar magnitudes de volumen. Se ejecuta solo después de superar cierre de aristas y enlaces de vértices.
- Triangulación restringida de cada cara plana, incluidos anillos interiores, mediante JTS. La comprobación de intersecciones entre triángulos de caras distintas usa filtros AABB y predicados 3D `BigDecimal`; para triángulos coplanares emplea SAT, orientación y pruebas de segmentos 2D con `BigDecimal`, sin overlay JTS en la clasificación de contactos. La característica compartida por arista/vértice se distingue en los casos cubiertos.

La medida `partitionedMeasureMm3` es intermedia y no es un volumen BIM publicable. La presencia de caras y el paso de estas dos comprobaciones topológicas no certifican por sí solos un sólido 3D válido.

## Evidencia verificada

GitHub Actions #292, run `51599956375`, validó exactamente el HEAD `299b45e9bc7546ba5b370373133e8b6f5f2d8ebb`:

- 62 suites / 597 pruebas de geometría.
- 0 fallos, 0 errores y 0 omitidas.
- `Bim3WallSolidKernelTest`: 18/18; incluye cruce no adyacente, contacto por vértice/arista, arista compartida coplanar/no coplanar, solape coplanar indebido, solape no coplanar más allá del vértice, triangulación restringida con hueco, cruce casi coplanar sin epsilon, rechazo de cara degenerada y contacto vértice-arista no compartido.
- JDK 17, Android SDK, Gradle, tests, lint, `assembleDebug` y publicación de informes/APK: todos los pasos SUCCESS.
- Artefactos: informes ID `17772934004`; APK ID `17773018678`.

La validación de intersecciones es un primer filtro de aceptación, no una prueba formal de robustez universal. **Hallazgo adicional de auditoría:** la B-rep productiva candidata todavía identifica vértices/aristas por igualdad de coordenadas y `conformFaceEdges` subdivide con puntos colineales globales. Por ello, no distingue una característica topológica compartida de una coincidencia geométrica sin conectividad explícita. Las pruebas históricas no certifican manifold topológico. El usuario aprobó el contrato vinculante de identidad explícita el 2026-12-24; véase `BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md`. JTS se usa para la triangulación restringida; los predicados coplanares y 3D usan `BigDecimal.valueOf(Double)`, es decir, operaciones exactas sobre la representación decimal canónica de cada `Double` almacenado, no una garantía de precisión real infinita ni de exactitud respecto a datos anteriores al redondeo binario. La triangulación exige que todos los vértices proyecten a vértices ya declarados. La ejecución compara pares de triángulos con filtros AABB y todavía no incorpora índice espacial. Los tests cubren casos concretos, no todas las degeneraciones, escalas ni configuraciones topológicas.

## Límites y prohibiciones vigentes

- `Bim3WallSolidBody.isClosedManifold` permanece siempre `false`; `Bim3WallKernelResult.isValidForQuantities` permanece siempre `false`.
- No se habilitan cantidades, áreas/volúmenes BIM publicables, picking/snapping 3D ni edición geométrica basada en estas derivaciones.
- La detección inicial de intersecciones entre triángulos de caras distintas ya está implementada y probada en escenarios concretos, incluidos contacto por vértice-arista sin vértice compartido, cruce casi coplanar y rechazo de triángulo degenerado; falta ampliar el corpus adversarial y demostrar exhaustividad en configuraciones coplanares/degeneradas y escalas extremas.
- La orientación volumétrica global se clasifica mediante volumen firmado en los casos derivados y sintéticos probados; sigue pendiente demostrar orientación consistente y validez volumétrica general con una detección de intersecciones exhaustiva.
- Pendiente validar conectividad entre cuerpos/superficies y espacios volumétricos, así como interfaces internas en casos generales.
- Pendiente ampliar corpus y oráculos independientes para encuentros, huecos, bandas, degeneraciones y fallos; calibrar tolerancias con evidencia y no con epsilons universales.
- No incluye losas, pilares, cubiertas, escaleras, renderer Filament, UI 3D, D7, BLE ni BIM-5.
- Cualquier overlay fallido, atribución incierta o topología inválida debe permanecer diagnosticado y no consumible; no se permite fallback aproximado para mediciones o edición.

## Siguiente trabajo

1. Integrar el registro topológico explícito en el constructor B-rep y retirar los validadores basados en igualdad de coordenadas; no habilitar manifold ni cantidades antes de ello.
2. Ampliar y endurecer la detección de intersecciones 3D con corpus adversarial independiente: coplanaridad, caras degeneradas, solapes parciales, contactos de arista/vértice, grandes offsets y escalas extremas; documentar sus límites demostrados.
3. Añadir aceleración espacial determinista cuando el corpus y perfiles de rendimiento justifiquen un índice, sin cambiar los predicados geométricos.
4. Validar consistencia de orientación por cara y demostrar que la orientación volumétrica sigue siendo fiable en cuerpos sin intersecciones.
5. Resolver conectividad volumétrica y espacios, incluyendo cuerpos que se tocan por cara, arista o punto.
6. Mantener prohibidas cantidades hasta que toda la cadena de validación geométrica y topológica sea demostrable.


## Contrato de identidad topológica aprobado e implementación inicial

El usuario aprobó el 2026-12-24 el contrato de `BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md`. Es vinculante: identidad de vértices/aristas separada de coordenadas, IDs ligados a documento/revisión/algoritmo, procedencia semántica determinista, usos orientados, ausencia de soldadura por coordenadas y subdivisión explícita propagada a todas las caras incidentes.

Se añadió la primera infraestructura JVM en `Bim3Topology.kt`:

- IDs tipados `Bim3VertexId`, `Bim3EdgeId` y `Bim3FaceId`.
- Ámbito de identidad ligado a `documentId`, revisión y versión de algoritmo.
- Procedencia tipada de vértices/aristas sin coordenadas en sus claves.
- Registro canónico que rechaza reutilizar un ID con otra posición/extremos, pero permite IDs distintos en una misma coordenada.
- Caras con bucles de usos orientados; comprobación de cierre por IDs.
- Subdivisión explícita de arista que actualiza todos los usos incidentes y conserva su orientación.
- Comprobación de incidencia doble orientada por ID de arista y enlace de vértice como ciclo único por ID.

Se añadieron pruebas adversariales en `Bim3TopologyTest.kt` para identidad/reutilización, coordenadas coincidentes no soldadas, aristas distintas con extremos iguales, arista compartida con usos opuestos, subdivisión propagada y dos shells que comparten solo un ID de vértice frente a shells con vértices coincidentes pero IDs distintos.

**Límite de este incremento:** la infraestructura todavía no está conectada a `Bim3WallSolidKernel` ni a `Bim3SelfIntersectionValidator`. La B-rep productiva existente continúa usando coordenadas como identidad; por tanto, el hallazgo sigue abierto y no se certifica manifold. La integración del constructor con procedencia real de la geometría planar, la sustitución de los validadores y las pruebas CI exactas siguen pendientes. No habilitar cantidades, picking, snapping ni edición geométrica.


### CI #303 — infraestructura inicial de identidad topológica

GitHub Actions #303, run `51602722837`, SUCCESS sobre SHA de código `173bc65f2c59e92937e7b592db0e31a25bb78077`:

- 63 suites / 606 pruebas geométricas; 0 fallos, 0 errores y 0 omitidas.
- `Bim3TopologyTest`: 9/9; `Bim3WallKernelTest`: 21/21; `Bim3WallSolidKernelTest`: 18/18.
- Tests JVM, tests Android, lint, `assembleDebug` y publicación de artefactos: SUCCESS.
- Informes ID `17775281948`; APK ID `17774703538`, 15.296.612 bytes, SHA-256 `8ad8f1bf77746ec0dc564902cc01e67c5561adbf3fb7484e0f5bfebf519c634b`.

La verificación cubre la infraestructura de identidad topológica y sus pruebas, pero **no** la integración con la B-rep productiva. `Bim3WallSolidKernel` y `Bim3SelfIntersectionValidator` siguen usando puntos/coordenadas para identificar características compartidas; el hallazgo de auditoría continúa abierto y no se certifica manifold ni se habilitan cantidades.


### CI #306 — endurecimiento atómico del registro topológico

GitHub Actions #306, run `51604439477`, SUCCESS sobre SHA exacto `0766ca475c927215922f557cac833a43d141d62b`:

- 63 suites / 608 pruebas geométricas; 0 fallos, 0 errores y 0 omitidas.
- `Bim3TopologyTest`: 11/11; `Bim3WallKernelTest`: 21/21; `Bim3WallSolidKernelTest`: 18/18.
- Tests JVM/Android, lint, `assembleDebug` y publicación de artefactos: SUCCESS.
- Informes ID `17776671616`, ZIP 221.075 bytes, SHA-256 `f573a9c11114f98f5ca220cd7dee5e477172579af830e13de089c92e80aca85a`.
- APK ID `17776412479`, ZIP 14.547.801 bytes; APK extraída 15.296.612 bytes, SHA-256 `eafe1821f78de89973913dcabd8098956d4c5bad3f21638c33fee1ca7695c93a`.

El registro prepara y valida todos los cambios de subdivisión antes de aplicarlos; comprueba con predicados exactos sobre los Double almacenados que los puntos interiores pertenecen y están ordenados sobre la arista; propaga la subdivisión a todos los usos incidentes; elimina la arista padre al confirmar; y rechaza aristas/vértices huérfanos en las comprobaciones de cierre. Una subdivisión fallida conserva intacto el registro.

**Límite:** #306 valida infraestructura del registro y atomicidad, no la integración con la geometría planar/B-rep ni con el detector de autointersecciones. La auditoría sobre identidad basada en coordenadas permanece abierta. No se certifica manifold ni se habilitan cantidades, picking, snapping o edición geométrica.

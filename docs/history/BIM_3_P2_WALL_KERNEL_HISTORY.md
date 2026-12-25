# BIM-3 P2 — historial del kernel de muros (superado)

> **Registro histórico, no normativo.** Conserva las notas cronológicas del
> 2026-12-24 y 25 tal como se escribieron. Varias afirmaciones quedaron
> superadas. El estado vigente está en `../BIM_3_P2_WALL_KERNEL.md`.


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


## Correcciones locales de noding y procedencia — 2026-12-24 (no publicadas en GitHub)

### Causa raíz de la falla de compilación CI #339

CI #339 (run `51638075310`) falló compilando Kotlin con:
`No value passed for parameter 'vertexFeatureContext'.`
en `Bim3WallSolidKernel.kt:174`. La llamada a `addHorizontalFaces()` para `regions.upperOnly` (cara `HORIZONTAL_NEGATIVE_Z`) no pasaba el argumento `vertexFeatureContext`, mientras que las otras tres llamadas a `addHorizontalFaces()` y la de `addVerticalFaces()` sí lo pasaban.

### Cambio 1: `vertexFeatureContext` en la cara horizontal `upperOnly`

`addHorizontalFaces(faces, regions.upperOnly, z, HORIZONTAL_NEGATIVE_Z, positiveZ = false, splitPoints, overlay, vertexFeatureContext)`. Esto hace coherente el uso del contexto de procedencia planar entre las caras horizontales inferior, superior y de interfaz.

### Cambio 2: Filtros de noding de las tapas horizontal

Los puntos de noding de las tapas estaban filtrados al revés:
- Antes: `filter { key.second == firstBandIndex }` para `firstBottomSplitPoints` y `filter { key.first == lastBandIndex }` para `lastTopSplitPoints`.
- Después: `filter { key.first == firstBandIndex }` para la tapa inferior y `filter { key.second == lastBandIndex }` para la tapa superior, de modo que tapas y caras verticales comparten la misma subdivisión de interfaz.

### Cambio 3: `nodeRing()` en `BimPlanarOverlayAdapter.kt`

Se reemplazó la comprobación con `RobustLineIntersector` (3 argumentos) + `getIntersection(0).equals2D(point)`, que no inicializaba el punto de intersección y por tanto nunca insertaba vértices de interfaz. Ahora se usa `Bim3ProvenancePredicates.pointOnSourceSegment(candidate.xMm, candidate.yMm, start.xMm, start.yMm, end.xMm, end.yMm)`, que admite exclusivamente el error de representación acotado por ULP de las coordenadas del punto derivado. No se introduce ninguna tolerancia geométrica nueva ni se sueldan coordenadas.

### Resultados de pruebas locales (sin CI oficial)

- `windowOpeningProducesClosedBoundaryWithTwoExposedHorizontalReturns`: **PASS** (1 tapa horizontal positiva y 1 negativa, frontera cerrada, calidad `DEGRADED`).
- `isolatedWallProducesClosedSixFaceBoundary`: **PASS** (6 caras, 12 aristas, orientación `OUTWARD`, calidad `DEGRADED`).
- `obliqueJunctionKeepsExplicitTopologyAndCompleteOwnerAttribution`: **PASS**.
- `:geometry:test` completo: **614/614** (0 fallos, 0 errores, 0 omitidas).
- `:app:testDebugUnitTest`: **446/446**; `:app:lintDebug`: sin errores; `:app:assembleDebug`: correcto.

#### Estado real de la identidad topológica (revisión de código, 2026-12-24)

> **Superado** por «Integración de la identidad topológica» al final del documento.

Esta revisión corrige las afirmaciones anteriores de este documento según las cuales el registro «todavía no está conectado» al kernel y «la B-rep identifica por coordenadas» (incluidos «Límites» de CI #303/#306, el hallazgo de auditoría y el punto 1 de «Siguiente trabajo»). Se conservan como registro histórico.

Comprobado en el código (commit `95e9051`, anterior a las correcciones locales):

- `Bim3WallSolidKernel.buildTopology` registra vértices, aristas y caras en `Bim3TopologyRegistry` a partir de la procedencia planar.
- La incidencia de aristas y los enlaces de vértices de la B-rep se comprueban sobre ese registro.
- El kernel llama a `Bim3SelfIntersectionValidator` con los mapas de IDs de vértices y aristas por cara.

Sigue **pendiente**: conectar **correctamente** las identidades de vértices y aristas con el kernel y el validador de autointersecciones, y demostrarlo. El cableado existe, pero eso no prueba que la identidad sea correcta:

- Los mapas que el kernel entrega al validador se indexan por coordenada (`Bim3Point3`) dentro de cada cara.
- `hasSelfIntersections(faces)` sin IDs y `validateVertexLinks(faces)` siguen basados en coordenadas; en la búsqueda realizada solo los llaman las pruebas.
- El kernel no propaga subdivisiones explícitas de arista mediante el registro; depende del noding planar previo.
- Falta ampliar el corpus adversarial (coplanaridad, caras degeneradas, solapes parciales, contactos de arista/vértice, grandes offsets, escalas extremas).
- Falta validar la conectividad entre cuerpos/superficies, los espacios volumétricos y las interfaces internas.

`isClosedManifold=false` e `isValidForQuantities=false` se mantienen: no se habilitan manifold ni cantidades BIM sin validación. BIM-3 P2 permanece **abierta**.

### Aceptación física básica

El usuario confirmó que instaló y probó la APK Debug local y que funciona correctamente. Es una aceptación básica de la aplicación. **No valida el kernel**: `app/src/main` no referencia el kernel de muros BIM-3.

## Integración de la identidad topológica — 2026-12-24 (local, sin CI oficial)

Sustituye al estado anterior de identidad, a la subdivisión por `nodeRing` y a las correcciones locales de filtros de noding, que quedan como registro histórico.

### Causas raíz corregidas

1. **Identidad inestable de huecos.** La feature era `cutout:<índice en la banda>`: dos huecos distintos en bandas distintas compartían identidad. Ahora es el ID del hueco (`BimJtsWallProfile.cutoutKeys`). Dos ventanas a distinta altura en un muro pasan de `INVALID` a frontera cerrada.
2. **Subdivisión por colinealidad.** Se insertaba cualquier punto situado sobre un segmento, con listas distintas para tapas y caras laterales. Ahora un vértice solo corta una arista si declara una de sus features; la subdivisión se calcula una vez por componente, llega a punto fijo entre bandas y se aplica a todas las caras antes de registrar aristas. Si falla, el cuerpo queda `INVALID` sin topología parcial.
3. **Coordenadas como identidad.** La frontera Z se identifica por ordinal y no por cota; el validador lee vértices y aristas del registro; se eliminaron `hasSelfIntersections(faces)` y `validateVertexLinks`, basados solo en coordenadas.
4. **Contactos soldados por la unión planar.** Las features de un vértice deben compartir nodo BIM por parejas; compartir grupo mediante una cadena de nodos no basta.
5. **IDs repetidos entre cuerpos.** El ámbito de identidad incluye grupo y componente.

### Diagnósticos añadidos

- `SOLID_CONTACT_WITHOUT_SHARED_IDENTITY`
- `SOLID_UNSHARED_COINCIDENT_VERTICES`
- `SOLID_TOPOLOGY_IDENTITY_INCONSISTENT`

El validador también rechaza, dentro de una cara, IDs coincidentes y vértices apoyados en una arista ajena.

### Verificación local

- `:geometry:test` 625/625 (64 suites; `Bim3WallSolidKernelTest` 29).
- `:app:testDebugUnitTest` 446/446. `:app:lintDebug` 0 errores, 15 advertencias.
- `:app:assembleDebug` no se ejecutó; `app/src/main` no usa el kernel sólido.
- Pruebas nuevas: IDs distintos coincidentes, aristas independientes, shells que se tocan sin identidad, contacto dentro de una cara, identidad de huecos, subdivisión entre bandas escalonadas, determinismo por revisión, contacto entre muros sin nodo y uniones colineal, L, T, X y oblicua.
- Sonda comparativa con la copia anterior (uniones L/T/X, habitación, puertas y ventanas): sin regresiones.

### Pendiente antes de declarar manifold o habilitar cantidades

`isClosedManifold=false` e `isValidForQuantities=false` se mantienen.

- **Unión triple oblicua:** la partición planar obtiene una misma intersección con `Double` distintos (difieren en las últimas cifras) y el cuerpo se rechaza. Requiere calcular cada intersección una sola vez, o una decisión explícita sobre unificación por ULP que hoy el contrato no permite.
- La atribución de features a segmentos y vértices sigue siendo geométrica (JTS no conserva linaje), acotada por ULP y por nodos compartidos.
- Los componentes se agrupan por contacto geométrico de área positiva y no se comprueban contactos entre cuerpos distintos.
- Una arista cuyas features difieran entre caras vecinas, o dos vértices con las mismas features, se rechazan; no está demostrado que todos los casos legítimos cierren.
- Corpus adversarial (escalas extremas, grandes offsets, solapes parciales), validación volumétrica y escalabilidad espacial.
- `nodeRing` ya no tiene usos en producción; se conserva porque su corrección local estaba sin publicar.

## Resumen anterior — 2026-12-24 (sustituido por «Posiciones exactas en toda la cadena»)

**BIM-3 P2 sigue ABIERTA.** Rama `bim/3-p2-wall-kernel`, todo local: sin commits, push ni GitHub Actions. No iniciar BIM-4.

### Decisiones
- Aprobado por el usuario: cálculo único de intersecciones en la fase 2D, sin unificar por proximidad, tolerancias ULP ni redondeo, y sin cambiar el contrato de identidad.
- Un arreglo planar exacto (racionales enteros) por grupo topológico, con todos sus muros, huecos y bandas. Celdas, tapas, interfaces y caras laterales seleccionan sus caras; las aristas heredan la procedencia.
- Testeros divididos en el nodo compartido y jambas definidas sobre las caras del muro, por construcción.
- La normal de medio espesor sale de la dirección entera primitiva del eje: muros exactamente paralelos comparten la misma recta.
- Las features de un vértice deben compartir nodo BIM por parejas (entre los muros que alcanzan esa cota).
- La proyección 2D de la app sigue usando JTS; JTS queda también para conectividad y solapes entre celdas.

### Archivos de esta fase
- Nuevos: `geometry/.../bim/Bim3PlanarArrangement.kt`, `geometry/.../bim/Bim3PlanarGroup.kt`.
- Modificados: `Bim3WallKernel.kt`, `Bim3WallSolidKernel.kt`, `BimPlanarOverlayAdapter.kt`, `Bim3WallSolidKernelTest.kt`, `AGENTS.md`, `docs/PROJECT_STATUS.md`, este documento.
- De la fase anterior, también sin commit: `Bim3Topology.kt`, `Bim3SelfIntersectionValidator.kt`, `gradle.properties`, `BimEditorViewModelTest.kt`, `docs/LOCAL_BUILD_OPTIMIZATION.md`.

### Pruebas locales (no CI oficial)
- `:geometry:test` 630/630 (64 suites; `Bim3WallSolidKernelTest` 34) con el estado final.
- `:app:testDebugUnitTest` 446/446 y `:app:lintDebug` 0 errores, 15 advertencias, con el código de producción final.
- `:app:assembleDebug` no ejecutado; `app/src/main` no usa el kernel.
- Barrido aleatorio temporal (retirado), casos cerrados: triple oblicua 60/60, muro oblicuo con ventana 60/60, habitación girada 40/40, colineal exacta 200/200, triple oblicua con ventanas 37/40, colineal aproximada 5/60.

### Pendientes
1. **Muros casi colineales (decisión del usuario pendiente).** Los tramos con desviaciones ínfimas, habituales con coordenadas `Double`, quedan `INVALID` (antes 51/60 cerraban porque JTS los soldaba por proximidad). También fallan así 3/40 nudos triples con ventanas. El kernel planar tampoco publica celdas para ese grupo (`OVERLAY_PARTITION_FAILED`). Dos causas: puntos distintos que redondean al mismo `Double`, y JTS rechaza como inválido el polígono redondeado de una celda astilla (al calcular `areaMm2`). Lo segundo podría evitarse calculando el área desde el arreglo, pero la conectividad y los solapes siguen necesitando polígonos válidos. No está resuelto cómo representar esos nudos sin tolerancia.
2. Contactos entre cuerpos distintos y agrupación de componentes por contacto geométrico.
3. Validación volumétrica, corpus adversarial (escalas y offsets extremos) y rendimiento: el arreglo compara todos los pares de segmentos y no tiene medición de escala.
4. Sin usos en producción: `nodeRing`, `unionRegions`, `differenceRegions`, `symmetricDifferenceRegions` y la atribución geométrica asociada. Se conservan; retirarlos requiere confirmación.

`isClosedManifold=false` e `isValidForQuantities=false`.

### Para reanudar
Leer este resumen, `git status` y ejecutar `./gradlew :geometry:test :app:testDebugUnitTest :app:lintDebug` solo si hay cambios nuevos. Lo siguiente es decidir el pendiente 1.

## Resumen anterior — Posiciones exactas en toda la cadena (sustituido por «Auditoría de la geometría exacta»)

**BIM-3 P2 sigue ABIERTA.** Todo local: sin commits, push ni GitHub Actions. No iniciar BIM-4.

### Muros casi colineales: causa raíz y clasificación
El arreglo exacto era correcto; sus consumidores lo sustituían por la imagen redondeada a `Double`. De 60 casos colineales aproximados fallaban 55:

- **50** `OVERLAY_PARTITION_FAILED`: JTS rechazaba el polígono redondeado de una celda astilla al calcular su área.
- **5** `SOLID_UNSHARED_COINCIDENT_VERTICES` + `SOLID_SELF_INTERSECTION`: vértices exactos distintos con el mismo `Double`.

El segundo tipo explicaba también los 3/40 nudos triples con ventanas.

### Corrección
La posición de un vértice es su punto racional exacto (`Bim3Point3.exactXY`); `xMm`/`yMm` son solo su proyección publicada. Área, adyacencia, solape entre bandas y grupos, volumen firmado, coincidencia de vértices, triangulación y autointersecciones se calculan en exacto (`Bim3ExactGeometry.kt`). JTS ya no interviene en la derivación de cuerpos; permanece en la comprobación de oclusión de huecos y en la proyección 2D de la app. No se suelda, redondea ni se aplica tolerancia; la identidad por IDs no cambia.

**Cambio de criterio:** dos vértices solo coinciden si sus posiciones exactas coinciden. Cuando únicamente coincide su proyección `Double`, el cuerpo se publica con el diagnóstico `SOLID_DOUBLE_PROJECTION_DEGENERATE` y esa proyección no debe usarse como malla válida. La prueba que esperaba `INVALID` ahora exige cierre con vértices distintos.

### Pruebas locales (no CI oficial)
- `:geometry:test` 634/634; `:app:testDebugUnitTest` 446/446; `:app:lintDebug` 0 errores, 15 advertencias.
- `:app:assembleDebug` no ejecutado; `app/src/main` no usa el kernel.
- Barrido aleatorio temporal (retirado), 490 casos, todos sin `INVALID`: oblicuos, L, triples con y sin ventanas, colineales aproximados, T y cruz casi colineales, huecos con espesores distintos, cadenas de 12 muros y coordenadas junto al límite del dominio.

### Pendientes
1. Consumidores de la B-rep (render, exportación) necesitarán tratar las rendijas y vértices que colapsan en `Double`.
2. Un muro que no está exactamente alineado produce una rendija real de ancho ínfimo en el nudo (consecuencia de los testeros perpendiculares del contrato BIM-0).
3. Contactos entre cuerpos distintos y agrupación de componentes por contacto geométrico.
4. Validación volumétrica y corpus adversarial.
5. Rendimiento sin medir: el arreglo compara todos los pares de segmentos, la triangulación por diagonales es cúbica por cara y la aritmética exacta crece con los vértices.
6. En muros oblicuos, la normal de medio espesor se calcula en `Double` antes de pasar a exacto: la exactitud es respecto a esa huella. No se ha comprobado qué ocurre con solapes entre grupos más estrechos que ese redondeo.
7. La partición exacta no tiene una comprobación independiente de que la unión de celdas conserve la unión de perfiles.
8. Sin usos en producción: `nodeRing`, `unionRegions`, `differenceRegions`, `symmetricDifferenceRegions`. Retirarlos requiere confirmación.

`isClosedManifold=false` e `isValidForQuantities=false`.

## Resumen anterior — Auditoría de la geometría exacta (sustituido por «Política de contactos y publicación»)

**BIM-3 P2 sigue ABIERTA.** Sin commits, push ni GitHub Actions. No iniciar BIM-4.

### Identidad, posición y proyección
- La identidad viene de IDs y procedencia; la geometría, de `exactXY`; `xMm`/`yMm` son publicación.
- `subdivideEdge` seguía decidiendo en `Double`; ahora es exacto. El único uso restante de `Double` en predicados es el filtro de cajas, seguro porque el redondeo es monótono.

### Proyección degradada
- `Bim3WallSolidBody.faces` es interno. La única vía pública es `doubleMesh()`, que devuelve `null` si la proyección no es usable (`isDoubleProjectionUsable`).
- Usable significa que las caras redondeadas superan por sí solas orientación, identidad y autointersección, no solo que no haya vértices coincidentes.
- El cuerpo exacto conserva su calidad y sus IDs; `SOLID_DOUBLE_PROJECTION_DEGENERATE` acompaña la retirada de la malla.
- Las celdas de `Bim3WallKernelResult` siguen publicando anillos `Double` sin esta barrera.

### Cobertura y volumen
- Cada partición exige, por muro y banda, que el área exacta de sus celdas sea la de su huella menos la de sus huecos. Si no, `OVERLAY_PARTITION_FAILED`.
- La igualdad de áreas no distingue dos errores que se compensen dentro del mismo muro.
- El volumen firmado de la B-rep debe ser igual a la suma de área por altura de las bandas (`SOLID_VOLUME_MISMATCH`). Ambos lados salen del mismo arreglo; la prueba con un valor calculado a mano es el oráculo independiente.

### Contactos entre cuerpos
- `SOLID_BODY_FACE_CONTACT` y `SOLID_BODY_EDGE_CONTACT` son informativos: no sueldan ni cambian la calidad. `SOLID_BODY_VOLUME_OVERLAP` invalida ambos.
- **Decisión pendiente:** si un contacto de cara sin topología compartida (muros adosados o apilados) debe degradar o invalidar.

### Normal y jambas
- Normal y jambas usan la dirección primitiva exacta del eje y un único escalar `Double`; los extremos del muro son exactos. La normal es exactamente perpendicular al eje.
- Antes, una jamba a 500 mm en un muro de 6000 mm quedaba en 499,99999999999998.
- La longitud es irracional: espesor y desplazamientos en oblicuos siguen siendo aproximaciones a un ULP del escalar. La oclusión de huecos aún usa una huella `Double` propia.

### Pruebas locales (no CI oficial)
- `:geometry:test` 640/640, con `Bim3ExactInvariantsTest` nuevo. `:app:compileDebugKotlin` correcto; las pruebas y el lint de app no se repitieron (la app no usa estas API).
- Barrido temporal (retirado), 490 casos sin `INVALID`. Malla retenida en 56/60 colineales aproximados, 17/20 cadenas casi colineales y entre 1 y 4 casos en otras familias. El barrido pasó de unos 89 s a 128 s.

### Pendientes
1. Política de contactos de cara entre cuerpos.
2. Corpus adversarial ampliado y validación volumétrica independiente del arreglo (por ejemplo, unión entre muros calculada aparte).
3. Rendimiento sin medir a escala: pares de segmentos, triangulación cúbica, doble validación y contactos por pares.
4. Alternativa para dibujar los cuerpos sin malla `Double` (BIM-4).
5. Sin usos en producción: `nodeRing`, `unionRegions`, `differenceRegions`, `symmetricDifferenceRegions`.

`isClosedManifold=false` e `isValidForQuantities=false`.

## RESUMEN DE CONTINUIDAD — Política de contactos y publicación (2026-12-24; estado vigente)

**BIM-3 P2 sigue ABIERTA.** Se publica en `bim/3-p2-wall-kernel` (PR #9) con `[skip ci]`: **sin CI oficial** para este estado. No se fusiona ni se inicia BIM-4. La descripción técnica de «Auditoría de la geometría exacta» sigue siendo válida; se sustituyen su decisión pendiente, sus cifras y su lista de pendientes.

### Política de contactos entre cuerpos (aprobada por el usuario)
- El contacto por cara o arista está permitido y es informativo (`SOLID_BODY_FACE_CONTACT`, `SOLID_BODY_EDGE_CONTACT`): no une cuerpos, no crea topología y no cambia la calidad.
- Un solape volumétrico positivo (`SOLID_BODY_VOLUME_OVERLAP`) invalida los cuerpos afectados y retira su malla; los demás no cambian.
- **Alcance:** se aplica entre cuerpos distintos. Dentro de un mismo grupo topológico, un contacto entre muros sin nodo compartido sigue rechazando el grupo (`SOLID_CONTACT_WITHOUT_SHARED_IDENTITY` u `OVERLAY_PARTITION_FAILED`), porque el arreglo planar común los uniría.

### Pruebas locales (no CI oficial)
- `:geometry:test` 641/641 (65 suites, 0 fallos, errores u omitidas).
- `:app:testDebugUnitTest` 446/446 y `:app:lintDebug` 0 errores, 15 advertencias: última ejecución anterior a la auditoría; `app/src` no cambió después y `:app:compileDebugKotlin` pasó con ella.
- `:app:assembleDebug` no se ejecutó para este estado.

### Bloqueos pendientes para cerrar P2
1. Contacto sin nodo compartido dentro de un mismo grupo topológico: decidir si debe seguir rechazándose.
2. Corpus adversarial ampliado y validación volumétrica independiente del arreglo planar.
3. Cobertura: la igualdad de áreas por muro no distingue errores que se compensen.
4. Rendimiento sin medir a escala.
5. Las celdas de `Bim3WallKernelResult` publican anillos `Double` sin la barrera de `doubleMesh()`; los cuerpos casi colineales no tienen malla y BIM-4 necesitará otra forma de dibujarlos.
6. Verificación en CI oficial y APK de este estado.
7. Limpieza sin usos en producción (`nodeRing` y operaciones de región), pendiente de confirmación.

`isClosedManifold=false` e `isValidForQuantities=false`: **cantidades deshabilitadas**.

## Estado vigente — 2026-12-25 (sustituye a los resúmenes anteriores)

**Alcance de cierre de PR #9 (decidido por el usuario):** solo el kernel de
muros. Siguen pendientes en BIM-3: espacios, SplitWall/ReverseWall/JoinNodes/
RehostOpening, snap tipado, BVH, picking, snapping 3D y proyecciones.

### Comportamiento
- Cotas Z: redondeo de la suma decimal exacta. Cotas distintas que se confunden
  en `Double` se diagnostican (`Z_BOUNDARY_NOT_REPRESENTABLE`); bandas menores de
  1 mm se conservan (`Z_BAND_BELOW_MIN_FEATURE`).
- Validador del documento (contrato §5): solape de huecos por área positiva en
  offset×alféizar y encaje vertical comparado en decimal. Permite huecos
  apilados que antes se rechazaban.
- Contacto sin nodo compartido dentro de un grupo, también el oculto dentro de
  la unión: `TOPOLOGY_CONTACT_WITHOUT_SHARED_IDENTITY`, INVALID, sin fallback.
  Decisión confirmada: un quiebro más corto que el espesor no produce sólido.
- Otro fallo de unión con perfiles individuales válidos: `diagnosticPrisms`,
  DEGRADED (contrato §6.3).
- Oclusión de huecos exacta, parcial o total.
- Cobertura por muro y área de la unión, y volumen por grupo, contrastados por
  recorte convexo (`Bim3ConvexArea`), independiente del arreglo planar.
- Cuerpo VALID e `isClosedManifold=true` solo con incidencia, enlaces de vértice,
  orientación, ausencia de coincidencias e intersecciones y volumen verificados.
- Calidad del resultado sólido: la peor entre partición y cuerpos.
- `isDoubleProjectionUsable` en celdas y cuerpos.
- Triangulación por puentes y orejas; filtros por cajas sin cambiar predicados.

### Pruebas
- `Bim3AdversarialCorpusTest`: semillas fijas con oráculos independientes
  (compresión de coordenadas 3D en ortogonales, unión JTS con cota relativa 1e-9
  en oblicuos), metamórficas y degeneraciones.
- `Bim3ReferenceCorpusTest`: fixtures v1 aplicables a muros. El cruce de ejes de
  TOPOLOGY-DISCONNECTED-001 y OCCLUSION-001 lo prohíbe el documento BIM; se
  prueba el rechazo y una variante sin cruce. No aplican: fixtures de comandos,
  espacios, D5, caché y guardado.
- `Bim3ScaleTest`: en el equipo local, rejilla de 220 muros 3,3 s y 200 muros
  aislados con 50 ventanas 8,8 s (planar + sólidos). No es medición Android.

### Límites
- `isValidForQuantities=false`: no hay publicación por revisión ni tolerancias
  calibradas, y ningún consumidor usa el kernel.
- En muros oblicuos el medio espesor usa un único escalar `Double`.
- Los cuerpos sin proyección `Double` válida no ofrecen malla.

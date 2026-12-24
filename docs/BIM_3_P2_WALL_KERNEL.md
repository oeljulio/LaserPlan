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

GitHub Actions #291, run `51598495458`, validó exactamente el HEAD `d9ff920f4a42374442864c8bfe7d887060a5712e`:

- 62 suites / 597 pruebas de geometría.
- 0 fallos, 0 errores y 0 omitidas.
- `Bim3WallSolidKernelTest`: 18/18; incluye cruce no adyacente, contacto por vértice/arista, arista compartida coplanar/no coplanar, solape coplanar indebido, solape no coplanar más allá del vértice, triangulación restringida con hueco, cruce casi coplanar sin epsilon, rechazo de cara degenerada y contacto vértice-arista no compartido.
- JDK 17, Android SDK, Gradle, tests, lint, `assembleDebug` y publicación de informes/APK: todos los pasos SUCCESS.
- Artefactos: informes ID `17774315516`; APK ID `17773319875`.

La validación de intersecciones es un primer filtro de aceptación, no una prueba formal de robustez universal. JTS se usa para la triangulación restringida; los predicados coplanares y 3D usan `BigDecimal.valueOf(Double)`, es decir, operaciones exactas sobre la representación decimal canónica de cada `Double` almacenado, no una garantía de precisión real infinita ni de exactitud respecto a datos anteriores al redondeo binario. La triangulación exige que todos los vértices proyecten a vértices ya declarados. La ejecución compara pares de triángulos con filtros AABB y todavía no incorpora índice espacial. Los tests cubren casos concretos, no todas las degeneraciones, escalas ni configuraciones topológicas.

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

1. Ampliar y endurecer la detección de intersecciones 3D con corpus adversarial independiente: coplanaridad, caras degeneradas, solapes parciales, contactos de arista/vértice, grandes offsets y escalas extremas; documentar sus límites demostrados.
2. Añadir aceleración espacial determinista cuando el corpus y perfiles de rendimiento justifiquen un índice, sin cambiar los predicados geométricos.
3. Validar consistencia de orientación por cara y demostrar que la orientación volumétrica sigue siendo fiable en cuerpos sin intersecciones.
4. Resolver conectividad volumétrica y espacios, incluyendo cuerpos que se tocan por cara, arista o punto.
5. Mantener prohibidas cantidades hasta que toda la cadena de validación geométrica y topológica sea demostrable.

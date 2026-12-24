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

La medida `partitionedMeasureMm3` es intermedia y no es un volumen BIM publicable. La presencia de caras y el paso de estas dos comprobaciones topológicas no certifican por sí solos un sólido 3D válido.

## Evidencia verificada

GitHub Actions #284, run `51591999488`, validó exactamente el HEAD `f9f256a9963004450d012bd89f8d572607bb846d`:

- 62 suites / 584 pruebas de geometría.
- 0 fallos, 0 errores y 0 omitidas.
- `Bim3WallSolidKernelTest`: 5/5; incluye rechazo de dos tetraedros pinzados en un vértice, orientación firmada OUTWARD/INWARD/DEGENERATE y los sólidos derivados de muro/ventana.
- JDK 17, configuración Gradle, tests, lint, `assembleDebug` y publicación de informes/APK: todos los pasos correctos.
- Artefactos: informes ID `17771481189`; APK ID `17769919169`.

La orientación OUTWARD solo se considera después de superar las comprobaciones de incidencia de aristas y enlaces de vértices. La prueba sintética de orientación no demuestra por sí sola ausencia de autointersecciones ni validez volumétrica general.

## Límites y prohibiciones vigentes

- `Bim3WallSolidBody.isClosedManifold` permanece siempre `false`; `Bim3WallKernelResult.isValidForQuantities` permanece siempre `false`.
- No se habilitan cantidades, áreas/volúmenes BIM publicables, picking/snapping 3D ni edición geométrica basada en estas derivaciones.
- Pendiente detectar y clasificar autointersecciones 3D entre caras no adyacentes, validando adyacencia por arista/vértice sin ocultar intersecciones no permitidas.
- La orientación volumétrica global se clasifica mediante volumen firmado en los casos derivados y sintéticos probados; sigue pendiente demostrar orientación consistente y validez volumétrica general una vez se detecten autointersecciones.
- Pendiente validar conectividad entre cuerpos/superficies y espacios volumétricos, así como interfaces internas en casos generales.
- Pendiente ampliar corpus y oráculos independientes para encuentros, huecos, bandas, degeneraciones y fallos; calibrar tolerancias con evidencia y no con epsilons universales.
- No incluye losas, pilares, cubiertas, escaleras, renderer Filament, UI 3D, D7, BLE ni BIM-5.
- Cualquier overlay fallido, atribución incierta o topología inválida debe permanecer diagnosticado y no consumible; no se permite fallback aproximado para mediciones o edición.

## Siguiente trabajo

1. Diseñar e implementar detección robusta de autointersecciones 3D, distinguiendo caras adyacentes que comparten arista/vértice de intersecciones no permitidas.
2. Validar consistencia de orientación por cara y demostrar que la orientación volumétrica sigue siendo fiable en cuerpos no autointersecantes.
3. Resolver conectividad volumétrica y espacios, incluyendo cuerpos que se tocan por cara, arista o punto.
4. Ampliar corpus/oráculos independientes y calibrar tolerancias con casos de escala, oblicuidad y degeneración.
5. Mantener prohibidas cantidades hasta que toda la cadena de validación geométrica y topológica sea demostrable.

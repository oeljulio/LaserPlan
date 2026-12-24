# BIM-3 P2 — kernel constructivo de muros

**Estado: EN DESARROLLO.** Este documento registra el primer incremento productivo y su evidencia. No cierra BIM-3 P2 ni amplía los contratos aprobados en `BIM_3_CONTRACTS_RESOLVED.md`.

## Alcance implementado

El kernel JVM `Bim3WallKernel` deriva, sin mutar ni persistir el documento:

- Perfiles de muros a partir de `BimDocument`, con bandas Z semiabiertas formadas por cotas críticas de bases, coronaciones y huecos definidos.
- Recortes de huecos exclusivamente sobre su muro anfitrión y en bandas completamente contenidas en el intervalo vertical del hueco.
- Conservación de huecos heredados con alféizar `UNSET`, sin inventar cota; se emite `OPENING_SILL_UNSET` y no se autoriza cantidad.
- Partición planar mediante el adaptador JTS encapsulado, con atribución por `BimWallId`.
- Agrupación topológica solo por referencias explícitas al mismo `BimNodeId`; coincidencia geométrica entre grupos independientes no crea unión.
- Diagnósticos `OPENING_OCCLUDED` y `DISCONNECTED_GROUP_OVERLAP`.
- Componentes prismáticos provisionales: conectividad dentro de una banda por frontera compartida de longitud positiva y entre bandas Z contiguas por intersección XY de área positiva. El contacto puntual no conecta.

La medida `partitionedMeasureMm3` es exclusivamente una medida intermedia de partición, no un volumen BIM publicable.

## Evidencia verificada

CI GitHub Actions #265, run `51567168833`, validó exactamente el commit `2505e12993358d5c49f8c3898f9e9aa6c8c9d257`:

- 61 suites / 571 pruebas de geometría.
- 0 fallos, 0 errores y 0 omitidas.
- Tests de aplicación, lint y `assembleDebug` completados.
- Artefactos publicados: informes ID `17760811260` y APK ID `17759943535`.

Incluye casos de muro aislado, puerta, hueco de altura completa, contacto puntual/lineal, solape entre grupos desconectados, oclusión, hueco heredado `UNSET`, encuentros L/T/cruz/oblicuos y no mutación del documento.

**Trabajo posterior a #265 pendiente de CI:** se añadieron dos pruebas de interfaz entre bandas Z apiladas: contacto XY de área positiva debe conectar; contacto solo lineal debe mantener componentes separados. No se consideran verificadas hasta que Actions valide el HEAD actualizado de esta rama.

## Límites y prohibiciones vigentes

- `isValidForQuantities` permanece siempre `false`.
- La conectividad calculada entre celdas no demuestra por sí sola superficies cerradas, manifold ni una B-rep válida.
- No hay todavía sólido 3D productivo, caras/superficies explícitas, cierre de fronteras, tratamiento completo de interfaces horizontales ni oráculos completos del corpus.
- No se habilitan cantidades, volúmenes BIM, picking/snapping 3D ni edición geométrica basada en esta derivación.
- No incluye espacios volumétricos, losas, pilares, cubiertas, escaleras, renderer Filament, UI 3D, D7, BLE ni BIM-5.
- Un fallo de overlay/atribución todavía requiere completar la política de estados INVALID/DEGRADED y publicación segura conforme al contrato; no debe ocultarse con fallback aproximado.

## Siguiente trabajo

1. Validar por Actions las dos pruebas nuevas de interfaces Z.
2. Ampliar corpus y oráculos para partición/atribución e interfaces en encuentros y bandas.
3. Auditar errores de overlay, invalidez y degradación para que ningún resultado parcial se publique como válido.
4. Diseñar y verificar caras, interfaces y cierre de superficies antes de plantear cantidades BIM.
5. Mantener el estado no apto para cantidades hasta demostrar sólidos cerrados y manifold mediante pruebas independientes.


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

CI GitHub Actions #273, run `51572354675`, validó exactamente el HEAD `8d8bd20cf6305ace7c8a6814627324fad6b0c405`:

- 61 suites / 575 pruebas de geometría.
- 0 fallos, 0 errores y 0 omitidas.
- `Bim3WallKernelTest`: 17/17 pruebas correctas.
- Tests de aplicación, lint, `assembleDebug` y publicación de artefactos completados.
- Artefactos publicados: informes ID `17763206657` y APK ID `17763625501`.

Incluye casos de muro aislado, puerta, hueco de altura completa, contacto puntual/lineal, solape entre grupos desconectados, oclusión, hueco heredado `UNSET`, encuentros L/T/cruz/oblicuos, no mutación del documento, conectividad entre bandas apiladas, contacto lineal no conectivo, diferencia simétrica en interfaces de ventanas y conservación de fronteras Z próximas pero distintas.

La verificación #273 cubre el HEAD actual de la PR. Los fallos de aserción detectados en #271 se corrigieron en los commits `b8ba964` y `8d8bd20`; las comparaciones de fronteras Z originales siguen siendo exactas y la tolerancia se limita a la anchura derivada por representación IEEE-754.

## Límites y prohibiciones vigentes

- `isValidForQuantities` permanece siempre `false`.
- La conectividad calculada entre celdas no demuestra por sí sola superficies cerradas, manifold ni una B-rep válida.
- No hay todavía sólido 3D productivo, caras/superficies explícitas, cierre de fronteras, tratamiento completo de interfaces horizontales ni oráculos completos del corpus.
- No se habilitan cantidades, volúmenes BIM, picking/snapping 3D ni edición geométrica basada en esta derivación.
- No incluye espacios volumétricos, losas, pilares, cubiertas, escaleras, renderer Filament, UI 3D, D7, BLE ni BIM-5.
- Un fallo de overlay/atribución todavía requiere completar la política de estados INVALID/DEGRADED y publicación segura conforme al contrato; no debe ocultarse con fallback aproximado.

## Siguiente trabajo

1. Ampliar corpus y oráculos independientes para partición/atribución en encuentros y bandas Z.
2. Auditar errores de overlay, invalidez y degradación para que ningún resultado parcial se publique como válido.
3. Completar la semántica de interfaces y fronteras entre bandas, incluidos escalones expuestos y caras internas.
4. Diseñar y verificar caras, cierre de superficies y manifold antes de plantear cantidades BIM.
5. Mantener el estado no apto para cantidades hasta demostrar sólidos cerrados y manifold mediante pruebas independientes.


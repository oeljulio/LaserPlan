# Corpus de referencia BIM-3 — v1

**Estado:** fixtures MATERIALIZADOS; resultados independientes ORACLE_VERIFIED o CONTRACT_VERIFIED según el manifiesto. No se ha ejecutado JTS ni código de producción LaserPlan.

## Archivos

- `fixtures.json`: 20 fixtures concretos, codificados en milímetros mediante cadenas decimales para evitar que el propio archivo redondee sus entradas.
- `oracle-results.json`: resultados esperados y método de comprobación independiente.

## Cobertura materializada

| Familia | Fixtures |
|---|---|
| Topología y anfitriones | TOP-SPLIT-001, TOP-REVERSE-001, TOP-JOIN-001, TOPOLOGY-DISCONNECTED-001 |
| Bandas Z y cuerpos | Z-BANDS-001, Z-NARROW-001, BODY-INTERFACE-001, BODY-EDGE-001 |
| Huecos y oclusión | OPEN-OVERLAP-001, OPEN-UNSET-001, OCCLUSION-001 |
| Perfiles/procedencia | PROFILE-UNION-001, NUM-OBLIQUE-001 |
| Precisión y rasgos | NUM-PRECISION-001 |
| Espacios | SPACE-AREA-VOLUME-001, SPACE-SELF-INTERSECT-001, D5-VERTICAL-001 |
| Transacciones/persistencia | CACHE-STALE-001, SAVE-MONOTONIC-001 |
| Fallback | FALLBACK-001 |

## Validación independiente realizada

- **20 fixtures materializados.**
- **14 resultados ORACLE_VERIFIED:** aritmética racional exacta con `fractions.Fraction`, álgebra de intervalos, compresión de coordenadas para unión de rectángulos y cálculo analítico de áreas/volúmenes/intersecciones.
- **6 resultados CONTRACT_VERIFIED:** invariantes de identidad, estados, obsolescencia y persistencia comprobados contra el contrato definido; no son pruebas numéricas de JTS.
- Las áreas L/T/cruz se verificaron como 697.500, 695.000 y 690.000 mm².
- La partición de procedencia del encuentro L suma exactamente 697.500 mm² y conserva conjuntos de contribuyentes por región.
- La banda de 0,1 mm permanece diferenciada; no se fusiona por epsilon.
- El cruce oblicuo de referencia tiene intersección exacta (2, 2/3).
- La oclusión conserva la contribución no anfitriona: área física resultante 130.000 mm².
- El volumen analítico de espacio de referencia es 36.000.000.000 mm³.
- D5 comprueba el umbral diagnóstico de 0,0001 mm y el caso justo por encima.

## Límites de evidencia

1. `ORACLE_VERIFIED` significa que el resultado esperado del fixture fue comprobado independientemente; no significa que JTS o LaserPlan lo hayan ejecutado.
2. El corpus aún no cubre todo el sobre aprobado de 2 km, todos los extremos XYZ, todas las permutaciones de encuentros oblicuos ni cada fila de la matriz de aceptación.
3. No se ha calibrado con este corpus una tolerancia de overlay, área residual, volumen residual o Hausdorff. No se inventan umbrales.
4. La garantía de rasgo de 1 mm solo podrá declararse para cada operación/categoría tras ejecutar el kernel productivo sobre el sobre completo.
5. La ejecución contra JTS 1.20.0 y el futuro kernel será una puerta de aceptación posterior; no se etiqueta como ejecutada en esta revisión.


# BIM-0 — Cierre técnico y evidencia

**Fecha:** 2026-12-23  
**Estado:** CERRADA como fase de contratos, diseño técnico y evidencia experimental.  
**Base documental:** `main` en `e8c86e2f0a7893ea6cc77ac489781dad8acbdba9`.  
**Implementación productiva del kernel BIM:** NO iniciada por BIM-0; corresponde a BIM-1/BIM-3.  
**Rama de integración de evidencia:** `bim-0/closure`, PR #3.

## 1. Alcance real del cierre

BIM-0 fija los contratos técnicos mínimos para comenzar el núcleo BIM sin decisiones geométricas implícitas y entrega un harness JVM reproducible. Cierra G0.1–G0.6 en el nivel de especificación y evidencia experimental.

No afirma que el motor geométrico BIM productivo esté implementado ni que sus resultados cumplan ya estos contratos. Los ensayos de BIM-0 son test-only y usan JTS directamente como tecnología evaluada; las referencias analíticas y metamórficas son independientes en los casos donde se declara. La conformidad del kernel real se verificará en BIM-1/BIM-3 mediante los mismos contratos y corpus.

## 2. G0.1 — Contrato numérico ratificado

### 2.1 Decisión de precisión

1. Coordenadas de cálculo en milímetros y `Double`, conforme a D11.
2. **No se adopta una rejilla fija global ni una reducción de precisión automática.**
3. El adaptador 2D usará `OverlayNGRobust` de JTS 1.20.0 para operaciones de overlay que necesiten robustez. El modo flotante se intenta primero; JTS aplica estrategias de noding progresivamente más robustas si son necesarias. El resultado se valida antes de publicarse.
4. Si el overlay falla, produce geometría inválida o no conserva los invariantes/rasgos que el contrato de la operación declara soportar, la operación devuelve diagnóstico y no publica geometría como válida. No se corrigen ni desplazan datos BIM.
5. No se usa un marco local temporal por defecto. Se permite como optimización interna reversible solo si una campaña del kernel demuestra una mejora reproducible, conserva la transformación exacta y supera el mismo corpus de invariantes.
6. No se redondean coordenadas durante la edición o cálculo. El redondeo pertenece exclusivamente a presentación/exportación con reglas explícitas.

Esta decisión evita convertir una rejilla numérica en una regla semántica. JTS documenta que una precisión fija usa snap-rounding robusto pero redondea resultados al grid; la reducción topológicamente válida puede fusionar componentes cercanos o eliminar componentes colapsados. `OverlayNGRobust` intenta primero precisión flotante y recurre a estrategias de snapping crecientes, terminando en snap-rounding si es necesario. Ninguna estrategia garantiza conservar cualquier detalle: el núcleo debe validar el resultado frente al contrato del elemento/operación.

### 2.2 Evidencia experimental existente

CI #112, run `51165476289`, ejecutada sobre el harness original, produjo el artefacto `G0.1-geometry-test-reports` ID `17593481174`. El ZIP contiene 116 archivos de informe y registra **489 tests totales, 0 fallos, 0 errores y 0 omitidos**, incluidos **42 tests BIM-0**.

Resultados medidos en los fixtures versionados de esa ejecución:

- `OverlayNGRobust`: las campañas de coordenadas locales/documentales y permutaciones conservaron validez, componentes y agujeros; el peor error de área registrado por el experimento de construcción fue aproximadamente `4.03e-10 mm²`, la diferencia simétrica máxima aproximadamente `2.05e-9 mm²` y la distancia Hausdorff máxima aproximadamente `2.61e-10 mm`.
- Rejilla de 1 mm: en el fixture con rasgo de 1 mm y separación estrecha, fusionó componentes y produjo error de área de aproximadamente `0.2 mm²` y Hausdorff superior a `2.3 mm`.
- Rejilla de 0.1 mm: redujo el error, pero produjo alteraciones medibles en algunos solapes estrechos; la campaña de fase/marco observó diferencias simétricas entre marcos de hasta aproximadamente `0.2166 mm²` y Hausdorff alrededor de `0.07 mm`.
- Rejillas de 0.01/0.001 mm: mejoraron los casos ensayados, pero siguieron produciendo error y dependencia de fase; no existe evidencia suficiente para elevar ninguna a regla global.
- Las transformaciones temporales a marco local no mejoraron de forma consistente los casos de esta campaña y añaden una transformación que debe verificarse.

Estos números son observaciones de los fixtures y del entorno de CI, no tolerancias universales, no una garantía de precisión del producto y no una prueba del futuro kernel BIM. Los tiempos de una ejecución CI no se usan como presupuesto de rendimiento.

### 2.3 Tolerancias y datos de origen

- No existe epsilon geométrico universal.
- Las tolerancias se centralizan en la configuración geométrica BIM y se tipan por finalidad/unidad: identidad/relación, ángulo, coplanaridad/banda Z, residuos de longitud/área/volumen y comparación de derivaciones.
- La conectividad procede exclusivamente de IDs y relaciones explícitas. Proximidad geométrica nunca crea topología.
- La selección/hit-test de UI usa tolerancias de pantalla y no contamina tolerancias geométricas.
- Los valores de entrada conservan su valor decimal original, resolución declarada y procedencia como metadatos. La conversión a `Double` ocurre en el límite del cálculo geométrico. No se infiere exactitud instrumental a partir de resolución.
- El dominio aprobado de producto permanece exactamente como §2.6 de `BIM_0_GEOMETRY_CONTRACTS.md`; el rasgo objetivo de 1 mm solo se garantiza por categorías/operaciones que lo declaren y superen sus pruebas.

## 3. G0.2 — Contrato de bandas Z, perfiles y huecos

### 3.1 Topología y perfil

- Solo participan en un encuentro los muros relacionados por conectividad explícita del documento BIM. Un punto cercano, una intersección geométrica accidental o un extremo coincidente sin relación no crea un encuentro.
- El perfil de planta de un muro recto es su banda rectangular de espesor, centrada en su eje y con extremos perpendiculares al eje. El tratamiento de uniones no crea biseles ni modifica el eje/espesor fuente.
- Los encuentros se resuelven como unión física de los perfiles activos, no como suma de sólidos superpuestos ni como propiedad exclusiva de un muro. La operación no muta los muros fuente.
- Se admiten L/T/cruz/oblicuos como topologías de entrada del primer ámbito. Los perfiles/zonas resultantes deben ser válidos y la unión física se contabiliza una sola vez.

### 3.2 Partición vertical

- Para la derivación solicitada se reúnen las cotas críticas de bases y coronaciones reales de muros, más alféizares y coronaciones de huecos definidos.
- `zBase = level.elevationMm + wall.baseOffsetMm`; `zTop = zBase + wall.heightMm`.
- Las cotas críticas distintas se ordenan y forman bandas consecutivas no nulas `[zᵢ, zᵢ₊₁)`. La cota superior final se trata como tapa exterior del conjunto; no se crea volumen por una superficie de espesor cero.
- Un muro está activo en una banda solo si cubre el intervalo completo: `zBase <= zᵢ && zTop >= zᵢ₊₁`.
- Las bandas adyacentes comparten una única interfaz. Las caras internas coincidentes se eliminan al consolidar el cuerpo derivado; no se duplican superficies ni volúmenes.
- Bases/coronaciones coincidentes, bandas estrechas y bandas vacías se resuelven determinísticamente. Una banda de altura no positiva nunca genera sólido.

### 3.3 Huecos

- Un hueco se valida respecto a su muro anfitrión y conserva su posición declarada. Nunca se desplaza, recorta o ajusta silenciosamente para hacer válida una unión.
- Cada hueco recorta **solo la contribución geométrica de su muro anfitrión** antes de unir los perfiles de todos los muros activos. No resta material de otros muros. Si otro muro ocupa físicamente parte del hueco, esa contribución ajena permanece; el hueco no crea una sustracción global.
- Un hueco fuera de los límites válidos de su anfitrión se rechaza o diagnostica conforme al tipo de modificación; no se clampa.
- Huecos que alcanzan un límite de banda se dividen por la misma cota crítica, sin duplicar el corte ni generar una tapa interior.
- Puertas/pasos usan `Defined(0)`; ventanas nuevas exigen alféizar definido. Una ventana heredada `UNSET` no recibe una cota inventada y no genera corte/volumen 3D hasta resolverse; permanece como diagnóstico.
- Un hueco que se solapa con una contribución de otro muro no elimina esa contribución. La validez y advertencia de oclusión se resuelven en el contrato de derivación correspondiente.

### 3.4 Evidencia test-only incorporada en PR #3

`Bim0BandJoinExperimentTest` comprueba con JTS y expectativas analíticas:
- áreas físicas L/T/cruz: 190.000, 140.000 y 190.000 mm²;
- unión oblicua válida y estable ante permutación (equivalencia geométrica);
- bandas 0–1000, 1000–2500 y 2500–3000 mm, con volúmenes de banda 100.000.000, 285.000.000 y 50.000.000 mm³;
- hueco que recorta solo el muro anfitrión, dejando intacta la contribución de un muro que cruza;
- hueco en zona exclusiva del anfitrión que produce un vacío real sin desplazarlo;
- separación geométrica de 0,1 mm que no se convierte en conectividad BIM.

Estas pruebas validan el contrato de referencia y la viabilidad de operaciones 2D/bandas para los casos declarados. No prueban el algoritmo de producción, identidad de regiones general ni todos los conflictos de huecos.

## 4. G0.3 — Regiones y procedencia

Cada región física derivada lleva:
- conjunto exacto, ordenado y sin duplicados de `wallId` que contribuyen a su interior;
- banda Z y revisión BIM de origen;
- referencia a versión del algoritmo/configuración;
- relaciones de delimitación y fronteras compartidas separadas del conjunto contribuyente.

La partición física se almacena/consume una sola vez: múltiples contribuyentes nunca duplican área, volumen o sólido. Un muro que delimita una región pero no contribuye a su interior no se agrega como contribuyente. Una frontera compartida se representa como relación entre regiones y no asigna un propietario artificial.

La identidad de región es derivada y acotada a una revisión/derivación; no es un ID BIM persistente. Se obtiene mediante geometría canónica (anillos normalizados, orientación y orden deterministas), banda y conjunto ordenado de contribuyentes. Si cambia la revisión o la partición, el ID derivado puede cambiar. Nunca se usa un índice de malla como identidad. Si no puede determinarse la procedencia exacta, el resultado se degrada/declara inválido con diagnóstico; no se inventa propietario.

El oráculo de procedencia existente verifica contribuciones en particiones rectangulares axis-aligned mediante compresión de coordenadas independiente de JTS. Su ámbito es explícitamente limitado; la procedencia general y fronteras complejas se vuelven a probar contra el kernel en BIM-3.

## 5. G0.4 — Validez, diagnósticos y transacciones

### 5.1 Estado de derivación

La validez pertenece a una derivación concreta, revisión, versión de reglas y finalidad:

- `VALID`: satisface todos los invariantes exigidos por el consumidor.
- `DEGRADED`: existe una representación diagnóstica incompleta; solo puede mostrarse claramente marcada y nunca alimentar mediciones, cantidades, edición dependiente ni cálculos que exijan validez.
- `INVALID`: no existe representación fiable para la finalidad solicitada.

`NOT_REQUESTED`, `STALE` y `FAILED` son estados de ciclo de vida/ejecución, no grados de validez geométrica. Un diagnóstico tipado incluye código estable, severidad, IDs afectados, revisión/derivación y contexto reproducible. El catálogo puede crecer por fase sin cambiar estos invariantes.

### 5.2 Validación por finalidad

- Estructural: IDs/referencias, valores finitos, dimensiones y parámetros.
- Topológica: relaciones declaradas y conectividad compartida.
- Geométrica: validez de perfiles, degeneraciones y autointersecciones no admitidas.
- Espacial: bandas, cierre/interfaz, volumen finito y positivo cuando corresponda.
- Semántica: anfitrión, huecos, procedencia y correspondencia con elementos BIM.

Un comando declara las derivaciones obligatorias que consume. Fallar una derivación obligatoria aborta ese comando; una derivación no consumida puede quedar pendiente/degradada sin bloquear una edición semántica independiente.

### 5.3 Dependencias mínimas de derivación

| Cambio confirmado | Derivaciones a invalidar/recalcular |
|---|---|
| Geometría/eje/espesor/altura/baseOffset de muro | perfil de muro, bandas afectadas, regiones/procedencia y sólidos derivados dependientes |
| Relación topológica de muro/vértice | grupos de encuentro, perfiles, regiones, fronteras y sólidos afectados |
| Hueco/posición/altura/alféizar | perfil recortado del anfitrión, regiones/procedencia y sólidos afectados |
| Parámetro no geométrico no consumido por derivación | ninguna derivación geométrica |
| Parámetro de espacio que afecta su volumen | contorno/volumen derivado del espacio |
| Cámara/selección/estilo de vista | ninguna derivación del modelo |

No se recalcula toda la escena por cada comando. El grafo de dependencias se amplía cuando aparezcan nuevos consumidores BIM, manteniendo invalidación explícita y revisión de origen.

### 5.4 Publicación transaccional

1. Capturar snapshot inmutable de revisión R.
2. Validar precondiciones semánticas y topológicas del comando.
3. Preparar candidato y ChangeSet sin mutar R.
4. Calcular únicamente derivaciones obligatorias para ese comando.
5. Validar geometría/diagnósticos y comprobar que la revisión vigente sigue siendo R.
6. Publicar atómicamente el nuevo documento R+1 y ChangeSet, o no publicar nada.
7. Si la revisión cambió, descartar/recalcular el candidato. Resultados de derivación asociados a una revisión antigua se marcan `STALE` y nunca se presentan como actuales.

Undo/Redo son comandos compensatorios sobre revisiones nuevas; no reescriben el pasado ni restauran cachés derivadas obsoletas.

## 6. G0.5 — Corpus y niveles de evidencia

El corpus distingue estrictamente:
- `DECLARED`: escenario inventariado;
- `MATERIALIZED`: fixture versionado y ejecutable;
- `EXECUTED`: prueba ejecutada sobre versiones/configuración identificadas;
- `ORACLE_VERIFIED`: contraste independiente analítico, metamórfico o semántico;
- `APPROVED`: satisface criterio cuantitativo/semántico del caso;
- `FAILED`/`BLOCKED`: incumplimiento o ausencia de contrato/evidencia.

El harness experimental de PR #1 (portado a PR #3 sobre la base de main) materializa fixtures NUM/DOM y oráculos independientes, experimentos de precisión, marcos/fase de rejilla y procedencia. El inventario JOIN/OPN/VAL/META que no tiene entrada/oráculo geométrico completo continúa DECLARED/BLOCKED, no aprobado. La nueva prueba de bandas añade casos ejecutables de referencia para una parte de JOIN/OPN.

Como antecedente, la CI #112 sobre el harness anterior acreditó 489 tests totales y 42 BIM-0 sin fallos. La evidencia final integrada es CI #139 (PR #3, HEAD final del PR): SUCCESS en tests, lint y assembleDebug. Sus informes XML/HTML de CI #138 se conservaron como artefacto verificable (495 tests totales, 48 BIM-0). Ninguna CI de test-only certifica conformidad del kernel productivo.

Criterios para marcar APROBADO en fases de implementación:
- fixture versionado, entrada y transformación reproducibles;
- oráculo independiente cuando sea posible;
- resultado semántico/topológico y métricas cuantitativas;
- configuración/versiones/semilla y salida conservadas;
- prueba en extremos y permutaciones relevantes;
- regresión conservada al cambiar algoritmo o tolerancias.

No se declara un presupuesto de rendimiento con microbenchmarks unitarios de CI.

## 7. G0.6 — Fronteras arquitectónicas y viabilidad

Se ratifica la separación:
- modelo BIM: IDs, entidades, parámetros, relaciones y revisiones;
- geometría constructiva Kotlin/JVM: perfiles, bandas, regiones, sólidos y validadores;
- adaptador JTS: operaciones 2D encapsuladas, sin exponer tipos JTS al modelo/UI;
- persistencia: documento BIM nativo, integridad, guardado/recuperación offline;
- aplicación/sesión: comandos, ChangeSet, Undo/Redo y coordinación de vistas;
- representación/render: escenas/mallas derivadas, Filament detrás de `SpatialRenderer`.

La geometría debe compilarse y probarse en JVM sin Android/Compose. El documento se abre/guarda sin renderer; cachés/escenas son reconstruibles y nunca fuente de verdad. No se añade Filament ni módulos/dependencias en BIM-0. Su versión, licencia/avisos, empaquetado, R8, 16 KB, tamaño, memoria y rendimiento quedan como puerta de BIM-4 antes de integración.

La persistencia schema 1 de PR #2 es prototipo incremental, no formato definitivo aprobado por BIM-0. BIM-1 cerrará esquema nativo, migraciones y recuperación conforme a D3.

## 8. Resultado de cada grupo

| Grupo | Resultado del cierre BIM-0 | Límite que pasa a BIM-1/BIM-3 |
|---|---|---|
| G0.1 | Decisión de precisión y representación de entrada ratificada por experimentos | Revalidar en kernel y ampliar escalas/operaciones |
| G0.2 | Reglas de bandas, actividad, perfil y semántica de huecos definidas; referencia test-only | Implementación geométrica productiva, extremos, encuentros complejos y sólidos |
| G0.3 | Contrato de contribución, región y frontera compartida definido | Implementar identidad/procedencia general y oráculos más amplios |
| G0.4 | Estados, validación por finalidad, dependencias e atomicidad definidos | Implementar validador/diagnósticos/ChangeSet y pruebas de concurrencia |
| G0.5 | Corpus reproducible, informes CI y niveles de evidencia | Completar fixtures geométricos faltantes y aprobar conformidad del kernel |
| G0.6 | Fronteras verificables ratificadas; sin acoplar renderer | Implementar modelo/persistencia/sesión; Filament en BIM-4 |

## 9. Bloqueos y riesgos residuales

No bloquean el cierre de contratos BIM-0, pero sí la aceptación de las fases que los implementen:
- no existe todavía kernel geométrico BIM productivo;
- el corpus no materializa todos los casos JOIN/OPN/VAL/META;
- no se ha verificado todavía la matriz completa de dominio contra cada operación del kernel;
- identidad/procedencia general de polígonos con solapes complejos necesita implementación y oráculos adicionales;
- el manejo de errores reales, concurrencia, publicación obsoleta y recuperación requiere pruebas del núcleo/sesión;
- el rendimiento no tiene presupuesto ni benchmark representativo;
- Filament no está integrado ni verificado en Android;
- PR #2 es un editor inicial de muros, no la aplicación BIM completa; no hay espacios/huecos, 3D, componentes paramétricos ni edición multi-vista completa.

No se debe trasladar al nuevo núcleo tolerancias/topología del editor heredado. Tampoco se debe presentar la unión test-only de JTS como implementación de LaserPlan.

## 10. Siguiente secuencia aprobada por arquitectura

1. **BIM-1:** núcleo del documento BIM, identidad, niveles, vértices/muros/huecos/espacios según entregables, formato nativo, validadores semánticos, comandos, ChangeSet, transacciones, Undo/Redo y persistencia offline.
2. **BIM-2:** sesión única y editor 2D que edita directamente el mismo documento BIM mediante comandos; endurecer selección, recuperación y estados de solo lectura.
3. **BIM-3:** implementar este contrato de perfiles/bandas/huecos/procedencia como geometría productiva Kotlin/JVM y exigir conformidad del corpus antes de aceptar mediciones/cantidades.
4. **BIM-4:** vista 3D editable derivada del modelo, Filament detrás de SpatialRenderer tras sus gates de compatibilidad/licencia/rendimiento.
5. Continuar BIM-5 a BIM-8 conforme al roadmap y dependencias ya aprobadas.

**Conclusión:** BIM-0 queda cerrada como fase de contratos, diseño y evidencia experimental. No significa que la aplicación BIM completa esté entregada ni que el kernel productivo esté conforme. La siguiente entrega funcional es BIM-1/BIM-2; la conformidad geométrica real se demuestra en BIM-3.


## 11. Verificación oficial final de la integración (2026-12-23)

**CI GitHub Actions #138 — SUCCESS**, run ID `51206038360`, ejecutada sobre
el HEAD `1efc2e6a572bea0e723657019d36b0167eb0a653` de
`bim-0/closure`. La CI #139 / run `51207462272` también terminó SUCCESS sobre
el HEAD final del PR (`696f83aa28337d1227fe0881829a2f7af1fd2cca`), incluyendo
los cambios documentales finales. El PR #3 se integró en `main` mediante squash
commit `9a75f35ee7cd75bc1ee12dc165e82ef4c9e59a82`. Pasaron `:geometry:test`, `:app:testDebugUnitTest`,
`:app:lintDebug` y `:app:assembleDebug`; también terminaron correctamente
las subidas de ambos artefactos.

- Informes `G0.1-geometry-test-reports`: artefacto ID `17610537311`,
  196.355 bytes, SHA-256
  `c29d738a62d72a0d242911a40d704a3b380b2724f13bc6569d9e3545604731fc`.
  El ZIP contiene 118 archivos; los XML suman **495 tests, 0 fallos,
  0 errores y 0 omitidos**, de los cuales **48 son tests BIM-0**.
- APK `LaserPlan-debug`: artefacto ZIP ID `17610557160`, 14.250.281 bytes,
  SHA-256 del ZIP
  `a88a6b2bf5d565c0aa852785194fb04213ee09ca482ded500c8f78e89a35e555`.
  Contiene `app-debug.apk` de 15.001.605 bytes, SHA-256
  `64500ea634c28d447a43fbb01278b4bea4a89dcb1c3fd2cf981f8198fde04994`.
- Artefactos disponibles hasta el 2027-01-06. La compilación no equivale a
  instalación/aceptación física; esta APK no se declara probada en dispositivo.
- La CI #138 valida el código de pruebas y la configuración en ese HEAD. Los
  CI #139 verificó el HEAD final del PR antes de integrarlo. La CI de push #140
  (`51208734388`) se ejecuta sobre el commit de integración y su resultado se
  registra en el estado del proyecto.

### Referencias técnicas externas (JTS 1.20.0)

- [OverlayNGRobust — Javadoc oficial](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/operation/overlayng/OverlayNGRobust.html):
  secuencia de noding desde precisión flotante, snapping con tolerancia
  creciente y snap-rounding final; si no logra overlay válido, propaga
  `TopologyException`.
- [OverlayNG — Javadoc oficial](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/operation/overlayng/OverlayNG.html):
  distingue el overlay flotante (no plenamente robusto) del fixed precision
  con snap-rounding.
- [GeometryPrecisionReducer — Javadoc oficial](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/precision/GeometryPrecisionReducer.html):
  documenta que la reducción topológicamente válida puede fusionar polígonos
  separados por una distancia inferior al grid.
- [PrecisionModel — Javadoc oficial](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/geom/PrecisionModel.html):
  define el grid de coordenadas permitidas para modelos fixed y el
  comportamiento de precisión flotante.

Estas referencias fundamentan la elección del modo robusto sin rejilla
semántica global; no sustituyen los experimentos LaserPlan ni convierten la
precisión en una garantía universal.

## Addendum posterior al cierre — procedencia numérica G0.1 (2026-12-23)

Una auditoría posterior del modelo/codec encontró que los parámetros se persisten como `Double`, sin representación decimal original, resolución ni procedencia. G0.1 distingue esos conceptos y la forma de conservar el dato de origen quedó pendiente en `BIM_0_GEOMETRY_CONTRACTS.md` §2.5.1. El hallazgo se registra en `history/BIM_NUMERIC_PROVENANCE_AUDIT.md`; no reabre el alcance cerrado de BIM-0 ni invalida sus pruebas experimentales, pero mantiene pendiente la decisión técnica de captura/persistencia antes de declarar P0 completo o implementar un flujo que deba preservar esos metadatos. No se modificó código ni formato.

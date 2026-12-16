# LaserPlan — Diagnóstico y plan de evolución del editor 2D

> **ESTADO: PLAN APROBADO (2026-12-14). SOLO F0 AUTORIZADA.**
> Documento de auditoría y planificación. No autoriza por sí mismo cambios de
> código, dependencias, commits, push, tags ni releases. Fecha: 2026-12-14.
>
> **Aprobación (2026-12-14):** plan aprobado con estos ajustes: usar
> `lifecycle-viewmodel-compose` solo si no hay alternativa compatible ya
> disponible (F0 usa `ViewModelProvider` + `collectAsState`, sin dependencia
> nueva); reservar `kotlinx.serialization` para persistencia futura sin
> incorporarla; círculos como geometría no topológica; cotas siempre derivadas
> con colocación y presentación manuales; selección múltiple aplazada;
> tolerancias geométricas y de interacción resueltas explícitamente. Solo se
> autoriza implementar F0.
> **Estado F0:** implementado, publicado en `main` (commit `5bc6721`) y
> verificado en CI 49299871956. Ver `docs/PROJECT_STATUS.md`.
> **Estado F1/F2 verificado:** F1 en CI 49372566366 (commit `46d06ed`) y
> candidato F1/F2 en rama `f1-f2-candidate` (código `1b66715`, documentación
> `571b299`) verificado en CI 49507709796 (`success`).
> **RAW_UNION candidato (2026-12-15, rama `raw-union-candidate`):** integrado
> sobre F1/F2 con JTS 1.20.0 encapsulado en `:geometry`, propietarios únicos,
> `BoundaryLoop.wallIds`, relación de habitaciones, diagnóstico/política de
> huecos, fallback determinista, caché coherente por revisión y captura
> atómica snapshot/revisión/resultado. Código `a89084c`; CI `49541895703`
> `success`; fase R8/release `74d1a01` verificada en CI `49548216101`
> `success` (`lintRelease`, `assembleRelease` con R8/shrink, APK debug y
> release unsigned, avisos/licencias empaquetados; artefactos ID 16884825596 y
> 16883438926). **No fusionado a `main`; pendientes validación física en
> dispositivo Android real con APK release firmado y revisión legal final.
> No se declara RAW_UNION verificada ni F3 completa.**
> **Estrategia APK (2026-12-15):** durante desarrollo el CI se reduce a APK
> Debug (`:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
> `:app:assembleDebug`, artefacto único `LaserPlan-debug` con retención 14
> días); la configuración R8/Release y las reglas ProGuard se conservan para la
> primera Release. Firma definitiva pendiente de generar; su infraestructura
> condicional y checklist están en `docs/RELEASE_STRATEGY.md`. Publicado en
> `91bc4f6` y verificado en CI `49598362757` `success` (artefacto único
> `LaserPlan-debug` ID `16907798214`); el commit documental posterior no fue
> probado por esa ejecución.
> Base: auditoría de solo lectura del árbol en `main` (commit `12c1c35`, árbol
> limpio) y evidencia CI 49196597109 (`success`, commit `502978e`).

## 1. Diagnóstico del estado real

> Nota: esta sección describe el estado **previo a F0** (Fase 7), base de la
> planificación. El estado tras F0 está en `docs/PROJECT_STATUS.md`.

### 1.1 Lo que está implementado y verificado

| Área | Estado | Evidencia |
|---|---|---|
| Motor geométrico transaccional | Implementado | `GeometryModel`, `TransactionCandidate`; 110 pruebas base + 15 de `FloorPlanTest` = 125 en CI |
| Modelo de vivienda | Implementado (mínimo) | `VertexElement`, `WallElement`, `WallOpeningElement`, `RoomElement`, `FloorPlan`, `PlanGeometry` |
| Editor 2D | Funcional básico | `Viewport`, `Snapping`, `HitTester`, `LoopFinder`, `EditorSession`, `EditorScreen`; 40 pruebas en `:app` |
| CI | Verde | 49196597109: `:geometry:test` (125), `:app:testDebugUnitTest` (40), `lintDebug`, `assembleDebug`, APK publicado |

**Salvedad de evidencia:** los XML de `geometry/build/test-results` locales son
anteriores a la Fase 7 (suman 110 y no incluyen `FloorPlanTest`). No deben usarse
como verificación del estado actual; la única evidencia válida es la ejecución CI.

### 1.2 Capacidad real del editor (comprobada en código)

- **Modos:** `SELECT`, `WALL`, `ROOM`, `DOOR`, `WINDOW` (`Selection.kt:8-9`).
- **Gestos:** solo `detectTransformGestures` (zoom/pan) y `detectTapGestures`
  (`EditorScreen.kt:100-109`). No hay arrastre conectado al lienzo ni long press.
- **Dibujo:** pared por dos toques con cadena; habitación por ciclo cerrado de
  paredes; hueco puerta/ventana con cara `LEFT` fija (`EditorSession.kt:253`);
  rectángulos y círculos no existen como herramientas ni entidades.
- **Selección:** un único elemento, prioridad vértice > hueco > pared > habitación
  (`HitTester.kt:171-189`). Sin selección múltiple ni lazo.
- **Edición:** espesor, ancho/alto/cara de hueco y nombre de habitación mediante
  `OutlinedTextField`; vértice por coordenadas numéricas. Borrado solo de huecos
  y habitaciones (`EditorSession.kt:481-514`); paredes y vértices no se borran.
- **Cotas:** solo texto decorativo con la longitud de cada pared y el área de cada
  habitación (`EditorScreen.kt:451-501`). No son entidades del modelo, no se
  editan, no se encadenan y no se exportan.
- **Historial:** no hay deshacer/rehacer. **Persistencia:** no hay guardado local.

### 1.3 Arquitectura real frente a la declarada

- No hay `ViewModel` ni capa de presentación: `MainActivity` crea
  `GeometryModel` y `EditorSession` directamente (`MainActivity.kt:26`).
- `EditorSession` (581 líneas) concentra coordinación de modos, selección,
  mensajes, transacciones y reglas de edición. Es a la vez presentador y
  aplicación; no es testeable sin el modelo concreto.
- `EditorScreen` (758 líneas) importa tipos del modelo y llama
  `model.snapshot()` dentro del `Canvas` (`EditorScreen.kt:44-51,114`): la UI
  conoce y consulta el dominio directamente.
- `HitTester`, `Snapping` y `LoopFinder` son algoritmos geométricos puros pero
  viven en `:app`, fuera del motor reutilizable.
- El estado de UI es inmutable y correcto en forma (`EditorState.kt`), pero se
  propaga por callback mutable (`onChange`), no por `StateFlow`.

### 1.4 Carencias del modelo que bloquean el editor profesional

1. **Sin operaciones topológicas:** no hay `splitWall`, `mergeVertices`,
   `connectWallToWall` ni inversión de eje. `validatePlan` no detecta solapes,
   auto-intersecciones, paredes duplicadas ni extremos colgantes
   (`FloorPlan.kt:338-470`).
2. **Encuentros no resueltos:** las paredes se dibujan como rectángulos
   independientes; no hay inglete, recorte en T/cruz ni unión con espesores
   distintos. Visualmente quedan huecos/solapes en esquinas.
3. **Huecos frágiles:** `offsetFromStartMm` se mide desde el vértice inicial y
   `referenceFace` no interviene en el `placement` (`WallOpeningElement.kt:27-31`,
   `FloorPlan.kt:247`). Invertir el eje sin reinterpretar el offset desplaza
   físicamente el hueco; no existe la operación de inversión.
4. **Cotas no modeladas:** no hay `DimensionElement`; sin anclajes no puede haber
   cotas estables, cadenas ni deduplicación.
5. **Snapping insuficiente:** solo rejilla y vértice (`Snapping.kt:15-72`). No hay
   proyección sobre eje, intersección, punto medio, perpendicular, extensión ni
   alineación. La precisión depende del pulgar.
6. **Sin historial ni persistencia:** la revisión transaccional sirve para
   concurrencia, no para deshacer; el modelo es solo memoria
   (`GeometryModel.kt:23`).
7. **Rendimiento:** cada transacción copia el mapa completo y cada frame de
   dibujo vuelve a pedir `snapshot()` (`GeometryModel.kt:189-191`,
   `EditorScreen.kt:114`). Aceptable con decenas de elementos, no con cientos.
8. **Validación parcial:** `validatePlan` exige coincidencia exacta de ejes
   (`FloorPlan.kt:357-368`) y mezcla tolerancias (1 mm, 1e-6, 1e-9), lo que
   permite estados incoherentes por ediciones directas o deriva de coma flotante.

### 1.5 Inconsistencias documentales detectadas

- `docs/PROJECT_STATUS.md:29` declara `compileSdk 37`; AGENTS.md y el workflow
  usan 37.2.
- `PROJECT_STATUS.md:131-146` mantiene como pendientes las fases 6.2–6.6 y
  «desarrollar editor 2D», ya cubiertas por la Fase 7.
- `PROJECT_STATUS.md:5` cita el último commit `633f2b4`; el real es `12c1c35`.
- Las cifras locales de pruebas están desactualizadas (ver §1.1).

### 1.6 Causas raíz

1. **Corte vertical de Fase 7:** se priorizó demostrar el flujo completo
   (crear → validar → dibujar) sobre una base de presentación y edición.
2. **Modelo sin topología de edición:** sin split/merge/junctions, la UI solo
   puede aproximar; cada función nueva empuja lógica al `EditorSession`.
3. **Snapping reducido a rejilla/vértice:** sin snapping geométrico es imposible
   dibujar con precisión táctil.
4. **Cota como texto, no como entidad:** impide edición, cadenas y exportación.
5. **Sin modelo de comandos:** sin deshacer, la edición es arriesgada y no
   profesional.
6. **Validación y pruebas incompletas:** los invariantes topológicos no se
   comprueban ni se testean, así que los errores aparecen en la UI.
7. **Frontera app/dominio difusa:** algoritmos puros en `:app`, UI acoplada al
   modelo, ausencia de ViewModel.

## 2. Principios y límites del plan

- **Solo 2D ahora.** El 3D no se implementa; se conserva compatibilidad
  (identidades estables, modelo puro sin Android, caras derivadas, habitaciones
  cerradas, mm).
- **Fuente única de verdad:** muros compartidos por identidad de vértice; ejes,
  caras, contornos, áreas y valores de cota son derivados y validados.
- **Milímetros internos.** La UI redondea solo al presentar; el modelo no
  redondea longitudes.
- **Clean Architecture/MVVM:** UI → ViewModel → casos de uso → `:geometry`.
  Ningún composable leerá `GeometryModel`.
- **Sin dependencias nuevas sin justificación aprobada** (ver §7).
- **Sin compilaciones locales:** la verificación es CI (lint, tests, APK).
- **Cambios atómicos:** toda edición pasa por transacción, `validatePlan` y
  commit; nunca se muta el modelo desde la UI.

## 3. Plan por fases

Sizes orientativos para una persona asistida por IA: S ≤ 2 días, M 3–5, L 5–8.
La prioridad indica orden de ejecución, no valor aislado.

| Fase | Contenido | Prioridad | Size | Depende de |
|---|---|---|---|---|
| F0 | Base de presentación y reubicación de algoritmos | P0 | M | — |
| F1 | Dibujo preciso y snapping geométrico | P0 | L | F0 |
| F2 | Selección táctil, panel de propiedades, edición numérica, undo/redo | P1 | L | F1 |
| F3 | Topología de paredes compartidas, encuentros y habitaciones | P2 | L | F2 |
| F4 | Acotación arquitectónica como entidad derivada | P3 | L | F1, F3 |
| F5 | Pulido de UX móvil, accesibilidad y rendimiento | P4 | M | F2, F4 |
| F6 | Persistencia local y ciclo de proyecto | P5 | M | F3, F4 |

F5 se solapa parcialmente con F1–F4 (sistema de interacción y barra inferior se
definen pronto); su cierre formal es posterior para no rehacer UI.

---

### F0 — Base de presentación y reubicación de algoritmos (P0)

**Objetivo:** dejar una frontera estable antes de añadir funciones.

**Cambios**
- `:geometry`: mover `Snapping`, `HitTester` y `LoopFinder` a
  `com.personal.laserplan.geometry.edit` (sin dependencias Android), con tests
  trasladados. `PlanGeometry` gana primitivas: intersección segmento-segmento,
  proyección con parámetro, distancia punto-recta, normal, unión de intervalos.
- `:app`: nuevo paquete `editor/presentation` con `EditorViewModel`,
  `EditorUiState` inmutable y `EditorIntent` sellado; `StateFlow<EditorUiState>`.
  `EditorSession` se reduce a coordinador de casos de uso o desaparece.
- Casos de uso en `editor/application` (`CreateWall`, `MoveVertex`,
  `ApplyThickness`, `AddOpening`, `CreateRoom`, `DeleteSelection`, `Undo`,
  `Redo`) que devuelven resultado de dominio, sin tipos Compose.
- `EditorScreen` consume solo `EditorUiState` y emite intents; el render recibe
  una lista de primitivas ya resueltas (nada de `model.snapshot()` en el `Canvas`).
- `EditHistory` (modelo de comandos) en `editor/application`, con deltas por
  elemento y revisión esperada; tope 100 pasos.
- Sin cambios de comportamiento visibles.

**Pruebas**
- Traslado de los 40 tests de `:app` sin pérdida de cobertura; nuevos tests de
  `EditorViewModel` (intents → estado) sin Android.
- Test de frontera: los composables no importan `GeometryModel` (regla de
  arquitectura comprobable por grep en CI o test de fuente).
- `EditHistory`: undo/redo de alta, edición y borrado; rechazo si la revisión no
  coincide; tope y limpieza.

**Criterios de aceptación**
- [ ] Las 125 pruebas de `:geometry` y las 40 de `:app` siguen verdes en CI.
- [ ] `EditorScreen` no importa `GeometryModel` ni muta el modelo.
- [ ] Crear, seleccionar, editar espesor y borrar hueco/habitación funcionan igual
      que antes, ahora vía intents.
- [ ] Undo/redo básico operativo y probado.
- [ ] Sin dependencias nuevas.

---

### F1 — Dibujo preciso y snapping geométrico (P0)

> **Estado (2026-12-14): CERRADA Y VERIFICADA EN CI 49372566366**
> (commit `46d06ed`, `success`; 183 pruebas `:geometry`, 71 `:app`, lint y APK
> correctos). La resolución física de caras, ingletes y biseles queda en F3;
> F1 resuelve la conectividad topológica real (división de paredes y vértices
> compartidos en L/T/cruz/oblicuas).
> **Observaciones F1 en candidato aislado (2026-12-15):** KDoc de contratos de
> `createWallBetween()`/`createWallBetweenDetailed()` y
> `FloorPlanF1ObservationsTest` incorporados a la rama `f1-f2-candidate`
> (commit `1b66715`) y verificados en CI 49507709796 (`success`).

**Objetivo:** dibujar con exactitud milimétrica con el dedo o con teclado.

**Cambios**
- `SnapEngine` en `:geometry` con candidatos: `VERTEX`, `WALL_ENDPOINT`,
  `MIDPOINT`, `INTERSECTION` (eje-eje), `WALL_AXIS` (proyección), `WALL_FACE`,
  `OPENING_EDGE`, `OPENING_CENTER`, `PERPENDICULAR`, `EXTENSION`, `GRID`,
  `ALIGNMENT` (orto desde el punto de referencia).
  - Radio táctil en dp convertido a mm con la escala del viewport (24 dp),
    independiente del zoom percibido.
  - Prioridad determinista: puntos explícitos > curvas > rejilla/alineación;
    desempate por distancia y luego por ID. Devuelve tipo, punto y fuentes para
    el indicador visual.
- API de creación por anclas: `FloorPlan.createWallBetween(startAnchor,
  endAnchor, thickness)` para no re-snapizar y no introducir deriva; las anclas
  resuelven a vértice existente o nuevo en la misma transacción.
- Herramienta rectángulo: `createRectangle(cornerA, cornerB, thickness,
  createRoom)` atómica, 4 vértices compartidos y 4 paredes; rechaza degenerados.
- Herramienta círculo: `CircleElement` no topológico (centro, radio) para pilares
  y elementos circulares; bounds, validación y render. No participa en
  habitaciones ni en uniones de pared.
- Flujo de dibujo: toca-toca y arrastre; previsualización fantasma; longitud y
  ángulo editables durante el trazo (teclado numérico, orto 0/90/45, coma
  decimal); cadena de paredes y cierre explícito; Esc/finalizar.
- Indicadores de snap en pantalla (punto, etiqueta de tipo, guía de alineación,
  línea de extensión) y lupa táctil.
- Corrección topológica: `WorkingPlan`/`splitWall`/`createWallBetweenDetailed`
  resuelven L/T/cruz/oblicuas dividiendo paredes y compartiendo vértices en una
  transacción; actualizan huecos y habitaciones compartidas (rechazan cortes
  que atraviesan huecos) y `validatePlan` rechaza duplicados, solapes,
  intersecciones sin vértice compartido, vértices duplicados y extremos
  desconectados.

**Pruebas**
- Snap: cada tipo, prioridad, empates, tolerancia en mm, zoom extremo, candidatos
  degenerados (segmento cero, paredes colineales), intersección fuera del
  segmento, extensión limitada.
- Dibujo: pared de 3000 mm escrita → longitud exacta ±0,001; rectángulo con
  vértices compartidos; rechazo de rectángulo degenerado; círculo válido;
  cadena de 10 paredes sin vértices duplicados dentro de 1 mm.
- Regresión: 125 + 40 pruebas.

> **Resolución visual de uniones (candidato RAW_UNION):** el solapamiento
> visual L/T/cruz/oblicuas se resuelve en la rama `raw-union-candidate`
> mediante geometría derivada RAW_UNION y render con relleno/contorno únicos;
> pendiente CI oficial y validación visual en dispositivo. No se declara F3
> cerrada.

**Criterios de aceptación (verificados en CI 49372566366)**
- [x] Se puede crear una pared de longitud exacta sin usar el dedo (solo teclado).
- [x] El snap a intersección/proyección funciona con indicador visual y produce
      coordenadas estables (±0,001 mm en pruebas).
- [x] Un rectángulo genera exactamente 4 vértices y 4 paredes compartidas
      (en ausencia de intersecciones externas que lo dividan topológicamente).
- [x] Ninguna creación duplica vértices dentro de la tolerancia de 1 mm.
- [x] Círculo renderizado y validado; no altera habitaciones.
- [x] CI verde, sin dependencias nuevas.

---

### F2 — Selección táctil, propiedades y edición numérica (P1)

> **Estado (2026-12-15): implementada y verificada en CI oficial en rama
> `f1-f2-candidate` (commit `1b66715`, base `820b082`).** CI GitHub Actions
> 49507709796 (`success`): `:geometry:test`, `:app:testDebugUnitTest`,
> `lintDebug` y `assembleDebug` correctos; artefacto `LaserPlan-debug` ID
> 16863656630. No fusionada a `main`; sin tag ni release. Excluidas uniones
> derivadas y dependencias nuevas. Detalle en `docs/PROJECT_STATUS.md`.

**Objetivo:** editar cualquier elemento con precisión y sin miedo.

**Cambios**
- Selección: toque con prioridad actual; asas (grips) de vértice y de pared;
  arrastre de vértice conectado al lienzo (la API de preview ya existe en
  `EditorSession`); long press para menú contextual; selección múltiple y lazo
  como extensión al final de la fase.
- Panel contextual inferior por tipo, sin tapar la selección:
  - Pared: longitud, espesor, altura (si se modela), material/nota; acciones
    invertir eje, dividir, borrar.
  - Vértice: X, Y; mover; fusionar con otro.
  - Hueco: tipo, ancho, alto, offset, cara, altura de antepecho/dintel.
  - Habitación: nombre, área (solo lectura), regenerar contorno.
  - Círculo: centro y radio.
- Semántica numérica explícita y validada:
  - Cambiar longitud de pared mueve el extremo elegido (inicio/fin) a lo largo
    del eje; si el vértice es compartido, se muestra el efecto sobre las paredes
    incidentes y se valida antes de confirmar.
  - Cambiar espesor no mueve ejes; puede invalidar huecos y se avisa.
  - Cambiar offset/ancho de hueco se limita al tramo libre de la pared.
  - Entrada con coma o punto, signo, unidades mm, rechazo de cero/negativo/NaN.
- Undo/redo expuesto en barra superior, con etiqueta de acción; toda edición
  (incluido arrastre) genera un comando atómico.
- Confirmación para borrados destructivos; el borrado de pared/vértice se añade
  con validación de integridad (sin referencias colgantes).

**Pruebas**
- Casos de uso de edición: mover vértice compartido, alargar pared con hueco,
  cambiar espesor que invalida hueco, borrar pared usada por habitación
  (rechazo o cascada explícita).
- Parser numérico: coma/punto, espacios, negativos, ceros, overflow, NaN.
- Historial: 100 pasos, undo tras undo, redo tras nueva edición, revisión
  obsoleta, undo de arrastre y de borrado.
- UI: pruebas de estado del ViewModel (panel por tipo, errores mostrados).

**Criterios de aceptación (CI 49507709796, commit `1b66715`)**
- [x] Todo elemento visible se puede seleccionar y editar numéricamente.
- [x] Editar una longitud compartida no deja vértices huérfanos ni ejes
      desincronizados; `validatePlan` lo garantiza.
- [x] Undo/redo revierte y reaplica exactamente el estado (prueba de ida y
      vuelta) sin perder identidades.
- [x] Arrastrar un vértice con el dedo funciona con imán y lupa; al soltar, el
      resultado coincide con el preview (API y UI conectadas; prueba de
      ViewModel).
- [x] Objetivos táctiles de herramientas de 48 dp; acciones destructivas
      confirman con diálogo.
- [x] CI verde (`success`: `:geometry:test`, `:app:testDebugUnitTest`,
      `lintDebug`, `assembleDebug`).

---

### F3 — Paredes compartidas, encuentros y habitaciones coherentes (P2)

> **Estado RAW_UNION (2026-12-15, rama `raw-union-candidate`, candidato NO verificado):**
> base RAW_UNION implementada sobre F1/F2 (JTS 1.20.0 encapsulado en
> `:geometry`), con propietarios únicos sin solapes, `BoundaryLoop.wallIds`,
> relaciones de habitaciones, diagnóstico/política de huecos próximos a uniones,
> `Success`/`Failure` con fallback determinista, caché por revisión con captura
> coherente snapshot/revisión/resultado e integración común en
> `EditorScreen`/`HitTester`/`EditorViewModel`. Código `a89084c`; CI
> `49541895703` `success`; R8/release `74d1a01` verificado en CI `49548216101`
> `success` (lintRelease, assembleRelease con R8/shrink, APK release unsigned
> 1.430.320 bytes y avisos/licencias empaquetados). El CI habitual de
> desarrollo se limita desde 2026-12-15 a APK Debug y conserva R8/Release para
> la primera Release (ver `docs/RELEASE_STRATEGY.md`). **No fusionado a `main`;
> pendientes validación física en dispositivo Android real con APK release
> firmado, revisión legal final y reglas constructivas de F3 (NOMINAL_SUM,
> ingletes/biseles, prioridades materiales, encuentros 3D). No declarar F3
> cerrada.**

> **Actualización candidato 2026-12-16 (rama `raw-union-candidate`):**
> se sustituyó el tratamiento de vértices de 3+ paredes por ingletes generales
> por sector angular con núcleo de vértice (sin rellenos triangulares
> arbitrarios), se añadió reutilización de tramos colineales al dibujar
> rectángulos existentes/interiores/exteriores, y se implementó borrado de
> habitación sin cascada más ampliación segura de la habitación vecina al
> eliminar explícitamente una pared divisoria (rechazo atómico si es ambigua o
> no está cerrada/libre). Publicado en commit `fb81d32`, auditoría Nemotron
> final **APTO** y CI oficial `49815317194` `success`; artefacto
> `LaserPlan-debug` ID `17008787567`, APK `app-debug.apk` SHA-256
> `1a33466434ece35b78048fd324df860fa146a254b85929051b9c9275d4fdba0d`
> (13.942.901 bytes). Verificación local diagnóstica previa: 266 pruebas
> `:geometry` y 103 `:app` correctas. **No se declara F3 cerrada ni verificada
> en dispositivo; sin merge a `main`, tag ni release.**

> **Actualización candidato 2026-12-16 (habitaciones y Listados):**
> creación de habitaciones sustituida por toque interior con detección de la
> cara topológica cerrada exacta (`RoomFaceFinder`/`PlanarFaceTraversal`),
> previsualización y confirmación atómica, rechazo de regiones abiertas,
> ambiguas, no simples o duplicadas; `RoomElement` incorpora número visible
> único normalizado y nombre editable con asignación automática `"001"...` y
> `"Área N"` sin renumerar al eliminar; etiqueta de habitación en el plano solo
> con el número, en punto interior derivado por pole of inaccessibility
> (`RoomLabelPlacement`) recalculado con la geometría; categoría "Listados" en
> la barra inferior con panel de edición de número/nombre; `RoomListing`
> derivado con superficie, perímetro y etiqueta para futuros listados/PDF.
> Persistencia local F6 sigue pendiente. Verificación local diagnóstica:
> 276 pruebas `:geometry` y 106 `:app`; auditoría Nemotron **APTO** sin
> bloqueantes. Publicado en commit `04f2155` tras autorización expresa para
> `raw-union-candidate`; CI oficial `49838108278` `success`; artefacto
> `LaserPlan-debug` ID `17018442562`; APK `app-debug.apk` SHA-256
> `bb2d665f7e6e18aff7a29bd9a25137769791d6b6a96469d2ef6c36913ac4c4f7`
> (13.975.669 bytes). Persistencia local F6 pendiente. **No se declara F3
> cerrada ni verificada en dispositivo; sin merge a `main`, tag ni release.**

**Objetivo:** topología de vivienda real: esquinas, T, cruz, espesores distintos
y habitaciones que comparten muros sin corromperse.

**Cambios en `:geometry`**
- Operaciones atómicas y validadas:
  - `splitWall(wallId, pointMm)`: crea/reutiliza vértice y dos paredes; reparte
    huecos; rechaza huecos a caballo del corte con error explícito; actualiza
    habitaciones que referencian la pared.
  - `mergeVertices(a, b)`: fusiona identidades y reasigna paredes/huecos;
    rechaza longitudes cero, paredes duplicadas y contornos inválidos.
  - `connectWallToWall(endpointVertexId, targetWallId, t)`: divide la pared
    destino y comparte vértice; exige coincidencia dentro de tolerancia.
  - `reverseWall(wallId)`: invierte eje, reinterpreta cada offset
    (`L - offset - ancho`), intercambia `referenceFace` y recalcula placements.
- `JunctionResolver` derivado (no almacenado): a partir del grado del vértice,
  direcciones y espesores, calcula recortes/ingletes y el contorno de cada pared;
  límite de inglete y bisel de respaldo para ángulos agudos.
- `WallOutlineComposer`: polígonos de pared recortados, sin costuras ni solapes
  visibles; aristas interiores no dibujadas.
- Validación ampliada: sin paredes duplicadas entre el mismo par de vértices, sin
  solapes colineales, sin contornos de habitación auto-intersectados, sin
  extremos colgantes en uniones declaradas, huecos dentro del tramo libre tras
  recortes.
- Normalización de tolerancias: una sola constante de dominio para snap (1 mm),
  otra para comparación geométrica (1e-6 relativa) y tolerancia de validación
  documentada; eliminar comparaciones exactas frágiles.

**Cambios en `:app`**
- Herramientas: dividir pared en un punto, fusionar vértices, conectar extremo a
  pared, invertir eje; previsualización de unión y mensajes de error de dominio.
- Al mover un vértice compartido se recalculan todas las paredes y huecos
  incidentes; preview antes de confirmar.
- Habitaciones: recálculo de contorno al dividir/fusionar; nunca dos contornos
  contradictorios.

**Pruebas**
- Golden tests de polígonos de unión: esquina 90°, esquina 45°, T, cruz,
  espesores 100/200/300, paredes colineales, extremo libre.
- `splitWall`: hueco a un lado, hueco a caballo (rechazo), habitación que
  referencia la pared, undo.
- `mergeVertices`: paredes duplicadas, longitud cero, habitaciones adyacentes.
- `reverseWall`: hueco conserva posición física; cara intercambiada; ida y vuelta.
- Validación: solapes, auto-intersección, referencias colgantes.
- Estrés: 200 paredes, validación y uniones dentro de presupuesto (smoke test).

**Criterios de aceptación**
- [ ] Esquinas, T y cruces se ven cerrados, sin huecos ni dobles líneas, con
      espesores iguales y distintos (golden tests).
- [ ] Dividir una pared con huecos reparte correctamente o rechaza con mensaje
      claro; nunca pierde un hueco en silencio.
- [ ] Invertir el eje conserva la posición física de los huecos.
- [ ] Dos habitaciones adyacentes comparten pared sin duplicar geometría.
- [ ] `validatePlan` rechaza los estados inválidos anteriores con pruebas.
- [ ] CI verde.

---

### F4 — Acotación arquitectónica exterior (P3)

**Objetivo:** cotas profesionales, derivadas y estables, no texto decorativo.

**Base normativa (a verificar con fuente primaria al inicio de la fase)**
- ISO 129-1 / UNE-EN ISO 129-1: principios de acotación (línea de cota fina,
  texto encima, lectura desde abajo, valor paralelo, una cota por medida, coma
  decimal).
- ISO 7519: representación de planos de planta y secciones.
- ISO 128-2: tipos y espesores de línea.
- La investigación secundaria apunta a 2–3 líneas de cota exteriores, separación
  de 7–10 mm impresos, parciales cerca y totales lejos. **No se implementará
  ninguna cifra normativa sin contrastarla con la norma vigente.**

**Modelo (`:geometry`)**
- `DimensionElement : GeometryElement` con:
  - `anchorA`/`anchorB`: anclas tipadas (`VertexRef`, `WallFaceRef`,
    `OpeningEdgeRef`, `WallPointRef` con offset desde el inicio).
  - `orientation` (`HORIZONTAL`, `VERTICAL`, `ALIGNED`), `offsetMm` firmado,
    `tier`, `chainId`, `generated` (automática o manual).
  - **Sin valor almacenado:** el valor se resuelve desde los anclajes; así no hay
    segunda fuente de verdad ni cotas contradictorias.
- `DimensionResolver`: resuelve puntos, distancia, normal y texto; devuelve
  `ORPHANED` si un ancla desaparece (la UI avisa y ofrece reparar/borrar).
- `DimensionPlanner.exterior(plan, tiers)`: detecta el contorno exterior, agrupa
  caras colineales, genera cadenas de huecos → tramos → totales, evita
  duplicados y elige lado (arriba/izquierda y, opcionalmente, los cuatro lados).
- Estilo: terminaciones, tamaño de texto en mm de papel, escala del plano
  (1:50/1:100) y separación entre líneas configurables.
- Validación: anclas existentes y del tipo correcto, sin cotas duplicadas del
  mismo par y orientación, sin valores no finitos.

**UI (`:app`)**
- Modo COTAS: crear cota manual entre dos anclas con snap; seleccionar cota;
  editar offset (arrastre y numérico), tier y lado; borrar.
- Generación automática de cotas exteriores con vista previa y confirmación;
  regeneración explícita cuando la topología cambie y deje anclas huérfanas.
- Render ISO: línea fina, texto encima y centrado, flechas/oblicuas, sin que una
  línea cruce el texto; resolución básica de colisiones (desplazar tier, omitir
  cota redundante, texto fuera con guía).

**Pruebas**
- Resolución: cada tipo de ancla; mover vértice 200 mm → cota 5200; cambiar
  espesor no altera cota a eje pero sí a cara; hueco desplazado actualiza cota.
- Cadenas: suma de parciales = total; sin duplicados; L y rectángulo.
- Anclas huérfanas: borrar pared/vértice → cota `ORPHANED`, no valor inventado.
- Render: posiciones de líneas/texto/flechas en geometría de pantalla; no
  solapamiento en layouts golden; coma decimal.
- Regresión completa.

**Criterios de aceptación**
- [ ] Las cotas son entidades seleccionables, editables y persistentes en el
      modelo (cuando F6 exista).
- [ ] Una cota sigue a su ancla al mover geometría; no se desincroniza.
- [ ] Generación automática de 3 cadenas exteriores en un plano rectangular y en
      L, sin duplicar medidas.
- [ ] Render conforme a ISO 129-1 en los aspectos verificables (línea fina, texto
      encima, valor paralelo, una cota por medida, coma decimal).
- [ ] La eliminación de un ancla produce aviso, nunca una cota falsa.
- [ ] CI verde.

---

### F5 — UX móvil, accesibilidad y rendimiento (P4)

**Objetivo:** que el editor se sienta profesional en un móvil y sea usable con
una mano.

**Cambios**
- Barra inferior de herramientas (una activa), barra contextual de selección,
  barra superior con undo/redo, ajustar vista, rejilla/snap; panel de propiedades
  como bottom sheet con estados (colapsado/medio/expandido).
- Lupa táctil, feedback háptico al snap/confirmar, previsualizaciones fantasma,
  confirmación de acciones destructivas, estados vacíos y de error claros.
- Teclado numérico propio (mm, coma, signo, incrementos) sin tapar el punto de
  edición; orientación horizontal y vertical.
- Accesibilidad: `contentDescription`, objetivos ≥ 48 dp, contraste, TalkBack,
  navegación por teclado físico, escalado de fuente.
- i18n: textos a `strings.xml`; mm y coma decimal localizables.
- Rendimiento: snapshot y listas de render cacheados por revisión, dibujo sin
  asignaciones por frame, culling por bounds visibles; objetivo 60 fps con 200
  paredes y 50 huecos en dispositivo de gama media.
- Pruebas de UI: si se aprueba dependencia de test Compose (ver §7), pruebas
  JVM/Robolectric de panel, barra y estados; si no, verificación manual
  documentada + pruebas de ViewModel.

**Criterios de aceptación**
- [ ] Todas las acciones accesibles con una mano en pantalla de 6".
- [ ] Ningún objetivo interactivo < 48 dp; TalkBack nombra herramientas y
      elementos seleccionados.
- [ ] 60 fps sostenidos en el escenario de 200 paredes (medición documentada).
- [ ] Sin regresiones funcionales; CI verde.

---

### F6 — Persistencia local y ciclo de proyecto (P5)

**Objetivo:** que el trabajo no se pierda y el proyecto sea un activo duradero.

**Cambios**
- Esquema versionado de `FloorPlan` (vértices, paredes, huecos, habitaciones,
  círculos, cotas, capas, ajustes de vista/escala).
- Serialización/deserialización con validación al cargar (`validatePlan`) y
  migraciones explícitas por versión; archivo corrupto → error, nunca carga
  parcial silenciosa.
- Guardado automático y manual, un proyecto activo, nombre y fecha; sin cuentas
  ni red. Almacenamiento privado de la app.
- Compatibilidad: ids estables para que F4 y el futuro 3D no cambien.

**Pruebas**
- Round-trip exacto de un plano complejo (paredes compartidas, huecos, cotas,
  círculos, habitaciones) preservando ids y valores.
- Migración v1→v2 simulada; rechazo de versión futura; archivo truncado.
- Autosave tras edición y recuperación tras cierre.

**Criterios de aceptación**
- [ ] Guardar/cargar reproduce el plano bit a bit en valores e identidades.
- [ ] Un archivo inválido no corrompe el estado en memoria ni borra el anterior.
- [ ] Funciona 100 % offline y sin permisos de almacenamiento externo.
- [ ] CI verde.

## 4. Dependencias y secuencia

```
F0 ──> F1 ──> F2 ──> F3 ──> F4 ──> F5
                      └────> F6
F1 ──────────────────> F4 (anclajes y snap)
```

- **F0 antes de F1:** sin frontera de presentación, cada gesto nuevo agranda el
  `EditorSession`.
- **F2 antes de F3:** dividir/fusionar necesita edición numérica y undo para ser
  seguro.
- **F3 antes de F4:** las cotas deben anclarse a una topología estable; si no,
  se recalcularán una y otra vez.
- **F6 puede adelantarse** si se exige continuidad de proyecto antes de F4; el
  esquema debe congelarse tras F3 y ampliarse en F4/F6.
- **F5 no bloquea**; su base visual se define en F0/F2 y se cierra al final.

## 5. Riesgos y mitigaciones

| Riesgo | Impacto | Mitigación |
|---|---|---|
| Explosión de casos en uniones (T, cruz, ángulos agudos, espesores) | Alto | JunctionResolver derivado + operaciones explícitas + golden tests incrementales; bisel de respaldo |
| Cotas inestables al editar | Alto | Anclas por ID, valor no almacenado, estado ORPHANED, pruebas de movimiento |
| Undo/redo vs transacciones y revisión | Medio | Deltas por elemento, revisión esperada, rechazo seguro, pruebas de ida y vuelta |
| Deriva de tolerancias (1 mm / 1e-6 / 1e-9) | Medio | Constantes de dominio documentadas y tests de borde |
| Rendimiento con snap por frame y snapshots | Medio | Cálculo solo al mover el puntero, caché por revisión, presupuesto 60 fps |
| Ambigüedad gestual (pan vs dibujar) | Medio | Modo explícito, pan a dos dedos o con herramienta mano, lupa |
| Desbordamiento de alcance (3D, PDF, BLE) | Alto | Guardarraíl: no se implementan en este plan |
| Deriva arquitectónica | Medio | Test de frontera, revisión de imports, ViewModel sin Android en tests |
| Verificación solo en CI | Medio | Cada fase exige run CI verde con tests nuevos y lint |
| Documentación desincronizada | Bajo | Actualizar PROJECT_STATUS con evidencia CI al cerrar cada fase |

## 6. Estrategia de pruebas

1. **Dominio (`:geometry`, JVM puro):** unidad por primitiva, propiedades
   (invariantes), golden tests de polígonos y cotas, casos límite de tolerancia.
2. **Aplicación (`:app`, JVM):** casos de uso, parser numérico, historial,
   `EditorViewModel` (intents → estado), sin Android.
3. **UI:** pruebas de estado y, si se aprueba la dependencia, Compose UI en JVM
   (Robolectric); verificación manual en dispositivo documentada.
4. **Regresión:** las 165 pruebas actuales (125 + 40) son puerta obligatoria en
   cada fase; ningún cambio las elimina sin justificación y sustituto.
5. **CI:** `:geometry:test`, `:app:testDebugUnitTest`, `lintDebug`,
   `assembleDebug`; sin compilaciones locales como evidencia.

## 7. Decisiones aprobadas el 2026-12-14 y estado

1. **ViewModel y `lifecycle-viewmodel-compose`:** aprobado usar
   `lifecycle-viewmodel-compose` solo si no existe alternativa compatible ya
   disponible. Comprobado en F0 que no está en el classpath de compilación
   (solo `lifecycle-viewmodel` vía `activity-compose`), por lo que se usa
   `ViewModelProvider` + `collectAsState` sin dependencia nueva.
2. **Persistencia:** reservar `kotlinx.serialization` para persistencia futura,
   sin incorporarla todavía. La decisión de dependencia se tomará en F6.
3. **Pruebas UI:** pendiente de decisión para F5 (`ui-test-junit4` +
   Robolectric o pruebas de ViewModel + verificación manual).
4. **Círculo:** aprobado como geometría independiente no topológica (pilar/objeto),
   sin impacto en habitaciones.
5. **Cota:** aprobado que los valores sean siempre derivados de la geometría,
   permitiendo controlar manualmente colocación y presentación.
6. **Selección múltiple:** aprobado aplazarla (no entra en F0 ni F1; se
   reconsiderará en fases posteriores).
7. **JTS 1.20.0 para RAW_UNION (candidato 2026-12-15 en rama `raw-union-candidate`):**
   aprobado arquitectónicamente RAW_UNION como semántica básica; JTS queda
   encapsulado en `:geometry` mediante adaptador interno, sin exponer tipos
   JTS fuera del módulo. Licencia dual EPL-2.0/EDL-1.0; CI debug
   `49541895703` y CI R8/release `49548216101` superadas para `a89084c`/
   `74d1a01`; textos EDL/EPL/avisos empaquetados en assets y
   `docs/THIRD_PARTY_NOTICES.md` actualizado, con revisión legal final y
   validación física en dispositivo Android pendientes. No se han implementado
   NOMINAL_SUM, ingletes constructivos, prioridades materiales ni 3D.

## 8. Fuera de alcance (explícito)

- Entorno 3D, exportación PDF, BLE, cuentas, nube, colaboración.
- Cambios de `compileSdk`/versiones, salvo necesidad justificada y aprobada.
- Refactor de módulos: no se crean módulos nuevos; se usan paquetes dentro de
  `:geometry` y `:app`.

## 9. Evidencia de la auditoría

- `AGENTS.md`, `docs/PROJECT_STATUS.md` (inconsistencias en §1.5).
- `geometry/src/main/kotlin/.../FloorPlan.kt:9-472`, `PlanGeometry.kt:11-331`,
  `GeometryModel.kt:21-205`, `TransactionCandidate.kt:22-279`,
  `WallElement.kt:21-62`, `WallOpeningElement.kt:24-58`, `RoomElement.kt:16-39`.
- `app/src/main/java/.../editor/EditorScreen.kt:100-122,451-501`,
  `EditorSession.kt:25-581`, `EditorState.kt:11-27`, `Snapping.kt:15-72`,
  `HitTester.kt:171-189`, `Viewport.kt:18-91`.
- CI 49196597109 (`success`, `502978e`): 125 + 40 pruebas, lint y APK.
- Investigación normativa/UX: fuentes secundarias citadas en el informe de
  auditoría; **pendiente de contraste con norma primaria en F4**.

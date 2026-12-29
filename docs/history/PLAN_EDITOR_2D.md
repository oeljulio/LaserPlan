# LaserPlan — Diagnóstico y plan de evolución del editor 2D

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

> **Estado vigente (2026-12-23):** BIM-2 y BIM-2.1 están cerradas e
> integradas en `main`. PR #7 (corrección móvil) fue fusionada mediante
> squash `642e8421c29f01a42791662963a8a5f962cc88c5`; CI post-merge #214
> (`51438967454`) terminó SUCCESS sobre ese commit y el usuario confirmó
> que la aplicación funciona correctamente en el dispositivo.
>
> **Alcance actual del editor BIM:** la ruta activa es un editor de planta
> sobre `BimDocument`, con proyección 2D derivada y comandos transaccionales.
> No es todavía un motor genérico de proyecciones ortogonales, secciones,
> alzados ni una vista 3D. No existe aún geometría constructiva sólida 3D.
>
> **Arquitectura de vistas aclarada:** un único modelo BIM 3D; vistas
> geométricas 2D/3D derivadas y editables mediante comandos comunes; motor
> separado de representación técnica/documentación para reglas gráficas y
> perfiles normativos. Proyección ortogonal, sección real y planta de
> documentación tienen semánticas distintas. Especificación y auditoría:
> `docs/BIM_VIEWS_AND_REPRESENTATION.md`.
>
> **Modelo paramétrico transversal:** los elementos BIM nativos deben ser objetos semánticos con parámetros tipados, relaciones y geometría derivada. D7 define además componentes reutilizables declarativos; no son sustitutos de Wall/Opening. Auditoría de las fases cerradas: docs/BIM_PARAMETRIC_AUDIT.md; catálogo de herramientas y componentes: docs/BIM_TOOLING_AND_PARAMETRIC_COMPONENTS.md. No implica que todas las herramientas o componentes entren en BIM-3.
>
> **Continuidad:** no es necesario completar todas las herramientas 2D
> antes de BIM-3. Antes de implementar BIM-3 deben cerrarse sus contratos
> geométricos/topológicos, en particular uniones L/T/cruz/oblicuas, perfiles,
> bandas Z y huecos. BIM-2.2 no es un bloqueo automático para BIM-3.
> La especificación de vistas no inicia código ni altera D1–D11.
> **Precisión vigente de transición (2026-12-22, v1.12 BIM):** este documento
> conserva el diagnóstico y el historial del editor heredado, pero no establece
> una obligación de mantenerlo durante BIM. La construcción del nuevo núcleo
> BIM y de su vista 2D se valida por sus propios contratos; no se exige paridad
> funcional con F0–F6.5.1.2 ni feature flag del editor antiguo. El editor legado
> puede retirarse o sustituirse cuando deje de ser necesario; solo se conserva
> temporalmente una parte por necesidad técnica u operativa demostrable. No se
> mantienen dos modelos editables. Las menciones posteriores a la retención del
> editor hasta paridad describen decisiones históricas y quedan supersedidas.
>
> **ESTADO ACTUAL (actualizado 2026-12-22):** documento de planificación,
> contratos y registro histórico. Base verificada antes de esta corrección
> documental de v1.12: `main` =
> `508bc3c1b9d566cfaed34f4d2557d642423c3e09` (`docs: precisar alcance D7 en
> nativos, capacidades y evaluador acotado [skip ci]`; sincronizada con
> `origin/main`; **precisión D7 publicada** con `[skip ci]`, `total_count = 0`
> de workflows y sin APK; antes se publicaron BIM v1.10/D6 `dfe0d28`, ejemplos
> D6 `d14bb42`, BIM v1.9/D5 `4ce3aae`; F6.5.1.2 `b7d7526` con documental
> `69ee2bf` e implementación F6.5.1.1
> `bc46f4ddca1ccc664cbf8cffe0941d816b510899` con documental `cec2521`).
> F0–F5.2.3 cerradas; F5.4
> aplazada hasta completar la aplicación; F6.0 completada y cerrada; F6.1 y
> F6.2 completadas, publicadas en `main`, verificadas por CI oficial y
> validadas físicamente por el usuario;
> **F6.3 completada, publicada en `main`, verificada por CI oficial (run
> `50651701726`, artefacto `LaserPlan-debug` ID `17376643415`) y validada
> físicamente por el usuario (cerrada); F6.4 completada, publicada en `main`
> (`16dbec5`), verificada por CI oficial (run `50679102587`, artefacto
> `LaserPlan-debug` ID `17387054014`) y validada físicamente por el usuario
> (cerrada); F6.5.1.1 completada y cerrada**: publicada en `main`
> (`bc46f4d`), verificada por CI oficial (run `50859480057`, artefacto
> `LaserPlan-debug` ID `17463114597`) y validada físicamente por el usuario;
> **F6.5.1.2 completada y cerrada**: implementación publicada en `main`
> (`b7d7526`), documental `69ee2bf`, auditada APTO por Nemotron con
> observaciones menores no bloqueantes, verificada por CI oficial (run
> `50915316938`, artefacto `LaserPlan-debug` ID `17488655167`) y validada
> físicamente por el usuario (constancia registrada 2026-12-22).
> **D2 aprobada (congelar y absorber, 2026-12-22):** F6.5 queda parcialmente
> completada (F6.5.1.1/F6.5.1.2 cerradas y no reabiertas; resto no implementado
> y congelado en el legado); se detienen nuevas funcionalidades del modelo
> heredado; F6.6–F6.9 se absorben en BIM-5 y F6.10–F6.12 en BIM-7 con
> dependencias granulares; el editor heredado es opcional y temporal; no existe puerta de paridad BIM-2.
> **D3 aprobada (formato BIM nativo, 2026-12-22):** formato BIM nativo propio
> desde cero, sin migración ni compatibilidad legacy; identificación de
> formato/versión; persistencia offline con guardado atómico, recuperación,
> backups e integridad; objetos paramétricos, parámetros, relaciones y versiones
> persistentes; geometría derivada reconstruible; futura importación legacy
> independiente. Sin implementación. **Detalles técnicos propuestos (no
> aprobados):** nombre/identificador interno del formato, esquema, serialización,
> algoritmo de integridad y estrategia concreta de escritura/backups.
> **D4 aprobada y publicada (posición vertical de huecos nativos, 2026-12-22):**
> `sillHeightMm` relativo a la base real del muro anfitrión `zBase =
> level.elevationMm + wall.baseOffsetMm` (incluye `baseOffsetMm`), no al datum
> del nivel; puertas y pasos con `Defined(0)`; ventanas con alféizar explícito;
> datos antiguos sin valor como `UNSET`; el núcleo BIM valida límites y
> compatibilidad y, según el tipo de modificación, rechaza la operación o emite
> un diagnóstico; conservación de la posición relativa y revalidación al
> cambiar el muro; sin modificaciones geométricas silenciosas. Sin
> implementación. **Detalles de implementación propuestos (no aprobados):**
> representación/DTO/serialización, identificadores y mensajes exactos de
> diagnóstico, UI guiada, tolerancia literal, criterio concreto de rechazo o
> diagnóstico según la modificación, tratamiento/representación 3D de huecos
> antiguos `UNSET` (propuesta pendiente) y pruebas.
> **D5 aprobada (extensión vertical de espacios, 2026-12-22):** extensión
> vertical con `LevelHeight` derivada de la altura del nivel (sin persistir una
> altura artificial) y `Unconnected(heightMm)` opcional; independencia vertical
> entre muros y espacios; diagnósticos derivados no bloqueantes; ausencia de
> ajustes geométricos automáticos (sin recortar, estirar, desplazar ni asignar
> alturas automáticamente). Sin implementación. **Detalles técnicos propuestos
> (no aprobados):** representación/DTO/serialización, plano base y fórmulas
> derivadas, identificadores/mensajes/tolerancia de diagnóstico, invalidez dura,
> volumen/superficies y convenciones, futura referencia a forjado/cubierta,
> UI/listados y pruebas.
> **D6 aprobada (separación de primitivas gráficas 2D, 2026-12-22):**
> separación entre elementos BIM y primitivas gráficas 2D: persistencia
> diferenciada, edición 2D y ausencia de sólidos 3D, modificaciones de topología
> y conversiones automáticas a elementos BIM. Sin implementación. **Detalles
> técnicos propuestos (no aprobados):** tipo/campos/DTO/serialización de la
> persistencia diferenciada (p. ej. `DraftingItem` propuesto), conjunto exacto
> de primitivas, estilos/capas, render/selección/leyenda/listados/exportación,
> mapeo de la futura importación legacy independiente y pruebas.
> **D7 — precisión documental (sin cambiar las decisiones aprobadas):** los
> muros (`Wall`) y huecos (`Opening`) son elementos BIM nativos con contrato
> fijo y fuente única de sus campos canónicos; los componentes paramétricos y
> sus piezas derivadas (p. ej. marcos, hojas y herrajes) son entidades/geometría
> derivada, no entidades BIM nativas persistidas ni copias, y no duplican
> entidades ni geometría del `Wall` o del `Opening`. En v1 las únicas
> capacidades cerradas son `HOST_ATTACH` y `HOST_OPENING` (solo en la definición
> raíz, piezas puras); cualquier ampliación exige nueva aprobación explícita. El
> evaluador declarativo limita y valida complejidad, profundidad del DAG,
> operaciones, valores numéricos (finitos, rango, unidades) y recursos
> (pasos/tiempo/memoria, piezas/slots, salida), con rechazo determinista y
> *fail-closed* y sin evaluación descontrolada. Profundidad 4, 32 slots por
> definición y 128 piezas derivadas por instancia son límites propuestos
> configurables pendientes de validación (BIM-0/BIM-6), no decisiones
> definitivas. Se conservan la composición DAG, el control transaccional del
> núcleo BIM, la seguridad offline y el versionado; sin implementación.
> **D10 aprobada (sesión única y vistas desacopladas, 2026-12-22):** alternativa
> 1 — arquitectura preparada para edición 2D/3D y crecimiento BIM frente a
> ampliar los monolitos actuales o reescribir todo el editor: un único documento
> BIM espacial 3D es la fuente de verdad (sin modelos geométricos editables
> independientes 2D/3D); ambas vistas editables (planta y 3D crean/modifican los
> mismos elementos BIM, con edición 3D directa); edición bidireccional sobre los
> mismos identificadores, parámetros, relaciones y geometría; comandos comunes
> y validaciones del núcleo BIM sin modificar directamente la topología
> constructiva; estados de vista desacoplados (cámara, selección, herramientas y
> configuración visual propios sin duplicar el modelo); coherencia transaccional
> (sesión única, escritor serializado, comandos/transacciones, `ChangeSet`,
> Undo/Redo, previsualizaciones temporales, derivaciones identificadas por
> revisión y descarte de resultados obsoletos); y migración gradual (BIM-2
> sesión documental + edición 2D; BIM-4 edición 3D; editor legado opcional y temporal, sin puerta de paridad BIM-2; sin reescritura completa). Sin
> implementación. **Detalles técnicos propuestos (no aprobados):** APIs/clases,
> `ChangeSet`/historial, cola/concurrencia, caché/derivación, estados de vista,
> migración incremental y pruebas. Decisión arquitectónica: no declara
> funcionalidades implementadas ni autoriza código, dependencias o Gradle.
> **Especificación gráfica arquitectónica 2D** actualizada en
> `docs/ARCHITECTURAL_GRAPHICS_SPEC.md` con el **diseño técnico de F6.5.1.1
> aprobado con T1–T7 en §8 (Etapa A)** y el de F6.5.1.2 en §9.
> **Arquitectura BIM v1.11** (solo documentación, sin implementación;
> D1/D2/D3/D4/D5/D6/D7/D8/D9/D10 aprobadas y D11 pendiente con propuesta
> precisada el 2026-12-22 sin aprobación expresa; detalles técnicos de
> D3/D4/D5/D6/D10 pendientes) en `docs/BIM_ARCHITECTURE_V1.md`.
> **Precisión D11 (propuesta pendiente):** alternativa 1 — geometría
> constructiva propia en Kotlin/JVM y JTS 1.20.0 encapsulado solo para 2D,
> `Double`, milímetros y tolerancias centralizadas; alcance arquitectónico BIM
> v1 con muros verticales, huecos, espacios, losas, pilares, cubiertas y
> escaleras paramétricas y componentes declarativos conforme a D7;
> implementación gradual BIM-3/BIM-5/BIM-6; encuentros 3D con bandas Z y
> perfiles 2D activos (L/T/cruzados/oblicuos, distintas bases/alturas,
> `baseOffsetMm`, terminaciones y huecos próximos) validados en BIM-0; sólidos
> cerrados y válidos con volumen finito positivo, identidad por IDs BIM y
> fallback diagnóstico no válido para mediciones o cálculos; límites
> geométricos precisos de espacios, losas, cubiertas y escaleras (sin «básico»
> ambiguo); sin `SolidKernel` abstracto, OCCT/Manifold ni dependencias nativas
> en v1; excluidos B-rep general, booleanas 3D generales, malla libre e
> interoperabilidad IFC (fuera de D11). D11 sigue pendiente de aprobación
> expresa. Detalle y evidencias en `docs/PROJECT_STATUS.md`. No se reabren
> fases cerradas; D2 regula la congelación y absorción del legado sin
> modificar código/Gradle.
> Este documento no autoriza por sí mismo cambios de código, dependencias,
> commits, push, tags ni releases.
>
> **Historial de hitos (registro fechado; no es el estado vigente):** las
> entradas siguientes y las secciones fechadas (§10–§12 y estados F0–F6.2)
> conservan el registro de commits, auditorías, pruebas, decisiones y
> referencias históricas a ramas (`f1-f2-candidate`, `raw-union-candidate`,
> `f6.1-integration`) ya integradas en `main`.
>
> **Aprobación histórica (2026-12-14):** plan aprobado en su fecha con estos
> ajustes: usar `lifecycle-viewmodel-compose` solo si no hay alternativa
> compatible ya disponible (F0 usa `ViewModelProvider` + `collectAsState`, sin
> dependencia nueva); reservar `kotlinx.serialization` para persistencia futura
> sin incorporarla; círculos como geometría no topológica; cotas siempre
> derivadas con colocación y presentación manuales; selección múltiple
> aplazada; tolerancias geométricas y de interacción resueltas explícitamente.
> En su fecha, la aprobación autorizó únicamente implementar F0.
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
> 16883438926). Estado histórico de ese corte: aún no integrado en `main`;
> posteriormente integrado en `837e247` y F3 cerrada (§12.8). Los requisitos
> de una futura Release (validación física con APK Release firmado y revisión
> legal final) siguen pendientes.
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
> **Auditoría de arquitectura y navegación (2026-12-16, rama
> `raw-union-candidate`, solo lectura):** diseñada la navegación extensible de
> cinco categorías (Editar, Construir, Medir, Dibujar, Listados), barra inferior
> fija, menú contextual derecho y ocultación de chrome al seleccionar
> herramienta; arquitectura desacoplada de categorías, herramientas, estados y
> ejecución, con separación explícita entre geometría independiente y objetos
> arquitectónicos. Investigación, razonamiento y auditoría con Nemotron 3.5
> Super VL 120B A12B; síntesis con DeepSeek. **Sin implementación ni cambios
> de código; solo documentación. Ver §10.**
> **Implementación de navegación y herramientas (2026-12-17, rama
> `raw-union-candidate`):** implementadas N0/N1a/N1b en `:app` y las primitivas
> geométricas independientes `RectangleElement`/`SegmentElement` en
> `:geometry`; catálogo declarativo, barra inferior fija de cinco categorías,
> menú contextual derecho, ocultación de chrome con HUD/BackHandler,
> `EditorNavigationTest` y `GeometricPrimitiveTest`. Verificación local
> diagnóstica: `:geometry:test` (280 pruebas), `:app:testDebugUnitTest`
> (119 pruebas), `lintDebug` y `assembleDebug` correctos. Publicado en
> `a0db029` y verificado en CI oficial `49945617725` (`success`), artefacto
> `LaserPlan-debug` ID `17068270362`, APK SHA-256
> `8fe0b5124a25b200c04efb963d0b6fd32a75d4b66871bc94a53b910737e3851d`.
> Detalle en §11 y `docs/PROJECT_STATUS.md`.
> **Auditoría y corrección profesional de navegación (2026-12-17, rama
> `raw-union-candidate`):** taxonomía definitiva **Editar · Construir · Medir ·
> Dibujar · Listados**; estado inicial sin categoría ni menú; tocar categoría
> solo abre/cierra menú; Listados solo muestra contenido al seleccionar un
> listado; acciones contextuales solo en Editar y solo aplicables; corregida la
> causa raíz de opciones que no respondían a toques; pruebas de navegación,
> apertura/cierre, modalidades, planificadas y regresión actualizadas. Detalle
> en §12 y `docs/PROJECT_STATUS.md`. Publicado en `4ed66f9` y verificado en CI
> oficial `49954362029` (`success`), artefacto `LaserPlan-debug` ID `17070704930`,
> APK SHA-256 `1a0ead787634fd07d153fb8f8faa1e5dc65c9bab52ea7b72f611421bbd029066`.
> **Auditoría funcional y recuperación de herramientas (2026-12-17, rama
> `raw-union-candidate`):** corregido el bloqueo táctil común que impedía
> ejecutar gestos de todas las herramientas de lienzo; auditoría y pruebas de
> las 11 modalidades disponibles; herramientas `PLANNED` siguen «próximamente».
> Detalle en §12.4. Publicado en `1d4be08` y verificado en CI oficial
> `50079576217` (`success`), artefacto `LaserPlan-debug` ID `17130115645`,
> APK SHA-256 `76a7382891efe7b237c1e88dd4e6bb21448d66acf032cd470750624ccc779ac5`.
> **F0 de navegación y separación categoría/menú (2026-12-17, rama
> `raw-union-candidate`):** `selectedCategory` y `openMenuCategory` separados;
> Directa cierra menú, limpia temporales y conserva selección válida;
> Habitaciones oculta el menú derecho manteniendo Listados seleccionado; Salir
> cancela borradores/previews/gestos, vuelve a SELECT y cierra menú. Detalle en
> §12.5. Publicado en `ed32c40` y verificado en CI oficial `50128092390`
> (`success`), artefacto `LaserPlan-debug` ID `17152250861`, APK SHA-256
> `720d4405ba35a74dae257e3a5c73bea8ce0e760813bc8c826f23ad83aae0b7bf`.
> **F2 de relleno opcional de rectángulos y círculos (2026-12-17, rama
> `raw-union-candidate`):** `FillStyle?` puro en `:geometry` con `null` por
> defecto; render con contorno siempre y relleno solo si existe; borradores sin
> relleno; panel y edición con Undo/Redo; sin tocar paredes/RAW_UNION/topología/
> hit-testing. Detalle en §12.6. Publicado en `185cc54` y verificado en CI
> oficial `50165764050` (`success`), artefacto `LaserPlan-debug` ID `17166909134`,
> APK SHA-256 `a74e09dc571cc2b4eb7b774c45585abfde345d38a7b13c0c1db680226ecd6872`.
> **F6.0 — Auditoría y planificación CAD arquitectónica (2026-12-19, rama
> `raw-union-candidate`, solo documentación):** auditoría de solo lectura sobre
> `0f1cb95` (código verificado en CI `50480854489`, commit `42fef1c`); «F6»
> pasa a ser el programa general F6.0–F6.12 y la persistencia local pasa a
> F6.1. Aprobados: esquema versionado con migraciones y evaluación del
> mecanismo de serialización antes de depender; modelo único de proyecto con
> niveles identificados y topología independiente por nivel; exportación
> desde el modelo en **DXF** (prioritario para intercambio CAD, entidades
> editables, mm, capas, geometría y cotas), **SVG** (vectorial complementario)
> y **PDF vectorial** (documentación e impresión), nunca mediante captura del
> Canvas; BLE dentro de F6 en F6.10; capas y materiales de alcance
> arquitectónico práctico, sin BIM completo. **Sin cambios de código,
> dependencias, builds, commit ni push; en ese corte F6.1–F6.12 pendientes
> (posteriormente F6.1 y F6.2 completadas y cerradas).** Detalle y contratos
> en §F6.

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
| F6 | Programa de evolución CAD arquitectónica (F6.0–F6.12); persistencia local en F6.1 | P5 | L | F3, F4; base F5.2.3 |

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

**Criterios de aceptación (cumplidos; F0 cerrada y verificada en CI 49299871956)**
- [x] Las 125 pruebas de `:geometry` y las 40 de `:app` siguen verdes en CI.
- [x] `EditorScreen` no importa `GeometryModel` ni muta el modelo.
- [x] Crear, seleccionar, editar espesor y borrar hueco/habitación funcionan igual
      que antes, ahora vía intents.
- [x] Undo/redo básico operativo y probado.
- [x] Sin dependencias nuevas.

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

> **Resolución visual de uniones (estado histórico de ese corte):** el
> solapamiento visual L/T/cruz/oblicuas se resolvió mediante geometría derivada
> RAW_UNION y render con relleno/contorno únicos; posteriormente integrado en
> `main` (`837e247`) y F3 cerrada (§12.8), con CI oficial y validación física
> de F3.2 registradas.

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

> **Estado histórico (2026-12-15; hoy integrado en `main` `837e247`):**
> implementada y verificada en CI oficial en la rama histórica
> `f1-f2-candidate` (commit `1b66715`, base histórica previa a la integración).
> CI GitHub Actions 49507709796 (`success`): `:geometry:test`,
> `:app:testDebugUnitTest`, `lintDebug` y `assembleDebug` correctos; artefacto
> `LaserPlan-debug` ID 16863656630. Posteriormente integrada en `main`; sin tags
> ni releases. Excluidas uniones derivadas y dependencias nuevas. Detalle en
> `docs/PROJECT_STATUS.md`.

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
> la primera Release (ver `docs/RELEASE_STRATEGY.md`). **Estado histórico de
> ese corte:** aún no integrado en `main` (hoy integrado en `837e247`). F3 se
> cerró posteriormente (§12.8) sin implementar NOMINAL_SUM, ingletes/biseles,
> prioridades materiales ni encuentros 3D; los requisitos de una futura Release
> (APK Release firmado y revisión legal) siguen pendientes.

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
> `:geometry` y 103 `:app` correctas. **Estado histórico de ese corte:** F3 se
> cerró posteriormente (§12.8) y la línea quedó integrada en `main`
> (`837e247`); sin tags ni releases.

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
> derivado con superficie, perímetro y etiqueta para futuros listados y
> exportación técnica (DXF/SVG/PDF).
> En ese corte histórico la persistencia local seguía pendiente (F6.1 la
> implementó después y F6.2 añadió niveles; esquema vigente v2 en `main`).
> Verificación local diagnóstica: 276 pruebas `:geometry` y 106 `:app`;
> auditoría Nemotron **APTO** sin bloqueantes. Publicado en commit `04f2155`
> tras autorización expresa; CI oficial `49838108278` `success`; artefacto
> `LaserPlan-debug` ID `17018442562`; APK `app-debug.apk` SHA-256
> `bb2d665f7e6e18aff7a29bd9a25137769791d6b6a96469d2ef6c36913ac4c4f7`
> (13.975.669 bytes). En ese corte histórico la persistencia local F6 seguía
> pendiente (F6.1 la implementó y F6.2 añadió niveles; esquema vigente v2 en
> `main`) y F3 se cerró posteriormente (§12.8); línea hoy integrada en `main`
> (`837e247`); sin tags ni releases.

> **Actualización cierre técnico F3 (2026-12-18, rama `raw-union-candidate`,
> commit `540c1821c813fedd00590724bae4321262c70faf` sobre `add1ae9`):**
> implementados `splitWall` con migración determinista de anclas de cota,
> `reverseWall` (inversión de eje, `L - offset - ancho`, intercambio de cara y
> conservación física de huecos), integración en `:app` con casos de uso,
> intents, panel/acción contextual y Undo/Redo, y pruebas de dominio/regresión.
> Las anclas que no pueden resolverse (incluido un ancla de pared exactamente en
> el corte) se dejan sin reasignar y quedan `ORPHANED`. Verificado en CI oficial
> run `50331995242` (`success`, 6m6s, job `155261807174` "Build, tests and APK":
> `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
> `:app:assembleDebug`, `BUILD SUCCESSFUL`, `Upload debug APK`); artefacto
> `LaserPlan-debug` ID `17242863570` (API 13.659.860 bytes, digest zip
> `sha256:457b893c2f851031117cbb7d96dace6aad008cc670fe2d703e116a3a7a9932bc`);
> APK `app-debug.apk` 14.155.952 bytes, SHA-256
> `189b103d6b696c849623bc3f754d05877ff72b8a893b83d434fd8a93690c56c9`.
> integrado en `main` (`837e247`); sin tags ni releases. F3 cerrada;
> validación física de F3.2 reconocida por dirección el 2026-12-18;
> seguimiento no bloqueante: pruebas Compose UI instrumentadas
> (F5), reparación guiada de ancla huérfana y offsets en `canonicalAnchorKey`
> (F6). El commit documental posterior que registra esta evidencia no fue
> probado por la ejecución CI de `540c182`.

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

**Criterios de aceptación (cumplidos; F3 cerrada en §12.8)**
- [x] Esquinas, T y cruces se ven cerrados, sin huecos ni dobles líneas, con
      espesores iguales y distintos (golden tests).
- [x] Dividir una pared con huecos reparte correctamente o rechaza con mensaje
      claro; nunca pierde un hueco en silencio.
- [x] Invertir el eje conserva la posición física de los huecos.
- [x] Dos habitaciones adyacentes comparten pared sin duplicar geometría.
- [x] `validatePlan` rechaza los estados inválidos anteriores con pruebas.
- [x] CI verde.

---

### F4 — Acotación arquitectónica exterior (P3)

**Objetivo:** cotas profesionales, derivadas y estables, no texto decorativo.

**Base normativa (histórico de planificación; contrastada en §12.7 con ISO 129-1:2018, ISO 7519:2025 e ISO 128-2:2022)**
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

**Criterios de aceptación (cumplidos; F4 cerrada en §12.7; persistencia v2 en F6.1/F6.2)**
- [x] Las cotas son entidades seleccionables, editables y persistentes en el
      modelo (cuando F6 exista).
- [x] Una cota sigue a su ancla al mover geometría; no se desincroniza.
- [x] Generación automática de 3 cadenas exteriores en un plano rectangular y en
      L, sin duplicar medidas.
- [x] Render conforme a ISO 129-1 en los aspectos verificables (línea fina, texto
      encima, valor paralelo, una cota por medida, coma decimal).
- [x] La eliminación de un ancla produce aviso, nunca una cota falsa.
- [x] CI verde.

---

### F5 — UX móvil, accesibilidad y rendimiento (P4)

> **Estado (actualizado 2026-12-20):** F5.0, F5.1, F5.2.1, F5.2.2 y F5.2.3
> cerradas y validadas físicamente por el usuario; **F5.4 aplazada** hasta
> completar la aplicación. Quedan descartadas por decisión de producto y no son
> pendientes: la gestión avanzada del bottom sheet fuera de los dos estados de
> F5.2.3, la háptica, RTL, idiomas adicionales y las tareas de orientación.
> TalkBack no es requisito de aceptación. Las notas fechadas de esta sección
> son registro histórico de la línea ya integrada en `main` (`837e247`).

**Objetivo:** que el editor se sienta profesional en un móvil y sea usable con
una mano.

**Cambios**
- Barra inferior de herramientas (una activa), barra contextual de selección,
  barra superior con undo/redo, ajustar vista, rejilla/snap; panel de propiedades
  como bottom sheet no modal con dos estados (Principal/Completo) según F5.2.3
  (el plan inicial de tres estados colapsado/medio/expandido queda descartado).
- Lupa táctil (F5.4 aplazada), previsualizaciones fantasma, confirmación de
  acciones destructivas, estados vacíos y de error claros; el feedback háptico
  queda descartado.
- Teclado numérico propio (mm, coma, signo, incrementos) sin tapar el punto de
  edición; las tareas de orientación quedan descartadas.
- Accesibilidad: `contentDescription`, objetivos ≥ 48 dp, contraste,
  navegación por teclado físico y escalado de fuente (TalkBack no es
  requisito).
- i18n: textos a `strings.xml`; mm y coma decimal localizables.
- Rendimiento: snapshot y listas de render cacheados por revisión, dibujo sin
  asignaciones por frame, culling por bounds visibles; objetivo 60 fps con 200
  paredes y 50 huecos en dispositivo de gama media.
- Pruebas de UI: si se aprueba dependencia de test Compose (ver §7), pruebas
  JVM/Robolectric de panel, barra y estados; si no, verificación manual
  documentada + pruebas de ViewModel.

**Criterios de aceptación**
- [x] Todas las acciones accesibles con una mano en pantalla de 6" (F5.2.3
      cerrada y validada físicamente por el usuario).
- [x] Ningún objetivo interactivo < 48 dp; semántica accesible disponible
      (TalkBack no es requisito).
- [ ] 60 fps sostenidos en el escenario de 200 paredes (medición documentada):
      **F5.4 aplazada**; no hay medición Android real de FPS/frame time/jank y
      no se declara cubierta.
- [x] Sin regresiones funcionales; CI verde.

> **Estado F5 (2026-12-18, registro histórico; línea hoy integrada en `main` `837e247`):**
> - **F5.0 medición:** definido y publicado en `raw-union-candidate` (commit
>   `263cd9acdb6220496fde0af3b103d9fa682be1da`; CI oficial `50373253101`
>   `success`), sin dependencias nuevas ni medición Android real. Escenario
>   reproducible 200 paredes + 50 huecos derivado de
>   `WallJoinModelIntegrationTest.buildLargeElements` (rejilla 10×9, celdas
>   3000 mm, 111 vértices, 200 paredes, 50 huecos de 600 mm, offsets
>   300+(idx%3)*50, puerta/ventana y cara LEFT/RIGHT alternas, espesores 240 mm
>   en bordes y 120 mm interiores). La prueba JVM
>   `doscientasParedesYCincuentaHuecosConCachePorRevision` mide solo unión JTS/
>   caché (~58 ms citado), **no FPS/Compose/dispositivo**.
> - **Separación:** (A) FPS/render Compose+Android en dispositivo; (B) operaciones
>   geométricas (snap, hit-test, unión JTS, validación, refresh/commit);
>   (C) benchmark JVM existente (host/JDK 17, no FPS).
> - **Protocolo propuesto (no ejecutado):** dispositivo/emulador API 36 de gama
>   media, build Release con R8, ~1080×1920, calentamiento ≥30 s, secuencia fija
>   pan/zoom/drag/tap ≥10 s; métricas p50/p90/p99 de frame time, % jank >16,67 ms
>   y frames perdidos; umbrales propuestos p50≤12 ms, p90≤16,67 ms, p99≤25 ms,
>   jank<5%. Opciones evaluadas sin añadirse: Macrobenchmark
>   (`benchmark-macro-junit4` + `profileinstaller`), JankStats
>   (`metrics-jankstats`), Perfetto/tracing, Compose UI test/Robolectric y
>   `adb shell dumpsys gfxinfo`/FrameMetrics (sin dependencia); CI oficial
>   `.github/workflows/android-ci.yml` solo ejecuta Debug/tests/lint/APK, no
>   Release/R8 ni benchmark.
> - **F5.1 accesibilidad + i18n:** cambios implementados y publicados en `:app`
>   en el commit `263cd9acdb6220496fde0af3b103d9fa682be1da`,
>   CI oficial `50373253101` `success` (job `155405406160`, 5m58s; artefacto
>   `LaserPlan-debug` ID `17261436413`, APK `app-debug.apk` 14.351.848 bytes,
>   SHA-256
>   `63b3b68fff512a2a24796da75f17d197e8bfb3ecb413da93514eabf2417eac2f`).
>   Incluye `EditorMessage`, `EditorText`, `EditorAccessibility`,
>   `EditorKeyboard`, `EditorBottomBar`, `EditorContextMenu`,
>   `EditorDimensionRenderPolicy`, `WallJoinUiPresentation`,
>   `EditorErrorMessages`, `EditorIntent`, `EditorUiState`, `EditorViewModel`,
>   `EditHistory`, `EditorUseCases`, `EditorDimensionUseCases` y `strings.xml`
>   (418 strings + 4 plurals); `:geometry` sin modificar. Evidencia local
>   diagnóstica: `:geometry:test` 323/0, `:app:testDebugUnitTest` 221/0
>   (208 previas + 13 nuevas), `:app:lintDebug` 0 errores y 5 warnings
>   preexistentes, `:app:assembleDebug` local OK. Auditoría final Nemotron
>   **APTO** sin bloqueantes. Validación funcional física en dispositivo
>   confirmada por el usuario; no se confunde con la medición de rendimiento de
>   F5.4 (aplazada) ni con seguimientos históricos no bloqueantes. Seguimientos
>   históricos no bloqueantes de F5.1: teclado físico (incluido foco del
>   Canvas), escalado de fuente y contraste; no reabren F5.1. TalkBack no es
>   requisito de aceptación. El commit documental posterior no fue probado por
>   la ejecución CI de `263cd9a`.
> - **F5.1 corrección de regresión visual (2026-12-18, rama `raw-union-candidate`, publicado):** publicada en commit `2012e64f0452323d87451f40bb16bb06a65d31cd`; CI oficial run `50395239934` `success`; detectada en el APK oficial F5.0+F5.1 (commit `263cd9acdb6220496fde0af3b103d9fa682be1da`; CI oficial `50373253101` `success`; artefacto `LaserPlan-debug` ID `17261436413`, APK `14.351.848` bytes, SHA-256 `63b3b68fff512a2a24796da75f17d197e8bfb3ecb413da93514eabf2417eac2f`). Síntomas (reproducidos por usuario y confirmados por captura): barra inferior de categorías desplazada/centrada a media altura inferior con hueco hasta navegación del sistema; botón de rejilla resaltado en violeta pero sin cuadrícula apreciable; al seleccionar categorías no aparece menú contextual; lienzo vacío. Causa raíz comprobada: en F5.1 `EditorScreen` cambió la ranura inferior de `.height(52.dp)` a `.heightIn(min = 52.dp)` pero mantuvo `Modifier.fillMaxSize()` en `EditorBottomBar` y `ActiveToolHud`; en `Column(fillMaxSize)` el hijo no ponderado se mide contra la altura máxima de la columna, `fillMaxSize()` ocupa toda esa altura, el `Box` del Canvas `.weight(1f)` queda con altura 0, los chips de 48 dp se centran (`barTop=446.5` sobre `rootHeight=891.0` en prueba Robolectric w411dp-h891dp), el menú contextual (hijo del Box del Canvas) queda con altura 0 y `drawGrid` dibuja sobre un Canvas de altura 0. Los estados `selectedCategory`/`openMenuCategory`/`contextMenuCategory`/`isNavigationChromeVisible` eran correctos y no se modificaron; `combinedClickable`/`selectable` sí ejecutan callbacks (barra superior de rejilla cambia estado), por lo que el fallo no estaba en la lógica de navegación. Corrección mínima: en `EditorScreen.kt`, `EditorBottomBar` y `ActiveToolHud` reciben `Modifier.fillMaxWidth()` (altura wrap-content) dentro de la ranura `.heightIn(min = 52.dp)`, conservando el crecimiento por escalado de fuente; se extrajo `EditorGridRenderPolicy.lines(viewport, gridMm, gridEnabled)` (nuevo `app/.../editor/ui/EditorGridRenderPolicy.kt`) usada por `drawGrid` para conservar exactamente la semántica original (histéresis de paso mínimo 24 px, paso en mm, rango) y permitir prueba JVM de que rejilla desactivada no genera líneas y activa sí. Pruebas nuevas: `EditorF51RegressionTest.kt` (5 casos Robolectric+Compose UI: cinco categorías equidistantes/ancladas al fondo con Canvas útil; selección de cada categoría abre su menú con herramientas visibles y toggle; rejilla alterna estado visual/semántico y Canvas disponible; interacción accesible al activar herramienta de lienzo/HUD y salir; barra anclada y operativa con fontScale 1.5) y `EditorGridRenderPolicyTest.kt` (3 casos JVM de líneas de rejilla). Dependencias SOLO de test añadidas y justificadas para pruebas UI: `androidx.compose.ui:ui-test-junit4` vía Compose BOM, `org.robolectric:robolectric:4.12`, `androidx.test:core:1.7.0`, `androidx.test.ext:junit:1.3.0`; `testOptions.unitTests.isIncludeAndroidResources = true`; en Linux aarch64 `@ConscryptMode(OFF)` y `@GraphicsMode(LEGACY)` porque el runtime nativo de Robolectric no soporta Linux aarch64. Verificación local no oficial: antes de la corrección, revirtiendo temporalmente a `fillMaxSize`, `EditorF51RegressionTest` 5/5 falló (`El Canvas debe conservar altura útil; altura=0.0` ×2, `Barra inferior debe estar en la zona inferior (barTop=446.5, rootHeight=891.0)`, `Failed to inject touch input` herramienta/HUD, barra no anclada con fontScale 1.5); después de la corrección `EditorF51RegressionTest` 5/5 correcto; suite `:app:testDebugUnitTest` 229 pruebas (228 correctas + 1 fallo inicial en aserción nueva de `EditorGridRenderPolicyTest` por exigir líneas dentro de bounds cuando el algoritmo original dibuja líneas fuera de bounds que el Canvas recorta; corregida la aserción → `EditorGridRenderPolicyTest` 3/3 en ejecución dirigida); sin cambio de producción tras la suite completa. Verificación oficial CI/APK: run `50395239934` `success` (job `155483406238`, 6m8s; `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`, `BUILD SUCCESSFUL in 5m 39s`, `Upload debug APK`); artefacto `LaserPlan-debug` ID `17270802885` (API 13.704.308 bytes, digest zip `sha256:47f2ca5351b9b60c897f44e131677f5142eeeb88333b238fa22c963d4bba3fac`); APK `app-debug.apk` 14.368.232 bytes, SHA-256 `6be9c1c44b7074dc5417d9bf71153ef810befc33326ada54602d7c4e5b4fd33c`, ZIP íntegro, v2 Android Debug (certificado SHA-256 `9680d8a5783a0fc91048f0ce9c97a13e44b1688b157382e40d717aab4d263b51`). Validación funcional física en dispositivo confirmada por el usuario; no se confunde con la medición de rendimiento de F5.4 (aplazada) ni con seguimientos históricos no bloqueantes.
> - **Verificación funcional en Android (validación física confirmada por el usuario; no confundir con la medición de rendimiento de F5.4 (aplazada) ni con seguimientos históricos):** se descargó el artefacto `LaserPlan-debug` ID `17270802885` de CI oficial run `50395239934` (https://github.com/oeljulio/LaserPlan/actions/runs/50395239934/artifacts/17270802885; APK 14.368.232 bytes, SHA-256 `6be9c1c44b7074dc5417d9bf71153ef810befc33326ada54602d7c4e5b4fd33c`), instalar con `adb install -r app-debug.apk`, abrir en Android 15/HONOR y comprobar: (1) barra inferior anclada al pie con las 5 categorías equidistantes y sin hueco hasta la navegación del sistema; (2) al tocar cada categoría se abre/cierra su menú contextual y se ven las herramientas/modalidades de ese menú; (3) alternar rejilla comprobando que el icono/estado cambia y que aparecen líneas reales en el lienzo (rejilla desactivada = sin líneas); (4) activar una herramienta de lienzo y salir por el HUD/Atrás, verificando interacción accesible; (5) semántica accesible `Role.Tab`/`selected` y descripción de herramienta activa disponible (TalkBack no es requisito); (6) fontScale grande (1.5×) mantiene la barra anclada y el Canvas útil; (7) rotación de pantalla conserva la barra anclada y el viewport. La compilación local no es evidencia oficial; la verificación oficial del APK por CI ya está hecha (run `50395239934` `success`) y la validación funcional física en dispositivo fue confirmada por el usuario (sin confundirla con la medición de rendimiento de F5.4 (aplazada) ni con seguimientos históricos). El APK local diagnóstico de esta corrección (no publicado, no oficial) quedó en `app/build/outputs/apk/debug/app-debug.apk` (14.368.232 bytes, SHA-256 `f8140310238e9e13c382d456b0545cc34bbe2f5008c86a167c3fcda8c50e05ce`). Auditoría independiente final previa al commit (Nemotron 3.5 Super VL 120B): **APTO** sin bloqueantes.
> - **F5.0 optimización de rendimiento (2026-12-19, rama `raw-union-candidate`, publicado):** publicada en commit `8a31feda04c343ac1bd2afc4c2fc5cd23714d7ce` (base `9cee7ff`); integrado posteriormente en `main` (`837e247`); sin tags ni releases. Auditoría y optimizaciones locales sin dependencias nuevas, benchmarks ni generadores: índice lazy y caché de frontera por pared en `WallJoinGeometry`; `HitTester` con sobrecargas por snapshot y una captura por golpe; `SnapEngine` con mejor candidato sin lista, intersecciones restringidas a paredes cercanas con epsilon, `WallFace.entries`, normal reutilizada y exclusión opcional de IDs; `DimensionAnchorSnapper` sin ordenaciones redundantes; `EditorViewModel.currentElements` reutiliza `planSnapshot` si coincide la revisión del modelo (fallback a `model.snapshot()` ante mutación externa) y precomputa exclusiones de arrastre; `EditorScreen` cachea por snapshot orden/resoluciones de cotas y previsualizaciones, acota `remember`, `TopBar` con parámetros primitivos, bucles de dibujo sin filtros intermedios, `visibleWorldBounds()` fuera de bucles, `rememberTextMeasurer(cacheSize=256)` y `drawText` de habitación con layout medido; `ToolCategory.entries`. Pruebas locales diagnósticas (no oficiales): `:geometry:test` 330/0 y `:app:testDebugUnitTest` 231/0; nuevas regresiones en `WallJoinGeometryLookupTest`, `HitTesterSnapshotTest`, `SnapEngineTest`, `DimensionAnchorSnapperTest`, `EditorF2Test` y `EditorDimensionRenderPolicyTest`. Verificación oficial CI/APK: run `50417964297` `success` (job `155560778924`, 5m12s; `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`, `BUILD SUCCESSFUL in 4m 49s`, `Upload debug APK`); artefacto `LaserPlan-debug` ID `17279199590` (API 13.705.590 bytes, digest zip `sha256:1112a0f248acbef23f027332280176addb76564b55c75e6718e674dd07381da8`); APK `app-debug.apk` 14.368.232 bytes, SHA-256 `351ef4fbf4cf933a86a731edd3476b4fd42bcbc4168bb886cec90da32945bace`, ZIP íntegro y v2 Android Debug (certificado SHA-256 `44ace335bb6f6a64782666fa2ff2a27f7722874cf3146565e18b025d33f8d0af`). El commit documental posterior que registra esta evidencia no fue probado por la ejecución CI de `8a31fed`. Validación funcional física en dispositivo confirmada por el usuario; F5.0 cerrada. La medición Android real de FPS/frame time/jank corresponde a **F5.4, aplazada**, y no se declara cubierta. Auditoría independiente Nemotron 3.5 Super VL 120B: **APTO** sin bloqueantes.
> - **F5.2.1 y F5.2.2 (2026-12-19, `raw-union-candidate`, publicados):**
>   implementados y publicados en commit `41625959de61c43467ae2e5d53fe0726548b7edc` (base `b00bf89`) sin tocar
>   `main`; CI oficial run `50472455910` `success` (job `155736402627`, 5m2s;
>   `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
>   `:app:assembleDebug`, `BUILD SUCCESSFUL in 4m 35s`, `Upload debug APK`);
>   artefacto `LaserPlan-debug` ID `17303289722` (API 13.708.439 bytes, digest zip
>   `sha256:7125b23db1c41358cb069ea476a32de10a43d71369a8711865f6f4b8b8fa10`); APK `app-debug.apk` 14.369.072 bytes, SHA-256
>   `317ac398deda30c156fc6d3a24a70582d61c0b7c7342528f23dac630688991ec`, `unzip -t` correcto, V2 Android Debug (certificado SHA-256
>   `29864bfa1ec56813cfd1bb2088d917d74f67fb5c379a1f9b0174c143240b5a2f`), 4 assets `assets/third_party/` presentes. F5.2.1 añade
>   `AngularConstraint` puro en `:geometry` con los 8 incrementos de 45°,
>   separa ORTO de `SnapEngine`, compone ORTO+SNAP preservando snaps explícitos
>   a referencias, añade el botón ORTO `∠` junto a GRID en la barra superior con
>   estados independientes y lo aplica a dibujo interactivo y arrastre de
>   vértices (sin redondear entrada numérica explícita ni afectar offsets
>   escalares de cotas). F5.2.2 centraliza `EditorPanelPolicy`/`EditorPanelKind`
>   para un único panel visible, oculta propiedades durante herramientas
>   activas, borradores, arrastres de vértice/cota, previsualizaciones y
>   creación de habitaciones, y conserva/restaura la selección al entrar y
>   salir de herramientas. Pruebas nuevas: `AngularConstraintTest` (6),
>   `EditorF521OrthoTest` (16), `EditorF521OrthoUiTest` (1),
>   `EditorPanelPolicyTest` (9), `EditorF522PanelVisibilityTest` (7) y ajuste de
>   `DrawingF1Test`. Verificación local diagnóstica no oficial: suites
>   `:geometry:test` 336/336 y `:app:testDebugUnitTest` 264/264 correctas,
>   `:app:lintDebug` y `:app:assembleDebug` locales correctos (APK local no
>   publicado). Publicados en CI oficial run `50472455910` `success` con APK
>   verificado (ver estado F5.2.1/F5.2.2 y `docs/PROJECT_STATUS.md`);
>   validación física en dispositivo confirmada por el usuario (2026-12-19).
> - **F5.2.3 (2026-12-19, `raw-union-candidate`, publicado, cerrado y validado
>   físicamente):** implementado y publicado en commit
>   `42fef1c2cd3cf44247b361a3e854a51de9a9c563` sobre `ee8b8a3`; CI oficial
>   run `50480854489` `success`, artefacto `LaserPlan-debug` ID `17307570611` y
>   APK verificado (SHA-256
>   `02b436fb17600e864f58f4e2c078a92e88a54996f40399a859dbc95dc10ae4ba`).
>   Panel de propiedades
>   como bottom sheet no modal propio con exactamente dos estados
>   (Principal/Completo) mediante `EditorPropertySheetPolicy` pura, control
>   segmentado accesible y gesto vertical (umbral 24 dp); contenido real por
>   entidad (pared, hueco puerta/ventana/paso, habitación, círculo, rectángulo,
>   línea, cota, vértice), sin controles ficticios y con transacciones,
>   validación y Undo/Redo conservados; alto máximo 42 % del alto útil (tope
>   340 dp) con scroll y sin solapamientos con HUD/borradores/mensajes/teclado;
>   F5.2.2 intacto. SNAP `🧲` añadido junto a ORTO `∠` en la barra superior
>   (GRID/ORTO/SNAP independientes; SNAP alterna candidatos geométricos de
>   `SnapEngine` pasando plano vacío sin modificarlo; GRID mantiene rejilla y
>   fallback; ORTO aplica `AngularConstraint` después; barra con scroll
>   horizontal en anchos estrechos). Pruebas nuevas: `EditorPropertySheetPolicyTest`
>   (9), `EditorF523PrecisionControlsTest` (6) y
>   `EditorF523PropertySheetUiTest` (4 Compose/Robolectric). Verificación local
>   diagnóstica no oficial: `:app:testDebugUnitTest` 283/283 (264 previas + 19
>   nuevas), `:app:lintDebug` 0 errores y 4 avisos preexistentes; sin
>   `:geometry:test` ni APK local en esta sesión. Auditoría independiente
>   Nemotron 3.5 Super VL 120B: **APTO con observaciones no bloqueantes**
>   (sheet propio documentado, emoji SNAP a validar en dispositivo,
>   `WALL_START_POSITION` funcional existente). CI oficial `50480854489`
>   `success` y APK verificado; validación física en dispositivo confirmada por
>   el usuario (2026-12-19; funcionamiento completo, incluidos SNAP `🧲`,
>   gesto/scroll, teclado/IME y escalado de fuente; TalkBack no es requisito).
>   F5.2.3 cerrada y validada. El commit documental posterior que registra esta
>   evidencia no fue probado por la ejecución CI de `42fef1c`.
> - **Estado de cierre:** F5.0, F5.1, F5.2.1, F5.2.2 y F5.2.3 están
>   cerradas y con validación física confirmada por el usuario (F5.2.3 en CI
>   `50480854489`). La medición Android de FPS/frame time/jank y el resto de
>   F5.4 permanecen **aplazados**; las funcionalidades descartadas (gestión
>   avanzada del sheet fuera de dos estados, háptica, RTL, idiomas adicionales
>   y tareas de orientación) no son pendientes ni se reintroducen. Línea
>   integrada en `main` (`837e247`); sin tags ni releases.

---

### F6 — Programa de evolución CAD arquitectónica (F6.0–F6.12)

> **Nomenclatura (aprobada 2026-12-19):** «F6» pasa a ser el programa general
> de evolución hacia un editor CAD arquitectónico 2D profesional. La
> persistencia local y el ciclo de proyecto, antes denominados «F6», pasan a
> ser **F6.1**. Las referencias históricas a «F6» como persistencia en
> secciones anteriores o en el historial de `PROJECT_STATUS.md` se conservan
> como registro y equivalen a F6.1.
>
> **Estado (actualizado 2026-12-22):** F6.0 completada y cerrada
> (documentación integrada en `8f4d7f5`); **F6.1 y F6.2 completadas,
> publicadas en `main`, verificadas por CI oficial y validadas físicamente por
> el usuario**; **F6.3 completada, publicada en `main` (`28f6442`), verificada
> por CI oficial y validada físicamente por el usuario (cerrada); F6.4
> completada, publicada en `main` (`16dbec5`), verificada por CI oficial, APK
> Debug verificado y validada físicamente por el usuario (cerrada); F6.5.1.1
> completada y cerrada**: publicada en `main` (`bc46f4d`), verificada por CI
> oficial (run `50859480057`, APK `LaserPlan-debug` ID `17463114597`) y
> validada físicamente por el usuario; **F6.5.1.2 completada y cerrada**:
> publicación en `main` (`b7d7526`, documental `69ee2bf`, puertas batientes
> configurables, esquema v5), auditada APTO por Nemotron con observaciones
> menores no bloqueantes, verificada por CI oficial (run `50915316938`, APK
> `LaserPlan-debug` ID `17488655167`) y validada físicamente por el usuario
> (constancia registrada 2026-12-22). **D2 aprobada (congelar y absorber):**
> F6.5 queda parcialmente completada (F6.5.1.1/F6.5.1.2 cerradas y no
> reabiertas; resto no implementado/congelado); se detienen nuevas
> funcionalidades del modelo heredado; F6.6–F6.9 se absorben en BIM-5 y
> F6.10–F6.12 en BIM-7 con dependencias granulares; el editor actual se mantiene
> hasta superar la puerta de paridad BIM-2. **D3 aprobada (formato BIM nativo
> propio desde cero, sin migración ni compatibilidad legacy, persistencia offline
> atómica con recuperación/backups/integridad, objetos paramétricos/parámetros/
> relaciones/versiones persistentes y geometría derivada reconstruible; futura
> importación legacy independiente; detalles técnicos internos propuestos y no
> aprobados).** **D4 aprobada y publicada (posición vertical de huecos
> nativos):** `sillHeightMm` relativo a la base real del muro `zBase`
> incluyendo `baseOffsetMm`; puertas y pasos `Defined(0)`; ventanas con
> alféizar explícito; datos antiguos `UNSET`; el núcleo BIM valida límites y
> compatibilidad y, según el tipo de modificación, rechaza la operación o emite
> un diagnóstico; conservación de posición relativa y revalidación al cambiar el
> muro; sin modificaciones geométricas silenciosas; detalles de implementación
> propuestos y no aprobados (incluido el criterio concreto de rechazo o
> diagnóstico y el tratamiento/representación 3D de huecos antiguos `UNSET`).
> **D5 aprobada (extensión vertical de espacios):** `LevelHeight` derivada de la
> altura del nivel sin persistir una altura artificial; `Unconnected(heightMm)`
> opcional; independencia vertical entre muros y espacios; diagnósticos no
> bloqueantes; ausencia de ajustes geométricos automáticos; detalles técnicos
> propuestos y no aprobados (plano base/fórmulas, diagnósticos concretos,
> invalidez dura, volumen/convenciones, UI/listados y pruebas).
> **D6 aprobada (separación de primitivas gráficas 2D):** separación de
> elementos BIM mediante persistencia diferenciada; edición 2D; sin sólidos
> 3D, sin modificar topología y sin conversión automática a elementos BIM;
> detalles técnicos propuestos y no aprobados (tipo/campos/DTO/serialización,
> estilos/capas, UI/leyenda/listados/exportación, mapeo legacy futuro y
> pruebas).
> **D10 aprobada (sesión única y vistas desacopladas):** alternativa 1;
> modelo central único sin modelos editables independientes 2D/3D; ambas vistas
> editables y edición bidireccional; comandos comunes y validaciones del núcleo
> BIM; estados de vista desacoplados sin duplicar el modelo; coherencia
> transaccional (`ChangeSet`, Undo/Redo, previsualizaciones, derivaciones por
> revisión y descarte de obsoletos); migración gradual BIM-2 (2D)/BIM-4 (3D) y
> puerta de paridad BIM-2 sin reescritura completa; detalles técnicos
> propuestos y no aprobados (APIs/clases, `ChangeSet`/historial,
> cola/concurrencia, caché/derivación, estados de vista, migración incremental
> y pruebas).
> **Especificación gráfica arquitectónica 2D** actualizada en
> `docs/ARCHITECTURAL_GRAPHICS_SPEC.md` con el diseño técnico de F6.5.1.1 en §8
> (T1–T7) y F6.5.1.2 en §9. Base verificada antes de esta corrección documental
> de v1.11: `main` = `508bc3c1b9d566cfaed34f4d2557d642423c3e09` (precisión D7
> publicada sin workflows ni APK; implementación F6.5.1.2 `b7d7526`;
> implementación F6.5.1.1 `bc46f4ddca1ccc664cbf8cffe0941d816b510899`);
> evidencia vigente en `docs/PROJECT_STATUS.md`; arquitectura BIM v1.11 en
> `docs/BIM_ARCHITECTURE_V1.md`. Las referencias a `raw-union-candidate`,
> `f6.1-integration` y commits de la línea histórica corresponden a la línea ya
> integrada en `main`. Base histórica auditada: código verificado en CI oficial
> `50480854489` (commit `42fef1c`, APK `LaserPlan-debug` ID `17307570611`) y
> documentación en `0f1cb95`. F5.2.3 está cerrada y validada físicamente por el
> usuario (2026-12-19); F5.4 queda aplazada hasta completar la aplicación y no
> forma parte de F6.

#### F6.2 — Niveles identificados y topología independiente (completada, integrada en `main`, cerrada y validada físicamente)

> **Estado:** completada y cerrada; integrada en `main` (`837e247`) tras su
> publicación histórica (código `e646b26`, base `93d3bca`; CI histórica run
> `50552154843` `success`, APK `LaserPlan-debug` ID `17335134847` verificado).
> Evidencia CI oficial vigente de `main`: run `50556242401` `success`, job
> `155996178757`, artefacto `LaserPlan-debug` ID `17337168252` (detalle en
> `docs/PROJECT_STATUS.md`); **validación física Android confirmada por el
> usuario; F6.2 cerrada.** Sin tags ni releases. Añade `LevelId`/`LevelElement`
> en `:geometry` (catálogo transaccional con ID estable, nombre, elevación mm,
> altura y orden), `levelId` en toda entidad, validación topológica y
> numeración por nivel, rechazo de referencias cruzadas y `WorkingPlan`
> aislado por nivel. Esquema de persistencia v2 con `levels[]` y `levelId`,
> migración real v1→v2 al nivel por defecto y compatibilidad de sobrecargas;
> `ProjectRepository`, autosave, recuperación y `LoadedPlan` conservan
> niveles; `EditHistory` incorpora `LevelDelta` (Undo/Redo de niveles).
> `EditorViewModel`/`EditorUiState` filtran render, hit-test, snapping,
> cotas, listados y RAW_UNION por nivel activo y añaden selector y gestor de
> niveles en UI. Pruebas nuevas: `LevelIsolationTest` (8), migración/
> multinivel en `PlanPersistenceLevelsTest` (5), `LevelEditorTest` (6),
> `LevelProjectPersistenceTest` (4) y `LevelUiTest` (1). Verificación local
> no oficial con Gradle offline: `:geometry:test` **362/362**, `:app:testDebugUnitTest`
> **371/371** (307 no-UI + 64 UI/Robolectric), `:app:lintDebug` sin errores y
> `:app:assembleDebug` correcto. Auditoría independiente Nemotron: **APTO con
> observaciones** (sin bloqueantes ni graves); se aplicaron las observaciones
> de filtrado por nivel en revisión desincronizada, alcance por nivel de cotas
> exteriores, duplicados de cota por nivel, prueba directa de repositorio con
> niveles y documentación de compatibilidad. Sin escaleras ni 3D. Evidencia
> oficial: CI `50552154843` `success` (job `155983443152`, `BUILD SUCCESSFUL
> in 7m 58s`), artefacto `LaserPlan-debug` ID `17335134847` (13.954.447 bytes,
> digest ZIP `sha256:6031d6f99750d6294ef6c1a89e39026051f824702756e4f8168567ba3deb3cb9`),
> APK `app-debug.apk` 14.651.354 bytes, SHA-256
> `75613fabc46de95016ab0efc5a8b415927655ab8e95988da84f0c0693458dd91`,
> firma V2 Android Debug, `unzip -t` correcto. El commit documental posterior
> que registra esta evidencia no fue probado por la ejecución CI de `e646b26`;
> el código verificado permanece en `e646b26`.

#### F6.4 — Edición CAD: selección múltiple, transformar y modificar (cerrada y validada físicamente)

> **Estado (2026-12-20):** completada y cerrada; publicada en `main` en el
> commit `16dbec5479400982aacf12418a12bd31c036b410`, sin tags ni releases. CI
> oficial run **`50679102587`** `success` (job `156380406603` "Build, tests
> and APK", 5m23s, `BUILD SUCCESSFUL in 4m 37s`; `:geometry:test`,
> `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`); artefacto
> `LaserPlan-debug` ID **`17387054014`** (14.156.395 bytes, digest
> `sha256:d88be5b1fe594b8171af485305b3afbf57ff3fac38cc6e431488ef7786298e02`,
> expira 2027-01-03T21:04:15Z); APK `app-debug.apk` 14.893.230 bytes SHA-256
> `c5357da66f8f8e1d94511fb64771e3a1df3fe93e8eed8668f82dea5061ea1a2e`, firma
> V2 Android Debug, `unzip -t` correcto. Auditoría final DeepSeek + Nemotron:
> **APTO** sin bloqueantes. **Validación física del usuario confirmada
> (2026-12-20); F6.4 cerrada.** **Contrato:** `Selection.Multiple(ids)` y
> submodo `SELECT_MULTIPLE`; `CadTransformPlan` con mover/copiar/girar/simetría
> y cierre determinista de dependencias; `CadModifyPlan` con
> recortar/alargar/desfase de paredes y segmentos; transacción validada y un
> paso Undo/Redo por operación; `RectangleElement` solo admite transformaciones
> axis-aligned representables (las demás se rechazan atómicamente); sin
> primitivas avanzadas, sin persistencia v4, sin borrado múltiple, sin lazo y
> sin auto-resolución de intersecciones. Pruebas locales diagnósticas previas
> (no oficiales): `:geometry:test` 389/389 y
> `:app:testDebugUnitTest` 387/387. El commit documental posterior `91f179f`
> no fue probado por la ejecución CI de `16dbec5` (sí por la suya propia,
> run `50680064002` `success`). Detalle en `docs/PROJECT_STATUS.md`.

#### Diseño técnico F6.5.1.1 — Etapa A aprobada (implementación local posterior 2026-12-21)

> **Estado (2026-12-20; actualizado 2026-12-21):** `docs/ARCHITECTURAL_GRAPHICS_SPEC.md`
> contiene el diseño técnico de F6.5.1.1 en §8 (Etapa A), **aprobado con
> T1–T7** sobre las decisiones D-B1/D-L1/D-H1/D-H2/D-E1/D-V1 y las
> observaciones P0/P1. En aquel trabajo documental no se modificó código,
> pruebas, Gradle ni contratos geométricos; posteriormente el usuario autorizó
> la **implementación T1–T7** descrita en la subsección anterior, publicada en
> `main` (`bc46f4d`), verificada por CI oficial y validada físicamente por el
> usuario (F6.5.1.1 cerrada).
>
> **Contrato técnico aprobado (§8):**
> - **T1 — Tokens/estilos:** valores dp/sp/paper concretos, `ScreenMetrics`
>   (densidad/fontScale), zoom independiente de tokens, geometría ligada a
>   `Viewport`, precedencia D-L1, materiales/tramas y estados, sin LOD.
> - **T2 — D-H1 y compatibilidad:** conflicto de huecos de misma pared/nivel
>   cuando la separación entre intervalos `<= JOIN_BOUNDARY_MATCH_MM` (1e-4 mm);
>   rechazo atómico sin unión booleana; rechazo en carga de proyectos
>   conflictivos con `PlanValidationException`.
> - **T3 — Persistencia v4:** esquema v4 mínimo con `frameDepthMm: Double?` y
>   migración v3→v4 con `null` para ventanas existentes; sin campos de puerta.
> - **T4 — Recorte derivado:** `WallCutGeometry` en `:geometry` puro con
>   huella compartida, cobertura completa `JOIN_OPENING_COVERAGE_EPSILON`, sin
>   recorte parcial, diferencia pared–huella, slivers
>   (`JOIN_BOUNDARY_MATCH_MM`, `CUTOUT_SLIVER_AREA_MM2=1e-4`), jambas/extremos,
>   diagnósticos, fallback determinista, frontera atribuida, selección/hit-test
>   y vacío con máscara + rejilla coherente.
> - **T5 — Estilo:** `GraphicStyleResolver` puro en `:app`, clamp 0,75–4 dp;
>   **sin migrar cotas F4 ni primitivas genéricas** en F6.5.1.1.
> - **T6 — Ventanas:** nuevas con marco válido explícito y UI de
>   creación/edición; existentes sin marco conservan símbolo simplificado.
> - **T7 — Alcance/nomenclatura:** mantener alcance y `F6.5.1.1` de §8.1.
> - **D-B1/D-V1:** puerta `DOOR`/`PASSAGE` determinista `START`/`LEFT` sin
>   parámetros/migración de puerta; ventana legacy simplificada.
>
> **Criterios y pruebas:** aceptación en §8.9; matriz JVM/Compose/Robolectric
> y CI/APK en §8.11; riesgos residuales en §8.12. Implementación local y
> pendientes de cierre en la subsección anterior.

#### F6.5.1.1 — Implementación y publicación T1–T7 (2026-12-21; cerrada y validada físicamente)

> **Estado (2026-12-21):** T1–T7 implementados, corregidos tras auditoría NO
> APTO (B-1 frontera visible recortada sin interfaces internas entre
> propietarios, I-1 relleno fallback `NON_ZERO`, I-2 prueba del diálogo Compose
> real de ventana y seguimientos) y publicados en `main` en el commit
> `bc46f4ddca1ccc664cbf8cffe0941d816b510899` (commit documental `cec2521`).
> **Sin merge, tag, release, ramas ni worktrees nuevos; sin dependencias ni
> módulos nuevos.** Verificado en CI oficial (run `50859480057`, job
> `156977188611`, `success`, APK `LaserPlan-debug` ID `17463114597`
> verificado) y **validado físicamente por el usuario; F6.5.1.1 cerrada**.
>
> **Implementación comprobada en código local:**
> - **T1/T5:** `:app/editor/graphics` puro (`ScreenMetrics`, roles/tokens/
>   paleta, `GraphicStyleResolver`, `ArchitecturalDrawOrder`), dp/sp/papel sin
>   LOD, saneado de métricas, precedencia D-L1/clamp genérico, materiales/
>   tramas/alpha, estados overlay no imprimibles; Canvas integrado para
>   rejilla, habitaciones, pared/recorte, símbolos, etiquetas, grips,
>   selección/preview/fallback; **cotas F4 y primitivas genéricas sin migrar**;
>   `EditorUiState.fontScale` no persistido.
> - **T2/D-H1:** `OpeningValidation` en `:geometry` con tolerancia
>   `<= 1e-4 mm`, sin unión booleana, rechazo atómico en `addOpening` y
>   `validatePlan` y rechazo de proyectos v1–v4 conflictivos en carga; error
>   localizado `error_overlapping_openings`.
> - **T3:** esquema v4 con `frameDepthMm: Double?` en dominio/DTO, migración
>   v3→v4 con `null` para huecos existentes, cadena v1→v4, validación estricta
>   y round-trip; sin campos de puerta.
> - **T4:** `WallCutGeometry`/`WallCutResolver`/`WallCutCache`, huella
>   compartida, cobertura completa, diferencia secuencial pared–huella en JTS
>   encapsulado, slivers, jambas deduplicadas, diagnósticos CUTOUT_*, fallback
>   determinista, **frontera visible de la unión recortada en
>   `boundaryLoops` con `wallIds` (exteriores y agujeros, sin interfaces
>   internas entre regiones propietarias)** usada de forma única por render,
>   selección, resaltado y referencias; fallback con relleno `NON_ZERO`;
>   precondicionado de visibilidad efectiva por capa del resolver puro
>   documentado y probado; caché por revisión/ámbito y contención sostenida;
>   hit/selección sobre frontera recortada, orden de dibujo, máscara de vacío y
>   rejilla dentro del vacío, D-H2 coherente.
> - **T6/D-B1/D-V1:** símbolos puros (`OpeningSymbolResolver`), puerta
>   START/LEFT independiente de `referenceFace`, `PASSAGE` limpio, ventana
>   legacy simplificada, ventana nueva con diálogo y validación de marco
>   explícito, edición de marco en propiedades, rechazo de espesor incompatible
>   y conservación en transformaciones.
> - **T7:** sin ampliar alcance a otras fases de F6.5 ni a exportación,
>   listados, puertas editables, suelos/cubiertas/pilares/escaleras, tema
>   oscuro, 3D o preferencias.
>
> **Pruebas locales diagnósticas y evidencia CI oficial:** nuevos tests JVM en
> `:geometry` (`OpeningValidationTest`, `OpeningSymbolGeometryTest`,
> `WallCutGeometryTest`, `PlanPersistenceV4Test`) y en `:app`
> (`GraphicsStyleResolverTest`, `WallFillPolicyTest`, `EditorF6511Test`,
> `F6511ProjectPersistenceTest`, `EditorF6511UiTest`), además de adaptar
> pruebas previas al contrato D-H1/v4/T6 y añadir regresiones B-1/I-1/I-2
> (frontera visible en L/T/cruz/oblicuas con y sin huecos y anillo con
> agujero, `CUTOUT_FAILED`, precondicionado de capa, contención de caché,
> rendimiento 200+50, relleno fallback L/T y diálogo real de ventana).
> Resultados locales diagnósticos: `:geometry:test` 432/432,
> `:app:testDebugUnitTest` 415/415, `:app:lintDebug` sin errores (11
> advertencias preexistentes) y `:app:assembleDebug` correcto con APK Debug
> local; **no son evidencia oficial de CI**. **CI oficial (2026-12-21):**
> commit `bc46f4ddca1ccc664cbf8cffe0941d816b510899`, run `50859480057`
> `success`, job `156977188611` "Build, tests and APK" (6m22s):
> `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
> `:app:assembleDebug` (`BUILD SUCCESSFUL in 5m 29s`), pasos
> `Run unit tests, lint and build debug APK` y `Upload debug APK` en
> `success`. Artefacto `LaserPlan-debug` ID `17463114597`, ZIP 14.235.736
> bytes, SHA-256 `0480a00a177e9a211050e87f11206d3ed76d3314f2216d22016e34c18aaf652e`,
> expira 2027-01-04T17:41:53Z; APK `app-debug.apk` 14.978.893 bytes, SHA-256
> `2b144e281fc4e8d286b9ccbf29f6ebc4beb6e4e8ef956d77d6edf8b7f67a56b3`, firma
> Android Debug v2 (certificado SHA-256
> `85eef5d031f5a269bcc8a6f3ff8d8d5196bed4c710ef19201d67d9e125035b50`), 4
> assets `assets/third_party/`. Detalle en `docs/PROJECT_STATUS.md`.
> Auditoría independiente Nemotron: hallazgo HB-1 corregido; auditoría final
> posterior **NO APTO** por B-1/I-1/I-2, corregidos con pruebas; reauditoría
> posterior sin bloqueantes ni importantes de código y M-1 menor (pared vacía)
> corregido con prueba; auditoría final del diff antes de publicar **APTO
> estático** con observaciones menores no bloqueantes. **Validación física del
> usuario confirmada; F6.5.1.1 cerrada.** El commit documental `cec2521` no está
> probado por la ejecución CI de `bc46f4d`.

#### F6.5.1.2 — Puertas batientes configurables (2026-12-21/22; cerrada y validada físicamente)

> **Estado (2026-12-22):** **completada y cerrada**. Implementación publicada
> en `main` en el commit `b7d75260e0bb8586e6f5c51a72dd5587cfdad497`, sobre la
> base `cec2521`; commit documental de auditoría
> `69ee2bf52af0a3dc8e4eacc56990e10447cfc655`; sin merge, tag, release, ramas ni
> worktrees nuevos. Auditada como **APTO** para publicar con observaciones
> menores no bloqueantes; verificada por CI oficial (run `50915316938`, job
> `157170151331`, `success`; artefacto `LaserPlan-debug` ID `17488655167`,
> 14.250.281 bytes, digest
> `sha256:4ec4624b2905b970e01e5dd5ce13860154c75f681b3ba84152374acae842b66a`,
> creado 2026-12-21T22:37:49Z, expira 2027-01-04T22:37:48Z; metadatos
> verificados por API, sin descargar/descomprimir el APK en la actualización
> documental v1.1) y **validada físicamente por el usuario** (constancia
> registrada 2026-12-22). El commit documental `69ee2bf` también tiene CI verde
> (run `50916402529`, job `157173823130`, artefacto ID `17488316178`).
>
> **Contrato aprobado e implementado:**
> - `DoorConfig(hinge: DoorHinge {START, END}, swing: DoorSwing {LEFT, RIGHT})`
>   en `WallOpeningElement`, obligatorio en `DOOR` y prohibido (`null`) en
>   `WINDOW`/`PASSAGE`. Puertas nuevas por defecto `START/LEFT`
>   (`DoorConfig.DEFAULT`), reproduciendo exactamente el símbolo previo.
> - Semántica local: eje inicio→fin; `LEFT` = normal izquierda; pivote en la
>   cara de pared del lado de giro sobre la jamba de bisagra; hoja cerrada hacia
>   la jamba opuesta; hoja abierta perpendicular; arco de cuarto de círculo de
>   radio `widthMm`. `referenceFace`/`FlipOpeningFace` no alteran el símbolo.
> - `reverseWall` intercambia bisagra y giro; la simetría de pared conserva la
>   bisagra e invierte el giro; mover, girar, copiar, dividir, recortar y
>   alargar conservan configuración y posición física. RAW_UNION,
>   `WallCutGeometry`, recortes y cotas no se modifican.
> - Persistencia v5: `OpeningDto.doorHinge`/`doorSwing` nullables;
>   `CURRENT_SCHEMA_VERSION = 5`; migración v4→v5 asigna `START`/`LEFT` a
>   puertas existentes y `null` a ventanas/pasos, rechaza campos `door*` en v4
>   y mantiene estricta la cadena v1→v5.
> - App/UI: casos de uso transaccionales con Undo/Redo, intents, ViewModel,
>   controles accesibles `Role.RadioButton` de 48 dp en propiedades Completo
>   solo para puertas, strings localizados y rechazo atómico en capas
>   bloqueadas.
>
> **Pruebas locales diagnósticas (histórico, no evidencia oficial de CI):**
> `:geometry:test` **447/447**, `:app:testDebugUnitTest` **424/424**,
> `:app:lintDebug` sin errores (11 advertencias preexistentes) y
> `:app:assembleDebug` correcto (APK Debug local 15.569.813 bytes). Nuevas:
> `DoorConfigTest` (9), `PlanPersistenceV5Test` (6), `EditorF6512Test` (6),
> `EditorF6512UiTest` (1), `F6512ProjectPersistenceTest` (2).
>
> **Auditoría independiente (Nemotron 3.5 Super VL 120B, solo lectura):**
> dictamen final **APTO para publicar**, sin bloqueantes ni importantes;
> IMP-1/IMP-2/IMP-3/IMP-4 (capa bloqueada en casos de uso,
> `splitWall`/`extendWall` y `DoorConfig`, `SetOpeningFrameDepthUseCase`) se
> contrastaron con el código como falsos positivos. Observaciones menores no
> bloqueantes conservadas como deuda: mensaje de estado al pulsar la opción ya
> seleccionada; KDoc «esquema v3» obsoleto en `PlanPersistence.encode`
> (preexistente); cobertura vertical en `reverseWall`, `splitWall`/`extendWall`
> con `hinge=START`, autosave con puerta no-default y oráculo parcialmente
> correlacionado en `DoorConfigTest`.
>
> **Limitaciones/deuda:** solo puerta batiente de una hoja; doble hoja,
> corredera, plegable, vaivén, marco de puerta, etiquetas, alféizar,
> divisiones/correderas de ventana, listado de puertas/ventanas, creación de
> `PASSAGE` en UI y hit sobre hoja/arco quedan pendientes. Esquema v5 no
> legible por builds anteriores.
>
> **Cierre:** publicación, CI oficial, APK Debug verificado por metadatos y
> validación física confirmada (constancia 2026-12-22); **F6.5.1.2 cerrada**.
> Con **D2 aprobada**, F6.5 queda parcialmente completada (resto no
> implementado/congelado) y F6.6–F6.12 se absorben en BIM-5/BIM-7.

#### F6.3 — Capas y materiales (cerrada y validada físicamente)

> **Estado (2026-12-20):** completada, publicada en `main` en el commit
> `28f644220f6006528fc98fdeab3a96778cded4f2`, sin tags ni releases. CI oficial
> run **`50651701726`** `success` (job `156294505469` "Build, tests and APK",
> 6m43s, `BUILD SUCCESSFUL in 5m 52s`; `:geometry:test`,
> `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`); artefacto
> `LaserPlan-debug` ID **`17376643415`** (14.077.753 bytes, digest
> `sha256:411e6f07aaa59bb57fddaf1d5c3674b5930eef48cfea4c9efb52b4931ed861d1`,
> expira 2027-01-03T16:47:24Z); APK `app-debug.apk` 14.797.090 bytes SHA-256
> `82e7564a3de515a163f886ff5667dcd7c03e57c909b6d474a27739888b3ac398`, firma
> V2 Android Debug, `unzip -t` correcto. Verificación local diagnóstica no
> oficial previa: `:geometry:test` 374/374, `:app:testDebugUnitTest` 380/380,
> lint/assemble correctos. **Validación física Android confirmada por el
> usuario; F6.3 cerrada.**
>
> **Contrato implementado:**
> - **Capas:** `LayerId`/`LayerElement`/`LayerPlan` en `:geometry` con
>   identidad, nombre, `visible`, `locked`, `colorArgb` (32 bits),
>   `lineWidthMm` positivo y `printEnabled`; capa predeterminada determinista
>   `default`/`Capa 0` no eliminable; `layerId = null` = ausencia explícita;
>   eliminación rechazada si hay elementos referenciados. Catálogo en
>   `GeometryModel` bajo revisión y transacción atómicas.
> - **Materiales:** `MaterialId`/`MaterialElement`/`MaterialPlan` con nombre,
>   categoría, color ARGB y trama básica (`MaterialPattern`); sin materiales
>   predeterminados; `materialId` solo en `WallElement` y `WallOpeningElement`.
> - **Visibilidad/bloqueo:** `ElementStylePolicy` deriva visibilidad efectiva
>   (`elemento.visible && capa.visible`) y bloqueo por capa. Capas ocultas no
>   participan en render, hit-test, selección, snapping ni RAW_UNION (el
>   snapshot visible alimenta la unión y la caché se invalida por revisión,
>   incluyendo cambios de catálogo). Capas bloqueadas se dibujan pero no son
>   seleccionables/golpeables ni objetivo de snapping; `TransactionCandidate`
>   rechaza atómicamente cualquier alta/modificación/eliminación de elementos en
>   capa bloqueada, incluidas cascadas topológicas y huecos sobre pared bloqueada.
>   La sustitución atómica de proyecto restaura capas bloqueadas con elementos.
> - **Edición e integridad:** `ElementStylePlan` asigna capa/visibilidad/material
>   en transacción validada conservando geometría, IDs y RAW_UNION. `splitWall`,
>   `reverseWall`, reutilización/dividido colineal y reparto de huecos conservan
>   `layerId`/`materialId`. `EditHistory` añade `LayerDelta`/`MaterialDelta` y
>   `EditRecorder` captura los cuatro estados para Undo/Redo atómico.
>   `FloorPlan.validatePlan(elements, levels, layers, materials)` y el
>   `TransactionCandidate` validan catálogos y referencias.
> - **Persistencia v3:** `schemaVersion = 3` con `layers[]`, `materials[]` y
>   `materialId` nullable en paredes/huecos; migración explícita v2→v3 que
>   conserva exactamente los `layerId` heredados (sintetizando capas), mantiene
>   `null`, añade capa predeterminada, `materials: []` y `materialId: null`; la
>   cadena v1→v2→v3 es contigua y estricta. `LoadedPlan`, repositorio, autosave,
>   biblioteca y round-trip verifican los cuatro estados.
> - **UI:** gestor de capas/materiales en barra superior con iconos ojo/ojo
>   tachado y candado/desbloqueado, acción inmediata y descripciones accesibles;
>   panel de propiedades en estado Completo con capa, visibilidad y material;
>   estilos de render derivados sin modificar geometría; cadenas en
>   `strings.xml`; `Listados → Materiales` sigue `PLANNED` hasta F6.11.
> - **Pruebas nuevas:** `LayerMaterialDomainTest` (6), `PlanPersistenceLayersMaterialsTest`
>   (6), `LayerMaterialEditorTest` (5), `LayerMaterialProjectPersistenceTest` (3)
>   y `LayerMaterialUiTest` (1), más adaptación de pruebas F1–F6.2 a la
>   validación estricta de capas y al esquema v3.
> - **Fuera de alcance F6.3:** F6.4–F6.12, sin nuevas dependencias/módulos,
>   `:geometry` puro y JTS encapsulado.

#### F6.1 — Persistencia local y gestión de proyectos (completada, integrada en `main`, cerrada y validada físicamente)

> **Estado:** completada y cerrada; integración F6.1 y su ampliación de gestión
> multiproyecto integradas en `main` (`837e247`) tras su publicación histórica
> (código `b39791e4a5047b7ce69a0325ceb4f7013ee567f8`, base F6.1
> `8f4d7f5a258ea40c099a60f98b96244efce13175`, base `0f1cb95`, F2–F5.2.3,
> worktree histórico `f6.1-integration`); sin tags ni releases. CI oficial
> histórica de la ampliación: run `50538117988` `success` (job `155939544059`,
> 6m58s; `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
> `:app:assembleDebug`, `BUILD SUCCESSFUL in 6m 26s`, APK `LaserPlan-debug` ID
> `17329819329` verificado, `app-debug.apk` 14.556.938 bytes SHA-256
> `38fa42f64d862b563deb1a0ca88234978d399263dddde20769f0f134b8ca82c4`).
> CI oficial histórica base F6.1: run `50525653810` `success` (job
> `155900594343`, APK `LaserPlan-debug` ID `17325510842`). Evidencia CI oficial
> vigente de `main`: run `50556242401` `success`, job `155996178757`, artefacto
> `LaserPlan-debug` ID `17337168252` (detalle en `docs/PROJECT_STATUS.md`).
> Verificación local no oficial de la ampliación: `:geometry` 349/349, `:app`
> no-UI 297/297, UI/Robolectric `editor.ui` 63/63, compilación UI Compose exit
> 0. **Validación física Android confirmada por el usuario; F6.1 cerrada.**
> **Ampliación de gestión multiproyecto (2026-12-19, mismo worktree):**
> pantalla inicial LaserPlan (Nuevo proyecto/Cargar proyecto, sin abrir
> automáticamente el último proyecto), icono único de carpeta en el editor
> (Guardar/Cargar/Nuevo proyecto), `ProjectLibrary` con un subdirectorio
> aislado `p-<sha256(projectId)>` por proyecto, listado de solo lectura con
> identificación y estado de recuperación, creación con `projectId` único y
> plano inicial, proyecto legado F6.1 en raíz (`legacy`) sin migración
> destructiva, y protección de cambios pendientes con diálogo Guardar y
> continuar / Continuar sin guardar / Cancelar antes de cambiar o crear
> proyecto. La confirmación guarda y cambia en una tarea FIFO; el descarte
> invalida la puerta de commit y cancela autosaves pendientes/en curso.
> Verificación local no oficial de la ampliación: `:geometry` 349/349, `:app`
> no-UI 297/297 y UI/Robolectric `editor.ui` 63/63. CI oficial de la
> ampliación verificada en run `50538117988` (`success`, commit `b39791e`);
> validación física Android confirmada por el usuario.
> Implementado base F6.1: esquema JSON v1 inicial estricto propio (migrado al
> esquema vigente v2 con niveles en F6.2) sin dependencias con
> `projectId`/`generation`, entidades actuales F2–F5 (relleno, rectángulos,
> cotas con anclas tipadas, número de habitación), DTOs independientes,
> validación completa, migraciones explícitas, rechazo seguro de
> corrupción/truncado/versión futura; `AtomicFileStorage` con puerta de commit
> antes del rename, `ProjectRepository` con principal/copia/autosave,
> identidad/generación/timestamps monótonos y backup principal-first;
> `AndroidProjectTaskScheduler` FIFO en segundo plano con cierre ordenado y
> espera acotada; `EditorViewModel` con carga/guardado/autosave asíncronos,
> `ProjectWriteGuard`, `onCleared` sin descartar escrituras aceptadas, CAS de
> `latestAutosave` y reseteo seguro al sustituir proyecto. Regla permanente:
> verificar rama/worktree/commit/estado Git antes de cada fase.

#### F6.0 — Límites arquitectónicos y contratos (completada y cerrada; documentación integrada en `main`)

**Objetivo:** fijar los límites y contratos entre modelo de proyecto,
niveles, geometría derivada, capas, materiales, persistencia, mediciones y
exportación antes de implementar F6.1, evitando frameworks genéricos
prematuros, abstracciones innecesarias y duplicación de geometría o de
fuente de verdad.

**Contratos entre áreas**

1. **Modelo único de proyecto**
   - Existe un único modelo de proyecto como fuente de verdad, coordinado en
     `:geometry` y consumido por `:app` a través de casos de uso. Agrupa el
     modelo geométrico actual (un único `GeometryModel` con referencias a
     niveles), los niveles, capas, materiales, metadatos del proyecto y las
     referencias persistibles de mediciones; no crea un segundo modelo
     geométrico ni duplica elementos.
   - Toda identidad persistida es estable (`GeometryId` y los futuros
     `LevelId`/`LayerId`/`MaterialId` o equivalentes); las relaciones entre
     elementos usan identidades, nunca índices de lista, coordenadas ni
     posiciones derivadas.
   - Unidades internas siempre en milímetros. Los valores derivados (ejes,
     caras, contornos, áreas, perímetros, valores de cota, geometría de unión,
     cantidades de listados) no se almacenan como segunda fuente de verdad.
   - Toda edición sigue pasando por transacción, validación de dominio y
     commit; Undo/Redo continúa siendo por deltas de elementos. Cargar,
     sustituir o importar un proyecto no puede dejar estado parcial.
   - En F6 el proyecto es una unidad guardable/cargable; no se abren varios
     proyectos simultáneos ni se implementan cuentas, nube o colaboración.

2. **Niveles y topología independiente por nivel**
   - Un nivel (planta) tiene identidad estable, nombre, elevación en mm,
     altura por defecto y orden; existe un nivel activo de trabajo en la UI.
   - Cada elemento topológico (vértice, pared, hueco, habitación) pertenece a
     un único nivel. Las invariantes topológicas (vértices compartidos,
     intersecciones, huecos, habitaciones) se validan **dentro de cada nivel**;
     no se comparten vértices, paredes ni habitaciones entre niveles.
   - Los elementos que cruzan niveles (escaleras, pilares que atraviesan
     plantas, cubiertas y futuras instalaciones) referencian niveles por ID y
     se validan sus referencias/elevaciones, sin fusionar topología entre
     plantas.
   - El modelo conserva todos los niveles; la UI 2D muestra y edita según el
     nivel activo. La futura derivación 3D parte de este mismo modelo, pero el
     entorno 3D no se implementa en F6.
   - Migración de proyectos sin niveles: todos los elementos existentes se
     asignan a un nivel por defecto sin alterar identidades, geometría ni
     historial.

3. **Geometría y RAW_UNION**
   - RAW_UNION sigue siendo geometría derivada y regenerable de paredes; no
     modifica `VertexElement`, `WallElement`, `WallOpeningElement`,
     `RoomElement`, ejes, espesores, alturas, IDs ni historial.
   - La representación profesional de huecos (F6.5) y la geometría derivada de
     pilares, suelos, cubiertas y escaleras viven en `:geometry` como
     derivaciones puras, validadas y con caché por revisión del modelo. Los
     recortes de huecos sobre la superficie de pared son derivados y no
     sustituyen el modelo de hueco.
   - JTS 1.20.0 sigue encapsulado exclusivamente en el adaptador interno de
     `:geometry`; ningún tipo JTS puede exponerse fuera de `:geometry` ni
     persistirse.
   - Renderizado, hit-testing, snapping, listados y exportación (DXF/SVG/PDF)
     consumen las mismas vistas derivadas (o las mismas políticas puras de
     cálculo), sin duplicar geometría ni fórmulas entre capas.
   - Los fallos de derivación devuelven diagnóstico y fallback determinista
     cuando corresponda, sin modificar el modelo; la caché se invalida por
     revisión y nunca asocia geometría antigua a una revisión nueva.
   - Extensión de entidades: cada nueva entidad deberá declarar contratos
     pequeños y explícitos de validación, edición transaccional, persistencia,
     render/hit-test, snapping, derivación geométrica y listado cuando
     aplique. Se prefieren funciones/políticas puras y `when` exhaustivos
     controlados frente a un framework genérico de entidades; no se crean
     nuevos módulos Gradle salvo necesidad real justificada.

4. **Capas y materiales (alcance arquitectónico práctico)**
   - **Capas:** catálogo del proyecto con identidad, nombre, visibilidad,
     bloqueo, color, grosor básico e impresión. Los elementos referencian una
     capa por ID; visibilidad/bloqueo afectan render, hit-test, edición y
     exportación según el contrato de F6.3. No se implementa un sistema CAD
     completo de estilos de trazado, capas anidadas ni filtros por
     propiedades.
   - **Materiales:** catálogo del proyecto con identidad, nombre, categoría y
     propiedades mínimas de representación (color/trama). Puede asignarse a
     paredes, huecos, pilares, suelos, cubiertas y escaleras según se
     incorporen; los listados agregan cantidades por material a partir del
     modelo y no almacenan totales duplicados.
   - No se implementan cálculos estructurales, térmicos, acústicos,
     energéticos, MEP, bibliotecas externas ni un sistema BIM completo.
   - La ausencia de capa/material se representa explícitamente; las
     migraciones asignan valores por defecto cuando corresponda. Cambiar
     capa/material es transaccional y reversible, conserva geometría e
     identidades y no altera RAW_UNION.

5. **Persistencia y ciclo de proyecto (F6.1)**
   - **Esquema v1 inicial acotado al estado real (histórico; sustituido por el
     esquema vigente v2 con `levels[]` y `levelId` en F6.2):** en F6.0 se
     definió un contrato de datos propio y versionado (DTOs de persistencia)
     limitado a lo existente en F6.1: metadatos del proyecto, elementos
     geométricos actuales y sus IDs, anclas de cota por ID,
     `layerId`/`visible`/`fill` y ajustes persistibles. En F6.0 no se
     anticipaban entidades de fases posteriores (niveles, capas como catálogo,
     materiales, pilares, suelos, cubiertas, escaleras, mediciones persistentes,
     etc.); cada fase añade sus DTOs y migración y F6.2 ya incorporó los
     niveles con migración real v1→v2.
   - **DTOs independientes del dominio:** los DTOs y el versionado de
     persistencia son un contrato propio, separado de las clases internas de
     `:geometry` (`GeometryElement`, `FloorPlan`, `GeometryModel`, etc.), con
     mapeadores explícitos DTO↔dominio. Los cambios internos del dominio no
     deben romper el formato persistido; el esquema evoluciona por versiones
     y migraciones explícitas. Se persiste solo la fuente de verdad; nunca
     geometría derivada, cachés ni valores calculados.
   - Serialización/deserialización con validación completa al cargar
     (`FloorPlan.validatePlan` y validadores de proyecto) y migraciones
     explícitas por versión. Archivo corrupto, truncado o de versión futura
     produce error sin modificar el proyecto activo ni borrar el último
     guardado válido; nunca hay carga parcial silenciosa.
   - Guardado manual, autosave y recuperación tras cierre en almacenamiento
     privado de la app; escritura atómica; 100 % offline, sin permisos de
     almacenamiento externo, cuentas ni red.
   - **Mecanismo de serialización (decisión resuelta):** se evaluó en F6.1 entre
     un códec propio versionado y `kotlinx.serialization` u otras alternativas;
     se resolvió con códec JSON estricto propio sin dependencias nuevas. F6.0 no
     añadió ninguna dependencia.

6. **Mediciones y trazabilidad (F6.10)**
   - Las mediciones manuales persistentes tendrán identidad, nivel, origen
     (manual/BLE), fecha/notas y anclas o puntos referenciados por ID; los
     valores derivados se calculan desde el modelo y no se almacenan.
   - Las cotas conservan su contrato derivado actual (`DimensionElement` no
     almacena valor; `OK`/`ORPHANED`/`INVALID`); Angular, Radial y Diametral
     se incorporarán en F6.10 con anclas tipadas explícitas y migración
     coherente con split/reverse/delete.
   - BLE se integra en `:app` mediante un puerto/adaptador desacoplado de
     `:geometry`; entra en F6.10 cuando los niveles y el modelo de mediciones
     estén preparados, con pruebas sin hardware real. No bloquea F6.1–F6.9.

7. **Listados e informes (F6.11)**
   - Los listados son vistas derivadas de solo lectura sobre el modelo y la
     geometría derivada, con filtros por nivel, tipo y material; no almacenan
     copias de cantidades ni totales.
   - Reutilizan las fórmulas/derivaciones únicas del dominio y las comparten
     con la exportación; las fórmulas de superficies netas, volúmenes y
     recuentos quedan documentadas y probadas.
   - El listado de habitaciones existente se conserva; los listados
     planificados se habilitan solo cuando su entidad y contrato estén
     implementados.

8. **Exportación técnica (F6.12): PDF, DXF y SVG desde el modelo**
   - LaserPlan exporta **tres formatos** generados siempre desde el modelo
     del proyecto (vistas derivadas, cotas resueltas y listados), **nunca
     mediante captura de pantalla ni exportación del Canvas Compose**:
     - **DXF (prioritario para intercambio CAD):** formato de intercambio con
       AutoCAD y otros programas CAD. Prioriza entidades editables, unidades
       en mm, capas, geometría y cotas.
     - **SVG (vectorial complementario):** visualización e intercambio
       vectorial ligero; grupos/capas, geometría, textos y estilos compatibles
       con visores y editores vectoriales.
     - **PDF vectorial (documentación e impresión):** hojas por nivel y
       escala, cajetín, norte/leyenda, estilos de impresión por capa/material,
       símbolos, cotas, etiquetas y anexos de listados/informes.
   - La exportación consume las mismas vistas/políticas derivadas que el
     lienzo y los listados; no duplica geometría, fórmulas ni cantidades. No
     se crea un framework de exportación ni un IR gráfico universal: cada
     escritor consume las vistas derivadas existentes y comparte solo
     utilidades puras mínimas de proyección/estilo.
   - Cada formato define alcance, limitaciones y pruebas de interoperabilidad
     en §F6.12.1; los tres comparten el contrato de no mutar el modelo, ser
     deterministas, funcionar 100 % offline y no requerir permisos externos
     más allá del guardado/compartición elegido por el usuario.
   - **Evaluación de mecanismos/dependencias:** antes de añadir cualquier
     dependencia se investigan y comparan alternativas (códec propio,
     plataforma Android, bibliotecas JVM/Android) valorando compatibilidad
     con JDK 17/Android minSdk 26/compileSdk 37.2, licencia, mantenimiento,
     disponibilidad offline, tamaño/R8 y testabilidad. La evaluación
     preliminar de F6.0 está en §F6.12.2 y no selecciona dependencia; la
     decisión definitiva y su justificación/documentación de licencias se
     tomarán en F6.12 antes de modificar Gradle.
   - **DWG nativo, objetos propietarios AutoCAD y edición bidireccional** no
     forman parte del alcance inicial; el intercambio se basa en DXF ASCII
     documentado y en un subconjunto verificable de entidades.
   - El 3D no se implementa; los datos de niveles, elevaciones, alturas,
     espesores, pendientes y relaciones se diseñan para permitir su futura
     derivación desde el modelo único.

**Límites explícitos de F6 (anti-sobreingeniería)**
- Un solo modelo de proyecto y un solo `GeometryModel` con referencias a
  niveles; sin frameworks genéricos de entidades, sin microservicios de
  dominio y sin abstracciones sin caso de uso real.
- No duplicar geometría, fórmulas ni listados; no persistir derivados; no
  exponer JTS fuera de `:geometry`; no crear módulos Gradle nuevos sin
  necesidad real.
- Fuera de F6: 3D implementado, BIM completo, cálculo estructural/térmico/
  acústico/MEP, DWG nativo/edición bidireccional CAD, cuentas, nube,
  colaboración, medición BLE fuera de F6.10, F5.4 y cambios de
  versiones/compileSdk no justificados.
- No se reabren F0–F5.2.3; F5.2.3 está cerrada y validada físicamente por el
  usuario (2026-12-19) y F5.4 permanece aplazada hasta completar la
  aplicación.

#### Fases F6.0–F6.12, dependencias y aceptación

| Fase | Objetivo | Depende de | Criterios de aceptación clave |
|---|---|---|---|
| **F6.0** | Auditoría de solo lectura, contraste docs/código/Git, límites y contratos arquitectónicos; actualización de planificación. | Base F5.2.3 (`42fef1c`/`0f1cb95`) | Documentación actualizada con F6.0–F6.12, contratos, riesgos y aceptación; sin cambios de código, dependencias, builds, commit ni push; hechos verificados separados de propuestas. |
| **F6.1** | Persistencia local versionada y ciclo de proyecto (metadatos, elementos actuales, anclas, capa/visibilidad/fill, ajustes; DTOs propios versionados). | F6.0 | **Completada y cerrada.** Esquema v1 inicial (migrado a v2 vigente con niveles en F6.2), DTOs/versionado independientes del dominio, mapeadores y migraciones explícitas, round-trip exacto de IDs/valores/relaciones, rechazo seguro de archivo inválido/truncado/versión futura, autosave/recuperación, offline sin permisos externos, códec JSON estricto propio sin dependencias nuevas; CI oficial verde y validación física confirmada por el usuario. |
| **F6.2** | Niveles identificados, nivel activo y topología independiente por nivel; migración de proyectos sin niveles. | F6.1 | **Completada y cerrada.** Crear/editar/reordenar niveles con ID, elevación mm y altura; elementos asignados a un nivel; validación topológica por nivel y rechazo de referencias entre niveles incompatibles; filtrado de UI/hit/snap por nivel activo; migración v1→v2 (nivel por defecto) exacta; round-trip multinivel; señales verticales listas para futuro 3D sin implementarlo; CI oficial verde y validación física confirmada por el usuario. |
| **F6.3** | Contratos de extensión de entidades, catálogo de capas y catálogo de materiales de alcance práctico. | F6.2 | **Completada, publicada en `main` (`28f6442`), CI oficial `50651701726` `success`, APK `17376643415` verificado y validada físicamente por el usuario (cerrada).** Capas con ID, nombre, visibilidad, bloqueo, color/grosor/impresión y persistencia v3; materiales con ID, nombre, categoría y representación; asignación transaccional; render/hit/edición/RAW_UNION/Undo-Redo respetan capa y material; migración v2→v3; contrato de extensión; JTS encapsulado; pruebas 374+380 y lint/assemble en CI. |
| **F6.4** | Edición CAD profesional: selección múltiple, mover/copiar/girar/simetría y recortar/alargar/desfase; primitivas de dibujo avanzadas permanecen `PLANNED`. | F6.3 | **Completada, publicada en `main` (`16dbec5`), CI oficial `50679102587` `success`, APK `17387054014` verificado y validación física del usuario confirmada (cerrada).** Operaciones atómicas con validación y un paso de Undo/Redo; copiar genera IDs nuevos y conserva originales; transformar/recortar/alargar/desfase actualizan topología, huecos, habitaciones, cotas y derivados o rechazan sin cambios parciales; `RectangleElement` solo transformaciones representables; snap/hit/selección integrados; accesibilidad y pruebas de regresión (389+387 locales y CI oficial). |
| **F6.5** | Puertas y ventanas profesionales: tipificación, parámetros constructivos, símbolos de planta y recorte derivado de pared. | F6.3, F6.4 | **F6.5.1.1 completada y cerrada** (`main` documental `cec2521`, implementación `bc46f4d`, 2026-12-21, T1–T7; corregida tras auditoría NO APTO B-1/I-1/I-2), CI oficial `50859480057` `success`, APK `LaserPlan-debug` ID `17463114597` verificado y validación física del usuario confirmada. Incluye tokens/estilos dp/sp puros, recorte `WallCutGeometry` con caché/diagnósticos/fallback y frontera visible sin interfaces internas, validación D-H1 atómica y en carga, símbolos D-B1/D-V1, esquema v4 `frameDepthMm: Double?` con migración v3→v4 null para ventanas existentes, creación/edición de ventana con marco explícito válido (diálogo real probado), render/orden de dibujo/vacío/rejilla con fallback `NON_ZERO` e hit/selección recortados; cotas F4 y primitivas sin migrar. **F6.5.1.2 completada y cerrada** (`main` implementación `b7d7526`, documental `69ee2bf`; puertas batientes de una hoja con bisagra/giro configurables, `DoorConfig`, esquema v5 con migración v4→v5 y cadena v1→v5, controles accesibles en propiedades Completo, invariancia física en `reverseWall`/simetría y resto de transformaciones; pruebas locales 447+424), auditada **APTO** con observaciones menores no bloqueantes, CI oficial run `50915316938` `success`, APK `LaserPlan-debug` ID `17488655167` verificado por metadatos y validación física confirmada por el usuario (constancia 2026-12-22). **F6.5 parcialmente completada (D2 aprobada, 2026-12-22):** resto no implementado/congelado en el legado y absorbido en BIM-3/6/7. Criterios: Parámetros reales editables (ancho, alto, alféizar, marco/hoja, sentido/giro, etiqueta, material); validación contra geometría de pared/nivel; hueco interrumpe la superficie derivada y se dibuja símbolo profesional; split/reverse/move conservan posición física; listado de puertas/ventanas; migración de huecos existentes; persistencia y Undo/Redo; CI verde. |
| **F6.6** | Pilares y columnas arquitectónicas. | F6.3, F6.4 | **Absorbida en BIM-5 (D2 aprobada); no se implementa en el legado.** Objetivo de referencia: pilares circulares y rectangulares con ID, nivel, posición, sección, rotación, base/altura o nivel superior, material y estado; creación con snapping, edición, movimiento y rotación; render/hit/propiedades; volumen y listado; persistencia, Undo/Redo y validaciones; datos suficientes para futuro 3D; RAW_UNION y topología intactos. |
| **F6.7** | Suelos/losas arquitectónicos relacionados con habitaciones o contorno propio. | F6.2–F6.4 | **Absorbida en BIM-5 (D2 aprobada); no se implementa en el legado.** Objetivo de referencia: suelo creado desde habitación o polígono con nivel, contorno, espesor, elevación, tipo y material; área/perímetro/volumen derivados; si deriva de habitación, actualización o diagnóstico al cambiar esta; representación en planta; persistencia, listado y Undo/Redo; sin duplicar contorno ni dañar paredes/habitaciones. |
| **F6.8** | Cubiertas arquitectónicas con representación en planta. | F6.2–F6.4, F6.7 | **Absorbida en BIM-5 (D2 aprobada); no se implementa en el legado.** Objetivo de referencia: cubierta sobre contorno cerrado con nivel, geometría base, tipo plana o inclinada de un único faldón (límites geométricos propuestos para BIM v1.11 D11, pendiente de aprobación), pendiente, alero, espesor y material; proyección/áreas/superficies derivadas deterministas; símbolos de alero/cumbrera/pendiente; validación, persistencia, listado y Undo/Redo; sin implementar 3D ni modificar paredes/habitaciones. |
| **F6.9** | Escaleras arquitectónicas paramétricas entre niveles. | F6.2–F6.4, F6.7 | **Absorbida en BIM-5 (D2 aprobada); no se implementa en el legado.** Objetivo de referencia: escalera entre nivel base y superior con ancho, huella, contrahuella, descanso/giro y número de peldaños derivado de elevaciones; validaciones de rangos; símbolo en planta con dirección/corte; relación con hueco de forjado cuando aplique; persistencia, listado y Undo/Redo; datos verticales completos sin 3D. |
| **F6.10** | Mediciones persistentes, trazabilidad y cotas ampliadas; integración BLE desacoplada. | F6.2–F6.9 | **Absorbida en BIM-7 (D2 aprobada) con dependencias granulares (§6.2.1 de BIM); no se implementa en el legado.** Objetivo de referencia: mediciones manuales de distancia/superficie/perímetro persistentes con nivel, origen, fecha/notas y anclas/puntos por ID; historial y listado; cotas Angular/Radial/Diametral con anclas y estados `OK`/`ORPHANED`/`INVALID`; BLE mediante puerto en `:app` con pruebas sin hardware; Undo/Redo, persistencia, offline y CI verde. |
| **F6.11** | Listados, materiales e informes técnicos reutilizables por la exportación. | F6.3–F6.10 | **Absorbida en BIM-7 (D2 aprobada) con dependencias granulares; no se implementa en el legado.** Objetivo de referencia: motor de vistas derivadas por nivel/tipo/material; listados activos de superficies, perímetros, puertas/ventanas, pilares, materiales, mediciones e informes; totales y fórmulas recalculados desde el modelo (superficie neta de pared descontando huecos, volúmenes, recuentos); actualización tras ediciones; UI consistente y pruebas con planos de referencia. |
| **F6.12** | Exportación técnica desde el modelo: **DXF prioritario para intercambio CAD**, SVG complementario y PDF vectorial para documentación/impresión. | F6.1–F6.11 (en especial F6.4–F6.11) | **Absorbida en BIM-7 (D2 aprobada) con dependencias granulares; no se implementa en el legado.** Objetivo de referencia: tres exportadores generados desde el modelo/vistas derivadas (nunca captura ni Canvas): DXF editable en mm con capas/geometría/cotas e interoperabilidad AutoCAD/visores CAD; SVG vectorial con grupos/capas y visualización fiel; PDF vectorial multipágina con hojas por nivel/escala, cajetín, norte, leyenda, estilos y anexos de listados; alcance/limitaciones documentados por formato; pruebas de interoperabilidad automatizadas y validación en dispositivos/herramientas; deterministas, offline y sin permisos innecesarios; mecanismos evaluados antes de cualquier dependencia. |

#### F6.12.1 — Contratos, alcance, limitaciones y pruebas de exportación

Todos los formatos comparten: fuente única en el modelo del proyecto y vistas
derivadas (nunca captura de Canvas), salida determinista para el mismo estado,
sin mutar el modelo, 100 % offline, sin dependencias no aprobadas y con
escritura en almacenamiento privado o exportación mediante el selector del
sistema.

**DXF — intercambio CAD prioritario**
- **Contrato de salida:** DXF ASCII legible y documentado (versión base a
  decidir en F6.12, con objetivo de compatibilidad AutoCAD y otros CAD);
  coordenadas en mm (`$INSUNITS = 4`/sistema métrico), origen y unidades
  consistentes con el modelo; una capa DXF por capa del proyecto con nombre,
  color y línea/grosor básicos; geometría como **entidades editables**
  (`LINE`, `LWPOLYLINE`/`POLYLINE`, `CIRCLE`, `ARC`, `TEXT`/`MTEXT`,
  `DIMENSION` u otras que se justifiquen) y cotas editables cuando el
  subconjunto lo permita; símbolos de puertas/ventanas/pilares/escaleras
  descompuestos en entidades editables o bloques documentados.
- **Alcance:** geometría 2D por nivel o selección exportable, capas, colores
  básicos, textos/etiquetas, cotas lineales/alineadas y, cuando existan,
  angular/radial/diametral con subconjunto documentado; tablas/registros
  mínimos de capas y estilos; sin objetos propietarios AutoCAD ni sólidos 3D.
- **Limitaciones:** no es DXF bidireccional ni DWG; no garantiza edición
  paramétrica de objetos arquitectónicos (paredes/habitaciones se exportan
  como geometría/entidades editables, no como objetos BIM); subconjunto de
  entidades y estilos limitado y verificado; textos dependen de fuentes
  disponibles en el CAD receptor; no se exportan datos derivados como capas
  duplicadas ni valores de cota almacenados.
- **Pruebas de interoperabilidad:** validación estructural del DXF generado
  (secciones, tablas, capas, unidades, handles, codificación, ausencia de
  entidades no soportadas); round-trip de lectura con un lector propio o
  herramienta de prueba aprobada; apertura y comprobación de editabilidad en
  AutoCAD y al menos un CAD libre/visor adicional en entorno de prueba;
  verificación de que capas y entidades son seleccionables/editables, mm
  correctos (barra/medida de control), cotas y símbolos coinciden con el
  modelo; prueba de archivos grandes y determinismo.

**SVG — vectorial complementario**
- **Contrato de salida:** SVG 1.1/2.0 estático con `viewBox`, unidades mm o
  escala documentada, sin scripts, sin recursos externos y sin imágenes
  raster embebidas salvo decisión expresa; grupos (`<g>`) con identidad de
  capa/nivel y estilos explícitos; geometría como `path`/`line`/`polyline`/
  `polygon`/`circle`/`rect`; textos como `<text>` (fuentes estándar/medidas
  documentadas) o trazados cuando la fidelidad lo exija; cotas y símbolos
  compuestos por geometría/texto vectorial.
- **Alcance:** visualización e intercambio vectorial de un nivel/selección,
  capas como grupos, color/grosor/visibilidad, textos y cotas; sin
  interactividad ni comportamiento dinámico.
- **Limitaciones:** no es un formato CAD editable con semántica de entidades;
  las cotas son vectores/textos, no cotas CAD nativas; la representación de
  textos/fuentes puede variar entre visores; no incluye historial, capas
  bloqueadas como lógica CAD ni datos de proyecto; no sustituye a DXF para
  intercambio CAD.
- **Pruebas de interoperabilidad:** validación XML/SVG (well-formed,
  namespaces, `viewBox`, ausencia de referencias externas/scripts), render
  en navegador estándar, Inkscape o visor SVG de referencia; comparación de
  geometría/estilos con el modelo; apertura en Android/escritorio y captura
  visual de contraste; pruebas de determinismo y tamaños grandes.

**PDF — documentación e impresión**
- **Contrato de salida:** PDF vectorial multipágina generado desde el modelo
  y los listados, con páginas por nivel/selección, tamaños A4/A3 u otros
  acordados, escala seleccionable y barra de escala, cajetín (proyecto,
  nivel, escala, fecha, norte), leyenda, estilos de impresión por capa/
  material, símbolos, cotas, etiquetas y anexos de listados/informes; texto
  seleccionable cuando sea viable; sin rasterizar el plano ni capturar el
  Canvas.
- **Alcance:** documentación e impresión; no es formato de intercambio CAD
  editable; no incluye capas interactivas PDF salvo decisión posterior; no
  exporta 3D ni cálculos de ingeniería.
- **Limitaciones:** la escala impresa depende de la configuración de página y
  del visor de impresión; fuentes/glifos y símbolos deben verificarse en
  visores estándar; el tamaño de archivo y la paginación requieren pruebas
  con proyectos grandes; no sustituye a DXF/SVG para edición/intercambio.
- **Pruebas de interoperabilidad:** validación de estructura PDF y de que el
  contenido es vectorial (operadores de dibujo/texto, no una única imagen
  raster); apertura en al menos dos visores/impresoras PDF estándar;
  comprobación de escala con barra de calibración (p. ej. 1000 mm), páginas,
  cajetín y listados; comparación de geometría con el modelo; determinismo y
  rendimiento.

**Reglas comunes de pruebas**
- Pruebas unitarias JVM de los escritores puros (sin Android) y pruebas de
  integración en `:app`; pruebas de regresión con planos de referencia por
  nivel, capas, materiales, huecos, cotas y listados; ninguna prueba depende
  de capturas del Canvas.
- Verificación de que los tres formatos parten del mismo snapshot inmutable
  del proyecto y de que el modelo no cambia tras exportar; los fallos de
  escritura no dejan archivos parciales ni alteran el proyecto.
- Pruebas de interoperabilidad manuales documentadas en dispositivo/herramientas
  externas cuando no puedan automatizarse; los resultados se registran como
  hechos verificados, distinguiendo prueba automatizada de validación manual.

#### F6.12.2 — Evaluación preliminar de mecanismos y bibliotecas (F6.0, no vinculante)

> Investigación preliminar de F6.0 (2026-12-19) para fijar criterios; **no se
> selecciona ni añade dependencia**. La evaluación definitiva, con versiones
> disponibles, licencias y pruebas de compatibilidad/offline, se realizará en
> F6.12 antes de tocar Gradle.

| Formato | Alternativas a evaluar | Ventajas/observaciones preliminares | Riesgos a verificar en F6.12 |
|---|---|---|---|
| **DXF** | Escritor DXF ASCII propio (sin dependencia) | Control total de mm, capas, entidades editables y cotas; salida determinista, offline y sin licencia de terceros; encaja con el requisito de modelo único y con `:geometry`/`:app` puros | Requiere implementar y probar el subconjunto DXF frente a especificación y AutoCAD/CAD libres; validar handles, tablas, estilos, codificación y compatibilidad de versiones |
| **DXF** | Kabeja (Apache-2.0) | Parseo/convertidor DXF→SVG; proyecto antiguo, orientado a lectura/convert, no parece solución de escritura DXF mantenida | Sin mantenimiento activo; compatibilidad Android/AGP y alcance de escritura limitados; probable descarte para exportación |
| **DXF** | dxf4j (MIT, sin dependencias, lectura/escritura AutoCAD 2018 orientada a plantillas) | Licencia permisiva y cero dependencias; round-trip de secciones no manipuladas | Proyecto muy reciente (2026) con pocas revisiones; API orientada a plantillas y entidades TEXT/MTEXT/IMAGE; verificar madurez, creación de entidades/layers/dimensiones y soporte Android |
| **DXF** | ADXF (MIT) / JDXF (verificar licencia y mantenimiento) | Enfoque Android Canvas→DXF, operaciones básicas de dibujo | Antigüedad/mantenimiento limitados; el enfoque Canvas no encaja con exportación desde el modelo; verificar si permite entidades/layers/cotas editables reales |
| **SVG** | Escritor SVG/XML propio (sin dependencia) | Formato XML sencillo, vectorial, offline, control de grupos/capas/mm/textos y pruebas de estructura; evita dependencia solo de escritura | Requiere implementar correctamente namespaces, escaping, fuentes/medidas y compatibilidad entre visores |
| **SVG** | AndroidSVG 1.4 (Apache-2.0) | Parser/renderizador SVG para Android; útil solo como posible apoyo de validación/render, no como escritor | No es biblioteca de escritura; última release conocida de 2019; no necesario si el escritor propio cubre el alcance |
| **PDF** | `android.graphics.pdf.PdfDocument` (plataforma Android, API 19+) | Sin dependencia nueva, offline y salida vectorial dibujando desde el modelo sobre el Canvas de documento PDF (no el Canvas Compose); integrado en Android | API ligada a Android, pruebas JVM limitadas, control de fuentes/texto/layout más artesanal; verificar que no se rasterice y que la escala/paginación sean fiables |
| **PDF** | PdfBox-Android (`com.tom-roush:pdfbox-android:2.0.27.0`, Apache-2.0) | Port de Apache PDFBox 2.0.27 para Android; creación/manipulación PDF offline; licencia permisiva; más control de fuentes/páginas | Añade dependencia/tamaño y requiere inicialización de recursos; revisar mantenimiento actual, compatibilidad AGP/API 37.2, R8 y alternativas de prueba JVM |
| **PDF** | Escritor PDF vectorial propio (minimalista) | Sin dependencias y control total de operadores vectoriales/embebido básico | Complejidad alta de fuentes, texto, paginación y validez PDF; solo si se acota estrictamente y se prueba a fondo |
| **Común** | Compartir solo utilidades puras y vistas derivadas existentes; no framework/IR universal | Evita duplicación geométrica y abstracciones prematuras; cada escritor prueba su formato | Diseñar utilidades mínimas sin acoplar `:app` a Android en la lógica de dominio |

**Criterios de decisión obligatorios antes de añadir una dependencia:**
compatibilidad con JDK 17, `minSdk 26`, `compileSdk 37.2`, AGP/Kotlin
actuales; disponibilidad real offline (repositorio/caché y sin servicios en
tiempo de ejecución); licencia compatible y avisos incluidos en
`docs/THIRD_PARTY_NOTICES.md` y assets si aplica; actividad/mantenimiento y
versión fijada; tamaño del APK y comportamiento con R8/Release; capacidad de
pruebas automatizadas y de interoperabilidad; y alternativa sin dependencia
evaluada. **F6.0 no añade ninguna dependencia.**

#### Contratos transversales de aceptación

- Cada fase cierra con CI oficial verde (`:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` y APK
  Debug verificado), pruebas nuevas de dominio/aplicación/UI según aplique y
  regresión de la línea base existente.
- Todo elemento nuevo o modificado se valida en transacción, conserva
  identidades y permite Undo/Redo; las migraciones de esquema se prueban con
  round-trip y casos corruptos/versión futura.
- `:geometry` sigue siendo Kotlin/JVM puro; JTS queda encapsulado; no se
  añaden dependencias ni módulos sin justificación y aprobación explícita;
  los datos internos siguen en mm.
- La UI mantiene el catálogo honesto (`AVAILABLE`/`PLANNED`), sin controles
  ficticios, objetivos táctiles accesibles y sin solapamientos; los cambios
  visibles se validan en dispositivo cuando corresponda.
- F6.0 no modifica código de producción, dependencias ni Gradle, no compila y
  no hace commit/push; F5.2.3 está cerrada y validada físicamente por el
  usuario (2026-12-19) y F5.4 permanece aplazada.

## 4. Dependencias y secuencia

```
F0 ──> F1 ──> F2 ──> F3 ──> F4 ──> F5 (F5.0–F5.2.3 cerradas; F5.4 aplazada)
                      │               │
                      └───────────────┴──> F6.0 ──> F6.1 ──> F6.2 ──> F6.3 ──> F6.4
                                                                                     ├──> F6.5
                                                                                     ├──> F6.6
                                                                                     └──> F6.7
F6.7 + F6.2–F6.4 ──> F6.8 (cubiertas)
F6.7 + F6.2–F6.4 ──> F6.9 (escaleras)
F6.2–F6.9 ─────────> F6.10 (mediciones/BLE) ──> F6.11 (listados) ──> F6.12 (DXF/SVG/PDF)
```

- **F0 antes de F1:** sin frontera de presentación, cada gesto nuevo agranda el
  `EditorSession`.
- **F2 antes de F3:** dividir/fusionar necesita edición numérica y undo para ser
  seguro.
- **F3 antes de F4:** las cotas deben anclarse a una topología estable; si no,
  se recalcularán una y otra vez.
- **F5 no bloquea**; su base visual se define en F0/F2 y se cierra al final.
  F5.2.3 está cerrada y validada físicamente por el usuario (2026-12-19) y
  F5.4 queda aplazada hasta completar la aplicación; no condicionan el diseño
  F6.
- **F6 depende de la base publicada F0–F5.2.3** (CI `50480854489`, commit
  `42fef1c`). **D2 aprobada (congelar y absorber):** este orden se conserva
  como registro del programa; F6.5 queda parcialmente completada (F6.5.1.1 y
  F6.5.1.2 cerradas, sin reabrir) y F6.6–F6.9/F6.10–F6.12 se absorben en
  BIM-5/BIM-7 con dependencias granulares (`docs/BIM_ARCHITECTURE_V1.md`
  §6.2.1); el editor heredado no se mantiene por paridad BIM-2 y solo continúa
  temporalmente por necesidad técnica u operativa demostrable. No se implementan F6.6–F6.12 en el legado. Su orden interno histórico
  es:
  - F6.0 → F6.1 (persistencia local y ciclo de proyecto, antiguo F6).
  - F6.1 → F6.2 (niveles y topología independiente por nivel).
  - F6.2 → F6.3 (contratos de extensión, capas y materiales).
  - F6.3 → F6.4 (edición CAD profesional); F6.5, F6.6 y F6.7 pueden
    desarrollarse después de F6.4 en paralelo si no comparten archivos
    críticos; F6.8 y F6.9 requieren F6.7.
  - F6.10 requiere niveles/mediciones y las entidades que vaya a medir
    (F6.2–F6.9), por lo que se sitúa tras F6.9; BLE no bloquea fases previas.
  - F6.11 requiere las entidades, materiales y mediciones (F6.3–F6.10).
  - F6.12 requiere el modelo, las entidades y los listados (F6.1–F6.11).
- Cada fase F6 tiene contratos de aceptación transversales y puede subdividirse
  en entregas verificables sin alterar el orden de dependencias. Las
  referencias históricas a «F6» como persistencia equivalen a F6.1.

## 5. Riesgos y mitigaciones

| Riesgo | Impacto | Mitigación |
|---|---|---|
| Explosión de casos en uniones (T, cruz, ángulos agudos, espesores) | Alto | JunctionResolver derivado + operaciones explícitas + golden tests incrementales; bisel de respaldo |
| Cotas inestables al editar | Alto | Anclas por ID, valor no almacenado, estado ORPHANED, pruebas de movimiento |
| Undo/redo vs transacciones y revisión | Medio | Deltas por elemento, revisión esperada, rechazo seguro, pruebas de ida y vuelta |
| Deriva de tolerancias (1 mm / 1e-6 / 1e-9) | Medio | Constantes de dominio documentadas y tests de borde |
| Rendimiento con snap por frame y snapshots | Medio | Cálculo solo al mover el puntero, caché por revisión, presupuesto 60 fps |
| Ambigüedad gestual (pan vs dibujar) | Medio | Modo explícito, pan a dos dedos o con herramienta mano, lupa |
| Desbordamiento de alcance F6 (BIM completo, DWG nativo, 3D, cálculos estructurales) | Alto | Límites explícitos de F6.0; DXF/SVG/PDF con subconjuntos documentados en F6.12; DWG/3D fuera; materiales/capas con alcance práctico |
| Persistencia/migraciones con pérdida de datos o carga parcial | Alto | Esquema versionado, migraciones explícitas, validación completa al cargar, escritura atómica, pruebas de round-trip/corrupción/versión futura |
| Acoplamiento por entidades y crecimiento de `when`/UI monolítica | Alto | F6.3 define contratos pequeños de extensión; políticas puras y archivos acotados; evitar framework genérico prematuro; pruebas de contrato por entidad |
| Inconsistencia de niveles o referencias entre plantas | Alto | Un único modelo con `levelId`/IDs estables; validación topológica por nivel y de referencias cruzadas; migración con nivel por defecto |
| Duplicación de geometría/fórmulas o caché obsoleta | Alto | Derivación en `:geometry` con caché por revisión; listados/exportación/render consumen la misma fuente; nunca persistir derivados; tests de invalidación |
| Huecos frente a RAW_UNION y fallbacks | Medio | Recorte de hueco derivado y diagnóstico explícito en F6.5; conservar contrato de pared/hueco; pruebas de uniones, split/reverse y fallback |
| Exportación DXF/SVG/PDF con dependencias no justificadas o interoperabilidad deficiente | Alto | Evaluación de mecanismos/bibliotecas antes de depender (licencia, mantenimiento, offline, compatibilidad); subconjuntos y pruebas de interoperabilidad en F6.12; escritores propios sin dependencia como alternativa; BLE con puerto desacoplado y pruebas sin hardware |
| Deriva arquitectónica | Medio | Test de frontera, revisión de imports, ViewModel sin Android en tests; JTS solo en adaptador interno |
| Verificación solo en CI | Medio | Cada fase exige run CI verde con tests nuevos y lint; validación física de UI cuando aplique |
| Rendimiento con nuevas entidades y proyectos grandes | Medio | Caché por revisión y pruebas de rendimiento JVM por fase; F5.4 (culling/lupa/allocations/FPS Android) permanece aplazada y no se declara cubierta |
| Documentación desincronizada | Bajo | Actualizar AGENTS/PROJECT_STATUS/PLAN con evidencia CI al cerrar cada fase; distinguir hecho, pendiente y propuesta |

## 6. Estrategia de pruebas

1. **Dominio (`:geometry`, JVM puro):** unidad por primitiva, propiedades
   (invariantes), golden tests de polígonos y cotas, casos límite de tolerancia.
2. **Aplicación (`:app`, JVM):** casos de uso, parser numérico, historial,
   `EditorViewModel` (intents → estado), sin Android.
3. **UI:** pruebas de estado y, si se aprueba la dependencia, Compose UI en JVM
   (Robolectric); verificación manual en dispositivo documentada.
4. **Regresión:** la línea base histórica al abrir F6 fue la documentada en
   `docs/PROJECT_STATUS.md` (informes locales diagnósticos: 336 pruebas en
   `:geometry` y 283 en `:app`; CI oficial `50480854489` verde para el código
   `42fef1c`); el estado vigente en `main` (`837e247`) es el indicado en
   `docs/PROJECT_STATUS.md`. Ningún cambio elimina pruebas sin justificación y sustituto;
   cada fase F6 añade pruebas de migración, contrato y regresión.
5. **CI:** `:geometry:test`, `:app:testDebugUnitTest`, `lintDebug`,
   `assembleDebug`; sin compilaciones locales como evidencia.

## 7. Decisiones aprobadas el 2026-12-14 y estado

1. **ViewModel y `lifecycle-viewmodel-compose`:** aprobado usar
   `lifecycle-viewmodel-compose` solo si no existe alternativa compatible ya
   disponible. Comprobado en F0 que no está en el classpath de compilación
   (solo `lifecycle-viewmodel` vía `activity-compose`), por lo que se usa
   `ViewModelProvider` + `collectAsState` sin dependencia nueva.
2. **Persistencia (actualizada con la implementación F6.1/F6.2):** esquema
   versionado con migraciones explícitas y **DTOs/versionado propios
   independientes de las clases internas del dominio**; F6.1 implementó el
   esquema v1 inicial con códec JSON estricto propio y sin dependencias nuevas,
   y F6.2 lo migró al **esquema vigente v2** con `levels[]` y `levelId`. El
   mecanismo de serialización quedó resuelto en F6.1 (códec propio); las fases
   F6.3–F6.12 evolucionan sin anticipar entidades y sin dependencias no
   justificadas.
3. **Pruebas UI (actualizado con hechos F5.1):** se añadieron dependencias
   **solo de test** `ui-test-junit4` (vía Compose BOM), `robolectric:4.12`,
   `androidx.test:core:1.7.0` y `androidx.test.ext:junit:1.3.0`, con
   `isIncludeAndroidResources = true`, para pruebas Compose/Robolectric en JVM;
   no se añadieron pruebas instrumentadas en dispositivo ni dependencias de
   producción. La verificación física/visual se documenta cuando corresponde.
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
   `docs/THIRD_PARTY_NOTICES.md` actualizado. F3 está cerrada; la revisión
   legal final y la validación física con APK Release firmado siguen pendientes
   para una futura Release. No se han implementado NOMINAL_SUM, ingletes
   constructivos, prioridades materiales ni 3D.

## 8. Fuera de alcance (actualizado F6.0, 2026-12-19)

- **3D implementado:** no se implementa en F6; solo se preparan datos,
  identidades, niveles, elevaciones y relaciones para derivarlo en el futuro.
- **Exportación:** DXF (prioritario para intercambio CAD, entidades editables
  en mm con capas/geometría/cotas), SVG (vectorial complementario) y PDF
  vectorial (documentación/impresión) se implementan en F6.12 desde el modelo,
  nunca desde capturas del Canvas. DWG nativo, objetos propietarios AutoCAD y
  edición bidireccional CAD quedan fuera del alcance inicial. Cada formato
  tiene contrato, alcance, limitaciones y pruebas de interoperabilidad en
  §F6.12.1; la selección de bibliotecas se hace tras evaluación en F6.12.
- **BLE:** permanece dentro de F6 en F6.10, cuando niveles y mediciones estén
  preparados, mediante puerto desacoplado en `:app`; no se adelanta a fases
  previas.
- **BIM completo y cálculos de ingeniería:** sin cálculo estructural, térmico,
  acústico, energético, MEP, bibliotecas externas ni servicios en red.
- Cuentas, nube y colaboración siguen fuera de alcance; offline obligatorio.
- Cambios de `compileSdk`/versiones, salvo necesidad justificada y aprobada.
- Refactor de módulos: no se crean módulos nuevos; se usan paquetes dentro de
  `:geometry` y `:app`. Sin dependencias nuevas sin justificación/aprobación.
- F5.4 (caché/culling/lupa/mediciones Android) permanece aplazada hasta
  completar la aplicación; no se reabren fases cerradas.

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

## 10. Auditoría y diseño de arquitectura extensible del editor (2026-12-16, solo lectura)

> **Estado:** auditoría de solo lectura y diseño; **sin implementar**. Rama
> `raw-union-candidate` (commit base `792f0c9`, árbol limpio antes de esta
> actualización documental). No se modificó código, Gradle, dependencias,
> assets ni workflows; no se ejecutó Gradle ni CI; no se hicieron commits,
> push, merges, tags ni releases. Solo se actualizaron
> `docs/PLAN_EDITOR_2D.md` y `docs/PROJECT_STATUS.md`. Las fases N0–N2 quedan
> pendientes de aprobación y de verificación oficial en CI.
> **Método (Karpathy):** inspección de `AGENTS.md`, `docs/PROJECT_STATUS.md`,
> código y Git; cada afirmación se contrastó con archivos y líneas; la
> investigación, el razonamiento y la auditoría crítica se realizaron con
> Nemotron 3.5 Super VL 120B A12B; DeepSeek coordinó y sintetizó. Las
> correcciones de la auditoría se incorporaron a esta propuesta.

### 10.1 Estado real relevado

- **Navegación actual:** `EditorScreen.kt` (2281 líneas) concentra barra
  superior, lienzo, panel contextual y barra inferior. La raíz aplica
  `safeDrawingPadding()` una sola vez (`EditorScreen.kt:137-142`), lo que
  respeta la frontera de insets de `AGENTS.md`. `TopBar` está en
  `EditorScreen.kt:587-678`; `BottomToolBar` en `681-816`; `SelectionPanel` en
  `858-916`, visible solo con borrador, selección, previsualización de
  habitación o categoría Listados (`466-477`).
- **Categorías y herramientas actuales:** `Selection.kt:9-22` define
  `EditorMode` (8 valores: `SELECT`, `WALL`, `RECTANGLE`, `CIRCLE`, `ROOM`,
  `DOOR`, `WINDOW`, `MEASURE`) y `ToolCategory` (5 valores en orden de
  declaración y etiquetas `Dibujo`, `Elementos`, `Edición`, `Medición`,
  `Listados`). `BottomToolBar` itera `ToolCategory.values()` y dibuja las
  herramientas con un `when` por categoría (`EditorScreen.kt:695-795`);
  `categorySymbol` (`843-849`) y `categoryForMode` (`851-856`) están
  hardcodeados en la UI.
- **Cambio de categoría/modo:** el clic de categoría en la UI emite
  `SetToolCategory` y, condicionalmente, `SetMode(SELECT)`
  (`EditorScreen.kt:700-708`). `EditorViewModel.onIntent` (`136-199`) procesa
  34 intents; `setMode` (`263-288`) vuelve a mapear modo→categoría y limpia
  borrador, selección, arrastre, medición, snap y mensajes. El mapeo
  modo→categoría está duplicado entre UI y ViewModel.
- **Estado y ejecución:** `EditorUiState.kt:23-67` es un `data class` plano de
  ~39 campos que mezcla navegación, borrador, medición, arrastre, selección,
  mensajes, listados y unión RAW_UNION. `EditorViewModel.kt` instancia los casos
  de uso existentes y despacha gestos con `when (current.mode)` en
  `tap`, `dragStart`, `dragMove`, `dragEnd` y `confirmDraft`
  (`EditorViewModel.kt:569-744`). Los casos de uso
  (`EditorUseCases.kt`) y `EditHistory` concentran las ediciones atómicas.
- **Menú y ocultación:** no existe menú contextual derecho ni ocultación de la
  barra inferior al seleccionar herramienta; la barra inferior es un `Row` con
  `horizontalScroll` (`EditorScreen.kt:688-693`). No hay manejo del botón
  Atrás en `MainActivity.kt` ni intent de salida de herramienta.
- **Listados:** `ToolCategory.LISTINGS` ya muestra `RoomsListPanel` con edición
  de número/nombre (`EditorScreen.kt:875-879, 1356-1422`) y no asigna modo de
  lienzo (`794`). Es comportamiento existente verificado que debe preservarse,
  no una funcionalidad nueva.
- **Frontera geometría/objetos en el código:** `:geometry` contiene geometría
  topológica y no topológica (`VertexElement`, `WallElement`, `CircleElement`,
  primitivas, `SnapEngine`, `HitTester`, `IntersectionDetector`), el motor
  derivado RAW_UNION con JTS encapsulado y los objetos arquitectónicos
  existentes (`WallOpeningElement` alojado en pared, `RoomElement` derivado de
  paredes, `RoomListing` derivado). Los casos de uso y las transacciones siguen
  siendo la única vía de edición.
- **Pruebas acopladas a la API actual:** `DrawingF1Test`, `EditHistoryTest`,
  `EditorViewModelTest`, `EditorF2Test`, `RoomListingsEditorTest`,
  `WallReuseRoomExpansionEditorTest` y `DraftInfoLabelPlacementTest` usan
  `EditorMode`/`SetMode`; `EditorF2Test.kt:79,83,122` y
  `RoomListingsEditorTest.kt:207-208` usan `ToolCategory`. Cualquier
  renombrado/reordenado debe actualizar estas referencias en el mismo cambio.

### 10.2 Problemas y causas raíz

1. **Acoplamiento categoría–modo–ejecución:** añadir una herramienta exige
   tocar `EditorMode`, `ToolCategory`, `EditorIntent`, `EditorViewModel`,
   `EditorScreen` y pruebas; el mapeo modo→categoría está duplicado y la UI
   orquesta transiciones que pertenecen al ViewModel.
2. **Estado plano y sobrecargado:** los campos de borrador, medición, arrastre
   y previsualización conviven con campos de navegación y snapshot; combinaciones
   inválidas son representables y cada panel/gesto conoce campos concretos.
3. **Nombres y orden no conformes al requisito:** las etiquetas actuales no son
   `Editar, Construir, Medir, Dibujar, Listados` y el orden de declaración del
   enum determina el orden visual.
4. **Ausencia de menú contextual derecho y de ocultación:** no existe superficie
   secundaria de acciones ni regla de ocultación; ocultar barras sin resolver
   `DraftPanel`, salida de herramienta, Atrás e insets puede bloquear al usuario.
5. **Frontera geometría/objetos implícita en herramientas:** `EditorMode` mezcla
   dibujo geométrico (`WALL`, `RECTANGLE`, `CIRCLE`), objetos arquitectónicos
   (`ROOM`, `DOOR`, `WINDOW`), medición (`MEASURE`) y selección (`SELECT`) sin
   declarar el tipo de objetivo de cada herramienta.
6. **Etiquetas y símbolos hardcodeados en UI:** coherente con el estado actual
   (i18n es F5), pero perpetúa que la UI sea la fuente de la estructura de
   navegación.

### 10.3 Principios y límites

- **Sencillez (Karpathy):** reutilizar `ToolCategory` como única fuente de
  categorías —no crear un enum paralelo— y añadir solo metadatos declarativos de
  herramienta; nada de plugin dinámico, DI ni abstracciones no usadas.
- **Compatibilidad:** conservar `:geometry`, casos de uso, transacciones,
  `EditHistory`, RAW_UNION, salvaguardas de fallback, insets y gestos actuales.
  No crear módulos, no añadir dependencias, no tocar Gradle/CI.
- **Fuente única de verdad:** categorías, herramientas y su objetivo viven en un
  catálogo puro; el estado derivado (`activeTool`, `chromeVisible`) se calcula,
  no se duplica. La geometría sigue siendo independiente de la UI y de los
  objetos arquitectónicos.
- **Transiciones controladas:** toda edición mantiene el flujo
  `EditorIntent → EditorViewModel/casos de uso → transacción validada →
  EditHistory → refresh() → EditorUiState`; la UI no muta el modelo.
- **Actualización incremental:** primero catálogo y etiquetas/orden; después UI
  de navegación y menú/ocultación; por último router/handlers y limpieza del
  mapeo legado. Sin reescritura big-bang de los 39 campos.
- **Fuera de alcance de esta auditoría (2026-12-16):** nuevas funcionalidades,
  selección múltiple, cotas F4, persistencia F6, 3D, PDF, BLE, i18n F5,
  cambio de dependencias o de `:geometry`. **Actualizado por F6.0
  (2026-12-19):** la persistencia es F6.1, «F6» es el programa general, y
  PDF/DXF/SVG y BLE entran en F6 (ver §F6); el 3D sigue fuera de
  implementación.

### 10.4 Navegación propuesta

Cinco categorías en la barra inferior fija, en este orden exacto:

| Orden | Categoría | Constante propuesta en `ToolCategory` | Herramientas/acciones | Objetivo (`ToolTarget`) | Comportamiento |
|---|---|---|---|---|---|
| 1 | **Editar** | `EDIT` | Seleccionar (Directa/Múltiple); Transformar (Mover/Copiar/Girar/Simetría); Modificar (Recortar/Alargar/Desfase); acciones contextuales aplicables | `EDIT` | Sin categoría por defecto; menú se abre al tocar; chrome visible |
| 2 | **Construir** | `BUILD` | Paredes (Lineal/Rectangular), Habitaciones, Huecos (Puertas/Ventanas), Suelos, Cubiertas, Pilares y columnas, Escaleras | `ARCHITECTURAL_OBJECT` | Herramientas de lienzo; ocultan chrome al activarse |
| 3 | **Medir** | `MEASURE` | Distancia temporal; Acotación (Lineal/Alineada/Angular/Radial/Diametral); Superficies; Perímetros; Medición láser BLE | `MEASUREMENT` | Herramienta de lienzo; oculta chrome al activarse |
| 4 | **Dibujar** | `DRAWING` | Formas geométricas: Línea, Rectángulo, Círculo, Polilínea, Arco, Polígono, Elipse | `GEOMETRY` | Herramientas de lienzo; ocultan chrome al activarse |
| 5 | **Listados** | `LISTINGS` | Habitaciones, Superficies, Perímetros, Puertas y ventanas, Pilares, Materiales, Mediciones, Informes | `LISTING` | Panel solo con listado seleccionado; chrome visible |

- **Renombrado/reordenado sin duplicar fuente:** se modifica el enum
  `ToolCategory` existente (`EDIT("Editar")`, `BUILD("Construir")`,
  `MEASURE("Medir")`, `DRAWING("Dibujar")`, `LISTINGS("Listados")`, en ese
  orden) y se actualizan en el mismo cambio `Selection.kt`, `EditorScreen.kt`,
  `EditorViewModel.kt` y las pruebas que referencian constantes antiguas. No se
  mantiene un segundo enum ni alias duplicados.
- **Barra inferior fija:** anclada al pie dentro de la raíz con
  `safeDrawingPadding()` aplicado una vez; cinco destinos visibles, objetivos
  táctiles de 48 dp, `contentDescription` y tooltip por pulsación larga. Debe
  poder verificar su contenido/estado por lógica pura; la barra no usa scroll
  horizontal para las cinco categorías. Solo se oculta según la regla de chrome.
- **Menú contextual derecho:** superficie vertical de acciones/herramientas
  anclada al borde derecho dentro del área del lienzo (mismo `Box` que ya está
  bajo la raíz con insets), sin consumir insets dos veces ni alterar el tamaño
  del `Canvas`. Se muestra cuando el chrome de navegación está visible y hay
  acciones; su contenido se deriva de la categoría activa, la selección y el
  estado de interacción. Las acciones son datos puros (`id`, etiqueta,
  habilitado, motivo de deshabilitado); la UI emite un intent, nunca ejecuta
  lógica ni guarda lambdas en el estado. Consume sus propios toques para no
  propagarlos al lienzo. No duplica el panel de propiedades inferior. No debe
  tapar el banner/diagnóstico de fallback RAW_UNION ni los mensajes de error.
- **Ocultación al seleccionar herramienta:** se define como *chrome de
  navegación* = barra inferior + menú contextual derecho. Al activar una
  herramienta de lienzo (`CANVAS`: Dibujar, Construir, Medir) se ocultan ambos; la
  barra superior y el panel de borrador/selección existente permanecen
  accesibles. Mientras hay borrador activo, `DraftPanel` y los botones
  Crear/Cancelar/Terminar siguen visibles y operativos (no se esconden dentro
  del chrome oculto). Se muestra un indicador/HUD persistente de herramienta
  activa con acción de salida; el botón Atrás del sistema se gestiona con
  `BackHandler` en `EditorScreen` (dependencia `activity-compose` ya presente):
  con borrador activo equivale a cancelar el borrador; sin borrador sale de la
  herramienta y vuelve a selección directa. Al finalizar/cancelar/salir, la
  categoría previa permanece activa sin herramienta y el chrome se restaura.
  Listados y Editar no ocultan el chrome. El cambio de tamaño del lienzo al
  ocultar la barra se propaga por `onSizeChanged`→`SetCanvasSize` como hoy,
  manteniendo centro/escala del viewport y sin perder borrador ni selección
  válida.
- **Selección y propiedades:** la selección directa por toque en Editar y el
  panel contextual inferior actual (`SelectionPanel` y subpaneles) se conservan
  sin cambios funcionales; el menú derecho aporta acciones contextuales y
  acceso a herramientas, no reemplaza los campos numéricos.

### 10.5 Arquitectura desacoplada

Flujo de dependencias:

```
UI Compose (EditorScreen, BottomBar, ContextMenu)
   │  EditorUiState + EditorIntent (solo datos puros)
   ▼
EditorViewModel / reducer de navegación
   │  resuelve ToolSpec y deriva chromeVisible
   ▼
ToolRouter -> ToolHandler (sin referencia a ViewModel)
   │  efectos/órdenes de dominio
   ▼
Casos de uso existentes -> transacciones -> EditHistory -> refresh()
   ▼
:geometry (motor puro; sin Android/Compose)
```

**A) Categorías y catálogo de herramientas (puro Kotlin, sin Android/Compose).**

- Se reutiliza `ToolCategory` como única fuente de categorías, con los cinco
  valores y etiquetas de §10.4. `EditorMode` se conserva durante la transición
  como detalle de ejecución de las herramientas de lienzo existentes; la UI deja
  de usarlo como fuente de navegación en N2.
- Catálogo mínimo propuesto:

```kotlin
@JvmInline value class EditorToolId(val value: String)

enum class ToolActivation { CANVAS, INSTANT_ACTION, PANEL }
enum class ToolTarget { GEOMETRY, ARCHITECTURAL_OBJECT, MEASUREMENT, LISTING, EDIT }

data class EditorToolSpec(
    val id: EditorToolId,
    val category: ToolCategory,
    val activation: ToolActivation,
    val target: ToolTarget,
    val legacyMode: EditorMode? = null // solo transición N0-N2
)

object EditorToolCatalog {
    val specs: List<EditorToolSpec>
    fun toolsIn(category: ToolCategory): List<EditorToolSpec>
    fun specForMode(mode: EditorMode): EditorToolSpec?
    fun categoryForMode(mode: EditorMode): ToolCategory?
}
```

  Las etiquetas/símbolos de presentación pueden permanecer en la capa UI
  asociadas al `EditorToolId` mientras i18n siga siendo F5; no se introduce
  `@StringRes` en el catálogo puro. `legacyMode` es un puente temporal, no una
  segunda fuente de verdad: solo el catálogo mapea modo↔herramienta y se
  elimina al completar N2. Las herramientas actuales se mapean 1:1
  (`SELECT`→Editar, `ROOM`→Crear habitación, `DOOR`/`WINDOW`→Colocar,
  `MEASURE`→Medir distancia, `WALL`/`RECTANGLE`/`CIRCLE`→Dibujar;
  `LISTINGS` es panel sin `EditorMode`).

**B) Estados desacoplados y derivados.**

- Se separa conceptualmente el estado en: navegación (`ToolCategory`,
  herramienta activa, `chromeVisible` derivado), selección (`Selection`),
  interacción/borrador (borrador de pared/rectángulo/círculo, previsualización
  de habitación, medición, arrastre de vértice), documento/snapshot y
  retroalimentación (errores, undo/redo).
- En la primera implementación (N1) no se reescriben los 39 campos: se calcula
  `activeTool` y `chromeVisible` desde catálogo + `mode`/`toolCategory` actuales,
  con funciones puras probadas. No se duplica un booleano de ocultación en la
  UI.
- La migración a un `InteractionState` sellado (`Idle`, `WallDraft`,
  `RectangleDraft`, `CircleDraft`, `RoomPreview`, `Measure`, `VertexDrag`) es
  un objetivo de N2b opcional, solo si reduce el estado inválido sin aumentar
  el riesgo; requiere migrar `refresh()`, `onIntent` y los paneles. No es
  requisito para aceptar N1.

**C) Menú contextual como modelo puro.**

```kotlin
data class ContextActionSpec(
    val id: String,
    val label: String,
    val enabled: Boolean,
    val disabledReason: String? = null
)

fun contextActions(
    category: ToolCategory,
    selection: Selection,
    interaction: InteractionStateView // vista pura de disponibilidad
): List<ContextActionSpec>
```

La UI traduce `id` a `EditorIntent`; las acciones disponibles se prueban con
JUnit sin Compose (p. ej. Eliminar deshabilitado con `Selection.None`, Invertir
cara solo con `Selection.Opening`).

**D) Ejecución desacoplada (N2).**

- `ToolRouter` recibe el `EditorToolId` activo y enruta eventos de gesto a un
  `ToolHandler`; el contrato no recibe `EditorViewModel`, sino un contexto
  inmutable/lectura y devuelve efectos/transiciones. Los handlers invocan los
  casos de uso existentes (o el ViewModel ejecuta los efectos devueltos) y
  conservan atomicidad, `validatePlan`, `EditHistory` y rollback. No se
  reescriben casos de uso ni `:geometry`.
- Contrato orientativo:

```kotlin
interface ToolHandler {
    val id: EditorToolId
    fun onEnter(context: ToolContext): ToolOutcome
    fun onTap(world: Point2D, context: ToolContext): ToolOutcome
    fun onDragStart(world: Point2D, context: ToolContext): ToolOutcome
    fun onDragMove(world: Point2D, context: ToolContext): ToolOutcome
    fun onDragEnd(context: ToolContext): ToolOutcome
    fun onConfirm(context: ToolContext): ToolOutcome
    fun onCancel(context: ToolContext): ToolOutcome
    fun onExit(context: ToolContext): ToolOutcome
}
```

  `ToolOutcome` expresa cambios de estado y, como máximo, una orden de caso de
  uso a ejecutar por el coordinador; los handlers son testeables en JVM. Las
  acciones instantáneas del menú (Eliminar, Invertir cara) llaman directamente
  a los casos de uso existentes; `LISTINGS` es panel, no handler de lienzo.
- Intents: se conservan `SetMode`/`SetToolCategory` como puente durante N0–N1;
  se añaden `ExitTool` (o reutilización documentada de `CancelDraft` +
  `SetMode(SELECT)`) y `InvokeContextAction(id)`. En N2 se introduce
  `SelectTool(EditorToolId)` y se retira `EditorMode` de la UI y el mapeo
  duplicado (`categoryForMode` en UI, `setMode` como fuente de categoría).

**E) Frontera geometría independiente / objetos arquitectónicos.**

| Capa | Contenido actual/futuro | Herramientas | Regla |
|---|---|---|---|
| Geometría independiente | Vértices, paredes, círculo no topológico, primitivas, snapping/hit-test/intersecciones/medición, RAW_UNION derivado | Dibujar (pared, rectángulo, círculo) | No conoce semántica arquitectónica; no contiene UI ni objetos de mobiliario |
| Objetos arquitectónicos | Huecos (`WallOpeningElement`: puerta/ventana/paso alojados en pared con offset/cara), habitaciones (`RoomElement` derivado de paredes; número/nombre; `RoomListing`) | Construir (habitaciones, puertas, ventanas), Listados | Referencian geometría por IDs/anclas; no duplican coordenadas ni mutan directamente; siempre vía casos de uso/transacciones |
| Futuro (no implementar) | Objetos/mobiliario alojados por referencia/placement | — | Fuera de alcance; si se añade, no entra en RAW_UNION ni en contornos sin fase y validación explícitas |

- El catálogo declara `ToolTarget` para que la separación sea comprobable y
  extensible sin mezclar dibujo geométrico con objetos arquitectónicos.
- No se cambian ahora entidades, RAW_UNION, JTS ni el modelo de `:geometry`; la
  frontera se hace explícita en herramientas/estado y se respeta el diseño
  existente de `RoomFaceFinder`, huecos y `WallJoinGeometry`.

### 10.6 Fases siguientes (pendientes de aprobación)

**N0 — Catálogo de herramientas, categorías y estados derivados (puro).**
- Crear `editor/navigation` con `EditorToolSpec`, `EditorToolId`,
  `ToolActivation`, `ToolTarget`, `EditorToolCatalog` y funciones puras de
  navegación (`activeTool`, `chromeVisible`). Reutilizar `ToolCategory` con los
  nombres/orden exactos y actualizar todas las referencias/tests en el mismo
  cambio. Sin cambio de gestos ni de ejecución; el único cambio visible es el
  renombrado/reordenado requerido de categorías.
- Pruebas: 5 categorías en orden exacto; cada herramienta en una sola
  categoría; mapeo 1:1 con modos existentes; `chromeVisible` verdadero en
  Editar/Listados y falso con herramienta `CANVAS`; catálogo sin dependencias
  Android/Compose.

**N1a — Barra inferior fija extraída.**
- Extraer `BottomToolBar` a componente propio dentro de `editor/ui`, anclado al
  pie, con 5 categorías visibles y 48 dp, conservando acciones y
  `contentDescription`/tooltip. Sin nuevo menú todavía. Se mantiene
  `safeDrawingPadding()` único en la raíz.

**N1b — Menú contextual derecho, ocultación de chrome y salida.**
- Añadir el menú contextual derecho dentro del área del lienzo (misma raíz con
  insets) con `contextActions` puro; emitir `InvokeContextAction`.
- Aplicar `chromeVisible`: ocultar barra inferior y menú derecho al activar
  herramienta de lienzo; mantener visibles barra superior, `DraftPanel`,
  `RoomCreationPanel` y botones Crear/Cancelar/Terminar; añadir indicador/HUD de
  herramienta activa y `BackHandler` para cancelar borrador/salir a selección.
  Listados conserva su panel y chrome. Verificar propagación de tamaño
  `onSizeChanged`→`SetCanvasSize` y z-order frente a banners de fallback.
- Pruebas JUnit de estado/acciones/visibilidad y adaptación de pruebas de
  intents; verificación manual en dispositivo documentada (no hay dependencia
  de test Compose; decisión F5 pendiente).

**N2 — Router/handlers y limpieza del mapeo legado.**
- Introducir `ToolRouter`/`ToolHandler` con contrato sin `EditorViewModel`,
  migrar los gestos actuales por herramienta y hacer que acciones contextuales
  usen los casos de uso existentes. Retirar `categoryForMode`/mapeo duplicado y
  `legacyMode` de la UI; `EditorMode` queda como detalle interno o desaparece
  de la UI. Opcional N2b: `InteractionState` sellado si la migración es segura
  y reduce complejidad, sin big-bang.
- Pruebas: delegación de gestos por herramienta, borradores/cancelaciones,
  Undo/Redo sin cambios, fallback RAW_UNION y suites existentes de `:geometry` y
  `:app`.

### 10.7 Archivos afectados en una futura implementación

**Crear (previsto):**
- `app/src/main/java/com/personal/laserplan/editor/navigation/EditorToolCatalog.kt`
  (ids, especificaciones, targets, catálogo y mapeo legado).
- `app/src/main/java/com/personal/laserplan/editor/navigation/EditorNavigation.kt`
  (funciones puras de estado derivado, visibilidad de chrome y acciones
  contextuales).
- `app/src/main/java/com/personal/laserplan/editor/presentation/tools/EditorToolHandler.kt`
  y `EditorToolRouter.kt` (N2).
- `app/src/main/java/com/personal/laserplan/editor/ui/EditorBottomBar.kt`
  (barra inferior extraída, N1a).
- `app/src/main/java/com/personal/laserplan/editor/ui/EditorContextMenu.kt`
  (menú contextual derecho, N1b).
- Tests nuevos: `app/src/test/java/com/personal/laserplan/editor/EditorNavigationTest.kt`
  y `EditorContextMenuTest.kt` (y pruebas de router en N2).

**Modificar (previsto):**
- `app/src/main/java/com/personal/laserplan/editor/Selection.kt` (enum
  `ToolCategory` con nombres/orden requeridos; `EditorMode` legado).
- `app/src/main/java/com/personal/laserplan/editor/presentation/EditorIntent.kt`
  (intents de salida/acciones contextuales; `SelectTool` en N2).
- `app/src/main/java/com/personal/laserplan/editor/presentation/EditorUiState.kt`
  (estado derivado de navegación/chrome; agrupación progresiva).
- `app/src/main/java/com/personal/laserplan/editor/presentation/EditorViewModel.kt`
  (delegación a catálogo/router; retirar mapeo duplicado en N2).
- `app/src/main/java/com/personal/laserplan/editor/ui/EditorScreen.kt`
  (extraer barra, renderizar menú derecho, ocultación, HUD/BackHandler,
  eliminar `when`/mapeos de categoría duplicados).
- Tests existentes con referencias a categorías/modos: `EditorF2Test.kt`,
  `RoomListingsEditorTest.kt`, `DrawingF1Test.kt`, `EditHistoryTest.kt`,
  `EditorViewModelTest.kt`, `WallReuseRoomExpansionEditorTest.kt`,
  `DraftInfoLabelPlacementTest.kt` (solo adaptación de API/estado, sin cambiar
  expectativas de dominio).
- Documentación: este archivo y `docs/PROJECT_STATUS.md`.

**No se prevé modificar:** `geometry/**`, `EditorUseCases.kt`,
  `EditHistory.kt`, `gradle/**`, `app/build.gradle.kts`,
  `.github/workflows/**`, `MainActivity.kt` (si el back se gestiona con
  `BackHandler` en `EditorScreen`; si se usara `onBackPressedDispatcher`,
  habría que incluirlo).

### 10.8 Riesgos y mitigaciones

| Riesgo | Impacto | Mitigación |
|---|---|---|
| Renombrar/reordenar `ToolCategory` rompe compilación de UI/tests | Medio | Cambio atómico con lista explícita de referencias y tests en N0; sin enums duplicados |
| Ocultar chrome deja sin controles durante borrador | Alto | Mantener `DraftPanel`/`RoomCreationPanel` fuera del chrome oculto; HUD con salida; `BackHandler`; pruebas de estado |
| Botón Atrás no gestionado o sale de la app durante borrador | Medio | `BackHandler` en `EditorScreen` habilitado solo con herramienta/borrador; cancelar borrador o salir a selección; prueba de intents y verificación manual |
| Menú derecho tapa diagnósticos/fallback RAW_UNION o insets | Alto | Menú dentro de la raíz con `safeDrawingPadding` aplicado una vez, z-order bajo banners, consumo de toques, verificación y criterio de aceptación |
| Duplicación transitoria `EditorMode`/catálogo o `categoryForMode`/`setMode` | Medio | Catálogo como único mapeo; puente explícito con retirada en N2; tests de fuente única |
| Re-layout del canvas al ocultar barra pierde borrador/desplaza viewport | Medio | Mantener `onSizeChanged`→`SetCanvasSize` actual; preservar centro/escala y borrador; pruebas de cambio de tamaño |
| `Listados` o `Editar` ocultan chrome por error | Medio | `ToolActivation` declarativo (`PANEL`/`EDIT` no `CANVAS`) y pruebas para las cinco categorías |
| Migración a `InteractionState` sellado se vuelve big-bang | Alto | No es requisito de N0/N1; N2b opcional, incremental, con pruebas de regresión; mantener campos actuales hasta entonces |
| Acoplamiento residual UI–modelo | Medio | Mantener regla existente: UI no importa `GeometryModel` ni muta; ampliar a primitivas en el futuro solo si una fase lo justifica |
| Verificación visual no automatizada | Medio | Pruebas JUnit de estado/acciones/visibilidad; verificación manual documentada en dispositivo; CI oficial de compilación/lint/tests |
| Regresión funcional en gestos/undo/redo/fallback | Alto | No tocar `:geometry`/casos de uso; conservar pruebas existentes; ejecutar CI oficial antes de cerrar cada fase |

### 10.9 Criterios de aceptación (histórico de la propuesta 2026-12-16; implementación posterior en §11–§12)

> **Nota de reconciliación:** estos criterios conservan el registro de la
> propuesta. Fueron satisfechos en §11–§12 o superados por decisiones
> posteriores: Paredes → Lineal no usa botones Crear/Cancelar/Terminar (solo
> «Salir»), y las pruebas Compose/Robolectric de test se añadieron en F5.1/F5.2
> (no se mantiene la limitación de «no hay test Compose UI»).

- [ ] La barra inferior muestra las cinco categorías exactas, en orden:
      Editar, Construir, Medir, Dibujar, Listados; al iniciar ninguna categoría seleccionada;
      Listados conserva su panel de habitaciones sin ocultar chrome.
- [ ] La barra inferior es un componente fijo anclado al pie, con cinco
      destinos visibles, objetivos de 48 dp, `contentDescription`/tooltip y
      `safeDrawingPadding()` aplicado una sola vez.
- [ ] Existe un menú contextual derecho con acciones derivadas de categoría,
      selección y estado; sus acciones son datos puros y deshabilitan con motivo
      cuando no aplican; no duplica propiedades ni tapa errores/fallback.
- [ ] Al seleccionar una herramienta de lienzo (Dibujar, Construir, Medir) se
      ocultan barra inferior y menú derecho, permanecen accesibles barra
      superior, `DraftPanel`/`RoomCreationPanel` y botones Crear/Cancelar/
      Terminar, y existe salida clara por HUD y por Atrás; al finalizar/cancelar/
      salir se restaura el chrome y la categoría previa sin herramienta.
- [ ] Ocultar/mostrar chrome no pierde borrador ni selección válida y el
      redimensionado del canvas se propaga por `SetCanvasSize` manteniendo
      centro/escala del viewport.
- [ ] Ningún composable de `editor/ui` importa `GeometryModel` ni muta el
      modelo; todas las ediciones siguen pasando por casos de uso, transacciones
      y `EditHistory`.
- [ ] El catálogo distingue explícitamente `GEOMETRY`,
      `ARCHITECTURAL_OBJECT`, `MEASUREMENT`, `LISTING` y `EDIT`; no se mezclan
      herramientas de dibujo geométrico con objetos arquitectónicos.
- [ ] `:geometry`, JTS/RAW_UNION, fallback, Undo/Redo y casos de uso no cambian
      de comportamiento; suites existentes de `:geometry` y `:app` verdes en CI
      oficial (`:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
      `:app:assembleDebug`).
- [ ] No se añaden módulos ni dependencias; la verificación visual del menú y
      de la ocultación se documenta en dispositivo (no hay test Compose UI en
      esta fase) y la lógica de estado/acciones tiene pruebas JUnit.
- [ ] `docs/PLAN_EDITOR_2D.md` y `docs/PROJECT_STATUS.md` reflejan el estado
      real; sin commits/push/merges/tags/releases sin autorización expresa.

### 10.10 Dictamen de auditoría y estado

- **Auditoría crítica Nemotron 3.5 Super VL 120B A12B:** la propuesta inicial
  fue válida como dirección, con bloqueantes y observaciones corregidos en esta
  versión: reutilizar `ToolCategory` como fuente única (sin enum paralelo),
  actualizar referencias/tests en el mismo cambio, conservar
  `setMode`/`categoryForMode` como puente hasta N2, mantener `DraftPanel` y
  controles de borrador fuera del chrome oculto, gestionar Atrás y su
  verificación, integrar el menú dentro de la raíz con insets únicos y sin tapar
  diagnósticos, no convertir `InteractionState` sellado en big-bang, y separar
  N0/N1a/N1b/N2 con criterios de aceptación verificables.
- **Estado de esta entrega (histórico de 2026-12-16):** solo documentación;
  diseño pendiente de aprobación e implementación futura. Posteriormente la
  navegación se implementó y corrigió (§11–§12), F3/F4/F5.0–F5.2.3 se cerraron
  y F6.1/F6.2 se completaron; el estado vigente está en la cabecera de este
  documento y en `docs/PROJECT_STATUS.md`.

## 11. Implementación de arquitectura de navegación y herramientas (2026-12-17, rama `raw-union-candidate`)

> **Estado:** implementación en rama `raw-union-candidate`; verificación
> oficial en CI y artefacto registrados en `docs/PROJECT_STATUS.md` tras la
> ejecución. No se fusiona a `main`; sin tags ni releases. Se conservan
> `:geometry` (RAW_UNION/topología/habitaciones/huecos), casos de uso,
> transacciones, `EditHistory` y Undo/Redo; las únicas adiciones en
> `:geometry` son primitivas no topológicas independientes para Dibujar
> (`RectangleElement`, creación de `SegmentElement`) y sus validaciones.

### 11.1 Organización implementada

- **Barra inferior fija** (`EditorBottomBar.kt`) con las cinco categorías
  exactas y en orden obligatorio: **Editar, Construir, Medir, Dibujar,
  Listados**. Cada destino ocupa el mismo ancho, tiene objetivo táctil mínimo
  de 48 dp, icono, nombre visible, `contentDescription` y sin scroll
  horizontal. `ToolCategory` es la única fuente de categorías.
- **Catálogo declarativo** (`editor/navigation/EditorNavigationModel.kt`):
  `EditorToolSpec`, `EditorModalitySpec`, `EditorToolId`, `ToolActivation`
  (`CANVAS`, `INSTANT_ACTION`, `PANEL`), `ToolTarget` (`GEOMETRY`,
  `ARCHITECTURAL_OBJECT`, `MEASUREMENT`, `LISTING`, `EDIT`) y
  `ToolAvailability` (`AVAILABLE`, `PLANNED`). Reutiliza `ToolCategory`; no hay
  enum de categorías paralelo. Cada modalidad tiene identidad, icono, nombre,
  descripción accesible, modo legado opcional y disponibilidad propia.
- **Agrupación y modalidades:**
  - Construir → **Paredes** → `Lineal` y `Rectangular` (disponibles; ambas crean
    `WallElement` reales mediante casos de uso; Rectangular reutiliza paredes).
  - Construir → **Habitaciones** (disponible); **Huecos** → Puertas /
    Ventanas (disponibles); **Suelos**, **Cubiertas**, **Pilares y columnas**
    (Pilar circular / Columna rectangular) y **Escaleras** (planificadas,
    deshabilitadas y etiquetadas como próximas).
  - Medir → **Distancia temporal** → Manual (disponible, sin entidad ni
    historial); **Acotación** → Lineal / Alineada / Angular / Radial / Diametral;
    **Superficies** y **Perímetros**; **Medición láser BLE** → Láser BLE
    (planificadas).
  - Dibujar → **Formas geométricas** → Línea / Rectángulo / Círculo (disponibles); Polilínea
    / Arco / Polígono / Elipse (planificadas). El rectángulo de Dibujar crea
    `RectangleElement` no topológico y **nunca** paredes.
  - Editar → **Seleccionar** → Directa (disponible) / Múltiple (planificada);
    **Transformar** → Mover / Copiar / Girar / Simetría; **Modificar**
    → Recortar / Alargar / Desfase (planificadas). Deshacer/Rehacer, Eliminar,
    Invertir cara e Invertir eje de pared (`REVERSE_WALL`) se ofrecen como
    acciones contextuales y en la barra superior.
  - Listados → **Habitaciones** (disponible, overlay de edición de número/nombre
    con superficie/perímetro derivados); **Superficies**, **Perímetros**,
    **Puertas y ventanas**, **Pilares**, **Materiales**, **Mediciones** e
    **Informes** (planificados). Todos dentro de la categoría Listados.
- **Asignación práctica de modalidades**: las modalidades disponibles usan el
  mapeo 1:1 al `EditorMode` legado (`WALL`, `RECTANGLE`, `ROOM`, `DOOR`,
  `WINDOW`, `MEASURE`, `LINE`, `GEOMETRY_RECTANGLE`, `CIRCLE`, `SELECT`) desde
  el catálogo; las planificadas no tienen modo ejecutable y no mutan el estado.
  La UI no determina categorías ni transiciones por `EditorMode`.

### 11.2 Navegación y UX implementadas

- **Menú contextual vertical derecho** (`EditorContextMenu.kt`): se deriva de
  `EditorContextMenuModel.build(NavigationViewState)` (modelo puro sin Compose
  ni lambdas en el estado). Muestra herramientas de la categoría con sus
  modalidades expandibles (icono, nombre, estado seleccionado, descripción
  accesible y `contentDescription`), y acciones contextuales (Eliminar
  selección con confirmación, Invertir cara del hueco, Deshacer/Rehacer en
  Editar) con estado habilitado/motivo. Consume sus propios toques, se integra
  dentro de la raíz con `safeDrawingPadding()` único y respeta el z-order de
  errores, estado y banner de fallback RAW_UNION.
- **Ocultación de chrome**: al activar una herramienta modal de lienzo
  (`ToolActivation.CANVAS` disponible) se ocultan barra inferior y menú
  derecho. Permanecen visibles barra superior, HUD de herramienta activa
  (`ActiveToolHud`, con botón Salir) y los paneles de borrador/confirmación
  existentes (`DraftPanel`, `RoomCreationPanel` con Crear/Cancelar/Terminar).
  Editar y Listados conservan el chrome. `BackHandler` cancela borrador o
  previsualización de habitación y, si no hay borrador, emite `ExitTool`.
  La ranura inferior fija de 52 dp aloja la barra o, cuando el chrome se
  oculta, el HUD de herramienta activa; así ocultar/mostrar chrome no cambia la
  altura del `Canvas` ni provoca saltos de viewport/borrador. El menú derecho
  consume todos los eventos de puntero para no filtrar gestos al lienzo.
- **Estados derivados**: `activeCanvasTool`, `activeCanvasModality`,
  `isCanvasToolActive` e `isNavigationChromeVisible` se calculan desde catálogo
  y modo; no hay booleano de ocultación duplicado en la UI. `SetToolCategory`
  coordina en el ViewModel la salida segura de una herramienta incompatible;
  `ExpandTool`, `ActivateModality`, `InvokeContextAction` y `ExitTool` son
  intents explícitos. En esta fase solo son ejecutables las modalidades con
  `legacyMode` mapeado a `EditorMode`; el resto son `PLANNED` visibles,
  deshabilitadas y etiquetadas como próximas. Ocultar/mostrar chrome conserva
  centro/escala del viewport y borradores; un redimensionado real del lienzo
  (orientación/insets) se propaga por `SetCanvasSize`.
- **Compatibilidad**: `EditorMode` se mantiene como detalle de ejecución de
  gestos y paneles; los tests existentes se adaptaron a las categorías nuevas.
  No se lanzó una migración big-bang a un `InteractionState` sellado.

### 11.3 Geometría independiente y objetos arquitectónicos

- **Dibujar**:
  - `RectangleElement` (nuevo, `:geometry`, no topológico): dos esquinas
    opuestas, área/perímetro derivados, `NonTopologicalElement`; nunca crea
    `WallElement`, vértices, habitaciones ni entra en RAW_UNION.
  - `SegmentElement` mediante `FloorPlan.createSegment` para Línea; rechaza
    degenerados; `CircleElement` existente para Círculo; `HitTester` y
    `Selection` reconocen `Segment` y `Rectangle`; render y borrado seguro
    propios; Undo/Redo por deltas transaccionales.
  - `FloorPlan.validatePlan` valida finitud/área de las nuevas primitivas;
    `GeometryModel.updateMetadata` conserva la inmutabilidad geométrica.
- **Construir**:
  - Paredes Lineal/Rectangular siguen creando `WallElement` reales con vértices
    compartidos, espesor e identidad y reutilización de paredes existentes
    (`CreateWallBetweenUseCase`, `CreateRectangleUseCase`).
  - Habitación permanece sobre cara topológica exacta; puertas/ventanas sobre
    pared; todas las ediciones vía casos de uso/transacciones.
  - Suelo y Cubierta quedan como objetos arquitectónicos `PLANNED` en el
    catálogo con `ToolTarget.ARCHITECTURAL_OBJECT`, listos para incorporar
    geometría, propiedades y relaciones propias (relación con habitaciones y
    superficies en suelo; pendientes, dimensiones y propiedades constructivas
    en cubierta) sin duplicar el modelo ni implementar 3D prematuramente. Su
    implementación funcional queda pendiente y explícita.
- Listados se mantienen derivados (`RoomListing`/`roomListings`) y dentro de
  la categoría Listados; los listados adicionales están planificados.

### 11.4 Estado, ejecución y pruebas

- La resolución de categoría/modalidad/acción está desacoplada en catálogo y
  modelos puros; el despacho de gestos de borrador continúa en
  `EditorViewModel` para no arriesgar RAW_UNION/topología/Undo-Redo (N2
  completo de handlers se pospone; el router de catálogo y acciones ya está
  implementado).
- Pruebas nuevas: `EditorNavigationTest` (categorías/orden, catálogo y
  modalidades, disponibilidad honesta, derivación de chrome/HUD, menú
  contextual, cambio de categoría, rectángulo de Dibujar sin paredes,
  rectángulo de Construir con 4 paredes reales y Undo/Redo, línea no topológica,
  círculo independiente, acciones contextuales, BackHandler/ExitTool,
  preservación de viewport/escala/borrador) y `GeometricPrimitiveTest` en
  `:geometry` (rectángulo/segmento, validación, inmutabilidad de
  `updateMetadata`, hit-test). Se actualizó `EditorF2Test` a las nuevas
  categorías/etiquetas.
- Verificación local diagnóstica (no oficial): `:geometry:test` correcto
  (280 pruebas); `:app:testDebugUnitTest` correcto (119 pruebas);
  `:app:lintDebug` y `:app:assembleDebug` correctos.
- Verificación oficial CI (run `49945617725`, `workflow_dispatch` sobre
  `raw-union-candidate`, commit `a0db02961fdc131009fe22c3a78048c7bca59c93`):
  `success`; `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug` correctos (`BUILD SUCCESSFUL in 6m 36s`). Artefacto
  `LaserPlan-debug` ID `17068270362` (13.536.232 bytes, digest zip
  `sha256:78ce219de92f0e5ab7dc7605a5ef37fbf190362673bb44a9a054c9af3667b855`,
  expira 2026-12-31T01:00:49Z); APK descargado 14.024.880 bytes, SHA-256
  `8fe0b5124a25b200c04efb963d0b6fd32a75d4b66871bc94a53b910737e3851d`;
  metadatos `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`,
  compileSdk 37, targetSdk 36, minSdk 26, firma Android Debug v2 y 4 assets
  `third_party/` de JTS. El commit documental posterior no fue probado por esa
  ejecución.
- Riesgos/pendientes: implementación funcional de herramientas `PLANNED`
  (suelo/cubierta, pilares/escaleras, cotas, áreas/perímetros, BLE, primitivas
  superiores, transformaciones/recorte, selección múltiple, listados
  adicionales); verificación visual/manual en dispositivo; persistencia F6 y
  fases F3/F4/F5 previas; el viewport mantiene centro/escala pero el cambio de
  alto de canvas puede desplazar la posición de pantalla del contenido, según
  el comportamiento estándar de `Viewport.withSize`.

## 12. Auditoría y corrección profesional de navegación (2026-12-17, rama `raw-union-candidate`)

> **Estado:** auditoría y corrección profesional de navegación publicada en
> `raw-union-candidate` (commit `4ed66f9eb2b67dc8086f28a5494658b15dcc37f7`) y
> verificada en CI oficial run `49954362029` (`success`,
> `workflow_dispatch`, job `153973789334`, 5m29s). La auditoría funcional y
> corrección del bloqueo táctil descrita en §12.4 se publicó en el commit
> `1d4be08332993a3a3e2239a976875c7dff7620bb` y se verificó en CI oficial run
> `50079576217` (`success`, job `154396338663`, 5m48s). Verificación física en
> dispositivo real pendiente. Sin merge a `main`, tags ni releases. No se
> añadieron dependencias ni módulos; no se modificaron RAW_UNION, geometría,
> topología, habitaciones, huecos, selección ni historial.

### 12.1 Taxonomía definitiva aprobada

Barra inferior fija, cinco categorías en orden exacto:
**Editar · Construir · Medir · Dibujar · Listados** (`ToolCategory`:
`EDIT`, `BUILD`, `MEASURE`, `DRAWING`, `LISTINGS`). Máximo tres niveles:
categoría → herramienta → modalidad.

- **Editar:**
  - Seleccionar → Directa (disponible, `SELECT`), Múltiple (planificada).
  - Transformar → Mover, Copiar, Girar, Simetría (planificadas).
  - Modificar → Recortar, Alargar, Desfase (planificadas).
  - Acciones contextuales (no son herramientas del catálogo; solo en Editar y
    solo si corresponden a la selección/historial): Eliminar selección,
    Invertir cara del hueco, Invertir eje de pared (`REVERSE_WALL`), Deshacer,
    Rehacer.
- **Construir:**
  - Paredes → Lineal (`WALL`), Rectangular (`RECTANGLE`) disponibles; crean
    `WallElement` reales con topología compartida y reutilización.
  - Habitaciones → Crear habitación (`ROOM`) disponible.
  - Huecos → Puertas (`DOOR`), Ventanas (`WINDOW`) disponibles.
  - Suelos, Cubiertas, Pilares y columnas (Pilar circular / Columna
    rectangular), Escaleras: planificadas (`ARCHITECTURAL_OBJECT`).
- **Medir:**
  - Distancia temporal → Manual (`MEASURE`) disponible.
  - Acotación → Lineal, Alineada, Angular, Radial, Diametral (planificadas).
  - Superficies (planificada), Perímetros (planificada), Medición láser BLE
    (planificada).
- **Dibujar:**
  - Formas geométricas → Línea (`LINE`), Rectángulo (`GEOMETRY_RECTANGLE`),
    Círculo (`CIRCLE`) disponibles; Polilínea, Arco, Polígono, Elipse
    planificadas. El rectángulo de Dibujar crea `RectangleElement` no
    topológico y nunca paredes.
- **Listados:**
  - Habitaciones (disponible, panel overlay de edición de número/nombre con
    superficie/perímetro derivados); Superficies, Perímetros, Puertas y
    ventanas, Pilares, Materiales, Mediciones, Informes (planificados). Todos
    dentro de Listados, nunca como categorías independientes.

Justificación (patrones CAD y normas de nomenclatura técnica en español):
agrupar por intención de modelado (construir objetos del edificio, dibujar
geometría libre, medir/acotar, consultar listados, editar), usar términos
técnicos breves (`Desfase` en lugar de _Offset_, `Simetría` en lugar de
_Reflejar_, `Acotación` en lugar de _Cotas_, `Huecos` para puertas/ventanas),
mantener las acciones contextuales separadas de las herramientas y no superar
tres niveles de profundidad.

### 12.2 Defectos encontrados y causas raíz corregidas

1. **Categoría seleccionada y menú de Editar abiertos al iniciar.**
   `EditorUiState.toolCategory` tenía valor por defecto `EDIT` y
   `EditorScreen` construía/mostraba siempre el menú derecho. Corrección:
   `toolCategory: ToolCategory? = null`; el menú solo se construye/muestra si
   `toolCategory != null`. La barra inferior no resalta ninguna categoría al
   iniciar.
2. **Tocar categoría activaba o cerraba herramientas de forma implícita y no
   permitía cerrar el menú.**
   La UI condicionaba el envío a que la categoría cambiara y el ViewModel
   salía de herramientas/reseteaba contenido. Corrección: `SetToolCategory`
   solo abre o cierra (toggle) el menú de categoría, limpia expansión/listado
   previos y no toca modo, herramienta, selección ni borrador; `CloseMenu`
   explícito; `EditorBottomBar` siempre emite la categoría tocada.
3. **Listados mostraba contenido automáticamente con solo abrir la categoría.**
   `SelectionPanel` incluía `toolCategory == LISTINGS` y `RoomsListPanel`
   aparecía al seleccionar categoría. Corrección:
   `selectedListingToolId: EditorToolId?`; solo al activar expresamente una
   modalidad de listado disponible se abre el overlay;
   `isRoomsListingOpen`; `CloseListing` y toggle; cambiar de categoría o cerrar
   menú limpia el listado. El panel deja de estar en `SelectionPanel` y pasa a
   overlay dentro del `Box` del lienzo, sin cambiar su tamaño/posición.
4. **Apartado genérico «Acciones» y acciones deshabilitadas en todas las
   categorías.** `ContextMenuModel` emitía acciones con estado deshabilitado
   para toda categoría. Corrección: las acciones solo se generan para
   `EDIT`, solo cuando corresponden (Eliminar si hay selección; Invertir cara
   solo con hueco; Deshacer/Rehacer según historial) y no existe el título
   «Acciones»; en Construir/Medir/Dibujar/Listados `actions` está vacío.
5. **Opciones que no responden a toques.** Causa raíz: el contenedor
   `EditorContextMenu` tenía un `pointerInput` global que consumía todos los
   eventos en `PointerEventPass.Final` y las entradas usaban
   `pointerInput + detectTapGestures` dentro de un `verticalScroll`, compitiendo
   por el mismo gesto y pudiendo consumir/cancelar taps; además la UI impedía
   ciertos toggles. Corrección: eliminado el consumidor global; las entradas
   del menú y la barra usan `Modifier.clickable` estándar; el menú permanece
   como overlay superior dentro del `Box` del lienzo (sin scroll horizontal en
   barra inferior), con descripciones accesibles y cierre explícito.
6. **Cambios de tamaño/posición del lienzo al navegar.** Se mantiene la ranura
   inferior fija de 52 dp que alterna barra/HUD sin cambiar la altura del
   `Canvas`; abrir menú o mostrar el listado de habitaciones ocurre como
   overlay dentro del `Box`; `safeDrawingPadding()` se aplica una sola vez.
7. **Nomenclatura y agrupaciones no profesionales/coherentes.** Corregido:
   categoría `Objetos` → `Construir`; `Pared` → `Paredes`; `Puertas y ventanas`
   → grupo `Huecos` (Puertas/Ventanas); `Cotas` → `Acotación`; `Formas` →
   `Formas geométricas`; `Áreas y perímetros` → `Superficies` y `Perímetros`;
   `Reflejar` → `Simetría`; `Offset` → `Desfase`; `Recortar y alargar` →
   `Modificar`; Listados separados en Habitaciones, Superficies, Perímetros,
   Puertas y ventanas, Pilares, Materiales, Mediciones e Informes. Las
   herramientas/modalidades no implementadas se muestran deshabilitadas y
   etiquetadas «(próximamente)»; los grupos planificados solo se expanden para
   consultar sus modalidades.

### 12.3 Pruebas y verificación

- Tests nuevos/actualizados: `EditorNavigationTest` cubre estado inicial sin
  categoría/menú; taxonomía/agrupaciones/disponibilidad; abrir/cerrar menú sin
  activar herramientas ni contenido; apertura explícita/cierre/toggle de
  Listados; expansión de grupos y activación real de modalidades; acciones
  contextuales solo en Editar y solo aplicables; herramientas planificadas no
  ejecutables; estado derivado de chrome/HUD; categoría con herramienta activa;
  rectángulo de Dibujar sin paredes y rectángulo de Construir con paredes
  reales; línea/círculo; Back/CloseMenu/CloseListing; viewport/escala/borrador;
  acciones contextuales Undo/Redo/Eliminar.
  `EditorF2Test` y `RoomListingsEditorTest` adaptados a la categoría nullable y
  apertura explícita del listado.
- Verificación local diagnóstica (no oficial): `:app:compileDebugKotlin` y
  `:app:testDebugUnitTest` correctos con **121 pruebas** de `:app`; `:geometry`
  conserva sus 280 pruebas (sin cambios en esta corrección).
- Verificación oficial CI (run `49954362029`, `workflow_dispatch` sobre
  `raw-union-candidate`, commit `4ed66f9eb2b67dc8086f28a5494658b15dcc37f7`):
  `success`; `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug` y upload de APK correctos; job `153973789334` en 5m29s.
  Artefacto `LaserPlan-debug` ID `17070704930` (13.539.254 bytes, digest zip
  `sha256:9b935dc3562701f7397ef218f15dc47718807237cba7bbd22c9842072090cdd8`,
  expira 2026-12-31T01:57:35Z); APK descargado 14.024.880 bytes, SHA-256
  `1a0ead787634fd07d153fb8f8faa1e5dc65c9bab52ea7b72f611421bbd029066`;
  metadatos `com.personal.laserplan`, versionCode 1, versionName 0.1.0,
  compileSdk 37, targetSdk 36, minSdk 26, firma Android Debug v2 y 4 assets
  `third_party/` de JTS. El commit documental posterior no fue probado por esa
  ejecución.
- Pendientes: verificación manual en dispositivo de apertura/cierre de menús,
  toques, HUD y overlay; herramientas `PLANNED` sin implementar (suelos,
  cubiertas, pilares, escaleras, acotación, superficies/perímetros, BLE,
  polilínea/arco/polígono/elipse, transformaciones/recorte/desfase, selección
  múltiple, listados adicionales); persistencia F6 y fases F3/F4/F5.

### 12.4 Auditoría funcional y recuperación de herramientas (2026-12-17)

> **Estado:** implementado, publicado en `raw-union-candidate` (commit
> `1d4be08332993a3a3e2239a976875c7dff7620bb`) y verificado en CI oficial run
> `50079576217` (`success`, `workflow_dispatch`, job `154396338663`, 5m48s).
> Sin merge a `main`, tags ni releases. El commit documental posterior que
> registra esta evidencia no fue probado por esa ejecución. Verificación física
> en dispositivo Android con gestos reales pendiente.

#### Causa raíz

En `EditorScreen.kt` el gestor de punteros del Canvas tenía una guarda global:
```kotlin
if (isContextMenuOpen || isRoomsListingOpen) { ignorar gesto; return }
```
`EditorUiState.isContextMenuOpen` se definía como `toolCategory != null`, y al
activar cualquier herramienta modal `activateModality()/setMode()` conservaban
`toolCategory = category` aunque el chrome se ocultara (`isNavigationChromeVisible
= false`). Resultado: TODOS los gestos del Canvas estaban bloqueados con cualquier
herramienta activa (WALL, RECTANGLE, ROOM, DOOR, WINDOW, MEASURE, LINE,
GEOMETRY_RECTANGLE, CIRCLE) y también la selección directa con el menú Editar
visible.

#### Corrección aplicada

1. **EditorUiState.kt:** `isContextMenuOpen = toolCategory != null && isNavigationChromeVisible`.
   El menú solo está abierto y bloquea el Canvas cuando el chrome de navegación
   realmente se muestra (barra inferior y menú contextual derecho).

2. **EditorUiState.kt:** `isCanvasPointerBlockedByOverlay(pointerInContextMenu, pointerInListingOverlay)`
   = `(isContextMenuOpen && pointerInContextMenu) || (isRoomsListingOpen && pointerInListingOverlay)`.
   Helper puro testeable: solo bloquea el puntero si cae dentro del área visible
   del overlay; fuera de sus bounds el Canvas sigue operativo.

3. **EditorScreen.kt:** bounds en coordenadas root con `onGloballyPositioned { it.boundsInRoot() }`
   para Canvas, overlay de Listados y menú contextual; el down del Canvas se convierte
   a root (`downPos + canvasBounds.topLeft`) y se consulta el helper. El menú y el
   overlay se envolvieron en Box para medir sus bounds. Se mantiene `Modifier.clickable`
   estándar en menú y barra inferior; sin consumidor global de punteros.

#### Inventario/clasificación funcional

**IMPLEMENTADAS Y FUNCIONALES (11 modalidades):**

| Categoría → Herramienta → Modalidad | Tipo | Comportamiento |
|--------------------------------------|------|----------------|
| Editar → Seleccionar → Directa | SELECT | HitTester funcional |
| Construir → Paredes → Lineal | WALL | WallElement real, vértices compartidos |
| Construir → Paredes → Rectangular | RECTANGLE | WallElement real, reutilización |
| Construir → Habitaciones → Crear | ROOM | Preview, confirmación, Undo/Redo |
| Construir → Huecos → Puertas | DOOR | WallOpeningElement, acciones contextuales |
| Construir → Huecos → Ventanas | WINDOW | WallOpeningElement, acciones contextuales |
| Medir → Distancia temporal → Manual | MEASURE | Sin mutar modelo/historial |
| Dibujar → Formas → Línea | LINE | SegmentElement, seleccionable, borrable |
| Dibujar → Formas → Rectángulo | GEOMETRY_RECTANGLE | RectangleElement, sin paredes |
| Dibujar → Formas → Círculo | CIRCLE | CircleElement, seleccionable, borrable |
| Listados → Habitaciones | PANEL | Overlay editable de número/nombre, área/perímetro derivados y Undo/Redo |

**ACCESOS CONTEXTUALES IMPLEMENTADOS:**

| Acción | Condición | Comportamiento |
|--------|-----------|----------------|
| Eliminar selección | Hay selección | Borrado con Undo/Redo |
| Invertir cara del hueco | Selection.Opening | Cambio de cara, Undo/Redo |
| Invertir eje de pared | Selection.Wall | Inversión de eje (`REVERSE_WALL`), Undo/Redo |
| Deshacer | canUndo | Revierte último delta |
| Rehacer | canRedo | Reaplica delta revertido |

**PENDIENTES (PLANNED, muestran «(próximamente)», no ejecutables):**

- Editar: Selección Múltiple, Transformar (Mover, Copiar, Girar, Simetría), Modificar (Recortar, Alargar, Desfase)
- Construir: Suelos, Cubiertas, Pilares y columnas, Escaleras
- Medir: Acotación (Lineal, Alineada, Angular, Radial, Diametral), Superficies, Perímetros, Medición láser BLE
- Dibujar: Polilínea, Arco, Polígono, Elipse
- Listados: Superficies, Perímetros, Puertas y ventanas, Pilares, Materiales, Mediciones, Informes

#### Pruebas

- **27 nuevas pruebas** en `app/src/test/java/com/personal/laserplan/editor/EditorToolFunctionalAuditTest.kt`:
  - Invariantes de bloqueo táctil
  - Recorrido de activación por catálogo de las 11 modalidades AVAILABLE
  - Ejecución real por intents (tap y arrastre) de pared lineal/rectangular
  - Creación de habitaciones (preview/cancel/confirm/Undo/Redo)
  - Puertas/ventanas (tipo, pared, dimensiones, FlipOpeningFace/DeleteSelection, Undo)
  - Medición temporal (sin mutar modelo/historial)
  - Línea/rectángulo geométrico/círculo (tap y arrastre, primitivas independientes)
  - Selección directa con menú Editar abierto
  - Listado Habitaciones
  - TODAS las modalidades PLANNED no son ejecutables

- **Verificación local diagnóstica:**
  - `:app:compileDebugKotlin` ✓
  - `:app:testDebugUnitTest` ✓ (148 pruebas en `:app`)
  - `:geometry` conserva sus 280 pruebas sin cambios
- **Verificación oficial CI (run `50079576217`):** `workflow_dispatch` sobre
  `raw-union-candidate`, commit `1d4be08332993a3a3e2239a976875c7dff7620bb`,
  `success`; `:geometry:test`, `:app:testDebugUnitTest`, `:app:assembleDebug`,
  `:app:lintDebug` (`BUILD SUCCESSFUL in 5m 23s` en la tarea Gradle) y
  `Upload debug APK` correctos; job `154396338663` en 5m48s. Única anotación no
  bloqueante: Gradle 9.6.0 out-of-date. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/50079576217
- **Artefacto `LaserPlan-debug` (run `50079576217`):** ID `17130115645`
  (13.543.350 bytes en API; digest zip
  `sha256:62992f70739381c1e18af4fb4bbe6dbcf3d4e415d78512c801755b0993b0519a`,
  creado 2026-12-17T14:51:33Z, expira 2026-12-31T14:51:31Z); APK descargado
  14.041.264 bytes, SHA-256
  `76a7382891efe7b237c1e88dd4e6bb21448d66acf032cd470750624ccc779ac5`
  (descarga repetida con el mismo SHA-256; `unzip -t` sin errores). Metadatos
  `com.personal.laserplan`, versionCode 1, versionName 0.1.0, compileSdk 37,
  targetSdk 36, minSdk 26, firma Android Debug v2 (certificado SHA-256
  `be7747b0d85a4faad027cc82ffc6ade54597e2ef24d8a8a1821dff30afc820ce`) y 4
  assets `assets/third_party/` de licencias/avisos JTS 1.20.0.

#### Auditoría Nemotron 3.5 Super VL 120B

Auditó el diagnóstico previo y auditoría final de forma independiente. **Sin bloqueantes**;
confirma solución determinista y clasificación. Recomienda documentar y deja como no
bloqueante la falta de prueba instrumentada Compose (no hay dependencia de test UI
ni dispositivo).

#### Pendientes

- Verificación manual en dispositivo real con gestos (toques, arrastres, HUD, overlay)
- Herramientas PLANNED mencionadas arriba
- Persistencia F6 y fases F3/F4/F5
- Persistencia local (F6)
- Fases anteriores F3/F4/F5 (si no están cerradas)
- No se tocó `main`, `:geometry`, RAW_UNION, topología, historial, dependencias ni módulos

### 12.5 Implementación F0 de navegación y separación categoría/menú (2026-12-17)

> **Estado:** implementado, publicado en `raw-union-candidate` (commit
> `ed32c40a12b7c14772673db26af750a8e0488e20`) y verificado en CI oficial run
> `50128092390` (`success`, `workflow_dispatch`, job `154567710651`, 7m18s).
> Sin merge a `main`, tags ni releases. El commit documental posterior que
> registra esta evidencia no fue probado por esa ejecución. Verificación
> física en dispositivo Android pendiente. No se modificaron geometría,
> RAW_UNION, gestos de paredes, primitivas, representación, dependencias ni
> módulos.

#### Causas raíz corregidas

1. `EditorUiState.toolCategory` se usaba simultáneamente como categoría
   seleccionada en la barra inferior y como categoría del menú contextual
   abierto; además `isContextMenuOpen` no excluía el listado de Habitaciones.
2. `activateModality("edit.selection.direct")` no ejecutaba una activación
   terminal: fijaba `toolCategory = EDIT` y dejaba el menú abierto, sin limpiar
   borradores, previews, medición ni arrastre.
3. `exitTool()`/`setMode(SELECT)` conservaban `toolCategory`, de modo que al
   salir de una herramienta reaparecía el menú contextual derecho.
4. El gestor de punteros usaba `pointerInput(Unit)`; un cambio de modo no
   cancelaba el gesto activo en curso.

#### Cambios implementados

- `EditorUiState`: nuevos campos separados `selectedCategory` y
  `openMenuCategory`; `contextMenuCategory` deriva la categoría visible;
  `isContextMenuOpen = openMenuCategory != null && isNavigationChromeVisible &&
  !isRoomsListingOpen`. El helper de bloqueo selectivo de puntero se mantiene.
- `EditorToolCatalog`: constante `directSelectionModalityId` reutilizada por la
  modalidad Directa.
- `EditorViewModel.activateModality`/`activateDirectSelection`: Directa pone
  `mode = SELECT`, cierra el menú (`openMenuCategory = null`), limpia
  borradores, preview de habitación, medición, arrastre y estados transitorios,
  conserva `selectedCategory = EDIT` y la selección válida normalizada contra
  el snapshot; no ejecuta casos de uso ni toca revisión/historial.
- `EditorViewModel` rama `PANEL`: al abrir Habitaciones mantiene
  `selectedCategory = LISTINGS`, oculta el menú (`openMenuCategory = null`),
  limpia borradores/previews/gestos y mantiene `selectedListingToolId`.
- `EditorViewModel.exitTool`: cancela borradores, previews, medición, arrastre
  y gestos temporales sin crear elementos ni tocar modelo/historial; vuelve a
  `SELECT`, cierra el menú y conserva la categoría seleccionada y la barra
  inferior visible.
- `SetToolCategory`, `CloseMenu`, `CloseListing`, `expandTool` y `SetMode`
  actualizados a la separación categoría/menú; tocar de nuevo la categoría del
  menú abierto lo cierra y deselecciona, abrir un listado oculta el menú, y
  cambiar de modo cierra el menú. `CloseMenu` limpia menú y categoría
  seleccionada; `CloseListing` conserva `selectedCategory = LISTINGS`;
  `ExitTool` sobre `SELECT` conserva el listado abierto y solo cierra el menú.
- `EditorScreen`: el modelo del menú se construye solo desde
  `contextMenuCategory`; el menú se muestra solo si `isContextMenuOpen`; el
  `BackHandler` usa `isContextMenuOpen`; la barra inferior recibe
  `selectedCategory`; `pointerInput(state.mode)` cancela el gesto activo cuando
  cambia el modo.
- `EditorBottomBar`: KDoc actualizado para reflejar que la categoría
  seleccionada puede permanecer activa con el menú cerrado.

#### Pruebas

- Nuevo `EditorF0NavigationTest.kt` con 12 pruebas: estado inicial separado;
  Directa activa SELECT, cierra menú, conserva selección válida y no muta
  modelo/revisión/historial; descarte de selección inválida; limpieza de
  borrador, medición, arrastre de vértice y preview de habitación; listado de
  Habitaciones sin menú contextual y con Listados seleccionado; Salir de
  paredes, línea en arrastre, habitación, medición y SELECT; bloqueo de puntero
  y reapertura de menú.
- Tests existentes actualizados a `selectedCategory`/`openMenuCategory` y a la
  nueva semántica: `EditorNavigationTest`, `EditorToolFunctionalAuditTest`,
  `EditorF2Test`, `RoomListingsEditorTest`.
- Verificación local diagnóstica (no oficial): `:app:testDebugUnitTest` con 160
  pruebas correctas; `:geometry` sin cambios (280 pruebas).
- **Verificación oficial CI (run `50128092390`):** `workflow_dispatch` sobre
  `raw-union-candidate`, commit `ed32c40a12b7c14772673db26af750a8e0488e20`,
  `success`; job `154567710651` "Build, tests and APK" (2026-12-17T18:36:52Z–
  18:44:10Z, 7m18s); `:geometry:test`, `:app:testDebugUnitTest`,
  `:app:assembleDebug`, `:app:lintDebug` (`BUILD SUCCESSFUL in 6m 42s` en la
  tarea Gradle) y `Upload debug APK` correctos; única anotación no bloqueante:
  Gradle 9.6.0 out-of-date. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/50128092390
- **Artefacto `LaserPlan-debug` (run `50128092390`):** ID `17152250861`
  (13.544.419 bytes en API; digest zip
  `sha256:9b02df93c91fe5ee8bab461c98050295abdfef2beea231d653084809c56a7b93`,
  creado 2026-12-17T18:44:06Z, expira 2026-12-31T18:44:03Z); APK descargado
  14.041.264 bytes, SHA-256
  `720d4405ba35a74dae257e3a5c73bea8ce0e760813bc8c826f23ad83aae0b7bf`
  (descarga repetida con el mismo SHA-256; `unzip -t` sin errores). Metadatos
  `com.personal.laserplan`, versionCode 1, versionName 0.1.0, compileSdk 37,
  targetSdk 36, minSdk 26, firma Android Debug v2 (certificado SHA-256
  `d8929cf721a3306b7a71c163352f3dcaa9ae4adba8e761b71e327d00ea66abd9`) y 4
  assets `assets/third_party/` de licencias/avisos JTS 1.20.0.
- **Auditoría Nemotron 3.5 Super VL 120B:** revisión independiente en dos
  partes; sin bloqueantes. Confirmó consistencia de estados/transiciones,
  Directa, Listados, ExitTool y bloqueo de puntero; señaló ambigüedades menores
  sobre `CloseMenu` y `ExitTool` en SELECT con listado, resueltas documentando
  el comportamiento y añadiendo la prueba de regresión correspondiente. Riesgo
  bajo no bloqueante: `pointerInput(state.mode)` reinicia el detector si cambia
  el modo durante un gesto (no se cambia sin evidencia).

### 12.6 Relleno opcional de rectángulos y círculos (Fase 2, 2026-12-17)

> **Estado:** implementado, publicado en `raw-union-candidate` (commit
> `185cc54e06d0d7ff6bb942a3050c6ff6b567bd19`) y verificado en CI oficial run
> `50165764050` (`success`, `workflow_dispatch`, job `154700430753`, 5m27s).
> Sin merge a `main`, tags ni releases. El commit documental posterior que
> registra esta evidencia no fue probado por esa ejecución. Verificación física
> en dispositivo Android pendiente.

- **Modelo `:geometry`:** `FillStyle(colorArgb: Long)` puro (ARGB 32 bits,
  validado, sin Android/Compose). `RectangleElement` y `CircleElement` añaden
  `fill: FillStyle? = null` al final de sus parámetros; `null` = sin relleno.
  `FloorPlan.createGeometricRectangle`/`createCircle` y los casos de uso de
  creación aceptan `fill` opcional. `GeometryModel.updateMetadata` admite `fill`
  como metadato no geométrico; cambiar relleno no altera geometría, ID,
  topología ni hit-testing.
- **Edición e historial:** `SetCircleFillUseCase` y
  `SetRectangleFillUseCase` usan transacción + `validatePlan` + `EditRecorder`
  (`Cambiar relleno de círculo/rectángulo`), por lo que Undo/Redo restaura el
  relleno conservando identidad y geometría. Intents `SetCircleFill` y
  `SetRectangleFill` en `EditorIntent`/`EditorViewModel`.
- **Render:** `EditorPrimitiveRenderPolicy` deriva `PrimitiveRenderStyle`
  (contorno siempre; `fillColorArgb` solo si `fill != null`). Rectángulos y
  círculos dibujan el relleno debajo del contorno; los borradores usan
  `draftPrimitiveRenderStyle()` con relleno nulo y contorno discontinuo.
- **Panel:** `FillPropertyControl` en `CirclePanel`/`RectanglePanel` permite
  activar relleno (primer preset), elegir 4 presets de color accesibles (48 dp,
  `contentDescription`), conservar un color personalizado como «Personalizado»
  y quitar el relleno. `RectanglePanel` recibe `onIntent`.
- **Pruebas:** `FillStyleTest` (5) en `:geometry`; `EditorPrimitiveFillTest` (6)
  y `EditorPrimitiveRenderPolicyTest` (5) en `:app`; regresión existente
  mantenida (`285`/`188` pruebas locales, 0 fallos; `lintDebug` correcto).
- **Auditoría Nemotron 3.5 Super VL 120B:** sin bloqueantes; confirmó
  arquitectura pura, render condicional, panel accesible, Undo/Redo y no
  alteración de paredes/RAW_UNION/topología/hit-testing. Observaciones no
  bloqueantes: `updateMetadata` sin historial (la UI usa use cases con
  recorder) y conservación de relleno personalizado en panel (atendida).
- **Verificación oficial:** CI run `50165764050`, commit
  `185cc54e06d0d7ff6bb942a3050c6ff6b567bd19`, `success`; artefacto
  `LaserPlan-debug` ID `17166909134`, APK 14.057.648 bytes, SHA-256
  `a74e09dc571cc2b4eb7b774c45585abfde345d38a7b13c0c1db680226ecd6872`.
- **Pendientes:** verificación física en dispositivo Android; prueba Compose UI
  instrumentada de panel/canvas; F6 deberá persistir `fill`; la selección de
  círculo/rectángulo no se resalta en `drawSelectionHighlight` (preexistente,
  fuera de alcance).

### 12.7 Acotación arquitectónica (Fase 4, 2026-12-18)

> **Estado:** implementada, publicada en `raw-union-candidate` (commit
> `db7d9e8e3450d82b262c7f6b42dbff746bd3d8fc`) y verificada en CI oficial run
> `50266693219` (`success`, `workflow_dispatch`, job `155038443835`, 7m41s).
> `main` intacto; sin merge, tags ni releases. El commit documental posterior
> que registra esta evidencia no fue probado por esa ejecución. F3 y F4
> reconocidas como completadas por dirección (2026-12-18), incluida la
> validación física de F3.2; seguimientos no bloqueantes en F5/F6.

- **Normativa contrastada (ISO 129-1:2018, ISO 7519:2025, ISO 128-2:2022):**
  los requisitos verificables aplicados son línea de cota y auxiliares
  continuas finas, texto encima centrado/paralelo legible desde abajo, coma
  decimal, una cota por medida y valor derivado de la geometría real. Las
  normas no fijan cifras de separación entre líneas exteriores; la separación
  de niveles (600 mm) y el offset manual inicial (600 mm) son valores de
  producto configurables, no requisitos normativos.
- **Modelo `:geometry`:** `DimensionElement` derivado (sin campo de valor) con
  anclas tipadas `VertexRef`, `WallPointRef`, `WallFaceRef` y `OpeningEdgeRef`;
  `DimensionResolver` con estados `OK`/`ORPHANED`/`INVALID`, `valueMm = null`
  fuera de `OK`, proyección HORIZONTAL/VERTICAL, distancia ALIGNED, normales
  canónicas, líneas/extensiones/bounds derivados. `DimensionValidation` integrada
  en `FloorPlan.validatePlan` rechaza duplicados (par sin orden + orientación),
  tipo incorrecto y parámetros no finitos, y tolera anclas inexistentes para
  conservar `ORPHANED` sin bloquear borrados. `DimensionPlan` agrupa operaciones
  transaccionales y `DimensionPlanner.exterior` genera cadenas exteriores por
  tramos colineales con hasta 3 niveles (huecos → tramos → total) y
  deduplicación. `DimensionAnchorSnapper` y `HitTester.hitDimension` completan
  snapping tipado y selección.
- **Aplicación `:app`:** Medir → Acotación con Lineal y Alineada disponibles
  (`DIMENSION_LINEAR`/`DIMENSION_ALIGNED`); Angular/Radial/Diametral siguen
  planificadas. Creación manual tap-tap con snap tipado, panel de offset/tier/
  lado/eliminar, arrastre de cota seleccionada en `SELECT`, previsualización/
  confirmación/regeneración de cotas exteriores, aviso de cotas sin ancla válida
  y render ISO con coma decimal y texto paralelo; todas las mutaciones pasan
  por casos de uso transaccionales con `EditRecorder`/Undo-Redo.
- **Pruebas locales diagnósticas y verificación oficial:** `:geometry:test`
  **313 pruebas, 0 fallos** (285 previas + 28 nuevas);
  `:app:testDebugUnitTest` **203 pruebas, 0 fallos** (188 previas + 15 nuevas);
  `:app:lintDebug` `BUILD SUCCESSFUL` (solo avisos preexistentes);
  `git diff --check` correcto. CI oficial run `50266693219`, commit
  `db7d9e8e3450d82b262c7f6b42dbff746bd3d8fc`, `success`, `BUILD SUCCESSFUL in
  7m 5s`; artefacto `LaserPlan-debug` ID `17213657532`, APK 14.139.568 bytes,
  SHA-256 `5bef03efda08f89d0cb67c3929b7d4fed8ec2b7a5745d26de5d26834847b2a77`.
- **Auditoría Nemotron 3.5 Super VL 120B:** sin bloqueantes; confirmó geometría,
  signos, anclas, huérfanas, duplicados, transacciones/Undo-Redo, navegación,
  render ISO y ausencia de regresiones RAW_UNION. Correcciones mínimas
  aplicadas: mensaje de error exterior, cancelación de arrastre de cota con
  Atrás y mensaje de cota degenerada. Revisión final previa al commit sin
  bloqueantes. Riesgo para F6: unificar precisión del offset en la clave de
  duplicados al serializar.
- **Pendientes/seguimientos en ese corte histórico:** verificación física en
  dispositivo Android (no declarada en ese momento); pruebas UI Compose
  instrumentadas; configuración de texto en mm de papel y escala 1:50/1:100;
  resolución básica de colisiones de texto/líneas; reparación guiada de ancla
  huérfana (se ofrece eliminar o regenerar); modalidades Angular/Radial/
  Diametral. En ese corte F3 seguía pendiente (cerrada en §12.8) y las anclas
  de pared/hueco desaparecidas quedan `ORPHANED`; F6.1/F6.2 persistieron anclas,
  offset/tier/chainId/generated y niveles sin almacenar el valor de la cota.

### 12.8 Cierre técnico F3: splitWall, reverseWall y cotas F4 (2026-12-18)

> **Estado:** F3 cerrada; código publicado históricamente en la línea hoy
> integrada en `main` (`837e247`) (commit
> `540c1821c813fedd00590724bae4321262c70faf`, base `add1ae9`); sin tags ni
> releases. F3 cerrada; validación física de F3.2 reconocida por dirección el
> 2026-12-18;
> seguimiento no bloqueante: pruebas UI Compose instrumentadas (F5),
> reparación guiada de ancla huérfana y offsets (F6). El commit documental
> posterior que registra esta evidencia no fue probado por la ejecución CI de
> `540c182`.

- **`:geometry`:**
  - `splitWall` conserva su contrato atómico (pared original reemplazada por
    dos tramos, IDs de huecos/habitaciones/vértices conservados, rechazo de
    cortes que atraviesan huecos y de puntos fuera de la pared/extremos) y
    añade la migración determinista de anclas `WallPointRef`/`WallFaceRef` al
    tramo que conserva el punto físico; un ancla exactamente en el corte no se
    reasigna y queda `ORPHANED`. `OpeningEdgeRef`/`VertexRef` no cambian.
  - Nuevo `reverseWall(model, wallId): WallElement` transaccional y validado:
    conserva `wallId`, invierte vértices y eje, recalcula huecos como
    `L - offset - ancho`, intercambia `referenceFace`, recalcula `placement`
    conservando el segmento físico, migra anclas (`WallPointRef`/`WallFaceRef`
    con `L - offset` y cara intercambiada; `OpeningEdgeRef` con `START/END`
    intercambiados si el hueco pertenece a la pared; `VertexRef` sin cambios)
    y recalcula el contorno derivado de las habitaciones afectadas.
  - Nuevo `DimensionAnchorMigration` puro: nunca reasigna anclas a elementos
    ajenos ni adivina tramos; anclas fuera de rango o ambiguas quedan sin
    cambios (`ORPHANED`/`INVALID` según `DimensionResolver`).
- **`:app`:** casos de uso `SplitWallUseCase`/`ReverseWallUseCase` con
  `EditRecorder` y Undo/Redo; intents `SplitWall(offsetFromStartMm)` y
  `ReverseWall`; handlers en `EditorViewModel`; campo «Dividir en (mm)» y botón
  «Invertir eje» en el panel de pared; acción contextual `REVERSE_WALL`;
  mensajes de error específicos (`WALL_SPLIT_POINT`, `WALL_REVERSE`,
  `WALL_CROSSES_OPENING`).
- **Pruebas locales diagnósticas (previas a CI):** `:geometry:test` **323
  pruebas, 0 fallos** (313 previas + 10 nuevas en `F3WallOperationsTest`);
  `:app:testDebugUnitTest` **208 pruebas, 0 fallos** (203 previas + 5 nuevas
  en `F3EditorWallOperationsTest`); `git diff --check` correcto. No son
  evidencia oficial.
- **Verificación oficial CI (run `50331995242`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-18T15:55:27Z–16:01:43Z), commit verificado
  `540c1821c813fedd00590724bae4321262c70faf`, conclusión `success`, job
  `155261807174` "Build, tests and APK" (6m6s). `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`
  (`BUILD SUCCESSFUL in 5m 35s`) y `Upload debug APK` correctos; solo avisos
  de compilación preexistentes/no bloqueantes. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/50331995242
- **Artefacto `LaserPlan-debug` (run `50331995242`):** ID `17242863570`
  (13.659.860 bytes en API; digest zip
  `sha256:457b893c2f851031117cbb7d96dace6aad008cc670fe2d703e116a3a7a9932bc`,
  creado `2026-12-18T16:01:39Z`, expira `2027-01-01T16:01:37Z`);
  APK descargado `app-debug.apk` 14.155.952 bytes, SHA-256
  `189b103d6b696c849623bc3f754d05877ff72b8a893b83d434fd8a93690c56c9`;
  `unzip -t` sin errores; 4 assets `assets/third_party/` (JTS-LICENSES.md,
  THIRD_PARTY_NOTICES.txt, EDL 1.0, EPL 2.0). Metadatos con `aapt2`:
  paquete `com.personal.laserplan`, versionCode 1, versionName 0.1.0,
  compileSdkVersion 37, minSdkVersion 26, targetSdkVersion 36; firma Android
  Debug Scheme v2 (único firmante `CN=Android Debug`, certificado SHA-256
  `e1c9f6df9e532b5f23d4d6556d397e12e508f5040ff26e8222d194ae7c766fb9`).
- **Auditoría final Nemotron 3.5 Super VL 120B:** dictamen **APTO** sin
  bloqueantes: verificó atomicidad, identidades/posición física de huecos,
  habitaciones compartidas, migración de cotas (`ORPHANED` sin reasignación
  silenciosa), `validatePlan`, Undo/Redo, pruebas y ausencia de cambios en
  RAW_UNION/JTS, dependencias o `main`. Observaciones no bloqueantes: split
  se expone desde el panel de pared (no hay acción contextual `SPLIT_WALL`) y
  el rechazo de vértice en extremo usa mensaje genérico.
- **Pendientes/riesgos (no bloqueantes):** pruebas Compose UI instrumentadas
  (F5); los anclas de elementos eliminados siguen quedando `ORPHANED` (se
  ofrece regenerar/borrar); precisión de offsets en `canonicalAnchorKey`
  pendiente para F6; reparación guiada de ancla huérfana; Angular/Radial/
  Diametral; sin dependencias nuevas, NOMINAL_SUM, ingletes constructivos ni 3D.
  El commit documental posterior que registra esta evidencia no fue probado
  por la ejecución CI de `540c182`.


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

## Incidencia CI #191 — corrección de pruebas (2026-12-23)

La ejecución `51391297315` falló en compilación de pruebas Compose, no en la compilación del código de producción. El test nuevo utilizaba una operación táctil `click` no disponible en el scope, el argumento `durationMillis` en lugar de `delayMillis`, y encadenaba `performTextInput` después de `performTextClearance` aunque esta última devuelve `Unit`. Se corrigió el test para usar `down/up`, la firma real de `moveTo`, activar explícitamente Muro antes del gesto y separar las operaciones de entrada de texto. Commit: `d3f20120efe378c888b5a8c877b80eb4fe208957`. CI nueva pendiente; no existe APK de run #191.


## Corrección CI #192 — selectores estables de propiedades

Run `51393763482` ejecutó 440 pruebas y falló solo `wallPropertiesRemainEditableAndApplyThroughTheBimDocument` (línea 96). El test borraba `2000.0` y luego buscaba el campo mediante ese texto que ya no existía. Se añadieron tags estables `wall-length-field`, `wall-thickness-field` y `wall-height-field`; el test ahora usa dichos tags para limpiar y editar los valores. No se interpreta el fallo como defecto de la mutación BIM. Commits `57a606f0454b08f8b8419a1dd0a6eb2d9456fc9d` y `f6408bb7927f8b4686b2f9c3bbfa026583f22764`. CI posterior pendiente.


## Ajuste de teclado y propiedades — CI #195

La incidencia observada en el dispositivo se produce al tocar un campo y abrir el teclado, antes de aplicar el valor. La corrección de PR #7 elimina el `imePadding()` añadido a la raíz del editor porque ya existe `safeDrawingPadding()` como frontera raíz de insets; añade `android:windowSoftInputMode="adjustResize"` a `MainActivity` y conserva el scroll vertical del panel. Se incorpora una prueba de configuración `SOFT_INPUT_ADJUST_RESIZE`. CI #195 terminó SUCCESS sobre `2e8f46e2394e10b115cf8055dc7ee754ecb4717e`; APK artefacto `17690319805`. La aceptación física sigue pendiente; CI no confirma que el cierre esté resuelto en el dispositivo.


### Regresión de teclado en PR #7 — 2026-12-23

La comparación con CI #185 identificó que la rama de corrección había añadido `adjustResize` a `MainActivity` y `verticalScroll()` al panel interno de propiedades, ausentes en la revisión funcional. Ambos cambios se retiran para volver al comportamiento base de ventana y panel, conservando el diseño de controles móviles y la entrada de propiedades en dos filas. El test automatizado comprueba el modo soft-input predeterminado. No se considera resuelta la incidencia hasta CI verde y prueba real de apertura del teclado.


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


### Propiedades de muro — corrección en curso (2026-12-23)
- Antes de aplicar Longitud/Espesor/Altura Z, el editor libera el foco y oculta el teclado para evitar conflictos entre el IME y la actualización externa del valor del campo.
- Mostrar máximo tres decimales sin redondear ni degradar la precisión interna del modelo. La entrada admite coma o punto.
- Al cambiar longitud, mover un extremo no compartido; mantener fijo el compartido. Si ambos extremos están compartidos, rechazar explícitamente la operación por integridad topológica.
- Pendiente CI y aceptación en dispositivo real.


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

## Addendum — evolución del inspector paramétrico (2026-12-23)

El panel actual de propiedades de muro es una interfaz específica de BIM-2.1, no el contrato paramétrico general. Tras estabilizar el núcleo, deberá evolucionar hacia un inspector contextual capaz de presentar parámetros tipados, relaciones, valores derivados de solo lectura y diagnósticos del objeto seleccionado. La UI no será propietaria de fórmulas, dependencias, restricciones ni geometría: las ediciones se enviarán como comandos semánticos al núcleo.

La especificación del contrato se encuentra en `BIM_PARAMETRIC_OBJECT_CONTRACT.md`. Esta evolución no reabre BIM-2/BIM-2.1 ni implica modificar ahora el editor.

## Auditoría de conectividad de muros — pendiente funcional

El editor permite capturar intersecciones entre ejes, pero el snap actual no ofrece punto interior de eje de un muro como candidato explícito y la fábrica de creación no divide anfitriones. Por ello, un T/cruz dibujado sobre un muro existente no queda conectado solo por el cruce visual. Antes de declarar completa la herramienta de muro, incorporar snap topológico tipado (wallId + estación), preview de conexión y una transacción SplitWall + nodo compartido + muro nuevo. No auto-conectar por proximidad; la confirmación del candidato es la intención explícita. El contrato se detalla en BIM_3_PARAMETRIC_DESIGN.md y BIM_TOOLING_AND_PARAMETRIC_COMPONENTS.md.

## Próxima evolución de la herramienta de muro

El contrato de conexión topológica explícita (snap a eje, preview, SplitWall + nodo compartido + muro nuevo, cancelación y Undo/Redo) está definido en `BIM_3_CONTRACTS_RESOLVED.md` §3–§4. La capacidad no se declara implementada en BIM-2.1 y no reabre esa fase; se incorporará cuando se autorice la implementación BIM-3.

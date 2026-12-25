# LaserPlan — AGENTS

## Objetivo
Aplicación Android profesional de dibujo técnico y medición,
100 % offline, sin cuentas ni servidores externos.

Funciones previstas:
- Editor técnico 2D con paredes, puertas, ventanas, objetos y geometría libre.
- Selección, movimiento, rotación, redimensionado, capas, cuadrícula,
  zoom y desplazamiento.
- Mediciones manuales y mediante medidor láser Bluetooth BLE.
- Historial y trazabilidad de mediciones.
- Acotación y exportación técnica PDF, DXF y SVG.
- Modelo BIM espacial 3D único como fuente de verdad, con vistas 2D y 3D editables sobre el mismo modelo (el entorno 3D se deriva del modelo geométrico compartido).
- Hardware láser BLE propio como evolución futura.

## Estado vigente del proyecto BIM (2026-12-23)

- **BIM-0 CERRADA:** contratos G0.1–G0.6 y evidencia experimental test-only. No implementó el kernel productivo.
- **BIM-1 CERRADA:** documento espacial JVM, entidades/topología, comandos transaccionales, ChangeSet, Undo/Redo, proyección de planta y persistencia nativa.
- **BIM-2 CERRADA:** sesión documental Android y editor de planta sobre el documento BIM único.
- **BIM-2.1 CERRADA:** Snap, Orto, Polar, rejilla y precisión; corrección móvil integrada por PR #7.
- **PR #7 integrada en main:** squash `642e8421c29f01a42791662963a8a5f962cc88c5`. CI post-merge #214 (`51438967454`) SUCCESS sobre ese SHA. El usuario confirmó que la aplicación funciona correctamente en el dispositivo.
- **BIM-3 P1 CERRADA:** PR #8 integrada en main mediante squash `abadd813480dfea91e07825f1e7efc507b80b7b9`. Schema `laserplan-bim` v2, procedencia numérica tipada y migración explícita v1→v2.
- **BIM-3 P2 EN DESARROLLO**: PR #9 (`bim/3-p2-wall-kernel`), kernel JVM de muros con perfiles/bandas Z, recortes host-scoped, atribución planar, grupos topológicos explícitos, diagnósticos de calidad, conectividad prismática y B-rep poligonal candidata. CI #292 (run `51599956375`) validó exactamente el HEAD `299b45e9bc7546ba5b370373133e8b6f5f2d8ebb`: 62 suites / 597 pruebas geométricas, 0 fallos, 0 errores y 0 omitidas; `Bim3WallSolidKernelTest` 18/18 y `Bim3WallKernelTest` 21/21. Incluye pruebas seleccionadas de cruce casi coplanar, cara degenerada rechazada y contacto vértice-arista sin vértice compartido. Tests app, lint, `assembleDebug` y publicación de artefactos correctos; APK artefacto `17773018678`, informes `17772934004`. Los predicados de intersección coplanar usan SAT/orientación/intersección de segmentos con `BigDecimal` sobre las representaciones decimales canónicas de los `Double` almacenados; JTS permanece para triangulación restringida. Auditoría posterior a #292 detectó que la B-rep actual usa igualdad de coordenadas como proxy de identidad topológica en aristas, vértices, autointersecciones y conformado de aristas. Esto no satisface el contrato de conectividad explícita; existe una propuesta pendiente de aprobación en `docs/BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md`. Hasta resolverla, las comprobaciones actuales no demuestran manifold topológico. La detección tampoco está certificada para todo el dominio: faltan corpus adversarial ampliado, pruebas independientes de degeneraciones/escala, validación volumétrica completa y evaluación de escalabilidad espacial. `isClosedManifold=false` e `isValidForQuantities=false`; no se autorizan cantidades BIM. Véase `docs/BIM_3_P2_WALL_KERNEL.md`.
- **BIM-3 P2, actualizaciones del 2026-12-24 (historial y estado vigente; sin CI oficial):** corregidos `nodeRing()` (`pointOnSourceSegment`), los filtros de noding de tapas y `vertexFeatureContext` en `upperOnly`; geometría 614/614, app 446/446, lint sin errores y APK Debug compilada. El usuario confirmó el funcionamiento básico de la APK en dispositivo (no valida el kernel). El contrato de identidad topológica está aprobado e integrado en kernel y validador (actualiza la viñeta anterior): conectividad por IDs, subdivisión explícita y rechazo de contactos sin nodo compartido; geometría 625/625, app 446/446, lint sin errores. P2 permanece abierta: unión triple oblicua rechazada por coordenadas de intersección divergentes, contactos entre cuerpos, corpus adversarial y validación volumétrica; sin manifold ni cantidades. Actualización posterior el mismo día: intersecciones calculadas una sola vez en un arreglo planar exacto; geometría 630/630; la unión triple oblicua ya cierra, pero los muros casi colineales quedan `INVALID` (pendiente de decisión). Continuidad al final de `docs/BIM_3_P2_WALL_KERNEL.md`. Actualización posterior: posiciones exactas en toda la cadena de cuerpos; los muros casi colineales ya cierran con diagnóstico `SOLID_DOUBLE_PROJECTION_DEGENERATE` cuando solo colapsa la proyección `Double`; geometría 634/634. P2 sigue abierta. Auditoría posterior: la malla `Double` solo se ofrece vía `doubleMesh()` si supera sus propias comprobaciones; cobertura y volumen exactos; contactos entre cuerpos diagnosticados; geometría 640/640. **Vigente:** publicada en PR #9 con `[skip ci]`, sin CI oficial. Política aprobada: contacto de cara/arista entre cuerpos permitido e informativo (`SOLID_BODY_FACE_CONTACT`), sin unión automática; solape volumétrico positivo invalida los cuerpos afectados. Geometría 641/641. P2 abierta y cantidades deshabilitadas.
- **BIM-4 NO INICIADA:** renderer Filament y edición 3D; mantiene las verificaciones técnicas/licencia/compatibilidad documentadas.
- **Aclaración arquitectónica de vistas (2026-12-23):** un modelo BIM 3D único; vistas geométricas 2D/3D derivadas y editables mediante comandos comunes; motor de representación técnica/documentación separado. Véase `docs/BIM_VIEWS_AND_REPRESENTATION.md`.
- **Principio paramétrico transversal:** los elementos BIM nativos son objetos semánticos con parámetros/propiedades tipadas, relaciones y geometría derivada; no todos son instancias de familias personalizadas. D7 (componentes reutilizables declarativos) es un sistema adicional, con capacidades v1 HOST_ATTACH/HOST_OPENING, sin duplicar Wall/Opening ni mutar topología directamente. No está implementado. Auditoría: docs/BIM_PARAMETRIC_AUDIT.md; catálogo: docs/BIM_TOOLING_AND_PARAMETRIC_COMPONENTS.md.
- No es requisito terminar todas las herramientas 2D antes de BIM-3. Sí son requisito sus contratos geométricos/topológicos, especialmente encuentros L/T/cruz/oblicuos, perfiles, bandas Z y huecos. BIM-2.2 no debe convertirse automáticamente en una puerta de bloqueo para BIM-3.
- BIM-0/1/2/2.1 no certifican sólidos constructivos 3D ni una plataforma BIM completa. La aceptación física del usuario corresponde a la APK de la corrección móvil integrada.
- D1–D11 están aprobadas en su alcance arquitectónico; D12 está resuelta documentalmente. Los detalles técnicos pendientes se validan por fase. La aprobación arquitectónica no autoriza automáticamente código, módulos, dependencias o Gradle.

## Tecnología
- Kotlin y Jetpack Compose.
- Material 3.
- Clean Architecture y MVVM.
- Android Gradle Plugin y Gradle Kotlin DSL.
- JDK 17.
- compileSdk 37.2 (API 37.2), minSdk 26, targetSdk 36 inicialmente.
- applicationId: com.personal.laserplan.

## Arquitectura
- app: interfaz, navegación e integración Android.
  - `editor/ui`: composables; consumen `EditorUiState` y emiten `EditorIntent`.
  - `editor/presentation`: `EditorViewModel`, `EditorUiState` y `EditorIntent`.
  - `editor/application`: casos de uso e historial undo/redo por deltas
    transaccionales.
- geometry: motor geométrico Kotlin/JVM independiente de Android.
  - Incluye algoritmos puros heredados de edición en `geometry.edit`; el
    editor BIM usa `geometry.bim.BimSnapEngine` sobre `BimDocument`, sin
    construir un `GeometryModel` paralelo ni depender de Android.
- La interfaz no accede directamente a `GeometryModel` ni muta el modelo: todas
  las ediciones pasan por casos de uso que usan transacciones validadas.
- Integración con ventanas Android: la app es edge-to-edge (`targetSdk 36`
  impone edge-to-edge en Android 15). `MainActivity` activa
  `enableEdgeToEdge` con barras transparentes y apariencia clara acorde al tema
  claro; `EditorScreen` aplica `Modifier.safeDrawingPadding()` una sola vez en
  la raíz para que barras, controles, paneles y overlays queden fuera de las
  barras del sistema, cutout e IME, y para que el Canvas y su viewport reciban
  el área útil real. El fondo de `Surface` cubre toda la ventana. No usar
  márgenes fijos ni consumir insets dos veces; no reintroducir overlays raíz
  sin esta frontera.
- El cuadro informativo del borrador de pared se ancla al inicio de la pared y
  se recorta a los límites del canvas (`DraftInfoLabelPlacement`), no al punto
  medio del segmento en movimiento, para evitar saltos durante arrastres
  rápidos. El texto del borrador en el canvas (y en el panel inferior de las
  demás herramientas de dibujo) se mide/dibuja en una sola línea
  (`maxLines = 1`, `softWrap = false`) y el canvas reutiliza el
  `TextLayoutResult` medido; así el panel inferior no cambia de altura ni
  redimensiona el canvas/viewport durante el arrastre. En Paredes → Lineal no
  hay panel inferior de borrador.
- Modelo geométrico único como fuente de verdad **en el editor 2D legado actual**; es legado transitorio y no una segunda fuente de verdad del marco BIM, cuya única fuente es el modelo BIM espacial 3D definido abajo.
- Unidades internas en milímetros.
- Geometría independiente de Android (`:geometry` Kotlin/JVM puro, JTS encapsulado), con topología planar compartida y derivada del modelo BIM espacial único; sin dependencias Android/Compose en `:geometry`.
- BLE desacoplado del motor geométrico.
- Persistencia local y funcionamiento 100 % offline; las migraciones de datos deben ser seguras, explícitas y validadas.
- **Modelo BIM espacial 3D como única fuente de verdad (D1 aprobada, marco arquitectónico BIM obligatorio):** la arquitectura BIM de LaserPlan se define sobre un **único modelo BIM espacial 3D, paramétrico y en milímetros**, que es la **única fuente de verdad** del proyecto. Las **escenas y representaciones geométricas derivadas** de las vistas 2D y 3D son **de solo lectura**; las **vistas 2D y 3D son editables** mediante comandos comunes que se validan y aplican sobre el modelo BIM central. Los cambios realizados en cualquiera de las vistas se reflejan al **regenerar las vistas desde la nueva revisión** del modelo. **No existe edición directa de las escenas ni sincronización directa entre vistas**; ninguna vista ni el modelo 2D legado es una segunda fuente de verdad, y las vistas no persisten derivados. Con **D2 aprobada** (congelar y absorber), el modelo 2D actual es legado transitorio: se detienen sus nuevas funcionalidades, el editor heredado es opcional y solo se conserva temporalmente por una necesidad técnica u operativa demostrable, sin puerta de paridad BIM-2; se absorben F6.6–F6.9 en BIM-5 y F6.10–F6.12 en BIM-7; F6.5 queda parcialmente completada sin reabrir fases cerradas. La aprobación no inicia implementación, no modifica Gradle y no aprueba fases.
- **BIM de objetos paramétricos (principio esencial):** LaserPlan será principalmente un BIM de objetos paramétricos. Las futuras entidades constructivas se diseñarán prioritariamente mediante parámetros, restricciones y reglas declarativas, evitando implementaciones rígidas e independientes; el núcleo BIM controla y valida todas las operaciones y los objetos no modifican directamente la topología.
- **Formato BIM nativo (D3 aprobada, sin implementación):** el modelo BIM se persiste en un formato nativo propio desde cero, con identificación de formato y versión, sin migración ni compatibilidad con el formato legacy `laserplan-plan` v1–v5. La persistencia es offline con guardado atómico, recuperación, backups e integridad; se persisten objetos paramétricos, parámetros, relaciones y versiones (de formato y de definiciones/instancias según corresponda) y la geometría derivada es reconstruible. La futura importación legacy será un flujo independiente, explícito y sujeto a diseño/aprobación propios; no forma parte de la carga nativa. Los detalles técnicos concretos (nombre/identificador interno del formato, esquema de campos, serialización, algoritmo de integridad y estrategia concreta de escritura/backups) son propuestas no aprobadas.
- **Posición vertical de huecos nativos (D4 aprobada, sin implementación):** `sillHeightMm` se mide desde la base real del muro anfitrión `zBase = level.elevationMm + wall.baseOffsetMm` (incluye `baseOffsetMm`), no desde el datum del nivel; no se persiste Z absoluta. Puertas y pasos usan `Defined(0)` explícito; ventanas exigen alféizar explícito; datos antiguos sin valor se representan como `UNSET` (sin inventar alféizar, conservando apertura y símbolo 2D; `UNSET` no se admite en huecos nuevos). El núcleo BIM valida límites (`sillHeightMm` finito y `>= 0`, `heightMm > 0`, `sillHeightMm + heightMm <= zTop - zBase` con tolerancia geométrica explícita) y compatibilidad; según el tipo de modificación, rechaza la operación o emite un diagnóstico. Cambiar `baseOffsetMm` conserva la posición relativa y desplaza muro y huecos juntos; cualquier cambio del muro que altere el rango vertical revalida todos sus huecos; prohibidas las modificaciones geométricas silenciosas. Los detalles de implementación concretos (representación/DTO/serialización, identificadores exactos de diagnóstico, UI guiada, tolerancia literal y pruebas; criterio concreto de rechazo o diagnóstico según la modificación; tratamiento y representación 3D de huecos antiguos `UNSET`, p. ej. propuesta de no generar sólido/recorte 3D y diagnosticar) son propuestas no aprobadas.
- **Extensión vertical de espacios (D5 aprobada, sin implementación):** el espacio dispone de extensión vertical con `LevelHeight` derivada de la altura del nivel (sin persistir una altura artificial) y, opcionalmente, `Unconnected(heightMm)`. La extensión vertical del espacio es independiente de la de sus muros delimitadores; las diferencias se señalan mediante diagnósticos derivados no bloqueantes. El núcleo BIM no aplica ajustes geométricos automáticos (no recorta, estira, desplaza ni asigna alturas automáticamente); el usuario resuelve explícitamente. Los detalles técnicos concretos (representación/DTO/serialización, plano base y fórmulas propuestas, identificadores/mensajes/tolerancia de diagnóstico, invalidez dura, volumen/superficies y convenciones, UI/listados y pruebas) son propuestas no aprobadas.
- **Separación entre elementos BIM y primitivas gráficas 2D (D6 aprobada, sin implementación):** las primitivas gráficas 2D (por ejemplo, líneas, polilíneas, arcos, círculos, rectángulos, textos, símbolos y anotaciones; ejemplos representativos, no un catálogo cerrado: el conjunto exacto sigue pendiente de aprobación) permanecen separadas de los elementos BIM, con persistencia diferenciada y edición 2D; no generan sólidos 3D, no modifican la topología y no se convierten automáticamente en elementos BIM. Cualquier conversión explícita futura queda fuera de D6 y requerirá contrato propio. Los detalles técnicos concretos (tipo/campos/DTO/serialización de la persistencia diferenciada, p. ej. `DraftingItem` propuesto, tratamiento de estilos/capas, render/selección/leyenda/listados/exportación, mapeo de la futura importación legacy independiente y pruebas) son propuestas no aprobadas.
- **Sesión única y vistas desacopladas (D10 aprobada, sin implementación):** alternativa 1 frente a ampliar los monolitos actuales o reescribir todo el editor: un único modelo BIM espacial 3D es la fuente de verdad (sin modelos geométricos editables independientes 2D/3D); ambas vistas son editables (planta y 3D crean/modifican los mismos elementos BIM, con edición 3D directa) mediante comandos comunes sobre el modelo BIM central; las escenas y representaciones geométricas derivadas son de solo lectura, los cambios se reflejan al regenerar las vistas desde la nueva revisión y no existe edición directa de las escenas ni sincronización directa entre vistas; edición bidireccional sobre los mismos identificadores, parámetros, relaciones y geometría; comandos comunes y validaciones del núcleo BIM sin modificar directamente la topología constructiva; estados de vista desacoplados (cámara, selección, herramientas y configuración visual propios sin duplicar el modelo); coherencia transaccional (sesión única, escritor serializado, comandos/transacciones, `ChangeSet` para cambios confirmados, Undo/Redo, previsualizaciones temporales, derivaciones identificadas por revisión y descarte de resultados obsoletos); y migración gradual (BIM-2 incorpora sesión documental y edición 2D; BIM-4 incorpora edición 3D; el editor heredado es opcional y solo se conserva temporalmente por una necesidad técnica u operativa demostrable, sin puerta de paridad BIM-2; sin reescritura completa). **Detalles técnicos concretos (APIs/clases, `ChangeSet`/historial, cola/concurrencia, caché/derivación, estados de vista, migración incremental y pruebas) son propuestas no aprobadas.** Decisión arquitectónica: no declara funcionalidades implementadas ni autoriza código, dependencias o Gradle.
- **Decisiones BIM aprobadas (2026-12-22; D1–D11):** D1 (modelo BIM espacial 3D único; vistas 2D/3D editables sobre el mismo modelo; geometría independiente de Android, mm internos, topología compartida), **D2 (congelar y absorber: detener nuevas funcionalidades del legado; F6.6–F6.9 en BIM-5 y F6.10–F6.12 en BIM-7 con dependencias granulares; F6.5 parcialmente completada sin reabrir fases cerradas; el editor heredado es opcional y solo se conserva temporalmente por una necesidad técnica u operativa demostrable, sin puerta de paridad BIM-2)**, **D3 (formato BIM nativo propio desde cero, sin migración ni compatibilidad legacy; identificación de formato y versión; persistencia offline con guardado atómico, recuperación, backups e integridad; objetos paramétricos, parámetros, relaciones y versiones como datos persistentes; geometría derivada reconstruible; futura importación legacy independiente)**, **D4 (posición vertical de huecos nativos: `sillHeightMm` relativo a `zBase` incluyendo `baseOffsetMm`; puertas y pasos `Defined(0)`; ventanas con alféizar explícito; datos antiguos sin valor `UNSET`; validación de límites y compatibilidad por el núcleo BIM, con rechazo de la operación o diagnóstico según el tipo de modificación; conservación de posición relativa y revalidación al cambiar el muro; sin modificaciones geométricas silenciosas; detalles de implementación pendientes)**, **D5 (extensión vertical de espacios: `LevelHeight` derivada, `Unconnected(heightMm)` opcional, independencia vertical entre muros y espacios, diagnósticos no bloqueantes y ausencia de ajustes geométricos automáticos; detalles técnicos pendientes)**, **D6 (separación entre elementos BIM y primitivas gráficas 2D: persistencia diferenciada, edición 2D, sin sólidos 3D, sin modificar topología y sin conversión automática a elementos BIM; detalles técnicos pendientes)**, D7 (componentes paramétricos declarativos, seguros y controlados transaccionalmente por el núcleo BIM, sin scripts ni mutación directa de topología; capacidades cerradas v1 `HOST_ATTACH`/`HOST_OPENING`; piezas derivadas sin duplicar `Wall`/`Opening`; evaluador acotado; límites 4/32/128 propuestos pendientes de validación), D8 (**Filament** como motor 3D manteniendo `SpatialRenderer`; **SceneView no aprobado**), D9 (mantener inicialmente `:app` y `:geometry`; justificar cualquier módulo o dependencia nueva), **D10 (sesión única y vistas desacopladas: modelo central único; ambas vistas editables; edición bidireccional; comandos comunes; estados desacoplados sin duplicar el modelo; coherencia transaccional con `ChangeSet`, Undo/Redo, previsualizaciones y derivaciones por revisión; migración gradual BIM-2 2D/BIM-4 3D sin reescritura completa; detalles técnicos pendientes)**. **D11 aprobada expresamente por el usuario el 22/12/2026 en su alcance arquitectónico** (ver bullet siguiente). **Pendientes:** los contratos y detalles técnicos no definidos de D3/D4/D5/D6/D10/D11 siguen pendientes de validación y desarrollo por fases; la aprobación no autoriza por sí misma implementación, código, dependencias ni cambios de Gradle. **D12:** resuelta documentalmente en v1.1; no es decisión arquitectónica ni se reabre; la deuda KDoc heredada del código legado es una tarea técnica independiente no bloqueante para BIM. No se añade ninguna dependencia/módulo ni se modifica Gradle/código por estas aprobaciones; Filament requiere verificación/justificación previa de versión, licencia/avisos, NDK/JDK, R8/16 KB, tamaño APK, CI y rendimiento.
- **D11 aprobada en su alcance arquitectónico (aprobación expresa del usuario, 22/12/2026; alternativa 1 precisada):** geometría constructiva propia en Kotlin/JVM y JTS 1.20.0 encapsulado solo para 2D, `Double`, milímetros y tolerancias centralizadas; alcance arquitectónico BIM v1: muros verticales, huecos, espacios, losas, pilares, cubiertas y escaleras paramétricas, con componentes declarativos conforme a D7; implementación gradual BIM-3 (muros verticales, huecos y espacios), BIM-5 (losas, pilares, cubiertas y escaleras) y BIM-6 (componentes declarativos D7); encuentros 3D con bandas Z y perfiles 2D activos (L/T/cruzados/oblicuos, distintas bases y alturas, `baseOffsetMm`, terminaciones y huecos próximos) validados en BIM-0; sólidos cerrados y válidos cuando corresponda, sin degeneraciones ni autointersecciones no admitidas y con volúmenes finitos y positivos; identidad semántica por IDs BIM, nunca índices de malla; fallbacks diagnósticos no válidos para mediciones ni cálculos; límites geométricos precisos para espacios, losas, cubiertas y escaleras (sin «básico» ambiguo). Excluidos de D11/BIM v1: `SolidKernel` abstracto sin consumidor real, OCCT/Manifold, dependencias nativas, B-rep general, booleanas 3D generales, malla libre e interoperabilidad IFC (fuera de D11). La aprobación no autoriza por sí misma implementación, código, dependencias ni cambios de Gradle; los contratos y detalles técnicos no definidos siguen pendientes de validación y desarrollo por fases en `docs/BIM_ARCHITECTURE_V1.md` §4.3/§4.4/§8.11.
- El futuro 3D se genera desde el modelo geométrico compartido y se renderiza con **Filament** tras `SpatialRenderer` (SceneView no aprobado).
- No introducir módulos ni dependencias hasta que exista una necesidad justificada; D9 exige justificación y aprobación antes de crear un módulo o añadir una dependencia.

## Reglas geométricas
- No modificar silenciosamente medidas ni geometrías contradictorias.
- Mantener precisión y coherencia dimensional.
- Separar cálculos geométricos de interfaz y persistencia.
- Tolerancias explícitas y centralizadas: las geométricas en milímetros viven en
  `GeometryTolerances`; las de interacción (píxeles de pantalla convertidos a
  milímetros) viven en la capa de presentación (`InteractionTolerances`).
- Toda edición del plano es atómica y validada, y se registra en el historial
  como delta de elementos para permitir deshacer/rehacer preservando identidades.
- Mover un vértice actualiza en la misma transacción su posición, los ejes de
  las paredes incidentes, los placements de huecos y los contornos derivados
  de las habitaciones afectadas.
- Las intersecciones entre paredes se resuelven topológicamente en la misma
  transacción: L comparte el vértice existente; T divide la pared receptora;
  cruz y oblicuas dividen las paredes implicadas (incluida la nueva si es
  interior) y comparten un único vértice. No se permiten intersecciones que
  solo coincidan por coordenadas.
- Al dividir una pared se actualizan atómicamente sus huecos (conservando
  identidad y posición física) y las habitaciones afectadas (wallIds ordenados
  y contorno derivado); un corte que atraviesa un hueco se rechaza salvo
  solución inequívoca y probada. `validatePlan` rechaza paredes duplicadas,
  solapes colineales, intersecciones sin vértice compartido, vértices
  duplicados dentro de 1 mm y extremos desconectados; no prohíbe encuentros
  legales L/T/cruz/oblicuos.
- El snapping y la detección de intersecciones viven en `:geometry`
  (`SnapEngine`, `IntersectionDetector`) con prioridades deterministas; la
  tolerancia táctil se expresa en dp (24 dp) y se convierte a mm en la capa de
  presentación. Las intersecciones válidas de segmentos se distinguen de las
  intersecciones de rectas infinitas.
- Las operaciones `createWallBetween()` y `createRectangle()` son atómicas y
  reutilizan vértices existentes dentro de la tolerancia de identidad (1 mm);
  nunca duplican geometría. `createRectangle()` reutiliza además tramos
  colineales parciales o completos de paredes existentes del mismo espesor:
  divide las paredes afectadas en los puntos de acuerdo, conserva identidades
  únicas, reutiliza los tramos cubiertos y crea solo los descubiertos, con
  actualización atómica de huecos, habitaciones e historial; rechaza espesores
  incompatibles, cortes que atraviesan huecos y rectángulos duplicados.
  `CircleElement` es no topológico y no participa en paredes ni habitaciones.
- Cubrir el motor geométrico con pruebas automatizadas.
- Evitar duplicar la fuente de verdad entre 2D y 3D.

## Superficies de paredes: RAW_UNION (decisión permanente)
- La semántica básica de superficies de paredes es **RAW_UNION**: unión sólida
  de perfiles rectangulares (eje ± espesor/2 con cap cuadrado). En vértices con
  exactamente dos paredes visibles y ángulo no colineal, los perfiles derivados
  se recortan por la recta de inglete determinada por la intersección de las
  caras exteriores `P` y su opuesta `Q = 2V - P` sobre las interiores, según el
  ángulo y los espesores; el corte solo se aplica si queda dentro de la
  longitud real de ambas paredes (extensión individual `< L` y suma de cortes
  en una pared `≤ L`), cubre giros convexos y cóncavos y preserva el área de
  cada perfil sin modificar ejes, longitudes, espesores ni IDs. En vértices con
  tres o más paredes visibles se ordenan las direcciones salientes y, para cada
  sector angular entre paredes adyacentes, se intersecan la cara izquierda de la
  pared inicial y la cara derecha de la siguiente; cada pared recibe esos puntos
  en sus dos caras y el polígono central entre sectores completa el núcleo del
  vértice, sin rellenos triangulares arbitrarios ni parches por configuración.
  Los propietarios y huecos se recalculan sobre esa unión; el núcleo se adjunta
  al perfil de la pared de mayor prioridad provisional. T, continuaciones
  colineales, sectores paralelos y configuraciones donde la intersección excede
  la longitud real conservan la unión directa de perfiles; L mantiene su
  inglete P–Q. No implementa NOMINAL_SUM global, ingletes constructivos
  generales fuera de esta construcción, biseles ni prioridades de materiales en
  el modelo básico.
- La selección de una pared resalta únicamente los segmentos de la frontera
  visible de la unión atribuidos a su `wallId`
  (`WallJoinGeometry.boundarySegmentsForWall`); nunca redibuja el perfil crudo
  de la pared sobre la geometría unificada. Una pared sin región visible no
  dibuja perfil crudo al seleccionarse.
- El motor es derivado y regenerable en `:geometry`; nunca modifica ni sustituye
  `VertexElement`, `WallElement`, `WallOpeningElement`, `RoomElement`, ejes,
  espesores, alturas, IDs ni historial.
- JTS 1.20.0 se encapsula exclusivamente en un adaptador interno de
  `:geometry`; ningún tipo JTS puede exponerse fuera de `:geometry`. El control
  de precisión, validez geométrica, errores y overlay se concentra en el
  adaptador. Los núcleos de unión por vértice se adjuntan al perfil de su pared
  propietaria antes del overlay y de la partición. Con `precisionGridMm` fijo,
  cada perfil se reconcilia con la unión mediante la misma rejilla antes de
  repartir propietarios (claims recortados), manteniendo sin cambios las
  tolerancias de partición. Una rejilla fija gruesa puede devolver
  `INVALID_OUTPUT_GEOMETRY` y fallback determinista en vértices oblicuos
  arbitrarios por la no-asociatividad del snap-rounding de JTS (p. ej. cuatro
  paredes con espesores muy dispares); el overlay flotante por defecto
  (`precisionGridMm = null`) es el modo robusto.
- Cada pared visible conserva su `wallId` y una región propietaria única; las
  regiones no se solapan y su unión coincide con la unión booleana de perfiles.
  El orden provisional sin prioridades es espesor descendente, longitud
  descendente e ID, y no altera la geometría física de la unión.
- Los contornos de unión (`BoundaryLoop`) llevan los `wallIds` propietarios; las
  habitaciones se relacionan mediante referencias de solo lectura; los huecos
  conservan su pared, placement y referencias y se diagnostican cuando su
  huella queda cerca de una unión según política explícita.
- Los fallos devuelven diagnóstico y fallback determinista sin modificar el
  modelo; renderizado y `HitTester` consumen la misma geometría derivada. El
  fallback debe distinguirse visualmente y mostrar su diagnóstico; nunca se
  presenta como una unión correcta. La caché se invalida por revisión
  geométrica y nunca asocia geometría antigua a una revisión nueva.
- La integración JTS se valida en desarrollo en CI oficial con lint, tests y
  APK Debug; R8/minificación, avisos/licencias, tamaño del APK y dispositivo
  Android real con APK Release firmado deben revalidarse antes de la primera
  Release, además de la revisión de licencia dual EDL/EPL.

## Navegación y herramientas del editor
- La barra inferior es fija y tiene cinco categorías en este orden obligatorio:
  **Editar · Construir · Medir · Dibujar · Listados**. `ToolCategory` es la
  única fuente de categorías; la UI no declara categorías propias. Los
  listados (habitaciones, superficies, perímetros, puertas y ventanas, pilares,
  materiales, mediciones, informes) viven todos dentro de Listados, nunca como
  categorías independientes.

### Regla de bloqueo táctil y separación categoría/menú
- `selectedCategory` (categoría resaltada en la barra inferior) y
  `openMenuCategory` (categoría del menú contextual) son estados separados.
  `isContextMenuOpen` solo es `true` cuando `openMenuCategory != null &&
  isNavigationChromeVisible && !isRoomsListingOpen`; `contextMenuCategory`
  expone la categoría realmente visible en el menú.
- El bloqueo del puntero por overlays visibles se limita a sus bounds mediante
  `isCanvasPointerBlockedByOverlay(pointerInContextMenu, pointerInListingOverlay)`,
  que devuelve `true` solo si el puntero está dentro del área visible del overlay.
  Fuera de esos bounds, el Canvas sigue operativo.
- No reintroducir guardas globales de puntero que inutilicen los gestos de
  herramientas activas (WALL, RECTANGLE, ROOM, DOOR, WINDOW, MEASURE, LINE,
  GEOMETRY_RECTANGLE, CIRCLE, SELECT).
- Al iniciar la aplicación no hay ninguna categoría seleccionada ni menú
  abierto (`selectedCategory = null`, `openMenuCategory = null`). Tocar una
  categoría solo abre o cierra su menú contextual (toggle): no activa
  herramientas, no cambia el modo de edición ni muestra contenidos
  automáticamente. Listados solo muestra contenido cuando se selecciona
  expresamente un listado (`selectedListingToolId`); el listado disponible
  actual es Habitaciones y su panel se presenta como overlay sin cambiar el
  tamaño del lienzo. Al abrir Habitaciones se mantiene `selectedCategory =
  LISTINGS`, se oculta el menú contextual derecho (`openMenuCategory = null`) y
  el bloqueo de puntero se limita al overlay del listado. El cierre explícito
  del menú (`CloseMenu`) limpia menú y categoría seleccionada; cerrar el
  listado (`CloseListing`) conserva Listados seleccionado.
- Editar → Seleccionar → Directa es una activación terminal: pone
  `mode = SELECT`, cierra el menú (`openMenuCategory = null`), limpia
  borradores, previews de habitación, medición, arrastre y estados transitorios,
  conserva `selectedCategory = EDIT` y la selección válida existente, y no muta
  el modelo ni el historial.
- Salir de una herramienta (HUD, `ExitTool` o `BackHandler`) cancela borradores,
  previews de habitación, medición, arrastre y gestos activos sin crear
  elementos, vuelve a `SELECT`, cierra el menú contextual y conserva la
  categoría seleccionada y la barra inferior visible. Cambiar `EditorMode`
  cancela el gesto de puntero en curso.
- Máximo tres niveles de navegación: **categoría → herramienta → modalidad**.
  Las acciones contextuales no son herramientas del catálogo. Taxonomía
  aprobada:
  - **Editar**: Seleccionar (Directa/Múltiple); Transformar (Mover, Copiar,
    Girar, Simetría); Modificar (Recortar, Alargar, Desfase). Acciones
    contextuales solo en Editar y solo cuando corresponden a la selección o al
    historial: Eliminar, Invertir cara del hueco, Invertir eje de pared
    (`REVERSE_WALL`), Deshacer y Rehacer.
  - **Construir**: Paredes (Lineal, Rectangular); Habitaciones; Huecos
    (Puertas, Ventanas); Suelos; Cubiertas; Pilares y columnas; Escaleras.
  - **Medir**: Distancia temporal; Acotación (Lineal, Alineada, Angular,
    Radial, Diametral); Superficies; Perímetros; Medición láser BLE.
  - **Dibujar**: Formas geométricas (Línea, Rectángulo, Círculo, Polilínea,
    Arco, Polígono, Elipse).
  - **Listados**: Habitaciones, Superficies, Perímetros, Puertas y ventanas,
    Pilares, Materiales, Mediciones, Informes.
- Las herramientas y modalidades se declaran en un catálogo puro y extensible
  (`app/editor/navigation/EditorNavigationModel.kt`) con identidad, categoría,
  icono, nombre, descripción accesible, activación (`CANVAS`, `INSTANT_ACTION`,
  `PANEL`), objetivo (`GEOMETRY`, `ARCHITECTURAL_OBJECT`, `MEASUREMENT`,
  `LISTING`, `EDIT`) y disponibilidad honesta (`AVAILABLE`/`PLANNED`). Añadir
  modalidades o herramientas no debe modificar la estructura de la navegación
  principal. Las funciones planificadas se muestran deshabilitadas y
  etiquetadas como «Próximamente»; los grupos planificados pueden expandirse
  solo para consultar sus modalidades, nunca para ejecutarlas. En esta fase
  solo son ejecutables las modalidades con `legacyMode` mapeado a `EditorMode`.
- El estado de navegación se deriva del catálogo y del modo de ejecución
  (`selectedCategory`, `openMenuCategory`, `contextMenuCategory`,
  `activeCanvasTool`, `activeCanvasModality`, `isCanvasToolActive`,
  `isNavigationChromeVisible`, `isContextMenuOpen`, `isRoomsListingOpen`); no se
  duplica un booleano de ocultación en la UI. `EditorMode` se conserva como
  detalle legado de ejecución de los gestos y se migra progresivamente; la UI
  no usa `EditorMode` como fuente de categorías.
- El menú contextual vertical derecho se deriva de categoría, selección y
  estado mediante un modelo puro sin Compose. Las entradas usan `clickable`
  estándar (sin consumo global de punteros que compita con los hijos) y la
  superficie del menú es la capa superior del `Box` del lienzo, dentro de la
  raíz con `safeDrawingPadding()` aplicado una sola vez; nunca tapa errores,
  diagnósticos ni el banner de fallback RAW_UNION. El menú tiene cierre
  explícito y también se cierra al tocar de nuevo la categoría o con el botón
  Atrás. No existe un apartado genérico «Acciones» en Construir, Medir, Dibujar
  ni Listados.
- Al activar una herramienta modal de lienzo se ocultan la barra inferior y el
  menú derecho; permanecen visibles la barra superior y el HUD de herramienta
  activa con salida. Las demás herramientas de dibujo conservan sus paneles de
  borrador; **Construir → Paredes → Lineal no muestra cuadro de acciones ni
  botones Crear, Terminar o Cancelar: solo el botón «Salir» del HUD**.
  `BackHandler` cancelación segura en orden: previsualización de cotas
  exteriores, arrastre de cota, borrador, previsualización de habitación,
  salida de herramienta, cierre de listado y cierre de menú.
  Editar y Listados conservan el chrome. La ranura inferior de mínimo 52 dp
  (altura natural del contenido; sus hijos usan `fillMaxWidth()`, nunca
  `fillMaxSize()` para no colapsar el `Canvas`) aloja la barra o, cuando se
  oculta, el HUD de herramienta activa, de modo que ocultar/mostrar el chrome
  no cambia la altura del `Canvas` ni provoca saltos de viewport/borrador; si
  el redimensionado real ocurre por otra causa, el cambio se propaga por
  `SetCanvasSize`.
- **Regla de construcción de Paredes → Lineal:**
  - El primer toque fija el punto inicial del tramo; el segundo toque crea
    inmediatamente la pared con transacción, topología, snapping e historial.
  - Cada toque posterior inicia automáticamente el siguiente tramo desde el
    extremo anterior, sin confirmaciones intermedias ni acción «Terminar».
  - Durante la construcción solo se muestra el botón «Salir» en el HUD. «Salir»
    finaliza la cadena, descarta cualquier tramo incompleto y vuelve a
    `SELECT`; las paredes ya creadas permanecen en el modelo y se eliminan
    desde Editar.
  - El multitouch, los gestos interrumpidos y los cambios de herramienta
    cancelan el borrador en curso sin crear elementos ni mutar modelo o
    historial; el resto de herramientas de dibujo no modifica su política.
  - No reintroducir botones Crear/Terminar/Cancelar ni el cuadro de acciones
    para Paredes → Lineal.
- **Errores de edición:** mostrar un mensaje breve y comprensible en un banner
  accesible con contraste suficiente (`errorContainer`/`onErrorContainer`),
  conservar el detalle técnico para diagnóstico (expandible) sin modificar el
  modelo, y limpiar error/detalle al iniciar una nueva operación válida o
  cancelar. Los fallos de creación no crean geometría parcial ni alteran
  medidas existentes.
- **Diferencia estricta geometría / objetos arquitectónicos:**
  - Construir → Paredes Lineal y Rectangular crean `WallElement` reales con
    vértices compartidos, espesor e identidad mediante casos de uso
    transaccionales; la pared rectangular reutiliza paredes y tramos existentes
    cuando corresponde.
  - Dibujar → Formas geométricas: Rectángulo crea exclusivamente una primitiva
    geométrica independiente no topológica (`RectangleElement`); **nunca** crea
    paredes, vértices topológicos, habitaciones ni participa en RAW_UNION.
    Línea crea `SegmentElement`; Círculo crea `CircleElement`.
  - `RectangleElement` y `CircleElement` admiten relleno opcional mediante
    `fill: FillStyle? = null`, propiedad pura de `:geometry` (ARGB de 32 bits,
    sin Android/Compose); `null` significa sin relleno. El render dibuja siempre
    el contorno y solo dibuja relleno cuando `fill != null`; los borradores se
    muestran sin relleno. La edición de relleno pasa por casos de uso
    transaccionales con `EditRecorder`/Undo-Redo, conserva identidad y geometría
    y no altera paredes, RAW_UNION, topología ni hit-testing. `updateMetadata`
    admite `fill` como metadato no geométrico.
  - Habitaciones, puertas/ventanas y futuros suelos/cubiertas/pilares/escaleras
    son objetos arquitectónicos (`ToolTarget.ARCHITECTURAL_OBJECT`). Suelos y
    cubiertas se incorporarán con geometría, propiedades y relaciones propias
    (relación con habitaciones/superficies; pendientes, dimensiones y propiedades
    constructivas en cubierta) sin duplicar el modelo ni implementar el entorno
    3D prematuramente; actualmente están declarados `PLANNED`. Los objetos
    arquitectónicos referencian la geometría por identidad y pasan siempre por
    casos de uso/transacciones.
- Toda edición de herramientas sigue pasando por casos de uso, transacciones
  validadas y `EditHistory` (Undo/Redo); la UI solo consume `EditorUiState` y
  emite `EditorIntent`.

## Grafo de vivienda (Fase 7)
- Los vértices (`VertexElement`) tienen identidad propia y se comparten entre
  paredes; la coincidencia geométrica dentro de una tolerancia solo se usa para
  reutilizar identidad al dibujar, nunca para fusionar identidades existentes.
- Cada pared (`WallElement`) tiene id único, vértices inicio/fin y espesor. Su
  eje es una representación derivada validada contra las posiciones de los
  vértices; no es una segunda fuente de verdad.
- Las caras LEFT/RIGHT se derivan del sentido del eje (LEFT = +normal izquierda
  de start→end). Invertir el eje intercambia las caras.
- Los huecos (`WallOpeningElement`) atraviesan todo el espesor y se definen por
  pared, tipo, offset desde el vértice inicial, ancho, alto y cara de referencia.
  El anclaje es estable ante cambios de espesor; al invertir el eje debe
  reinterpretarse el offset para conservar la posición física.
- Las habitaciones (`RoomElement`) referencian paredes ordenadas y guardan un
  contorno derivado validado. Se permite recorrer cada pared en sentido inverso,
  de modo que dos habitaciones adyacentes comparten la misma pared.
- La creación de una habitación parte de un toque en un punto interior estricto:
  se detecta la cara topológica cerrada exacta mediante el recorrido
  determinista de caras (`PlanarFaceTraversal`), se previsualiza y se confirma.
  No se usa proximidad visual a paredes ni selección por pared. Se rechazan
  regiones abiertas, caras no simples (puentes, huecos o islas interiores),
  regiones ambiguas y caras ya ocupadas por otra habitación. La confirmación es
  atómica y no modifica paredes, vértices, huecos ni habitaciones existentes.
- Cada habitación conserva su `GeometryId` interno estable y añade un número
  visible editable (formato preferente de tres dígitos, "001", "002", ...) y un
  nombre editable. El número es único en el plano; si al crear se dejan vacíos
  el número y/o el nombre se asignan automáticamente el siguiente número
  disponible y un nombre "Área N" libre. Eliminar habitaciones nunca renumera
  las existentes. Editar número o nombre conserva identidad, paredes, contorno
  y propiedades derivadas, y se registra como delta reversible de Undo/Redo.
- En el lienzo la habitación muestra únicamente su número, situado en un punto
  interior derivado del contorno mediante el centro de la mayor esfera inscrita
  (pole of inaccessibility, `RoomLabelPlacement`), nunca asumiendo que el
  centroide geométrico esté dentro. La posición se recalcula al cambiar la
  geometría y no se almacena como segunda fuente de verdad. `RoomListing` expone
  número, nombre, superficie, perímetro y punto de etiqueta derivados para
  futuros listados y exportación técnica (DXF/SVG/PDF).
- La barra inferior incluye la categoría "Listados", que muestra todas las
  habitaciones y permite editar número y nombre. La persistencia local está
  cubierta por F6.1 (implementada, verificada por CI y validada físicamente),
  con esquema vigente v2 y niveles de F6.2; cualquier evolución futura debe
  conservar identidad, número, nombre, paredes, contorno y nivel validados,
  además de capas/materiales cuando existan.
- El área se calcula por la fórmula del cordelero sobre el contorno, en mm².
- Los cuadrados y rectángulos son rectángulos; no existe una entidad Square.
- Las operaciones de creación, movimiento y edición son atómicas: transacción,
  validación de dominio (`FloorPlan.validatePlan`) y commit con revisión.
- Eliminar una habitación (`FloorPlan.deleteRoom`) elimina solo el
  `RoomElement`: nunca borra sus paredes ni modifica habitaciones vecinas.
- Al eliminar una pared (`FloorPlan.deleteWall`) se eliminan en la misma
  transacción sus huecos en cascada y solo los vértices extremos que queden sin
  referencia en las paredes restantes; los vértices compartidos se preservan.
  Si ninguna habitación referencia la pared, las demás habitaciones no cambian.
  Si exactamente una habitación la referencia, la habitación amplía su contorno
  al espacio libre y cerrado situado al otro lado de la pared (cara acotada,
  simple y no ocupada por otra habitación), actualizando `wallIds`, contorno y
  área en la misma transacción. Si la pared separa dos o más habitaciones o la
  ampliación no es inequívoca/segura, se rechaza toda la operación sin cambios.
  La operación queda registrada como delta reversible por Undo/Redo.
- El editor no duplica geometría: dibuja y consulta siempre el modelo único.

## Acotación arquitectónica (F4)
- `DimensionElement` vive en `:geometry` como elemento derivado y no
  topológico; **nunca almacena el valor de la medida** (`valueMm` no existe en
  el elemento). El valor se resuelve siempre desde las anclas contra el modelo.
  No implementa `NonTopologicalElement`: toda edición pasa por transacciones y
  `EditRecorder`/Undo-Redo.
- Propiedades: `anchorA`/`anchorB` tipadas, `orientation`
  (`HORIZONTAL`/`VERTICAL`/`ALIGNED`), `offsetMm` firmado, `tier >= 1`,
  `chainId` opcional, `generated`, `layerId` y `visible`.
- Anclas tipadas estables:
  - `VertexRef(vertexId)`: posición del vértice.
  - `WallPointRef(wallId, offsetFromStartMm)`: punto sobre el eje a distancia
    del inicio; fuera de rango `[0, longitud + epsilon]` es inválido.
  - `WallFaceRef(wallId, face, offsetFromStartMm)`: punto sobre cara
    LEFT/RIGHT derivado con `PlanGeometry.facePoint` (eje ± espesor/2); cambiar
    espesor no altera cotas a eje pero sí a cara.
  - `OpeningEdgeRef(openingId, START/END)`: borde del `placement` derivado del
    hueco mediante `PlanGeometry.openingSpan`; mover/desplazar el hueco actualiza
    la cota.
  - Ninguna ancla usa la geometría unificada RAW_UNION; no se altera RAW_UNION
    ni sus contratos.
- `DimensionResolver` devuelve `OK`, `ORPHANED` o `INVALID`; `valueMm` es `null`
  cuando no es `OK` (prohibido inventar valores). `HORIZONTAL`/`VERTICAL` miden
  la proyección `|Δx|`/`|Δy|`; `ALIGNED` mide la distancia entre anclas. Las
  normales canónicas son `(0,1)` para HORIZONTAL, `(1,0)` para VERTICAL y la
  normal izquierda de la dirección canónica A→B para ALIGNED; líneas de cota,
  líneas auxiliares y `bounds` reales se derivan del modelo (`fitToContent` usa
  `DimensionResolver.bounds`; `DimensionElement.bounds()` es degenerado para no
  almacenar coordenadas).
- `DimensionValidation` (llamada desde `FloorPlan.validatePlan`) rechaza
  `offsetMm` no finito, `tier < 1`, ancla existente de tipo incorrecto y cotas
  duplicadas (mismo par de anclas sin importar orden + misma orientación; una
  cota por medida). Los IDs inexistentes se toleran en validación para conservar
  el estado `ORPHANED`: borrar pared, hueco o vértice no se bloquea y la cota
  queda marcada con aviso, nunca con un valor falso. Creación y edición sí exigen
  anclas resolubles `OK`, valor derivado mayor que el epsilon geométrico y sin
  duplicados.
- `DimensionPlan` concentra las operaciones transaccionales
  (`create`, `updateOffset`, `updateTier`, `flipSide`, `delete`,
  `addExteriorDimensions`). `addExteriorDimensions(..., replaceGenerated)`
  sustituye en una sola transacción/historial solo las cotas `generated = true`
  y conserva las manuales; deduplica frente a las cotas restantes.
- `DimensionPlanner.exterior` usa `PlanarFaceTraversal` para localizar el
  contorno exterior cerrado simple (cara de área firmada negativa), agrupa
  aristas colineales en tramos y genera hasta 3 niveles por tramo: tier 1
  huecos/distancias parciales, tier 2 tramos entre vértices interiores y tier 3
  total. Los offsets crecen hacia el exterior y las cadenas se identifican con
  `chainId` determinista. La separación entre niveles (`600 mm` por defecto) y
  el offset manual (`600 mm`) son valores de producto configurables, **no cifras
  normativas ISO**; no deben presentarse como requisitos de norma.
- Snap de anclas (`DimensionAnchorSnapper`): prioridad vértice > borde de hueco
  > cara/eje de pared según distancia real (empate: cara). No usa rejilla ni
  alineación porque no son anclas persistentes. `HitTester.hitDimension`
  selecciona por la línea de cota con prioridad vértice > hueco > dimensión >
  pared > círculo > rectángulo > segmento > habitación; las cotas huérfanas o
  inválidas no son golpeables.
- Medir → Acotación: **Lineal** y **Alineada** están disponibles (`EditorMode`
  `DIMENSION_LINEAR`/`DIMENSION_ALIGNED`); Angular, Radial y Diametral siguen
  `PLANNED`. La creación manual es tap-tap con snapping tipado; en Lineal la
  orientación se elige por el eje dominante y en Alineada es `ALIGNED`.
  Seleccionar una cota permite editar offset (numérico y arrastrando en
  `SELECT`), tier, invertir lado y eliminar; todas las mutaciones son
  transaccionales con Undo/Redo. La generación exterior tiene previsualización,
  confirmación y regeneración explícita (`replaceGenerated`).
- Render ISO verificable: línea de cota fina, líneas auxiliares finas, trazos
  oblicuos en los extremos, texto centrado encima/paralelo legible desde abajo,
  coma decimal, sin cruzar el texto con la línea; borradores/previsualización
  punteados. Una cota `ORPHANED`/`INVALID` muestra «Ancla perdida»/«Cota
  degenerada» y un marcador de aviso, nunca un número inventado; el editor
  muestra además un aviso con el número de cotas sin ancla válida. La precisión
  física (tamaño de texto/papel, separación impresa, flechas cerradas) y las
  pruebas UI instrumentadas quedan como seguimientos no bloqueantes históricos
  sin reabrir F4 (cerrada).
- F3 (topología y eje):
  - `FloorPlan.splitWall(model, wallId, point)` es atómica y transaccional:
    reutiliza/crea el vértice de corte, reparte los huecos conservando su
    identidad y posición física, actualiza `wallIds` y contorno derivado de las
    habitaciones afectadas (incluidas compartidas/adyacentes) y rechaza de forma
    explícita puntos fuera de la pared, extremos y cortes que atraviesan un
    hueco. La pared original desaparece y se crean dos tramos nuevos.
  - `FloorPlan.reverseWall(model, wallId)` es atómica y transaccional, conserva
    el `wallId`, invierte vértices y eje, recalcula cada hueco como
    `L - offset - ancho`, intercambia `referenceFace`, deriva el nuevo
    `placement` conservando la posición física del hueco y recalcula el contorno
    de las habitaciones que referencian la pared.
  - Integración con cotas F4 (`DimensionAnchorMigration`): al dividir, las anclas
    `WallPointRef`/`WallFaceRef` se migran al tramo que contiene su punto físico;
    si el offset coincide exactamente con el corte no se reasigna y queda
    `ORPHANED`. Al invertir, `WallPointRef`/`WallFaceRef` conservan el punto
    físico con offset `L - offset` (y cara intercambiada para `WallFaceRef`), y
    `OpeningEdgeRef` intercambia `START/END` si el hueco pertenece a la pared.
    `VertexRef` no cambia. Nunca se reasigna un ancla a un elemento ajeno ni se
    adivina un tramo; al eliminar elementos las anclas desaparecidas quedan
    `ORPHANED` y el usuario puede regenerar o borrar.
  - En `:app`, `SplitWallUseCase` y `ReverseWallUseCase` registran deltas en
    `EditRecorder`/`EditHistory` (Undo/Redo completo); el panel de pared y la
    acción contextual `REVERSE_WALL` exponen las operaciones. La persistencia F6.1
    futura debe serializar anclas por ID, offset firmado, tier, `chainId` y
    `generated` (nunca el valor), y unificar la precisión del offset en la clave
    de duplicados.
- **Estado F3 (cerrada; código histórico publicado en la línea que hoy es `main`, commit `540c1821c813fedd00590724bae4321262c70faf`, base `add1ae9`):**
  `splitWall` con migración determinista de cotas, `reverseWall`, casos de uso,
  intents y UI (panel de pared y acción contextual `REVERSE_WALL`), migración de
  anclas F4 (`DimensionAnchorMigration`), Undo/Redo por deltas y pruebas de
  dominio/regresión (`:geometry:test` +10, `:app:testDebugUnitTest` +5).
  Verificado en CI oficial run `50331995242` (`success`, 6m6s, job
  `155261807174` "Build, tests and APK": `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`,
  `BUILD SUCCESSFUL in 5m 35s`, `Upload debug APK`); artefacto
  `LaserPlan-debug` ID `17242863570` (API 13.659.860 bytes, digest zip
  `sha256:457b893c2f851031117cbb7d96dace6aad008cc670fe2d703e116a3a7a9932bc`,
  creado `2026-12-18T16:01:39Z`, expira `2027-01-01T16:01:37Z`);
  APK `app-debug.apk` 14.155.952 bytes, SHA-256
  `189b103d6b696c849623bc3f754d05877ff72b8a893b83d434fd8a93690c56c9`;
  metadatos `com.personal.laserplan`, versionCode 1, versionName 0.1.0,
  compileSdk 37, minSdk 26, targetSdk 36; firma Android Debug v2 (único
  firmante `CN=Android Debug`, certificado SHA-256
  `e1c9f6df9e532b5f23d4d6556d397e12e508f5040ff26e8222d194ae7c766fb9`);
  4 assets `assets/third_party/` (JTS-LICENSES.md, THIRD_PARTY_NOTICES.txt,
  EDL 1.0, EPL 2.0). Integrado en `main` (`837e247`); sin tags ni releases.
  F3 cerrada; validación física de F3.2 reconocida por dirección el
  2026-12-18. Seguimientos no bloqueantes: pruebas Compose UI
  instrumentadas (F5), reparación guiada de ancla huérfana y precisión de
  offsets en `canonicalAnchorKey` (F6.1).
  Observación no bloqueante: split se expone por panel (no acción contextual
  `SPLIT_WALL`) y rechazo de vértice en extremo cae en mensaje genérico. El
  commit documental posterior que registra esta evidencia no fue probado por la
  ejecución CI de `540c182`.
- **Estado F4 (cerrada):** código publicado en la línea integrada en `main`
  en el commit `db7d9e8e3450d82b262c7f6b42dbff746bd3d8fc`; CI oficial run `50266693219`
  `success` (`:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug`, `Upload debug APK`); artefacto `LaserPlan-debug` ID
  `17213657532`, APK `app-debug.apk` 14.139.568 bytes, SHA-256
  `5bef03efda08f89d0cb67c3929b7d4fed8ec2b7a5745d26de5d26834847b2a77`.
  F4 reconocida como completada por dirección (2026-12-18); seguimientos no
  bloqueantes en F5/F6.

## Estrategia de APK, CI y firma
- Durante el desarrollo se utiliza exclusivamente **APK Debug** como artefacto
  habitual. El workflow oficial ejecuta `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug` y `:app:assembleDebug`, y publica
  únicamente el artefacto `LaserPlan-debug` (retención de 14 días).
- No se compila Release en cada ejecución de CI, ni se crean GitHub Releases,
  tags o publicaciones externas sin autorización expresa.
- La firma Debug de Android es independiente de la futura firma Release. No
  reutilizar la clave Debug para distribución.
- La infraestructura de firma Release (bloque condicional activado por
  variables de entorno/propiedades fuera de Git y `.gitignore` para almacenes)
  está preparada, pero el keystore definitivo no se genera ni se utiliza hasta
  que LaserPlan esté estable y exista autorización.
- No almacenar claves privadas, contraseñas ni secretos en Git; no configurar
  secretos ficticios. Los nombres previstos y la estrategia de custodia se
  documentan en `docs/RELEASE_STRATEGY.md`.
- La configuración R8/ProGuard de Release se conserva sin debilitarla. Su
  compatibilidad definitiva con JTS 1.20.0, las licencias/avisos y las pruebas
  de aceptación se revalidan antes de la primera Release.
- Requisitos de la primera Release y estado de RAW_UNION/CI/licencias:
  `docs/RELEASE_STRATEGY.md`.

## Configuración local de compilación (Andronix Debian)
- `gradle.properties` incluye `org.gradle.configuration-cache=true` junto a
  `org.gradle.caching=true`, `org.gradle.parallel=true` y
  `org.gradle.jvmargs=-Xmx2048m`. Configuration Cache reduce el coste de
  configuración en ejecuciones repetidas; no acelera por sí solo la
  compilación de Kotlin. El Build Cache local suma 104 MiB y 284 entradas
  observadas.
- Comandos recomendados:
  - Iteración rápida (sin APK):
    `./gradlew :geometry:test :app:testDebugUnitTest :app:lintDebug`
  - Generación de APK Debug:
    `./gradlew :app:assembleDebug`
  - Verificación completa:
    `./gradlew :geometry:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
- Las ejecuciones locales no sustituyen la CI oficial y no constituyen
  evidencia oficial. Ver `docs/LOCAL_BUILD_OPTIMIZATION.md` y
  `docs/PROJECT_STATUS.md` para resultados y mediciones locales.

## Restricciones
- Funcionamiento completamente offline.
- No incorporar dependencias sin justificar necesidad,
  compatibilidad, mantenimiento y licencia.
- No depender de servicios externos.
- El repositorio GitHub es **público** desde el 2026-12-25 por autorización
  expresa del usuario (sustituye a la regla anterior de repositorio privado). Sin
  archivo LICENSE propio: todos los derechos reservados hasta decidirlo. No
  versionar secretos ni datos personales nuevos; usar la dirección `noreply` de
  GitHub en los commits.
- APK y pruebas oficiales mediante GitHub Actions (runners estándar); las
  verificaciones locales se documentan en `docs/LOCAL_BUILD_OPTIMIZATION.md` y
  `docs/PROJECT_STATUS.md`, diferenciadas claramente de las verificaciones
  CI oficiales.
- Las compilaciones locales no constituyen evidencia oficial.
- El artefacto habitual de desarrollo es `LaserPlan-debug`; no generar ni
  publicar APK Release rutinarios, tags ni GitHub Releases sin autorización
  expresa.
- No realizar operaciones destructivas en GitHub sin autorización expresa.
- No exponer credenciales ni secretos.

## Metodología
0. **Verificar rama, worktree, commit base y estado Git antes de implementar cada
   fase.** Trabajar solo en la rama/línea autorizada explícitamente; revisar
   worktrees, divergencia y cambios WIP. Si aparece una divergencia o un cambio
   ajeno, detenerse antes de modificar o publicar y conservar intactos los
   worktrees y cambios existentes (no limpiar, sobrescribir ni descartar).
1. Inspeccionar código, documentación y Git.
2. Investigar documentación oficial y alternativas.
3. Identificar causa raíz y planificar.
4. Implementar la solución mínima y mantenible.
5. Verificar con pruebas pertinentes.
6. Actualizar docs/PROJECT_STATUS.md.

Documentar únicamente hechos comprobados.
Diferenciar implementado, pendiente y verificado.
No avanzar de fase con defectos importantes.

## Estándar de documentación de código (KDoc) — trayectoria BIM
- **Norma de ingeniería, no decisión arquitectónica:** el nuevo código Kotlin de
  la trayectoria BIM debe documentarse con KDoc. Esta norma no crea una nueva
  decisión `D` ni modifica D1–D11 (aprobadas en su alcance arquitectónico) ni
  el roadmap; D11 mantiene sus contratos y detalles técnicos pendientes de
  validación y desarrollo por fases.
- **Alcance obligatorio:** todo código Kotlin nuevo de la trayectoria BIM,
  especialmente los contratos públicos y el código de geometría (`:geometry`),
  operaciones BIM, parametrización, persistencia y transacciones. Las
  modificaciones sustanciales de código BIM existente mantienen y actualizan su
  KDoc; el código legado no se reescribe retroactivamente por esta norma.
- **Contenido cuando sea relevante:** propósito y responsabilidad; unidades
  (milímetros internos y mm²/mm³ si se derivan); coordenadas y sistema de
  referencia (mundo, niveles y datum); tolerancias (referencia a
  `GeometryTolerances`/`InteractionTolerances` y semántica del epsilon);
  invariantes; precondiciones; efectos (mutación, pureza/inmutabilidad,
  transacción atómica, Undo/Redo, determinismo y orden por ID); errores,
  diagnósticos y comportamiento de rechazo/fallback.
- **Sincronización y estilo:** el KDoc debe describir el comportamiento real y
  actualizarse en el mismo cambio que el código; evitar comentarios redundantes,
  obvios o especulativos y no documentar como implementado lo que siga pendiente
  de aprobación.
- **D12 y deuda heredada:** D12 (cierre documental de F6.5.1.2 y correcciones de
  estado) queda registrada como resuelta documentalmente; no es una decisión
  arquitectónica ni se reabre. La deuda KDoc heredada del código legado (p. ej.
  `PlanDocumentDto` «esquema 4»/`PlanCodec.encode` «esquema v3») es una tarea
  técnica independiente, no bloqueante para BIM, fuera de D12 y no ejecutada por
  esta norma.

## Coordinación, programación y modelos

### 1. Responsabilidades
DeepSeek (arquitecto jefe de la sesión) es el único coordinador y programador.
Es el único responsable de:
- Coordinar y planificar el trabajo.
- Distribuir y supervisar tareas.
- Programar y modificar archivos.
- Aplicar parches, corregir código e integrar resultados.
- Tomar las decisiones técnicas definitivas.

### 2. Proveedores auxiliares
DeepSeek puede utilizar a discreción, siempre que aporten valor:
- GitHub Copilot.
- Google Gemini.
- OpenAI Codex.
- Kilo Auto Free.

Delegar siempre que resulte útil, especialmente:
- Investigación técnica y documentación.
- Auditorías arquitectónicas y de código.
- Análisis de dependencias y compatibilidad.
- Diseño y revisión de pruebas.
- Diagnóstico de errores y regresiones.
- Revisión de cambios.
- Análisis de GitHub Actions, logs y artefactos.
- Documentación y evaluación de alternativas.


### 3. Comprobación obligatoria antes de delegar
Antes de utilizar cualquier modelo auxiliar:
1. Comprobar que el proveedor está autenticado y operativo.
2. Verificar que el modelo concreto está disponible y activo.
3. Comprobar que dispone de cuota gratuita.
4. Confirmar que la operación no genera costes.
5. Cuando sea posible, realizar una prueba mínima de respuesta.

No confundir un modelo configurado con uno realmente disponible. Repetir la
comprobación cuando existan indicios de cambios de disponibilidad, errores de
autenticación, cuota o conexión.

### 4. Delegación flexible
- DeepSeek decide qué proveedor utilizar, cuándo y para qué.
- Los auxiliares pueden fallar, agotar cuota o dejar de estar disponibles en
  cualquier momento.
- Si un proveedor falla, omitirlo y continuar con los disponibles.
- No esperar innecesariamente ni bloquear el trabajo por un auxiliar.
- Evitar delegaciones redundantes y aprovechar las especialidades de cada
  modelo.
- DeepSeek revisa y valida los resultados antes de incorporarlos.

### 5. Restricciones innegociables
- Ningún auxiliar puede coordinar ni programar.
- Ningún auxiliar puede modificar archivos, aplicar parches ni integrar
  cambios.
- DeepSeek es el único implementador, sin excepciones ni sustitutos.
- Si DeepSeek no puede implementar por falta de cuota, detener la
  implementación. Las tareas auxiliares de investigación o auditoría pueden
  continuar si resulta útil.

### 6. Ejecución
Objetivo: maximizar la capacidad de investigación, auditoría y verificación
mediante delegación multimodelo, manteniendo una única autoridad de
coordinación y programación: DeepSeek.

## Versiones fijadas inicialmente
- AGP 9.4.1.
- Gradle Wrapper 9.6.0.
- Kotlin Gradle Plugin 2.5.0.
- Compose Compiler Plugin 2.5.0.
- Compose BOM 2026.12.00.
- Activity Compose 1.13.0.
- JDK 17.
- Versiones centralizadas en gradle/libs.versions.toml.

AGP 9 incorpora Kotlin integrado. No aplicar kotlin-android
en el módulo Android. La versión KGP declarada debe mantenerse
compatible con AGP y Compose Compiler.

## Convenciones permanentes de presentación (F5)
- **i18n:** todo texto visible de chrome/UI/catálogo/errores/estados/etiquetas de
  Deshacer/Rehacer se extrae a `strings.xml` y se resuelve en Compose
  con `resolveEditorMessage`/`editorMessageText`/`rememberEditorMessageResolver`.
  Las capas puras (navegación, presentación, historial, estado) nunca hardcodean
  texto; usan `EditorMessage` (cadena simple o plurales con `pluralEditorMessage`,
  `isPlural`, `quantity`, `pluralsResId`). El formato numérico de campos y textos
  usa `Locale.getDefault()`/recursos (p. ej. `EditorDimensionRenderPolicy.formatValueMm`
  respeta el separador decimal del locale).
- **Accesibilidad:** objetivos táctiles ≥ 48 dp centralizados en
  `EditorAccessibility.MIN_TOUCH_TARGET_DP` (`Role.Button`, `Role.Tab`,
  `Role.RadioButton`), `contentDescription`, `stateDescription`, `selected`/
  `disabled`, `semantics(mergeDescendants=true)`, `focusable()`, banners de estado
  con `liveRegion=Polite`, banner de error con `liveRegion=Assertive`, aviso de
  cotas huérfanas con `clearAndSetSemantics`, anuncios de selección con
  `AccessibilityManager`/`AccessibilityEvent` (API 26-36, sin dependencia nueva),
  HUD activo con `liveRegion=Polite` y teclas de navegación estándar de Compose.
- **Teclado físico:** atajos deterministas del lienzo en `EditorKeyboardShortcuts`
  (flechas pan 40 px, `=`/`+`/NumPadAdd zoom 1.2, `-`/NumPadSubtract 0.8,
  Escape cancelar/salir/limpiar selección, Delete/Backspace borrado con
  confirmación); no consumen eventos no mapeados.
- **Benchmark JVM ≠ FPS Android:** las pruebas de fusión JTS/RAW_UNION en `:geometry`
  (host/JDK 17, escenario 200 paredes + 50 huecos) miden solo unión/caché; no son
  medición de FPS ni de renderizado Compose+Android en dispositivo. La medición de
  60 FPS/p50/p90/p99 de frame time y % jank requiere dispositivo/emulador API 36
  de gama media, build Release con R8 y secuencia fija, y aún no se ha realizado.

## Estado de fases reconocido (actualizado 2026-12-22)
- **Estado vigente:** base verificada antes de esta corrección documental del
  estado de D11 (2026-12-22): `main` =
  `f22b283d6d99cd0d6df3fa5c64fb85e42eb7dc8a` (`docs: formalizar KDoc BIM y
  aclarar D12 [skip ci]`), sincronizada con `origin/main`; ese SHA corresponde a
  la última publicación (**KDoc/D12**, `[skip ci]`, `total_count = 0` de
  workflows y sin APK; antes precisión D11 en `745d4d1`, también con
  `[skip ci]`); esta corrección documental (estado de aprobación de D11) se
  publica en el commit posterior con `[skip ci]` (no probado por CI). **D11 fue
  aprobada expresamente por el usuario el 22/12/2026 en su alcance
  arquitectónico; los contratos y detalles técnicos no definidos siguen
  pendientes de validación y desarrollo por fases y la aprobación no autoriza
  por sí misma implementación, código, dependencias ni cambios de Gradle.** La
  implementación de F6.5.1.2 es
  `b7d75260e0bb8586e6f5c51a72dd5587cfdad497` y su commit documental de
  auditoría `69ee2bf52af0a3dc8e4eacc56990e10447cfc655`. F0–F5.2.3 cerradas; F5.4
  aplazada hasta completar la aplicación; F6.0 completada y cerrada; F6.1 y
  F6.2 completadas, publicadas en `main`, verificadas por CI oficial y
  validadas físicamente por el usuario; **F6.3 completada, publicada en `main`,
  verificada por CI oficial (run `50651701726`, job `156294505469`, APK
  `LaserPlan-debug` ID `17376643415`) y validada físicamente por el usuario
  (cerrada)**; **F6.4 completada, publicada en `main` (`16dbec5`), verificada
  por CI oficial (run `50679102587`, job `156380406603`, APK `LaserPlan-debug`
  ID `17387054014`) y validada físicamente por el usuario (cerrada)**;
  **F6.5.1.1 completada y cerrada**: implementación publicada en `main`
  (`bc46f4d`), verificada por CI oficial (run `50859480057`, job
  `156977188611`, APK `LaserPlan-debug` ID `17463114597`) y validada
  físicamente por el usuario; **F6.5.1.2 completada y cerrada**: implementación
  publicada en `main` (`b7d7526`, puertas batientes de una hoja con bisagra y
  giro configurables, esquema v5), commit documental `69ee2bf`, auditada como
  oficial (run `50915316938`, job `157170151331`, APK `LaserPlan-debug` ID
  `17488655167`) y validada físicamente por el usuario (constancia registrada
  2026-12-22). **F6.5 parcialmente completada** (F6.5.1.1/F6.5.1.2 cerradas y no
  reabiertas; resto no implementado/congelado) con **D2 aprobada (congelar y
  absorber):** se detienen nuevas funcionalidades del modelo heredado; F6.6–F6.9
  se absorben en BIM-5 y F6.10–F6.12 en BIM-7 con dependencias granulares; el
  el editor heredado es opcional y solo se conserva temporalmente por necesidad técnica u operativa demostrable, sin puerta de paridad BIM-2, con
  **especificación gráfica arquitectónica 2D actualizada en
  `docs/ARCHITECTURAL_GRAPHICS_SPEC.md`** (F6.5.1.1 §8 con T1–T7 y F6.5.1.2 en
  §9) y **arquitectura BIM v1.11 en `docs/BIM_ARCHITECTURE_V1.md`** (solo
  documentación, sin implementación ni modificación de Gradle;
  D1/D2/D3/D4/D5/D6/D7/D8/D9/D10/D11 aprobadas en su alcance arquitectónico
  (D11 aprobada el 22/12/2026; contratos y detalles no definidos pendientes de
  validación y desarrollo por fases); D12 resuelta documentalmente, no es
  decisión arquitectónica ni se reabre, y la deuda KDoc heredada es tarea
  técnica independiente no bloqueante para BIM; KDoc obligatorio en el nuevo
  código Kotlin BIM). No se reabren fases cerradas.
  Evidencia CI oficial de F6.3: run `50651701726` (`success`, commit
  `28f644220f6006528fc98fdeab3a96778cded4f2`); detalle de ZIP, SHA-256 y
  expiración en `docs/PROJECT_STATUS.md`. Las secciones fechadas y las
  referencias a `raw-union-candidate`, `f1-f2-candidate` o
  `f6.1-integration` son registro histórico de la línea ya integrada en `main`.
- **F0–F4 (cerradas):** incluida la validación física de F3.2 (división e
  inversión de eje de pared) reconocida por dirección el 2026-12-18 (CI
  oficial `50331995242` y `50266693219` verdes). Seguimientos no bloqueantes:
  pruebas Compose UI instrumentadas (F5), reparación guiada de ancla huérfana y
  precisión de offsets en `canonicalAnchorKey` (F6.1).
- **F5.0 (medición):** definido y publicado en `raw-union-candidate` (commit
  `263cd9acdb6220496fde0af3b103d9fa682be1da`; CI oficial `50373253101`
  `success`), sin dependencias nuevas; escenario 200 paredes + 50 huecos basado
  en `WallJoinModelIntegrationTest.buildLargeElements`; prueba JVM
  `doscientasParedesYCincuentaHuecosConCachePorRevision` mide solo unión/caché
  (~58 ms citado), no FPS/Compose/dispositivo. Evaluadas opciones de
  instrumentación (Macrobenchmark, JankStats, Perfetto/tracing, Compose UI
  test/Robolectric, `adb dumpsys gfxinfo`/FrameMetrics) sin añadirlas; aún no
  hay medición Android real.
- **F5.0 optimización de rendimiento (2026-12-19, rama `raw-union-candidate`,
  publicado):** publicada en el commit
  `8a31feda04c343ac1bd2afc4c2fc5cd23714d7ce` (base `9cee7ff`); integrado
  posteriormente en `main` (`837e247`); sin tags ni releases. Auditoría estática de
  Compose/Canvas, recomposiciones,
  snapshots, snapping, hit-testing y RAW_UNION/JTS; sin dependencias nuevas,
  benchmarks, generadores artificiales ni código de prueba en producción.
  Optimizaciones aplicadas: `WallJoinGeometry` con índice lazy en `outlineFor`
  y caché sincronizada de `boundarySegmentsForWall`; `HitTester` con
  sobrecargas por snapshot, una sola captura por golpe y bucles con desempate
  por ID equivalente; `SnapEngine` con mejor candidato sin lista de candidatos,
  intersecciones limitadas a paredes cercanas al cursor con margen epsilon,
  `WallFace.entries`, normal reutilizada y exclusión opcional de IDs para
  arrastre; `DimensionAnchorSnapper` sin ordenaciones redundantes;
  `EditorViewModel.currentElements` reutiliza `planSnapshot` si la revisión
  coincide y recurre a `model.snapshot()` ante mutación externa, con exclusión
  de arrastre precomputada; `EditorScreen` cachea por snapshot cotas,
  resoluciones y previsualizaciones, acota `remember` y `TopBar` con parámetros
  primitivos, elimina filtros intermedios y `visibleWorldBounds()` repetidos en
  bucles, amplía `rememberTextMeasurer(cacheSize=256)` y dibuja el layout de
  habitación ya medido; `ToolCategory.entries`. Semántica geométrica,
  topología, precisión, selección, cotas, historial y RAW_UNION/JTS
  conservados. Pruebas locales (NO evidencia oficial): `:geometry:test` 330/0 y
  `:app:testDebugUnitTest` 231/0; regresiones en
  `WallJoinGeometryLookupTest`, `HitTesterSnapshotTest`, `SnapEngineTest`,
  `DimensionAnchorSnapperTest`, `EditorF2Test` y
  `EditorDimensionRenderPolicyTest`. Verificación oficial CI/APK
  (2026-12-19): run `50417964297` `success` (`workflow_dispatch` sobre
  `raw-union-candidate`, 2026-12-19T00:25:54Z–00:31:14Z; job `155560778924`
  "Build, tests and APK", 5m12s; `:geometry:test`, `:app:testDebugUnitTest`,
  `:app:lintDebug`, `:app:assembleDebug`, `BUILD SUCCESSFUL in 4m 49s`,
  `Upload debug APK`). Artefacto `LaserPlan-debug` ID `17279199590` (API
  13.705.590 bytes, digest zip
  `sha256:1112a0f248acbef23f027332280176addb76564b55c75e6718e674dd07381da8`,
  creado 2026-12-19T00:31:11Z, expira 2027-01-02T00:31:10Z); APK
  `app-debug.apk` 14.368.232 bytes, SHA-256
  `351ef4fbf4cf933a86a731edd3476b4fd42bcbc4168bb886cec90da32945bace`,
  `unzip -t` y APK Signature Scheme v2 correctos (firmante único
  `CN=Android Debug`, certificado SHA-256
  `44ace335bb6f6a64782666fa2ff2a27f7722874cf3146565e18b025d33f8d0af`).
  Validación funcional física en dispositivo confirmada por el usuario para
  F5.0/F5.1; F5.0 cerrada. La medición Android real de FPS/frame time/jank
  corresponde a **F5.4, aplazada**, y no se declara cubierta.
  El commit documental posterior que registra esta evidencia no fue probado
  por la ejecución CI de `8a31fed`.
- **F5.1 (accesibilidad + i18n):** cambios implementados y publicados en
  `:app` en el commit `263cd9acdb6220496fde0af3b103d9fa682be1da` (CI oficial
  `50373253101` `success`; artefacto `LaserPlan-debug` ID `17261436413`, APK
  14.351.848 bytes, SHA-256
  `63b3b68fff512a2a24796da75f17d197e8bfb3ecb413da93514eabf2417eac2f`).
  Validación funcional física en dispositivo confirmada por el usuario; las
  pruebas específicas y mediciones pendientes se documentan por separado y no
  se confunden con esa validación funcional. Incluye
  `EditorMessage`, `EditorText`, `EditorAccessibility`, `EditorKeyboard`,
  `EditorBottomBar`, `EditorContextMenu`, `EditorDimensionRenderPolicy`,
  `WallJoinUiPresentation`, `EditorErrorMessages`, `EditorIntent`,
  `EditorUiState`, `EditorViewModel`, `EditHistory`, `EditorUseCases`,
  `EditorDimensionUseCases`, `strings.xml`; `:geometry` sin modificar.
  bloqueantes registrados en su fecha (no reabren F5.1): teclado físico,
  foco del Canvas, escalado de fuente y contraste; TalkBack no es requisito de
  aceptación. El commit
  documental posterior que registra esta evidencia no fue probado por la
  ejecución CI de `263cd9a`.
- **F5.1 corrección de regresión visual:** publicada en `raw-union-candidate`
  (commit `2012e64f0452323d87451f40bb16bb06a65d31cd`); CI oficial run
  `50395239934` `success` (job `155483406238` "Build, tests and APK", 6m8s;
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug`, `BUILD SUCCESSFUL in 5m 39s`, `Upload debug APK`).
  Artefacto `LaserPlan-debug` ID `17270802885` (API 13.704.308 bytes, digest
  zip `sha256:47f2ca5351b9b60c897f44e131677f5142eeeb88333b238fa22c963d4bba3fac`);
  APK `app-debug.apk` 14.368.232 bytes, SHA-256
  `6be9c1c44b7074dc5417d9bf71153ef810befc33326ada54602d7c4e5b4fd33c`,
  `unzip -t` y APK Signature Scheme v2 correctos (firmante único
  `CN=Android Debug`, certificado SHA-256
  `9680d8a5783a0fc91048f0ce9c97a13e44b1688b157382e40d717aab4d263b51`).
  Corrige la causa raíz de layout F5.1 (ranura inferior `heightIn(min=52.dp)`
  con `fillMaxWidth()` en `EditorBottomBar`/`ActiveToolHud`, `Canvas` con
  altura útil, menú contextual y rejilla visibles) y añade `EditorGridRenderPolicy`
  **APTO** sin bloqueantes. Validación funcional física en dispositivo
  confirmada por el usuario con el APK oficial; no se confunde con la medición
  de rendimiento de F5.4 (aplazada) ni con seguimientos no bloqueantes
  históricos (p. ej. teclado físico, contraste). TalkBack no es requisito. El
  commit documental posterior no fue
  probado por la ejecución CI de `2012e64`.
- **F5.2.1 (GRID/SNAP/ORTO) y F5.2.2 (visibilidad del panel de propiedades):**
  implementados y publicados en `raw-union-candidate` (commit `41625959de61c43467ae2e5d53fe0726548b7edc`,
  base `b00bf89`), con CI oficial run `50472455910` `success` (job
  `155736402627` "Build, tests and APK", 5m2s; `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`,
  `BUILD SUCCESSFUL in 4m 35s`); artefacto `LaserPlan-debug` ID `17303289722`
  (API 13.708.439 bytes, digest zip
  `sha256:7125b23db1c41358cb069ea476a32de10a43d71369a8711865f6f4b8b8fa10`), APK `app-debug.apk` 14.369.072 bytes, SHA-256
  `317ac398deda30c156fc6d3a24a70582d61c0b7c7342528f23dac630688991ec`, `unzip -t` correcto, firma V2 Android Debug
  (certificado SHA-256 `29864bfa1ec56813cfd1bb2088d917d74f67fb5c379a1f9b0174c143240b5a2f`). El commit documental posterior que
  registra esta evidencia no fue probado por la ejecución CI de `4162595`.
  F5.2.1: `AngularConstraint` puro en `:geometry` (8 ángulos de 45°, sin acoplar
  a `SnapEngine`), composición ORTO+SNAP con prioridad de snap explícito a
  referencias geométricas, botón ORTO `∠` junto a GRID en la barra superior con
  estados visuales/semánticos independientes, aplicación a dibujo (pared,
  línea, rectángulo, círculo) y arrastre de vértices; la entrada numérica
  explícita no se redondea y los arrastres escalares (cota) no se ven
  afectados. F5.2.2: `EditorPanelPolicy` pura centraliza un único panel visible;
  oculta propiedades durante herramienta activa, borrador, arrastre de vértice,
  arrastre de cota, previsualización y creación de habitación; conserva
  selección al entrar/salir de herramientas y evita paneles superpuestos.
  Pruebas nuevas en `:geometry` y `:app` (JVM y Robolectric/Compose) y ajuste de
  `DrawingF1Test` a la nueva semántica ORTO sin `ALIGNMENT`. Verificación local
  diagnóstica no oficial (`:geometry:test` 336/336, `:app:testDebugUnitTest`
  264/264, `lintDebug` y `assembleDebug` locales) y CI oficial `50472455910`
  `success`; validación física en dispositivo confirmada por el usuario
  (2026-12-19). Sin dependencias nuevas; `:geometry` sin Android; offline
  conservado.
- **F5.2.3 (panel de propiedades en dos estados y SNAP; 2026-12-19, publicado
  en `raw-union-candidate` commit `42fef1c`, CI oficial `50480854489`
  `success`, APK `17307570611`; validada físicamente por el usuario
  (2026-12-19); cerrada):**
  - El panel de propiedades es un bottom sheet no modal propio (no
    `ModalBottomSheet`/`BottomSheetScaffold` de Material 3) con exactamente dos
    estados: **Principal** (propiedades esenciales/frecuentes) y **Completo**
    (todas las propiedades editables necesarias para configurar el objeto).
    `EditorPropertySheetPolicy` (pura) define los campos reales por entidad y
    la transición por gesto vertical (umbral 24 dp); la UI añade un control
    segmentado Principal/Completo con semántica `Role.Tab`/`selected`. No se
    muestran propiedades ficticias ni controles sin funcionalidad; las
    métricas/valores derivados son de solo lectura y las acciones reales
    (invertir eje/cara/lado, dividir, eliminar) conservan transacciones,
    validación y Undo/Redo.
  - El sheet vive en la columna del layout (no como overlay), con alto máximo
    del 42 % del alto útil (tope 340 dp) y contenido con scroll vertical; se
    mantiene oculto durante operaciones activas según F5.2.2 y
    `safeDrawingPadding` cubre el teclado/IME. El estado del sheet se reinicia
    al cambiar de selección y no se conserva si el panel se oculta.
  - SNAP es un control independiente de GRID y ORTO en la barra superior
    (orden GRID, ORTO `∠`, SNAP `🧲`, zoom/ajustar). SNAP alterna los
    candidatos geométricos de `SnapEngine` sin modificar el motor (con SNAP
    desactivado se le pasa un plano vacío); GRID conserva la rejilla visual y
    el fallback de rejilla; ORTO aplica `AngularConstraint` después del snap.
    Los tres conservan estados `selected`/`stateDescription` accesibles y la
    barra es desplazable horizontalmente en anchos estrechos. El símbolo emoji
    de SNAP y el resto de la funcionalidad fueron confirmados en dispositivo
    físico por el usuario (2026-12-19). F5.2.3 está publicado en
    `raw-union-candidate` (commit `42fef1c`; CI oficial `50480854489`
    `success`; APK `LaserPlan-debug` ID `17307570611`, SHA-256
    `02b436fb17600e864f58f4e2c078a92e88a54996f40399a859dbc95dc10ae4ba`);
    **cerrada y validada físicamente** (SNAP `🧲`, gesto/scroll, teclado/IME,
    escalado de fuente; TalkBack no es requisito).
- **F5.4 (aplazada hasta completar la aplicación):** caché por revisión,
  culling general, sin allocaciones y lupa. Las capacidades descartadas por
  producto (háptica, RTL, idiomas adicionales y tareas de orientación) no son
  pendientes ni se reabren; TalkBack no es requisito de aceptación. `main` =
  `837e247`; sin tags ni releases.
- **F6.0–F6.12 (2026-12-19/20):** F6 es el programa general de evolución CAD
  arquitectónica. **F6.0 (auditoría y planificación) completada y cerrada**,
  con documentación integrada en `main`; **F6.1 (persistencia local, ciclo de
  proyecto y gestión multiproyecto) completada, publicada en `main`,
  verificada por CI oficial y validada físicamente por el usuario**; **F6.2
  (gestión de niveles) completada, publicada en `main`, verificada por CI
  oficial y validada físicamente por el usuario**; **F6.3 completada,
  publicada en `main`, verificada por CI oficial y validada físicamente por el
  usuario (cerrada); F6.4 completada, publicada en `main` (`16dbec5`),
  verificada por CI oficial, APK Debug verificado y validada físicamente por
  el usuario (cerrada); F6.5 parcialmente completada y F6.6–F6.12 absorbidas
  según D2 (congelar y absorber; sin implementación en el legado);
  especificación gráfica arquitectónica 2D actualizada
  (`docs/ARCHITECTURAL_GRAPHICS_SPEC.md`) con el diseño técnico de F6.5.1.1
  en §8 (T1–T7) y el desarrollo de F6.5.1.2 en §9; **F6.5.1.1 completada y
  cerrada** (publicada en `main` `bc46f4d`, CI oficial run `50859480057`, APK
  `LaserPlan-debug` ID `17463114597` y validación física del usuario);
  **F6.5.1.2 completada y cerrada** (publicada en `main` `b7d7526`, commit
  `50915316938`, APK `LaserPlan-debug` ID `17488655167` y validación física
  confirmada por el usuario); resto de F6.5 no implementado y F6.6–F6.12 sin
  iniciar en el legado (absorbidas por D2)**. **D2 aprobada (2026-12-22):**
  F6.5 queda parcialmente completada; se detienen nuevas funcionalidades del
  modelo heredado; F6.6–F6.9 se absorben en BIM-5 y F6.10–F6.12 en BIM-7 con
  dependencias granulares; el editor heredado es opcional y solo se conserva
  temporalmente por necesidad técnica u operativa demostrable, sin puerta de
  paridad BIM-2. Las referencias históricas a
  «F6» como persistencia local equivalen a **F6.1**. Evidencia vigente en
  `docs/PROJECT_STATUS.md`; fases, contratos y aceptación en
  `docs/PLAN_EDITOR_2D.md` §F6; arquitectura BIM v1.12
  (D1–D11 aprobadas en su alcance arquitectónico; contratos y detalles técnicos
  no definidos pendientes de validación y desarrollo por fases; sin implementar)
  en `docs/BIM_ARCHITECTURE_V1.md`.

## Programa F6 — evolución CAD arquitectónica (decisión permanente, 2026-12-19)

- **D2 aprobada (2026-12-22, congelar y absorber):** se detienen nuevas
  funcionalidades del modelo heredado; F6.5 queda parcialmente completada
  (F6.5.1.1/F6.5.1.2 cerradas, sin reabrir); F6.6–F6.9 se absorben en BIM-5 y
  F6.10–F6.12 en BIM-7 con dependencias granulares; el editor/modelo heredado es
  opcional y solo se conserva temporalmente por necesidad demostrable, sin puerta
  de paridad BIM-2. El alcance F6 descrito
  abajo se conserva como registro del programa y de las fases cerradas; las
  fases F6.6–F6.12 no se implementan en el legado.
- **Alcance aprobado:** F6 es el programa general F6.0–F6.12 hacia un editor
  CAD arquitectónico 2D profesional (paredes, habitaciones, puertas/ventanas,
  pilares, escaleras, suelos, cubiertas, niveles, mediciones, listados y
  exportación DXF/SVG/PDF). La persistencia local y el ciclo de proyecto son F6.1.
  F5.2.3 está cerrada y validada físicamente por el usuario (2026-12-19);
  F5.4 sigue aplazada hasta completar la aplicación y no se reabren fases
  cerradas F0–F5.2.3.
- **Modelo único de proyecto:** un único modelo de proyecto como fuente de
  verdad, coordinado en `:geometry` y consumido por `:app` mediante casos de
  uso; un único `GeometryModel` con referencias a niveles. Identidades
  estables para todas las entidades y relaciones; unidades internas en mm;
  nunca se persiste o duplica geometría derivada, valores de cota, cantidades
  ni cachés. Toda edición pasa por transacción, validación y Undo/Redo.
- **Niveles y topología:** los niveles tienen identidad estable, nombre,
  elevación en mm, altura por defecto y orden; la UI trabaja con un nivel
  activo. Cada vértice, pared, hueco y habitación pertenece a un único nivel
  y la topología se valida independientemente dentro de cada nivel; no se
  comparten vértices, paredes ni habitaciones entre niveles. Los elementos que
  cruzan niveles (escaleras, pilares, cubiertas, futuras instalaciones)
  referencian niveles por ID y validan referencias/elevaciones sin fusionar
  topología. El 2D filtra por nivel; el futuro 3D derivará del mismo modelo y
  **no se implementa en F6**.
- **Geometría derivada:** RAW_UNION sigue siendo derivado y regenerable de
  paredes sin modificar el modelo. Los huecos profesionales (F6.5), pilares,
  suelos, cubiertas y escaleras se derivan en `:geometry` con contratos puros,
  validados, con caché por revisión e invalidación determinista. JTS 1.20.0
  permanece encapsulado en un adaptador interno de `:geometry`; ningún tipo
  JTS se expone fuera ni se persiste. Render, hit-test, snap, listados y
  exportación consumen las mismas vistas/políticas derivadas; los fallos devuelven
  diagnóstico/fallback sin modificar el modelo.
- **Extensión de entidades:** cada entidad nueva declara contratos pequeños y
  explícitos de validación, edición transaccional, persistencia, render/hit,
  snapping, derivación y listado cuando aplique. Se usan funciones/políticas
  puras y `when` exhaustivos controlados; **no** se construyen frameworks
  genéricos prematuros ni abstracciones sin caso real, y no se crean módulos
  Gradle nuevos sin necesidad justificada.
- **Capas y materiales (práctico, no BIM):** capas con ID estable, nombre,
  visibilidad, bloqueo, color, grosor básico e impresión; materiales con ID,
  nombre, categoría y representación mínima (color/trama). Los elementos
  referencian capa/material por ID; los listados agregan cantidades derivadas.
  No hay cálculo estructural, térmico, acústico, energético, MEP ni
  bibliotecas externas; la ausencia se representa explícitamente y las
  migraciones asignan valores por defecto.
- **Persistencia (F6.1):** esquema versionado del proyecto con migraciones
  explícitas y **DTOs/versionado de persistencia propios, independientes de
  las clases internas del dominio** (`GeometryElement`, `FloorPlan`,
  `GeometryModel`, etc.), con mapeadores explícitos. El esquema v1 inicial de
  F6.1 cubría solo el estado existente (metadatos, elementos actuales e IDs,
  anclas por ID, `layerId`/`visible`/`fill`, ajustes) y fue migrado en F6.2 al
  **esquema vigente v2** con `levels[]` y `levelId` obligatorio; las fases
  futuras evolucionan mediante nuevos DTOs/migraciones **sin anticipar
  entidades inexistentes**. Validación completa al cargar; archivo corrupto,
  truncado o de versión futura no altera el proyecto activo ni borra el último
  guardado válido; guardado manual, autosave y recuperación offline en
  almacenamiento privado con escritura atómica. Se persiste solo la fuente de
  verdad, nunca derivados. El mecanismo de serialización se resolvió en F6.1
  con códec JSON estricto propio sin dependencias nuevas; F6.0 no añadió
  ninguna.
- **Mediciones y BLE (F6.10):** mediciones persistentes con identidad, nivel,
  origen manual/BLE, fecha/notas y anclas por ID; valores derivados; historial
  y listado. Cotas actuales conservan `OK`/`ORPHANED`/`INVALID`; Angular,
  Radial y Diametral se incorporan con anclas explícitas. BLE se integra en
  `:app` con puerto desacoplado de `:geometry`, con pruebas sin hardware, solo
  cuando niveles y mediciones estén preparados.
- **Listados e informes (F6.11):** vistas derivadas de solo lectura por nivel,
  tipo y material; fórmulas únicas compartidas con exportación; sin copias de
  cantidades. Listados planificados solo se habilitan con entidad/contrato
  implementados.
- **Exportación (F6.12):** LaserPlan exporta **DXF, SVG y PDF**, siempre
  generados desde el modelo del proyecto y las vistas derivadas/cotas
  resueltas/listados, **nunca mediante captura de pantalla ni exportación del
  Canvas Compose**:
  - **DXF prioritario para intercambio CAD** con AutoCAD y otros programas:
    ASCII documentado, entidades editables, unidades mm, capas, geometría y
    cotas; subconjunto de entidades/estilos y limitaciones documentados.
  - **SVG vectorial complementario** para visualización e intercambio:
    `viewBox`, grupos por capa/nivel, geometría, textos y estilos, sin
    scripts ni recursos externos.
  - **PDF vectorial para documentación e impresión:** hojas por nivel/escala,
    cajetín, norte/leyenda, estilos por capa/material, símbolos, cotas,
    etiquetas y anexos de listados; multipágina y determinista.
  - Los tres formatos deben tener contrato, alcance, limitaciones y pruebas
    de interoperabilidad documentados (incluida prueba con AutoCAD y otros
    visores/CAD cuando aplique). No se crea un framework de exportación ni un
    IR gráfico universal; se comparten solo utilidades puras mínimas y las
    vistas derivadas existentes.
  - Antes de añadir dependencias se investigan y comparan alternativas
    (códec/escritor propio, plataforma Android, bibliotecas) valorando
    compatibilidad, licencia, mantenimiento, offline, tamaño/R8 y pruebas. La
    evaluación preliminar está en `docs/PLAN_EDITOR_2D.md` §F6.12.2 y no
    selecciona dependencia; F6.0 no añade ninguna. DWG nativo, objetos
    propietarios AutoCAD y edición bidireccional quedan fuera del alcance
    inicial.
- **Fases y dependencias:** F6.0 (auditoría/contratos) → F6.1 (persistencia) →
  F6.2 (niveles) → F6.3 (extensión/capas/materiales) → F6.4 (edición CAD
  profesional: selección múltiple, transformar, recortar/alargar/desfase,
  primitivas avanzadas) → F6.5 (puertas/ventanas profesionales) / F6.6
  (pilares) / F6.7 (suelos) → F6.8 (cubiertas) y F6.9 (escaleras, requiere
  F6.7) → F6.10 (mediciones/BLE, requiere F6.2–F6.9) → F6.11 (listados e
  informes, F6.3–F6.10) → F6.12 (DXF/SVG/PDF desde el modelo, F6.1–F6.11).
  F6.5, F6.6 y F6.7 pueden solaparse tras F6.4 si no comparten archivos
  críticos.
- **Criterios transversales:** cada fase cierra con CI oficial verde (tests de
  `:geometry`/`:app`, lint y APK Debug verificado), pruebas nuevas y de
  regresión, migraciones probadas (round-trip, corrupción, versión futura),
  `:geometry` puro y JTS encapsulado, mm internos, transacciones/validación/
  Undo-Redo, UI honesta/accesible y validación física cuando aplique. No se
  añaden dependencias sin justificación/aprobación; no se compila localmente
  como evidencia oficial.
- **Límites explícitos:** sin 3D implementado, sin BIM completo ni cálculos de
  ingeniería, sin DWG nativo/edición bidireccional CAD, sin
  cuentas/nube/colaboración, sin microservicios de dominio ni duplicación
  geométrica. F5.4 permanece aplazada.

## Persistencia local y ciclo de proyecto (F6.1, integrado en `main`)
- **Estado:** completada, publicada en `main` (`837e247`), verificada por CI
  oficial y validada físicamente por el usuario. Las referencias a
  `raw-union-candidate` y `f6.1-integration` en el historial son registro de la
  línea ya integrada; sin tags ni releases. Evidencia vigente en
  `docs/PROJECT_STATUS.md`.
- **Formato (esquema vigente v2):** JSON estricto propio sin dependencias
  nuevas, determinista, `format="laserplan-plan"`, `schemaVersion=2`,
  `levels[]` (`id`, `name`, `elevationMm`, `heightMm`, `order`) y `levelId`
  obligatorio en cada DTO de elemento. Metadatos
  `project{name, savedAtEpochMs, projectId, generation}` y elementos actuales:
  `vertices`, `walls`, `openings`, `rooms` (con `number`), `circles`/`rectangles`
  (con `fill` opcional), `points`, `segments` y `dimensions` (anclas tipadas
  `VERTEX`/`WALL_POINT`/`WALL_FACE`/`OPENING_EDGE`, orientación, offset, tier,
  chainId, generated). El esquema v1 histórico de F6.1 no incluía niveles y se
  migra explícitamente v1→v2 al nivel por defecto; `axis`, `placement`,
  resoluciones/valores de cota y contornos derivados se recalculan; no se
  anticipan materiales, mediciones BLE ni entidades futuras.
- **DTOs y validación (`:geometry/persistence`):** DTOs independientes del
  dominio con primitivos/String/List/Boolean; `PlanDtoMapper.toDto/fromDto`
  valida IDs globales, referencias, enums, anchuras/alturas/finitos,
  `FloorPlan.validatePlan` (incluye `DimensionValidation` y números de
  habitación únicos) y rechaza `TestOnlyTopologicalElement`. Se preservan
  cotas huérfanas válidas del modelo (`ORPHANED`), sin inventar valores.
  Excepciones: `PlanFormatException`, `PlanValidationException`,
  `PlanMigrationException`, `PlanUnsupportedVersionException`. Migraciones
  explícitas contiguas v→v+1; la migración real v1→v2 está implementada en
  `PlanCodec` y cubierta por pruebas (nivel por defecto para todas las
  entidades); el esquema vigente es v2 y se rechazan corrupción, truncado y
  versión futura.
- **Ciclo de proyecto (`:app/project`):**
  - `AtomicFileStorage`: privado (`filesDir/projects`), temporal + `flush` +
    `fd.sync()` + `ATOMIC_MOVE` (fallback `REPLACE_EXISTING`) + `fsync` de
    directorio best-effort; métodos sincronizados; `writeAtomicGuarded` evalúa
    `AtomicCommitGate` justo antes del rename.
  - `ProjectRepository`: `project.plan`, `project.plan.bak`,
    `project.autosave`, métodos sincronizados. Verifica round-trip antes de
    escribir. Guardado manual publica primero el principal y después actualiza
    la copia best-effort si el principal previo es válido y de la misma
    identidad: fallo del principal conserva principal y copia previos; fallo de
    copia conserva la copia previa y el principal nuevo. Selección de carga por
    `projectId` + `generation` + timestamp monótono (no solo reloj), ignorando
    autoguardados de otra identidad; si todo es inválido devuelve `Failure` sin
    modificar ficheros. Cargar nunca modifica ficheros.
  - `ProjectTaskScheduler`: producción `AndroidProjectTaskScheduler` (hilo de
    fondo único FIFO + `Handler` principal). `close()` es ordenado (`shutdown` +
    espera acotada de 2 s), no descarta tareas aceptadas y rechaza nuevos
    envíos. Sin E/S ni codificación en el hilo principal.
  - `EditorViewModel`: repositorio/planificador opcionales (si hay repositorio
    exige planificador); carga inicial asíncrona bloqueando edición/guardado;
    autosave por revisión modificada; `SaveProject`/`LoadProject`;
    `ProjectWriteGuard` invalida generaciones y cancela autosaves antes del
    commit en disco; `latestAutosave` se libera con `compareAndSet`; fallos de
    `executeIo` revierten `loadingProject`/`pendingSaveCount`; `onCleared()`
    solo cierra la publicación UI (`uiClosed`) y deja terminar las escrituras
    aceptadas; una carga exitosa limpia Undo/Redo, selección, borrador,
    arrastre, medición, previsualizaciones de habitación/cotas y reenlaza el
    historial; un fallo no altera estado/modelo activos y reintenta el
    autosave pendiente. UI: botón Guardar proyecto deshabilitado mientras
    carga/guarda; `MainActivity` inyecta repositorio y planificador sobre
    `filesDir/projects` sin permisos nuevos.
- **Gestión multiproyecto (ampliación F6.1):**
  - **Pantalla inicial:** al arrancar se muestra `ProjectHomeScreen` (LaserPlan)
    con «Nuevo proyecto» y «Cargar proyecto»; nunca se abre automáticamente el
    último proyecto. La pantalla inicial bloquea intents de edición/guardado
    y la lista de proyectos solo se lee al solicitar el selector.
  - **Biblioteca (`ProjectLibrary`):** cada proyecto nuevo vive en su propio
    subdirectorio `filesDir/projects/p-<sha256(projectId)>` con los tres
    ficheros F6.1 dentro; la clave solo admite `p-` + 64 hex o `legacy`, sin
    traversal. Crear exige nombre no vacío, genera un `projectId` único y
    publica el plano inicial vacío como principal (generación 1); un fallo no
    deja proyecto parcial. El listado es de solo lectura, determinista
    (fecha descendente, nombre, clave), muestra nombre/fecha/fuente y marca
    como no válidos (sin abrirlos) los proyectos con todos los ficheros
    dañados. Los ficheros F6.1 de la raíz (`project.plan`, `.plan.bak`,
    `.autosave`) se conservan y exponen como proyecto legado con clave
    `legacy`, sin migración destructiva ni mezcla con proyectos nuevos.
  - **Editor:** un único icono de carpeta (sustituye al icono de guardado)
    abre el menú con Guardar proyecto, Cargar proyecto y Nuevo proyecto; el
    selector muestra los proyectos disponibles (nombre, fecha, si se
    recuperará autoguardado/copia, proyecto actual) y Nuevo proyecto pide un
    nombre visible. El editor identifica el proyecto activo en el icono/menú.
  - **Protección de cambios pendientes:** `hasUncommittedChanges` indica que
    las ediciones o el estado recuperado no coinciden todavía con el guardado
    principal (aunque el autoguardado ya las haya protegido). Antes de abrir
    otro proyecto o crear uno se muestra un diálogo modal con «Guardar y
    continuar», «Continuar sin guardar» y «Cancelar»; mientras está pendiente
    se bloquean las ediciones. «Guardar y continuar» ejecuta en la misma
    tarea FIFO el guardado manual del proyecto anterior y después la carga o
    creación del destino; si falla el guardado no se cambia y se mantienen
    las marcas de cambios; si falla el destino el proyecto anterior permanece
    (ya guardado si correspondió). «Continuar sin guardar» invalida
    `ProjectWriteGuard`, cancela el autoguardado pendiente/en curso y no
    mezcla datos con el destino; «Cancelar» permanece en el proyecto actual.
  - **Aislamiento y cierre:** cada operación captura su repositorio y
    proyecto; las respuestas de tareas antiguas se descartan por generación
    de sustitución. `onCleared()` mantiene el cierre ordenado del scheduler
    sin descartar guardados ya aceptados. Cargar un proyecto resetea
    historial, selección, borrador, arrastre, medición y previsualizaciones;
    el fallo de carga desde inicio permanece en inicio sin alterar ficheros.
- **Límites conocidos (ampliación multiproyecto):** no hay renombrado,
  borrado ni duplicado de proyectos ni migración automática del proyecto
  legado (se conserva en raíz); no hay ajustes/ordenación manual del listado;
  los nombres visibles pueden repetirse (identidad estable por
  `projectId`/clave; el selector muestra fecha/estado); la clave `legacy` solo
  aplica al espacio raíz F6.1; un guardado manual en vuelo seguido de
  confirmar un cambio puede repetir la escritura de forma inofensiva por el
  orden FIFO; validación física Android confirmada por el usuario.
- **Límites conocidos:** fallback `REPLACE_EXISTING` sin atomicidad adicional
  si el proveedor no soporta `ATOMIC_MOVE`; `fsync` de directorio best-effort;
  espera de cierre acotada (2 s; las tareas aceptadas continúan hasta
  terminar); ajustes de vista/zoom no persistidos; niveles disponibles desde
  F6.2; sin capas catálogo/materiales/cotas futuras. Validación física Android
  confirmada por el usuario; CI oficial histórica de código verificada en
  commit `b39791e` (run `50538117988`, `success`; base F6.1 `8f4d7f5`, run
  `50525653810`, `success`); evidencia vigente en `docs/PROJECT_STATUS.md`.

## Niveles del proyecto (F6.2, integrado en `main`)
- **Estado:** completada, publicada en `main` (`837e247`), verificada por CI
  oficial y validada físicamente por el usuario; sin tags ni releases.
- **Modelo único:** `GeometryModel` conserva el catálogo de niveles
  (`LevelElement`) separado de los elementos geométricos, bajo la misma
  revisión y transacción atómica. `LevelId` es un value class con identidad
  estable (`LevelId.DEFAULT = "default"` para el nivel heredado/migrado); no
  cambia al renombrar, reordenar o editar elevación/altura.
- **Nivel (`LevelElement`):** `id`, `name` no vacío, `elevationMm` finito
  (admite negativos para sótanos), `heightMm` positivo/finito (2600 mm por
  defecto) y `order` único y contiguo 0..n-1. `LevelPlan` concentra las
  operaciones transaccionales de crear, actualizar, reordenar y eliminar
  (nunca el último ni uno con elementos) y la validación del catálogo.
- **Pertenencia y aislamiento:** toda entidad (`GeometryElement`: vértices,
  paredes, huecos, habitaciones, círculos, rectángulos, puntos, segmentos y
  cotas) declara `levelId` (por defecto `LevelId.DEFAULT` por compatibilidad).
  La topología se valida por nivel: vértices duplicados, solapes,
  intersecciones, extremos desconectados y numeración de habitaciones son
  independientes en cada nivel; dos niveles pueden compartir coordenadas.
  Las referencias obligatorias (pared→vértices, hueco→pared,
  habitación→paredes, cota→anclas existentes) deben permanecer en el mismo
  nivel y las referencias cruzadas se rechazan en la transacción y en la
  carga. Los elementos verticales futuros referenciarán niveles por
  `LevelId` sin fusionar topología; escaleras y 3D no se implementan en F6.2.
- **Edición:** `FloorPlan` crea vértices/paredes/habitaciones/huecos/cotas y
  primitivas en el `levelId` solicitado (por defecto `LevelId.DEFAULT`);
  `WorkingPlan` filtra vértices y paredes por nivel para no reutilizar
  identidades ni dividir paredes de otro nivel; `RoomFaceFinder` y
  `DimensionPlanner` trabajan sobre el nivel indicado; `DimensionPlan` y
  `RoomNaming` asignan/validan por nivel. `GeometryModel.add` y
  `updateMetadata` rechazan niveles inexistentes y cambios de nivel fuera de
  transacción.
- **Undo/Redo:** `EditHistory` registra `ElementDelta` y `LevelDelta` en el
  mismo comando; deshacer/rehacer aplica ambos en una única transacción
  validada, de modo que crear/editar/reordenar/eliminar niveles se revierte
  preservando identidades y orden.
- **Persistencia (esquema v2):** JSON estricto propio con
  `schemaVersion = 2`, `levels[]` (`id`, `name`, `elevationMm`, `heightMm`,
  `order`) y `levelId` obligatorio en cada DTO de elemento. La migración
  explícita v1→v2 crea exactamente el nivel por defecto (`id="default"`,
  `name="Nivel 1"`, elevación 0, altura 2600, orden 0), asigna ese `levelId` a
  todas las entidades y rechaza campos desconocidos de v1. `PlanPersistence`
  mantiene sobrecargas de compatibilidad sin catálogo solo si todas las
  entidades son del nivel por defecto; con varios niveles exige `levels`.
  `ProjectRepository`/`ProjectLibrary` persisten y verifican niveles en
  guardado manual, autosave, copia y recuperación; `LoadedPlan` incluye
  `levels`.
- **Editor y UI:** `EditorUiState` expone `levels`, `activeLevelId` y
  `planSnapshot` filtrado al nivel activo; render, hit-test, snapping,
  mediciones, habitaciones, cotas, listados y RAW_UNION consumen el snapshot
  activo. `WallJoinCache` distingue revisión y ámbito de nivel; el
  ViewModel limpia selección/borrador/mediciones al cambiar de nivel y
  normaliza el nivel activo si desaparece. La barra superior muestra el nivel
  activo con menú de selección y acceso a un gestor de niveles (crear,
  seleccionar, editar nombre/elevación/altura, reordenar y eliminar vacíos)
  con cadenas accesibles en `strings.xml`. Los elementos creados se asignan al
  nivel activo; las cotas exteriores se generan y reemplazan solo en su nivel.
  Limitaciones: el nivel activo no se persiste entre sesiones (se inicia en el
  de menor orden), los nombres visibles de nivel pueden repetirse (la identidad
  estable es `LevelId`) y no hay historial visual de cambios de nivel fuera de
  Undo/Redo. Evidencia histórica F6.2: commit `e646b26`, CI run `50552154843`
  (`success`, `BUILD SUCCESSFUL in 7m 58s`, `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`), artefacto
  `LaserPlan-debug` ID `17335134847` y APK `app-debug.apk` SHA-256
  `75613fabc46de95016ab0efc5a8b415927655ab8e95988da84f0c0693458dd91`.
  Evidencia vigente de `main` y validación física del usuario en
  `docs/PROJECT_STATUS.md`.

## Capas y materiales (F6.3, cerrada y validada físicamente)
- **Estado:** completada, publicada en `main` en el commit
  `28f644220f6006528fc98fdeab3a96778cded4f2`, verificada por CI oficial
  (run `50651701726`, `success`, job `156294505469` "Build, tests and APK",
  `BUILD SUCCESSFUL in 5m 52s`; `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`;
  artefacto `LaserPlan-debug` ID `17376643415`, ZIP 14.077.753 bytes SHA-256
  `411e6f07aaa59bb57fddaf1d5c3674b5930eef48cfea4c9efb52b4931ed861d1`;
  APK `app-debug.apk` 14.797.090 bytes SHA-256
  `82e7564a3de515a163f886ff5667dcd7c03e57c909b6d474a27739888b3ac398`) y
  validada físicamente por el usuario; no se reabre. Sin tags ni releases;
  detalle en `docs/PROJECT_STATUS.md`.
- **Capas:** catálogo propio en `GeometryModel` (`LayerId`, `LayerElement`,
  `LayerPlan`) con identidad estable, nombre, `visible`, `locked`, `colorArgb`
  de 32 bits, `lineWidthMm` positivo y `printEnabled`. La capa predeterminada
  `LayerId.DEFAULT = "default"` (`Capa 0`) siempre existe, no se elimina y es
  determinista en la migración; una capa referenciada por elementos tampoco se
  elimina. `layerId = null` representa ausencia explícita de capa.
- **Materiales:** catálogo propio (`MaterialId`, `MaterialElement`,
  `MaterialPlan`, `MaterialPattern`) con identidad, nombre, categoría, color
  ARGB de 32 bits y trama básica. No se inventan materiales predeterminados.
  `materialId` se declara explícitamente solo en `WallElement` y
  `WallOpeningElement` (F6.3); otras entidades y fases constructivas futuras lo
  añadirán en su propia fase.
- **Visibilidad y bloqueo efectivos:** un elemento es visible si su `visible`
  y su capa lo son; un elemento está bloqueado si su capa está bloqueada.
  Capas ocultas quedan fuera de render, hit-test, selección, snapping y
  RAW_UNION (el snapshot visible alimenta la unión derivada y la caché se
  invalida por revisión del modelo, que incluye cambios de catálogo). Capas
  bloqueadas se dibujan pero no son golpeables, seleccionables ni objetivo de
  snapping; toda transacción que cree, modifique o elimine un elemento en capa
  bloqueada, incluidas cascadas topológicas y la creación de huecos sobre
  paredes bloqueadas, se rechaza atómicamente. La carga/sustitución atómica de
  proyecto restaura capas bloqueadas con elementos sin aplicar la guardia de
  edición.
- **Operaciones y preservación:** `ElementStylePlan` asigna capa, visibilidad
  propia y material (solo paredes/huecos) en transacción validada conservando
  geometría, IDs, nivel y RAW_UNION. `splitWall`, `reverseWall`, la
  reutilización/dividido de paredes colineales y el reparto de huecos
  conservan `layerId` y `materialId`; la comprobación de ambigüedad de tramos
  colineales incluye `materialId`. `updateMetadata` valida referencias de capa
  y bloqueo en entidades no topológicas.
- **Undo/Redo e integridad:** `EditHistory` incorpora `LayerDelta` y
  `MaterialDelta` junto con `ElementDelta`/`LevelDelta`; `EditRecorder` captura
  los cuatro estados y los aplica en una sola transacción validada.
  `TransactionCandidate` añade cambios de capas/materiales y valida catálogos,
  referencias y guardia de bloqueo; `GeometryModel.add/updateMetadata/remove`
  validan referencias y bloqueo. La recuperación de un proyecto persistido
  valida las capas/materiales y el round-trip los incluye.
- **Persistencia v3:** `PlanPersistence.CURRENT_SCHEMA_VERSION = 3`, raíz con
  `levels`, `layers`, `materials` y `elements`; DTOs `LayerDto`/`MaterialDto`
  estrictos y `materialId` nullable en `WallDto`/`OpeningDto`. Migración
  explícita v2→v3: rechaza campos desconocidos de v2, añade la capa
  predeterminada determinista, sintetiza una capa por cada `layerId` no nulo
  heredado conservando exactamente su ID, mantiene `null` como ausencia,
  añade `materials: []` y `materialId: null`; la cadena v1→v2→v3 es contigua.
  Documentos v3 no son legibles por builds F6.2 (avance de esquema).
- **UI:** gestor de capas/materiales accesible desde la barra superior con
  iconos ojo/ojo tachado (`eye`/`eye-off`) y candado/desbloqueado
  (`lock`/`unlock`), compactos, con acción inmediata y descripción accesible;
  creación/edición/eliminación de catálogos; panel de propiedades en estado
  Completo con capa, visibilidad y material para paredes/huecos; estilos de
  render derivados de capa/material sin alterar geometría. Las cadenas se
  añaden a `strings.xml`; `Listados → Materiales` permanece `PLANNED` hasta
  F6.11.
- **Alcance:** no se implementan selección múltiple/transformaciones (F6.4),
  huecos profesionales (F6.5), pilares/suelos/cubiertas/escaleras
  (F6.6–F6.9), mediciones/BLE (F6.10), listados/informes (F6.11) ni
  exportación DXF/SVG/PDF (F6.12). Sin dependencias nuevas, sin módulos nuevos,
  `:geometry` independiente de Android y JTS encapsulado.

## Edición CAD F6.4 (cerrada y validada físicamente)
- **Estado:** completada y cerrada; publicada en `main` en el commit
  `16dbec5479400982aacf12418a12bd31c036b410` (`feat(edicion): implementar F6.4
  selección múltiple, transformar y modificar`), sin tags ni releases.
  **Verificada por CI oficial (run `50679102587`, `success`, job
  `156380406603`, `BUILD SUCCESSFUL in 4m 37s`; `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`), APK
  `LaserPlan-debug` ID `17387054014` verificado y validación física del
  3.5 Super VL: **APTO** sin bloqueantes. El commit documental posterior que
  registra esta evidencia (`91f179f`) no fue probado por la ejecución CI de
  `16dbec5`.
- **Alcance aprobado:** F6.4.1 selección múltiple (`Selection.Multiple` por
  IDs únicos, normalización con snapshot interactivo, submodo Múltiple,
  resaltado de selección, panel de recuento y accesibilidad plural);
  F6.4.2 transformar (`CadTransformPlan`: mover, copiar, girar y simetría con
  cierre determinista de entidades/referencias dependientes); F6.4.3 modificar
  (`CadModifyPlan`: recortar, alargar y desfase de paredes y segmentos).
  Cada operación es una transacción validada con `FloorPlan.validatePlan` y un
  único comando Undo/Redo; copia genera IDs nuevos y conserva originales.
- **Decisiones preservadas:** sin primitivas avanzadas ni migración de
  persistencia v4 (esquema v3 intacto); `RectangleElement` no se amplía y las
  transformaciones no representables se rechazan atómicamente; sin borrado
  múltiple, lazo ni auto-resolución de intersecciones; RAW_UNION/JTS, capas,
  materiales, niveles y huecos/cotas se conservan.
- **Evidencia CI oficial y APK (2026-12-20):** run `50679102587` (`success`,
  workflow `LaserPlan Android CI`, push a `main`, 2026-12-20T20:58:48Z –
  21:04:20Z), job `156380406603` "Build, tests and APK" (5m23s;
  `BUILD SUCCESSFUL in 4m 37s`; `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`; pasos
  `Run unit tests, lint and build debug APK` y `Upload debug APK` en
  `success`). Artefacto `LaserPlan-debug` ID `17387054014` (14.156.395 bytes,
  digest ZIP `sha256:d88be5b1fe594b8171af485305b3afbf57ff3fac38cc6e431488ef7786298e02`,
  creado 2026-12-20T21:04:16Z, expira 2027-01-03T21:04:15Z; descarga y
  `unzip -t` correctos). APK `app-debug.apk` 14.893.230 bytes, SHA-256
  `c5357da66f8f8e1d94511fb64771e3a1df3fe93e8eed8668f82dea5061ea1a2e`,
  `unzip -t` correcto, paquete `com.personal.laserplan` versión `0.1.0`
  (`versionCode=1`, compileSdk 37, minSdk 26, targetSdk 36), firma Android
  Debug APK Signature Scheme v2 (firmante único `C=US, O=Android, CN=Android
  Debug`, certificado SHA-256
  `9e9f7e714fea3bc22fa8a27ec5eda0293aecabd30127f59899931b7a8aa3be81`), 4
  assets `assets/third_party/` presentes. Pruebas locales diagnósticas
  previas no oficiales: `:geometry:test` 389/389 y
  `:app:testDebugUnitTest` 387/387. Validación física del usuario confirmada
  (2026-12-20); F6.4 cerrada.

## Especificación gráfica arquitectónica y diseño técnico de F6.5.1.1 (Etapa A aprobada)
- Redactada/actualizada en `docs/ARCHITECTURAL_GRAPHICS_SPEC.md` (2026-12-20;
  solo documentación; sin cambios de código, pruebas, persistencia ni Gradle;
  sin commit/push en aquel trabajo).
- **Decisiones arquitectónicas aprobadas (§6.0):** D-B1, D-L1, D-H1, D-H2,
  D-E1 y D-V1, con observaciones P0/P1 aplicadas (paredes, huecos, puertas,
  ventanas, pilares, suelos/cubiertas, cotas, líneas, colores/tramas,
  selección, textos, escala y exportación).
- **Etapa A — diseño técnico aprobado T1–T7 (§8):** T1 tokens dp/sp/paper,
  `ScreenMetrics` y sin LOD; T2 tolerancia 1e-4 mm, rechazo atómico y rechazo
  en carga de proyectos conflictivos; T3 esquema v4 mínimo con
  `frameDepthMm: Double?` y migración v3→v4 null para ventanas existentes;
  T4 recorte pared–huella con cobertura completa, sin recortes parciales y
  fallback determinista; T5 `GraphicStyleResolver` puro en `:app`, clamp
  0,75–4 dp y sin migrar cotas F4 ni primitivas; T6 ventanas nuevas con marco
  válido explícito y legacy sin marco simplificada; T7 alcance y nomenclatura
  F6.5.1.1. Incluye contratos §8.1–§8.8, criterios §8.9, matriz de pruebas
  §8.11, decisiones aprobadas §8.10 y riesgos §8.12.

## Implementación y publicación de F6.5.1.1 (2026-12-21, T1–T7; cerrada y validada físicamente)
- **Estado:** completada y cerrada. Implementación publicada en `main` en el
  commit `bc46f4ddca1ccc664cbf8cffe0941d816b510899` (`feat(huecos): implementar
  F6.5.1.1 recorte derivado, marcos y estilos gráficos`), con correcciones
  B-1/I-1/I-2 y seguimientos aplicados antes de publicar; el commit documental
  `cec2521` registró las evidencias CI/APK en `main` (la línea continuó después
  con `b7d7526`, `69ee2bf` y `6d7014c`). Sin merge, tag, release, ramas ni
  worktrees nuevos. Verificada en CI oficial (run `50859480057`, job
  `156977188611`, `success`, APK `LaserPlan-debug` ID `17463114597` verificado)
  y **validada físicamente por el usuario**; F6.5.1.1 cerrada.
- **T1/T5 — tokens y estilos:** paquete puro `:app/editor/graphics`
  (`ScreenMetrics` con saneado de densidad/fontScale a 1.0, `GraphicsRole`,
  `GraphicsPalette`, `GraphicsTokens`, `GraphicStyleResolver`,
  `ArchitecturalDrawOrder`), valores dp/sp/papel aprobados, sin LOD, clamp
  genérico 0.75–4.0 dp, precedencia D-L1, materiales/tramas y estados
  selección/preview/fallback/locked como overlay no imprimible. El Canvas
  consume el resolutor para rejilla, habitaciones, poché/tramas de pared,
  contornos/recorte, símbolos, etiquetas, grips, selección, preview y fallback;
  **cotas F4 y primitivas genéricas conservan su render actual sin migrar**.
  `EditorUiState` añade `fontScale` no persistido y `ScreenMetrics` se obtiene
  de `LocalDensity`.
- **T2/D-H1:** `OpeningValidation` valida todos los huecos (misma pared/nivel,
  independiente de visibilidad/capa bloqueada) con conflicto si la separación
  `<= JOIN_BOUNDARY_MATCH_MM` (1e-4 mm); rechazo atómico en `addOpening`, en
  `FloorPlan.validatePlan` (todas las rutas transaccionales y carga) y error
  localizado `error_overlapping_openings`; sin unión booleana de huellas ni
  reparación automática. La carga de proyectos v1–v4 conflictivos lanza
  `PlanValidationException` sin modificar archivos ni proyecto activo.
- **T3/D-V1 — persistencia v4:** `WallOpeningElement.frameDepthMm: Double?` y
  `OpeningDto.frameDepthMm`; `CURRENT_SCHEMA_VERSION = 4`; migración explícita
  v3→v4 con `frameDepthMm: null` para huecos existentes (ventanas legacy),
  cadena v1→v2→v3→v4; validación estricta (solo `WINDOW` admite marco no nulo;
  `0 < frameDepthMm < thickness/2`), rechazo de campos desconocidos/faltantes,
  corrupción, truncado y versión futura; sin campos de puerta.
- **T4 — recorte derivado:** `WallCutGeometry`/`WallCutOutline`/`OpeningCut`,
  `WallCutResolver` y `WallCutCache` en `:geometry` puro;
  `GeometryTolerances.CUTOUT_SLIVER_AREA_MM2 = 1e-4`; huella compartida con
  RAW_UNION mediante `PlanGeometry.openingFootprint`; cobertura completa
  `>= 1 - JOIN_OPENING_COVERAGE_EPSILON` sin recorte parcial; comprobación de
  regiones de otras paredes; diferencia booleana secuencial pared–huella en el
  adaptador JTS encapsulado (sin unión booleana de huellas); limpieza de
  aristas/áreas sliver y validación JTS; jambas deduplicadas; diagnósticos
  `CUTOUT_OPENING_NOT_CONTAINED`, `CUTOUT_CONFLICT`, `CUTOUT_FAILED`,
  `CUTOUT_EMPTY_REGION`; fallback determinista sin mutar modelo ni RAW_UNION;
  **frontera visible de la unión recortada en `boundaryLoops` con `wallIds`
  atribuidos (exteriores y agujeros, sin interfaces internas entre
  propietarios)** derivada en el adaptador JTS encapsulado solo cuando hay
  recortes y reutilizando `baseGeometry.boundaryLoops` sin recortes;
  `cutBoundarySegmentsForWall` usa esa única frontera en render (normal y
  fallback), selección/resaltado y referencias, con jambas deduplicadas;
  fallback con relleno `NON_ZERO` (`WallFillPolicy` puro en `:app`) para que
  perfiles crudos solapados L/T no dejen huecos; precondicionado de snapshot
  efectivamente visible por capa documentado y probado; caché por
  revisión+ámbito y contención sostenida sin cachear revisión inestable;
  `HitTester.hitWall`/`hit` con vista recortada; render con máscara de vacío,
  rejilla dentro del vacío, orden contractual, selección sobre frontera
  recortada y D-H2 coherente (oculto/bloqueado).
- **T6 — ventanas y D-B1 — puertas:** `OpeningSymbolResolver` puro en
  `:geometry` (`OpeningArc`, `DoorSymbolGeometry`, `WindowSymbolGeometry`,
  `PassageSymbolGeometry`); puerta `DOOR` determinista START/LEFT independiente
  de `referenceFace`, `PASSAGE` sin hoja; ventana legacy `frameDepthMm=null`
  con vidrio central y sin marco inventado; ventana nueva exige marco explícito
  válido mediante diálogo modal sin valor por defecto, caso de uso
  `SetOpeningFrameDepthUseCase`, campo en propiedades Completo y validación
  atómica; cambiar espesor que invalide el marco se rechaza; transformaciones
  conservan el marco.
- **T7:** alcance limitado a F6.5.1.1; sin puertas editables, etiquetas,
  listados, exportación, suelos/cubiertas/pilares/escaleras, preferencias,
  SNAP configurable, tema oscuro ni 3D; sin dependencias, módulos ni
  migraciones adicionales; `F6.5.4` futura no definida.
- **Pruebas locales diagnósticas (no son evidencia oficial de CI):**
  `:geometry:test` **432/432** y `:app:testDebugUnitTest` **415/415** tras
  añadir regresiones de frontera visible recortada en L/T/cruz/oblicuas con y
  sin huecos y anillo con agujero, `CUTOUT_FAILED` explícito, fallo del
  adaptador, precondicionado de capa visible, caché bajo contención,
  rendimiento 200 paredes + 50 huecos, relleno fallback L/T `NON_ZERO` y
  diálogo Compose real de ventana; `:app:lintDebug` sin errores y
  `:app:assembleDebug` con APK Debug local generado. Detalle y resultados
  exactos en `docs/PROJECT_STATUS.md`; no sustituyen CI oficial, APK
  `LaserPlan-debug` ni validación física.
  bloqueante HB-1 (D-H2 no autónomo en `WallCutResolver` al no filtrar
  `opening.visible`), corregido con filtro en `:geometry` y prueba pura nueva;
  la auditoría final posterior emitió **NO APTO** por B-1 (frontera recortada
  incluía interfaces internas entre propietarios), I-1 (relleno fallback
  `EvenOdd` dejaba huecos en solapes L/T) e I-2 (diálogo real de ventana sin
  prueba), todos corregidos con pruebas. La reauditoría independiente posterior
  confirmó estáticamente las correcciones sin bloqueantes ni importantes de
  código y la observación menor M-1 (pared vacía) se corrigió con
  `cutBoundarySegmentsForWall` vacío para `polygons=[]` y prueba nueva. La
  auditoría final del diff antes de publicar fue **APTO estático**, sin
  bloqueantes ni importantes, con observaciones menores no bloqueantes sobre
  integración visual de tokens en overlays secundarios y cobertura de pruebas.
- **Evidencia CI oficial:** run **`50859480057`** (`success`, workflow
  `LaserPlan Android CI`, evento `push` a `main`, commit
  `bc46f4ddca1ccc664cbf8cffe0941d816b510899`, 2026-12-21T17:35:28Z –
  17:41:58Z), job **`156977188611`** "Build, tests and APK" (6m22s,
  17:35:36Z–17:41:58Z), pasos `Run unit tests, lint and build debug APK` y
  `Upload debug APK` en `success`; `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug` y `:app:assembleDebug`
  (`BUILD SUCCESSFUL in 5m 29s`). Artefacto `LaserPlan-debug` ID
  **`17463114597`**, ZIP 14.235.736 bytes, digest SHA-256
  `0480a00a177e9a211050e87f11206d3ed76d3314f2216d22016e34c18aaf652e`,
  creado 2026-12-21T17:41:55Z, expira 2027-01-04T17:41:53Z; descarga y
  `unzip -t` correctos. APK `app-debug.apk` 14.978.893 bytes, SHA-256
  `2b144e281fc4e8d286b9ccbf29f6ebc4beb6e4e8ef956d77d6edf8b7f67a56b3`,
  `unzip -t` correcto, paquete `com.personal.laserplan` versión `0.1.0`
  (`versionCode=1`, compileSdk 37, minSdk 26, targetSdk 36), firma Android
  Debug APK Signature Scheme v2 (firmante único `C=US, O=Android, CN=Android
  Debug`, certificado SHA-256
  `85eef5d031f5a269bcc8a6f3ff8d8d5196bed4c710ef19201d67d9e125035b50`),
  4 assets `assets/third_party/` presentes. El commit documental posterior que
  registra esta evidencia no está probado por esta ejecución CI.
- **Cierre:** validación física del usuario confirmada; **F6.5.1.1 cerrada**.
  Resto de F6.5 pendiente; F6.5.1.2 se abordó como subfase siguiente y quedó
  cerrada (ver sección siguiente). El commit documental posterior `cec2521` no
  está probado por la ejecución CI de `bc46f4d`.

## Implementación y publicación de F6.5.1.2 — Puertas batientes configurables (2026-12-21/22; cerrada y validada físicamente)
- **Estado:** **completada y cerrada**. Implementación publicada en `main` en el
  commit `b7d75260e0bb8586e6f5c51a72dd5587cfdad497`, sobre la base `cec2521`;
  commit documental de auditoría `69ee2bf52af0a3dc8e4eacc56990e10447cfc655`. Sin
  merge, tag, release, ramas ni worktrees nuevos. Auditada como **APTO** para
  publicar con observaciones menores no bloqueantes; verificada por CI oficial
  (run `50915316938`, job `157170151331`, `success`; artefacto
  `LaserPlan-debug` ID `17488655167`, 14.250.281 bytes, digest
  `sha256:4ec4624b2905b970e01e5dd5ce13860154c75f681b3ba84152374acae842b66a`,
  creado 2026-12-21T22:37:49Z, expira 2027-01-04T22:37:48Z; metadatos de
  artefacto verificados por API, sin descargar/descomprimir el APK en la
  actualización documental) y **validada físicamente por el usuario**
  (constancia registrada 2026-12-22). El commit documental de auditoría `69ee2bf`
  también tiene CI verde (run `50916402529`, job `157173823130`, artefacto
  `LaserPlan-debug` ID `17488316178`).
- **Modelo y contrato:** `DoorConfig(hinge: DoorHinge {START, END}, swing:
  DoorSwing {LEFT, RIGHT})` en `WallOpeningElement`; obligatorio en `DOOR` y
  prohibido (`null`) en `WINDOW`/`PASSAGE`. `DoorConfig.DEFAULT = START/LEFT`
  para puertas nuevas (reproduce exactamente el símbolo D-B1 previo). Semántica
  local: eje inicio→fin, `LEFT` = normal izquierda; pivote en la cara del lado
  de giro sobre la jamba de bisagra, hoja cerrada hacia la jamba opuesta, hoja
  abierta perpendicular y arco de cuarto de círculo radio `widthMm`.
  `referenceFace`/`FlipOpeningFace` no alteran el símbolo.
- **Transformaciones:** `reverseWall` intercambia bisagra y giro conservando
  físicamente pivote, hoja y arco; la simetría de pared conserva la bisagra e
  invierte el giro; mover, girar, copiar, dividir, recortar y alargar conservan
  configuración y posición física. RAW_UNION, `WallCutGeometry`, recortes,
  cotas y demás contratos no se modifican.
- **Persistencia v5:** `OpeningDto.doorHinge`/`doorSwing` (nullable);
  `PlanPersistence.CURRENT_SCHEMA_VERSION = 5`; migración explícita v4→v5
  asigna `START`/`LEFT` a puertas existentes y `null` a ventanas y pasos,
  rechaza `doorHinge`/`doorSwing` ya presentes en v4 y mantiene la cadena
  estricta v1→v5. Validación de ambos campos juntos, enum válido, obligatoria
  en `DOOR` y prohibida en no-puertas; round-trip exacto.
- **App/UI:** casos de uso transaccionales `SetOpeningDoorHingeUseCase` y
  `SetOpeningDoorSwingUseCase` con `EditRecorder`/Undo-Redo; intents
  `SetOpeningDoorHinge`/`SetOpeningDoorSwing`; ViewModel con estados y errores
  localizados; propiedades Completo con controles accesibles (`Role.RadioButton`,
  48 dp, descripción y estado seleccionado) exclusivamente para puertas; textos
  en `strings.xml`; capas bloqueadas rechazan el cambio atómicamente.
- **Pruebas locales diagnósticas (histórico, no evidencia oficial):** `:geometry:test`
  **447/447**, `:app:testDebugUnitTest` **424/424**, `:app:lintDebug` sin
  errores (11 advertencias preexistentes) y `:app:assembleDebug` correcto con
  APK Debug local (15.569.813 bytes). Nuevas: `DoorConfigTest` (9),
  `PlanPersistenceV5Test` (6), `EditorF6512Test` (6), `EditorF6512UiTest` (1),
  `F6512ProjectPersistenceTest` (2); cubren cuatro combinaciones en pared
  horizontal/vertical/diagonal, invariancia física en `reverseWall` y simetría,
  transformaciones, validación/rechazo atómico, capas bloqueadas, round-trip
  v5, migraciones v1→v5, Undo/Redo, persistencia y UI Compose/Robolectric.
  La evidencia oficial es la CI de `b7d7526` (run `50915316938`).
  dictamen final **APTO para publicar**, sin bloqueantes ni importantes; los
  hallazgos importantes propuestos (capa bloqueada en casos de uso,
  `splitWall`/`extendWall` y `DoorConfig`, capa bloqueada en
  `SetOpeningFrameDepthUseCase`) se contrastaron con el código como falsos
  positivos. Se conservan como deuda no bloqueante las observaciones menores:
  mensaje de estado impreciso al pulsar la opción de bisagra/giro ya
  seleccionada; KDoc obsoleto «esquema v3» en `PlanPersistence.encode`
  (preexistente; deuda KDoc heredada, tarea técnica independiente no bloqueante
  para BIM); huecos de cobertura (pared vertical en `reverseWall`,
  `splitWall`/`extendWall` con `hinge=START`, recuperación de autosave con
  puerta no-default y riesgo parcial de oráculo correlacionado en
  `DoorConfigTest`); y registro documental del dictamen.
- **Limitaciones y deuda técnica:** solo puerta batiente de una hoja;
  doble hoja, corredera, plegable, vaivén, marco de puerta, etiquetas,
  alféizar, divisiones/correderas de ventana, listado de puertas/ventanas,
  creación de `PASSAGE` en UI y ampliación de hit a hoja/arco quedan fuera.
  El esquema v5 no es legible por builds anteriores (avance de esquema
  documentado). Sin dependencias ni módulos nuevos.
- **Cierre:** validación física confirmada por el usuario (constancia registrada
  2026-12-22), CI oficial y artefacto APK Debug verificados por metadatos;
  **F6.5.1.2 cerrada**. Con **D2 aprobada (2026-12-22)**, F6.5 queda
  parcialmente completada (resto no implementado/congelado) y F6.6–F6.12 se
  absorben en BIM-5/BIM-7.

## Arquitectura BIM v1.11 — decisiones aprobadas D1–D11 y estándar documental (2026-12-22)
- `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.11, con D1–D11 aprobadas en su
  alcance arquitectónico; contratos y detalles técnicos no definidos pendientes)
  es documentación de auditoría,
  diseño y decisiones arquitectónicas; **no es implementación ni autorización de
  fase**. Mantiene el modelo BIM espacial 3D como única fuente de verdad, con
  escenas y representaciones geométricas derivadas de solo lectura y vistas
  2D/3D editables mediante comandos comunes sobre el mismo modelo BIM central
  (los cambios se reflejan al regenerar las vistas desde la nueva revisión; no
  existe edición directa de escenas ni sincronización directa entre vistas),
  relaciones BIM, transacciones, geometría constructiva,
  formato BIM nativo desde cero (sin migración ni compatibilidad legacy; los
  detalles técnicos internos son propuestas no aprobadas), riesgos y fases
  BIM-0…8.
- **Estado de decisiones D1–D11 (v1.11):**
  - **Aprobadas (arquitectura; no Gradle/código):** D1 (modelo BIM espacial 3D
    único, vistas 2D/3D editables sobre el mismo modelo; geometría independiente
    de Android, mm internos y topología compartida), **D2 (congelar y absorber:
    detener nuevas funcionalidades del legado; F6.6–F6.9→BIM-5 y F6.10–F6.12→
    BIM-7 con dependencias granulares; F6.5 parcialmente completada sin reabrir
    fases cerradas; editor heredado opcional, sin puerta de paridad
    BIM-2)**, **D3 (formato BIM nativo propio desde cero, sin migración ni
    compatibilidad legacy; identificación de formato/versión; persistencia
    offline con guardado atómico, recuperación, backups e integridad; objetos
    paramétricos, parámetros, relaciones y versiones como datos persistentes;
    geometría derivada reconstruible; futura importación legacy independiente;
    detalles técnicos concretos no aprobados)**, **D4 (posición vertical de
    huecos nativos: `sillHeightMm` relativo a `zBase = level.elevationMm +
    wall.baseOffsetMm`; puertas y pasos `Defined(0)`; ventanas con alféizar
    explícito; datos antiguos sin valor `UNSET`; validación de límites y
    compatibilidad por el núcleo BIM (rechazo de la operación o diagnóstico
    según el tipo de modificación); conservación de posición relativa y
    revalidación al cambiar el muro; sin modificaciones geométricas silenciosas;
    detalles de implementación pendientes)**, **D5 (extensión vertical de
    espacios: `LevelHeight` derivada, `Unconnected(heightMm)` opcional,
    independencia vertical entre muros y espacios, diagnósticos no bloqueantes y
    ausencia de ajustes geométricos automáticos; detalles técnicos
    pendientes)**, **D6 (separación entre elementos BIM y primitivas gráficas
    2D: persistencia diferenciada, edición 2D, sin sólidos 3D, sin modificar
    topología y sin conversión automática a elementos BIM; detalles técnicos
    pendientes)**, D7 (componentes paramétricos declarativos, seguros
    y controlados transaccionalmente por el núcleo BIM; capacidades v1
    `HOST_ATTACH`/`HOST_OPENING`; sin duplicar elementos nativos; evaluador
    acotado; límites 4/32/128 propuestos pendientes de validación)**, **D10
    (sesión única y vistas desacopladas: modelo central único; ambas vistas
    editables; edición bidireccional; comandos comunes; estados desacoplados
    sin duplicar el modelo; coherencia transaccional con `ChangeSet`,
    Undo/Redo, previsualizaciones y derivaciones por revisión; migración gradual
    BIM-2 2D/BIM-4 3D sin reescritura completa; detalles técnicos
    pendientes)**, D8 (**Filament** como
    motor 3D manteniendo `SpatialRenderer`; **SceneView no aprobado**), D9
    (mantener inicialmente `:app` y `:geometry`; justificar
    módulos/dependencias nuevas), **D11 (aprobada expresamente por el usuario el
    22/12/2026 en su alcance arquitectónico: alternativa 1 de geometría
    constructiva propia en Kotlin/JVM y JTS 2D encapsulado; ver bullet
    siguiente)**.
  - **Pendientes (validación y desarrollo por fases, no decisiones D):** los
    contratos y detalles técnicos no definidos de D3/D4/D5/D6/D10/D11 siguen
    pendientes de validación y desarrollo por fases; no hay decisiones D1–D11
    pendientes de aprobación. La aprobación de D11 no autoriza por sí misma
    implementación, código, dependencias ni cambios de Gradle.
  - **D12 (no es decisión arquitectónica; resuelta documentalmente en v1.1, no
    se reabre):** cierre documental de F6.5.1.2 y correcciones de estado; la
    deuda KDoc heredada del código legado queda identificada como tarea técnica
    independiente no bloqueante para BIM (fuera de D12). El KDoc es obligatorio
    en el nuevo código Kotlin BIM conforme a la sección «Estándar de
    documentación de código (KDoc) — trayectoria BIM».
- **Formato BIM nativo (D3):** alcance aprobado: formato BIM nativo propio desde
  cero, con identificación de formato y versión y sin migración ni compatibilidad
  con `laserplan-plan` v1–v5; persistencia offline con guardado atómico,
  recuperación, backups e integridad; objetos paramétricos, parámetros,
  relaciones y versiones como datos persistentes; geometría derivada
  reconstruible. La importación legacy futura será un flujo independiente. Sin
  implementación. **Detalles técnicos propuestos (no aprobados):**
  nombre/identificador interno del formato, esquema de campos, mecanismo de
  serialización, algoritmo de integridad y estrategia concreta de
  escritura/backups/recuperación.
- **BIM de objetos paramétricos (principio esencial):** las futuras entidades
  constructivas se diseñarán prioritariamente mediante parámetros, restricciones
  y reglas declarativas, evitando implementaciones rígidas e independientes; el
  núcleo BIM controla y valida todas las operaciones y los objetos no modifican
  directamente la topología. BIM-5 (absorción F6.6–F6.9) debe seguir este
  principio.
- **Componentes paramétricos (D7 aprobada; precisión documental sin cambiar su alcance):** datos declarativos; composición
  jerárquica declarativa en DAG (`partSlots`, piezas derivadas) distinta de la
  relación de anfitrión (solo la definición raíz tiene anfitrión/capacidades;
  ningún componente es anfitrión de otro); reglas de anfitrión (detección
  determinista, compatibilidad, derivados de solo lectura) y capacidades
  cerradas de operaciones BIM tipadas (p. ej. solicitar un hueco real)
  validadas/ejecutadas por el núcleo BIM con transacción atómica, determinismo,
  cierre transitivo versionado y relaciones asociativas; prohibidos scripts y
  manipulación directa de topología/geometría/modelo. Implementación sin iniciar.
  **Precisiones D7 (decisiones aprobadas sin cambios):**
  - **Elementos BIM nativos frente a componentes y piezas:** los muros (`Wall`)
    y huecos (`Opening`) son elementos BIM nativos con contrato fijo y fuente
    única de sus campos canónicos. El componente paramétrico es una entidad
    declarativa separada; si solicita un hueco, el `Opening` nativo asociado
    (`HostOpeningBinding`) sigue siendo el único hueco y fuente única. Las
    piezas derivadas (p. ej. marcos, hojas y herrajes) son geometría/semántica
    derivada de la instancia raíz, no entidades BIM nativas persistidas ni
    copias; no duplican entidades ni geometría del `Wall` o del `Opening` y se
    consumen en solo lectura.
  - **Capacidades cerradas v1:** únicamente `HOST_ATTACH` y `HOST_OPENING`; no
    hay otras capacidades en v1 y cualquier ampliación exige nueva aprobación
    explícita y revisión de D7/esquema. Solo la definición raíz puede
    declararlas; las piezas deben ser puras (sin `hostRules`/capacidades).
  - **Evaluador declarativo acotado:** limita y valida explícitamente
    complejidad (parámetros/expresiones/pasos), profundidad del DAG,
    operaciones (tipo whitelisted y número), valores numéricos (finitos, rango y
    unidades; sin NaN/Infinito/desbordamiento) y recursos (pasos/tiempo/memoria,
    piezas/slots y tamaño de salida), rechazando de forma determinista y
    *fail-closed* con diagnóstico cualquier exceso; sin evaluación
    descontrolada, scripts, bucles, recursión no acotada, E/S ni red.
  - **Límites propuestos no definitivos:** profundidad 4, 32 slots por
    definición y 128 piezas derivadas por instancia son límites propuestos y
    configurables pendientes de validación en BIM-0/BIM-6; no son decisiones
    definitivas ni cifras aprobadas. Los valores concretos y el presupuesto del
    evaluador quedan pendientes de validación. Se conservan el DAG, el control
    transaccional del núcleo BIM, la seguridad offline y el versionado.
- **Render 3D (D8 aprobada):** Filament tras `SpatialRenderer`; SceneView no
  aprobado; OpenGL ES propio no elegido. Versión/licencia/avisos/NDK/JDK/R8/
  16 KB/tamaño APK/CI/rendimiento permanecen pendientes de verificación y
  justificación antes de añadir la dependencia o tocar Gradle.
- **D4 aprobada (verticalidad de huecos, 2026-12-22):** resumen aprobado en el
  párrafo de arquitectura: `sillHeightMm` relativo a `zBase` incluyendo
  `baseOffsetMm`, `Defined(0)` en puertas/pasos, alféizar explícito en
  ventanas, `UNSET` en datos antiguos sin valor, validación de límites y
  compatibilidad por el núcleo BIM (según el tipo de modificación, rechaza la
  operación o emite un diagnóstico), conservación de la posición relativa y
  revalidación al cambiar el muro, sin modificaciones geométricas silenciosas.
  **Detalles de implementación propuestos (no aprobados):**
  representación/DTO/serialización, identificadores y mensajes exactos de
  diagnóstico, UI guiada, tolerancia literal y pruebas; criterio concreto de
  rechazo o diagnóstico según la modificación; y tratamiento/representación 3D
  de huecos antiguos `UNSET` (p. ej. propuesta de no generar sólido/recorte 3D y
  diagnosticar, pendiente). D4 no inicia implementación.
- **D5 aprobada (extensión vertical de espacios, 2026-12-22):** resumen
  aprobado en el párrafo de arquitectura: `LevelHeight` derivada de la altura
  del nivel sin persistir una altura artificial, `Unconnected(heightMm)`
  opcional, independencia vertical entre muros y espacios, diagnósticos
  derivados no bloqueantes y ausencia de ajustes geométricos automáticos.
  **Detalles técnicos propuestos (no aprobados):** representación/DTO/
  serialización, plano base y fórmulas derivadas, identificadores/mensajes/
  tolerancia de diagnóstico, invalidez dura, volumen/superficies y convenciones
  brutas/netas, futura referencia a forjado/cubierta, UI/listados y pruebas.
  D5 no inicia implementación.
- **D6 aprobada (separación de primitivas gráficas 2D, 2026-12-22):** resumen
  aprobado en el párrafo de arquitectura: primitivas gráficas 2D separadas de
  los elementos BIM, con persistencia diferenciada, edición 2D y ausencia de
  sólidos 3D, modificaciones de topología y conversiones automáticas a elementos
  BIM. **Detalles técnicos propuestos (no aprobados):** tipo/campos/DTO/
  serialización de la persistencia diferenciada (p. ej. `DraftingItem`
  propuesto), conjunto exacto de primitivas, estilos/capas, render/selección/
  leyenda/listados/exportación, mapeo de la futura importación legacy
  independiente y pruebas. D6 no inicia implementación.
- **D10 aprobada (sesión única y vistas desacopladas, 2026-12-22):** alternativa
  1 (arquitectura preparada para edición 2D/3D y crecimiento BIM frente a
  ampliar los monolitos o reescribir todo el editor): un único documento BIM
  espacial 3D es la fuente de verdad, sin modelos geométricos editables
  independientes 2D/3D; ambas vistas editables (planta y 3D crean/modifican los
  mismos elementos BIM, incluida la edición 3D directa) mediante comandos
  comunes sobre el modelo BIM central; las escenas y representaciones
  geométricas derivadas son de solo lectura, los cambios se reflejan al
  regenerar las vistas desde la nueva revisión y no existe edición directa de
  las escenas ni sincronización directa entre vistas; edición bidireccional
  sobre los mismos identificadores, parámetros, relaciones y geometría;
  comandos comunes y validaciones del núcleo BIM sin modificar directamente la
  topología constructiva; estados de vista desacoplados (cámara, selección,
  herramientas y configuración visual propios sin duplicar el modelo);
  coherencia transaccional (sesión única, escritor serializado,
  comandos/transacciones, `ChangeSet`, Undo/Redo, previsualizaciones temporales,
  derivaciones identificadas por revisión y descarte de resultados obsoletos); y
  migración gradual (BIM-2 sesión documental + edición 2D; BIM-4 edición 3D;
  el editor heredado es opcional y solo se conserva temporalmente por una necesidad técnica u operativa demostrable, sin puerta de paridad BIM-2; sin
  reescritura completa). **Detalles técnicos propuestos (no aprobados):**
  APIs/clases, `ChangeSet`/historial, cola/concurrencia, caché/derivación,
  estados de vista, migración incremental y pruebas. Decisión arquitectónica:
  no declara funcionalidades implementadas ni autoriza código, dependencias o
  Gradle.
- **D11 aprobada en su alcance arquitectónico (aprobación expresa del usuario
  el 22/12/2026; propuesta precisada mantenida sin alterar su alcance):**
  alternativa 1 — geometría constructiva propia en Kotlin/JVM y JTS 1.20.0
  encapsulado solo para 2D, `Double`, milímetros y tolerancias centralizadas en
  `GeometryTolerances`. Alcance arquitectónico BIM v1: muros verticales,
  huecos, espacios, losas, pilares, cubiertas y escaleras paramétricas, con
  componentes declarativos conforme a D7. Implementación gradual: BIM-3 (muros,
  huecos y espacios con derivación 3D), BIM-5 (losas, pilares, cubiertas y
  escaleras paramétricas) y BIM-6 (componentes declarativos D7); BIM-0 valida
  encuentros 3D y límites geométricos/validez. Encuentros 3D mediante bandas Z
  y perfiles 2D activos, contemplando L/T/cruzados/oblicuos, distintas bases y
  alturas, `baseOffsetMm`, terminaciones y huecos próximos. Validez geométrica:
  sólidos cerrados y válidos cuando corresponda, sin degeneraciones ni
  autointersecciones no admitidas, volúmenes finitos y positivos cuando
  proceda; identidad semántica por IDs BIM (nunca índices de malla); los
  fallbacks diagnósticos no se usan como geometría válida para mediciones ni
  cálculos. Límites geométricos precisos de espacios (extrusión de contorno
  simple entre zBaseSpace/zTopSpace D5), losas (prisma horizontal de espesor
  finito positivo, contorno simple con huecos simples opcionales), cubiertas
  (plana o inclinada de un único faldón sobre contorno simple con pendiente,
  alero y espesor constantes) y escaleras (peldaños/descanso prismáticos rectos,
  sin compensados/curvos ni caracol), sin «básico» ambiguo; contratos concretos
  no definidos quedan pendientes. Sin `SolidKernel` abstracto sin consumidor
  real, sin OCCT/Manifold ni dependencias nativas en v1; excluidos B-rep
  general, booleanas 3D generales, malla libre e interoperabilidad IFC (fuera de
  D11). Detalle en `docs/BIM_ARCHITECTURE_V1.md` §0.1.1, §4.3, §4.4 y §8.11.
  **La aprobación no autoriza por sí misma implementación, código, dependencias
  ni cambios de Gradle; los contratos y detalles técnicos no definidos siguen
  pendientes de validación y desarrollo por fases.**
- **Pendientes de validación y desarrollo (no decisiones D):** BIM-7 con
  dependencias por entregable; los contratos y detalles técnicos no definidos de
  D3/D4/D5/D6/D10/D11 siguen pendientes de validación y desarrollo por fases.
  D11 queda aprobada en su alcance arquitectónico (no pendiente de aprobación);
  su validación vertical/encuentros 3D corresponde a BIM-0/BIM-3/BIM-5/BIM-6
  según lo aprobado.
- **KDoc y D12 (norma de ingeniería, no decisión):** KDoc obligatorio en todo
  código Kotlin nuevo de la trayectoria BIM conforme a la sección «Estándar de
  documentación de código (KDoc) — trayectoria BIM»; D12 queda registrada como
  resuelta documentalmente (no se reabre como decisión arquitectónica) y la
  deuda KDoc heredada es tarea técnica independiente no bloqueante para BIM.
- Sin cambios de código, dependencias, módulos, configuración ni workflows.
  (v1.11 sin revisión independiente nueva; ver §11.11, §11.12 y §11.13).

## Documentación de continuidad
- AGENTS.md: arquitectura, restricciones, decisiones permanentes y estándar KDoc para código BIM nuevo.
- docs/PROJECT_STATUS.md: estado real, tareas y verificaciones.
- docs/BIM_ARCHITECTURE_V1.md: arquitectura BIM v1.11 (D1–D11 aprobadas en su alcance arquitectónico, D11 el 22/12/2026; contratos y detalles técnicos no definidos de D3/D4/D5/D6/D10/D11 pendientes de validación y desarrollo por fases; la aprobación no autoriza implementación/código/dependencias/Gradle; KDoc obligatorio en código Kotlin BIM nuevo; D12 resuelta documentalmente; deuda KDoc heredada como tarea técnica independiente no bloqueante; sin implementar).
Actualizar ambos cuando corresponda. Añadir y mantener `docs/BIM_2_TECHNICAL_DESIGN.md` durante BIM-2.


## Cierre BIM-0 — baseline técnico (2026-12-23)

- BIM-0 está cerrada como contratos/diseño/evidencia, no como kernel productivo.
  Fuente vinculante: `docs/BIM_0_CLOSEOUT.md`.
- Precisión: no rejilla fija global; usar `OverlayNGRobust` tras el adaptador
  JTS 2D y validar sus resultados. Ninguna tolerancia universal; conectividad
  solo por IDs/relaciones explícitas.
- Bandas Z: intervalos `[zᵢ,zᵢ₊₁)`; muros activos cubren el intervalo entero;
  unión física única. Huecos recortan solo la contribución de su muro anfitrión,
  sin mover ni recortar silenciosamente otros elementos.
- Regiones conservan contribuyentes exactos; fronteras compartidas y muros
  delimitadores se representan por separado.
- Derivaciones etiquetadas por revisión/finalidad: `VALID`, `DEGRADED`,
  `INVALID`; una representación degradada nunca alimenta mediciones.
  Los comandos confirman atómicamente o no publican cambios.
- El corpus test-only no certifica el kernel. BIM-1/BIM-3 deben demostrar
  conformidad del código productivo con los mismos contratos.

 
## BIM-1 — cierre verificado (2026-12-23)

- **BIM-1 CERRADA e integrada** en `main` mediante PR #4, squash
  `027aba4e837cd8eecd47aa1ed953c913bc0d604a`.
- CI #152 / run `51307199066` terminó SUCCESS sobre el HEAD final de la PR
  `d0e83d36ca3b1e0c8a64de6cc43760e0e56f6648`. Ejecutó tests, lint y
  `assembleDebug`; los informes JUnit contienen 531 pruebas, 0 fallos,
  0 errores y 0 omitidas. Artefactos publicados: informes ID
  `17651299985` y APK `LaserPlan-debug` ID `17651783438`.
- El merge está confirmado por GitHub; `main` apunta al squash commit
  indicado. No apareció una ejecución `push` posterior al merge en Actions;
  no se presenta una CI post-merge como verificada. El HEAD exacto integrado
  sí fue validado en verde por CI #152 antes del merge.
- Persistencia nativa: `model.bim` + `model.bim.bak`; temporal en mismo
  directorio, force de bytes y reemplazo obligatorio
  `ATOMIC_MOVE + REPLACE_EXISTING`, sin borrar previamente el destino.
  El test de fallo simulado confirma que el destino anterior permanece intacto.
- Diseño técnico: `docs/BIM_1_TECHNICAL_DESIGN.md`.
- **Límites:** BIM-1 no incluye sesión/UI Android (BIM-2), geometría
  constructiva 3D productiva (BIM-3), ni renderer 3D (BIM-4). El éxito CI
  tampoco acredita aceptación física en dispositivo.
- BIM-2 está en desarrollo; consultar `docs/BIM_2_TECHNICAL_DESIGN.md` y `docs/PROJECT_STATUS.md` para su estado y verificación.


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

## Corrección de pruebas Compose tras CI #191 — 2026-12-23

- Run #191 (`51391297315`) falló en `:app:compileDebugUnitTestKotlin`, no en código de producción. Causas confirmadas por log: uso inexistente de `click` en `performTouchInput`, parámetro incorrecto `durationMillis` (la API usa `delayMillis`) y encadenamiento de `performTextClearance()` (devuelve `Unit`) con `performTextInput()`.
- Corrección en PR #7: el test activa primero la herramienta Muro, simula el primer toque con `down/up`, arrastra el segundo extremo usando `delayMillis` y separa limpieza e introducción de texto en llamadas distintas.
- Commit de corrección: `d3f20120efe378c888b5a8c877b80eb4fe208957`.
- Estado: nueva CI disparada por el commit pendiente; no hay APK válida de esta revisión hasta CI verde. PR #7 sigue abierta y `main` no se modifica.


## CI #192 — estabilización de selectores de propiedades (2026-12-23)

- Run `51393763482` compiló correctamente y ejecutó 440 tests; falló únicamente `BimEditorScreenTest.wallPropertiesRemainEditableAndApplyThroughTheBimDocument`, en la línea 96.
- Causa: la prueba borraba el texto `2000.0` y volvía a localizar el campo por ese valor ya eliminado. No demuestra un fallo de la mutación BIM.
- Corrección: tags semánticos estables `wall-length-field`, `wall-thickness-field` y `wall-height-field` en los tres `OutlinedTextField`; la prueba localiza por tag y ya no depende del valor transitorio.
- Commits de corrección: `57a606f0454b08f8b8419a1dd0a6eb2d9456fc9d` y `f6408bb7927f8b4686b2f9c3bbfa026583f22764`.
- CI del nuevo HEAD pendiente. No hay APK validada de run #192; PR #7 abierta y `main` intacta.


## CI #193 — corrección de propiedades y arrastre (2026-12-23)

- Run 51396345388 terminó SUCCESS. El job completo pasó checkout, JDK/SDK, verificación de entorno, tests geometry/app, lint, assembleDebug y publicación de artefactos.
- Código probado: commit f6408bb7927f8b4686b2f9c3bbfa026583f22764. APK LaserPlan-debug, artefacto ID 17688733588; informes de geometría ID 17690640656.
- Este resultado sustituye el estado «CI pendiente» registrado tras #192. PR #7 continúa abierta, sin merge; main no se ha modificado.
- Pendiente de aceptación física: instalar esta APK y comprobar edición/aplicación de longitud, espesor y altura sin cierre, además del arrastre con previsualización dinámica. El CI verde no acredita por sí solo el comportamiento en el dispositivo.


## Corrección de teclado Android — CI #195 (2026-12-23)

- El usuario reprodujo el cierre al tocar un campo y abrir el teclado, antes de aplicar cambios. Se acotó la incidencia a la ruta de apertura/gestión del IME; no se atribuye una excepción concreta porque no hay logcat del dispositivo.
- Corrección en PR #7: `MainActivity` declara `android:windowSoftInputMode="adjustResize"`; se elimina el `imePadding()` añadido en la raíz del editor, manteniendo `safeDrawingPadding()` como frontera única de insets y el scroll del panel. Se evita combinar dos mecanismos de ajuste del IME.
- Test Compose añadido para comprobar `SOFT_INPUT_ADJUST_RESIZE` en la ventana de la actividad. No demuestra por sí solo ausencia de crash en el teléfono.
- CI #195 (`51401418936`) SUCCESS sobre `2e8f46e2394e10b115cf8055dc7ee754ecb4717e`; tests, lint, `assembleDebug` y publicación de artefactos completados. APK `LaserPlan-debug` artefacto `17690319805` (ZIP 14.447.292 bytes); informes de geometría artefacto `17692886043` (210.648 bytes).
- PR #7 continúa abierta y sin merge. Aceptación física pendiente: instalar esta APK y abrir cada campo con el teclado, editar/aplicar los tres valores y comprobar el arrastre con previsualización. Si persiste el cierre, recopilar logcat/stack trace.


### Evidencia materializada de CI #195

- Informes JUnit geometry descargados e inspeccionados: 60 suites, 551 pruebas, 0 fallos, 0 errores y 0 omitidas. ZIP `LaserPlan-CI195-geometry-reports.zip`, SHA-256 `c697310ad69a7a1d15d31293cb61e2b4c1f3b7e1a2c6bbada717d024b77e7721`.
- APK extraída del artefacto oficial `LaserPlan-debug`: 15.198.340 bytes; SHA-256 `37886a0a0f4df5630221d3e0033bc27b47a25de3a749eac8e39e830cd81d4522`. ZIP del artefacto: 14.447.292 bytes; SHA-256 `de0d1dfb5a9c91b5c3aa60b3c225ae2c0a457a3c8e65b6b3ccc2132b1c03d76f`.


### Incidencia de cierre al abrir el teclado — revisión posterior a CI #195

La PR #7 revierte dos diferencias de gestión de ventana respecto a la referencia funcional CI #185: elimina `android:windowSoftInputMode="adjustResize"` de `MainActivity` y retira `verticalScroll()` del contenedor interno de propiedades. Se conserva `safeDrawingPadding()` en la raíz y se mantienen los campos Longitud/Espesor y Altura Z en filas separadas para móviles. La prueba de configuración vuelve a exigir el modo soft-input predeterminado de la referencia. Esta reversión es una hipótesis de aislamiento basada en la comparación de revisiones; no demuestra por sí sola que el cierre del dispositivo esté resuelto. CI y aceptación en dispositivo pendientes.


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


### Ajuste de edición de propiedades BIM-2.1 (2026-12-23)
- La edición de propiedades cierra el foco y oculta el teclado antes de publicar cambios en el documento, evitando sustituir el valor controlado de un campo mientras el IME mantiene la sesión de composición. La causa histórica del cierre no se considera demostrada sin stack trace.
- Longitud, espesor y altura se presentan con un máximo de tres decimales; el modelo conserva la precisión Double original y la entrada acepta coma o punto decimal.
- El cambio de longitud desplaza un extremo libre y conserva el nodo compartido. Solo se rechaza si ambos extremos están compartidos, para no alterar topología ajena.
- Añadidas pruebas Compose de formato y pruebas geométricas de extremos compartidos. Pendiente resultado de GitHub Actions y aceptación física.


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

## Especificación paramétrica y preparación BIM-3 (2026-12-23)

- Se publicaron tres diseños técnicos previos a implementación: `docs/BIM_PARAMETRIC_OBJECT_CONTRACT.md`, `docs/BIM_NATIVE_FORMAT_EVOLUTION.md` y `docs/BIM_3_PARAMETRIC_DESIGN.md`.
- El contrato paramétrico distingue objetos nativos tipados, definiciones/tipos/instancias cuando proceda, parámetros fuente/derivados, relaciones, restricciones, evaluación determinista y geometría reconstruible. No se fuerza a todos los objetos nativos a ser familias D7 ni se sustituye el tipado por mapas genéricos.
- Estado histórico previo a P1: el formato nativo era v1 y la evolución v2 estaba sin decidir. P1 ya ha incorporado v2 con lectura v1 y migración explícita; la exclusión de importación legacy `laserplan-plan` permanece.
- BIM-3 está en preparación de implementación: P1 (schema v2 y migración nativa) se desarrolla en PR #8; el kernel constructivo de muros verticales, huecos y espacios todavía no ha comenzado. D7, BIM-4 y las categorías BIM-5 quedan fuera de esta entrega.
- El código P1 está autorizado y en revisión en PR #8. No iniciar el kernel constructivo hasta cerrar P1 y completar las puertas de contratos, topología, perfiles, bandas Z, huecos y corpus de aceptación. No añadir dependencias/módulos ni modificar Gradle sin justificación y autorización.
- Auditoría directa adicional del código publicada en `docs/BIM_PARAMETRIC_TECHNICAL_DECISIONS.md`: confirma modelo nativo tipado, comandos Put/Remove/Batch, ChangeSet limitado a IDs directos, restricciones Orto/Polar temporales y codec v1 sin metamodelo general. Recomendaciones R1–R9: no usar mapas genéricos para nativos, no duplicar relaciones ya tipadas, no introducir solver universal, ampliar ChangeSet y respetar los límites D7.
- Nueva especificación `docs/BIM_NATIVE_PARAMETER_MATRIX.md`: matriz real/propuesta de parámetros fuente y derivados para Level/Node/Wall/Opening/Space, dependencias reconstruibles, evaluación incremental y ChangeSet objetivo. No duplicar valores ni relaciones tipadas.
- Nueva especificación `docs/BIM_D7_NATIVE_INTEGRATION.md`: frontera entre objetos BIM nativos y D7, composición DAG, hosting raíz y capacidades v1 exclusivamente `HOST_ATTACH`/`HOST_OPENING`; BIM-3 no implementa D7.
- Roadmap de cierre técnico y puertas BIM-3: `docs/BIM_PARAMETRIC_ROADMAP.md`. P0 contrato nativo, P1 persistencia nativa, P2 geometría BIM-3, P3 frontera D7; la implementación propuesta empieza solo después de cerrar y revisar estos entregables.
- Contrato de publicación conjunta de documento y geometría: `docs/BIM_TRANSACTION_DERIVATION_CONTRACT.md`; corpus geométrico de aceptación: `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`; revisión del esquema nativo: `docs/BIM_NATIVE_FORMAT_REVIEW.md`. No reabrir fases cerradas.
- BIM-3 debe respetar contratos ya ratificados en BIM-0: perfil rectangular centrado en eje con extremos perpendiculares; bandas Z y unión física; huecos recortan solo la contribución del anfitrión; `UNSET` no produce corte 3D; espacios simples sin islas/puentes. Consultar `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`.
- G0.1: el modelo/codec v1 no conservaba procedencia numérica. P1 implementa registros tipados en v2 y migración explícita desde v1; CI #242 validó el código. Nunca inferir decimal, resolución o exactitud históricos.
- La matriz G0.4 de comandos y derivaciones obligatorias está en `docs/BIM_COMMAND_DERIVATION_MATRIX.md`. No asumir que todas las ediciones requieren geometría 3D completa; cerrar la política VALID/DEGRADED/INVALID por intención antes de implementar el coordinador.
- BIM-3: los encuentros T/cruz requieren división semántica explícita de muros y nodo compartido; no inferir topología desde cruces XY. Revisar la propuesta SplitWall/ReverseWall y remapeo de huecos en `docs/BIM_3_PARAMETRIC_DESIGN.md` antes de aprobar el alcance de comandos.
- La herramienta de muro aún no conecta topológicamente un extremo aceptado en el interior de un eje: revisar el contrato de snap tipado, preview y SplitWall en `docs/BIM_3_PARAMETRIC_DESIGN.md` antes de declarar encuentros T/cruz funcionales.
- La conectividad BIM requiere también `JoinNodes` explícito para identidades coincidentes distintas; no fusionar por coordenadas/proximidad. Contrato y pruebas en `docs/BIM_3_PARAMETRIC_DESIGN.md` y `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`.
- No permitir que `PutWall` genérico cambie extremos/orientación/nivel de un muro existente; BIM-3 requiere comandos tipados ReverseWall/SplitWall/JoinNodes y remapeo explícito de huecos.
- Antes de BIM-3, resolver la semántica de `OPENINGS_OVERLAP`: el validador actual compara solo offsets/anchos; revisar la propuesta de solape 2D local y los casos O-014–O-019 en la documentación BIM-3.
- JTS 1.20: `OverlayNGRobust` no garantiza por sí solo preservar rasgos G0.1; Polygonizer requiere linework noded; `STRtree` es 2D, no BVH 3D. Consultar BIM_3_PARAMETRIC_DESIGN.md y la matriz de aceptación antes de seleccionar estrategia.
- Documento consolidado de revisión y puerta de entrada a BIM-3: `docs/BIM_3_ENTRY_REVIEW.md`. Consultarlo antes de proponer o iniciar implementación.

## Resolución contractual BIM-3 — 2026-12-23

- Referencia normativa: `docs/BIM_3_CONTRACTS_RESOLVED.md`; prevalece sobre propuestas/addenda anteriores de matrices, topología, huecos, bandas, fallback y tolerancias.
- Corpus semilla: `docs/bim3-corpus/v1/` (20 fixtures; 14 oráculos matemáticos independientes y 6 verificaciones contractuales). No equivale a ejecución de JTS ni del kernel productivo.
- P1 de persistencia nativa v1→v2 para metadatos de procedencia numérica G0.1 es obligatorio antes de BIM-3. Migración legacy `laserplan-plan` continúa excluida.
- P1 schema v2/migración está CERRADA e integrada en main por PR #8. El kernel geométrico BIM-3 (P2) permanece sin iniciar; no confundir cierre de P1 con aceptación de sólidos productivos.
- No inventar tolerancias métricas: sin rejilla fija global ni epsilon universal. D5 usa `VERTICAL_MATCH_MM = 0.0001 mm` exclusivamente para warning no bloqueante. Tolerancias de overlay/área/volumen/Hausdorff se calibran con corpus completo y ejecución del kernel.


## Evolución nativa BIM-3 — P1 cerrada (2026-12-24)

- PR #8, rama `bim/3-native-v2-migration`: implementación de `laserplan-bim` schema v2 y migración explícita v1→v2.
- v2 conserva los campos fuente tipados en las entidades y añade únicamente metadatos de procedencia por `elementId + parameterId`; no duplica el valor BIM efectivo.
- Lectura v1 permanece disponible y no modifica archivos. Guardar un documento v1 exige ejecutar primero la migración explícita.
- La migración conserva IDs y Double históricos, asigna `MIGRATED_UNKNOWN` sin inferir decimal/resolución/exactitud y conserva el original como backup atómico.
- Las modificaciones de un parámetro invalidan su procedencia en la misma transacción; Undo/Redo debe restaurarla coherentemente.
- La aceptación depende de GitHub Actions sobre el SHA exacto. No se requiere OpenCode para compilar ni probar.
- No se ha iniciado todavía el kernel geométrico BIM-3 ni se han añadido módulos/dependencias.


## Principio paramétrico aprobado (2026-12-24)

Respetar la separación vinculante entre definición/tipo e instancia, la clasificación de parámetros (tipo, instancia, derivado, heredado, restringido y sobrescribible autorizado), los materiales tipados reutilizables y la edición transaccional de tipos con análisis de impacto. No implementar propiedades de tipo como campos libres de instancia ni duplicar valores derivados. Consultar `docs/BIM_PARAMETRIC_OBJECT_CONTRACT.md` y `docs/BIM_PARAMETRIC_ROADMAP.md`; la aprobación del principio no equivale a aprobación de detalles aún pendientes ni a implementación existente.


### Cierre BIM-3 P1 — 2026-12-24

- PR #8 integrada en `main` mediante squash commit `abadd813480dfea91e07825f1e7efc507b80b7b9`.
- CI PR #242 (`51482563715`) SUCCESS sobre el SHA de código `d0ac4cfadf9dc3f99e5265fb88ff82d8ad39d38d`: 60 suites / 558 pruebas de geometría, sin fallos, errores ni omitidas; tests Android, lint y APK correctos.
- El commit squash conserva el mismo árbol de código validado por #242; CI post-merge #244 está ejecutándose sobre el commit de integración y debe verificarse antes de declarar aceptación post-merge.
- P1 incluye schema v2, procedencia numérica tipada, lectura compatible v1, migración explícita v1→v2, backup original, sustitución atómica y flujo Android de migración confirmada.
- No incluye kernel geométrico productivo, sólidos constructivos, renderer 3D ni sistema general de tipos/materiales.


## BIM-3 P2 (kernel de muros) — estado 2026-12-25

Prevalece sobre las notas anteriores de P2. Alcance acordado para cerrar la PR
#9: **solo el kernel de muros**; espacios, comandos topológicos, BVH, picking,
snapping y proyecciones siguen pendientes dentro de BIM-3. Política confirmada
por el usuario: todo contacto sin nodo compartido dentro de un grupo se rechaza.
`isClosedManifold` es true solo tras todas las comprobaciones exactas;
`isValidForQuantities` sigue false. Detalle y límites en
`docs/BIM_3_P2_WALL_KERNEL.md`.

## Contrato de identidad topológica aprobado — 2026-12-24

El contrato de `docs/BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md` está aprobado y es vinculante para BIM-3 P2. La identidad topológica nunca se infiere de coordenadas: usar IDs tipados de vértices/aristas, usos orientados, registro canónico con procedencia determinista y subdivisión explícita propagada a todas las incidencias. IDs distintos en una misma coordenada permanecen distintos; un ID reutilizado con coordenadas distintas invalida la derivación. Manifold, enlaces de vértices y características compartidas en autointersecciones se validan por IDs; las coordenadas se usan solo en predicados geométricos. Los IDs derivados deben quedar ligados a documentId, revisión y versión de algoritmo, sin persistirlos en schema v2 si se regeneran determinísticamente. La aprobación autoriza implementación dentro de PR #9, no su merge. No habilita cantidades, manifold certificado, picking/snapping 3D ni edición geométrica hasta superar todas las puertas de validación.

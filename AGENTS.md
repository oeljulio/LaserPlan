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

## Estado actual (2026-12-29)

La app abre el editor BIM (muros por tipos, puertas y ventanas, recintos, forjados,
pilares, cubiertas, escaleras, huecos, plantas, plano a escala, vista 3D con
Filament y, en la rama `bim/laminas`, vistas de impresión y láminas guardadas en
`laminas.json`, aparte del documento del edificio, con su propia versión). El detalle vigente está en `docs/PROJECT_STATUS.md`. El editor 2D
heredado (`editor/`, `project/` y su geometría) se retiró el 2026-12-27; está en el
historial de git (hasta `b2e0ce5`). Lo que sigue es histórico y puede mencionarlo.

## Estado histórico del proyecto BIM (2026-12-25)

- **BIM-0 CERRADA:** contratos G0.1–G0.6 y evidencia experimental test-only. No implementó el kernel productivo.
- **BIM-1 CERRADA:** documento espacial JVM, entidades/topología, comandos transaccionales, ChangeSet, Undo/Redo, proyección de planta y persistencia nativa.
- **BIM-2 CERRADA:** sesión documental Android y editor de planta sobre el documento BIM único.
- **BIM-2.1 CERRADA:** Snap, Orto, Polar, rejilla y precisión; corrección móvil integrada por PR #7.
- **PR #7 integrada en main:** squash `642e8421c29f01a42791662963a8a5f962cc88c5`. CI post-merge #214 (`51438967454`) SUCCESS sobre ese SHA. El usuario confirmó que la aplicación funciona correctamente en el dispositivo.
- **BIM-3 P1 CERRADA:** PR #8 integrada en main mediante squash `abadd813480dfea91e07825f1e7efc507b80b7b9`. Schema `laserplan-bim` v2, procedencia numérica tipada y migración explícita v1→v2.
- **BIM-3 P2 (solo kernel de muros): PR #9 fusionada (`2b3fc1b`).** Kernel JVM
  `Bim3WallKernel` (la planta y el 3D de la app usan sus perfiles; el kernel de
  sólidos `Bim3WallSolidKernel` y su topología se retiraron el 2026-12-28 porque
  la app nunca los consumió). Estado, límites y
  cambios del validador en `docs/BIM_3_P2_WALL_KERNEL.md`; matriz fila a fila en
  `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md` §13 y corpus de aceptación v3
  (`Bim3AcceptanceCases`). `isValidForQuantities=false`.
  BIM-3 P3.1/P3.2 (contratos, coordinador y publicación de derivaciones) en
  PR #11, fusionadas (`5359973`). BIM-3 P4 (comandos topológicos y conexión de
  muros) y muros enteros integrados en `main` el 2026-12-25 con aceptación
  física del usuario (la PR #12 quedó sustituida). La prueba física detectó fallos L/T/X,
  oblicuos e Y; auditoría correctiva en la misma rama, pendiente de CI y nueva
  aceptación física (`docs/BIM_3_P4_TOPOLOGY.md`). El resto de BIM-3 (espacios sólidos, BVH,
  picking, snapping 3D y proyecciones ortogonales) no está implementado.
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
- app: interfaz, navegación e integración Android (`bim/ui`, `bim/presentation`,
  `bim/session`, `bim/project`, `bim/plan`, `bim/render`).
- geometry: motor geométrico Kotlin/JVM independiente de Android (`bim`,
  `persistence`, `jts`).
- La interfaz no muta el modelo: todas las ediciones pasan por comandos validados
  de `BimCommandProcessor` sobre el único `BimDocument`.
- La app es edge-to-edge: aplicar los insets una sola vez en la raíz de la
  pantalla, sin márgenes fijos ni consumo doble.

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
- Precisión (BIM-0; el kernel de muros BIM-3 usa arreglo exacto, ver «BIM-3 —
  reglas vigentes»): no rejilla fija global; usar `OverlayNGRobust` tras el adaptador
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
- BIM-2 se cerró posteriormente (`docs/BIM_2_CLOSEOUT.md`).


## Corrección móvil BIM-2.1 (cerrada)

Integrada por PR #7 (`642e8421c29f01a42791662963a8a5f962cc88c5`), CI post-merge
#214 SUCCESS y aceptación del usuario en dispositivo. Reglas que permanecen:
herramientas visibles sin desplazamiento horizontal; creación de muro por toque o
arrastre con previsualización; no transformar un lienzo sin área; la edición de
longitud conserva el nodo compartido. Detalle en
`docs/history/AGENTS_BIM_HISTORY.md`.

## BIM-3 — reglas vigentes

- **P3 (derivaciones):** `BimDerivationCoordinator` es el único propietario del
  documento publicado, historial y derivaciones; la app edita solo a través de
  `BimDocumentSession`. No crear historiales ni cachés de derivaciones paralelos.
  Un comando nuevo declara sus derivaciones obligatorias en
  `BimCommandDerivationPolicy`; quien cambie lo que lee un kernel actualiza
  `BimDerivationInputs` y la versión del algoritmo. Consumir exige `usability` o
  `groupUsability`, nunca el valor de un estado. Contratos:
  `docs/BIM_3_P3_1_DERIVATION_CONTRACTS.md` y
  `docs/BIM_3_P3_2_DERIVATION_COORDINATION.md`. Límites: invalidación sin
  granularidad por grupo y bloqueo de cantidades solo en la API de consumo.
- **P1 cerrada:** formato nativo v2 y migración explícita v1→v2 (PR #8,
  `abadd813480dfea91e07825f1e7efc507b80b7b9`, CI post-merge `51484108258`
  SUCCESS). Nunca inferir decimal, resolución ni exactitud históricos.
- **Overlay 2D del kernel de muros:** arreglo planar exacto propio, ratificado
  en los contratos §7.1.1; no sustituirlo por overlay sobre `Double` sin
  conservar identidad por arista.
- **Matriz y corpus:** una fila solo es `APROBADA` con un caso en
  `Bim3AcceptanceCases` (excepción registrada en él: `T-006`, probada en
  `:app`). Un caso sin filas es evidencia parcial y no aprueba. Cambiar parámetros o esperados sube la versión del
  corpus.
- **`T-003`/`T-012`:** aprobadas solo como garantías negativas del kernel (no
  entrega geometría afectada por un fallo como `VALID`). La publicación y los
  estados de derivación llegan con P3.2; bandas y sólidos siguen sin consumidor
  en la app; no presentarlo como cubierto. **BIM-3 sigue abierta e
  incompleta:** 90 filas aprobadas, 31 no implementadas, 5 no aplican.
- **Contratos normativos:** `docs/BIM_3_CONTRACTS_RESOLVED.md` prevalece sobre
  propuestas anteriores. Sin rejilla fija global ni epsilon universal; D5 usa
  `VERTICAL_MATCH_MM = 0.0001 mm` solo para un aviso no bloqueante.
- **Alcance de PR #9:** solo el kernel de muros. Todo contacto sin nodo
  compartido dentro de un grupo se rechaza; los quiebros más cortos que el
  espesor son una limitación aceptada. No hay uniones automáticas.
- **Identidad topológica (aprobada):** nunca se infiere de coordenadas; IDs
  tipados, usos orientados, subdivisión explícita y contacto sin nodo rechazado
  (`docs/BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md`). No habilita cantidades,
  picking, snapping ni edición geométrica.
- **P4 (comandos topológicos):** `PutWall`/`PutNode`/`PutOpening` no cambian
  extremos, orientación, nivel ni anfitrión; para eso están `SplitWall`,
  `ReverseWall`, `JoinNodes` y `RehostOpening`. T y cruz exigen nodo compartido,
  sin soldar por proximidad. **No se aproxima geometría:** punto de corte,
  offsets remapeados y cruces deben ser exactos en decimal o la operación se
  rechaza (`BimExactGeometry`). El editor captura puntos nuevos a 0,001 mm.
  Detalle y límites: `docs/BIM_3_P4_TOPOLOGY.md`.
- **Principio paramétrico aprobado:** separar tipo e instancia, clasificar los
  parámetros y no duplicar valores derivados
  (`docs/BIM_PARAMETRIC_OBJECT_CONTRACT.md`); sin mapas genéricos para objetos
  nativos ni solver universal. BIM-3 no implementa D7.
- **Referencias:** `docs/BIM_COMMAND_DERIVATION_MATRIX.md`,
  `docs/BIM_TRANSACTION_DERIVATION_CONTRACT.md`,
  `docs/BIM_3_PARAMETRIC_DESIGN.md`.

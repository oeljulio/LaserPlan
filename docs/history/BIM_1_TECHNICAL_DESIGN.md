# BIM-1 — Diseño técnico del núcleo espacial y documento nativo

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** BIM-1 cerrada e integrada en main mediante PR #4, squash `027aba4e837cd8eecd47aa1ed953c913bc0d604a`. CI #152 (`51307199066`) validó el HEAD exacto de la PR `d0e83d36ca3b1e0c8a64de6cc43760e0e56f6648`: 531 pruebas, 0 fallos/errores/omitidas, lint y assembleDebug correctos.  
**Alcance:** núcleo documental JVM, comandos, proyección 2D derivada y persistencia nativa. No incluye sesión/UI Android (BIM-2), sólidos constructivos 3D (BIM-3), ni renderer (BIM-4).

## 1. Fuente de verdad y entidades

`BimDocument` es un snapshot inmutable identificado por ID y revisión. Contiene niveles, nodos, muros, huecos, espacios, anotaciones y primitivas gráficas. Las coordenadas y dimensiones se expresan en milímetros; la geometría del módulo no depende de Android.

Los muros son segmentos entre dos nodos explícitos. Las uniones L/T/cruzadas/oblicuas comparten identidad topológica mediante nodos comunes; no se infiere conectividad por proximidad ni se divide geometría silenciosamente. Los cruces en planta con bandas Z disjuntas no implican conectividad. Los ejes duplicados con solape vertical incompatible se rechazan.

Los espacios almacenan un anillo ordenado de nodos y referencias a los muros de sus aristas. Su extensión vertical es `LevelHeight` derivada o `Unconnected(heightMm)`; una discrepancia con la altura de muro produce diagnóstico, nunca ajuste geométrico automático.

Los huecos se anclan a un único muro por offset y anchura. Puertas/pasos requieren alféizar definido a 0 mm; las ventanas nuevas requieren valor explícito. Datos antiguos sin valor se conservan como `Unset` y se diagnostican. Huecos fuera de límites o solapados se rechazan.

Las primitivas de dibujo (punto, línea, polilínea, círculo, rectángulo XY y texto) se persisten separadas y no participan en topología BIM.

## 2. Edición transaccional

`BimCommandProcessor` aplica comandos sobre copias candidatas, valida el documento completo y publica una revisión nueva solo si el lote entero es válido. Un conflicto de revisión o cualquier error rechaza la operación sin modificar el snapshot de origen.

Cada confirmación produce un `BimChangeSet` con comando directo/inverso, revisiones y elementos afectados. Undo/Redo son operaciones compensatorias que crean revisiones nuevas; una edición nueva invalida Redo. Las colecciones expuestas se copian y congelan para evitar mutaciones externas.

## 3. Proyección de planta

`BimPlanProjector` deriva una vista inmutable desde un nivel y revisión; no se persiste ni se convierte en segundo modelo editable. JTS permanece encapsulado en el adaptador 2D. La unión física no duplica áreas y cada región conserva sus propietarios exactos por `wallId`. Los diagnósticos tipados distinguen fallos de proyección. No se usa rejilla fija global ni epsilon universal; se aplican los contratos BIM-0 y validación posterior del overlay.

## 4. Formato nativo

El formato `laserplan-bim` usa esquema v1, JSON UTF-8 determinista y digest SHA-256 del payload canónico. El lector rechaza formato/esquema desconocido, claves desconocidas o duplicadas, contenido alterado y estructuras inválidas. No se carga ni migra implícitamente el formato legacy.

## 5. Persistencia y recuperación

Archivos: `model.bim` y `model.bim.bak`. El guardado serializa y valida primero el documento, escribe un temporal único en el mismo directorio, fuerza sus bytes y exige reemplazo mediante `ATOMIC_MOVE` con `REPLACE_EXISTING`; nunca elimina previamente el destino. Después sincroniza el directorio cuando el proveedor lo permite. Si el proveedor no soporta movimiento atómico, el guardado falla explícitamente.

Antes de reemplazar un principal válido se actualiza atómicamente el backup con sus bytes. Si el principal está dañado y el backup es válido, no se destruye la única copia recuperable. La carga intenta principal y después backup, comunicando la recuperación mediante warning sin modificar archivos. Si todas las copias existentes son inválidas, tanto carga como guardado fallan sin sobrescribirlas.

La serialización de operaciones del store es dentro del proceso. La sesión debe mantener un único escritor lógico; este mecanismo no pretende resolver escritores concurrentes entre procesos o dispositivos.

## 6. Verificación y límites

Las pruebas JVM cubren modelo, validación, comandos, ChangeSet, Undo/Redo, proyección, codec, integridad, recuperación y almacenamiento. El corpus BIM-0 aplicable se ejecuta contra el modelo productivo BIM-1.

El criterio de cierre se cumplió con CI #152 verde sobre el HEAD final de PR #4, informes y APK publicados, y merge squash `027aba4e837cd8eecd47aa1ed953c913bc0d604a`. No se encontró una ejecución CI `push` posterior al merge. El éxito CI no certifica todavía geometría constructiva 3D, integración de sesión/editor Android, funcionamiento físico en dispositivo ni las fases BIM-2 a BIM-4.


## 7. Auditoría paramétrica transversal (2026-12-23)

La auditoría posterior de main confirma que BIM-1 implementa objetos nativos semánticos con propiedades tipadas y relaciones específicas, no un sistema paramétrico general:

- BimWall deriva longitud, base Z y huella desde nodos, nivel, desfase, espesor y altura.
- BimOpening conserva su muro anfitrión, offset, ancho y propiedades verticales.
- BimSpace conserva referencias de límites y una extensión vertical declarada/derivada; contorno y área no se duplican como geometría fuente.
- BimCommandProcessor valida el documento candidato completo y produce BimChangeSet, Undo/Redo y revisiones atómicas.

No existen todavía definiciones/familias, tipos reutilizables, parámetros genéricos, fórmulas, dependencias paramétricas, restricciones persistentes ni evaluador declarativo. El modelo actual debe conservar sus clases tipadas por categoría; no se propone sustituirlas por un diccionario genérico de propiedades.

**Persistencia:** BimNativeCodec.SCHEMA_VERSION = 1 solo serializa las entidades actuales. No incluye definiciones, tipos, instancias de componentes, parámetros genéricos, relaciones D7, hashes ni composición de piezas. Antes de persistir el sistema paramétrico completo habrá que diseñar una evolución explícita del formato nativo y migración controlada desde v1. Esto no reabre BIM-1 ni habilita migración del formato legacy laserplan-plan, excluida por D3.

Dictamen: BIM-1 se conserva como base documental/transaccional y requiere ampliación planificada de modelo y persistencia. Detalle y matriz de impacto: docs/BIM_PARAMETRIC_AUDIT.md.

## Addendum — evolución paramétrica transversal (2026-12-23)

BIM-1 permanece cerrada y sus contratos/implementación actuales se conservan. La auditoría confirma que sus entidades nativas ya tienen propiedades tipadas, relaciones específicas y geometría derivada, pero todavía no existe un evaluador paramétrico general ni persistencia para definiciones/tipos/instancias y restricciones generales.

La evolución se especifica en `BIM_PARAMETRIC_OBJECT_CONTRACT.md` y `BIM_NATIVE_FORMAT_EVOLUTION.md`. No se propone sustituir las clases tipadas por un diccionario genérico. El codec `laserplan-bim` v1 permanece válido para el alcance BIM-1; no debe alterarse hasta aprobar una migración nativa explícita y sus pruebas. Esta ampliación no reabre ni invalida el cierre BIM-1.

## Addendum paramétrico posterior al cierre (2026-12-23)

BIM-1 permanece cerrada. La auditoría posterior confirma que el modelo implementado conserva entidades nativas tipadas y relaciones explícitas, pero no incorpora el evaluador paramétrico transversal ni el ChangeSet de dependencias descrito en los nuevos contratos. La matriz y la evolución propuesta se documentan en `BIM_NATIVE_PARAMETER_MATRIX.md`, `BIM_PARAMETRIC_OBJECT_CONTRACT.md` y `BIM_PARAMETRIC_ROADMAP.md`. Su evolución se planificará como trabajo posterior compatible; no reabre BIM-1 ni altera el formato v1 existente.

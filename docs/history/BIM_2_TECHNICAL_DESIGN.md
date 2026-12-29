# BIM-2 — Sesión documental y editor de planta

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** BIM-2 base integrada en `main` mediante PR #5; la ampliación BIM-2.1 quedó integrada por PR #6. No reabre ni altera los contratos base de sesión, persistencia o fuente única. Evidencia BIM-2: `docs/BIM_2_CLOSEOUT.md`; diseño y cierre BIM-2.1: `docs/BIM_2_1_TECHNICAL_DESIGN.md` y `docs/BIM_2_1_CLOSEOUT.md`.

**Base:** BIM-1 integrado en `main` mediante PR #4, squash `027aba4e837cd8eecd47aa1ed953c913bc0d604a`.

## 1. Objetivo y límites

BIM-2 integra una sesión documental Android y una vista de planta editable sobre el documento BIM único. La planta es una proyección derivada de `BimDocument`; no se crea ni persiste un segundo `GeometryModel`, `FloorPlan` o grafo editable 2D.

Incluye en esta primera entrega:
- Inicio/carga offline del documento nativo `laserplan-bim`.
- Una única `BimDocumentSession` por Activity; el historial y el escritor de persistencia pertenecen a la sesión.
- Creación de muros verticales desde dos puntos, selección por toque y edición numérica de longitud, espesor y altura.
- Undo/Redo mediante `BimChangeSet` y revisiones compensatorias.
- Previsualización temporal del eje de muro antes de confirmar el comando.
- Proyección de planta fuera del hilo UI, con descarte de resultados obsoletos.
- Cámara 2D independiente: pan, zoom y encuadre; la cámara no modifica ni persiste geometría BIM.
- Guardado automático y explícito en almacenamiento privado, con escritor FIFO y el contrato atómico/backup/recuperación de BIM-1.
- Presentación en planta de muros, huecos, espacios y primitivas que ya existan en el documento.

No incluye todavía: creación/edición completa de huecos y espacios, edición de primitivas gráficas, cotas asociativas, herramientas generales de modificación topológica, secciones/alzados, sólidos constructivos 3D, sistema general de definiciones/tipos/instancias y editor de componentes D7, BLE, importación de proyectos `laserplan-plan` ni gestión multiproyecto. Los muros ya se editan mediante sus propiedades nativas tipadas; esto no equivale a un inspector paramétrico genérico.

## 2. Fuente de verdad y fronteras

- `BimDocument` es el único estado editable y persistente.
- `BimCommandProcessor` valida el candidato completo y publica una revisión nueva o rechaza toda la operación.
- `BimDocumentSession` es la frontera de sesión: posee `BimCommandHistory`, despacha comandos sincronizados, Undo/Redo y el único escritor FIFO de persistencia. No depende de Android ni contiene estado de vista.
- `BimPlanProjector` produce `BimPlanProjection` inmutable etiquetada con `sourceDocumentId`, `sourceRevision`, `levelId` y versión de algoritmo.
- El Canvas consume la proyección y emite gestos/intenciones. No conserva entidades ni ejecuta mutaciones.
- `MainActivity` inicia `BimEditorRoute`; la selección se realiza tocando el elemento, sin una herramienta Seleccionar separada. El editor heredado queda aislado en `LegacyEditorActivity`, compilada solo en Debug para compatibilidad/pruebas; no es una ruta de producción ni se sincroniza con BIM.

## 3. Contratos técnicos de edición

### 3.1 Creación de muros

`BimWallEditorCommands.create` prepara un `BimCommand.Batch` con los nodos necesarios y un `PutWall`. No publica ni muta el documento.

Un nodo existente solo se reutiliza si la interacción identifica expresamente su `BimNodeId`. La detección táctil de un nodo es una ayuda de presentación; la proximidad de coordenadas no crea conectividad en el modelo. Si el usuario no selecciona un nodo, se genera una identidad nueva.

El lote se despacha mediante `BimDocumentSession.dispatch`. El validador BIM rechaza cruces de ejes con solape vertical que no compartan topología, ejes duplicados y cualquier otra inconsistencia. La UI presenta el rechazo; no repara ni divide geometría silenciosamente. Las operaciones generales L/T/cruz/oblicuas y la división de muros quedan sujetas al kernel/contratos de geometría constructiva de BIM-3.

### 3.2 Edición de propiedades

La longitud, el espesor y la altura se envían como un único comando. La longitud se obtiene del eje entre nodos. Para modificarla, esta primera entrega desplaza el nodo final únicamente cuando no está referenciado por otro muro ni por un espacio. Si está compartido, se rechaza la edición de longitud; no se alteran incidentalmente elementos conectados. Espesor y altura se validan junto con el documento completo, incluidos sus huecos dependientes.

### 3.3 Sesión, concurrencia y guardado

- `BimDocumentSession` posee `BimCommandHistory` y serializa `dispatch`, Undo y Redo; `BimEditorViewModel` mantiene únicamente el estado de presentación y delega las mutaciones a la sesión.
- La derivación de planta usa `BimPlanProjectionCache` LRU, indexada por documento/revisión/nivel/versión de algoritmo, y un ejecutor dedicado. Cada solicitud recibe una generación; la publicación exige que generación, documento, revisión y nivel sigan vigentes. **Sustituido en BIM-3 P3.2** por `BimDerivationCoordinator` (`BIM_3_P3_2_DERIVATION_COORDINATION.md`).
- El guardado usa un ejecutor FIFO único. Cada tarea captura un snapshot inmutable; al terminar solo actualiza el estado visual si corresponde a la revisión vigente. La cola evita que un snapshot antiguo termine sobrescribiendo una revisión más nueva.
- `BimNativeFileStore` conserva la garantía BIM-1: temporal, sincronización de bytes, `ATOMIC_MOVE + REPLACE_EXISTING`, backup y recuperación. Si la carga detecta que principal y backup son inválidos, la sesión bloquea la edición y no sobrescribe la evidencia dañada.
- La cámara, herramienta, selección y previsualización temporal (eje provisional de muro) son estado de vista; no se serializan dentro de `BimDocument`.

## 4. Cámara y render de planta

`BimViewportTransform` es Kotlin independiente de Android: recibe coordenadas BIM en milímetros y tamaño del Canvas en píxeles. Pan se expresa en píxeles y zoom es adimensional. La transformación inversa convierte toques a XY del documento.

La UI dibuja `BimPlanProjection.wallRegions`, huecos y espacios, además de las primitivas `BimDraftingItem` persistidas. La proyección es solo lectura; cada edición vuelve a derivarla desde una revisión confirmada. La altura del muro se muestra como propiedad Z, no se representa falsamente como altura en planta.

## 5. Persistencia y compatibilidad

La sesión usa un directorio privado de la aplicación y `BimNativeFileStore`. No se añade dependencia, módulo ni cambio de Gradle. El formato nativo no carga ni migra el formato legacy; cualquier importador será un flujo independiente y requerirá diseño propio.

## 6. Pruebas y criterios de aceptación

Pruebas incorporadas en esta implementación:
- creación atómica de muro y nodos;
- reutilización solo de nodos seleccionados explícitamente;
- rechazo de cruces sin topología compartida;
- edición de longitud solo con extremo no compartido;
- conversión modelo/pantalla inversa, zoom anclado y encuadre;
- sesión de creación + Undo/Redo;
- bloqueo de edición cuando principal y backup están dañados, preservando los archivos;
- caché LRU por revisión y descarte de proyecciones obsoletas;
- previsualización temporal sin avance de revisión;
- prueba Compose/Robolectric de la entrada BIM principal.

Criterios de cierre de BIM-2:
1. El editor arranca sobre el documento BIM y ninguna ruta de UI usa el modelo legado como fuente editable.
2. Todas las ediciones confirmadas pasan por comandos del núcleo y generan una revisión; los fallos no cambian el snapshot.
3. Selección, cámara, borradores y proyecciones no duplican ni persisten geometría.
4. Undo/Redo, guardado, recuperación y cambios consecutivos no pierden ni reordenan revisiones.
5. Resultados de proyección obsoletos no se publican.
6. Los límites de topología no soportada se rechazan con mensajes claros y sin cambios parciales.
7. Pruebas JVM/Android, lint y assembleDebug pasan en GitHub Actions sobre el HEAD final de la PR; se inspeccionan informes y APK reales.
8. Se actualizan `AGENTS.md`, `docs/PROJECT_STATUS.md` y `docs/PLAN_EDITOR_2D.md`; el cierre no se confunde con BIM-3 ni BIM-4.
9. Se verifica el APK en un dispositivo Android real; la aceptación física se registra separada de CI/Robolectric.

## Addendum de continuidad paramétrica (2026-12-23)

BIM-2 permanece cerrada. La sesión/editor actuales deben seguir siendo clientes de comandos semánticos; la parametría, dependencias, restricciones persistentes y geometría derivada pertenecen al núcleo. La evolución se especifica en `BIM_PARAMETRIC_OBJECT_CONTRACT.md`, `BIM_NATIVE_PARAMETER_MATRIX.md` y `BIM_PARAMETRIC_ROADMAP.md`; no se reabre BIM-2.

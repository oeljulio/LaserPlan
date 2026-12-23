# Revisión de entrada a BIM-3

**Estado:** BIM-3 NO INICIADA. Revisión arquitectónica/documental previa a implementación. Este documento consolida hallazgos; no aprueba por sí mismo decisiones pendientes ni autoriza cambios de código.

## 1. Alcance y límites

BIM-3 implementará el kernel constructivo JVM para muros verticales, huecos y espacios sobre el documento BIM nativo existente. El modelo semántico sigue siendo la única fuente de verdad; perfiles, bandas, celdas, cuerpos, superficies, proyecciones e índices son derivaciones inmutables y reconstruibles.

Fuera del primer incremento: renderer/edición 3D Filament (BIM-4), losas/pilares/cubiertas/escaleras productivos (BIM-5), editor paramétrico y componentes personalizados D7 (BIM-6), booleanas 3D generales, importación legacy y BLE.

No es necesario completar todo el catálogo de herramientas 2D antes de BIM-3. Sí debe quedar definida la conectividad topológica necesaria para L/T/cruz/oblicuos y el camino de integración posterior en el editor.

## 2. Hechos verificados en el código de main

- `BimDocument` es un documento inmutable con entidades tipadas `BimLevel`, `BimNode`, `BimWall`, `BimOpening` y `BimSpace`.
- Parámetros fuente nativos ya existen; longitud, contorno, áreas y sólidos son derivados o futuros. No hay evaluador paramétrico general ni grafo inverso de dependencias.
- `BimChangeSet` actual registra revisiones, comando directo/inverso y `changedElementIds`; no identifica parámetros, dependientes reevaluados, derivaciones invalidables ni subentidades topológicas.
- `BimCommandHistory` mantiene documento y pilas mutables. El flujo BIM-3 necesita que documento, derivaciones obligatorias, ChangeSet e historial tengan un único punto de publicación.
- `BimDocumentSession` serializa guardados con un único escritor FIFO. El ViewModel actual encola snapshots secuencialmente y `BimEditorViewModel.scheduleProjection` descarta resultados 2D obsoletos por generación/revisión/nivel. Sin embargo, `saveAsync` no comprueba documentId ni monotonía de revisión, y `BimNativeFileStore.save` no compara revisiones entrantes.
- `BimWallEditorCommands.create` reutiliza nodos explícitos o crea nodos nuevos; no divide muros. `BimSnapEngine` encuentra intersecciones entre ejes existentes, pero no ofrece candidato explícito de proyección a punto interior de un muro.
- `BimCommandProcessor.PutWall` permite sustituir extremos/orientación de un muro existente sin transformar offsets de huecos. Una reversión genérica puede desplazar físicamente huecos.
- `BimDocumentValidator` rechaza una ventana nueva con UNSET desde el comando; conserva una ventana preexistente UNSET con warning. El codec v1 representa ese estado.
- `OPENINGS_OVERLAP` compara solo intervalos longitudinales y no la altura/sill; puede rechazar huecos separados verticalmente.
- `BimPlanProjector` deriva el contorno del espacio desde `boundaryNodeIds`; cambiar espesor/altura de muro no altera automáticamente ese contorno. Los desajustes verticales D5 son diagnósticos, no autoajustes.
- JTS 1.20.0 está encapsulado en :geometry. `OverlayNGRobust` puede recurrir a snapping automático; `Polygonizer` requiere linework correctamente noded; `STRtree` es un índice 2D, no BVH 3D.

## 3. Contratos propuestos para cerrar antes de código

### P0 — modelo paramétrico y transacciones

1. Mantener campos fuente tipados en las entidades nativas; no duplicarlos en mapas genéricos.
2. Reconstruir dependencias inversas desde relaciones tipadas existentes; no persistir un grafo redundante.
3. Separar ciclo de vida (NOT_REQUESTED/PENDING/CURRENT/STALE/FAILED) de calidad G0.4 (VALID/DEGRADED/INVALID).
4. Publicar un agregado inmutable con documento, derivaciones, ChangeSet e historial; una sola operación atómica confirma R+1.
5. Preparar/evaluar comandos fuera de la publicación y confirmar solo si la revisión base sigue vigente. Undo/Redo usa el mismo pipeline.
6. Incorporar guardia de snapshots persistidos: mismo documentId, revisión monotónica y digest idempotente para reintentos; un snapshot antiguo no sobrescribe uno nuevo.
7. La entrada BIM-3 es manual: conservar el valor Double aceptado en mm, incluidas décimas explícitas (0,1 mm), a través de comandos, Undo/Redo y codec. No se exige texto literal ni ceros finales. Importación/BLE quedan fuera; antes de incorporarlas se preservará valor/resolución de origen y se evolucionará el formato si v1 no basta.
8. Para D5, se propone comparar intervalos respecto al datum (`baseOffsetMm == 0` y `wall.heightMm == spaceHeightMm`) en vez de comparar Z globales sumadas. Es igualdad semántica de parámetros, no tolerancia geométrica; requiere ratificación y prueba de traslación Z.

### P2 — geometría constructiva

1. **Topología:** conectividad solo por IDs. T/cruz exige dividir el muro principal y compartir nodo. Definir SplitWall, ReverseWall, JoinNodes y RehostOpening tipados; preservar IDs y remapear huecos explícitamente. Restringir upserts genéricos para que no cambien extremos/orientación/nivel.
2. **Editor:** añadir snap explícito a punto interior de eje/intersección, con wallId/estación, preview de conexión y una única transacción de división + nodo compartido + muro nuevo. Sin aceptación del candidato no hay conexión.
3. **Huecos:** decidir solape como intersección de área positiva en plano local (offset × sill/altura), o aprobar expresamente la regla actual más restrictiva. UNSET heredado se preserva y no genera corte; cantidades del anfitrión quedan DEGRADED.
4. **Bandas Z:** ordenar cotas críticas, no fusionar por epsilon global, clasificar intervalos con convención semiabierta; bandas submilimétricas no se colapsan silenciosamente. Ratificar contra corpus.
5. **Procedencia:** celdas con conjuntos constantes y exactos de wallId; los huecos recortan solo la contribución anfitriona; muros no anfitriones que ocupan el hueco permanecen y generan diagnóstico de oclusión.
6. **Unión entre bandas:** eliminar interfaces internas solo sobre intersección XY de área positiva; contactos por línea/punto no forman unión volumétrica regular y requieren cuerpos/diagnósticos separados.
7. **Validez/fallback:** VALID/DEGRADED/INVALID por derivación y finalidad; fallback visible solo como diagnóstico, no como cantidad. Nunca modificar fuente/topología para reparar un fallo.
8. **Salida:** perfiles 2D, celdas prismáticas por banda, cuerpos/superficies analíticas y procedencia. No introducir B-rep general ni malla como autoridad.
9. **Consultas:** BVH XYZ sobre caras/celdas analíticas para picking/snapping; STRtree 2D no basta. La teselación para Filament se deja a BIM-4.
10. **Tolerancias:** ninguna cifra ni rejilla se adopta por intuición. OverlayNG flotante, OverlayNGRobust y precisión fija se comparan con el corpus y oráculos independientes.

## 4. Puerta de entrada

BIM-3 no debe empezar código hasta que se cumpla todo lo siguiente:

- [ ] Ratificar la matriz por intención de derivaciones obligatorias y la política de diferir cálculos no consumidos.
- [ ] Cerrar el agregado de publicación, estado de historial, descarte de revisiones obsoletas y guardia de guardado monotónico.
- [ ] Aprobar comandos topológicos y protección contra cambios silenciosos de anfitrión/offset.
- [ ] Resolver la semántica de solape de huecos, incluyendo datos UNSET heredados.
- [ ] Ratificar bandas Z, interfaces, contactos, fallback y oclusión.
- [ ] Elegir estrategia de partición/procedencia tras comparar alternativas con fixtures.
- [ ] Definir representación analítica de caras/celdas y BVH XYZ.
- [ ] Materializar los casos bloqueantes de la matriz de aceptación con oráculos y niveles de evidencia G0.5.
- [ ] Verificar entrada manual sin redondeo y las tolerancias G0.1/G0.5 dentro del dominio aprobado.
- [ ] Registrar revisión técnica independiente de OpenCode y Nemotron si está disponible; si no, declarar la indisponibilidad.

## 5. Secuencia de implementación, solo después de cerrar la puerta

1. Fundamento transaccional: agregado inmutable, ChangeSet, dependencias, historial y guardado ordenado.
2. Comandos topológicos tipados y captura explícita de conexiones.
3. Perfiles de muros, huecos, partición por bandas y atribución exacta.
4. Espacios, celdas prismáticas, cuerpos y superficies con validación de cierre.
5. Consultas espaciales BVH XYZ, picking y snapping.
6. Pruebas JVM, corpus, oráculos, CI y documentación de cierre.

Cada incremento tendrá límites y criterios de aceptación propios. No crear módulos ni dependencias sin ADR y justificación. No cambiar el formato nativo v1 si BIM-3 no añade campos semánticos persistentes.

## 6. Gobierno

- BIM-0, BIM-1, BIM-2 y BIM-2.1 permanecen cerradas; los hallazgos son requisitos de evolución, no reapertura retroactiva.
- D7/BIM-6 permanece separada y no bloquea el kernel nativo.
- No se ha modificado código, dependencias, configuración, workflows ni pruebas en esta revisión.
- Las publicaciones documentales usan [skip ci]; no equivalen a CI ni aceptación de código.
- No se inicia implementación hasta que las decisiones fundamentales pendientes estén ratificadas.

### Salida geométrica — invariantes adicionales

Antes de implementar deben ratificarse las invariantes de caras analíticas, cuerpos cerrados, orientación exterior, anillos interiores, conectividad por cara y ausencia de T-junctions/caras duplicadas. La matriz SOL-001–SOL-008 cubre estos casos. La teselación continúa en BIM-4.

## Resolución final de la puerta — 2026-12-23

Los seis bloques identificados como pendientes quedan resueltos a nivel de contrato en `BIM_3_CONTRACTS_RESOLVED.md`:

1. Matriz definitiva de derivaciones por intención: §2.
2. SplitWall, ReverseWall, JoinNodes, RehostOpening y conexión desde editor: §§3–4.
3. Solapamiento/UNSET/oclusión de huecos: §5.
4. Bandas Z, interfaces, cuerpos y fallback: §6.
5. Precisión y política de tolerancias: §7.
6. Corpus v1 materializado y oráculos independientes: §8 y `docs/bim3-corpus/v1/`.

La evolución nativa v1→v2 para procedencia numérica G0.1 es un prerrequisito P1 obligatorio, no una opción. Los umbrales de overlay/área/volumen/Hausdorff no se inventan: quedan deliberadamente sin valor hasta su calibración con el kernel y el corpus completo. El corpus semilla tiene 20 fixtures, 14 oráculos matemáticos y 6 verificaciones contractuales; no se ha ejecutado JTS ni código productivo.

**Dictamen:** diseño contractual de los seis puntos resuelto; BIM-3 sigue NO INICIADA. La siguiente actividad, cuando se autorice implementación, comienza por P1 (schema nativo v2 y migración), no por el kernel geométrico. Esta revisión se detiene antes de crear código, tests Kotlin o rama de implementación.

# Revisión crítica de la persistencia nativa BIM y correcciones de contrato

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** revisión técnica documental de `main` y de las propuestas paramétricas (2026-12-23). No modifica D3 ni autoriza código.

## 1. Hechos verificados

- D3 aprueba un formato BIM propio desde cero, sin migración/carga legacy, identificación/versionado, persistencia offline atómica con backup/integridad, persistencia de objetos paramétricos/parámetros/relaciones/versiones y geometría derivada reconstruible.
- El codec `BimNativeCodec` actual es `laserplan-bim` v1, JSON estricto con SHA-256, claves exactas, categorías tipadas y rechazo de versión/formato desconocidos.
- El payload v1 persiste niveles, nodos, muros, huecos, espacios, documentación y dibujo. No persiste definiciones D7, instancias D7, tipos genéricos, restricciones persistentes ni resultados geométricos.
- Las relaciones actuales se codifican dentro de sus entidades: `BimNode.levelId`, `BimWall.startNodeId/endNodeId/levelId`, `BimOpening.hostWallId`, `BimSpace.levelId/boundaryNodeIds/boundaryWallIds`.
- D7 define `ComponentInstance` con `definitionId`, versión/hash, placement, overrides locales y `hostRelations`; `ComponentDefinition.partSlots` expresa composición DAG. El modelo arquitectónico no define un objeto `ComponentType` independiente.
- El formato v1 debe permanecer intacto. La futura migración se refiere solo a evolución de `laserplan-bim`, no a `laserplan-plan`.

## 2. Hallazgo: no duplicar relaciones nativas

La propuesta inicial de organización lógica listaba `nativeObjects` y una colección genérica `relations`. Esto podría duplicar relaciones que ya forman parte del contrato de cada objeto y crear dos fuentes de verdad.

**Corrección recomendada:**
- Las relaciones estructurales de categorías nativas permanecen embebidas en los DTO tipados que las poseen.
- Las relaciones D7 permanecen en sus propietarios semánticos: `ComponentDefinition.partSlots` y `ComponentInstance.hostRelations`; el `Opening` conserva su `hostWallId` canónico.
- Solo se añade un registro tipado de relación cuando aparezca una relación nueva que no pueda representarse naturalmente en los objetos propietarios, con regla explícita de autoridad, cardinalidad y ciclo de vida.
- No se crea un grafo universal ni se serializan duplicados inversos.

## 3. Hallazgo: no inventar un metamodelo de tipos

La propuesta inicial incluía una sección conceptual `types`, pero D7 v1 define definiciones versionadas, parámetros, instancias y overrides; no establece una entidad `ComponentType` independiente.

**Corrección recomendada:** retirar `types` como contenedor obligatorio. El contrato paramétrico general admite tipos reutilizables cuando una categoría los necesite, pero D7 v1 no define una entidad `ComponentType` independiente. Si una categoría futura requiere tipos, se diseñarán como datos tipados/versionados y se incorporarán de forma explícita; no crear un contenedor universal vacío por anticipación.

## 4. Hallazgo: restricciones persistentes no son una capacidad ya implementada

Orto/Polar de BIM-2.1 son restricciones de entrada temporales. No son restricciones persistentes del modelo. El esquema puede reservar capacidades mediante versionado/feature flags, pero no debe incluir una colección genérica de restricciones ni inventar su semántica antes de cerrar su contrato.

## 5. Organización lógica revisada recomendada

Sin fijar JSON ni DTOs, el contenido futuro debe separarse por autoridad:

1. **Header:** formato, versión de contenedor/esquema, documento/revisión, unidades/convenios, digest y capacidades requeridas.
2. **Native model:** colecciones tipadas nativas y parámetros fuente embebidos; relaciones nativas en sus campos propietarios.
3. **D7 definitions:** definiciones inmutables versionadas con parámetros/AST/partSlots y cierre transitivo verificable.
4. **D7 instances:** instancias raíz, overrides LOCAL, placement y hostRelations tipadas. Las piezas no se persisten como instancias hijas en v1.
5. **Future optional capabilities:** relaciones adicionales o restricciones solo cuando tengan contrato aprobado y versión/feature requerida. No son colecciones obligatorias vacías.
6. **Extensions:** namespace/versionado y clasificación crítica/opcional; solo se ignoran extensiones declaradas seguras de ignorar.

La geometría constructiva derivada no se incluye como fuente semántica. Las cachés, si alguna vez se serializan por rendimiento, deben ser descartables, versionadas y no alterar el resultado reconstruido.

## 6. Migración nativa v1 a futuro esquema

El codec v1 debe conservarse como lector validado. La conversión futura debe:
- ser una operación explícita y separada de abrir/leer;
- validar digest y estructura v1 antes de convertir;
- conservar IDs, parámetros, relaciones y orden semántico requerido;
- añadir solo campos que tengan default aprobado; no inventar parámetros, restricciones o definiciones;
- generar el documento destino en memoria, validar todas las invariantes y reconstrucciones obligatorias;
- escribir mediante el store atómico existente con backup recuperable;
- no sobrescribir ni borrar el original si cualquier paso falla;
- producir reporte de conversión y versión origen/destino;
- ser determinista e idempotente sobre la misma entrada y versión de migrador.

No permitir escritura degradada a v1 desde una versión futura. No convertir una apertura de documento en migración silenciosa. La migración legacy continúa excluida por D3.

## 7. Canonicalización e integridad

La implementación actual ordena colecciones por ID y serializa JSON determinista antes del digest. Para el formato futuro deben especificarse además:
- orden de todas las colecciones y subcolecciones, incluidas definiciones/partSlots;
- representación canónica de números finitos y cero negativo;
- distinción entre campo ausente, null y variante UNSET;
- normalización/validación de IDs y enums;
- hash por definición y cierre transitivo D7, independiente del digest de documento;
- qué campos semánticos entran en digest y cuáles son metadatos externos;
- límites defensivos de tamaño, profundidad, número de entidades y complejidad antes de reservar recursos.

No cambiar el algoritmo v1 ni su canonicalización retroactivamente.

## 8. Riesgos a cerrar antes de implementar

- El esquema futuro aún no define si las definiciones D7 se embeben una vez por proyecto o se repiten por instancia; debe evitar duplicación y resolver referencias/hash de cierre transitivo.
- Falta definir portabilidad cuando una definición se comparte entre proyectos y biblioteca local; el documento debe poder abrir offline aunque la biblioteca externa desaparezca.
- La política de migración (explícita/confirmada frente a upgrade al guardar) está pendiente; se recomienda explícita.
- La política de extensiones desconocidas debe distinguir datos críticos de opcionales sin ignorar semántica requerida.
- Debe definirse cómo se informa una migración parcial sin alterar el original.
- Los límites de tamaño/profundidad deben medirse con fixtures realistas, no inventarse.

## 9. Dictamen

La dirección de persistencia es válida, pero el esquema conceptual inicial necesita las correcciones anteriores antes de aprobarse: eliminar el contenedor genérico obligatorio `relations`, no imponer un contenedor `types` universal y aplazar `constraints` hasta disponer de semántica persistente aprobada. Mantener el formato v1 sin cambios. No implementar ni fijar número de versión futura todavía.

## Addendum — alcance de tipos reutilizables

El contrato paramétrico general admite el concepto de tipo cuando una categoría lo necesite. La corrección no prohíbe esa capacidad: evita imponer un contenedor `types` universal o afirmar que D7 v1 ya define una entidad `ComponentType`. Si se incorpora una categoría con tipos reutilizables, su persistencia será tipada/versionada y se decidirá explícitamente.

## Addendum — dependencia respecto a BIM-3

El codec v1 ya persiste los campos fuente y relaciones de las categorías nativas actuales. El kernel BIM-3, según D11, puede derivar geometría sin persistir sólidos ni cambiar el estado semántico. Por tanto, la migración de formato no es requisito previo de BIM-3 salvo que se introduzcan nuevos campos fuente persistentes. La ampliación para definiciones/instancias D7 sí debe estar cerrada antes de BIM-6.

## Addendum — metadatos de origen numérico G0.1

La auditoría `BIM_NUMERIC_PROVENANCE_AUDIT.md` detecta que el codec v1 conserva el valor numérico `Double`, pero no los metadatos de valor/representación de origen cuando sean necesarios, resolución ni procedencia. Si se decide persistir esos metadatos, la evolución del formato será necesaria antes de introducirlos; la migración v1 debe asignar origen desconocido, nunca inventar metadatos. Este punto es distinto de persistir geometría derivada.

## Resolución de prerrequisito G0.1

La revisión inicial indicaba que el formato v2 no era prerrequisito automático para BIM-3 si no se añadían campos. La auditoría consolidada de G0.1 confirma que sí deben persistirse metadatos de origen numérico cuando existan. Se establece por ello la evolución nativa v1→v2 como P1 obligatorio antes de BIM-3. No se añade `relations` genérico ni se duplican valores fuente; se añade solo procedencia numérica tipada. Véase `BIM_3_CONTRACTS_RESOLVED.md` §7.3.


## Resolución de implementación P1 — 2026-12-23

PR #8 materializa el esquema v2 y resuelve la política pendiente de migración como operación explícita:

- Header conserva formato/versionado/digest; v2 añade únicamente `parameterProvenance` al payload semántico.
- Cada registro usa clave compuesta `elementId + parameterId` y campos tipados. No duplica el Double efectivo ni crea contenedores genéricos de parámetros/relaciones/restricciones.
- Se preserva el lector v1; lectura y apertura son de solo lectura. El guardado de un archivo v1 exige migración confirmada.
- La migración pura crea metadatos `MIGRATED_UNKNOWN` y la migración del archivo conserva backup original antes del rename atómico.
- Cambios de valor invalidan procedencia en la transacción; Undo/Redo recupera la procedencia asociada al valor restaurado.

La aceptación de código queda condicionada al CI y revisión de PR #8. Este addendum sustituye las notas anteriores que dejaban sin resolver el número de versión y la política de migración; no altera el esquema v1 ni habilita migración legacy.


## Estado final P1 — 2026-12-24

La política de migración y el contrato G0.1 quedaron implementados en PR #8, integrada en `main` mediante squash `abadd813480dfea91e07825f1e7efc507b80b7b9`. CI #242 validó el SHA de código `d0ac4cfadf9dc3f99e5265fb88ff82d8ad39d38d`: 558 pruebas de geometría, cero fallos/errores/omitidas, tests Android, lint y APK correctos. La captura manual de decimales originales para espesor y altura está conectada al ViewModel/UI y cubierta por tests; no se atribuye procedencia manual a campos no editados. CI post-merge #244 sigue en curso al redactar esta nota.

La evolución v1→v2 es P1 cerrada. No debe interpretarse como requisito cumplido para el kernel P2: el kernel constructivo 3D sigue pendiente y no está implementado.

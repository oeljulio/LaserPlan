# Auditoría transversal del principio paramétrico — LaserPlan

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Fecha:** 2026-12-23  
**Base auditada:** main en 77dbb67a68053baeb848ac643761f30565d477a8 (tras BIM-2.1 y PR #7).  
**Alcance:** lectura de código y documentación de BIM-0, BIM-1, BIM-2 y BIM-2.1; contraste con D1, D3, D7, D10 y D11.  
**Cambios de esta revisión:** solo documentación. No se modifican código, pruebas, Gradle, dependencias, módulos, workflows, ramas ni APK. No se ejecutan compilaciones ni Actions.

## 1. Conclusión ejecutiva

El principio paramétrico no exige rehacer BIM-0, BIM-1, BIM-2 ni BIM-2.1, pero sí revela una brecha arquitectónica que debe resolverse antes de ampliar el kernel constructivo.

La base ya contiene objetos semánticos con propiedades tipadas, referencias estables, relaciones anfitrión-elemento y geometría derivada. Es una parametría nativa, específica y limitada. Todavía no existe un modelo general de parámetros, tipos reutilizables, definiciones, dependencias, restricciones persistentes ni evaluación paramétrica declarativa.

La distinción fundamental para LaserPlan será:

1. **Objeto BIM nativo:** cada categoría constructiva (muro, hueco, espacio, losa, pilar, cubierta, escalera, etc.) es un objeto semántico de primera clase, con identidad, propiedades/parámetros tipados, relaciones y reglas propias. Su geometría se deriva de ese estado.
2. **Componente paramétrico reutilizable (D7):** definición configurable por el usuario que compone piezas declarativas y puede interactuar con elementos nativos solo mediante las capacidades autorizadas. No sustituye ni duplica objetos nativos como Wall u Opening.
3. **Geometría derivada:** huellas, perfiles, sólidos, símbolos y representaciones calculadas. No es la identidad ni una segunda fuente de verdad.

Por tanto, no todo objeto debe ser una instancia de una familia personalizada, pero prácticamente todo elemento semántico BIM debe tener un contrato paramétrico adecuado a su categoría. Las primitivas gráficas y anotaciones documentales siguen siendo una categoría separada y no tienen por qué convertirse en objetos constructivos 3D.

## 2. Hechos verificados en el código

### 2.1 BIM-0 — contratos geométricos

BIM-0 estableció contratos de precisión, robustez, tolerancias, topología, atribución de resultados y separación entre modelo, geometría, persistencia y representación. Su evidencia geométrica es experimental/test-only; no implementó un kernel paramétrico productivo.

**Evaluación:** compatible. No se identifica una razón para reabrir BIM-0. Sus contratos deben aplicarse a las operaciones que calculen geometría derivada de objetos paramétricos.

### 2.2 BIM-1 — modelo y comandos

En geometry/.../bim/BimModel.kt, el documento contiene clases tipadas e identificadas para BimLevel, BimNode, BimWall, BimOpening, BimSpace, anotaciones y primitivas gráficas.

Ya existen comportamientos paramétricos concretos:

- BimWall: eje por referencias a nodos; baseOffsetMm, thicknessMm y heightMm; longitud, base Z y huella derivadas.
- BimOpening: anfitrión por hostWallId, posición longitudinal, ancho, altura y alféizar relativo a la base del muro.
- BimSpace: límites mediante IDs de nodos/muros; contorno y área derivados; extensión vertical LevelHeight o Unconnected.
- BimLevel: elevación y altura opcional que puede alimentar derivaciones.

Esto es positivo: la geometría no es completamente libre ni anónima. Sin embargo, las propiedades están codificadas como campos específicos de cada clase. No se encontraron contratos generales de definición/familia, tipo, instancia configurable, catálogo de parámetros, expresiones, grafo de dependencias, conectores genéricos ni solucionador de restricciones persistentes.

En geometry/.../bim/BimCommands.kt, los comandos son operaciones tipadas Put/Remove por entidad y lotes. El procesador valida el documento candidato completo y produce BimChangeSet, Undo/Redo y revisión compensatoria. Es una frontera transaccional reutilizable, pero todavía no calcula ni registra un plan general de dependencias paramétricas.

**Evaluación:** base sólida que se conserva; ampliación arquitectónica necesaria. BIM-1 es el principal punto de integración conceptual, no una fase que deba rehacerse.

### 2.3 BIM-1 — persistencia nativa

BimNativeCodec declara SCHEMA_VERSION = 1 y serializa las colecciones actuales: niveles, nodos, muros, huecos, espacios, documentación y dibujo. No serializa definiciones, tipos, instancias de componentes, parámetros genéricos, reglas, relaciones de componentes, hashes de definiciones ni el cierre transitivo de sus piezas.

El codec rechaza versiones no soportadas. El almacenamiento atómico, backup y recuperación son una base valiosa, pero el esquema nativo v1 no satisface todavía el alcance persistente aprobado por D3 para el futuro modelo paramétrico.

Esto no invalida el cierre BIM-1: el formato representa el alcance implementado de esa fase. Antes de introducir los nuevos datos habrá que diseñar evolución explícita del formato nativo (por ejemplo, v2), con lectura/migración controlada de documentos nativos v1 y pruebas de recuperación. Esto es distinto de importar el formato legacy laserplan-plan, cuya migración dentro del formato BIM nativo sigue excluida por D3.

**Evaluación:** ampliación obligatoria de esquema/codec antes de depender de definiciones paramétricas persistentes; preservar el comportamiento fail-closed y la seguridad del guardado existente.

### 2.4 BIM-2 — sesión y editor

BimDocumentSession posee historial y escritor serializado; el editor trabaja sobre el mismo BimDocument. Las mutaciones se envían como comandos y las proyecciones se regeneran por revisión. No existe un modelo 2D editable paralelo.

El editor permite editar longitud, espesor y altura de muro mediante BimWallEditorCommands.updateProperties. Es una edición de parámetros nativos concretos, pero el panel está ligado a esos tres campos y no inspecciona una definición de parámetros dinámica ni relaciones/dependencias generales.

**Evaluación:** compatible y reutilizable. El editor necesitará evolucionar a inspector contextual de propiedades/parámetros y herramientas semánticas, sin convertirse en propietario de reglas ni geometría.

### 2.5 BIM-2.1 — captura y restricciones

BimSnapEngine, BimAngularConstraint y la UI resuelven Snap, Orto, Polar, rejilla y entrada de longitud. Los candidatos y ajustes son temporales; no se persisten como restricciones del documento ni constituyen un solucionador paramétrico.

La corrección móvil PR #7 modifica la presentación/gestión de viewport y la edición de propiedades, no el modelo paramétrico.

**Evaluación:** compatible. No reabrir BIM-2.1. Distinguir siempre restricciones temporales de construcción de restricciones persistentes entre objetos.

## 3. Contraste con decisiones aprobadas

- **Principio transversal de objetos paramétricos:** ya figura en la arquitectura aprobada. Esta auditoría concreta que afecta a todas las categorías BIM nativas, no solo a componentes personalizados.
- **D3 — persistencia:** aprobado persistir objetos paramétricos, parámetros, relaciones y versiones; geometría derivada reconstruible. El esquema actual v1 aún no contiene el futuro sistema.
- **D7 — componentes paramétricos:** aprobada en su alcance arquitectónico. La v1 limita capacidades a HOST_ATTACH y HOST_OPENING; composición declarativa jerárquica mediante DAG de piezas; piezas sin capacidad de anfitrión; sin scripts ni mutación topológica directa. Los límites 4/32/128 siguen siendo propuestas pendientes de validación. D7 no convierte cada muro o hueco nativo en una familia de usuario ni autoriza capacidades adicionales.
- **D10 — sesión y vistas:** modelo único, comandos comunes, vistas derivadas y transacciones. Es coherente con la evaluación paramétrica centralizada.
- **D11 — geometría constructiva:** muros, huecos, espacios, losas, pilares, cubiertas y escaleras deben tratarse como objetos BIM con parámetros/reglas propios y geometría derivada; el alcance de implementación sigue distribuido por fases.

## 4. Matriz de impacto por fase

| Fase | Resultado de auditoría | Acción |
|---|---|---|
| BIM-0 | Contratos geométricos reutilizables; no kernel paramétrico | Conservar; aplicar contratos a derivaciones futuras |
| BIM-1 | Objetos nativos tipados y relaciones básicas; falta abstracción paramétrica transversal y persistencia de definiciones | Conservar; diseñar ampliación del modelo y esquema nativo |
| BIM-2 | Documento único, sesión y comandos reutilizables; inspector ligado a muro | Conservar; evolucionar interfaz después de estabilizar contratos |
| BIM-2.1 | Restricciones de interacción temporales, no persistentes | Conservar; no confundir con solucionador paramétrico |
| BIM-3 | No iniciada | Diseñar kernel constructivo sobre objetos nativos paramétricos; no empezar como generador de sólidos anónimos |
| BIM-4 | No iniciada | Renderizar geometría derivada y conservar selección por ID BIM |
| BIM-5 | Futuras categorías nativas adicionales | Incorporar parámetros, relaciones y reglas por categoría desde su diseño |
| BIM-6 | Componentes declarativos D7 | Implementar definiciones, tipos, composición, anfitriones autorizados y evaluador acotado |
| BIM-7 | Documentación, cantidades, medición y entregables | Consumir propiedades/derivaciones; no crear fuentes de verdad paralelas |

## 5. Qué se conserva y qué debe ampliarse

**Se conserva sin reescritura:**
- IDs semánticos y snapshots inmutables del documento.
- Referencias explícitas de nodos, anfitriones y límites de espacios.
- Validación completa antes de publicar.
- Comandos, lotes, ChangeSet, Undo/Redo y revisiones.
- Derivaciones identificadas por documento/revisión.
- Persistencia local, codec estricto, digest, escritura atómica y recuperación.
- Geometría JVM independiente de Android, mm internos y JTS encapsulado.

**Debe diseñarse antes de depender de ello:**
- Contrato común de objeto BIM paramétrico: identidad, categoría, propiedades tipadas, relaciones, estado/validez y versión.
- Distinción entre parámetros fuente editables, parámetros derivados de solo lectura y cantidades geométricas calculadas.
- Dependencias explícitas y deterministas; invalidación/recomputación de derivaciones; detección de ciclos cuando existan fórmulas.
- Restricciones persistentes, reglas por categoría y estrategia de resolución/conflictos.
- Contratos de modificación semántica y ChangeSet que expresen el impacto sobre objetos dependientes.
- Persistencia de definiciones, tipos, instancias, overrides, relaciones, versiones y hashes, con migración nativa segura.
- Inspector de parámetros y editor de definiciones desacoplados del núcleo.
- Pruebas de determinismo, rollback, identidad, migración, ciclos, dependencias y regeneración de geometría.

No se recomienda introducir ahora una superclase genérica que fuerce a todas las entidades a tener el mismo esquema, ni convertir parámetros específicos de dominio en un diccionario de valores sin tipos. La abstracción debe conservar invariantes tipadas por categoría y compartir solo los contratos realmente comunes.

## 6. Secuencia propuesta para decidir continuidad

1. **Cerrar el modelo conceptual transversal** de objetos nativos paramétricos y su relación con D7. Especificar fuente de verdad, parámetros tipados, dependencias, reglas, restricciones, geometría derivada, transacciones y versionado.
2. **Auditar y diseñar la evolución del formato nativo** desde v1 para soportar el modelo aprobado por D3, sin mezclarlo con importación legacy.
3. **Revisar el diseño técnico BIM-3** para que muros, huecos y espacios nazcan como objetos paramétricos nativos; cerrar a la vez los contratos geométricos/topológicos exigidos por D11/BIM-0.
4. **Mantener D7/BIM-6 como sistema de componentes reutilizables**, sin forzar su implementación dentro de BIM-3.
5. Posponer la refactorización de UI hasta que los contratos del núcleo estén estables; después convertir el panel de muro en inspector genérico/contextual.

Esta secuencia es una propuesta para revisión del usuario, no una aprobación de nuevas fases ni autorización para implementar código.

## 7. Dictamen

**No reabrir BIM-0, BIM-1, BIM-2 ni BIM-2.1.** Sus cierres siguen siendo válidos para sus alcances. BIM-1 requiere una ampliación planificada del modelo y del formato nativo; no se ha demostrado una incompatibilidad que justifique reconstruirlo.

**No iniciar aún código de BIM-3.** Primero acordar el contrato paramétrico transversal y su impacto en persistencia. Con esos contratos definidos se podrá decidir si el siguiente trabajo es una especificación transversal previa, una extensión técnica de BIM-1 o el diseño de BIM-3 integrado con esa arquitectura.

La auditoría es estática y documental sobre main; no ejecuta pruebas ni certifica comportamientos adicionales a los ya acreditados por CI #214 y la aceptación física comunicada por el usuario.

## Addendum — especificación técnica posterior a la auditoría (2026-12-23)

La secuencia propuesta en la auditoría se desarrolló en tres documentos:

1. `BIM_PARAMETRIC_OBJECT_CONTRACT.md`: contrato conceptual/técnico para objetos nativos, parámetros, relaciones, restricciones, evaluación, transacciones e identidad.
2. `BIM_NATIVE_FORMAT_EVOLUTION.md`: diseño de persistencia paramétrica y migración nativa desde v1. La versión futura (v2) es solo una opción, no una decisión aprobada.
3. `BIM_3_PARAMETRIC_DESIGN.md`: adaptación de BIM-3 al modelo paramétrico, limitada a muros verticales, huecos y espacios.

Estos documentos concretan propuestas para revisión y no constituyen aprobación automática de DTOs, DSL, solver, esquema, migración ni código. BIM-0/1/2/2.1 siguen cerradas; BIM-3 sigue NO INICIADA. D7 sigue siendo un sistema separado de componentes personalizados declarativos.

## Resultado de la inspección directa del código

La auditoría se contrastó con `BimModel.kt`, `BimCommands.kt`, `BimAngularConstraint.kt`, `BimNativeCodec.kt` y `BimDocumentSession.kt`. El detalle verificable y las recomendaciones R1–R9 se encuentran en `BIM_PARAMETRIC_TECHNICAL_DECISIONS.md`. Este contraste precisa que el `ChangeSet` actual no contiene dependencias derivadas ni IDs de parámetros; el codec v1 conserva entidades nativas tipadas; las restricciones Orto/Polar son temporales y no persistentes. No se halló un evaluador paramétrico general ni DSL/solver.

## Addendum — auditoría de publicación y dependencias de fase

La revisión posterior de `BimCommandProcessor`, `BimCommandHistory`, `BimDocumentSession` y `BimNativeCodec` se documenta en `BIM_TRANSACTION_DERIVATION_CONTRACT.md` y `BIM_NATIVE_FORMAT_REVIEW.md`. BIM-3 necesita publicación atómica documento+derivaciones obligatorias; la migración del formato no es bloqueo si se conserva v1 sin nuevos campos semánticos. D7/BIM-6 sí requiere persistencia versionada de definiciones e instancias. El corpus BIM-3 y las consultas espaciales D11 están enumerados en `BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`.

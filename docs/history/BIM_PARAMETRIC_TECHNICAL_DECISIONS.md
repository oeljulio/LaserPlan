# Registro de decisiones técnicas — sistema paramétrico LaserPlan

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** recomendaciones técnicas resultantes de la auditoría directa del código en `main` (2026-12-23). No son nuevas decisiones arquitectónicas aprobadas ni autorización de implementación. Desarrollan D1, D3, D7, D10 y D11 sin modificarlas.

## 1. Evidencia del código actual

La revisión de `geometry` y la sesión Android confirma:

| Área | Implementación real en main | Consecuencia |
|---|---|---|
| Modelo | `BimDocument` inmutable con colecciones tipadas de niveles, nodos, muros, huecos, espacios, documentación y dibujo. | Base válida; conservar entidades tipadas. |
| Muro | `BimWall` contiene IDs de extremos/nivel y valores fuente `baseOffsetMm`, `thicknessMm`, `heightMm`; longitud, base Z y huella se derivan. | Ya es objeto nativo con parámetros específicos, pero sin descriptor general ni tipos reutilizables. |
| Hueco | `BimOpening` contiene anfitrión, tipo, offset, ancho, alféizar y altura. | Relación anfitrión explícita en el tipo nativo; no duplicarla en una tabla genérica. |
| Espacio | `BimSpace` contiene límites por IDs y extensión vertical; contorno/área son derivados. | Relación de límites tipada, no grafo genérico persistido. |
| Comandos | `BimCommand` tiene operaciones Put/Remove por entidad y Batch; valida candidato completo. | No existe todavía comando de parámetro ni evaluación de dependencias. |
| ChangeSet | Registra revisiones, comando directo/inverso y `changedElementIds`. | No identifica propiedades, dependencias derivadas, relaciones afectadas ni invalidaciones geométricas. |
| Restricciones | `BimAngularConstraint` implementa Orto/Polar como proyección temporal de entrada. | No son restricciones persistentes ni solver paramétrico. |
| Persistencia | `BimNativeCodec.SCHEMA_VERSION = 1`; persiste campos tipados de entidades actuales con JSON determinista y SHA-256. | No contiene metamodelo, definiciones D7, tipos genéricos, parámetros dinámicos ni restricciones persistentes. |
| Sesión | `BimDocumentSession` posee historial y escritor FIFO para persistencia local. | Se puede extender manteniendo una sola autoridad transaccional. |

La auditoría no encontró evidencia de un evaluador paramétrico general, grafo de dependencias persistente, motor de restricciones, DSL de fórmulas o editor de definiciones D7 implementados. Los contratos actuales BIM-1/2 siguen siendo válidos para su alcance.

## 2. Recomendaciones de diseño

### R1 — Conservar el tipado nativo por categoría

No convertir `BimWall`, `BimOpening`, `BimSpace` ni futuras entidades nativas en mapas genéricos `String → Any`. Cada categoría mantiene sus campos, invariantes y comandos tipados. El contrato común debe describir capacidades compartidas (identidad, esquema, parámetros, dependencias, relaciones y diagnóstico), no imponer una superclase rígida ni borrar la semántica de dominio.

### R2 — Separar metadatos de parámetros y valores

Los metadatos describen ID estable, tipo dimensional, unidad, ámbito tipo/instancia, rol editable/calculado/readonly, dominio, precisión y presentación. Los valores nativos siguen viviendo en campos tipados de sus entidades; no duplicar el mismo valor en un registro paralelo.

Los valores dinámicos de D7 sí requieren una representación discriminada y tipada, con referencias a objetos mediante IDs tipados, nunca texto libre. Los valores derivados no son fuente persistente; una caché derivada solo es admisible como dato descartable y versionado.

### R3 — Dos vías de evaluación, no un solver universal

- **Nativos:** derivaciones y validadores específicos por categoría, deterministas y escritos en Kotlin/JVM. Ejemplos: longitud de muro desde nodos, Z base desde nivel/desfase, hueco desde su anfitrión, contorno de espacio desde límites.
- **D7:** evaluador de reglas declarativas acotadas conforme a D7. No ejecutar código de usuario. La composición y dependencias deben ser acíclicas y producir diagnósticos estables.

No introducir un solucionador universal de restricciones geométricas en el primer incremento. Las restricciones nativas iniciales se implementan como invariantes y operaciones explícitas. Un futuro solver requiere dominio, grados de libertad, precedencia, conflicto y aceptación propios; no debe inferir qué parámetro cambiar.

### R4 — Dependencias derivadas y orden determinista

Construir dependencias explícitas entre parámetros/objetos y resultados derivados. Evaluar el cierre afectado en orden topológico estable. Rechazar ciclos con el camino del ciclo en el diagnóstico. El primer incremento puede calcular dependencias desde relaciones tipadas existentes; no necesita persistir un grafo redundante si es reconstruible de forma determinista.

### R5 — Relaciones nativas sin duplicación

Las relaciones ya expresadas por campos tipados (`startNodeId`, `endNodeId`, `levelId`, `hostWallId`, límites de espacio) siguen siendo autoritativas. No duplicarlas en una colección genérica `relations`. Una colección de relaciones tipadas separada solo se añade para relaciones nuevas que no estén representadas naturalmente por la categoría; debe definir identidad, cardinalidad, ciclo, eliminación y migración.

### R6 — ChangeSet ampliado

Evolucionar el ChangeSet para distinguir:
- cambios fuente directos (objeto y parámetro);
- dependencias reevaluadas;
- relaciones afectadas;
- geometría/derivaciones invalidadas;
- subentidades topológicas creadas/eliminadas y correspondencias de identidad;
- diagnósticos.

Mantener comandos forward/inverse y revisiones compensatorias. Undo/Redo restaura estado semántico y vuelve a derivar; no persiste cachés como verdad.

### R7 — Contrato de publicación atómica

Una edición paramétrica se evalúa sobre candidato aislado. Solo se confirma si pasan validación de parámetros, relaciones, dependencias, restricciones aplicables y geometría constructiva afectada. Si falla cualquier etapa, no cambian documento, revisión, historial ni resultados derivados publicados. La geometría derivada debe estar disponible/coherente para la nueva revisión antes de exponerla como válida, aunque permanezca fuera del archivo persistido.

### R8 — D7 conserva sus límites aprobados

D7 no es el esquema obligatorio de todos los objetos nativos. Para componentes personalizados se respeta su decisión específica: composición declarativa jerárquica como DAG de piezas; definición/versionado y embebido transitivo; instancia raíz con relación de anfitrión; las piezas no actúan como anfitriones; capacidades de anfitrión cerradas a `HOST_ATTACH`/`HOST_OPENING`; no se añaden instancias hijas en v1. No ampliar estas capacidades ni convertir las propuestas de límites 4/32/128 en requisitos aprobados sin evidencia y decisión.

### R9 — Persistencia: evolución nativa, no migración legacy

D3 exige que parámetros, relaciones y versiones sean datos persistentes. El codec v1 actual no contiene el metamodelo general; una futura versión del formato nativo debe incorporarlo sin reinterpretar v1. Conservar lector v1 y diseñar conversión nativa controlada desde `laserplan-bim` v1. Esto **no** es migración del formato legacy `laserplan-plan`, que D3 excluye. No fijar todavía el número de versión ni el JSON final.

## 3. Secuencia recomendada de entregables

1. **P0 — contrato común y matriz de parámetros nativos:** especificar metadatos, IDs, roles, dimensiones y campos de Wall/Opening/Space/Level; demostrar que no hay duplicidad.
2. **P1 — evaluación nativa mínima:** derivaciones por categoría, grafo de invalidación reconstruible, orden determinista, diagnósticos y ChangeSet ampliado. Sin DSL universal ni solver.
3. **P2 — persistencia nativa evolucionada:** versión de formato, codecs versionados, migración explícita desde v1, preservación de IDs y recuperación atómica.
4. **P3 — kernel constructivo BIM-3:** perfiles, bandas Z, uniones, terminaciones y huecos usando los contratos anteriores; primer alcance muros verticales, huecos y espacios.
5. **P4 — D7 por entregable independiente:** definición visual, tipos, instancias, composición DAG, evaluador acotado y capacidades aprobadas; no bloquea la geometría nativa salvo que una capacidad dependa realmente de D7.

P0–P2 son diseño y contratos previos. La decisión de si se implementan como una subfase de preparación o como incremento inicial de BIM-3 debe quedar explícita en el roadmap, sin ampliar silenciosamente el alcance D11.

## 4. Puertas de aceptación

- Mapeo completo de parámetros fuente/derivados de Level, Wall, Opening y Space.
- Ningún valor duplicado entre entidad nativa y metamodelo.
- Cambio de nodo/muro/nivel identifica dependencias y derivados afectados.
- Ciclos, referencias huérfanas y conflictos producen diagnósticos estables.
- Fallo paramétrico/geometría revierte candidato, revisión, historial y resultados publicados.
- Undo/Redo preserva IDs y reconstruye resultados derivados.
- Round-trip y migración nativa v1 deterministas, con copia original intacta ante fallo.
- Documentos v1 pueden abrirse y consultarse sin modificación automática.
- D7 cumple sus límites aprobados; no hay código ejecutable del usuario.
- Todas las pruebas se ejecutan en JVM/offline y no añaden módulos/dependencias sin justificación.

## 5. Estado

Esta revisión es una recomendación técnica derivada del código actual. No modifica D1–D11, no cambia `laserplan-bim` v1, no inicia BIM-3 y no autoriza código. La revisión técnica se dirige desde el agente principal y se contrasta con código, contratos, pruebas automatizadas y resultados reales de GitHub Actions. No se contempla delegación a Nemotron ni a un modelo revisor externo.

## Documentos de detalle posteriores

- `BIM_NATIVE_PARAMETER_MATRIX.md` desarrolla la matriz de parámetros por categoría, el mapa de dependencias y el algoritmo de evaluación incremental/ChangeSet. Debe leerse junto con las recomendaciones R1–R9.
- `BIM_D7_NATIVE_INTEGRATION.md` concreta la frontera de D7 y sus capacidades v1 sin ampliar D7 ni mezclar su DSL con los objetos nativos.

## Roadmap y puertas de aceptación

La secuencia recomendada, los criterios de cierre P0–P3 y el corpus de pruebas están en `BIM_PARAMETRIC_ROADMAP.md`. La matriz de parámetros nativos se encuentra en `BIM_NATIVE_PARAMETER_MATRIX.md`; la frontera D7 en `BIM_D7_NATIVE_INTEGRATION.md`.

## Contratos de publicación, formato y geometría

La auditoría del `BimCommandProcessor`/`BimCommandHistory`/`BimDocumentSession` y el contrato de publicación agregada están en `BIM_TRANSACTION_DERIVATION_CONTRACT.md`. Las correcciones del esquema conceptual y el calendario condicional de migración se registran en `BIM_NATIVE_FORMAT_REVIEW.md`. El corpus requerido, incluidos picking/snapping/proyecciones de D11, está en `BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`.

## Resolución posterior G0.1 — procedencia numérica

La recomendación de mantener procedencia solo para futuras importaciones/BLE se ajusta al texto vinculante de `BIM_0_CLOSEOUT.md` §2.3: el valor decimal de origen, la resolución declarada y la procedencia se conservan cuando existan. La evolución nativa v1→v2 es prerrequisito P1 obligatorio para BIM-3. Los campos fuente nativos siguen siendo autoridad; el registro adicional contiene solo metadatos de origen tipados y no duplica el valor del modelo. Véase `BIM_3_CONTRACTS_RESOLVED.md` §7.3.

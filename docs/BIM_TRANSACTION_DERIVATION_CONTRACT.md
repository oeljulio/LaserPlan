# Contrato de transacción entre documento BIM y geometría derivada

**Estado:** propuesta técnica de cierre, alineada con G0.4. No modifica D1–D11 ni autoriza implementación.

## 1. Hallazgo de auditoría

En `main` se verificó:

- `BimCommandProcessor.execute` construye un candidato, valida el documento completo y devuelve un nuevo `BimDocument`.
- `BimChangeSet` contiene revisión origen/destino, comando directo/inverso y `changedElementIds`; no contiene dependencias ni invalidaciones.
- `BimCommandHistory.execute/undo/redo` actualiza su snapshot y pilas al terminar el procesador de comandos.
- `BimDocumentSession.dispatch/undo/redo` delega directamente al historial.
- `BimDocumentSession.saveAsync` encola snapshots semánticos en un escritor FIFO; la persistencia no incluye geometría derivada.
- No existe kernel constructivo productivo ni agregado publicado que agrupe documento y derivaciones.

El flujo actual es correcto para el alcance BIM-1/2, pero no basta para el requisito BIM-3 de publicar una revisión semántica y las derivaciones obligatorias como un único estado coherente.

## 2. Dos atomicidades diferentes

No confundir:

1. **Atomicidad de publicación en memoria:** el documento, el ChangeSet/historial y las derivaciones obligatorias visibles pertenecen a la misma revisión. Si la preparación o validación falla, nada de esa revisión se publica.
2. **Atomicidad de persistencia en disco:** el documento semántico se escribe mediante el store atómico y backup ya existente. La geometría derivada no se persiste como fuente de verdad; se reconstruye.

La escritura de disco puede seguir siendo asíncrona después de una publicación en memoria correcta. Un fallo de guardado deja la revisión en memoria como no guardada/dirty y conserva el último archivo válido; no debe fingir durabilidad ni corromper el archivo. La política exacta de UX/recuperación se mantiene dentro de D3.

## 3. Agregado de publicación

Propuesta conceptual, sin fijar todavía nombres de clases:

`PublishedBimState` inmutable:
- `document`: snapshot semántico `BimDocument`;
- `revision`: debe coincidir con `document.revision`;
- `derivations`: resultados por tipo/alcance con revisión de origen, versión de reglas/algoritmo, finalidad, validez y diagnósticos;
- `changeSet`: cambio que produjo esta revisión, si existe;
- `historyState`: disponibilidad de Undo/Redo coherente con la misma publicación.

La sesión expone un único estado agregado, no varios campos mutables independientes. UI, mediciones y picking consumen el mismo snapshot. Un resultado derivado con revisión distinta nunca se presenta como actual.

No es obligatorio que todas las derivaciones estén calculadas. El ciclo de vida (NOT_REQUESTED/PENDING/CURRENT/STALE/FAILED) se separa de la calidad G0.4 (VALID/DEGRADED/INVALID), tal como se define en el addendum de §12. Solo las derivaciones obligatorias que consume el comando deben alcanzar la calidad exigida por su finalidad.

## 4. Pipeline de preparación y publicación

1. **Capturar:** leer el `PublishedBimState` vigente y su revisión R.
2. **Preparar:** procesar el comando contra R y construir documento candidato R+1, inversa y ChangeSet provisional sin modificar historial ni estado publicado.
3. **Clasificar dependencias:** determinar entidades afectadas y derivaciones invalidables/requeridas mediante índice inverso reconstruible.
4. **Evaluar:** ejecutar validadores nativos y derivaciones geométricas obligatorias para el comando. Los cálculos son puros respecto al snapshot y no mutan entidades fuente.
5. **Validar finalidad:** comprobar estado `VALID/DEGRADED/INVALID` contra lo que consume la operación. Una derivación no consumida puede quedar pendiente; una obligatoria fallida aborta.
6. **Revalidar revisión:** antes de publicar, comprobar que el estado vigente sigue siendo R.
7. **Publicar:** mediante un único intercambio atómico del agregado, publicar R+1, derivaciones coherentes y ChangeSet; actualizar las pilas de historial como parte de la misma sección crítica.
8. **Persistir:** encolar el snapshot semántico inmutable en el escritor FIFO; marcar estado de guardado de forma independiente.
9. **Descartar:** ante error, conflicto o cancelación, descartar candidato y resultados provisionales; no cambiar revisión, historial, derivaciones vigentes ni archivo.

No implementar un segundo historial dentro del kernel. El coordinador de sesión orquesta el procesador, evaluador, kernel, historial y store, sin que estos subsistemas se apropien unos de otros.

## 5. Concurrencia y obsolescencia

- Las mutaciones del documento se ordenan por un único coordinador de sesión.
- La evaluación geométrica puede ejecutarse fuera del hilo UI sobre snapshots inmutables.
- Si otra transacción publica una revisión mientras R+1 se calcula, el candidato queda obsoleto: se descarta o reintenta desde la nueva revisión; nunca se mezcla.
- Resultados asíncronos incluyen revisión, versión de algoritmo y clave de dependencias; se descartan al no coincidir.
- Cancelar una operación no deja estado parcial.
- Los comandos no deben bloquear el hilo UI esperando booleanas o geometría.
- Un índice/caché derivado puede reutilizarse solo si se demuestra que ninguna dependencia de su resultado cambió y se publica con procedencia coherente para la nueva revisión. La optimización no cambia la semántica de validez por revisión.

## 6. Undo/Redo

Undo y Redo recorren exactamente el mismo pipeline:
- construyen un candidato compensatorio sobre la revisión actual;
- recalculan derivaciones obligatorias;
- validan geometría y topología;
- solo tras publicar correctamente actualizan las pilas Undo/Redo;
- generan una nueva revisión, nunca restauran una revisión pasada como si el tiempo retrocediera;
- no restauran cachés antiguas sin revalidación de claves/procedencia.

Si la reevaluación falla, el documento actual y ambas pilas permanecen intactos.

## 7. ChangeSet mínimo ampliado

Mantener los campos existentes y añadir categorías separadas:
- `sourceRevision`, `committedRevision`;
- comando/intención y comandos inversos;
- IDs de elementos modificados directamente;
- identificadores estables de parámetros fuente modificados;
- IDs de dependientes reevaluados;
- relaciones tipadas afectadas;
- derivaciones invalidadas/recalculadas y finalidad;
- subentidades topológicas creadas/eliminadas y correspondencias;
- diagnósticos estables con severidad, objetos y contexto;
- versión de reglas/kernel necesaria para reproducir.

El ChangeSet no duplica el valor completo de cada parámetro ni almacena mallas/sólidos. El comando inverso y el snapshot semántico suficiente permiten Undo/Redo. Los resultados geométricos se reconstruyen.

## 8. Persistencia y arranque

- Guardar solo estado semántico y metadatos de versión necesarios para reconstruirlo.
- No guardar sólidos/mallas como autoridad ni confiar en cachés de revisiones previas.
- Al abrir un archivo, validar el modelo y reconstruir bajo demanda las derivaciones.
- La aplicación puede mostrar el documento con estado de derivación `NOT_REQUESTED`/pendiente; las funciones que exigen geometría válida esperan o informan del fallo.
- Una migración de formato no debe confundirse con regeneración geométrica.
- Un fallo de reconstrucción no debe reescribir ni invalidar el archivo semántico correcto.

## 9. Pruebas obligatorias

1. Candidato rechazado por validador semántico: documento/revisión/historial/derivaciones intactos.
2. Derivación obligatoria inválida: ninguna publicación parcial.
3. Derivación opcional no solicitada: comando no geométrico permitido con estado explícito.
4. Resultado asíncrono de R descartado si R+1 ya fue publicado.
5. Dos comandos concurrentes se serializan o el segundo reintenta con revisión actual.
6. Undo/Redo con fallo de kernel no mueve pilas ni publica.
7. Fallo de guardado posterior: estado en memoria sigue coherente, se marca dirty y el archivo anterior permanece íntegro.
8. Cierre/reapertura: el documento se reconstruye y produce geometría determinista.
9. Un cambio de parámetro no geométrico no recalcula geometría no dependiente.
10. Un cambio topológico invalida todo el conjunto transitivo correcto.
11. Nunca se presenta una derivación de revisión anterior como vigente.
12. La publicación observable por lectores siempre contiene una sola revisión coherente.

## 10. Decisiones aún pendientes

- API concreta de preparación frente a commit del historial.
- Representación del agregado y mecanismo de intercambio atómico.
- Política de serialización/cancelación de comandos pesados.
- Catálogo inicial de derivaciones obligatorias por comando.
- Política de reuso de resultados no afectados y claves de dependencia.
- UX de guardado pendiente/fallido y regeneración al abrir.

Estas decisiones deben cerrarse antes de modificar `BimCommandHistory`, `BimDocumentSession` o crear el kernel. No introducir una capa de abstracción genérica sin consumidores reales.

## Matriz de obligatoriedad por comando

La lista de dependencias y la decisión pendiente de qué derivaciones deben ser válidas para confirmar cada intención se desarrolla en `BIM_COMMAND_DERIVATION_MATRIX.md`. No codificar una política uniforme de «recalcular todo» ni permitir que la UI decida unilateralmente si una geometría inválida bloquea el comando.

## Addendum — orden de guardado y snapshots obsoletos

La inspección de `BimDocumentSession.saveAsync` confirma que el escritor es FIFO por orden de encolado, pero el método no valida que las revisiones se encolen en orden monotónico. El uso actual desde `BimEditorViewModel.commitDocument` encola después de cada publicación secuencial de la UI; eso no constituye una garantía del contrato de sesión para futuros productores concurrentes.

Antes de admitir comandos/derivaciones asíncronos, el coordinador debe garantizar orden monotónico por revisión o el escritor debe rechazar snapshots inferiores a la última revisión encolada/persistida. Un snapshot viejo nunca puede sobrescribir en disco uno más reciente. Añadir prueba con encolado deliberadamente fuera de orden y fallo entre escrituras; mantener el último archivo válido y el estado dirty coherente.


## Addendum — separar ciclo de vida y validez (G0.4)

La taxonomía no debe mezclar disponibilidad de un resultado con su validez geométrica. G0.4 define los estados de calidad de una derivación como **VALID**, **DEGRADED** e **INVALID**, vinculados a revisión y finalidad. Los siguientes son estados de ciclo de vida/actualidad, no valores de calidad:

- **NOT_REQUESTED:** no se ha solicitado esa derivación.
- **PENDING:** cálculo en curso; no consumible.
- **CURRENT:** resultado calculado para la revisión y versión de algoritmo vigentes; debe llevar además calidad VALID/DEGRADED/INVALID.
- **STALE:** resultado de otra revisión/configuración; no consumible como actual.
- **FAILED:** el cálculo terminó sin resultado publicable; debe conservar diagnóstico. No se convierte automáticamente en DEGRADED si no existe fallback seguro.

Solo un resultado CURRENT tiene calidad geométrica. Las políticas por finalidad determinan si VALID es obligatorio; DEGRADED solo puede mostrarse como diagnóstico y nunca alimentar cantidades. INVALID no es consumible como geometría. NOT_REQUESTED/PENDING/STALE/FAILED no son estados de validez y no deben mezclarse en enums o diagnósticos como si fueran equivalentes.

## Addendum — punto único de publicación y propiedad del historial

La propuesta de agregado debe ser implementable sin dos fuentes mutables de historial:

- La sesión/coordinador será el único propietario del estado publicado.
- El estado transaccional inmutable incluirá el documento, derivaciones (con ciclo de vida y calidad), ChangeSet confirmado y una instantánea inmutable de las pilas Undo/Redo (o una referencia versionada equivalente).
- La preparación del comando y del historial será pura respecto al estado R. No modificar las pilas actuales antes de que el kernel termine las derivaciones exigidas.
- El punto de linealización será un único intercambio/publicación del nuevo agregado R+1 bajo comparación de revisión base. Documento, ChangeSet, pilas y derivaciones obligatorias cambian juntos.
- Si se conserva internamente `BimCommandHistory`, debe refactorizarse para preparar una transición sin mutar y confirmar solo dentro del mismo punto de publicación; no mantener su `document`/pilas mutables como segunda autoridad.
- Un comando calculado desde R que llega cuando la revisión actual ya es R+1 se descarta o re-prepara desde R+1. No se combinan inversas, pilas ni derivaciones de bases distintas.

## Addendum — guardia de snapshots persistidos

La inspección de `BimNativeFileStore.save` confirma escritura atómica y validación del contenido, pero no compara la revisión entrante con la revisión actual del archivo. `BimDocumentSession` usa un escritor de un solo hilo FIFO, y el ViewModel actual encola snapshots secuencialmente después de cada commit; ese flujo actual conserva el orden. Sin embargo, `saveAsync` acepta snapshots arbitrarios y no verifica identidad de documento ni monotonía de revisión.

Contrato requerido para el coordinador BIM-3:
1. Encolar el snapshot semántico como parte del commit exitoso, con orden monotónico de revisión.
2. Rechazar snapshots de otro `documentId`, de revisión menor que la última aceptada o con el mismo número de revisión pero contenido distinto.
3. Permitir reintento idempotente de la misma revisión solo si su digest canónico coincide.
4. Mantener el único escritor lógico por documento; el rename atómico protege el archivo frente a escrituras parciales, no frente a una secuencia lógica fuera de orden.
5. Un fallo de guardado no revierte la publicación en memoria; mantiene dirty y no sustituye un archivo de revisión superior por otro inferior.

Pruebas: encolado concurrente fuera de orden, mismo revision/digest, mismo revision/digest distinto, documentId distinto, fallo de escritura y recuperación. La ausencia actual de guardia de monotonía es una limitación del contrato público `saveAsync`; no se ha observado que el flujo secuencial del ViewModel la active hoy.

## Addendum — incorporación de derivaciones asíncronas al agregado

Un resultado derivado puede terminar después de publicar el documento semántico. Su incorporación es una actualización del agregado, no una nueva revisión BIM:

1. El resultado incluye `documentId`, `sourceRevision`, fingerprint determinista de dependencias, finalidad y versiones de reglas/kernel/configuración.
2. Al completarse, el coordinador compara esos campos con el estado publicado vigente.
3. Si coinciden, publica un nuevo snapshot agregado con la derivación CURRENT y su calidad/diagnósticos; documento, ChangeSet e historial permanecen idénticos.
4. Si no coinciden, descarta el resultado como STALE. No se permite que un callback antiguo reponga una proyección/cuerpo/BVH de revisión previa.
5. Cada actualización derivada usa comparación atómica de la generación del agregado, para no perder otra derivación que haya terminado concurrentemente.
6. La UI nunca conserva visible una proyección anterior como si fuera de la revisión nueva: la marca pendiente/obsoleta o muestra un estado de cálculo.

El comando semántico solo espera las derivaciones que consume directamente. Las demás pueden calcularse bajo demanda; el consumidor que las necesite debe solicitarlas y esperar CURRENT + VALID.

## Addendum — controles asíncronos ya presentes en BIM-2.1

La inspección de `BimEditorViewModel` confirma que `commitDocument` limpia la proyección anterior, publica el documento en el estado de UI y programa `scheduleProjection`. El resultado se acepta solo si coinciden generación, documentId, revisión y nivel activo; las respuestas obsoletas se descartan. Esto evita presentar la proyección anterior como actual en el flujo actual.

La limitación no es ausencia de guardia de obsolescencia en el ViewModel, sino que documento/proyección/historial no forman aún un agregado único en la sesión, y que esa guardia solo cubre la proyección 2D. BIM-3 debe conservar el descarte por generación/revisión y ampliarlo a todos los derivados (perfiles, cuerpos, celdas, BVH y consultas) mediante el agregado común.

## Resolución normativa — BIM_3_CONTRACTS_RESOLVED

El contrato definitivo de publicación está en `BIM_3_CONTRACTS_RESOLVED.md` §2.1 y §2.4. Documento, ChangeSet e historial forman un snapshot inmutable publicado atómicamente. Las derivaciones no consumidas pueden quedar STALE/PENDING; las respuestas asíncronas se incorporan solo con coincidencia de documentId, revisión, fingerprint, finalidad y versiones.

Guardado: mismo documentId y revisión creciente; revisión inferior se rechaza, misma revisión+digest es idempotente y misma revisión+digest distinto es conflicto. Un fallo de guardado deja memoria coherente y dirty, sin rollback silencioso. Esta regla amplía el escritor FIFO actual antes de BIM-3.

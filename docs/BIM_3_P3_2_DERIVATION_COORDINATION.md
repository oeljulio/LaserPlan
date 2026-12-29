# BIM-3 P3.2 — coordinación, invalidación y publicación de derivaciones

Implementa los requisitos de `BIM_3_P3_1_DERIVATION_CONTRACTS.md` §6 sobre
`BIM_3_CONTRACTS_RESOLVED.md` §2. Cantidades deshabilitadas. BIM-3 sigue
abierta.

## 1. Piezas

| Pieza | Responsabilidad |
|---|---|
| `BimHistory` | Historial inmutable: prepara Ejecutar/Undo/Redo sin mutar. |
| `BimDerivationCoordinator` | Único propietario del agregado publicado, la caché y los trabajos. |
| `BimPublishedState` | Documento, ChangeSet, historial, derivaciones y conflictos, inmutables. |
| `BimDerivationEvaluator` / `BimKernelDerivationEvaluator` | Proyector de planta y kernel de muros. |
| `BimCommandDerivationPolicy`, `BimDerivationRequirement` | Derivaciones obligatorias por comando y por consumidor. |

Todo es Kotlin/JVM en `:geometry`; el coordinador no crea hilos.
`BimDocumentSession` es su propietario en la app y la única vía de edición.

## 2. Publicación

1. Se captura el agregado y se rechaza si `expectedRevision` no coincide.
2. Se prepara R+1 sin tocar el historial.
3. Las derivaciones obligatorias se calculan sobre el candidato, fuera del
   bloqueo, y deben ser consumibles como `COMMAND_PRECONDITION` (`VALID`).
4. Un único intercambio publica R+1 si el historial base sigue vigente.

`BimPublicationException`: `Conflict`, `Rejected` (con motivo y diagnósticos) o
`Cancelled`. En los tres, y si el validador rechaza el comando, no cambian
documento, historial, pilas ni derivaciones. No hay reintento automático: un
comando lleva valores de su revisión base y repetirlo podría sobrescribir.

Incorporar una respuesta asíncrona no cambia revisión, ChangeSet ni historial,
por lo que no provoca conflicto en una preparación en curso ni se pierde.

## 3. Obligatoriedad

Ningún comando existente consume geometría derivada para decidir su resultado,
así que `BimCommandDerivationPolicy` devuelve vacío para todos; es exhaustiva y
un comando nuevo no compila sin declararlo. Una intención que sí consuma
geometría pasa sus requisitos, opcionalmente limitados a los grupos de unos
muros. Hoy ningún consumidor de la app lo hace.

## 4. Ciclo de cálculo

| Situación | Comportamiento |
|---|---|
| `request` con resultado vigente o reutilizable | sin trabajo |
| Mismo cálculo en curso | sin trabajo nuevo |
| Trabajo obsoleto antes de empezar | no se calcula |
| Publicación durante el cálculo | respuesta descartada |
| Cancelación | hueco en `NOT_REQUESTED`; el cálculo en curso no se interrumpe |
| Excepción | `FAILED` (`DERIVATION_EXCEPTION`); un `Error` además se propaga |
| Reintento | pedir de nuevo; máximo 3 por identidad |
| Respuestas contradictorias | se conserva la primera y se anota `DERIVATION_CONFLICT` |
| Nivel eliminado | se retiran sus huecos |

## 5. Invalidación y reutilización

La publicación recalcula la identidad de cada hueco: con entradas idénticas
avanza de revisión; si no, `STALE`. Una caché LRU (8 entradas) indexada por
documento, derivación, ámbito, versiones, dependencias y fingerprint, sin
revisión ni finalidad, permite reutilizar tras Undo/Redo o entre finalidades. El
valor conserva la revisión con la que se calculó (`computedId`). Sustituye a
`BimPlanProjectionCache`, que se elimina.

La granularidad es la derivación (y el nivel en la planta). Dentro de una
derivación de muros se recalculan todos los grupos: las bandas Z son globales y
no se ha implementado recálculo por grupo.

## 6. Calidad por grupo

`groupUsability(muro)` aplica ciclo de vida, identidad y finalidad como el
resultado completo, y después la calidad del grupo del muro. La vista contiene
solo las celdas, cuerpos o prismas diagnósticos de ese grupo. En sólidos, la
calidad del grupo es la peor entre su partición y sus cuerpos.

## 7. Guardado

El escritor rechaza otro documento, una revisión anterior a la admitida y la
misma revisión con distinta codificación canónica. Reintentar el mismo contenido
está permitido.

## 8. Corrección de Undo/Redo

`BimCommandHistory` fallaba en el segundo Deshacer consecutivo: pedía que la
revisión vigente fuese la del ChangeSet anterior. La app no capturaba la
excepción. Ahora el inverso se aplica sobre la revisión vigente, en orden LIFO.

Además, Undo puede reponer una ventana heredada sin alféizar que se hubiera
eliminado. Se mantiene que no puede restaurar un conflicto `UNSET` resuelto.

## 9. Consumidores y límites

- Consumidor real: la vista de planta del editor (`PLAN_PROJECTION`,
  `PRESENTATION`), además de la publicación de comandos y el guardado.
- **Bandas y sólidos no tienen consumidor en la app.** No hay vista 3D, picking,
  snapping 3D, BVH ni mediciones; `T-011` sigue `NO IMPLEMENTADA`.
- El fingerprint recorre el documento en el hilo llamador, por cada hueco, en
  cada solicitud y publicación. Sin medición en Android.
- Una derivación obligatoria se calcula en el hilo que ejecuta el comando.
- `WALL_SOLIDS` recalcula sus bandas; no reutiliza las de `WALL_BANDS`.
- La cancelación es cooperativa: los kernels no la consultan.
- No hay reintento automático ni interfaz para conflictos; quedan en
  `BimPublishedState.conflicts`.

## 10. Evidencia de T-001, T-002, T-004, T-007 y T-008 (corpus v3)

Los casos de T-002, T-004, T-007 y T-008 se reforzaron: el cambio de T-002 ocupa
por completo un hueco; T-004 cubre la respuesta tardía y la publicación durante
el cálculo; T-008 cubre la finalidad `QUANTITIES` sobre un resultado `VALID`.

**T-001 — sin granularidad por grupo.** «Solo dependencias afectadas» se cumple
por derivación y, en planta, por nivel. `WALL_BANDS` y `WALL_SOLIDS` dependen de
todos los muros: editar uno recalcula todos los grupos, también los
independientes, y `WALL_SOLIDS` vuelve a calcular las bandas. La calidad por
grupo afecta al consumo, no al cálculo. Recalcular por grupo exigiría cambiar el
kernel, porque las bandas Z son globales.

**T-008 — no hay consumidor de mediciones.** La app no mide, no calcula
cantidades ni consume bandas o sólidos. La fila se demuestra en la API:
`usability` y `groupUsability` bloquean `STALE`, `FAILED`, `DEGRADED` y la
finalidad `QUANTITIES`. El bloqueo es una regla de uso: el valor de un estado
`Current` es público y un consumidor que lo lea directamente la saltaría. Antes
de añadir mediciones hay que cerrar ese acceso y probarlo con el consumidor real.

Pendientes contractuales: `history/BIM_3_P4_TOPOLOGY_PROPOSAL.md` §1.1.

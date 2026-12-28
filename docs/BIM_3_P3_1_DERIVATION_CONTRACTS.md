# BIM-3 P3.1 — contratos e identidad de derivaciones

> **Nota (2026-12-28):** el kernel de sólidos (`Bim3WallSolidKernel`), su topología
> y la derivación `wall-solids` se eliminaron del código porque la app nunca los
> consumió. Lo que aquí se dice de ellos es historia; el kernel de muros sigue.

**Alcance:** tipos y reglas puras en `:geometry`
(`geometry.bim.derivation`). **No hay coordinador, publicación, caché ni
consumidores.** Nada de la aplicación usa estos contratos. Cantidades
deshabilitadas. BIM-3 sigue abierta.

Concreta `BIM_3_CONTRACTS_RESOLVED.md` §2 y
`BIM_TRANSACTION_DERIVATION_CONTRACT.md` sin modificarlos.

## 1. Identidad

| Tipo | Contenido |
|---|---|
| `BimDerivationKey` | documento, derivación, ámbito, finalidad. Claves distintas son independientes. |
| `BimDerivationId` | clave, revisión de origen, versiones de algoritmo, dependencias tipadas y fingerprint. |

| Derivación | Ámbito | Versiones |
|---|---|---|
| `PLAN_PROJECTION` | nivel | `plan-projector` |
| `WALL_BANDS` | documento | `wall-kernel` |
| `WALL_SOLIDS` | documento | `wall-kernel`, `wall-solid` |

Finalidades: `PRESENTATION`, `SPATIAL_QUERY`, `COMMAND_PRECONDITION` y
`QUANTITIES` (declarada, nunca consumible).

`Bim3WallSolidKernel.ALGORITHM_VERSION = 1` es nueva; no cambia el kernel.
No hay configuración geométrica variable: un cambio de reglas, tolerancias o
versión de JTS que altere salidas debe subir la versión del componente. Nada lo
comprueba automáticamente.

## 2. Entradas y fingerprint

SHA-256 de una codificación canónica descrita en `BimDerivationInputs`:
registros ordenados por tipo e ID, tokens con longitud, bits IEEE-754
(`-0.0` = `0.0`) y unidades UTF-16. La revisión no forma parte del digest.

| Elemento | Muros (bandas y sólidos) | Planta del nivel |
|---|---|---|
| Nivel | elevación, si un muro lo usa | solo existencia |
| Nodo | posición, si un muro lo usa | posición, si lo usa un muro o espacio |
| Muro | nodos, nivel, desfase, espesor, altura | nodos, espesor |
| Hueco | anfitrión, offset, ancho, alto, alféizar | anfitrión, tipo, offset, ancho, alféizar |
| Espacio | — | secuencia de nodos |
| Documentación y dibujo | — | contenido completo |
| Procedencia numérica, nombres | — | — |

Quien cambie lo que lee un kernel debe cambiar `BimDerivationInputs`. Las pruebas
comparan salidas reales en los casos cubiertos; no lo demuestran para cualquier
cambio futuro.

## 3. Invalidación

`BimDerivationInvalidation.impact` toma los elementos nombrados por el comando
directo del `BimChangeSet` (con su tipo; `changedElementIds` no lo conserva) y
compara su registro antes y después. `invalidates` equivale a que cambie el
fingerprint. Un comando nuevo no compila sin declarar qué toca.

## 4. Ciclo de vida y calidad

Ejes separados: `BimDerivationState` (`NotRequested`, `Pending`, `Current`,
`Stale`, `Failed`) y `Bim3DerivationQuality`, presente solo en `Current`.

| Calidad en `Current` | `PRESENTATION` | `SPATIAL_QUERY`, `COMMAND_PRECONDITION` | `QUANTITIES` |
|---|---|---|---|
| `VALID` | consumible | consumible | no |
| `DEGRADED` | solo diagnóstico | no | no |
| `INVALID` | no | no | no |

Consumir exige además que la identidad vigente sea exactamente la esperada.
`BimDerivationUnavailability` separa los motivos en `Lifecycle`, `Quality` y
`Policy`.

## 5. Resultados asíncronos

| Situación | Regla |
|---|---|
| Se espera esa identidad | se acepta |
| Otra revisión, fingerprint o versión | se descarta, aunque las entradas coincidan |
| Repetición con mismo desenlace, calidad y códigos | duplicado, sin efecto |
| Misma identidad con otro desenlace | conflicto; se conserva la primera |
| Otra clave | no afecta a este hueco |
| No solicitada | se descarta |
| Petición o publicación de revisión anterior | se ignora |
| Reintento tras `Failed` | exige nueva solicitud |

Al publicar una revisión (`published`), un `Current` con entradas idénticas se
conserva (`id` avanza, `computedId` no); con entradas distintas pasa a `Stale`.
`Pending` y `Failed` pasan a `Stale` si la identidad publicada difiere de la suya
(incluida una revisión nueva); con la misma identidad no cambian.

El valor reutilizado mantiene su procedencia: `sourceRevision` del resultado y
los IDs topológicos 3D siguen siendo los de `computedId`.

Los payloads no se comparan para detectar duplicados (`Bim3PlanarFaces` no tiene
igualdad por valor), así que un no determinismo que no altere calidad ni códigos
no se detecta.

## 6. Requisitos de publicación atómica (P3.2, sin implementar)

1. Un único propietario publica un agregado inmutable: documento, ChangeSet,
   historial y estados de derivación.
2. Preparar R+1 sin mutar el historial; las derivaciones que la intención
   consume deben quedar `Current` con la calidad exigida, o no se publica nada.
3. El intercambio compara la revisión base. Las derivaciones no consumidas pasan
   por `published` dentro del mismo intercambio.
4. Incorporar una respuesta (`complete`) es un intercambio atómico del agregado
   que no cambia revisión, ChangeSet ni historial.
5. Al recargar, migrar o recuperar un documento se descartan todos los estados.
6. El guardado sigue §2.4: monotonía por revisión y digest.

## 7. Pendiente para P3.2

> Implementado en P3.2; ver `BIM_3_P3_2_DERIVATION_COORDINATION.md`. La lista y
> el «sin coordinador» de la cabecera describen el estado al cerrar P3.1. La
> calidad por grupo se añade a la agregada de §4.

- Coordinador, agregado publicado y preparación pura del historial
  (`BimCommandHistory` muta al ejecutar).
- Catálogo de derivaciones obligatorias por comando.
- Cancelación, reintentos, retención de cachés y cómo se notifica `CONFLICT`.
- Calidad por grupo: hoy se consume la agregada, así que un grupo no `VALID`
  restringe todo el resultado, pese a `BIM_3_CONTRACTS_RESOLVED.md` §6.3.
- Coste: el fingerprint recorre el documento por cada identidad; sin medir en
  Android.
- Migrar `BimPlanProjectionCache` (`:app`), que indexa por documento, revisión,
  nivel y versión de algoritmo, sin fingerprint ni finalidad; no se ha cambiado.
- Filas `T-002`, `T-004`, `T-007` y `T-008` de la matriz: siguen
  `NO IMPLEMENTADA`.

# Matriz de parámetros nativos y contrato de evaluación incremental

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** especificación técnica propuesta, contrastada con el modelo actual de `main` el 2026-12-23. No modifica D1–D11 ni autoriza implementación. Los campos enumerados como existentes describen el código; las políticas de evaluación son propuestas hasta su aprobación técnica.

## 1. Regla fundamental

Los parámetros fuente viven una sola vez en la entidad nativa tipada. El sistema común aporta metadatos, lectura tipada, trazabilidad, dependencias e invalidación; no crea un almacén paralelo de valores.

- Un parámetro fuente editable puede modificarse solo mediante un comando semántico.
- Un parámetro derivado se calcula desde fuentes y relaciones; es de solo lectura.
- Un parámetro informativo expone datos sin gobernar geometría.
- La presentación (etiqueta, grupo, orden, formato) no define semántica.
- La parametría nativa incorporada se implementa en Kotlin/JVM, con tipos y validadores propios de cada categoría.
- Las definiciones personalizadas D7 usan su propio modelo versionado y evaluador declarativo acotado.

## 2. Matriz de categorías existentes

### 2.1 Nivel — `BimLevel`

| Campo | Rol propuesto | Dimensión | Observación |
|---|---|---|---|
| `name` | Fuente editable | Texto | Identidad descriptiva; no geométrica. |
| `elevationMm` | Fuente editable | Longitud | Datum vertical del nivel. |
| `heightMm` | Fuente opcional editable | Longitud | Si falta, un espacio que use `LevelHeight` es rechazado por el validador actual (`SPACE_LEVEL_HEIGHT_UNDEFINED`); debe conservarse una altura válida o cambiarse explícitamente a `Unconnected(heightMm)`. |
| `id` | Identidad | Referencia | Estable; no editable como parámetro ordinario. |

Derivados: coronación cuando `heightMm` está definida; conjunto de objetos que referencian el nivel; diagnósticos de rango y referencias. Cambiar `elevationMm` desplaza verticalmente las derivaciones dependientes (base/coronación de muros, posición mundo de huecos y extensión vertical de espacios), pero no cambia las coordenadas XY de `BimNode`. No se copia una Z absoluta a cada objeto.

### 2.2 Nodo — `BimNode`

| Campo | Rol propuesto | Dimensión | Observación |
|---|---|---|---|
| `position.xMm` | Fuente editable | Longitud | Coordenada local X. |
| `position.yMm` | Fuente editable | Longitud | Coordenada local Y. |
| `levelId` | Relación tipada | Referencia a nivel | No es texto ni parámetro numérico. |
| `id` | Identidad | Referencia | Su cambio requiere operación topológica explícita. |

El nodo es topología semántica compartida, no una familia D7. Su posición XY no deriva de la elevación del nivel. Sus dependientes se obtienen por referencias `startNodeId`/`endNodeId` de muros y `boundaryNodeIds` de espacios. Moverlo afecta e invalida ambos contornos; el sistema no crea conectividad por proximidad.

### 2.3 Muro — `BimWall`

| Campo | Rol propuesto | Dimensión | Observación |
|---|---|---|---|
| `startNodeId` / `endNodeId` | Relaciones topológicas | Referencia a nodo | Definen eje y conectividad. |
| `levelId` | Relación espacial | Referencia a nivel | Debe concordar con nodos según validación actual. |
| `baseOffsetMm` | Fuente editable | Longitud | Desfase respecto al datum del nivel. |
| `thicknessMm` | Fuente editable | Longitud | Espesor constructivo. |
| `heightMm` | Fuente editable | Longitud | Altura constructiva. |
| `id` | Identidad | Referencia | Persistente a través de cambios de parámetros. |

Derivados existentes: longitud del eje, Z base (`level.elevationMm + baseOffsetMm`) y huella rectangular de muro aislado. Derivados futuros BIM-3: perfil constructivo, bandas Z, volumen, terminaciones, uniones y contribución geométrica atribuida al `wallId`.

No introducir `lengthMm` como fuente duplicada: la longitud se deriva de los nodos. Una futura operación de longitud exacta debe expresar una intención/ restricción de edición que resuelva la posición de los nodos mediante un comando explícito, no almacenar una segunda longitud discordante.

### 2.4 Hueco — `BimOpening`

| Campo | Rol propuesto | Dimensión | Observación |
|---|---|---|---|
| `hostWallId` | Relación anfitrión | Referencia a muro | Relación ya tipada. |
| `type` | Fuente semántica | Enumeración | DOOR, WINDOW, PASSAGE. |
| `offsetFromStartMm` | Fuente editable | Longitud | Posición sobre el eje del muro desde el nodo inicial. |
| `widthMm` | Fuente editable | Longitud | Ancho del hueco. |
| `sillHeightMm` | Fuente opcional/estado explícito | Longitud o UNSET | Relativa a la base real del muro según D4. |
| `heightMm` | Fuente editable | Longitud | Altura del hueco. |
| `id` | Identidad | Referencia | No cambia al recalcular el corte. |

Derivados futuros: posición 3D, perfil de corte, volumen sustraído, distancia a extremos y encuentros, estado de validez. `Unset` conserva la entidad y su representación 2D, pero conforme a D4 no produce corte/volumen 3D hasta resolverse; debe generar diagnóstico. `Defined(v)` se mide desde la base real del muro (`zBase = level.elevationMm + baseOffsetMm`). El hueco no persiste una Z absoluta ni geometría de recorte. Cambios del anfitrión requieren comando explícito.

### 2.5 Espacio — `BimSpace`

| Campo | Rol propuesto | Dimensión | Observación |
|---|---|---|---|
| `name` | Fuente editable | Texto | Descripción del espacio. |
| `levelId` | Relación espacial | Referencia a nivel | Nivel del espacio. |
| `boundaryNodeIds` | Relaciones topológicas ordenadas | Referencias a nodos | Secuencia de contorno. |
| `boundaryWallIds` | Relaciones de límite | Referencias a muros | Muros que delimitan el espacio. |
| `verticalExtent` | Fuente semántica | Variante tipada | LevelHeight o Unconnected(heightMm), conforme D5. |
| `id` | Identidad | Referencia | Persistente. |

Derivados existentes/futuros: contorno, área, perímetro, altura efectiva, volumen, superficies y diagnósticos de cierre/validez. La base vertical del espacio deriva del datum del nivel (`level.elevationMm`); `LevelHeight` deriva la coronación de `level.heightMm`, que debe existir y ser válida, mientras `Unconnected(heightMm)` mide altura desde ese mismo datum. El área y volumen no son parámetros fuente. El espacio no fuerza cambios de altura o geometría en los muros.

## 3. Tipos que no deben confundirse

- **Identidad:** IDs tipados de documento, nivel, nodo, muro, hueco y espacio.
- **Relación:** campos tipados existentes que apuntan a otra entidad.
- **Parámetro fuente:** valor editable que gobierna semántica o geometría.
- **Parámetro calculado:** valor determinista de solo lectura.
- **Restricción persistente:** condición almacenada que debe mantenerse; aún no implementada en el modelo actual.
- **Ayuda de interacción:** Snap, Orto, Polar y rejilla temporales; no persisten como restricciones.
- **Propiedad de presentación:** metadatos de UI sin autoridad geométrica.
- **Geometría derivada:** perfiles, sólidos, cortes, áreas, volúmenes y proyecciones; no sustituye al estado semántico.

## 4. Grafo de dependencias reconstruible

No persistir un segundo grafo si sus aristas pueden reconstruirse sin ambigüedad desde relaciones tipadas. Propuesta de dependencias mínimas:

| Cambio fuente | Dependientes a reevaluar |
|---|---|
| `BimLevel.elevationMm` | Bases/coronaciones mundo de muros; posición vertical mundo de huecos; base/coronación y diagnósticos de espacios; derivaciones espaciales dependientes. XY de nodos permanece inalterado. |
| `BimLevel.heightMm` | Espacios LevelHeight y sus cuerpos/volúmenes; warning D5. No cambia geometría de muros. |
| `BimNode.position` | Muros incidentes; huecos de esos muros; espacios que referencian nodo/muros; topología y geometría constructiva afectada. |
| `BimNode.levelId` | Validación de nodos y muros incidentes; cambio puede rechazarse si rompe invariantes. |
| `BimWall.baseOffsetMm` | Z base, huecos anfitrionados, bandas Z, perfil/cuerpo y warning D5. No desplaza ni cambia el volumen del espacio, cuyo datum es el nivel. |
| `BimWall.thicknessMm` | Perfil XY del muro, uniones, terminaciones, recortes de huecos y cuerpo 3D del grupo. No cambia el contorno de espacio actual, que se deriva de `boundaryNodeIds`. |
| `BimWall.heightMm` | Banda Z/cuerpo de muro, validación vertical de huecos y warning D5 de espacios delimitados. No cambia la extrusión del espacio, cuya altura procede de `verticalExtent`. |
| `BimWall.startNodeId/endNodeId` | Relaciones topológicas, huecos por orientación/offset, espacios y geometría; operación topológica explícita. |
| `BimOpening.*` | Perfil/corte del muro anfitrión y geometría atribuida; validar otros huecos cercanos/solapados. |
| `BimSpace.boundary*` | Contorno, área, perímetro, volumen y diagnósticos del espacio. |
| `BimSpace.verticalExtent` | Altura, volumen, superficies y validez vertical del espacio. |

La tabla es un mapa inicial, no afirma que todas estas derivaciones existan hoy. BIM-3 implementará las dependencias geométricas constructivas que correspondan.

## 5. Evaluación incremental propuesta

### 5.1 Índice inverso de dependencias

Construir un índice inverso en memoria por revisión del documento a partir de los campos tipados:
- nivel → muros y espacios (y nodos solo para comprobar pertenencia/relación, no para mutar su XY);
- nodo → muros incidentes y espacios que lo referencian;
- muro → huecos anfitrionados y espacios que lo referencian;
- espacio → sus referencias de límites.

El índice es derivado, inmutable y descartable. No se persiste ni se convierte en otra autoridad. Su construcción debe tener orden estable por IDs y validar referencias antes de evaluar.

### 5.2 Algoritmo

1. Recibir comando semántico con revisión esperada y cambios fuente explícitos.
2. Construir candidato inmutable usando el motor transaccional actual.
3. Obtener entidades directas modificadas y su conjunto inverso transitivo.
4. Validar referencias, invariantes y reglas de categoría de forma determinista.
5. Evaluar derivados nativos afectados en orden topológico; rechazar ciclos si se incorporan dependencias declarativas.
6. Ejecutar el kernel geométrico para los objetos afectados (cuando esté implementado).
7. Validar geometría y topología, produciendo diagnósticos con códigos estables.
8. Construir ChangeSet enriquecido y publicar una revisión coherente, o descartar todo el candidato.

Los pasos geométricos 6–7 son futuros para BIM-3; no deben simularse con la huella 2D actual como si fuera un sólido 3D.

### 5.3 ChangeSet objetivo

Debe distinguir al menos:
- revisión base y revisión resultante;
- comando/intención semántica;
- entidades fuente modificadas;
- parámetros modificados (identidad estable de parámetro + objeto);
- dependientes reevaluados;
- relaciones afectadas;
- derivaciones/cachés invalidadas;
- subentidades topológicas creadas/eliminadas y correspondencias;
- diagnósticos y causa de rechazo;
- datos forward/inverse suficientes para Undo/Redo.

No duplicar en el ChangeSet valores calculados completos si basta registrar invalidación y versión de derivación. El historial conserva estado semántico; las geometrías se reconstruyen.

## 6. Publicación atómica y errores

- Un candidato fallido no cambia documento, revisión, historial, ChangeSet publicado ni geometría vigente.
- La geometría derivada de una nueva revisión no se expone como válida hasta completar su evaluación.
- Un error de parámetro, referencia, ciclo, restricción o geometría produce diagnóstico estable y referencias a objetos/propiedades.
- No se realizan reparaciones automáticas silenciosas.
- Los comandos deben declarar qué parámetros pueden modificar; no se permiten efectos secundarios implícitos en parámetros no seleccionados.
- Los cálculos deben ser deterministas para una misma revisión, versión de reglas y versión del kernel.

## 7. Decisiones técnicas recomendadas

1. Implementar primero metadatos/lectura de parámetros como adaptadores tipados por categoría; no reflexión libre ni mapas genéricos.
2. Construir el índice inverso desde el documento inmutable; persistirlo solo si evidencia de rendimiento futura lo exige.
3. Mantener el evaluador nativo escrito en Kotlin/JVM y separado del evaluador declarativo D7.
4. Introducir identificador estable de parámetro por categoría (no usar nombre traducible); especificar su formato antes de código.
5. Mantener restricciones persistentes fuera del primer incremento de evaluación nativa; diseñarlas como capacidad posterior, con semántica propia.
6. Ampliar ChangeSet de manera compatible con el historial actual y pruebas de Undo/Redo.
7. No cachear ni persistir sólidos antes de que exista versión de derivación geométrica y contrato de validez BIM-0.

## 8. Pruebas de aceptación

- Matriz completa y sin parámetros fuente duplicados.
- Lectura/escritura tipada sin reflexión ni pérdida de precisión.
- Cambio de nivel/nodo/muro/hueco/espacio produce conjunto transitivo exacto.
- Orden determinista de dependientes y diagnósticos.
- Referencias ausentes/ciclos detectados sin mutación.
- Undo/Redo restaura parámetros y relaciones, preservando IDs.
- Fallo de evaluación no cambia revisión, historial ni estado publicado.
- Recalcular desde el documento produce los mismos derivados.
- Índice reconstruido es idéntico tras round-trip nativo.
- Separación entre entidades BIM y dibujo D6 preservada.
- No introduce dependencias ni módulos.

## 9. Estado y siguiente puerta

Este documento es especificación propuesta. La matriz describe el modelo actual; las reglas de evaluación/ChangeSet son propuestas para revisión. No existe aún implementación de este sistema general. Antes de BIM-3 se debe aprobar la matriz y el contrato incremental junto con persistencia y geometría constructiva. D7 continúa separado.

## Roadmap y aceptación

Las puertas de entrada, pruebas de aceptación y secuencia propuesta de implementación se consolidan en `BIM_PARAMETRIC_ROADMAP.md`.

## Aclaración de autoridad de parámetros y relaciones

La matriz describe únicamente campos de las entidades tipadas que existen en el modelo actual. `id` es identidad, `levelId`/`hostWallId`/`startNodeId`/`endNodeId` y límites son relaciones tipadas, no parámetros escalares. `BimSpaceVerticalExtent` es una variante semántica (`LevelHeight` o `Unconnected`) conforme a D5. La matriz no crea un registro genérico paralelo. Los detalles de publicación transaccional se encuentran en `BIM_TRANSACTION_DERIVATION_CONTRACT.md`.

## Procedencia numérica de parámetros fuente

La matriz identifica el valor geométrico canónico en los campos nativos tipados. G0.1 exige conservar además el valor decimal canónico de origen, procedencia y resolución/exactitud cuando la fuente las declare; no se conserva formato cosmético ni se infiere exactitud. La persistencia tipada v2 es prerrequisito P1 obligatorio antes de BIM-3; véase `BIM_3_CONTRACTS_RESOLVED.md` §7.3.

## Addendum — diagnóstico vertical D5 y comparación numérica

La auditoría del validador actual encontró que `SPACE_WALL_VERTICAL_MISMATCH` compara cotas absolutas con igualdad Double. La propuesta refinada es comparar parámetros relativos al datum, según el addendum siguiente; no se propone una tolerancia geométrica para este diagnóstico.

## Addendum — comparación semántica vertical D5

Propuesta para cerrar el warning sin inventar una tolerancia geométrica: comparar las cotas relativas al datum del nivel, no sumar la elevación global y comparar dos resultados Double:

- Base del muro coincide con datum del espacio si y solo si `wall.baseOffsetMm == 0.0`.
- Coronación coincide cuando, además, `wall.heightMm == spaceHeightMm`.
- Emitir `SPACE_WALL_VERTICAL_MISMATCH` si `wall.baseOffsetMm != 0.0 || wall.heightMm != spaceHeightMm`.

Esto expresa igualdad exacta de los parámetros fuente que definen los dos intervalos verticales en el mismo nivel; no es una tolerancia para overlay, coplanariedad o proximidad. Evita que una elevación global grande oculte un offset pequeño al sumar valores en Double. No modifica ni autoajusta geometría. Si el producto quisiera ignorar diferencias pequeñas, eso sería otra regla dimensional aprobable y necesitaría evidencia; no debe añadirse como epsilon implícito.

Pruebas: mismo offset/altura a elevaciones Z distintas produce el mismo diagnóstico; offset no nulo siempre advierte; base alineada y altura igual no advierte; diferencia de altura advierte; no hay mutación ni rechazo del documento.

## Resolución D5 — tolerancia diagnóstica

La comparación de `SPACE_WALL_VERTICAL_MISMATCH` queda definida respecto al datum del nivel, sin sumar cotas Z globales:

- Base alineada: `abs(wall.baseOffsetMm) <= 0.0001 mm`.
- Coronación alineada: `abs(wall.heightMm - spaceHeightMm) <= 0.0001 mm`.
- Emitir warning no bloqueante si cualquiera de las diferencias supera estrictamente `0.0001 mm`.
- No autoajustar muro ni espacio. El umbral solo clasifica el diagnóstico D5; no se utiliza para bandas Z, coplanariedad, identidad, solape ni overlay.

El fixture `D5-VERTICAL-001` y su oráculo exacto están en `docs/bim3-corpus/v1/`. Esta decisión sustituye la propuesta histórica de comparación exacta sin tolerancia.


Referencia normativa: `BIM_3_CONTRACTS_RESOLVED.md` §7.3 resuelve la procedencia numérica y §2 la invalidación/reevaluación de dependencias por comando.

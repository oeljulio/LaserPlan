# BIM-3 — contratos técnicos resueltos y puerta de implementación

> **Nota (2026-12-28):** el kernel de sólidos (`Bim3WallSolidKernel`), su topología
> y la derivación `wall-solids` se eliminaron del código porque la app nunca los
> consumió. Lo que aquí se dice de ellos es historia; el kernel de muros sigue.

**Estado:** contratos de diseño cerrados en esta revisión; BIM-3 NO INICIADA. No se ha modificado código, dependencias, módulos, configuración ni workflows. Este documento concreta G0.1–G0.5 y D4/D5 sin reabrir BIM-0/1/2/2.1.

> **Nota de vigencia (2026-12-25).** «BIM-3 NO INICIADA» y la puerta de §9
> describen el momento del diseño. Los contratos siguen siendo normativos; el
> estado de implementación está en `BIM_3_P2_WALL_KERNEL.md`. La desviación de
> §7.1 se ratificó en §7.1.1.

**Autoridad:** prevalecen las decisiones aprobadas D1–D11, el cierre BIM-0 y los invariantes transversales. Este documento decide detalles operativos dentro de esos límites; no cambia el dominio aprobado ni declara conformidad del futuro kernel.

## 1. Decisiones ejecutivas

1. **Derivaciones por comando:** se adopta la matriz de §2. Una edición solo exige las derivaciones que consume; el resto queda PENDING/STALE y nunca se presenta como actual. Mediciones, cantidades, picking y operaciones que dependen de geometría exigen CURRENT + VALID.
2. **Topología:** se adoptan comandos tipados `SplitWall`, `ReverseWall`, `JoinNodes` y `RehostOpening`. Los upserts genéricos no pueden alterar extremos, orientación, nivel ni anfitrión de entidades existentes.
3. **Editor:** un candidato de snap a eje/intersección es temporal y tipado. La aceptación compone división(es), nodo compartido y muro nuevo en una única transacción. No hay conectividad automática por proximidad.
4. **Huecos:** el solape se define como intersección de área positiva entre rectángulos locales offset×sill. El contacto exacto por borde se permite. `UNSET` se preserva, no corta y degrada cantidades; una apertura nueva que no pueda demostrar compatibilidad se rechaza.
5. **Bandas:** se adopta la partición G0.2 con intervalos semiabiertos `[zᵢ,zᵢ₊₁)`, sin epsilon de fusión. Interfaces internas se eliminan sobre intersección XY de área positiva; las diferencias simétricas forman escalones. Contacto solo por arista/punto no une cuerpos.
6. **Fallback:** solo representación diagnóstica explícita `DEGRADED`, nunca cantidades, picking, snap ni edición geométrica. Sin perfiles/procedencia fiables, `INVALID`.
7. **Precisión:** Double en mm, sin rejilla fija global ni redondeo geométrico; JTS 1.20.0 `OverlayNGRobust` encapsulado para overlay 2D, con validación posterior. No hay epsilon universal. Las tolerancias métricas no calibradas permanecen sin valor y bloquean la declaración `VALID` de las operaciones que dependan de ellas. El kernel de muros usa en su lugar un arreglo exacto propio (§7.1.1, ratificado el 2026-12-25).
8. **Corpus:** corpus de referencia v1 materializado con 20 fixtures. 14 resultados tienen oráculo matemático independiente y 6 verifican contratos/estados. No se ejecutó JTS ni el kernel productivo.
9. **Procedencia numérica:** G0.1 exige conservar el valor decimal de origen, resolución declarada y procedencia cuando existan. Se establece como prerrequisito de BIM-3 la evolución nativa v1→v2 con metadatos numéricos tipados; los documentos v1 migran con origen desconocido, sin inventar datos.

## 2. Matriz definitiva de derivaciones por comando

### 2.1 Regla de publicación

Toda operación sigue este flujo:

1. Capturar `documentId`, revisión R, ChangeSet base y huella de dependencias.
2. Validar dominio, referencias, anfitriones, relaciones y topología semántica.
3. Preparar candidato aislado; no mutar documento ni historial.
4. Calcular únicamente las derivaciones que la intención consume.
5. Validar su calidad y confirmar que R sigue siendo la revisión vigente.
6. Publicar atómicamente documento R+1, ChangeSet e historial. Si falla una precondición o una derivación obligatoria, no se publica nada.
7. Marcar STALE/PENDING las derivaciones no consumidas. Una respuesta asíncrona solo se incorpora si coinciden documento, revisión, fingerprint, finalidad y versiones de reglas/kernel; la incorporación no incrementa revisión ni cambia Undo/Redo.

La proyección 2D activa puede actualizarse asíncronamente. La UI retira la proyección anterior y muestra estado pendiente; nunca la etiqueta como actual. Si un comando consume un candidato de esa proyección (snap, referencia o preview), el candidato debe corresponder a R y se revalida al confirmar.

### 2.2 Matriz normativa

| Intención/comando | Obligatorio antes de publicar | Puede quedar pendiente/obsoleto |
|---|---|---|
| Nombre/metadata de nivel, muro o espacio | Validador semántico; ninguna derivación geométrica | Todas las geometrías no afectadas. Rebasar una caché solo con fingerprint idéntico. |
| Elevación de nivel | Dominio y referencias; recalcular solo una derivación vertical que el comando consuma | Bandas, cuerpos, BVH y vistas no consumidas. Planta XY puede conservarse si su configuración no depende de Z. |
| Altura de nivel | Validador D5; reevaluar todos los espacios LevelHeight dependientes. Si se elimina la altura, convertirlos a Unconnected solo mediante lote explícito | Sólidos/volúmenes de espacios si no se solicitan. Muros no dependientes. |
| Mover nodo XY | Referencias, nivel, no degeneración de muros y contornos topológicos dependientes. Candidato de snap vigente si se utilizó | Perfiles, unión 3D, cuerpos y BVH si no se consumen; planta puede quedar pendiente. |
| Crear muro por dos puntos | Parámetros de muro, nodos, nivel, eje no degenerado y referencias válidas | Perfiles, unión 3D, cuerpos, cantidades y BVH. |
| Editar base/altura/espesor de muro | Dominio; revalidar todos sus huecos y relaciones. Rechazar si la edición deja huecos fuera de límites, salvo resolución explícita en el mismo lote | Bandas, perfiles, cuerpos, cantidades y BVH si no se consumen. |
| SplitWall / ReverseWall / JoinNodes | Precondiciones topológicas, mapeo completo de IDs/referencias/huecos/espacios y validez de ejes resultantes. No requieren sólidos 3D si solo se consume topología | Perfiles/uniones/cuerpos derivados quedan STALE. |
| Crear/editar/eliminar hueco | D4, anfitrión, límites horizontal/vertical y regla de solape local. Proyección 2D solo si el comando consume su representación | Corte 3D, cuerpos y cantidades; quedan STALE hasta solicitud. |
| RehostOpening | Muro destino, offset/sill explícitos, compatibilidad D4, no solape y actualización de todas las referencias en una transacción | Cuerpos y cantidades 3D si no se consumen. |
| Crear/editar espacio | Nivel y referencias; contorno simple, cerrado, no autointersectado y área positiva. D5 mismatch con muros es warning no bloqueante | Sólido, superficies y volumen 3D si no se solicitan. |
| Eliminar muro/nodo/nivel | Rechazar si deja huecos, límites, referencias o relaciones sin resolver; permitir solo lote explícito que resuelva todas | Derivaciones de dependientes modificados. |
| Dibujo/documentación D6 | Validación documental y vista documental afectada | Geometría constructiva, topología y cuerpos no se invalidan. |
| Snap/Orto/Polar/rejilla/cámara/selección/estilo | Validación de estado de interacción | No cambia documento BIM ni invalida geometría fuente. |
| Undo/Redo | Mismo pipeline y precondiciones que la operación compensada; publicar nueva revisión. No mover pilas antes del commit | Derivaciones no consumidas quedan STALE o se rebasan por fingerprint. |
| Medición, área, volumen y cantidades | Derivación CURRENT + VALID, misma revisión/fingerprint/finalidad/versiones | DEGRADED/INVALID/STALE/FAILED no participan. |
| Picking/snapping 3D | BVH/índice CURRENT + VALID y misma revisión/kernel; referencias semánticas estables | No consumir índices de malla ni geometría DEGRADED. |

### 2.3 Calidad y fallback

- `VALID`: satisface invariantes de la finalidad y puede consumirse por ella.
- `DEGRADED`: representación diagnóstica incompleta; solo visualización claramente diferenciada.
- `INVALID`: no existe representación fiable para esa finalidad.
- `NOT_REQUESTED/PENDING/CURRENT/STALE/FAILED`: ciclo de vida, separado de calidad.

Una edición semántica no se bloquea por un sólido 3D no solicitado o inválido si la edición no lo consume. En cambio, un comando que utiliza geometría para decidir su resultado exige la derivación pertinente CURRENT + VALID; un fallback DEGRADED no puede confirmar esa operación.

El fallback de unión solo se permite cuando cada perfil individual y su procedencia son válidos: se muestran prismas separados en capa diagnóstica, identificados como no unidos. No se presentan como cuerpo físico final. Si falla un perfil individual o no se puede atribuir contribución exacta, el resultado es INVALID. La calidad se propaga al cuerpo conectado afectado, no a todo el documento; grupos independientes permanecen independientes.

### 2.4 ChangeSet, historial y persistencia

El ChangeSet BIM-3 deberá registrar, con tipos y sin mapas `String → Any`:

- IDs de elementos y parámetros fuente modificados;
- dependencias reevaluadas y relaciones afectadas;
- nodos/muros/huecos/espacios creados, eliminados o remapeados;
- correspondencias de división/fusión y rangos de estación;
- derivaciones invalidadas y derivaciones obligatorias producidas;
- diagnósticos estables con severidad, finalidad y revisión.

Documento, ChangeSet e historial se publican mediante un único snapshot inmutable. Undo/Redo son comandos compensatorios y conservan/restauran IDs y parámetros; no recuperan cachés antiguas a ciegas.

El escritor de persistencia exige mismo `documentId` y revisión estrictamente creciente. Una revisión inferior se rechaza como obsoleta; misma revisión y mismo digest es idempotente; misma revisión con digest distinto es conflicto. Un fallo de guardado deja el snapshot en memoria coherente y marcado dirty; no revierte silenciosamente el documento. El archivo previo/backup se conserva conforme al contrato atómico actual.

### 2.5 Alcance vigente en PR #9: garantías del kernel y lo pendiente

§2.1–§2.4 siguen siendo el contrato objetivo. PR #9 implementa solo la
derivación pura de muros (`Bim3WallKernel`, `Bim3WallSolidKernel`).

**Garantía del kernel (filas `T-003` y `T-012`, negativa):** ante un fallo de
derivación, la geometría afectada no se entrega como `VALID`.

- El grupo topológico afectado queda `DEGRADED` o `INVALID` y la calidad del
  resultado nunca es `VALID`.
- El kernel sólido no da caras consumibles a un grupo que no sea `VALID`.
- Los grupos independientes sin fallo conservan su `VALID` (§6.3): la garantía
  no es «todo o nada».
- El resultado planar puede contener celdas de un grupo afectado (otras bandas,
  o fallo en las comprobaciones de solape o conectividad). Quien lo lea debe
  atender a la calidad del grupo y del resultado.
- Los prismas de `diagnosticPrisms` son representación diagnóstica `DEGRADED`.

La evidencia de esas filas inyecta fallos en el overlay planar; no enumera todos
los fallos posibles. Un error de programación se propaga como excepción.

**Pendiente al cerrar PR #9** (publicación y estados: implementados en P3.2,
`BIM_3_P3_2_DERIVATION_COORDINATION.md`):

- **Publicación transaccional:** preparar R+1, validar derivaciones obligatorias
  y publicar o descartar documento, ChangeSet, historial y derivaciones (§2.1).
- **Estados de derivación:** `NOT_REQUESTED/PENDING/CURRENT/STALE/FAILED`, y
  descarte de resultados obsoletos (`T-004`, `T-007`, `T-008`).
- **Consumidores:** viewport, mediciones, cantidades, picking, snapping y BVH.
  Ninguno consume hoy el kernel, así que su exclusión de resultados no válidos
  no está demostrada.

`T-002` queda `NO IMPLEMENTADA` porque exige publicación. BIM-3 sigue **abierta e
incompleta**.

## 3. Contrato topológico de muros

### 3.1 SplitWall

Entrada: `wallId`, estación `s` medida desde el nodo inicial, `newNodeId` y `newWallId` reservados en el comando.

Precondiciones:
- `0 < s < L`; no se permiten divisiones en extremos ni segmentos de longitud cero.
- El punto de división debe derivarse del eje del muro mediante candidato explícito o intersección robusta.
- El muro y todos sus parámetros fuente son válidos.
- Se puede remapear sin ambigüedad toda relación dependiente.

Resultado:
- El segmento desde el nodo inicial al nuevo nodo conserva el `wallId` original.
- El segmento desde el nuevo nodo al nodo final recibe `newWallId`.
- Ambos conservan nivel, base, altura, espesor y metadatos de parámetros fuente.
- El nuevo nodo es único y compartido por los segmentos y por la rama que se conecte.
- Si el muro delimitaba un espacio, se añade el nuevo ID a `boundaryWallIds` y se inserta el nodo en la secuencia ordenada del contorno entre los extremos correspondientes. Si no puede demostrarse la correspondencia, se rechaza.

Remapeo de huecos, usando intervalos longitudinales semiabiertos:
- Si `offset + width <= s`, permanece en el segmento original con offset idéntico.
- Si `offset >= s`, pasa al nuevo segmento con offset `offset - s`.
- Si `offset < s < offset + width`, se rechaza toda la operación. No se corta ni desplaza el hueco.
- Un hueco que termina exactamente en s queda en el segmento inicial; uno que empieza exactamente en s queda en el final.

### 3.2 ReverseWall

- Conserva `wallId`, parámetros, nivel y posición física del eje; intercambia start/end.
- Para cada hueco: `newOffset = L - (oldOffset + width)`.
- Conserva ID, anfitrión, ancho, alféizar y altura del hueco; conserva su ubicación física.
- Los límites ordenados de espacios no cambian porque el contorno se define por sus nodos, no por el sentido del muro.
- No se permite sustituir el muro invertido mediante PutWall genérico.

### 3.3 JoinNodes

- Requiere selección explícita de los nodos y del ID superviviente.
- Requiere mismo nivel y coordenadas XY exactamente iguales en el valor BIM almacenado. No mueve ni aproxima nodos.
- Reescribe todas las referencias tipadas conocidas: extremos de muros y nodos de contornos de espacios, además de futuras referencias tipadas declaradas.
- Elimina el nodo absorbido solo cuando no queda ninguna referencia.
- Rechaza si produce muro degenerado, eje duplicado, contorno repetido/autointersectado, referencias contradictorias o pérdida de identidad no resuelta.
- Nodos con coordenadas distintas requieren una operación explícita de movimiento previa; no existe JoinNodes con tolerancia de proximidad.
- El Undo conserva ambos IDs y todas las referencias originales.

### 3.4 RehostOpening

Solo mediante comando explícito con muro destino, offset y parámetros verticales destino. No se infiere el nuevo anfitrión por proximidad ni se conserva automáticamente una ubicación que ya no tenga el mismo significado local. Se valida D4 y solape antes de publicar.

Upserts genéricos de entidades existentes no pueden cambiar relaciones topológicas, orientación, nivel o anfitrión. Las operaciones semánticas tipadas son la única vía autorizada.

## 4. Conexión desde la herramienta de muro

El editor tendrá candidatos temporales tipados:

- `ExistingNode(nodeId)`;
- `WallAxisPoint(wallId, station, projectedPoint)`;
- `WallAxisIntersection(hostWallIds, stations, commonPoint)`;
- `AmbiguousCoincidentNodes(nodeIds)`;
- `CollinearOverlap(wallIds, overlapInterval)`;
- `NoCandidate`.

Cada candidato incorpora `documentId`, revisión origen, nivel, referencias semánticas y distancia de hit-test en pantalla. El radio de captura se mide en píxeles y solo decide si se ofrece el candidato; no es una tolerancia geométrica ni crea conectividad.

- Snap a un punto interior de un muro: preview muestra explícitamente el anfitrión y estación; al confirmar se ejecuta SplitWall + creación del muro de rama.
- Intersección de dos muros: el usuario elige explícitamente los anfitriones que desea conectar. Se dividen todos en el mismo punto y comparten un nodo. No se conectan automáticamente todos los muros próximos.
- Extremo existente: se reutiliza el nodo solo si el candidato identifica su ID.
- Varios nodos coincidentes con IDs distintos: se informa el conflicto; JoinNodes explícito antes o dentro de una operación compuesta con superviviente elegido.
- Solape colineal: no existe intersección puntual única; no se divide automáticamente. El usuario elige estación.
- El candidato debe seguir ligado a la revisión actual al confirmar; si cambió, se recalcula y requiere nueva aceptación.
- Confirmación compuesta: SplitWall(s) + JoinNodes si se pidió explícitamente + CreateWall, un único comando transaccional y una revisión.
- Cancelar preview no crea IDs persistentes, no cambia historial ni guarda nada. Undo/Redo revierte/restaura todas las entidades y offsets.

## 5. Solapamiento y límites de huecos

En el plano local del muro cada hueco definido es el rectángulo:
`[offset, offset + width) × [sill, sill + height)`.

Dos huecos se solapan si existe intersección de área positiva en ambos ejes:
`max(offsetA, offsetB) < min(endA, endB)` y
`max(sillA, sillB) < min(topA, topB)`.

- Contacto exacto por borde o esquina no es solape; no se aplica epsilon.
- Solape positivo se rechaza en creación/edición, sin recortar, fusionar ni mover huecos.
- Se permite solape longitudinal si los intervalos verticales son disjuntos; y solape vertical si los intervalos longitudinales son disjuntos.
- La validación se realiza en coordenadas locales del anfitrión, no sumando elevaciones globales.
- D4: puertas/pasos requieren `Defined(0)`; ventanas nuevas requieren alféizar definido. Para nuevos comandos se exige `0 <= sill`, `height > 0` y `sill + height <= wall.height`; no se adopta epsilon de encaje. Los valores decimales fuente se comparan antes de convertirlos a Double cuando estén disponibles. En documentos v1 sin procedencia se usa el valor Double existente, sin tolerancia inventada.
- Una ventana heredada `UNSET` se preserva y no produce corte 3D. Su anfitrión queda DEGRADED para cantidades. Si su intervalo horizontal se solapa con una apertura definida, la separación vertical no puede demostrarse: se conserva el dato heredado, se diagnostica conflicto y se rechaza una nueva apertura conflictiva hasta resolver UNSET.
- Si al acortar o cambiar un muro un hueco existente deja de caber, se rechaza la edición salvo que el mismo lote resuelva explícitamente cada hueco.
- Huecos próximos a uniones: se corta solo el anfitrión. Si otra contribución ocupa parte o todo el vacío, permanece y se informa oclusión parcial/total. No se resta el hueco a la unión global.

## 6. Bandas Z, interfaces y cuerpos

### 6.1 Partición

- Reunir bases/coronaciones reales de muros y límites verticales de huecos definidos relevantes para la derivación.
- `zBase = level.elevationMm + baseOffsetMm`; `zTop = zBase + wall.heightMm`.
- Ordenar las cotas finitas y distintas; crear bandas consecutivas no nulas `[zᵢ,zᵢ₊₁)`. No fusionar cotas por proximidad ni por epsilon.
- Muro activo si `zBase <= zᵢ && zTop >= zᵢ₊₁`.
- El hueco corta solo su anfitrión en las bandas completamente contenidas en `[zOpeningBottom,zOpeningTop)`. Las cotas del hueco son fronteras, no superficies internas de espesor cero.
- La última cota es la tapa exterior superior del conjunto.
- Una banda positiva menor de 1 mm no se elimina ni redondea. Su validez para cantidades depende de que la operación declare y demuestre soporte; si no, se conserva como diagnóstico y no se marca VALID para esa finalidad.
- Cotas exactamente iguales producen una sola frontera. Valores distintos, por pequeños que sean, permanecen distintos.

### 6.2 Interfaces

Para bandas adyacentes, sean P la región XY inferior y Q la superior:
- la interfaz horizontal interna se elimina sobre `P ∩ Q` de área positiva;
- `P \ Q` y `Q \ P` forman las superficies escalonadas expuestas;
- la frontera de procedencia interna no se convierte en cara física;
- contacto solo por línea o punto no conecta cuerpos;
- cada celda contribuye una vez al volumen; la unión XY de perfiles de una misma banda evita doble conteo;
- el cuerpo es un componente conectado por caras de área positiva. Aristas manifold tienen dos caras incidentes y orientación coherente. T-junction, cara duplicada, orientación contradictoria o cierre falso impiden VALID.
- anillos interiores se conservan y generan superficies laterales interiores; no se rellenan por simplificación.

Si dos grupos BIM desconectados se cruzan geométricamente, no se fusionan topológicamente. Se informa conflicto de solape; las cantidades físicas agregadas no se presentan como válidas mientras el solape no tenga una relación/operación explícita que lo resuelva.

### 6.3 Fallback

- Overlay de unión falla, pero perfiles individuales y procedencia exacta son válidos: prismas individuales no unidos, capa diagnóstica, calidad DEGRADED.
- Falla perfil individual, no puede determinarse contribución exacta o el cuerpo no puede reconstruirse de forma fiable: INVALID, sin fallback sólido.
- Hueco UNSET: representación del anfitrión sin corte solo como diagnóstico DEGRADED; no cantidades.
- Fallback no participa en área/volumen/cantidades, BVH, picking, snapping, edición basada en geometría ni confirmación de operaciones que consuman unión válida.
- Los grupos independientes conservan su propia calidad; un fallo no degrada todo el documento salvo que una derivación agregada los consuma conjuntamente.

## 7. Precisión y tolerancias

### 7.1 Decisión de precisión

- Coordenadas internas mm, Double para cálculo, rechazar NaN/infinito y no redondear durante edición/derivación.
- Sin rejilla fija global, sin reducción automática de precisión y sin `PrecisionModel(FIXED)` como política de producto.
- Overlay 2D: el kernel de muros usa el **arreglo planar exacto propio** (§7.1.1). JTS 1.20.0 `OverlayNGRobust` sigue admitido, encapsulado, donde no se exija identidad por arista; validar cada resultado y rechazar/diagnosticar si altera invariantes.
- `RobustLineIntersector`/predicados robustos de orientación para intersecciones de segmentos; clasificar NO_INTERSECTION, POINT_INTERSECTION y COLLINEAR_INTERSECTION. No convertir intersecciones colineales en puntos arbitrarios.
- Polygonizer solo recibe linework completamente noded; dangles, cut edges e invalid rings no explicados impiden aceptar partición/procedencia completa.
- No usar STRtree 2D como BVH 3D; el índice BIM-3 debe tener bounds XYZ y apuntar a caras/celdas analíticas.

#### 7.1.1 Arreglo planar exacto del kernel de muros (ratificado el 2026-12-25)

**Decisión.** El kernel de muros particiona cada grupo topológico con
`Bim3PlanarArrangement`, no con `OverlayNGRobust`. Sustituye, solo para este
kernel, lo que decía §7.1 sobre el overlay 2D.

**Identidad topológica.** El contrato exige que cada vértice y arista derivados
conserven las features de las que proceden y que nada se conecte por
proximidad. El arreglo calcula cada intersección una vez y todas las caras
reutilizan ese vértice; las aristas heredan las features por construcción. Un
overlay sobre `Double` devuelve coordenadas redondeadas, puede recurrir a
snapping y no devuelve procedencia por arista: habría que reconstruirla por
geometría, que es lo que el contrato prohíbe.

**Robustez.** Intersecciones, orientación, igualdad de puntos, área y
adyacencia se deciden con enteros de precisión arbitraria en coordenadas
homogéneas: sin desbordamiento, tolerancia ni rejilla.

**Exactitud: qué es y qué no.** Las decisiones topológicas son exactas respecto
de la geometría de entrada ya construida. Esa construcción no es exacta en:

- las coordenadas `Double` de entrada se toman por su decimal más corto;
- el medio espesor de un muro usa un único escalar `Double`
  (`espesor / 2 / longitud primitiva`); la anchura oblicua es aproximada, aunque
  las caras quedan exactamente paralelas al eje;
- las jambas de un hueco usan `offset / longitud primitiva` en `Double`
  (exacto en ejes horizontales y verticales);
- las cotas Z son el redondeo de su suma decimal; dos cotas que colisionan se
  diagnostican (`Z_BOUNDARY_NOT_REPRESENTABLE`);
- las posiciones y áreas publicadas se redondean a `Double` y no deciden
  identidad; las cajas `Double` solo filtran candidatos.

**Evidencia.** Corpus de aceptación v1; `Bim3AdversarialCorpusTest` (oráculo por
compresión de coordenadas y unión JTS en oblicuos), `Bim3ExactInvariantsTest` y
`Bim3WallSolidKernelTest` (vértices separados 1e-30 mm, escalas que no caben en
`Double`, casi colineales).

**Coste aceptado.** Comparación por pares con filtro de cajas, sin índice
espacial, y enteros que crecen con la diversidad de denominadores. No hay
medición de rendimiento en Android.

### 7.2 Tolerancias por finalidad

| Finalidad | Regla cerrada |
|---|---|
| Identidad/topología | IDs y relaciones explícitas. JoinNodes exige mismo nivel y XY exactamente iguales. Sin tolerancia de proximidad. |
| Captura UI | Radio en píxeles, configurable por interfaz. Solo genera candidatos; no altera geometría. |
| Intersección de ejes | Predicados robustos; estación y punto resultan del algoritmo de intersección/proyección. Si el resultado no es finito, único o estable, rechazar candidato. |
| Límites Z | Orden numérico exacto de valores Double; igualdad exacta para deduplicar cotas; no epsilon ni banda colapsada. |
| Encaje/solape de huecos | Comparación de valores decimales fuente cuando existan; límites estrictos, solape por área positiva. Sin epsilon. |
| D5 muro-espacio | `VERTICAL_MATCH_MM = 0.0001 mm`, solo para warning no bloqueante. Comparar `abs(baseOffsetMm)` y `abs(wall.heightMm - spaceHeightMm)` respecto al datum del nivel; warning solo si supera el umbral. No altera ni fusiona geometría. |
| Overlay, área/volumen residual, Hausdorff y equivalencia geométrica | No se fija cifra hasta ejecutar el corpus completo contra el kernel/JTS. Cada tolerancia debe declarar magnitud, unidad, finalidad, escala, operación, error máximo, falsos positivos/negativos y regresiones. Sin valor calibrado, esa operación no puede declarar VALID cuando dependa de la comparación. |

El objetivo de rasgo de 1 mm de G0.1 no es epsilon ni tolerancia. Cada operación/categoría declara si lo soporta y debe demostrarlo en todo el sobre aprobado. Los ensayos G0.1 ya demostraron que rejillas fijas de 1 mm, 0,1 mm y menores pueden alterar geometría; no se adopta ninguna. Las observaciones de error previas no se convierten en tolerancias universales.

### 7.3 Procedencia numérica y formato nativo

El cierre G0.1 exige conservar valor decimal original, resolución declarada y procedencia cuando existan. Por tanto, se establece como prerrequisito P1 antes de BIM-3:

- Evolucionar `laserplan-bim` v1 a schema v2 mediante migración nativa explícita y atómica. No migrar `laserplan-plan` legacy.
- Añadir metadatos tipados por parámetro fuente numérico: referencia de elemento/parámetro, valor decimal canónico de origen, tipo de origen (MANUAL/IMPORT/BLE/MIGRATED_UNKNOWN), resolución si la fuente la declara, exactitud/incertidumbre solo si la fuente la declara y descriptor de procedencia opcional.
- El valor de modelo existente sigue siendo el campo fuente tipado; los metadatos no son un almacén paralelo de parámetros ni lo sustituyen. Se valida que la conversión del decimal de origen corresponde al valor Double de modelo.
- No conservar formato textual cosmético (ceros finales/espacios) como semántica. Conservar el valor decimal numérico exacto, la resolución y la procedencia declaradas.
- Manual: guardar valor decimal aceptado y origen MANUAL; resolución/exactitud quedan desconocidas salvo declaración explícita. No inferir exactitud desde número de decimales.
- Importación/BLE: guardar exactamente el valor y metadatos suministrados por la fuente; no inferir exactitud.
- Migración v1: origen/resolución/exactitud desconocidos. No reconstruirlos desde Double ni inventarlos.
- Todo cambio fuente, Undo/Redo y round-trip debe actualizar/restaurar valor y metadatos en el mismo comando.

Esta evolución no requiere persistir geometría derivada, grafo de dependencias redundante ni relaciones genéricas que dupliquen campos nativos.

## 8. Corpus y evidencia

El corpus inicial está materializado en `docs/bim3-corpus/v1/`:

- `fixtures.json`: 20 casos concretos.
- `oracle-results.json`: 14 resultados ORACLE_VERIFIED y 6 CONTRACT_VERIFIED.
- `README.md`: cobertura, métodos y límites.

La verificación independiente usó aritmética racional exacta, álgebra de intervalos, unión de rectángulos por compresión de coordenadas y oráculos analíticos. Se verificaron áreas L/T/cruz de 697.500/695.000/690.000 mm², bandas, huecos, división/reversión, oclusión, intersección oblicua, volúmenes y contactos de cuerpos.

**No se ha ejecutado JTS ni el kernel productivo.** Los fixtures son MATERIALIZADOS y sus oráculos están verificados, pero no se etiquetan como pruebas de producción EJECUTADAS. La matriz amplia de aceptación sigue necesitando más fixtures para cubrir el dominio completo y todas las permutaciones; la v1 es el corpus semilla bloqueante, no cobertura total del sobre.

## 9. Secuencia y puerta de implementación

Antes de escribir código, el orden será:

1. P1: diseñar y aprobar DTO/schema v2 y migración nativa v1→v2; añadir pruebas de round-trip y recuperación.
2. P0 transaccional: agregado inmutable, ChangeSet, historial y guardado monotónico.
3. Comandos topológicos tipados y captura de conexión desde editor.
4. Perfiles, bandas, cortes de huecos, partición/procedencia y fallback.
5. Espacios, celdas, caras analíticas, cuerpos e interfaces.
6. BVH XYZ, picking y snapping.
7. Ampliar corpus hasta el sobre G0.1, ejecutar JTS/kernel y calibrar tolerancias métricas restantes. Solo entonces declarar las operaciones que soporten rasgo 1 mm.
8. Revisión independiente de código y pruebas, CI y aceptación según las puertas del proyecto.

### Criterio de parada de esta revisión

Los contratos de diseño de los seis puntos solicitados quedan especificados. La estrategia de tolerancias está cerrada sin inventar umbrales no demostrados; D5 tiene umbral explícito y probado por oráculo. El corpus semilla está materializado y validado independientemente. La ejecución contra JTS/kernel y la calibración métrica pertenecen a la fase de implementación/aceptación y no se han simulado.

**BIM-3 sigue NO INICIADA. Detenerse aquí: no crear ni modificar código de producción o pruebas Kotlin, no cambiar dependencias/Gradle/módulos y no abrir una rama de implementación.**

## 10. Referencias técnicas

- JTS 1.20.0 [OverlayNGRobust](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/operation/overlayng/OverlayNGRobust.html): secuencia de noding flotante, snapping y snap-rounding; el resultado sigue sujeto a validación contractual.
- JTS 1.20.0 [RobustLineIntersector](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/algorithm/RobustLineIntersector.html) y [Orientation](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/algorithm/Orientation.html): predicados robustos para clasificación de intersecciones de segmentos.
- JTS 1.20.0 [Polygonizer](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/operation/polygonize/Polygonizer.html): requiere linework correctamente noded y expone dangles/cut edges.
- JTS 1.20.0 [OverlayNG](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/operation/overlayng/OverlayNG.html) y [PrecisionModel](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/geom/PrecisionModel.html): precisión explícita y efecto de rejillas fijas.

# Matriz de comandos y derivaciones obligatorias

**Estado:** matriz de impacto propuesta para cerrar G0.4. Distingue invalidación conocida de la política todavía pendiente sobre qué derivaciones deben ser válidas para confirmar cada comando. No autoriza implementación.

## 1. Regla G0.4

Cada comando semántico debe declarar:
- qué invariantes semánticos/topológicos valida;
- qué derivaciones invalida;
- qué derivaciones necesita válidas para poder confirmarse;
- cuáles pueden estar NOT_REQUESTED/PENDING/STALE/FAILED y qué calidad (VALID/DEGRADED/INVALID) tiene cada resultado CURRENT;
- qué diagnósticos son bloqueantes y cuáles no.

No basta con invalidar una caché después de publicar. Si una derivación obligatoria falla, el candidato no se publica. La matriz conserva las reglas aprobadas D4/D5 y el contrato G0.4.

## 2. Matriz de impacto

| Comando/intención | Cambios fuente/relaciones | Derivaciones a invalidar o recalcular | Política bloqueante que falta cerrar |
|---|---|---|---|
| Editar nombre de nivel | BimLevel.name | Ninguna geométrica; actualizar etiquetas/documentación dependiente | No bloquea geometría. |
| Editar elevación de nivel | elevationMm | Bases/coronaciones mundo de muros, posición vertical de huecos, base/coronación de espacios, bandas Z, cuerpos, proyecciones e índice espacial. XY de nodos no cambia. | Definir si una geometría derivada inválida impide confirmar o se publica degradada. |
| Editar altura de nivel | heightMm | Espacios LevelHeight, coronaciones/volúmenes de esos espacios y diagnósticos D5; no cambia muros ni huecos. | Si la altura pasa a null y existen espacios LevelHeight, el validador actual rechaza el candidato (`SPACE_LEVEL_HEIGHT_UNDEFINED`); cambiar esos espacios a `Unconnected(heightMm)` requiere el mismo lote explícito. |
| Mover nodo XY | BimNode.position | Muros incidentes, grupos de encuentro, huecos de esos muros, espacios que referencian nodo/límites, perfiles, regiones, cuerpos, proyecciones e índice | Definir política para un encuentro no resoluble tras el movimiento. |
| Cambiar nivel de nodo/muro | Relaciones levelId | Validación de pertenencia; si es válido, todo derivado vertical/espacial dependiente | El cambio debe rechazarse si rompe la igualdad de nivel o referencias; no reasignar nodos automáticamente. |
| Crear/editar muro | Eje por IDs, base, espesor, altura | Perfil centrado en eje, grupos conectados, bandas Z, regiones/procedencia, cuerpos, proyecciones e índice | Resolver si fallback DEGRADED permite confirmar la edición o si alguna operación exige geometría VALID. |
| Dividir/revertir/fusionar muro | IDs, extremos, offsets y relaciones | Topología, huecos afectados, espacios, contribución por banda, cuerpos y referencias derivadas | Exigir correspondencias explícitas de IDs y transformación de offsets; no usar índices de malla. |
| Crear/editar hueco | Anfitrión, tipo, offset, ancho, alféizar, altura | Perfil recortado solo de contribución anfitriona, bandas, regiones/procedencia y cuerpos del grupo | D4 decide Defined/Unset; política exacta de huecos próximos a uniones, límites y solapes sigue pendiente. |
| Eliminar hueco | ID y relación con anfitrión | Perfil/cuerpo del anfitrión y grupo afectado | Undo/Redo debe restaurar mismo ID y parámetros/origen. |
| Renombrar espacio | BimSpace.name | Etiquetas/listados; ninguna geometría | No bloquea geometría. |
| Crear/editar límites o extensión de espacio | boundaryNodeIds, boundaryWallIds, levelId, verticalExtent | Contorno, área, perímetro, sólido, volumen/superficies y diagnósticos D5 | D5: desajuste con muros no bloquea; contorno inválido sí debe impedir usar el sólido para cantidades. Definir commit semántico frente a INVALID geométrico. |
| Eliminar muro/nodo/nivel | Identidad y relaciones dependientes | Dependencias que sobrevivan a la operación y sus índices | Rechazar si quedan huecos/espacios/nodos dependientes; reasignación/eliminación debe ser comando explícito. |
| Editar documentación/dibujo D6 | Elementos documentales/gráficos | Escena/planta documental; no perfiles ni sólidos constructivos | No invalidar geometría constructiva ni crear topología. |
| Snap/Orto/Polar/rejilla/cámara/selección/estilo | Estado de interacción/vista | Cachés de vista o consultas de interacción, nunca geometría fuente | No crea restricciones persistentes ni cambia documento BIM. |
| Undo/Redo | Comando inverso/directo sobre nueva revisión | Las mismas dependencias que el comando original, recalculadas | Solo mover pilas tras publicación agregada exitosa. |
| Medición/cantidad/volumen | Consulta de derivados | Ninguna mutación; requiere derivaciones válidas y vigentes | Rechazar/inhabilitar si estado no es VALID o revisión/algoritmo no coincide. |
| Picking/snapping 3D | Consulta espacial | Requiere índice válido y vigente; no muta documento | Candidatos deterministas; no seleccionar por índice de malla. |

## 3. Reglas ya vinculantes

- Conectividad por IDs/relaciones; proximidad no crea topología.
- Perfil de muro centrado en eje, extremos perpendiculares, salvo inglete en los
  nodos de dos muros (aprobado el 2026-12-25; límites en `Bim3WallJoins`).
- Huecos recortan solo la contribución del muro anfitrión.
- Hueco UNSET no genera corte/volumen 3D y produce diagnóstico; no inventar alféizar.
- Espacios LevelHeight/Unconnected según D5; discrepancias verticales con muros son no bloqueantes y no provocan autoajuste.
- La geometría derivada se etiqueta por revisión, finalidad y versión de algoritmo; resultados obsoletos son STALE.
- Una derivación DEGRADED no alimenta cantidades ni operaciones que exijan geometría válida.
- Dibujo/documentación D6 no genera geometría constructiva ni topología BIM.

## 4. Decisiones bloqueantes antes de implementar

1. **Matriz de obligatoriedad:** para cada fila, decidir qué derivación es obligatoria para confirmar el comando y qué puede quedar pendiente/degradada.
2. **Política de fallback:** especificar geometría diagnóstica permitida por fallo (por ejemplo, perfiles/prismas individuales no unidos) y prohibir explícitamente su uso para cantidades; nunca mostrarla como unión válida.
3. **Huecos próximos a uniones:** fijar condiciones para rechazo, diagnóstico y fallback, manteniendo el corte exclusivo del anfitrión.
4. **Espacios inválidos:** distinguir fallo semántico de contorno frente a desajuste vertical D5 no bloqueante.
5. **Consultas:** definir cuándo un índice espacial se construye, invalida y se exige.
6. **Undo/Redo:** confirmar que las pilas cambian solo al publicar estado agregado documento+derivaciones.

## 5. Relación con la implementación actual

Los comandos actuales son Put/Remove/Batch; el validador semántico del documento aplica D4/D5 y dominio de producto. No existe aún el kernel que pueda materializar estas derivaciones. El BimChangeSet actual no declara dependencias ni derivaciones requeridas. Esta matriz es un contrato de diseño pendiente, no una descripción de código existente.

## 6. Pruebas

- Una prueba por fila de comando para cambios fuente, dependencias exactas y derivaciones invalidables.
- Pruebas explícitas de cada decisión bloqueante (VALID/DEGRADED/INVALID y commit/rechazo).
- Undo/Redo de cada familia geométrica con regeneración.
- Ningún comando no geométrico invalida innecesariamente sólidos.
- Consultas no aceptan resultados STALE ni de revisión/algoritmo diferente.

## Addendum — precisión de diagnósticos D5

El validador actual compara cotas Z absolutas con igualdad Double. La propuesta refinada compara los parámetros relativos al datum (`baseOffsetMm == 0` y `heightMm == spaceHeightMm`): es igualdad semántica de intervalos, no tolerancia geométrica. Véase `history/BIM_NATIVE_PARAMETER_MATRIX.md`; requiere revisión y pruebas de invariancia ante traslación Z.


## Addendum — ventana UNSET: comando nuevo frente a dato heredado

El comando actual rechaza una ventana nueva con alféizar UNSET, pero permite conservar/reemplazar una ventana preexistente con UNSET; el validador emite warning y el codec v1 representa el estado. Por tanto, la fila de edición de hueco debe distinguir creación nueva (Defined obligatorio) de compatibilidad de datos existentes (preservar UNSET, sin corte 3D y con derivación de cantidades DEGRADED). No normalizar ni inventar el alféizar.

## Propuesta de cierre — qué debe ser obligatorio para confirmar cada comando

**Estado:** recomendación técnica para revisión; no se declara decisión aprobada. Se aplica el principio G0.4: solo se calculan sincrónicamente las derivaciones que la intención realmente consume. No hacer que cada edición reconstruya todos los sólidos del proyecto.

| Familia de intención | Validación/derivación obligatoria antes de publicar | Derivaciones 3D afectadas no consumidas por la intención |
|---|---|---|
| Cambiar nombre/metadata de nivel, muro o espacio | Validador semántico; no recalcular geometría. Rebasar/reutilizar resultados solo si se demuestra que el conjunto de dependencias geométricas no cambió. | Mantener resultado CURRENT únicamente con nueva procedencia de revisión/fingerprint validado; si no se puede demostrar, STALE. |
| Mover nodo o cambiar geometría XY de muro | Validación topológica completa; proyección 2D activa/consumida debe quedar CURRENT. Si el comando solicita vista previa o consulta 3D, derivación constructiva del grupo afectado debe quedar CURRENT y VALID/DEGRADED según finalidad. | Marcar STALE y reconstruir bajo demanda; nunca mostrar como actual ni permitir picking/cantidades. |
| Cambiar espesor, base, altura o perfil de muro | Validador de dominio y relaciones; derivación 3D del muro/grupo solo es obligatoria si el comando consume preview/medición/consulta 3D. La proyección 2D se recalcula solo si ese parámetro afecta la representación activa. | STALE bajo demanda, con dependencias de huecos y bandas Z identificadas. |
| Crear/editar/eliminar hueco | Validación D4 y relación anfitrión; proyección 2D activa actualizada. Si la intención pide cuerpo/preview/medición 3D, recalcular el anfitrión y su grupo. | 3D STALE hasta solicitud. UNSET heredado se conserva y no produce corte; resultado de cantidades DEGRADED. |
| Crear/editar/eliminar espacio | Validación D5/contorno; actualizar proyección de planta y cantidades 2D/área que consuma la intención. Si solicita volumen/sólido, el sólido del espacio debe ser CURRENT y VALID. | Volumen 3D STALE bajo demanda. |
| Cambiar elevación de nivel | Validación de dominio/referencias; actualizar proyecciones verticales activas. La proyección XY pura puede rebasarse si su dependencia excluye Z y se verifica. | Cuerpos, bandas Z y consultas 3D STALE hasta consumo. |
| Cambiar altura de nivel | Validación D5; espacios LevelHeight dependientes deben reevaluarse semánticamente. Si la intención consume volumen de esos espacios, sus sólidos deben ser CURRENT y VALID. | Otros sólidos no dependientes se rebasan solo con fingerprint demostrado; resto STALE. |
| Dividir/revertir/fusionar/recortar/offset (cuando se incorporen) | La operación consume geometría y topología; todas sus derivaciones geométricas de entrada/salida son obligatorias y deben cumplir el contrato de esa operación. | No hay fallback silencioso ni publicación parcial. |
| Editar dibujo/documentación D6 | Validación documental y proyección documental afectada. | Geometría constructiva no se invalida. |
| Undo/Redo | El comando compensatorio sigue la misma matriz de la intención original; no mover pilas hasta publicar el agregado. | Derivaciones no consumidas quedan STALE o se rebasan con fingerprint probado. |
| Medición/cantidad/volumen/consulta espacial/picking/snap 3D | Exigir derivación CURRENT + VALID, misma revisión/fingerprint, finalidad y versión de algoritmo. | DEGRADED/INVALID/STALE/FAILED no participan; devolver diagnóstico explícito. |

### Regla de publicación recomendada

1. Toda mutación pasa validación semántica/topológica antes de publicación.
2. Una proyección que la propia intención o viewport activo consume debe estar CURRENT antes de publicar ese resultado visible. Si se permite diferirla, la vista se marca pendiente y no reutiliza la anterior como actual.
3. Los sólidos/celdas 3D pueden calcularse bajo demanda cuando el comando no los consume. La revisión nueva publica esos resultados como STALE/NOT_REQUESTED; no se permite consultar el snapshot anterior como si perteneciera a la nueva revisión.
4. Si el comando consume una derivación 3D, debe producir resultado CURRENT. VALID se exige para mediciones/cantidades/consultas. DEGRADED solo es admisible para presentación diagnóstica explícita y nunca para cantidades. INVALID o FAILED sin fallback seguro aborta esa intención.
5. Una edición semántica que no consume 3D no debe bloquearse porque una derivación 3D no solicitada no se haya calculado. El usuario debe poder corregir un modelo que hoy tenga derivaciones inválidas.
6. La caché solo se reetiqueta a la nueva revisión si un fingerprint determinista demuestra que todas sus dependencias, reglas, finalidad y versión de kernel siguen idénticas. Si no, STALE.

### Consecuencia arquitectónica

La atomicidad no significa «recalcular todos los sólidos por cada pulsación». Significa que no se publica una salida que la intención consumió si esa salida no es coherente con la revisión. El agregado puede contener derivaciones no solicitadas/obsoletas claramente etiquetadas, mientras las consultas que las necesitan las calculan o esperan.

La matriz debe convertirse en pruebas de commit/rechazo, publicación con derivaciones diferidas, rebase de cachés sin dependencias cambiadas y consultas que rechazan resultados no actuales.

### Aclaración — publicación de proyecciones asíncronas

La proyección 2D activa no tiene que bloquear siempre el commit semántico. La regla recomendada es:

- Si la propia intención consume la proyección (por ejemplo, una operación de edición que necesita validar una previsualización), debe estar CURRENT antes de confirmar.
- Si solo es una vista que se actualizará después del comando, se puede publicar el documento con esa proyección PENDING/STALE; la UI debe retirar la proyección anterior y mostrar estado pendiente, nunca presentarla como correspondiente al documento nuevo.
- Cuando llega el resultado asíncrono, se incorpora al agregado publicado solo si coinciden documentId, revisión, fingerprint de dependencias, finalidad y versión de algoritmo. Esta actualización derivada no incrementa la revisión semántica ni modifica Undo/Redo.
- El mismo principio aplica a cuerpos 3D y BVH: se calculan bajo demanda; consultas que los necesitan esperan o solicitan cálculo y solo consumen CURRENT + VALID.

## Resolución normativa — BIM_3_CONTRACTS_RESOLVED

La matriz de obligatoriedad deja de ser propuesta. La tabla definitiva por intención, las derivaciones obligatorias, la publicación asíncrona, la calidad DEGRADED y la política de historial/guardado están en `BIM_3_CONTRACTS_RESOLVED.md` §2. Esa sección prevalece sobre las columnas históricas que marcaban decisiones pendientes.

Regla definitiva: solo se exige antes de publicar la derivación consumida por la intención. El resto queda PENDING/STALE y nunca se presenta como actual. Consultas de cantidades, volumen, picking y snapping 3D requieren CURRENT + VALID. El fallback DEGRADED es diagnóstico únicamente.

D5: el warning compara parámetros relativos al datum del nivel con `VERTICAL_MATCH_MM = 0.0001 mm`; warning solo por diferencia estrictamente superior. No comparar cotas Z globales ni reutilizar este umbral para geometría.

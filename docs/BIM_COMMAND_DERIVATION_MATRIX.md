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
- Perfil de muro centrado en eje, extremos perpendiculares; sin mitras/biseles en v1.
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

El validador actual compara las bases/coronaciones de muro y espacio con igualdad exacta de `Double` al emitir `SPACE_WALL_VERTICAL_MISMATCH`. D5 aprueba que el diagnóstico sea no bloqueante, pero no fija tolerancia. La política de comparación (exacta o tolerancia vertical específica) debe resolverse con G0.1 antes de implementar el evaluador/kernel; no usar epsilon universal.


## Addendum — ventana UNSET: comando nuevo frente a dato heredado

El comando actual rechaza una ventana nueva con alféizar UNSET, pero permite conservar/reemplazar una ventana preexistente con UNSET; el validador emite warning y el codec v1 representa el estado. Por tanto, la fila de edición de hueco debe distinguir creación nueva (Defined obligatorio) de compatibilidad de datos existentes (preservar UNSET, sin corte 3D y con derivación de cantidades DEGRADED). No normalizar ni inventar el alféizar.

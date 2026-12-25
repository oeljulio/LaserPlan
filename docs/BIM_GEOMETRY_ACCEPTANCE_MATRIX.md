# Matriz de aceptación geométrica BIM-3

**Estado:** especificación del corpus requerido, no evidencia de implementación. Alineada con D11 y G0.1–G0.5 de BIM-0. Un caso solo se considera aprobado cuando existe fixture versionado, ejecución reproducible y oráculo adecuado.

## 1. Niveles de evidencia

Conservar la clasificación de BIM-0:
- `DECLARED`: caso inventariado.
- `MATERIALIZED`: fixture versionado y ejecutable.
- `EXECUTED`: ejecutado con versiones/configuración registradas.
- `ORACLE_VERIFIED`: comparado con oráculo independiente, analítico o metamórfico.
- `APPROVED`: satisface resultado esperado y criterio cuantitativo/semántico.
- `BLOCKED`/`FAILED`: contrato o evidencia ausente, o resultado incorrecto.

Las pruebas experimentales BIM-0 de JTS son test-only. No se etiquetan como ejecución del kernel productivo.

## 2. Contratos geométricos base

- Perfil en planta de muro recto: banda rectangular de espesor centrada en el eje, con extremos perpendiculares al eje.
- Participan en encuentros solo muros conectados por IDs topológicos explícitos. Coincidencia de coordenadas o cruce geométrico no crea conectividad.
- En cada banda Z se unen físicamente perfiles activos; no se suman volúmenes superpuestos ni se asigna propietario exclusivo a una unión.
- Cada región física conserva conjunto exacto, ordenado y sin duplicados de contribuyentes `wallId`, banda Z, revisión y versión de derivación.
- Los huecos recortan solo la contribución del muro anfitrión; no eliminan material aportado por otros muros.
- Geometría inválida/degradada nunca alimenta mediciones ni cantidades que exijan validez.
- Sin mitras/biseles, prioridad de muros, rejilla semántica global ni ajustes automáticos no aprobados.

## 3. Matriz de muros y topología

| ID | Escenario | Variantes obligatorias | Oráculo/resultado esperado |
|---|---|---|---|
| W-001 | Muro aislado | horizontal, vertical, diagonal; longitud corta/larga | Prisma cerrado, volumen = área de perfil × altura; eje y espesor fuente intactos. |
| W-002 | Orientación | invertir start/end y permutar orden de entrada | Geometría equivalente; offset/huecos se interpretan desde el nuevo start solo si el comando de reversión transforma offsets explícitamente. |
| W-003 | Unión L | 90°, distintas longitudes | Unión física sin doble volumen; procedencia exacta. |
| W-004 | Unión T | rama llega a interior del muro | Contribuyentes exactos; una sola región física. |
| W-005 | Unión cruz | cuatro brazos | Sin duplicación de área/volumen ni superficies internas. |
| W-006 | Unión oblicua | ángulo agudo/obtuso y permutaciones | Equivalencia geométrica por permutación; sin slivers no diagnosticados. |
| W-007 | No conectividad | cruce XY sin ID compartido; extremos coincidentes con IDs distintos | No se fusionan ni se atribuye encuentro. |
| W-008 | Espesores distintos | cada brazo con diferente espesor | Perfiles centrados en eje; unión física determinista. |
| W-009 | Bases distintas | baseOffset positivo/negativo si dominio permite; elevaciones diferentes | Partición en bandas; sin conexión volumétrica inventada. |
| W-010 | Alturas distintas | coronaciones coincidentes/no coincidentes | Bandas Z correctas y continuidad de caras exteriores. |
| W-011 | Terminaciones | extremos libres, contacto, solape, final contra lateral | Terminación según contrato; no alterar ejes ni espesor fuente. |
| W-012 | Degeneraciones | longitud cero, espesor/altura no positiva, valores no finitos | Rechazo semántico o diagnóstico según contrato; nunca sólido válido. |
| W-013 | Slivers | separaciones y solapes próximos a tolerancias medidas | Clasificación reproducible; sin fusión por epsilon global arbitraria. |
| W-014 | Entrada determinista | orden de muros, nodos y colecciones permutado | Mismo resultado canónico, atribución y diagnósticos. |

## 4. Bandas Z

| ID | Escenario | Variantes | Oráculo/resultado esperado |
|---|---|---|---|
| Z-001 | Una banda | todos los muros con mismo rango | Una banda no degenerada. |
| Z-002 | Bases escalonadas | dos o más cotas de base | Partición en cotas críticas exactas. |
| Z-003 | Coronaciones escalonadas | alturas distintas | Partición y activación correcta por intervalo completo. |
| Z-004 | Contacto vertical | coronación = base de otro muro | Interfaz compartida sin volumen cero. |
| Z-005 | Bandas disjuntas | cruce XY con rangos Z sin solape | No hay unión volumétrica; ambos sólidos independientes. |
| Z-006 | Bandas estrechas | diferencia menor/cercana a tolerancias | Política G0.1 aplicada; no generar banda no positiva. |
| Z-007 | Tres o más niveles | varias bases/coronaciones | Orden estable, ninguna banda omitida/duplicada. |

## 5. Huecos y anfitrión

| ID | Escenario | Variantes | Oráculo/resultado esperado |
|---|---|---|---|
| O-001 | Puerta | Defined(0), distintos anchos/alturas | Corte desde base real del muro. |
| O-002 | Paso | Defined(0) | Corte de paso sin alféizar inventado. |
| O-003 | Ventana | sill definido y varios niveles | Corte según rango local D4 y zBase real. |
| O-004 | UNSET heredado | ventana sin alféizar | Conserva entidad/símbolo 2D; no genera corte/volumen 3D y emite diagnóstico. |
| O-005 | Límites horizontales | inicio, final, justo dentro/fuera | No clamp; rechazo/diagnóstico según contrato aprobado. |
| O-006 | Límites verticales | sill=0, coronación exacta, excede por tolerancia | Cumplimiento D4; decisión de rechazo/diagnóstico explícita. |
| O-007 | Cerca de unión | hueco termina antes, coincide o atraviesa zona de encuentro | Resolver política de hueco próximo; no modificar silenciosamente otros muros. |
| O-008 | Solape hueco-hueco | separado, tangente, solapado | Validación de anfitrión, diagnósticos estables; no doble corte. |
| O-009 | Muro anfitrión compartido | muro contribuye a unión con otros muros | El corte afecta solo contribución del anfitrión; los otros contribuyentes permanecen. |
| O-010 | Reversión/división anfitrión | reverseWall/splitWall | IDs, offsets, binding y huecos conservados/reasignados por comandos explícitos. |
| O-011 | Cambio de muro | base, altura, espesor, nodo | Revalidación de huecos; nunca desplazamiento/recorte silencioso. |

## 6. Espacios D5 y sólidos

| ID | Escenario | Variantes | Oráculo/resultado esperado |
|---|---|---|---|
| S-001 | Contorno simple | rectángulo, polígono convexo/concavo | Extrusión vertical cerrada; área y volumen analíticos. |
| S-002 | Orientación | anillo horario/antihorario y punto inicial rotado | Misma geometría/área/volumen canónicos. |
| S-003 | VerticalExtent LevelHeight | nivel con altura válida | Base en datum del nivel; coronación derivada de elevación + altura. |
| S-004 | LevelHeight sin altura | heightMm null o se elimina la altura del nivel | Validación semántica rechaza `SPACE_LEVEL_HEIGHT_UNDEFINED`; la operación debe aportar `Unconnected(heightMm)` en el mismo lote o mantener la altura del nivel. No se inventa volumen. |
| S-005 | Unconnected | altura positiva explícita | Altura medida desde datum del nivel, no desde base de muro. |
| S-006 | Diferencia con muros | espacio más alto/bajo que muros | Diagnóstico D5 no bloqueante; sin autoajuste. |
| S-007 | Contorno abierto/auto-intersectado | borde abierto, autointersección, área cero | Rechazo o INVALID; no sólido degradado utilizable en mediciones. |
| S-008 | Islas/puentes | huecos interiores, múltiples contornos, puente | Fuera del contrato D11 v1; rechazo/diagnóstico explícito. |
| S-009 | Límites | nodo/muro ausente, repetido, orden inconsistente | Validación de referencias/topología antes de extruir. |
| S-010 | Volumen | dimensiones pequeñas/grandes dentro del dominio | Finito, positivo y coherente con área × altura. |

## 7. Procedencia, regiones y superficies

- Cada celda/región lleva exactamente los `wallId` que contribuyen a su interior; el conjunto no contiene duplicados y se ordena determinísticamente.
- Delimitación y contribución son relaciones diferentes.
- Una frontera entre regiones no recibe propietario artificial.
- No usar índices de caras/malla como identidad.
- El área/volumen físico se cuenta una sola vez aunque existan múltiples contribuyentes.
- Si no se puede resolver procedencia exacta, el resultado se degrada/invalida con diagnóstico y no se utiliza para cantidades.
- Verificar superficies externas, interfaces internas eliminadas y orientación/cierre de cada sólido.

## 8. Transacciones y estado de derivación

| ID | Escenario | Resultado esperado |
|---|---|---|
| T-001 | Cambio de parámetro válido | Solo dependencias transitivas afectadas se recalculan/invalidadas. |
| T-002 | Cambio que invalida hueco | No publica si el comando requiere geometría válida; si no la consume, aplica política G0.4 con diagnóstico explícito. |
| T-003 | Error booleano/overlay | Ningún resultado parcial se publica como válido. |
| T-004 | Revisión obsoleta | Se descarta o recalcula; nunca sobrescribe revisión nueva. |
| T-005 | Undo/Redo | Nuevas revisiones; geometría reevaluada, no caché histórica ciega. |
| T-006 | Fallo de persistencia | Snapshot en memoria coherente y dirty; archivo anterior/backup íntegro. |
| T-007 | Derivación no solicitada | Estado NOT_REQUESTED; no se presenta como VALID. |
| T-008 | Derivación obsoleta/fallida | STALE/FAILED separado de VALIDITY; mediciones bloqueadas si requieren validez. |

## 9. Metamorfismos y oráculos

- Permutar orden de elementos sin cambiar resultado.
- Invertir orientación de contornos y normalizar.
- Trasladar todos los puntos XY y elevar cotas por constante: medidas/volúmenes invariantes y coordenadas trasladadas.
- Escalar geometría por factor permitido: áreas por factor² y volúmenes por factor³, dentro del dominio numérico.
- Comparar casos rectangulares con fórmulas analíticas independientes.
- Contrastar overlay JTS con un oráculo independiente (compresión de coordenadas/analítico) donde aplique.
- Validar sólidos por cierre, orientación, volumen y ausencia de autointersecciones según el contrato, no solo por que la operación booleana termine sin excepción.

## 10. Consultas espaciales, picking y snapping 3D (D11)

| ID | Escenario | Resultado esperado |
|---|---|---|
| Q-001 | Construcción del índice | Solo geometría VALID requerida; hojas enlazadas a IDs BIM/roles, revisión y versión de kernel. |
| Q-002 | Picking de cara/arista/vértice | Devuelve referencia semántica estable; nunca persiste índice de triángulo/malla. |
| Q-003 | Rayos que impactan varias regiones | Orden y desempate deterministas por regla declarada, distancia y referencia semántica. |
| Q-004 | Snap 3D | Candidatos de extremo, vértice, cara/eje u otras referencias declaradas con tolerancias G0.1; no crea conectividad por sí solo. |
| Q-005 | Geometría DEGRADED/INVALID | No entra en mediciones/picking de edición que exijan validez; se conserva diagnóstico. |
| Q-006 | Índice obsoleto | Revisión/algoritmo no coincidente produce STALE y se descarta/reconstruye. |
| Q-007 | Permutación de entrada | Mismo conjunto y orden de candidatos con el mismo snapshot y configuración. |
| Q-008 | Undo/Redo | Índice anterior no se restaura ciegamente; se regenera o valida contra nueva revisión. |

### Proyecciones geométricas

| ID | Escenario | Resultado esperado |
|---|---|---|
| P-001 | Proyección ortogonal de sólidos | Resultado 2D determinista desde geometría 3D, con referencias a IDs BIM/roles. |
| P-002 | Sección real | Intersección con plano de corte produce contornos de corte; no se confunde con proyección ortogonal. |
| P-003 | Planta documental | Respeta plano/rango de corte y reglas de vista; no se equipara automáticamente a cualquier proyección XY. |
| P-004 | Cambio de plano/altura de corte | Solo invalida proyecciones/secciones dependientes; no altera modelo ni sólidos fuente. |
| P-005 | Proyección sobre geometría inválida/degradada | Conserva estado/diagnóstico; no alimenta cantidades que exijan geometría VALID. |

Los detalles de estructura BVH, heurística de partición, prioridades de empate y tolerancias siguen propuestas técnicas; deben justificarse con perfiles de consulta y corpus, sin añadir dependencias ni abstraer un kernel no aprobado.


## 11. Evidencia y cobertura

La matriz inventaría casos requeridos; no afirma que estén todos materializados. El corpus actual BIM-0 tiene experimentos test-only y cobertura parcial. Antes de cerrar P2:
- convertir cada fila en fixture parametrizado versionado;
- registrar parámetros, resultado esperado, tolerancia, versión JTS/algoritmo y configuración;
- ejecutar pruebas metamórficas y oráculos independientes;
- registrar cobertura y estado de evidencia por ID;
- conservar regresiones de cada fallo;
- no marcar APPROVED por compilación o CI verde si el oráculo del caso no se ejecutó.

## 12. Puerta de cierre

> Texto original de diseño. El estado de evidencia vigente está en §13.

BIM-3 no comienza código hasta que los casos bloqueantes de topología, perfiles, bandas Z, huecos, espacios, procedencia y atomicidad estén materializados, ejecutados y revisados. La revisión especializada se registra como ejecutada o no disponible; nunca se presume.

## Addendum — pruebas de matriz comando × derivación

La aceptación de G0.4 debe cubrir cada fila de `BIM_COMMAND_DERIVATION_MATRIX.md`: derivaciones invalidadas exactas, derivaciones obligatorias, casos de commit/rechazo y estados VALID/DEGRADED/INVALID. El corpus geométrico no debe probar solo resultados booleanos aislados; debe probar la interacción con el historial y la publicación.

## Addendum — fallback, oclusión de huecos e interfaces de bandas

| ID | Escenario | Resultado esperado |
|---|---|---|
| O-012 | Hueco parcialmente ocupado por muro no anfitrión en encuentro | Se recorta solo el anfitrión; la contribución del otro muro permanece; diagnóstico de oclusión y geometría física sin sustracción global. |
| O-013 | Hueco totalmente ocupado por otra contribución | No se elimina el otro muro; diagnóstico de oclusión total, sin presentar abertura visible inexistente. |
| Z-008 | Dos bandas con regiones XY parcialmente solapadas | Se elimina interfaz interna sobre la intersección y se conservan escalones de diferencia simétrica; cuerpo cerrado y volumen sin doble conteo. |
| T-009 | Falla overlay de unión con perfiles individuales válidos | Fallback de prismas individuales no unidos, estado DEGRADED; excluido de cantidades, mediciones y BVH de geometría válida. |
| T-010 | Hueco WINDOW UNSET | No hay corte; diagnóstico; el cuerpo anfitrión no se usa para cantidades hasta resolver el hueco, según política propuesta. |
| T-011 | Fallback visible en viewport | No se selecciona como geometría válida ni se usa para snap/medición; referencia diagnóstica separada. |
| T-012 | Falla de perfil individual sin fallback seguro | INVALID, sin sólido consumible y sin publicación parcial como VALID. |

Estos casos prueban la política propuesta en `BIM_3_PARAMETRIC_DESIGN.md`; requieren ratificación técnica antes de fijar severidades/códigos definitivos.


## Addendum — separar estado de cálculo y calidad G0.4

Los casos de transacción deben comprobar dos ejes distintos: ciclo de vida (NOT_REQUESTED/PENDING/CURRENT/STALE/FAILED) y calidad geométrica del resultado CURRENT (VALID/DEGRADED/INVALID). Un estado de ciclo de vida no se interpreta como calidad. La matriz O-004/O-013 y T-009–T-012 se ejecutará conforme a esta distinción.


## Addendum — compatibilidad WINDOW/UNSET según D4

- O-004/T-010 se limita a ventanas antiguas ya presentes en un documento válido o a fixtures de compatibilidad; no permite crear una ventana nueva con UNSET (el comando actual lo rechaza).
- La lectura/round-trip debe conservar la entidad UNSET y su diagnóstico; no inventar alféizar ni corte.
- Para cantidades, el cuerpo derivado del anfitrión que omite el corte queda DEGRADED para esa finalidad; no se usa como volumen físico completo. La vista diagnóstica puede mostrar el muro sin corte si lo identifica como incompleto.

## Addendum — topología explícita, división y bandas límite

| ID | Escenario | Resultado esperado |
|---|---|---|
| W-015 | T geométrica sin nodo compartido ni división del muro principal | No se crea conectividad ni unión; se diagnostica el cruce/solape desconectado. |
| W-016 | T con muro principal dividido y nodo compartido | Tres segmentos conectados por IDs; perfiles unidos en las bandas Z comunes. |
| W-017 | Cruz con ambos ejes divididos en nodo común | Cuatro brazos conectados; unión física única y procedencia por celdas exacta. |
| W-018 | Dos componentes desconectados con solape XY/Z | No se fusionan topológicamente; conflicto y cantidad física agregada DEGRADED. |
| T-013 | SplitWall con huecos antes/después del corte | Huecos completamente a un lado conservan ubicación física y se remapean a anfitrión/offset correcto. |
| T-014 | SplitWall atraviesa un hueco | Rechazo atómico; no divide ni desplaza el hueco. |
| T-015 | ReverseWall | Misma ubicación física de cada hueco; offset transformado y anfitrión conservado. |
| T-016 | Undo/Redo split/reverse | IDs, nodos, anfitriones, offsets y geometría restaurados exactamente. |
| Z-009 | Banda positiva menor de 1 mm | No se colapsa ni redondea; diagnóstico y estado no válido para cantidades según finalidad. |
| Z-010 | Cotas críticas Double exactamente iguales | Una única frontera; sin banda de ancho cero. |
| Z-011 | Cotas distintas sin punto interior representable | Diagnóstico numérico; no fabricar banda válida. |
| SRC-008 | Celdas adyacentes con distintos conjuntos wallId | Se conserva separación semántica/procedencia; frontera no se publica como cara exterior física. |
| SRC-009 | Hueco anfitrión solapado por otro muro | Solo se resta el anfitrión; la otra contribución permanece y se informa oclusión. |

Estos casos materializan la propuesta de topología, bandas y procedencia de BIM_3_PARAMETRIC_DESIGN.md. No se consideran ejecutados ni aprobados hasta existir fixtures y oráculos.

## Addendum — BVH y picking sobre superficies analíticas

| ID | Escenario | Resultado esperado |
|---|---|---|
| Q-009 | BVH construido desde caras/regiones analíticas | Bounds ligados a revisión/kernel; ray tests resueltos contra planos y contornos, sin malla persistida. |
| Q-010 | Picking de cara exterior | Referencia a rol de cara y conjunto de contribuyentes; no wallId propietario arbitrario. |
| Q-011 | Picking sobre interfaz interna entre celdas | La interfaz no es superficie física seleccionable. |
| Q-012 | Arista/vértice derivado compartido | Referencia derivada con IDs/roles adyacentes; nunca índice de buffer. |
| Q-013 | Cambio de revisión | BVH anterior STALE; no se usa para selección/snapping. |
| Q-014 | Teselación para renderer | Pertenece a BIM-4; no altera IDs, procedencia ni resultados analíticos BIM-3. |

## Addendum — captura explícita de conectividad en el editor

| ID | Escenario | Resultado esperado |
|---|---|---|
| T-017 | Snap a punto interior de un muro | Candidato tipado contiene wallId/estación; no muta documento antes de confirmar. |
| T-018 | Confirmar rama T desde preview | SplitWall + nodo compartido + muro nuevo en una única transacción y revisión. |
| T-019 | Snap a intersección interior de dos muros | La confirmación divide ambos anfitriones y crea un nodo compartido único. |
| T-020 | Cruce visual sin aceptar candidato | No se divide ni conecta ningún muro. |
| T-021 | Cancelar preview de conexión | Sin cambios de documento, IDs, huecos, historial ni persistencia. |
| T-022 | Snap/creación con hueco atravesando el punto de división | La operación se rechaza atómicamente; no divide ni desplaza el hueco. |

## Addendum — unión explícita de nodos

| ID | Escenario | Resultado esperado |
|---|---|---|
| T-023 | JoinNodes de dos nodos mismo nivel/coordenadas exactas | Todas las referencias migran al ID superviviente; no cambia ninguna coordenada. |
| T-024 | JoinNodes de nodos con coordenadas distintas | Rechazo sin mover nodos ni alterar referencias. |
| T-025 | JoinNodes produce eje duplicado o muro degenerado | Rechazo atómico y diagnóstico estable. |
| T-026 | JoinNodes afecta límites de varios espacios | Todos conservan el anillo válido y el mismo ID compartido; Undo/Redo restaura referencias exactas. |
| T-027 | Snap ambiguo a nodos coincidentes con IDs distintos | Preview muestra conflicto; no elige ni une nodos sin confirmación. |

## Addendum — integridad de anfitrión y orientación de muro

| ID | Escenario | Resultado esperado |
|---|---|---|
| T-028 | PutWall sustituye muro existente intercambiando start/end | Rechazo del upsert genérico; se exige ReverseWall explícito. |
| T-029 | ReverseWall con varios huecos | Cada offset se transforma con L-(offset+width); coordenadas físicas, IDs y anfitrión se conservan. |
| T-030 | PutWall cambia startNodeId/endNodeId de muro existente | Rechazo; usar SplitWall/JoinNodes u operación topológica tipada. |
| T-031 | PutWall cambia nivel de muro existente | Rechazo salvo operación explícita de reasignación que migre nodos y dependencias en un lote. |
| T-032 | RehostOpening explícito | Requiere muro destino y ubicación destino explícitos; no se infiere ni se transforma silenciosamente. |
| T-033 | Undo/Redo de ReverseWall/RehostOpening | Restaura posición física, anfitrión, IDs y parámetros exactos. |

## Addendum — solape bidimensional de huecos

| ID | Escenario | Resultado esperado |
|---|---|---|
| O-014 | Huecos con intervalos X/Y solapados positivamente | Rechazo o diagnóstico de solape; ninguna mutación parcial. |
| O-015 | Intervalos longitudinales solapados, intervalos verticales disjuntos | Aceptar ambos huecos si D4/host permite; dos recortes independientes sin intersección. |
| O-016 | Intervalos longitudinales disjuntos, intervalos verticales solapados | Aceptar; no hay solape de área en el plano local. |
| O-017 | Huecos que solo comparten borde horizontal o vertical | No clasificar como solape de área positiva; conservar contacto exacto sin epsilon implícito. |
| O-018 | Hueco WINDOW/UNSET heredado con proyección horizontal coincidente | Preservar el dato y diagnosticar conflicto vertical no resoluble; no inventar sill ni usar cantidades del anfitrión como completas. |
| O-019 | Nuevo hueco sobre intervalo horizontal ocupado por WINDOW/UNSET | Rechazo hasta resolver el hueco heredado; no asumir que están separados en Z. |

## Addendum — robustez real de JTS 1.20.0

| ID | Escenario | Resultado esperado |
|---|---|---|
| NUM-001 | Overlay flotante frente a OverlayNGRobust | Registrar desviación geométrica, topología, slivers y conservación de rasgos; no asumir que robustez equivale a exactitud. |
| NUM-002 | Fallback automático de snapping de OverlayNGRobust | Detectar y medir cambios de coordenadas; rechazar pérdida de rasgo contractual de 1 mm. |
| NUM-003 | OverlayNG con PrecisionModel fijo | Verificar redondeo, fusión/pérdida de rasgos y error por escala; ninguna rejilla se adopta sin evidencia. |
| SRC-010 | Polygonizer con linework no noded | Dangles/cut edges/invalid rings se detectan y diagnostican; no aceptar polígonos parciales silenciosamente. |
| SRC-011 | Polygonizer de arreglo de perfiles correctamente noded | Caras disjuntas, cobertura completa y atribución exacta por wallId frente a oráculo independiente. |
| Q-015 | STRtree usado para consultas 3D | No se acepta como BVH 3D por sí solo; el filtro Z/índice XYZ debe demostrar ray picking correcto. |

## Addendum — cierre, orientación y conectividad de cuerpos

| ID | Escenario | Resultado esperado |
|---|---|---|
| SOL-001 | Cuerpo prismático simple | Caras orientadas hacia fuera; aristas manifold con exactamente dos caras incidentes; volumen analítico correcto. |
| SOL-002 | Cuerpo con anillo interior | Se conserva el hueco; caras laterales interiores orientadas hacia el vacío; no se rellena el anillo. |
| SOL-003 | Celdas adyacentes con solape XY de área positiva | Interfaz horizontal interna eliminada solo en la intersección; cuerpo cerrado y volumen sin doble conteo. |
| SOL-004 | Celdas que solo contactan por arista/punto | Cuerpos separados; diagnóstico no manifold si la finalidad solicita un sólido regular. |
| SOL-005 | T-junction entre parches | Resultado no VALID; se detecta y diagnostica, sin parchear topología. |
| SOL-006 | Cara duplicada/invertida | Rechazo o INVALID; no se publica cuerpo cerrado falso. |
| SOL-007 | Permutar orden de caras/celdas | Misma geometría canónica, orientación, volumen y procedencia. |
| SOL-008 | Teselación de cara analítica | Malla temporal conserva contorno, volumen, orientación y roles; no cambia identidad ni cantidades. |

## Estado del corpus materializado v1

Se materializó un primer corpus concreto de 20 fixtures en `docs/bim3-corpus/v1/fixtures.json`, con resultados en `oracle-results.json` y método en `README.md`. Catorce resultados tienen oráculo matemático independiente; seis verifican contratos/estados.

Esto no significa que la matriz completa esté ejecutada ni que el kernel productivo esté validado. Los casos de la matriz que no aparecen en los fixtures continúan DECLARED. JTS 1.20.0 y el futuro kernel no se ejecutaron en esta revisión.

La interpretación definitiva de topología, bandas, huecos, fallback y tolerancias es `BIM_3_CONTRACTS_RESOLVED.md`.

## 13. Estado de evidencia por fila — PR #9 (kernel de muros)

Sustituye a la nota «Estado del corpus materializado v1» para las filas listadas.
`APROBADA`: prueba con resultado esperado explícito (analítico, metamórfico u
oráculo independiente) ejecutada en GitHub Actions. `PARCIAL`: falta parte de la
fila. `NO IMPLEMENTADA`: fuera del alcance de PR #9, pendiente en BIM-3 o
posterior; no se declara satisfecha. `NO APLICA`: la técnica descrita no se usa.

Configuración: JDK 17, JTS 1.20.0, algoritmo 1, comparaciones exactas salvo la
cota 1e-9 del oráculo de unión oblicua. Pruebas en
`geometry/src/test/.../bim/`. AM = `Bim3AcceptanceMatrixTest`, AD = `Bim3AdversarialCorpusTest`, REF = `Bim3ReferenceCorpusTest`,
WK = `Bim3WallKernelTest`, SK = `Bim3WallSolidKernelTest`, EX = `Bim3ExactInvariantsTest`, TOP = `Bim3TopologyTest`.

Recuento de filas: APROBADA: 58, PARCIAL: 8, NO IMPLEMENTADA: 55, NO APLICA: 5.

| ID | Estado | Evidencia o motivo |
|---|---|---|
| W-001 | APROBADA | AM `W-001`: horizontal, vertical y diagonal, 10 mm a 1 km; volumen exacto, 6 caras, fuente intacta |
| W-002 | APROBADA | AM `W-002` (mismos vértices al invertir, offsets transformados a mano); AD invariancia |
| W-003 | APROBADA | REF `PROFILE-UNION-001`: área 697 500 y atribución exacta |
| W-004 | APROBADA | AM `W-004 W-016 W-017 y SRC-008`: atribución por celda |
| W-005 | APROBADA | REF `PROFILE-UNION-001`; WK `fourWayJunction…` |
| W-006 | APROBADA | AD oblicuos y recintos frente a unión independiente; AM `W-006 y W-014` (permutación) |
| W-007 | APROBADA | AM `W-007`; REF `TOPOLOGY-DISCONNECTED-001` |
| W-008 | APROBADA | AD oráculo ortogonal con espesores 100–300; EX colineales de distinto espesor |
| W-009 | APROBADA | AM `W-009` (base negativa); AD bases escalonadas; REF `Z-010` (elevación) |
| W-010 | APROBADA | AD alturas aleatorias con oráculo de volumen; REF `Z-BANDS-001` |
| W-011 | APROBADA | AM `W-011` (contacto y solape contra lateral); AM `W-001` (extremos libres) |
| W-012 | APROBADA | AM `W-012` (dos pruebas): códigos de rechazo, también con huecos |
| W-013 | APROBADA | Clasificación exacta sin tolerancias: REF `NUM-PRECISION-001`; SK solape/hueco ínfimo y casi colineales |
| W-014 | APROBADA | AM `W-006 y W-014`: resultado sólido completo idéntico, con IDs y diagnósticos |
| W-015 | APROBADA | REF `TOPOLOGY-DISCONNECTED-001` (el documento rechaza el cruce); AD contactos sin nodo |
| W-016 | APROBADA | AM `W-004 W-016 W-017 y SRC-008`: un grupo y un componente sobre muros ya divididos; el comando SplitWall no existe |
| W-017 | APROBADA | AM `W-004 W-016 W-017 y SRC-008` cruz sobre muros ya divididos |
| W-018 | PARCIAL | WK `disconnectedGroupsThatOverlap…`: no se fusionan y se diagnostica, pero el kernel marca INVALID y la fila pide DEGRADED (divergencia más estricta) |
| Z-001 | APROBADA | WK `isolatedWall…` |
| Z-002 | APROBADA | REF `Z-BANDS-001`; AD bases escalonadas |
| Z-003 | APROBADA | REF `Z-BANDS-001`; AD alturas variadas |
| Z-004 | APROBADA | WK `verticallyAdjacentPrisms…` |
| Z-005 | APROBADA | AM `Z-005`: dos cuerpos, volumen exacto, sin diagnósticos |
| Z-006 | APROBADA | REF `Z-NARROW-001`; WK `distinctNearbyZBoundaries…` |
| Z-007 | APROBADA | REF `Z-BANDS-001` (cinco bandas); AD bases escalonadas |
| Z-008 | APROBADA | REF `BODY-INTERFACE-001` |
| Z-009 | APROBADA | REF `Z-NARROW-001`; cantidades siempre deshabilitadas |
| Z-010 | APROBADA | REF `Z-010` |
| Z-011 | APROBADA | AM `Z-011` |
| O-001 | APROBADA | AM `O-001` (dos puertas); WK `definedDoorCutsOnlyItsHost…` |
| O-002 | APROBADA | AM `O-002` |
| O-003 | APROBADA | AM `O-003` (dos pruebas: base negativa y dos niveles) |
| O-004 | APROBADA | WK y SK `UNSET`; AM `O-004` (símbolo de planta); `BimNativeCodecTest.unsetSillIsPersisted…` |
| O-005 | APROBADA | AM `O-005`: extremos exactos, fuera rechazado, comparación decimal |
| O-006 | APROBADA | AM `O-006` (dos pruebas, con decimal de origen); REF `D4` |
| O-007 | APROBADA | AM `O-007`: fin antes (3900), coincidente (3950) y atravesando la zona (4000) |
| O-008 | APROBADA | REF `OPEN-OVERLAP-001`; AD huecos tangentes; AM `O-008` solape parcial |
| O-009 | APROBADA | WK `anotherWallInsideOpening…`; REF `OCCLUSION-001` |
| O-010 | NO IMPLEMENTADA | ReverseWall/SplitWall pendientes |
| O-011 | APROBADA | AM `O-011`: base, altura, espesor y nodo |
| O-012 | APROBADA | REF `OCCLUSION-001` |
| O-013 | APROBADA | AM `O-013`: áreas del anfitrión y del otro muro; REF `OCCLUSION-001` |
| O-014 | APROBADA | REF `OPEN-OVERLAP-001`; `BimModelTest.overlappingOpenings…` |
| O-015 | APROBADA | REF `OPEN-OVERLAP-001`; AM `O-008` |
| O-016 | APROBADA | AD oráculo ortogonal (dos huecos por muro) |
| O-017 | APROBADA | AD `touchingOpenings…` |
| O-018 | APROBADA | AM `O-018 y O-019`: dato conservado, aviso, DEGRADED |
| O-019 | APROBADA | AM `O-018 y O-019`; REF `OPEN-UNSET-001` |
| S-001 | NO IMPLEMENTADA | Sólidos de espacios fuera de PR #9 (BIM-1 solo valida el documento) |
| S-002 | NO IMPLEMENTADA | Sólidos de espacios fuera de PR #9 (BIM-1 solo valida el documento) |
| S-003 | NO IMPLEMENTADA | Sólidos de espacios fuera de PR #9 (BIM-1 solo valida el documento) |
| S-004 | NO IMPLEMENTADA | Sólidos de espacios fuera de PR #9 (BIM-1 solo valida el documento) |
| S-005 | NO IMPLEMENTADA | Sólidos de espacios fuera de PR #9 (BIM-1 solo valida el documento) |
| S-006 | NO IMPLEMENTADA | Sólidos de espacios fuera de PR #9 (BIM-1 solo valida el documento) |
| S-007 | NO IMPLEMENTADA | Sólidos de espacios fuera de PR #9 (BIM-1 solo valida el documento) |
| S-008 | NO IMPLEMENTADA | Sólidos de espacios fuera de PR #9 (BIM-1 solo valida el documento) |
| S-009 | NO IMPLEMENTADA | Sólidos de espacios fuera de PR #9 (BIM-1 solo valida el documento) |
| S-010 | NO IMPLEMENTADA | Sólidos de espacios fuera de PR #9 (BIM-1 solo valida el documento) |
| T-001 | NO IMPLEMENTADA | Sin capa de derivaciones/invalidación |
| T-002 | PARCIAL | El documento rechaza el cambio (AM `O-011`); falta la política G0.4 por intención |
| T-003 | APROBADA | WK fallos de partición, solape y conectividad inyectados |
| T-004 | PARCIAL | `BimModelTest.staleRevisionIsRejected` en comandos; no hay caché de derivaciones |
| T-005 | PARCIAL | `BimModelTest.undoAndRedo…`; la derivación es pura, sin caché |
| T-006 | PARCIAL | `BimNativeFileStoreTest.failedAtomicReplacement…` conserva el destino; no afirma estado dirty ni backup en el mismo fallo |
| T-007 | NO IMPLEMENTADA | No existe estado NOT_REQUESTED |
| T-008 | NO IMPLEMENTADA | No existen estados STALE/FAILED |
| T-009 | APROBADA | REF `FALLBACK-001` |
| T-010 | APROBADA | WK y SK `UNSET` |
| T-011 | NO IMPLEMENTADA | Ningún viewport consume el kernel |
| T-012 | APROBADA | AM `T-012` |
| T-013 | NO IMPLEMENTADA | SplitWall/ReverseWall pendientes |
| T-014 | NO IMPLEMENTADA | SplitWall/ReverseWall pendientes |
| T-015 | NO IMPLEMENTADA | SplitWall/ReverseWall pendientes |
| T-016 | NO IMPLEMENTADA | SplitWall/ReverseWall pendientes |
| T-017 | NO IMPLEMENTADA | Snap tipado y conexión desde el editor pendientes |
| T-018 | NO IMPLEMENTADA | Snap tipado y conexión desde el editor pendientes |
| T-019 | NO IMPLEMENTADA | Snap tipado y conexión desde el editor pendientes |
| T-020 | NO IMPLEMENTADA | Snap tipado y conexión desde el editor pendientes |
| T-021 | NO IMPLEMENTADA | Snap tipado y conexión desde el editor pendientes |
| T-022 | NO IMPLEMENTADA | Snap tipado y conexión desde el editor pendientes |
| T-023 | NO IMPLEMENTADA | JoinNodes pendiente |
| T-024 | NO IMPLEMENTADA | JoinNodes pendiente |
| T-025 | NO IMPLEMENTADA | JoinNodes pendiente |
| T-026 | NO IMPLEMENTADA | JoinNodes pendiente |
| T-027 | NO IMPLEMENTADA | JoinNodes pendiente |
| T-028 | NO IMPLEMENTADA | Comandos topológicos pendientes; hoy `PutWall` aún admite cambiar extremos o nivel |
| T-029 | NO IMPLEMENTADA | Comandos topológicos pendientes; hoy `PutWall` aún admite cambiar extremos o nivel |
| T-030 | NO IMPLEMENTADA | Comandos topológicos pendientes; hoy `PutWall` aún admite cambiar extremos o nivel |
| T-031 | NO IMPLEMENTADA | Comandos topológicos pendientes; hoy `PutWall` aún admite cambiar extremos o nivel |
| T-032 | NO IMPLEMENTADA | Comandos topológicos pendientes; hoy `PutWall` aún admite cambiar extremos o nivel |
| T-033 | NO IMPLEMENTADA | Comandos topológicos pendientes; hoy `PutWall` aún admite cambiar extremos o nivel |
| Q-001 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-002 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-003 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-004 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-005 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-006 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-007 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-008 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-009 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-010 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-011 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-012 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-013 | NO IMPLEMENTADA | BVH, picking y snapping 3D pendientes |
| Q-014 | NO IMPLEMENTADA | Teselación de renderer: BIM-4 |
| Q-015 | NO APLICA | No hay consultas 3D ni STRtree 3D |
| P-001 | NO IMPLEMENTADA | Proyecciones desde sólidos pendientes |
| P-002 | NO IMPLEMENTADA | Proyecciones desde sólidos pendientes |
| P-003 | NO IMPLEMENTADA | Proyecciones desde sólidos pendientes |
| P-004 | NO IMPLEMENTADA | Proyecciones desde sólidos pendientes |
| P-005 | NO IMPLEMENTADA | Proyecciones desde sólidos pendientes |
| NUM-001 | NO APLICA | El kernel de muros no usa overlay JTS ni rejillas; ver desviación §7.1 |
| NUM-002 | NO APLICA | El kernel de muros no usa overlay JTS ni rejillas; ver desviación §7.1 |
| NUM-003 | NO APLICA | El kernel de muros no usa overlay JTS ni rejillas; ver desviación §7.1 |
| SRC-008 | APROBADA | AM `W-004 W-016 W-017 y SRC-008`: caras verticales iguales al perímetro de la unión |
| SRC-009 | APROBADA | REF `OCCLUSION-001` |
| SRC-010 | NO APLICA | No se usa Polygonizer; el arreglo nodea siempre |
| SRC-011 | APROBADA | Sobre el arreglo exacto: EX `coverageRejects…` y AD oráculos |
| SOL-001 | APROBADA | SK `isolatedWall…`; AM `W-001` |
| SOL-002 | APROBADA | AM `SOL-002` |
| SOL-003 | APROBADA | REF `BODY-INTERFACE-001` |
| SOL-004 | APROBADA | REF `BODY-EDGE-001` (arista); AM `SOL-004` (punto); EX contactos |
| SOL-005 | PARCIAL | TOP `tJunctionBetweenPatches…` detecta en el registro; el diagnóstico del kernel no se ejercita |
| SOL-006 | PARCIAL | TOP `duplicatedOrInvertedFace…` y SK `signedVolume…`; el rechazo desde el kernel no se ejercita |
| SOL-007 | APROBADA | AM `W-006 y W-014` |
| SOL-008 | PARCIAL | SK triangulación con hueco; la malla de renderer es BIM-4 |
| §9 metamorfismos | APROBADA | AD (orden, traslación, giro, inversión); AM `MET-009` (elevación y escala) |
| §10 G0.4 comando × derivación | NO IMPLEMENTADA | Sin publicación transaccional de derivaciones |

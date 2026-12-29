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

Estos casos prueban la política propuesta en `history/BIM_3_PARAMETRIC_DESIGN.md`; requieren ratificación técnica antes de fijar severidades/códigos definitivos.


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
| W-018 | Dos componentes desconectados con solape XY/Z | No se fusionan topológicamente; conflicto diagnosticado y resultado INVALID, sin cuerpos consumibles ni cantidad física agregada. |
| T-013 | SplitWall con huecos antes/después del corte | Huecos completamente a un lado conservan ubicación física y se remapean a anfitrión/offset correcto. |
| T-014 | SplitWall atraviesa un hueco | Rechazo atómico; no divide ni desplaza el hueco. |
| T-015 | ReverseWall | Misma ubicación física de cada hueco; offset transformado y anfitrión conservado. |
| T-016 | Undo/Redo split/reverse | IDs, nodos, anfitriones, offsets y geometría restaurados exactamente. |
| Z-009 | Banda positiva menor de 1 mm | No se colapsa ni redondea; diagnóstico y estado no válido para cantidades según finalidad. |
| Z-010 | Cotas críticas Double exactamente iguales | Una única frontera; sin banda de ancho cero. |
| Z-011 | Cotas distintas sin punto interior representable | Diagnóstico numérico; no fabricar banda válida. |
| SRC-008 | Celdas adyacentes con distintos conjuntos wallId | Se conserva separación semántica/procedencia; frontera no se publica como cara exterior física. |
| SRC-009 | Hueco anfitrión solapado por otro muro | Solo se resta el anfitrión; la otra contribución permanece y se informa oclusión. |

Estos casos materializan la propuesta de topología, bandas y procedencia de history/BIM_3_PARAMETRIC_DESIGN.md. No se consideran ejecutados ni aprobados hasta existir fixtures y oráculos.

## Addendum — BVH y picking sobre superficies analíticas

| ID | Escenario | Resultado esperado |
|---|---|---|
| Q-009 | BVH construido desde caras/regiones analíticas | Bounds ligados a revisión/kernel; ray tests resueltos contra planos y contornos, sin malla persistida. |
| Q-010 | Picking de cara exterior | Referencia a rol de cara y conjunto de contribuyentes; no wallId propietario arbitrario. |
| Q-011 | Picking sobre interfaz interna entre celdas | La interfaz no es superficie física seleccionable. |
| Q-012 | Arista/vértice derivado compartido | Referencia derivada con IDs/roles adyacentes; nunca índice de buffer. |
| Q-013 | Cambio de revisión | BVH anterior STALE; no se usa para selección/snapping. |
| Q-014 | Teselación para renderer | Pertenece a BIM-4; no altera IDs, procedencia ni resultados analíticos BIM-3. |

Desde el 2026-12-25, por decisión del usuario, el punto se fija al soltar sin paso de confirmación; solo se pregunta cuando hay varios nodos coincidentes (T-017 a T-019, T-021 y T-035).

## Addendum — captura explícita de conectividad en el editor

| ID | Escenario | Resultado esperado |
|---|---|---|
| T-017 | Snap a punto interior de un muro | Candidato tipado contiene wallId/estación; no muta documento antes de soltar el dedo. |
| T-018 | Soltar en una rama T desde preview | SplitWall + nodo compartido + muro nuevo en una única transacción y revisión. |
| T-019 | Snap a intersección interior de dos muros | Al soltar se dividen ambos anfitriones y crea un nodo compartido único. |
| T-020 | Muro dibujado a través de otro | El existente sigue entero y el nuevo queda en dos muros independientes unidos en el cruce (decisión del usuario, 2026-12-25). |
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
| T-034 | Trifurcación Y de tres ramas a 150 mm | La proyección comparte el arreglo planar exacto del kernel y conserva la unión sin doble área ni solapes. |
| T-035 | Cruce concurrente de tres anfitriones | Al soltar se dividen todos los anfitriones en el mismo nodo; una selección parcial se rechaza atómicamente. |
| T-036 | Grupos topológicos distintos con solape XY y cotas Z disjuntas | La proyección conserva ambas regiones separadas; no las fusiona por coincidencia en planta. |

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

**Retirada del kernel de sólidos (2026-12-28).** `Bim3WallSolidKernel`, su
topología (`Bim3Topology`) y sus pruebas (SK y TOP) se eliminaron. Donde esta
sección los cite, la evidencia vigente es la partición del kernel de muros
(volumen de celdas, calidad y diagnósticos).

Sustituye a la nota «Estado del corpus materializado v1» para las filas listadas.

- `APROBADA`: al menos un caso del **corpus de aceptación v4** con resultado
  esperado explícito, ejecutado en GitHub Actions.
- `NO IMPLEMENTADA`: depende de funciones fuera del alcance de PR #9. No se
  declara satisfecha y **no tiene fixture de aceptación**, así que §11 sigue
  incumplido para esas filas. Puede conservar evidencia parcial, que no la
  aprueba.
- `NO APLICA`: la técnica descrita no se usa.

**Corpus v7** (v6 con esquinas de dos muros en inglete; v6: v5 más regresiones de trifurcación Y, cruces multi-anfitrión y proyecciones de grupos con cotas Z disjuntas): `geometry/src/test/kotlin/.../bim/Bim3AcceptanceCases.kt`, un
caso parametrizado por ID (`Bim3AcceptanceCorpusTest`). Cada caso declara
parámetros, resultado esperado y oráculo. Configuración registrada: kernel 1,
proyección de planta 2, JTS 1.20.0, JDK 17, comparación exacta. `Bim3AcceptanceTraceabilityTest` falla
si las filas `APROBADA` no coinciden exactamente con las cubiertas por casos, si
queda alguna fila sin estado o si cambia la configuración. La evidencia fuera del corpus principal incluye `T-006`, `T-017`–`T-022`,
`T-027` y `T-035` en `:app`; `T-034` y `T-036` están en `:geometry`.

AD = `Bim3AdversarialCorpusTest`, REF = `Bim3ReferenceCorpusTest`, SK =
`Bim3WallSolidKernelTest`, EX = `Bim3ExactInvariantsTest`, TOP =
`Bim3TopologyTest` son evidencia complementaria.

Recuento de filas: APROBADA: 86, NO IMPLEMENTADA: 31, NO APLICA: 12 (129 filas con ID; las filas de sección §9 y §10 no se cuentan).

| ID | Estado | Evidencia o motivo |
|---|---|---|
| W-001 | APROBADA | Corpus `W-001/horizontal-corto`, `W-001/vertical-largo`, `W-001/diagonal-corto`, `W-001/diagonal-largo`, `W-001/seis-caras` |
| W-002 | APROBADA | Corpus `W-002/inversion`. AD invariancia |
| W-003 | APROBADA | Corpus `W-003/ele` |
| W-004 | APROBADA | Corpus `W-004/te` |
| W-005 | APROBADA | Corpus `W-005/cruz` |
| W-006 | APROBADA | Corpus `W-006/permutacion`. AD oblicuos frente a unión JTS independiente |
| W-007 | APROBADA | Corpus `W-007/nodos-distintos` |
| W-008 | APROBADA | Corpus `W-008/espesores`. AD espesores 100–300; EX |
| W-009 | APROBADA | Corpus `W-009/bases`. AD bases escalonadas |
| W-010 | APROBADA | Corpus `W-010/alturas`. AD alturas aleatorias |
| W-011 | APROBADA | Corpus `W-011/contacto-lateral`, `W-011/solape-lateral` |
| W-012 | APROBADA | Corpus `W-012/degeneraciones` |
| W-013 | APROBADA | Corpus `W-013/separacion-una-decima`, `W-013/rasgo-un-milimetro`. REF `NUM-PRECISION-001`; SK casi colineales |
| W-014 | APROBADA | Corpus `W-006/permutacion` |
| W-015 | APROBADA | Corpus `W-015/sin-nodo` |
| W-016 | APROBADA | Corpus `W-004/te`, `W-016/un-grupo`. muros ya divididos |
| W-017 | APROBADA | Corpus `W-005/cruz`, `W-016/un-grupo`. muros ya divididos |
| W-018 | APROBADA | Corpus `W-018/desconectados-solapados`. INVALID, más estricto que la redacción original (DEGRADED); ver nota bajo la tabla |
| Z-001 | APROBADA | Corpus `Z-001/una-banda` |
| Z-002 | APROBADA | Corpus `Z-002/bases-escalonadas` |
| Z-003 | APROBADA | Corpus `Z-003/coronaciones` |
| Z-004 | APROBADA | Corpus `Z-004/interfaz-de-area`, `Z-004/solo-arista` |
| Z-005 | APROBADA | Corpus `Z-005/disjuntas` |
| Z-006 | APROBADA | Corpus `Z-006/banda-estrecha` |
| Z-007 | APROBADA | Corpus `Z-007/cinco-bandas` |
| Z-008 | APROBADA | Corpus `Z-008/interfaz-interna` |
| Z-009 | APROBADA | Corpus `Z-006/banda-estrecha` |
| Z-010 | APROBADA | Corpus `Z-010/cotas-iguales` |
| Z-011 | APROBADA | Corpus `Z-011/no-representable` |
| O-001 | APROBADA | Corpus `O-001/puertas` |
| O-002 | APROBADA | Corpus `O-002/paso` |
| O-003 | APROBADA | Corpus `O-003/base-negativa`, `O-003/varios-niveles` |
| O-004 | APROBADA | Corpus `O-004/unset` |
| O-005 | APROBADA | Corpus `O-005/limites-horizontales` |
| O-006 | APROBADA | Corpus `O-006/limites-verticales`, `O-006/decimal-de-origen` |
| O-007 | APROBADA | Corpus `O-007/antes`, `O-007/coincide`, `O-007/atraviesa` |
| O-008 | APROBADA | Corpus `O-008/separados`, `O-008/tangentes`, `O-015/cotas-disjuntas`, `O-014/solape-de-area` |
| O-009 | APROBADA | Corpus `O-009/anfitrion-compartido` |
| O-010 | APROBADA | Corpus `O-010/dividir-e-invertir` |
| O-011 | APROBADA | Corpus `O-011/cambio-de-muro` |
| O-012 | APROBADA | Corpus `O-012/oclusion-parcial`, `O-012/areas` |
| O-013 | APROBADA | Corpus `O-013/oclusion-total` |
| O-014 | APROBADA | Corpus `O-014/solape-de-area` |
| O-015 | APROBADA | Corpus `O-015/cotas-disjuntas` |
| O-016 | APROBADA | Corpus `O-016/offsets-disjuntos`. AD oráculo ortogonal |
| O-017 | APROBADA | Corpus `O-008/tangentes`, `O-017/borde-horizontal`. AD `touchingOpenings…` |
| O-018 | APROBADA | Corpus `O-018/unset-solapado` |
| O-019 | APROBADA | Corpus `O-018/unset-solapado` |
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
| T-001 | APROBADA | Corpus `T-001/dependencias`. **Sin granularidad por grupo:** solo derivación y nivel; editar un muro recalcula todos los grupos de muros |
| T-002 | APROBADA | Corpus `T-002/publicacion`. Complementarios sin fila: `T-002/comando-rechazado`, `T-002/comando-sin-geometria`. Ningún comando de la app declara aún esa exigencia |
| T-003 | APROBADA | Solo garantía negativa del kernel (nota bajo la tabla): corpus `T-003/fallos-de-overlay`, fallos de overlay planar inyectados. No cubre publicación |
| T-004 | APROBADA | Corpus `T-004/revision-obsoleta` |
| T-005 | APROBADA | Corpus `T-005/undo-redo` |
| T-006 | APROBADA | `:app` `BimEditorViewModelTest.saveFailureKeepsDocumentDirtyAndPreviousFilesIntact`; `BimNativeFileStoreTest` |
| T-007 | APROBADA | Corpus `T-007/no-solicitada` |
| T-008 | APROBADA | Corpus `T-008/ciclo-y-calidad`. **Sin consumidor de mediciones:** se demuestra el bloqueo en `usability`/`groupUsability`; la app no mide ni calcula cantidades |
| T-009 | APROBADA | Corpus `T-009/fallback` |
| T-010 | APROBADA | Corpus `O-004/unset` |
| T-011 | NO IMPLEMENTADA | Ningún viewport consume el kernel |
| T-012 | APROBADA | Solo garantía negativa del kernel (nota bajo la tabla): corpus `T-012/sin-fallback`, `INVALID` y sin cuerpos. No cubre publicación |
| T-013 | APROBADA | Corpus `T-013/huecos-a-cada-lado`, `T-013/oblicuo-3-4-5`. Oblicuo irracional: rechazo (`SPLIT/estacion-irracional`) |
| T-014 | APROBADA | Corpus `T-014/corte-en-hueco` |
| T-015 | APROBADA | Corpus `T-015/invertir` |
| T-016 | APROBADA | Corpus `T-016/undo-redo` |
| T-017 | APROBADA | `:app` `BimEditorConnectionTest.axisSnapOffersATypedCandidateWithoutChangingTheDocument` |
| T-018 | APROBADA | `:app` `BimEditorConnectionTest.releasingOnAnAxisSplitsAndCreatesInOneRevision` |
| T-019 | APROBADA | `:app` `BimEditorConnectionTest.releasingOnACrossingSplitsBothHostsWithOneSharedNode`. Muros en planta cruzados sin solape vertical; cruce sin punto exacto: rechazo |
| T-020 | APROBADA | `:app` `BimEditorConnectionTest.crossingAWallSplitsTheNewOneIntoTwoIndependentWalls` |
| T-021 | APROBADA | `:app` `BimEditorConnectionTest.cancellingThePreviewLeavesNoTrace` |
| T-022 | APROBADA | `:app` `BimEditorConnectionTest.connectingThroughAnOpeningIsRejectedAtomically` |
| T-023 | APROBADA | Corpus `T-023/union-exacta` |
| T-024 | APROBADA | Corpus `T-024/posiciones-distintas` |
| T-025 | APROBADA | Corpus `T-025/eje-duplicado`. El muro degenerado no es construible desde un documento válido |
| T-026 | APROBADA | Corpus `T-026/varios-espacios` |
| T-027 | APROBADA | `:app` `BimEditorConnectionTest.coincidentNodesAreNotJoinedWithoutAnExplicitChoice` |
| T-028 | APROBADA | Corpus `T-028/upsert-invertido` |
| T-029 | APROBADA | Corpus `T-015/invertir` |
| T-030 | APROBADA | Corpus `T-030/upsert-extremos` |
| T-031 | APROBADA | Corpus `T-031/upsert-nivel` |
| T-032 | APROBADA | Corpus `T-032/cambio-de-anfitrion` |
| T-033 | APROBADA | Corpus `T-033/undo-redo` |
| T-034 | APROBADA | `:geometry` `BimPlanProjectorTest.trifurcationYUsesExactPlanarGroupFromKernel` |
| T-035 | APROBADA | `:app` `BimEditorConnectionTest.releasingOnATripleCrossingSplitsEveryHost` |
| T-036 | APROBADA | `:geometry` `BimPlanProjectorTest.topologicallySeparateWallsAtDisjointHeightsRemainSeparateInPlan` |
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
| SRC-008 | APROBADA | Corpus `W-004/te`, `W-005/cruz` |
| SRC-009 | APROBADA | Corpus `O-012/oclusion-parcial`, `O-012/areas` |
| SRC-010 | NO APLICA | No se usa Polygonizer; el arreglo nodea siempre |
| SRC-011 | APROBADA | Corpus `W-005/cruz`. sobre el arreglo exacto; EX `coverageRejects…` |
| SOL-001 | NO APLICA | Kernel de sólidos BIM-3 retirado el 2026-12-28: la app nunca lo consumió |
| SOL-002 | NO APLICA | Kernel de sólidos BIM-3 retirado el 2026-12-28: la app nunca lo consumió |
| SOL-003 | NO APLICA | Kernel de sólidos BIM-3 retirado el 2026-12-28: la app nunca lo consumió |
| SOL-004 | NO APLICA | Kernel de sólidos BIM-3 retirado el 2026-12-28: la app nunca lo consumió |
| SOL-005 | NO APLICA | Kernel de sólidos BIM-3 retirado el 2026-12-28: la app nunca lo consumió |
| SOL-006 | NO APLICA | Kernel de sólidos BIM-3 retirado el 2026-12-28: la app nunca lo consumió |
| SOL-007 | NO APLICA | Kernel de sólidos BIM-3 retirado el 2026-12-28: la app nunca lo consumió |
| SOL-008 | NO IMPLEMENTADA | Teselador de renderer: BIM-4, como Q-014. `doubleMesh()` publica caras poligonales; el triangulador exacto solo sirve a la validación y no garantiza el sentido 3D |
| §9 metamorfismos | APROBADA | Corpus `MET-009/escala-y-elevacion`, `W-006/permutacion`, `W-002/inversion`; AD (traslación y giro) |
| §10 G0.4 comando × derivación | NO IMPLEMENTADA | La publicación existe desde P3.2; falta una prueba por cada fila de `BIM_COMMAND_DERIVATION_MATRIX.md` |

**Nota sobre `W-018`.** La redacción original pedía `DEGRADED`. El kernel marca
`INVALID` porque el volumen físico agregado de dos muros que se solapan sin
relación topológica no está definido: no es una aproximación de menor calidad.
`DEGRADED` se reserva para una representación diagnóstica derivada de perfiles
cuando falla la unión (contratos §6). Los contratos §8 («cantidades físicas
agregadas no se presentan como válidas») se cumplen; no se relaja nada.

**Alcance de `T-003` y `T-012` (decidido).** Están `APROBADA`
**exclusivamente como garantías negativas del kernel**: ante un fallo de
derivación, el kernel no entrega la geometría afectada como `VALID`. La
aprobación no cubre la parte de «publicar» del texto de esas filas: no existe
capa de publicación transaccional, ni estados de derivación, ni consumidores.
Definición exacta en `BIM_3_CONTRACTS_RESOLVED.md` §2.5.

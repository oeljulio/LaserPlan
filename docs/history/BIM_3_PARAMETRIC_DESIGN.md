# BIM-3 — Diseño técnico propuesto del kernel constructivo paramétrico

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** propuesta de diseño previa a implementación. BIM-3 continúa NO INICIADA. Este documento adapta su diseño al contrato transversal paramétrico y desarrolla el alcance arquitectónico D11; no aprueba código, dependencias, módulos, cambios de Gradle ni amplía BIM-3 a todas las categorías D11.

## 1. Objetivo y límites

BIM-3 debe producir geometría constructiva 3D válida para **muros verticales, huecos y espacios**, desde los objetos BIM nativos existentes y sus parámetros/relaciones. No será un generador de sólidos anónimos ni una biblioteca de primitivas desconectada del documento.

Se conserva:
- Kotlin/JVM puro en `:geometry`, unidades internas mm y JTS 1.20.0 encapsulado para 2D según D11.
- Documento BIM único, identidades semánticas, comandos, transacciones, ChangeSet, Undo/Redo y persistencia local.
- Contratos G0.1–G0.6 de BIM-0: precisión, robustez, bandas Z, perfiles, atribución, validez y publicación atómica.
- Separación entre modelo semántico, derivación geométrica, persistencia, UI y representación.

Fuera del primer alcance BIM-3: losas, pilares, cubiertas y escaleras como categorías productivas completas; renderer/edición 3D Filament de BIM-4; editor paramétrico visual D7; motor genérico de restricciones; representación normativa/documentación; importación legacy e intercambio IFC.

## 2. Arquitectura de ejecución

Flujo propuesto:

1. El usuario o herramienta emite una intención/comando semántico.
2. El procesador crea un candidato inmutable del documento.
3. El evaluador paramétrico determina parámetros y relaciones dependientes afectados.
4. Los validadores de categoría comprueban invariantes de muro, hueco y espacio.
5. El kernel constructivo recibe objetos y referencias semánticas validadas; calcula perfiles, uniones, recortes y sólidos.
6. Los resultados se validan geométrica y topológicamente, con atribución a IDs BIM y diagnósticos.
7. El procesador publica documento y resultado derivado como una única revisión coherente, o descarta íntegramente el candidato.

Los algoritmos geométricos no escriben parámetros fuente ni editan el documento. La geometría derivada es inmutable, versionada y reconstruible. Un fallo no deja sólidos parciales visibles como válidos.

## 3. Contratos por categoría del primer alcance

### 3.1 Muro vertical nativo

Fuente semántica actual: `BimWall`, nodos inicial/final compartibles, nivel, `baseOffsetMm`, `thicknessMm` y `heightMm`.

Debe derivarse:
- eje espacial 3D desde nodos XY y base Z real;
- perfil transversal rectangular centrado en el eje y extremos perpendiculares, conforme al contrato G0.2 ratificado en BIM-0; no introducir justificaciones excéntricas ni mitras/biseles en v1 sin nueva decisión;
- volumen vertical con límites explícitos;
- terminaciones y encuentros coordinados con muros conectados;
- contribución geométrica con propietario `wallId` y subregiones atribuibles.

La longitud es derivada del eje, no un segundo parámetro fuente independiente mientras no se defina una restricción de longitud conductora. El cambio de posición de nodo, nivel, desfase, espesor o altura invalida las derivaciones dependientes.

No asumir que compartir una coordenada crea conectividad. La topología procede de IDs y comandos semánticos; cualquier split/merge necesario conserva correspondencias de identidad y relaciones según contrato explícito.

### 3.2 Hueco nativo anfitrionado

Fuente semántica actual: `BimOpening`, `hostWallId`, tipo, offset longitudinal, ancho, altura y estado de alféizar.

El hueco conserva su identidad y relación con el muro. Su posición vertical se interpreta conforme a D4: `sillHeightMm` respecto de la base real del muro (`level.elevationMm + baseOffsetMm`); no se persiste Z absoluta. Puertas/pasos y ventanas respetan los estados definidos por D4, incluido UNSET en datos antiguos.

Debe derivarse un perfil de corte y un recorte real del volumen anfitrión. Cambiar eje, longitud, base, altura o espesor del muro obliga a reevaluar todos sus huecos. Cambiar anfitrión o posición es una operación semántica explícita, nunca una reasignación implícita.

Huecos fuera de límites, incompatibles, solapados o próximos a un encuentro sin resolución definida se rechazan o diagnostican conforme a política que se cierre. No producir recortes parciales.

### 3.3 Espacio nativo

Fuente semántica actual: `BimSpace`, secuencia ordenada de nodos y muros límite, nivel y extensión vertical D5.

El contorno, área, volumen y superficies son derivados. La extensión vertical LevelHeight o Unconnected sigue D5; la altura del espacio es independiente de la de los muros delimitadores. Las discrepancias producen diagnósticos derivados; no se recortan ni estiran automáticamente los muros o el espacio.

La derivación debe validar cierre, orientación, autointersecciones, referencias y consistencia de límites, y preservar los IDs de los muros/nodos que contribuyen al contorno.

## 4. Topología, uniones y bandas Z

Antes de implementar deben definirse y probarse:
- conectividad explícita por identidad topológica;
- encuentros L, T, cruz y oblicuos;
- muros con espesores, alturas, bases y niveles diferentes;
- solapes verticales, contactos y cruces XY con bandas Z disjuntas;
- terminaciones libres y compartidas;
- división de eje/muro, atribución y preservación de IDs;
- huecos en extremos y próximos a uniones;
- casos degenerados, tolerancias y diagnósticos.

Unión topológica, unión de volúmenes y representación gráfica son conceptos coordinados pero distintos. No utilizar sumas nominales de áreas ni uniones 2D como sustituto de la geometría 3D. No introducir mitras/biseles ni reglas de prioridad sin especificación y pruebas.

## 5. Evaluación paramétrica y ChangeSet

El contrato transversal de `BIM_PARAMETRIC_OBJECT_CONTRACT.md` gobierna las mutaciones. Para BIM-3, como mínimo:
- cambio de nodo → muros incidentes → huecos de esos muros → espacios dependientes → geometría afectada;
- cambio de nivel/elevación → muros, huecos y espacios referidos;
- cambio de muro → sus derivaciones y huecos anfitrionados;
- cambio de límite de espacio → contorno y cantidades derivadas;
- eliminación de anfitrión o límite → rechazo o comando explícito de reasignación/eliminación dependiente.

El ChangeSet debe identificar cambios fuente, dependencias reevaluadas, relaciones afectadas, entidades topológicas creadas/eliminadas y derivaciones invalidadas. El Undo/Redo opera sobre el estado semántico y regenera geometría.

## 6. Versionado y cachés

Cada resultado derivado debe identificar documento/revisión, versión de categoría/reglas y versión del algoritmo geométrico. Las cachés son descartables; nunca se guardan como fuente de verdad ni se utilizan si sus claves no coinciden. La persistencia evolucionada se especifica en `BIM_NATIVE_FORMAT_EVOLUTION.md`; BIM-3 no debe crear su propio formato paralelo.

## 7. Corpus y aceptación

El plan de pruebas debe incluir:
- muros aislados y conectados, perfiles y bandas Z;
- uniones L/T/cruz/oblicuas y variantes de espesor/altura/base;
- huecos de cada tipo, límites, alféizares D4, extremos y encuentros;
- espacios cerrados, inválidos, dependencias de límites y D5;
- cambio paramétrico que propaga a múltiples objetos;
- preservación de IDs, relaciones y atribución;
- rechazo transaccional y rollback sin geometría parcial;
- determinismo de regeneración entre ejecuciones;
- invalidación de caché por revisión/algoritmo;
- Undo/Redo con reevaluación;
- regresión del corpus BIM-0;
- independencia JVM/Android y ejecución offline.

Los criterios numéricos de tolerancia deben derivarse de los contratos BIM-0 y de los casos de prueba; no se establece una epsilon universal.

## 8. Puertas de entrada antes de código

BIM-3 no debe iniciar implementación hasta que:
1. el contrato transversal paramétrico esté revisado y sus decisiones técnicas críticas aprobadas;
2. la evolución del formato nativo y migración v1 estén diseñadas y aprobadas;
3. se cierre el diseño de topología, perfiles, bandas Z, uniones, terminaciones y huecos;
4. exista corpus de aceptación con invariantes y resultados esperados;
5. se confirme el alcance incremental de BIM-3 sin incluir D7 ni BIM-4;
6. la revisión independiente (Nemotron, si está disponible) haya examinado contratos, casos límite y estrategia de pruebas sin sustituir al agente principal.

Hasta cumplir estas puertas, el trabajo permitido es investigación, especificación, auditoría y revisión documental; no cambios de código.

## Addendum — correspondencia con los contratos existentes

El modelo actual ya aporta snapshots inmutables, entidades tipadas y comandos transaccionales, pero `BimChangeSet` solo registra `changedElementIds` directos y los comandos actuales son Put/Remove/Batch. El diseño BIM-3 requiere ampliar la trazabilidad de dependencias, parámetros, relaciones y geometría invalidada; no asumir que ya existe. Orto/Polar de `BimAngularConstraint` son restricciones temporales, no parte del evaluador persistente. Las recomendaciones concretas están en `BIM_PARAMETRIC_TECHNICAL_DECISIONS.md`.

## Contratos comunes y separación D7

BIM-3 debe consumir el contrato nativo y la matriz de dependencias de `BIM_PARAMETRIC_OBJECT_CONTRACT.md` y `BIM_NATIVE_PARAMETER_MATRIX.md`. No implementa el editor ni el evaluador de definiciones D7; la frontera y capacidades autorizadas se especifican en `BIM_D7_NATIVE_INTEGRATION.md`. Las instancias D7 podrán consumir anfitriones/huecos nativos en BIM-6, mediante comandos del núcleo, sin otorgar acceso topológico.

## Puertas de entrada y pruebas

La lista consolidada de criterios para cerrar geometría, topología, persistencia, evaluación y corpus de aceptación está en `BIM_PARAMETRIC_ROADMAP.md` (P0–P2 y puerta final BIM-3).

## Addendum de precisión contractual tras revisión G0.2/D4/D5 (2026-12-23)

- **Perfil de muro:** no queda pendiente decidir si se centra en el eje. G0.2 ya ratificó perfil rectangular centrado en el eje y extremos perpendiculares; BIM-3 debe implementarlo tal cual. Justificaciones excéntricas, mitras y biseles no entran en v1.
- **Huecos `UNSET`:** conservar entidad y representación 2D; no generar corte ni volumen 3D hasta resolver el alféizar y emitir diagnóstico. `Defined(v)` se mide desde `zBase = level.elevationMm + wall.baseOffsetMm`. Puertas/pasos son `Defined(0)` y ventanas nuevas requieren valor definido, según D4.
- **Espacios:** contorno planar simple cerrado, sin islas interiores, puentes ni booleanas 3D generales. Base en el datum del nivel; `LevelHeight` solo puede derivarse si `BimLevel.heightMm` está disponible y es válida; `Unconnected(heightMm)` mide desde el datum del nivel. Las discrepancias con muros son diagnósticos D5 no bloqueantes y no provocan ajustes automáticos.
- **Atomicidad:** BIM-3 debe cumplir el pipeline de G0.4, concretado en `BIM_TRANSACTION_DERIVATION_CONTRACT.md`; no basta con que el procesador de comandos valide el documento si la geometría obligatoria falla posteriormente.
- **Corpus:** los casos concretos están enumerados en `BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`. La evidencia test-only BIM-0 no se considera kernel productivo.

## Addendum — consultas espaciales y proyecciones BIM-3 (D11)

D11 incluye en BIM-3 las bases geométricas para proyección/representación y consultas 3D deterministas (BVH, picking y snapping), aunque el renderer y la edición 3D pulida pertenecen a BIM-4.

- El índice espacial se construye solo desde derivaciones geométricas válidas y se etiqueta con documento/revisión, versión del kernel y finalidad. Es una caché derivada descartable, nunca autoridad ni identidad.
- Las hojas del índice referencian IDs BIM y roles/subregiones semánticas estables. No se exponen índices de triángulo/cara de malla como identidad persistente.
- Picking y snapping 3D deben producir candidatos deterministas en milímetros; desempates por distancia/tolerancia y reglas semánticas explícitas, nunca por orden incidental de mapas o buffers. El contrato concreto de prioridades/tolerancias debe derivarse de G0.1 y quedar probado antes de implementación.
- Un índice asociado a otra revisión/versión se marca STALE y no puede alimentar selección, medición ni edición actual.
- La proyección ortogonal, la sección geométrica real y la planta documental conservan semánticas distintas según `BIM_VIEWS_AND_REPRESENTATION.md`. BIM-3 proporciona geometría/proyección consultable; no implementa estilos, anotación documental completa ni renderer Filament.
- Las consultas no mutan el documento. Una operación de edición convierte el candidato seleccionado en un comando BIM común y transaccional.

## Addendum — contrato de salida geométrica constructiva

La salida intermedia debe mantener la descomposición aprobada en BIM-0, sin introducir B-rep general ni una malla como fuente de verdad:

1. **Perfil 2D por muro y banda:** polígono(s) resultantes del perfil centrado en eje y de los huecos válidos que afectan a la contribución de ese muro.
2. **Región física por banda Z:** celda/región planar disjunta con conjunto exacto de `wallId` contribuyentes, relaciones de delimitación y fronteras compartidas.
3. **Celda prismática:** región planar + intervalo Z semiabierto con tratamiento explícito de tapa superior; volumen analítico y caras de frontera derivables.
4. **Cuerpo derivado:** agrupación de celdas conectadas con interfaces internas consolidadas; volumen/superficies computables sin doble contabilización.
5. **Representación de consumo:** proyección, consulta espacial y, cuando BIM-4 lo solicite, teselación/escena para renderer. La teselación es efímera y no aporta identidad BIM.

Cada salida conserva revisión de origen, ámbito, finalidad, versión de algoritmo/configuración, estado de validez y diagnósticos. Las identidades derivadas son deterministas dentro de la revisión/configuración y se basan en geometría canónica, banda y contribuyentes; no son IDs persistentes de documento. Caras, aristas o piezas se refieren mediante ID BIM + rol/referencia derivada estable, nunca por índice de buffer.

**Pendiente de cerrar antes de código:** representación exacta de anillos/celdas, canonicalización, continuidad de caras entre bandas, orientación/cierre de superficies, unión de celdas en cuerpos, clasificación de caras exteriores/interiores y teselación determinista. Estas decisiones deben demostrarse con el corpus y no pueden ampliar el alcance a booleanas 3D generales.

## Addendum — requisito G0.1 de procedencia numérica

BIM-3 usa entrada manual de los parámetros nativos actuales: preservar el valor Double en mm, incluyendo décimas explícitas, a través de comandos, historial y codec. No se exige texto literal ni metadatos de importación/BLE, que quedan fuera de alcance. Antes de introducir esas fuentes, conservar su valor/resolución reportados y evolucionar el formato si es necesario. Véase `BIM_NUMERIC_PROVENANCE_AUDIT.md`.

## Addendum — tolerancia de diagnóstico vertical D5

El código actual compara cotas Z absolutas con igualdad Double. La propuesta refinada es comparar los parámetros relativos al datum del nivel (`baseOffsetMm == 0` y `heightMm == spaceHeightMm`), porque el diagnóstico expresa igualdad semántica de intervalos y no una proximidad geométrica. Está documentada en `BIM_NATIVE_PARAMETER_MATRIX.md`; falta revisión/ratificación y pruebas de invariancia ante traslación Z. No introducir epsilon universal.

## Addendum — política propuesta de validez, fallos y fallback

Esta política concreta G0.1/G0.2/G0.4 para revisión; no se marca como aprobada hasta cerrar el corpus:

- **VALID:** todas las derivaciones exigidas por la finalidad están completas, cerradas y validadas. Puede alimentar cantidades, mediciones, picking/snapping y representación.
- **DEGRADED:** el documento semántico es válido, pero una derivación constructiva no pudo resolverse o existe un dato geométrico requerido sin definir. Puede mostrarse solo como referencia diagnóstica; queda excluida de cantidades, mediciones y consultas espaciales que exigen geometría válida.
- **INVALID:** el dato fuente/contorno/topología no admite una representación segura y no existe fallback geométrico fiel. No se publica como geometría consumible.
- **STALE:** resultado de otra revisión o versión de algoritmo; nunca se presenta como vigente.

### Fallback recomendado

1. Si falla el overlay de una unión pero los perfiles individuales son válidos, mostrar prismas individuales no unidos del grupo afectado, con diagnóstico visible y estado DEGRADED. No presentarlos como unión resuelta ni introducirlos en BVH/cantidades.
2. Si falla el corte de un hueco por conflicto geométrico, mantener sin recortar la contribución del muro anfitrión como fallback diagnóstico; no sustraer material de otros muros. Si ni el perfil anfitrión es válido, no producir fallback 3D.
3. Un hueco WINDOW con alféizar UNSET conserva la entidad/símbolo 2D y no genera corte. Se recomienda marcar como DEGRADED el cuerpo anfitrión para cantidades mientras ese hueco no pueda ubicarse; no interpretar el prisma completo como volumen real medible.
4. Un espacio con contorno inválido se rechaza por validación semántica. `LevelHeight` sin altura declarada se rechaza (`SPACE_LEVEL_HEIGHT_UNDEFINED`); cambiarlo a `Unconnected` exige comando explícito. Un `SPACE_WALL_VERTICAL_MISMATCH` D5 es warning no bloqueante y no autoajusta geometría.
5. Un fallback nunca modifica parámetros, IDs, topología ni valores fuente. No se persiste ni se confunde con un resultado válido.

### Huecos próximos a uniones

La operación se realiza sobre la contribución del muro anfitrión antes de la unión física por banda. Las contribuciones de otros muros permanecen; si ocupan parte del vacío del hueco, se conserva esa materia y se emite diagnóstico de oclusión (propuesta: `OPENING_PARTIALLY_OCCLUDED` o `OPENING_FULLY_OCCLUDED`). La oclusión no es por sí misma una boolean 3D fallida. Solo si la partición 2D no conserva los invariantes se degrada al fallback anterior. No usar una distancia arbitraria a la unión; cualquier umbral adicional requiere tolerancia G0.1 y evidencia.

### Interfaces entre bandas

Para bandas adyacentes con regiones XY Pᵢ y Pᵢ₊₁, la interfaz horizontal interna se elimina sobre la intersección Pᵢ ∩ Pᵢ₊₁; las zonas de diferencia simétrica Pᵢ △ Pᵢ₊₁ forman escalones expuestos. Las caras exteriores superior/inferior se conservan según límites del cuerpo. Esta regla debe verificarse con fixtures de bandas escalonadas, contactos exactos y regiones parcialmente solapadas.

**Pendiente de decisión:** aceptar/revisar esta política de estados y fallback, definir si el estado DEGRADED se propaga al cuerpo completo o solo a la contribución/ámbito afectado, y fijar los códigos/severidades diagnósticos estables.


## Addendum — reconciliación G0.1 y estados G0.4

Para BIM-3 la entrada de parámetros es manual sobre los campos nativos existentes: conservar el valor Double en mm, admitir la entrada explícita de 0,1 mm y no redondear. No se exige guardar el texto literal ni ceros finales. Importación/BLE quedan fuera de BIM-3; su valor y resolución de origen deberán persistirse antes de introducir esas vías, con evolución de formato si v1 no basta. Véase `BIM_NUMERIC_PROVENANCE_AUDIT.md`.

Los estados G0.4 se modelan en dos ejes: ciclo de vida/actualidad (NOT_REQUESTED, PENDING, CURRENT, STALE, FAILED) y calidad de un resultado CURRENT (VALID, DEGRADED, INVALID). La calidad se asigna a una derivación y finalidad concreta, nunca al elemento BIM global. Véase `BIM_TRANSACTION_DERIVATION_CONTRACT.md`.


## Addendum — alcance exacto de WINDOW/UNSET (D4)

La auditoría del comando confirma la distinción de D4: una ventana nueva requiere `Defined`; una ventana preexistente puede conservar `Unset` al cargar/reemplazar datos antiguos. El validador del documento lo conserva como warning `OPENING_SILL_UNSET`, y el codec v1 puede serializarlo. No tratar UNSET como una vía normal de creación nueva ni como error que obligue a eliminar el elemento heredado.

Para derivación: UNSET no aporta cotas Z ni corte. La entidad y símbolo 2D permanecen. La geometría del anfitrión sin ese corte no es una representación física completa para cantidades; su resultado de derivación debe ser DEGRADED para la finalidad de cantidades, aunque pueda ofrecerse una representación diagnóstica. No propagar un estado global al elemento BIM ni degradar muros no relacionados. La política de estado pertenece al resultado/alcance derivado y su finalidad.

## Addendum — propuesta algorítmica de topología, bandas y procedencia (pendiente de ratificación)

Esta propuesta concreta los contratos sin fijar todavía tolerancias numéricas ni una implementación JTS específica.

### A. Componentes topológicos

1. Construir el grafo de muros usando exclusivamente `startNodeId`/`endNodeId`; una arista representa un `BimWallId` y los nodos compartidos definen conectividad.
2. Formar componentes conexos por IDs. No agrupar por proximidad, intersección XY ni igualdad de coordenadas.
3. Un encuentro T o cruz sobre el interior de un muro recto requiere que ese muro esté dividido en segmentos que referencien el nodo de encuentro. Un segmento recto no contiene nodos topológicos interiores.
4. Si perfiles de componentes topológicamente desconectados se solapan en XY/Z, no unirlos como un encuentro. Emitir diagnóstico de conflicto geométrico no conectado; las cantidades físicas agregadas no pueden declararse VALID mientras el solape no se resuelva. Las cantidades por elemento deben identificarse como brutas y no sumarse como volumen físico neto.

### B. Operaciones topológicas mínimas para T/cruz

El kernel necesita que el modelo pueda expresar la división semántica que exige el grafo. Se recomienda incorporar al contrato de comandos geométricos (aunque la UI pueda llegar en una entrega posterior):

- `SplitWall` en un nodo existente o punto explícito del eje; el punto debe estar dentro del segmento y ambos segmentos resultantes respetan el mínimo de longitud del dominio.
- Conservar el ID original para el tramo desde el start original hasta el nodo de división; el segundo tramo recibe un ID nuevo explícito. Ambos heredan nivel, base, espesor y altura.
- Remapear huecos por intervalo completo: si `offset + width <= splitDistance`, permanecen en el tramo original; si `offset >= splitDistance`, pasan al segundo con `offset' = offset - splitDistance`; si atraviesan la división, rechazar la operación. No dividir ni desplazar huecos automáticamente.
- `ReverseWall` conserva el ID, intercambia start/end y transforma cada offset mediante `offset' = wallLength - (offset + width)`. El valor sill/altura no cambia.
- El ChangeSet registra IDs creados/eliminados y correspondencias; Undo/Redo restaura IDs, anfitriones y offsets exactos.
- No se permite eliminar un nodo de grado superior a los segmentos que se están modificando ni fusionar a través de una rama T/cruz.

La fusión de segmentos se deja fuera del kernel BIM-3 mínimo salvo necesidad demostrada; si se añade, solo puede fusionar segmentos contiguos compatibles sin ramas y con remapeo explícito de huecos.

### C. Partición por bandas Z

1. Obtener cotas críticas finitas de bases/coronaciones de muros y límites verticales de huecos definidos, usando fórmulas D4 y un orden de cálculo único.
2. Ordenar las cotas y colapsar solo valores Double exactamente iguales. No aplicar epsilon global ni rejilla semántica para fusionar cotas.
3. Formar intervalos positivos consecutivos. Clasificar elementos por un punto interior de cada intervalo; las bandas se tratan como semiabiertas para clasificación, mientras las celdas sólidas resultantes conservan caras de cierre compartidas.
4. Un muro está activo si el punto interior cae estrictamente dentro de su rango Z; un hueco definido recorta su anfitrión en las bandas estrictamente interiores a su rango vertical. Los límites exactos no crean volumen.
5. Una banda positiva menor de 1 mm queda fuera del objetivo de rasgo mínimo G0.1: no se colapsa ni redondea silenciosamente; produce resultado DEGRADED/INVALID según pueda conservarse fielmente y según finalidad.
6. Si dos cotas distintas no admiten un punto interior representable en Double, la banda no se declara válida; se emite diagnóstico numérico.

La política de bandas semiabiertas y el tratamiento de bandas submilimétricas deben ratificarse contra los casos Z del corpus; no son una tolerancia geométrica aprobada.

### D. Procedencia por celdas de contribución

La unión física por sí sola pierde la atribución por muro. Se propone una partición XY por conjuntos constantes de contribuyentes:

- Primero construir la contribución efectiva de cada muro en la banda, restando únicamente los huecos definidos de ese anfitrión.
- Dividir la unión en celdas cuyas regiones interiores tengan exactamente el mismo conjunto ordenado de `wallId`.
- Una vía candidata es construir el arreglo de límites/nodos de los perfiles con operaciones robustas 2D y clasificar cada cara interior contra los perfiles efectivos; otra es una partición incremental por intersección/diferencia en orden estable de wallId. Elegir entre ambas con el corpus y perfil de rendimiento, no por intuición.
- Agrupar celdas disjuntas con igual conjunto de contribuyentes solo si la estructura conserva su separación y límites.
- El sólido físico se construye a partir de la unión de las celdas, sin contar dos veces su interior. Las fronteras entre celdas con distinta procedencia no se convierten en caras exteriores del sólido.
- Un hueco recorta la contribución anfitriona antes de la unión. Si otro muro ocupa esa zona, su contribución permanece y se informa oclusión parcial/total; no se ejecuta una sustracción global.
- Las referencias de región/celda son derivadas, ligadas a revisión/banda/algoritmo; nunca sustituyen IDs BIM ni se persisten como autoridad. No se exige identidad de región entre revisiones distintas.

### E. Consecuencia para cantidades

- Volumen físico del conjunto conectado: medir la unión una sola vez.
- Volumen atribuido por contribuyente: no repartir arbitrariamente una zona solapada entre muros; informar conjuntos de contribuyentes o cantidades brutas separadas según contrato.
- Componentes desconectados que se solapan: conflicto, no unión topológica. El total físico agregado se degrada hasta resolver el conflicto.
- Cualquier pérdida de atribución, celda solapada, cara interna expuesta o volumen doble invalida la salida para cantidades.

### F. Pruebas que deben materializarse

T-013 splitWall conserva huecos antes/después/atravesando el corte; T-014 reverseWall preserva ubicación física de huecos; T-015 Undo/Redo de split/reverse conserva IDs y offsets; W-015 T con muro principal no dividido no se conecta por cruce XY; W-016 T/cross después de split explícito se conecta; W-017 dos componentes desconectados con solape físico generan conflicto sin unión; Z-009 bandas menores de 1 mm no se colapsan; Z-010 cotas exactamente iguales se deduplican; Z-011 cotas distintas no representables generan diagnóstico; SRC-008 dos celdas con conjuntos de contribuyentes distintos no se fusionan semánticamente.

## Addendum — consultas 3D sin convertir la malla en requisito de BIM-3

Para el alcance BIM-3 (muros rectos, huecos y espacios de contorno lineal), se recomienda que picking/snapping/BVH operen sobre las superficies analíticas derivadas de celdas prismáticas, no sobre una teselación obligatoria:

- Cada cara exterior es una región planar acotada con plano, contorno 2D, rango y referencias semánticas/roles; aristas y vértices se derivan de sus límites.
- El BVH indexa bounds de caras/regiones/elementos, etiquetados con revisión, kernel y finalidad. La intersección exacta se resuelve contra la representación analítica del objeto candidato.
- Caras internas entre celdas se eliminan del conjunto de superficies físicas consultables. Una frontera de procedencia interna no se convierte en superficie seleccionable.
- Una cara/edge/vertex derivada referencia conjunto de contribuyentes y roles, no un wallId propietario arbitrario ni un índice de triángulo.
- Picking devuelve candidatos semánticos; la UI aplica selección. Snapping devuelve referencias candidatas y nunca crea conectividad.
- La teselación determinista para Filament se deja a BIM-4. Si BIM-3 necesita triangulación para un algoritmo concreto, debe justificarse como representación temporal y no como requisito del modelo ni del índice.

Esta separación evita adelantar el renderer y reduce el riesgo de usar índices de malla como identidad. Las tolerancias de ray picking/snap y reglas de desempate siguen pendientes de corpus y configuración por finalidad.

## Addendum — auditoría de la captura de encuentros desde el editor

La inspección de `BimSnapEngine`, `BimSnapCandidate` y `BimWallEditorCommands.create` confirma una limitación funcional relevante:

- El snap actual calcula intersecciones entre ejes de muros existentes, pero no ofrece un candidato de proyección a un punto interior de un único muro.
- `BimSnapCandidate` conserva `kind` y `sourceIds`, pero no una referencia tipada/estación lineal de anfitrión.
- La fábrica de creación reutiliza IDs de nodo explícitamente seleccionados o crea nodos nuevos; no divide un muro existente ni comparte automáticamente un nodo interior.
- Por tanto, una intersección visual o una coordenada coincidente no basta para construir un T/cross topológicamente conectado desde el editor actual. Esto es coherente con la regla de no inferir conectividad, pero deja pendiente la herramienta explícita de conexión.

### Contrato recomendado de snap topológico

1. Añadir candidatos semánticos diferenciados para punto sobre eje de muro e intersección de ejes, con referencias tipadas a `wallId` y estación `offsetFromStartMm`; para una intersección, conservar todas las referencias de muros implicados.
2. El candidato es solo una sugerencia hasta que el usuario lo acepta como extremo de la nueva pared. La previsualización debe identificar visualmente que la operación conectará/dividirá los muros referenciados.
3. Al aceptar un extremo sobre el interior de un muro, emitir una única transacción que divide ese muro y crea la rama usando el mismo nodo.
4. Si el punto aceptado es una intersección interior de dos o más muros, dividir cada segmento implicado en ese punto y compartir un único nodo entre todos los tramos y la nueva rama.
5. Si el candidato coincide con un nodo BIM existente, reutilizar ese nodo sin dividir de nuevo.
6. Si el usuario solo cruza visualmente un muro sin aceptar un candidato de conexión, no dividir ni conectar.
7. Si la operación no puede remapear todos los huecos/relaciones sin ambigüedad, rechazarla completa y explicar qué referencia impide la división.

Este contrato hace explícita la diferencia entre snap geométrico y unión topológica. El flujo de arrastre ya existente puede conservarse; debe ampliar su candidato/preview y su comando final para expresar la intención de conexión.

### Aceptación de la herramienta

- El marcador de preview identifica muro(s) anfitrión(es), punto y operación de división.
- Cancelar el gesto no muta documento ni IDs.
- Confirmar crea un nodo compartido, divide los anfitriones y crea la rama en un único Batch transaccional.
- Undo restaura muros originales, huecos, espacios, IDs y offsets; Redo reproduce exactamente la unión.
- Una intersección no aceptada como snap sigue sin conexión.

## Addendum — unión explícita de nodos coincidentes

La topología por ID también exige resolver el caso de extremos coincidentes con identidades distintas. Dos nodos con las mismas coordenadas no están conectados por sí solos. Se recomienda un comando explícito `JoinNodes`:

- El usuario selecciona los nodos a conectar; no se ejecuta por detección automática de proximidad.
- Requisito inicial seguro: mismo nivel y coordenadas X/Y exactamente iguales. Si difieren, primero debe ejecutarse un movimiento explícito o una conexión con posición objetivo que se someta a tolerancia aprobada; JoinNodes no desplaza geometría.
- El comando recibe el ID superviviente explícito; todas las referencias de muros y límites de espacios se reescriben a ese ID en un único candidato.
- Rechazar si crea un muro degenerado, duplicidad de ejes, contorno de espacio inválido o cualquier relación contradictoria.
- Eliminar IDs absorbidos solo tras comprobar que no quedan referencias; ChangeSet/Undo conserva la correspondencia completa.
- Si un candidato de snap representa un extremo coincidente con varios nodos distintos, la UI debe mostrar el conflicto y ofrecer conexión explícita; no elegir uno silenciosamente.

### Resolución de punto de encuentro con varios anfitriones

Al confirmar una intersección interior de varios muros, la operación compuesta debe resolver una única posición común, validar el residuo respecto a cada eje con la tolerancia de coordenadas aprobada y dividir todos los anfitriones en el mismo nodo. Si uno ya tiene un nodo endpoint, se reutiliza como superviviente; si existen varios nodos endpoint coincidentes, se unen explícitamente primero. Si no puede demostrarse la coincidencia dentro de la tolerancia aprobada, se rechaza la conexión sin modificar ningún eje.

## Addendum — proteger la topología frente a upserts genéricos

La inspección de `BimCommandProcessor` muestra que `PutWall` sustituye el muro completo por ID y valida el documento resultante, pero no transforma offsets de huecos si se intercambian `startNodeId`/`endNodeId`. Una reversión puede ser semánticamente válida para el validador y, aun así, mover físicamente los huecos porque `offsetFromStartMm` permanece igual. El mismo upsert permite cambiar relaciones topológicas sin un comando que exprese la intención.

Contrato recomendado para BIM-3:

- Para un muro existente, el upsert genérico no puede cambiar `startNodeId`, `endNodeId` ni `levelId`. Esas operaciones requieren comandos semánticos dedicados.
- `ReverseWall` intercambia extremos y transforma todos los offsets de huecos con `L - (offset + width)`; conserva sus posiciones físicas, anfitrión e IDs.
- `SplitWall` transforma anfitriones/offsets conforme al contrato anterior y rechaza huecos atravesados.
- Cualquier reasignación de anfitrión de hueco requiere una operación explícita con muro destino y nueva ubicación; no se realiza como efecto lateral de `PutWall`.
- Cambios de base/espesor/altura mantienen el eje y relaciones; el núcleo revalida límites de huecos y emite diagnósticos sin corregirlos.
- Los comandos inversos de Reverse/Split/Join deben ser operaciones tipadas que restauren exactamente topología, IDs y offsets. No depender de un `PutWall(previous)` genérico que eluda las precondiciones.

Esto no reabre BIM-1: define una restricción de evolución para que BIM-3 no herede una API de sustitución que puede alterar relaciones sin expresar su semántica. Antes de implementar debe decidirse si `PutWall` queda limitado a creación/restauración interna o si se divide en comandos de creación y actualización.

## Addendum — auditoría de solape de huecos en el plano local del muro

La inspección de `BimDocumentValidator` muestra que `OPENINGS_OVERLAP` compara solo los intervalos longitudinales `[offset, offset + width]` y no considera el intervalo vertical `[sill, sill + height]`. Por ello rechaza dos huecos con proyección horizontal coincidente aunque estén separados verticalmente. D4 define posición vertical de huecos, pero no se encontró una decisión aprobada que prohíba esa configuración.

**Propuesta:** definir solape en el plano local del muro como intersección de área positiva entre rectángulos `[offset, offset + width] × [sill, sill + height]`. Dos huecos solo se solapan si hay intersección positiva en ambos ejes; contacto exacto por borde no es solape. No usar coordenadas Z globales para esta comparación.

- Ventanas nuevas, puertas y pasos tienen alféizar definido conforme a D4.
- Un hueco heredado WINDOW/UNSET no tiene intervalo vertical conocido. Si su intervalo horizontal se solapa con otro hueco, no puede probarse la ausencia de conflicto: preservar el dato heredado con diagnóstico y degradar la geometría anfitriona para cantidades; rechazar una nueva apertura conflictiva hasta resolver el UNSET.
- No desplazar, recortar, fusionar ni corregir huecos automáticamente.
- Si se decide mantener la regla actual más restrictiva (sin solape horizontal alguno), debe aprobarse explícitamente como restricción de producto y documentarse; no presentarla como intersección geométrica real.

La decisión afecta al validador semántico y al kernel, por lo que debe cerrarse antes de BIM-3.

## Addendum — contraste técnico con JTS 1.20.0 (documentación oficial)

Investigación de la API oficial de la versión ya fijada por D11:

- `OverlayNGRobust` intenta primero precisión flotante, después estrategias de snapping con tolerancia automática creciente y finalmente snap-rounding con escala automática; si agota las estrategias, propaga la excepción topológica. Por tanto, "robust" no significa que preserve automáticamente todos los rasgos de 1 mm del producto: cada resultado debe contrastarse con el corpus y medirse frente a la entrada. No tratar su tolerancia automática como tolerancia de producto.
- `OverlayNG` admite un `PrecisionModel` explícito; cualquier rejilla fija puede redondear coordenadas, por lo que su uso debe permanecer condicionado a evidencia G0.1/G0.5 y a la escala de la operación.
- `Polygonizer` requiere linework correctamente noded y expone dangles, cut edges e invalid ring lines. Si se usa para la partición de procedencia, esos resultados deben inspeccionarse y convertirse en diagnósticos; no aceptar silenciosamente una colección parcial de polígonos.
- `STRtree` es un índice R-tree 2D, query-only después de construido. Puede ayudar a consultas planimétricas por banda, pero no satisface por sí solo el BVH 3D exigido por D11. BIM-3 necesita un índice espacial con bounds XYZ (propuesta: BVH propio Kotlin/JVM sobre caras/celdas analíticas), o una composición explícita de índice XY + filtro Z cuya corrección se demuestre.

Consecuencia recomendada:
1. Mantener `OverlayNGRobust` como candidato de operación 2D encapsulada, no como garantía contractual.
2. Comparar OverlayNG flotante, OverlayNGRobust y precisión fija solo en fixtures que midan desviación, slivers, conectividad y rasgos de 1 mm.
3. Si Polygonizer participa en el arreglo de contribuyentes, exigir noding completo y cero errores no explicados; contrastar cada cara con un oráculo independiente.
4. No usar STRtree 2D como sustituto nominal de BVH 3D.

Fuentes oficiales:
- [JTS 1.20.0 OverlayNGRobust](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/operation/overlayng/OverlayNGRobust.html)
- [JTS 1.20.0 OverlayNG](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/operation/overlayng/OverlayNG.html)
- [JTS 1.20.0 Polygonizer](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/operation/polygonize/Polygonizer.html)
- [JTS 1.20.0 STRtree](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/index/strtree/STRtree.html)
- [JTS 1.20.0 UnaryUnionNG](https://locationtech.github.io/jts/javadoc/org/locationtech/jts/operation/overlayng/UnaryUnionNG.html)

## Addendum — invariantes de superficies y cuerpos derivados

Para cerrar la salida geométrica sin introducir un B-rep general, se propone una representación limitada a parches planares derivados de celdas prismáticas:

- **Cara analítica:** plano, contorno 2D con anillos interior/exterior, orientación, banda/intervalo y referencias de procedencia/roles. No contiene un índice de triángulo.
- **Arista derivada:** segmento entre vértices geométricos canónicos, con referencias a caras incidentes y contribuyentes; no es una entidad BIM.
- **Vértice derivado:** punto de intersección/cambio de contorno con referencias de aristas/caras adyacentes; no es un nodo BIM salvo que exista relación explícita.
- **Cuerpo:** componente conectado por caras de área positiva. Contactos solo por arista o punto no fusionan cuerpos; se diagnostican como contacto no manifold si la finalidad requiere un sólido regular.
- **Orientación:** las normales de las caras exteriores apuntan hacia fuera. En cada arista manifold de un cuerpo cerrado deben incidir exactamente dos caras con orientación coherente; no se aceptan T-junctions ni caras duplicadas.
- **Interfaces:** caras entre celdas de bandas adyacentes se eliminan únicamente sobre el área de intersección XY; las diferencias simétricas forman escalones expuestos. Las fronteras de procedencia internas no se exponen como caras físicas.
- **Agujeros/anillos interiores:** se conservan como contornos interiores y generan las superficies laterales correspondientes; no se rellenan por simplificación.
- **Cantidades:** volumen analítico de celdas disjuntas, contado una sola vez; área de superficie calculada desde caras exteriores consolidadas. La suma de volúmenes de contribuyentes no sustituye al volumen físico de la unión.

La teselación, si se necesita en BIM-4, se deriva de estas caras analíticas. La triangulación no puede cambiar volumen, contornos, orientación ni procedencia; tampoco puede definir identidad semántica.

## Autoridad de contratos resueltos

Los addenda históricos que identificaban pendientes de matriz de derivaciones, SplitWall/ReverseWall/JoinNodes, conexión del editor, solape de huecos, bandas Z, interfaces, fallback y tolerancias quedan resueltos por `docs/BIM_3_CONTRACTS_RESOLVED.md`. Ese documento es la referencia normativa de entrada a BIM-3 y prevalece sobre propuestas previas en este diseño.

El corpus semilla ejecutable como datos (no código) está en `docs/bim3-corpus/v1/`. Sus oráculos se validaron independientemente, pero JTS y el kernel productivo aún no se han ejecutado.

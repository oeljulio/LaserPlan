# BIM-3 P4 — comandos topológicos y conexión de muros

Implementación de `BIM_3_CONTRACTS_RESOLVED.md` §3, §4 y §2.4 en una sola etapa,
autorizada por el usuario el 2026-12-25. Sustituye a la propuesta
`BIM_3_P4_TOPOLOGY_PROPOSAL.md`. El estado de CI y de la prueba física está en la
PR; BIM-3 sigue abierta.

## 1. Arquitectura

Todo vive en `:geometry`; `:app` solo previsualiza y confirma. No hay módulos,
dependencias ni cambios de formato (schema v2 intacto).

| Pieza | Función |
|---|---|
| `BimCommands` | `SplitWall`, `ReverseWall`, `JoinNodes`, `RehostOpening`; restricciones de upsert; inversos por comparación de snapshots |
| `BimChangeSet` | Cambios tipados de elementos y parámetros, relaciones, dependientes, correspondencias, derivaciones invalidadas y exigidas, diagnósticos y versión de reglas |
| `BimExactAxis` (`BimExactGeometry`) | Aritmética decimal exacta: punto sobre eje, longitud, intersección |
| `BimContactGuard` | Rechaza penetraciones sin nodo compartido creadas por un cambio de conectividad |
| `BimWallConnection` | Candidatos tipados de §4 y composición de un único comando |
| `BimDerivationCoordinator` | Aplica a Undo/Redo las derivaciones exigidas por la operación original |

## 2. Reglas de exactitud

No se ajusta ni se aproxima geometría. Las coordenadas `Double` se leen por su
decimal más corto, como en el kernel.

- **Punto de corte:** exactamente sobre el eje. En ejes alineados siempre existe.
  En oblicuos se busca el parámetro decimal más fino representable; si no hay, se
  rechaza. Con el punto exacto, los dos tramos tienen la misma dirección
  primitiva y por tanto las mismas caras: la unión no cambia. Esto resuelve el
  riesgo R1 de la propuesta sin aceptar quiebros.
- **Offsets:** `offset - s` (división) y `L - (offset + anchura)` (inversión)
  solo si `s` o `L` son decimales exactos; si son irracionales y afectan a un
  hueco, se rechaza. La clasificación a cada lado del corte compara cuadrados y
  es exacta siempre.
- **Cruce de ejes:** se conecta solo si su punto tiene coordenadas exactas.
- **Procedencia:** un offset recalculado queda sin procedencia (desconocida); los
  parámetros de muro se copian al tramo nuevo; Undo restaura los registros.
- **Captura:** el editor registra los puntos nuevos a 0,001 mm (no modifica los
  existentes). Es lo que permite dividir después muros oblicuos.
- **Validador:** un hueco está fuera del muro solo si lo dicen la comparación
  exacta y la `Double`; solo amplía lo admitido, con lo decimalmente correcto.

## 3. Comandos

- `SplitWall(wallId, at, newNodeId, newWallId)`: la estación del contrato se
  expresa como punto exacto, porque en oblicuos `s` es irracional. El tramo
  inicial conserva `wallId`. Remapea huecos y contornos de espacios.
  `newNodeId` puede ser un nodo existente en `at` (segundo anfitrión de un
  cruce); si no existe y ya hay otro nodo en ese punto, se rechaza.
- `ReverseWall(wallId)`: conserva identidad y posición física.
- `JoinNodes(survivorId, absorbedId)`: mismo nivel y XY iguales. Rechaza muro
  degenerado, eje duplicado (también entre muros apilados) y anillo repetido.
- `RehostOpening(openingId, hostWallId, offset, sill, height)`: todo explícito.
- `PutWall`, `PutNode` y `PutOpening` no cambian extremos, orientación, nivel ni
  anfitrión de lo existente, tampoco borrando y recreando en el mismo lote.

Un comando rechazado no cambia documento, historial, pilas ni derivaciones. Undo
y Redo crean revisiones nuevas, reponen el contenido exacto y vuelven a exigir
las derivaciones de la operación original; un muro que la compensación fusiona
se sustituye en la exigencia por el que lo absorbe.

## 4. Editor

Con Snap activo, cada extremo puede conectarse a un nodo, al interior de un eje o
a un cruce. Un extremo libre o sobre un único nodo crea el muro como antes. Si la
conexión cambia muros existentes (dividir o unir) aparece un panel con el muro
resaltado y «Confirmar conexión» / «Descartar». Nodos coincidentes exigen elegir
superviviente. En cruces múltiples se deben seleccionar todos los anfitriones
detectados; la operación rechaza atómicamente cualquier selección parcial.
Cambiar Snap, Orto, Polar o Rejilla descarta la conexión pendiente. La confirmación es un comando y una revisión. «Atrás», «Cancelar»
y «Descartar» no dejan rastro. Snap desactivado dibuja sin conectar.

Una T se crea terminando (o empezando) un muro sobre otro; una cruz, continuando
desde el nodo de la T hacia el otro lado. Un muro que atraviesa otro sin aceptar
candidato se sigue rechazando (`WALL_INTERSECTION_NOT_SHARED`).

## 5. Limitaciones conocidas

- Un muro oblicuo cuyos extremos tienen mantisa completa (dibujado antes de P4 a
  mano alzada, o alargado con «Longitud») puede no admitir ningún punto de corte:
  la conexión se rechaza con diagnóstico.
- En oblicuos de longitud irracional no se puede dividir dejando huecos en el
  tramo final, ni invertir un muro con huecos.
- Los cruces oblicuos entre muros existentes casi nunca tienen punto exacto.
- En oblicuos el kernel sigue aproximando la anchura y las jambas (contratos
  §7.1.1); P4 no lo cambia.
- Dividir a menos de medio espesor vecino de una esquina se rechaza.
- `ReverseWall` y `RehostOpening` no tienen interfaz: la app no crea huecos.
- La selección parcial de anfitriones en un cruce múltiple se rechaza; no se
  permite publicar una unión que deje ramas concurrentes sin dividir.
- T-001 sigue sin granularidad por grupo y T-008 sin consumidor de mediciones
  (`BIM_3_P3_2_DERIVATION_COORDINATION.md` §10).
- El coste del `ChangeSet` (comparación y relaciones del documento completo por
  comando) y de la detección de candidatos no está medido en Android.
- La fila «§10 G0.4 comando × derivación» sigue sin implementar.
- Sin sólidos de espacios, picking 3D, mediciones ni cantidades.

## 6. Prueba física en el dispositivo (pendiente tras las correcciones)

Usar el APK de la ejecución CI correspondiente al SHA correctivo. Espesor de
todos los muros: 150 mm. Confirmar que la vista no muestra contornos internos,
triángulos de penetración, salientes ni escalones en los encuentros.

**Esquinas:** el usuario aprobó el 2026-12-25 el inglete en nodos de dos muros.
Conservan el testero recto los nodos con extensiones verticales distintas,
ángulos menores de 30° o mayores de 175°, inglete demasiado largo o un hueco dentro de la zona de
corte, y los nodos de tres o más muros.

1. **L:** dos muros a 90°. Confirmar que la esquina exterior e interior forman
   un contorno limpio. Probar descartar y confirmar la conexión.
2. **T:** terminar una rama sobre el centro de un muro horizontal. Confirmar,
   deshacer y rehacer; la geometría debe permanecer idéntica en cada estado.
3. **X:** conectar dos muros que se cruzan. Seleccionar todos los anfitriones
   mostrados en el panel y confirmar; las cuatro ramas deben compartir el nodo.
4. **Oblicuo:** conectar una rama a 45° contra un muro horizontal con Polar a
   45°. No debe penetrar ni dejar un pequeño vértice o aristas interiores.
5. **Y:** crear tres ramas angulares concurrentes con Polar a 45°. Seleccionar
   todos los anfitriones requeridos y confirmar; el centro debe quedar limpio.
6. **Cruce múltiple:** intentar confirmar con un anfitrión sin seleccionar.
   La acción debe quedar bloqueada o rechazarse sin modificar documento ni
   revisión. Seleccionar todos y confirmar; todas las ramas deben dividirse.
7. Repetir Undo/Redo en al menos una conexión y comprobar que la geometría
   restaurada es exactamente la misma.
8. Cerrar y abrir la app: el documento se conserva y los encuentros siguen
   limpios. Comprobar que el panel no tapa controles y que «Atrás» descarta
   una conexión pendiente.

## 7. Auditoría correctiva de encuentros (2026-12-25)

La inspección de la PR #12 identificó tres defectos concretos:

1. **Dos rutas de geometría planar:** `BimPlanProjector` construía perfiles sin
   `planarGroup`, por lo que usaba el overlay JTS robusto de perfiles aislados,
   mientras `Bim3WallKernel` usaba el arreglo planar exacto compartido. La
   proyección de planta ahora construye grupos exactos por identidad topológica
   mediante `Bim3WallKernel.planProfiles`, particiona cada grupo con ese mismo
   arreglo y mantiene separados los grupos sin identidad compartida, incluso si
   sus proyecciones XY coinciden y sus intervalos Z no se solapan.
2. **Contornos internos al seleccionar:** la vista trazaba el perímetro de cada
   región de atribución. Como esas regiones se separan por conjunto de muros
   contribuyentes, el trazo exponía fronteras internas como falsas juntas. La
   selección pasa a resaltar el relleno, sin trazar esos perímetros.
3. **Conexiones múltiples parciales:** `BimWallConnection` permitía dividir
   solo un subconjunto de los anfitriones detectados. Ahora exige el conjunto
   completo y ordena las divisiones determinísticamente.

Regresiones añadidas: L/T/X y oblicuos de 150 mm; trifurcación Y de 150 mm
comparada contra el área del kernel exacto; cruce de tres anfitriones con
rechazo atómico de selección parcial; y conservación separada de grupos
con proyección XY coincidente y cotas Z disjuntas. La matriz incorpora T-034,
T-035 y T-036.

La regresión de la Y esperaba una región común a los tres muros, que con
extremos perpendiculares tiene área nula; ahora exige solapes por parejas.
CI SUCCESS sobre `ae04746` (ejecución `51812726737`).

**Pendiente de demostrar:** repetición física de
L/T/X/oblicuo/Y. Estos cambios no certifican todavía la aceptación de P4.

**Uniones de tres o más muros (2026-12-25, tras la prueba física):** sustituye lo dicho
arriba sobre estos nodos. Si hay dos muros colineales del mismo espesor, continúa el par
más grueso y los demás terminan en su cara; los contiguos sin par se separan por la línea
del nodo al corte de sus caras, solo cuando lo recortado ya lo cubre el vecino. En los
demás casos quedan testeros perpendiculares. Reglas y límites: `Bim3WallJoins`. Kernel v3,
planta v4, corpus v8.
Si todos salen hacia un mismo lado, los dos extremos se prolongan en inglete por fuera
(kernel v4, planta v5, corpus v9).

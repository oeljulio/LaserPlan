# BIM-3 P2 — kernel constructivo de muros

> **Nota (2026-12-28):** el kernel de sólidos (`Bim3WallSolidKernel`), su topología
> y la derivación `wall-solids` se eliminaron del código porque la app nunca los
> consumió. Lo que aquí se dice de ellos es historia; el kernel de muros sigue.

Estado vigente del kernel JVM de muros (PR #9). Contratos normativos:
`BIM_3_CONTRACTS_RESOLVED.md` y
`BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md` (aprobado). Evidencia por fila:
`BIM_GEOMETRY_ACCEPTANCE_MATRIX.md` §13. Las notas cronológicas están en
`history/BIM_3_P2_WALL_KERNEL_HISTORY.md`.

## Alcance

PR #9 cubre **solo el kernel de muros** (decisión del usuario). Siguen
pendientes dentro de BIM-3: espacios; SplitWall, ReverseWall, JoinNodes y
RehostOpening; snap tipado; BVH, picking y snapping 3D; proyecciones; y la
publicación transaccional de derivaciones (G0.4). La app no consume el kernel.
BIM-4 no está iniciada.

## Derivación

`Bim3WallKernel.derive(document)` y `Bim3WallSolidKernel.derive(planar)` no
mutan ni persisten el documento. Algoritmo versión 1.

- **Grupos:** solo por `BimNodeId` compartido; la coincidencia geométrica no
  crea conectividad.
- **Bandas Z:** `[zᵢ,zᵢ₊₁)` desde cotas que son el redondeo de su suma decimal
  exacta. Cotas distintas que se confunden en `Double`:
  `Z_BOUNDARY_NOT_REPRESENTABLE` (INVALID). Bandas menores de 1 mm se conservan
  con `Z_BAND_BELOW_MIN_FEATURE`.
- **Huecos:** recortan solo al anfitrión; la oclusión por otros muros se
  diagnostica como parcial o total. `UNSET` no corta y degrada el grupo.
- **Planta:** un arreglo planar exacto (racionales enteros) por grupo, con
  procedencia por arista y vértice. Muros de extremos perpendiculares, sin
  ingletes en P2; desde el 2026-12-25 las esquinas de dos muros usan inglete
  (`Bim3WallJoins`), aprobado por el usuario.
- **Sólidos:** B-rep con identidad por IDs. Cuerpo `VALID` e
  `isClosedManifold=true` solo tras incidencia doble orientada, enlace de cada
  vértice en un ciclo, orientación exterior, ausencia de coincidencias sin ID
  compartido y de autointersecciones, y volumen igual al de la unión calculada
  por recorte convexo (`Bim3ConvexArea`), independiente del arreglo.
- **Posiciones:** `Bim3Point3.exactXY` es la geometría; `xMm`/`yMm` son su
  proyección publicada. `doubleMesh()` devuelve `null` si la proyección no
  supera las comprobaciones (`SOLID_DOUBLE_PROJECTION_DEGENERATE`).

## Calidad y fallos

| Situación | Resultado |
|---|---|
| Contacto sin nodo compartido dentro de un grupo, también oculto | `TOPOLOGY_CONTACT_WITHOUT_SHARED_IDENTITY`, INVALID, sin fallback |
| Fallo de unión con perfiles individuales válidos | `diagnosticPrisms`, DEGRADED |
| Fallo también de algún perfil | INVALID sin fallback |
| Solape de área entre grupos sin nodo | `DISCONNECTED_GROUP_OVERLAP`, ambos INVALID |
| Contacto de cara o arista entre cuerpos | informativo, sin unión |
| Solape de volumen entre cuerpos | los afectados INVALID |

La calidad del resultado sólido es la peor entre partición y cuerpos.

## Cambios que afectan a `main` (validador de BIM-1)

Conforme a los contratos §5 y §7.2:

- El solape de huecos es intersección de área positiva en offset×alféizar.
  **Se admiten huecos apilados** que antes se rechazaban; el contacto por borde
  no es solape.
- Los límites horizontal y vertical se comparan en decimal, con el literal de
  origen cuando existe. Antes, un hueco que terminaba justo en el extremo podía
  rechazarse por redondeo binario.
- Un `UNSET` cuyo intervalo horizontal se solapa con otro hueco se conserva al
  cargar con el aviso `OPENING_UNSET_CONFLICT`; ningún comando puede crear ni
  modificar ese conflicto. Undo tampoco puede restaurarlo una vez resuelto.

Compatibilidad: el esquema sigue siendo v2, pero una versión anterior de la app
rechazará un documento con huecos apilados. Hoy la interfaz no crea huecos BIM.

## Verificación

La evidencia oficial es la ejecución de GitHub Actions sobre el HEAD de la PR
(SHA y recuentos en la descripción de PR #9 y en `PROJECT_STATUS.md`).

- Corpus de aceptación v1: resultados esperados calculados a mano.
- Oráculos: fórmulas calculadas a mano; compresión de coordenadas 3D en planos
  ortogonales; unión JTS con cota relativa 1e-9 en oblicuos (la cota es del
  oráculo, no del kernel); metamórficas de orden, giro, inversión, traslación,
  elevación y escala.
- Configuración: JDK 17, JTS 1.20.0, semillas fijas, sin tolerancias
  geométricas en el kernel.
- `Bim3ScaleTest` es una alarma de regresión JVM, no una medición en Android.

## Límites conocidos

- **Quiebros más cortos que el espesor** (limitación aceptada por el usuario):
  si dos muros sin nodo común se tocan a través de uno intermedio, el grupo no
  produce sólido. No hay uniones automáticas.
- **Cantidades deshabilitadas:** `isValidForQuantities=false`. Faltan
  publicación por revisión, tolerancias calibradas y un consumidor; la validez
  completa de los sólidos no está demostrada para todo el dominio.
- En muros oblicuos el medio espesor usa un único escalar `Double`.
- Un muro casi alineado produce una rendija real en el nudo; el cuerpo puede no
  tener malla `Double`, y BIM-4 necesitará resolver cómo dibujarlo.
- Sin índice espacial: comparación por pares con filtro de cajas.

## Overlay 2D

El arreglo planar exacto sustituye a `OverlayNGRobust` en este kernel
(ratificado; justificación y límites de exactitud en los contratos §7.1.1). El
adaptador JTS conserva una ruta `OverlayNGRobust` para perfiles sin arreglo que
el kernel no recorre.

## Lo que el kernel garantiza y lo que no

`T-003` y `T-012` están aprobadas solo como garantías negativas: la geometría
afectada por un fallo no se entrega como `VALID`. No existe publicación
transaccional, estados de derivación ni consumidores; definición exacta en
`BIM_3_CONTRACTS_RESOLVED.md` §2.5. **BIM-3 sigue abierta e incompleta.**

## Criterio de cierre

Cada fila aprobada de la matriz tiene un caso parametrizado en el corpus de
aceptación v1 (`Bim3AcceptanceCases`), salvo `T-006`, cuyo estado "pendiente de
guardar" vive en `:app` y se prueba allí. Una prueba impide que matriz y corpus
diverjan. Las filas `NO IMPLEMENTADA` no tienen fixture de aceptación: el §11 de
la matriz sigue incumplido para ellas y BIM-3 no está cerrada. `T-002` es una de
ellas: el contrato exige publicar derivaciones y esa capa no existe; sus dos
casos del corpus son evidencia parcial y no la aprueban.

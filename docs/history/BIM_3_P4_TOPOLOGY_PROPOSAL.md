# BIM-3 P4 — comandos topológicos y conexión de muros (propuesta)

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado: histórico.** El usuario autorizó P4 el 2026-12-25; lo implementado,
incluidas las diferencias con esta propuesta (R1 se resuelve sin quiebros), está
en `BIM_3_P4_TOPOLOGY.md`.
Texto original:
Aplica `BIM_3_CONTRACTS_RESOLVED.md` §3, §4 y §9 (paso 3) sin modificarlos.

## 1. Punto de partida

### 1.1 Pendientes de P3.2

| Pendiente | Efecto hoy |
|---|---|
| PR #10 y #11 sin fusionar | `main` conserva el fallo del segundo Deshacer |
| `BimChangeSet` no cumple contratos §2.4 ni el §7 del contrato transaccional: faltan derivaciones invalidadas y producidas, referencias tipadas, correspondencias y diagnósticos | Latente; los comandos topológicos lo necesitan |
| Undo/Redo no reaplica las precondiciones de la operación compensada (§2.2); `BimDocumentSession.undo/redo` no las admite | Latente: ningún llamador exige derivaciones |
| Fila «§10 G0.4 comando × derivación»: falta una prueba por cada fila de `BIM_COMMAND_DERIVATION_MATRIX.md` | Sin evidencia por comando |
| Coste del fingerprint en el hilo llamador sin medir; APK de P3.2 sin probar en dispositivo | Desconocido |

Límites de T-001 y T-008: `BIM_3_P3_2_DERIVATION_COORDINATION.md` §10.

### 1.2 Pendientes de BIM-3 (53 filas `NO IMPLEMENTADA`)

| Grupo | Filas | Número | P4 |
|---|---|---|---|
| Comandos topológicos y remapeo | O-010, T-013–T-016, T-023–T-026, T-028–T-033 | 15 | sí |
| Captura de conexión en el editor | T-017–T-022, T-027 | 7 | sí |
| Sólidos de espacios | S-001–S-010 | 10 | no |
| BVH, picking y snapping 3D | Q-001–Q-013 | 13 | no |
| Proyecciones desde sólidos | P-001–P-005 | 5 | no |
| Viewport del kernel | T-011 | 1 | no |
| Teselación del renderer (BIM-4) | Q-014, SOL-008 | 2 | no |

## 2. Por qué esta etapa

Es el siguiente paso del orden normativo. Además es lo único de la lista que hoy
limita al usuario: el editor no puede dividir un muro, así que no se puede
conectar un muro en mitad de otro ni cruzar dos (el validador rechaza cruces sin
nodo común); hoy hay que dibujarlos ya partidos en tramos. Los grupos de 3D y
consultas producirían APIs sin consumidor hasta que exista una vista 3D.

## 3. Alcance

Una sola etapa y una PR, en este orden interno:

1. **Transacción:** `ChangeSet` tipado completo y Undo/Redo con las
   precondiciones originales.
2. **Comandos:** `SplitWall`, `ReverseWall`, `JoinNodes`, `RehostOpening`.
   `PutWall`, `PutNode` y `PutOpening` dejan de poder cambiar extremos,
   orientación, nivel o anfitrión de una entidad existente; la restauración de
   Undo/Redo queda exenta.
3. **Editor:** candidatos de snap tipados (§4 de los contratos) y confirmación
   compuesta SplitWall + muro nuevo en una revisión.

**Fuera:** espacios sólidos, BVH, picking, proyecciones, vista 3D, mediciones,
cantidades, D7, uniones automáticas y cambios de formato.

## 4. Arquitectura

- Los comandos son variantes de `BimCommand` en `:geometry`, ejecutadas por el
  mismo procesador. No hay un segundo motor ni módulos o dependencias nuevas.
- Los `when` exhaustivos de `BimCommandDerivationPolicy` y
  `BimDerivationInvalidation` obligan a declarar cada comando. Ninguno exige
  derivaciones para publicar (§2.2: solo topología).
- `BimDerivationInvalidation` deduce hoy los elementos tocados del comando
  (solo lo usan las pruebas; el coordinador invalida por fingerprint). Un
  `SplitWall` toca huecos y espacios que el comando no nombra: debe leerlos del
  `ChangeSet` tipado.
- La detección de candidatos es pura y vive en `:geometry`; `:app` solo guarda
  la previsualización, ligada a documento y revisión, y confirma con
  `expectedRevision`.
- El radio de captura en píxeles solo ofrece candidatos; nunca conecta.

## 5. Criterios de aceptación

1. Las 22 filas marcadas «sí» tienen caso ejecutable (las de editor, en `:app`);
   ninguna se aprueba sin él. Quedarían 90 aprobadas, 31 no implementadas y
   5 no aplican.
2. Un comando rechazado deja documento, historial, pilas y derivaciones
   idénticos. Cortar a través de un hueco se rechaza.
3. Secuencias de varios Undo/Redo restauran IDs, nodos, anfitriones, offsets,
   espacios y procedencia exactamente, incluidas ventanas `UNSET`.
4. Los offsets remapeados se calculan en decimal y los huecos no cambian de
   posición física.
5. El `ChangeSet` enumera, con tipo, todo elemento que difiera entre R y R+1, y
   `impact` sigue equivaliendo al cambio de fingerprint.
6. Dividir un muro alineado con los ejes no cambia el volumen exacto de la unión.
7. Los muros oblicuos divididos tienen casos en el corpus con su calidad real y
   la disponibilidad de malla `Double` documentadas (riesgo R1).
8. La previsualización no muta nada, cancelar no deja rastro y un candidato de
   otra revisión no se confirma.
9. T y cruz se crean desde la app; aceptación física del usuario.
10. GitHub Actions en verde; cantidades deshabilitadas; sin reducir pruebas.

## 6. Riesgos

| Riesgo | Mitigación |
|---|---|
| R1. En un muro oblicuo el nodo nuevo, en `Double`, no queda exactamente sobre el eje: quiebro o rendija exacta y posible falta de malla `Double` (inferido del código, sin ejecutar) | Medirlo con casos de corpus antes de fijar el comando |
| R2. La detección de cruces no compartidos puede rechazar encuentros oblicuos tras dividir (sin verificar) | Caso de corpus; la incidencia se decide por IDs de nodo |
| R3. La procedencia numérica se descarta al cambiar un valor y no pasa sola al muro nuevo | Copiarla en `SplitWall` (§3.1) y restaurarla en Undo |
| R4. Divisiones a menos de un espesor de un extremo | Caso de corpus con y sin nodo compartido |
| R5. Espacios cuyo contorno se rompe al dividir o unir | Inserción en el anillo en ambos sentidos; rechazar si no hay correspondencia |

## 7. Decisiones que necesita el usuario antes de empezar

1. Autorizar la fusión de #10/#11, o indicar que P4 parta de la rama de P3.2.
2. Procedencia de un offset recalculado: **recomendado** dejarlo como origen
   desconocido (no se inventa un literal que nadie introdujo).
3. Si R1 se confirma: **recomendado** aceptar el quiebro con diagnóstico, sin
   ajustar geometría ni introducir tolerancias.

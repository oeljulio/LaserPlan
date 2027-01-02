# LaserPlan — AGENTS

Reglas permanentes. El estado está en `docs/PROJECT_STATUS.md`; el índice, en `docs/README.md`.

## Objetivo

Plataforma BIM Android propia, profesional, precisa, paramétrica. Sin cuentas por ahora.
La app funciona sin conexión; internet y un servidor propio, gratuito y protegido con clave,
solo para funciones que lo requieran. Fase actual: arquitectura y estructura; las instalaciones están aplazadas.

## Trabajo, verificación y GitHub

- Antes de actuar, leer este archivo y `docs/PROJECT_STATUS.md` y mirar ramas, historial y PR.
- Compilaciones, pruebas y lint: solo en GitHub Actions. Nunca Gradle en local.
- Revisar las ejecuciones existentes antes de lanzar otra; agrupar cambios.
- Declarar éxito solo tras comprobar el resultado y los artefactos del SHA exacto.
- Solo APK Debug. Sin Release, tags ni publicaciones sin autorización.
- La aceptación en dispositivo la confirma el usuario.
- Repositorio: `oeljulio/LaserPlan` (público por autorización expresa).
- Sin autorización expresa: ni commits o push de código, ni merges, tags, releases, borrados o
  reescritura de historial. Documentación a `main` con `[skip ci]`, solo si está autorizada.
- Sin secretos ni datos personales; commits con la dirección noreply de GitHub.
- Responder en español, directo. Informe final: cambios, archivos, SHA, rama, PR,
  verificaciones, artefactos, limitaciones y bloqueos.

### Conexión con Claude (MCP)

Regla del usuario (2027-01-02): todo cambio que incida en el MCP lo actualiza en la misma entrega, en la app
(`bim/link/`) y, si hace falta, en el servidor (`server/`), con sus pruebas. Aplica a elementos, propiedades,
anotaciones y vistas nuevas: deben poder consultarse, modificarse y verse desde el chat cuando corresponda.

## Tecnología

- Kotlin, Jetpack Compose, Material 3, Clean Architecture y MVVM; Gradle Kotlin DSL; JDK 17.
- compileSdk 37.2, minSdk 26, targetSdk 36; `applicationId` `com.personal.laserplan`.
- Versiones de dependencias: `gradle/libs.versions.toml`.
- Sin módulos ni dependencias sin justificar necesidad, compatibilidad y licencia, y sin
  aprobación. Avisos de terceros: `docs/THIRD_PARTY_NOTICES.md`.

## Código

- `app`: interfaz, navegación e integración Android (`bim/ui`, `bim/presentation`,
  `bim/session`, `bim/project`, `bim/plan`, `bim/render`).
- `geometry`: motor Kotlin/JVM independiente de Android (`bim`, `persistence`, `jts`).
- La interfaz no muta el modelo: toda edición pasa por comandos validados de
  `BimCommandProcessor` sobre el único `BimDocument`.
- Edge-to-edge: aplicar los insets una sola vez en la raíz de la pantalla.
- El editor 2D anterior a BIM se retiró el 2026-12-27 (historial de git, hasta `b2e0ce5`).

## Arquitectura BIM: decisiones D1–D11

Aprobadas. El texto completo es `docs/BIM_ARCHITECTURE_V1.md` (v1.14). Aprobar una decisión no
autoriza por sí mismo código, módulos o dependencias. Resumen:

| D | Decisión |
|---|---|
| D1 | Un único modelo BIM espacial 3D; vistas 2D y 3D editables sobre él; mm internos, topología compartida, geometría sin Android |
| D2 | Congelar y absorber el editor anterior (cumplida: retirado) |
| D3 | Formato BIM nativo propio, versionado, offline, con guardado atómico y copia; sin migrar el formato anterior a BIM |
| D4 | Alféizar de huecos relativo al piso terminado (base nominal del muro), aunque el muro arranque del forjado; puertas y pasos a 0; sin ajustes silenciosos |
| D5 | Altura de recintos derivada de la planta o propia; diagnósticos no bloqueantes |
| D6 | Primitivas gráficas 2D separadas de los elementos BIM |
| D7 | Componentes paramétricos declarativos (`HOST_ATTACH`, `HOST_OPENING`), sin scripts; sin implementar |
| D8 | Filament como motor 3D tras `SpatialRenderer` |
| D9 | Mantener `:app` y `:geometry`; justificar cualquier módulo nuevo |
| D10 | Sesión única y vistas desacopladas; comandos comunes |
| D11 | Geometría constructiva propia en Kotlin/JVM y JTS solo para 2D; sin OCCT, B-rep general ni IFC en v1 |

Reglas transversales: identidad por IDs, nunca por coordenadas; sin modificaciones geométricas
silenciosas ni aproximaciones ocultas; la geometría derivada no se persiste como fuente;
migraciones de datos explícitas y probadas.

## KDoc en el código BIM

Obligatorio en el código Kotlin nuevo, sobre todo en `:geometry`, comandos, parámetros,
persistencia y transacciones. Cuando sea relevante: responsabilidad, unidades, sistema de
referencia, tolerancias, invariantes, precondiciones, efectos (Undo/Redo, determinismo) y
errores. Describe el comportamiento real y se actualiza en el mismo cambio.

## BIM-3 — reglas vigentes

- **P3 (derivaciones):** `BimDerivationCoordinator` es el único propietario del
  documento publicado, historial y derivaciones; la app edita solo a través de
  `BimDocumentSession`. No crear historiales ni cachés de derivaciones paralelos.
  Un comando nuevo declara sus derivaciones obligatorias en
  `BimCommandDerivationPolicy`; quien cambie lo que lee un kernel actualiza
  `BimDerivationInputs` y la versión del algoritmo. Consumir exige `usability` o
  `groupUsability`, nunca el valor de un estado. Contratos:
  `docs/BIM_3_P3_1_DERIVATION_CONTRACTS.md` y
  `docs/BIM_3_P3_2_DERIVATION_COORDINATION.md`. Límites: invalidación sin
  granularidad por grupo y bloqueo de cantidades solo en la API de consumo.
- **P1 cerrada:** formato nativo v2 y migración explícita v1→v2 (PR #8,
  `abadd813480dfea91e07825f1e7efc507b80b7b9`, CI post-merge `51484108258`
  SUCCESS). Nunca inferir decimal, resolución ni exactitud históricos.
- **Overlay 2D del kernel de muros:** arreglo planar exacto propio, ratificado
  en los contratos §7.1.1; no sustituirlo por overlay sobre `Double` sin
  conservar identidad por arista.
- **Matriz y corpus:** una fila solo es `APROBADA` con un caso en
  `Bim3AcceptanceCases` (excepción registrada en él: `T-006`, probada en
  `:app`). Un caso sin filas es evidencia parcial y no aprueba. Cambiar parámetros o esperados sube la versión del
  corpus.
- **`T-003`/`T-012`:** aprobadas solo como garantías negativas del kernel (no
  entrega geometría afectada por un fallo como `VALID`). La publicación y los
  estados de derivación llegan con P3.2; bandas y sólidos siguen sin consumidor
  en la app; no presentarlo como cubierto. **BIM-3 sigue abierta e
  incompleta:** 90 filas aprobadas, 31 no implementadas, 5 no aplican.
- **Contratos normativos:** `docs/BIM_3_CONTRACTS_RESOLVED.md` prevalece sobre
  propuestas anteriores. Sin rejilla fija global ni epsilon universal; D5 usa
  `VERTICAL_MATCH_MM = 0.0001 mm` solo para un aviso no bloqueante.
- **Alcance de PR #9:** solo el kernel de muros. Todo contacto sin nodo
  compartido dentro de un grupo se rechaza; los quiebros más cortos que el
  espesor son una limitación aceptada. No hay uniones automáticas.
- **Identidad topológica (aprobada):** nunca se infiere de coordenadas; IDs
  tipados, usos orientados, subdivisión explícita y contacto sin nodo rechazado
  (`docs/BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md`). No habilita cantidades,
  picking, snapping ni edición geométrica.
- **P4 (comandos topológicos):** `PutWall`/`PutNode`/`PutOpening` no cambian
  extremos, orientación, nivel ni anfitrión; para eso están `SplitWall`,
  `ReverseWall`, `JoinNodes` y `RehostOpening`. T y cruz exigen nodo compartido,
  sin soldar por proximidad. **No se aproxima geometría:** punto de corte,
  offsets remapeados y cruces deben ser exactos en decimal o la operación se
  rechaza (`BimExactGeometry`). El editor captura puntos nuevos a 0,001 mm.
  Detalle y límites: `docs/BIM_3_P4_TOPOLOGY.md`.
- **Principio paramétrico aprobado:** separar tipo e instancia, clasificar los
  parámetros y no duplicar valores derivados
  (`docs/BIM_PARAMETRIC_OBJECT_CONTRACT.md`); sin mapas genéricos para objetos
  nativos ni solver universal. BIM-3 no implementa D7.
- **Referencias:** `docs/BIM_COMMAND_DERIVATION_MATRIX.md`,
  `docs/BIM_TRANSACTION_DERIVATION_CONTRACT.md`,
  `docs/BIM_3_PARAMETRIC_DESIGN.md`.

## Documentación

Cada dato tiene una sola fuente (ver `docs/README.md`). Actualizar la que corresponda en el
mismo cambio y no copiar su contenido en otros documentos.

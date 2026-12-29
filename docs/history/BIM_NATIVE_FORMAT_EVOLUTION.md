# Evolución del formato nativo BIM — diseño de persistencia paramétrica

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** diseño técnico propuesto. Desarrolla D3 y el contrato de objetos paramétricos; no cambia el esquema v1 ni autoriza código, migraciones o cambios de dependencias. La versión objetivo y los detalles de serialización requieren aprobación antes de implementarse.

## 1. Situación verificada

BIM-1 implementó `laserplan-bim` con esquema v1, JSON UTF-8 determinista, digest SHA-256 del payload canónico, codec estricto y almacenamiento local con temporal, backup, recuperación y reemplazo atómico. El esquema v1 representa niveles, nodos, muros, huecos, espacios, documentación y dibujo; no representa definiciones/tipos/instancias paramétricas generales, parámetros declarativos, restricciones persistentes ni definiciones D7 versionadas.

El cierre BIM-1 sigue siendo válido para ese alcance. No se debe cambiar el lector v1 ni reinterpretar campos antiguos para introducir semánticas nuevas.

**Esquema v4 implementado (etapa 2, APK 1):** añade `wallTypes` (`id`, `name`,
`function`, `thicknessMm`) y `typeId` (o `null`) en cada muro. Solo se escribe si
el documento tiene tipos; la copia previa a v3 del almacén se conserva igual.

**Esquema v5 (APK 2):** añade `materials` (`id`, `name`, `color`), `layers` en
cada tipo y `flipped` en cada muro. Solo se escribe si hay materiales o muros
volteados.

**Esquema v6 (APK 3):** añade a cada material `fireClass` y `properties` (`key`,
`value`, `source`), y a cada tipo `acousticRaDba` y `fireResistance`. Solo se
escribe si hay algún dato; las versiones 1 a 5 se siguen leyendo.

**Esquema v7 (etapa 3):** añade `hingeAtEnd` y `opensRight` a cada hueco. Solo
se escribe si algún hueco los activa; las versiones anteriores se siguen leyendo.

**Esquema v8 (etapa 3):** añade `openingStyles` y `styleId` en cada hueco. Solo se
escribe si hay tipos de puerta o ventana; las versiones anteriores se siguen leyendo.

## 2. Objetivos del formato evolucionado

El formato futuro debe persistir el estado semántico suficiente para reconstruir el modelo y sus derivaciones:
- documento, unidades, niveles y referencias espaciales;
- objetos nativos tipados por categoría y sus parámetros fuente;
- definiciones/tipos/instancias cuando corresponda;
- overrides de instancia;
- relaciones semánticas y restricciones persistentes;
- definiciones D7 y referencias inmutables a versiones concretas;
- versiones de esquema de categoría, definición y reglas/evaluador;
- metadatos de migración y procedencia necesarios para diagnósticos.

No debe persistir como verdad autoritativa mallas, sólidos, triangulaciones, huellas, contornos, cantidades ni cachés de representación. Se pueden añadir cachés descartables en el futuro solo si se identifican como no autoritativas, versionadas y verificables.

## 3. Versionado separado

No colapsar versiones independientes:
1. **Versión de formato/contenedor:** estructura exterior, codificación e integridad.
2. **Versión de esquema documental:** estructura de colecciones y metadatos.
3. **Versión de esquema por categoría:** campos/invariantes de Wall, Opening, Space, etc.
4. **Versión de definición D7:** revisión inmutable de cada definición.
5. **Versión de reglas/evaluador:** semántica del lenguaje declarativo y algoritmo de evaluación.
6. **Versión de derivación geométrica:** algoritmo que genera perfiles/sólidos y resultados derivados.

La compatibilidad debe declararse por versión y capacidad, no inferirse por similitud de campos.

## 4. Organización lógica propuesta

El contenedor debe mantener un encabezado identificable con:
- identificador estable del formato y versión del contenedor;
- versión del esquema documental;
- ID del documento y revisión;
- unidad interna y convenciones dimensionales;
- digest criptográfico del payload canónico;
- lista de capacidades/características requeridas para leer el documento.

El payload debe separar lógicamente:
- `nativeObjects`: entidades tipadas nativas y sus parámetros fuente; cada relación nativa permanece en el campo tipado de su entidad propietaria;
- `definitions`: definiciones D7 versionadas, con `partSlots` y cierre transitivo;
- `instances`: instancias raíz D7, overrides `LOCAL`, placement y `hostRelations` tipadas;
- `extensions`: extensiones con namespace, versión y clasificación crítica/opcional.

No se fija un contenedor `types` obligatorio: D7 v1 no define una entidad `ComponentType` separada de definiciones/instancias. El contrato paramétrico general permite tipos reutilizables cuando una categoría los necesite; si se aprueban, su persistencia será opcional, tipada y versionada, no una colección universal vacía. No se crea una colección genérica `relations` que duplique `hostWallId`, `boundaryWallIds`, `hostRelations` o `partSlots`. Solo se añadirá una relación persistente nueva si no puede representarse en el objeto propietario y su contrato de autoridad/cardinalidad/ciclo de vida está aprobado. No se crea una colección `constraints` hasta que exista semántica de restricciones persistentes aprobada; Orto/Polar temporales no se serializan como restricciones.

Esta organización es conceptual; no fija todavía nombres JSON, DTOs, orden físico ni clases Kotlin. Los objetos nativos actuales pueden seguir codificándose mediante sus DTO tipados y evolucionar con migradores por versión de categoría, sin convertir sus parámetros en un mapa de texto/valor. Las relaciones ya expresadas por campos se conservan una sola vez; esta corrección se desarrolla en `BIM_NATIVE_FORMAT_REVIEW.md`.

## 5. Canonicalización e integridad

Conservar la estrategia de JSON UTF-8 determinista y digest SHA-256 salvo que una prueba justifique cambiarla. La canonicalización debe especificar orden estable de objetos/colecciones, representación numérica, escapes, ausencia/null, enums y normalización de identificadores. No se permite que la integridad dependa del orden incidental de mapas.

El digest cubre el contenido semántico persistido y las versiones necesarias para interpretarlo. Una caché derivada, si existe, debe quedar fuera del estado semántico o llevar integridad/versionado independiente; nunca puede ocultar un cambio en parámetros fuente.

Los lectores deben fallar de forma cerrada ante formato/esquema requerido desconocido, campos críticos desconocidos, duplicados, referencias colgantes, valores no finitos o digest inválido. Las extensiones opcionales solo pueden ignorarse si el contrato declara explícitamente que son seguras de ignorar.

## 6. Migración nativa v1 → versión futura

Se propone una migración nativa explícita, pura y determinista:
1. leer y validar íntegramente v1 con el codec existente;
2. construir el modelo semántico de destino preservando IDs, relaciones y valores;
3. añadir únicamente defaults definidos por contrato; no inventar tipos, restricciones ni parámetros ausentes;
4. ejecutar validación completa del destino y regenerar derivaciones desde el estado semántico;
5. producir un nuevo documento/candidato y verificar digest;
6. escribirlo mediante el store atómico existente y conservar backup recuperable;
7. no reemplazar ni borrar el original si la conversión, validación o escritura falla.

Debe decidirse si la migración se ofrece como operación explícita del usuario o como upgrade al guardar. La recomendación es migración explícita/confirmada, con copia de seguridad y reporte, sin alterar el archivo al abrirlo. La política final necesita aprobación.

No existe migración automática desde `laserplan-plan` v1–v5: la exclusión de D3 permanece intacta. La importación legacy, si se diseña, es un flujo separado.

## 7. Compatibilidad y recuperación

- Mantener lector v1 de solo lectura/migración; no degradar documentos futuros a v1 perdiendo información.
- Si una versión requerida no está soportada, rechazar la apertura con diagnóstico útil; no descartar silenciosamente secciones.
- Mantener temporal en mismo directorio, sincronización, backup y reemplazo atómico; no eliminar previamente el destino.
- Un fallo de migración no modifica documento original, backup ni estado abierto.
- La recuperación debe informar qué copia/version se abrió y no modificar archivos durante la lectura.
- Las escrituras siguen serializadas por una única sesión/escritor lógico; no se pretende resolver concurrencia multi-proceso o multi-dispositivo.

## 8. Pruebas obligatorias

- round-trip y canonicalización byte-a-byte;
- digest correcto y detección de alteración;
- v1 fixtures válidos/invalidos y preservación de IDs/valores;
- migración determinista e idempotente;
- rechazo de esquema/feature desconocidos;
- referencias y relaciones huérfanas;
- valores dimensionalmente inválidos/no finitos;
- fallo antes/durante escritura sin pérdida del original;
- backup válido y recuperación desde principal corrupto;
- crash/fallo en cada frontera de migración;
- apertura de documentos antiguos sin modificación;
- regeneración de geometría desde estado semántico sin depender de cachés;
- compatibilidad de revisiones de definiciones D7 y diagnóstico cuando falta una versión requerida.

## 9. Decisiones pendientes antes de implementar

- número/nombre de la versión futura (v2 es una opción, no decisión);
- esquema JSON exacto y DTOs;
- si se almacenan definiciones D7 embebidas o en biblioteca local referenciada, y cómo se garantiza portabilidad offline;
- política de migración explícita y UX;
- algoritmo exacto de canonicalización y alcance del digest;
- política de versiones desconocidas/extensiones;
- manejo de archivos grandes, límites y validación defensiva;
- compatibilidad de definiciones D7 entre documentos y biblioteca.

No modificar el esquema v1 hasta que estos puntos estén resueltos, documentados y probados.

## Aclaración de compatibilidad con D3

La migración descrita aquí es exclusivamente una evolución entre versiones del formato nativo `laserplan-bim` (por ejemplo, v1 a una futura versión), no una cadena de migración desde el formato legacy `laserplan-plan`. La exclusión legacy de D3 permanece intacta. El codec actual v1 persiste las entidades y campos tipados existentes; no incluye aún metamodelo genérico, definiciones D7, tipos ni restricciones persistentes. La auditoría y recomendaciones están en `BIM_PARAMETRIC_TECHNICAL_DECISIONS.md`.

## Relación con la matriz de parámetros y D7

La matriz de campos fuente/derivados de objetos nativos se define en `BIM_NATIVE_PARAMETER_MATRIX.md`. La persistencia futura deberá almacenar los valores fuente tipados y las referencias/versiones necesarias, no copiar parámetros calculados ni relaciones ya representadas por campos nativos. Las definiciones D7 y su cierre transitivo versionado se integran conforme a `BIM_D7_NATIVE_INTEGRATION.md`; no se confunden con los objetos nativos.

## Puerta de aceptación

Los criterios para cerrar el esquema, migración y compatibilidad se integran en `BIM_PARAMETRIC_ROADMAP.md` (P1). No se inicia un codec nuevo hasta cerrar esa puerta.

## Revisión crítica del esquema conceptual

La propuesta de organización se corrigió tras la revisión de `BIM_NATIVE_FORMAT_REVIEW.md`: no hay contenedor genérico obligatorio `types`, `relations` o `constraints`. Las relaciones nativas y D7 se persisten en sus objetos propietarios; las restricciones solo se incorporarán cuando exista un contrato persistente aprobado. El esquema v1 no se modifica.

## Metadatos de origen numérico

El codec v1 no conserva metadatos de valor decimal de origen, resolución ni procedencia. G0.1 exige conservarlos cuando existan; por tanto la evolución v1→v2 es P1 obligatoria antes de BIM-3. La migración preserva los Double existentes y marca la procedencia histórica como desconocida, sin inferirla. Contrato: `BIM_3_CONTRACTS_RESOLVED.md` §7.3.

## Decisión de alcance P1 — metadatos numéricos G0.1

La evolución del formato nativo v1→v2 se convierte en prerrequisito obligatorio antes de BIM-3 para conservar el valor decimal de origen, procedencia y resolución/exactitud cuando la fuente las suministre.

La v2 añadirá registros tipados de procedencia ligados a `elementId + parameterId`; el valor fuente canónico seguirá en el campo tipado de la entidad y no se duplicará en un almacén genérico. La migración v1→v2 conserva los Double existentes y marca origen/resolución/exactitud como desconocidos; no infiere metadatos. La migración legacy `laserplan-plan` continúa excluida.

El contrato vinculante de esta revisión está en `BIM_3_CONTRACTS_RESOLVED.md` §7.3.


## Implementación P1 — schema v2 y migración explícita (2026-12-23)

La decisión de formato queda materializada en la PR #8:

- `schemaVersion: 2`; el payload v2 añade `parameterProvenance`, una colección ordenada de registros tipados con `elementId`, `parameterId`, `origin`, `sourceDecimal`, `resolutionMm` y `accuracyMm`.
- Los valores fuente efectivos continúan exclusivamente en los campos tipados de Level, Node, Wall, Opening y Space. `sourceDecimal` conserva el literal decimal original de entrada; no es una segunda fuente de valor. Se valida que su conversión a Double coincide con el valor fuente vigente.
- Los IDs de parámetro son estables y específicos de categoría. No se usa un mapa String→Any ni se duplican relaciones o parámetros derivados.
- `MANUAL`, `IMPORT` y `BLE` requieren decimal de origen. Resolución y exactitud son opcionales, positivas y finitas; solo se conservan cuando se declaran. `MIGRATED_UNKNOWN` exige decimal/resolución/exactitud nulos.
- El codec escribe v2, lee v1 y v2 con claves exactas y SHA-256. La lectura v1 no escribe ni inventa procedencia.
- `migrateV1ToV2` es pura, determinista e idempotente. Genera registros MIGRATED_UNKNOWN para cada parámetro numérico fuente presente en v1.
- `BimNativeFileStore.migrateToV2` conserva los bytes v1 en backup antes del reemplazo atómico. La operación normal de apertura no migra; `save` rechaza un principal v1 hasta la migración explícita.
- Los comandos Put/Remove de procedencia forman parte del mismo flujo transaccional. Un cambio de valor invalida el registro y el comando inverso restaura la procedencia al deshacer.

La implementación y sus pruebas están pendientes de aceptación por GitHub Actions sobre el SHA final de PR #8. Esta entrega no inicia el kernel geométrico, no añade dependencias y no modifica el formato legacy `laserplan-plan`.


## Cierre P1 — implementación aceptada (2026-12-24)

PR #8 integrada en `main` mediante squash `abadd813480dfea91e07825f1e7efc507b80b7b9`. CI #242 (`51482563715`) SUCCESS sobre el SHA de código `d0ac4cfadf9dc3f99e5265fb88ff82d8ad39d38d`: 60 suites / 558 pruebas de geometría, sin fallos, errores ni omitidas; tests Android, lint y APK correctos. La integración Android captura los decimales originales editados para espesor/altura, los persiste como MANUAL en la misma transacción y conserva Undo/Redo. CI post-merge #244 está en curso y su resultado se añadirá al cerrar la verificación de integración.

P1 queda cerrado. No incluye el kernel geométrico BIM-3 P2, tipos constructivos, catálogo de materiales ni evaluador paramétrico general.

## Formato v3: muros enteros (2026-12-25)

- Añade `walls[].runId` (identidad del muro entero) y `nodes[].throughRunId`
  (muro elegido para mandar, o nulo).
- Solo se escribe v3 si algún muro tiene varios tramos o hay una elección; en
  caso contrario se sigue escribiendo v2. Las versiones anteriores de la app no
  abren v3.
- Los documentos v2 se abren sin convertir. Al guardar por primera vez en v3 se
  conserva el principal v2 en `model.bim.v2`.
- Unir tramos existentes es un comando del usuario, con deshacer; nunca ocurre
  al abrir.

## Formato v9: prestaciones de huecos (2026-12-26)

Cada tipo de carpintería añade `frameMaterial`, `glazing`, `declaredUValue`,
`acousticRaDba` y `fireResistance` (nulos si no se declaran), y cada hueco
`accessible` y `evacuation`. Solo se escribe v9 si alguno se usa; v8 y anteriores
se leen sin cambios. El plano de corte es una preferencia de vista, no del modelo.

## Formato v10: recintos por punto (2026-12-26)

Un espacio puede llevar `location` (`xMm`, `yMm`) con las listas de contorno
vacías: su contorno y superficie se deducen de las caras de los muros. Solo se
escribe v10 si existe alguno; las versiones anteriores se leen sin cambios.

## Formato v11: líneas divisorias (2026-12-26)

`drafting` admite `kind: "separator"` (mismos campos que `line`), que divide
zonas en recintos. Solo se escribe v11 si existe alguna.

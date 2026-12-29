# Auditoría de procedencia numérica y resolución de entrada

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** hallazgo de auditoría y propuesta pendiente de decisión. No cambia G0.1/D3 ni autoriza implementación.

## 1. Contrato G0.1 que debe respetarse

G0.1 exige distinguir:
- valor de modelo utilizado por el dominio BIM;
- representación de cálculo (`Double` en mm);
- valor/representación de origen, cuando sea necesario conservar lo recibido;
- resolución declarada por la fuente;
- exactitud/incertidumbre, solo cuando la fuente la proporciona;
- procedencia del dato.

No se ha decidido que toda entrada deba conservar su texto literal ni que los ceros finales sean siempre semánticos. Sí debe preservarse cualquier valor de origen, resolución o contexto que la fuente declare y que el contrato de entrada necesite conservar.

No se infiere exactitud a partir de resolución, no se redondea el valor de modelo y la resolución de entrada no se convierte en tolerancia geométrica. El dominio manual admite incremento habitual de 1 mm y valores explícitos con décimas de milímetro; importación/BLE debe conservar lo realmente suministrado.

La forma técnica de conservar el dato de origen y sus metadatos quedó expresamente pendiente en `BIM_0_GEOMETRY_CONTRACTS.md` §2.5.1. No se debe fingir que esta parte está implementada.

## 2. Evidencia del código actual

Inspección de `main`:
- `BimLevel`, `BimWall`, `BimOpening` y `BimSpace` guardan parámetros numéricos como `Double`/variantes que contienen `Double`; `BimPoint2` también usa coordenadas numéricas.
- `BimNativeCodec` serializa esos valores como números JSON. No guarda texto decimal original, resolución declarada, incertidumbre ni procedencia por parámetro.
- `BimWallEditorCommands.updateProperties` recibe `lengthMm`, `thicknessMm` y `heightMm` como `Double`; el comando pierde la representación textual de entrada.
- `BimEditorScreen` convierte los campos a `Double` con `toDoubleOrNull` tras normalizar coma/punto. Al presentar el valor usa `DecimalFormat("0.###")`, que elimina ceros finales y no puede recuperar si el usuario introdujo, por ejemplo, `200`, `200.0` o `200.00`.
- No se encontró metadato de resolución/procedencia en el modelo, codec ni contrato paramétrico actual.

Esto no invalida BIM-1/BIM-2 para sus alcances cerrados, pero no demuestra cumplimiento completo del contrato numérico G0.1. La pérdida de ceros finales solo es relevante si la política de entrada los utiliza para declarar resolución; esa relación aún debe especificarse.

## 3. Riesgo acotado

El riesgo real para BIM-3 no es perder el texto literal tecleado. Es que una entrada manual aceptada se redondee o cambie al pasar por el editor, comando, historial o codec. Para importación/BLE, el riesgo futuro es descartar valor o resolución que la fuente sí haya reportado.

La UI actual normaliza coma/punto y convierte a Double. El formato visual de tres decimales no declara exactitud ni resolución. La comprobación necesaria para BIM-3 es que el valor numérico aceptado (incluida una décima de mm) se preserve sin redondeo en todas las transiciones.

## 4. Contrato recomendado

- **Valor de modelo:** el parámetro tipado existente, en mm y representado por Double, es el valor autoritativo para BIM-3.
- **Entrada manual:** incremento habitual de 1 mm y posibilidad de introducir explícitamente 0,1 mm, conforme al dominio aprobado. No inferir exactitud física ni conservar obligatoriamente el texto literal/ceros finales.
- **Importación/BLE futuro:** conservar el valor y la resolución realmente reportados por la fuente. Exactitud/incertidumbre solo si la fuente la declara. No reconstruir estos datos desde Double ni desde el formato visual.
- **Tolerancias:** la resolución de entrada no se convierte en tolerancia geométrica. Cada tolerancia geométrica conserva su finalidad y unidad y se calibra mediante el corpus G0.1/G0.5.
- **Comandos/historial:** los comandos y sus inversas conservan exactamente el valor Double aceptado; Undo/Redo restaura ese mismo valor.

No se necesita un wrapper decimal general, un mapa String→Any ni una estructura paralela de parámetros para BIM-3.

## 5. Persistencia y compatibilidad

El codec v1 ya persiste los valores Double de los parámetros nativos. No se modifica ni se migra para BIM-3 si no se añaden nuevos campos semánticos persistentes.

Antes de incorporar importación/BLE, definir un descriptor tipado de origen/resolución (y exactitud/incertidumbre solo si la fuente la entrega). Si v1 no puede persistirlo, aprobar una nueva versión y migración explícita. Los documentos antiguos tendrán origen desconocido; no asignarles MANUAL, resolución 1 mm ni exactitud retrospectiva.

## 6. Relación con BIM-3

BIM-3 se limita a edición manual de los parámetros nativos actuales. No incorpora importación ni lectura BLE. La falta de metadatos de procedencia en el modelo actual no bloquea el kernel ni exige evolución de formato antes de BIM-3.

Sí es requisito de aceptación demostrar que valores manuales enteros y con décimas pasan por editor, comando, ChangeSet, Undo/Redo y round-trip nativo sin redondeo. La evidencia de precisión/tolerancias geométricas es un trabajo distinto y sigue pendiente de corpus.

## 7. Pruebas necesarias

- Entrada manual entera y con décimas, incluyendo 0,1 mm: preservar el valor numérico en comando, Undo/Redo y codec.
- Coma y punto decimal aceptados como representaciones de entrada equivalentes cuando el valor numérico sea el mismo.
- No inferir exactitud física ni tolerancia geométrica desde el paso de entrada o el formato visual.
- Double finito, dominio/rango y round-trip determinista.
- Para la futura vía importación/BLE: preservar valor y resolución de origen, ausencia como desconocido, y Undo/Redo de los metadatos.
- Si esa vía requiere ampliar el esquema: migración v1 determinista, backup, digest y ausencia de procedencia inventada.

## 8. Dictamen revisado

**No es un bloqueo de P0 para BIM-3** conservar texto literal o procedencia de importación/BLE, porque esas vías no forman parte del alcance de BIM-3. La puerta G0.1 de BIM-3 es la prueba de preservación del valor manual permitido y la ejecución del corpus de precisión/tolerancias geométricas. La preservación tipada de valor/resolución de fuentes externas se convierte en puerta obligatoria antes de introducir importación/BLE.

## Addendum — evidencia de pruebas existente

- `Bim0CorpusTest` conserva coordenadas de fixtures como cadenas decimales (`BigDecimal`) y comprueba que la resolución desconocida permanece `null`; también verifica límites de dominio y declaraciones exactas de los fixtures.
- `BimModelTest` cubre reglas semánticas del documento y `BimNativeCodecTest` cubre round-trip numérico/determinismo.
- Estas pruebas no demuestran que un `BimDocument` persistido conserve el texto decimal introducido por el usuario, la resolución de cada parámetro ni su procedencia. La evidencia de fixtures es independiente del modelo/codec de producción.


## Reconciliación normativa G0.1 — alcance correcto para BIM-3

La lectura completa de `BIM_0_GEOMETRY_CONTRACTS.md` §§2.5.1–2.6 corrige cualquier interpretación más amplia de esta auditoría:

- G0.1 no exige conservar el texto literal tecleado ni los ceros finales de cada entrada. Esa decisión no está aprobada.
- Para entrada manual, el contrato de producto admite incremento habitual de 1 mm y valores explícitos con décimas de mm (0,1 mm). Se conserva el valor numérico sin redondeo geométrico silencioso; la resolución de entrada no se convierte en tolerancia geométrica ni en exactitud física.
- Para importación/BLE, cuando esas vías se incorporen, se debe conservar el valor y la resolución realmente suministrados por la fuente. Incertidumbre/exactitud física solo se conserva si la fuente la declara.
- La representación de cálculo sigue siendo `Double` en mm. No se debe reconstruir resolución o incertidumbre desde el número de decimales formateado.

### Alcance de cierre para BIM-3

BIM-3 trabaja sobre los parámetros nativos actuales y las entradas manuales del editor. No introduce importación geométrica ni lectura BLE. Por tanto, la ausencia actual de un contenedor de procedencia por parámetro no bloquea el kernel BIM-3 ni obliga a migrar `laserplan-bim` v1, siempre que los comandos y el codec preserven los valores numéricos aceptados sin redondearlos.

Antes de incorporar una vía importada o BLE, se deberá definir y persistir un metadato tipado de origen/resolución (y solo la incertidumbre declarada por la fuente), junto con el valor. La evolución del formato se cierra antes de activar esa vía si v1 no puede representarlo. Los documentos v1 existentes tendrán procedencia desconocida; nunca se inferirá.

### Pruebas G0.1 aplicables a BIM-3

- Entrada manual entera y con décimas, incluyendo 0,1 mm: el valor numérico atraviesa comando, Undo/Redo y round-trip nativo sin redondeo.
- No inferir exactitud física desde la resolución introducida ni desde el formato visual de tres decimales.
- Round-trip de Double y pruebas de finitud/rango dentro del dominio aprobado.
- La matriz de precisión/tolerancias geométricas permanece separada y requiere su corpus propio; no se sustituye por pruebas de entrada.

**Dictamen revisado:** la laguna de metadatos de procedencia es un requisito futuro condicionado a importación/BLE, no un bloqueo P0 de BIM-3. La cuestión pendiente para BIM-3 es materializar evidencia de que los valores manuales permitidos no se redondean y definir las tolerancias geométricas por corpus, no conservar el texto literal del usuario.

## Resolución G0.1 — procedencia numérica y prerrequisito de persistencia

El cierre G0.1 de `BIM_0_CLOSEOUT.md` exige conservar valor decimal de origen, resolución declarada y procedencia cuando existan. La política manual Double-only descrita en addenda previos no es suficiente como contrato final.

Se adopta:
- valor fuente nativo tipado sigue siendo la autoridad del modelo;
- metadatos tipados por parámetro conservan valor decimal canónico de origen, procedencia y resolución/exactitud solo si la fuente los declara;
- no se conserva formato cosmético ni se infiere exactitud por cantidad de decimales;
- migración nativa v1→v2 asigna origen/resolución/exactitud desconocidos a los datos históricos;
- la evolución es prerrequisito P1 obligatorio antes de BIM-3.

El contrato normativo está en `BIM_3_CONTRACTS_RESOLVED.md` §7.3 y el diseño de formato en `BIM_NATIVE_FORMAT_EVOLUTION.md`. No se modifica el formato legacy `laserplan-plan`.


## Resolución de implementación P1 — 2026-12-23

La PR #8 implementa el contrato G0.1 en el modelo BIM y el formato nativo:

- El valor BIM efectivo permanece en el campo Double tipado de la entidad.
- `BimParameterProvenance` conserva `sourceDecimal`, `origin` y resolución/exactitud declaradas; la clave es `elementId + parameterId`.
- Los parámetros fuente cubiertos son los valores numéricos de Level, Node, Wall, Opening y Space que existen y están definidos. UNSET/LevelHeight no generan un valor numérico ficticio.
- La conversión de `sourceDecimal` debe coincidir con el Double efectivo. La procedencia conocida exige decimal de origen; MIGRATED_UNKNOWN no admite decimal, resolución ni exactitud.
- Los comandos de procedencia participan en el historial. Cambiar el valor elimina su metadata y Undo/Redo restaura o retira el registro según el estado recuperado.
- Codec v2 escribe metadata; codec v1 sigue siendo legible sin mutación. La migración explícita etiqueta todo dato numérico histórico como MIGRATED_UNKNOWN.

La interfaz de captura de entrada y su conexión con el nuevo comando deben verificarse antes de afirmar que todas las entradas manuales ya conservan el decimal original. La PR #8 cubre el contrato del modelo, comandos, codec y migración; la aceptación de CI sigue pendiente.


## Cierre de implementación G0.1/P1 — 2026-12-24

PR #8 integrada en `main` mediante squash `abadd813480dfea91e07825f1e7efc507b80b7b9`. CI #242 SUCCESS sobre el SHA de código `d0ac4cfadf9dc3f99e5265fb88ff82d8ad39d38d`: 60 suites / 558 pruebas de geometría, sin fallos/errores/omitidas; tests Android, lint y APK correctos. La interfaz de edición manual conserva los decimales originales de espesor y altura solo cuando esos campos cambian; la procedencia se escribe transaccionalmente y Undo/Redo la mantiene coherente. No se inventa procedencia para campos no editados ni para datos históricos v1. CI post-merge #244 está pendiente de conclusión.

El contrato de persistencia G0.1/P1 queda implementado y aceptado por CI de PR. Esto no certifica el kernel geométrico BIM-3 P2.

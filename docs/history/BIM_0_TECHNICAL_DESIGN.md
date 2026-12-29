# BIM-0 — Diseño técnico integrado y ratificado

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

> **Estado:** CERRADO el 2026-12-23 como contrato técnico y evidencia experimental. La ratificación final está en §14 y en `docs/BIM_0_CLOSEOUT.md`.  
> **Fecha inicial del diseño:** 2026-12-22; ratificación técnica: 2026-12-23.  
> **Ámbito:** G0.1–G0.6.  
> **Límite:** no declara implementado el kernel BIM productivo ni sustituye la conformidad que debe demostrarse en BIM-1/BIM-3.

## 1. Objetivo

BIM-0 debe demostrar que el núcleo geométrico constructivo de LaserPlan puede derivar geometría espacial coherente, reproducible y trazable a partir de un único modelo BIM semántico, dentro del dominio cuantitativo aprobado. No debe construir todavía el motor completo ni adelantar BIM-3, BIM-5 o BIM-6.

La fuente de verdad será siempre el documento BIM: elementos, parámetros, relaciones e identidades. Perfiles, regiones, sólidos por bandas, mallas, cantidades, escenas y diagnósticos geométricos son derivaciones inmutables de una revisión concreta. Una derivación nunca corrige ni sustituye los datos BIM.

**Criterio de éxito:** contratos aprobados, corpus reproducible, precisión/tolerancias respaldadas por evidencia, encuentros y procedencia verificables, validez/transacciones especificadas y fronteras arquitectónicas demostradas sin depender de Android ni Filament.

## 2. Estado real inspeccionado y límites de reutilización

En main, :geometry contiene el modelo legado GeometryModel, TransactionCandidate, topología planar, geometría de paredes y el adaptador encapsulado de JTS. El modelo legado mantiene mapas mutables protegidos por sincronización, genera snapshots y usa revisión optimista al confirmar transacciones. GeometryTolerances contiene valores históricos como identidad de vértice de 1 mm y varios epsilon geométricos.

Esto demuestra que existen mecanismos reutilizables como conceptos —identidad estable, snapshots, validación, transacciones candidatas, control de revisión y encapsulación de JTS—, pero no demuestra que sus clases, estructuras o tolerancias sean el diseño correcto del núcleo BIM.

Reglas de transición:

- No convertir GeometryModel en fuente de verdad BIM por extensión incremental.
- No trasladar automáticamente tolerancias del editor legado a BIM-0. En particular, 1 mm de identidad de vértice no puede convertirse en tolerancia universal ni conectar entidades por proximidad.
- Reutilizar algoritmos o código solo después de comprobar su semántica frente al modelo BIM 3D único y su contrato de IDs/topología.
- El formato laserplan-plan legado no se convierte en el formato BIM nativo; D3 exige un formato propio y una futura importación legacy separada.
- Mantener :geometry Kotlin/JVM y :app Android; no crear módulos ni dependencias por este diseño.

El harness de corpus se trabaja aislado en bim-0/corpus-harness (PR draft #1); no forma parte de main mientras no se autorice y ejecute su integración. Sus fixtures y pruebas de dominio no son pruebas de un motor BIM, que aún no existe.

## 3. Modelo conceptual de derivación

La derivación se organiza en cuatro niveles, sin convertirlos en módulos Gradle ni fijar aún APIs:

1. **Snapshot semántico:** revisión BIM inmutable con entidades, parámetros, relaciones y catálogos.
2. **Plan de derivación:** selección explícita de elementos y operaciones necesarias para una finalidad.
3. **Geometría constructiva intermedia:** perfiles 2D, regiones, bandas Z, celdas prismáticas y relaciones de procedencia, todas vinculadas a la revisión.
4. **Consumibles derivados:** sólidos/cuerpos, diagnósticos, cantidades, proyecciones y escenas. Son de solo lectura y reconstruibles.

Cada derivación se identifica por revisión BIM de origen, ámbito/consulta, versión del algoritmo y reglas, configuración de precisión/tolerancias y versión del fixture cuando se trate de validación.

No se persisten mallas ni resultados geométricos como fuente de verdad. Una caché puede existir como optimización, pero su ausencia o corrupción no puede comprometer el documento y nunca convierte un resultado obsoleto en vigente.

## 4. G0.1 — Contrato numérico y estrategia de precisión

### 4.1 Principios aprobados

- Unidad interna: milímetro; coordenadas XYZ; Z positiva hacia arriba.
- Double es la representación de cálculo aprobada por D11.
- Rechazo de entradas y resultados no finitos.
- No redondear durante operaciones geométricas ni alterar silenciosamente parámetros.
- Conectividad determinada por IDs y relaciones explícitas; proximidad numérica no crea topología.
- Tolerancias centralizadas, dimensionalmente tipadas por finalidad y magnitud.
- Dominio cuantitativo de producto v1 según BIM_0_GEOMETRY_CONTRACTS.md §2.6. Su aprobación no demuestra conformidad de algoritmos ni calibra tolerancias.

### 4.2 Separación de datos numéricos

El diseño debe distinguir, sin confundirlos:

- **Valor de modelo:** número utilizado por el dominio BIM.
- **Representación de cálculo:** Double y transformaciones temporales usadas por los algoritmos.
- **Valor de origen:** texto o valor original recibido, cuando sea necesario conservar su representación decimal.
- **Resolución declarada:** incremento reportado por la fuente, si existe.
- **Exactitud/incertidumbre:** metadato de medida proporcionado por la fuente; nunca inferido a partir de la resolución.

No se declara ahora que todos estos campos deban convertirse en una nueva estructura persistida. La forma de round-trip y su compatibilidad con D3 necesitan decisión específica. Tampoco se promete exactitud decimal binaria de Double ni exactitud física del instrumento.

### 4.3 Tolerancias

Cada tolerancia futura debe declarar: nombre semántico, magnitud/unidad, finalidad, ámbito/categoría, escala/rango válido, consumidores, evidencia, consecuencia y pruebas de regresión.

No se admite una constante genérica para identidad, coincidencia de coordenadas, coplanariedad, ángulos, límites Z, área residual, volumen residual o comparación de resultados. La tolerancia de interacción táctil pertenece a presentación y no al motor geométrico.

### 4.4 Campaña experimental obligatoria

Comparar como mínimo:

- JTS con precisión flotante;
- rejillas candidatas con distintas escalas y ámbitos, sin asumir que una rejilla global sea correcta;
- operaciones en coordenadas del marco del documento frente a un marco local temporal;
- geometrías pequeñas situadas en distintos puntos del dominio, incluidos extremos X/Y/Z;
- orden de entrada permutado y regeneración repetida;
- rasgos de 1 mm en las categorías/operaciones que pretendan garantizarlos.

Registrar error geométrico, validez, estabilidad topológica, pérdida/creación de rasgos, falsos positivos/negativos, diagnósticos, tiempo y memoria. El marco local, si se demuestra necesario, será una transformación temporal reversible y determinista; nunca otro sistema persistido ni otra fuente de verdad.

**No decidido:** precisión JTS definitiva, rejilla, origen/selección del marco local, representación persistida del valor de origen, cifras de tolerancia y presupuesto de rendimiento.

## 5. G0.2 — Encuentros 3D por bandas Z

### 5.1 Alcance de primera validación

El primer ámbito de encuentros verticales se limita a muros verticales y huecos alojados en ellos. Pilares, losas, cubiertas, espacios y escaleras no se incorporan a esta operación por compartir coordenadas: cada categoría necesitará contrato propio de perfil, interacción y bandas en su fase.

Los encuentros se resuelven exclusivamente mediante conectividad topológica real del modelo. Dos paredes cercanas sin relación topológica no forman un encuentro.

### 5.2 Pipeline conceptual candidato

El siguiente pipeline sirve como base de diseño, no como algoritmo aprobado:

1. Capturar una revisión BIM y validar parámetros, referencias, coordenadas y relaciones.
2. Obtener el subgrafo de muros conectado mediante vértices/relaciones explícitos para el ámbito solicitado.
3. Resolver para cada muro su intervalo real [zBase, zTop], incluyendo elevación del nivel y baseOffsetMm, conforme al contrato vertical.
4. Recopilar cotas críticas: bases y coronaciones de muros y límites verticales de huecos válidos (zBase + sillHeightMm y zBase + sillHeightMm + heightMm). Un UNSET no aporta un límite inventado.
5. Ordenar y normalizar las cotas críticas; formar intervalos Z consecutivos no nulos.
6. Determinar en cada intervalo qué muros y qué huecos están activos, usando una convención de límites explícita.
7. Construir perfiles planimétricos de los muros activos y resolver su unión mediante el adaptador JTS encapsulado.
8. Resolver recortes de huecos y su interacción con regiones de encuentro sin desplazar ni ajustar huecos.
9. Reconstruir celdas prismáticas por banda y agruparlas en cuerpos derivados, eliminando interfaces internas coincidentes cuando corresponda.
10. Validar geometría, continuidad entre bandas, volumen, interfaces y procedencia.
11. Publicar el resultado solo para la revisión/configuración que lo produjo; descartar resultados obsoletos.

No se adopta una operación booleana 3D general. La construcción espacial se basa en perfiles 2D y extrusión por intervalos Z, conforme a D11.

### 5.3 Convenciones candidatas y cuestiones bloqueantes

Para evitar ambigüedad, se propone explorar bandas semiabiertas [zᵢ, zᵢ₊₁) para clasificar la ocupación de intervalos, con tratamiento explícito de la cota superior final. Esta convención no resuelve por sí sola la generación de caras de frontera: las superficies de contacto entre bandas deben producirse una sola vez y las interfaces internas no deben convertirse en caras exteriores ni contabilizar volumen doble.

Antes de aprobar G0.2 deben resolverse expresamente:

- pertenencia de caras y perfiles exactamente en cada límite Z;
- continuidad y consolidación de bandas adyacentes;
- huecos que empiezan/terminan en límites de banda;
- huecos próximos o coincidentes con un encuentro;
- atribución del recorte cuando un hueco anfitrionado interseca la región física de otro muro;
- diferencia entre unión volumétrica, contacto y frontera compartida;
- encuentros degenerados, extremos libres y perfiles que se solapan de forma no resoluble;
- criterios de degradación frente a invalidez.

**Bloqueo específico:** no debe decidirse si el hueco recorta solo la contribución de su muro anfitrión o también el volumen solapado de otros muros sin fijar antes la semántica física y de procedencia. Un recorte incorrecto podría crear huecos tapados, eliminar material ajeno o duplicar sólidos.

## 6. G0.3 — Regiones, contribución y fronteras

### 6.1 Contrato aprobado

Cada región física derivada conserva exactamente el conjunto de wallId que contribuye geométricamente a su interior. La partición física se representa una sola vez; los contribuyentes múltiples no duplican sólidos, áreas ni volúmenes.

### 6.2 Modelo conceptual de salida

Una salida geométrica debe distinguir, como mínimo:

- **Región física:** componente conectado de geometría planimétrica dentro de una banda.
- **Contribuyentes:** conjunto exacto de IDs de muros que aportan geometría al interior de esa región.
- **Relación de delimitación:** muro que delimita una región sin contribuir a su interior, si la operación necesita esa información.
- **Frontera compartida:** relación explícita entre dos o más regiones que comparten una interfaz física.
- **Diagnóstico de atribución:** evidencia de ambigüedad cuando el conjunto de contribuyentes no pueda determinarse de forma fiable.

La relación de frontera compartida no añade automáticamente el muro a los contribuyentes. No se asigna un muro propietario artificial a una unión.

### 6.3 Identidad derivada

Los IDs BIM son estables y semánticos. Los identificadores de regiones/celdas son derivados, ligados a revisión, algoritmo y ámbito. Deben ser deterministas frente a permutación de entrada, pero no se promete que una región conserve su identificador derivado entre revisiones distintas si cambia su geometría o partición.

No usar índices de malla ni hashes de coordenadas flotantes sin canonicalización como identidad BIM. La estrategia exacta de claves, canonicalización, relaciones de frontera y serialización queda pendiente.

## 7. G0.4 — Validez, diagnósticos y transacciones

### 7.1 Estados de derivación

Se mantiene la clasificación conceptual aprobada parcialmente:

- **VÁLIDO:** satisface los invariantes exigidos para la finalidad solicitada.
- **DEGRADADO:** representación diagnóstica limitada, visible solo si se identifica claramente como tal; no apta para mediciones, cantidades ni operaciones que requieran geometría válida.
- **INVÁLIDO:** no existe geometría fiable para la finalidad solicitada.

El estado pertenece a una derivación concreta, revisión y finalidad; no se propaga como etiqueta global del elemento BIM. La taxonomía y las transiciones exactas aún no están aprobadas.

### 7.2 Validación por finalidad

Los validadores se agrupan conceptualmente en:

1. **Estructurales:** referencias, IDs, finitud, dimensiones y coherencia de parámetros.
2. **Topológicos:** conectividad declarada, cierres y relaciones cuando correspondan.
3. **Geométricos:** degeneraciones, autointersecciones no admitidas, orientación y consistencia de fronteras.
4. **Espaciales:** intervalos Z, continuidad entre bandas, volumen finito positivo cuando aplique e interfaces.
5. **Semánticos:** procedencia, anfitrión/hueco y correspondencia con los elementos BIM.

Un comando declara qué grupos y derivaciones necesita. Una edición puramente semántica no debe bloquearse por un fallo de representación 3D que no consume. Una operación de cantidades o de encuentro sí exige sus derivaciones válidas.

### 7.3 Ciclo transaccional candidato

1. Leer snapshot inmutable de revisión R.
2. Validar precondiciones semánticas del comando.
3. Preparar un candidato y su ChangeSet, sin mutar el snapshot publicado.
4. Calcular únicamente las derivaciones requeridas para validar/confirmar ese comando.
5. Aplicar validadores y producir diagnósticos tipados.
6. Confirmar atómicamente si la revisión vigente sigue siendo R; publicar revisión R+1.
7. Si la revisión cambió, descartar o recalcular el candidato; nunca mezclarlo con la revisión nueva.
8. Programar derivaciones no bloqueantes pendientes para R+1; publicar solo resultados que sigan vigentes.

La cola/escritor único de D10 y el control optimista de revisión son compatibles: la serialización lógica de comandos protege la publicación, mientras que las derivaciones costosas pueden calcularse fuera del escritor sobre snapshots inmutables. La política exacta de reintento, cancelación, Undo/Redo y errores sigue pendiente del diseño de sesión.

**Regla de atomicidad:** si falla una precondición o una derivación declarada obligatoria para el comando, no se publica ningún cambio parcial. No se exige derivar toda la escena 3D antes de cada confirmación.

## 8. G0.5 — Corpus y evidencia

### 8.1 Registro por caso

Cada fixture materializado debe incluir ID estable y familia; entrada semántica mínima con IDs explícitos; revisión/versión del fixture; transformación aplicada si es metamórfico; versión de algoritmo, JTS, JDK/Kotlin y configuración de precisión; oráculo independiente y criterio cuantitativo; diagnósticos permitidos/prohibidos; resultado observado, métricas y evidencia reproducible; estado de madurez.

Los estados DECLARADO, MATERIALIZADO, EJECUTADO, ORÁCULO_VERIFICADO, APROBADO, FALLIDO y BLOQUEADO no son intercambiables.

### 8.2 Oráculos

Preferir, por orden de independencia:

1. solución analítica exacta para geometrías simples;
2. invariantes topológicos/semánticos independientes del algoritmo;
3. conservación de área/volumen dentro de tolerancias calibradas;
4. equivalencia metamórfica con transformación conocida;
5. comparación cruzada entre estrategias de precisión, sin declarar una de ellas verdad por mayoría.

Una captura visual no basta como oráculo geométrico. Las pruebas de UI/render son complementarias y no sustituyen pruebas JVM del núcleo.

### 8.3 Cobertura

- NUM: finitud, escalas, coordenadas grandes/detalle pequeño, permutación y estabilidad.
- DOM: límites cuantitativos aprobados, casos interiores/exteriores y rasgo de 1 mm por categoría/operación.
- JOIN: L/T/cruz/oblicuo, tres o más muros, cotas Z distintas, offsets, extremos, proximidad sin conexión y permutación.
- SRC: contribución individual/múltiple, regiones diferenciadas, frontera compartida y ambigüedad.
- OPN: huecos válidos, próximos/coincidentes, límites verticales, puerta/paso Defined(0) y ventana antigua UNSET.
- VAL: geometría válida, abierta/degenerada, autointersección, volumen, fallback y fallo transaccional.
- META: traslación, cambio de origen de cálculo, subdivisión equivalente de bandas, regeneración, elemento desconectado y cambio localizado de parámetros.

El inventario declarativo JOIN/SRC/OPN/VAL/META existente en la rama del harness debe convertirse progresivamente en fixtures geométricos ejecutables cuando los contratos bloqueantes estén aprobados. No promover escenarios declarados a resultados de aceptación.

## 9. G0.6 — Fronteras arquitectónicas

Se mantienen los módulos existentes :geometry y :app. Los siguientes límites son paquetes/contratos conceptuales, no una orden de crear módulos:

| Frontera | Responsabilidad | Dependencias prohibidas |
|---|---|---|
| Modelo BIM | IDs, entidades, parámetros, relaciones, revisiones y comandos | Android, Compose, JTS expuesto, Filament, E/S |
| Geometría constructiva | Perfiles, bandas, regiones, validación y sólidos derivados | Android, renderer, persistencia concreta |
| Adaptador JTS | Operaciones 2D encapsuladas y conversión controlada | Exposición de tipos JTS al modelo/UI |
| Persistencia BIM | Serialización nativa, integridad, guardado/recuperación offline | Mallas y derivados como fuente de verdad |
| Derivación/caché | Orquestar snapshots y publicar solo resultados vigentes | Mutación del modelo |
| Aplicación/sesión | Comandos, ChangeSet, Undo/Redo, coordinación de vistas | Reglas geométricas constructivas |
| Representación | PlanScene/SpatialScene, selección por IDs BIM | Mutación de modelo o persistencia de índices de malla |
| Renderer | Filament detrás de SpatialRenderer | Autoridad sobre geometría/modelo |

El motor geométrico debe compilarse y probarse en JVM sin Android ni Filament. La persistencia debe abrir/guardar el documento sin renderer. Las escenas/mallas se reconstruyen desde el modelo. Filament ya está elegido por D8; BIM-0 solo debe preparar la verificación de versión/licencia, toolchain, R8, 16 KB, tamaño, CI, memoria y rendimiento antes de una integración posterior autorizada.

## 10. Secuencia de trabajo y puertas de salida

| Orden | Entregable | Condición de salida |
|---|---|---|
| 0 | Congelar baseline documental/corpus | SHA de main, estado del harness y contratos vinculantes identificados |
| 1 | G0.1 experimental | Matriz de precisión/tolerancias con métricas y decisión explícita, sin cifras arbitrarias |
| 2 | G0.2 + G0.3 | Reglas de bandas, huecos, regiones, contribución y fronteras aprobadas |
| 3 | G0.4 | Catálogo de validación/diagnósticos y matriz comando × derivaciones |
| 4 | G0.5 | Fixtures materializados, oráculos independientes y resultados reproducibles |
| 5 | G0.6 | Fronteras verificables, plan de persistencia/renderer y riesgos de integración documentados |
| 6 | Revisión de cierre | Todos los contratos aprobados; bloqueos y evidencia resueltos; decisión expresa del usuario |

G0.6 se aplica transversalmente desde el inicio, aunque su puerta de verificación se cierre al final. G0.2 y G0.3 se diseñan coordinadamente: las regiones físicas determinan procedencia y la procedencia condiciona la interpretación de encuentros/huecos.

## 11. Decisiones todavía necesarias antes de implementar

1. G0.1: elegir la estrategia de precisión y representación del valor de origen a partir de resultados.
2. G0.2: aprobar convención de límites, caras entre bandas, consolidación, recorte de huecos en encuentros y tratamiento de conflictos.
3. G0.3: aprobar identidad derivada y representación de relaciones de frontera compartida.
4. G0.4: aprobar diagnósticos, transiciones y matriz de derivaciones requeridas por comando.
5. G0.5: aprobar oráculos y umbrales tras calibración; definir qué categorías/operaciones garantizan rasgo de 1 mm.
6. G0.6: documentar decisión de persistencia/caché y completar verificación de viabilidad Filament sin introducirlo aún.

## 12. Exclusiones y autorización

Este documento no aprueba los detalles técnicos pendientes ni declara cerrado BIM-0. No define APIs/clases Kotlin definitivas, esquema del formato nativo, tolerancias numéricas concretas, dependencia nueva, módulo Gradle, estrategia de persistencia de valores originales ni implementación del kernel.

No autoriza código de producción, cambios de Gradle/dependencias/workflows, integración de Filament, merge del PR del harness ni inicio de BIM-1/BIM-3. Cualquier implementación posterior requiere revisión del diseño, aprobación expresa y autorización de fase.

## 13. Trazabilidad

Documentos de referencia: AGENTS.md; docs/PROJECT_STATUS.md; docs/BIM_ARCHITECTURE_V1.md §§4.1–4.10, 6.2, 8.0–8.13 y 8.11.1; docs/BIM_0_GEOMETRY_CONTRACTS.md §§1–9.

Código legado inspeccionado en main: GeometryModel.kt, TransactionCandidate.kt, GeometryTolerances.kt, WallJoinGeometry.kt, jts/JtsOverlayAdapter.kt y el paquete persistence. El código citado describe el estado legado y no constituye una aprobación de reutilización directa para BIM.


## 14. Ratificación técnica y cierre BIM-0 (2026-12-23)

Este apartado sustituye cualquier indicación anterior de que el diseño
continuaba siendo una propuesta pendiente de aprobación o que no podía
implementarse por falta de autorización. El usuario ha autorizado expresamente
la ejecución y cierre de BIM-0. Las decisiones ratificadas y sus límites son:

1. **G0.1:** cálculo `Double` en mm; sin rejilla fija global; overlay JTS 2D
   mediante `OverlayNGRobust`, validación de resultados y rechazo/diagnóstico
   si se alteran invariantes; marcos locales solo con evidencia futura.
   Los valores originales/resolución se conservan como metadatos de entrada.
2. **G0.2:** bandas semiabiertas `[zᵢ,zᵢ₊₁)`, actividad por cobertura completa
   del intervalo, perfiles rectangulares y unión física única. Cada hueco
   recorta solo el perfil de su anfitrión; no modifica geometría de otros muros.
3. **G0.3:** regiones con contribuyentes exactos, delimitación/fronteras
   compartidas separadas e identidad derivada acotada a revisión/configuración.
4. **G0.4:** estados `VALID/DEGRADED/INVALID` por derivación y finalidad,
   ciclo de vida separado, dependencias mínimas y confirmación atómica por
   revisión; fallbacks diagnósticos excluidos de mediciones.
5. **G0.5:** corpus versionado y niveles de madurez separados; resultados
   test-only no equivalen a conformidad del motor productivo.
6. **G0.6:** modelo, geometría, persistencia, sesión y renderer desacoplados;
   Filament permanece detrás de `SpatialRenderer` y su integración se valida
   en BIM-4.

El documento `docs/BIM_0_CLOSEOUT.md` contiene la especificación vinculante,
los resultados medidos, las limitaciones, la matriz de salida y la secuencia
BIM-1/BIM-2/BIM-3. Este diseño no autoriza ni implica añadir módulos o
dependencias. El código de producción del kernel se implementará y validará
en las fases correspondientes; BIM-0 queda cerrada sin afirmar esa
conformidad.

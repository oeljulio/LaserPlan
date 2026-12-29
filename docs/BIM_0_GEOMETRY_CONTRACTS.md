# BIM-0 — Contratos geométricos y matriz de aceptación

> **Vigencia (2026-12-29).** BIM-0 se cerró el 2026-12-23 (`BIM_0_CLOSEOUT.md`). La frase de abajo que dice que no está cerrada es anterior.

**Estado:** especificación técnica de trabajo. BIM-0 no está cerrada y no se
declaran contratos implementados. D1–D11 están aprobadas en su alcance
arquitectónico. Este documento define G0.1–G0.6 antes de BIM-1/BIM-3.

## 1. Decisiones y estado

### 1.1 Decisiones aprobadas expresamente

1. **Procedencia compartida (G0.3):** cada región derivada conserva el conjunto
   exacto de todos los wallId que contribuyen a esa región. La unión física se
   calcula una sola vez. La procedencia no asigna propiedad exclusiva ni
   determina el reparto de cantidades.
2. **Dominio numérico de producto v1 (G0.1):** se aprueban expresamente los
   límites y resoluciones de §2.6: extensión horizontal de hasta 2.000.000 mm
   por eje; coordenadas X/Y del marco local entre -2.000.000 y +2.000.000 mm;
   elevación Z entre -100.000 y +500.000 mm; extensión vertical total de hasta
   600.000 mm; dimensión lineal positiva desde 1 mm; rasgo geométrico objetivo
   de 1 mm en operaciones/categorías que declaren soporte; entrada manual con
   incremento habitual de 1 mm y valor explícito de 0,1 mm; y conservación del
   valor/resolución realmente suministrados por importación o BLE.
3. **Tolerancias experimentales (G0.1/G0.5):** sus valores se determinarán a
   partir de un corpus reproducible que cubra escalas, magnitudes, casos límite
   y estabilidad. La aprobación del dominio no aprueba cifras de tolerancia,
   rejillas JTS ni garantías geométricas aún no demostradas.

### 1.2 Propuestas para validación

Los contratos técnicos no aprobados siguen siendo propuestas. La aprobación
del dominio cuantitativo de §2.6 no cierra BIM-0 ni aprueba tolerancias,
precisión/rejilla JTS, rangos semánticos por categoría, estructuras de datos,
APIs, fórmulas internas o presupuestos de rendimiento.

### 1.3 Invariantes transversales — aprobados expresamente (2026-12-22)

Estos invariantes conectan G0.1–G0.6 y quedan aprobados expresamente por el
usuario el 22/12/2026. Su aprobación fija principios arquitectónicos, no APIs,
algoritmos completos ni autorización de implementación.

- **Determinismo de derivaciones:** para la misma revisión inmutable del
  documento BIM, versión de reglas, algoritmo y configuración de precisión, la
  derivación debe ser geométrica y semánticamente equivalente, con identidad y
  procedencia estables, independientemente del orden de entrada. No se exige
  igualdad binaria de coordenadas intermedias si el contrato numérico no la
  garantiza; sí equivalencia dentro de métricas y tolerancias aprobadas.
- **Revisión y atomicidad:** cada comando opera sobre una revisión concreta.
  Valida precondiciones, prepara cambios y calcula las derivaciones exigidas
  por ese comando; confirma todo atómicamente solo si la revisión de origen
  sigue vigente. Si cambió, el resultado se descarta o recalcula; nunca se
  confirma una operación calculada sobre una revisión obsoleta ni se dejan
  cambios parciales. No se exige reconstruir todas las derivaciones para cada
  comando: sus precondiciones geométricas se limitarán a las derivaciones que
  realmente consume. La matriz comando × derivaciones requeridas queda pendiente.
- **Modelo semántico y geometría física:** elementos, parámetros, relaciones
  e IDs BIM son la fuente de verdad. Una derivación puede combinar varios
  elementos en una región física única sin crear elementos BIM propietarios
  artificiales ni duplicar geometría. La identidad y procedencia describen la
  relación con el modelo; no modifican sus elementos fuente.
- **Derivación identificable:** todo resultado geométrico debe poder asociarse
  a la revisión BIM y a las versiones de reglas/configuración que lo
  produjeron. Un resultado obsoleto no puede presentarse ni consumirse como
  derivación vigente.

## 2. G0.1 — Contrato numérico

**Estado (2026-12-22): aprobado parcialmente.** Quedan aprobados los principios
normativos de §2.1: milímetros, `Double` de cálculo conforme a D11, rechazo de
valores no finitos, ausencia de redondeo geométrico silencioso, conectividad por
IDs/relaciones explícitas y tolerancias separadas por finalidad. No quedan
aprobadas la estrategia de precisión JTS, el ámbito de rejilla, el uso de marcos
locales de cálculo ni la representación/persistencia del valor decimal de
origen. Estos puntos requieren diseño y evidencia experimental.

### 2.1 Invariantes propuestos

- Unidad interna: milímetro; cálculo en Double.
- Coordenadas espaciales XYZ, Z positiva hacia arriba.
- Rechazar entradas y resultados no finitos (NaN, infinito).
- No redondear durante operaciones geométricas; redondeo solo en presentación
  o exportación según sus contratos.
- Determinismo de resultado para una misma revisión BIM, versión de reglas,
  algoritmo y configuración, conforme al criterio transversal de §1.3.
- La conectividad procede de IDs y relaciones del modelo; proximidad numérica
  no crea por sí sola un vértice compartido ni una relación.
- Tolerancias centralizadas y separadas por finalidad; no usar una constante
  única para identidad, coplanariedad, ángulos, residuos de área/volumen o
  comparación de resultados.
- Un fallo numérico produce resultado no válido y diagnóstico; no corrige
  parámetros ni geometría de entrada silenciosamente.

### 2.2 Familias de tolerancias

El corpus evaluará por separado: coincidencia de coordenadas; coplanariedad y
límites de bandas Z; umbral angular; dimensión mínima; área residual/sliver;
volumen residual; deflexión de teselado si aplica; y comparación/estabilidad de
geometría derivada. Cada tolerancia declarará magnitud, unidad, finalidad,
escala, consumidores y consecuencia al superarse.

### 2.3 Precisión aún no decidida

No se decide entre precisión flotante y rejilla fija de JTS ni el ámbito de
aplicación de una rejilla. El corpus comparará estabilidad y error geométrico.
Tampoco se fijan cifras. Se evaluará el cálculo en marco local relativo cuando
coordenadas globales puedan degradar operaciones pequeñas; no cambia las
coordenadas globales persistidas ni crea otra fuente de verdad.

### 2.4 Protocolo experimental G0.1 — diseño del corpus numérico

Esta sección concreta cómo obtener evidencia sin anticipar tolerancias ni
confundir los valores heredados del editor 2D con requisitos BIM.

#### 2.4.1 Principios del corpus

- Los fixtures describen dimensiones y relaciones geométricas en milímetros,
  pero sus familias se generan también mediante factores de escala y
  traslaciones. Cada caso registra dimensiones características, coordenada
  global máxima, menor rasgo que debe conservarse y revisión de reglas.
- Separar error de representación numérica, error del algoritmo, efecto de
  precisión/rejilla y decisión semántica/topológica. No atribuir todo fallo a
  una sola tolerancia.
- Usar resultados analíticos conocidos para casos simples (segmentos,
  rectángulos, polígonos ortogonales y áreas/volúmenes calculables). Para casos
  sin solución analítica simple, contrastar invariantes independientes y
  transformaciones metamórficas; JTS no puede ser simultáneamente el algoritmo
  evaluado y la única referencia que lo valida.
- Mantener fixtures de entrada, resultado de referencia, métricas y
  clasificación separados. No guardar solo un booleano pasa/falla.
- Cada ejecución registra versión de JDK, Kotlin, JTS, plataforma, algoritmo,
  configuración de precisión y semilla si hay generación pseudoaleatoria.
  Las pruebas aleatorias deben poder reproducirse con semilla fija.
- Los casos de regresión se conservan al ajustar un umbral. Un cambio de
  tolerancia no puede convertir un fallo conocido en éxito sin explicar qué
  error se acepta y qué geometría se pierde o altera.

#### 2.4.2 Ejes de exploración

1. **Escala geométrica:** familias geométricamente equivalentes escaladas
   hacia arriba y abajo, incluyendo los extremos aprobados de §2.6 y detalles
   de 1 mm en posiciones representativas. El rango de pruebas debe cubrir el
   dominio del producto y sus fronteras, no extrapolar límites no aprobados.
2. **Traslación global:** repetir la misma geometría local en distintos
   desplazamientos XYZ, aumentando la relación entre magnitud de coordenadas
   globales y tamaño del detalle local. Medir desviación de distancias, áreas,
   volúmenes, orientación y topología.
3. **Separación entre rasgos:** aproximar y alejar bordes, vértices y planos
   mediante barridos alrededor de la separación crítica. Registrar cuándo se
   conserva, colapsa o altera un rasgo; la proximidad no debe crear conectividad
   BIM.
4. **Ángulos:** barrer desde configuraciones bien condicionadas hasta casi
   colineales y casi paralelas, incluyendo cambios de orientación y orden.
   Medir estabilidad de intersecciones y clasificación, sin convertir un
   umbral angular en regla de conectividad.
5. **Bandas Z:** probar bases/coronaciones coincidentes, separadas por valores
   pequeños, alturas muy distintas y acumulación de muchas cotas. Verificar
   que el orden de cotas y la activación de perfiles sean reproducibles.
6. **Magnitudes derivadas:** evaluar por separado longitud, área y volumen.
   Un mismo epsilon numérico no se puede reutilizar entre magnitudes con
   distintas unidades.
7. **Valores no válidos:** NaN, infinitos, desbordamientos, subnormales,
   dimensiones nulas/negativas y operaciones cuyo resultado no sea finito.
   El resultado debe ser rechazo/diagnóstico, nunca normalización silenciosa.

#### 2.4.3 Métricas que debe guardar cada fixture

- Desviación absoluta y relativa de coordenadas, longitudes, áreas y volúmenes
  cuando exista referencia independiente.
- Distancia máxima de Hausdorff o métrica de contorno equivalente, junto con
  la métrica elegida y su definición; no sustituir una métrica por otra entre
  ejecuciones.
- Diferencia de número de componentes, anillos, vértices significativos,
  relaciones topológicas y bandas activas.
- Conservación/pérdida de rasgos mínimos definidos por el propio fixture.
- Validez del resultado, diagnósticos, fallback y estabilidad de procedencia.
- Variación entre permutaciones de entrada, regeneraciones y plataformas.
- Tiempo y memoria como observaciones, sin fijar todavía presupuestos de
  rendimiento.

Las métricas relativas no sustituyen las absolutas: cerca de cero pueden
ocultar errores relevantes o volverse inestables. Registrar ambas cuando
tengan sentido y declarar cuándo una no aplica.

#### 2.4.4 Comparación de estrategias de precisión JTS

El corpus comparará al menos el modo flotante robusto heredado y varias
rejillas candidatas tratadas como configuraciones experimentales, no como
opciones aprobadas. Para cada rejilla se registrarán desplazamiento inducido,
cambios topológicos, slivers, validez, estabilidad y coste. Se probará
explícitamente la reducción de precisión en entrada y salida y su efecto
acumulado en operaciones sucesivas.

La rejilla no se elegirá solo porque elimine excepciones: una configuración
que estabilice el overlay pero colapse un rasgo admitido es inaceptable. Tampoco
se asumirá que una rejilla fija es necesaria en todas las operaciones. El
informe deberá justificar si la precisión se aplica globalmente, por operación
o solo en una etapa, y cómo se evita mezclar geometrías calculadas con
configuraciones incompatibles.

#### 2.4.5 Regla para seleccionar tolerancias

Para cada familia se publicará una ficha con: propósito semántico; magnitud y
unidad; entradas consumidoras; rango probado; error observado; peor caso;
falsos positivos y negativos; impacto topológico; dependencias de escala;
configuración JTS; y regresiones. El valor aceptable será el menor margen que
absorba el error numérico medido en todo el dominio admitido sin borrar rasgos
válidos ni cambiar conectividad. Si no existe un intervalo que cumpla ambas
condiciones, no se aumenta la tolerancia: se revisa el algoritmo, el marco de
coordenadas o el dominio admitido y se documenta el bloqueo.

La selección final debe incluir margen explícito respecto al peor caso medido
y validación en fixtures no usados para ajustar el valor. No se fija ahora
factor de seguridad, número de repeticiones ni umbral de error: se justificará
con los resultados y la criticidad de cada operación.

#### 2.4.6 Estructura mínima de cada fixture

Cada fixture versionado tendrá un registro legible y estable con, al menos:

- Identificador único e inmutable; familia, escenario y versión del fixture.
- Dominio/categoría BIM y operación evaluada; versión de reglas y configuración
  del algoritmo/precisión.
- Geometría de entrada en mm, IDs y relaciones topológicas explícitas; datum y
  transformación aplicada (escala/traslación), sin inferir conectividad por
  proximidad.
- Límites de producto ejercitados (X/Y/Z, extensión, dimensión o resolución),
  menor rasgo que debe preservarse y si está dentro/fuera del dominio.
- Oráculo independiente: valor analítico, invariantes esperados o relación
  metamórfica; indicar su método y precisión conocida.
- Resultado esperado semántico/topológico, diagnósticos permitidos y
  prohibidos, y condición de rechazo cuando corresponda.
- Métricas observadas, clasificación del fallo y evidencia reproducible
  (semilla, versiones, configuración y salida mínima necesaria).

Los fixtures de frontera tendrán pares explícitos: valor exactamente en el
límite, inmediatamente representable dentro y fuera del límite según el tipo
numérico de entrada. No se codificará «inmediatamente» como epsilon geométrico:
se registrará el valor decimal/Double concreto usado. Las entradas inválidas o
fuera de rango deben probar rechazo sin mutación; no se recortan ni corrigen
automáticamente.

#### 2.4.7 Matriz de cobertura del dominio cuantitativo aprobado

La campaña cubrirá cada magnitud por separado y combinaciones representativas.
No se generará el producto cartesiano completo de todos los extremos: se
usarán casos unitarios de frontera, pares de extremos y escenarios combinados
seleccionados para detectar interacciones sin hacer el corpus inmanejable.

1. **Extensión horizontal:** proyectos con extensión X e Y por separado y en
   combinación, con span de hasta 2.000.000 mm por eje; comprobar igualdad en el
   límite y rechazo determinista al excederlo.
2. **Coordenadas locales X/Y:** puntos y geometrías próximos a -2.000.000 mm,
   0 y +2.000.000 mm. Combinar coordenadas extremas con detalles locales de
   1 mm y traslaciones equivalentes. No confundir la extensión (span) con la
   posición del origen ni asumir que todo rectángulo de extensión máxima cabe
   en cualquier traslación.
3. **Dominio vertical:** cotas Z en -100.000 mm, datum y +500.000 mm; extensión
   vertical de hasta 600.000 mm; probar extremos inclusivos, acumulación de
   niveles y offsets, y rechazo fuera del intervalo. Distinguir cota absoluta
   local y altura/extensión de un elemento.
4. **Dimensión positiva mínima:** probar 1 mm en cada categoría/operación que
   declare soporte; probar valores inferiores como entrada no conforme y
   verificar rechazo/diagnóstico, nunca colapso silencioso. Los máximos siguen
   limitados por sobre y rango semántico de cada categoría, que deberá
   especificarse antes de implementar esa categoría.
5. **Rasgo geométrico de 1 mm:** incluir separación, espesor, segmento,
   abertura y detalle topológico de 1 mm solo donde la operación declare
   soportarlo. Repetir en origen, coordenadas locales grandes y distintas
   orientaciones. Un rasgo no soportado por una operación debe producir
   incompatibilidad/diagnóstico explícito, no una garantía implícita.
6. **Entrada manual:** verificar incremento habitual de 1 mm sin forzar
   redondeo del valor almacenado; introducir y recuperar explícitamente
   décimas (p. ej. 0,1 mm), incluidas secuencias de edición y presentación.
7. **Importación/BLE:** usar fuentes sintéticas con resoluciones declaradas
   distintas, valores decimales y metadatos presentes/ausentes. Comprobar
   conservación exacta del valor recibido y de la resolución reportada; no
   inferir exactitud, precisión instrumental ni resolución cuando la fuente no
   las declara.
8. **Magnitudes derivadas:** en geometrías analíticas simples, calcular
   longitudes, áreas y volúmenes próximos a los extremos y con rasgos de 1 mm;
   comparar error absoluto/relativo y finitud sin reutilizar tolerancias entre
   unidades distintas.
9. **Interacciones:** combinar de forma selectiva coordenadas grandes + rasgo
   1 mm, Z extrema + acumulación de niveles, encuentros + baseOffset, huecos
   cercanos a límites y permutación de entrada. Cada combinación tendrá un
   propósito de diagnóstico declarado.

La cobertura se reportará como matriz magnitud × operación × frontera ×
transformación, con estados NO_CUBIERTO, EJECUTADO, APROBADO, FALLIDO o
BLOQUEADO, acompañados de evidencia. APROBADO exige oráculo y criterios
cuantitativos satisfechos; una prueba ausente, sin oráculo o solo visual no
cuenta como aprobada.

#### 2.4.8 Diseño de campaña y clasificación de fallos

La ejecución se dividirá en campañas reproducibles:

- **C0 — integridad del corpus:** IDs únicos, fixtures válidos, oráculos
  independientes, metadatos completos y semillas reproducibles.
- **C1 — fronteras de producto:** X/Y, span horizontal, Z, extensión vertical,
  dimensión mínima y entradas dentro/en/fuera de límites.
- **C2 — precisión y transformaciones:** escalas, traslaciones, marcos locales,
  detalles de 1 mm y comparación de estrategias JTS.
- **C3 — semántica geométrica:** conectividad explícita, bandas Z, encuentros,
  huecos, procedencia, validez y fallback.
- **C4 — estabilidad:** permutaciones, regeneración repetida, subdivisión de
  bandas y plataformas/configuraciones soportadas.
- **C5 — regresión y confirmación:** repetir todos los fallos históricos y
  validar tolerancias candidatas en fixtures reservados que no participaron en
  su ajuste.

Cada fallo se clasificará antes de proponer una tolerancia: representación
numérica; condicionamiento/coordenadas; algoritmo; precisión JTS; semántica o
topología; fixture/oráculo defectuoso; o incumplimiento del dominio. Se
registrarán entrada mínima reproducible, primera divergencia, impacto
geométrico/topológico y si el fallo cambia al variar una sola dimensión. Una
tolerancia no se utilizará para ocultar defectos algorítmicos, relaciones
topológicas incorrectas o un oráculo inválido.

#### 2.4.9 Auditoría de valores heredados — no transferibles automáticamente

La implementación actual contiene, entre otros, estos valores:
`VERTEX_IDENTITY_MM = 1.0`, `GEOMETRIC_EPSILON = 1e-6`,
`OUTLINE_EPSILON = 1e-9`, `JOIN_BOUNDARY_MATCH_MM = 1e-4`,
`JOIN_OPENING_COVERAGE_EPSILON = 1e-6` y
`CUTOUT_SLIVER_AREA_MM2 = 1e-4`. El adaptador JTS también usa tolerancias de
partición de área absoluta `1e-3` y relativa `1e-9`.

Son constantes del editor/RAW_UNION heredado, con consumidores y semánticas
propias. No constituyen calibración BIM, no se copian al nuevo contrato y no
deben confundirse entre sí: por ejemplo, identidad de vértice, coincidencia de
borde y área residual no son el mismo problema. Su eventual reutilización
requiere que el corpus BIM la justifique de forma independiente.

#### 2.4.10 Entregables de la campaña

1. Catálogo versionado de fixtures y generadores deterministas.
2. Informe de precisión y escala, incluyendo el límite de coordenadas globales
   respecto al detalle local.
3. Comparativa de modos de precisión JTS y rejillas candidatas.
4. Fichas justificativas por familia de tolerancia.
5. Lista de fallos no solucionables mediante tolerancias y propuesta de cambio
   algorítmico o de dominio.
6. Informe de resultados y propuesta de tolerancias/configuración para revisión
   y aprobación; los límites de producto de §2.6 ya están aprobados y no se
   reabren por los resultados, salvo una decisión expresa posterior. No
   modificar constantes de producción durante la campaña.

La campaña no se considera ejecutada por haber definido este protocolo. Sus
resultados deben obtenerse en la fase técnica autorizada y revisarse antes de
aprobar valores.


### 2.5 Dominio numérico de producto v1 — alcance y marco aprobado

**Decisión de alcance aprobada expresamente (2026-12-22):** el dominio de
producto BIM v1 comprende edificación residencial y comercial, incluidos
edificios de varias plantas. Infraestructura territorial y sistemas GIS quedan
fuera del alcance v1. Esta decisión delimita el tipo de proyecto que debe cubrir el contrato
numérico. Los límites cuantitativos de producto se aprobaron expresamente el
22/12/2026 y se recogen en §2.6. Su validación experimental y las tolerancias
geométricas siguen siendo trabajo pendiente; la aprobación de límites no
equivale a demostrar que cada operación preserve todos los rasgos.

1. **Coordenadas globales XYZ:** intervalo admitido por eje y relación máxima
   entre magnitud de coordenada global y detalle local. Se distinguirán las
   coordenadas persistidas del marco local relativo usado por los algoritmos.
2. **Extensión del proyecto:** dimensiones horizontales y verticales totales
   del edificio/proyecto, sin confundirlas con la posición de su origen en el
   sistema global.
3. **Dimensiones de elementos:** longitudes, espesores, anchuras, separaciones
   y dimensiones verticales mínimas/máximas de los elementos constructivos
   admitidos. Los rangos podrán variar por categoría cuando exista justificación
   de dominio.
4. **Rasgo geométrico mínimo garantizado:** menor abertura, separación,
   espesor o detalle que el producto se compromete a preservar. Debe definirse
   por clase de rasgo y operación; no equivale a una tolerancia de coincidencia.
5. **Dominio vertical:** elevaciones de niveles positivas y negativas,
   alturas de nivel, baseOffsetMm, extensiones de elementos y altura total
   acumulada del edificio.
6. **Resolución de entrada:** granularidad admitida para valores introducidos
   manualmente, importados o recibidos de instrumentos. Se separa de la
   representación y precisión de cálculo internas.
7. **Representación numérica:** Double en cálculos geométricos, validación de
   valores finitos y detección de resultados no representables. Los límites
   del producto deben evitar depender de rangos numéricos teóricos que no sean
   operativamente útiles.

#### 2.5.1 Separación obligatoria de conceptos

- **Límite de producto:** declara qué proyectos, elementos y detalles admite
  LaserPlan. Un valor fuera del dominio se rechaza o diagnostica según el
  contrato de la operación; nunca se recorta ni normaliza silenciosamente.
- **Precisión numérica:** describe el error de representación/cálculo y su
  propagación. Se mide con el corpus y no define conectividad BIM.
- **Tolerancia geométrica:** margen específico de una operación y magnitud
  (coordenadas, coplanariedad, ángulo, área, volumen, etc.). Se calibra dentro
  del dominio admitido y no puede borrar rasgos que el producto promete
  conservar.
- **Resolución de entrada:** describe el incremento o incertidumbre del dato
  de origen. No debe convertirse automáticamente en tolerancia geométrica.

La conectividad continúa determinada exclusivamente por IDs y relaciones
explícitas. Ningún límite, resolución o tolerancia crea conexiones por
proximidad. Los milímetros son la unidad interna; el redondeo queda limitado a
presentación/exportación. El marco local relativo puede mejorar el
condicionamiento numérico sin alterar las coordenadas globales persistidas ni
crear una segunda fuente de verdad.

**Precisión binaria y valor de origen:** `Double` es la representación de
cálculo aprobada por D11, pero no representa exactamente todos los decimales
(por ejemplo, 0,1). Por tanto, «conservar el valor recibido» no debe
interpretarse como exactitud decimal binaria ni como exactitud física del
instrumento. El contrato de entrada/persistencia debe distinguir: valor
numérico recibido, representación usada para calcular, resolución declarada
por la fuente y exactitud/incertidumbre de medida (solo si la fuente la
proporciona). La conversión a `Double`, la persistencia y el round-trip deben
medirse con casos reproducibles; el modo concreto de conservar el dato de
origen y sus metadatos queda pendiente de decisión técnica. No se introduce
ahora un segundo formato numérico ni una nueva estructura de persistencia.

#### 2.5.2 Método para concretar los valores

Los límites de producto ya están aprobados en §2.6. La validación experimental
deberá:

- contrastar requisitos reales de edificación residencial/comercial de varias
  plantas con las capacidades del formato nativo y las operaciones previstas;
- separar límites por eje, extensión total, categoría de elemento, rasgo y
  magnitud derivada, evitando un único máximo/mínimo genérico;
- incluir márgenes operativos justificados y casos próximos a cada frontera;
- probar combinaciones de coordenadas globales grandes con detalles locales
  pequeños, elevaciones negativas y acumulación vertical de niveles;
- verificar que el menor rasgo admitido se conserva en todas las operaciones
  que prometan soportarlo;
- identificar qué valores proceden de requisitos de producto, formato,
  experiencia de entrada, límites numéricos o evidencia experimental;
- proponer el comportamiento ante valores fuera de rango y ante operaciones
  cuyo resultado exceda el dominio, sin mutaciones silenciosas.

Los valores existentes en el editor heredado (incluidos defaults de nivel y
constantes geométricas) no son límites BIM aprobados ni deben trasladarse sin
justificación. El protocolo §2.4 proporciona el método experimental; su
ejecución y los resultados siguen pendientes. La aprobación del dominio cuantitativo no cierra las tolerancias G0.1 ni
declara cerrado BIM-0.


### 2.6 Dominio cuantitativo de producto v1 — aprobado expresamente

**Decisión aprobada expresamente por el usuario el 22/12/2026:** los valores de
esta sección constituyen límites y objetivos contractuales del dominio de
producto BIM v1. Se aplican al marco local del documento y al dominio de
edificación residencial/comercial de §2.5. No son normas de edificación ni
límites impuestos por el medidor láser. Su aprobación no afirma que las
operaciones geométricas ya implementadas o futuras hayan demostrado cumplirlos;
esa capacidad debe verificarse mediante el corpus G0.1/G0.5.

| Magnitud | Propuesta candidata v1 | Motivo y cautela |
|---|---:|---|
| Extensión horizontal total del proyecto, por eje X/Y | hasta 2.000.000 mm (2 km) | Sobre amplio para un edificio o conjunto edificado; no pretende cubrir planificación territorial. |
| Coordenadas X/Y en el marco local del proyecto | entre -2.000.000 y +2.000.000 mm | Permite colocar el origen en una zona conveniente sin confundir desplazamiento con extensión. Debe probarse junto con detalles pequeños. |
| Elevación Z respecto al datum del proyecto | de -100.000 a +500.000 mm | Reserva para sótanos profundos y edificios altos; no implica que todos los niveles o elementos deban alcanzar esos extremos. |
| Extensión vertical total del proyecto | hasta 600.000 mm (600 m) | Consecuencia del intervalo vertical propuesto; requiere casos de acumulación de niveles. |
| Dimensión lineal positiva explícita de un elemento | desde 1 mm; máximo limitado por el sobre del proyecto y la categoría | El mínimo es una hipótesis de resolución de modelado, no una tolerancia. Cada categoría BIM deberá imponer rangos más específicos antes de su implementación. |
| Rasgo geométrico mínimo que se pretende preservar | 1 mm, en operaciones y categorías que declaren soporte | Objetivo exigente que debe demostrarse con el corpus. No se garantiza hasta validar todas las operaciones relevantes; no autoriza a descartar rasgos menores silenciosamente. |
| Entrada manual | incremento habitual de 1 mm, admitiendo valor explícito con décimas de mm (0,1 mm) | Separar comodidad de entrada de la precisión interna. El valor almacenado no se redondeará por el paso visual. |
| Entrada importada o BLE | conservar el valor y la resolución realmente suministrados por la fuente | No inventar precisión ni interpretar resolución como exactitud. La medición láser no limita el dominio geométrico del proyecto. |

#### 2.6.1 Interpretación y límites del dominio aprobado

- Las coordenadas del marco local son distintas de la extensión del proyecto:
  un proyecto de 2 km no obliga a situar su origen en una esquina ni permite
  confundir una traslación grande con una geometría extensa.
- Los límites XYZ se entienden respecto al datum local del documento. La
  georreferenciación, coordenadas UTM y GIS no forman parte del alcance BIM v1
  aprobado; una futura interoperabilidad geográfica necesitaría contrato
  separado y transformación explícita.
- El intervalo Z propuesto es inclusivo para cotas de modelo, no una regla que
  fuerce a muros, espacios o niveles a compartir altura. Se mantiene la
  independencia vertical aprobada en D5.
- El mínimo de 1 mm es el objetivo contractual de rasgo a preservar solo en
  operaciones y categorías que declaren soporte. No es un epsilon, tolerancia
  de coincidencia, precisión de JTS ni garantía de exactitud física. Las
  tolerancias deben ser sensiblemente menores cuando el corpus demuestre que
  la operación puede resolver ese rasgo; si no, esa operación/categoría se
  declara incompatible con la garantía y no puede eliminarlo silenciosamente.
- El máximo de un elemento no debe superar el sobre espacial admitido. Los
  rangos por categoría (muros, huecos, losas, pilares, cubiertas y escaleras)
  quedan por definir en sus contratos de fase, sin extrapolar un rango genérico
  como validación semántica.
- La entrada manual con décimas no significa que el instrumento BLE mida con
  décimas. Se conserva el dato que cada dispositivo reporte y su metadato de
  resolución cuando esté disponible.

#### 2.6.2 Verificación de conformidad posterior a la aprobación

El corpus G0.1 debe incluir, como mínimo:

1. Geometrías próximas a cada límite horizontal y vertical, dentro y fuera del
   dominio, con rechazo/diagnóstico determinista fuera de rango.
2. El mismo detalle de 1 mm en distintas posiciones del marco local, incluidos
   valores próximos a los extremos X/Y y Z.
3. Traslaciones y escalas metamórficas sin pérdida de rasgos ni cambios de
   conectividad.
4. Muros, huecos y encuentros con espesores/dimensiones cercanos al mínimo
   propuesto, y elementos que se aproximen al máximo de extensión.
5. Acumulación de niveles y offsets, elevaciones negativas y resultados
   derivados de longitud, área y volumen.
6. Entrada manual con 1 mm y 0,1 mm, importación decimal y valores BLE con
   resolución de origen distinta, comprobando que no se redondea ni se atribuye
   exactitud no declarada.
7. Comparación de JTS flotante y rejillas candidatas, registrando error,
   validez, estabilidad y pérdida de rasgos en todo el sobre.

La evaluación debe producir una matriz de cobertura por magnitud y operación,
con errores máximos observados, falsos positivos/negativos y fallos. Si una
operación no preserva el rasgo de 1 mm en todo el sobre, se marca como no
compatible con esa garantía; no se oculta elevando tolerancias o eliminando
geometría. Los resultados pueden exigir ajustar algoritmos, restringir
explícitamente las operaciones/categorías que declaran soporte o proponer una
revisión formal del dominio; no modifican por sí solos las cifras aprobadas.
Cualquier cambio del dominio requiere nueva aprobación expresa.

## 3. G0.2 — Encuentros 3D por bandas Z

**Estado (2026-12-22): aprobado parcialmente como dirección arquitectónica.**
Quedan aprobados la conectividad basada en topología explícita, el enfoque de
bandas Z y el uso de perfiles 2D con JTS encapsulado para el primer ámbito de
muros y huecos, sin booleanas 3D generales. La secuencia de §3.1 no constituye
un algoritmo aprobado: siguen pendientes la pertenencia exacta en límites de
banda, continuidad entre bandas, interacción con huecos en fronteras,
terminaciones, interfaces y reglas de conflicto. No implementar esa secuencia
como contrato cerrado hasta resolver estos puntos.

### 3.1 Secuencia algorítmica propuesta

1. Validar parámetros, coordenadas y referencias.
2. Resolver encuentros solo mediante conectividad topológica real
   (vértices/relaciones compartidos), nunca por proximidad aislada.
3. Formar grupos de muros conectados por encuentros relevantes.
4. Calcular base y coronación reales, incluyendo elevación del nivel y
   baseOffsetMm.
5. Ordenar las cotas Z delimitadoras y crear bandas consecutivas no nulas.
6. Activar en cada banda solo muros cuya extensión cubra el intervalo completo,
   según reglas de límites que se validarán.
7. Construir perfiles 2D activos y resolverlos mediante JTS encapsulado, sin
   booleanas 3D generales.
8. Reconstruir geometría espacial por banda, conservando continuidad, identidad
   BIM y procedencia.
9. Validar regiones, sólidos, interfaces entre bandas y cantidades geométricas.
10. Publicar derivaciones asociadas a la revisión del modelo y descartar
    resultados obsoletos.

### 3.2 Casos e invariantes

Casos obligatorios: encuentros L/T/cruzados/oblicuos; dos o más muros
concurrentes; bases, coronaciones y espesores diferentes; elevación de nivel y
baseOffsetMm positivos/negativos; extremos libres y encuentros parciales;
muros próximos sin relación topológica; huecos alejados, próximos, coincidentes
con límites o conflictivos; bandas estrechas y límites Z coincidentes; orden
de entrada permutado y coordenadas globales grandes.

Cada banda tendrá conjunto activo reproducible. Las cotas delimitadoras deben
incluir, cuando afecten a la geometría solicitada, bases y coronaciones reales
de muros y los límites verticales de huecos (alféizar/base y coronación),
calculados conforme a D4 desde la base real del muro. Las bandas adyacentes
compartirán límites coherentes, sin huecos ni doble contabilización de
volumen; la convención exacta de pertenencia en los límites se fijará en el
contrato algorítmico y se probará en ambos lados de cada frontera.

El alcance no se extiende automáticamente a toda categoría BIM v1. Muros y
huecos son el primer ámbito de perfiles verticales; pilares, losas, cubiertas,
espacios y escaleras solo participan en encuentros cuando su contrato de fase
defina explícitamente perfil, interacción y reglas de banda. No se inferirá
compatibilidad geométrica entre categorías por compartir coordenadas.

Ambigüedades, residuos o conflictos no resolubles producirán diagnóstico y
resultado degradado/inválido según G0.4. Los huecos no se desplazarán ni
corregirán silenciosamente.

## 4. G0.3 — Identidad y procedencia compartida

**Estado (2026-12-22): núcleo aprobado; representación pendiente.** El contrato
de contribución exacta por `wallId` y partición física única ya estaba aprobado
y queda ratificado. También queda aprobada la separación conceptual entre
contribución al interior, delimitación de frontera y frontera compartida. La
estructura de datos, identidad estable de regiones y relaciones de frontera
compartida siguen pendientes de diseño.

### 4.1 Contrato aprobado

Cada región derivada conserva el conjunto exacto de wallId que contribuye
geométricamente a ella. Un encuentro puede producir regiones con distintos
conjuntos de contribuyentes; no se asignarán todos los muros del grupo a toda
la unión si no contribuyen a cada región.

La partición física se representa una sola vez: múltiples contribuyentes no
duplican sólidos, áreas ni volúmenes. La procedencia no altera los elementos
BIM originales.

### 4.2 Separación de responsabilidades

- **Contribución geométrica:** conjunto de muros que cubre/construye una región.
- **Identidad BIM:** identidad estable de los elementos fuente.
- **Mediciones:** política independiente para repartir cantidades entre
  elementos cuando se necesiten listados por muro.

La política de reparto de mediciones queda fuera de este contrato y requiere
definición propia antes de producir cantidades atribuibles por elemento.
La procedencia debe ser independiente del orden de entrada. Para evitar
confundir conceptos, el contrato de representación distinguirá: (a) muro que
contribuye al interior/área de una región; (b) muro que delimita una frontera
sin contribuir a su interior; y (c) frontera física compartida por dos o más
regiones. El conjunto `wallId` aprobado en §4.1 representa contribución
geométrica a la región; la relación de frontera compartida se registrará por
separado y no añadirá automáticamente esos muros al conjunto contribuyente.

Si no puede determinarse con fiabilidad la contribución, se emite diagnóstico
y se evitan atribuciones inventadas. La estructura de datos, la identidad
estable de regiones y el tratamiento de fronteras compartidas quedan
pendientes. La política de reparto de mediciones continúa fuera de este
contrato.

## 5. G0.4 — Validez, diagnósticos y fallback

**Estado (2026-12-22): aprobado parcialmente.** Quedan aprobados los principios
de que la validez pertenece a cada derivación y revisión, que los requisitos
dependen del comando consumidor, que una representación degradada es solo
diagnóstica y no se usa para mediciones/cálculos que exijan geometría válida,
y que no se corrigen silenciosamente parámetros ni topología. La taxonomía
final de estados, transiciones, diagnósticos y matriz comando × derivaciones
siguen pendientes de validación mediante el corpus.

### 5.1 Validación propuesta

Cuando corresponda al tipo de sólido, comprobar cierre y conectividad; caras y
aristas no degeneradas; ausencia de autointersecciones no admitidas; orientación
y consistencia de fronteras; volumen finito y positivo cuando el elemento deba
tener volumen; interfaces coherentes entre bandas; e identidad/procedencia
resolubles. No presuponer kernel B-rep general, excluido por D11.

### 5.2 Estados de derivación propuestos

Los estados se aplican a cada derivación geométrica concreta, asociada a una
revisión BIM y a una finalidad/operación; no son una etiqueta global del
elemento BIM ni sustituyen su validez semántica.

- **VÁLIDO:** satisface los invariantes geométricos exigidos para esa derivación
y puede consumirse en las operaciones admitidas por su contrato.
- **DEGRADADO:** solo existe una representación diagnóstica limitada. Puede
  mostrarse identificada como tal para explicar el problema, pero queda
  excluida de mediciones, cantidades, edición basada en esa geometría y
  cálculos que exijan geometría válida.
- **INVÁLIDO:** no existe una representación fiable para la finalidad
  solicitada; no se presenta como geometría correcta ni se utiliza para
  cálculos.

La validez exigida depende del comando: una operación que solo modifica datos
semánticos o una vista puede no necesitar una derivación 3D válida; una
operación que depende de intersecciones, cantidades o geometría constructiva
sí debe declarar sus precondiciones. La matriz comando × derivaciones
requeridas sigue pendiente del contrato de operaciones BIM.

La clasificación exacta, transiciones y diagnósticos tipados deben validarse
con el corpus antes de fijar APIs o identificadores definitivos.

### 5.3 Fallos y transacciones

No modificar silenciosamente parámetros, dimensiones, huecos ni topología para
superar una validación. Si una operación requiere una derivación válida como
condición de confirmación, el fallo impide confirmarla y no puede dejar cambios
parciales. La confirmación debe comprobar que la revisión sobre la que se
calculó sigue vigente, conforme al invariante transversal §1.3. La política de
qué derivaciones son precondición de cada comando se definirá en el contrato
de operaciones BIM; no se impone rechazo universal para cualquier fallo de
visualización.

## 6. G0.5 — Corpus y matriz de aceptación

**Estado (2026-12-22): aprobado parcialmente.** Quedan aprobados los niveles
de madurez y evidencia del corpus (declarado, materializado, ejecutado,
oráculo verificado y aprobado), así como la obligación de identificar versión
de reglas, algoritmo, configuración y evidencia reproducible. Los umbrales
cuantitativos, tolerancias, oráculos concretos y criterios finales por familia
siguen pendientes de resultados experimentales y revisión.

Cada fixture tendrá ID estable, entrada mínima, revisión/versión de reglas,
resultado esperado, invariantes, tolerancias aplicables, diagnósticos permitidos
y justificación. La matriz distinguirá explícitamente estos estados de
madurez, que no son intercambiables:

- **DECLARADO:** escenario incluido en el inventario; todavía puede no tener
  entrada geométrica ejecutable.
- **MATERIALIZADO:** fixture concreto, versionado y reproducible disponible.
- **EJECUTADO:** prueba corrida sobre una implementación y configuración
  identificadas; registrar el resultado, incluso si falla.
- **ORÁCULO_VERIFICADO:** el resultado se contrastó con referencia analítica,
  invariante independiente o transformación metamórfica válida.
- **APROBADO:** cumple el oráculo y todos los criterios cuantitativos y
  semánticos del caso, con evidencia revisable.
- **FALLIDO / BLOQUEADO:** incumplimiento observado o imposibilidad de evaluar
  por contrato, dependencia o evidencia pendiente.

Un caso declarado no cuenta como prueba ejecutada; una prueba ejecutada no
cuenta como aprobada si carece de oráculo independiente. Los inventarios de
cobertura futura se reportan separados del corpus materializado y de los
resultados de ejecución. Cada resultado conserva revisión BIM de entrada,
versión de fixture/reglas, algoritmo, JDK/Kotlin/JTS, configuración de
precisión, plataforma y evidencia mínima reproducible.

| ID | Entrada/transformación | Criterio de aceptación |
|---|---|---|
| NUM-01 | NaN o infinito en entrada | Rechazo explícito, sin mutación |
| NUM-02 | Resultado numérico no finito | Inválido y diagnosticado |
| NUM-03 | Coordenadas grandes/detalle local pequeño | Error dentro del umbral experimental |
| NUM-04 | Escalas muy distintas | Sin pérdida de rasgos admitidos |
| NUM-05 | Valores a ambos lados de umbrales | Clasificación coherente |
| NUM-06 | Permutar entrada | Geometría equivalente |
| NUM-07 | Redondear presentación | Geometría interna inalterada |
| DOM-01 | Extensión X/Y exactamente en 2.000.000 mm por eje | Aceptada; exceder el límite se rechaza sin recorte |
| DOM-02 | Coordenadas locales en -2.000.000, 0 y +2.000.000 mm | Aceptadas en el dominio; fuera de rango se rechaza |
| DOM-03 | Cotas Z en -100.000 y +500.000 mm | Límites inclusivos; fuera de rango se rechaza |
| DOM-04 | Extensión vertical exactamente 600.000 mm | Aceptada; exceder el máximo se rechaza |
| DOM-05 | Dimensión positiva de 1 mm | Aceptada solo por categorías/operaciones que la admitan |
| DOM-06 | Dimensión positiva menor que 1 mm | Rechazo/diagnóstico explícito; sin colapso silencioso |
| DOM-07 | Rasgo de 1 mm en origen y coordenadas locales extremas | Preservado donde se declare soporte; incompatibilidad explícita en otro caso |
| DOM-08 | Entrada manual con paso habitual de 1 mm y valor 0,1 mm | Valor explícito conservado sin redondeo interno |
| DOM-09 | Entrada importada/BLE con resolución declarada | Valor y metadato de resolución conservados; sin inferir exactitud |
| DOM-10 | Entrada importada/BLE sin metadato de resolución | Valor conservado; resolución/exactitud permanecen desconocidas |
| DOM-11 | Proyecto/elemento fuera del sobre XYZ o extensión | Rechazo determinista y sin mutación |
| DOM-12 | Combinación de coordenada extrema y rasgo 1 mm | Error y topología dentro de criterios experimentales; sin pérdida del rasgo |
| DOM-13 | Límites de proyecto y dimensiones de categoría | Validación independiente; no inferir máximos semánticos por categoría |
| JOIN-01 | L/T/cruz/oblicuo | Unión válida, sin solapes no admitidos |
| JOIN-02 | Tres o más muros concurrentes | Procedencia exacta por región |
| JOIN-03 | Bases/coronaciones distintas | Bandas y perfiles activos correctos |
| JOIN-04 | Elevación y baseOffsetMm | Posición Z correcta |
| JOIN-05 | Extremo libre/terminación | Sin extensión accidental |
| JOIN-06 | Muros próximos sin vértice común | No se conectan |
| JOIN-07 | Permutar muros | Mismo resultado y procedencia |
| JOIN-08 | Bandas adyacentes | Sin huecos ni doble volumen |
| SRC-01 | Región de un muro | Contribuyente correcto |
| SRC-02 | Región común a varios muros | Conjunto exacto de contribuyentes |
| SRC-03 | Regiones distintas de una unión | Procedencia diferenciada |
| SRC-04 | Región compartida | Una sola geometría física |
| SRC-05 | Procedencia ambigua | Diagnóstico, sin propietario inventado |
| OPN-01 | Hueco válido fuera del encuentro | Partición conforme al contrato |
| OPN-02 | Hueco próximo/coincidente | Sin desplazamiento silencioso |
| OPN-03 | Puerta/paso con base cero | Coherente con D4 |
| OPN-04 | Ventana antigua UNSET | No inventar alféizar; 3D pendiente |
| VAL-01 | Sólido cerrado y válido | Aceptado |
| VAL-02 | Sólido abierto/degenerado | No clasificado como válido |
| VAL-03 | Autointersección no admitida | Rechazo/degradación diagnosticada |
| VAL-04 | Volumen no finito/no positivo | No apto para cálculos |
| VAL-05 | Fallback diagnóstico | Marcado y excluido de mediciones |
| VAL-06 | Fallo durante comando | Sin confirmación parcial |
| META-01 | Trasladar conjunto | Misma geometría relativa |
| META-02 | Cambiar origen de cálculo | Misma geometría física |
| META-03 | Dividir banda equivalentemente | Mismo sólido total y cantidades |
| META-04 | Regenerar repetidamente | Mismo resultado |
| META-05 | Añadir muro desconectado | Encuentro previo inalterado |
| META-06 | Cambiar parámetro de un muro | Solo derivados dependientes invalidados |

Las pruebas metamórficas incluirán permutación, traslación global, cambio de
origen local, subdivisión equivalente de bandas, regeneración repetida y
adición de elementos desconectados. Se comparará equivalencia geométrica
dentro de tolerancias justificadas, no igualdad binaria de intermedios si no
está garantizada.

El corpus explorará valores alrededor de umbrales, escalas y configuraciones de
precisión. Por familia documentará error máximo, estabilidad, falsos
positivos/negativos y coste. Los valores finales se seleccionarán por evidencia
y se centralizarán; no se copiarán automáticamente tolerancias heredadas ni se
fijarán cifras sin datos. Una tolerancia no se acepta sin unidad, finalidad,
rango de validez, evidencia y regresiones.

La matriz DOM-01–DOM-13 verifica los límites de producto aprobados; no los
redefine ni autoriza a ampliarlos. La matriz NUM-01–NUM-07 y las familias
JOIN/SRC/OPN/VAL/META verifican comportamiento numérico y geométrico. Un
resultado DOM aprobado no implica que todas las operaciones BIM soporten un
rasgo de 1 mm: esa garantía se registra por operación/categoría. Los casos
DOM-05–DOM-07 deben identificar expresamente qué operaciones declaran soporte
antes de poder marcarse APROBADO para esa garantía.

## 7. G0.6 — Separación de geometría, persistencia y Filament

**Estado (2026-12-22): aprobado.** Se ratifica esta frontera como principio
arquitectónico transversal: modelo BIM, motor geométrico Kotlin/JVM,
persistencia offline y adaptador Filament detrás de `SpatialRenderer` son
responsabilidades separadas. Filament no es fuente de verdad ni requisito para
abrir, validar o guardar documentos. La aprobación no autoriza incorporar o
actualizar dependencias ni implementar el adaptador.

G0.6 es una frontera arquitectónica transversal desde el inicio de BIM-0:
condiciona el diseño de fixtures, derivaciones, identidad/procedencia,
validación y transacciones de G0.1–G0.5. No es una etapa que deba posponerse
hasta terminar los contratos geométricos.

| Responsabilidad | Propietario |
|---|---|
| Elementos, parámetros, relaciones e IDs | Núcleo/modelo BIM |
| Construcción y validación geométrica | Motor Kotlin/JVM |
| Documento y recuperación offline | Persistencia BIM |
| Cámara, escena y representación gráfica | Adaptador Filament tras SpatialRenderer |

Filament no es fuente de verdad ni requisito para abrir, validar o guardar el
documento. Escenas, mallas y aceleradores son derivados reconstruibles, no
entidades BIM editables persistidas.

Criterios de viabilidad: generar/validar geometría sin Android ni Filament;
resolver selección hasta IDs BIM estables, nunca índices de malla persistidos;
identificar derivaciones con revisión de origen y descartar resultados
obsoletos; reconstruir escena al reabrir; abrir/guardar sin renderizador; y
tolerar caché ausente/corrupta sin comprometer el documento.

Antes de aprobar integración se verificará versión/licencia/avisos de Filament,
compatibilidad con JDK 17/Kotlin/AGP, empaquetado Android, R8, páginas de
memoria de 16 KB, tamaño APK, CI y rendimiento real. No añadir dependencia,
módulo, NDK ni código de producción por esta especificación; cualquier
incorporación requiere justificación y autorización separadas conforme D9.

## 8. Puerta de cierre BIM-0

BIM-0 no se cierra por aprobar sus principios arquitectónicos ni por redactar
este documento. Requiere cerrar los detalles técnicos pendientes de G0.1–G0.5,
versionar y ejecutar el corpus, incluida cobertura DOM-01–DOM-13; respaldar
tolerancias con resultados experimentales; validar encuentros/procedencia;
obtener resultados reproducibles de validez/fallback/transacciones;
documentar la viabilidad de Filament/persistencia; registrar riesgos y aportar
evidencia de pruebas ejecutadas en la fase autorizada.

### 8.1 Pendientes explícitos

Valores/rangos de tolerancia; modelo de precisión JTS y ámbito de rejilla;
necesidad de marcos locales; representación de regiones/procedencia y
fronteras compartidas; catálogo de diagnósticos y criterios por comando;
límites de rendimiento; reglas para huecos conflictivos; compatibilidad,
licencia y mediciones de Filament en Android.

## 9. Estado y límites

El diseño técnico integrado de estos contratos se desarrolla en
`docs/history/BIM_0_TECHNICAL_DESIGN.md`. Ese documento concreta propuestas de
arquitectura y flujo, pero no eleva a aprobados los detalles pendientes de
G0.1–G0.5 ni autoriza implementación.


- Están aprobadas las decisiones de §1.1 y el dominio cuantitativo de §2.6,
  además de D1–D11.
- El diseño del corpus y sus criterios son especificación documental; no
  constituyen por sí mismos ejecución, resultados experimentales ni conformidad
  demostrada.
- En la rama aislada `bim-0/corpus-harness`, el PR draft #1 mantiene únicamente
  dos archivos Kotlin de pruebas/fixtures. El inventario incluye 28 escenarios
  declarativos JOIN/SRC/OPN/VAL/META pendientes de contratos o representación;
  no son fixtures geométricos ejecutables ni pruebas del motor.
- El HEAD `9438ea8dd2e9f9ccd34ac7b0380d09d16e9f7882` fue verificado por GitHub
  Actions run `51097615498` (`success`): tests unitarios, lint, build Debug y
  carga del artefacto `LaserPlan-debug` completados. Artefacto ID `17563916782`,
  14.250.281 bytes, digest
  `sha256:0a2530d63d554736c86a208baa4cdec98158ec0a1e56816988136859f47197fc`.
  Esta CI valida el harness y el estado de compilación del proyecto en esa
  rama; no ejecuta ni demuestra conformidad de un motor BIM geométrico, que aún
  no está implementado.
- Decisión expresa del usuario (2026-12-22): G0.6 aprobado; núcleo de G0.3
  ratificado; G0.1, G0.4 y G0.5 aprobados parcialmente según los alcances
  indicados en sus secciones; G0.2 aprobado solo como dirección arquitectónica,
  no como algoritmo completo. Los invariantes transversales de §1.3 quedan
  aprobados. Los detalles pendientes no se consideran aprobados por inferencia.
- La publicación de esta especificación es documental. No se han modificado
  código de producción, Gradle, dependencias, módulos ni workflows.
- Esta especificación registra decisiones arquitectónicas y no autoriza por sí
  misma implementación de geometría de producción, cambios de Gradle,
  dependencias, módulos o workflows. BIM-0 quedó cerrada el 2026-12-23;
consultar §10 y `docs/BIM_0_CLOSEOUT.md`.


## 10. Cierre técnico ratificado (2026-12-23)

El cierre vinculante de G0.1–G0.6 se registra en
`docs/BIM_0_CLOSEOUT.md`. Sus decisiones técnicas y límites de evidencia
prevalecen sobre los estados de trabajo históricos de §§2–9.

- G0.1: sin rejilla fija global; overlay 2D con `OverlayNGRobust`, validación
  posterior y rechazo/diagnóstico cuando se alteren invariantes; marcos locales
  solo como optimización demostrada. No hay epsilon universal.
- G0.2: bandas Z `[zᵢ,zᵢ₊₁)`, perfiles rectangulares por muro, unión física
  única, huecos recortan solo la contribución del anfitrión y no desplazan
  material de otros muros; ningún ajuste geométrico silencioso.
- G0.3: conjunto exacto de contribuyentes separado de delimitación/frontera;
  identidad de región derivada, determinista dentro de revisión/configuración.
- G0.4: `VALID/DEGRADED/INVALID` por derivación/finalidad; estados de ciclo de
  vida separados; precondiciones y derivaciones obligatorias por comando;
  publicación atómica por revisión.
- G0.5: corpus y niveles de evidencia definidos; pruebas test-only no certifican
  el kernel productivo.
- G0.6: fronteras modelo/geometría/persistencia/sesión/renderer ratificadas;
  Filament queda para su puerta BIM-4.

**BIM-0 queda cerrada como contratos, diseño y evidencia experimental.** No se
declara implementado ni conforme el kernel geométrico BIM productivo. Esa
conformidad es puerta de BIM-3 y debe probarse con el corpus. Los fixtures y experimentos quedaron integrados en `main` mediante PR #3
(squash `9a75f35ee7cd75bc1ee12dc165e82ef4c9e59a82`). Consultar
`docs/BIM_0_CLOSEOUT.md` para evidencia, cifras y límites exactos.

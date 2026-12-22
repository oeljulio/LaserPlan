# BIM-0 — Contratos geométricos y matriz de aceptación

**Estado:** especificación técnica de trabajo. BIM-0 no está cerrada y no se
declaran contratos implementados. D1–D11 están aprobadas en su alcance
arquitectónico. Este documento define G0.1–G0.6 antes de BIM-1/BIM-3.

## 1. Decisiones y estado

### 1.1 Decisiones aprobadas expresamente

1. **Procedencia compartida (G0.3):** cada región derivada conserva el conjunto
   exacto de todos los wallId que contribuyen a esa región. La unión física se
   calcula una sola vez. La procedencia no asigna propiedad exclusiva ni
   determina el reparto de cantidades.
2. **Tolerancias experimentales (G0.1/G0.5):** los valores se determinarán a
   partir de un corpus reproducible que cubra escalas, magnitudes, casos límite
   y estabilidad. No se adoptan valores numéricos provisionales arbitrarios.

### 1.2 Propuestas para validación

Los demás contratos son propuestas técnicas, no decisiones arquitectónicas
aprobadas por inferencia. Nombres de diagnósticos, estructuras de datos, APIs,
fórmulas internas y presupuestos concretos permanecen abiertos.

## 2. G0.1 — Contrato numérico

### 2.1 Invariantes propuestos

- Unidad interna: milímetro; cálculo en Double.
- Coordenadas espaciales XYZ, Z positiva hacia arriba.
- Rechazar entradas y resultados no finitos (NaN, infinito).
- No redondear durante operaciones geométricas; redondeo solo en presentación
  o exportación según sus contratos.
- Determinismo para una misma entrada, versión de reglas y configuración.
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

## 3. G0.2 — Encuentros 3D por bandas Z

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

Cada banda tendrá conjunto activo reproducible. Bandas adyacentes compartirán
límites coherentes, sin huecos ni doble contabilización de volumen. Ambigüedades,
residuos o conflictos no resolubles producirán diagnóstico y resultado
degradado/inválido. Los huecos no se desplazarán ni corregirán silenciosamente.

## 4. G0.3 — Identidad y procedencia compartida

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
La procedencia debe ser independiente del orden de entrada. Si no puede
determinarse con fiabilidad, se emite diagnóstico y se evitan atribuciones
inventadas. La estructura de datos y el tratamiento de fronteras compartidas
quedan pendientes.

## 5. G0.4 — Validez, diagnósticos y fallback

### 5.1 Validación propuesta

Cuando corresponda al tipo de sólido, comprobar cierre y conectividad; caras y
aristas no degeneradas; ausencia de autointersecciones no admitidas; orientación
y consistencia de fronteras; volumen finito y positivo cuando el elemento deba
tener volumen; interfaces coherentes entre bandas; e identidad/procedencia
resolubles. No presuponer kernel B-rep general, excluido por D11.

### 5.2 Estados de resultado propuestos

- **VÁLIDO:** satisface el contrato y puede usarse en las operaciones admitidas.
- **DEGRADADO:** representación diagnóstica limitada; no puede utilizarse para
  mediciones ni cálculos que requieran geometría válida.
- **INVÁLIDO:** no existe representación fiable; no se presenta como correcta
  ni se utiliza para cálculos.

La clasificación exacta y los diagnósticos tipados deben validarse con el
corpus antes de fijar APIs o identificadores definitivos.

### 5.3 Fallos y transacciones

No modificar silenciosamente parámetros, dimensiones, huecos ni topología para
superar una validación. Si una operación requiere una derivación válida como
condición de confirmación, el fallo impide confirmarla y no puede dejar cambios
parciales. La política de qué derivaciones son precondición de cada comando se
definirá en el contrato de operaciones BIM; no se impone rechazo universal para
cualquier fallo de visualización.

## 6. G0.5 — Corpus y matriz de aceptación

Cada fixture tendrá ID estable, entrada mínima, revisión/versión de reglas,
resultado esperado, invariantes, tolerancias aplicables, diagnósticos permitidos
y justificación. Los casos de regresión se conservarán.

| ID | Entrada/transformación | Criterio de aceptación |
|---|---|---|
| NUM-01 | NaN o infinito en entrada | Rechazo explícito, sin mutación |
| NUM-02 | Resultado numérico no finito | Inválido y diagnosticado |
| NUM-03 | Coordenadas grandes/detalle local pequeño | Error dentro del umbral experimental |
| NUM-04 | Escalas muy distintas | Sin pérdida de rasgos admitidos |
| NUM-05 | Valores a ambos lados de umbrales | Clasificación coherente |
| NUM-06 | Permutar entrada | Geometría equivalente |
| NUM-07 | Redondear presentación | Geometría interna inalterada |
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

## 7. G0.6 — Separación de geometría, persistencia y Filament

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

BIM-0 no se cierra por redactar este documento. Requiere revisar y aprobar los
contratos G0.1–G0.6 aún propuestos; versionar el corpus; respaldar tolerancias
con resultados experimentales; validar encuentros/procedencia; obtener
resultados reproducibles de validez/fallback/transacciones; documentar
Filament/persistencia; registrar riesgos y aportar evidencia de pruebas
ejecutadas en la fase autorizada.

### 8.1 Pendientes explícitos

Valores/rangos de tolerancia; modelo de precisión JTS y ámbito de rejilla;
necesidad de marcos locales; representación de regiones/procedencia y
fronteras compartidas; catálogo de diagnósticos y criterios por comando;
límites de rendimiento; reglas para huecos conflictivos; compatibilidad,
licencia y mediciones de Filament en Android.

## 9. Estado y límites

- Solo están aprobadas aquí las dos decisiones de §1.1, además de D1–D11.
- Los demás contratos son propuestas, no decisiones aprobadas por inferencia.
- No se ha modificado código, Gradle, dependencias, módulos ni workflows.
- No se han ejecutado pruebas, compilaciones, benchmarks ni validaciones físicas.
- Esta especificación no autoriza implementación ni cierre de BIM-0.

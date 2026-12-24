# Contrato transversal de objetos BIM paramétricos

**Estado:** principio arquitectónico aprobado el 2026-12-24; contrato técnico en evolución. Los principios de separación entre tipo e instancia, clasificación de parámetros y coherencia transaccional son vinculantes. Las estructuras internas, interfaces, serialización, reglas concretas y secuencia de implementación siguen sujetas a diseño y pruebas.

## 1. Objetivo y reglas no negociables

LaserPlan modela el edificio mediante objetos BIM semánticos. La identidad y el estado fuente de cada objeto residen en el documento BIM; su geometría constructiva, cantidades, proyecciones y representaciones son resultados derivados.

1. Todo elemento semántico BIM tiene identidad estable, categoría, estado tipado, relaciones explícitas y reglas/invariantes de dominio.
2. Cada categoría conserva su modelo tipado y sus validaciones. No se sustituirán muros, huecos, espacios u otras entidades por mapas genéricos de propiedades sin tipos.
3. Los parámetros fuente y relaciones son autoritativos. Longitudes, áreas, volúmenes, perfiles, sólidos, huellas y símbolos calculados no se convierten en fuentes de verdad paralelas.
4. Toda modificación pasa por comandos del núcleo y una transacción validada. Ningún objeto, componente, vista o herramienta puede mutar nodos, aristas, caras o sólidos directamente.
5. La evaluación es determinista, local y offline. Las mismas entradas, versiones de reglas y configuración producen el mismo resultado.
6. Las unidades internas son milímetros y magnitudes derivadas coherentes; los valores no dimensionales y las referencias conservan tipos propios.
7. Si una modificación rompe una restricción, relación, anfitrión o invariante, se rechaza íntegramente o se presenta un diagnóstico explícito según el contrato de la operación. Nunca se corrige silenciosamente.

## 2. Taxonomía del modelo

### 2.1 Objeto BIM nativo

Entidad de primera clase perteneciente a una categoría incorporada (nivel, muro, hueco, espacio y futuras categorías constructivas). Cada categoría define:
- identidad estable y categoría/versionado de su esquema;
- parámetros fuente tipados y valores por defecto;
- parámetros derivados de solo lectura;
- invariantes y reglas de validación;
- relaciones permitidas y sus cardinalidades;
- operaciones semánticas admitidas;
- dependencias que deben reevaluarse al cambiar;
- contrato de derivación geométrica y diagnósticos.

Las clases tipadas actuales de BIM-1 son la base y se conservan. El contrato común coordina capacidades compartidas sin imponer una superclase rígida ni borrar semántica específica.

### 2.2 Definición, tipo e instancia

La separación entre definición, tipo e instancia es un principio vinculante para los objetos paramétricos:
- **Definición:** esquema versionado de una categoría u objeto que declara parámetros, reglas, relaciones, capacidades y comportamiento permitido.
- **Tipo:** configuración técnica reutilizable de una definición. En elementos constructivos puede describir composición, materiales, espesores de capas, propiedades físicas y reglas constructivas.
- **Instancia:** objeto BIM colocado en el documento, con identidad estable, referencia al tipo cuando corresponda y únicamente las propiedades particulares/overrides autorizados.
- **Objeto nativo:** conserva su categoría y modelo tipado; puede usar tipos constructivos incorporados sin convertirse por ello en una familia D7.
- **Componente D7:** definición personalizada declarativa, separada de las categorías nativas y sujeta a las capacidades D7 aprobadas. D7 no es el mecanismo obligatorio para modelar muros, huecos, espacios u otras categorías nativas.

La definición de tipo no duplica los campos autoritativos de la instancia ni convierte la geometría en identidad. Cada categoría declara qué propiedades pertenecen al tipo, cuáles a la instancia y qué excepciones se permiten.

### 2.3 Parámetros y ámbito de edición

Todo parámetro debe declarar como mínimo:
- ID estable dentro de su definición/categoría y nombre visible traducible separado;
- tipo de dato y, cuando proceda, dimensión/unidad;
- ámbito: tipo o instancia;
- rol: fuente editable, calculado/derivado, heredado o informativo de solo lectura;
- política de edición: editable en tipo, editable en instancia, sobrescribible bajo regla explícita, restringido o no editable;
- valor, valor por defecto y política de ausencia;
- dominio/rango, precisión y validación;
- origen de valor (definición, tipo, instancia, material, regla o cálculo) y comportamiento ante cambios;
- visibilidad/agrupación de presentación, sin que la UI gobierne la semántica.

Clasificación vinculante:
- **De tipo:** define la configuración compartida, por ejemplo material y espesor de una capa. Se edita en el tipo, no directamente en una instancia.
- **De instancia:** describe el elemento colocado, por ejemplo posición, orientación, nivel, desfase o dimensión particular permitida.
- **Derivado:** se calcula desde otros parámetros/reglas; es de solo lectura y no acepta edición directa.
- **Heredado:** procede de una referencia, como las propiedades físicas de un material asignado.
- **Restringido:** su valor está condicionado por relaciones o reglas; cualquier cambio debe satisfacerlas o rechazarse con diagnóstico.
- **Sobrescribible:** admite una excepción de instancia únicamente si la definición/tipo declara expresamente qué parámetro puede sobrescribirse y bajo qué límites.

Un tipo constructivo multicapa calcula el espesor total como suma de los espesores de sus capas. No se mantiene un espesor total editable independiente que pueda contradecir la composición. Para obtener otra composición se edita el tipo o se crea/selecciona otro tipo; nunca se altera una instancia ignorando las reglas del tipo.

Tipos de datos iniciales: longitud, área, volumen, ángulo, entero, real, booleano, texto, enumeración, material/referencia tipada e identidad. Una referencia a otro objeto no se serializa como texto libre.

Los parámetros calculados no se persisten como valores autoritativos. Si se cachean, la caché debe poder descartarse y reconstruirse, con clave que incluya revisión de entradas y versiones de evaluador/regla.

### 2.4 Relaciones y restricciones

Son conceptos diferentes y se modelan por separado:
- **Relación:** vínculo semántico tipado entre objetos (anfitrión-hueco, pertenencia a nivel/espacio, soporte, conexión, asociación o dependencia).
- **Restricción:** condición que debe cumplir el estado (coincidencia, horizontalidad, perpendicularidad, distancia, ángulo, igualdad, simetría, fija, etc.).
- **Referencia geométrica:** plano, eje, punto, cara o conector identificado y propiedad por un objeto o contexto de trabajo.
- **Regla de categoría:** invariantes propias de muro, hueco, espacio u otra clase.

Cada relación declara tipos origen/destino, cardinalidad, dirección, ciclo permitido/prohibido y comportamiento ante eliminación/cambio de anfitrión. Las referencias deben apuntar a IDs semánticos o subreferencias estables, nunca a índices de malla ni posiciones accidentales de una triangulación.

Las restricciones persistentes del documento no deben confundirse con Snap, Orto, Polar o rejilla temporales de BIM-2.1. Las restricciones temporales guían una operación; solo se convierten en restricciones persistentes mediante un comando explícito.

## 3. Evaluación paramétrica

### 3.1 Grafo de dependencias

Las dependencias se expresan explícitamente. La evaluación construye el cierre transitivo de objetos/propiedades afectados y un orden determinista. Los ciclos se rechazan con diagnóstico que identifique el ciclo; no se resuelven mediante iteraciones silenciosas.

El grafo debe permitir distinguir:
- dependencia de parámetros;
- dependencia relacional entre objetos;
- dependencia de geometría derivada;
- dependencia de cantidades/documentación.

### 3.2 Reglas declarativas

Las reglas son datos tipados interpretados por un evaluador controlado, no código ejecutable del usuario. Deben limitar operaciones y funciones permitidas, comprobar compatibilidad dimensional y detectar referencias inexistentes, ciclos, desbordamientos y resultados no finitos.

No se admiten Kotlin/Java, scripts arbitrarios, reflexión, acceso al sistema, red, plugins ejecutables ni callbacks externos dentro de definiciones. Las reglas no reciben APIs para mutar topología: describen intención y solicitan operaciones semánticas al núcleo.

### 3.3 Restricciones y resolución

No se presupone un solucionador universal en la primera versión. Cada familia de restricciones tendrá:
- dominio y semántica definidos;
- precedencia y política de conflicto explícitas;
- clasificación como dura o asistida, si aplica;
- resultado determinista y diagnóstico explicable;
- pruebas de grados de libertad, redundancia, incompatibilidad y sobre-restricción.

Una operación no puede alterar parámetros no seleccionados para «hacer encajar» el modelo sin una política aprobada y visible. Ante ambigüedad, se rechaza o solicita una elección explícita.

### 3.4 Secuencia de mutación

Contrato propuesto para cada comando paramétrico:
1. validar ID/revisión de origen y permisos de operación;
2. construir estado candidato inmutable;
3. identificar relaciones y dependencias afectadas;
4. validar parámetros fuente y reglas de categoría;
5. evaluar dependencias en orden determinista y detectar ciclos;
6. solicitar al kernel las operaciones geométricas necesarias;
7. validar topología, perfiles, bandas Z, anfitriones y geometría derivada;
8. publicar una sola revisión si todo es válido; en caso contrario descartar el candidato completo;
9. producir ChangeSet con objetos/parámetros/relaciones afectados, diagnósticos y datos suficientes para Undo/Redo.

El kernel geométrico no cambia parámetros fuente por su cuenta. El evaluador no publica geometría parcial. Las previsualizaciones son resultados temporales y no mutan ni persisten el documento.

## 4. Identidad, cambios e historial

- Los IDs de objetos sobreviven a cambios de parámetros, tipo, regeneración y representación.
- Un cambio de topología puede crear/eliminar subentidades según un contrato semántico explícito; debe registrar correspondencias y consecuencias, no reutilizar IDs arbitrariamente.
- El ChangeSet debe distinguir cambios directos del usuario, cambios derivados por dependencia y entidades geométricas/topológicas afectadas.
- Undo/Redo restaura el estado semántico anterior mediante transacciones compensatorias y vuelve a evaluar derivaciones con las mismas versiones de reglas; no restaura cachés como verdad.
- Un fallo de evaluación deja intactos documento, revisión e historial.
- Los diagnósticos tienen código estable, severidad, objetos/parámetros relacionados y explicación apta para UI/log.

## 5. Geometría derivada y núcleo

La geometría constructiva es producto de una función de derivación versionada sobre objetos, parámetros, relaciones y referencias. Debe conservar atribución por ID BIM y permitir reconstrucción determinista.

El núcleo controla:
- topología compartida y conectividad;
- perfiles, bandas Z y volúmenes;
- uniones y terminaciones;
- huecos anfitrionados y recortes;
- validez, tolerancias y diagnósticos;
- publicación transaccional.

Los objetos definen intención y parámetros; no son propietarios de algoritmos de bajo nivel ni de estructuras mutables del kernel. JTS permanece encapsulado para las operaciones 2D acordadas; no se introduce una dependencia geométrica nueva por esta especificación.

## 6. D7: sistema separado de componentes reutilizables

D7 permite que el usuario cree componentes personalizados sin programar. Se apoya en el contrato paramétrico, pero no reemplaza los objetos nativos:
- las definiciones D7 tienen identidad y versiones inmutables;
- tipos e instancias referencian una revisión concreta de definición;
- la composición declarativa debe ser acíclica;
- las piezas no reciben acceso directo a topología;
- las interacciones con objetos nativos pasan por capacidades explícitas autorizadas por D7 (en v1, HOST_ATTACH y HOST_OPENING);
- no se permite que un componente personalizado se haga pasar por Wall, Opening u otra categoría nativa;
- actualización de definición no altera instancias existentes silenciosamente; requiere migración/actualización explícita y transaccional.

El catálogo de categorías, conectores, límites de composición y comportamiento de bibliotecas requiere especificación propia. Los límites numéricos 4/32/128 señalados en documentos anteriores siguen siendo propuestas sin aprobación.

## 7. Pruebas de aceptación del contrato

Antes de implementar el contrato deberán definirse pruebas automatizadas para:
- determinismo de evaluación y orden estable;
- preservación de IDs y overrides;
- validación dimensional y de rangos;
- relaciones válidas, cardinalidad y eliminación;
- ciclos directos e indirectos;
- restricciones incompatibles/sobre-restringidas;
- propagación de cambios y cierre transitivo de dependencias;
- rollback total ante error de regla, geometría o topología;
- ChangeSet y Undo/Redo de cambios directos y derivados;
- regeneración geométrica idéntica desde estado semántico;
- independencia Android/JVM y funcionamiento offline;
- compatibilidad de versiones de definición y diagnóstico de migraciones.

## 8. Decisiones y asuntos pendientes

**Principios vinculantes ya aprobados:** modelo BIM único; geometría derivada; núcleo controla mutaciones; objetos nativos semánticos; D7 separado; persistencia paramétrica conforme a D3; Kotlin/JVM y mm internos.

**Propuestas técnicas de este documento, aún por validar:** forma concreta de interfaces/DTO, identificadores y serialización de parámetros, DSL/AST de reglas, catálogo exacto de tipos, solucionador y precedencia, política detallada de borrado/reasignación relacional, formato ChangeSet ampliado y esquema de cachés.

No iniciar implementación hasta revisar estas propuestas, cerrar las decisiones pendientes y aprobar un plan de fase con pruebas y migraciones.

## Addendum de contraste con el código actual

La matriz de evidencia, recomendaciones de implementación y límites exactos D7 están en `BIM_PARAMETRIC_TECHNICAL_DECISIONS.md`. En particular, los campos nativos `hostWallId`, `startNodeId`, `endNodeId`, `levelId` y límites de espacio ya expresan relaciones y no deben duplicarse en una tabla genérica; `BimChangeSet` aún solo contiene `changedElementIds`; Orto/Polar son temporales. D7 conserva composición declarativa DAG, definición/versionado y embebido transitivo, instancia raíz anfitrionada, piezas sin capacidad de anfitrión, `HOST_ATTACH`/`HOST_OPENING` y sin instancias hijas en v1.

## Descomposición por categoría y evaluación incremental

La matriz de campos fuente/derivados de Level, Node, Wall, Opening y Space, junto con el grafo reconstruible de dependencias y el ChangeSet objetivo, se concreta en `BIM_NATIVE_PARAMETER_MATRIX.md`. La frontera con D7 y las capacidades de hosting v1 se concreta en `BIM_D7_NATIVE_INTEGRATION.md`.


## Decisión aprobada — tipos constructivos y propiedades de instancia (2026-12-24)

Se aprueba como principio transversal que los objetos paramétricos separen definición/tipo e instancia. En elementos constructivos, el tipo puede contener materiales, composición de capas, espesores, propiedades físicas y reglas de comportamiento; la instancia conserva identidad, colocación, relaciones y solo los overrides expresamente permitidos.

La definición de tipo no duplica los campos autoritativos de la instancia ni convierte la geometría en identidad. Cada categoría declara qué propiedades pertenecen al tipo, cuáles a la instancia y qué excepciones se permiten.

El inspector contextual distingue ambos ámbitos y muestra el origen/estado de cada parámetro. La edición de un tipo debe identificar las instancias afectadas, permitir revisar el impacto y aplicarse como una única operación transaccional. Duplicar un tipo crea una variante independiente; cambiar el tipo de una instancia es una operación explícita.

Los materiales son definiciones tipadas reutilizables con sus propiedades físicas propias. Las capas de una composición referencian materiales; no copian sus propiedades físicas. El espesor total de una composición multicapa es derivado de las capas y no puede contradecirlas.

Esta decisión no aprueba todavía el catálogo de propiedades físicas, las normas de cálculo, el formato de almacenamiento de tipos/materiales, las fórmulas concretas, el editor visual ni su implementación. Deben especificarse y probarse antes de incorporarlos. No amplía D7 ni permite scripts ejecutables; el núcleo BIM mantiene el control exclusivo de operaciones y topología.

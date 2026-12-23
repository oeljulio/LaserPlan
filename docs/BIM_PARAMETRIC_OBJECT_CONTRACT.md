# Contrato transversal de objetos BIM paramétricos

**Estado:** especificación técnica propuesta, elaborada tras la auditoría paramétrica del 2026-12-23. Desarrolla el principio arquitectónico transversal y D1/D3/D7/D10/D11; no cambia su alcance aprobado ni autoriza implementación. Los contratos aquí descritos requieren revisión técnica antes de convertirse en especificación normativa de código.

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

Estos conceptos se usan cuando la categoría o el sistema D7 los necesite, pero no se fuerza a todos los objetos nativos a ser familias personalizadas:
- **Definición:** esquema/plantilla versionada que describe parámetros y comportamiento permitido.
- **Tipo:** conjunto reutilizable de valores iniciales o configuraciones de una definición.
- **Instancia:** objeto colocado en un documento con ID propio, referencia a definición/tipo cuando corresponda y overrides de instancia autorizados.
- **Objeto nativo sin familia:** puede tener parámetros y reglas tipadas incorporadas por categoría sin requerir una definición D7 editable por el usuario.

### 2.3 Parámetro

Todo parámetro debe declarar como mínimo:
- ID estable dentro de su definición/categoría y nombre visible traducible separado;
- tipo de dato y, cuando proceda, dimensión/unidad;
- ámbito: tipo o instancia;
- rol: fuente editable, calculado/derivado o informativo de solo lectura;
- valor, valor por defecto y política de ausencia;
- dominio/rango, precisión y validación;
- visibilidad/agrupación de presentación, sin que la UI gobierne la semántica.

Tipos iniciales a soportar conceptualmente: longitud, área, volumen, ángulo, entero, real, booleano, texto, enumeración, material/referencia tipada e identidad. Una referencia a otro objeto no se serializa como texto libre.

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

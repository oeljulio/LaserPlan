# LaserPlan — Herramientas de trabajo y componentes paramétricos

**Estado:** catálogo funcional preliminar y registro de requisitos. D7 (componentes paramétricos declarativos) está aprobada en su alcance arquitectónico; este documento no sustituye sus contratos vinculantes en docs/BIM_ARCHITECTURE_V1.md. Las herramientas y entregables que se identifican como pendientes siguen sin aprobación por fase. No autoriza implementación ni modifica D11.

## 1. Principios obligatorios

- Un único documento/modelo BIM espacial 3D es la fuente de verdad.
- Las vistas geométricas 2D y 3D seleccionan entidades BIM por identidad estable y ejecutan operaciones mediante los mismos comandos/transacciones del núcleo.
- Ninguna herramienta puede mantener una copia editable independiente de geometría BIM.
- Las previsualizaciones son temporales; solo una operación validada puede publicar cambios.
- Unidades internas en milímetros; geometría Kotlin/JVM independiente de Android.
- Las operaciones preservan topología, relaciones y restricciones o se rechazan con diagnóstico. Nunca corrigen silenciosamente ni dejan mutaciones parciales.
- Las herramientas gráficas auxiliares (líneas, arcos, textos, símbolos y anotaciones) deben distinguirse de los elementos constructivos. No generan sólidos ni conectividad BIM salvo que una operación explícita y validada las convierta en entidades BIM.
- La interfaz no debe mostrar todas las operaciones simultáneamente: herramientas contextuales, comandos buscables y paneles de propiedades pueden organizar el catálogo sin limitar el modelo funcional.

## 2. Catálogo funcional de herramientas

El catálogo es una referencia de capacidades que debe cubrir la plataforma. No implica que todas deban implementarse en BIM-3 ni que todas estén aprobadas como entregables de una sola fase.

### 2.1 Navegación y control de vistas

- Seleccionar vista/orientación: superior, inferior, frontal, posterior, izquierda, derecha y orientación definida por usuario.
- Proyección ortogonal y perspectiva en 3D.
- Zoom, encuadre, paneo, órbita, foco en selección, vista anterior/siguiente y encuadre de todo.
- Planos de trabajo, ejes, niveles, rejillas y referencias temporales.
- Crear/editar planos de sección, cajas de recorte y rangos de vista.
- Mostrar/ocultar categorías, niveles, elementos, referencias y geometría auxiliar.
- Cambiar entre vista geométrica y representación técnica sin duplicar el modelo.

### 2.2 Selección e inspección

- Selección simple por toque/clic; selección múltiple.
- Selección por ventana de inclusión/cruce, polígono o lazo.
- Añadir/quitar de selección; invertir selección; seleccionar similares.
- Filtros por categoría, tipo, nivel, disciplina, propiedades y estado.
- Ciclar entre entidades solapadas; selección de anfitrión, componente, subelemento o relación.
- Resaltar preselección, selección, restricciones y relaciones.
- Inspeccionar propiedades, parámetros, conectores, anfitriones, dependencias e historial.
- La selección debe resolver el ID BIM, no el triángulo, arista o primitiva de render.

### 2.3 Creación de elementos constructivos

Herramientas de creación guiada por parámetros, referencias y previsualización para las categorías previstas en D11:

- Muros: por dos puntos, longitud/dirección, polilínea y encadenado; alineación por eje/cara; unión o terminación explícita.
- Huecos: puerta, ventana y abertura genérica, alojados en anfitrión y con dimensiones/antepecho/altura de inserción.
- Espacios: definición por límites y validación de cierre/contención.
- Losas: contorno, espesor, nivel y desfase.
- Pilares: perfil/sección, posición, orientación, altura y restricciones de nivel.
- Cubiertas: contorno, pendientes, alturas y reglas de borde, sujeto a especificación.
- Escaleras: niveles de inicio/fin, ancho, desarrollo, huellas/contrahuellas y reglas de configuración, sujeto a especificación.

La lista refleja el alcance arquitectónico BIM v1 de D11; no significa que todas estas categorías deban entrar en el primer incremento de BIM-3. La secuencia exacta debe respetar el alcance aprobado de BIM-3 (muros verticales, huecos y espacios) y planificar los demás tipos en incrementos posteriores.

### 2.4 Geometría auxiliar y documentación

- Línea, polilínea, rectángulo, círculo, arco, elipse y curvas; puntos y ejes de referencia.
- Texto, etiquetas, símbolos, llamadas, niveles, marcas y anotaciones.
- Capas/categorías gráficas, estilos, patrones y agrupación de anotaciones.
- Estas primitivas pertenecen a la capa de documentación/representación, no son elementos constructivos ni sustituyen la geometría BIM.

### 2.5 Modificación geométrica y topológica

- Mover, copiar, rotar, reflejar, alinear, distribuir, matriz/patrón y desplazar.
- Cambiar dimensiones, espesor, altura, elevación, orientación, perfil y parámetros.
- Offset, recortar (Trim), extender (Extend), dividir, fusionar y prolongar.
- Empalme y chaflán cuando tengan semántica geométrica definida.
- Reubicar, redimensionar y cambiar anfitrión de huecos.
- Modificar contornos de losas, espacios y otros perfiles.
- Edición de vértices, ejes y perfiles con restricciones y previsualización.
- Operaciones entre elementos: unir, separar, conectar, desconectar, agrupar y desagrupar, siempre con semántica BIM explícita.

**Regla:** no se permite que una operación visual mueva o fusione nodos compartidos sin resolver sus dependencias. El núcleo calcula el impacto, valida restricciones y relaciones, genera diagnóstico y publica un único cambio transaccional o rechaza toda la operación.

### 2.6 Captura, alineación y precisión

Capacidades existentes en BIM-2.1 que deben preservarse y ampliarse:

- Snap a nodos, extremos, vértices, puntos medios, centros, cuadrantes e intersecciones.
- Referencias perpendicular, paralela y extensión.
- Orto horizontal/vertical; seguimiento polar configurable; rejilla adaptativa.
- Entrada numérica exacta, unidades explícitas y precisión interna superior a la precisión de presentación.
- Previsualización dinámica durante toque/arrastre y restricciones temporales.
- Snap geométrico no equivale automáticamente a conectar topología: el usuario o una regla explícita debe confirmar la operación BIM correspondiente.

### 2.7 Restricciones, relaciones y parámetros

- Restricciones geométricas: coincidente, horizontal, vertical, paralela, perpendicular, colineal, tangente, concéntrica, igual, distancia, ángulo, radio, fija y simetría.
- Restricciones dimensionales y relaciones entre elementos: alineación, separación, anfitrión-hueco, conexión, soporte, pertenencia a nivel/espacio y dependencia.
- Cotas asociativas: lineal, alineada, angular, radial, diámetro, elevación y coordenada, según contexto.
- Las cotas asociativas pueden medir y, cuando estén definidas como conductoras, modificar parámetros a través del núcleo; una cota de referencia no debe mutar geometría.
- Resolver ciclos, grados de libertad, conflictos y sobre-restricción con diagnósticos explicables. No ocultar conflictos ni alterar valores sin autorización.

### 2.8 Medición y análisis

- Medición de distancia, longitud, ángulo, radio/diámetro, área, perímetro, altura, pendiente, desnivel y coordenadas.
- Medición entre puntos, caras, ejes, elementos y referencias.
- Propiedades derivadas: superficies, volúmenes y cantidades cuando la geometría válida permita calcularlas.
- Resultados con unidades, precisión, referencias y estado de validez; no sustituir parámetros fuente por cantidades derivadas.
- Integración futura de telémetro BLE: asignar una lectura a una referencia/medición seleccionada mediante flujo explícito, conservar historial y trazabilidad.

### 2.9 Uniones, conectividad y anfitriones

- Crear/resolver encuentros L, T, cruz y oblicuos.
- Resolver terminaciones, uniones de varios muros, espesores distintos, alturas/bases distintas y cambios de nivel.
- Dividir muros en intersecciones cuando lo exija la topología, manteniendo identidad/relaciones según contrato.
- Gestionar huecos anfitrionados, límites cercanos a uniones, solapes y conflictos.
- Diagnosticar desconexiones, huecos, autointersecciones, geometrías degeneradas y conflictos.
- La unión topológica, el encuentro de volúmenes y la representación gráfica son operaciones distintas y coordinadas.

### 2.10 Documentación y publicación

- Vistas de planta documental, secciones, alzados, detalles y láminas.
- Cotas, niveles, ejes, etiquetas, leyendas, símbolos, tablas y llamadas.
- Escalas, grosores, tipos de línea, tramas, rellenos y estilos de anotación.
- Perfiles de representación por disciplina, finalidad, jurisdicción y edición del estándar.
- Exportación PDF y, si se aprueba su alcance/interoperabilidad, formatos de intercambio como DXF/IFC; no se presupone que estén incluidos en BIM-3.
- Comprobaciones de conformidad separadas de estilos gráficos; cada comprobación identifica norma/edición, jurisdicción, alcance, entradas y diagnósticos.

## 3. Componentes y objetos paramétricos

### 3.1 Objetivo y principio

El entorno BIM se fundamenta transversalmente en objetos nativos paramétricos: cada categoría constructiva debe tener identidad, propiedades/parámetros tipados, relaciones y reglas propias; su geometría se deriva de ese estado. Además, el usuario podrá crear y configurar componentes reutilizables **sin programar**, mediante definiciones, tipos, geometría declarativa y reglas. Este sistema de componentes personalizados es D7 y no sustituye ni duplica los objetos nativos (por ejemplo, Wall y Opening). El núcleo BIM ejecuta las operaciones geométricas y topológicas; ninguna definición recibe acceso directo para editar nodos, aristas o sólidos.

Un componente paramétrico no es un bloque gráfico ni una malla estática. Es una definición reutilizable que genera o configura una instancia BIM con identidad, categoría, parámetros, restricciones, relaciones y geometría derivada.

### 3.2 Conceptos que deben distinguirse

- **Categoría:** clasificación funcional (por ejemplo, puerta, ventana, mobiliario, equipo, elemento estructural o componente personalizado). Las categorías incorporadas y las personalizadas necesitan reglas de validación distintas.
- **Definición/familia:** plantilla reutilizable que declara parámetros, geometría/reglas, conectores, restricciones y comportamiento permitido.
- **Tipo:** conjunto nombrado de valores predefinidos de una definición (por ejemplo, ancho/alto/espesor/material).
- **Instancia:** objeto colocado en el documento, con ID estable, tipo, valores propios permitidos, ubicación, orientación, anfitrión y relaciones.
- **Parámetro:** propiedad tipada con nombre estable, unidad/dominio, valor, valor por defecto, límites y condición editable/derivada.
- **Regla declarativa:** expresión o relación acotada que describe cómo dependen parámetros y geometría, sin scripts arbitrarios ni ejecución de código del usuario.
- **Conector/referencia:** punto, eje, plano o interfaz tipada para alojar, conectar, orientar o relacionar componentes.
- **Versión:** revisión inmutable de la definición; una actualización no debe cambiar silenciosamente instancias existentes.

### 3.3 Parámetros y reglas

El sistema debe estudiar y especificar, como mínimo:

- Tipos: longitud, área, volumen, ángulo, entero, real, booleano, texto, material/referencia, enumeración y parámetros de identidad.
- Alcance: tipo o instancia; entrada editable, calculado/derivado o de solo lectura.
- Unidades explícitas y conversiones; internamente mm y unidades coherentes derivadas.
- Valores por defecto, límites, precisión, visibilidad y agrupación en propiedades.
- Fórmulas declarativas con conjunto de funciones limitado, tipado dimensional y detección de dependencias/ciclos.
- Condiciones y restricciones (por ejemplo, ancho mínimo, altura, separación, orientación o compatibilidad de anfitrión).
- Reglas de geometría que solicitan operaciones al núcleo BIM mediante una API de alto nivel; no mutación topológica directa.
- Errores explicables cuando una regla no se puede satisfacer; rollback completo de la transacción.

No se ha aprobado todavía el lenguaje/formato exacto de fórmulas, el catálogo definitivo de tipos de parámetro ni el modelo de conectores.

### 3.4 Flujo de autoría y uso

1. Crear definición y asignar categoría.
2. Declarar parámetros, unidades, valores por defecto, límites y si son de tipo o instancia.
3. Definir tipos reutilizables.
4. Construir geometría mediante operaciones/plantillas declarativas disponibles, planos de referencia y conectores.
5. Declarar restricciones y dependencias entre parámetros.
6. Validar definición con casos de prueba y vistas previas sin afectar el documento.
7. Publicar una versión local de la definición.
8. Insertar instancias, elegir tipo, colocar/orientar y, si procede, alojar en muro/losas u otro anfitrión.
9. Editar propiedades de instancia o cambiar tipo; el núcleo calcula impacto y valida.
10. Actualizar definición mediante migración/versionado explícito, previsualizando el impacto en instancias existentes.

### 3.5 Seguridad geométrica e integridad BIM

- Definiciones no ejecutan Kotlin, Java, scripts ni código arbitrario.
- No se permite acceso directo a la topología interna.
- Las operaciones pasan por comandos del núcleo, transacciones y validación.
- Dependencias deben formar un grafo acíclico o detectar/rechazar ciclos.
- Instancias conservan identidad y referencias válidas ante cambios de tipo/definición.
- Actualizaciones de definición son explícitas, versionadas y migrables; nunca silenciosas.
- Las instancias inválidas o no resolubles no publican geometría parcial como válida.
- Definiciones, tipos y bibliotecas se almacenan localmente y funcionan offline; importación/exportación de bibliotecas requiere validación y versionado.
- Debe existir diagnóstico de parámetros incompatibles, conectores sin resolver, anfitriones inválidos, reglas en conflicto y dependencias circulares.

### 3.6 Bibliotecas y ejemplos iniciales (propuesta)

Se propone estudiar bibliotecas locales de puertas, ventanas, mobiliario, sanitarios, equipos, perfiles estructurales y componentes personalizados. Es una propuesta de producto, no una selección de categorías o biblioteca aprobada. Cada biblioteca deberá definir licencia, origen, unidades, metadatos, versión y compatibilidad.

## 4. Referencias de investigación sobre herramientas y parametría

- **Autodesk Revit — Families:** distingue familia, tipo e instancia; tipos comparten un conjunto de parámetros y las instancias pueden tener valores propios. Es una referencia útil para separar definición reutilizable, tipos e instancias en LaserPlan.  
  https://help.autodesk.com/view/RVT/2027/ENU/?guid=GUID-6DDC1D52-E847-4835-8F9A-466531E5FD29
- **Autodesk Revit — Family Parameters:** permite parámetros de tipo e instancia, categorías y dimensiones etiquetadas para controlar componentes.  
  https://help.autodesk.com/view/RVT/2027/ENU/?guid=GUID-921F7A15-D191-4F75-8243-4989C482E253
- **Autodesk Revit — Formulas:** las fórmulas de parámetros controlan valores y geometría mediante planos de referencia, cotas etiquetadas y restricciones. Es un precedente de relaciones declarativas; LaserPlan no debe exponer código arbitrario.  
  https://help.autodesk.com/view/RVT/2027/ENU/?guid=GUID-EEC4A03D-1EE8-49C0-8390-91C0BF649AE4
- **Autodesk Revit — Family Editor Tools:** el editor visual permite crear familias, tipos, parámetros y dimensiones.  
  https://help.autodesk.com/cloudhelp/2026/ENU/Revit-Customize/files/GUID-253B2300-35C2-4024-AB70-43E576CEA49C.htm
- **Graphisoft Archicad — GDL Library Parts:** los objetos pueden contener parámetros, símbolo 2D, modelo 3D y conexiones; GDL es un lenguaje de programación. Nos sirve para estudiar el alcance de objetos ricos y representación dual, pero no adoptaremos GDL como requisito de autoría: el objetivo LaserPlan es autoría visual/declarativa sin programar.  
  https://gdl.graphisoft.com/gdl-basics/components-of-a-libpart/
- **Graphisoft GDL — Parameter Logic:** documenta rangos, listas de valores y relaciones entre parámetros. El concepto es relevante, aunque su implementación mediante scripts no encaja directamente con la restricción de LaserPlan.  
  https://gdl.graphisoft.com/gdl-basics/parameter-logic/

La investigación respalda la separación definición/tipo/instancia, parámetros tipados, referencias geométricas, cotas/restricciones y fórmulas. No determina por sí sola el modelo interno de LaserPlan ni constituye una decisión de copiar Revit o Archicad.

## 5. Estado: existente, requerido y pendiente

| Capacidad | Estado |
|---|---|
| Documento BIM único, comandos, transacciones, Undo/Redo | Implementado en BIM-1/2 |
| Editor de planta, selección básica, creación/edición de muros | Implementado en BIM-2 |
| Snap, Orto, Polar, rejilla, entrada exacta | Implementado en BIM-2.1 |
| Snap avanzado a intersecciones | Candidato de captura; no garantiza unión topológica automática |
| Uniones constructivas 3D L/T/cruz/oblicuas | Pendiente de contratos e implementación BIM-3 |
| Sólidos de muros y recorte real de huecos | Pendiente BIM-3 |
| Losas, pilares, cubiertas y escaleras | Alcance arquitectónico BIM v1; fase/contratos de implementación pendientes |
| Herramientas Offset/Trim/Extend y cotas asociativas | Propuestas previas BIM-2.2; alcance definitivo pendiente |
| Transformaciones y edición topológica general | Pendiente de especificación por operación |
| Restricciones y solucionador paramétrico general | Pendiente de diseño |
| Modelo paramétrico nativo transversal (parámetros específicos por categoría, geometría derivada) | Parcial: BimWall, BimOpening, BimSpace y BimLevel ya contienen propiedades/relaciones y derivaciones tipadas; falta contrato común de dependencias, restricciones persistentes y evaluación |
| Componentes declarativos D7 (definiciones, tipos, instancias raíz, composición DAG, anfitriones autorizados) | Arquitectura aprobada; no implementado. Capacidades v1 cerradas: HOST_ATTACH y HOST_OPENING |
| Editor visual de definiciones y bibliotecas offline | Requisito de producto; diseño de interacción y entregables pendientes |
| Detalles técnicos restantes (lenguaje exacto de expresiones, límites de evaluación, UI, bibliotecas y migraciones) | Pendientes de especificación/validación; el alcance arquitectónico D7 ya está aprobado |
| Vistas geométricas 2D generales y editor 3D | Pendientes de fases posteriores |
| Motor de representación técnica/normativa 2D/3D | Separado; pendiente de diseño e implementación |

## 6. Relación con las fases

- **BIM-3:** kernel constructivo productivo según D11 (muros verticales, huecos y espacios), incluidos contratos de uniones y anfitriones. No se debe ampliar automáticamente a un sistema completo de componentes paramétricos.
- **BIM-4:** renderer 3D y edición espacial sobre el mismo núcleo, según plan aprobado.
- **Fases de herramientas/editor:** completar progresivamente selección avanzada, transformaciones, operaciones topológicas, restricciones, cotas asociativas, medición y herramientas de creación para las categorías BIM. BIM-2.2 propuesta no aprobada como bloqueo previo.
- **Fase de componentes paramétricos:** requiere diseño propio de definiciones, tipos, instancias, parámetros, reglas declarativas, conectores, versionado, migraciones y biblioteca local. Debe apoyarse en APIs estables del núcleo, no anticiparse mediante scripts o topología paralela.
- **Representación/documentación:** motor separado que consume vistas y modelo; no es dueño de la geometría ni de las reglas constructivas.

El orden y los entregables concretos deben acordarse en un roadmap actualizado sin confundir alcance arquitectónico D11 con implementación inmediata. Véase la auditoría transversal docs/history/BIM_PARAMETRIC_AUDIT.md: BIM-0/1/2/2.1 se conservan; el modelo y la persistencia nativa requieren ampliación planificada antes de depender del sistema paramétrico completo.

## 7. Decisiones y pendientes explícitos

**Requisitos expresados por el usuario:**
- Herramientas completas para trabajar sobre el modelo BIM desde sus vistas.
- Componentes personalizados definibles sin programar.
- Parámetros y reglas declarativas.
- Núcleo BIM como único responsable de las operaciones geométricas/topológicas.
- Evitar duplicidad, ciclos, inconsistencias y cambios geométricos silenciosos.

**Decisiones de arquitectura ya aprobadas que condicionan el diseño:**
- Modelo BIM único; geometría Kotlin/JVM independiente de Android; mm internos.
- D11: alcance BIM v1 con muros, huecos, espacios, losas, pilares, cubiertas y escaleras.
- Componentes no modifican directamente la topología.

**Pendiente de aprobación/especificación:**
- Catálogo y prioridades de herramientas por fase.
- Contratos de cada operación de edición y selección avanzada.
- Modelo de restricciones y solucionador.
- Modelo de definiciones/familias, tipos, instancias y conectores.
- Lenguaje declarativo, tipos de parámetros, expresiones y reglas.
- Bibliotecas iniciales, licencias, distribución, actualización y migración.
- Fase exacta de entrega de componentes paramétricos; no se asigna automáticamente a BIM-3.

## 8. Criterios de aceptación global

- Toda herramienta que cambia el modelo llama a comandos semánticos del núcleo y produce una transacción validada/undoable.
- La misma entidad e ID se conserva al operar desde cualquier vista.
- Una operación inválida no deja cambios parciales ni altera dependencias silenciosamente.
- Snap, previsualización y anotaciones no crean conectividad/elementos BIM por accidente.
- Parámetros con unidades y tipos verificables; dependencias y fórmulas sin ciclos.
- Una definición paramétrica no ejecuta código arbitrario ni manipula topología.
- Tipos/instancias/definiciones versionados; cambios con previsualización y migración explícita.
- La aplicación y bibliotecas disponibles funcionan offline.

## 9. Fuera de alcance de esta revisión

Este catálogo no inicia la implementación de herramientas pendientes ni de componentes paramétricos, no modifica D11 ni aprueba BIM-2.2 como fase. Es una base de requisitos para priorizar y especificar el roadmap con el usuario.

## Addendum — objetos nativos y contrato transversal (2026-12-23)

El catálogo distingue expresamente dos niveles: (a) todo elemento semántico BIM nativo debe tener identidad, parámetros tipados, relaciones e invariantes propios de su categoría; (b) D7 permite crear componentes reutilizables personalizados sin programar. No todo muro, hueco o espacio debe convertirse en una familia D7, y una definición D7 no puede reemplazar ni duplicar las categorías nativas.

El contrato técnico común se documenta en `BIM_PARAMETRIC_OBJECT_CONTRACT.md`. La persistencia de definiciones, tipos, instancias y relaciones se diseña en `history/BIM_NATIVE_FORMAT_EVOLUTION.md`. Las capacidades D7 autorizadas en v1 permanecen limitadas por la decisión D7 (HOST_ATTACH/HOST_OPENING y composición declarativa acíclica); los límites numéricos aún no aprobados no se convierten en requisitos. Nada de este addendum autoriza scripts, mutación topológica directa ni implementación D7 dentro de BIM-3.

## Addendum — frontera normativa entre objetos nativos y D7

La matriz de parámetros nativos está en `history/BIM_NATIVE_PARAMETER_MATRIX.md`; la integración D7 se detalla en `BIM_D7_NATIVE_INTEGRATION.md`. Los campos tipados de nativos siguen siendo fuente única; D7 conserva definiciones versionadas, composición DAG y solo las capacidades v1 aprobadas. BIM-3 no absorbe BIM-6.

## Addendum — conexión topológica explícita al dibujar muros

El catálogo de herramientas debe distinguir la captura geométrica de la creación de conectividad BIM. El editor actual no divide muros al aceptar un punto interior y no ofrece un candidato de proyección a su eje. Se requiere completar el flujo de creación con:

- Snap explícito a punto interior de eje, con referencia al muro anfitrión y distancia desde su nodo inicial.
- Snap a intersección de ejes con referencias a todos los muros participantes.
- Previsualización diferenciada de una conexión topológica (no solo una cruz de cursor).
- Confirmación que genera una transacción única: SplitWall de anfitriones necesarios + nodo compartido + muro nuevo.
- Cancelación sin mutación; Undo/Redo restaura identidades y huecos.
- Sin auto-conexión por proximidad, cruce visual o igualdad de coordenadas no aceptada.

Esto es requisito funcional para poder crear encuentros T/cruz desde la herramienta de muro. La captura candidata no es una unión por sí misma; la operación BIM confirmada es la que divide y comparte topología.

### Unir nodos coincidentes

Añadir herramienta explícita de conexión de nodos para extremos coincidentes con IDs distintos. La operación selecciona nodos, exige mismo nivel y coordenadas iguales (o un movimiento explícito previo), permite elegir el ID superviviente y reescribe todas las referencias en una transacción. No fusionar por proximidad ni mover extremos silenciosamente. La validación rechaza ejes duplicados, muros degenerados y espacios/relaciones inválidos.

## Contrato definitivo de conexión de muro desde el editor

La conexión a puntos interiores de eje e intersecciones se concreta en `BIM_3_CONTRACTS_RESOLVED.md` §3–§4. El snap es un candidato temporal ligado a revisión y referencias semánticas; su radio de pantalla no es tolerancia geométrica. Confirmar compone SplitWall(s) y CreateWall en una única transacción. No hay división ni conectividad por proximidad sin aceptar explícitamente el candidato.

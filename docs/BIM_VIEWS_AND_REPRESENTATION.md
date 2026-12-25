# LaserPlan — Vistas geométricas y representación técnica

**Estado:** aclaración arquitectónica acordada por el usuario el 2026-12-23. Complementa D1 y D10; no crea una fuente de verdad adicional, no amplía D11 y no autoriza por sí sola implementación de código.

## 1. Objetivo

LaserPlan tendrá un único modelo BIM espacial 3D como fuente de verdad y dos sistemas de visualización que no deben confundirse:

1. **Vistas geométricas del modelo:** muestran la geometría real del modelo BIM mediante proyecciones, cortes o visualización 3D. Son editables porque las operaciones del usuario se convierten en comandos semánticos sobre las entidades BIM originales.
2. **Representación técnica y documentación:** determina cómo se dibuja y documenta ese modelo según disciplina, finalidad, escala, jurisdicción, normativa/estándar y versión del perfil. Puede aplicarse a vistas 2D y 3D, pero nunca modifica la geometría BIM.

No se crearán modelos 2D/3D editables independientes ni se sincronizarán escenas entre sí.

## 2. Arquitectura de tres capas

### 2.1 Modelo BIM 3D — fuente de verdad

Contiene identidades semánticas estables, parámetros, restricciones, relaciones, niveles, geometría constructiva y datos técnicos. Las unidades internas son milímetros y el núcleo geométrico Kotlin/JVM es independiente de Android.

Solo el núcleo BIM puede validar y publicar mutaciones mediante comandos/transacciones. La geometría derivada no reemplaza los parámetros ni las relaciones fuente.

### 2.2 Vistas geométricas derivadas y editables

Una vista es una definición de observación del modelo y una derivación inmutable identificada, como mínimo, por documento/revisión y versión de algoritmo. No es un documento geométrico editable separado.

Tipos geométricos que deben distinguirse:

- **Proyección ortogonal 2D:** proyecta la geometría 3D sobre un plano de vista definido. Puede ser superior, inferior, frontal, posterior, lateral o una orientación arbitraria. Conserva la asociación con los IDs BIM de origen.
- **Sección/corte:** intersecta realmente la geometría 3D con un plano o conjunto de planos; no es una simple proyección. Debe conservar la clasificación de geometría cortada y no cortada.
- **Vista 3D:** muestra la geometría constructiva mediante una cámara y un modo de proyección (perspectiva u ortogonal).
- **Vista de planta de documentación:** es una vista especializada con nivel asociado, rango vertical, plano de corte y profundidad; no debe confundirse con una proyección superior sin reglas de corte.

La definición/estado de cada vista podrá contener orientación y sistema de coordenadas local, plano de trabajo, cámara, tipo de proyección, planos y volúmenes de recorte, rango de visibilidad, nivel/contexto, filtros de visibilidad y nivel de detalle. Estos datos pertenecen a la vista, no al modelo BIM.

**Edición desde vistas:** seleccionar un objeto debe recuperar su identidad BIM, no una identidad de arista o triángulo de render. Los gestos se traducen en comandos del núcleo. La vista 2D debe resolver cualquier edición espacial mediante su plano de trabajo, eje, restricción o parámetro explícito. Si la operación es ambigua (por ejemplo, desplazar en Z desde una proyección superior sin plano de trabajo), debe pedir una referencia o rechazarla con diagnóstico; nunca inferir ni modificar silenciosamente coordenadas 3D. Las previsualizaciones son temporales y no mutan ni persisten geometría.

### 2.3 Motor de representación técnica y documentación

Consume el modelo y una vista geométrica para producir una representación gráfica. Sus reglas son independientes de la geometría constructiva.

Debe poder configurar, según corresponda:

- categorías/disciplinas y finalidad de la vista;
- escala y nivel de detalle;
- visibilidad, filtros, fases y estados;
- líneas de corte, proyección, elementos ocultos y elementos más allá del plano;
- grosores, patrones, tramas, rellenos, símbolos, etiquetas y anotaciones;
- materiales, sombreado, transparencia, aristas y estilo visual 3D;
- reglas de cotas, textos, niveles, referencias y composición de láminas.

La salida se determina por la combinación de **revisión del modelo + definición de vista + versión del perfil de representación**. Cambiar un perfil o estilo no cambia la geometría BIM ni crea una transacción geométrica.

## 3. Perfiles normativos y conformidad

Los perfiles se organizarán por disciplina (arquitectura, estructuras, instalaciones, construcción, etc.), finalidad (trabajo, coordinación, permiso, ejecución, presentación), escala, jurisdicción y edición del estándar aplicable.

Separar explícitamente:

1. **Reglas gráficas de representación:** cómo dibujar líneas, cortes, tramas, símbolos, cotas y anotaciones.
2. **Reglas técnicas del modelo:** requisitos geométricos/paramétricos y relaciones que el núcleo BIM valida.
3. **Comprobaciones de conformidad:** evaluaciones que comparan datos del proyecto con requisitos identificados y versionados.

No se afirmará que un plano, modelo o proyecto «cumple la normativa» solo por aplicar un estilo gráfico. Una comprobación de conformidad debe indicar jurisdicción, estándar y edición, alcance, entradas, resultado, diagnóstico y limitaciones. Los perfiles y catálogos se almacenarán localmente, serán versionados y funcionarán offline; las actualizaciones serán paquetes explícitos, no consultas a servidores obligatorias.

La interoperabilidad IFC/MVD no se incorpora automáticamente a BIM-3 ni modifica la exclusión IFC establecida en D11. Se estudiará por separado si se aprueba una fase de intercambio.

## 4. Referencias de investigación

La revisión de herramientas BIM confirma la separación conceptual:

- **Autodesk Revit — Plan Views / View Range:** la planta utiliza límites superior e inferior, plano de corte y profundidad para decidir qué elementos se muestran proyectados o cortados. Esto demuestra que una planta documental no es simplemente una vista superior.  
  https://help.autodesk.com/view/RVT/2026/ENU/?guid=GUID-D5545CBE-822F-4A55-820E-6813AAA63888  
  https://help.autodesk.com/view/RVT/2026/ENU/?guid=GUID-43780EA2-1B9A-4EEA-AFC4-101716E88510
- **Autodesk Revit — View Templates:** los perfiles/plantillas agrupan escala, disciplina, nivel de detalle y ajustes de visibilidad/gráficos para mantener coherencia entre vistas.  
  https://help.autodesk.com/view/RVT/2026/ENU/?guid=GUID-C3B5FB82-3247-48F6-82F0-73011A0F8027
- **Graphisoft Archicad — Model Views / Navigator:** los puntos de vista definen posición, dirección y tipo de proyección; planta, sección, alzado y 3D son distintas aproximaciones al mismo edificio virtual. Las capacidades de edición dependen del tipo de vista.  
  https://support.graphisoft.com/hc/en-us/articles/52110708938897-Archicad-Basic-Concepts-The-Navigator  
  https://support.graphisoft.com/hc/en-us/articles/52110708938897-Archicad-Basic-Concepts-The-Navigator
- **buildingSMART — IfcGeometricProjectionEnum:** distingue representaciones semánticas como GRAPH_VIEW, MODEL_VIEW y ELEVATION_VIEW, con distintos niveles de abstracción geométrica. La URL consultada corresponde a la documentación de desarrollo IFC 4.4 (working draft); se utiliza solo como referencia conceptual, no como declaración de una edición normativa estable.  
  https://standards.buildingsmart.org/IFC/DEV/IFC4_4/HTML/lexical/IfcGeometricProjectionEnum.html
- **buildingSMART — Model View Definitions:** una MVD define subconjuntos de datos, relaciones y conceptos necesarios para un caso de intercambio; no es simplemente un filtro visual ni equivale por sí misma a una normativa nacional de construcción.  
  https://technical.buildingsmart.org/standards/ifc/mvd/

Estas referencias orientan la arquitectura; no implican copiar la implementación de esos productos ni certifican conformidad normativa.

## 5. Auditoría del estado actual del código (main tras PR #7)

La inspección de los archivos fuente confirma que la base actual es coherente con la transición, pero todavía no implementa las vistas geométricas generales ni la representación técnica:

- `geometry.bim.BimModel`: `BimWall` conserva IDs de nodos inicial/final, nivel, desplazamiento de base, espesor y altura. La geometría de planta se calcula desde el eje y el espesor. El documento contiene entidades semánticas, pero aún no geometría sólida 3D productiva.
- `BimPlanProjector`: deriva regiones de planta mediante perfiles 2D/JTS, marcas semánticas de huecos y contornos de espacios. Los huecos se publican como marcas 2D; el corte del sólido anfitrión se reserva expresamente a BIM-3.
- `BimWallEditorCommands.create`: reutiliza nodos solo cuando sus IDs se seleccionan explícitamente; la coincidencia/proximidad de coordenadas no crea conectividad y esta fábrica no implementa por sí sola el split/trim de intersecciones. Snap de intersección es un candidato de captura, no una unión topológica automática.
- `BimDerivationCoordinator`: publica las derivaciones y reutiliza resultados por fingerprint de sus entradas (`BIM_3_P3_2_DERIVATION_COORDINATION.md`).
- `BimDocumentSession`: mantiene documento único, comandos, historial Undo/Redo y persistencia serializada.
- `BimEditorViewModel` y `BimEditorScreen`: la ruta activa es un editor de planta con selección de muros, creación por toque/arrastre, Snap y edición de propiedades. El Canvas dibuja la proyección; no es un editor 2D autónomo.
- `BimViewportTransform`: cámara 2D XY con zoom y desplazamiento; no constituye aún un sistema genérico de planos de vista 3D.
- No se ha encontrado implementación productiva de sólidos BIM 3D ni una vista 3D/renderer en el alcance revisado. Filament continúa siendo la decisión D8 para BIM-4, sujeto a sus verificaciones técnicas ya documentadas.

**Conclusión de auditoría:** no se recomienda cambiar ahora el código de BIM-2.1. La proyección de planta actual cumple el alcance de su fase y no contradice el modelo objetivo; debe denominarse y tratarse como vista de planta especializada, no como motor genérico de proyecciones 2D. No se debe añadir una geometría 3D ficticia ni un renderer prematuro para aparentar capacidades todavía no implementadas.

## 6. Consecuencias para BIM-3 y continuidad

BIM-3 debe centrarse en la geometría constructiva productiva definida por D11: muros verticales, huecos y espacios. Antes de codificar deben cerrarse sus contratos concretos, entre ellos:

- marco espacial 3D, coordenadas, planos y bandas Z;
- perfil y volumen de muro, extremos y terminaciones;
- encuentros conectados L/T/cruz/oblicuos, espesores, bases y alturas diferentes;
- huecos anfitrionados: recorte real del volumen, límites y casos próximos a uniones;
- espacios y relación con límites constructivos;
- validez, degeneraciones, diagnósticos, identidad por IDs BIM y publicación transaccional;
- derivaciones identificadas por revisión, fallos sin geometría parcial válida y corpus de aceptación.

Las vistas geométricas generales deben consumir geometría BIM validada y conservar IDs semánticos. La asignación exacta de sus entregables entre BIM-3/BIM-4 y fases posteriores se concretará en el diseño técnico sin ampliar artificialmente el alcance de BIM-3. BIM-4 conserva el renderer Filament y la edición 3D; las vistas 2D genéricas y secciones deberán integrarse sin duplicar la proyección de planta existente.

El motor de representación técnica y los perfiles normativos se diseñarán como subsistema separado, después de estabilizar los contratos geométricos y de vistas. No deben bloquear el kernel BIM-3 ni introducir reglas gráficas dentro del núcleo.

## 7. Criterios de aceptación arquitectónica

- Una sola entidad BIM conserva su ID al seleccionarse desde planta, proyección ortogonal, sección o 3D.
- Una mutación desde cualquier vista se ejecuta mediante el mismo comando/transacción del núcleo y actualiza las demás derivaciones desde la nueva revisión.
- Las vistas no persisten copias editables de geometría derivada.
- Proyección, sección y planta de documentación tienen semánticas distintas y pruebas independientes.
- Una operación espacial ambigua desde 2D no produce cambios implícitos.
- Cambiar perfil, escala, disciplina o estilo no cambia la geometría ni crea una revisión BIM.
- Los perfiles y resultados de conformidad identifican su versión y ámbito; no se declara cumplimiento sin comprobaciones verificables.
- Fallos de derivación no publican resultados parciales como geometría válida.

## 8. Relación con herramientas y componentes paramétricos

Las herramientas de creación, selección, modificación, medición, restricciones, cotas, relaciones y documentación, así como el sistema de componentes configurables sin código, se detallan por separado en `docs/BIM_TOOLING_AND_PARAMETRIC_COMPONENTS.md`. El motor de representación no sustituye esas herramientas ni es propietario de los parámetros o la geometría. Las definiciones paramétricas generan operaciones solicitadas al núcleo BIM mediante reglas declarativas validadas.

## 9. Fuera de alcance de esta aclaración

No inicia BIM-3, no implementa sólidos, vistas 3D, cotas, documentación, normativa, IFC ni exportación; no modifica Gradle, dependencias, módulos, formato nativo ni workflows. D1–D11 y la secuencia de fases se mantienen. Esta aclaración precisa D1/D10 y orienta el diseño técnico de las fases correspondientes.

## Addendum — relación con BIM-3 y consultas espaciales

BIM-3 proporciona geometría constructiva validada, proyecciones y consultas espaciales 3D deterministas (picking/snapping) sobre el mismo modelo BIM. Sus índices son derivados y versionados, no identidad ni fuente de verdad. La distinción entre proyección ortogonal, sección real y planta documental definida en este documento se mantiene; el renderer/estilos y la edición 3D de usuario pertenecen a BIM-4.

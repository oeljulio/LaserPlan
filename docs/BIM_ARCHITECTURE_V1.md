# LaserPlan — Auditoría y arquitectura BIM v1 (revisión v1.14, D1–D11 aprobadas; vistas geométricas y representación separadas)

> **Vigencia (2026-12-29).** Mandan las decisiones D1–D11 y los contratos. Las frases sobre el estado (ramas, CI, «no iniciado», «no existen sólidos 3D») son de su fecha; el estado actual está en `PROJECT_STATUS.md`.

## Addendum vinculante — conexión y servidor (2027-01-02)

Decisión del usuario: la exigencia «100 % offline, sin red ni servidores» queda obsoleta y este
addendum prevalece sobre los textos anteriores que la mencionen. La app sigue funcionando sin
conexión. Internet y un servidor propio, gratuito, opcional y protegido con clave se permiten solo
para funciones que lo requieran (primera prevista: conectar la app con Claude mediante MCP,
pendiente de diseño y aprobación). Sin cuentas por ahora. No autoriza por sí mismo código,
permisos ni dependencias.

## Addendum vinculante — vistas geométricas y representación técnica (2026-12-23)

Esta aclaración acordada por el usuario precisa D1/D10 y prevalece sobre cualquier texto histórico que trate la vista de planta actual como el único tipo de vista 2D o mezcle proyección geométrica con documentación técnica. No modifica D11, no inicia BIM-3 y no autoriza código.

1. **Modelo:** un único modelo BIM espacial 3D es la fuente de verdad.
2. **Vistas geométricas:** las vistas 2D y 3D son derivaciones inmutables del modelo/revisión, asociadas a IDs BIM y editables mediante comandos comunes sobre el modelo. Se distinguen proyección ortogonal 2D, sección/corte real y vista 3D; una planta documental con rango y plano de corte es una vista especializada, no una proyección superior simple.
3. **Edición:** la selección desde cualquier vista resuelve el ID semántico BIM. Los gestos se convierten en comandos transaccionales. Las operaciones ambiguas desde 2D requieren plano de trabajo/restricción explícita o se rechazan; no se infieren cambios 3D silenciosos.
4. **Representación:** un subsistema separado aplica estilos y reglas técnicas a vistas 2D y 3D: disciplina, finalidad, escala, visibilidad, corte/proyección, grosores, tramas, símbolos, anotaciones, materiales y estilos visuales. Cambiar la representación no altera la geometría ni crea una revisión BIM.
5. **Normativa:** los perfiles deben versionar jurisdicción, disciplina, finalidad y edición de estándar. Las reglas gráficas, requisitos técnicos del modelo y comprobaciones de conformidad son categorías distintas. Aplicar un estilo no demuestra cumplimiento normativo.
6. **Implementación:** BIM-3 sigue centrada en geometría constructiva productiva de muros verticales, huecos y espacios. Las vistas genéricas consumen esa geometría; su asignación exacta entre BIM-3/BIM-4/fases posteriores se concretará sin ampliar BIM-3. BIM-4 mantiene Filament y edición 3D. El motor de representación normativa se especificará separadamente y no se incrusta en el kernel.
7. **Auditoría de código:** `BimPlanProjector` produce regiones de planta 2D, marcas de huecos y contornos de espacios; `BimEditorScreen` es un editor de planta con cámara XY; no existen todavía sólidos BIM 3D productivos ni renderer/vistas geométricas 3D. Este estado es coherente con BIM-2.1 y no requiere parche previo a BIM-3.

Especificación completa, auditoría de código, referencias oficiales y criterios de aceptación: `docs/BIM_VIEWS_AND_REPRESENTATION.md`.

El catálogo de herramientas de trabajo, el estado de cada capacidad y los requisitos de componentes paramétricos sin programación se especifican en `docs/BIM_TOOLING_AND_PARAMETRIC_COMPONENTS.md`. Este documento distingue requisitos de usuario, capacidades existentes, propuestas y decisiones pendientes; no amplía D11 ni inicia una fase nueva.

---


## Addendum vinculante — cierre BIM-0 (2026-12-23)

BIM-0 queda cerrada como fase de contratos técnicos, diseño y evidencia
experimental G0.1–G0.6. Este addendum y `docs/BIM_0_CLOSEOUT.md` prevalecen
sobre los estados históricos de esta revisión que indiquen que esos detalles
siguen pendientes. No se altera el alcance arquitectónico D1–D11.

- G0.1: sin rejilla fija global; JTS 1.20.0 `OverlayNGRobust` encapsulado
  para overlay 2D, con validación posterior; marcos locales solo por evidencia.
  No hay epsilon universal.
- G0.2: perfiles rectangulares por muro, bandas `[zᵢ,zᵢ₊₁)`, unión física
  única y huecos limitados a la contribución de su muro anfitrión.
- G0.3: contribuyentes exactos por región, fronteras compartidas separadas e
  identidad de región derivada por revisión/configuración.
- G0.4: `VALID/DEGRADED/INVALID` por derivación/finalidad y publicación
  transaccional atómica por revisión.
- G0.5: corpus y niveles de evidencia definidos; harness test-only no certifica
  el kernel productivo.
- G0.6: fronteras modelo/geometría/persistencia/sesión/renderer ratificadas.

**Límite esencial:** no existe todavía kernel geométrico BIM productivo ni
conformidad demostrada. BIM-1/BIM-2 construyen el documento/sesión/editor;
BIM-2.1 añade precisión de interacción 2D sobre el mismo documento; BIM-3
implementará y validará la geometría constructiva productiva contra estos
contratos. La app no se declara BIM completa por el cierre de BIM-0.



> **Estado:** documento de auditoría, diseño y decisiones arquitectónicas;
> **sin implementación**.
> **Revisión v1.12:** 2026-12-22. Se mantiene D1–D11 y se precisa que construir
> el nuevo núcleo BIM no depende de conservar el editor heredado ni de alcanzar
> paridad funcional con él. El editor legado puede retirarse o sustituirse cuando
> deje de ser necesario; solo se conserva temporalmente una parte concreta si
> existe una necesidad técnica u operativa demostrable. No se exige feature flag
> de retorno ni convivencia de dos modelos editables. D10 mantiene la sesión
> única, el modelo central y las vistas 2D/3D editables mediante comandos comunes;
> BIM-2 y BIM-4 mantienen sus objetivos. Las comparaciones con el legado son
> evidencia auxiliar, no una puerta de aceptación. Esta precisión no declara
> funcionalidades implementadas ni autoriza código, dependencias o Gradle.
> Los detalles técnicos de D10 siguen como propuestas no aprobadas. Sustituye en lo corregido a v1.10 (publicada en
> `main` en `508bc3c1b9d566cfaed34f4d2557d642423c3e09`; D6 en `dfe0d28…` y
> precisión D7 en `d14bb42…`/`508bc3c…`) y a las revisiones anteriores v1.9
> (`4ce3aae…`), v1.8 (`f4a5063…`; corrección en `338e92e…`), v1.7
> (`1354674…`; corrección en `2297856…`), v1.6 (`d2da3d9…`), v1.5
> (`b341dcf…`), v1.4 (`9a54034…`), v1.3 (`96e81f4…`), v1.2 (`c64a9a6…`), v1.1
> (`7d8efdf…`) y v1 (`6d7014c…`).
> **Precisión documental D11 (2026-12-22; registro histórico previo a su
> aprobación; sin aprobar D11 en ese momento):** se precisa la
> propuesta D11 pendiente manteniendo la alternativa 1 — geometría constructiva
> propia en Kotlin/JVM y JTS encapsulado para 2D, en `Double`, milímetros y
> tolerancias centralizadas —, con alcance arquitectónico v1, reparto gradual
> BIM-3/BIM-5/BIM-6, encuentros 3D validados en BIM-0, validez geométrica/
> identidad por IDs BIM/fallback no válido para mediciones o cálculos, límites
> geométricos precisos y exclusión de B-rep general, booleanas 3D generales,
> malla libre, IFC, OCCT/Manifold, dependencias nativas y `SolidKernel`
> abstracto. En aquel momento D11 seguía pendiente de aprobación expresa
> (aprobada después el 22/12/2026, ver §0.1.3); no se modificaron D1–D10 ni
> código/Gradle/dependencias. Detalle en §0.1.1, §4.1, §4.3, §4.4, §6.2,
> §8.11, §8.12 y §8.13.
> **Actualización documental KDoc/D12 (2026-12-22; no es decisión
> arquitectónica):** se formaliza el **KDoc obligatorio para el nuevo código
> Kotlin BIM** (unidades, coordenadas, tolerancias, invariantes, precondiciones,
> efectos y errores relevantes; sincronizado con el comportamiento real) y se
> aclara que **D12 está resuelta documentalmente**, no es decisión arquitectónica
> ni se reabre, y que la **deuda KDoc heredada** del código legado es una tarea
> técnica independiente no bloqueante para BIM. D1–D10 siguen aprobadas; D11 se
> aprueba posteriormente el 22/12/2026 (ver §0.1.3); sin cambios de
> código/Gradle/dependencias. Detalle en §0.1.2, §1.2, §8.0, §10.4.2 y §11.13.
> **D11 aprobada (22/12/2026):** el usuario aprobó expresamente D11 en su
> alcance arquitectónico manteniendo la alternativa 1 y el alcance precisado
> (ver §0.1.3 y §8.11). D1–D11 quedan aprobadas en su alcance arquitectónico;
> los contratos y detalles técnicos no definidos siguen pendientes de
> validación y desarrollo por fases; la aprobación no autoriza por sí misma
> implementación, código, dependencias ni cambios de Gradle. D12 permanece
> resuelta documentalmente y KDoc sigue siendo obligatorio para el nuevo código
> Kotlin BIM.
> **Decisiones aprobadas:** D1 (modelo BIM espacial 3D único; vistas 2D/3D
> editables sobre el mismo modelo; geometría independiente de Android, mm
> internos y topología compartida), **D2 (congelar y absorber; F6.5 parcialmente
> completada; editor heredado opcional y sin puerta de equivalencia funcional con el legado (no requerida))**, **D3 (formato BIM nativo
> desde cero, sin migración ni compatibilidad legacy; identificación de formato
> y versión; persistencia offline con guardado atómico, recuperación, backups e
> integridad; objetos paramétricos, parámetros, relaciones y versiones como
> datos persistentes; geometría derivada y reconstruible; importación legacy
> futura independiente)**, **D4 (posición vertical de huecos nativos:
> `sillHeightMm` relativo a `zBase = elevación del nivel + baseOffsetMm`;
> puertas y pasos con `Defined(0)`; ventanas con alféizar explícito; datos
> antiguos sin valor como `UNSET`; validación de límites y compatibilidad por el
> núcleo BIM (rechazo de la operación o diagnóstico según el tipo de
> modificación); conservación de la posición relativa y revalidación al cambiar
> el muro; sin modificaciones geométricas silenciosas; detalles de
> implementación pendientes)**, **D5 (extensión vertical de espacios:
> `LevelHeight` derivada, `Unconnected(heightMm)` opcional, independencia
> vertical entre muros y espacios, diagnósticos no bloqueantes y ausencia de
> ajustes geométricos automáticos; detalles técnicos pendientes)**, **D6
> (primitivas gráficas 2D separadas de los elementos BIM: persistencia
> diferenciada, edición 2D, sin sólidos 3D, sin modificar topología y sin
> conversión automática a elementos BIM; detalles técnicos pendientes)**, D7
> (componentes paramétricos declarativos, seguros y controlados
> transaccionalmente por el núcleo BIM; capacidades cerradas v1
> `HOST_ATTACH`/`HOST_OPENING`; sin duplicidad de nativos; evaluador acotado;
> límites 4/32/128 propuestos pendientes de validación), D8 (Filament como
> motor 3D manteniendo `SpatialRenderer`; SceneView no aprobado), D9 (mantener
> inicialmente `:app` y `:geometry`; justificar módulos/dependencias nuevas) y
> **D10 (sesión única y vistas desacopladas: modelo central único; ambas vistas
> editables; edición bidireccional; comandos comunes; estados desacoplados sin
> duplicar el modelo; coherencia transaccional con `ChangeSet`, Undo/Redo,
> previsualizaciones y derivaciones por revisión; migración gradual BIM-2 2D y
> BIM-4 3D sin reescritura completa; detalles técnicos pendientes)**, y **D11
> (aprobada expresamente el 22/12/2026 en su alcance arquitectónico: geometría
> constructiva propia en Kotlin/JVM y JTS 2D encapsulado, alcance BIM v1 con
> límites precisos, gradual BIM-3/BIM-5/BIM-6 y encuentros 3D validados en
> BIM-0; contratos y detalles técnicos no definidos pendientes)**.
> **Pendientes:** contratos y detalles técnicos no definidos de D1–D11
> (validación y desarrollo por fases); no hay decisiones D pendientes de
> aprobación. **D12:** resuelta documentalmente en v1.1; no es decisión
> arquitectónica ni se reabre; la deuda KDoc heredada del código legado es una
> tarea técnica independiente no bloqueante para BIM. La
> aprobación arquitectónica no inicia implementación ni modifica
> Gradle/código; se preservan offline, persistencia local y la seguridad de los
> datos (sin cadena de migración legacy en el formato nativo).
> Fecha de trabajo: 2026-12-22.
> Alcance: exclusivamente documentación (auditoría, diseño y alineación de
> documentos de continuidad). No modifica código, configuración, dependencias,
> esquema de datos ni workflows; no compila ni ejecuta pruebas ni genera APK.
> Esta corrección documental se publica con `[skip ci]` para no disparar el
> workflow de CI.
>
> **Separación de niveles de evidencia:** los hechos de este documento se han
> obtenido de `AGENTS.md`, `docs/*.md`, el árbol de trabajo, Git, GitHub Actions
> (consulta de solo lectura) y lectura directa del código. Las propuestas se
> etiquetan como tales. Las referencias a tecnologías externas son consultas
> preliminares y **no** constituyen verificación de compatibilidad con este
> proyecto.

---

## 0.1 Cambios de la revisión v1.11 respecto a v1.10

Esta revisión registra la aprobación de **D10** (sesión única y vistas
desacopladas) sin implementar código ni modificar Gradle, dependencias,
configuración, pruebas ni workflows:

1. **D10 aprobada — alternativa 1:** arquitectura preparada para edición 2D/3D
   y crecimiento BIM, con sesión única y vistas desacopladas, frente a ampliar
   los monolitos actuales o reescribir todo el editor.
2. **Acuerdos aprobados:** (1) modelo central único: un único documento BIM
   espacial 3D es la fuente de verdad, sin modelos geométricos editables
   independientes para 2D y 3D; (2) ambas vistas editables: la planta crea y
   modifica elementos BIM y la 3D crea y modifica esos mismos elementos
   directamente en el espacio tridimensional, con escenas y representaciones
   geométricas derivadas de solo lectura y cambios reflejados al regenerar las
   vistas desde la nueva revisión (sin edición directa de escenas ni
   sincronización directa entre vistas); (3) edición bidireccional sobre
   los mismos identificadores, parámetros, relaciones y geometría, reflejándose
   los cambios de una vista en la otra; (4) comandos comunes: ambas vistas usan
   operaciones y validaciones del núcleo BIM y ninguna modifica directamente la
   topología constructiva; (5) estados desacoplados: cada vista mantiene cámara,
   selección, herramientas y configuración visual propios sin duplicar el
   modelo; (6) coherencia transaccional: sesión única, escritor serializado,
   comandos y transacciones, `ChangeSet` para cambios confirmados, Undo/Redo,
   previsualizaciones temporales y derivaciones identificadas por revisión con
   descarte de resultados obsoletos; (7) migración gradual: BIM-2 incorpora
   sesión documental y edición 2D, BIM-4 incorpora edición 3D, se conserva el
   editor heredado opcional y temporal, sin puerta de paridad BIM-2, sin
   reescritura completa.
3. **Condición de alcance:** D10 es una decisión arquitectónica; no declara
   funcionalidades implementadas ni autoriza código, dependencias o Gradle.
   D1–D10 quedan aprobadas; D11 continúa pendiente en ese momento (estado
   histórico; D11 se aprueba el 22/12/2026, ver §0.1.3).
4. **Detalles técnicos propuestos (NO aprobados):** nombres/estructura concreta
   de sesión, comandos, `CommandDispatcher`, `ChangeSet`, estados de vista,
   render/escenas, planificador/cola y manejo de concurrencia; contratos de
   derivación/caché por revisión, descarte de obsoletos y migración incremental
   del editor legado; implementación concreta de 2D/3D y pruebas. No se
   presentan como aprobados ni inician implementación.
5. **Estado de decisiones y alcance:** aprobadas D1/D2/D3/D4/D5/D6/D7/D8/D9/D10
   en su alcance arquitectónico en ese momento; D11 continúa pendiente entonces
   (aprobada después el 22/12/2026, ver §0.1.3). Se actualizan
   encabezado, §1, §2, §4, §6, §7, §8, §9, §10, §11, anexos y los documentos de
   continuidad. Sin cambios de código, pruebas, Gradle, dependencias,
   configuración, workflows ni APK; publicación documental con `[skip ci]`.

### 0.1.1 Precisión documental D11 en v1.11 (2026-12-22; registro histórico previo a su aprobación)

Esta actualización documental precisa la **propuesta D11**, que en ese momento
**seguía pendiente de aprobación expresa** (aprobada después el 22/12/2026, ver
§0.1.3), manteniendo D1–D10 sin cambios y sin implementación ni cambios de
Gradle, dependencias, módulos o workflows:

1. **Alternativa 1 mantenida:** geometría constructiva/paramétrica propia en
   Kotlin/JVM (`:geometry` puro) y JTS 1.20.0 encapsulado solo para 2D; `Double`,
   milímetros internos y tolerancias centralizadas en `GeometryTolerances`. No se
   introduce un `SolidKernel` abstracto sin consumidor real ni se integran
   OCCT, Manifold o dependencias nativas en v1.
2. **Alcance arquitectónico BIM v1 propuesto:** muros verticales, huecos,
   espacios, losas, pilares, cubiertas y escaleras paramétricas, con componentes
   declarativos conforme a D7. La implementación es gradual: BIM-3 (muros
   verticales, huecos, espacios y derivación), BIM-5 (losas, pilares, cubiertas y
   escaleras paramétricas) y BIM-6 (componentes declarativos D7); no se crean
   fases ni se cambia la numeración.
3. **Encuentros 3D:** bandas Z y perfiles 2D activos por banda; se contemplan
   encuentros L/T/cruzados/oblicuos, distintas bases y alturas, `baseOffsetMm`,
   terminaciones y huecos próximos. BIM-0 debe validar estos casos y sus
   diagnósticos antes de implementar.
4. **Validez geométrica:** sólidos cerrados y válidos cuando corresponda, sin
   degeneraciones ni autointersecciones no admitidas, con volúmenes finitos y
   positivos cuando proceda; identidad semántica mediante IDs BIM, nunca índices
   de malla; los fallbacks diagnósticos no pueden usarse como geometría válida
   para mediciones o cálculos.
5. **Límites geométricos precisos** para espacios, losas, cubiertas y escaleras
   (sin expresiones ambiguas como «básico») en §4.3, §4.4 y §8.11; los contratos
   concretos que no estén definidos permanecen identificados como pendientes.
6. **Exclusiones:** quedan fuera de D11/BIM v1 el B-rep general, las booleanas
   3D generales, la malla libre y la interoperabilidad IFC (sujeta a decisión
   aparte). Se respetan D1–D10, D2, D7, D8 y D9. En ese momento D11 seguía
   pendiente (aprobada después el 22/12/2026, ver §0.1.3); esta precisión no
   aprueba por sí sola la propuesta ni autoriza implementación.

### 0.1.2 Norma de ingeniería KDoc y estado D12 en v1.11 (2026-12-22; no es decisión arquitectónica)

Esta actualización documental formaliza el estándar de KDoc para el nuevo código
Kotlin BIM y aclara el estado de D12, sin crear una nueva decisión
arquitectónica, sin modificar D1–D10, D11 (pendiente en ese momento; aprobada
después el 22/12/2026, ver §0.1.3) ni el roadmap, y sin tocar código, Gradle,
dependencias, configuración, pruebas ni workflows:

1. **D12:** queda registrada como resuelta documentalmente (cierre documental de
   F6.5.1.2 y correcciones de estado, v1.1); no es una decisión arquitectónica
   ni se reabre. La deuda KDoc heredada del código legado (p. ej.
   `PlanDocumentDto` «esquema 4», `PlanCodec.encode` «esquema v3») se identifica
   como tarea técnica independiente, no bloqueante para BIM y fuera de D12.
2. **KDoc obligatorio en código Kotlin BIM nuevo:** aplica a todo código Kotlin
   nuevo de la trayectoria BIM, especialmente contratos públicos y código de
   geometría, operaciones BIM, parametrización, persistencia y transacciones
   (§1.2).
3. **Contenido y calidad:** documentar cuando sea relevante unidades,
   coordenadas, tolerancias, invariantes, precondiciones, efectos y errores/
   diagnósticos; mantener el KDoc sincronizado con el comportamiento real y
   evitar comentarios redundantes o especulativos.
4. **Alcance material:** solo documentación; base verificada
   `main = 745d4d12322a3a89198c25b64d946904bbe739e7`; publicación posterior con
   `[skip ci]`.

### 0.1.3 Aprobación de D11 en v1.11 (2026-12-22; estado documental)

Corrección documental del estado de D11: **D11 fue aprobada expresamente por el
usuario el 22/12/2026 en su alcance arquitectónico**, sin alterar su alcance ni
las decisiones D1–D10, y sin cambios de código, Gradle, dependencias,
configuración, pruebas ni workflows:

1. **D1–D11 aprobadas en su alcance arquitectónico.** D11 mantiene la
   alternativa 1 precisada en §0.1.1 y §8.11: geometría constructiva propia en
   Kotlin/JVM y JTS 1.20.0 encapsulado solo para 2D, `Double`, mm internos y
   tolerancias centralizadas; muros verticales, huecos, espacios, losas,
   pilares, cubiertas y escaleras paramétricas; componentes declarativos
   conforme a D7; implementación gradual BIM-3/BIM-5/BIM-6; encuentros 3D con
   bandas Z y perfiles 2D activos (L/T/cruzados/oblicuos, distintas bases y
   alturas, `baseOffsetMm`, terminaciones y huecos próximos) validados en
   BIM-0; sólidos cerrados/válidos con volumen finito positivo, identidad por
   IDs BIM y fallback diagnóstico no válido para mediciones/cálculos; límites
   geométricos precisos; sin `SolidKernel` abstracto, OCCT/Manifold/nativas,
   B-rep general, booleanas 3D generales, malla libre ni interoperabilidad IFC
   (fuera de D11).
2. **D11 no está pendiente de aprobación.** Los contratos y detalles técnicos
   no definidos siguen pendientes de validación y desarrollo por fases.
3. **La aprobación no autoriza por sí misma implementación, código,
   dependencias ni cambios de Gradle.**
4. **D12 y KDoc:** D12 permanece resuelta documentalmente (no es decisión
   arquitectónica ni se reabre) y el KDoc sigue siendo obligatorio para el
   nuevo código Kotlin BIM (§1.2).
5. **Base y publicación:** base verificada
   `main = f22b283d6d99cd0d6df3fa5c64fb85e42eb7dc8a`; esta corrección
   documental se publica en el commit posterior con `[skip ci]`. Los registros
   históricos previos a la aprobación (§0.1, §0.1.1, §0.1.2, §10.4.1, §10.4.2 y
   notas §11.11–§11.13) se conservan como historia.

### 0.1.4 Precisión de transición del editor heredado en v1.12 (2026-12-22)

Esta precisión aprobada corrige el criterio previo de retención asociado a D2/D10, sin alterar el modelo BIM ni el alcance funcional de esas decisiones:

1. **Nuevo núcleo como destino prioritario:** BIM-1…BIM-8 construyen el modelo espacial BIM y sus vistas; su desarrollo no depende de preservar el editor/modelo 2D heredado.
2. **Sin puerta de paridad con el legado:** BIM-2 se acepta por sus propios contratos, invariantes, pruebas, corpus BIM-0, edición 2D sobre el modelo espacial, persistencia nativa y validaciones. No se exige reproducir todas las funciones F0–F6.5.1.2 ni demostrar equivalencia funcional con el editor antiguo.
3. **Retirada o sustitución:** el editor heredado puede retirarse o sustituirse cuando deje de ser necesario para el alcance aprobado. Solo se conserva temporalmente una parte concreta si una necesidad técnica u operativa está identificada, justificada y acotada; no por inercia ni como condición de avance.
4. **Sin doble modelo:** no se mantienen dos modelos editables ni sincronizadores entre legado y BIM. El modelo BIM espacial 3D sigue siendo la única fuente de verdad; las vistas se editan mediante comandos comunes del núcleo.
5. **Legado y datos:** D3 sigue vigente: el formato BIM nativo no carga ni migra `laserplan-plan` v1–v5. Los archivos legacy no se sobrescriben ni se mezclan con documentos BIM; cualquier importador futuro será independiente y requerirá diseño/aprobación propios. No se promete soporte del nuevo runtime para abrir proyectos legacy.
6. **Historial y rollback:** el código antiguo permanece recuperable en Git, sin obligación de integrarlo en la aplicación. Volver operativamente a una versión anterior es una contingencia de despliegue, no un requisito arquitectónico ni una razón para duplicar el editor.

Esta precisión sustituye las cláusulas anteriores que exigían mantener el editor/modelo actual hasta una puerta de paridad BIM-2. Las menciones en registros de revisiones anteriores describen el criterio vigente en su fecha y quedan supersedidas por esta revisión. No autoriza implementación, cambios de código/Gradle ni dependencias.

## 0.2 Cambios de la revisión v1.10 respecto a v1.9

Esta revisión registra la aprobación de **D6** (separación entre elementos BIM
y primitivas gráficas 2D) y actualiza el estado de decisiones sin implementar
código ni modificar Gradle, dependencias, configuración, pruebas ni workflows:

1. **D6 aprobada — separación y persistencia diferenciada:** las primitivas
   gráficas 2D (punto, segmento, rectángulo, círculo) permanecen como elementos
   gráficos de dibujo/documentación 2D separados de los elementos BIM, con
   persistencia diferenciada respecto de estos; no se mezclan ni se persisten
   como entidades constructivas. La representación/DTO concreta es detalle
   técnico pendiente.
2. **D6 aprobada — edición 2D y ausencia de semántica constructiva:** las
   primitivas se editan en 2D; no generan sólidos 3D ni volúmenes, no modifican
   la topología (vértices, muros, huecos, habitaciones u otros elementos BIM) y
   no se convierten automáticamente en elementos BIM. Cualquier conversión
   explícita futura queda fuera de esta decisión y requerirá contrato propio.
3. **Detalles técnicos propuestos (NO aprobados):** tipo/nombre y campos del
   modelo y DTO/serialización/versionado del formato nativo para la persistencia
   diferenciada (p. ej. `DraftingItem`), conjunto exacto de primitivas, campos y
   validación; relación con nivel/capa/selección/snapping/hit-test; tratamiento
   de `FillStyle` y estilos como metadato de dibujo no constructivo; presencia o
   exclusión en vista 3D/leyenda/listados/exportación y textos de UI/i18n;
   eventual conversión explícita futura (fuera de D6); mapeo de la futura
   importación legacy independiente; y pruebas concretas. No se presentan como
   aprobados.
4. **Estado de decisiones y alcance:** aprobadas D1/D2/D3/D4/D5/D6/D7/D8/D9 en su
   alcance arquitectónico; D10/D11 continúan pendientes. Se actualizan
   encabezado, §1, §2, §4, §6, §7, §8, §9, §10, §11, anexos y los documentos de
   continuidad. Sin cambios de código, pruebas, Gradle, dependencias,
   configuración, workflows ni APK; publicación documental con `[skip ci]`.

## 0.3 Cambios de la revisión v1.9 respecto a v1.8

Esta revisión registra la aprobación de **D5** (extensión vertical de espacios)
y actualiza el estado de decisiones sin implementar código ni modificar Gradle,
dependencias, configuración, pruebas ni workflows:

1. **D5 aprobada — extensión vertical:** el espacio dispone de una extensión
   vertical propia expresada con `LevelHeight` derivada de la altura del nivel
   (sin persistir una altura artificial) y, opcionalmente, `Unconnected(heightMm)`
   para declarar un valor propio. La definición exacta del plano base y las
   fórmulas/representación derivadas quedan como detalles técnicos pendientes.
2. **D5 aprobada — independencia vertical y diagnósticos no bloqueantes:** la
   extensión vertical del espacio es independiente de la de sus muros
   delimitadores; las diferencias entre rangos verticales se señalan mediante
   diagnósticos derivados no bloqueantes, sin impedir la edición ni la
   existencia del espacio. El núcleo BIM no recorta, estira, desplaza ni ajusta
   automáticamente muros ni espacios; el usuario resuelve explícitamente.
3. **Detalles técnicos propuestos (NO aprobados):** representación/DTO y
   serialización/versionado del formato nativo; plano base y fórmulas derivadas
   del rango vertical (p. ej. propuestas `zBaseSpace = levels[baseLevelId].elevationMm`,
   `zTopSpace` según `LevelHeight`/`Unconnected(heightMm)`); identificadores,
   mensajes, tolerancia vertical y agrupación exacta de los diagnósticos
   (`SPACE_VERTICAL_*` son nombres propuestos); casos concretos de invalidez
   dura; cálculo/representación de volumen y superficies y convenciones
   brutas/netas; futura referencia a forjado/cubierta; UI/listados y pruebas
   concretas. No se presentan como aprobados; se concretarán antes de
   implementar en BIM-1/BIM-3/BIM-5/BIM-7.
4. **Estado de decisiones y alcance:** aprobadas D1/D2/D3/D4/D5/D7/D8/D9 en su
   alcance arquitectónico; D6/D10/D11 continúan pendientes. Se actualizan
   encabezado, §1, §2, §4, §6, §7, §8, §9, §10, §11, anexos y los documentos de
   continuidad. Sin cambios de código, pruebas, Gradle, dependencias,
   configuración, workflows ni APK; publicación documental con `[skip ci]`.

> **Cambio de D4 aprobado el 2026-12-30:** los huecos se miden desde la base
> nominal del muro (`level.elevationMm + baseOffsetMm`, el piso terminado) también
> cuando el muro arranca de la estructura del forjado (`BimWall.onStructure`) y su
> volumen baja por debajo de esa base. Puertas y pasos abren el muro hasta la
> estructura.

## 0.4 Cambios de la revisión v1.8 respecto a v1.7

Esta revisión registra la aprobación de **D4** (posición vertical de huecos
nativos) y actualiza el estado de decisiones sin implementar código ni modificar
Gradle, dependencias, configuración, pruebas ni workflows:

1. **D4 aprobada — origen vertical y posición relativa:** `sillHeightMm` se mide
   desde la base real del muro anfitrión `zBase = level.elevationMm +
   wall.baseOffsetMm` (incluye `baseOffsetMm`), no desde el datum del nivel. No
   se persiste la Z absoluta: rango local `[sillHeightMm, sillHeightMm +
   heightMm]` y rango mundo derivado `[zBase + sillHeightMm, zBase +
   sillHeightMm + heightMm]`. Cambiar `baseOffsetMm` desplaza muro y huecos
   juntos sin reinterpretar `sillHeightMm`.
2. **D4 aprobada — valores por tipo y datos antiguos:** puertas y pasos con
   `Defined(0)` explícito (semántica de suelo); ventanas con alféizar explícito
   (sin valor por defecto inventado); datos antiguos sin valor como `UNSET`,
   conservando la apertura, la edición 2D y el símbolo 2D y sin inventar
   alféizar. `UNSET` no se admite en huecos nuevos. El tratamiento 3D y el
   diagnóstico concreto de huecos `UNSET` son detalles pendientes (ver punto 4).
3. **D4 aprobada — validación, compatibilidad y cambio de muro:** validación de
   límites (`sillHeightMm` finito, `>= 0`, `heightMm > 0`,
   `sillHeightMm + heightMm <= zTop - zBase` con tolerancia geométrica
   explícita) y compatibilidad por tipo de hueco. El núcleo BIM valida límites y
   compatibilidad; según el tipo de modificación, rechaza la operación o emite
   un diagnóstico. Cambiar la altura/extensión/nivel conectado del muro revalida
   todos sus huecos. Prohibidas las modificaciones geométricas silenciosas (sin
   recorte, ajuste, clamp ni asignación automática de alféizar).
4. **Detalles de implementación propuestos (NO aprobados):** nombres/forma de
   tipos y campos del modelo y DTOs del formato nativo (p. ej.
   `OpeningVerticalPlacement`, motivo de `UNSET`), esquema de serialización y
   versionado nativo, identificadores y mensajes exactos de diagnóstico (los
   nombres citados `OPENING_VERTICAL_UNSET`/`OPENING_VERTICAL_OUT_OF_WALL` son
   propuestas), valor literal/constante de la tolerancia, criterio concreto de
   qué modificaciones rechazan la operación y cuáles emiten diagnóstico,
   tratamiento/representación 3D de huecos antiguos `UNSET` (p. ej. propuesta de
   no generar sólido/recorte 3D y emitir diagnóstico hasta definir alféizar),
   flujo/UI guiada para completar alféizares, representación en
   listados/exportación, mapeo concreto de `HostOpeningRequest` y pruebas
   concretas. No se presentan como aprobados; se concretarán antes de
   implementar en BIM-1/BIM-3/BIM-4/BIM-6.
5. **Estado de decisiones y alcance:** aprobadas D1/D2/D3/D4/D7/D8/D9 en su
   alcance arquitectónico; D5/D6/D10/D11 continúan pendientes. Se actualizan
   encabezado, §1, §2, §4, §6, §7, §8, §9, §10, anexos y los documentos de
   continuidad. Sin cambios de código, pruebas, Gradle, dependencias,
   configuración, workflows ni APK; publicación documental con `[skip ci]`.

## 0.5 Cambios de la revisión v1.7 respecto a v1.6

Esta revisión registra la aprobación de **D3** (formato BIM nativo y
persistencia), sin implementar código ni modificar Gradle, dependencias,
configuración, pruebas ni workflows:

1. **D3 aprobada (formato BIM nativo desde cero):** se adopta un formato BIM
   nativo propio, sin migración ni compatibilidad con el formato legacy
   `laserplan-plan` v1–v5 y sin cadena `v1–v5→v6`. Se elimina del diseño el
   esquema v6 heredado y el importador legacy integrado en la carga nativa.
   **Decisiones aprobadas:** formato nativo desde cero, identificación de
   formato y versión, persistencia offline con guardado atómico, recuperación,
   backups e integridad, objetos paramétricos/parámetros/relaciones/versiones
   persistentes, geometría derivada reconstruible e importación legacy futura
   independiente.
2. **Identificación de formato y versión (decisión aprobada):** el formato debe
   identificarse y versionarse de forma explícita, rechazando documentos de
   formato ajeno, versiones no soportadas o corruptos/truncados sin modificar
   archivos ni el proyecto activo. **Detalles técnicos propuestos, no
   aprobados:** el nombre/identificador interno concreto (p. ej. `laserplan-bim`
   v1), los nombres/campos exactos del sobre (`format`, `schemaVersion`,
   `integrity`, etc.) y la versión inicial numérica.
3. **Persistencia offline con integridad (decisión aprobada):** guardado
   atómico, recuperación, backups e integridad de los datos; un fallo no debe
   corromper el último guardado válido ni modificar archivos al cargar.
   **Detalles técnicos propuestos, no aprobados:** algoritmo de integridad y
   canonicalización (p. ej. digest SHA-256), procedimiento concreto de escritura
   (temporal + `flush`/`fsync` + `ATOMIC_MOVE` + `fsync` de directorio),
   disposición/nombres de principal/backup/autoguardado, selección por
   `projectId`/generación/secuencia y política de retención.
4. **Datos persistentes y derivados (decisión aprobada):** se persisten
   objetos paramétricos, parámetros, relaciones y versiones (del formato y de
   objetos/definiciones que correspondan) como datos persistidos; la geometría
   derivada es reconstruible y no constituye la fuente de verdad persistida.
   **Detalles técnicos propuestos, no aprobados:** el esquema exacto de
   campos/DTOs, los hashes concretos (`contentHash` u otros), la lista cerrada
   de derivados excluidos y los nombres de metadatos concretos.
5. **Importación legacy futura independiente (decisión aprobada):** el formato
   nativo no incluye migración ni compatibilidad legacy; una futura importación
   de proyectos `laserplan-plan` v1–v5 será un flujo explícito, separado y
   sujeto a diseño y aprobación propios, sin alterar la carga ni el guardado
   nativos.
6. **Corrección documental posterior (base `1354674…`):** se separan de forma
   explícita las decisiones aprobadas de D3 y los detalles técnicos propuestos
   (nombre/identificador interno, esquema de campos, algoritmo de integridad,
   estrategia concreta de escritura/backups y opciones de serialización), que no
   se presentan como aprobados. Se actualiza el estado de publicación a
   `main = 1354674d6022433766cc853eb1008935007bdd67`, BIM v1.7 publicada, sin
   workflows ni APK. Sin cambios de código, pruebas, Gradle, dependencias,
   configuración, workflows ni APK; publicación documental con `[skip ci]`.
7. **Estado de decisiones y alcance:** aprobadas D1/D2/D3/D7/D8/D9 en su alcance
   arquitectónico; D4/D5/D6/D10/D11 continúan pendientes. Se actualizan §1.1,
   §2.1, §3, §4, §5, §6, §7, §8, §9, §10, §11 y los documentos de continuidad.

## 0.6 Cambios de la revisión v1.6 respecto a v1.5

Esta revisión registra la aprobación de D2 y el principio de BIM de objetos
paramétricos, sin implementar código ni modificar Gradle/dependencias/workflows:

1. **D2 aprobada (congelar y absorber, §6.1, §6.2, §8.0, §8.2, §8.12, §8.13 y
   documentos de continuidad):** se detienen nuevas funcionalidades del modelo
   heredado según el alcance de D2; F6.6–F6.9 se absorben en BIM-5 y
   F6.10–F6.12 en BIM-7 con dependencias granulares (§6.2.1); F6.5 queda
   **parcialmente completada** (F6.5.1.1/F6.5.1.2 cerradas y no reabiertas;
   resto no implementado/congelado); el editor/modelo actual se mantiene hasta
   superar la puerta de paridad de BIM-2.
2. **Principio de BIM de objetos paramétricos (§4.1 y §4.5):** LaserPlan será
   principalmente un BIM de objetos paramétricos; las futuras entidades
   constructivas se diseñarán prioritariamente mediante parámetros,
   restricciones y reglas declarativas, evitando implementaciones rígidas e
   independientes; el núcleo BIM controla y valida todas las operaciones y los
   objetos no modifican directamente la topología.
3. **Estado de decisiones:** aprobadas D1/D2/D7/D8/D9 en su alcance
   arquitectónico; D3/D4/D5/D6/D10/D11 continúan pendientes y sus
   recomendaciones no están aprobadas; D12 sigue resuelta solo documentalmente
   desde v1.1. La aprobación de D2 no inicia implementación ni modifica
   Gradle/código/roadmap de fases BIM.
4. **Continuidad:** base `main` =
   `b341dcf2e22cc9181a1ca1aa638c5a77287b4c40` (v1.5 publicada con `[skip ci]`,
   `total_count = 0` de workflows y sin APK). Sin cambios de código, pruebas,
   Gradle, dependencias, configuración, workflows ni APK; publicación
   documental con `[skip ci]`.

## 0.7 Cambios de la revisión v1.5 respecto a v1.4

Esta revisión integra las decisiones arquitectónicas aprobadas por el usuario y
actualiza el estado de D1–D11 sin implementar código ni modificar Gradle,
dependencias o workflows:

1. **Decisiones aprobadas (2026-12-22):** D1 (modelo BIM espacial 3D como única
   fuente de verdad; vistas 2D y 3D editables sobre el mismo modelo), D7
   (componentes paramétricos declarativos, seguros y controlados
   transaccionalmente por el núcleo BIM), D8 (Filament como motor 3D manteniendo
   `SpatialRenderer`; SceneView no aprobado) y D9 (mantener inicialmente `:app`
   y `:geometry`, justificando cualquier módulo o dependencia nueva).
2. **Principios obligatorios conservados:** geometría independiente de Android,
   unidades internas en milímetros, topología compartida, offline,
   persistencia local y migraciones seguras. La aprobación de D1/D7/D8/D9 no
   autoriza implementación, cambios de código/Gradle ni añadir dependencias sin
   justificación y verificación pendiente.
3. **Decisiones pendientes:** D2 (transición F6.5/F6.6–F6.12; **no se congela
   el editor heredado ni se absorben fases sin autorización**), D3, D4, D5, D6,
   D10 y D11 continúan pendientes; sus recomendaciones se mantienen como
   propuestas no aprobadas. D12 sigue resuelta solo en documentación desde
   v1.1.
4. **Render 3D:** se sustituye la propuesta provisional GLES propio vs
   Filament/SceneView por la decisión aprobada Filament tras `SpatialRenderer`;
   SceneView queda explícitamente no aprobado. Permanecen pendientes la
   verificación de versión/NDK/JDK/R8/16 KB/tamaño/licencias/riesgos y la
   justificación de dependencia/módulo antes de tocar Gradle.
5. **D1–D11 y coherencia:** se actualizan §4.9, §5.2–§5.4, §6, §7, §8 (estado
   aprobado/pendiente/propuesto), §9 y §11; D1 ya no congela por sí sola el
   legado (D2 sigue pendiente) y se retiran afirmaciones de decisiones
   pendientes como si estuvieran aprobadas.
6. **Continuidad:** base `main` = `9a5403426646cc51dc82183e49efc4f2831f7a1c`
   (v1.4 publicada con `[skip ci]`, `total_count = 0` de workflows y sin APK).
   Sin cambios de código, pruebas, Gradle, dependencias, configuración,
   workflows ni APK; publicación documental con `[skip ci]`.

## 0.8 Cambios de la revisión v1.4 respecto a v1.3

Esta revisión corrige las observaciones de coherencia sobre BIM v1.3 sin
implementar código ni aprobar decisiones o tecnologías:

1. **Continuidad (§2.1, §10.2):** se registra la línea base `main` =
   `96e81f4990586be3c767f6af00d32db547a79e3a` (v1.3 publicada con `[skip ci]`) y
   la comprobación de GitHub Actions con `total_count = 0` y sin APK para ese
   SHA.
2. **Modelo espacial único en `AGENTS.md`:** se establece inequívocamente el
   modelo BIM espacial 3D como única fuente de verdad, con escenas/representaciones
  geométricas derivadas de solo lectura y vistas 2D/3D editables mediante
  comandos comunes sobre el mismo modelo BIM central; no se aprueba por ello
  ninguna fase ni se inicia implementación.
3. **D7 — composición jerárquica vs anfitrión (§4.1, §4.3, §4.5, §4.8, §8.7,
   BIM-6 y Anexo A/B):** se distingue la **composición jerárquica** de
   componentes (definición ensamblada con piezas/subdefiniciones) de la
   prohibición de usar componentes como **anfitriones** de otros. Se define el
   alcance v1: composición declarativa en definiciones mediante DAG de piezas
   con versionado/embebido transitivo, instancia raíz única con relación de
   anfitrión, piezas sin capacidades de anfitrión, límites de profundidad,
   detección de ciclos, licencia de vida y evolución futura (instancias hijas).
4. **D4 — origen y validación de `sillHeightMm` (§4.3, §4.5, §4.8, §8.4,
   Anexo A):** se define que `sillHeightMm` se mide desde el plano base del
   muro anfitrión (`zBase = elevación del nivel + baseOffsetMm`), no desde el
   datum del nivel; se explicitan `zTop`, validación vertical y diagnósticos
   (`OPENING_VERTICAL_UNSET`, `OPENING_VERTICAL_OUT_OF_WALL`).
5. **D5 — desajustes verticales de espacios (§4.3, §8.5, Anexo B):** se fijan
   reglas y diagnósticos cuando la extensión vertical del espacio no coincide
   con la de sus muros delimitadores (mismo datum/offset, tolerancia explícita,
   diagnóstico no bloqueante, sin autoajuste, volumen del espacio explícito).
6. **BIM-7 — dependencias por entregable (§6.2.1, §8.2, §8.13):** se desglosa
   mediciones, BLE, cotas ampliadas, listados e informes/exportación para que
   puedan desarrollarse cuando no dependan realmente de BIM-1…6.3, sin
   bloquearlos tras fases posteriores innecesarias.
7. **Revisión de coherencia D1–D11:** se revisan referencias obsoletas,
   contradicciones de composición/anfitrión, origen vertical, dependencias
   circulares y ambigüedades; **D1–D11 continúan pendientes**, D12 sigue
   resuelta solo en documentación desde v1.1. No hay cambios de código, Gradle,
   dependencias, configuración, workflows, pruebas ni APK; publicación
   documental con `[skip ci]`.

## 0.9 Cambios de la revisión v1.3 respecto a v1.2

Esta revisión audita las decisiones pendientes D1–D11 y prepara una propuesta
razonada, sin implementar código ni aprobar decisiones o tecnologías:

1. **Auditoría y propuesta completa D1–D11 (§8.1–§8.11):** para cada decisión se
   contrastan el problema, hechos verificados del código/documentación, al menos
   tres alternativas, recomendación, justificación, riesgos, dependencias y
   consecuencias sobre el roadmap.
2. **Contraste específico solicitado:** D2 (transición respecto a F6.5
   pendiente/F6.6–F6.12) y D7 (alcance definitivo de componentes paramétricos
   inteligentes) se analizan con especial detalle, junto con D3–D5 y D8–D11
   (persistencia, verticalidad de huecos/espacios, render 3D, módulos, sesión/UI
   y alcance geométrico 3D).
3. **Coherencia global y compatibilidad entre decisiones (§8.12–§8.13):** matriz
   de dependencias/conflictos, orden crítico de aprobación y consecuencias sobre
   las fases; se comprueba la compatibilidad del conjunto recomendado con el
   objetivo de plataforma BIM propia, offline, con un único modelo espacial
   editable desde 2D y 3D.
4. **Investigación externa preliminar (§5.4 y §10.3):** se consultan fuentes
   oficiales/repositorios originales de Android OpenGL ES, Filament/SceneView,
   Manifold, OCCT y Room; se separan hechos externos, hipótesis y
   recomendaciones. Ninguna tecnología se adopta ni se añade dependencia; las
   compatibilidades reales quedan pendientes de spike.
5. **Estado real y trazabilidad:** línea base `main` =
   `c64a9a6605b2e9bdfa92a4c001cac221b2d10aa3` (v1.2 publicada con `[skip ci]`,
   `total_count = 0` de workflows y sin APK para ese SHA); se conserva v1–v1.2
   como registro histórico. Se verifica el estado de código/documentación y se
   corrige el conteo estático de campos de `EditorUiState` (86 `val` en la
   clase) respecto a la cifra parcial de v1.2.
6. **Decisiones pendientes:** D1–D11 continúan **pendientes**; D12 sigue
   resuelta solo en documentación desde v1.1. No se modifica el roadmap, no se
   aprueban fases/tecnologías/módulos y no se toca código, Gradle, dependencias,
   configuración ni workflows; no se compila, ejecuta pruebas ni genera APK.
   La publicación es documental con `[skip ci]`.

## 0.10 Cambios de la revisión v1.2 respecto a v1.1

Esta revisión corrige el contrato de componentes paramétricos y la coherencia
asociada, sin implementar código ni aprobar decisiones o tecnologías:

1. **Componentes paramétricos inteligentes y autorizados (§4.1, §4.2, §4.3,
   §4.5, D7 y BIM-6):** se sustituye el contrato v1.1 de «instancia hoja sin
   cortar anfitriones» por un contrato declarativo con **reglas de anfitrión**
   (detección y compatibilidad) y **operaciones BIM autorizadas de contrato
   tipado**. Un componente puede solicitar la creación o actualización de un
   hueco real (`Opening`) en un muro anfitrión, adaptar parámetros derivados a
   las propiedades del anfitrión y conservar relaciones asociativas. La
   solicitud la resuelve y aplica siempre el núcleo BIM mediante validación,
   transacción atómica y determinismo. Quedan prohibidos los scripts arbitrarios
   y la manipulación directa de topología, geometría o modelo por componentes.
2. **Vistas 2D/3D (§4.1 y §4.6):** se explicita que las escenas y
   representaciones geométricas derivadas son de solo lectura, mientras que las
   vistas 2D/3D **permiten edición** mediante gestos/handles que emiten comandos
   comunes sobre el modelo BIM central; los cambios se reflejan al regenerar
   las vistas desde la nueva revisión y no existe edición directa de las
   escenas ni sincronización directa entre vistas; la vista no muta su geometría
   derivada ni sirve de fuente de verdad.
3. **Coherencia, dependencias, ciclos, conflictos y actualización de componentes
   (§4.3, §4.5, §4.8 y §7.1):** se define el flujo puerta inteligente (detección
   de muro, compatibilidad, solicitud de hueco real, adaptación y relación
   asociativa), la fuente única de verdad de los campos del hueco, la
   actualización determinista ante cambios de anfitrión (mover, espesor,
   altura/extensión, dividir, invertir, copiar), el rechazo atómico de conflictos
   y de eliminaciones destructivas, la ausencia de ciclos en expresiones y
   anfitriones, la política de capas ocultas/bloqueadas y la clave de caché con
   contexto de anfitrión. Se resuelve la contradicción de v1.1 sobre definiciones
   embebidas ausentes/corruptas: la carga se rechaza *fail-closed* sin modificar
   archivos ni el proyecto activo (la biblioteca local ausente no bloquea porque
   el proyecto embebe las definiciones usadas).
4. **Decisiones y alcance:** D1–D11 siguen **pendientes** de aprobación expresa;
   se actualiza la recomendación de D7 y la descripción de D11 para reflejar el
   contrato corregido, sin aprobar tecnologías ni fases ni cambiar la estructura
   ni las dependencias del roadmap BIM-0…BIM-8.
5. **Estado real y trazabilidad:** se actualiza la línea base a `main` =
   `7d8efdf4dadaf00f50c8c1205701ba1b7228ec2b` (v1.1 publicada con `[skip ci]`,
   `total_count = 0` de workflows y sin APK para ese SHA) y se conserva v1.1
   como registro histórico. D12 permanece «resuelta en documentación en v1.1»;
   la deuda de KDoc de código no se toca.
6. **Método y alcance material:** solo documentación; sin modificar código,
   dependencias, Gradle, configuración ni workflows; sin compilar, ejecutar
   pruebas ni generar APK. Las pruebas y verificaciones nuevas quedan como
   propuestas de fases futuras, no como hechos implementados.

## 0.11 Cambios de la revisión v1.1 respecto a v1

Esta revisión corrige el estado documental y las contradicciones detectadas en
v1 tras la publicación de F6.5.1.2 y su validación física:

1. **Estado real de `main`, CI y F6.5.1.2:** se actualiza la línea base a
   `6d7014ca04a89e6f2952cc2c79939b8b70f250a5` (v1 publicada con `[skip ci]`,
   sin workflow asociado). Se registra F6.5.1.2 como implementación publicada
   (`b7d75260e0bb8586e6f5c51a72dd5587cfdad497`), commit documental de auditoría
   `69ee2bf`, CI oficial `50915316938` `success` (job `157170151331`, artefacto
   `LaserPlan-debug` ID `17488655167`) y **validación física confirmada por el
   usuario** (constancia registrada el 2026-12-22). Se elimina la afirmación de
   v1 «no consta validación física» y la consideración de F6.5.1.2 como
   pendiente.
2. **Documentos de continuidad alineados:** `AGENTS.md`,
   `docs/PROJECT_STATUS.md`, `docs/history/PLAN_EDITOR_2D.md` y
   `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md` dejan de describir F6.5.1.2 como local
   o pendiente y registran publicación, CI/APK y validación física. La tarea
   **D12** de v1 queda resuelta en su parte documental; la deuda de KDoc en
   código (`PlanDocumentDto` «esquema 4» y `PlanCodec.encode` «esquema v3»)
   permanece como deuda preexistente de código porque esta revisión es solo
   documental.
3. **Decisión D2 acotada:** con F6.5.1.2 cerrada, D2 se refiere únicamente a
   F6.6–F6.12 (no a «cerrar administrativamente» una subfase ya cerrada).
4. **Duda abierta resuelta:** la validación física/cierre de F6.5.1.2 deja de
   ser duda abierta (se renumera la lista de §9).
5. **Evidencia y revisión independiente:** se añade la revisión v1.1 de
   Nemotron 3.5 Super VL 120B en §11, se actualiza la trazabilidad Git/CI de
   §10.2 y se documenta en §10.4 el alcance de las modificaciones documentales.
6. **Contradicciones de v1 conservadas como registro histórico:** la
   discrepancia entre documentación y Git/CI detectada en v1 era real en su
   fecha (`main` estaba en `69ee2bf` y la documentación seguía en `cec2521`);
   se deja constancia de ella en §2.1 como antecedente corregido, sin ocultar
   qué decía la documentación anterior.

---

## 0. Resumen ejecutivo

1. **Hecho.** LaserPlan es hoy un editor CAD **2D de planta** maduro y bien
   probado: modelo 2D con identidad estable, topología planar por nivel, capas,
   materiales, huecos parametrizados, acotación asociativa, Undo/Redo por deltas,
   persistencia JSON estricta v5 con migraciones, almacenamiento local atómico y
   una UI Compose/Material 3 con accesibilidad e i18n. `:geometry` es Kotlin/JVM
   puro y JTS 1.20.0 está encapsulado en un único adaptador interno.
2. **Hecho.** Ese modelo **no es un modelo espacial 3D**: todas las coordenadas
   son `Point2D`; los niveles aportan una elevación y una altura por defecto, pero
   las paredes solo guardan `heightMm` y los huecos no tienen altura de alféizar;
   no existen suelos, cubiertas, pilares, escaleras ni componentes; no hay
   relaciones verticales entre niveles; `RoomElement` persiste un contorno
   derivado; y la UI/renderizado están fuertemente acoplados al plano 2D
   (`Viewport` ortográfico, `Canvas` de Compose, un `EditorViewModel` y un
   `EditorScreen` monolíticos).
3. **Decisión principal aprobada (D1).** El **modelo BIM espacial 3D** es la
   única fuente de verdad (verdad declarativa en mm, con referencias espaciales,
   niveles y relaciones explícitas), del que se derivan las vistas 2D y 3D, la
   geometría de sólidos, las mediciones, los listados y la exportación. Todas
   las vistas 2D/3D **editan mediante los mismos comandos de modelo**, no
   mediante sincronización de vistas. La geometría es independiente de Android,
   los mm internos y la topología compartida; no se persiste malla/B-rep ni
   geometría derivada.
4. **Reutilización.** Se conservan los patrones y gran parte del conocimiento
   del código actual: tolerancias centralizadas, validación de dominio,
   transacciones + Undo/Redo por identidad/ID, catálogos de capas/materiales,
   almacenamiento atómico, biblioteca de proyectos, codec JSON estricto,
   migraciones explícitas, cachés por revisión + ámbito, diagnósticos/fallback,
   algoritmos 2D de topología/unión/recorte/acotación/snapping, políticas puras
   de navegación/estilos/hoja de propiedades, i18n y accesibilidad.
5. **Sustitución/rediseño.** `GeometryModel` como mapa plano 2D, el esquema de
   DTOs v5, `FloorPlan` como objeto monolítico de operaciones 2D y los
   monolitos `EditorViewModel` (4.404 líneas, 90 ramas de intent) y
   `EditorScreen` (5.339 líneas) no deben ampliarse por inercia para soportar
   3D/BIM: se propone sustituirlos por un núcleo espacial, operaciones por
   dominio, una sesión de documento separada de las vistas y un renderizador
   desacoplado.
6. **Motor y dependencias.** No se propone un kernel B-rep ni un motor de juego:
   geometría constructiva/paramétrica propia (prismas, extrusiones, huecos
   resolubles analíticamente) con JTS 2D encapsulado para la proyección en
   planta; sin `SolidKernel` abstracto ni dependencias nativas en v1 (D11
   aprobada en su alcance arquitectónico el 22/12/2026; contratos y detalles
   pendientes). B-rep general, booleanas 3D generales, malla libre e IFC
   quedan fuera de D11/BIM v1. Para 3D,
   **Filament está aprobado como motor** tras `SpatialRenderer` (D8); **SceneView
   no está aprobado** ni OpenGL ES propio fue elegido. No se añade la
   dependencia ni se crean módulos Gradle en esta revisión; D9 mantiene
   inicialmente `:app` y `:geometry` y exige justificar cualquier módulo o
   dependencia nueva.
7. **Estado de decisiones (v1.11).** D1–D11 están **aprobadas** en su alcance
   arquitectónico (D11 aprobada expresamente por el usuario el 22/12/2026;
   contratos y detalles técnicos no definidos pendientes de validación y
   desarrollo por fases; la aprobación no autoriza por sí misma implementación,
   código, dependencias ni cambios de Gradle). D2 aprueba detener nuevas
   funcionalidades del modelo heredado y absorber F6.6–F6.9 en BIM-5 y
   F6.10–F6.12 en BIM-7 con dependencias granulares; F6.5 queda parcialmente
   completada sin reabrir fases cerradas; el editor heredado no tiene obligación
   de permanencia ni puerta de paridad BIM-2. La aprobación no inicia
   implementación ni modifica Gradle/roadmap.
8. **Principio de BIM de objetos paramétricos.** LaserPlan será principalmente
   un BIM de objetos paramétricos: las futuras entidades constructivas se
   diseñarán prioritariamente mediante parámetros, restricciones y reglas
   declarativas, evitando implementaciones rígidas e independientes; el núcleo
   BIM controla y valida todas las operaciones y los objetos no modifican
   directamente la topología.
9. **Formato BIM nativo (D3 aprobada).** El proyecto BIM se persiste en un
   formato nativo propio desde cero, con identificación de formato/versión,
   guardado atómico offline, recuperación, backups e integridad; persiste
   objetos paramétricos, parámetros, relaciones y versiones, y reconstruye la
   geometría derivada al cargar. No hay migración ni compatibilidad con el
   formato legacy `laserplan-plan` v1–v5; la futura importación legacy será un
   flujo independiente. Los detalles técnicos concretos (nombre/identificador
   interno, esquema, algoritmo de integridad, procedimiento de escritura y
   backups) son propuestas no aprobadas (§4.8, §8.3).

---

## 1. Metodología aplicada (Karpathy) y alcance

1. **Comprender:** se inspeccionó la documentación, el estado real de Git,
   remoto, CI y el código de ambos módulos.
2. **Investigar:** se contrastó lo documentado con lo implementado y se
   consultaron alternativas tecnológicas externas de forma preliminar.
3. **Planificar:** se definió qué reutilizar, qué evolucionar, qué sustituir y
   una arquitectura objetivo con fases, dependencias, riesgos y criterios de
   aceptación.
4. **Documentar:** este documento. No se implementa ninguna fase.

Inspección realizada (solo lectura):

- `AGENTS.md`, `docs/PROJECT_STATUS.md`, `docs/history/PLAN_EDITOR_2D.md`,
  `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`, `docs/RELEASE_STRATEGY.md`,
  `docs/THIRD_PARTY_NOTICES.md`.
- Código de `app` y `geometry`: modelo, validación, operaciones, persistencia,
  JTS, presentación, UI, proyecto y pruebas. Para v1.2 se contrastan
  específicamente `WallOpeningElement`, `OpeningValidation`, `FloorPlan`
  (`addOpening`, `splitWall`, `reverseWall`, `validatePlan`),
  `CadTransformPlan`, `CadModifyPlan`, `DimensionAnchorMigration`,
  `GeometryModel`/`TransactionCandidate`, `OpeningDto` y `PlanPersistence`/
  `PlanCodec`: ya existe un patrón probado de huecos anclados a pared con
  validación atómica, migración determinista en división/inversión y
  persistencia v5 con migraciones encadenadas; **no existen todavía componentes
  paramétricos, definiciones, anfitriones declarativos ni operaciones BIM
  autorizadas**.
- Git: rama, `HEAD`, estado, remoto, worktrees, stash y commits.
- GitHub Actions: estado de las ejecuciones recientes y artefactos asociados.

En v1.3 se añaden a la inspección el contraste decisión por decisión con el
código real (tamaños de `EditorViewModel`/`EditorScreen`/`FloorPlan`, ramas de
intent, campos de `EditorUiState`, tipos de selección, `EditRecorder`,
`GeometryModel`/`TransactionCandidate`, DTOs/migraciones v5, almacenamiento
atómico), el estado de las fases F6 y una consulta externa preliminar a fuentes
oficiales/repositorios originales (Android OpenGL ES, Filament, SceneView,
Manifold, OCCT y Room), recogida en §5.4 y §10.3.

**No se ha hecho en esta revisión:** compilar, ejecutar tests, repetir CI,
generar APK, validar en dispositivo, modificar código/dependencias/configuración/
workflows, ni verificar experimentalmente tecnologías externas ni compatibilidad
de versiones en este proyecto. Las únicas verificaciones externas fueron
consultas de solo lectura a Git/GitHub Actions, documentación/repositorios
oficiales y la confirmación de validación física proporcionada por el usuario.
La publicación documental de v1, v1.1, v1.2, v1.3, v1.4, v1.5, v1.6, v1.7, v1.8,
v1.9, v1.10 y v1.11 se realizó o realiza mediante commits con `[skip ci]`, sin
ejecución de workflow. En v1.5 se integran D1/D7/D8/D9; en v1.6 se registra **D2 aprobada**
(congelar y absorber; F6.5 parcialmente completada; F6.6–F6.9 en BIM-5 y
F6.10–F6.12 en BIM-7; editor heredado opcional, sin puerta de paridad BIM-2) y el principio de BIM
de objetos paramétricos; en v1.7 se registra **D3 aprobada** (formato BIM nativo
desde cero, sin migración/compatibilidad legacy, con persistencia offline
atómica, recuperación, backups e integridad, datos paramétricos/relaciones/
versiones persistentes y geometría derivada reconstruible; importación legacy
futura independiente); en v1.8 se registra **D4 aprobada** (verticalidad de
huecos: `sillHeightMm` relativo a `zBase` con `baseOffsetMm`, puertas/pasos
`Defined(0)`, ventanas con alféizar explícito, datos antiguos `UNSET`,
validación de límites/compatibilidad por el núcleo BIM con rechazo de la
operación o diagnóstico según el tipo de modificación, conservación relativa y
revalidación al cambiar el muro, sin modificaciones geométricas silenciosas;
detalles de implementación pendientes); en v1.9 se registra **D5 aprobada**
(extensión vertical de espacios con `LevelHeight` derivada y `Unconnected(heightMm)`
opcional, independencia vertical entre muros y espacios, diagnósticos no
bloqueantes y ausencia de ajustes geométricos automáticos; detalles técnicos
pendientes); en v1.10 se registra **D6 aprobada** (primitivas gráficas 2D
separadas de los elementos BIM: persistencia diferenciada, edición 2D, sin
sólidos 3D, sin modificar topología y sin conversión automática a elementos
BIM; detalles técnicos pendientes); en v1.11 se registra **D10 aprobada**
(sesión única y vistas desacopladas: modelo central único, ambas vistas
editables, edición bidireccional, comandos comunes, estados desacoplados,
coherencia transaccional con `ChangeSet`/Undo-Redo/previsualizaciones/
derivaciones por revisión y migración gradual BIM-2/BIM-4 sin reescritura
completa; detalles técnicos pendientes). D11 quedó pendiente tras esa
precisión (estado histórico en §0.1.1) y fue aprobada después el 22/12/2026
(ver §0.1.3); D1–D11 están aprobadas en su alcance arquitectónico con contratos
y detalles técnicos pendientes. No se modifica código, Gradle, dependencias ni
workflows.

### 1.1 Encaje con la documentación existente

La auditoría confirma que esta propuesta **encaja** con las decisiones
vigentes y no reabre fases cerradas:

- `AGENTS.md` y `docs/history/PLAN_EDITOR_2D.md` establecen que el futuro 3D se deriva
  del mismo modelo geométrico, que el modelo de proyecto es único, que las
  unidades internas son mm, que la edición es transaccional y que JTS queda
  encapsulado. Este documento desarrolla esa línea para un programa BIM
  posterior, sin implementar 3D dentro de F6.
- `AGENTS.md` sección F6 y `history/PLAN_EDITOR_2D.md` §F6 fijan expresamente que el 3D
  no se implementa en F6 y que los elementos constructivos deben guardar datos
  suficientes para el futuro 3D. Con **D2 aprobada**, se detienen nuevas
  funcionalidades del modelo heredado; F6.6–F6.9 se absorben en BIM-5 y
  F6.10–F6.12 en BIM-7 con dependencias granulares; F6.5 queda parcialmente
  completada (F6.5.1.1/F6.5.1.2 cerradas y no reabiertas); el editor heredado
  es opcional y solo se conserva por necesidad técnica u operativa demostrable.
- El patrón de persistencia F6.1 (DTOs propios, versionado, validación
  fail-closed, escritura atómica, backups y biblioteca local, offline) y los
  contratos de RAW_UNION, acotación F4, niveles F6.2, capas/materiales F6.3,
  edición F6.4 y huecos F6.5.1.x se mantienen como contratos heredados. Con
  **D3 aprobada**, el formato BIM nativo se define desde cero, sin migración ni
  compatibilidad legacy: las utilidades y garantías reutilizables se conservan
  como patrones, pero el documento, sus DTOs y su ciclo de persistencia BIM no
  aceptan ni migran `laserplan-plan` v1–v5. El modelo 2D legado y su
  persistencia permanecen bajo D2; la futura importación legacy será un flujo
  independiente. Los detalles técnicos concretos (nombre/identificador interno,
  esquema, algoritmo de integridad, procedimiento de escritura/backups) son
  propuestas no aprobadas.
- En v1 las discrepancias documentales detectadas en §2.1 se registraron sin
  corregirlas porque aquella tarea prohibía modificar documentos existentes.
  En v1.1 se alinean los documentos de continuidad (`AGENTS.md`,
  `docs/PROJECT_STATUS.md`, `docs/history/PLAN_EDITOR_2D.md` y
  `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`) con el estado real de F6.5.1.2 y de
  `main`. En v1.2 se mantiene esa alineación con `main` en `7d8efdf`. En v1.3
  se alinea la base con `c64a9a6` y se añade la auditoría D1–D11; en v1.4 se
  alinea con `96e81f4` y se corrigen D4/D5/D7/BIM-7; en v1.5 se alinea con
  `9a54034` y se integran D1/D7/D8/D9; en v1.6 se alinea con `b341dcf` y se
  integra D2 aprobada (congelar y absorber) junto con el principio de BIM de
  objetos paramétricos; en v1.7 se alinea con `d2da3d9` (v1.6 publicada) y se
  integra D3 aprobada (formato BIM nativo desde cero, sin migración ni
  compatibilidad legacy), manteniendo pendientes D4/D5/D6/D10/D11 y sin tocar
  código; en v1.8 se alinea con `2297856` (corrección documental de v1.7
  publicada) y se integra D4 aprobada (verticalidad de huecos relativa a `zBase`,
  `Defined(0)` en puertas/pasos, alféizar explícito en ventanas, `UNSET` en
  datos antiguos sin valor, validación de límites/compatibilidad por el núcleo
  BIM con rechazo de la operación o diagnóstico según el tipo de modificación y
  revalidación al cambiar el muro, sin modificaciones geométricas silenciosas),
  manteniendo pendientes D6/D10/D11 y separando los detalles de implementación
  no aprobados; en v1.9 se alinea con `338e92e` (corrección documental de v1.8
  publicada) y se integra D5 aprobada (extensión vertical de espacios con
  `LevelHeight` derivada y `Unconnected(heightMm)` opcional, independencia
  vertical entre muros y espacios, diagnósticos no bloqueantes y ausencia de
  ajustes geométricos automáticos; detalles técnicos pendientes), manteniendo
  pendientes D6/D10/D11; en v1.10 se alinea con `4ce3aae` (BIM v1.9/D5
  publicada) y se integra D6 aprobada (separación entre elementos BIM y
  primitivas gráficas 2D: persistencia diferenciada, edición 2D, sin sólidos
  3D, sin modificar topología y sin conversión automática a elementos BIM;
  detalles técnicos pendientes), manteniendo pendientes D10/D11; en v1.11 se
  alinea con `508bc3c` (precisión documental D7 publicada) y se integra D10
  aprobada (sesión única y vistas desacopladas; siete acuerdos de coherencia
  transaccional y migración gradual BIM-2/BIM-4 sin reescritura completa;
  detalles técnicos pendientes), manteniendo pendiente D11 en ese momento
  (aprobada después el 22/12/2026, ver §0.1.3); la deuda KDoc
  heredada del código legado no se toca (tarea técnica independiente no
  bloqueante para BIM; solo documentación).

### 1.2 Norma de ingeniería: KDoc obligatorio en el nuevo código Kotlin BIM (no es decisión arquitectónica)

- **Carácter:** norma de ingeniería y documentación de código, no una decisión
  arquitectónica `D`; no modifica D1–D11 (aprobadas en su alcance
  arquitectónico; D11 con contratos y detalles técnicos pendientes), D12
  (resuelta documentalmente, no se reabre) ni el roadmap.
- **Alcance obligatorio:** todo código Kotlin nuevo de la trayectoria BIM debe
  documentarse con KDoc, especialmente los contratos públicos y el código de
  geometría (`:geometry`), operaciones BIM, parametrización, persistencia y
  transacciones. Las modificaciones sustanciales de código BIM existente
  mantienen y actualizan su KDoc; el código legado no se reescribe
  retroactivamente por esta norma.
- **Contenido mínimo cuando sea relevante:** propósito y responsabilidad;
  unidades (milímetros internos y mm²/mm³ si se derivan); coordenadas y sistema
  de referencia (mundo, niveles y datum); tolerancias (referencia a
  `GeometryTolerances`/`InteractionTolerances` y semántica del epsilon);
  invariantes; precondiciones; efectos (mutación, pureza/inmutabilidad,
  transacción atómica, Undo/Redo, determinismo y orden por ID); errores,
  diagnósticos y comportamiento de rechazo/fallback.
- **Sincronización y estilo:** el KDoc debe describir el comportamiento real y
  actualizarse en el mismo cambio que el código; evitar comentarios redundantes,
  obvios o especulativos y no documentar como implementado lo que siga pendiente
  de aprobación.
- **D12 y deuda heredada:** D12 queda registrada como resuelta documentalmente y
  no se reabre como decisión arquitectónica. La deuda KDoc heredada del código
  legado (p. ej. `PlanDocumentDto` «esquema 4», `PlanCodec.encode` «esquema v3»)
  es una tarea técnica independiente, no bloqueante para BIM, fuera de D12 y no
  ejecutada en esta actualización documental.
- **Alcance material:** esta norma no modifica código, Gradle, dependencias,
  configuración, pruebas, workflows ni APK; su formalización es documental.

---

## 2. Auditoría del estado real


### 2.1 Git, CI y estado documental (revisión v1.11, corrección documental)

Hechos comprobados al preparar esta corrección documental de v1.11 (2026-12-22),
antes del commit documental posterior:

> **Actualización de estado (2026-12-22, precisiones posteriores y aprobación
> de D11):** la última publicación es `main =
> f22b283d6d99cd0d6df3fa5c64fb85e42eb7dc8a` (KDoc/D12, `[skip ci]`,
> `total_count = 0` de workflows y sin APK); la tabla siguiente conserva el
> snapshot histórico con el que se preparó v1.11/D10. D1–D11 están aprobadas en
> su alcance arquitectónico (D11 aprobada el 22/12/2026; contratos y detalles
> técnicos no definidos pendientes de validación y desarrollo por fases; la
> aprobación no autoriza implementación/código/dependencias/Gradle); D12 está
> resuelta documentalmente y no se reabre como decisión arquitectónica; la
> deuda KDoc heredada es una tarea técnica independiente no bloqueante para BIM
> y el KDoc es obligatorio para el nuevo código Kotlin BIM (§1.2).

| Aspecto | Estado real comprobado |
|---|---|
| Rama actual | `main`, árbol de trabajo limpio |
| `HEAD` local / `origin/main` | Ambos en `508bc3c1b9d566cfaed34f4d2557d642423c3e09` (`docs: precisar alcance D7 en nativos, capacidades y evaluador acotado [skip ci]`) |
| Seguimiento de rama | `main` local continúa sin upstream configurado; el push se hace explícitamente a `origin main` |
| Commits recientes | `508bc3c` (precisión D7, docs) → `d14bb42` (ejemplos D6, docs) → `dfe0d28` (BIM v1.10/D6, docs) → `4ce3aae` (BIM v1.9/D5, docs) → `338e92e` (corrección documental v1.8/D4, docs) → `f4a5063` (BIM v1.8/D4, docs) → `2297856` (corrección documental v1.7, docs) → `1354674` (BIM v1.7, docs) → `d2da3d9` (BIM v1.6, docs) → `b341dcf` (BIM v1.5, docs) → `9a54034` (BIM v1.4, docs) → `96e81f4` (BIM v1.3, docs) → `c64a9a6` (BIM v1.2, docs) → `7d8efdf` (BIM v1.1, docs) → `6d7014c` (BIM v1, docs) |
| Publicación BIM v1.10/D6, precisión D7 y correcciones documentales | `508bc3c` publicado en `origin/main` con `[skip ci]`; verificados `total_count = 0` de runs para su SHA y sin APK; `dfe0d28`, `d14bb42` y commits anteriores verificados sin runs/APK |
| Publicación BIM v1.6 / v1.5 / v1.4 / v1.3 / v1.2 / v1.1 / v1 | `d2da3d9`, `b341dcf`, `9a54034`, `96e81f4`, `c64a9a6`, `7d8efdf` y `6d7014c` publicados en `origin/main` con `[skip ci]`; verificado `total_count = 0` de runs para sus SHA |
| F6.5.1.2 | Implementación `b7d75260e0bb8586e6f5c51a72dd5587cfdad497` y commit documental `69ee2bf52af0a3dc8e4eacc56990e10447cfc655` publicados en `origin/main`; auditoría Nemotron **APTO** con observaciones menores no bloqueantes |
| CI oficial F6.5.1.2 | Run `50916402529` (docs `69ee2bf`) `success`, job `157173823130`, artefacto `LaserPlan-debug` ID `17488316178`; run `50915316938` (implementación `b7d7526`) `success`, job `157170151331`, artefacto `LaserPlan-debug` ID `17488655167` (14.250.281 bytes, digest `sha256:4ec4624b…`, creado 2026-12-21T22:37:49Z, expira 2027-01-04T22:37:48Z). No se descargó ni descomprimió el APK en esta revisión |
| Validación física F6.5.1.2 | **Confirmada por el usuario** (constancia registrada el 2026-12-22). No es una verificación técnica independiente de esta auditoría |
| Estado F6/F6.5/F6.6–F6.12 | F6.5.1.1 y F6.5.1.2 cerradas y no reabiertas; **F6.5 parcialmente completada** (resto no implementado/congelado por D2). **F6.6–F6.9 absorbidas en BIM-5 y F6.10–F6.12 en BIM-7** (D2 aprobada, sin implementación); no hay código de F6.6–F6.9, mediciones persistentes/BLE, listados nuevos ni exportación DXF/SVG/PDF (verificado en árbol de trabajo) |
| Worktrees / stash | Tres worktrees históricos en `/tmp/opencode` (`f1-f2-candidate`, `f6.1-integration`, `raw-union-candidate`) y `stash@{0}`; sin tocar |

**Antecedente de la discrepancia detectada en v1 (histórica, ya corregida):**

- Cuando se redactó v1, `HEAD` y `origin/main` estaban en `69ee2bf` mientras
  `AGENTS.md`/`docs/PROJECT_STATUS.md` seguían indicando `main = cec2521` y
  describían F6.5.1.2 como pendiente de push/CI/validación física; la evidencia
  CI de F6.5.1.2 y el push ya existían. Además, en aquel momento no constaba
  validación física en la documentación.
- En v1.1 los cuatro documentos de continuidad/spec afectados se alinean con el
  estado real y la validación física confirmada por el usuario. La discrepancia
  de v1 queda registrada como antecedente; no se mantiene como estado vigente.

Deuda documental de código que permanece (no se toca por alcance documental):

- `PlanDocumentDto` documenta «versión de esquema 4» aunque
  `PlanPersistence.CURRENT_SCHEMA_VERSION = 5`.
- `PlanPersistence.encode` tiene KDoc obsoleto «esquema v3» (ya anotado en
  `AGENTS.md` como deuda menor; forma parte de la deuda KDoc heredada, tarea
  técnica independiente no bloqueante para BIM, fuera de D12).
- La documentación de F6.1 afirma que no se persisten derivados; sin embargo
  `RoomDto` incluye `outline` (contorno derivado), cargado por
  `PlanDtoMapper.fromDto` y validado por `FloorPlan.validatePlan` contra el
  trazado derivado. `WallElement.axis` y `WallOpeningElement.placement` también
  viven en el dominio como representación derivada validada.
- No se han tocado los worktrees ni el stash existentes.
- En v1.7, su corrección documental y v1.8 no se modifica código ni
  documentación de código: la deuda anterior sigue siendo registro documental y
  no altera las decisiones aprobadas ni las pendientes.

### 2.2 Arquitectura real del código

#### Módulos, build y dependencias

- Dos módulos: `:app` y `:geometry` (`settings.gradle.kts`).
- `:geometry`: plugin Kotlin/JVM, toolchain JDK 17, dependencia `jts-core 1.20.0`
  y `kotlin-test` solo en pruebas. **Sin imports Android** en `geometry/src/main`.
- `:app`: AGP 9.4.1, Kotlin/Compose 2.5.0, Compose BOM 2026.12.00, Activity
  Compose 1.13.0, Material 3; `implementation(project(":geometry"))`; sin otras
  dependencias de producción. `minSdk 26`, `targetSdk 36`, `compileSdk 37.2`.
- JTS aparece importado en producción **solo** en
  `geometry/.../jts/JtsOverlayAdapter.kt`, encapsulado como `internal`.
- Tamaño actual aproximado: **35.634 líneas** en `src/main`
  (`:geometry` 17.916; `:app` 17.718) y **34.157 líneas** en `src/test`.
- Pruebas: **871 anotaciones `@Test`** contadas estáticamente (447 en
  `:geometry`, 424 en `:app`). No se han ejecutado en esta auditoría.

#### Modelo geométrico actual

- `GeometryModel` mantiene mapas mutables (`elements`, `levels`, `layers`,
  `materials`) protegidos por `synchronized(this)` y una `AtomicLong revision`.
- Los elementos son un `sealed class GeometryElement` con:
  - `VertexElement(position: Point2D)`;
  - `WallElement(startVertexId, endVertexId, thicknessMm, axis: Segment,
    heightMm, materialId, layerId, visible, levelId)`;
  - `WallOpeningElement(wallId, type DOOR/WINDOW/PASSAGE, offsetFromStartMm,
    widthMm, heightMm, referenceFace, placement, frameDepthMm?, doorConfig?)`;
  - `RoomElement(name, wallIds, outline, number)`;
  - primitivas no topológicas `PointElement`, `SegmentElement`,
    `RectangleElement`, `CircleElement` (con `FillStyle?`);
  - `DimensionElement` con anclas tipadas `VertexRef`, `WallPointRef`,
    `WallFaceRef`, `OpeningEdgeRef`, sin valor almacenado.
- Catálogos: `LevelElement(id, name, elevationMm, heightMm, order)`,
  `LayerElement(id, name, visible, locked, colorArgb, lineWidthMm,
  printEnabled)`, `MaterialElement(id, name, category, colorArgb, pattern)`.
- Topología planar por nivel: vértices compartidos entre paredes, validación de
  intersecciones y división en `TopologyEditor`/`TopologyValidation`;
  `PlanarFaceTraversal` y `RoomFaceFinder` para caras/habitaciones; la
  validación autoritativa es `FloorPlan.validatePlan(...)`.
- Los huecos están anclados a un `wallId` y al mismo nivel que su pared; se
  validan placement derivado, encaje en la longitud, marco de ventana,
  `DoorConfig` de puerta y conflictos de solape/contigüidad (`OpeningValidation`,
  tolerancia `JOIN_BOUNDARY_MATCH_MM = 1e-4 mm`); `splitWall`/`reverseWall` y las
  anclas de cota migran de forma determinista. Este es el precedente real del
  contrato de componentes con anfitrión de v1.2, pero todavía **no** existe motor
  de componentes ni operaciones BIM autorizadas.
- Todas las coordenadas son 2D (`Point2D(x, y)`). El modelo 3D futuro solo está
  apuntado por `levelId`, `elevationMm`, `heightMm` de nivel, `WallElement.heightMm`
  y `WallOpeningElement.heightMm`.

#### Derivaciones 2D y JTS

- `WallJoinGeometry`/`WallJoinResolver` implementan RAW_UNION en planta con
  perfiles, ingletes L, núcleos multi-pared y overlays JTS internos.
- `WallCutGeometry`/`WallCutResolver` recortan huecos sobre la unión en 2D y
  producen frontera visible, diagnósticos y fallback; `WallCutCache` y
  `WallJoinCache` cachean por revisión + ámbito.
- `JtsOverlayAdapter` usa `OverlayNG`/`OverlayNGRobust`, reducción de precisión y
  validación; no expone tipos JTS fuera del paquete.
- `WallCutGeometry`/`WallJoinGeometry` operan exclusivamente con
  `Point2D`/polígonos 2D.

#### Transacciones, historial y concurrencia

- `GeometryModel.beginTransaction()` copia los cuatro mapas completos
  (`elements`, `levels`, `layers`, `materials`) y captura la revisión.
- `TransactionCandidate` trabaja sobre snapshots propios, valida con
  `FloorPlan.validatePlan` y publica bajo el bloqueo del modelo con
  optimistic locking.
- `EditRecorder.execute` (en `EditorUseCases.kt`) captura **snapshots completos
  antes y después** de elementos, niveles, capas y materiales para calcular el
  delta; `EditHistory` guarda deltas `before/after` y aplica Undo/Redo como
  transacción validada. Es correcto, pero O(tamaño del modelo) por edición.
- `EditorViewModel.refresh()` recalcula en la llamada de edición el snapshot
  visible del nivel activo, la unión RAW_UNION, el recorte y el aviso de cotas;
  después programa autosave con el snapshot completo y catálogos.

#### Presentación y UI

- `EditorViewModel` (4.404 líneas) contiene 90 ramas de `EditorIntent`, decenas
  de casos de uso instanciados y mezcla sesión, proyecto, persistencia, gestos,
  derivación y estado de UI.
- `EditorUiState` declara 86 campos `val` (conteo estático v1.3; la cifra 74 de
  v1.2 era un conteo parcial), muchos específicos de 2D (borradores, arrastres,
  previsualizaciones, paneles).
- `EditorScreen` (5.339 líneas) dibuja directamente el plano en un `Canvas` de
  Compose con funciones de dibujo (`drawWalls`, `drawDimensions`, etc.) que leen
  `state.planSnapshot` y tipos 2D; `Viewport` es una transformación ortográfica
  2D.
- Hay piezas puras y reutilizables: catálogo de navegación
  (`EditorNavigationModel.kt`), políticas de interacción/panel/hoja de
  propiedades, `GraphicStyleResolver`, tokens de estilo, accesibilidad, teclado
  y textos i18n en `strings.xml` (636 recursos `<string>`).
- `Selection` es un `sealed interface` con variantes por tipo de elemento 2D
  (`Vertex`, `Wall`, `Opening`, `Room`, `Circle`, `Segment`, `Rectangle`,
  `Dimension`, `Multiple`).
- 29 usos de `is WallElement` y 48 archivos que referencian `GeometryElement`
  en producción: añadir nuevas entidades obliga a revisar múltiples despachos
  exhaustivos (`HitTester`, `ElementStylePolicy`, `CadTransformPlan`,
  `PlanDtoMapper`, UI…).

#### Persistencia y ciclo de proyecto

- `PlanPersistence`/`PlanCodec` implementan JSON estricto propio
  (`format="laserplan-plan"`), `CURRENT_SCHEMA_VERSION = 5`, migraciones
  encadenadas v1→v2→v3→v4→v5, rechazo de campos desconocidos, truncado,
  corrupción y versión futura. Los DTOs son independientes del dominio. Este
  formato pertenece exclusivamente al editor/modelo 2D legado; con D3 aprobada
  no es el formato del modelo BIM ni se migra dentro de la carga nativa.
- Se persisten: metadatos, niveles, capas, materiales y elementos
  (`vertices`, `walls`, `openings`, `rooms` con `outline`, `circles`,
  `rectangles`, `points`, `segments`, `dimensions`).
- En `:app/project`: `AtomicFileStorage` (temporal + `fsync` + `ATOMIC_MOVE`),
  `ProjectRepository` (principal, copia, autosave; round-trip antes de escribir),
  `ProjectLibrary` (subdirectorios `p-<sha256>` y `legacy`), planificador FIFO en
  hilo de fondo + `Handler` principal y `ProjectWriteGuard`.
- No hay bibliotecas de componentes, ni soporte 3D, ni índices espaciales.

### 2.3 Deuda técnica y limitaciones que condicionan BIM

1. **Verdad 2D, no espacial.** Todo es `Point2D` + nivel + alturas sueltas. No
   existe posición Z, plano de trabajo 3D, orientación vertical, extrusión,
   secciones ni volumen.
2. **Huecos sin posición vertical.** `WallOpeningElement` tiene `heightMm` pero
   no alféizar/base vertical. Un modelo 3D no puede representar ventanas sin
   altura de antepecho; inventar un valor por defecto violaría la regla de no
   modificar silenciosamente medidas.
3. **Paredes sin restricciones verticales.** Solo `heightMm`; no hay base
   desplazada, altura ligada a nivel superior, unión con forjado/cubierta ni
   resolución de encuentros con alturas distintas.
4. **Aislamiento estricto por nivel.** Cada elemento pertenece a un nivel y la
   topología se valida por nivel. Es correcto para planta, pero pilares,
   escaleras, cubiertas y componentes pueden cruzar niveles y necesitan
   relaciones explícitas sin fusionar topología planar.
5. **Derivados almacenados en el dominio y/o persistidos.** `axis`,
   `placement` y `RoomElement.outline` (`RoomDto.outline`) duplican información
   derivable y aumentan el riesgo de inconsistencia y el coste de migración.
6. **Operaciones monolíticas y acoplamiento de tipos.** `FloorPlan` concentra
   1.607 líneas de operaciones 2D; `EditorViewModel`/`EditorScreen` concentran
   toda la edición/render 2D; `Selection` y los despachos exhaustivos obligan a
   tocar muchas capas por cada entidad nueva.
7. **Escalabilidad de transacciones y derivación.** Copia completa de mapas por
   transacción, `EditRecorder` con 8 snapshots por edición, recálculo síncrono
   de unión+recorte+listados en cada refresh y autosave de documento completo.
   Con modelos BIM grandes y vistas 2D/3D simultáneas será insostenible.
8. **Sin índice espacial.** `HitTester` recorre linealmente `elements.values` y
   `SnapEngine` filtra candidatos por recorrido; no hay BVH/rejilla/indexación
   para picking, snapping ni culling 3D.
9. **Render 2D acoplado.** No existe una escena/lista de dibujo derivada
   independiente del modelo ni una frontera de render 3D; `Viewport` es solo
   ortográfico 2D.
10. **Persistencia acoplada al esquema 2D.** Aunque los DTOs están separados del
    dominio, el documento, sus migraciones y los mapeadores son específicos de
    las entidades 2D actuales; no hay sitio para definiciones paramétricas,
    relaciones espaciales ni catálogos de componentes.
11. **Cobertura de formas 2D limitada.** Puntos, segmentos, rectángulos y
    círculos; no hay arcos, polilíneas, elipses ni curvas generales (algunas
    declaradas `PLANNED`). No es bloqueante para BIM v1, pero condiciona
    componentes y perfiles.
12. **Rendimiento Android sin evidencia real.** F5.4 está aplazada y no hay
    medición de frame time/jank en dispositivo; cualquier vista 3D/interactiva
    exigirá presupuestos y medición real (no bastan benchmarks JVM).
13. **Acoplamiento a versiones muy recientes del toolchain** (AGP 9.4.1,
    Kotlin 2.5.0, Compose BOM 2026.12.00, compileSdk 37.2) y ausencia de NDK:
    la integración de Filament (motor aprobado) exigirá verificar compatibilidad,
    licencia/avisos, tamaño, R8/16 KB y CI antes de tocar Gradle; cualquier
    kernel nativo (OCCT/Manifold) queda fuera del alcance aprobado de D11 para
    v1 y requeriría ADR, spike y aprobación de dependencia/módulo.
14. **Riesgo de deriva documental:** en v1.7/v1.8 los documentos de
    continuidad se mantienen alineados con `HEAD`/remoto/CI recientes, pero la
    evidencia
    histórica muestra que el cierre de una fase puede adelantarse o retrasarse
    respecto a la documentación si no se verifica cada vez.
15. **No hay capas compuestas de material** (un único `materialId` por pared o
    hueco), clasificación/IFC ni modelo de instalaciones; BIM v1 debe declarar
    límites explícitos para no convertirse en un BIM completo prematuro.

### 2.4 Qué sigue teniendo valor

- La **disciplina de dominio**: identidades estables, mm, tolerancias
  centralizadas, validación completa antes de publicar, transacciones atómicas,
  Undo/Redo por deltas, rechazo de estados inválidos, errores con detalle y
  fallback determinista con diagnóstico.
- Los **algoritmos 2D** de topología de muros, recorrido de caras, habitaciones,
  RAW_UNION/recorte en planta, snapping, hit-testing, transformaciones y
  recorte/alargado/desfase: siguen siendo el núcleo de la vista/proyección 2D.
- La **acotación asociativa sin valor almacenado** y sus estados
  `OK`/`ORPHANED`/`INVALID`.
- Los **catálogos** de niveles/capas/materiales y su política de
  visibilidad/bloqueo.
- La **persistencia robusta como patrón reutilizable**: códec estricto propio,
  DTOs separados, round-trip, validación *fail-closed*, escritura atómica,
  biblioteca de proyectos, autosave/recuperación, backups y write guard; con D3
  aprobada, el formato BIM nativo se construye desde cero sin cadena de
  migración legacy.
- Las **cachés por revisión + ámbito** con invalidación determinista y fallback
  diagnóstico.
- La **UI Compose/M3** con catálogo honesto `AVAILABLE`/`PLANNED`, i18n,
  accesibilidad, tokens de estilo, hojas de propiedades y navegación en tres
  niveles (categoría → herramienta → modalidad).

---

## 3. Matriz de reutilizar, evolucionar o sustituir

> La decisión se toma por valor arquitectónico, no por inercia. «Sustituir» no
> significa tirar el conocimiento: los algoritmos pueden portarse si superan las
> pruebas de paridad.

| Componente actual | Decisión | Justificación | Destino / riesgo |
|---|---|---|---|
| `:geometry` como módulo JVM puro sin Android | **Reutilizar** | Frontera correcta para motor geométrico, pruebas JVM y reutilización futura | Mantener; añadir paquetes BIM dentro del módulo |
| Encapsulación JTS en `JtsOverlayAdapter` | **Reutilizar** | Evita filtrar dependencia y permite sustituir el adaptador; pruebas y fallback ya probados | Mantener como detalle interno del kernel de proyección 2D; **no** usarlo como kernel 3D |
| `GeometryTolerances` y cultura de tolerancias | **Reutilizar/ampliar** | Precisión centralizada y explícita; imprescindible en 3D | Añadir tolerancias espaciales; separar de `InteractionTolerances` |
| `GeometryId`/`LevelId`/`LayerId`/`MaterialId` | **Reutilizar** | Identidad estable (`value class`); base para referencias y futura importación legacy independiente | Mantener valores/IDs; nuevos IDs solo donde falten |
| `FloorPlan.validatePlan` como idea de validación autoritativa | **Evolucionar** | La validación centralizada antes de commit es valiosa, pero el objeto `FloorPlan` es 2D | Sustituir por validadores por dominio + validación de proyecto espacial; portar reglas 2D y ampliar |
| `TransactionCandidate`/`GeometryModel` como fuente de verdad | **Sustituir** | Mapa plano 2D, copia total por transacción y bloqueo global no escalan a BIM ni a snapshots inmutables para 3D | Nuevo `SpatialModel`/`ProjectModel` inmutable con revisiones y change-sets; conservar optimistic locking conceptual |
| `EditHistory` (deltas before/after + Undo/Redo validado) | **Evolucionar** | Modelo de historial correcto; acoplado a `GeometryModel` y a deltas de 4 mapas | Generalizar delta a elementos espaciales, definiciones, anotaciones y borrador; capturar cambios desde transacción en vez de recorrer snapshots |
| `EditRecorder` con snapshots completos | **Sustituir** | O(N) por edición; inviable en modelos BIM medianos/grandes | El comando/transacción devuelve un `ChangeSet`; historial registra solo cambios |
| Operaciones de `FloorPlan` (createWall, split/reverse, moveVertex, createRoom, transform, trim/extend/offset) | **Evolucionar/portar** | Gran valor algorítmico y de reglas; acopladas a firmas 2D y al modelo antiguo | Extraer a operaciones puras sobre el nuevo modelo (nodos planares, niveles, anotaciones); pruebas de paridad |
| `TopologyEditor`, `TopologyValidation`, `PlanarFaceTraversal`, `RoomFaceFinder`, `PlanGeometry.edit`, `SnapEngine`, `AngularConstraint`, `HitTester`, `DimensionAnchorSnapper` | **Evolucionar/portar** | Algoritmos deterministas ya probados; útiles para vista/proyección 2D y snapping | Adaptar entradas a la proyección 2D del modelo espacial; añadir índice espacial y variantes 3D |
| `WallJoinGeometry`/`WallCutGeometry` y sus cachés | **Evolucionar** | Valiosos para la representación 2D de planta y para la frontera visible; no resuelven 3D | Mantener como kernel 2D de planta; derivar entrada desde el modelo espacial; ampliar a secciones/proyecciones |
| `OpeningSymbolResolver` (puertas/ventanas/pasos 2D) | **Evolucionar** | Símbolos 2D profesionales ya especificados y probados | Reutilizar en la vista 2D; añadir representación 3D del mismo hueco sin duplicar parámetros |
| `DimensionElement`, `DimensionResolver`, `DimensionPlanner` | **Evolucionar** | Contrato derivado sin valor almacenado y estados de orfandad son exactamente lo necesario | Sustituir anclas 2D por referencias semánticas espaciales; conservar `HORIZONTAL/VERTICAL/ALIGNED` como proyección 2D y añadir medidas 3D |
| Persistencia: `JsonLexer/Parser/Writer`, `PlanCodec` envelope, migraciones encadenadas, `PlanPersistence` | **Reutilizar patrones / sustituir documento BIM** | Códec estricto propio fiable, sin dependencias; integridad y rechazo de versiones ya probados, pero el formato legacy `laserplan-plan` v5 no pertenece al modelo BIM | Conservar utilidades estrictas y garantías como patrones; **nuevo formato BIM nativo** con DTOs propios, sin migración ni compatibilidad legacy y sin reutilizar DTOs 2D tal cual; nombre/identificador interno, esquema, integridad y escritura concretos son propuestas no aprobadas (§4.8) |
| `AtomicFileStorage`, `ProjectRepository`, `ProjectLibrary`, `ProjectTaskScheduler`, `ProjectWriteGuard` | **Reutilizar/evolucionar** | Garantías de atomicidad, backup, autosave, multiproyecto y cierre ordenado ya validadas; solo cambia el payload | Mantener patrones y garantías; adaptar tipos de modelo, catálogos, componentes, integridad y métricas de serialización al formato BIM nativo, sin mezclar almacenamiento legacy |
| `EditorViewModel` (4.404 líneas) | **Sustituir/rediseñar** | Mezcla sesión, UI, gestos, derivación, persistencia y 90 intents; añadir 3D lo convertiría en inmanejable | Nueva sesión de documento + estado de vista 2D/3D + comandos compartidos; conservar reglas de proyecto/autosave |
| `EditorUiState` (86 campos `val`) | **Sustituir** | Estado god ligado a 2D; difícil de mantener y testear | Estado de documento compartido + `PlanViewState` + `SpatialViewState` + estado de interacción por vista |
| `EditorScreen` (5.339 líneas) y funciones `draw*` | **Evolucionar con rediseño** | Los widgets/paneles/estilos y parte del dibujo 2D son valiosos; el acoplamiento al estado y al modelo 2D no | Extraer `PlanSceneBuilder` puro + `PlanCanvas`; nuevo `SpatialCanvas`/render 3D; paneles y props compartidos |
| `Viewport` ortográfico 2D | **Evolucionar** | Matemática simple y correcta para planta | Mantener para la vista 2D; nueva `Camera3D` y transformaciones de picking/proyección |
| `Selection` sealed por tipo 2D | **Sustituir** | Impide selección uniforme entre vistas y sub-elementos (caras/aristas) | `ElementSelection` por IDs + referencias semánticas opcionales; mapeo a resaltado en cada vista |
| `EditorNavigationModel` y catálogo honesto `AVAILABLE`/`PLANNED` | **Reutilizar/evolucionar** | Base declarativa y testeada; añadir conmutador de vista 2D/3D y herramientas 3D sin romper taxonomía | Mantener estructura de categorías; nuevas modalidades con `ToolTarget` espacial |
| Políticas puras de UI (`EditorPanelPolicy`, `EditorPropertySheetPolicy`, `GraphicStyleResolver`, `EditorDimensionRenderPolicy`, accesibilidad, teclado, i18n) | **Reutilizar/evolucionar** | Lógica pura y probada; muchas reglas aplican a 2D y propiedades compartidas | Ampliar con descriptores de propiedades de nuevas entidades y estilos 3D |
| Primitivas de dibujo 2D (`RectangleElement`, `CircleElement`, `SegmentElement`, `PointElement`, `FillStyle`) | **Reutilizar como documentación 2D (D6 aprobada)** | Siguen siendo útiles como elementos de dibujo/anotación en planta; no son elementos constructivos 3D | **D6 aprobada:** separación de elementos BIM, persistencia diferenciada y edición 2D, sin sólidos 3D, sin modificar topología y sin conversión automática a elementos BIM; detalles concretos de persistencia/estilos pendientes |
| Huecos con campos nullables (`frameDepthMm`, `doorConfig`) | **Evolucionar** | Reglas ya implementadas y probadas, pero el diseño de campos opcionales crece con cada tipo | Configuración tipada por tipo de hueco (`OpeningConfig` sellada) + posición vertical explícita; el `Opening` sigue siendo la fuente única de verdad de sus campos |
| Validación de hueco anfitrión (`OpeningValidation`, migración F3/F4 de huecos/anclas) | **Evolucionar** | Precedente probado de anclaje a muro, conflicto atómico y migración determinista | Extender las mismas reglas al contrato de anfitrión de componentes; el núcleo BIM valida y ejecuta; nunca un componente escribe topología |
| Componentes paramétricos declarativos | **Nuevo (propuesta)** | Necesario para biblioteca local, componentes inteligentes y relaciones asociativas sin scripts | Esquema declarativo con reglas de anfitrión y operaciones tipadas autorizadas; evaluación pura; sin acceso directo al modelo; ver D7 |
| Esquema v5 y `PlanDtoMapper` | **Sustituir** | Mapea solo entidades 2D y persiste `outline`; sin sitio para relaciones espaciales/componentes | Formato BIM nativo, DTOs nuevos, sin migración ni compatibilidad legacy, sin derivados; `componentDefinitions`, parámetros, relaciones y versiones validadas; detalles técnicos propuestos en §4.8 |
| `WallJoinCache`/`WallCutCache` como patrón | **Reutilizar** | Patrón de caché por revisión + ámbito con fallback | Extender a `DerivedCache` de escenas/sólidos/planos y geometría de componentes con clave revisión + definición/parámetros + contexto del anfitrión |

---

## 4. Arquitectura BIM v1 propuesta

### 4.1 Principios y alcance

1. **Un único modelo BIM espacial 3D (paramétrico, en milímetros) es la única
   fuente de verdad.** Su geometría reside en un núcleo independiente de Android
   (`:geometry` Kotlin/JVM puro, JTS encapsulado) con topología planar
   compartida; las **escenas y representaciones geométricas derivadas** que
   consumen las vistas 2D y 3D, los sólidos, las listas, las mediciones y la
   exportación son **derivaciones geométricas de solo lectura** de una revisión
   inmutable: no son fuente de verdad y no se persisten. Las **vistas 2D y 3D
   son editables** sobre el mismo modelo, pero solo mediante gestos/handles que
   emiten comandos comunes que se validan y aplican sobre el modelo BIM central;
   los cambios realizados en una vista se reflejan al **regenerar las vistas
   desde la nueva revisión**. No existe edición directa de las escenas ni
   sincronización directa entre vistas; las vistas nunca mutan su geometría
   derivada ni el modelo. El modelo 2D legado no es ni puede ser una segunda
   fuente de verdad del BIM.
2. **Se edita mediante comandos de modelo**, no escribiendo en la vista ni
   sincronizando vistas entre sí. Toda edición es atómica, validada y reversible;
   el mismo comando produce el mismo cambio semántico venga de la vista 2D, de
   la vista 3D, de propiedades, de un componente autorizado o de Undo/Redo.
3. **Coordenadas mundiales en milímetros** (`x` este, `y` norte, `z` arriba),
   sistema dextrógiro. Los niveles son planos de referencia Z con identidad
   estable. La UI puede mostrar mm/m²/m³, pero el modelo no cambia de unidad.
4. **No se persiste geometría derivada**: ni mallas, ni ejes, ni contornos, ni
   valores de cota, ni volúmenes. Se persisten parámetros, referencias e
   identidades.
5. **Paramétrico antes que malla**: los elementos constructivos se definen por
   parámetros y reglas constructivas; la malla/B-rep es una derivación para
   visualización, picking, medición y exportación.
6. **Los componentes de usuario no programan ni modifican directamente la
   topología o el modelo**. Se definen con un formato declarativo de datos,
   acotado, validado y versionado, y pueden ser **inteligentes** mediante
   **reglas declarativas de anfitrión** (detección y compatibilidad) y
   **operaciones BIM autorizadas de contrato tipado**. Un componente puede, por
   ejemplo, detectar un muro anfitrión, adaptarse a propiedades declaradas de
   ese anfitrión y **solicitar** al núcleo BIM la creación o actualización de un
   hueco real (`Opening`) con relaciones asociativas; la solicitud se valida y
   ejecuta siempre en el núcleo mediante transacciones atómicas, deterministas y
   reversibles. Son **prohibidos** los scripts arbitrarios, el código ejecutable
   y la manipulación directa de topología, geometría, IDs o modelo por el
   componente; el componente no recibe handles mutables ni acceso global al
   proyecto. La **composición jerárquica** de componentes (definiciones
   ensambladas con piezas/subdefiniciones) es una relación de agregación interna
   permitida y distinta de la relación de anfitrión; solo la instancia raíz
   puede tener anfitrión nativo y **ningún componente puede ser anfitrión de
   otro** (§4.5).
7. **Precisión explícita y fallback diagnosticado**: tolerancias centralizadas,
   operaciones deterministas, diagnóstico ante ambigüedad; nunca se inventan
   medidas ni se presenta un fallback como resultado correcto.
8. **Funciona sin conexión** (modificado el 2027-01-02, ver addendum): sin cuentas
   por ahora; bibliotecas locales embebidas en el proyecto cuando se usan.
9. **Anti-sobreingeniería**: sin BIM completo, sin cálculo estructural/térmico/
   MEP, sin 3D libre tipo malla sculpting, sin B-rep general en v1, sin nuevos
   módulos Gradle sin justificación.
10. **BIM de objetos paramétricos (principio esencial):** LaserPlan será
    principalmente un **BIM de objetos paramétricos**. Las futuras entidades
    constructivas (pilares, suelos, cubiertas, escaleras y otras) se diseñarán
    prioritariamente mediante **parámetros, restricciones y reglas
    declarativas**, evitando implementaciones rígidas e independientes. El
    núcleo BIM controla y valida todas las operaciones; **los objetos no
    modifican directamente la topología**. Las operaciones se expresan mediante
    contratos tipados, validación de dominio y transacciones atómicas sobre
    `:geometry`, con proyección/derivación 2D/3D y persistencia de parámetros,
    no de geometría derivada.

**Alcance BIM v1 aprobado en su alcance arquitectónico (D11 aprobada el 22/12/2026; contratos y detalles técnicos no definidos pendientes de validación y desarrollo por fases):**

- Incluye: modelo espacial de **muros verticales, huecos, espacios/habitaciones,
  losas/suelos, pilares, cubiertas parametrizadas y escaleras parametrizadas**,
  con límites geométricos precisos en §4.3, §4.4 y §8.11; **componentes
  declarativos conforme a D7** (biblioteca local, composición jerárquica en DAG
  de piezas derivadas, reglas declarativas de anfitrión, capacidades cerradas
  v1 y operaciones BIM autorizadas, incluida la solicitud de huecos reales y
  relaciones asociativas); vistas 2D y 3D del mismo modelo; edición
  bidireccional de parámetros soportados; cotas/documentación asociativas;
  listados y exportación desde el modelo; persistencia offline en formato BIM
  nativo desde cero, con identificación de formato/versión, guardado atómico,
  recuperación, backups e integridad.
- Excluye: B-rep general, booleanas 3D generales, edición libre de malla,
  muros inclinados o curvos (v1), instalaciones MEP, cálculo de ingeniería,
  interoperabilidad IFC/BIM (importación y exportación; fuera de D11, sujeta a
  decisión aparte), colaboración/nube, 3D en tiempo real con medición de FPS
  antes de fase específica, doble-hoja/corredera de puertas más allá de
  parámetros explícitos, scripting de usuario, ampliación librada de
  capacidades de componente fuera de la lista cerrada de operaciones
  autorizadas, y cualquier kernel nativo (OCCT/Manifold) o puerto abstracto de
  kernel de sólidos en v1.
- **Alcance arquitectónico e implementación gradual (D11 aprobada en su
  alcance arquitectónico; detalles pendientes):** el alcance anterior no se
  implementa de una sola vez ni crea fases nuevas: **BIM-3** cubre muros
  verticales, huecos y espacios con su
  derivación 3D; **BIM-5** cubre losas, pilares, cubiertas y escaleras
  paramétricas; **BIM-6** cubre los componentes declarativos conforme a D7.
  La numeración BIM-0…BIM-8 se conserva; **BIM-0** debe validar los encuentros
  3D (bandas Z, perfiles 2D activos, L/T/cruzados/oblicuos, bases y alturas
  distintas, `baseOffsetMm`, terminaciones y huecos próximos) y los límites
  geométricos/validez antes de implementar.

### 4.2 Subsistemas y responsabilidades

Se mantienen **dos módulos Gradle** (`:geometry` y `:app`) durante BIM v1. La
separación se hace por paquetes y contratos; no se crean módulos nuevos porque
el coste de configuración/CI no está justificado todavía. Si más adelante se
introduce un motor nativo (JNI/NDK) o un renderizador con ciclo de compilación
propio, se justificará un módulo adicional solo con medición de necesidad.

| Subsistema | Módulo/paquetes propuestos | Responsabilidad | No debe hacer |
|---|---|---|---|
| Modelo BIM | `:geometry/bim/model` | Entidades, IDs, catálogos, relaciones tipadas, invariantes, validación de dominio, comandos, **resolución y ejecución de operaciones BIM autorizadas para componentes**, change-sets | No dibujar, no persistir formatos concretos, no depender de Android |
| Topología planar | `:geometry/bim/plan` | Grafo de nodos planares por nivel, intersecciones/división, caras, habitaciones/espacios, uniones y recortes en planta | No exponer JTS; no almacenar derivados |
| Geometría espacial | `:geometry/bim/spatial` | Resolución de colocación/extensiones a mundo, generación de sólidos constructivos, secciones/proyecciones, mallas, BVH, picking/snapping 3D | No mutar el modelo; no usar render/Android |
| Componentes paramétricos | `:geometry/bim/parametric` | Esquema declarativo (parámetros, expresiones, receta geométrica, composición jerárquica en DAG de definiciones, reglas de anfitrión y capacidades/solicitudes tipadas autorizadas), evaluador puro seguro, detección/validación de compatibilidad de anfitrión, validación/límites/ciclos, versionado/hash, catálogo embebido | No ejecutar scripts arbitrarios; no mutar el modelo ni la topología; no aplicar operaciones por sí mismo; no acceder a E/S, red, proyecto global ni handles mutables |
| Documentación y medición | `:geometry/bim/documentation` | Anclas semánticas, cotas, mediciones, etiquetas, estados `OK/ORPHANED/INVALID`, listados | No almacenar valores derivados |
| Derivación y caché | `:geometry/bim/derive` | Orquestación de snapshots derivados, claves revisión+consulta, invalidación, diagnósticos/fallback | No publicar derivados de revisión obsoleta |
| Persistencia | `:geometry/bim/persistence` + `:app/project` | Formato BIM nativo desde cero con identificación/versión, validación, integridad, guardado atómico, recuperación, backups y biblioteca local; detalles técnicos concretos propuestos (§4.8) | No admitir migración ni compatibilidad legacy en la carga nativa; no serializar mallas/derivados; no depender de Android en `:geometry` |
| Aplicación/sesión | `:app/bim/session` | Documento activo, comandos comunes emitidos por 2D/3D/propiedades/componentes, selección, undo/redo, proyecto/autosave, estado de vistas, coordinación de concurrencia | No dibujar ni contener reglas geométricas |
| Vista 2D | `:app/bim/planview` | Controlador de gestos 2D, snapping/hit 2D, escena 2D, Canvas Compose, overlays de edición; los gestos emiten comandos comunes | No editar el modelo directamente ni mutar su escena derivada |
| Vista 3D y render | `:app/bim/spatialview` + `:app/bim/render` | Cámara, selección/picking 3D, gestos/handles (comandos comunes), `SpatialScene`, implementación de render tras interfaz | No leer estado mutable del modelo; no duplicar lógica geométrica; no mutar el modelo |
| Exportación/medición/BLE | `:app/bim/export`, `:app/bim/ble` | DXF/SVG/PDF desde vistas derivadas; puerto BLE desacoplado | No usar capturas de Canvas; no acoplar BLE a `:geometry` |

> **Frontera de autoridad:** `:geometry/bim/parametric` evalúa definiciones y
> produce consultas/solicitudes de datos; **solo** `:geometry/bim/model` (a través
> de comandos comunes y transacciones validadas) crea, modifica o elimina
> elementos del modelo, incluidos los `Opening` solicitados por componentes y sus
> relaciones asociativas. Las vistas 2D/3D consumen derivaciones y emiten
> comandos; nunca escriben en el modelo ni ejecutan operaciones de componente.
>
> **Nota de módulos:** si el kernel 3D se mantiene en Kotlin/JVM puro, todo el
> dominio y la geometría siguen en `:geometry` con pruebas JVM. El render 3D
> vive en `:app` porque depende de Android/GL. Solo si se incorpora un kernel
> nativo o el render crece hasta justificar aislamiento de build se propondrá un
> módulo nuevo con aprobación explícita.

### 4.3 Modelo BIM central y referencias espaciales

#### Representación del proyecto

Raíz `ProjectModel` (inmutable por revisión, con revisión monótona):

- **Metadatos** de proyecto (nombre, `projectId`, generación, timestamp).
- **Catálogos**: `levels`, `layers`, `materials`, `componentDefinitions`
  (definiciones embebidas usadas, incluidas las subdefiniciones de piezas de una
  definición ensamblada), más futuros catálogos justificados.
- **Elementos del modelo espacial** (`ModelElement`): nodos planares, muros,
  huecos, espacios, suelos, cubiertas, pilares, escaleras e instancias de
  componente.
- **Documentación** (`DocumentationItem`): cotas, mediciones, etiquetas.
- **Borrador 2D** (**D6 aprobada:** primitivas 2D de dibujo —punto, segmento,
  rectángulo, círculo— separadas semánticamente de los elementos BIM, con
  persistencia diferenciada, edición 2D, sin sólidos 3D, sin modificar
  topología y sin conversión automática a elementos BIM; el nombre/tipo/DTO
  concreto, p. ej. `DraftingItem`, y su esquema se listan como detalles técnicos
  pendientes en §8.6).
- **Relaciones** tipadas por campos/IDs: `Opening.hostWallId`,
  `Space.boundaryWallIds`, `ComponentInstance.definitionId`,
  `ComponentInstance.hostRelations` (`HostAttachment` o `HostOpeningBinding`),
  `ComponentDefinition.partSlots` (composición jerárquica declarativa en DAG),
  referencias de anclas, extensiones verticales a niveles. No se construye un
  framework genérico de grafos. El grafo de **anfitriones** de componentes es
  acíclico y en v1 solo referencia elementos nativos (nivel/superficie/muro y,
  para huecos, muro); **no** se admite un componente como anfitrión de otro ni
  cadenas componente→componente. La **composición jerárquica** de definiciones
  (piezas/subdefiniciones dentro de un ensamblaje) es un DAG acíclico
  independiente del grafo de anfitriones y no convierte a una pieza en
  anfitriona topológica (§4.5).

#### Coordenadas, niveles y extensión vertical

- Mundo: `Vec3(xMm, yMm, zMm)` con Z hacia arriba. Los niveles definen
  `elevationMm` (datum Z) y `heightMm` por defecto, conservando su semántica
  actual.
- Los elementos planares referencian un **nodo planar** (`PlanNode`: `x`, `y`,
  `levelId`), con `z = level.elevationMm` derivado. Esto conserva la topología
  de vértices compartidos y el trazado de caras que ya funciona.
- La **extensión vertical** es un parámetro explícito, no una coordenada
  duplicada:
  - Muro: `baseOffsetMm` (respecto a la elevación de su nivel) y `extent`
    (`ConnectedToLevel(levelId)` o `Unconnected(heightMm)`); por defecto:
    `baseOffset = 0`, `Unconnected(heightMm)` (una futura importación legacy
    independiente aplicará su propio mapeo explícito). Definiciones
    canónicas propuestas: `zBase = level.elevationMm + baseOffsetMm`;
    `Unconnected(heightMm)` → `zTop = zBase + heightMm`;
    `ConnectedToLevel(levelId)` → `zTop = levels[levelId].elevationMm`
    (datum del nivel superior referenciado). `baseOffsetMm` + `extent` son el
    **único origen de verdad** del rango Z del muro en mundo (`[zBase, zTop]`);
    la altura del nivel no se suma implícitamente si el muro declara
    `Unconnected`. Se valida `zTop > zBase` (y frente al nivel referenciado si
    está conectado); nunca se mantienen dos representaciones Z contradictorias.
  - Hueco: `offsetFromStartMm`, `widthMm`, `heightMm` y **posición vertical**
    (`sillHeightMm`; **D4 aprobada**). `sillHeightMm` es la distancia vertical
    desde la **base real del muro anfitrión** (`zBase = level.elevationMm +
    wall.baseOffsetMm`), **no** desde el datum del nivel; no se persiste la Z
    absoluta. El rango local del hueco es
    `[sillHeightMm, sillHeightMm + heightMm]` y el rango mundo derivado es
    `[zBase + sillHeightMm, zBase + sillHeightMm + heightMm]`. Cambiar
    `baseOffsetMm` del muro desplaza muro y huecos juntos sin reinterpretar
    `sillHeightMm` (conservación de la posición relativa); cualquier cambio de
    altura/extensión/nivel conectado del muro revalida el encaje vertical de
    todos sus huecos. El núcleo BIM valida límites y compatibilidad y, según el
    tipo de modificación, rechaza la operación o emite un diagnóstico, sin
    recortar/ajustar geometría en silencio. Puertas y pasos usan `Defined(0)`
    explícito; ventanas exigen alféizar explícito. Si la posición vertical es
    `UNSET` (datos antiguos sin valor, p. ej. ventana procedente de la futura
    importación legacy independiente o de datos de origen sin alféizar) se
    conserva la apertura y el símbolo 2D y no se inventa alféizar; `UNSET` no se
    admite en huecos nuevos. El tratamiento y la representación 3D de un hueco
    `UNSET`, así como el diagnóstico concreto (nombre propuesto
    `OPENING_VERTICAL_UNSET`), son detalles de implementación pendientes. Para
    `Defined`: finito, `sillHeightMm >= 0`, `heightMm > 0` y
    `sillHeightMm + heightMm <= zTop - zBase + epsilon` con tolerancia
    geométrica explícita (valor/constante propuestos, no aprobados); un
    incumplimiento se gestiona por el núcleo según el tipo de modificación
    (rechazo de la operación o diagnóstico; nombre propuesto
    `OPENING_VERTICAL_OUT_OF_WALL`, pendiente). Los huecos dejan
    de depender de un `levelId` independiente si pertenecen a un muro; el nivel
    se deriva del anfitrión para filtros 2D.
  - Espacio: extensión vertical propia (**D5 aprobada**). Se expresa con
    `LevelHeight` derivada de la altura del nivel (sin persistir una altura
    artificial) y, opcionalmente, `Unconnected(heightMm)` para declarar un valor
    propio. **Independencia vertical entre muros y espacios:** la extensión
    vertical del espacio es independiente de la de sus muros delimitadores; el
    espacio no hereda ni fuerza el rango vertical de los muros, y estos no se
    recortan, estiran ni desplazan para coincidir con el espacio. **Ausencia de
    ajustes geométricos automáticos y diagnósticos no bloqueantes:** las
    diferencias entre el rango vertical del espacio y sus muros delimitadores se
    señalan mediante diagnósticos derivados no bloqueantes, sin impedir la
    edición ni la existencia del espacio; el núcleo BIM no aplica ajustes
    geométricos automáticos y el usuario resuelve explícitamente. Un espacio
    puede ser deliberadamente más alto/más bajo que sus muros (doble altura,
    tabique bajo, cielo abierto). Los diagnósticos se recalculan como derivados
    al cambiar muros/nivel/extensión sin mutar el modelo. **Detalles técnicos
    pendientes (propuestas no aprobadas):** definición exacta del plano base y
    fórmulas derivadas (p. ej. `baseLevelId`, `zBaseSpace =
    levels[baseLevelId].elevationMm`, `LevelHeight` → `zTopSpace = zBaseSpace +
    levels[baseLevelId].heightMm`, `Unconnected(heightMm)` → `zTopSpace =
    zBaseSpace + heightMm`); identificadores, mensajes, tolerancia vertical
    (propuesta `VERTICAL_MATCH_MM = 1e-4 mm`) y agrupación de diagnósticos
    (propuestas `SPACE_VERTICAL_BASE_MISMATCH`, `SPACE_VERTICAL_TOP_MISMATCH`,
    `SPACE_BOUNDARY_WALLS_VERTICAL_CONFLICT`); casos concretos de invalidez
    dura (propuesta `SPACE_VERTICAL_EXTENT_DEGENERATE`); volumen/superficies y
    convenciones brutas/netas; futura referencia a forjado/cubierta; UI/listados
    y pruebas.
  - Suelo/losa, cubierta, pilar, escalera: nivel base + offset, espesor o
    extensión, perfil/sección y parámetros propios; las que cruzan niveles
    referencian `LevelId` por IDs, sin fusionar topología planar.
- Regla: **la topología planar sigue aislada por nivel** (válida para muros,
  huecos, habitaciones y caras), pero los elementos espaciales pueden
  **relacionarse** con varios niveles mediante referencias explícitas
  (`VerticalExtent`, `LevelSpan`). Esto satisface a la vez la invariante F6.2 y
  la necesidad BIM vertical.

#### Elementos propuestos (contrato de datos)

> **Principio de diseño (v1.6):** las nuevas entidades constructivas —incluidas
> las que absorben F6.6–F6.9 en BIM-5— se diseñarán prioritariamente como
> **objetos paramétricos** con parámetros, restricciones y reglas declarativas
> evaluadas por el núcleo BIM, evitando clases rígidas e independientes. Los
> contratos de esta tabla fijan la semántica mínima; su implementación debe
> expresar reglas/restricciones reutilizables, no lógica ad hoc por entidad.
> El núcleo valida y aplica toda operación; las entidades no mutan directamente
> la topología. El detalle de reglas/parámetros concretos de cada entidad se
> fijará en su fase (BIM-5/BIM-7) y sigue sujeto a los contratos y detalles
> técnicos pendientes de D3/D4/D5/D6/D10/D11 (D1–D11 están aprobadas en su
> alcance arquitectónico; D11 aprobada el 22/12/2026).

| Entidad | Parámetros canónicos (fuente de verdad) | Relaciones | Derivados (no persistidos) | Edición 2D / 3D |
|---|---|---|---|---|
| `PlanNode` | `x, y, levelId` | Usado por muros | Posición mundo `(x,y,zNivel)` | Mover en 2D; mover XY en 3D (handle) |
| `Wall` | `startNodeId, endNodeId, thicknessMm, baseOffsetMm, extent, materialId?, layerId, visible` | 2 `PlanNode`, nivel base, nivel superior opcional | Eje, caras, perfil unido/recortado, sólido, volumen, superficie | 2D: longitud/ángulo/grosor/mover; 3D: altura/extensión, base, mover XY; no muros inclinados v1 |
| `Opening` | `hostWallId, type, offsetFromStart, widthMm, heightMm, sillHeightMm (D4 aprobada: relativo a `zBase` del muro con `baseOffsetMm`, o `UNSET` para datos antiguos sin valor; puertas/pasos `Defined(0)`, ventanas con alféizar explícito), openingConfig` tipada (`DoorConfig` de F6.5.1.2 incluida como configuración de puerta de una hoja), `layerId`, `visible`, `materialId?`; fuente única de verdad de estos campos | 1 `Wall`; si fue solicitado por un componente, referencia derivada desde `ComponentInstance.hostRelations` (el `Opening` no duplica la identidad del componente). Para huecos propiedad de componente, capa/visibilidad se gobiernan desde la instancia y el núcleo mantiene sus campos coherentes en la misma transacción; la política efectiva F6.3 aplica también al anfitrión | `placement` 2D, `zBase+sill`/rango mundo, símbolo 2D, recorte 3D, marco/hoja | 2D: offset/ancho/alto/tipo/cara; 3D: alféizar/alto; configuración tipada; el componente ligado consume estos campos en solo lectura |
| `Space` | `name, number, boundaryWallIds (ciclo), baseLevelId, verticalExtent` | Muros del ciclo, nivel base | Contorno, área, perímetro, punto de etiqueta, volumen, diagnósticos verticales frente a muros | 2D: nombre/número/contorno por paredes; 3D: altura/extracción; no borra paredes. Sólido cerrado por extrusión vertical de contorno planar simple (sin islas/puentes) entre zBaseSpace y zTopSpace (D5, fórmulas concretas pendientes); sin booleanas 3D generales; volumen/superficies solo si el sólido es válido |
| `Slab` | `levelId, offsetMm, thicknessMm, boundaryRef` (espacio o polígono propio), `materialId?` | Nivel, espacio opcional | Polígono/área, sólido, volumen | 2D: contorno; 3D: espesor/offset. Losa horizontal paramétrica: prisma de espesor constante y finito > 0 entre offset y offset+espesor; contorno planar simple con huecos simples opcionales; sin booleanas 3D generales ni recorte/fusión con otros sólidos |
| `Roof` | `levelId, offsetMm, footprintRef, type, slope/pendiente, overhang, thickness, materialId?` | Nivel, contorno/espacio | Proyección 2D, sólido, superficies | 2D: contorno/pendiente; 3D: parámetros. Cubierta paramétrica v1 limitada a plana o inclinada de un único faldón sobre contorno simple, con pendiente, alero y espesor constantes; sin cubiertas curvas, múltiples faldones con encuentros complejos, huecos de cubierta ni booleanas 3D generales (parámetros/validaciones exactos pendientes) |
| `Column` | `positionRef` (nodo/punto), `section (rect/circle), rotation, baseLevelId, extent, materialId?` | Nivel(s) | Sección 2D, sólido, volumen | 2D/3D: posición, sección, rotación, extensión. Pilar vertical paramétrico: prisma recto de sección rectangular o circular constante entre base y extremo; sin secciones compuestas/irregulares ni booleanas 3D generales |
| `Stair` | `baseLevelId, topLevelId, width, tread/riser/landing/giro, positionRef` | 2 niveles, forjado/hueco opcional | Peldaños derivados, símbolo 2D, sólido | 2D: parámetros/dirección; 3D: parámetros. Escalera paramétrica v1 como composición de peldaños y descanso prismáticos rectos con huella/contrahuella acotadas; sin peldaños compensados/curvos, caracol, curvas libres ni booleanas 3D generales; variantes de giro/descanso y validaciones dimensionales exactas pendientes de BIM-0/BIM-5 |
| `ComponentInstance` | `definitionId + version/contentHash, placement` (`FreePlacement` mundo o anclaje relativo al anfitrión), `parameterOverrides` (solo parámetros propios; los ligados al `Opening` se leen de él), `hostRelations` tipadas (`HostAttachment(role, hostId)` o `HostOpeningBinding(role, hostId, openingId)`; como máximo una relación de anfitrión en v1), `layerId`, `visible`; instancia raíz; las piezas de una definición ensamblada son derivadas y no se persisten como instancias hijas en v1 | Definición raíz embebida (cierre transitivo de subdefiniciones de piezas); anfitrión nativo (nivel/superficie/muro) y, si procede, `Opening` real solicitado; composición declarativa `partSlots` en definiciones (DAG), no relación de anfitrión | Transformación a mundo, valores efectivos ligados a propiedades del anfitrión/`Opening`, geometría 2D símbolo/proyección, malla/sólido, puertos, piezas derivadas, diagnósticos | 2D/3D: mover/girar, detectar y validar anfitrión, editar parámetros propios, solicitar/actualizar hueco por comando común; nunca muta topología directamente; piezas no editables como instancias independientes en v1 |
| `Dimension`/`Measurement` | `anchors (referencias semánticas), orientation/projection, offsetMm, tier, chainId, generated, visible, viewScope?` | Elementos/sub-elementos referenciados | Valor, líneas auxiliares, bounds | 2D: colocar/editar offset; 3D: mediciones asociativas (fase) |
| Primitivas de dibujo 2D | `kind, geometry 2D, layerId, visible, fill?` (campos concretos propuestos; **D6 aprobada**: persistencia diferenciada de elementos BIM) | Nivel/capa (detalles pendientes) | Dibujo 2D (sin sólidos 3D ni topología) | 2D únicamente; sin sólidos 3D, sin modificar topología y sin conversión automática a elementos BIM |

**Reglas de identidad y derivación:**

- Los IDs son estables y se conservan en el modelo, en el formato nativo y en
  cualquier futura importación legacy independiente. Ningún índice de lista,
  posición de malla o referencia topológica de kernel se persiste como identidad.
  En sólidos, caras y piezas derivadas, la identidad semántica se resuelve
  siempre mediante IDs BIM (elemento y rol), **nunca por índices de malla**.
- Validez geométrica aprobada en el alcance de D11 (detalles de validación y
  tolerancias pendientes): cuando corresponda, todo sólido
  derivado es cerrado y válido, sin degeneraciones ni autointersecciones no
  admitidas, con volumen finito y positivo; los fallbacks diagnósticos se marcan
  y no pueden usarse como geometría válida para mediciones ni cálculos. Los
  detalles concretos de validación y tolerancias quedan pendientes (§4.4,
  §8.11).
- Se persisten los objetos paramétricos, sus parámetros, las relaciones y las
  versiones (del formato y de objetos/definiciones que correspondan), conforme a
  D3. Los campos concretos (p. ej. `contentHash`, generación o secuencia de
  guardado) y su alcance de integridad son detalles técnicos propuestos no
  aprobados (§4.8.2).
- `axis`, `placement`, `outline`, áreas, perímetros, volúmenes, mallas,
  bounding boxes, resoluciones de cota, valores de parámetros derivados/ligados,
  snapshots de propiedades del anfitrión, solicitudes ya resueltas, diagnósticos
  derivados y listados **no se persisten**; se reconstruyen y validan al cargar
  desde los datos persistentes (§4.8).
- En documentación, la eliminación de un elemento deja referencias en estado
  diagnóstico (`ORPHANED`/`INVALID`), nunca valores inventados; las operaciones
  masivas (`split`, `reverse`, `move`, `delete`) migran anclas de forma
  determinista como ya hace F3/F4, generalizada a referencias 3D.
- En componentes, las relaciones de anfitrión y con huecos solicitados son
  invariantes de modelo: un comando que las dejaría colgantes se rechaza
  atómicamente (§4.5) y la carga rechaza referencias rotas; nunca se reasigna un
  componente o hueco a un anfitrión ajeno por aproximación.
- El modelo conserva `layerId`/`visible`/`locked` con la misma política
  efectiva de F6.3: capas ocultas fuera de render/hit/snap/sólidos; capas
  bloqueadas no editables; carga/sustitución atómica respeta bloqueos. En
  componentes, la visibilidad/bloqueo del anfitrión se propaga de forma efectiva
  al componente y a su hueco asociado (§4.5).

#### Transacciones, validación y comandos

- El modelo se publica como **snapshot inmutable + revisión**. Un único escritor
  (hilo de sesión) aplica comandos; los lectores/derivadores usan snapshots.
- Un comando devuelve `Success(ChangeSet)` o `Failure(diagnóstico)`; el
  `ChangeSet` contiene altas/bajas/modificaciones por ID y se valida contra el
  snapshot base antes de publicar. La publicación es atómica y solo si la
  revisión base sigue vigente (optimistic locking).
- Las **operaciones solicitadas por componentes** se resuelven y aplican dentro
  de la misma transacción/`ChangeSet` que la creación o modificación del
  componente: detección/validación de anfitrión, alta/actualización del `Opening`
  real, relación asociativa y cambios derivables forman una sola unidad atómica.
  Si cualquier comprobación falla no se publica nada ni se incrementa la revisión
  observable por el commit.
- El **Undo/Redo** guarda `ChangeSet before/after` semántico (elementos,
  catálogos, definiciones, relaciones, documentación) y aplica la misma
  validación; ya no se recorren mapas completos para calcular deltas. Deshacer la
  creación de un componente solicita revertir en una sola transacción el
  componente, su hueco real solicitado y su relación, conservando identidades
  estables al rehacer.
- Validadores: `validatePlanTopology(level)`, `validateVerticalRelations`
  (incluye `sillHeightMm` relativo a `zBase`, extensión del muro y diagnósticos
  verticales de espacios), `validateHosting` (incluye relaciones de anfitrión de
  componentes y coherencia con sus huecos), `validateComponentRequests`
  (capacidades, reglas de compatibilidad, composición DAG, límites, cierre
  transitivo y ausencia de ciclos), `validateDocumentation`, `validateCatalogs`,
  `validateProject` (compone todos). La carga aplica el validador completo,
  incluidas definiciones embebidas, cierre de piezas y relaciones; un error no
  deja estado parcial.

### 4.4 Motor geométrico, topología y operaciones volumétricas

#### Capa 2D/planar (reutiliza conocimiento actual)

- La proyección 2D de un nivel se construye desde el snapshot espacial:
  nodos/muros del nivel, huecos sobre sus muros, espacios, primitivas 2D,
  cotas. La planta puede ser «completa» (como hoy) o con plano de corte
  configurable como ajuste de vista (no como verdad del modelo).
- Sobre esa proyección se ejecutan los algoritmos ya probados de:
  intersecciones/división, caras y habitaciones, RAW_UNION/inglete, recorte de
  huecos, símbolos de hueco, snapping/hit-testing 2D, transformaciones y
  recorte/alargado/desfase.
- JTS sigue siendo un detalle encapsulado de este kernel 2D. Un fallo de overlay
  devuelve diagnóstico + fallback determinista, igual que hoy; el fallback se
  distingue visualmente.

#### Capa 3D/espacial (nueva, constructiva, determinista y propia)

Para BIM v1 **no se usa** un kernel B-rep general ni dependencias nativas: la
geometría 3D es constructiva propia en Kotlin/JVM (`:geometry` puro), con
cálculo en `Double` en milímetros, tolerancias centralizadas en
`GeometryTolerances`, orden determinista por ID y JTS encapsulado solo para la
capa 2D. Quedan fuera de D11/BIM v1: B-rep general, booleanas 3D generales,
malla libre, interoperabilidad IFC y un `SolidKernel` abstracto o puerto de
kernel de sólidos sin consumidor real (D11 aprobada en su alcance
arquitectónico; contratos y detalles pendientes).

**Validez geométrica e identidad:** cuando corresponda, los sólidos derivados
son cerrados y válidos, sin degeneraciones ni autointersecciones no admitidas,
con volumen finito y positivo. La identidad semántica de sólidos, caras y
piezas derivadas se resuelve siempre por IDs BIM (elemento y rol), **nunca por
índices de malla**. Un fallback diagnóstico se marca en UI y no puede usarse
como geometría válida para mediciones ni cálculos (volúmenes, superficies,
listados); los detalles concretos de validación y tolerancias quedan pendientes
de validación en BIM-0.

Los elementos arquitectónicos de v1 tienen geometría derivable de forma
constructiva con límites acotados:

- **Muro:** perfil 2D de planta (según unión/claims de pared) extruido entre su
  base y su extremo superior. Los huecos rectangulares se resuelven
  **particionando** el prisma por bandas horizontales/verticales (izquierda,
  derecha, dorso, jamba superior), sin booleanas 3D generales. El marco/hoja se
  deriva de los parámetros del hueco.
  - **Política v1 de encuentros 3D (bandas Z y perfiles 2D activos):** el rango
    Z del conjunto de muros que comparten un vértice se divide en bandas por los
    valores ordenados de bases y extremos superiores, incluyendo `baseOffsetMm`.
    En cada banda se aplican los claims 2D de RAW_UNION **solo de los perfiles
    2D activos** (muros activos en esa banda) y se extruyen las celdas disjuntas
    de la partición dentro de la banda; cada celda conserva su conjunto exacto
    de wallId contribuyentes, sin propietario semántico exclusivo. Fuera de una
    banda un muro usa su perfil propio completo. La política contempla encuentros **L, T, cruzados y
    oblicuos**, muros con **bases y alturas distintas**, `baseOffsetMm`,
    **terminaciones** (extremos libres) y **huecos próximos** a encuentros. El resultado es una partición de volumen sin solapes silenciosos y determinista. La procedencia de cada región derivada es **compartida**: conserva el conjunto exacto de todos los wallId que contribuyen a esa región, sin asignarle propietario exclusivo ni duplicar la geometría física. La atribución geométrica no determina el reparto administrativo de cantidades, que requiere una política de mediciones independiente. Contrato y aceptación: docs/BIM_0_GEOMETRY_CONTRACTS.md (G0.3). **BIM-0 debe validar
    estos casos** (numéricos y de estabilidad) antes de BIM-3: si una banda
    produce intersección ambigua, sliver o vacío no resoluble, o un hueco
    próximo queda en conflicto, se devuelve diagnóstico y fallback marcado,
    nunca una unión presentada como correcta. Tolerancias y política concreta
    de huecos próximos quedan pendientes de BIM-0.
  - Los huecos con `sill = UNSET` conservan su símbolo 2D. Su tratamiento y
    representación 3D concretos (p. ej. la propuesta de no recortar el hueco en
    3D y mostrar diagnóstico/fallback del muro hasta que el usuario defina el
    alféizar) son detalles pendientes de implementación y no forman parte
    aprobada de D4.
- **Espacio:** sólido cerrado por extrusión vertical de un contorno planar simple
  derivado de un ciclo/cara válida, entre `zBaseSpace` y `zTopSpace` según D5
  (fórmulas concretas pendientes); sin islas interiores ni puentes; sin
  booleanas 3D generales; los desajustes verticales frente a muros se
  diagnostican sin autoajuste y el volumen/superficies solo se derivan de un
  sólido válido.
- **Losa/suelo:** prisma horizontal de espesor constante, finito y positivo
  (`thicknessMm > 0`) entre `offsetMm` y su extremo superior, sobre contorno
  planar simple con huecos simples opcionales; sin losas inclinadas, sin
  booleanas 3D generales y sin recorte/fusión con muros, pilares u otros
  sólidos; volumen/superficies solo si el sólido es válido.
- **Pilar:** prisma recto vertical de sección rectangular o circular constante
  entre base y extremo (`VerticalExtent`/referencias de nivel); sin secciones
  compuestas, irregulares o curvas libres y sin booleanas 3D generales;
  dimensiones finitas positivas y volumen finito positivo.
- **Cubierta:** v1 limitada a cubierta plana o inclinada de un único faldón
  sobre contorno simple, con pendiente, alero y espesor constantes; sin
  cubiertas curvas, múltiples faldones con encuentros complejos, huecos de
  cubierta ni booleanas 3D generales. Parámetros y validaciones exactos
  pendientes de BIM-0/BIM-5.
- **Escalera:** composición paramétrica de peldaños y descanso prismáticos
  rectos derivada de elevaciones y parámetros; sin peldaños compensados/curvos,
  caracol ni curvas libres, y sin booleanas 3D generales; los sólidos por pieza
  son cerrados/válidos con volumen finito positivo. Variantes exactas de
  giro/descanso y validaciones dimensionales quedan pendientes de BIM-0/BIM-5.
- **Componentes:** geometría derivada por el evaluador paramétrico conforme a D7
  (receta constructiva acotada) a partir de la definición versionada, los
  parámetros propios, los valores ligados de solo lectura del anfitrión/
  `Opening` y las relaciones persistidas; el evaluador no muta el anfitrión ni
  crea huecos. Los huecos reales solicitados por componentes son `Opening`
  nativos y se recortan con las mismas reglas constructivas que los huecos
  manuales. Si una receta requiere operaciones fuera del subconjunto
  constructivo acotado, se rechaza con diagnóstico; no hay booleanas 3D
  generales ni puerto de kernel en v1.

**Tolerancias, precisión y robustez:**

- Todas las tolerancias geométricas en `GeometryTolerances` (mm), incluyendo
  las nuevas tolerancias espaciales propuestas (coplanariedad, espesor mínimo,
  ángulo mínimo, área/volumen sliver, deflexión de teselado), cuyos valores
  concretos quedan pendientes de validación en BIM-0. Las de interacción siguen
  en `:app` (`InteractionTolerances`).
- Operaciones deterministas en orden por ID; sin depender del orden de mapas;
  cálculo geométrico en `Double` en mm.
- Validez y diagnósticos: cada sólido derivado se valida antes de publicarse
  (cerrado, sin degeneraciones ni autointersecciones no admitidas, volumen
  finito y positivo cuando corresponda); si una derivación 3D falla, se devuelve
  diagnóstico y geometría de referencia determinista (p. ej. prisma sin
  recorte) marcada como fallback, distinguida visualmente y nunca presentada
  como resultado correcto ni usada como geometría válida para mediciones o
  cálculos.
- **Coordenadas grandes y float:** el cálculo geométrico se hace en `Double` en
  mm; el render 3D usa precisión relativa a la escena (origen local) para evitar
  jitter de float en coordenadas grandes. Debe probarse en dispositivo.

**Índice espacial, picking y snapping:**

- Se construye por revisión un índice (AABB/BVH o rejilla jerárquica) sobre
  sólidos/proxies derivados, en `:geometry` puro. Se usa para culling, ray-cast
  3D, snapping 3D y vistas 2D más allá de la rejilla.
- El picking/snapping 3D es **determinista y testeable en JVM** (rayo contra
  sólidos/proxies, prioridad por tipo y distancia); GPU color-picking puede ser
  solo acelerador opcional, nunca la única fuente de verdad.
- Las operaciones 3D de edición trabajan sobre **parámetros/handles** (altura,
  alféizar, base, desplazamiento XY, rotación, parámetros de componente), no
  sobre vértices de malla derivada. La identidad de selección y anclas es por
  ID BIM, nunca por índice de malla.

**Sin kernel de sólidos abstracto ni dependencias nativas en v1:**

- El alcance aprobado de D11 no define un `SolidKernel` abstracto ni un puerto
  de kernel de sólidos sin consumidor real: la geometría v1 es constructiva
  propia en Kotlin/JVM.
- No se integran OCCT, Manifold ni dependencias nativas en v1. Una necesidad
  futura fuera del subconjunto constructivo (B-rep general, booleanas 3D
  generales, malla libre) exigiría ADR/decisión posterior, consumidor real,
  spike, verificación de licencia/NDK/R8/tamaño y aprobación de
  dependencia/módulo conforme a D8/D9. La interoperabilidad IFC queda fuera de
  D11 y requiere decisión aparte.

### 4.5 Motor paramétrico, componentes inteligentes y operaciones BIM autorizadas

**Separación de autoridad:**

> **Principio de objetos paramétricos (v1.6):** los elementos arquitectónicos
> nativos y las futuras entidades constructivas se diseñan prioritariamente con
> parámetros, restricciones y reglas declarativas evaluadas por el núcleo BIM,
> no con comportamientos rígidos independientes. Las reglas se declaran como
> datos/contratos tipados, se validan de forma atómica y las entidades no
> modifican directamente la topología; el núcleo ordena y aplica las
> operaciones. Las entidades constructivas nuevas absorbidas de F6.6–F6.9
> (BIM-5) deberán seguir este principio.

1. **Elementos arquitectónicos nativos** (muros, huecos, suelos, cubiertas,
   pilares, escaleras, espacios): contratos fijos y validados por el dominio. El
   motor genérico no se usa para implementarlos ni para permitir que un usuario
   redefina su comportamiento topológico.
2. **Componentes de usuario** (mobiliario, equipamiento, símbolos, piezas
   repetibles y componentes arquitectónicos como puertas/ventanas parametrizadas):
   definiciones declarativas de biblioteca local, instanciables libres o con
   **relación de anfitrión**. Pueden ser **inteligentes** de forma acotada:
   declaran reglas de anfitrión y capacidades autorizadas, y **solicitan**
   operaciones BIM tipadas al núcleo. No ejecutan código ni escriben directamente
   el modelo, la geometría o la topología; la autoridad de mutación es el núcleo
   BIM mediante comandos comunes, validación y transacciones atómicas.
3. **El componente propone; el núcleo dispone.** Expresiones, detección de
   anfitrión, comprobaciones de compatibilidad, parámetros derivados, receta
   geométrica y solicitudes de operación son datos interpretados por un evaluador
   puro. Los IDs definitivos, los cambios y la publicación de la nueva revisión
   los produce exclusivamente el núcleo BIM. Un componente nunca recibe handles
   mutables, referencias a mapas internos ni acceso global al proyecto.

**Elementos BIM nativos frente a componentes y piezas derivadas (precisión D7):**
los muros (`Wall`) y huecos (`Opening`) son **elementos BIM nativos** con
contrato fijo y fuente única de sus campos canónicos. Un **componente
paramétrico** (p. ej. puerta o ventana inteligente) es una definición/instancia
declarativa separada; cuando solicita un hueco, el `Opening` nativo real asociado
(`HostOpeningBinding`) sigue siendo el único hueco y la fuente única de sus
campos. Las **piezas derivadas** de una definición ensamblada (p. ej. marcos,
hojas y herrajes/manillas) son geometría/semántica derivada de la instancia raíz
en v1: no son elementos BIM nativos, no se persisten como entidades hijas ni
copias y no duplican el `Wall` ni el `Opening` ni sus campos canónicos. El
componente y sus piezas consumen anfitrión/`Opening` en solo lectura y derivan su
representación sin crear entidades ni geometría paralelas persistidas; evitar la
duplicidad de entidades o geometría es una invariante de D7.

**Esquema declarativo propuesto (`laserplan-component` v1, solo datos):**

- Metadatos: `id`, `version`, `contentHash`, nombre, categoría, descripción,
  unidades.
- **Parámetros**: tipo (`longitud`, `ángulo`, `número`, `booleano`, `opción`,
  `material`), origen (`LOCAL`, ligado a propiedad declarada del anfitrión o
  ligado a un campo canónico del `Opening`, p. ej. `opening.widthMm`), valor por
  defecto, mín/máx/paso, etiqueta i18n. Los parámetros `LOCAL` son propios del
  componente y pueden sobrescribirse por instancia en `parameterOverrides`; los
  ligados/derivados son **solo lectura**, no se persisten como override y se
  recalculan desde el anfitrión/`Opening` canónico. Un parámetro ligado al
  `Opening` no puede alimentar la solicitud inicial de creación de ese `Opening`
  (evita una dependencia circular); los campos iniciales del hueco se aportan en
  el comando de creación y a partir de entonces solo se leen del `Opening`.
- **Composición jerárquica (`partSlots`, opcional):** una definición puede ser
  un ensamblaje declarativo con una lista acotada y ordenada de piezas
  (`PartSlot`): `role` estable, referencia a otra definición
  (`definitionId`, `version`, `contentHash`), `localPlacement` rígido relativo
  al padre y `parameterBindings` que enlazan parámetros de la pieza a parámetros
  o derivados del padre (y, si el ensamblaje es raíz, a valores derivados del
  anfitrión que la raíz calcule). Las piezas son **geometría/semántica derivada**
  de la instancia raíz en v1: no reciben `GeometryId` persistido, no se
  persisten como instancias hijas ni tienen relación de anfitrión propia.
  **Diferencia clave:** composición es una relación de agregación interna
  (ensamblaje→pieza); anfitrión es una relación externa de colocación/solicitud
  sobre un elemento nativo. Un componente nunca es anfitrión de otro; una pieza
  tampoco puede declarar `hostRules` ni capacidades `HOST_ATTACH`/`HOST_OPENING`
  (solo la definición raíz puede hacerlo; si una definición con capacidades de
  anfitrión se referencia como pieza, la definición es inválida). El grafo de
  referencias de definiciones (`partSlots`) es un **DAG acíclico**: se rechazan
  autorreferencias y ciclos directos/indirectos, así como superar los límites
  propuestos de profundidad/ancho. Los valores concretos propuestos (p. ej.
  profundidad máxima 4, 32 slots por definición, 128 piezas derivadas por
  instancia) son límites configurables pendientes de validación en BIM-0/BIM-6,
  no límites definitivos ni decisiones aprobadas. Las subdefiniciones pueden compartirse entre
  raíces; su evaluación es recursiva y determinista, sin recursión de datos en
  ciclo. Cada definición fija su `contentHash` incluyendo sus referencias
  directas; modificar una pieza crea nueva versión/hash de la pieza y **no**
  altera el ensamblaje existente: requiere crear nueva versión del ensamblaje
  que la referencie. El proyecto embebe el **cierre transitivo** de
  definiciones usadas por cada raíz y valida presencia/hashes/DAG/límites en
  carga (*fail-closed*). En v1 la jerarquía no es editable pieza a pieza ni
  seleccionable como instancia independiente; sus roles pueden usarse en
  selección/anclas semánticas derivadas. Evolución futura posible (fuera de v1):
  instancias hijas persistidas con ID/`parentInstanceId` (árbol, no grafo) para
  edición independiente, con migración de esquema, reglas de ciclo de vida,
  Undo/Redo e hit-test propios y nueva revisión de D7.
- **Derivados**: expresiones con un lenguaje seguro y acotado (AST propio):
  literales, parámetros propios, selectores de solo lectura declarados
  (`host.thicknessMm`, `host.lengthMm`, `host.heightMm`, propiedades de nivel o
  campos del `Opening` ligado, p. ej. `opening.widthMm`, `opening.heightMm`,
  `opening.config`), `+ - * /`, funciones whitelisted (`min`, `max`, `abs`,
  `sqrt`, trigonometría) y comprobación de unidades. Sin variables globales,
  bucles, recursión, E/S, red, reflexión ni acceso a otros elementos no
  declarados.
- **Reglas de anfitrión (`hostRules`, opcional):**
  - `allowedHostKinds`: tipos nativos admitidos (`WALL` para solicitud de hueco
    y anclaje a muro; `LEVEL`, `SLAB` o `ROOF` para anclaje geométrico simple;
    **nunca** otro `ComponentInstance` en v1). El anfitrión es siempre un
    elemento nativo del modelo; la composición jerárquica de piezas dentro de una
    definición no constituye relación de anfitrión.
  - `hostSelection`: nivel obligatorio (mismo nivel para muro/hueco), tipo de
    anclaje (eje/cara/punto/región), tolerancia geométrica explícita y política
    determinista; el anfitrión debe existir y ser visible/desbloqueado según F6.3.
  - `compatibility`: predicados declarativos acotados sobre propiedades de solo
    lectura del anfitrión (p. ej. espesor entre mín/máx, longitud libre
    suficiente, altura compatible, nivel coincidente). Un predicado falso produce
    diagnóstico y rechazo; nunca se corrige silenciosamente.
  - `hostBoundDerived`: parámetros derivados de solo lectura calculados desde
    propiedades del anfitrión para la geometría propia del componente. No
    modifican campos canónicos del anfitrión ni del `Opening`.
- **Capacidades autorizadas (`capabilities`, lista cerrada en v1: únicamente `HOST_ATTACH` y `HOST_OPENING`):**
  - Solo pueden declararse en la **definición raíz** de una instancia; una
    definición referenciada desde `partSlots` debe ser pura (sin `hostRules` ni
    capacidades de anfitrión). Las piezas reciben únicamente parámetros enlazados
    por el ensamblaje; no tienen `hostContext`/`openingContext` propio ni emiten
    solicitudes de operación.
  - `HOST_ATTACH`: vincular la instancia raíz a un anfitrión nativo mediante
    anclaje relativo al anfitrión y leer las propiedades declaradas de solo
    lectura.
  - `HOST_OPENING`: solicitar la creación de **un** `Opening` nativo real en el
    muro anfitrión (v1: como máximo uno por instancia raíz; las actualizaciones
    de sus campos canónicos se realizan mediante los comandos comunes del hueco
    con revalidación de las reglas del componente) con parámetros de solicitud
    tipados (tipo, offset, ancho, alto, posición vertical relativa a `zBase`,
    `OpeningConfig`, cara de referencia y material/rol declarados).
    El núcleo valida el hueco con las mismas reglas que un hueco manual
    (`OpeningValidation`: límites de pared, solape/contigüidad, encaje vertical,
    marco, `DoorConfig`, capa bloqueada) y crea la relación
    `HostOpeningBinding`. El hueco solicitado es propiedad de la instancia a
    efectos de ciclo de vida: sus campos canónicos se editan por comandos comunes
    del hueco (revalidando el componente) y se elimina con `DeleteComponent`; no
    se elimina por separado mientras exista la relación.
  - Ninguna otra mutación está autorizada en v1: el componente **no** puede
    crear/eliminar/mover/redimensionar muros, nodos, espacios, niveles, capas,
    materiales ni otros elementos, ni abrir recortes arbitrarios, ni ejecutar
    comandos no declarados. La composición jerárquica de piezas es interna a la
    definición y no amplía estas capacidades. En v1 la lista cerrada se limita
    exactamente a `HOST_ATTACH` y `HOST_OPENING`; cualquier capacidad adicional o
    ampliación de la lista requiere nueva aprobación explícita, nueva revisión de
    D7 y evolución de esquema, y ninguna definición puede declararla por sí
    misma.
- **Receta geométrica**: primitivas y operaciones constructivas whitelisted en
  coordenadas locales: caja, prisma/extrusión de perfil 2D, cilindro, revolución,
  transformaciones rígidas, repetición/array y restas locales declaradas. Cada
  paso referencia parámetros derivados; sin código ejecutable.
- **Representación 2D**: símbolo/contorno/proyección declarada (primitivas 2D o
  regla de sección) para que la vista 2D sea coherente sin duplicar geometría.
- **Puertos**: puntos/ejes locales para snapping/alineación; no son conectores
  topológicos que modifiquen el modelo. La creación de un hueco no se hace por
  puerto, sino mediante la capacidad `HOST_OPENING` y el comando del núcleo.
- **Slots de material**: identificadores locales que mapean a materiales del
  proyecto.

**Contrato de puerta inteligente (ejemplo normativo propuesto):**

1. **Solicitud de colocación:** el usuario coloca una instancia de componente
   `puerta` desde 2D o 3D mediante el comando común `PlaceHostedComponent`, con
   `definitionId`/versión/`contentHash`, sobreescrituras de parámetros `LOCAL`,
   valores iniciales de los campos del hueco solicitado (offset, ancho, alto,
   configuración, etc., que se persisten solo en el `Opening`), posición/sonda de
   colocación y, opcionalmente, `hostWallId` explícito. La vista solo muestra una
   previsualización efímera con el resultado de las comprobaciones; no crea
   geometría ni persiste estado.
2. **Detección de anfitrión:** el núcleo ejecuta `HostResolver` puro en
   `:geometry` sobre el snapshot base. Si hay `hostWallId` explícito, ese muro
   debe existir, ser `Wall`, del mismo nivel, visible y desbloqueado. Si no, se
   busca por la sonda/gesto con la tolerancia explícita entre muros candidatos
   del nivel que cumplan tipo y reglas; se exige **candidato único** dentro de la
   tolerancia (empates o varios compatibles → fallo `HOST_AMBIGUOUS`) y nunca se
   elige por orden de mapa. Sin candidato → `HOST_NOT_FOUND`.
3. **Compatibilidad:** se evalúan `hostRules.compatibility` contra las
   propiedades de solo lectura del muro (p. ej. espesor y longitud libres). Un
   fallo devuelve `HOST_INCOMPATIBLE` con detalle; no se modifica el modelo.
4. **Resolución de la operación autorizada:** el evaluador calcula la solicitud
   tipada `HostOpeningRequest` a partir de los parámetros de la definición, los
   overrides `LOCAL`, las propiedades de solo lectura del muro y los valores
   iniciales del hueco aportados en el comando (p. ej. tipo `DOOR`, offset,
   ancho, alto, `verticalPlacement = Defined(0.0)` relativo a `zBase` para
   puerta, `DoorConfig` y cara de referencia). El
   componente no elige IDs ni escribe campos del `Opening`; los parámetros
   ligados al `Opening` no participan en esta solicitud (solo existen tras
   crearlo). El núcleo valida la solicitud como hueco real: dentro de la pared, sin
   solape/contigüidad con otros huecos (`<= 1e-4 mm`), ventana con marco
   explícito válido, puerta con `DoorConfig`, capa no bloqueada y compatibilidad
   con el componente; cualquier fallo (p. ej. `OPENING_CONFLICT`) rechaza el
   comando completo sin recolocar ni redimensionar automáticamente.
5. **Transacción atómica:** el comando se aplica en una única transacción y
   `ChangeSet`: alta de `ComponentInstance`, alta del `Opening` nativo con ID
   generado por el núcleo y `hostWallId` del muro resuelto, y alta de la relación
   `HostOpeningBinding(role, hostId, openingId)`. El hueco solicitado queda en el
   mismo nivel que su muro; sus campos de capa/visibilidad se inicializan y
   gobiernan desde el componente, el núcleo los mantiene coherentes en la misma
   transacción y la visibilidad/bloqueo efectivos aplican también la política
   F6.3 del anfitrión, sin estados contradictorios como fuente de verdad. Se
   ejecuta la validación completa del proyecto y el commit con optimistic
   locking; si algo falla no hay componente, hueco ni relación parciales.
   Undo/Redo registra un único comando reversible.
6. **Adaptación y asociatividad:** los campos canónicos del hueco (offset, ancho,
   alto, posición vertical, configuración) viven **solo** en el `Opening`. El
   componente los consume en solo lectura junto con propiedades del muro para
   derivar su geometría 2D/3D (hoja, marco, holguras). Si después el usuario
   edita el hueco o el muro mediante comandos comunes (también desde propiedades
   del componente, que emiten el comando de hueco), la geometría del componente se
   recalcula por revisión; si deja de cumplir las reglas del componente, el
   comando se rechaza atómicamente (no se modifica la medida en silencio). La
   asociación sobrevive a guardar/cargar porque se persisten definición
   versionada, overrides `LOCAL` y relaciones estables; nunca se persiste una
   copia del hueco ni de las propiedades del anfitrión.

**Adaptación sin sobrescritura silenciosa:**

- La adaptación al anfitrión se realiza con parámetros `hostBoundDerived` y
  selectores de solo lectura (p. ej. el marco de una puerta usa el espesor del
  muro para derivar su profundidad visual), o mediante campos declarados
  derivados en la receta. Las magnitudes canónicas del `Opening` y del muro no
  se sobrescriben implícitamente.
- Un cambio de anfitrión solo puede actualizar un campo canónico por dos vías:
  (a) un comando explícito del usuario/propiedades; o (b) una migración
  determinista de preservación física ya contratada (`split`, `reverse`, `move`,
  transformaciones) que conserve identidad y posición física. En ningún caso una
  regla oculta de componente cambia una medida sin comando o migración
  documentada.
- Si una regla de compatibilidad o de `Opening` falla tras un cambio de
  anfitrión, el comando de edición del anfitrión se rechaza completo con
  diagnóstico; el usuario decide editar el componente, su hueco o el anfitrión.

**Seguridad, validación y determinismo:**

- Validación de definiciones y presupuesto acotado de evaluación: rangos,
  unidades, ciclos en el grafo de expresiones/parámetros y en referencias
  declaradas; **límites y validación explícitos de complejidad** (nº de
  parámetros/expresiones/pasos/solicitudes), **profundidad** del DAG,
  **operaciones** (tipo whitelisted y número máximo), **valores numéricos**
  (finitos, rango y unidades; rechazo de NaN/Infinito/desbordamiento o fuera de
  rango) y **recursos** (presupuesto de pasos/tiempo/memoria, número de
  piezas/slots y tamaño de geometría/salida). El evaluador rechaza de forma
  determinista y *fail-closed* con diagnóstico antes/durante la evaluación si se
  excede cualquier límite; no existe evaluación descontrolada ni efectos
  laterales. Una definición inválida no se guarda ni se instancia.
- **Prohibiciones explícitas:** sin scripts, Lua/JS, `eval`, reflexión, carga
  dinámica, E/S, red, bucles, recursión de datos/expresiones no acotada ni
  llamadas arbitrarias; sin mutar el modelo/topología; sin capacidades fuera de
  la lista cerrada; sin acceder a elementos no declarados; sin anfitriones que
  sean componentes en v1; sin ciclos de composición y sin piezas con capacidad
  de anfitrión/solicitud. La composición jerárquica declarativa de definiciones
  es la única recursión estructural permitida y se evalúa como DAG acotado.
- **Evaluación determinista:**
  `evaluate(definiciónRaíz, parámetros, hostContext, openingContext) → geometría
  derivada + parámetros derivados + solicitudes de operación + diagnósticos`,
  resolviendo recursivamente las subdefiniciones de `partSlots` del DAG. La
  evaluación solo se ejecuta con presupuesto y límites validados de complejidad,
  profundidad, operaciones, valores numéricos y recursos; superarlos aborta con
  diagnóstico determinista. Las
  solicitudes de operación solo pueden provenir de la raíz. `hostContext`/
  `openingContext` son proyecciones inmutables de solo lectura construidas por
  el núcleo con los campos declarados; el evaluador de piezas no recibe el
  modelo ni el contexto de anfitrión. La reproducibilidad se exige dentro de
  tolerancias geométricas
  explícitas y del mismo runtime/JVM; el punto flotante IEEE 754 de
  `sqrt`/trigonometría puede variar en el último bit entre dispositivos/ART, por
  lo que no se promete igualdad bit-a-bit entre arquitecturas: las comparaciones
  usan tolerancia y, si una operación requiere clave/cuantización exacta, se
  redondea de forma documentada al grid de precisión antes de usarla como
  identidad.
- **Caché:** clave
  `(definitionId, version/contentHash, hash de parámetros, hash del contexto de
  anfitrión, hash de campos del Opening ligado)` y, cuando aplique, revisión para
  invalidación; el `contentHash` de una definición ensamblada cubre su DAG de
  referencias directas/hashes, de modo que cambiar una pieza invalida la raíz
  cuando se cree la nueva versión. Si cambia un anfitrión o su hueco nunca se
  reutiliza geometría obsoleta. Las solicitudes de operación se recalculan y
  validan en cada comando, nunca se aplican desde caché.
- **Versionado e integridad:** modificar una definición (incluida una
  subdefinición de pieza) crea nueva versión/hash; las instancias existentes fijan
  la versión usada y no se migran silenciosamente. Un ensamblaje referencia
  versiones/hashes concretos de sus piezas; actualizar una pieza exige nueva
  versión del ensamblaje y, para las instancias, un comando explícito de
  actualización que revalida anfitrión, hueco, compatibilidad y cierre transitivo
  y se aplica atómico o se rechaza. El proyecto **embebe el cierre transitivo de
  definiciones usadas** para abrir offline aunque la biblioteca local cambie o se
  pierda; definición raíz o subdefinición de pieza ausente/corrupta o con hash
  incorrecto rechaza la carga *fail-closed* sin modificar archivos ni proyecto
  activo (la falta en la biblioteca local no bloquea porque se usa la copia
  embebida). Biblioteca local en ficheros separados versionados, validados y
  atómicos.
- **Creación sin programar:** en fases posteriores, una UI de autoría basada en
  formularios/plantillas (parámetros, piezas/partSlots de ensamblaje, reglas de
  anfitrión, selección de capacidades de la lista cerrada, mapeo de campos de
  solicitud, perfil 2D, primitivas, previsualización 2D y 3D) genera el JSON
  declarativo; no se expone código ni scripts. En BIM v1 se puede empezar con
  biblioteca semilla/importación controlada y dejar la autoría completa como fase
  explícita.

**Dependencias, ciclos, conflictos y actualización ante cambios de anfitrión:**

- **Fuente única y dirección de relaciones:** el `Opening` guarda su
  `hostWallId` y sus campos canónicos; la instancia raíz guarda su definición
  versionada, overrides `LOCAL`, colocación y `hostRelations` (como máximo una
  relación de anfitrión en v1). Las piezas de una definición ensamblada se
  derivan del cierre transitivo de `ComponentDefinition.partSlots`; no se
  persisten como instancias hijas ni tienen relación de anfitrión. El índice
  inverso "componentes/huecos que dependen de un anfitrión" es derivado, nunca se
  persiste ni constituye una segunda fuente. Los anfitriones de componentes son
  nativos; no se permiten cadenas componente→componente que puedan formar ciclos
  en v1. El grafo de definiciones (`partSlots`), expresiones y parámetros es un
  DAG acíclico y se valida en definición, instanciación y carga.
- **Conflictos:** antes del commit se validan todas las entidades afectadas en
  orden determinista por ID: compatibilidad de anfitrión, reglas de componente,
  composición (ciclos, profundidad/ancho/límites, piezas puras), cierre
  transitivo de definiciones/hashes, huecos (incluido solape/contigüidad y
  encaje vertical), referencias y bloqueos. Un conflicto rechaza toda la
  transacción con diagnóstico; no hay recolocación, redimensión ni fusión
  automática.
- **Diagnósticos propuestos:** los códigos citados en este documento
  (`HOST_NOT_FOUND`, `HOST_AMBIGUOUS`, `HOST_INCOMPATIBLE`, `OPENING_CONFLICT`,
  `COMPONENT_HOST_AMBIGUOUS`, `HOST_HAS_DEPENDENT_COMPONENTS`,
  `OPENING_OWNED_BY_COMPONENT`, `OPENING_VERTICAL_UNSET`,
  `OPENING_VERTICAL_OUT_OF_WALL`, `COMPONENT_COMPOSITION_CYCLE`,
  `COMPONENT_COMPOSITION_DEPTH_EXCEEDED`,
  `COMPONENT_COMPOSITION_LIMIT_EXCEEDED`, `COMPONENT_PART_HOST_CAPABILITY`,
  `COMPONENT_SUBDEFINITION_MISSING`, `SPACE_VERTICAL_BASE_MISMATCH`,
  `SPACE_VERTICAL_TOP_MISMATCH`, `SPACE_BOUNDARY_WALLS_VERTICAL_CONFLICT`,
  `SPACE_VERTICAL_EXTENT_DEGENERATE`) son nombres de diagnóstico de diseño, no
  API implementada; `COMPONENT_HOST_AMBIGUOUS` se aplica junto con la regla F3
  existente cuando el punto de división/anclaje coincide de forma ambigua con el
  corte.
- **Cambios de anfitrión, componente o definición:**

| Evento | Regla determinista propuesta |
|---|---|
| Mover vértice/pared o transformar | Los nodos/muros, el `Opening` (posición física) y la relación de anfitrión se actualizan/migran como hoy en topología; la geometría del componente y todas las piezas derivadas se recalculan desde el anfitrión/hueco; si deja de ser válido (p. ej. hueco fuera de pared, encaje vertical o regla incompatible) se rechaza el comando completo |
| Cambiar espesor del muro | Se revalidan marcos (`0 < frameDepthMm < espesor/2`) y reglas de compatibilidad; si falla, se rechaza el cambio de espesor. La geometría derivada del componente se adapta al nuevo espesor según sus reglas declarativas, sin cambiar medidas canónicas |
| Cambiar `baseOffsetMm` del muro | Se desplaza `[zBase, zTop]` del muro y con él el rango mundo de sus huecos; `sillHeightMm` se conserva relativo a `zBase` (no se reinterpreta; posición relativa conservada). Se revalidan encaje vertical y reglas del componente; el núcleo BIM valida límites y compatibilidad y, según el tipo de modificación, rechaza la operación o emite un diagnóstico, sin modificar geometría en silencio |
| Cambiar altura o extensión vertical del muro | Se valida que `[zBase+sill, zBase+sill+height]` de cada hueco quede dentro de `[zBase, zTop]` y que las reglas del componente sigan siendo compatibles; los huecos `UNSET` conservan ese estado sin inventar alféizar y su tratamiento 3D queda pendiente de implementación; según el tipo de modificación, el núcleo rechaza la operación o emite diagnóstico sin recortar/ajustar silenciosamente |
| Dividir muro (`splitWall`) | Se conserva la identidad de huecos y su punto físico; la relación del componente se migra al tramo que contiene su apertura/anclaje en la misma transacción. Un corte que atraviesa un hueco o deja el anclaje ambiguo en el punto de división se rechaza (`COMPONENT_HOST_AMBIGUOUS`/regla F3) |
| Invertir eje (`reverseWall`) | Se aplican las reglas F3/F6.5.1.2 (`L - offset`, intercambio de cara/bisagra/giro conservando posición física) y se migra el anclaje relativo/inversión del componente en la misma transacción |
| Copiar/transformar con copia | La copia de un anfitrión con huecos/componentes asociados crea IDs nuevos para todos los copiados, reutiliza la definición versionada, reasigna relaciones a los nuevos anfitriones/huecos y conserva los originales intactos |
| Eliminar muro | Si existe un componente anfitrión o un hueco solicitado por componente que depende de él, se **rechaza** el borrado completo con diagnóstico (`HOST_HAS_DEPENDENT_COMPONENTS`); no se eliminan componentes ni relaciones en silencio. El usuario elimina o reancla primero los componentes |
| Eliminar hueco asociado a componente | Se rechaza mientras el hueco sea propiedad de un componente (`OPENING_OWNED_BY_COMPONENT`); solo se elimina junto con el componente en el comando `DeleteComponent` o mediante un comando explícito de desvinculación si se aprueba |
| Eliminar componente | En una única transacción se eliminan la instancia raíz, sus huecos solicitados (propiedad del componente) y sus relaciones; las piezas derivadas dejan de existir con la raíz (no hay instancias hijas persistidas en v1); las cotas/documentación que referencien esos huecos pasan a `ORPHANED`/`INVALID` según F3/F4, sin tocar otros elementos |
| Mover/rotar/transformar instancia raíz | Se actualiza su colocación (mundo o relativa al anfitrión) y todas las piezas derivadas se transforman con ella; en v1 no hay movimiento independiente de piezas persistidas |
| Editar parámetro `LOCAL` de componente | Se recalculan derivados, geometría raíz y piezas derivadas; no modifica campos canónicos del `Opening` |
| Editar un campo del `Opening` ligado | El comando común de edición del hueco (desde propiedades del hueco o del componente) actualiza el `Opening` (fuente única) y revalida las reglas del componente; si el componente deja de ser compatible, se rechaza el comando completo |
| Cambiar/actualizar definición | Nueva versión/hash de la definición modificada (raíz o pieza); las instancias conservan la versión fijada. Modificar una pieza exige nueva versión del ensamblaje que la referencia; el comando explícito de actualización revalida anfitrión, hueco, reglas, límites y cierre transitivo de definiciones y se aplica atómico o se rechaza |
| Copiar componente ensamblado | La copia crea nueva instancia raíz con ID nuevo y reutiliza el cierre transitivo de definiciones versionadas; las piezas derivadas se recalculan para la copia, sin crear instancias hijas ni IDs de pieza persistidos |
| Ciclo/dependencia de composición | Se rechazan autorreferencias y ciclos directos/indirectos en `partSlots` (`COMPONENT_COMPOSITION_CYCLE`), profundidad/ancho/límites excedidos y piezas con capacidades de anfitrión (`COMPONENT_PART_HOST_CAPABILITY`); no se publica nada |
| Subdefinición de pieza ausente/corrupta/hash incorrecto | La definición/instanciación/carga se rechaza *fail-closed* (`COMPONENT_SUBDEFINITION_MISSING`/validación), sin estado parcial ni placeholder presentado como válido |
| Capa oculta o bloqueada | Se extiende F6.3: capa oculta del anfitrión/componente excluye de render/hit/snap/sólidos el componente y su hueco asociado; capa bloqueada del anfitrión rechaza creación/edición/split/reverse/transformación que afecte a componentes o huecos dependientes; los campos de capa/visibilidad del `Opening` propiedad de componente se mantienen coherentes con la instancia en la misma transacción; la sustitución/carga atómica respeta la política |
| Conflicto entre huecos | Se aplica la validación D-H1 existente también a huecos solicitados por componentes; no hay reubicación automática |
| Definición embebida ausente/corrupta | La carga falla *fail-closed* (`PlanValidationException`) sin modificar archivos ni proyecto activo; no se muestran placeholders parciales que oculten una corrupción del documento |
| Cambio de anfitrión incompatible | Si cualquier componente dependiente deja de cumplir compatibilidad/reglas o queda ambiguo, se rechaza completo el comando de edición del anfitrión; nunca se reasigna a otro anfitrión por proximidad |

### 4.6 Vistas 2D/3D y edición bidireccional

**Modelo de vistas:**

- **Vista 2D (principal por defecto):** proyección/planta del nivel activo
  (filtro por nivel y plano de corte configurable de vista). Reutiliza
  `PlanSceneBuilder` (derivado, puro) + `PlanCanvas` (Compose).
- **Vista 3D:** cámara orbital/perspectiva/ortográfica sobre la escena espacial
  derivada; selección/picking y handles para parámetros soportados. En teléfono
  puede ser pantalla/panel alternativo; en tablet, vista dividida 2D+3D.
- **Ambas vistas editables y desacopladas (D10 aprobada):** ambas vistas
  consumen la **misma revisión** del documento BIM espacial 3D único y
  **ambas son editables**: la planta crea y modifica elementos BIM y la vista
  3D crea y modifica esos mismos elementos directamente en el espacio
  tridimensional. Cada vista mantiene cámara, selección, herramientas y
  configuración visual propios, sin duplicar el modelo. Las **escenas y
  representaciones geométricas derivadas** son de solo lectura. Los cambios de
  una vista se reflejan en la otra al **regenerar las vistas desde la nueva
  revisión** del modelo central y los mismos identificadores, parámetros,
  relaciones y geometría; **no existe edición directa de las escenas ni
  sincronización directa entre vistas**.
- **Comandos comunes y coherencia transaccional:** las dos vistas utilizan las
  operaciones y validaciones del núcleo BIM; ninguna modifica directamente la
  topología constructiva. La sesión es única con escritor serializado; las
  previsualizaciones son temporales/efímeras y los cambios confirmados se
  registran como `ChangeSet` con Undo/Redo, produciendo una nueva revisión que
  ambas vistas vuelven a derivar, descartando resultados obsoletos.
- **Aclaración de edición:** la escena geométrica de cada vista (planos,
  polígonos, líneas, triángulos, etiquetas, recortes) es una derivación de solo
  lectura calculada por `:geometry`; ninguna vista muta directamente esa escena
  ni el modelo. Sin embargo, las **vistas 2D y 3D son editables**: gestos,
  snapping, handles, propiedades y paneles traducen la intención a comandos
  comunes que se validan y aplican sobre el modelo BIM central. La
  previsualización durante un gesto es local y efímera; solo el commit del
  comando cambia el modelo y produce una nueva revisión desde la que ambas
  vistas se regeneran. **No existe edición directa de las escenas ni
  sincronización directa entre vistas.**

**Flujo de edición (un único camino):**

```
Gesto 2D o 3D / propiedades / edición de componente
  → Controlador de vista (traduce a comando común + parámetros + preview local)
  → CommandDispatcher (sesión, una cola de escritura)
  → Resolución de operaciones autorizadas + validación + commit atómico en ProjectModel → nueva revisión
  → Derivación en segundo plano (escena 2D del nivel, sólidos/malla, escena 3D)
  → Publicación al render cuando la revisión coincide (descarte de obsoletos)
```

**Ejemplos de coherencia bidireccional:**

| Acción | Vista origen | Comando común | Efecto en la otra vista |
|---|---|---|---|
| Mover/arrastrar nodo planar | 2D o 3D (handle XY) | `MovePlanNode` | Actualiza muros/huecos/espacios/cotas derivados y ambos renders |
| Editar altura/extensión de muro | 3D (handle superior) o propiedades 2D | `SetWallVerticalExtent` | Planta 2D conserva huella; 3D y listados/volúmenes se recalculan |
| Editar alféizar de ventana | 3D (handle) o propiedades 2D | `SetOpeningVerticalPlacement` | Símbolo 2D conserva posición en planta; recorte 3D y superficies cambian |
| Colocar componente inteligente (p. ej. puerta) sobre muro | 2D o 3D | `PlaceHostedComponent` (anfitrión + solicitud `HOST_OPENING`) | El núcleo detecta/valida el muro y crea en una transacción componente + `Opening` real + relación; 2D muestra símbolo y hueco, 3D muestra hoja/marco y recorte; ambas escalan desde la misma revisión |
| Cambiar espesor o altura del muro anfitrión | Propiedades 2D o handle 3D | `SetWallThickness`/`SetWallVerticalExtent` | Se revalidan huecos y reglas de componentes; si es compatible, la geometría derivada se adapta y 2D/3D/listados cambian; si no, el comando completo se rechaza |
| Mover/rotar componente | 2D o 3D | `MoveComponent`/`RotateComponent` | 2D muestra símbolo/footprint; 3D muestra malla/tamaño actualizados; si es anfitrión relativo, la relación se conserva o se rechaza con diagnóstico |
| Cambiar elevación de nivel | Propiedades de nivel (2D o 3D) | `UpdateLevel` | Todos los elementos del nivel y relaciones verticales se mueven en 3D; 2D no cambia XY |
| Editar parámetro `LOCAL` de componente | Propiedades (cualquier vista) | `SetComponentParameter` | Geometría 2D/3D regenerada; no cambia campos canónicos del `Opening`; resto del modelo intacto |
| Editar campo de hueco ligado a componente | Propiedades del hueco o del componente (cualquier vista) | Comando común de edición del `Opening` | Actualiza el `Opening` (fuente única) y revalida reglas del componente; si es incompatible, se rechaza atómicamente |
| Borrar muro | 2D o 3D | `DeleteWall` | Cascada validada de huecos/referencias/anclas con diagnósticos; si hay componentes anfitriones o huecos de componente dependientes, se rechaza (`HOST_HAS_DEPENDENT_COMPONENTS`) |

**Selección, propiedades y snapping:**

- La selección se mantiene por vista (D10 aprobada: estados desacoplados) y
  referencia los mismos IDs estables + sub-referencia semántica opcional
  (p. ej. cara/cara lateral de muro, borde de hueco, puerto). Cada vista mapea
  su propia selección a su geometría derivada para resaltado/grips sin duplicar
  el modelo.
- La hoja de propiedades se genera desde descriptores tipados por entidad
  (campos reales, rangos, unidades, solo lectura para derivados); editar en 2D o
  3D emite el mismo comando común.
- Snapping 2D conserva prioridades actuales sobre la proyección; snapping 3D
  añade prioridades (vértice > borde/cara > eje > rejilla), con tolerancia de
  pantalla convertida a mm en presentación. La lógica geométrica queda en
  `:geometry`; la conversión px→mm en `:app`.
- Cambiar de vista o de herramienta cancela previews/gestos sin crear
  geometría; `BackHandler` y salida de herramienta mantienen la política de
  cancelación segura existente.
- Accesibilidad: la vista 3D no puede ser el único medio de seleccionar/editar;
  se mantienen listados y propiedades accesibles, descripciones semánticas y
  atajos; el render 3D añade etiquetas/manejadores con tamaño accesible.

### 4.7 Cotas, mediciones y documentación asociativas

- Las cotas y mediciones dejan de ser entidades 2D con anclas ligadas a clases
  2D y pasan a **anotaciones asociativas** con:
  - **Definición de medida**: tipo (lineal/al margen/angular/radial/diametral),
    referencias semánticas a elementos/sub-elementos y proyección/eje de medida.
  - **Presentación**: vista/plano de nivel, orientación 2D, offset, tier,
    `chainId`, `generated`, capa, visibilidad. La presentación no altera el
    valor.
- **Anclas semánticas** propuestas (sin índices de malla):
  - nodo/plan-node;
  - punto sobre eje de muro (offset a lo largo + offset vertical);
  - cara lateral de muro (lado + offset a lo largo + offset vertical);
  - borde de hueco (inicio/fin/ancho + alféizar/cabeza);
  - borde/arista/cara de losa/cubierta/pilar/componente (rol semántico);
  - puerto de componente;
  - intersección de retícula/nivel si se añade más adelante.
- El **resolutor** devuelve `OK`, `ORPHANED` o `INVALID`; `valueMm` solo existe
  en `OK`; nunca se almacena ni se inventa. Las cotas exteriores generadas se
  planifican sobre la proyección 2D del modelo espacial con las mismas reglas
  de niveles/offset documentadas (valores de producto configurables, no
  normativos).
- **Contrato determinista de correspondencia de anclas F3/F4 → espacial para
  una futura importación legacy independiente** (con D3 aprobada, no forma
  parte del formato BIM nativo ni de BIM-1; se implementaría y probaría solo si
  se autoriza ese flujo separado, antes de retirar `DimensionElement`):
  - `VertexRef(vertexId)` → `PlanNodeRef(vertexId)` (mismo ID; punto en el
    datum de su nivel).
  - `WallPointRef(wallId, offsetFromStartMm)` →
    `WallAxisPointRef(wallId, alongOffsetMm = offset, verticalOffsetMm = 0)`
    (resuelve en el datum del nivel del muro; conserva el offset físico).
  - `WallFaceRef(wallId, face, offsetFromStartMm)` →
    `WallFacePointRef(wallId, side = face, alongOffsetMm = offset,
    verticalOffsetMm = 0)` (misma cara LEFT/RIGHT y offset; los cambios de
    espesor siguen afectando igual que en F4).
  - `OpeningEdgeRef(openingId, edge START/END)` → `OpeningEdgeRef(openingId,
    edge = START/END, verticalRole = datumReferencia)` conservando el borde
    físico del hueco; si en el futuro se añaden anclas verticales de hueco,
    usan roles `SILL`/`HEAD` explícitos.
  - `DimensionElement` conserva `orientation` (`HORIZONTAL`/`VERTICAL`/`ALIGNED`),
    `offsetMm`, `tier`, `chainId`, `generated`, capa y visibilidad como
    anotación de vista 2D. Las anclas que no resuelvan tras migrar o tras una
    edición quedan `ORPHANED` (o `INVALID` si son degeneradas), nunca se
    reasignan a otro elemento ni se completan con valores inventados.
  - `split`/`reverse`/`move`/`delete` aplican las mismas reglas de migración
    física de F3/F4 antes de resolver; si el punto coincide exactamente con un
    corte ambiguo, queda `ORPHANED`.
- Pruebas obligatorias de paridad de cotas (para el portado de algoritmos o la
  futura importación legacy independiente): mismos valores/estados que el
  motor F4 en corpus de planos, casos de ancla huérfana, `split`/`reverse`,
  cambio de espesor y `OpeningEdgeRef`; cualquier diferencia es defecto de
  importación o de portado, nunca se tolera silenciosamente.
- Los listados (`RoomListing`, superficies, volúmenes, materiales, recuentos)
  son vistas derivadas de solo lectura desde el snapshot espacial; no almacenan
  totales. Los listados de muros/huecos/suelos/etc. usan las mismas derivaciones
  que 3D y exportación.

### 4.8 Persistencia versionada, formato BIM nativo, integridad y bibliotecas locales

#### 4.8.1 Decisiones aprobadas de D3 (alcance vinculante)

- **Formato BIM nativo desde cero:** el modelo BIM se persiste en un formato
  nativo propio nuevo, **sin migración ni compatibilidad con el formato legacy
  `laserplan-plan` v1–v5 ni cadena `v1–v5→v6`**. La carga nativa no interpreta,
  convierte ni abre documentos legacy; `laserplan-plan` v5 permanece como
  formato del editor/modelo 2D legado bajo D2 y no se modifica por D3.
- **Identificación de formato y versión:** el documento nativo debe
  identificarse por formato y versión de manera inequívoca y versionada.
- **Persistencia offline con integridad:** persistencia local offline con
  guardado atómico, recuperación, backups e integridad de los datos; un fallo no
  debe corromper el último guardado válido ni modificar archivos al cargar.
- **Datos persistentes:** se persisten los objetos paramétricos, sus
  parámetros, las relaciones y las versiones como datos persistentes
  (incluidas las versiones del formato y de los objetos/definiciones que
  correspondan).
- **Geometría derivada y reconstruible:** la geometría derivada no es la fuente
  de verdad persistida; debe poder reconstruirse a partir de los datos
  persistentes y validarse.
- **Importación legacy futura independiente:** la importación de proyectos
  legacy será un flujo explícito, separado e independiente, con diseño y
  aprobación propios; no forma parte del formato nativo ni de BIM-1 y no añade
  compatibilidad ni migración a la carga/guardado nativos. Los archivos legacy
  de origen se conservan.

#### 4.8.2 Detalles técnicos propuestos para D3 (NO APROBADOS)

> Los puntos siguientes son **propuestas de diseño/implementación**, no
> decisiones aprobadas. Ninguno fija un nombre/identificador interno, esquema
> de campos, algoritmo de integridad ni estrategia concreta de escritura,
> backups o recuperación; deberán decidirse, validarse y aprobarse antes de
> implementar BIM-1/BIM-2 conforme a D3. Se conservan como material de trabajo,
> no como contrato vigente.

- **Identificador interno, versión y saneamiento propuestos:** usar un
  identificador propio candidato como `laserplan-bim` con versión inicial 1
  (`format = "laserplan-bim"`, `schemaVersion = 1`), verificar formato/versión
  antes de interpretar el contenido y rechazar *fail-closed*, sin modificar
  archivos ni proyecto activo, formatos ajenos (incluido `laserplan-plan`),
  versiones futuras/ausentes/cero, campos desconocidos o faltantes, truncado,
  corrupción o integridad inválida. Las futuras versiones nativas podrían
  evolucionar mediante migraciones explícitas, contiguas y validadas entre
  versiones nativas (p. ej. `vN→vN+1`), acordadas en su momento.
- **Esquema de documento y datos persistentes propuesto:** raíz con campos
  candidatos `format`, `schemaVersion`, `integrity`, `project`, `levels`,
  `layers`, `materials`, `componentDefinitions` (cierre transitivo embebido con
  parámetros, expresiones, `partSlots`, reglas de anfitrión, capacidades
  autorizadas y receta geométrica), `elements` (nodos, muros, huecos, espacios,
  suelos, cubiertas, pilares, escaleras, componentes raíz), `documentation` y
  `drafting`. Las configuraciones de hueco podrían serializarse tipadas
  (`DoorConfig`/`WindowConfig`) en lugar de campos opcionales sueltos.
- **Relaciones y versiones propuestas:** persistir referencias tipadas por IDs
  (`hostWallId`, `boundaryWallIds`, `baseLevelId`, anclas semánticas,
  `definitionId`, `hostRelations`, `partSlots`, vínculos con huecos y
  extensiones verticales), con relación de anfitriones acíclica y rechazo de
  referencias rotas/cruzadas/incoherentes. Se propone persistir versión y
  `contentHash` de definiciones/subdefiniciones, la versión/hash fijada por cada
  instancia, y la identidad, generación y secuencia de guardado del proyecto
  (`projectId`, nombre, generación, secuencia/timestamp).
- **Derivados excluidos propuestos:** no persistir `axis`, `placement`,
  `outline`, contornos, superficies, áreas, perímetros, volúmenes, mallas,
  triangulaciones, B-rep, bounding boxes, valores de cota, valores de parámetros
  derivados/ligados, copias de propiedades de anfitrión, solicitudes resueltas,
  diagnósticos derivados (`SPACE_VERTICAL_*`, piezas/componentes, etc.),
  listados ni cachés; reconstruirlos y validar invariantes en memoria al cargar
  (contorno del espacio frente al trazado de sus paredes, eje/placement frente a
  sus anclas, coherencia de `HostOpeningBinding` con anfitrión y `Opening`
  existentes del mismo nivel, etc.), rechazando la carga sin estado parcial ante
  incoherencia. Las piezas de una definición ensamblada serían derivadas y no
  se persistirían como instancias hijas en v1.
- **Serialización y validación propuestas:** documento estricto propio
  determinista, sin dependencias nuevas, con rechazo de campos desconocidos,
  faltantes, no finitos, tipos inválidos, duplicados, referencias rotas, ciclos
  y límites de tamaño/profundidad excedidos; se podrían reutilizar utilidades del
  códec actual como implementación, nunca su formato/DTOs legacy. Las KDoc
  obsoletas detectadas (`PlanDocumentDto` «esquema 4»; `PlanCodec.encode`
  «esquema v3») forman la deuda KDoc heredada del código legado: tarea técnica
  independiente, no bloqueante para BIM y fuera de D12; no afectan al futuro
  formato nativo. El KDoc obligatorio (§1.2) aplica al nuevo código Kotlin BIM.
- **Escritura atómica y concurrencia propuestas:** almacenamiento privado local
  sin red; proyecto autocontenido (con definiciones de componentes embebidas)
  que abra sin la biblioteca local; separación de espacios/bibliotecas legacy y
  nativos sin tocar archivos legacy. Procedimiento candidato: fuera del hilo
  principal, escritor único ordenado, validación y round-trip antes de publicar,
  temporal en el mismo directorio con `flush`/`fsync`, `ATOMIC_MOVE` (con
  fallback documentado si el proveedor no lo soporta) y `fsync` de directorio
  best-effort; un fallo conserva intactos principal y copia válidos. Se
  propone reutilizar patrones de planificador FIFO, guardia de escritura por
  generación y descarte de tareas obsoletas.
- **Integridad propuesta:** incluir metadatos de integridad en el sobre
  (algoritmo y digest del contenido canónico; p. ej. SHA-256 con utilidades
  estándar, sin dependencia nueva) además de validación estructural completa y
  hashes de definiciones del cierre transitivo; recalcular/verificar antes de
  publicar y en carga, rechazando *fail-closed* sin modificar archivos ni el
  proyecto activo. El algoritmo, la canonicalización y el alcance exacto de los
  hashes **no están decididos**.
- **Recuperación y backups propuestos:** documentos separados de principal,
  backup y autoguardado/recuperación, todos con identificación/versión,
  integridad e identidad de proyecto; selección de carga por `projectId` +
  generación + secuencia/timestamp monótono descartando candidatos ajenos o
  inválidos; un candidato dañado no borra el último válido; guardado manual que
  publica primero el principal y luego actualiza el backup de forma aislada;
  recuperación explícita y determinista; cargar nunca modifica archivos;
  Undo/Redo no se persiste. La disposición exacta de ficheros, nombres,
  retención y política de selección **no están decididas**.
- **Pruebas propuestas para el flujo nativo (a implementar en BIM-1/BIM-2):**
  round-trip del formato nativo, identificación de formato/versión y rechazo de
  formatos ajenos/versiones futuras, campos desconocidos/faltantes, corrupción,
  truncado e integridad inválida; guardado atómico con fallos simulados;
  recuperación y backups sin pérdida del último válido; round-trip de objetos
  paramétricos, parámetros, relaciones y versiones; reconstrucción de derivados
  sin persistirlos; determinismo de codificación. Las pruebas de importación
  legacy pertenecen al futuro flujo independiente, no a la carga nativa.

**Biblioteca local de componentes:**

- Almacenamiento separado en `filesDir/components/` (`laserplan-component` v1),
  validado y atómico; no accesible desde red.
- Al usar una definición en un proyecto se embebe una copia inmutable con
  `id`/`version`/`contentHash`; el proyecto abre offline aunque la biblioteca
  falte. Una definición embebida ausente o corrupta es un documento inválido y
  rechaza la carga completa sin modificar archivos ni el proyecto activo; no se
  sustituye por la biblioteca local ni se muestra como si fuera válida.
- Evaluar más adelante exportación/importación de bibliotecas como fichero; no
  es requisito de v1.

### 4.9 Renderizado desacoplado del modelo

- **Escenas derivadas**: `PlanScene` (2D) y `SpatialScene` (3D) son estructuras
  inmutables con geometría de dibujo ya resuelta (triángulos/líneas/polígonos,
  owners/IDs para selección, etiquetas, diagnósticos/fallback). Se definen en
  `:geometry` como **DTOs puros** (coordenadas mm, roles de estilo enumerados,
  ARGB `Long`, sin tipos Android/Compose `Color`, `dp`, `sp` ni `TextMeasurer`);
  la capa `:app` resuelve tokens dp/sp/papel, colores Compose y medición de
  texto con `GraphicStyleResolver`/`GraphicsTokens` sin duplicar reglas.
- **2D**: refactorizar el `Canvas` actual a `PlanCanvas`, consumiendo
  `PlanScene`; conservar los `draw*` que aporten valor (símbolos, cotas,
  rejillas, poché/tramas) pero sin leer el modelo ni el `EditorUiState`
  completo.
- **3D**: la frontera es la interfaz **`SpatialRenderer`**, que recibe
  `SpatialScene` + `Camera3D` + overlays de selección; no conoce el modelo ni
  las transacciones. **Decisión aprobada: Filament** (Apache-2.0) es el motor 3D
  implementado detrás de `SpatialRenderer`. **SceneView no está aprobado**;
  OpenGL ES 3.x propio no fue la alternativa elegida.
  - La escena (`SpatialScene`) se construye en `:geometry` con DTOs puros y
    pruebas JVM; `:app` aloja la integración Filament, cámara, selección/picking,
    overlays y HUD/texto accesible. Filament aporta render PBR maduro y backends
    OpenGL ES 3.0+/Vulkan, pero la experiencia CAD (aristas, secciones,
    wireframe, picking/ray-cast determinista, snapping y precisión) sigue siendo
    trabajo propio y no se delega en el motor.
  - **Integración pendiente de verificación (BIM-0/BIM-4):** versión fijada,
    licencia/avisos en `THIRD_PARTY_NOTICES`/assets, AAR/nativo, requisitos
    NDK/JDK 17/Kotlin 2.5.0/AGP 9.4.1/Compose BOM, R8/16 KB, tamaño APK,
    tiempo de CI/build, pérdida de contexto, precisión float, memoria y frame
    time en dispositivo API 36 Release. **No se añade la dependencia ni se
    modifica Gradle en esta revisión**; la inclusión efectiva requiere
    justificación/verificación y autorización de implementación. Se conserva un
    fallback documentado a 2D si el dispositivo no soporta la ruta 3D elegida.
  - Descartados como base: motor de juego (LibGDX/jMonkey) por arquitectura y
    peso; WebView+three.js por puente JS y menor control offline/rendimiento;
    Sceneform original (obsoleto); SceneView no aprobado por ARCore/toolchain
    adicional y enfoque glTF/AR.
- **Concurrencia de render**: la derivación de escenas/mallas ocurre fuera del
  hilo principal y del hilo GL; el renderer consume la escena inmutable
  publicada; si llega una revisión nueva se sustituye atómicamente; nunca se
  bloquea el hilo GL esperando al modelo.
- **Texto/etiquetas**: en 2D se mantiene `TextMeasurer`/Compose; en 3D las
  etiquetas y HUD pueden superponerse en Compose para conservar i18n,
  accesibilidad y tamaño de fuente, dejando en GL solo geometría.
- **Estilos**: tokens `GraphicsRole/GraphicsTokens` y `GraphicStyleResolver`
  evolucionan para resolver estilos de ambos renderizadores sin duplicar reglas.

### 4.10 Concurrencia y ciclo de edición

> **D10 aprobada (sesión única y vistas desacopladas):** un único documento BIM
> espacial 3D es la fuente de verdad; las vistas 2D y 3D son editables mediante
> comandos comunes y validaciones del núcleo BIM sobre los mismos
> identificadores, parámetros, relaciones y geometría. Las escenas y
> representaciones geométricas derivadas son de solo lectura; los cambios se
> reflejan al regenerar las vistas desde la nueva revisión, sin edición directa
> de las escenas ni sincronización directa entre vistas. Cada vista mantiene
> cámara, selección, herramientas y configuración visual propios sin duplicar
> el modelo. La sesión
> es única con escritor serializado y comandos/transacciones; los cambios
> confirmados se registran como `ChangeSet` con Undo/Redo, las previsualizaciones
> son temporales y las derivaciones se identifican por revisión, descartando
> resultados obsoletos. La migración es gradual: BIM-2 incorpora sesión
> documental y edición 2D y BIM-4 incorpora edición 3D. El editor heredado no
> es requisito de esas fases y puede retirarse o sustituirse cuando deje de ser
> necesario; no se exige paridad funcional ni convivencia de dos modelos.
> Los nombres/estructura concretos de sesión, `CommandDispatcher`, `ChangeSet`,
> estados de vista, derivación/caché y migración son detalles técnicos
> pendientes (propuestas no aprobadas).

- **Escritor único:** todos los comandos de edición (2D, 3D, propiedades,
  niveles, componentes, Undo/Redo, carga de proyecto) pasan por una cola/canal
  de sesión en un único hilo lógico; el modelo no se muta desde el render ni
  desde workers.
- **Snapshots inmutables y revisiones:** cada commit incrementa revisión y
  publica un snapshot inmutable (con compartición estructural o copias mínimas;
  decisión de implementación a medir). Los lectores nunca ven estados parciales.
  Los cambios confirmados se representan como `ChangeSet`; Undo/Redo y
  previsualizaciones temporales siguen el contrato transaccional de D10.
- **Derivación asíncrona:** un `DerivationScheduler` calcula `PlanScene`,
  `SpatialScene`, listados, resoluciones de cotas y volúmenes por
  `(revision, scope)`. Resultados de revisión obsoleta se descartan; las cachés
  mantienen la invariante «nunca geometría vieja con revisión nueva».
- **Cargas/autoguardado:** se conserva `ProjectTaskScheduler`/`ProjectWriteGuard`
  y el orden FIFO de guardado/carga; el autosave serializa snapshots inmutables
  fuera del hilo principal. El coste de serializar documentos BIM debe medirse;
  si el JSON completo es demasiado lento, primero optimizar (copia mínima,
  buffers, compresión opcional) antes de introducir una base de datos.
- **Cierre:** `onCleared` deja terminar escrituras aceptadas y cierra el
  render/derivación ordenadamente; sin tareas huérfanas ni acceso a modelo tras
  cierre.
- **GL/Compose:** pérdida/recuperación de contexto, rotación y segundo plano se
  tratan como estados normales; los recursos se recrean desde la escena actual,
  nunca desde estado obsoleto.

---

## 5. Alternativas tecnológicas contrastadas

> Nota: las valoraciones de licencias/mantenimiento externas se basan en
> consulta preliminar (2026-12-22) y **no** han sido verificadas en este
> proyecto. Cualquier adopción requiere spike y comprobación de versión,
> licencia, tamaño, R8 y CI.

### 5.1 Criterios de evaluación

1. Offline total y ejecución local en Android `minSdk 26` / `compileSdk 37.2`,
   JDK 17, AGP 9.4.1, Kotlin 2.5.0, Compose BOM 2026.12.00.
2. Licencia compatible con app privada/offline, obligaciones de avisos claras.
3. Mantenimiento activo, versiones fijadas, posibilidad de pruebas JVM/Android.
4. Impacto en tamaño de APK, R8/minificación, tiempo de CI y complejidad de build
   (NDK/JNI).
5. Precisión CAD/BIM en mm, control de aristas/secciones/picking/accesibilidad.
6. Evitar dependencias que contaminen `:geometry` con Android o tipos no
   portables.
7. Que no introduzcan un framework innecesario ni dupliquen la fuente de verdad.

### 5.2 Matriz comparativa

#### Renderizado 3D

| Opción | Licencia (fuente externa) | Ventajas | Riesgos/coste | Recomendación |
|---|---|---|---|---|
| **OpenGL ES 3.x propio** (plataforma Android) | API del sistema, sin dependencia | Sin APK extra ni licencias; control CAD de aristas/wireframe/secciones; offline; escena pura testeable en JVM; ES 3.0 disponible desde API 18 en dispositivos que implementan el pipeline (consulta oficial Android), con comprobación en runtime | Más código propio (shaders, GL lifecycle, texto, pérdida contexto, precisión float); ES 3.x es opcional en hardware: hay que consultar versión/extensión; rendimiento a medir | **No elegida** (alternativa histórica); no es la decisión aprobada |
| **Filament** (Google) | Apache-2.0 | Render PBR maduro, Android/iOS/desktop, mantenimiento activo (releases 2026); OpenGL ES 3.0+ y Vulkan; AAR Android | Librerías nativas/tamaño; integración Compose/GL; orientado a PBR, no CAD; build desde fuentes oficial requiere NDK 29/Java 21 (consumo de AAR a verificar); requiere validar AGP/Kotlin/R8/16 KB; no resuelve picking/líneas CAD | **APROBADA** como motor 3D tras `SpatialRenderer`; integración/versión/NDK/R8/licencias/rendimiento pendientes de verificación; no añadir Gradle aún |
| **SceneView** (Kotlin sobre Filament/ARCore) | Apache-2.0 | API Compose declarativa, ejemplos de cámara/órbita, sucesor mantenido de Sceneform; 4.82.1 | Arrastra Filament 1.77.3+ARCore 1.57.0, requisitos oficiales compileSdk 37/AGP 9.4.1/Kotlin 2.3.20+ y JDK 21 para Gradle (proyecto actual JDK 17/Kotlin 2.5.0), tamaño; acoplado a glTF/AR, no CAD | **No aprobado**; excluido de la decisión |
| **LibGDX** | Apache-2.0 | Java/Kotlin, escritorio+Android, API 3D simple, pruebas JVM | Framework de juego invasivo, integración Compose vía AndroidView, peso, no orientado a CAD | Descartado como base |
| **WebView + three.js/WebGL** | MIT (three.js) | Prototipado rápido | Puente JS, memoria/batería, rendimiento/picking impredecible, recursos offline empaquetados, accesibilidad frágil | Descartado para el editor |
| **Sceneform clásico** | Apache-2.0 (histórico) | Familiar | Sin mantenimiento efectivo; sustituido por SceneView | Descartado |

#### Geometría/sólidos 3D

| Opción | Licencia (fuente externa) | Ventajas | Riesgos/coste | Recomendación |
|---|---|---|---|---|
| **Kotlin propio constructivo/paramétrico + JTS 2D encapsulado** | Código propio; JTS EPL-2.0/EDL-1.0 (ya presente) | Sin dependencia nueva; determinista, `Double` en mm, tolerancias centralizadas, testeable JVM; no expone B-rep; válido para muros/huecos/espacios/losas/pilares/cubiertas/escaleras v1 con límites precisos | Hay que implementar y probar bien la geometría constructiva, encuentros 3D con alturas/bases distintas (L/T/cruzados/oblicuos), terminaciones y huecos próximos; límites para formas libres | **Recomendada v1 y aprobada como alternativa 1 de D11 (alcance arquitectónico; contratos y detalles pendientes)**; sin `SolidKernel` abstracto ni dependencias nativas |
| **Manifold** | Apache-2.0 (repo oficial; v4.0.0 2026-12-09) | Booleanas de malla manifold robustas y garantizadas; C++ y bindings (Java/Maven externo, etc.); sin dependencias obligatorias; activo | No es B-rep; requiere integrar C++/NDK/JNI, ABI, CI y verificar empaquetado Android (no se identificó AAR oficial en la consulta); nombres topológicos inestables (no apto para anclas persistentes); añade tamaño | **No integrada en v1**; no se introduce un `SolidKernel` abstracto sin consumidor real. Solo podría reconsiderarse con caso real y ADR/aprobación posterior |
| **Open CASCADE (OCCT)** | LGPL-2.1 con excepción OCCT desde 6.7 (fuentes oficiales; v8.0.1 2026-07-30) | B-rep CAD completo, booleanas, STEP/IGES; C++ multiplataforma | Enorme tamaño/complejidad de build/NDK; soporte Android/arm64 no verificado en este proyecto; rendimiento móvil; obligaciones LGPL (aviso, licencia, fuentes y posibilidad de reemplazar la biblioteca según FAQ oficial); API C++ pesada | **Fuera de v1/D11**; reconsiderar solo con requisito CAD B-rep explícito, revisión legal/NDK y aprobación posterior |
| **JCSG / CSG Java puro** | MIT (verificar) | Fácil de integrar en JVM | Mantenimiento/robustez numérica dudosos, orientado a mallas, sin Android verificado | Descartado como base |
| **Apache Commons Geometry u otras librerías de vectores/planos** | Apache-2.0 (verificar) | Matemáticas 3D útiles | No aporta kernel sólido; añade dependencia por funciones sencillas | No necesaria v1; implementar `Vec3`/transformaciones propias mínimas |

#### Motor paramétrico / restricciones

| Opción | Ventajas | Riesgos | Recomendación |
|---|---|---|---|
| **Esquema declarativo propio + evaluador de expresiones y receta** | Determinista, offline, sin dependencias, seguro (sin código), versionable; admite composición jerárquica en DAG, reglas de anfitrión y solicitudes de operaciones BIM tipadas ejecutadas por el núcleo | Hay que diseñar bien el subconjunto, las capacidades autorizadas, los límites del DAG y sus cotas; la expresividad se valida con casos reales (duda §9.5) | **Recomendada v1** |
| **Script Lua/JS embebido** | Máxima flexibilidad | Seguridad, no determinismo, difícil validación/migración, permite romper invariantes; usuario «programa» | Rechazado: contradice el requisito de crear sin programar, de no alterar directamente el modelo/topología y de operaciones BIM auditables |
| **Solver geométrico genérico (p. ej. estilo SolveSpace)** | Resolución de restricciones complejas de croquis | Licencias GPL/complejidad C++/no necesario para el modelo arquitectónico paramétrico | No v1; si se añade croquis restringido, solver propio acotado para constraints simples |

#### Persistencia y módulos

| Opción | Ventajas | Riesgos | Recomendación |
|---|---|---|---|
| **Formato BIM nativo propio (mecanismo de serialización a decidir)** | **Aprobado por D3:** formato nativo desde cero, offline, con identificación de formato/versión, guardado atómico, recuperación, backups e integridad, sin compatibilidad legacy | Tamaño/tiempo de serialización en modelos grandes; detalles internos aún no decididos | **Aprobado el alcance D3**; el mecanismo concreto (p. ej. documento estricto propio) y la optimización deben decidirse/validarse |
| **SQLite/Room** | Consultas/actualización incremental | Dependencia, esquema/migraciones más complejas, atomicidad y portabilidad de proyecto, no necesaria al inicio | Aplazada; solo si benchmark del formato nativo demuestra bloqueo real y se aprueba la dependencia |
| **Protobuf/FlatBuffers/zip JSON** | Tamaño/velocidad | Dependencia/generación/cambios de formato, menos legible; migraciones manuales igual | No v1 |
| **Nuevo módulo `:bim` / `:render3d`** | Separación de compilación si crece mucho | Coste CI/configuración; todavía no hay necesidad medida | Mantener 2 módulos en v1; justificar módulo solo con JNI/NDK o medición de build |

### 5.3 Recomendación razonada

- **Núcleo:** `:geometry` puro con modelo espacial paramétrico, kernel 2D basado
  en el conocimiento actual (JTS 1.20.0 encapsulado solo para 2D) y geometría 3D
  constructiva propia en Kotlin/JVM (`Double`, mm y tolerancias centralizadas);
  sin kernel B-rep, booleanas 3D generales, malla libre, IFC, `SolidKernel`
  abstracto, dependencias nativas ni motor de juego en v1 (D11 aprobada en su
  alcance arquitectónico el 22/12/2026; contratos y detalles pendientes). La
  alternativa 1 se mantiene.
- **Render (decisión aprobada):** **Filament** como motor 3D tras
  `SpatialRenderer`; **SceneView no aprobado**; OpenGL ES 3.x propio no
  seleccionado. En BIM-0 se verifica la integración y rendimiento con un plano
  real de LaserPlan (p. ej. 200 muros + 50 huecos, escalado a varios miles de
  sólidos): fidelidad de aristas, selección/picking, memoria, tamaño APK, tiempo
  de build/CI, pérdida de contexto, licencias/avisos, NDK/JDK/R8/16 KB y
  compatibilidad con Compose/Kotlin; no se añade la dependencia a Gradle hasta
  completar justificación/verificación y autorización de implementación.
- **Componentes:** esquema declarativo propio con biblioteca local embebida en
  proyecto; composición jerárquica en DAG de definiciones (piezas derivadas)
  separada de la relación de anfitrión; reglas de anfitrión y capacidades
  cerradas de operaciones BIM tipadas (p. ej. solicitud de hueco real, solo en
  raíz) ejecutadas por el núcleo en transacciones atómicas; sin scripts ni
  mutación directa de topología.
- **Persistencia (D3 aprobada):** formato BIM nativo propio desde cero, con
  identificación de formato/versión, guardado atómico, recuperación, backups e
  integridad; persiste objetos paramétricos, parámetros, relaciones y versiones
  y reconstruye derivados. Sin migración ni compatibilidad legacy; importación
  legacy futura independiente. El nombre/identificador interno, el esquema y el
  mecanismo concreto de serialización/integridad/escritura son propuestas no
  aprobadas (§4.8.2). Medir rendimiento antes de considerar SQLite u otro
  mecanismo (requeriría aprobación de dependencia).
- **Concurrencia:** snapshots inmutables, escritor único, derivación y
  serialización fuera del hilo principal, change-sets para historial.

### 5.4 Contraste externo de la revisión v1.3, mantenido en v1.8 (consulta preliminar, no verificada localmente)

> Consulta de solo lectura realizada el 2026-12-22 sobre documentación y
> repositorios oficiales. Las versiones cambian; cualquier adopción exige fijar
> versión exacta, revisar licencia/avisos, spike y verificación en este
> proyecto. **No se ha añadido ninguna dependencia.**

| Fuente oficial / repositorio | Hecho consultado | Implicación preliminar para LaserPlan |
|---|---|---|
| Android Developers — OpenGL ES (`developer.android.com/develop/ui/views/graphics/opengl/about-opengl`) | OpenGL ES 3.0 soportado desde API 18, ES 3.1 desde API 21 y ES 3.2 desde API 24; el soporte depende de que el dispositivo implemente el pipeline y debe comprobarse en runtime (o declararse en manifest) | Contexto de capacidades gráficas Android; OpenGL ES propio no fue el motor elegido (Filament aprobado, con backend ES 3.0+/Vulkan); el soporte GPU debe verificarse en dispositivo |
| Google Filament GitHub y releases (`github.com/google/filament`, releases v1.81.2/v1.82.0 de diciembre 2026) | Apache-2.0; backends OpenGL ES 3.0+, Vulkan, Metal, WebGPU; AAR/native Android; `BUILDING.md` indica NDK 29+/Java 21 para construir desde fuentes; no es producto oficialmente soportado por Google | **Motor aprobado**; añade nativas/tamaño/NDK y no resuelve por sí solo aristas/picking CAD; versión, consumo de AAR/nativo, licencia/avisos, compatibilidad AGP/Kotlin/R8/JDK 17, 16 KB y rendimiento deben verificarse antes de tocar Gradle |
| SceneView GitHub/README (`github.com/sceneview/sceneview`, v4.82.1) | Apache-2.0; envoltorio Compose de Filament 1.77.3 + ARCore 1.57.0; minSdk 24; docs recientes declaran compileSdk 37, AGP 9.4.1, Kotlin 2.3.20+ y Gradle JDK 21 (desde 4.80.0 permite target JVM 11/21); orientado a glTF/AR | **No aprobado**; conflicto potencial con toolchain actual (JDK 17, Kotlin 2.5.0, Compose BOM 2026.12.00) y arrastre ARCore; excluido de la decisión |
| Manifold GitHub (`github.com/elalish/manifold`, v4.0.0 2026-12-09) | Apache-2.0; biblioteca C++ de mallas triangulares manifold con booleanas robustas; bindings a varios lenguajes; sin dependencias obligatorias (paralelismo TBB opcional); compilación CMake/C++ | No adoptada en v1/D11 (malla, no B-rep semántico; requiere NDK/JNI, empaquetado Android a verificar y spike; nombres topológicos no aptos como identidad); cualquier uso futuro exige caso real, ADR y aprobación de dependencia/módulo |
| Open CASCADE Technology (`github.com/Open-Cascade-SAS/OCCT`; `dev.opencascade.org/resources/licensing`, FAQ) | LGPL 2.1 con excepción OCCT desde 6.7; última versión anunciada 8.0.1 (2026-07-30); obligaciones LGPL de aviso, licencia, fuentes y posibilidad de usar/modificar la biblioteca según FAQ; soporte Android/arm64 no verificado aquí | Sobredimensionado para BIM v1 móvil; introduce NDK/JNI, tamaño y obligaciones legales; no adoptar sin requisito B-rep explícito y revisión legal |
| Android Developers — Room (`developer.android.com/jetpack/androidx/releases/room`, Room 2.8.5 y Room 3.0.x, 2026) | Apache-2.0; abstracción SQLite con generación de código/KSP; Room 3.x cambia paquete/API y exige driver SQLite/KSP | Alternativa futura solo si el benchmark del formato nativo demuestra latencia/tamaño problemáticos; añade dependencia, KSP y complejidad de migración/respaldo |
| JTS 1.20.0 (ya presente en `:geometry`) | Licencias EDL/EPL en assets y avisos del proyecto; encapsulado interno | Se mantiene para proyección 2D; no se propone como kernel 3D |

---

## 6. Roadmap BIM v1 por fases

> Las fases inferiores son **propuestas**; no se implementa ninguna en esta
> tarea. Se recomienda que las fases se numeren como `BIM-0…BIM-8` para no
> reescribir el historial F0–F6.

### 6.1 Relación con el programa F6 (D2 aprobada: congelar y absorber)

**D2 está aprobada (2026-12-22): congelar y absorber.** El programa F6 definía
F6.6–F6.9 (pilares, suelos, cubiertas, escaleras) como elementos 2D con «datos
suficientes para futuro 3D» y F6.10–F6.12 dependían de ellos. La decisión
aprobada establece:

- **Detener nuevas funcionalidades del modelo heredado** según el alcance de
  D2: no se inician nuevas entidades constructivas F6.6–F6.9 ni funcionalidades
  mayores restantes de F6.5 en el modelo legado. Solo se permiten correcciones críticas de seguridad o integridad mientras
  el legado siga distribuido; no se asume mantener el editor como dependencia
  del nuevo BIM.
- **Absorber F6.6–F6.9 en BIM-5** (suelos/losas, pilares, cubiertas, escaleras)
  y **F6.10–F6.12 en BIM-7** (mediciones/BLE, listados/informes, DXF/SVG/PDF)
  **con dependencias granulares** (§6.2.1), sin esperar fases irrelevantes.
- **F6.5 queda parcialmente completada:** F6.5.1.1 y F6.5.1.2 permanecen
  cerradas y validadas, sin reabrir fases cerradas; el resto de F6.5 no se
  implementa en el legado y sus capacidades se distribuyen en BIM (alféizar/
  verticalidad en BIM-3, componentes/divisiones declarativas conforme a D7 en
  BIM-6, listados/exportación en BIM-7) según las decisiones pendientes
  correspondientes.
- **Transición sin retención obligatoria del legado:** no existe puerta de
  paridad funcional con el editor antiguo ni obligación de mantenerlo durante
  BIM-2. El editor/modelo heredado puede retirarse o sustituirse cuando deje de
  ser necesario; solo se conserva temporalmente una parte concreta por una
  necesidad técnica u operativa demostrable. Las pruebas y CI de BIM-2 validan
  el nuevo núcleo y su vista 2D contra sus propios contratos, no una réplica del
  legado. Esta precisión no inicia implementación.

> **v1.11:** la justificación y consecuencias de D2 están en §8.2, las de D3 en
> §8.3, las de D4 en §8.4, las de D5 en §8.5, las de D6 en §8.6, las de D10 en
> §8.10, las de D11 en §8.11 y la trazabilidad F6→BIM en §8.13. D1–D11
> aprobadas en su alcance arquitectónico no tocan código, Gradle ni
> dependencias; D11 mantiene contratos y detalles técnicos pendientes y D12 está
> resuelta documentalmente (no es decisión arquitectónica ni se reabre; deuda
> KDoc heredada como tarea técnica independiente no bloqueante para BIM).

### 6.2 Fases propuestas, dependencias y aceptación

| Fase | Objetivo | Depende de | Entregables y criterios de aceptación |
|---|---|---|---|
| **BIM-0** | Contratos técnicos, diseño y evidencia experimental G0.1–G0.6 | Decisiones D1–D11 aprobadas en su alcance arquitectónico | **CERRADA 2026-12-23.** Contratos G0.1–G0.6 ratificados; corpus/harness test-only, oráculos y experimentos reproducibles integrados en `main` por PR #3 (squash `9a75f35`). CI PR #3 #139 SUCCESS (tests, lint, assembleDebug); CI push #140 se registra en `docs/BIM_0_CLOSEOUT.md`. Cierre no implementa ni certifica el kernel BIM productivo. Filament queda en BIM-4; formato nativo y proyección 2D productiva se implementan/validan en BIM-1/2; conformidad geométrica productiva se demuestra en BIM-3. |
| **BIM-1** | Núcleo espacial + formato BIM nativo + corpus de referencia | BIM-0 | `:geometry` con modelo espacial (niveles, nodos, muros, huecos, espacios, documentación, borrador), validadores, comandos/change-set, Undo/Redo generalizado; **formato BIM nativo desde cero conforme a D3** (identificación de formato/versión, integridad, validación *fail-closed*, sin migración ni compatibilidad legacy ni importador legacy embebido; nombre/identificador interno, esquema, algoritmo de integridad y estrategia de escritura/backups se decidirán y aprobarán antes de implementar, §4.8.2); proyección 2D validada con corpus BIM-0 y oráculos geométricos independientes; el legado solo podrá servir como comparación auxiliar, nunca como requisito de aceptación; pruebas JVM; sin UI nueva aún; CI oficial verde |
| **BIM-2** | Sesión y vista 2D sobre el nuevo núcleo | BIM-1 | **Sesión documental y edición 2D (D10 aprobada)** con escritor serializado, snapshots inmutables, `ChangeSet`, Undo/Redo, previsualizaciones temporales y derivación con cachés por revisión/descarte de obsoletos; estados de vista desacoplados; `PlanSceneBuilder` + `PlanCanvas` 2D; aceptación basada en contratos BIM, corpus G0.1/G0.5, invariantes topológicos, comandos/transacciones, edición 2D real sobre el modelo espacial, persistencia nativa D3, pruebas JVM/UI/Robolectric, validación física y CI+APK. No exige paridad funcional con F0–F6.5.1.2, migración de proyectos legacy, feature flag del editor antiguo ni mantenerlo integrado; la retirada/sustitución del legado se decide por necesidad técnica demostrable, sin conservar dos modelos editables |
| **BIM-3** | Enriquecimiento vertical y derivación 3D | BIM-1/2 | **Alcance D11 aprobado en su alcance arquitectónico (contratos y detalles pendientes): muros verticales, huecos y espacios.** Extensiones verticales de muros/espacios, posición vertical de huecos (con `UNSET` explícito y diagnosticado cuando falte dato), extrusión/partición de muros con huecos y encuentros 3D (bandas Z y perfiles 2D activos validados en BIM-0), sólidos de espacios, representación/proyección, BVH, picking/snapping 3D deterministas, validación de sólidos cerrados/válidos con volumen finito positivo, diagnósticos/fallback (no válidos para mediciones/cálculos), identidad por IDs BIM; sin UI 3D pulida todavía; pruebas de volúmenes, secciones, precisión y robustez |
| **BIM-4** | Vista 3D y edición bidireccional | BIM-3 + verificación BIM-0 | **Edición 3D directa en el espacio tridimensional sobre el mismo modelo central y comandos comunes (D10 aprobada)**, con estados de vista desacoplados y coherencia bidireccional; Render 3D con **Filament** tras `SpatialRenderer` (SceneView no aprobado); cámara, selección/picking, resaltado, etiquetas/HUD accesible; edición 3D de parámetros soportados (altura/base de muro, alféizar, mover nodo XY, componentes anfitriones, niveles) con los mismos comandos; coherencia bidireccional probada (incluidas ediciones de componente/anfitrión con validación atómica); rendimiento medido en dispositivo de gama media API 36 (Release) con escena de referencia; validación física; CI+APK |
| **BIM-5** | Elementos constructivos nuevos (absorbe F6.6–F6.9; D2 aprobada) | BIM-3/4 | **Alcance D11 aprobado en su alcance arquitectónico (contratos y detalles pendientes): losas/suelos, pilares, cubiertas y escaleras paramétricas** con los límites geométricos precisos de §4.3/§4.4/§8.11, como **objetos paramétricos** con parámetros, restricciones y reglas declarativas evaluadas/validadas por el núcleo BIM; relaciones con niveles/espacios, representación 2D/3D, validaciones de sólidos cerrados/válidos/volumen finito positivo, listados derivados, Undo/Redo y persistencia en el formato BIM nativo (evolución versionada a acordar si se añaden campos); sin mutación directa de topología por las entidades; pruebas y validación física. Las definiciones concretas de parámetros/reglas siguen sujetas a D11 y a autorización de implementación; D5, D6 y D10 aprobadas orientan extensión vertical de espacios, primitivas 2D separadas y sesión/vistas desacopladas |
| **BIM-6** | Componentes paramétricos inteligentes y biblioteca local (conforme a D7) | BIM-1/3 (y UI de propiedades) | **Componentes declarativos conforme a D7 (alcance D11 aprobado en su alcance arquitectónico; contratos y detalles pendientes):** esquema `laserplan-component` v1 con parámetros/derivados, **composición jerárquica declarativa (`partSlots`)** en DAG con cierre transitivo/versionado, **reglas declarativas de anfitrión**, **capacidades cerradas y solicitudes de operaciones BIM tipadas solo en raíz** (p. ej. `HOST_OPENING` con un hueco real), parser/evaluador puro seguro, validación/límites/ciclos, versionado/hash, embebido en proyecto con carga *fail-closed*, biblioteca local atómica; instancias raíz libres o anfitrionas colocables/rotables/editables en 2D/3D con detección determinista de anfitrión, validación de compatibilidad, solicitud atómica de hueco, adaptación derivada, piezas derivadas (geometría derivada por receta constructiva acotada; identidad por IDs/roles BIM, nunca índices de malla) y relaciones asociativas; actualización/rechazo ante cambios de anfitrión (mover, espesor, altura/extensión, `splitWall`, `reverseWall`, copia, eliminación) y conflictos; representación 2D/3D y caché por definición/parámetros/contexto de anfitrión/cierre; autoría mínima sin programar (plantillas/formularios); pruebas de seguridad/ciclos/límites/composición/atomicidad/anfitrión/conflictos/Undo-Redo/persistencia nativa/versiones; prohibidos scripts y mutación directa de topología |
| **BIM-7** | Documentación, mediciones, listados y exportación (absorbe F6.10–F6.12; D2 aprobada) | **Por entregable** (ver §6.2.1): base 2D BIM-1/BIM-2; ampliaciones 3D BIM-3/BIM-4; entidades nuevas BIM-5; componentes BIM-6 | Cotas semánticas 2D/3D y medidas, planificador exterior sobre proyección, listados derivados (superficies/volúmenes/materiales), BLE desacoplado y mediciones persistentes (absorbe F6.10), DXF/SVG/PDF generados desde el modelo/vistas derivadas (nunca Canvas; absorben F6.11–F6.12), pruebas de determinismo/interoperabilidad. El desglose por entregable está en §6.2.1 para no bloquear mediciones/BLE/listados/exportación base tras fases irrelevantes |
| **BIM-8** | Endurecimiento final | BIM-1..7 | Benchmark de modelos grandes y memoria, culling/LOD de render si procede sin degradar precisión de modelo, revisión R8/Release/avisos/licencias, accesibilidad y i18n completas, documentación de estado; CI oficial verde, APK Debug verificado y criterios de release futura |

#### 6.2.1 Dependencias por entregable de BIM-7

La fase BIM-7 no es un bloque monolítico: cada entregable puede iniciarse cuando
sus dependencias reales estén disponibles, sin esperar a fases que solo aportan
entidades o vistas no necesarias para ese entregable. **D2 aprobada fija que
F6.10–F6.12 se absorben en BIM-7 con estas dependencias granulares; la
planificación concreta sigue sujeta a los contratos y detalles técnicos
pendientes de D11 y a la autorización de implementación.
D1–D11 están aprobadas en su alcance arquitectónico (D11 el 22/12/2026; con
contratos y detalles técnicos pendientes) y no inician implementación.**

| Entregable BIM-7 (absorbe F6.10–F6.12) | Depende realmente de | No debe bloquearse por | Inicio y alcance |
|---|---|---|---|
| Mediciones manuales persistentes 2D (distancia/superficie/perímetro, nivel, origen, fecha/notas, anclas por ID, historial y listado) | BIM-1 (modelo espacial, identidades/anclas, persistencia nativa) + BIM-2 (sesión, comandos y vista 2D) | BIM-3, BIM-4, BIM-5, BIM-6 | Tras BIM-2; el núcleo y el listado base pueden desarrollarse sin 3D ni entidades nuevas |
| Puerto BLE desacoplado en `:app` y adaptador/pruebas sin hardware | BIM-1 (contrato de mediciones) + BIM-2 (sesión/UI para alta y trazabilidad) | BIM-3, BIM-4, BIM-5, BIM-6; el hardware real | El puerto/pruebas pueden prepararse tras BIM-1/BIM-2 y en paralelo a BIM-3–6; no se acopla a `:geometry` ni bloquea fases previas |
| Cotas semánticas 2D ampliadas (Angular/Radial/Diametral y planificador exterior sobre proyección) | BIM-1 + BIM-2 (+ entidades/anclas 2D disponibles, p. ej. círculos/arcos cuando se definan) | BIM-3/4/5/6 salvo que la cota mida sub-elementos 3D o entidades aún inexistentes | Tras BIM-2; las cotas/mediciones 3D se añaden en el entregable siguiente |
| Cotas y mediciones asociativas 3D | BIM-1 + BIM-2 + BIM-3 + BIM-4 | BIM-5/BIM-6 salvo que midan sus entidades | Tras BIM-4; reutiliza resolutores y estados `OK/ORPHANED/INVALID` |
| Listados base 2D: habitaciones, superficies/perímetros, puertas/ventanas y materiales de entidades existentes | BIM-1 + BIM-2 | BIM-3/4/5/6 | Tras BIM-2; fórmulas únicas compartidas con exportación; los volúmenes/entidades nuevas se añaden incrementalmente |
| Listados de nuevas entidades constructivas (suelos/losas, cubiertas, pilares, escaleras) y volúmenes/superficies netas 3D | BIM-1 + BIM-2 + BIM-3 + BIM-4 + BIM-5 según entidad | BIM-6 | Tras BIM-5 (y BIM-3 para derivación); cada entidad habilita su listado sin esperar componentes |
| Listados de componentes y cantidades/materiales derivados de componentes | BIM-1 + BIM-2 + BIM-6 (+ BIM-3 si requiere volúmenes/sólidos) | BIM-4 salvo interacción 3D; BIM-5 salvo entidades compartidas | Tras BIM-6; **no** bloquea los listados base |
| Informes técnicos base | Listados que agregue: base BIM-1/BIM-2; ampliaciones BIM-3/5/6 según alcance | Fases no incluidas en el informe | Incremental: informe base tras listados base; informe completo tras BIM-5/BIM-6 |
| Exportación DXF 2D base (muros, huecos, habitaciones, capas, niveles, cotas) | BIM-1 + BIM-2 (vistas derivadas/esquema 2D) | BIM-3/4/5/6 | Tras BIM-2; el escritor puede prototiparse contra escenas derivadas y ampliarse con entidades BIM-5 y bloques/geometría de componentes BIM-6; sin DXF 3D en v1 |
| Exportación SVG 2D base (grupos/capas, geometría, textos, estilos) | BIM-1 + BIM-2 | BIM-3/4/5/6 | Tras BIM-2; ampliación incremental con BIM-5/BIM-6; sin recursos externos/scripts |
| Exportación PDF vectorial 2D base (hojas por nivel/escala, cajetín, norte/leyenda, cotas y listados base) | BIM-1 + BIM-2 + listados base | BIM-3/4/5/6 salvo contenido solicitado | Tras BIM-2 y listados base; anexos/entidades nuevas se incorporan cuando BIM-5/BIM-6 estén disponibles |
| Ampliación de DXF/SVG/PDF a nuevas entidades y componentes | BIM-5 (suelos/cubiertas/pilares/escaleras) y BIM-6 (componentes) | BIM-4 salvo que se exporten vistas 3D (fuera de v1) | Tras cada fase de entidad correspondiente |
| Exportación 3D/IFC/glTF | Fuera de alcance de BIM v1 (D11) | — | Requiere ADR/alcance posterior |

**Regla de no bloqueo:** BLE, mediciones manuales 2D, cotas 2D ampliadas,
listados base y exportación DXF/SVG/PDF 2D **no requieren** BIM-3/BIM-4/BIM-5/
BIM-6 completos; pueden entregarse en incrementos tras BIM-2. Los entregables
que midan o exporten entidades nuevas se habilitan cuando exista su fase, sin
retrasar los anteriores.

> **Nota de estado (v1.11):** D1–D11 están aprobadas en su alcance
> arquitectónico (D11 aprobada el 22/12/2026; contratos y detalles técnicos no
> definidos pendientes de validación y desarrollo por fases; la aprobación no
> autoriza implementación/código/dependencias/Gradle). **D2 aprobada** congela
> nuevas funcionalidades del modelo heredado y absorbe F6.6–F6.9 en BIM-5 y
> F6.10–F6.12 en BIM-7 con las dependencias granulares de §6.2.1; F6.5 queda
> parcialmente completada sin reabrir fases cerradas; el editor heredado es
> opcional y no existe puerta de paridad funcional BIM-2. **D3 aprobada** fija el
> formato BIM nativo desde cero sin migración ni compatibilidad legacy; los
> detalles técnicos concretos son propuestas no aprobadas (§4.8.2, §8.3).
> **D4 aprobada** fija la posición vertical de huecos relativa a `zBase`
> (incluyendo `baseOffsetMm`), puertas/pasos `Defined(0)`, ventanas con alféizar
> explícito, datos antiguos `UNSET`, validación de límites/compatibilidad por el
> núcleo BIM (rechazo de la operación o diagnóstico según el tipo de
> modificación), conservación relativa y revalidación al cambiar el muro sin
> modificaciones geométricas silenciosas; sus detalles de implementación quedan
> pendientes (§8.4). **D5 aprobada** fija la extensión vertical de espacios con
> `LevelHeight` derivada, `Unconnected(heightMm)` opcional, independencia
> vertical entre muros y espacios, diagnósticos no bloqueantes y ausencia de
> ajustes geométricos automáticos; sus detalles técnicos quedan pendientes
> (§8.5). **D6 aprobada** fija la separación entre elementos BIM y primitivas
> gráficas 2D: persistencia diferenciada, edición 2D, sin sólidos 3D, sin
> modificar topología y sin conversión automática a elementos BIM; detalles
> técnicos pendientes (§8.6). **D10 aprobada** fija la sesión única y vistas
> desacopladas con los siete acuerdos de modelo central, vistas editables,
> bidireccionalidad, comandos comunes, estados desacoplados, coherencia
> transaccional y migración gradual BIM-2 (2D)/BIM-4 (3D) sin reescritura
> completa; detalles técnicos pendientes (§8.10). Ninguna fase se inicia ni
> modifica código/Gradle por esta
> revisión; las aprobaciones no autorizan implementación y las fases se
> ejecutarán solo con autorización expresa.

**Criterios transversales de aceptación:**

- Cada fase: `:geometry:test`, `:app:testDebugUnitTest`, lint y `assembleDebug`
  verdes en CI oficial; APK Debug verificado; pruebas nuevas y de regresión;
  `:geometry` puro y JTS encapsulado; mm internos; sin dependencias/módulos sin
  aprobación; sin persistir derivados; comandos atómicos con validación y
  Undo/Redo; formato BIM nativo probado (round-trip, identificación de formato/
  versión, integridad, corrupción, truncado, versión futura, atomicidad,
  recuperación/backups y paridad 2D); UI honesta/accesible; validación física
  cuando aplique. Las
  operaciones solicitadas por componentes se ejecutan solo mediante contratos
  tipados/validados por el núcleo en una transacción atómica, sin scripts ni
  escritura directa de topología; las pruebas cubren detección de anfitrión,
  compatibilidad, conflictos, ciclos, composición DAG/cierre/hashes,
  cambios/eliminación de anfitrión, definiciones ausentes/corruptas,
  verticalidad de huecos (D4 aprobada, con detalles de implementación
  pendientes) y de espacios (D5 aprobada, con detalles técnicos pendientes), y
  determinismo. BIM-7 se acepta por
  entregables con sus dependencias reales (§6.2.1), no como bloque monolítico.
- No se confunde benchmark JVM con FPS Android; la medición de frame time/jank
  3D requiere dispositivo/emulador API 36 Release y se registra como evidencia
  separada.

---

## 7. Riesgos técnicos, compatibilidad y estrategia de transición y persistencia

### 7.1 Riesgos

| Riesgo | Probabilidad/impacto | Mitigación propuesta |
|---|---|---|
| Big-bang fallido del modelo/UI | Alta/Alto | Construcción incremental del núcleo y de sus vistas mediante contratos BIM-0, pruebas por fase, snapshots/revisiones y CI; no crear un segundo modelo editable ni un migrador legacy embebido; retirar el legado solo si una dependencia técnica concreta exige conservarlo temporalmente |
| Pérdida de precisión/robustez en 3D | Media/Alto | Geometría constructiva propia acotada en Kotlin/JVM (`Double`, mm, tolerancias centralizadas); sin booleanas 3D generales, B-rep general, malla libre ni dependencias nativas en v1; validación de sólidos cerrados/válidos con volumen finito positivo; fallback diagnóstico no válido para mediciones/cálculos; pruebas de regresión/numéricas y spike BIM-0 de encuentros 3D (bandas Z y perfiles 2D activos) con bases/alturas distintas, `baseOffsetMm`, terminaciones y huecos próximos |
| Cotas/anclas rotas por cambio de kernel | Media/Alto | Referencias semánticas por rol (nunca índices de malla); estados `ORPHANED/INVALID`; paridad/contrato de anclas F3/F4 (y futura importación legacy independiente si se aprueba); nunca inventar valores |
| Complejidad/explosión de componentes paramétricos | Media/Medio | Formato declarativo acotado, capacidades cerradas, sin scripts, límites de complejidad y de DAG de composición (profundidad/ancho/piezas), versionado por hash y cierre transitivo, validación estricta de reglas de anfitrión/solicitudes y pruebas de casos límite/abusivos |
| Desincronización componente–anfitrión o mutación silenciosa | Media/Alto | El componente solo propone reglas/solicitudes; el núcleo valida y ejecuta en transacción atómica; `Opening` y anfitrión son fuente única; composición en DAG con piezas puras y cierre de hashes; matriz determinista de cambios/conflictos (§4.5); rechazo *fail-closed* ante incompatibilidad, ambigüedad, ciclo o determinismo roto; pruebas de cambios/borrado de anfitrión, composición y carga corrupta |
| Coste y rendimiento en móvil (memoria, 60fps, APK) | Alta/Medio | Snapshots inmutables y delta history; derivación/caché fuera del hilo principal; BVH; origen local float; presupuesto medido en dispositivo temprano; no optimizar a ciegas |
| Concurrencia entre edición, derivación, render y autosave | Media/Alto | Escritor único + revisiones + descarte de derivados obsoletos + cola FIFO de proyecto; render solo consume escena inmutable; pruebas de estrés |
| Corrupción/pérdida del proyecto nativo o incompatibilidad de versión | Baja/Alto | Formato BIM nativo desde cero con identificación de formato/versión, guardado atómico, recuperación, backups e integridad (D3), rechazo de formatos legacy/ajenos y versiones no soportadas, sin modificar archivos ni el proyecto activo; nunca se sobrescribe el último válido. Los mecanismos concretos de integridad, escritura y backups se decidirán y aprobarán antes de implementar (§4.8.2). Futura importación legacy independiente no contamina la carga nativa |
| Falta de datos o desajuste vertical para 3D fiel (alféizar, altura de espacio) | Alta/Medio | Modelar ausencia explícita (`UNSET`, D4 aprobada) sin inventar valores; `sill` relativo a `zBase` incluyendo `baseOffsetMm`; validación de límites y compatibilidad por el núcleo BIM (rechazo o diagnóstico según el tipo de modificación) y revalidación al cambiar el muro sin modificaciones silenciosas; tratamiento 3D/diagnóstico concreto de `UNSET` como detalle pendiente; D5 aprobada: extensión vertical de espacios independiente de muros, diagnósticos no bloqueantes sin autoajuste (nombres/tolerancias concretos pendientes); permitir completar al usuario; 2D sigue funcionando |
| Acoplamiento/regresión de UI monolítica | Alta/Medio | Extracción gradual de políticas puras, escenas y sesión; pruebas de paridad; no reescribir toda la UI de golpe sin red de seguridad |
| Dependencia nativa con problemas de licencia/tamaño/AGP/R8 | Media/Medio | Motor Filament aprobado pero no añadido aún; mantener núcleo sin dependencias; verificación previa de versión/licencia/avisos/NDK/JDK/16 KB/R8/CI/tamaño y actualización de `THIRD_PARTY_NOTICES`/assets antes de incorporar a Gradle; justificar cualquier módulo/dependencia nueva |
| Conflicto con el programa F6 y trabajo duplicado | Media/Medio | **D2 aprobada (congelar y absorber):** detener nuevas funcionalidades del modelo heredado; absorber F6.6–F6.9 en BIM-5 y F6.10–F6.12 en BIM-7 con dependencias granulares; F6.5 parcialmente completada sin reabrir fases cerradas; no mantener el editor por una paridad funcional que no es requisito |
| Deriva documental (como la detectada) | Alta/Bajo-Medio | Tareas de cierre con evidencia Git/CI/validación; no declarar fases cerradas sin registro; este documento no modifica el estado oficial |
| Coordenadas grandes/float y dispositivos GL diversos | Media/Medio | Cálculo en Double; origen local; mitigaciones shader; matriz de dispositivos; fallback si GL no cumple requisitos; medir en API 26+ representativos |

### 7.2 Compatibilidad

- **Proyectos BIM nativos:** el formato BIM nativo se define desde cero y no
  abre ni migra `laserplan-plan` v1–v5. Los archivos/proyectos legacy existentes
  permanecen intactos y separados del formato BIM, pero el nuevo runtime no
  tiene obligación de mantener el editor antiguo ni de abrir esos proyectos.
  No se modifican ni se mezclan al usar el núcleo BIM. La identificación de formato y versión es
  obligatoria; el rechazo de versiones no soportadas o formatos ajenos y la
  política de evolución concreta del formato nativo se detallan como propuestas
  pendientes de aprobación (§4.8.2). Si una versión nativa posterior cambia el
  esquema, requerirá migración explícita entre versiones nativas acordada
  entonces.
- **Importación legacy:** la futura importación de proyectos
  `laserplan-plan` v1–v5 será un flujo independiente, explícito y sujeto a
  diseño/aprobación propios; no forma parte de la carga ni de la biblioteca
  nativa y no se declara implementada.
- **API Android:** `minSdk 26`, `compileSdk 37.2`, `targetSdk 36`; mantener
  offline y sin permisos nuevos. Filament (motor aprobado) y su backend ES 3.0+/
  Vulkan deben verificarse en dispositivo/emulador, con compatibilidad de
  toolchain/NDK/R8/16 KB y fallback documentado a 2D si el dispositivo no
  soporta la ruta 3D.
- **Toolchain:** sin cambios de AGP/Kotlin/Compose/JDK en BIM v1; nuevas
  dependencias solo tras spike y con justificación de licencia/R8/CI.
- **Formato/exportación:** DXF/SVG/PDF siguen siendo 2D (por nivel/proyección)
  y se generan desde el modelo; 3D/IFC/glTF no forman parte de v1 salvo
  decisión posterior.

### 7.3 Estrategia de transición y persistencia

> Estrategia sujeta a los contratos y detalles técnicos pendientes de D11 y a
> autorización de implementación; **D1–D11 están aprobadas en su alcance
> arquitectónico** (D11 el 22/12/2026): D2 fija congelar
> el alcance del modelo heredado y absorber F6.6–F6.9/F6.10–F6.12 en
> BIM-5/BIM-7; D3 fija el formato BIM nativo desde cero, sin migración ni
> compatibilidad legacy; D4 fija la verticalidad de huecos relativa a `zBase`
> con `Defined(0)` en puertas/pasos, alféizar explícito en ventanas, `UNSET` en
> datos antiguos sin valor, validación de límites y compatibilidad por el núcleo
> BIM (rechazo de la operación o diagnóstico según el tipo de modificación) y
> revalidación al cambiar el muro; D5 fija la extensión vertical de espacios con
> `LevelHeight` derivada, `Unconnected(heightMm)` opcional, independencia
> vertical entre muros y espacios, diagnósticos no bloqueantes y ausencia de
> ajustes geométricos automáticos; D6 fija la separación entre elementos BIM y
> primitivas gráficas 2D (persistencia diferenciada, edición 2D, sin sólidos 3D,
> sin modificar topología y sin conversión automática a elementos BIM); D10 fija
> la sesión única y vistas desacopladas (modelo central único, ambas vistas
> editables, edición bidireccional, comandos comunes, estados desacoplados,
> coherencia transaccional y migración gradual BIM-2/BIM-4 sin reescritura
> completa); D11 fija el alcance geométrico 3D v1 (alternativa 1 precisada;
> contratos y detalles técnicos pendientes). Los contratos y detalles técnicos
> no definidos de D3/D4/D5/D6/D10/D11 quedan pendientes de validación y
> desarrollo por fases. La
> aprobación de D11 no autoriza por sí misma implementación, código,
> dependencias ni cambios de Gradle; no inicia código ni modifica Gradle; el
> el editor heredado es opcional y solo se conserva temporalmente por necesidad
> técnica u operativa demostrable; no existe puerta de paridad BIM-2.

1. **Aplicar D2 aprobada (congelar y absorber):** detener nuevas
   funcionalidades del modelo heredado según el alcance de D2; absorber
   F6.6–F6.9 en BIM-5 y F6.10–F6.12 en BIM-7 con dependencias granulares
   (§6.2.1); F6.5 queda parcialmente completada sin reabrir fases cerradas;
   el editor/modelo heredado no tiene obligación de permanencia ni puerta de
   paridad BIM-2.
2. **Aplicar D3 aprobada (formato nativo desde cero):** construir en paralelo el
   `ProjectModel` espacial y el formato BIM nativo conforme al alcance aprobado
   (identificación de formato/versión, integridad, guardado atómico,
   recuperación y backups), decidiendo y aprobando previamente los detalles
   técnicos concretos (nombre/identificador interno, esquema, serialización,
   algoritmo de integridad, escritura y backups; §4.8.2). **No** se implementa
   cadena de migración legacy ni importador legacy en la carga nativa; el
   formato legacy `laserplan-plan` v5 permanece intacto en el editor legado.
3. **Comparación geométrica 2D de referencia:** el corpus BIM-0 y oráculos
   independientes validan unión, recorte, habitaciones, símbolos, cotas y áreas
   del nuevo núcleo; los datos del motor legado pueden utilizarse como evidencia
   auxiliar para investigar diferencias, pero no constituyen una puerta de
   paridad funcional ni condicionan la aceptación o retirada del editor antiguo.
   Una futura importación legacy independiente podrá aportar corpus adicional
   cuando se diseñe y apruebe, sin acoplarse al formato nativo.
4. **Conexión de la sesión:** la vista 2D nueva consume directamente el núcleo
   BIM mediante comandos comunes. No mantiene acceso editable al modelo legado,
   no necesita un feature flag de retorno y no mezcla documentos legacy con el
   formato nativo; los proyectos se identifican y almacenan por separado.
5. **Persistencia nativa segura:** documento nativo inválido, corrupto,
   truncado, con integridad incorrecta, formato ajeno o versión no soportada →
   error sin tocar archivos ni proyecto activo; guardado nativo atómico con
   recuperación y backup conforme a los mecanismos concretos que se aprueben.
6. **Importación legacy futura independiente:** solo si se autoriza un flujo
   separado con diseño propio; leerá documentos legacy y producirá un proyecto
   nativo validado mediante operaciones del núcleo, conservando los archivos de
   origen; no añade compatibilidad ni migración al cargador nativo.
7. **Retirada del legado:** no está condicionada a paridad funcional. Retirar o
   sustituir el runtime heredado cuando deje de ser necesario para el alcance
   aprobado; si una dependencia concreta obliga a conservar una parte, justificar
   su alcance y plazo. El código histórico sigue disponible en Git; los archivos
   legacy no se sobrescriben ni se cargan como formato BIM nativo.
8. **Rollback:** una vuelta operativa a una versión anterior puede utilizarse
   como contingencia de despliegue, pero no obliga a integrar o mantener el editor
   antiguo en el nuevo runtime. Los proyectos nativos tienen principal/backup/
   recuperación propios y nunca sobrescriben archivos legacy.

---

## 8. Decisiones arquitectónicas BIM

### 8.0 Estado de las decisiones (2026-12-22)

**Aprobadas por el usuario (decisión arquitectónica; no autoriza por sí sola
implementación, cambios de código/Gradle ni añadir dependencias sin
justificación y verificación):**

| Decisión | Estado y alcance aprobado |
|---|---|
| **D1** | **APROBADA.** El **modelo BIM espacial 3D** es la única fuente de verdad; las escenas y representaciones geométricas derivadas son de solo lectura, y las vistas 2D y 3D editan el mismo modelo mediante comandos comunes (los cambios se reflejan al regenerar las vistas desde la nueva revisión; sin edición directa de escenas ni sincronización directa entre vistas). La geometría es independiente de Android (`:geometry` puro), con unidades internas en milímetros y topología compartida. El modelo 2D legado es transitorio; su transición se rige por D2 aprobada. |
| **D2** | **APROBADA (congelar y absorber).** Detener nuevas funcionalidades del modelo heredado según su alcance; absorber **F6.6–F6.9 en BIM-5** y **F6.10–F6.12 en BIM-7** con dependencias granulares (§6.2.1); **F6.5 queda parcialmente completada** (F6.5.1.1/F6.5.1.2 cerradas y no reabiertas; resto no implementado/congelado); no exigir permanencia del editor/modelo heredado ni puerta de paridad funcional en **BIM-2**. La aprobación no inicia implementación ni modifica Gradle/código. |
| **D3** | **APROBADA (formato BIM nativo desde cero).** Formato BIM nativo propio, sin migración ni compatibilidad legacy (`laserplan-plan` v1–v5 no se lee ni migra en la carga nativa); identificación de formato/versión; persistencia offline con guardado atómico, recuperación, backups e integridad; objetos paramétricos, parámetros, relaciones y versiones como datos persistentes; geometría derivada reconstruible; importación legacy futura independiente. **Los detalles técnicos concretos** (nombre/identificador interno, esquema de campos, serialización, algoritmo de integridad, estrategia de escritura/backups/recuperación) **son propuestas no aprobadas** (§4.8.2, §8.3). No inicia implementación ni modifica Gradle/código. |
| **D4** | **APROBADA (posición vertical de huecos nativos).** `sillHeightMm` relativo a la base real del muro (`zBase = level.elevationMm + wall.baseOffsetMm`, incluyendo `baseOffsetMm`), no al datum del nivel; puertas y pasos con `Defined(0)`; ventanas con alféizar explícito; datos antiguos sin valor como `UNSET` (sin inventar medidas, conservando apertura y símbolo 2D); validación de límites (`sillHeightMm` finito y `>= 0`, `heightMm > 0`, `sillHeightMm + heightMm <= zTop - zBase` con tolerancia geométrica explícita) y de compatibilidad por el núcleo BIM, que según el tipo de modificación rechaza la operación o emite un diagnóstico; conservación de la posición relativa y revalidación al cambiar el muro; sin modificaciones geométricas silenciosas. **Detalles de implementación pendientes** (representación/DTO/serialización, identificadores exactos de diagnóstico, UI guiada, tolerancia literal, criterio concreto de rechazo o diagnóstico, tratamiento/representación 3D de huecos `UNSET` y pruebas; §8.4). No inicia implementación ni modifica Gradle/código. |
| **D5** | **APROBADA (extensión vertical de espacios).** `LevelHeight` derivada de la altura del nivel (sin persistir una altura artificial) y `Unconnected(heightMm)` opcional; independencia vertical entre muros y espacios; diagnósticos derivados no bloqueantes ante desajustes verticales; ausencia de ajustes geométricos automáticos (sin recortar, estirar, desplazar ni asignar alturas automáticamente). **Detalles técnicos pendientes** (representación/DTO/serialización, plano base y fórmulas propuestas, identificadores/mensajes/tolerancias exactas de diagnóstico, invalidez dura, volumen/superficies y convenciones, UI/listados y pruebas; §8.5). No inicia implementación ni modifica Gradle/código. |
| **D6** | **APROBADA (separación de primitivas gráficas 2D).** Las primitivas gráficas 2D permanecen separadas de los elementos BIM: persistencia diferenciada, edición 2D y ausencia de sólidos 3D, modificaciones de topología y conversiones automáticas a elementos BIM. **Detalles técnicos pendientes** (tipo/campos/DTO/serialización de la persistencia diferenciada, conjunto exacto de primitivas, tratamiento de estilos/capas, render/selección/leyenda/listados/exportación, mapeo legacy futuro y pruebas; §8.6). No inicia implementación ni modifica Gradle/código. |
| **D7** | **APROBADA en su alcance arquitectónico.** Componentes paramétricos **declarativos, seguros y controlados transaccionalmente por el núcleo BIM**: sin scripts ni manipulación directa de topología/modelo; operaciones BIM tipadas autorizadas, validadas y ejecutadas de forma atómica/determinista; relaciones asociativas y composición jerárquica declarativa en DAG según la especificación de §4.5. El detalle numérico/límites y la implementación quedan sujetos a validación en BIM-6; no se aprueban capacidades fuera de la lista cerrada. |
| **D8** | **APROBADA.** **Filament** es el motor 3D de LaserPlan, manteniendo la frontera **`SpatialRenderer`**. **SceneView no está aprobado.** La elección no añade la dependencia ni modifica Gradle por sí sola: versión, licencia/avisos, NDK/JDK, integración AAR/nativa, R8/16 KB, tamaño APK, CI y rendimiento en dispositivo quedan pendientes de verificación y justificación antes de implementar. |
| **D9** | **APROBADA.** Mantener inicialmente los módulos **`:app` y `:geometry`**; cualquier módulo o dependencia nueva debe justificarse (necesidad, licencia, CI/R8/tamaño) y aprobarse antes de crearse/añadirse. No se crea ningún módulo en esta revisión. |
| **D10** | **APROBADA (sesión única y vistas desacopladas).** Alternativa 1: modelo central único (un único documento BIM espacial 3D fuente de verdad; sin modelos geométricos editables independientes 2D/3D); ambas vistas editables (planta y 3D crean/modifican los mismos elementos BIM, incluida edición 3D directa); edición bidireccional sobre los mismos identificadores/parámetros/relaciones/geometría; comandos comunes y validaciones del núcleo BIM sin modificar directamente la topología constructiva; estados de vista desacoplados (cámara, selección, herramientas y configuración visual propios sin duplicar el modelo); coherencia transaccional (sesión única, escritor serializado, comandos/transacciones, `ChangeSet`, Undo/Redo, previsualizaciones temporales, derivaciones por revisión y descarte de obsoletos); migración gradual (BIM-2 sesión documental + edición 2D; BIM-4 edición 3D; editor legado opcional y temporal, solo por necesidad demostrable, sin puerta de paridad BIM-2 ni doble modelo; sin reescritura completa). **Detalles técnicos pendientes** (APIs/clases, `ChangeSet`/historial, cola/concurrencia, caché/derivación, estados de vista, migración incremental y pruebas; §8.10). Decisión arquitectónica: no declara funcionalidades implementadas ni autoriza código, dependencias o Gradle. |
| **D11** | **APROBADA en su alcance arquitectónico (aprobación expresa del usuario, 22/12/2026).** Alternativa 1: geometría constructiva propia en Kotlin/JVM y JTS 1.20.0 encapsulado solo para 2D, `Double`, milímetros y tolerancias centralizadas; muros verticales, huecos, espacios, losas, pilares, cubiertas y escaleras paramétricas; componentes declarativos conforme a D7; implementación gradual BIM-3/BIM-5/BIM-6; encuentros 3D con bandas Z y perfiles 2D activos (L/T/cruzados/oblicuos, distintas bases/alturas, `baseOffsetMm`, terminaciones y huecos próximos) validados en BIM-0; sólidos cerrados/válidos con volumen finito positivo, identidad por IDs BIM y fallback diagnóstico no válido para mediciones/cálculos; límites precisos; sin `SolidKernel` abstracto, OCCT/Manifold/nativas, B-rep general, booleanas 3D generales, malla libre ni IFC (fuera de D11). **Contratos y detalles técnicos no definidos pendientes de validación y desarrollo por fases** (§8.11). La aprobación no autoriza por sí misma implementación, código, dependencias ni cambios de Gradle. |

**Decisiones arquitectónicas:** no hay decisiones D pendientes de aprobación:
D1–D11 están aprobadas en su alcance arquitectónico. Los contratos y detalles
técnicos no definidos de D3/D4/D5/D6/D10/D11 siguen pendientes de validación y
desarrollo por fases; no constituyen una decisión pendiente y no autorizan
implementación, código, dependencias ni cambios de Gradle. En particular:
- **D11** fue aprobada expresamente por el usuario el 22/12/2026 en su alcance
  arquitectónico (alternativa 1 precisada en §0.1.1/§0.1.3/§8.11), sin alterar
  su alcance; sus contratos y detalles técnicos no definidos siguen pendientes.
- **D12** no es una decisión arquitectónica: queda registrada como resuelta
  documentalmente en v1.1 y no se reabre. La deuda KDoc heredada del código
  legado es una tarea técnica independiente, no bloqueante para BIM, fuera de
  D12 y no ejecutada en esta tarea documental.

| ID | Decisión | Recomendación propuesta | Alternativa / impacto |
|---|---|---|---|
| **D1** (**aprobada**) | Sustituir el núcleo 2D por un modelo espacial paramétrico como fuente de verdad, reutilizando algoritmos 2D | **Aprobada:** modelo BIM espacial 3D único, vistas 2D/3D editables, geometría independiente de Android/mm/topología compartida | Evolución incremental de `GeometryModel`: menor cambio inicial, pero arrastra deuda y acoplamiento a 3D |
| **D2** (**aprobada**) | Relación con F6.5/F6.6–F6.12: congelar y absorber | **Aprobada:** detener nuevas funcionalidades del modelo heredado; absorber F6.6–F6.9 en BIM-5 y F6.10–F6.12 en BIM-7 con dependencias granulares (§6.2.1); F6.5 parcialmente completada sin reabrir fases cerradas; editor heredado opcional, sin puerta de paridad BIM-2 | Completar F6.6–F6.12 en el modelo actual y luego migrar: mayor coste y doble implementación; no aprobada |
| **D3** (**aprobada**) | Formato de persistencia y política de datos | **Aprobada:** formato BIM nativo propio **desde cero**, sin migración ni compatibilidad legacy; identificación de formato/versión; persistencia offline con guardado atómico, recuperación, backups e integridad; objetos paramétricos, parámetros, relaciones y versiones persistentes; geometría derivada reconstruible; importación legacy futura independiente. **Propuestas no aprobadas:** nombre/identificador interno, esquema, serialización, algoritmo de integridad, estrategia concreta de escritura/backups | Migrar `laserplan-plan` a v6: descartado por D3 (mezcla formatos/legacy y complica la fuente única). SQLite/Room: aplazado hasta benchmark del formato nativo y aprobación de dependencia |
| **D4** (**aprobada**) | Posición vertical de huecos nativos | **Aprobada:** `sillHeightMm` relativo a la base real del muro `zBase = level.elevationMm + wall.baseOffsetMm` (incluye `baseOffsetMm`), no al datum del nivel; rango local `[sill, sill+height]` y rango mundo derivado `[zBase+sill, zBase+sill+height]`; puertas/pasos `Defined(0)`; ventanas con alféizar explícito; datos antiguos sin valor `UNSET` (2D operativo, sin alféizar inventado); validación `sill` finito y `>= 0`, `height>0`, `sill+height <= zTop-zBase` con tolerancia explícita; el núcleo BIM valida límites y compatibilidad y, según el tipo de modificación, rechaza la operación o emite un diagnóstico; conservación de posición relativa y revalidación al cambiar `baseOffsetMm`/extensión del muro; sin modificaciones geométricas silenciosas. **Detalles de implementación pendientes:** representación/DTO/serialización, identificadores/mensajes exactos de diagnóstico, UI guiada, tolerancia literal, criterio concreto de rechazo o diagnóstico, tratamiento/representación 3D de huecos `UNSET` y pruebas (§8.4) | Asignar un valor por defecto (p. ej. 900 mm) inventa una medida; medir desde el datum del nivel desacopla el hueco del `baseOffsetMm` del muro; exigir entrada al importar bloquearía esa apertura |
| **D5** (**aprobada**) | Altura/volumen de espacios | **Aprobada:** extensión vertical de espacios con `LevelHeight` derivada de la altura del nivel (sin persistir una altura artificial) y `Unconnected(heightMm)` opcional; independencia vertical entre muros y espacios; diagnósticos derivados no bloqueantes ante desajustes; ausencia de ajustes geométricos automáticos. **Detalles técnicos pendientes:** representación/DTO/serialización, plano base y fórmulas (p. ej. `zBaseSpace`, `zTopSpace`), identificadores/mensajes/tolerancia de diagnóstico (`SPACE_VERTICAL_*` propuestos), invalidez dura, volumen/superficies y convenciones brutas/netas, futura referencia a forjado/cubierta, UI/listados y pruebas (§8.5) | Fijar una altura constante artificial: duplica/desincroniza. Dejar sin volumen hasta definir: 2D funciona, 3D más pobre. Recortar/estirar muros o espacios automáticamente: mutación silenciosa rechazada (D5 aprobada) |
| **D6** (**aprobada**) | Clasificación de primitivas de dibujo (punto/segmento/rectángulo/círculo) | **Aprobada:** separación entre elementos BIM y primitivas gráficas 2D: persistencia diferenciada, edición 2D y ausencia de sólidos 3D, modificaciones de topología y conversiones automáticas a elementos BIM. **Detalles técnicos pendientes:** tipo/campos/DTO/serialización, conjunto exacto de primitivas, estilos/capas, render/selección/leyenda/listados/exportación, mapeo legacy futuro y pruebas (§8.6) | Convertirlas automáticamente a elementos BIM rechazado (semántica incorrecta y ruido); eliminarlas pierde datos/dibujo 2D; conversión explícita futura fuera de D6 |
| **D7** (**aprobada**) | Alcance de componentes paramétricos v1 | **Aprobada:** componentes declarativos, seguros y controlados transaccionalmente por el núcleo BIM; especificación de composición jerárquica en DAG (`partSlots`, piezas derivadas), anfitrión nativo/raíz, capacidades cerradas y cierre transitivo versionado; implementación pendiente | Permitir scripts/booleanas libres o mutación directa de topología: rechazado. Componentes como anfitriones: prohibido. Mantener componentes hoja del v1.1: no cubre ensamblajes/puertas/ventanas inteligentes |
| **D8** | Estrategia de render 3D (**APROBADA: Filament**) | **Filament** como motor 3D manteniendo la interfaz `SpatialRenderer`; SceneView **no aprobado**; sin añadir dependencia/Gradle sin justificación/verificación pendiente | OpenGL ES 3.x propio (no elegido) y SceneView (no aprobado); Filament añade nativas/tamaño/NDK/versión/R8 a verificar antes de implementar |
| **D9** (**aprobada**) | Módulos Gradle | **Aprobada:** mantener inicialmente `:geometry` + `:app` con paquetes por subsistema; justificar y aprobar cualquier módulo/dependencia nueva | Crear módulos nuevos ahora: coste CI sin necesidad medida; solo justificar con NDK/JNI o aislamiento comprobado |
| **D10** (**aprobada**) | Refactor de sesión/UI y concurrencia | **Aprobada (alternativa 1):** sesión única y vistas desacopladas preparadas para edición 2D/3D y crecimiento BIM; modelo central único; ambas vistas editables; edición bidireccional; comandos comunes; estados desacoplados sin duplicar modelo; coherencia transaccional (`ChangeSet`, Undo/Redo, previsualizaciones, derivaciones por revisión y descarte de obsoletos); migración gradual BIM-2 (2D) y BIM-4 (3D) sin reescritura completa. **Detalles técnicos pendientes:** APIs/clases, `ChangeSet`/historial, cola/concurrencia, caché/derivación, estados de vista, migración incremental y pruebas | Ampliar los monolitos actuales o reescribir todo el editor: no elegidos (deuda/riesgo o pérdida de paridad); decisión arquitectónica sin implementación ni autorización de código/Gradle |
| **D11** (aprobada en su alcance arquitectónico el 22/12/2026; contratos y detalles técnicos pendientes) | Alcance geométrico 3D v1 | **Aprobada (alternativa 1):** geometría constructiva propia en Kotlin/JVM y JTS encapsulado para 2D, `Double`, mm y tolerancias centralizadas; muros verticales, huecos con verticalidad relativa a `zBase`, espacios, losas, pilares, cubiertas y escaleras paramétricas con límites precisos; componentes declarativos conforme a D7; gradual BIM-3/BIM-5/BIM-6; encuentros 3D con bandas Z y perfiles 2D activos (L/T/cruzados/oblicuos, distintas bases/alturas, `baseOffsetMm`, terminaciones y huecos próximos; validación BIM-0); sólidos cerrados/válidos con volumen finito positivo, identidad por IDs BIM, fallback no válido para mediciones/cálculos; sin `SolidKernel` abstracto, OCCT/Manifold/nativas, B-rep general, booleanas 3D generales, malla libre ni IFC (interoperabilidad IFC fuera de D11) | Formas libres/B-rep: requiere kernel pesado (Manifold/OCCT) y más tiempo; posponer fuera de v1/D11 |
| **D12** (**no es decisión arquitectónica; resuelta documentalmente en v1.1, no se reabre**) | Cierre documental de F6.5.1.2 y correcciones de estado | Registrados CI/APK y validación física confirmada; actualizados `AGENTS.md`, `docs/PROJECT_STATUS.md`, `docs/history/PLAN_EDITOR_2D.md` y `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`. La deuda KDoc heredada (`PlanDocumentDto` «esquema 4»/`PlanCodec.encode` «esquema v3») se identifica como tarea técnica independiente no bloqueante para BIM, fuera de D12 y no ejecutada en esta tarea documental | No reabrir D12 como decisión arquitectónica; la deuda KDoc heredada no bloquea BIM ni autoriza código por sí sola |

> **Estado de decisiones (v1.11):** D1–D11 están **aprobadas** en su alcance
> arquitectónico en el alcance de §8.0 (D11 aprobada expresamente por el usuario
> el 22/12/2026; alternativa 1 precisada en §0.1.1/§0.1.3/§8.11 sin alterar su
> alcance). D11 no está pendiente de aprobación: sus contratos y detalles
> técnicos no definidos siguen pendientes de validación y desarrollo por fases,
> y la aprobación no autoriza por sí misma implementación, código, dependencias
> ni cambios de Gradle. D12 está registrada como
> resuelta documentalmente en v1.1 (no es decisión arquitectónica ni se reabre);
> la deuda KDoc heredada del código legado es tarea técnica independiente no
> bloqueante para BIM. La aprobación no inicia
> implementación, no modifica el roadmap ni Gradle; D2 aprueba congelar el
> alcance del modelo heredado y absorber F6.6–F6.9/F6.10–F6.12 en BIM-5/BIM-7
> sin exigir mantener el editor heredado ni paridad funcional BIM-2; D3 aprueba el
> formato BIM nativo desde cero sin migración/compatibilidad legacy, con los
> detalles técnicos concretos como propuestas no aprobadas; D4 aprueba la
> verticalidad de huecos relativa a `zBase`, `Defined(0)` en puertas/pasos,
> alféizar explícito en ventanas, `UNSET` en datos antiguos sin valor,
> validación de límites/compatibilidad por el núcleo BIM (rechazo de la
> operación o diagnóstico según el tipo de modificación) y revalidación al
> cambiar el muro sin modificaciones geométricas silenciosas, con sus detalles
> de implementación pendientes; D5 aprueba la extensión vertical de espacios con
> `LevelHeight` derivada y `Unconnected(heightMm)` opcional, independencia
> vertical entre muros y espacios, diagnósticos no bloqueantes y ausencia de
> ajustes geométricos automáticos, con sus detalles técnicos pendientes; D6
> aprueba la separación entre elementos BIM y primitivas gráficas 2D
> (persistencia diferenciada, edición 2D, sin sólidos 3D, sin modificar
> topología y sin conversión automática a elementos BIM), con sus detalles
> técnicos pendientes.

### 8.1 D1 — Núcleo espacial único frente a evolución incremental del modelo 2D

- **Estado:** **APROBADA (decisión arquitectónica).** Se aprueba el modelo BIM
  espacial 3D como única fuente de verdad, con geometría independiente de
  Android, unidades internas en mm, topología compartida, escenas/representaciones
  geométricas derivadas de solo lectura y vistas 2D/3D editables mediante
  comandos comunes sobre el mismo modelo BIM central (cambios reflejados al
  regenerar las vistas desde la nueva revisión; sin edición directa de escenas
  ni sincronización directa entre vistas). La
  aprobación no inicia implementación ni modifica Gradle; la transición del
  legado se rige por **D2 aprobada** (congelar y absorber; el editor heredado es
  opcional y no existe puerta de paridad funcional BIM-2).
- **Problema y hechos comprobados.** La fuente de verdad actual es 2D:
  `GeometryModel` mantiene mapas mutables de `GeometryElement` y
  `VertexElement`/`WallElement` usan `Point2D`; `WallElement.heightMm` y
  `LevelElement` son señales aisladas, los huecos no tienen alféizar y
  `RoomElement.outline` (también `RoomDto.outline`) persiste un derivado. Toda
  edición pasa por `TransactionCandidate`, que copia los cuatro mapas en cada
  transacción, y `EditRecorder` captura 8 snapshots antes/después. Hay 48
  archivos de producción que referencian `GeometryElement` y 29 usos de
  `is WallElement`. El modelo no es un modelo espacial 3D ni soporta
  referencias verticales, componentes o edición 2D/3D sobre una única verdad.
- **Alternativas.**
  1. **Núcleo espacial nuevo como fuente única** de verdad (`ProjectModel`
     inmutable por revisión, mm/`Vec3`, relaciones tipadas, comandos y
     `ChangeSet`) con adaptadores de proyección 2D que reutilicen los algoritmos
     actuales y corpus de comparación geométrica independiente.
  2. **Evolución incremental de `GeometryModel`**: añadir Z/relaciones a las
     clases y mapas actuales. Menor coste inicial y conserva tests, pero arrastra
     `sealed GeometryElement`, despachos exhaustivos, copias totales por
     transacción, `FloorPlan` monolítico y un esquema 2D que difícilmente
     representa 3D sin una segunda verdad.
  3. **Modelo 2D canónico + modelo 3D derivado externo**: rápido para una vista
     3D, pero rompe la edición bidireccional y la regla de fuente única
     (rechazado).
- **Decisión aprobada y alcance.** Alternativa 1: modelo BIM espacial 3D
  paramétrico único, con transición escalonada; construir el núcleo nuevo y el formato BIM nativo
  desde cero (D3 aprobada), validar los algoritmos 2D con el corpus BIM-0 y
  oráculos independientes, usar comparaciones con el legado solo como evidencia
  auxiliar y retirar o sustituir el editor antiguo cuando deje de ser necesario,
  sin exigir paridad funcional ni feature flag de retorno. La proyección 2D/3D y los sólidos son derivados de
  solo lectura. **La implementación y el calendario requieren autorización de
  fase y de los contratos y detalles técnicos pendientes de D3/D4/D5/D6/D10/D11;
  D1–D11 están aprobadas en su alcance arquitectónico (D11 aprobada el
  22/12/2026), sin que la aprobación autorice por sí misma implementación,
  código, dependencias ni cambios de Gradle.**
- **Justificación.** Es la única opción que cumple simultáneamente fuente única,
  edición desde 2D y 3D, transacciones/Undo-Redo por identidad, relaciones
  verticales y evolución BIM sin duplicar geometría. Permite conservar la
  disciplina actual (mm, tolerancias explícitas, validación antes de publicar,
  JTS encapsulado) dentro de un núcleo escalable.
- **Riesgos y mitigaciones.** Riesgo alto de fallo *big-bang*, regresiones de
  regresiones geométricas y pérdida de datos. Mitigación: spikes BIM-0, corpus
  BIM-0 y oráculos geométricos independientes, aceptación BIM-2 por contratos
  propios, pruebas por fase, rollback operativo y archivos legacy intactos;
  formato BIM nativo con guardado atómico, integridad,
  recuperación y backups (D3); pruebas JVM de invariantes y concurrencia.
- **Dependencias.** Ninguna como prerrequisito técnico: D1 es la decisión raíz
  aprobada. Su implementación se coordina con D2/D3/D7/D10/D11 (aprobadas en su
  alcance arquitectónico); las aprobaciones no sustituyen la validación y
  desarrollo de los contratos y detalles técnicos pendientes ni la autorización
  de fase.
- **Riesgo de secuenciación.** La aprobación de D1 no autoriza por sí sola
  BIM-1 ni inicia código; D2 fija la congelación/absorción del legado, D3 el
  formato nativo, D4 la verticalidad de huecos, D5 la extensión vertical de
  espacios, D6 la separación de primitivas gráficas 2D, D10 la sesión única y
  vistas desacopladas y D11 el alcance geométrico 3D (con contratos y detalles
  técnicos pendientes); sin concretar los detalles técnicos pendientes de
  D3/D4/D5/D6/D10/D11 y sin autorización de fase el núcleo espacial no debe
  implementarse. El orden crítico (§8.12) mantiene las puertas de validación/
  desarrollo y autorización antes de invertir en implementación.
- **Consecuencias sobre el roadmap.** Fija el objetivo arquitectónico de BIM-1;
  conforme a D2, se detienen nuevas funcionalidades del modelo/UI 2D legado y
  este permanece como referencia de paridad hasta superar la puerta BIM-2. No
  cambia la numeración BIM-0…BIM-8 ni inicia implementación.

### 8.2 D2 — Relación y transición respecto a F6.5 y F6.6–F6.12

- **Estado:** **APROBADA (congelar y absorber).** Se aprueba detener nuevas
  funcionalidades del modelo heredado según el alcance de D2; absorber
  **F6.6–F6.9 en BIM-5** y **F6.10–F6.12 en BIM-7** con dependencias granulares
  (§6.2.1); **F6.5 queda parcialmente completada**, sin reabrir fases cerradas;
  y no exigir permanencia del editor/modelo heredado ni puerta de paridad
  funcional en **BIM-2**. No inicia implementación ni modifica código/Gradle.
- **Problema y hechos comprobados.** F6.5.1.1 y F6.5.1.2 están cerradas y
  validadas físicamente; el resto de F6.5 (alféizar, divisiones/correderas de
  ventana, etiquetas, listado de puertas/ventanas, `PASSAGE` en UI, etc.) y
  F6.6–F6.12 están pendientes. El árbol de trabajo **no contiene** pilares,
  suelos, cubiertas, escaleras, mediciones persistentes/BLE, listados nuevos ni
  exportación DXF/SVG/PDF. F6.6–F6.9 están especificadas como entidades 2D con
  «datos suficientes para futuro 3D» y F6.10–F6.12 dependen de ellas. Si se
  implementan antes de BIM, habrá que construir dos veces esas entidades y
  migrar un esquema v5 ampliado.
- **Alternativas.**
  1. **Congelar y absorber (APROBADA):** detener nuevas entidades constructivas
     F6.6–F6.9 y funcionalidades mayores restantes de F6.5 en el modelo legado;
     permitir solo correcciones críticas de seguridad o integridad si el legado
     sigue distribuido; no asumir mantenimiento del editor como dependencia BIM. Absorber F6.6–F6.9 en BIM-5 y F6.10–F6.12 en BIM-7 **con las
     dependencias granulares de §6.2.1** (mediciones/BLE/listados/exportación
     base no esperan BIM-3…BIM-6 si no los necesitan) y distribuir las
     capacidades restantes de F6.5 en las fases BIM correspondientes
     (alféizar/verticalidad en BIM-3, componentes/divisiones declarativas
     conforme a D7 en BIM-6, listados/exportación en BIM-7). **F6.5 queda
     parcialmente completada** (F6.5.1.1/F6.5.1.2 cerradas
     y no reabiertas; resto no implementado/congelado); no se declara F6.5
     completada. El editor/modelo heredado es opcional y no existe puerta de
     paridad funcional BIM-2.
  2. **Completar F6.6–F6.12 en el modelo actual y migrar después (no aprobada):**
     preserva la hoja de ruta a corto plazo y entrega funciones en el editor
     actual, pero duplica implementación (2D/legado + espacial), amplía el
     esquema v5 y el coste total; mayor deuda/plazo para BIM.
  3. **Híbrido parcial** (p. ej. F6.6/F6.7 en legado y el resto en BIM; no
     aprobado): inconsistente para usuario/documentación, dos modelos/UI y
     contratos duplicados.
- **Decisión aprobada y alcance.** Alternativa 1 (congelar y absorber). No se
  reabren fases cerradas, no se marca F6.5 como completada y no se implementa
  código/Gradle por esta aprobación.
- **Justificación.** Evita construir dos veces entidades que en BIM serán
  espaciales/paramétricas y con relaciones verticales; concentra el esfuerzo en
  el modelo único y, con D3 aprobada, evita arrastrar compatibilidad/migración
  legacy al formato BIM nativo. Conserva F6.5.1.1/F6.5.1.2 cerradas y los
  contratos heredados; no exige mantener el editor actual ni demostrar paridad
  funcional BIM-2.
- **Riesgos y mitigaciones.** Riesgo de expectativas incumplidas sobre F6.6–
  F6.12 y de documentación desincronizada. Mitigación: tabla de trazabilidad
  explícita F6.6–F6.12 → BIM-5/BIM-7 (§8.13 y §6.2.1); documentos de
  continuidad actualizados; conservar registro de fases cerradas; revisar hitos
  con el usuario (p. ej. exportación DXF/SVG/PDF en BIM-7 sin esperar BIM-6).
- **Dependencias.** D1 (aprobada) y aprobación expresa de D2 (ya otorgada); se
  coordina con D3, D4, D5, D6, D7, D10 y D11 (aprobadas en su alcance
  arquitectónico; contratos y detalles técnicos pendientes). La implementación
  sigue sujeta a autorización de fase y a la validación/desarrollo de los
  contratos y detalles técnicos pendientes.
- **Consecuencias sobre el roadmap.** No cambia la estructura BIM-0…BIM-8 ni
  añade fases; sustituye la ejecución de F6.6–F6.12 en el legado por BIM-5
  (F6.6–F6.9) y BIM-7 (F6.10–F6.12) con dependencias granulares y congela las
  nuevas funcionalidades del legado; F6.5 queda parcialmente completada y no se
  reabren fases cerradas. El editor heredado no tiene obligación de permanencia ni puerta de paridad BIM-2.

### 8.3 D3 — Formato BIM nativo, persistencia offline, integridad y datos persistentes

- **Estado:** **APROBADA (decisión arquitectónica, 2026-12-22).** Se aprueba el
  **alcance** de D3: formato BIM nativo **desde cero**, **sin migración ni
  compatibilidad legacy**, con identificación de formato y versión; persistencia
  offline con guardado atómico, recuperación, backups e integridad; objetos
  paramétricos, parámetros, relaciones y versiones como datos persistentes; y
  geometría derivada y reconstruible. La futura importación legacy será un flujo
  independiente. La aprobación no inicia implementación ni modifica
  Gradle/código/dependencias. **Los detalles técnicos concretos no están
  aprobados** y se listan separados en el bloque de propuestas.
- **Problema y hechos comprobados.** El formato vigente
  `laserplan-plan` v5 es JSON estricto propio con DTOs independientes, códec sin
  dependencias, cadena de migraciones v1→v5, validación completa, escritura
  atómica con backup y biblioteca multiproyecto. Pertenece al editor/modelo 2D
  legado y persiste `axis`/`placement`/`outline` derivados. El modelo BIM
  necesita entidades espaciales/paramétricas (`PlanNode`, `Wall`, `Opening` con
  verticalidad, `Space`, losas/cubiertas/pilares/escaleras, componentes,
  documentación), relaciones tipadas y versiones; heredar su formato obligaría a
  arrastrar deuda 2D, compatibilidad legacy y migraciones acopladas cuando el
  propio modelo BIM todavía no existe.
- **Alternativas.**
  1. **Formato BIM nativo propio desde cero (APROBADA en su alcance):** sin
     cadena v1–v5→v6 ni importador legacy en la carga. Separa limpiamente
     modelo BIM y legado, evita deuda de derivados persistidos y permite que la
     evolución del formato BIM sea autónoma; asume infraestructura/detección de
     formato y pruebas nuevas, mitigadas reutilizando patrones ya probados.
     **No aprueba** nombre/identificador interno, esquema de campos,
     serialización, algoritmo de integridad ni estrategia concreta de escritura/
     backups.
  2. **Continuar `laserplan-plan` v6 con migraciones v1→v6 (descartada):**
     conserva el formato del legado y arrastra compatibilidad/migración legacy,
     DTOs condicionados por entidades 2D y riesgo de mezclar dos fuentes de
     verdad durante la transición. Contradice la decisión de origen nativo y la
     independencia del flujo legacy.
  3. **SQLite/Room u otro almacén incremental (no aprobado):** Room 2.8.5/Room
     3.0.x (official Android, Apache-2.0, KSP/generación; consulta preliminar
     §5.4) podría mejorar actualizaciones incrementales, pero añade dependencia,
     tooling KSP, esquema relacional/migraciones y dificulta el archivo de
     proyecto portable/offline; aplazado hasta que un benchmark y una decisión
     expresa sobre el mecanismo lo justifiquen.
  4. **Binario/Protobuf/compresión (no v1 propuesto):** no decidido; requeriría
     análisis, benchmark y aprobación propios.
- **Decisiones aprobadas y alcance (vinculante):**
  - **Desde cero, sin legacy:** formato BIM nativo propio; no se acepta ni
    migra `laserplan-plan` v1–v5; no existe cadena `v1–v5→v6`; el formato
    legacy permanece bajo D2; la futura importación legacy será un flujo
    independiente, explícito y sujeto a diseño/aprobación propios, fuera de este
    formato y de BIM-1.
  - **Identificación de formato y versión:** el documento nativo debe declarar
    inequívocamente formato y versión; debe ser posible distinguir el documento
    nativo y su versión de formatos ajenos y versiones no soportadas.
  - **Persistencia offline con integridad:** almacenamiento local offline con
    guardado atómico, recuperación, backups e integridad; un fallo no debe
    corromper el último guardado válido ni modificar archivos al cargar.
  - **Datos persistentes:** se persisten objetos paramétricos, parámetros,
    relaciones y versiones (incluidas las versiones de formato y de
    objetos/definiciones que correspondan) como datos persistentes.
  - **Geometría derivada reconstruible:** la geometría derivada no es fuente de
    verdad persistida; debe reconstruirse y validarse desde los datos
    persistentes.
- **Detalles técnicos propuestos (NO APROBADOS; ver §4.8.2):**
  - Nombre/identificador interno del formato y número de versión inicial
    (p. ej. el candidato `laserplan-bim` v1 y campos `format`/`schemaVersion`);
    esquema exacto del documento/DTOs y nombres de campos; política de rechazo
    *fail-closed* y migraciones futuras entre versiones nativas.
  - Algoritmo y alcance de integridad (p. ej. digest SHA-256 del contenido
    canónico, hashes de definiciones/cierre transitivo), canonicalización y
    validación estructural/límites.
  - Estrategia concreta de escritura atómica (temporal + `flush`/`fsync` +
    `ATOMIC_MOVE` + `fsync` de directorio), disposición/nombres de principal,
    backup y autoguardado, selección por `projectId`/generación/secuencia y
    política de recuperación/retención.
  - Mecanismo de serialización concreto (p. ej. documento estricto propio,
    JSON u otro), formato de campos de componentes/parámetros/relaciones y
    conjunto exacto de derivados excluidos.
  - Pruebas concretas y benchmark; ninguno de estos detalles se presenta como
    aprobado ni constituye contrato hasta su aprobación expresa.
- **Justificación.** El modelo BIM es una fuente de verdad nueva cuyas
  entidades, relaciones, versiones y reglas no encajan en el documento 2D
  legado; empezar desde cero evita perpetuidad de compatibilidad legacy,
  migraciones acopladas y derivados persistidos, permite definir una
  persistencia paramétrica/relacional íntegra y deja el legado intacto bajo D2.
  La importación futura independiente evita convertir la transición en una
  obligación del formato nativo o un riesgo de mezcla de modelos.
- **Riesgos y mitigaciones.** Documento nativo grande puede consumir
  tiempo/memoria; corrupción o fallo de escritura puede perder datos; la
  duplicación de infraestructura puede aumentar coste si no se reutilizan
  patrones; el rechazo de legacy puede confundir al usuario. Mitigación:
  reutilizar patrones probados de atomicidad/backup/validación/cola FIFO,
  identificación y diagnóstico claros, integridad y límites, pruebas de
  corrupción/truncado/versión no soportada/fallos simulados, backup aislado,
  benchmark en BIM-1/BIM-2, y flujo de importación legacy independiente cuando
  se apruebe (sin mezclar bibliotecas).
- **Dependencias.** D1 (aprobada); la especificación de componentes D7
  (aprobada) y el alcance aprobado de D11 (contratos y detalles pendientes)
  definen los datos/relaciones que deben persistirse;
  la precisión vertical de huecos D4 (aprobada, detalles de implementación
  pendientes) y la extensión vertical de espacios D5 (aprobada, detalles
  técnicos pendientes) fijan contratos de campos, no de migración. D3 ya no
  bloquea BIM-1, pero los detalles técnicos concretos deberán aprobarse antes
  de implementar el formato nativo. El benchmark se
  realiza en BIM-1/BIM-2.
- **Consecuencias sobre el roadmap.** BIM-1 implementa el formato BIM nativo
  conforme al alcance aprobado y a los detalles técnicos que se aprueben, sin
  migración ni importador legacy; BIM-2 verifica guardado atómico, recuperación,
  backups, autoguardado y multiproyecto nativos; BIM-5/BIM-6 amplían
  entidades/componentes con versiones nativas explícitas si hace falta.
  SQLite/Room queda como alternativa futura no bloqueante (requeriría benchmark y
  aprobación de dependencia). La importación legacy queda fuera de estas fases
  hasta autorización/diseño propios.

### 8.4 D4 — Posición vertical de los huecos

- **Estado:** **APROBADA (decisión arquitectónica, 2026-12-22).** Se aprueba la
  posición vertical de los huecos nativos: `sillHeightMm` relativo a la base
  real del muro (`zBase`, incluyendo `baseOffsetMm`), puertas y pasos con
  `Defined(0)`, ventanas con alféizar explícito, datos antiguos sin valor como
  `UNSET`, validación de límites y compatibilidad por el núcleo BIM (según el
  tipo de modificación, rechaza la operación o emite un diagnóstico),
  conservación de la posición relativa y revalidación al cambiar el muro, sin
  modificaciones geométricas silenciosas. La aprobación no inicia
  implementación ni modifica Gradle/código/dependencias. **Los detalles de
  implementación concretos no están aprobados** y se listan separados más
  abajo.
- **Problema y hechos comprobados.** `WallOpeningElement` tiene `offsetFromStartMm`,
  `widthMm`, `heightMm`, `referenceFace`, `placement`, `frameDepthMm?` y
  `doorConfig?`, pero **no** tiene alféizar/posición vertical. El símbolo 2D y la
  validación actual no necesitan `sill`; un sólido 3D necesita el rango vertical
  del hueco. Inventar 900 mm u otro valor viola la regla de no modificar
  silenciosamente medidas. Además, el muro ya tiene `baseOffsetMm` respecto a la
  elevación de su nivel: si `sillHeightMm` se midiera desde el datum del nivel o
  desde la base del muro, el comportamiento ante cambios de `baseOffsetMm` sería
  distinto. Las puertas/pasos actuales tienen semántica de suelo en el símbolo
  D-B1; las ventanas sin dato de origen legacy no contienen información de
  alféizar. D3 está aprobada: el formato nativo no migra legacy, por lo que
  `UNSET` se refiere a datos antiguos/sin valor (p. ej. futura importación
  legacy independiente) y no a una cadena de migración de la carga nativa.
- **Alternativas.**
  1. **`sillHeightMm` relativo a la base real del muro (`zBase`) con `UNSET`
     cuando falte dato (APROBADA):** `zBase = level.elevationMm +
     baseOffsetMm`; puertas/pasos → `Defined(0)`; ventanas con alféizar
     explícito; datos antiguos sin valor → `UNSET` (sin inventar alféizar,
     conservando la apertura y el símbolo 2D; el tratamiento 3D concreto queda
     como detalle pendiente propuesto).
  2. **`sillHeightMm` relativo al datum del nivel (no aprobada):** cambiar
     `baseOffsetMm` del muro no desplaza el hueco con el muro y obliga a
     compensar `sill` en cada cambio de base; rompe la asociatividad
     muro–hueco y puede producir desencajes silenciosos.
  3. **Valor por defecto uniforme (p. ej. 900 mm) (rechazada):** inventa una
     medida no contenida en el documento y contamina áreas/volúmenes/
     exportación.
  4. **Bloquear la carga/importación hasta completar todos los alféciares (no
     adoptada como puerta de entrada):** bloquea la apertura de proyectos con
     datos incompletos y obliga a edición manual masiva; puede ofrecerse como
     flujo guiado opcional cuando se concrete la UI.
  5. **Dejar todos los huecos sin dato en `UNSET` (incluidas puertas) (no
     aprobada):** pierde la semántica de suelo de puertas/pasos y retrasa el 3D.
- **Decisión aprobada y alcance (vinculante):**
  - **Origen y rango:** `sillHeightMm` se mide desde la base real del muro
    anfitrión `zBase = level.elevationMm + wall.baseOffsetMm` (incluye
    `baseOffsetMm`), **no** desde el datum del nivel; no se persiste la Z
    absoluta. Rango local del hueco: `[sillHeightMm, sillHeightMm + heightMm]`;
    rango mundo derivado (no persistido): `[zBase + sillHeightMm, zBase +
    sillHeightMm + heightMm]`. `zTopWall` se deriva de la extensión del muro
    (`Unconnected(heightMm)` → `zBaseWall + heightMm`;
    `ConnectedToLevel(levelId)` → `levels[levelId].elevationMm`) y debe cumplir
    `zTopWall > zBaseWall`.
  - **Valores por tipo:** puertas y pasos usan `Defined(0)` explícito
    (semántica de suelo); las ventanas exigen alféizar explícito. Los huecos
    nuevos exigen posición vertical explícita y nunca reciben un valor por
    defecto inventado.
  - **Datos antiguos sin valor:** se representan como `UNSET`, conservando la
    apertura, la edición 2D y el símbolo 2D; no se inventa alféizar. `UNSET` no
    se admite en huecos nuevos (sí para datos antiguos/sin dato, p. ej. ventana
    procedente de la futura importación legacy independiente). El tratamiento y
    la representación 3D de un hueco `UNSET` y el diagnóstico concreto son
    detalles pendientes de implementación (propuesta: no generar sólido/recorte
    3D y diagnosticar, nombre propuesto `OPENING_VERTICAL_UNSET`).
  - **Validación de límites y compatibilidad:** para `Defined`, `sillHeightMm`
    finito y `>= 0`, `heightMm > 0` y `sillHeightMm + heightMm <= zTopWall -
    zBaseWall` con tolerancia geométrica explícita. El núcleo BIM valida límites
    y compatibilidad; según el tipo de modificación, rechaza la operación o
    emite un diagnóstico. El criterio concreto de
    qué modificaciones rechazan y cuáles diagnostican, así como el nombre y
    mensaje del diagnóstico (propuesta `OPENING_VERTICAL_OUT_OF_WALL`), quedan
    pendientes de implementación. La validación se aplica a altas y ediciones de
    huecos y a cualquier edición del muro que afecte al rango vertical.
  - **Conservación de posición relativa y cambio de muro:** cambiar
    `baseOffsetMm` del muro desplaza muro y huecos juntos sin reinterpretar
    `sillHeightMm`; cambiar la altura/extensión/nivel conectado del muro u otra
    propiedad que altere `[zBase, zTop]` revalida todos sus huecos. Según el
    tipo de modificación, el núcleo BIM rechaza la operación o emite un
    diagnóstico; los huecos `UNSET` conservan ese estado. **No se permiten
    modificaciones geométricas silenciosas:** no se recorta, desplaza, ajusta
    con clamp, estira ni asigna un alféizar automáticamente; el usuario resuelve
    explícitamente.
  - **Componentes (consecuencia de D7):** toda solicitud de hueco de componente
    (`HostOpeningRequest`) entregada al núcleo usa el mismo origen `zBase` y
    las mismas reglas (puertas `Defined(0)` explícito); los detalles concretos
    de su mapeo quedan pendientes de implementación.
- **Detalles de implementación pendientes (NO aprobados):**
  - Representación concreta en el modelo y nombres/forma de tipos y campos de la
    posición vertical (p. ej. `OpeningVerticalPlacement`, variantes
    `Defined`/`Unset` y enumeración de motivo), y su esquema exacto de
    DTO/serialización/versionado dentro del formato BIM nativo de D3.
  - Identificadores y mensajes exactos de diagnóstico
    (`OPENING_VERTICAL_UNSET`/`OPENING_VERTICAL_OUT_OF_WALL` se citan como
    nombres propuestos) y su tratamiento en UI/listados/exportación.
  - Criterio concreto de cuándo una modificación rechaza la operación y cuándo
    emite un diagnóstico, según el tipo de modificación.
  - Valor literal y constante de la tolerancia geométrica (p. ej. `epsilon =
    GeometryTolerances.GEOMETRIC_EPSILON`, 1e-6 mm es una propuesta).
  - Flujo y UI guiada/propiedades para introducir o completar el alféizar,
    textos accesibles y comportamiento ante `UNSET` en render/hit/sólidos.
  - Tratamiento y representación 3D de huecos antiguos `UNSET` (propuesta
    pendiente: no generar sólido/recorte 3D válido de ese hueco hasta definir
    alféizar y emitir diagnóstico) y detalles de derivación 3D de huecos
    `Defined`, así como su representación en listados/exportación.
  - Mapeo concreto de `HostOpeningRequest` y pruebas específicas. Ninguno de
    estos detalles se presenta como aprobado ni constituye contrato hasta su
    concreción/aprobación antes de implementar.
- **Justificación.** Respeta la precisión y la regla de no inventar medidas,
  mantiene operativa la edición 2D, conserva la asociatividad física con el muro
  cuando cambia su `baseOffsetMm` y define una validación vertical inequívoca y
  comprobable sin modificar geometría en silencio.
- **Riesgos y mitigaciones.** Proyectos con huecos sin dato (p. ej. procedentes
  de una futura importación legacy independiente) incompletos en 3D y en
  listados de volúmenes; riesgo de que el usuario ignore el diagnóstico; errores
  de encaje al cambiar extensión/base del muro. Mitigación: diagnóstico visible
  y estrategia 3D propuesta para ese hueco (pendiente de concreción), listados
  que indiquen dato pendiente sin inventar, revalidación en todo cambio de
  muro/hueco con rechazo o diagnóstico según el tipo de modificación, pruebas
  del formato nativo/importación futura y UI guiada; no bloquear el resto del
  modelo.
- **Dependencias.** D1; se coordina con D3 (formato nativo, aprobada; detalles
  técnicos pendientes), D5 (espacios, aprobada; detalles técnicos pendientes),
  D7 (`HOST_OPENING` debe aportar `sill` relativo a `zBase`; aprobada) y D11
  (validación vertical del muro, aprobada en su alcance arquitectónico;
  detalles pendientes).
- **Consecuencias sobre el roadmap.** BIM-1 define los campos en el modelo y
  formato nativo conforme a D4; BIM-3 derivaría sólidos/diagnóstico; BIM-4
  permitiría editar alféizar desde 3D/propiedades; BIM-6 aplicaría el contrato
  a `HostOpeningRequest`. Con D2 aprobada, F6.5 queda parcialmente completada
  (F6.5.1.1/F6.5.1.2 cerradas, sin reabrir); el alféizar y demás capacidades
  restantes se absorben en BIM-3/6/7 según D2; no se implementa en el legado.
  La aprobación de D4 no inicia ninguna de estas fases ni modifica código.

### 8.5 D5 — Altura y volumen de los espacios

- **Estado:** **APROBADA (decisión arquitectónica, 2026-12-22).** Se aprueba el
  alcance de D5: `LevelHeight` derivada de la altura del nivel (sin persistir una
  altura artificial), `Unconnected(heightMm)` opcional, independencia vertical
  entre muros y espacios, diagnósticos derivados no bloqueantes ante desajustes y
  ausencia de ajustes geométricos automáticos. La aprobación no inicia
  implementación ni modifica Gradle/código/dependencias. **Los detalles técnicos
  concretos no están aprobados** y se listan separados (plano base/fórmulas,
  identificadores/tolerancias de diagnóstico, invalidez dura, volumen y
  convenciones, UI y pruebas).
- **Problema y hechos comprobados.** `RoomElement` guarda nombre, número,
  `wallIds` y `outline`, pero no altura; `LevelElement` tiene `heightMm` por
  defecto (2600 mm). El modelo 2D calcula área/perímetro, no volumen. Un espacio
  BIM necesita extensión vertical para sólidos, listados y exportación; fijar una
  altura artificial en el modelo nativo crearía una segunda fuente y divergiría
  de los cambios del nivel. Además, los muros delimitadores pueden tener
  bases/extremos distintos entre sí o distintos del espacio (`baseOffsetMm`,
  `Unconnected`, `ConnectedToLevel`), por lo que el espacio debe poder mantener
  una extensión vertical propia sin acoplarse automáticamente a sus muros. D3
  está aprobada: el formato nativo no migra legacy.
- **Alternativas.**
  1. **Extensión vertical del espacio con `LevelHeight` derivada y
     `Unconnected(heightMm)` opcional, diagnósticos no bloqueantes y sin
     autoajuste (APROBADA en su alcance):** el espacio usa por defecto la altura
     derivada del nivel sin persistir una altura artificial, puede declarar
     `Unconnected(heightMm)`, mantiene independencia vertical frente a sus muros
     y las diferencias se diagnostican de forma no bloqueante sin ajustar
     geometría automáticamente.
  2. **Persistir una altura constante** igual a la del nivel en ese momento:
     duplica un dato artificial, se desincroniza y complica la edición; no
     aprobada.
  3. **Dejar el volumen sin definir hasta que el usuario introduzca altura por
     habitación:** 2D funciona y no inventa, pero deja sin volumen a todos los
     espacios sin override; solo podría plantearse como opción de override, no
     como defecto; no aprobada.
  4. **Ajustar automáticamente muros o espacio al detectar desajuste:** modifica
     silenciosamente medidas/geometría y puede romper huecos u otras relaciones;
     rechazada.
- **Decisión aprobada y alcance (vinculante):**
  - **`LevelHeight` derivada y `Unconnected(heightMm)` opcional:** la extensión
    vertical del espacio se expresa mediante `LevelHeight` derivada de la altura
    del nivel, sin persistir una altura artificial. El usuario puede declarar
    opcionalmente `Unconnected(heightMm)` para fijar una altura propia del
    espacio.
  - **Independencia vertical entre muros y espacios:** la extensión vertical del
    espacio es independiente de la de sus muros delimitadores. El espacio no
    hereda ni fuerza el rango vertical de los muros, y los muros no se recortan,
    estiran ni desplazan para coincidir con el espacio.
  - **Diagnósticos no bloqueantes:** las diferencias entre el rango vertical del
    espacio y los muros delimitadores se señalan mediante diagnósticos derivados
    no bloqueantes, sin impedir la edición ni la existencia del espacio. Un
    espacio puede ser deliberadamente más alto o más bajo que sus muros (doble
    altura, tabique bajo, cielo abierto). Los diagnósticos se recalculan como
    derivados al cambiar muros, nivel o extensión sin mutar el modelo.
  - **Ausencia de ajustes geométricos automáticos:** el núcleo BIM no recorta,
    estira, desplaza ni ajusta automáticamente muros ni espacios, ni asigna
    alturas por defecto; el usuario resuelve explícitamente. No se modifican
    geometrías ni medidas en silencio.
- **Detalles técnicos pendientes (NO aprobados):**
  - Representación concreta en el modelo, nombres/forma de campos y
    DTO/serialización/versionado del formato nativo (incluido `Space.verticalExtent`
    como nombre propuesto).
  - Plano base del espacio y fórmulas derivadas del rango vertical (propuestas
    no aprobadas: `baseLevelId`, `zBaseSpace = levels[baseLevelId].elevationMm` y
    no añadir `baseOffsetMm` propio al espacio en v1; `LevelHeight` →
    `zTopSpace = zBaseSpace + levels[baseLevelId].heightMm`;
    `Unconnected(heightMm)` → `zTopSpace = zBaseSpace + heightMm`; extensión
    positiva/finita y `zTopSpace > zBaseSpace`).
  - Identificadores, mensajes, tolerancia vertical y agrupación de diagnósticos
    (nombres propuestos `SPACE_VERTICAL_BASE_MISMATCH`,
    `SPACE_VERTICAL_TOP_MISMATCH`, `SPACE_BOUNDARY_WALLS_VERTICAL_CONFLICT`,
    `SPACE_VERTICAL_EXTENT_DEGENERATE`; tolerancia propuesta
    `VERTICAL_MATCH_MM = 1e-4 mm`), así como los casos concretos de invalidez
    dura o validación de referencias (p. ej. extensión no finita o nivel
    inexistente) y el detalle de `validateVerticalRelations`.
  - Cálculo/representación de volumen y superficies, convenciones brutas/netas
    (incluida la duda §9.7) y futura referencia a forjado/cubierta en BIM-5.
  - UI, propiedades, listados/exportación, accesibilidad y pruebas concretas.
    Ninguno de estos detalles se presenta como aprobado ni constituye contrato
    hasta su concreción/aprobación antes de implementar.
- **Justificación.** Aprovecha una magnitud ya existente en el modelo (altura del
  nivel) sin inventar medidas ni duplicar datos, permite ajustes locales con
  `Unconnected(heightMm)` cuando la geometría real difiere, mantiene la
  independencia vertical entre muros y espacios y hace explícitos los desajustes
  mediante diagnósticos no bloqueantes sin modificar geometría en silencio.
- **Riesgos y mitigaciones.** Espacios de doble altura, entreplantas, cubiertas
  inclinadas o cambios de nivel pueden hacer que `LevelHeight` no represente la
  geometría real; los diagnósticos pueden ser numerosos en modelos abiertos; el
  volumen bruto puede diferir del neto por huecos/muros. Mitigación (a concretar
  en implementación): override `Unconnected(heightMm)`, diagnósticos agrupados y
  deterministas, pruebas de cambio de nivel/muro, futura referencia a
  forjado/cubierta en BIM-5; no presentar el volumen como neto certificado ni
  fijar convenciones antes de aprobarlas.
- **Dependencias.** D1; se coordina con D3 (formato nativo, aprobada; detalles
  técnicos pendientes), D4 (verticalidad de huecos, aprobada; detalles de
  implementación pendientes), D10 (sesión/vistas/propiedades, aprobada; detalles
  técnicos pendientes), D11 (alcance 3D, aprobado en su alcance arquitectónico;
  contratos y detalles pendientes) y D2
  aprobada (absorción de F6.6–F6.9/suelos-cubiertas en BIM-5 y de F6.10–F6.12
  en BIM-7).
- **Consecuencias sobre el roadmap.** BIM-1 define la extensión en el modelo y
  formato nativo conforme a D5; BIM-3 genera sólidos/volúmenes y diagnósticos de
  espacios; BIM-5 absorbe suelos/cubiertas/pilares/escaleras (F6.6–F6.9) como
  objetos paramétricos; BIM-7 publica listados con convenciones y estado de
  desajuste documentados (F6.11). La aprobación de D5 no inicia implementación
  ni modifica código/Gradle; no se implementa en el legado.

### 8.6 D6 — Clasificación de primitivas de dibujo 2D

- **Estado:** **APROBADA (decisión arquitectónica, 2026-12-22).** Se aprueba la
  separación entre elementos BIM y primitivas gráficas 2D: persistencia
  diferenciada, edición 2D y ausencia de sólidos 3D, modificaciones de topología
  o conversiones automáticas a elementos BIM. La aprobación no inicia
  implementación ni modifica Gradle/código/dependencias. **Los detalles técnicos
  concretos no están aprobados** y se listan separados más abajo.
- **Problema y hechos comprobados.** `PointElement`, `SegmentElement`,
  `RectangleElement` y `CircleElement` son primitivas no topológicas, con
  `FillStyle?` opcional, usadas por Dibujar; no tienen espesor, material
  constructivo, nivel vertical ni semántica de sólido. Convertirlas
  automáticamente en elementos BIM (p. ej. rectángulo como losa) inventaría
  intención y geometría y mezclaría semánticas distintas.
- **Alternativas.**
  1. **Separación como primitivas gráficas 2D (APROBADA):** se mantienen como
     elementos gráficos de dibujo/documentación 2D separados de los elementos
     BIM, con persistencia diferenciada, edición 2D, sin sólidos 3D, sin
     modificar topología y sin conversión automática a elementos BIM.
  2. **Convertirlas automáticamente en losas/pilares/etc. (rechazada):**
     semántica incorrecta, espesor/altura inventados y ruido en 3D.
  3. **Eliminarlas al incorporarlas al modelo BIM (rechazada):** pérdida de
     datos y flujo de dibujo 2D.
- **Decisión aprobada y alcance (vinculante):**
  - **Separación entre elementos BIM y primitivas gráficas 2D:** las primitivas
    gráficas 2D no son elementos BIM ni entidades constructivas; permanecen
    como geometría de dibujo/documentación 2D.
  - **Persistencia diferenciada:** las primitivas 2D se persisten de forma
    diferenciada respecto de los elementos BIM, sin mezclarse ni persistirse
    como entidades constructivas.
  - **Edición 2D:** las primitivas conservan su edición en 2D dentro del flujo
    de dibujo, sin convertirse en elementos BIM.
  - **Ausencia de sólidos 3D:** las primitivas no generan sólidos 3D ni
    volúmenes ni cantidades constructivas.
  - **Ausencia de modificaciones de topología:** las primitivas son no
    topológicas; no modifican vértices, muros, huecos, habitaciones ni la
    topología planar.
  - **Ausencia de conversiones automáticas a elementos BIM:** no existe
    conversión automática de primitivas 2D en elementos BIM (paredes, suelos,
    pilares, etc.). Cualquier conversión explícita futura queda fuera de D6 y
    requerirá contrato propio.
- **Detalles técnicos pendientes (NO aprobados):**
  - Tipo/nombre y campos del modelo, DTO/serialización/versionado del formato
    nativo para la persistencia diferenciada (p. ej. `DraftingItem` es un
    nombre propuesto), validación/integridad y reconstrucción de derivados 2D.
  - Conjunto exacto de primitivas y campos (`PointElement`, `SegmentElement`,
    `RectangleElement`, `CircleElement`, `FillStyle?` propuestos); tratamiento
    de `FillStyle` y estilos como metadato de dibujo y no como material
    constructivo; relación con nivel, capa, visibilidad y selección.
  - Comportamiento en render/hit-test/snapping/edición 2D, presencia o
    exclusión en vista 3D, leyenda, listados y exportación, textos de UI/i18n y
    distinción visual.
  - Mapeo de la futura importación legacy independiente para las primitivas 2D
    existentes y contrato de una eventual conversión explícita futura (fuera de
    D6).
  - Pruebas concretas. Ninguno de estos detalles se presenta como aprobado ni
    constituye contrato hasta su concreción/aprobación antes de implementar.
- **Justificación.** Mantiene la separación ya establecida en AGENTS entre
  geometría/elementos BIM y primitivas de dibujo, evita cantidades o sólidos
  falsos, preserva el flujo de dibujo 2D y conserva el valor de F6.4 sin coste
  de conversión semántica.
- **Riesgos y mitigaciones.** El usuario podría esperar ver un rectángulo en 3D
  o en listados constructivos; mitigación (a concretar): distinguir en
  catálogo/leyenda/UI y documentar que son documentación 2D, sin presentar
  sólidos ni cantidades inventadas; cualquier conversión explícita futura
  requerirá contrato aparte.
- **Dependencias.** D1; se coordina con D3 (formato nativo, aprobada; DTO de
  borrador pendiente) y D10 (sesión/vistas/escena, aprobada; detalles técnicos
  pendientes); D11 excluye estas primitivas de sólidos. No requiere dependencias
  externas.
- **Consecuencias sobre el roadmap.** Se conserva sin cambios en BIM-1/2/3; no
  reabre F6.4 ni crea una fase nueva. Una conversión explícita futura sería un
  incremento aparte con contrato propio y no forma parte de D6.

### 8.7 D7 — Alcance definitivo de los componentes paramétricos inteligentes

- **Estado:** **APROBADA en su alcance arquitectónico.** Aprobados: componentes
  paramétricos declarativos de biblioteca local, seguros (sin scripts ni
  mutación directa de topología/modelo) y **controlados transaccionalmente por
  el núcleo BIM** mediante operaciones tipadas autorizadas, validación atómica,
  determinismo y relaciones asociativas. La composición jerárquica declarativa
  en DAG (`partSlots`) y los detalles/límites concretos de §4.5 forman la
  especificación de desarrollo de esta decisión, sujetos a validación en BIM-6;
  no se aprueban capacidades fuera de la lista cerrada ni implementación/Gradle.
- **Problema y hechos comprobados.** El modelo actual tiene huecos nativos
  fuertemente validados (pared anfitriona, nivel, encaje, placement, marco,
  `DoorConfig`, solape/contigüidad `<= 1e-4 mm`, migración determinista en
  `splitWall`/`reverseWall`), pero no existe catálogo de componentes,
  definiciones, anfitriones declarativos ni relaciones asociativas. D7 debe fijar
  hasta dónde pueden ser «inteligentes» sin scripts ni manipulación directa de
  topología y **distinguir dos relaciones que v1.2 confundía en parte**:
  - **Anfitrión (*hosting*):** relación externa de colocación/apoyo/solicitud de
    hueco sobre un elemento nativo del modelo (muro, nivel, losa, cubierta).
  - **Composición jerárquica (*part-of*):** relación interna de agregación de
    piezas/subcomponentes dentro de una definición ensamblada (p. ej. puerta =
    marco + hoja + manilla). Prohibir «componentes como anfitriones» no debe
    impedir ni confundir esta composición.
- **Alternativas.**
  1. **Contrato v1.2 + composición jerárquica declarativa en definiciones
     (recomendada):** formato `laserplan-component` solo datos; parámetros,
     derivados seguros con AST acotado, composición `partSlots` en DAG con
     cierre transitivo/hash y piezas derivadas; `hostRules` (detección
     determinista, compatibilidad, derivados de solo lectura) y capacidades
     `HOST_ATTACH`/`HOST_OPENING` solo en la definición raíz; ningún componente
     es anfitrión de otro; piezas puras sin anfitrión/solicitudes; un hueco real
     por instancia raíz; evaluación/ejecución atómica determinista del núcleo con
     `HostOpeningBinding`; sin scripts, handles mutables ni vaciados arbitrarios;
     definiciones embebidas versionadas con carga *fail-closed*; actualización
     determinista/rechazo ante cambios de anfitrión (§4.5).
  2. **Componentes planos sin composición ni jerarquía:** más simple y rápido,
     pero un componente no puede ensamblar piezas reutilizables; cada pieza
     quedaría duplicada en la receta o como instancia independiente; no cubre
     ensamblajes arquitectónicos/mobiliario compuesto; menor utilidad.
  3. **Jerarquía de instancias hijas persistidas en el modelo (v1):** cada pieza
     sería un `ComponentInstance` con ID/`parentInstanceId`, editable y
     seleccionable por separado; máxima flexibilidad, pero exige reglas de
     propiedad/ciclo de vida, árbol de anfitriones y composición, Undo/Redo,
     hit-test/agrupación, migración y mayor complejidad para v1; posponer a
     evolución futura.
  4. **Permitir componentes como anfitriones de otros:** rompe la frontera con
     los elementos nativos, introduce cadenas/ciclos de hosting y acopla la
     topología del modelo a componentes de usuario; rechazado en v1.
  5. **Componentes hoja sin operaciones de anfitrión (v1.1):** más simple, pero
     puertas/ventanas siguen siendo solo `Opening` nativos sin componente
     asociado; no cubre la biblioteca inteligente ni relaciones asociativas.
  6. **Scripts Lua/JS, acceso directo al modelo/topología o framework BIM/IFC/
     B-rep general:** rompe seguridad offline, determinismo, validación/
     migración y aislamiento; sobredimensionado; rechazado.
- **Decisión aprobada y alcance de desarrollo.** Alternativa 1 como alcance
  arquitectónico de componentes BIM; la especificación detallada siguiente es
  el contrato de referencia para BIM-6 (sin implementación en esta revisión):
  - **Precisión documental (sin ampliar el alcance aprobado):**
    - **Elementos BIM nativos frente a componentes y piezas derivadas:** los
      muros (`Wall`) y huecos (`Opening`) son elementos BIM nativos con contrato
      fijo y fuente única de sus campos canónicos. Un componente paramétrico es
      una definición/instancia declarativa separada; si solicita un hueco, el
      `Opening` nativo asociado (`HostOpeningBinding`) sigue siendo el único
      hueco y fuente única de sus campos. Las piezas derivadas (p. ej. marcos,
      hojas y herrajes) son geometría/semántica derivada de la instancia raíz,
      no entidades BIM nativas persistidas ni copias; no duplican entidades ni
      geometría del `Wall` o del `Opening` y se consumen en solo lectura.
    - **Capacidades cerradas v1:** únicamente `HOST_ATTACH` y `HOST_OPENING`; no
      existe ninguna otra capacidad en v1. Cualquier ampliación requiere nueva
      aprobación explícita y nueva revisión de D7/esquema; solo la definición
      raíz puede declararlas y las piezas deben ser puras.
    - **Evaluador declarativo acotado:** debe limitar y validar de forma
      explícita y determinista la complejidad (parámetros/expresiones/pasos),
      la profundidad del DAG, las operaciones (tipo whitelisted y número), los
      valores numéricos (finitos, rango, unidades; sin NaN/Infinito/
      desbordamiento) y los recursos (pasos/tiempo/memoria, piezas/slots y
      tamaño de salida), rechazando *fail-closed* con diagnóstico si se excede
      un límite, sin evaluación descontrolada ni efectos laterales.
    - **Límites propuestos no definitivos:** profundidad 4, 32 slots por
      definición y 128 piezas derivadas por instancia son límites propuestos y
      configurables pendientes de validación en BIM-0/BIM-6; no son decisiones
      definitivas ni cifras aprobadas. Los valores concretos y el presupuesto
      del evaluador quedan pendientes de validación.
  - **Composición v1 (definiciones):** `ComponentDefinition.partSlots` puede
    referenciar otras definiciones por `(definitionId, version, contentHash)` con
    `role` estable, `localPlacement` rígido y `parameterBindings` a parámetros o
    derivados del padre. El grafo de `partSlots` es un **DAG acíclico**; se
    rechazan autorreferencias/ciclos directos o indirectos, y se aplican límites
    configurables propuestos (profundidad 4, 32 slots/definición, 128 piezas
    derivadas por instancia; propuestas pendientes de validación en BIM-0/BIM-6,
    no límites definitivos ni decisiones aprobadas). Las piezas son
    **derivadas** de la instancia raíz en v1: no tienen `GeometryId` persistido,
    no son instancias hijas seleccionables/editables por separado ni tienen
    relación de anfitrión; su identidad semántica es el `role`/ruta de roles de
    la definición versionada.
  - **Anfitrión v1 (raíz):** solo la instancia/definición raíz puede declarar
    `hostRules` y capacidades `HOST_ATTACH`/`HOST_OPENING`; las piezas deben ser
    puras (si una definición con capacidades de anfitrión se usa como pieza, es
    inválida). Se mantiene un hueco real como máximo por raíz. Un componente
    nunca es anfitrión de otro; la composición no crea cadenas de hosting.
  - **Persistencia y versionado:** las definiciones se embeben por cierre
    transitivo (raíz + subdefiniciones de piezas) con `contentHash` que incluye
    referencias directas; las instancias raíz fijan versión/hash de la raíz y
    persisten sus overrides `LOCAL`/relaciones. Cambiar una pieza crea nueva
    versión/hash de la pieza y no altera el ensamblaje existente; se requiere
    nueva versión del ensamblaje y actualización explícita de instancias. La
    carga valida hashes, cierre completo, DAG, límites y piezas puras; ausencia/
    corrupción se rechaza *fail-closed*. `DeleteComponent` elimina la raíz, sus
    huecos propiedad y sus relaciones; las piezas derivadas desaparecen con la
    raíz. Copiar una raíz crea un ID nuevo reutilizando el cierre versionado.
  - **Evolución futura (fuera de v1):** instancias hijas persistidas con
    ID/`parentInstanceId` (árbol, no grafo) para edición independiente de piezas,
    con migración de esquema, ciclo de vida, Undo/Redo, selección/anclas e
    hit-test propios, y nueva revisión de D7. Ampliar capacidades de anfitrión o
    permitir componentes anfitriones exige igualmente nueva versión de esquema y
    ADR (D7).
  - Mantener `Opening` como fuente única de campos del hueco,
    `HostOpeningBinding` como relación persistida y anfitrión con dependientes no
    borrable silenciosamente. Definiciones en biblioteca local atómica y
    embebidas en proyecto; autoría por plantillas/formularios cuando llegue
    BIM-6 (no ahora).
- **Justificación.** Resuelve ensamblajes (puerta completa con marco/hoja/
  manilla, mobiliario compuesto) reutilizando definiciones y parámetros sin
  duplicar geometría, mientras mantiene la frontera de seguridad: las piezas no
  pueden mutar topología ni pedir huecos; solo la raíz se asocia al anfitrión
  nativo. El DAG acotado y el cierre versionado deterministas encajan con
  persistencia offline, `contentHash` y fallo *fail-closed*; evita un modelo de
  instancias anidadas complejo antes de validar los casos reales. El patrón
  actual `Opening`/`OpeningValidation`/`DimensionAnchorMigration` demuestra que
  el núcleo puede mantener asociaciones y migraciones deterministas.
- **Riesgos y mitigaciones.** Explosión de DAG/piezas, ciclos, hashes/cierre
  obsoletos, ambigüedad de roles, cambio de una pieza que invalida ensamblajes,
  rendimiento de evaluación/caché y exceso de alcance hacia instancias hijas.
  Mitigación: DAG acíclico con límites, validación de piezas puras, `contentHash`
  del cierre, tests de ciclos/límites/hashes/ausencia, caché por hash de cierre/
  parámetros/contexto y autoría guiada por plantillas; validar en BIM-0 con
  puertas/ventanas y mobiliario reales. Si la evaluación supera presupuesto, se
  opta por simplificar el ensamblaje o posponer la jerarquía de instancias (no
  por scripts ni kernel innecesario).
- **Dependencias.** D1 (modelo espacial), D4 (verticalidad de huecos creados,
  aprobada; detalles de implementación pendientes), D10
  (comandos/propiedades, aprobada; detalles técnicos pendientes) y D11 (receta
  constructiva, aprobada en su alcance arquitectónico; contratos y detalles
  pendientes); se coordina con D3
  (formato nativo/cierre de definiciones, aprobada), D2 aprobada (F6.5/F6.6–F6.12 y
  absorción BIM-5/BIM-7) y D8/D9 para representación/posible módulo nativo.
- **Consecuencias sobre el roadmap.** D7 aprobada fija el alcance de BIM-6 sin
  cambiar su dependencia (BIM-1/3 + UI): componentes declarativos y control
  transaccional del núcleo, con la especificación de composición jerárquica en
  DAG y sin instancias hijas persistidas en v1. No aprueba implementación ni
  Gradle; cualquier ampliación posterior de capacidades o composición exige
  migración y nueva revisión/aprobación.

### 8.8 D8 — Estrategia de renderizado 3D y compatibilidad de toolchain

- **Estado:** **APROBADA.** **Filament** es el motor 3D, manteniendo la interfaz
  `SpatialRenderer`; **SceneView no está aprobado**. La aprobación es
  arquitectónica: no añade la dependencia ni toca Gradle; la versión, licencia y
  avisos, integración AAR/nativa, NDK/JDK, R8/16 KB, tamaño APK, CI y rendimiento
  en dispositivo requieren justificación/verificación antes de implementar.
- **Problema y hechos comprobados.** No existe render 3D en el proyecto; la UI
  es Compose/Canvas 2D (`EditorScreen` 5339 líneas), `Viewport` es ortográfico
  2D. El proyecto fija `minSdk 26`, `targetSdk 36`, `compileSdk 37.2`, JDK 17,
  AGP 9.4.1, Kotlin 2.5.0, Compose BOM 2026.12.00, sin NDK y sin dependencias
  Android adicionales. La vista 3D necesita aristas/secciones/wireframe,
  picking determinista testeable en JVM, HUD/texto accesible, offline y
  rendimiento medible en dispositivo de gama media; la norma oficial Android
  indica que ES 3.0 existe en API 18+ pero depende de la implementación GPU y
  debe comprobarse en runtime.
- **Alternativas.**
  1. **Filament (APROBADA; Apache-2.0; releases recientes v1.81.2/v1.82.0 de
     diciembre 2026):** render PBR maduro, OpenGL ES 3.0+/Vulkan, AAR Android;
     elegido como motor 3D tras `SpatialRenderer`. Añade librerías nativas/
     tamaño, integración GL/Compose, posibles requisitos de NDK 29/Java 21 si se
     construye desde fuentes (oficial) y validación AGP/Kotlin/R8/16 KB;
     orientado a PBR, no CAD: aristas/secciones/picking siguen siendo trabajo
     propio.
  2. **OpenGL ES 3.x propio (no elegido):** sin dependencia/licencia/APK extra;
     control de shaders, aristas, secciones y picking; escena derivada pura en
     `:geometry` con pruebas JVM; texto/HUD en Compose. Coste: ciclo de vida GL/
     contexto, shaders, cámara/iluminación, precisión float, driver bugs y
     matriz de dispositivos; se conserva solo como alternativa histórica no
     seleccionada.
  3. **SceneView (NO APROBADO):** Apache-2.0, v4.82.1, Compose sobre Filament
     1.77.3+ARCore 1.57.0; arrastra ARCore, requisitos `compileSdk 37`/AGP
     9.4.1/Kotlin 2.3.20+/JDK 21 para Gradle según sus docs recientes (proyecto
     actual JDK 17/Kotlin 2.5.0), orientado a glTF/AR; no forma parte de la
     decisión aprobada.
  4. **Motor de juego (LibGDX/jMonkey) o WebView+three.js:** peso, puente JS,
     arquitectura inadecuada, accesibilidad/offline frágiles; descartados.
- **Decisión aprobada y verificación pendiente.** Se adopta **Filament** tras la
  interfaz **`SpatialRenderer`**, que se mantiene como frontera entre modelo/
  escena y render. **SceneView no está aprobado.** En BIM-0 debe ejecutarse una
  verificación de integración/rendimiento con un plano real de LaserPlan
  (p. ej. 200 muros + 50 huecos y escalado a varios miles de sólidos) para
  fijar versión, licencia/avisos, integración AAR/nativa, requisitos NDK/JDK,
  R8/16 KB, tamaño APK, tiempo de CI/build, memoria, pérdida de contexto,
  fidelidad de aristas/secciones, picking determinista y frame time en API 36
  Release. **No se añade la dependencia ni se modifica Gradle en v1.6;**
  cualquier inclusión efectiva requiere justificación/verificación y
  autorización de implementación. Se mantiene la degradación documentada a 2D
  cuando el dispositivo no soporte la ruta 3D elegida.
- **Justificación.** La dirección arquitectónica aprueba Filament para
  aprovechar su madurez de render y mantener el modelo/escena desacoplados tras
  `SpatialRenderer`; la lógica CAD (aristas, secciones, picking, snapping y
  precisión) sigue en `:geometry` y no se delega en el motor. SceneView se
  descarta por ARCore/toolchain adicional y enfoque glTF/AR; GLES propio queda
  como alternativa no seleccionada.
- **Riesgos y mitigaciones.** Rendimiento/60 fps no medido; librerías nativas/
  tamaño de APK/NDK/JDK 17/Kotlin/R8/16 KB; pérdida de contexto; precisión
  float en coordenadas grandes; accesibilidad solo 3D; obligaciones de
  licencia/avisos. Mitigación: verificación BIM-0 con matriz de dispositivos
  API 26–36, origen local/precisión, presupuestos de frame time medidos en
  Release, HUD/propiedades/listados accesibles, fallback 2D, pruebas
  instrumentadas y actualización de `THIRD_PARTY_NOTICES`/assets antes de
  incorporar la dependencia; no confundir benchmark JVM con FPS Android.
- **Dependencias.** D1 (aprobada), D9 (aprobada), D10 (aprobada) y D11
  (aprobada en su alcance arquitectónico; contratos y detalles pendientes);
  BIM-0
  (verificación de integración) y BIM-4 (implementación). La integración nativa
  puede justificar un módulo dedicado según D9, previa aprobación; D8 no
  bloquea BIM-1/2/3.
- **Consecuencias sobre el roadmap.** Mantiene BIM-0 como verificación/ADR de
  integración Filament y BIM-4 como implementación de vista 3D tras
  `SpatialRenderer`; SceneView queda excluido. No cambia la numeración ni
  añade dependencias/módulos en esta revisión.

### 8.9 D9 — Módulos Gradle y fronteras de código

- **Estado:** **APROBADA.** Se mantienen inicialmente `:app` y `:geometry` con
  paquetes por subsistema; cualquier módulo o dependencia nueva debe justificarse
  (necesidad, licencia, CI/R8/tamaño) y aprobarse antes de crearse/añadirse. La
  aprobación no crea módulos ni modifica Gradle.
- **Problema y hechos comprobados.** Hay dos módulos: `:geometry` (Kotlin/JVM
  puro, JTS 1.20.0 encapsulado, kotlin-test) y `:app` (AGP/Compose/Material 3,
  `implementation(project(":geometry"))`). BIM añadirá modelo espacial,
  topología planar, geometría 3D, componentes paramétricos, documentación,
  persistencia y render; demasiados módulos añaden configuración/CI y fricción;
  demasiado pocos pueden erosionar la pureza JVM y permitir fugas Android/JTS.
- **Alternativas.**
  1. **Mantener `:geometry` + `:app` con paquetes por subsistema (recomendada
     v1):** `:geometry/bim/{model,plan,spatial,parametric,documentation,derive,persistence}`
     y `:app/bim/{session,planview,spatialview,render,export,ble}`; fronteras
     verificadas por pruebas/arquitectura (sin Android en `:geometry`, JTS
     interno, dominio sin Compose). Bajo coste y mantiene builds/CI simples.
  2. **Crear módulos nuevos tempranos (`:bim-core`, `:bim-persistence`,
     `:render3d`, etc.):** mejor aislamiento potencial, pero multiplica
     configuración, ciclos de compilación, versiones/CI y dependencias cruzadas
     sin necesidad medida; no recomendado ahora.
  3. **Módulo nativo/render separado solo si D8/D11 lo exige en el futuro**
     (p. ej. `:render3d`/wrapper Filament; no se prevé `:solid-kernel` JNI en
     v1 porque D11 no adopta kernel nativo): justificable por
     NDK/ABI/licencias/aislamiento de build con medición previa y aprobación;
     no crear por iniciativa propia.
- **Decisión aprobada.** Alternativa 1 para BIM v1: mantener inicialmente
  `:geometry` + `:app`; revisar solo si aparecen NDK/JNI/nativas (Filament u
  otro kernel), tiempos de build/CI medidos o necesidad de publicación
  independiente; cualquier módulo o dependencia nueva requiere justificación,
  licencia/R8/CI y aprobación antes de incorporarse.
- **Justificación.** La organización actual ya funciona y las pruebas JVM son
  rápidas; las fronteras de paquete cubren el aislamiento necesario, y el coste
  de mantener más Gradle no aporta valor hasta que exista un motivo real
  (regla anti-sobreingeniería de AGENTS). `:geometry` debe seguir siendo puro y
  portable para futuras pruebas JVM/3D.
- **Riesgos y mitigaciones.** Crecimiento de `:geometry`/`app` y fugas de
  dependencias (Android/JTS/Compose); mitigación: tests de arquitectura/imports,
  revisión de APIs, tamaño/tiempo de CI como métrica, separación interna por
  paquetes y contratos; si se degrada, evaluar split con evidencia.
- **Dependencias.** D1; se coordina con D8/D11 (D8 introduce nativas Filament;
  la D11 aprobada no adopta kernel nativo en v1, por lo que no requiere
  revisión de D9 en v1). No bloquea D2/D3/D4/D5/D6/D7/D10/D11 (aprobadas en su
  alcance arquitectónico).
- **Consecuencias sobre el roadmap.** No cambia Gradle ni crea módulos en
  BIM-0…8 mientras no se apruebe una necesidad nativa/medida; cualquier módulo
  futuro sería un incremento aprobado con impacto en CI/APK.

### 8.10 D10 — Sesión, vistas, historial y concurrencia

- **Estado:** **APROBADA (decisión arquitectónica, 2026-12-22).** Se aprueba la
  **alternativa 1: sesión única y vistas desacopladas**, como arquitectura
  preparada para edición 2D/3D y crecimiento BIM frente a ampliar los monolitos
  actuales o reescribir todo el editor. La aprobación es arquitectónica: **no
  declara funcionalidades implementadas ni autoriza código, dependencias o
  Gradle**. **Los detalles técnicos concretos no están aprobados** y se listan
  separados más abajo.
- **Problema y hechos comprobados.** `EditorViewModel` tiene 4404 líneas y 90
  ramas `is EditorIntent.*`; `EditorUiState` declara 86 campos `val`;
  `EditorScreen` tiene 5339 líneas y 20+ funciones de dibujo; `Selection` es
  `sealed` por tipo 2D; `Viewport` es ortográfico 2D; `EditRecorder.execute`
  captura snapshots completos de elementos/niveles/capas/materiales antes y
  después (O(N) por edición) y `GeometryModel.beginTransaction` copia los cuatro
  mapas; `EditorViewModel.refresh` recalcula unión/recorte/cotas y programa
  autosave. No hay estado de vista 3D ni derivación asíncrona. Ampliar estos
  monolitos bloquearía la edición 2D/3D desacoplada y el crecimiento BIM.
- **Alternativas.**
  1. **Sesión única + vistas desacopladas + comandos comunes (APROBADA):**
     documento/sesión con escritor serializado y snapshots inmutables por
     revisión; estado de documento compartido y estado (cámara/selección/
     herramientas/configuración visual) por vista; comandos y validaciones del
     núcleo BIM; `ChangeSet` para cambios confirmados, Undo/Redo,
     previsualizaciones temporales y derivación/caché identificada por revisión
     con descarte de resultados obsoletos; migración gradual sin reescritura
     completa del editor.
  2. **Ampliar los monolitos actuales con campos/intents 3D (no elegida):**
     menor coste inmediato, pero aumenta acoplamiento, riesgos de deuda y
     regresión, y dificulta edición 2D/3D y crecimiento BIM.
  3. **Reescritura total del editor de golpe (no elegida):** alcanza el destino
     arquitectónico, pero pierde la red de seguridad, la paridad 2D y el
     conocimiento de las políticas existentes; no se adopta como *big-bang*.
- **Decisión aprobada y alcance (vinculante):**
  1. **Modelo central:** un único documento BIM espacial 3D es la fuente de
     verdad. No existen modelos geométricos editables independientes para 2D y
     3D.
  2. **Ambas vistas editables:** la vista de planta (2D) permite crear y
     modificar elementos BIM; la vista 3D permite crear y modificar esos mismos
     elementos directamente en el espacio tridimensional.
  3. **Edición bidireccional:** ambas vistas operan sobre los mismos
     identificadores, parámetros, relaciones y geometría; los cambios
     realizados en una se reflejan en la otra.
  4. **Comandos comunes:** las dos vistas utilizan las operaciones y
     validaciones del núcleo BIM; ninguna modifica directamente la topología
     constructiva.
  5. **Estados desacoplados:** cada vista mantiene cámara, selección,
     herramientas y configuración visual propios, sin duplicar el modelo.
  6. **Coherencia transaccional:** sesión única, escritor serializado, comandos
     y transacciones; `ChangeSet` para cambios confirmados, Undo/Redo,
     previsualizaciones temporales y derivaciones identificadas por revisión,
     descartando resultados obsoletos.
  7. **Migración gradual:** BIM-2 incorpora sesión documental y edición 2D;
     BIM-4 incorpora edición 3D. El editor heredado puede retirarse o sustituirse
     sin esperar paridad funcional; solo se conserva temporalmente por necesidad
     técnica u operativa demostrable. Sin reescritura completa.
  - **Precisión de derivación y edición (sin cambiar el alcance aprobado):** las
    escenas y representaciones geométricas derivadas son de solo lectura; las
    vistas 2D/3D son editables mediante comandos comunes sobre el modelo BIM
    central; los cambios se reflejan al regenerar las vistas desde la nueva
    revisión; no existe edición directa de las escenas ni sincronización
    directa entre vistas.
- **Condición de alcance:** D10 no declara implementación de funcionalidades ni
  autorización de código, dependencias o Gradle; D1–D11 quedan aprobadas en su
  alcance arquitectónico (D11 aprobada el 22/12/2026; contratos y detalles
  técnicos no definidos pendientes de validación y desarrollo por fases). Se
  conservan D1–D9 sin cambios y la aprobación de D11 no autoriza por sí misma
  implementación, código, dependencias ni cambios de Gradle.
- **Detalles técnicos pendientes (NO aprobados):** nombres, APIs y estructura
  concreta de sesión/`CommandDispatcher`/comandos/`ChangeSet`/historial y
  deltas, estados de vista y su persistencia/aislamiento, escenas/render y
  planificador/cola de concurrencia, integración con `ProjectTaskScheduler`/
  `ProjectWriteGuard`/autosave, claves y mecanismos de caché/derivación
  asíncrona y descarte de obsoletos, reutilización selectiva de políticas puras del legado cuando esté justificada,
  sin depender de mantener el runtime antiguo, UI/propiedades/comandos 2D/3D concretos, pruebas y rendimiento.
  Ninguno de estos detalles se presenta como aprobado ni constituye contrato
  hasta su concreción/aprobación antes de implementar.
- **Justificación.** El objetivo de edición 2D/3D con comandos comunes exige una
  única sesión y estado compartido; las cifras actuales muestran que el
  monolito no es un punto de partida sostenible para 3D, vistas dobles,
  derivación de sólidos y autosave BIM. La migración gradual permite reutilizar políticas geométricas útiles y
  conservar los contratos BIM propios de atomicidad/backups, sin exigir paridad
  funcional con el editor heredado.
- **Riesgos y mitigaciones.** Regresión funcional en decenas de herramientas,
  pérdida de accesibilidad/i18n, coste de snapshots/derivación y concurrencia
  entre edición/render/autosave; mitigación (a concretar): aceptación BIM-2 según contratos BIM propios y corpus
  G0.1/G0.5, sin feature flag de retorno al legado, tests JVM/Robolectric/UI,
  pruebas de estrés de publicación atómica/descarte de revisión obsoleta,
  preservación de `ProjectTaskScheduler`/`ProjectWriteGuard` y de los contratos
  cerrados F5.2.3/F6.4.
- **Dependencias.** D1; se coordina con D3 (persistencia nativa/autosave,
  aprobada), D7 (componentes/propiedades, aprobada), D8 (vistas, aprobada) y D11
  (escenas, aprobada en su alcance arquitectónico; contratos y detalles
  pendientes). D10 ya está aprobada; su implementación se rige por las
  consecuencias de roadmap y sigue sujeta a autorización de fase y a los
  detalles técnicos pendientes. Los contratos cerrados F5.2.3/F6.4 de
  navegación, accesibilidad y edición se conservan como regresión obligatoria.
- **Consecuencias sobre el roadmap.** BIM-2 incorpora sesión documental y
  edición 2D aceptada por contratos BIM propios; BIM-4 incorpora edición 3D; el
  editor heredado es opcional y temporal, sin puerta de paridad funcional, sin reescritura
  completa; no añade fases ni cambia la numeración BIM. No inicia implementación
  ni modifica Gradle/código/dependencias.

### 8.11 D11 — Alcance geométrico 3D v1 y geometría constructiva (aprobada en su alcance arquitectónico el 22/12/2026; contratos y detalles técnicos pendientes)

- **Estado:** **APROBADA en su alcance arquitectónico (aprobación expresa del
  usuario, 22/12/2026).** Se mantiene la alternativa 1: geometría constructiva
  propia en Kotlin/JVM y JTS 1.20.0 encapsulado solo para 2D. La geometría
  independiente de Android, `Double`, milímetros internos, tolerancias
  centralizadas y topología compartida son principios obligatorios (D1). No se
  introduce un `SolidKernel` abstracto sin consumidor real ni se integran OCCT,
  Manifold o dependencias nativas en v1; B-rep general, booleanas 3D generales,
  malla libre e interoperabilidad IFC quedan fuera de D11. **Los contratos y
  detalles técnicos no definidos siguen pendientes de validación y desarrollo
  por fases; la aprobación no autoriza por sí misma implementación, código,
  dependencias ni cambios de Gradle.**
- **Problema y hechos comprobados.** El código actual solo trabaja en 2D con
  `Point2D`/polígonos y JTS encapsulado para overlay/recorte; no hay sólidos,
  extrusiones, paredes verticales ni kernel 3D. F6.6–F6.9 proponen pilares,
  suelos, cubiertas y escaleras; BIM necesita un alcance geométrico acotado,
  determinista, offline y ejecutable en Android, sin convertir a LaserPlan en un
  CAD B-rep general ni en un importador IFC. La consulta externa (§5.4) muestra
  el coste de OCCT (LGPL/NDK/tamaño), el carácter de malla de Manifold
  (Apache-2.0, NDK/JNI) y la opcionalidad de ES 3.x.
- **Alternativas.**
  1. **Geometría constructiva/paramétrica propia en Kotlin/JVM + JTS 2D
     encapsulado (alternativa 1, aprobada para v1; contratos y detalles
     pendientes):** muros verticales extruidos
     por perfil 2D; huecos resueltos analíticamente por partición de prismas;
     espacios, losas/suelos, pilares, cubiertas y escaleras paramétricas mediante
     recetas constructivas acotadas con límites precisos; encuentros 3D mediante
     bandas Z y perfiles 2D activos; componentes declarativos conforme a D7;
     fallback diagnóstico no válido para mediciones/cálculos; sin booleanas 3D
     generales, B-rep general, malla libre, IFC ni kernel nativo.
  2. **OCCT (B-rep completo):** potente para CAD/STEP, pero añade C++/NDK/JNI,
     tamaño/rendimiento móvil, obligaciones LGPL 2.1 con excepción (aviso,
     licencia, fuentes y posibilidad de biblioteca modificable) y complejidad de
     build/CI; sobredimensionado para v1; no propuesto.
  3. **Manifold como kernel principal o puerto:** Apache-2.0, v4.0.0 (2026-12-09),
     booleanas manifold robustas y bindings; pero es malla (no B-rep semántico),
     requiere integración C++/NDK/JNI y empaquetado Android a verificar; nombres
     topológicos no aptos para anclas persistentes; no como fuente de verdad ni
     como puerto abstracto en v1.
  4. **Formas libres/B-rep/IFC/STEP/glTF en v1:** amplía enormemente alcance,
     dependencias y superficie de fallos; IFC no está en el alcance de
     exportación F6.12 (DXF/SVG/PDF), la interoperabilidad IFC queda fuera de
     D11 y glTF/IFC requieren decisión aparte; no v1.
- **Alcance arquitectónico BIM v1 aprobado (contratos y detalles técnicos no definidos pendientes de validación y desarrollo por fases):**
  - **Entidades:** muros verticales, huecos (verticalidad relativa a `zBase`
    según D4, `UNSET` en datos antiguos), espacios (extensión vertical D5 con
    diagnósticos no bloqueantes), losas/suelos, pilares, cubiertas y escaleras
    **paramétricas**; **componentes declarativos conforme a D7** (composición
    jerárquica en DAG, piezas derivadas, anfitrión nativo/raíz, capacidades
    cerradas v1 y evaluador acotado).
  - **Implementación gradual (sin fases nuevas ni cambio de numeración):**
    **BIM-3** muros verticales, huecos y espacios con derivación 3D (extrusión/
    partición, encuentros, sólidos de espacios); **BIM-5** losas/suelos,
    pilares, cubiertas y escaleras paramétricas; **BIM-6** componentes
    declarativos D7 y biblioteca local. **BIM-0** debe validar los encuentros 3D
    y los límites geométricos/validez antes de implementar.
  - **Encuentros 3D:** el rango Z de muros que comparten vértice se divide en
    **bandas Z** por bases y extremos superiores ordenados (incluyendo
    `baseOffsetMm`); en cada banda se aplican los claims de RAW_UNION de los
    **perfiles 2D activos** y se extruyen las celdas disjuntas de la partición.
    Cada celda conserva el conjunto exacto de `wallId` contribuyentes, sin
    propietario semántico exclusivo; la unión física se contabiliza una sola
    vez y el reparto de cantidades queda separado. Fuera de una banda el muro
    conserva su perfil propio completo. Contempla encuentros **L, T, cruzados
    y oblicuos**, distintas **bases y alturas**, `baseOffsetMm`,
    **terminaciones** (extremos libres) y **huecos próximos** a encuentros.
    Ambigüedad/sliver/vacío no resoluble o conflicto de hueco próximo produce
    diagnóstico y fallback marcado, nunca una unión presentada como correcta.
    **BIM-0 debe validar estos casos** y determinar tolerancias mediante el
    corpus reproducible, además de concretar la política de huecos próximos.
  - **Límites geométricos precisos (sin «básico» ambiguo; detalle en §4.3/§4.4):**
    - **Espacio:** sólido cerrado por extrusión vertical de contorno planar
      simple (sin islas interiores ni puentes) entre `zBaseSpace` y `zTopSpace`
      según D5 (fórmulas concretas pendientes); sin booleanas 3D generales; los
      desajustes con muros se diagnostican sin autoajuste; volumen/superficies
      solo si el sólido es válido.
    - **Losa/suelo:** prisma horizontal de espesor constante finito positivo
      (`thicknessMm > 0`) entre `offsetMm` y `offsetMm+thicknessMm` sobre
      contorno planar simple con huecos simples opcionales; sin losas
      inclinadas, booleanas 3D generales ni recorte/fusión con otros sólidos.
    - **Pilar:** prisma recto vertical de sección rectangular o circular
      constante entre base y extremo; sin secciones compuestas/irregulares ni
      booleanas 3D generales.
    - **Cubierta:** plana o inclinada de un único faldón sobre contorno simple
      con pendiente, alero y espesor constantes; sin cubiertas curvas, múltiples
      faldones con encuentros complejos, huecos de cubierta ni booleanas 3D
      generales; parámetros/validaciones exactos pendientes de BIM-0/BIM-5.
    - **Escalera:** composición de peldaños y descanso prismáticos rectos
      derivada de elevaciones y parámetros; sin peldaños compensados/curvos,
      caracol ni curvas libres; sólidos por pieza cerrados/válidos; variantes
      exactas de giro/descanso y validaciones dimensionales pendientes de
      BIM-0/BIM-5.
  - **Validez geométrica, identidad y fallback:** cuando corresponda, los sólidos
    son cerrados y válidos, sin degeneraciones ni autointersecciones no
    admitidas, con volúmenes finitos y positivos. La identidad semántica se
    resuelve siempre mediante **IDs BIM** (elemento y rol), **nunca índices de
    malla**. Los fallbacks diagnósticos se marcan y **no pueden usarse como
    geometría válida para mediciones ni cálculos** (volúmenes, superficies,
    listados); se distinguen visualmente y conservan diagnóstico.
  - **Precisión y determinismo:** cálculo en `Double` en milímetros, tolerancias
    centralizadas en `GeometryTolerances` (valores espaciales concretos
    pendientes de BIM-0), orden determinista por ID, validación de sólidos antes
    de publicar y pruebas numéricas/regresión.
  - **Sin kernel abstracto ni dependencias nativas en v1:** el alcance
    aprobado de D11 no introduce `SolidKernel` ni puerto de kernel de sólidos
    sin consumidor real; no se integran OCCT, Manifold ni herramientas nativas;
    JTS queda encapsulado solo para 2D. Cualquier ampliación futura a B-rep
    general, booleanas 3D generales o malla libre exige ADR/decisión posterior,
    consumidor real, spike y aprobación de dependencia/módulo (D8/D9). IFC queda
    fuera de D11.
- **Justificación.** Cubre las necesidades arquitectónicas de v1 y absorbe
  F6.6–F6.9 conforme a **D2 aprobada**, aplicando el principio de objetos
  paramétricos y D7, manteniendo ausencia de dependencias nativas, determinismo
  JVM, precisión mm y tamaño APK contenido; encaja con D8 (escena derivada) y D9
  (módulos). Los límites precisos evitan ambigüedad y los fallbacks quedan
  excluidos de mediciones/cálculos.
- **Riesgos y mitigaciones.** Ambigüedades/slivers en encuentros 3D con
  alturas/bases distintas, `baseOffsetMm`, terminaciones y huecos próximos;
  límites de cubierta/escalera, precisión y rendimiento. Mitigación: validación
  BIM-0 de bandas Z/perfiles 2D activos y casos L/T/cruzados/oblicuos con
  pruebas numéricas, tolerancias explícitas centralizadas, diagnósticos/fallback
  marcados y no válidos para mediciones/cálculos, pruebas de validez/volúmenes/
  secciones y límites documentados; cualquier kernel nativo queda fuera de v1 y
  requeriría spike/licencia/NDK/aprobación posteriores.
- **Dependencias.** D1; se coordina con D3 (formato nativo de sólidos/
  relaciones, aprobada), D7 (componentes declarativos, aprobada), D8/D9
  (render/módulos) y D2 aprobada (absorción F6.6–F6.9 en BIM-5); D4/D5 (D4 y
  D5 aprobadas con detalles pendientes); BIM-0/BIM-3/BIM-5/BIM-6. No requiere
  revisión de D8/D9 porque no se adopta kernel nativo en v1.
- **Consecuencias sobre el roadmap.** D11 queda aprobada en su alcance
  arquitectónico (22/12/2026; alternativa 1 mantenida sin alterar su alcance);
  BIM-3, BIM-5 y BIM-6 implementan el alcance v1 por fases (sin crear fases ni
  cambiar la numeración BIM-0…BIM-8); BIM-0 incorpora la validación de
  encuentros 3D y límites geométricos; cualquier ampliación a B-rep
  general/formas libres/IFC/Manifold/OCCT/booleanas 3D generales requiere
  fase/ADR posterior, dependencia y aprobación expresa; no se implementa 3D en
  F6. Los contratos y detalles técnicos no definidos siguen pendientes de
  validación y desarrollo por fases; la aprobación no autoriza por sí misma
  implementación, código, dependencias ni cambios de Gradle.

### 8.11.1 Contratos técnicos BIM-0 — geometría y validación

La especificación verificable de G0.1–G0.6 se mantiene en
docs/BIM_0_GEOMETRY_CONTRACTS.md. **Decisiones aprobadas para BIM-0:** procedencia compartida por conjunto
exacto de wallId contribuyentes; dominio cuantitativo de producto v1 aprobado
expresamente el 22/12/2026 según docs/BIM_0_GEOMETRY_CONTRACTS.md §2.6; y
determinación experimental de tolerancias mediante corpus reproducible. La
aprobación del dominio no aprueba umbrales de tolerancia, modelo de precisión
JTS, estructuras de datos, presupuestos de rendimiento ni APIs no demostrados.
El protocolo de fixtures, cobertura de fronteras y campañas G0.1/G0.5 se
especifica en §2.4 y §6 del contrato BIM-0; su documentación no afirma que el
corpus se haya construido ni ejecutado.

**Diseño técnico integrado:** `docs/history/BIM_0_TECHNICAL_DESIGN.md` concreta el
modelo de derivación, el pipeline conceptual de bandas Z, la separación de
regiones/procedencia, el ciclo transaccional, el plan experimental y las
fronteras G0.6. Es una propuesta para revisión, no una aprobación de APIs,
algoritmos completos ni implementación. G0.2 conserva pendientes las reglas de
límites, caras entre bandas y recortes de huecos en encuentros.

**Dominio numérico de producto v1 (alcance y cifras aprobados el 22/12/2026):**
edificación residencial y comercial, incluidos edificios de varias plantas;
infraestructura territorial y GIS quedan fuera de v1. Se aprueban los límites
y objetivos cuantitativos de docs/BIM_0_GEOMETRY_CONTRACTS.md §2.6: extensión
horizontal de hasta 2.000.000 mm por eje; coordenadas X/Y del marco local entre
-2.000.000 y +2.000.000 mm; elevación Z entre -100.000 y +500.000 mm;
extensión vertical total de hasta 600.000 mm; dimensión lineal positiva desde
1 mm; rasgo geométrico objetivo de 1 mm en operaciones/categorías que declaren
soporte; entrada manual habitual de 1 mm con valor explícito de 0,1 mm; y
conservación del valor/resolución suministrados por importación o BLE. Se
separan límites de producto, precisión numérica, tolerancias geométricas y
resolución de entrada. La aprobación no demuestra conformidad de algoritmos ni
aprueba tolerancias o precisión/rejilla JTS. Véase §2.5–§2.6 del contrato BIM-0.

La matriz define pruebas y resultados esperados, pero no afirma que estén
implementados o ejecutados. BIM-0 solo podrá cerrarse tras validar los contratos,
construir y ejecutar el corpus, revisar los resultados y resolver los riesgos
abiertos. Esta documentación no autoriza código de producción, dependencias,
cambios de Gradle ni el inicio de BIM-1/BIM-3.

### 8.12 Compatibilidad cruzada, dependencias y orden crítico de decisión

La siguiente matriz resume dependencias y posibles conflictos si se elige una
alternativa distinta de la recomendada. **Estado: D1–D11 aprobadas en su alcance
arquitectónico en el alcance de §8.0 (D11 aprobada el 22/12/2026); contratos y
detalles técnicos no definidos de D3/D4/D5/D6/D10/D11 pendientes de validación y
desarrollo por fases; la aprobación de D11 no autoriza por sí misma
implementación, código, dependencias ni cambios de Gradle.**

| Decisión (estado) | Depende de | Compatibilidad con el conjunto recomendado | Conflicto/efecto si se elige otra alternativa |
|---|---|---|---|
| D1 (**aprobada**) | — (decisión raíz) | Núcleo espacial único; base de 2D/3D editables y offline | Evolución incremental acopla 3D al modelo 2D; 2D+3D separados rompe fuente única |
| D2 (**aprobada**) | D1 | **Congelar y absorber:** detiene nuevas funcionalidades del legado; F6.6–F6.9→BIM-5 y F6.10–F6.12→BIM-7 con dependencias granulares; F6.5 parcialmente completada; editor heredado opcional, sin puerta de paridad BIM-2 | Completar F6 antes duplica entidades/migración; híbrido crea dos modelos/flujos (no aprobados) |
| D3 (**aprobada**) | D1, D7, D11 (campos/relaciones a persistir) | **Formato BIM nativo propio desde cero**, sin migración ni compatibilidad legacy; identificación de formato/versión; guardado atómico offline, recuperación, backups e integridad; objetos paramétricos, parámetros, relaciones y versiones persistentes; geometría derivada reconstruible; importación legacy futura independiente. **Detalles técnicos concretos (nombre interno, esquema, serialización, integridad, escritura/backups) pendientes de aprobación** | Migrar `laserplan-plan` a v6: descartado por D3. SQLite añade dependencia/KSP sin benchmark/aprobación |
| D4 (**aprobada**) | D1 | **Aprobada:** `sillHeightMm` relativo a `zBase` (incluye `baseOffsetMm`), puertas/pasos `Defined(0)`, ventanas con alféizar explícito, datos antiguos `UNSET`, validación de límites/compatibilidad por el núcleo BIM (rechazo de la operación o diagnóstico según el tipo de modificación), conservación relativa y revalidación al cambiar el muro, sin modificaciones geométricas silenciosas; detalles de implementación pendientes (incluido el tratamiento 3D de `UNSET`) | Valor por defecto inventa medidas; datum del nivel desacopla del `baseOffsetMm`; bloquear carga/importación rompe apertura de proyectos |
| D5 (**aprobada**) | D1 | **Aprobada:** extensión vertical de espacios con `LevelHeight` derivada y `Unconnected(heightMm)` opcional; independencia vertical entre muros y espacios; diagnósticos no bloqueantes; ausencia de ajustes geométricos automáticos; detalles técnicos pendientes (plano base/fórmulas, diagnósticos, volumen) | Altura artificial duplica/diverge; recortar/estirar muros o espacios automáticamente es mutación silenciosa rechazada; sin volumen degrada 3D/listados |
| D6 (**aprobada**) | D1 | **Aprobada:** separación entre elementos BIM y primitivas gráficas 2D con persistencia diferenciada, edición 2D, sin sólidos 3D, sin modificar topología y sin conversión automática a elementos BIM; detalles técnicos pendientes | Conversión automática inventa semántica y mezcla modelos (rechazada); borrar pierde datos y flujo 2D (rechazado); conversión explícita futura fuera de D6 |
| D7 (**aprobada**) | D1, D4, D10, D11 | Componentes inteligentes acotados y auditables; composición jerárquica en DAG de definiciones, anfitrión solo nativo/raíz, piezas derivadas y puerta/ventana asociativa | Sin composición limitan ensamblajes; instancias hijas en v1 complican ciclo de vida; scripts/topología libre o componentes anfitriones rompen seguridad/determinismo |
| D8 (**aprobada**) | D1, D10, D11 | **APROBADA:** Filament tras `SpatialRenderer`; SceneView no aprobado; sin dependencia/Gradle añadidos aún | GLES propio no elegido; SceneView excluido; Filament añade nativas/toolchain/tamaño pendientes de verificación antes de Gradle |
| D9 (**aprobada**) | D1, D8, D11 (si hay nativas) | Dos módulos + paquetes; sin Gradle nuevo en v1 | Módulos tempranos añaden coste CI; nativas sin módulo aislado acoplan `:app`/`:geometry` |
| D10 (**aprobada**) | D1 | **Aprobada (alternativa 1):** sesión única y vistas desacopladas; modelo central único; ambas vistas editables; edición bidireccional; comandos comunes; estados desacoplados; coherencia transaccional (`ChangeSet`, Undo/Redo, previsualizaciones, derivaciones por revisión y descarte de obsoletos); migración gradual BIM-2 (2D)/BIM-4 (3D) sin reescritura completa; detalles técnicos pendientes | Ampliar monolitos bloquea 3D y pruebas; reescritura big-bang pierde experiencia acumulada y aumenta el riesgo de regresión; no elegidas |
| D11 (**aprobada** en su alcance arquitectónico el 22/12/2026; contratos y detalles técnicos pendientes) | D1 | Constructiva propia determinista en Kotlin/JVM (`Double`, mm, tolerancias centralizadas) + JTS 2D encapsulado; muros verticales, huecos, espacios, losas, pilares, cubiertas y escaleras paramétricas; componentes D7 en DAG con piezas derivadas; gradual BIM-3/BIM-5/BIM-6; encuentros con bandas Z y perfiles 2D activos validados en BIM-0; sólidos cerrados/válidos con volumen finito positivo, IDs BIM y fallback no válido para mediciones/cálculos; sin `SolidKernel` abstracto, OCCT/Manifold/nativas, B-rep general, booleanas 3D generales, malla libre ni IFC (fuera de D11) | OCCT/Manifold como base añaden NDK/licencias/tamaño y riesgo; IFC/glTF amplían alcance |

> **Terminología de dependencias:** la columna «Depende de» recoge
> prerrequisitos duros de decisión/implementación. Las relaciones «se coordina
> con» citadas en §8.1–§8.11 son vínculos de coherencia/planificación y no se
> representan como aristas duras ni introducen ciclos; el grafo de dependencias
> duras de esta matriz es estrictamente acíclico.

**Orden crítico y estado (2026-12-22):**

1. **D1–D11 están aprobadas en su alcance arquitectónico (D11 el 22/12/2026):**
   D1 fija el modelo BIM espacial 3D
   único, vistas 2D/3D editables, geometría independiente de Android, mm y
   topología compartida; D2 fija congelar y absorber, F6.5 parcialmente
   completada, F6.6–F6.9→BIM-5, F6.10–F6.12→BIM-7; editor heredado opcional, sin puerta de
   paridad funcional BIM-2; D3 fija el formato BIM nativo desde cero, sin migración
   ni compatibilidad legacy, con persistencia offline atómica, recuperación,
   backups e integridad, datos paramétricos/relaciones/versiones persistentes y
   geometría derivada reconstruible; sus detalles técnicos concretos quedan como
   propuestas no aprobadas; D4 fija la posición vertical de huecos relativa a la
   base real del muro `zBase` (incluyendo `baseOffsetMm`), puertas/pasos
   `Defined(0)`, ventanas con alféizar explícito, datos antiguos `UNSET`,
   validación de límites/compatibilidad por el núcleo BIM (rechazo de la
   operación o diagnóstico según el tipo de modificación), conservación relativa
   y revalidación al cambiar el muro, sin modificaciones geométricas
   silenciosas, con detalles de implementación pendientes; D5 fija la extensión
   vertical de espacios con `LevelHeight` derivada, `Unconnected(heightMm)`
   opcional, independencia vertical entre muros y espacios, diagnósticos no
   bloqueantes y ausencia de ajustes geométricos automáticos, con detalles
   técnicos pendientes; D6 fija la separación entre elementos BIM y primitivas
   gráficas 2D (persistencia diferenciada, edición 2D, sin sólidos 3D, sin
   modificar topología y sin conversión automática a elementos BIM), con
   detalles técnicos pendientes; D10 fija la sesión única y vistas desacopladas
   con los siete acuerdos de modelo central único, ambas vistas editables,
   edición bidireccional, comandos comunes, estados desacoplados, coherencia
   transaccional (`ChangeSet`, Undo/Redo, previsualizaciones, derivaciones por
   revisión y descarte de obsoletos) y migración gradual BIM-2/BIM-4 sin
   reescritura completa, con detalles técnicos pendientes; D11 fija el alcance
   geométrico 3D v1 (alternativa 1 precisada en §8.11; contratos y detalles
   técnicos pendientes). Ninguna aprobación inicia implementación ni autoriza
   por sí misma código, dependencias o cambios de Gradle.
2. **D11 está aprobada en su alcance arquitectónico y no está pendiente de
   aprobación** (aprobación expresa del usuario, 22/12/2026); sus contratos y
   detalles técnicos no definidos siguen pendientes de validación y desarrollo
   por fases. La validación de encuentros 3D/límites geométricos se realiza en
   BIM-0, y la especificación de D7 se valida en BIM-6. Los contratos y
   detalles técnicos pendientes de D3/D4/D5/D6/D10/D11 deben concretarse y
   aprobarse antes de implementarlos, con autorización de fase.
3. **D11 ya no bloquea como decisión pendiente antes de BIM-3/BIM-5/BIM-6**; su
   desarrollo gradual por fases y validación en BIM-0 requieren autorización de
   implementación y la concreción de sus contratos y detalles técnicos
   pendientes. D3, D4, D5, D6 y D10 ya no bloquean
   como decisiones BIM-1 (formato nativo desde cero, verticalidad de huecos,
   extensión vertical de espacios, separación de primitivas 2D y sesión única
   con vistas desacopladas definidas en su alcance; BIM-2 implementa la sesión
   documental y edición 2D y BIM-4 la edición 3D). La importación legacy futura
   queda fuera del orden crítico del formato nativo y requeriría
   diseño/aprobación propios.
4. **D8 está aprobada: Filament tras `SpatialRenderer`; SceneView no aprobado.**
   BIM-0 debe verificar integración/versión/NDK/R8/licencias/rendimiento antes de
   añadir Gradle; **D9 está aprobada** (`:app`/`:geometry`; cualquier módulo o
   dependencia nueva requiere justificación y aprobación).
5. Cualquier ampliación posterior de D3/D4/D5/D6/D7/D8/D9/D10/D11 requiere versión/ADR
   y aprobación expresa. El conjunto aprobado D1–D11 es
   coherente con una plataforma BIM propia, offline, con un único modelo
   espacial editable desde 2D y 3D; los contratos y detalles técnicos no
   definidos siguen pendientes de validación y desarrollo por fases; las
   dependencias duras de §8.12 siguen
   siendo acíclicas y no obligan a crear módulos ni adoptar dependencias en esta
   revisión.

### 8.13 Consecuencias sobre el roadmap y sobre los documentos

- **No se cambia la numeración del roadmap en esta revisión.** Las fases
  BIM-0…BIM-8 y sus dependencias permanecen como en §6.2; las aprobaciones
  D1–D11 en su alcance arquitectónico no autorizan por sí mismas implementar
  ninguna fase, ni tocar código, dependencias o Gradle. D11 (aprobada el
  22/12/2026) mantiene el reparto gradual BIM-3/BIM-5/BIM-6 y la validación de
  encuentros 3D/límites geométricos en BIM-0, sin crear fases ni alterar su
  alcance; sus contratos y detalles técnicos no definidos siguen pendientes de
  validación y desarrollo por fases.
- **D2 aprobada (congelar y absorber):** se detienen nuevas funcionalidades del
  modelo heredado; **F6.5 queda parcialmente completada** (F6.5.1.1/F6.5.1.2
  cerradas y no reabiertas; resto no implementado/congelado); F6.6–F6.9 se
  absorben en BIM-5, y F6.10–F6.12 en BIM-7 con las dependencias granulares de
  §6.2.1; el editor/modelo heredado es opcional y no existe puerta de paridad
  funcional BIM-2. No se implementa código/Gradle ni se reabren fases cerradas.
- **D3 aprobada (formato BIM nativo):** el formato BIM nativo sustituye en el
  diseño al esquema v6 heredado y se define desde cero, sin migración ni
  compatibilidad legacy; el importador legacy no forma parte de la carga nativa
  ni de BIM-1. La futura importación legacy independiente requerirá
  diseño/aprobación propios. La persistencia nativa incluye identificación de
  formato/versión, guardado atómico, recuperación, backups, integridad y
  reconstrucción de derivados. Los detalles técnicos concretos (nombre/identificador
  interno, esquema, serialización, algoritmo de integridad, estrategia de
  escritura/backups) no están aprobados (§4.8.2, §8.3).
- **D4 aprobada (verticalidad de huecos):** `sillHeightMm` se mide desde la
  base real del muro (`zBase = level.elevationMm + baseOffsetMm`); puertas y
  pasos usan `Defined(0)`; las ventanas exigen alféizar explícito; los datos
  antiguos sin valor se representan como `UNSET` (sin alféizar inventado,
  conservando la apertura y el símbolo 2D). El núcleo BIM valida límites y
  compatibilidad; según el tipo de modificación, rechaza la operación o emite un
  diagnóstico. Cambiar el muro conserva la posición relativa y revalida el
  encaje vertical sin modificaciones geométricas silenciosas. Los detalles de
  implementación concretos (representación/DTO/serialización, identificadores
  exactos de diagnóstico, UI guiada, tolerancia literal, criterio concreto de
  rechazo o diagnóstico, tratamiento/representación 3D de huecos antiguos `UNSET`
  y pruebas) no están aprobados; son propuestas pendientes (§8.4). No inicia
  implementación ni modifica código/Gradle.
- **D5 aprobada (extensión vertical de espacios):** el espacio dispone de
  extensión vertical con `LevelHeight` derivada de la altura del nivel (sin
  persistir una altura artificial) y `Unconnected(heightMm)` opcional. La
  extensión vertical del espacio es independiente de la de sus muros
  delimitadores; las diferencias se señalan con diagnósticos derivados no
  bloqueantes y sin ajustes geométricos automáticos (no se recortan, estiran,
  desplazan ni asignan alturas automáticamente). Los detalles técnicos concretos
  (representación/DTO/serialización, plano base y fórmulas propuestas,
  identificadores/mensajes/tolerancia de diagnóstico, invalidez dura,
  volumen/superficies y convenciones, UI/listados y pruebas) no están aprobados;
  son propuestas pendientes (§8.5). No inicia implementación ni modifica
  código/Gradle.
- **D6 aprobada (separación de primitivas gráficas 2D):** las primitivas
  gráficas 2D permanecen separadas de los elementos BIM, con persistencia
  diferenciada y edición 2D; no generan sólidos 3D, no modifican la topología y
  no se convierten automáticamente en elementos BIM. Los detalles técnicos
  concretos (tipo/campos/DTO/serialización, conjunto exacto de primitivas,
  estilos/capas, render/selección/leyenda/listados/exportación, mapeo legacy
  futuro y pruebas) no están aprobados; son propuestas pendientes (§8.6). No
  inicia implementación ni modifica código/Gradle.
- **D10 aprobada (sesión única y vistas desacopladas):** alternativa 1 frente a
  ampliar los monolitos o reescribir el editor; un único documento BIM espacial
  3D es la fuente de verdad (sin modelos geométricos editables independientes
  2D/3D); ambas vistas son editables (planta y 3D crean/modifican los mismos
  elementos BIM, incluida la edición 3D directa); las escenas y representaciones
  geométricas derivadas son de solo lectura, los cambios se reflejan al
  regenerar las vistas desde la nueva revisión y no existe edición directa de
  las escenas ni sincronización directa entre vistas; edición bidireccional
  sobre los mismos identificadores/parámetros/relaciones/geometría; comandos comunes
  y validaciones del núcleo BIM sin modificar directamente la topología
  constructiva; estados de vista desacoplados (cámara, selección, herramientas y
  configuración visual propios sin duplicar el modelo); coherencia transaccional
  (sesión única, escritor serializado, comandos/transacciones, `ChangeSet`,
  Undo/Redo, previsualizaciones temporales, derivaciones por revisión y descarte
  de obsoletos); y migración gradual (BIM-2 sesión documental + edición 2D;
  BIM-4 edición 3D; el editor heredado es opcional y temporal, sin puerta de
  paridad BIM-2 ni obligación de convivencia; sin reescritura completa). Los
  detalles técnicos concretos
  (APIs/clases, `ChangeSet`/historial, cola/concurrencia, caché/derivación,
  estados de vista, migración incremental y pruebas) no están aprobados; son
  propuestas pendientes (§8.10). Decisión arquitectónica: no declara
  funcionalidades implementadas ni autoriza código, dependencias o Gradle.
- **Trazabilidad aprobada F6 → BIM:**
  F6.6 pilares → BIM-5;
  F6.7 suelos → BIM-5; F6.8 cubiertas → BIM-5; F6.9 escaleras → BIM-5;
  F6.10 mediciones/BLE → BIM-7; F6.11 listados/informes → BIM-7; F6.12
  DXF/SVG/PDF → BIM-7 (con el desglose por entregable de §6.2.1: la base 2D
  puede empezar tras BIM-2 y no espera BIM-3…BIM-6). El resto de F6.5 (alféizar, divisiones/correderas,
  etiquetas, listado puertas/ventanas, `PASSAGE` en UI, hit ampliado) se
  distribuye como capacidades futuras en BIM-3/6/7 sin declarar F6.5 cerrada.
- **D11 aprobada en su alcance arquitectónico (22/12/2026; alternativa 1
  mantenida sin alterar su alcance):** geometría constructiva propia en
  Kotlin/JVM y JTS encapsulado para 2D, `Double`, mm y tolerancias centralizadas
  — con alcance arquitectónico v1 (muros verticales, huecos, espacios, losas,
  pilares, cubiertas y escaleras paramétricas; componentes declarativos D7),
  reparto gradual BIM-3/BIM-5/BIM-6, validación de encuentros 3D (bandas Z y
  perfiles 2D activos; L/T/cruzados/oblicuos, bases/alturas distintas,
  `baseOffsetMm`, terminaciones y huecos próximos) y límites geométricos/
  validez en BIM-0; sólidos cerrados/válidos con volumen finito positivo,
  identidad por IDs BIM y fallback diagnóstico no válido para mediciones/
  cálculos; límites precisos de espacios, losas, cubiertas y escaleras; sin
  `SolidKernel` abstracto, OCCT/Manifold/nativas, B-rep general, booleanas 3D
  generales, malla libre ni IFC (interoperabilidad IFC fuera de D11). D11 no
  está pendiente de aprobación; sus contratos y detalles técnicos no definidos
  siguen pendientes de validación y desarrollo por fases, y la aprobación no
  autoriza por sí misma implementación, código, dependencias ni cambios de
  Gradle (§8.11).
- **Dependencias externas:** ninguna se añade en esta revisión. Filament está
  aprobado como motor (D8), pero la inclusión efectiva de la dependencia, su
  versión y cualquier módulo nuevo (D9) requieren justificación/verificación de
  licencia/avisos, NDK/JDK, R8/16 KB, CI, tamaño y autorización de
  implementación; D3/D11 proponen benchmarks/spikes del formato nativo y del
  alcance 3D respectivamente (sin kernel nativo en v1). Cualquier adopción
  futura requiere actualizar `THIRD_PARTY_NOTICES`, assets/licenses, R8/Release
  y CI.
- **Documentación:** `AGENTS.md`, `docs/PROJECT_STATUS.md` y
  `docs/history/PLAN_EDITOR_2D.md` se mantienen sincronizados con esta revisión v1.11
  (D1–D11 aprobadas en su alcance arquitectónico; D10: sesión única y vistas
  desacopladas, ambas vistas editables, edición bidireccional, comandos
  comunes, estados desacoplados, coherencia transaccional y migración gradual
  BIM-2/BIM-4 sin reescritura completa; D11 aprobada el 22/12/2026 con contratos
  y detalles técnicos pendientes; KDoc obligatorio para el nuevo código Kotlin
  BIM; D12 resuelta documentalmente y no reabierta; base `f22b283` publicada
  (KDoc/D12) y esta corrección documental del estado de D11 en commit posterior
  con `[skip ci]`), sin reescribir los
  contratos F6; `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md` no se modifica (mantiene
  su referencia de estado v1.5 sin cambio de contrato gráfico).

---

## 9. Dudas abiertas (requieren investigación/spike, no decisión inmediata)

1. **Encuentros 3D de muros con alturas/bases distintas:** validación numérica
   y de estabilidad en BIM-0 de la política de bandas Z y perfiles 2D activos
   definida en §4.4/§8.11, incluyendo encuentros L/T/cruzados/oblicuos,
   `baseOffsetMm`, terminaciones y huecos próximos, y tolerancias concretas
   para slivers/ambigüedades y conflictos.
2. **Comportamiento real de los algoritmos 2D actuales** al alimentarlos con la
   proyección del nuevo modelo: ¿se portan con adaptadores mínimos o exigen
   reescritura? Medir en BIM-1.
3. **Rendimiento de serialización del formato BIM nativo** en proyectos
   grandes, coste de integridad y autosave, una vez decididos el mecanismo, el
   algoritmo de integridad y la estrategia de escritura; umbral para considerar
   optimización o almacenamiento incremental (con aprobación de dependencia si
   corresponde).
4. **Integración y rendimiento de Filament (motor aprobado):** presupuesto de
   elementos, memoria, pérdida de contexto, precisión float, compatibilidad real
   con dispositivos API 26–36, versión/AAR o nativo, NDK/JDK, licencia/avisos,
   R8/16 KB, tamaño APK y frame time en Release; SceneView no aprobado y GLES
   propio no elegido.
5. **Validación de la especificación de componentes paramétricos (D7 aprobada):**
   validar con puertas/ventanas y equipamiento reales si bastan la receta
   constructiva acotada (D11 aprobada en su alcance arquitectónico; contratos y
   detalles pendientes), la composición en DAG, las reglas
   declarativas de anfitrión y un hueco real por instancia; detectar casos que
   exijan operaciones fuera del subconjunto constructivo acotado antes de
   ampliar el contrato o plantear kernel/dependencia, que queda fuera de v1 y
   requiere ADR/aprobación posterior.
6. **Anclas de cota existentes:** inventario de usos reales y tasa de orfandad al
   migrar a referencias semánticas; diseñar pruebas con planos reales.
7. **Convenciones de medición/volumen** entre categorías (solapes muro/losa,
   huecos, marcos, cubiertas) y su documentación antes de listados/exportación.
8. **Alcance exacto de F6.10–F6.12** tras BIM: qué exportaciones 3D quedan
   fuera y cómo se documentan las limitaciones; la interoperabilidad IFC queda
   fuera de D11 y requiere decisión/ADR aparte.
9. **Objetivo de dispositivos y rendimiento** para considerar aceptable la vista
   3D (gama media API 36, Release/R8) y si F5.4 se absorbe en BIM-8.
10. **Política de propiedad, capa/visibilidad y desvinculación** de huecos
    solicitados por componentes (herencia desde componente/anfitrión, comando de
    desvinculación, actualización de definición) y casos de varios huecos por
    instancia; validar con usuarios y prototipos antes de fijar los detalles de
    implementación de D7 (ya aprobada en su alcance arquitectónico).
11. **Límites geométricos y validez de espacios, losas, cubiertas y escaleras
    (D11 aprobada en su alcance arquitectónico; validación pendiente):** validar en BIM-0/BIM-5 los contornos
    admitidos, huecos simples, pendientes/aleros, peldaños/descansos, campos/
    tolerancias de validación de sólidos cerrados/válidos con volumen finito
    positivo y política de fallbacks no válidos para mediciones/cálculos.

> **Duda resuelta en v1.1:** la validación física y el cierre de F6.5.1.2 ya no
> son duda abierta: fueron confirmados por el usuario (constancia 2026-12-22) y
> registrados con su evidencia CI/APK en §2.1 y en los documentos de
> continuidad.
>
> **Nota v1.11 (actualiza la nota v1.10):** las dudas anteriores y los spikes
> propuestos no equivalen a aprobación de contratos ni detalles técnicos
> pendientes. D1–D11 están aprobadas en su alcance arquitectónico (D11
> aprobada expresamente por el usuario el 22/12/2026, alternativa 1 precisada
> en §0.1.1/§0.1.3/§8.11). Los contratos y detalles técnicos no definidos de
> D3/D4/D5/D6/D10/D11 siguen pendientes de validación y desarrollo por fases; la
> aprobación de D11 no autoriza por sí misma implementación, código,
> dependencias ni cambios de Gradle. Con D2 aprobada, F6.5
> queda parcialmente completada y F6.6–F6.9/F6.10–F6.12 se absorben en
> BIM-5/BIM-7 con dependencias granulares, sin exigir mantener el editor heredado
> ni alcanzar paridad funcional BIM-2. Con D3 aprobada, el formato BIM nativo se
> define desde cero sin migración/compatibilidad legacy; sus detalles técnicos
> concretos (nombre interno, esquema, serialización, integridad y
> escritura/backups) quedan como propuestas no aprobadas. Con D4 aprobada, la
> posición vertical de huecos se mide desde `zBase` (incluyendo `baseOffsetMm`),
> con `Defined(0)` para puertas/pasos, alféizar explícito en ventanas, `UNSET`
> en datos antiguos sin valor (tratamiento 3D concreto pendiente), validación de
> límites y compatibilidad por el núcleo BIM (rechazo de la operación o
> diagnóstico según el tipo de modificación) y conservación relativa con
> revalidación al cambiar el muro, sin modificaciones geométricas silenciosas;
> sus detalles de implementación concretos quedan como propuestas no aprobadas.
> Con D5 aprobada, los espacios tienen extensión vertical con `LevelHeight`
> derivada y `Unconnected(heightMm)` opcional, independencia vertical frente a
> muros, diagnósticos no bloqueantes y ausencia de ajustes geométricos
> automáticos; el plano base/fórmulas, diagnósticos concretos, invalidez dura y
> volumen/convenciones quedan como propuestas no aprobadas. Con D6 aprobada,
> las primitivas gráficas 2D quedan separadas de los elementos BIM (persistencia
> diferenciada, edición 2D, sin sólidos 3D, sin modificar topología y sin
> conversión automática a elementos BIM); sus detalles técnicos concretos
> quedan como propuestas no aprobadas. Con D10 aprobada, se adopta la sesión
> única y vistas desacopladas con los siete acuerdos (modelo central único;
> ambas vistas editables; edición bidireccional; comandos comunes; estados
> desacoplados sin duplicar el modelo; coherencia transaccional con `ChangeSet`,
> Undo/Redo, previsualizaciones, derivaciones por revisión y descarte de
> obsoletos; migración gradual BIM-2 2D/BIM-4 3D sin reescritura completa); sus
> detalles técnicos concretos quedan como propuestas no aprobadas y no
> constituyen implementación ni autorización de código/dependencias/Gradle. Las
> cuestiones abiertas se resolverán con los spikes BIM-0/BIM-1 cuando se
> autoricen, sin iniciar implementación ni tocar Gradle.

---

## 10. Trazabilidad de evidencia y archivos consultados

### 10.1 Archivos del proyecto consultados (solo lectura)

- `AGENTS.md`, `settings.gradle.kts`, `build.gradle.kts`,
  `app/build.gradle.kts`, `geometry/build.gradle.kts`,
  `gradle/libs.versions.toml`, `.gitignore`, `.github/workflows/android-ci.yml`.
- `docs/PROJECT_STATUS.md`, `docs/history/PLAN_EDITOR_2D.md`,
  `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`, `docs/RELEASE_STRATEGY.md`,
  `docs/THIRD_PARTY_NOTICES.md`.
- `geometry/src/main/kotlin/com/personal/laserplan/geometry/`:
  `GeometryModel.kt`, `GeometryElement.kt`, `VertexElement.kt`,
  `WallElement.kt`, `WallOpeningElement.kt`, `RoomElement.kt`,
  `LevelElement.kt`, `LayerElement.kt`, `MaterialElement.kt`,
  `DimensionElement.kt`, `Point2D.kt`, `GeometryTolerances.kt`,
  `GeometryId.kt`, `LevelId.kt`, `Face.kt`, `FillStyle.kt`,
  `TransactionCandidate.kt`, `FloorPlan.kt`, `PlanGeometry.kt`,
  `TopologyValidation.kt`, `PlanarFaceTraversal.kt`, `WallJoinGeometry.kt`,
  `WallCutGeometry.kt`, `OpeningSymbols.kt`, `OpeningValidation.kt`,
  `OpeningDto.kt`, `CadTransformPlan.kt`, `CadModifyPlan.kt`,
  `DimensionAnchorMigration.kt`, `PlanPersistence.kt`, `PlanCodec.kt`,
  `jts/JtsOverlayAdapter.kt`, `persistence/*` (DTOs, migraciones,
  `PlanDtoMapper.kt`), `edit/*` (representativo: `SnapEngine`, `HitTester`,
  `DimensionAnchorSnapper`).
- `app/src/main/java/com/personal/laserplan/`:
  `MainActivity.kt`, `editor/Viewport.kt`, `editor/Selection.kt`,
  `editor/presentation/EditorUiState.kt`, `EditorIntent.kt`,
  `EditorViewModel.kt`, `EditorErrorMessages.kt`,
  `editor/ui/EditorScreen.kt`, `EditorPropertySheetPolicy.kt` (y políticas
  asociadas), `editor/application/EditHistory.kt`, `EditorUseCases.kt`,
  `EditorDimensionUseCases.kt`, `editor/navigation/EditorNavigationModel.kt`,
  `project/ProjectRepository.kt`, `ProjectLibrary.kt`, `ProjectStorage.kt`,
  `project/ProjectTaskScheduler.kt`, `ProjectWriteGuard.kt`.
- Pruebas revisadas de forma representativa (nombres/estructura, sin ejecutar):
  `ConcurrencyTest.kt`, `EncapsulationTest.kt`, `PlanPersistenceTest.kt`,
  `PlanPersistenceV4Test.kt`, `PlanPersistenceV5Test.kt`,
  `WallJoinGeometryTest.kt`, `WallCutGeometryTest.kt`, `DoorConfigTest.kt`,
  `EditorViewModelTest.kt`, `ProjectRepositoryTest.kt`,
  `EditorF6512Test.kt`, `EditorF6512UiTest.kt`, etc.

### 10.2 Evidencia Git/CI comprobada (v1.11, corrección documental)

Hechos comprobados al preparar esta corrección documental de v1.11 (2026-12-22)
mediante consultas de solo lectura, antes de sus ediciones documentales:

- `git status` en `main`: árbol de trabajo limpio antes de editar;
  `git rev-parse HEAD origin/main`: ambos
  `508bc3c1b9d566cfaed34f4d2557d642423c3e09` (`docs: precisar alcance D7 en
  nativos, capacidades y evaluador acotado [skip ci]`).
- `git log`: `508bc3c` (precisión D7, docs, `[skip ci]`) → `d14bb42`
  (ejemplos D6, docs, `[skip ci]`) → `dfe0d28` (BIM v1.10/D6, docs,
  `[skip ci]`) → `4ce3aae` (BIM v1.9/D5, docs, `[skip ci]`) → `338e92e`
  (corrección documental v1.8/D4, docs, `[skip ci]`) → `f4a5063` (BIM v1.8/D4,
  docs, `[skip ci]`) → `2297856` (corrección documental v1.7, docs,
  `[skip ci]`) → `1354674` (BIM v1.7, docs, `[skip ci]`) → `d2da3d9` (BIM v1.6,
  docs, `[skip ci]`) → `b341dcf` (BIM v1.5, docs, `[skip ci]`) → `9a54034`
  (BIM v1.4, docs, `[skip ci]`) → `96e81f4` (BIM v1.3, docs, `[skip ci]`) →
  `c64a9a6` (BIM v1.2, docs, `[skip ci]`) → `7d8efdf` (BIM v1.1, docs,
  `[skip ci]`) → `6d7014c` (BIM v1, docs, `[skip ci]`).
- `git ls-remote --heads origin`: `main` en `508bc3c…`; ramas históricas
  `f1-f2-candidate` (`571b299…`) y `raw-union-candidate` (`837e247…`).
- `git worktree list`: `main` + tres worktrees históricos en `/tmp/opencode`
  (`f1-f2-candidate`, `f6.1-integration`, `raw-union-candidate`);
  `git stash list`: un stash WIP preservado; sin tocar.
- GitHub Actions (consulta `gh api` de solo lectura):
  - Para el SHA base de v1.11 `508bc3c…`: `actions/runs?head_sha=508bc3c…` →
    `total_count = 0` (workflow omitido mediante `[skip ci]`; sin ejecuciones
    ni APK).
  - Para `dfe0d28…`, `d14bb42…`, `4ce3aae…`, `338e92e…`, `f4a5063…`,
    `1354674…`, `d2da3d9…`, `b341dcf…`, `9a54034…`, `96e81f4…`, `c64a9a6…`,
    `7d8efdf…` y `6d7014c…`: `total_count = 0`; sin workflow/APK.
  - Run `50915316938` (commit `b7d7526…`, implementación F6.5.1.2):
    `status=completed`, `conclusion=success`; artefacto `LaserPlan-debug` ID
    `17488655167`, 14.250.281 bytes, no expirado.
  - Run `50916402529` (commit `69ee2bf…`, documental): `status=completed`,
    `conclusion=success`; artefacto `LaserPlan-debug` ID `17488316178`
    (14.250.281 bytes según registro de v1.1).
  - `gh run list --limit 5`: las ejecuciones más recientes siguen siendo las
    de F6.5.1.2; no hay ejecuciones de BIM v1–v1.10. Artefactos recientes sin
    cambios (IDs `17488655167`, `17488316178`, `17463114597`).
- Validación física de F6.5.1.2: confirmada por el usuario (constancia
  registrada 2026-12-22); no verificada de forma independiente por esta
  auditoría.
- Conteo estático en el árbol de trabajo (sin cambios de código): **871**
  `@Test` (447 `:geometry`, 424 `:app`), **35.634** líneas en `src/main`
  (`:geometry` 17.916; `:app` 17.718), **34.157** en `src/test`, **636**
  recursos `<string>`, **29** usos de `is WallElement`, **48** archivos que
  referencian `GeometryElement`, **90** ramas `is EditorIntent.*` en
  `EditorViewModel`, **86** campos `val` en `EditorUiState`; no ejecutadas
  pruebas.
- La corrección documental de v1.11 no ejecuta compilación, tests ni workflow;
  su commit documental se publica con `[skip ci]` y su SHA no tendrá run/APK.
  La comprobación de publicación posterior mediante GitHub se registra en la
  entrega de la tarea y debe confirmar `total_count = 0` y ausencia de artefactos
  APK para ese SHA. La publicación de la precisión D7 (`508bc3c…`) ya se
  verificó con `total_count = 0` y sin APK.

### 10.3 Consulta externa preliminar (v1.3, mantenida en v1.11; no verificada en este repositorio)

Fuentes oficiales/repositorios consultados el 2026-12-22 (solo lectura; detalle
e implicaciones en §5.4):

- Android Developers — OpenGL ES:
  `https://developer.android.com/develop/ui/views/graphics/opengl/about-opengl`
  (ES 3.0 API 18+, ES 3.1 API 21+, ES 3.2 API 24+; implementación dependiente
  del dispositivo y comprobación en runtime).
- Google Filament:
  `https://github.com/google/filament`,
  `https://github.com/google/filament/releases` (Apache-2.0; releases recientes
  v1.81.2/v1.82.0 de diciembre 2026; OpenGL ES 3.0+/Vulkan; `BUILDING.md` cita
  NDK 29/Java 21 para construir desde fuentes).
- SceneView: `https://github.com/sceneview/sceneview` y README (Apache-2.0,
  4.82.1, Filament 1.77.3 + ARCore 1.57.0, compileSdk 37/AGP 9.4.1/Kotlin
  2.3.20+/Gradle JDK 21 según documentación reciente).
- Manifold: `https://github.com/elalish/manifold` y releases (Apache-2.0,
  v4.0.0 2026-12-09; mallas triangulares manifold, C++/bindings; empaquetado
  Android no verificado aquí).
- Open CASCADE Technology:
  `https://github.com/Open-Cascade-SAS/OCCT`,
  `https://dev.opencascade.org/resources/licensing` y FAQ (LGPL 2.1 con
  excepción OCCT desde 6.7; v8.0.1 2026-07-30; obligaciones de aviso, licencia,
  fuentes y biblioteca modificable; soporte Android/arm64 no verificado aquí).
- Android Developers — Room:
  `https://developer.android.com/jetpack/androidx/releases/room` (Room 2.8.5 y
  Room 3.0.x, 2026; Apache-2.0; generación de código/KSP; alternativa futura
  solo tras benchmark del formato nativo).
- JTS 1.20.0: ya presente en el proyecto con licencias EDL/EPL en assets y
  `docs/THIRD_PARTY_NOTICES.md`.

Estas consultas **no** constituyen verificación de compatibilidad con LaserPlan
ni aprobación de dependencias; las versiones pueden cambiar y el spike BIM-0
debe fijar versión exacta, licencia/avisos, tamaño y R8/CI.

---

### 10.4 Archivos modificados en la revisión v1.11 (solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (v1.11): D10 aprobada en su alcance (sesión
  única y vistas desacopladas: los siete acuerdos de modelo central único,
  ambas vistas editables, edición bidireccional, comandos comunes, estados
  desacoplados sin duplicar el modelo, coherencia transaccional con `ChangeSet`/
  Undo-Redo/previsualizaciones/derivaciones por revisión y descarte de
  obsoletos, y migración gradual BIM-2 2D/BIM-4 3D sin reescritura completa),
  actualizando §4.6, §4.10, §6.2 (BIM-2/BIM-4), §8.0, §8.10, §8.12, §8.13 y
  dependencias/roadmap, separando decisiones aprobadas de detalles técnicos
  pendientes; base verificada `main =
  508bc3c1b9d566cfaed34f4d2557d642423c3e09` (precisión D7 publicada sin
  workflows ni APK).
- `AGENTS.md`: D10 aprobada en arquitectura con alcance aprobado separado de
  detalles técnicos pendientes; decisiones aprobadas
  D1/D2/D3/D4/D5/D6/D7/D8/D9/D10 y pendiente D11; estado vigente base
  `508bc3c` (v1.10/D6 y precisión D7 publicadas, sin workflows ni APK);
  referencia BIM v1.11.
- `docs/PROJECT_STATUS.md`: base `main` `508bc3c`, estado F6/D2/D3/D4/D5/D6/D7/
  D8/D9/D10, arquitectura BIM v1.11, separación de detalles técnicos
  propuestos, pendientes reales, sin implementación ni cambios de
  Gradle/código.
- `docs/history/PLAN_EDITOR_2D.md`: base `508bc3c`, D10 aprobada en alcance y
  referencia BIM v1.11 publicada.

No se modifican código, pruebas, Gradle, dependencias, `strings.xml`, manifest,
workflows ni assets; `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md` no se modifica (sin
cambio de contrato gráfico). No se corrige el KDoc de código citado en §2.1.

### 10.4.1 Precisión documental D11 en v1.11 (2026-12-22, registro histórico previo a la aprobación; solo documentación)

- **Base verificada:** `main` = `524dee7fd651e1e512c55a9b460f285d5198b532`
  (`docs: aclarar escenas derivadas de solo lectura y vistas editables D10
  [skip ci]`), sincronizada con `origin/main`, árbol limpio; worktrees
  históricos sin tocar.
- **Alcance:** únicamente documentación; se precisa la propuesta D11 (pendiente
  de aprobación expresa) manteniendo la alternativa 1, sin modificar D1–D10,
  código, Gradle, dependencias, configuración, pruebas, workflows ni APK.
- `docs/BIM_ARCHITECTURE_V1.md`: actualización de encabezado, §0, §0.1.1, §1,
  §2.3, §4.1, §4.3, §4.4, §5.2, §5.3, §5.4, §6.1, §6.2 (BIM-0/3/5/6), §7.1,
  §8.0, §8.11, §8.12, §8.13, §9, §10.4.1, §11.12, Anexo A/B: alternativa 1,
  alcance arquitectónico y gradual BIM-3/BIM-5/BIM-6, encuentros 3D con bandas Z
  y perfiles 2D activos (L/T/cruzados/oblicuos, bases/alturas distintas,
  `baseOffsetMm`, terminaciones y huecos próximos) validados en BIM-0, validez
  geométrica/identidad por IDs BIM/fallback no válido para mediciones o
  cálculos, límites precisos de espacios/losas/cubiertas/escaleras, ausencia de
  `SolidKernel` abstracto, OCCT/Manifold/nativas, B-rep general, booleanas 3D
  generales, malla libre e interoperabilidad IFC (fuera de D11).
- `AGENTS.md`: resumen y referencias de la propuesta D11 precisada pendiente.
- `docs/PROJECT_STATUS.md`: estado D11 pendiente y sección de precisión D11.
- `docs/history/PLAN_EDITOR_2D.md`: referencia a la arquitectura BIM v1.11 con precisión
  D11 pendiente.

### 10.4.2 Norma de ingeniería KDoc y estado D12 en v1.11 (2026-12-22, registro histórico de actualización documental)

- **Base verificada:** `main` =
  `745d4d12322a3a89198c25b64d946904bbe739e7` (`docs: precisar propuesta D11 de
  geometría constructiva 3D [skip ci]`), sincronizada con `origin/main`, árbol
  limpio; worktrees históricos sin tocar.
- **Alcance:** únicamente documentación; se formaliza el KDoc obligatorio para
  el nuevo código Kotlin BIM y se aclara D12 sin crear una nueva decisión
  arquitectónica, sin modificar D1–D10, D11 (pendiente) ni el roadmap, y sin
  tocar código, Gradle, dependencias, configuración, pruebas, workflows ni APK.
- `docs/BIM_ARCHITECTURE_V1.md`: actualización de encabezado, §0.1.2, §1.1,
  §1.2, §2.1, §4.8.2, §6.1, §6.2 (BIM-0), §8.0, §8.13, §10.4.2 y §11.13:
  KDoc obligatorio en código Kotlin BIM nuevo (contratos públicos, geometría,
  operaciones BIM, parametrización, persistencia y transacciones; unidades,
  coordenadas, tolerancias, invariantes, precondiciones, efectos y errores;
  sincronización con el comportamiento real); D12 registrada como resuelta
  documentalmente, no decisión arquitectónica y no reabierta; deuda KDoc
  heredada identificada como tarea técnica independiente no bloqueante para BIM.
- `AGENTS.md`: sección «Estándar de documentación de código (KDoc) — trayectoria
  BIM», aclaración D12 y actualización de referencias de estado vigentes.
- `docs/PROJECT_STATUS.md`: base `745d4d1`, aclaración D12, resumen del estándar
  KDoc y sección de la actualización documental.

### 10.4.3 Aprobación de D11 y corrección de su estado en v1.11 (2026-12-22, solo documentación)

- **Base verificada:** `main` =
  `f22b283d6d99cd0d6df3fa5c64fb85e42eb7dc8a` (`docs: formalizar KDoc BIM y
  aclarar D12 [skip ci]`), sincronizada con `origin/main`, árbol limpio;
  worktrees históricos sin tocar.
- **Alcance:** únicamente documentación del estado de D11; D11 fue aprobada
  expresamente por el usuario el 22/12/2026 en su alcance arquitectónico (sin
  alterar su alcance ni D1–D10); sin modificar código, Gradle, dependencias,
  configuración, pruebas, workflows ni APK. Los contratos y detalles técnicos
  no definidos siguen pendientes de validación y desarrollo por fases; la
  aprobación no autoriza por sí misma implementación, código, dependencias ni
  cambios de Gradle. D12 permanece resuelta documentalmente y KDoc obligatorio
  para el nuevo código Kotlin BIM.
- `docs/BIM_ARCHITECTURE_V1.md`: actualización de encabezado, §0.1, §0.1.1–3,
  §1.1–1.2, §2.1, §4.1, §4.3–4.4, §5.2–5.3, §6.1–6.2, §7.3, §8.0–8.13, §9,
  §10.4.3, §11.14 y Anexo A/B: D1–D11 aprobadas en su alcance arquitectónico,
  D11 no pendiente de aprobación, contratos/detalles técnicos pendientes,
  aprobación sin autorización de implementación/código/dependencias/Gradle,
  D12 y KDoc sin cambios; registros históricos anteriores conservados.
- `AGENTS.md`: resúmenes y sección BIM actualizados al estado aprobado de D11
  con contratos y detalles técnicos pendientes; D12/KDoc preservados.
- `docs/PROJECT_STATUS.md`: estado actual y secciones vigentes actualizados al
  estado aprobado de D11; registro histórico de la precisión previa conservado
  con nota; D12/KDoc preservados.

### 10.5 Archivos modificados en la revisión v1.10 (solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (v1.10): D6 aprobada en su alcance (separación
  entre elementos BIM y primitivas gráficas 2D: persistencia diferenciada,
  edición 2D y ausencia de sólidos 3D, modificaciones de topología o
  conversiones automáticas a elementos BIM), separando decisiones aprobadas de
  los detalles técnicos propuestos (no aprobados) en §4.3, §8.6 y anexos;
  actualización de encabezado, §0–§2, §4, §6, §7, §8, §9, §10, §11 y anexos;
  base verificada `main = 4ce3aae181268e5def78ddfb472bd81620b561ca` (BIM
  v1.9/D5 publicada sin workflows ni APK).
- `AGENTS.md`: D6 aprobada en arquitectura con alcance aprobado separado de
  detalles técnicos propuestos; decisiones aprobadas
  D1/D2/D3/D4/D5/D6/D7/D8/D9 y pendientes D10/D11; estado vigente base
  `4ce3aae` (v1.9/D5 publicado, sin workflows ni APK); referencia BIM v1.10.
- `docs/PROJECT_STATUS.md`: base `main` `4ce3aae`, estado F6/D2/D3/D4/D5/D6,
  arquitectura BIM v1.10, separación de detalles técnicos propuestos,
  pendientes reales, sin implementación ni cambios de Gradle/código.
- `docs/history/PLAN_EDITOR_2D.md`: base `4ce3aae`, D6 aprobada en alcance y referencia
  BIM v1.10 publicada.

No se modifican código, pruebas, Gradle, dependencias, `strings.xml`, manifest,
workflows ni assets; `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md` no se modifica (sin
cambio de contrato gráfico). No se corrige el KDoc de código citado en §2.1.

### 10.6 Archivos modificados en la revisión v1.9 (solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (v1.9): D5 aprobada en su alcance (extensión
  vertical de espacios con `LevelHeight` derivada, `Unconnected(heightMm)`
  opcional, independencia vertical entre muros y espacios, diagnósticos no
  bloqueantes y ausencia de ajustes geométricos automáticos), separando
  decisiones aprobadas de los detalles técnicos propuestos (no aprobados) en
  §4.3, §8.5 y anexos; actualización de encabezado, §0–§2, §4, §6, §7, §8, §9,
  §10, §11 y anexos; base verificada
  `main = 338e92e08a9114878c2af91569351e2cd2f67e57` (BIM v1.8/D4 y su
  corrección publicadas sin workflows ni APK).
- `AGENTS.md`: D5 aprobada en arquitectura con alcance aprobado separado de
  detalles técnicos propuestos; decisiones aprobadas
  D1/D2/D3/D4/D5/D7/D8/D9 y pendientes D6/D10/D11; estado vigente base
  `338e92e` (v1.8/D4 publicado, sin workflows ni APK); referencia BIM v1.9.
- `docs/PROJECT_STATUS.md`: base `main` `338e92e`, estado F6/D2/D3/D4/D5,
  arquitectura BIM v1.9, separación de detalles técnicos propuestos,
  pendientes reales, sin implementación ni cambios de Gradle/código.
- `docs/history/PLAN_EDITOR_2D.md`: base `338e92e`, D5 aprobada en alcance y referencia
  BIM v1.9 publicada.

No se modifican código, pruebas, Gradle, dependencias, `strings.xml`, manifest,
workflows ni assets; `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md` no se modifica (sin
cambio de contrato gráfico). No se corrige el KDoc de código citado en §2.1.

### 10.7 Archivos modificados en la revisión v1.8 (solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (v1.8): D4 aprobada en su alcance (posición
  vertical de huecos: `sillHeightMm` relativo a la base real del muro `zBase`
  incluyendo `baseOffsetMm`; puertas y pasos `Defined(0)`; ventanas con alféizar
  explícito; datos antiguos sin valor `UNSET`; validación de límites y
  compatibilidad por el núcleo BIM con rechazo de la operación o diagnóstico
  según el tipo de modificación; conservación de posición relativa y
  revalidación al cambiar el muro; sin modificaciones geométricas silenciosas),
  separando decisiones aprobadas de los detalles de implementación propuestos
  (no aprobados) en §4.3, §4.5, §8.4 y anexos; actualización de encabezado, §0–§2,
  §4, §6, §7, §8, §9, §10, §11 y anexos; base verificada
  `main = 22978569eec97964d433162f08d5a69239b0cb58` (corrección documental de
  v1.7 publicada sin workflows ni APK).
- `AGENTS.md`: D4 aprobada en arquitectura con alcance aprobado separado de
  detalles de implementación propuestos; decisiones aprobadas
  D1/D2/D3/D4/D7/D8/D9 y pendientes D5/D6/D10/D11; estado vigente base
  `2297856` (v1.7 y corrección publicadas, sin workflows ni APK); referencia BIM
  v1.8.
- `docs/PROJECT_STATUS.md`: base `main` `2297856`, estado F6/D2/D3/D4,
  arquitectura BIM v1.8, separación de detalles de implementación propuestos,
  pendientes reales, sin implementación ni cambios de Gradle/código.
- `docs/history/PLAN_EDITOR_2D.md`: base `2297856`, D4 aprobada en alcance y referencia
  BIM v1.8 publicada.

No se modifican código, pruebas, Gradle, dependencias, `strings.xml`, manifest,
workflows ni assets; `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md` no se modifica (sin
cambio de contrato gráfico). No se corrige el KDoc de código citado en §2.1.

### 10.8 Archivos modificados en la revisión v1.7 y su corrección documental (histórico, solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (v1.7 y corrección documental posterior): D3
  aprobada en su alcance (formato BIM nativo desde cero, sin migración ni
  compatibilidad legacy; identificación de formato/versión; persistencia offline
  con guardado atómico, recuperación, backups e integridad; objetos
  paramétricos, parámetros, relaciones y versiones persistentes; geometría
  derivada reconstruible; importación legacy futura independiente), separando
  decisiones aprobadas de los detalles técnicos propuestos (no aprobados) en
  §4.8 y §8.3; actualización de §0–§2, §4, §5, §6, §7, §8, §9, §10, §11 y
  anexos; base verificada `main = 1354674d6022433766cc853eb1008935007bdd67`,
  BIM v1.7 publicada sin workflows ni APK.
- `AGENTS.md`: D3 aprobada en arquitectura con alcance aprobado separado de
  detalles técnicos propuestos; decisiones aprobadas D1/D2/D3/D7/D8/D9 y
  pendientes D4/D5/D6/D10/D11; estado vigente base `1354674` (v1.7 publicada,
  sin workflows ni APK); referencia BIM v1.7.
- `docs/PROJECT_STATUS.md`: base `main` `1354674`, estado F6/D2/D3, arquitectura
  BIM v1.7 publicada, separación de propuestas técnicas, pendientes reales, sin
  implementación ni cambios de Gradle/código.
- `docs/history/PLAN_EDITOR_2D.md`: base `1354674`, D3 aprobada en alcance y referencia
  BIM v1.7 publicada.

No se modifican código, pruebas, Gradle, dependencias, `strings.xml`, manifest,
workflows ni assets; `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md` no se modifica (sin
cambio de contrato gráfico). No se corrige el KDoc de código citado en §2.1.

### 10.9 Archivos modificados en la revisión v1.6 (histórico, solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.6): D2 aprobada (congelar y
  absorber; F6.5 parcialmente completada; F6.6–F6.9→BIM-5 y F6.10–F6.12→BIM-7
  con dependencias granulares; mantener editor actual hasta paridad BIM-2),
  principio de BIM de objetos paramétricos (§4.1/§4.5), actualización de §1.1,
  §2.1, §6, §7, §8, §9, §10 y documentos de continuidad; base `b341dcf`.
- `AGENTS.md`: D2 aprobada y principio de BIM de objetos paramétricos;
  decisiones aprobadas D1/D2/D7/D8/D9 y pendientes D3/D4/D5/D6/D10/D11; F6.5
  parcialmente completada y F6.6–F6.12 absorbidas sin implementación en el
  legado; estado vigente base `b341dcf`; referencia BIM v1.6.
- `docs/PROJECT_STATUS.md`: base `main` `b341dcf`, estado F6/D2, arquitectura
  BIM v1.6, pendientes reales y principio paramétrico, sin implementación ni
  cambios de Gradle/código.
- `docs/history/PLAN_EDITOR_2D.md`: base `b341dcf`, D2 aprobada y consecuencias sobre
  F6.5/F6.6–F6.12, arquitectura BIM v1.6 y nota de absorción en dependencias.

No se modifican código, pruebas, Gradle, dependencias, `strings.xml`, manifest,
workflows ni assets; `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md` no se modifica en
v1.6 (su v1.5 mantiene la referencia BIM v1.5 sin cambio de contrato gráfico).
No se corrige el KDoc de código citado en §2.1.

### 10.10 Archivos modificados en la revisión v1.5 (histórico, solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.5): integración de decisiones
  aprobadas D1/D7/D8/D9, separación aprobadas/pendientes/propuestas (§8.0,
  §8.1–§8.13), actualización de Filament/`SpatialRenderer` y SceneView no
  aprobado (§4.9, §5.2–§5.4, §6.2, §7, §8.8), continuidad base `9a54034` y §11.5.
- `AGENTS.md`: decisiones BIM aprobadas y pendientes; modelo BIM espacial 3D
  única fuente de verdad; geometría independiente de Android/mm/topología
  compartida; Filament tras `SpatialRenderer` (SceneView no aprobado); D9
  `:app`/`:geometry`; offline/persistencia local/migraciones seguras; estado
  vigente base `9a54034`, sin implementación ni Gradle.
- `docs/PROJECT_STATUS.md`: base `main`, estado de arquitectura BIM v1.5,
  decisiones aprobadas y pendientes, sin congelar el legado y evidencia.
- `docs/history/PLAN_EDITOR_2D.md`: referencia de estado de revisión BIM v1.5 y base
  `main` (sin cambio de contrato F6 ni del roadmap).
- `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`: referencia de estado de revisión BIM
  v1.5 y base `main` (sin cambio de contrato gráfico).

No se modifican código, pruebas, Gradle, dependencias, `strings.xml`, manifest,
workflows ni assets. No se corrige el KDoc de código citado en §2.1.

### 10.11 Archivos modificados en la revisión v1.4 (histórico, solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.4): continuidad y verificación
  v1.3, D4/D5/D7/BIM-7 y coherencia D1–D11.
- `AGENTS.md`: modelo BIM espacial 3D como única fuente de verdad y vistas
  2D/3D editables; base `96e81f4`, referencia BIM v1.4.
- `docs/PROJECT_STATUS.md`: base `main`, propuesta BIM v1.4 y pendientes.
- `docs/history/PLAN_EDITOR_2D.md`: referencia de revisión BIM v1.4 y base `main`.
- `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`: referencia de revisión BIM v1.4 y base
  `main` (sin cambio de contrato gráfico).

### 10.12 Archivos modificados en la revisión v1.3 (histórico, solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.3).
- `AGENTS.md`: estado vigente (base `c64a9a6`), referencia a BIM v1.3 y breve
  resumen de la auditoría D1–D11 pendiente.
- `docs/PROJECT_STATUS.md`: base `main`, estado de la propuesta BIM v1.3,
  pendientes D1–D11 y evidencia documental/publicación.
- `docs/history/PLAN_EDITOR_2D.md`: referencia de estado de revisión BIM v1.3 y base
  `main` (sin cambio de contrato F6 ni del roadmap).
- `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`: referencia de estado de revisión BIM
  v1.3 y base `main` (sin cambio de contrato gráfico).

### 10.13 Archivos modificados en la revisión v1.2 (histórico, solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.2).
- `AGENTS.md`: estado vigente (base `7d8efdf`), referencia a BIM v1.2,
  actualización de la sección de arquitectura BIM y de continuidad.
- `docs/PROJECT_STATUS.md`: base `main`, estado de la propuesta BIM v1.2,
  pendientes y evidencia de publicación documental.
- `docs/history/PLAN_EDITOR_2D.md`: referencia de estado de revisión BIM v1.2 y base
  `main` (sin cambio de contrato F6).
- `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`: referencia de estado de revisión BIM
  v1.2 y base `main` (sin cambio de contrato gráfico).

### 10.14 Archivos modificados en la revisión v1.1 (histórico, solo documentación)

- `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.1).
- `AGENTS.md`: estado de F6.5.1.2 (publicada, CI, validación física, cerrada),
  base de `main`, referencia a la arquitectura BIM v1.1 y sección de
  continuidad.
- `docs/PROJECT_STATUS.md`: estado actual, evidencia CI/APK de F6.5.1.2,
  validación física, pendientes y evidencia CI.
- `docs/history/PLAN_EDITOR_2D.md`: estado del programa F6, sección F6.5.1.2 y tabla de
  fases.
- `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`: estado de F6.5.1.2, leyenda y §9
  (sin cambios de contrato gráfico).

---

## 11. Revisión independiente (Nemotron 3.5 Super VL 120B)

- **Revisor:** subagente `programador` configurado con
  `nvidia/nvidia/nemotron-3.5-super-vl-120b-a12b` (solo lectura, sin shell ni
  delegación). El modelo figuraba disponible en la configuración actual de
  OpenCode con coste 0; se realizó la revisión sobre este documento y el código
  real. No se modificó modelo, configuración ni proveedor.
- **Dictamen:** **APTO CON OBSERVACIONES**, sin bloqueantes.
- **Hallazgos importantes incorporados:**
  - I-1: política v1 explícita de encuentros 3D de muros con alturas/bases
    distintas (bandas Z + claims 2D, diagnóstico/fallback, sin solapes
    silenciosos) en §4.4, BIM-0/BIM-3 y riesgos.
  - I-2: contrato determinista de migración de anclas F3/F4 → espacial en §4.7
    y pruebas de paridad de cotas antes de retirar `DimensionElement`.
  - I-3: semántica `[sill, sill+heightMm]`, `UNSET` sin alféizar inventado
    (tratamiento 3D como propuesta pendiente de concreción) y diagnóstico
    propuesto, y `Space.verticalExtent` editable en §4.3 y D4/D5.
  - I-4: puerta de paridad 2D medible de BIM-2 (suite, corpus de proyectos,
    flujos críticos y no retirada del legado hasta superarla) en §6.2 y §7.1.
- **Hallazgos menores/observaciones incorporados:** M-1 (KDoc obsoleto es deuda
  preexistente; el esquema vigente es v5 y v6 es propuesta), M-2 (DTOs de escena
  puros en `:geometry`, tokens/Compose en `:app`), M-3 (mínimo OpenGL ES 3.x y
  degradación a 2D si no está disponible), M-4 (`DoorConfig` de F6.5.1.2 se
  conserva dentro de `OpeningConfig` tipada), O-1 (rango Z único del muro
  validado), O-2 (reconstrucción y validación de derivados en memoria al
  decodificar) y O-3 (determinismo por tolerancia, no bit-a-bit entre
  dispositivos).
- **Comprobaciones que el revisor verificó en código:** 16 hechos listados en su
  dictamen (esquema v5, `RoomDto.outline`, `WallElement`/`WallOpeningElement`,
  `DimensionElement`, tamaños de `FloorPlan`/`EditorViewModel`/`EditorScreen`,
  871 `@Test`, 29 usos de `is WallElement`, 636 strings, ausencia de entidades
  F6.6–F6.9, copia de cuatro mapas en `beginTransaction`, estado documental).
- **No verificable por el revisor (sin shell/Git/CI/dispositivo):** `HEAD` y
  remoto, worktrees/stash, runs CI/artefactos, métricas de líneas/archivos,
  ejecución de pruebas y rendimiento; estos puntos se comprobaron de forma
  independiente en la auditoría principal (§2.1, §10.2) o quedan declarados
  como no verificados.

### 11.1 Revisión independiente de la revisión v1.1

- **Revisor:** el mismo subagente `programador` con Nemotron 3.5 Super VL 120B
  (solo lectura, sin shell ni delegación), sobre la v1.1 y los cuatro
  documentos de continuidad alineados.
- **Dictamen:** **APTO CON OBSERVACIONES**, sin bloqueantes, importantes ni
  menores nuevos; las correcciones importantes de v1 (estado de `main`, F6.5.1.2
  cerrada/validada, D12 documental, duda abierta) quedan verificadas.
- **Observaciones conservadas (no bloqueantes):**
  - O-1: la deuda de KDoc de código (`PlanDocumentDto` «esquema 4»,
    `PlanCodec.encode` «esquema v3») permanece intocada porque v1.1 es solo
    documentación; se corrige si se autoriza una tarea de código.
  - O-2: la política de joins 3D, migración de anclas, semántica `sill/UNSET` y
    sustitución de monolitos siguen siendo **propuestas no implementadas**,
    sujetas a D1–D11 (D12 resuelta en documentación); no se presentan como
    hechos.
- **Verificado por el revisor en el árbol de trabajo:** coherencia de los cinco
  documentos (estado de `main`, commits/CI/artefacto de F6.5.1.2, validación
  física como constancia del usuario, F6.5 no cerrada, D2 acotada, duda
  resuelta, D12 documental, KDoc como deuda preexistente y etiquetado de
  propuestas). El revisor no pudo verificar descarga de APK, ejecución de
  pruebas/CI, validación física ni compatibilidad tecnológica; estas limitaciones
  quedan declaradas y no se presentan como comprobadas.

### 11.2 Revisión independiente de la revisión v1.2

- **Revisor:** el mismo subagente `programador` con Nemotron 3.5 Super VL 120B
  (`nvidia/nvidia/nemotron-3.5-super-vl-120b-a12b`, disponible en la
  configuración actual de OpenCode con coste 0; solo lectura, sin shell ni
  delegación; sin cambiar modelo, configuración ni proveedor). Revisó
  `docs/BIM_ARCHITECTURE_V1.md` v1.2 y la coherencia de `AGENTS.md`,
  `docs/PROJECT_STATUS.md`, `docs/history/PLAN_EDITOR_2D.md` y
  `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`.
- **Dictamen:** **APTO CON OBSERVACIONES**, sin bloqueantes ni importantes. El
  revisor confirma: contrato de componentes inteligentes con reglas de anfitrión
  y operaciones BIM tipadas autorizadas en §4.1/§4.2/§4.5/D7/BIM-0-4-6;
  ejemplo de puerta completo (detección, compatibilidad, solicitud de hueco
  real, adaptación y relación asociativa); coherencia de fuente única,
  conflictos, ciclos, persistencia/versionado, definición embebida
  ausente/corrupta *fail-closed*, actualización ante cambios de anfitrión,
  capas ocultas/bloqueadas, Undo/Redo, escenas derivadas de solo lectura y
  vistas editables por comandos comunes y seguridad/determinismo; D1–D11
  pendientes sin aprobar tecnologías ni fases; ausencia de
  contradicciones con el contrato v1.1 y de declaración de implementación de
  código.
- **Observaciones menores y tratamiento:**
  - M-1 (diagnóstico `COMPONENT_HOST_AMBIGUOUS` no enumerado): incorporado; se
    añade la lista de diagnósticos propuestos y su relación con la regla F3 en
    §4.5.
  - M-2 (capa/visibilidad del `Opening` solicitado frente a sus campos propios):
    aclarado en §4.3, §4.5 paso 5 y tabla de eventos; la instancia gobierna y el
    núcleo mantiene coherencia en la misma transacción, con política efectiva
    F6.3 del anfitrión.
  - M-3 (`HostOpeningRequest.Door` sin posición vertical en Anexo A):
    incorporado `verticalPlacement` al boceto no vinculante.
  - M-4 (inconsistencia preexistente `compileSdk 37` frente a `compileSdk 37.2`
    en documentación histórica): se conserva como observación documental
    preexistente no bloqueante; no se modifica en v1.2 para no ampliar alcance.
- **Verificación de seguimiento (mismo revisor, solo lectura):** confirma
  M-1, M-2 y M-3 incorporados y sin hallazgos nuevos; el dictamen final se
  mantiene **APTO CON OBSERVACIONES** (M-4 preexistente). No se modificó modelo,
  configuración ni proveedor.
- **No verificable por el revisor (sin shell/Git/CI/dispositivo):** `HEAD` y
  remoto, runs/artefactos de CI, existencia/contenido del código citado,
  validación física, diff del commit y compatibilidad tecnológica; se verificaron
  de forma independiente en la auditoría principal (§2.1, §10.2) o quedan
  declarados como no verificados.

### 11.3 Revisión independiente de la revisión v1.3

- **Revisor:** el mismo subagente `programador` con Nemotron 3.5 Super VL 120B
  (`nvidia/nvidia/nemotron-3.5-super-vl-120b-a12b`, disponible en la
  configuración actual de OpenCode con coste 0; solo lectura, sin shell ni
  delegación; sin cambiar modelo, configuración ni proveedor). Revisó la
  auditoría D1–D11, la matriz de compatibilidad/orden crítico, los cambios de
  sincronización documental y los apéndices externos.
- **Dictamen:** **APTO CON OBSERVACIONES** (solo observaciones menores; sin
  bloqueantes ni importantes). Confirma:
  - §8.1–§8.11 contienen para D1–D11 problema, alternativas, recomendación,
    justificación, riesgos, dependencias y consecuencias sobre el roadmap.
  - La matriz §8.12 es estrictamente acíclica y sus dependencias duras coinciden
    con las declaradas en cada decisión; el orden crítico es coherente.
  - D1–D11 siguen pendientes de aprobación expresa, no se adoptan tecnologías,
    módulos ni dependencias, no se modifica el roadmap y no se reabren fases
    cerradas (F6.5.1.1/F6.5.1.2 se mantienen cerradas y F6.5 no se declara
    cerrada).
  - Las recomendaciones son compatibles con el objetivo de plataforma BIM
    propia, offline y con un único modelo espacial editable desde 2D y 3D; los
    conteos/versiones externas quedan etiquetados como preliminares no
    verificados localmente.
- **Observaciones menores y tratamiento:**
  - M-1 (relaciones «se coordina con» frente a dependencias duras): incorporado
    tras el dictamen como nota de terminología en §8.12; no afecta a la
    aciclicidad.
  - M-2 (conteos estáticos de código): se presentan como conteos de auditoría
    de solo lectura, no como evidencia CI; sin cambio.
  - M-3 (versiones/licencias externas): etiquetadas como consulta preliminar no
    verificada localmente; sin cambio.
  - M-4 (D12/KDoc preexistente): se conserva como deuda documental/código
    documentada; sin cambio.
- **No verificable por el revisor (sin shell/Git/CI/dispositivo):** `HEAD` y
  remoto, runs/artefactos de CI, existencia/contenido del código citado,
  validación física, diff del commit y compatibilidad tecnológica en este
  proyecto; se verificaron de forma independiente en la auditoría principal
  (§2.1, §10.2) o quedan declarados como no verificados.

### 11.4 Revisión independiente de la revisión v1.4

- **Revisor:** el mismo subagente `programador` con Nemotron 3.5 Super VL 120B
  (`nvidia/nvidia/nemotron-3.5-super-vl-120b-a12b`, disponible en la
  configuración actual de OpenCode con coste 0; solo lectura, sin shell ni
  delegación; sin cambiar modelo, configuración ni proveedor). Revisó la
  revisión v1.4 de `docs/BIM_ARCHITECTURE_V1.md` y la sincronización en
  `AGENTS.md`, `docs/PROJECT_STATUS.md`, `docs/history/PLAN_EDITOR_2D.md` y
  `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`.
- **Dictamen:** **APTO CON OBSERVACIONES** (solo observaciones menores; sin
  bloqueantes ni importantes). Confirma las seis correcciones: continuidad
  (`96e81f4`, v1.3 publicada, `total_count = 0`, sin APK), modelo BIM espacial
  3D como única fuente de verdad y vistas 2D/3D editables por comandos comunes,
  D7 composición jerárquica en DAG vs anfitrión nativo, D4 origen de
  `sillHeightMm` relativo a `zBase` y validación vertical, D5 reglas y
  diagnósticos de desajuste vertical de espacios y BIM-7 con dependencias por
  entregable (§6.2.1). Confirma también coherencia D1–D11, matriz acíclica,
  DAG/ciclos/límites/hashes/cierre/versión, ausencia de contradicciones
  residuales, roadmap no modificado, D1–D11 pendientes y ausencia de cambios de
  código/aprobación de tecnologías/módulos.
- **Observaciones menores y tratamiento:**
  - O-1 (redacción `AGENTS.md`: distinguir el modelo 2D legado del modelo BIM
    espacial 3D único): incorporado tras el dictamen; `AGENTS.md` explicita que
    el modelo 2D actual es legado transitorio y no una segunda fuente de verdad
    del marco BIM.
  - O-2 (deuda preexistente `PlanDocumentDto`/`PlanCodec.encode`/derivados):
    se conserva documentada y fuera de alcance; v6 propone eliminarlos del JSON.
  - O-3 (fuentes externas preliminares): etiquetadas como no verificadas
    localmente; no se adopta tecnología.
  - O-4 (F6.5 parcialmente cerrada/resto congelado según D2): coherente con no
    reabrir fases cerradas; D2 sigue pendiente.
- **No verificable por el revisor (sin shell/Git/CI/dispositivo):** `HEAD` y
  remoto, runs/artefactos de CI, worktrees/stash, conteos estáticos de código,
  ejecución de pruebas/APK, validación física y compatibilidad externa; se
  verificaron de forma independiente en la auditoría principal (§2.1, §10.2) o
  quedan declarados como no verificados. La publicación documental de v1.4 con
  `[skip ci]` y su `total_count = 0` se verifican tras el push en la entrega.

### 11.5 Revisión independiente de la revisión v1.5

- **Revisor:** el mismo subagente `programador` con Nemotron 3.5 Super VL 120B
  (`nvidia/nvidia/nemotron-3.5-super-vl-120b-a12b`, disponible en la
  configuración actual de OpenCode con coste 0; solo lectura, sin shell ni
  delegación; sin cambiar modelo, configuración ni proveedor). Revisó la
  revisión v1.5 de `docs/BIM_ARCHITECTURE_V1.md` y la sincronización en
  `AGENTS.md`, `docs/PROJECT_STATUS.md`, `docs/history/PLAN_EDITOR_2D.md` y
  `docs/history/ARCHITECTURAL_GRAPHICS_SPEC.md`.
- **Dictamen:** **APTO CON OBSERVACIONES** (solo observaciones menores; sin
  bloqueantes ni importantes). Confirma que D1, D7, D8 y D9 están integradas
  como aprobadas con el alcance autorizado (modelo BIM espacial 3D único y
  vistas 2D/3D editables; geometría independiente de Android, mm y topología
  compartida; componentes declarativos/seguros/transaccionales; Filament tras
  `SpatialRenderer` con SceneView no aprobado; `:app`/`:geometry` y
  justificación de módulos/dependencias nuevas), que D2/D3/D4/D5/D6/D10/D11
  permanecen pendientes como propuestas no aprobadas y que D12 sigue resuelta
  solo documentalmente. Confirma coherencia de §4.9, §5.2–§5.4, §6.2, §7,
  §8.0–§8.13, §9, §10, anexos y documentos de continuidad; ausencia de
  contradicciones residuales; no congelación del legado ni reapertura de fases
  cerradas; ausencia de implementación/cambios de código/Gradle; base `9a54034`
  y v1.4 publicada con `[skip ci]` (`total_count = 0`, sin APK).
- **Observaciones menores conservadas (no bloqueantes):** M-1 inconsistencia
  documental preexistente `compileSdk 37.2`/`compileSdkVersion 37` en
  `AGENTS.md`/evidencias APK de `PROJECT_STATUS`; M-2 deuda preexistente de KDoc
  (`PlanDocumentDto` «esquema 4», `PlanPersistence.encode` «esquema v3») y
  derivados persistidos (`RoomDto.outline`, `WallElement.axis`,
  `WallOpeningElement.placement`); fuera de alcance de esta revisión documental.
- **No verificable por el revisor (sin shell/Git/CI/dispositivo):** `HEAD` y
  remoto, worktrees/stash, runs/artefactos/APK en vivo, ejecución de
  pruebas/lint/build, validación física y compatibilidad real de Filament;
  comprobados de forma independiente en la auditoría principal (§2.1, §10.2) o
  quedan declarados pendientes. La publicación documental de v1.5 con
  `[skip ci]` y su `total_count = 0` se verifican tras el push en la entrega.

### 11.6 Revisión independiente de la revisión v1.6

- **Revisor:** el mismo subagente `programador` con Nemotron 3.5 Super VL 120B
  (solo lectura, sin shell ni delegación; sin cambiar modelo, configuración ni
  proveedor). Revisó los cambios documentales sin commitear en
  `docs/BIM_ARCHITECTURE_V1.md` (v1.6), `AGENTS.md`,
  `docs/PROJECT_STATUS.md` y `docs/history/PLAN_EDITOR_2D.md`.
- **Dictamen:** **APTO CON OBSERVACIONES** (solo observaciones menores de
  claridad; sin bloqueantes ni importantes). Confirma coherencia interna y entre
  los cuatro documentos con el estado anterior: D2 aprobada (congelar y
  absorber), F6.5 parcialmente completada con F6.5.1.1/F6.5.1.2 cerradas y no
  reabiertas, absorción F6.6–F6.9→BIM-5 y F6.10–F6.12→BIM-7 con dependencias
  granulares, editor actual hasta la puerta de paridad BIM-2, principio de BIM
  de objetos paramétricos, pendientes D3/D4/D5/D6/D10/D11 y D12 resuelta solo
  documentalmente; ausencia de afirmaciones residuales activas contradictorias
  (las menciones de D2 pendiente/base `9a54034`/BIM v1.5 están confinadas a
  secciones históricas y changelogs); D2 no inicia implementación ni modifica
  código/Gradle; numeración §10/§11, commits y runs CI coherentes.
- **Observaciones menores:** distinción explícita entre `b341dcf` (v1.5, HEAD
  actual) y v1.6 (cambios pendientes de commit documental), aplicada en
  `docs/PROJECT_STATUS.md`; e inconsistencia preexistente `compileSdk 37.2`/`37`
  documentada en auditorías previas y fuera de alcance.
- **No verificable por el revisor (sin shell/Git/CI/dispositivo):** `HEAD` y
  remoto, worktrees/stash, runs/artefactos/APK en vivo, ejecución de
  pruebas/build, validación física y compatibilidad real de Filament;
  comprobados de forma independiente en la auditoría principal (§2.1, §10.2) o
  quedan pendientes. La publicación documental de v1.6 con `[skip ci]` y su
  `total_count = 0` se verifican tras el push en la entrega.

### 11.7 Revisión independiente de la revisión v1.7

- **Revisor:** el mismo subagente `programador` con Nemotron 3.5 Super VL 120B
  (solo lectura, sin shell ni delegación). Revisó los cambios documentales de
  v1.7 en `docs/BIM_ARCHITECTURE_V1.md`, `AGENTS.md`,
  `docs/PROJECT_STATUS.md` y `docs/history/PLAN_EDITOR_2D.md`.
- **Dictamen (v1.7 publicada):** **APTO**, sin bloqueantes ni hallazgos
  importantes. Confirmó entonces la coherencia de D3 como formato BIM nativo
  desde cero, sin migración ni compatibilidad legacy, con persistencia offline
  atómica, recuperación, backups e integridad, datos paramétricos/relaciones/
  versiones persistentes y geometría derivada reconstruible; coherente con D1,
  D2 y D7. Las menciones de D3 pendiente y del esquema v6 quedan confinadas a
  registro histórico o a alternativas descartadas.
- **Corrección documental posterior (base `1354674…`):** separa expresamente en
  los cuatro documentos las decisiones aprobadas de D3 de los detalles técnicos
  propuestos no aprobados (nombre/identificador interno del formato, esquema de
  campos, serialización, algoritmo de integridad y estrategia concreta de
  escritura/backups/recuperación), manteniendo intacto el alcance aprobado y el
  estado de publicación de BIM v1.7 (`1354674…` publicada con `[skip ci]`, sin
  workflows ni APK).
- **Observaciones menores conservadas (no bloqueantes, fuera de D3):** deuda
  preexistente de KDoc del formato legacy (`PlanDocumentDto`/`PlanCodec.encode`)
  y de derivados presentes en el formato legacy; inconsistencia documental
  preexistente `compileSdk 37.2`/`37`.
- **No verificable por el revisor (sin shell/Git/CI/dispositivo):** `HEAD` y
  remoto, worktrees/stash, runs/artefactos/APK en vivo, ejecución de
  pruebas/build, validación física y compatibilidad externa; comprobados de forma
  independiente en la auditoría principal (§2.1, §10.2) o declarados pendientes.
  La publicación de la corrección documental con `[skip ci]` y su
  `total_count = 0` se verifican tras el push en la entrega.

### 11.8 Nota de la revisión v1.8

- **Sin nueva revisión independiente en v1.8.** La aprobación de D4 fue
  comunicada por el usuario; esta revisión documental registra su alcance y
  separa los detalles de implementación propuestos. La comprobación de
  coherencia documental y de estado Git/CI la realizó el arquitecto
  responsable (§2.1, §10.2); no se presenta como auditoría independiente ni
  como verificación de código, CI o dispositivo. Las observaciones menores
  históricas (§11.7 y anteriores) siguen vigentes como deuda preexistente sin
  cambios.
- **Corrección documental de v1.8 (posterior a `f4a5063`):** precisa que el
  núcleo BIM valida límites y compatibilidad y, según el tipo de modificación,
  rechaza la operación o emite un diagnóstico (sin imponer rechazo atómico
  universal), y mantiene como propuestas pendientes el criterio concreto de
  rechazo/diagnóstico y el tratamiento/representación 3D de huecos antiguos
  `UNSET`. No cambia el resto del alcance aprobado de D4.

### 11.9 Nota de la revisión v1.9

- **Sin nueva revisión independiente en v1.9.** La aprobación de D5 fue
  comunicada por el usuario; esta revisión documental registra únicamente su
  alcance aprobado (`LevelHeight` derivada, `Unconnected(heightMm)` opcional,
  independencia vertical entre muros y espacios, diagnósticos no bloqueantes y
  ausencia de ajustes geométricos automáticos) y separa los detalles técnicos
  pendientes. La comprobación de coherencia documental y de estado Git/CI la
  realizó el arquitecto responsable (§2.1, §10.2); no se presenta como auditoría
  independiente ni como verificación de código, CI o dispositivo. Las
  observaciones históricas anteriores siguen vigentes como deuda preexistente
  sin cambios.

### 11.10 Nota de la revisión v1.10

- **Sin nueva revisión independiente en v1.10.** La aprobación de D6 fue
  comunicada por el usuario; esta revisión documental registra únicamente su
  alcance aprobado (separación entre elementos BIM y primitivas gráficas 2D:
  persistencia diferenciada, edición 2D y ausencia de sólidos 3D, modificaciones
  de topología o conversiones automáticas a elementos BIM) y separa los detalles
  técnicos pendientes. La comprobación de coherencia documental y de estado
  Git/CI la realizó el arquitecto responsable (§2.1, §10.2); no se presenta como
  auditoría independiente ni como verificación de código, CI o dispositivo. Las
  observaciones históricas anteriores siguen vigentes como deuda preexistente
  sin cambios.
- **Precisión documental de D7 (sin nueva decisión):** aclara en §4.5 y §8.7 la
  separación entre elementos BIM nativos (`Wall`/`Opening`) y componentes/piezas
  derivadas sin duplicidad de entidades ni geometría; mantiene `HOST_ATTACH` y
  `HOST_OPENING` como únicas capacidades cerradas v1 (ampliaciones sujetas a
  nueva aprobación); exige evaluador declarativo acotado en
  complejidad/profundidad/operaciones/valores numéricos/recursos con rechazo
  determinista y *fail-closed*; y mantiene profundidad 4, 32 slots y 128 piezas
  como límites propuestos configurables pendientes de validación, no definitivos.
  No modifica las decisiones aprobadas ni autoriza implementación.

### 11.11 Nota de la revisión v1.11

- **Sin nueva revisión independiente en v1.11.** La aprobación de D10 fue
  comunicada por el usuario; esta revisión documental registra su alcance
  aprobado (alternativa 1: sesión única y vistas desacopladas, con los siete
  acuerdos sobre modelo central único, ambas vistas editables, edición
  bidireccional, comandos comunes, estados desacoplados, coherencia transaccional
  y migración gradual BIM-2/BIM-4 sin reescritura completa) y separa los
  detalles técnicos pendientes. D10 es una decisión arquitectónica que no declara
  implementación ni autoriza código, dependencias o Gradle. La comprobación de
  coherencia documental y de estado Git/CI la realizó el arquitecto responsable
  (§2.1, §10.2); no se presenta como auditoría independiente ni como verificación
  de código, CI o dispositivo. Las observaciones históricas anteriores siguen
  vigentes como deuda preexistente sin cambios.

### 11.12 Nota de la precisión D11 (v1.11)

- **Sin nueva revisión independiente.** Esta precisión documental de D11 fue
  solicitada y acordada por el usuario; no es una auditoría independiente ni
  una aprobación de D11. Se mantiene la alternativa 1 y se precisan alcance
  arquitectónico/gradual, encuentros 3D, validez geométrica, límites, ausencia
  de kernel abstracto/dependencias nativas y exclusiones. D11 sigue pendiente
  de aprobación expresa; no declara implementación ni autoriza código,
  dependencias o Gradle. La comprobación de coherencia documental y Git se
  realizó por el arquitecto responsable; los detalles concretos no definidos
  se mantienen como pendientes.

### 11.13 Nota de la actualización KDoc/D12 (v1.11)

- **Sin nueva revisión independiente.** Esta actualización documental fue
  solicitada por el usuario; no es una auditoría independiente ni una decisión
  arquitectónica. Formaliza el KDoc obligatorio para el nuevo código Kotlin BIM
  (§1.2), registra D12 como resuelta documentalmente y no reabierta como
  decisión, e identifica la deuda KDoc heredada del código legado como tarea
  técnica independiente no bloqueante para BIM. En el momento de esta nota
  D1–D10 seguían aprobadas y D11 pendiente con propuesta precisada (D11 se
  aprueba después el 22/12/2026, ver §11.14); no se modifica código, Gradle,
  dependencias, workflows ni roadmap. La comprobación de coherencia documental y
  Git la realizó el arquitecto responsable.

### 11.14 Nota de la aprobación de D11 (v1.11)

- **Sin nueva revisión independiente.** La aprobación expresa de D11
  (22/12/2026) fue comunicada por el usuario; esta corrección documental
  registra D1–D11 aprobadas en su alcance arquitectónico sin alterar D11, y
  mantiene que los contratos y detalles técnicos no definidos siguen pendientes
  de validación y desarrollo por fases. La aprobación no autoriza por sí misma
  implementación, código, dependencias ni cambios de Gradle. D12 permanece
  resuelta documentalmente y KDoc obligatorio para el nuevo código Kotlin BIM.
  La comprobación de coherencia documental y Git la realizó el arquitecto
  responsable; los registros históricos previos a la aprobación se conservan.

---

## Anexo A — Boceto no vinculante de contratos (pseudocódigo)

> Ilustrativo para discusión; no es código compilable ni una decisión de
> implementación. En particular, los nombres/forma de tipos y campos que se
> muestran a continuación (p. ej. `OpeningVerticalPlacement`, `Defined`,
> `Unset`, `UnsetReason`, nombres de DTOs) son **propuestas de implementación no
> aprobadas**; la semántica aprobada de D4 está en §8.4. La geometría 3D v1
> aprobada en su alcance arquitectónico (D11, 22/12/2026; contratos y detalles
> pendientes) es constructiva propia en Kotlin/JVM con JTS 2D
> encapsulado; no existen aquí contratos de kernel B-rep, booleanas 3D
> generales, malla libre ni IFC, y cualquier tipo concreto no aprobado sigue
> siendo una propuesta de implementación pendiente (§4.4, §8.11).

```kotlin
// Identidad y snapshot (conceptual)
data class ProjectRevision(val value: Long)
data class SpatialModelSnapshot(
    val revision: ProjectRevision,
    val levels: Map<LevelId, Level>,
    val layers: Map<LayerId, Layer>,
    val materials: Map<MaterialId, Material>,
    val components: Map<ComponentDefinitionId, ComponentDefinition>,
    val elements: Map<GeometryId, ModelElement>,
    val documentation: Map<GeometryId, DocumentationItem>,
    val drafting: Map<GeometryId, DraftingItem>
)

// Extensión vertical
sealed interface VerticalExtent {
    data class ConnectedToLevel(val levelId: LevelId) : VerticalExtent
    data class Unconnected(val heightMm: Double) : VerticalExtent
}

// Ejemplos de elementos espaciales
data class Wall(
    val id: GeometryId,
    val levelId: LevelId,
    val startNodeId: GeometryId,
    val endNodeId: GeometryId,
    val thicknessMm: Double,
    val baseOffsetMm: Double = 0.0,
    val extent: VerticalExtent,
    val materialId: MaterialId?,
    val layerId: LayerId?,
    val visible: Boolean
)

sealed interface OpeningVerticalPlacement {
    // D4 aprobada: sillHeightMm se mide desde zBase del muro = level.elevationMm + wall.baseOffsetMm;
    // puertas/pasos Defined(0); ventanas con alféizar explícito; datos antiguos sin valor Unset/UNSET.
    // La forma/nombres de tipos son propuesta de implementación no aprobada.
    data class Defined(val sillHeightMm: Double) : OpeningVerticalPlacement
    data class Unset(val reason: UnsetReason) : OpeningVerticalPlacement // datos antiguos/sin valor (p. ej. futura importación legacy independiente)
}

data class Opening(
    val id: GeometryId,
    val wallId: GeometryId,
    val type: OpeningType,
    val offsetFromStartMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val verticalPlacement: OpeningVerticalPlacement,
    val config: OpeningConfig, // DoorConfig / WindowConfig / PassageConfig
    val referenceFace: WallFace,
    val materialId: MaterialId?,
    val layerId: LayerId?,
    val visible: Boolean
)

// Componentes paramétricos: declaración de solo datos; no hay código ejecutable.
// Elementos nativos (Wall/Opening) vs componentes y piezas derivadas (p. ej. marco/hoja/herrajes):
// las piezas son derivadas y no duplican entidades ni geometría del Wall/Opening; capacidades v1: solo
// HOST_ATTACH y HOST_OPENING; evaluador acotado (complejidad/profundidad/operaciones/valores/recursos);
// límites 4/32/128 y presupuestos concretos son propuestas pendientes de validación, no decisiones.
// Composición jerárquica (DAG de definiciones): piezas derivadas, no instancias hijas persistidas en v1.
data class PartSlot(
    val role: String,
    val definitionId: ComponentDefinitionId,
    val version: Int,
    val contentHash: String,
    val localPlacement: RigidTransform3, // relativo al padre
    val parameterBindings: Map<String, ComponentValue> // a params/derivados del padre
)

data class ComponentDefinition(
    val id: ComponentDefinitionId,
    val version: Int,
    val contentHash: String, // cubre datos y referencias directas del DAG
    val parts: List<PartSlot> = emptyList(), // opcional; DAG acíclico y acotado
    /* parámetros, derivados, hostRules, capabilities, receta geométrica y 2D */
)

sealed interface ComponentHostRelation {
    data class HostAttachment(val role: String, val hostId: GeometryId) : ComponentHostRelation
    data class HostOpeningBinding(
        val role: String,
        val hostId: GeometryId,
        val openingId: GeometryId
    ) : ComponentHostRelation
}

sealed interface HostOpeningRequest { // producción del evaluador puro; la valida y aplica el núcleo
    data class Door(
        val offsetFromStartMm: Double,
        val widthMm: Double,
        val heightMm: Double,
        val verticalPlacement: OpeningVerticalPlacement, // relativo a zBase; p. ej. Defined(0.0) para puerta
        val config: DoorConfig,
        val referenceFace: WallFace
    ) : HostOpeningRequest
    // Window/Passage análogos, con configuraciones tipadas y campos explícitos
}

data class ComponentInstance( // instancia raíz; las piezas se derivan de definition.parts
    val id: GeometryId,
    val definitionId: ComponentDefinitionId,
    val version: Int,
    val contentHash: String,
    val freePlacement: WorldPlacement?,
    val parameterOverrides: Map<String, ComponentValue>, // solo parámetros LOCAL
    val hostRelations: List<ComponentHostRelation>,      // v1: como máximo una; solo raíz
    val layerId: LayerId?,
    val visible: Boolean
)

// Comandos y resultados (conceptual; el núcleo es el único que muta el modelo)
sealed interface ModelCommand
data class ChangeSet(/* altas, bajas, modificaciones por ID: componente + Opening + relación */)
sealed interface CommandResult {
    data class Success(val changes: ChangeSet) : CommandResult
    data class Failure(val diagnostic: DomainDiagnostic) : CommandResult
}
```

## Anexo B — Matriz mínima de pruebas futuras

| Área | Pruebas obligatorias (JVM salvo indicación) |
|---|---|
| Modelo/validación | Invariantes por entidad, referencias rotas, verticalidad, capas bloqueadas/ocultas, determinismo por orden de IDs |
| Topología 2D portada | Paridad con `WallJoinGeometry`, `WallCutGeometry`, habitaciones, símbolos, snapping/hit y cotas sobre corpus real |
| Geometría 3D (D11 aprobada en su alcance arquitectónico el 22/12/2026; contratos y detalles técnicos pendientes; validación BIM-0 de casos) | Constructiva propia en Kotlin/JVM con `Double`/mm/tolerancias centralizadas y JTS 2D encapsulado; muros verticales, huecos, espacios, losas, pilares, cubiertas y escaleras con límites precisos; **encuentros 3D con bandas Z y perfiles 2D activos** en L/T/cruzados/oblicuos, bases/alturas distintas, `baseOffsetMm`, terminaciones y huecos próximos (sin solapes silenciosos; diagnóstico/fallback marcado); sólidos cerrados/válidos, sin degeneraciones ni autointersecciones no admitidas, con volúmenes finitos y positivos; identidad semántica por IDs BIM, nunca índices de malla; fallbacks diagnósticos no usados como geometría válida para mediciones ni cálculos; límites de tolerancia (valores concretos pendientes de BIM-0); sin B-rep general, booleanas 3D generales, malla libre, IFC ni dependencias nativas |
| Sesión, vistas y concurrencia (D10 aprobada; detalles técnicos pendientes) | Modelo central único y ausencia de modelos editables independientes 2D/3D; escenas/representaciones geométricas derivadas de solo lectura; vistas 2D/3D editables mediante comandos comunes sobre el modelo BIM central y edición bidireccional sobre mismos IDs/parámetros/relaciones/geometría (cambios reflejados al regenerar las vistas desde la nueva revisión; sin edición directa de escenas ni sincronización directa entre vistas); comandos comunes sin mutar topología; estados de vista desacoplados sin duplicar modelo; sesión única/escritor serializado/`ChangeSet`/Undo-Redo/previsualizaciones temporales/derivaciones por revisión y descarte de obsoletos; migración gradual BIM-2 (2D)/BIM-4 (3D) y sin puerta de paridad funcional BIM-2 ni retención obligatoria del editor |
| Componentes (D7 aprobada; precisiones documentales) | Expresiones, unidades, ciclos, versión/hash, definición ausente/corrupta, caché por definición/parámetros/contexto de anfitrión/cierre; detección determinista de anfitrión, compatibilidad, solicitud de hueco real y relación asociativa, conflicto con huecos existentes, cambios/borrado de anfitrión, actualización de definición, Undo/Redo conjunto; **separación nativos/componentes/piezas**: sin duplicidad de `Wall`/`Opening` ni geometría persistida duplicada; **capacidades cerradas v1**: solo `HOST_ATTACH` y `HOST_OPENING`; **evaluador acotado**: complejidad, profundidad DAG, operaciones, valores numéricos finitos/rango/unidades y recursos con rechazo *fail-closed*; **composición jerárquica**: DAG de `partSlots`, ciclos directos/indirectos, límites de profundidad/ancho/piezas (4/32/128 como propuestas pendientes de validación, no definitivas), pieza pura sin capacidades de anfitrión, hashes/cierre transitivo, pieza cambiada exige nueva versión del ensamblaje, actualización atómica/fallo, copia/borrado de ensamblaje; ausencia de scripts y de mutación directa de topología |
| Verticalidad de huecos (D4 aprobada; detalles de implementación pendientes) | Origen de `sillHeightMm` desde `zBase = elevación del nivel + baseOffsetMm`; `Defined(0)` en puertas/pasos; alféizar explícito en ventanas; datos antiguos `UNSET` con 2D operativo y sin alféizar inventado (tratamiento 3D propuesto y pendiente); validación de límites/compatibilidad por el núcleo BIM con rechazo de la operación o diagnóstico según el tipo de modificación; cambio de `baseOffsetMm` desplaza muro y huecos juntos conservando posición relativa; cambio de altura/extensión/nivel conectado revalida sin modificaciones silenciosas; diagnóstico/rechazo concreto pendiente |
| Primitivas gráficas 2D (D6 aprobada; detalles técnicos pendientes) | Separación de elementos BIM mediante persistencia diferenciada; edición 2D; sin sólidos 3D, sin modificar topología y sin conversión automática a elementos BIM; tipo/campos/DTO/serialización, estilos/capas, UI/leyenda/listados/exportación, mapeo legacy futuro y pruebas pendientes |
| Verticalidad de espacios (D5 aprobada; detalles técnicos pendientes) | `LevelHeight` derivada de la altura del nivel sin persistir altura artificial; `Unconnected(heightMm)` opcional; independencia vertical entre muros y espacios; diagnósticos derivados no bloqueantes ante desajustes (identificadores/tolerancias concretos pendientes); ausencia de ajustes geométricos automáticos; plano base/fórmulas, invalidez dura y volumen/convenciones pendientes |
| Persistencia nativa (D3) | Pruebas propuestas según los detalles técnicos que se aprueben: round-trip del formato nativo, identificación de formato/versión y rechazo de `laserplan-plan`/formatos ajenos y versiones no soportadas, campos desconocidos/faltantes, integridad, corrupción/truncado, round-trip de objetos paramétricos/parámetros/relaciones/versiones, definiciones/overrides/relaciones de componentes, cierre transitivo/hashes si se aprueban, relación incoherente/definición ausente/corrupta *fail-closed*, reconstrucción de derivados sin persistirlos, guardado atómico con fallos simulados, recuperación/backups e identidad de proyecto. Importación legacy: pruebas propias del futuro flujo independiente, no de la carga nativa |
| Concurrencia | Publicación atómica, descarte de derivados obsoletos, cierre ordenado, escritura/carga/autosave concurrentes |
| Vistas | Gestos 2D/3D → mismo comando, selección compartida, cancelación, accesibilidad/i18n, políticas de paneles/teclado |
| Render Android | Pruebas de humo/instrumentadas y capturas/golden en dispositivo/emulador; medición de frame time/memoria en API 36 gama media Release; no sustituible por benchmark JVM |
| Exportación | Determinismo y no mutación del modelo, estructura DXF/SVG/PDF, interoperabilidad manual documentada |


## BIM-1 — decisiones técnicas ratificadas para la fase (2026-12-23)

La autorización expresa del propietario para cerrar BIM-1 ratifica los detalles
técnicos de implementación de esta fase, sin ampliar D1–D11 ni anticipar fases
posteriores. La especificación operativa completa está en
`docs/history/BIM_1_TECHNICAL_DESIGN.md`.

- Documento inmutable JVM con niveles, nodos, muros, huecos, espacios,
  anotaciones y primitivas de dibujo separadas. Uniones de muros solo mediante
  nodos compartidos explícitos; sin inferencia por proximidad ni división
  silenciosa. Los espacios refieren anillo ordenado y muros de borde.
- Huecos referidos a un muro anfitrión; puertas/pasos con alféizar 0 mm,
  ventanas nuevas con alféizar definido y datos legacy ausentes preservados
  como `Unset`. Extensión vertical de espacios `LevelHeight` derivada o
  `Unconnected(heightMm)`, sin ajuste automático de geometría.
- Comandos atómicos sobre candidato aislado, validación integral, ChangeSet y
  Undo/Redo compensatorio como revisiones nuevas. Proyección 2D inmutable y
  derivada; JTS 1.20.0 encapsulado, propietarios exactos por `wallId`, sin
  rejilla global ni epsilon universal.
- Formato `laserplan-bim` v1, JSON UTF-8 determinista, digest SHA-256 del
  payload canónico y rechazo fail-closed de formatos/esquemas/claves no
  admitidos o contenido alterado; sin migración legacy implícita.
- Persistencia `model.bim` / `model.bim.bak`: temporal en mismo directorio,
  force de bytes, backup del principal íntegro y reemplazo obligatorio con
  `ATOMIC_MOVE + REPLACE_EXISTING`; nunca eliminar el destino antes del rename.
  Si el proveedor no soporta atomicidad, falla preservando el destino previo.
  Recuperación desde backup no muta archivos automáticamente.
- Esto define solo BIM-1. UI/sesión Android pertenece a BIM-2; geometría
  constructiva 3D productiva a BIM-3; renderer 3D a BIM-4. El cierre exige CI
  verde en HEAD final, merge y verificación post-merge.


## Addendum vinculante — cierre BIM-1 (2026-12-23)

BIM-1 queda cerrada e integrada en `main` mediante PR #4, squash
`027aba4e837cd8eecd47aa1ed953c913bc0d604a`. CI #152
(`51307199066`) terminó SUCCESS sobre el HEAD exacto de la PR
(`d0e83d36ca3b1e0c8a64de6cc43760e0e56f6648`): 531 pruebas,
0 fallos, 0 errores, 0 omitidas; lint y assembleDebug completados y
artefactos publicados. No se encontró una ejecución `push` posterior al
merge, por lo que no se afirma que exista CI post-merge.

El alcance integrado comprende documento espacial JVM, topología compartida,
comandos/validación transaccionales, ChangeSet, Undo/Redo, proyección 2D
derivada y persistencia nativa `laserplan-bim` v1 con digest y reemplazo
atómico. No implica que estén implementados el editor/sesión Android de BIM-2,
el kernel constructivo 3D de BIM-3 ni el renderer de BIM-4. La aplicación
todavía no se declara BIM completa.


## 12. Auditoría transversal del principio paramétrico (2026-12-23)

La auditoría estática de main tras PR #7 se registra en docs/history/BIM_PARAMETRIC_AUDIT.md. Su conclusión vinculante para la planificación es:

- El principio paramétrico es transversal a los objetos BIM nativos de todas las categorías constructivas; no se limita al editor de familias/componentes D7.
- Los objetos nativos actuales (BimWall, BimOpening, BimSpace, BimLevel) ya tienen propiedades tipadas, relaciones y algunas geometrías derivadas. Esto constituye parametría específica de categoría, no un framework general.
- D7 continúa siendo el mecanismo separado de componentes reutilizables definidos declarativamente, con capacidades v1 cerradas HOST_ATTACH y HOST_OPENING; no duplica entidades nativas ni concede acceso directo a topología.
- El esquema laserplan-bim v1 aún no persiste el modelo completo de definiciones, tipos, instancias, parámetros, relaciones y versiones requerido por D3. La evolución del formato nativo debe diseñarse antes de depender de esa persistencia; no se reabre BIM-1 ni se habilita migración legacy.
- BIM-0, BIM-1, BIM-2 y BIM-2.1 se conservan para sus alcances cerrados. No iniciar implementación BIM-3 hasta acordar el contrato paramétrico transversal y completar sus contratos geométricos/topológicos.

Esta auditoría no modifica D1–D11, no amplía capacidades D7 y no autoriza código, Gradle, dependencias ni nuevas fases.

## Addendum — contrato paramétrico y continuidad (2026-12-23)

El principio paramétrico se aplica a todos los objetos semánticos BIM nativos: identidad estable, parámetros fuente tipados, relaciones explícitas, invariantes de categoría y geometría derivada. Las clases tipadas de BIM-1 se conservan; no se fuerza una familia D7 para cada entidad ni un mapa genérico de propiedades. El contrato técnico propuesto está en `BIM_PARAMETRIC_OBJECT_CONTRACT.md`.

D3 exige persistir el estado paramétrico y permitir reconstruir geometría. El esquema actual `laserplan-bim` v1 cubre el alcance de BIM-1; su evolución y migración nativa propuesta se documentan en `history/BIM_NATIVE_FORMAT_EVOLUTION.md`. La versión futura, organización exacta y política de migración requieren aprobación antes de código. La exclusión de migración/importación legacy se mantiene.

D7 sigue siendo un sistema adicional de componentes personalizados declarativos, no el metamodelo obligatorio de todos los objetos nativos. BIM-3 se diseña sobre objetos nativos paramétricos y mantiene su alcance inicial de muros verticales, huecos y espacios; ver `history/BIM_3_PARAMETRIC_DESIGN.md`. Estos documentos no modifican el alcance aprobado de D1–D11 ni autorizan implementación.

## Addendum — contratos paramétricos desglosados (2026-12-23)

La matriz de parámetros fuente/derivados y dependencias de las categorías nativas actuales se documenta en `docs/history/BIM_NATIVE_PARAMETER_MATRIX.md`. La frontera entre objetos nativos y componentes personalizados D7 se especifica en `docs/BIM_D7_NATIVE_INTEGRATION.md`. La publicación conjunta documento/derivaciones se concreta en `docs/BIM_TRANSACTION_DERIVATION_CONTRACT.md`; la matriz de aceptación geométrica BIM-3 está en `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`; la revisión del formato nativo en `docs/history/BIM_NATIVE_FORMAT_REVIEW.md`. Estos documentos desarrollan la arquitectura aprobada sin modificar D1–D11: los nativos conservan tipos/campos/relaciones; D7 conserva su sistema declarativo separado; BIM-3 no implementa BIM-6. Detalles técnicos y límites numéricos aún pendientes no se convierten en decisiones aprobadas por esta publicación.

## Addendum — cierre de revisión de preparación BIM-3 (2026-12-23)

La preparación técnica se detalla en `docs/history/BIM_PARAMETRIC_ROADMAP.md`. La publicación atómica de documento y derivaciones se especifica en `docs/BIM_TRANSACTION_DERIVATION_CONTRACT.md`; el formato nativo y sus límites se revisan en `docs/history/BIM_NATIVE_FORMAT_REVIEW.md`; la matriz de casos geométricos/consultas/proyecciones está en `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`. El codec v1 puede mantenerse para BIM-3 si no se añaden campos semánticos persistentes. La migración de formato no debe imponerse como trabajo previo sin necesidad. D7/BIM-6 mantiene su propia puerta de persistencia versionada.

## Addendum técnico D5/G0.1 — cierre previo a BIM-3 (2026-12-23)

- El warning vertical espacio-muro compara magnitudes relativas al datum del nivel: `abs(baseOffsetMm)` y `abs(wall.heightMm - spaceHeightMm)`. `VERTICAL_MATCH_MM = 0.0001 mm`; solo se emite warning si la diferencia supera estrictamente el umbral. Es diagnóstico no bloqueante y no ajusta geometría. No reutilizar como tolerancia de bandas u overlay.
- G0.1 requiere preservar el valor decimal numérico de origen, procedencia y resolución/exactitud cuando la fuente las suministre. La evolución `laserplan-bim` v1→v2 con metadatos tipados y migración que marque datos históricos como desconocidos queda como prerrequisito P1 antes de BIM-3. No se infiere procedencia desde Double ni se migra `laserplan-plan`.
- Contrato operativo y fixtures: `docs/BIM_3_CONTRACTS_RESOLVED.md` y `docs/bim3-corpus/v1/`.

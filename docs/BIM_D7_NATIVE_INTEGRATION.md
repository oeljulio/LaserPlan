# Contrato de integración D7 con el modelo BIM nativo

**Estado:** especificación de integración propuesta, subordinada a D7 aprobada y al contrato paramétrico nativo. No amplía capacidades D7 v1 ni autoriza implementación.

## 1. Separación de dos dominios

LaserPlan tiene dos sistemas paramétricos relacionados, pero no intercambiables:

1. **Objetos BIM nativos:** categorías semánticas incorporadas (nivel, nodo, muro, hueco, espacio y categorías futuras). Sus parámetros y relaciones son tipados en el modelo; su comportamiento se implementa en Kotlin/JVM dentro del núcleo.
2. **Componentes D7:** definiciones personalizadas locales, versionadas y declarativas, creadas sin programación. Su lenguaje y composición son datos evaluados por un intérprete seguro y acotado.

D7 no es una capa que envuelva obligatoriamente todos los objetos nativos. Tampoco crea un segundo muro, hueco o espacio con semántica paralela.

## 2. Contrato de definición

Una definición D7 versionada debe contener, conforme a la decisión D7:
- identidad de definición, revisión y `contentHash`;
- categoría/rol de biblioteca y metadatos de autoría;
- parámetros tipados y ámbito (TYPE/LOCAL) según reglas aprobadas;
- expresiones derivadas en AST permitido;
- `partSlots` de composición declarativa;
- `hostRules` y capacidades cerradas cuando la raíz lo permita;
- receta geométrica local whitelisted;
- representación 2D declarada;
- puertos locales y slots de material;
- referencias directas versionadas y cierre transitivo embebido en proyecto.

No se permite guardar código ejecutable, bytecode, scripts, funciones de usuario, referencias externas obligatorias ni dependencias de red.

## 3. Composición jerárquica y hosting

- `partSlots` representa agregación interna de piezas dentro de una definición; el grafo de definiciones debe ser DAG.
- Hosting es relación externa de una instancia raíz con un objeto nativo.
- Solo una instancia raíz puede declarar reglas/capacidades de anfitrión.
- Una pieza referenciada como subdefinición debe ser pura: no puede tener `hostRules`, `HOST_ATTACH` ni `HOST_OPENING`.
- En v1 no hay instancias hijas persistidas/editables; las piezas son geometría/roles derivados de la raíz.
- Los límites numéricos de profundidad/ancho/total propuestos en el documento arquitectónico siguen pendientes de validación; no asumir 4/32/128 como valores aprobados.

## 4. Capacidades v1 cerradas

Únicamente:
- `HOST_ATTACH`: asociar instancia raíz a un anfitrión nativo admitido por D7 (`WALL`, `LEVEL`, `SLAB` o `ROOF`, según `hostRules`) y leer propiedades declaradas de solo lectura. No muta al anfitrión.
- `HOST_OPENING`: solicitar como máximo un hueco nativo real por instancia raíz, exclusivamente en un muro anfitrión, mediante solicitud tipada y validación del núcleo.

La instancia raíz admite como máximo una relación de anfitrión en v1 (`HostAttachment` o `HostOpeningBinding`). `HostOpeningBinding` vincula instancia, muro y `BimOpening` canónico; no se crea un segundo hueco ni se duplican sus campos.

El núcleo procesa la solicitud dentro de una transacción común. El hueco resultante es entidad `BimOpening` canónica; sus campos se persisten en el hueco, no duplicados en la definición o instancia. La relación de propiedad/ciclo de vida con el componente debe ser explícita y consistente con D7. La actualización del hueco utiliza comandos comunes y revalida el componente.

No se autorizan otras operaciones: componentes no pueden crear, borrar, mover ni redimensionar muros, nodos, niveles, espacios, capas, materiales u otros objetos, ni crear recortes arbitrarios.

## 5. Evaluación y dependencias

- El evaluador D7 interpreta AST tipado, sin reflexión, E/S, red, loops, recursión ni funciones no permitidas.
- Selectores de anfitrión y hueco son de solo lectura y explícitamente declarados.
- La composición de definiciones es acíclica y se evalúa en orden determinista.
- Las expresiones deben validar tipos y dimensiones; división por cero, raíz inválida, valor no finito, selector ausente y ciclo producen diagnósticos estables.
- La geometría se genera por receta local permitida y se entrega al núcleo como resultado derivado. No se expone API para modificar topología.
- Cualquier solicitud de operación autorizada se traduce a comando BIM tipado y pasa por las validaciones ordinarias.

## 6. Versionado y ciclo de vida

- Las definiciones son inmutables por revisión; editar crea una nueva revisión/hash.
- Una definición raíz incluye o referencia de forma portable el cierre transitivo exacto de subdefiniciones, con hashes verificados.
- Actualizar una subdefinición no altera ensamblajes existentes silenciosamente.
- Instancias de proyecto fijan la revisión/hash que las creó.
- Actualizar instancia a nueva definición es una migración explícita, transaccional, validada y reversible.
- La eliminación de instancia gestiona el hueco que posee según reglas D7; la eliminación individual de ese hueco se rechaza mientras exista el vínculo de propiedad. El núcleo aplica el ciclo de vida mediante una sola transacción reversible.
- La carga falla cerrada ante definición ausente, hash incorrecto, ciclo, capacidad desconocida o esquema incompatible.

## 7. Dependencia respecto al contrato paramétrico nativo

D7 consume capacidades comunes del núcleo (transacciones, diagnóstico, identidad, validación, persistencia y ChangeSet), pero conserva su propio AST, modelo de definiciones y evaluador. No se exige que el kernel nativo implemente un DSL para poder modelar muros, huecos o espacios.

La integración con BIM-3 se limita a consumir anfitriones/huecos nativos y a validar geometría derivada. BIM-3 no implementa editor de definiciones, biblioteca ni lenguaje D7.

## 8. Pruebas mínimas D7

- AST permitido/prohibido y límites de complejidad.
- Compatibilidad dimensional, valores finitos y errores de evaluación.
- DAG, ciclos directos/indirectos y orden estable.
- Hash, cierre transitivo, definiciones ausentes y cambios de revisión.
- Prohibición de hosting/capacidades en subpiezas.
- `HOST_ATTACH` con anfitrión válido/ambiguo/incompatible.
- `HOST_OPENING` crea un único hueco nativo y rechaza solapes/límites/incompatibilidad.
- Atomicidad conjunta de instancia, hueco y relación.
- Undo/Redo, eliminación y ciclo de vida del hueco.
- Persistencia offline, round-trip y carga fail-closed.
- No hay ejecución de código, red ni acceso al sistema.

## 9. Estado

D7 está aprobada arquitectónicamente en su alcance, pero no implementada. Este documento concreta la frontera de integración con el modelo nativo; no reabre ni amplía la decisión. BIM-6 sigue siendo su fase objetivo. Los límites numéricos pendientes no se fijan aquí.

## Puerta de aceptación

Los criterios de cierre de la frontera D7 antes de BIM-6 están incluidos en `history/BIM_PARAMETRIC_ROADMAP.md` (P3). No se implementa D7 dentro de BIM-3.

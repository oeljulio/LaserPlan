# BIM-1 — Diseño técnico del núcleo espacial y documento nativo

**Estado:** implementado en la rama de la PR #4; sujeto a verificación CI y revisión final.  
**Alcance:** núcleo documental JVM, comandos, proyección 2D derivada y persistencia nativa. No incluye sesión/UI Android (BIM-2), sólidos constructivos 3D (BIM-3), ni renderer (BIM-4).

## 1. Fuente de verdad y entidades

`BimDocument` es un snapshot inmutable identificado por ID y revisión. Contiene niveles, nodos, muros, huecos, espacios, anotaciones y primitivas gráficas. Las coordenadas y dimensiones se expresan en milímetros; la geometría del módulo no depende de Android.

Los muros son segmentos entre dos nodos explícitos. Las uniones L/T/cruzadas/oblicuas comparten identidad topológica mediante nodos comunes; no se infiere conectividad por proximidad ni se divide geometría silenciosamente. Los cruces en planta con bandas Z disjuntas no implican conectividad. Los ejes duplicados con solape vertical incompatible se rechazan.

Los espacios almacenan un anillo ordenado de nodos y referencias a los muros de sus aristas. Su extensión vertical es `LevelHeight` derivada o `Unconnected(heightMm)`; una discrepancia con la altura de muro produce diagnóstico, nunca ajuste geométrico automático.

Los huecos se anclan a un único muro por offset y anchura. Puertas/pasos requieren alféizar definido a 0 mm; las ventanas nuevas requieren valor explícito. Datos antiguos sin valor se conservan como `Unset` y se diagnostican. Huecos fuera de límites o solapados se rechazan.

Las primitivas de dibujo (punto, línea, polilínea, círculo, rectángulo XY y texto) se persisten separadas y no participan en topología BIM.

## 2. Edición transaccional

`BimCommandProcessor` aplica comandos sobre copias candidatas, valida el documento completo y publica una revisión nueva solo si el lote entero es válido. Un conflicto de revisión o cualquier error rechaza la operación sin modificar el snapshot de origen.

Cada confirmación produce un `BimChangeSet` con comando directo/inverso, revisiones y elementos afectados. Undo/Redo son operaciones compensatorias que crean revisiones nuevas; una edición nueva invalida Redo. Las colecciones expuestas se copian y congelan para evitar mutaciones externas.

## 3. Proyección de planta

`BimPlanProjector` deriva una vista inmutable desde un nivel y revisión; no se persiste ni se convierte en segundo modelo editable. JTS permanece encapsulado en el adaptador 2D. La unión física no duplica áreas y cada región conserva sus propietarios exactos por `wallId`. Los diagnósticos tipados distinguen fallos de proyección. No se usa rejilla fija global ni epsilon universal; se aplican los contratos BIM-0 y validación posterior del overlay.

## 4. Formato nativo

El formato `laserplan-bim` usa esquema v1, JSON UTF-8 determinista y digest SHA-256 del payload canónico. El lector rechaza formato/esquema desconocido, claves desconocidas o duplicadas, contenido alterado y estructuras inválidas. No se carga ni migra implícitamente el formato legacy.

## 5. Persistencia y recuperación

Archivos: `model.bim` y `model.bim.bak`. El guardado serializa y valida primero el documento, escribe un temporal único en el mismo directorio, fuerza sus bytes y exige reemplazo mediante `ATOMIC_MOVE` con `REPLACE_EXISTING`; nunca elimina previamente el destino. Después sincroniza el directorio cuando el proveedor lo permite. Si el proveedor no soporta movimiento atómico, el guardado falla explícitamente.

Antes de reemplazar un principal válido se actualiza atómicamente el backup con sus bytes. Si el principal está dañado y el backup es válido, no se destruye la única copia recuperable. La carga intenta principal y después backup, comunicando la recuperación mediante warning sin modificar archivos. Si todas las copias existentes son inválidas, tanto carga como guardado fallan sin sobrescribirlas.

La serialización de operaciones del store es dentro del proceso. La sesión debe mantener un único escritor lógico; este mecanismo no pretende resolver escritores concurrentes entre procesos o dispositivos.

## 6. Verificación y límites

Las pruebas JVM cubren modelo, validación, comandos, ChangeSet, Undo/Redo, proyección, codec, integridad, recuperación y almacenamiento. El corpus BIM-0 aplicable se ejecuta contra el modelo productivo BIM-1.

El cierre requiere CI verde sobre el HEAD final de la PR #4: pruebas `:geometry:test`, `:app:testDebugUnitTest`, lint y `:app:assembleDebug`, con informes y artefacto verificables. El éxito CI no certifica todavía geometría constructiva 3D, integración Android, funcionamiento físico en dispositivo ni la fase BIM-2.

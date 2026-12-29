# Plan de cierre técnico paramétrico y puertas de entrada a BIM-3

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Estado:** plan de ejecución BIM-3 y continuidad paramétrica. El principio de tipos/instancias y clasificación de parámetros fue aprobado el 2026-12-24. BIM-0, BIM-1, BIM-2 y BIM-2.1 permanecen cerradas y no se modifican D1–D11.

## 1. Objetivo

Llegar a una base técnica verificable en la que los objetos BIM nativos sean paramétricos por diseño, la persistencia conserve su estado semántico y BIM-3 derive geometría constructiva sobre esa base. Evitar crear un framework genérico sin necesidad ni reabrir fases cerradas.

## 2. Principio paramétrico aprobado (2026-12-24)

Los objetos paramétricos separan definición/tipo e instancia. En elementos constructivos, el tipo define la configuración compartida (composición, materiales, espesores y comportamiento); la instancia define colocación, relaciones y parámetros particulares permitidos. Los parámetros se clasifican como de tipo, de instancia, derivados, heredados, restringidos o sobrescribibles bajo autorización expresa del tipo.

El espesor total de una composición multicapa es derivado de sus capas; no existe un segundo valor libre que pueda contradecirlas. Los materiales son definiciones tipadas reutilizables y sus propiedades físicas se heredan mediante referencias, sin duplicarlas en las capas.

Editar un tipo muestra las instancias afectadas, permite revisar el impacto y confirma una única transacción BIM. Duplicar tipo y cambiar tipo de instancia son operaciones explícitas. Si la validación o regeneración falla, se descarta íntegramente el candidato y no se publica ningún cambio parcial.

El inspector contextual distingue propiedades de instancia y de tipo, identifica el origen/rol de cada parámetro y solo presenta controles de edición autorizados por su definición.

Esta decisión establece el principio, no aprueba todavía catálogo físico/normativo, esquema de persistencia, DSL, solver, editor visual ni implementación. D7 continúa separado: las categorías nativas no se convierten en familias personalizadas por obligación.

## 3. Entregables previos

### P0 — Contrato paramétrico nativo
Documentos:
- `BIM_PARAMETRIC_OBJECT_CONTRACT.md`
- `BIM_NATIVE_PARAMETER_MATRIX.md`
- `BIM_TRANSACTION_DERIVATION_CONTRACT.md`
- `BIM_COMMAND_DERIVATION_MATRIX.md`
- `BIM_NUMERIC_PROVENANCE_AUDIT.md`
- `BIM_PARAMETRIC_TECHNICAL_DECISIONS.md`

Criterios de cierre:
- parámetros fuente y derivados identificados por categoría;
- identidad y relaciones tipadas preservadas;
- ningún campo fuente duplicado en un registro paralelo;
- dependencias reconstruibles y deterministas;
- responsabilidades del ChangeSet e historial acordadas;
- diagnóstico y rollback definidos;
- preservación del valor manual aceptado (1 mm habitual y décimas explícitas) a través de comandos, Undo/Redo y codec; importación/BLE quedan fuera de BIM-3 y deberán conservar valor/resolución de origen antes de incorporarse.

### P1 — Evolución de persistencia nativa (OBLIGATORIA antes de BIM-3)
Documento:
- `BIM_NATIVE_FORMAT_EVOLUTION.md`
- `BIM_NATIVE_FORMAT_REVIEW.md`

Criterios de cierre cuando se necesite ampliar el estado semántico persistido:
- versión de contenedor/esquema separadas de versiones de categorías, reglas y derivación;
- esquema destino y canonicalización definidos;
- compatibilidad de lectura v1 y estrategia de conversión nativa probada con fixtures;
- copia original preservada hasta confirmar migración;
- fail-closed ante contenido crítico desconocido/corrupto;
- sin migración desde el formato legacy excluido por D3;
- D7 embebido/versionado de forma portable offline, sin referencias externas obligatorias.

**Es puerta obligatoria de BIM-3:** el cierre G0.1 exige conservar valor decimal de origen, resolución declarada y procedencia cuando existan; el codec v1 no persiste estos metadatos. La v2 añade metadatos tipados sin duplicar los campos fuente. La migración v1→v2 marca el origen histórico como desconocido y no infiere precisión. No se migra el formato legacy.

La migración v1→v2 será explícita, con backup, reporte, validación y operación atómica; abrir un documento v1 nunca lo modifica. El esquema destino y la representación tipada se concretan en `BIM_3_CONTRACTS_RESOLVED.md` §7.3.

### P2 — Contratos geométricos de BIM-3
Documento:
- `BIM_3_PARAMETRIC_DESIGN.md`
- `BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`

Criterios de cierre:
- perfiles y orientación de muro;
- topología y conectividad por identidad;
- encuentros L/T/cruz/oblicuos;
- terminaciones y divisiones con preservación/atribución de IDs;
- bandas Z y muros de alturas/bases/niveles distintos;
- huecos en extremos, encuentros y solapes;
- espacios, contornos y extensión vertical D5;
- corpus de geometría válida, degradada e inválida;
- atribución exacta por ID y publicación atómica;
- representación intermedia de regiones/celdas/cuerpos derivados y teselación efímera;
- índice espacial por revisión, picking/snapping 3D y proyecciones deterministas.

### P3 — Frontera D7
Documento:
- `BIM_D7_NATIVE_INTEGRATION.md`

Criterios de cierre:
- D7 permanece fuera de BIM-3;
- composición DAG diferenciada de hosting;
- capacidades raíz cerradas a HOST_ATTACH/HOST_OPENING;
- parámetros y huecos canónicos no duplicados;
- seguridad y ciclo de vida coherentes con D7 aprobada;
- límites numéricos pendientes no convertidos en valores definitivos.

## 4. Pruebas de aceptación de arquitectura

### Modelo paramétrico
- Lectura de parámetros fuente/derivados desde cada categoría sin reflexión.
- Tipos dimensionales y unidades coherentes.
- Identidad estable tras edición y regeneración.
- Relaciones tipadas sin duplicación.
- Índice inverso de dependencias reconstruible e idéntico tras round-trip.
- Orden de evaluación determinista.
- Referencias ausentes y ciclos con diagnósticos estables.

### Transacciones e historial
- Cambio de parámetro crea un candidato aislado.
- Rechazo no altera documento, revisión, historial ni geometría publicada.
- ChangeSet diferencia modificación directa, dependencia, relación y derivación invalidada.
- Undo/Redo restaura estado semántico y regenera derivados.
- Conflicto de revisión base se rechaza sin sobrescritura.

### Persistencia
- Round-trip de cada categoría y variante sellada.
- Canonicalización y digest reproducibles byte a byte.
- Migración nativa v1 determinista, sin pérdida de IDs ni valores.
- Fallos en cada frontera de conversión/escritura preservan original y backup.
- Apertura v1 sin modificación automática.
- Versión/feature crítica desconocida rechazada.
- D7 y sus subdefiniciones portables offline y verificadas por hash.

### Kernel BIM-3
- Corpus de muros aislados/conectados, encuentros y bandas Z.
- Huecos DOOR/WINDOW/PASSAGE, alféizar UNSET/Defined, límites y encuentros.
- Espacios LevelHeight/Unconnected y discrepancias D5.
- Volúmenes cerrados, finitos, positivos y atribución exacta.
- Regeneración determinista y rollback de geometría inválida.

### Separación arquitectónica
- Tests JVM sin Android para modelo/evaluador/kernel.
- UI solo envía comandos y consume resultados/diagnósticos.
- Ningún componente D7 modifica topología directamente.
- No se añade módulo ni dependencia sin justificación técnica y licencia.
- No se persiste geometría derivada como fuente de verdad.

## 5. Secuencia de implementación propuesta, después de aprobación

1. **BIM-3 — fundación nativa y kernel constructivo juntos:** evaluación específica de categoría, índice inverso, invalidación, ChangeSet ampliado y geometría de muros/huecos/espacios. Sin DSL universal ni solver.
2. **P1 — persistencia nativa v2:** migración explícita v1→v2 y pruebas de procedencia numérica antes del kernel BIM-3.
3. **BIM-4:** renderer/edición 3D sobre geometría BIM-3, según su alcance.
4. **BIM-5:** losas/suelos, pilares, cubiertas y escaleras paramétricas conforme D11.
5. **BIM-6:** definición visual, tipos cuando correspondan, instancias, composición, AST y biblioteca offline D7.

No reabrir BIM-1 como fase ni crear una fase preparatoria artificial. BIM-3 comienza por P1 de persistencia nativa v2, porque G0.1 exige metadatos de origen numérico; después consume el modelo tipado y deriva geometría sin persistir sólidos.

## 6. Gobierno, verificación y publicación

- La dirección técnica, implementación y revisión se realizan directamente sobre el repositorio y GitHub Actions; OpenCode es opcional.
- Cualquier implementación debe realizarse en rama aislada desde el HEAD de main confirmado.
- Pruebas locales sirven como diagnóstico; aceptación oficial requiere GitHub Actions sobre el SHA exacto y artefactos reales.
- No hacer merge, commit de código, tags, releases ni limpiezas sin autorización explícita.
- Documentación de fase y `AGENTS.md`/`PROJECT_STATUS.md` deben mantenerse sincronizados.
- Mantener la app offline y sin cuentas/servidores obligatorios.

## 7. Puerta final de entrada a BIM-3

BIM-3 podrá iniciar código cuando:
1. P0 y P2 estén revisados y sus decisiones críticas resueltas;
2. P1 esté cerrado solo si se incorporan nuevos campos semánticos persistentes; en caso contrario se mantiene el codec v1 sin cambios;
3. el corpus de aceptación tenga fixtures, oráculos y niveles de evidencia definidos para los casos bloqueantes;
4. el contrato de publicación documento/derivaciones esté cerrado;
5. exista plan incremental con límites de alcance, rollback y criterios de validez;
6. la revisión técnica independiente esté registrada o su indisponibilidad esté explícitamente documentada.

P3 (D7) no bloquea BIM-3: es puerta de preparación de BIM-6 y se mantiene separada. No implementar D7 dentro del kernel BIM-3.

Hasta cumplir las puertas BIM-3, solo especificación, auditoría y revisión documental.

## Revisión de dependencias de publicación y corpus

P0 debe cerrar el pipeline de publicación agregado descrito en `BIM_TRANSACTION_DERIVATION_CONTRACT.md`, no solo los campos del ChangeSet. P2 debe convertir la matriz `BIM_GEOMETRY_ACCEPTANCE_MATRIX.md` en fixtures con niveles de evidencia G0.5. El perfil centrado en eje y los límites de espacio simples son contratos ya ratificados en BIM-0/D11; no deben reabrirse como decisiones pendientes.

## Secuencia revisada para evitar trabajo prematuro

La fundación nativa (descriptores específicos, dependencias, invalidación y ChangeSet) se integra sin framework genérico. Nota histórica sustituida: la evolución del formato no es condicional, porque G0.1 requiere persistir metadatos de procedencia numérica; P1 v1→v2 es obligatorio antes de BIM-3. P3/D7 sigue independiente y prepara BIM-6.

Secuencia ajustada:
1. Cerrar P0 + contratos geométricos P2 + publicación transaccional.
2. Implementar BIM-3 sobre el modelo nativo actual y `laserplan-bim` v1, si no se requieren nuevos campos persistentes.
3. Diseñar y aprobar la evolución de formato antes de introducir el primer dato semántico nuevo que la necesite; obligatoria para D7/BIM-6.
4. Preparar e implementar D7/BIM-6 conforme a P3 y su esquema versionado.
5. Mantener BIM-4/BIM-5 conforme a dependencias aprobadas, sin absorber D7 en BIM-3.

### Cobertura adicional de P2

P2 incluye el contrato de salida de perfiles/regiones/celdas prismáticas/cuerpos derivados en `BIM_3_PARAMETRIC_DESIGN.md`, además del índice espacial, picking/snapping 3D y proyecciones. Los casos Q/P de `BIM_GEOMETRY_ACCEPTANCE_MATRIX.md` deben materializarse y ejecutarse; no basta con los tests de booleanas de muros.

### Alcance G0.1 para BIM-3

Nota histórica sustituida por la resolución final de G0.1: el valor decimal de origen y los metadatos declarados deben conservarse; schema v2/migración v1→v2 es P1 obligatorio antes de BIM-3. Véase `BIM_3_CONTRACTS_RESOLVED.md` §7.3.

### Cierre adicional de P0 — matriz G0.4

Debe aprobarse `BIM_COMMAND_DERIVATION_MATRIX.md`: invalidación y derivaciones obligatorias por comando, política VALID/DEGRADED/INVALID, fallback diagnóstico y efectos en Undo/Redo. El ChangeSet ampliado y el agregado de publicación no se consideran cerrados sin esta matriz.

### Cierre adicional de P2 — validez y fallback

La política propuesta de VALID/DEGRADED/INVALID/STALE, fallback diagnóstico, oclusión de huecos por contribuciones no anfitrionas e interfaces entre bandas está en `BIM_3_PARAMETRIC_DESIGN.md`, con casos O-012/O-013, Z-008 y T-009–T-012 en `BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`. Debe ratificarse y materializarse en pruebas antes de implementar el kernel.


### Reconciliación G0.1 — no bloquear BIM-3 por importación/BLE futura

La entrada manual de BIM-3 se rige por el dominio aprobado: incremento habitual de 1 mm y valor explícito de 0,1 mm, sin redondeo geométrico silencioso. No se exige conservar texto literal ni ceros finales. La preservación tipada de valor/resolución de fuentes importadas o BLE se convierte en puerta previa a la primera implementación de esas vías, no en bloqueo artificial de BIM-3. Véase la reconciliación normativa en `BIM_NUMERIC_PROVENANCE_AUDIT.md`.

### Cobertura adicional de P2 — conectividad y división

La especificación BIM-3 añade la necesidad de expresar T/cruz mediante nodos compartidos explícitos. El kernel debe definir SplitWall/ReverseWall y remapeo de huecos antes de implementar encuentros; no puede inferir nodos interiores por cruce XY. La partición por contribuyentes y las bandas Z límite están descritas como propuestas en `BIM_3_PARAMETRIC_DESIGN.md`, con nuevos casos W-015–W-018, T-013–T-016, Z-009–Z-011 y SRC-008/009. Deben ratificarse y materializarse.

### Simplificación BIM-3 — BVH sin malla de render

Se propone que las consultas espaciales de BIM-3 indexen caras/regiones analíticas de celdas prismáticas; la teselación para Filament se deja a BIM-4. Así se cumple la base de BVH/picking/snapping de D11 sin introducir malla como autoridad ni adelantar renderer. La propuesta y casos Q-009–Q-014 están en los documentos BIM-3 y matriz de aceptación.

### P2 — operación JoinNodes

La aceptación de topología requiere un comando explícito para fusionar nodos coincidentes con IDs distintos, sin mover geometría. Véase `BIM_3_PARAMETRIC_DESIGN.md` y T-023–T-027. La operación debe quedar definida antes de iniciar la implementación de conectividad T/cruz.

### P0/P2 — comandos topológicos tipados

Antes del kernel, cerrar el contrato de ReverseWall/SplitWall/JoinNodes/RehostOpening y limitar los upserts genéricos que puedan cambiar relaciones sin remapear huecos. La evidencia de riesgo actual y pruebas T-028–T-033 está en BIM-3 y la matriz de aceptación.

### P2 — solape de huecos en plano local

Decisión cerrada: solape por intersección de área positiva en rectángulos locales offset×sill; contacto de borde permitido, UNSET conservado con degradación diagnóstica. Véase `BIM_3_CONTRACTS_RESOLVED.md` §5 y fixtures O-014–O-019.

### Investigación JTS y consultas espaciales

La documentación oficial JTS 1.20 confirma que OverlayNGRobust puede recurrir a snapping con tolerancia automática y snap-rounding, Polygonizer exige linework noded y reporta errores, y STRtree es 2D/query-only. No asumir preservación de rasgos por usar OverlayNGRobust ni llamar BVH 3D a STRtree. Casos NUM-001–003, SRC-010/011 y Q-015 añadidos; contraste técnico en BIM_3_PARAMETRIC_DESIGN.md.

## Revisión consolidada de entrada

El estado de cada puerta y la lista de bloqueos técnicos se consolidan en `BIM_3_ENTRY_REVIEW.md`. Este documento debe ser la referencia de continuidad antes de pasar de diseño a implementación.

### P2 — topología de superficies y cuerpos cerrados

La representación analítica limitada debe cerrar orientación de caras, aristas manifold, anillos interiores, cuerpos por conectividad de cara y eliminación de interfaces entre bandas. Casos SOL-001–SOL-008 añadidos; ver BIM_3_PARAMETRIC_DESIGN.md y BIM_GEOMETRY_ACCEPTANCE_MATRIX.md.

## Resolución de contratos BIM-3 — 2026-12-23

Los seis bloques pendientes quedan concretados en `BIM_3_CONTRACTS_RESOLVED.md`. El corpus semilla v1 está materializado en `docs/bim3-corpus/v1/` con 20 fixtures, 14 oráculos matemáticos independientes y 6 verificaciones contractuales.

**Cambio de dependencia:** P1 deja de ser condicional. G0.1 exige conservar valor decimal de origen, resolución declarada y procedencia cuando existan; por tanto la evolución nativa v1→v2 y su migración explícita son prerrequisito de BIM-3. Documentos v1 migran con metadatos de origen desconocidos; nunca inferirlos.

La estrategia numérica queda cerrada: Double/mm, sin rejilla fija, OverlayNGRobust encapsulado y validación posterior; sin epsilon universal. Solo D5 fija 0,0001 mm para warning no bloqueante. Tolerancias de overlay/área/volumen/Hausdorff se calibrarán con la ejecución completa del corpus y no se inventan antes.

P1 de persistencia está cerrada e integrada. BIM-3 P2 (kernel geométrico productivo) continúa sin iniciar: la ejecución contra JTS/kernel, expansión del corpus al sobre completo y revisión de implementación pertenecen a esa fase.


## Estado final de resolución — 2026-12-23

Los contratos de derivaciones, topología, huecos, bandas, fallback, precisión y corpus están cerrados en `BIM_3_CONTRACTS_RESOLVED.md`. El corpus semilla v1 contiene 20 fixtures, 14 oráculos matemáticos independientes y 6 verificaciones contractuales. P1 schema v2/migración se completó mediante PR #8. BIM-3 P2 (kernel geométrico) aún no se ha iniciado. Los umbrales métricos no calibrados se fijarán solo tras ejecutar el corpus contra JTS/kernel.


## P1 — cerrada (2026-12-24)

PR #8 implementa el esquema nativo v2, los metadatos tipados de procedencia numérica, los comandos transaccionales para su mantenimiento y la migración explícita v1→v2 con backup atómico. La lectura v1 permanece compatible y no muta archivos; el guardado v1 requiere migración explícita. Los metadatos históricos se clasifican como desconocidos sin inferencias.

**Criterios de cierre satisfechos:** PR #8 integrada en main mediante squash `abadd813480dfea91e07825f1e7efc507b80b7b9`. CI #242 (`51482563715`) SUCCESS sobre el SHA de código `d0ac4cfadf9dc3f99e5265fb88ff82d8ad39d38d`; 60 suites / 558 pruebas de geometría, sin fallos, errores ni omitidas; tests Android, lint y APK correctos. La cobertura incluye lectura v1, integridad/digest, migración explícita, backup/recuperación, procedencia tipada, Undo/Redo y captura de decimales originales en la edición manual de espesor/altura. CI post-merge #244 está en curso y se registrará tras su conclusión. El cierre de P1 no inicia ni certifica el kernel geométrico P2.


## Cierre P1 — evidencia y frontera con P2 (2026-12-24)

PR #8 está integrada en `main` mediante squash `abadd813480dfea91e07825f1e7efc507b80b7b9`. CI #242 valida el código P1 en el SHA `d0ac4cfadf9dc3f99e5265fb88ff82d8ad39d38d`: 558 pruebas de geometría en 60 suites, cero fallos/errores/omitidas, tests Android, lint y APK correctos. CI post-merge #244 está en curso en el momento de esta actualización.

P1 entrega únicamente la evolución de persistencia y procedencia numérica. No crea tipos constructivos, catálogo de materiales, evaluador paramétrico general, kernel de sólidos ni renderer. La siguiente etapa geométrica es BIM-3 P2, sujeta a contratos ya resueltos, corpus ampliado, tolerancias calibradas y pruebas de aceptación reales.

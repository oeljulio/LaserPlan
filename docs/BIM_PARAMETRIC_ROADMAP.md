# Plan de cierre técnico paramétrico y puertas de entrada a BIM-3

**Estado:** plan recomendado. No autoriza por sí mismo implementación. Mantiene BIM-0, BIM-1, BIM-2 y BIM-2.1 cerradas y no modifica D1–D11.

## 1. Objetivo

Llegar a una base técnica verificable en la que los objetos BIM nativos sean paramétricos por diseño, la persistencia conserve su estado semántico y BIM-3 derive geometría constructiva sobre esa base. Evitar crear un framework genérico sin necesidad ni reabrir fases cerradas.

## 2. Entregables previos

### P0 — Contrato paramétrico nativo
Documentos:
- `BIM_PARAMETRIC_OBJECT_CONTRACT.md`
- `BIM_NATIVE_PARAMETER_MATRIX.md`
- `BIM_TRANSACTION_DERIVATION_CONTRACT.md`
- `BIM_PARAMETRIC_TECHNICAL_DECISIONS.md`

Criterios de cierre:
- parámetros fuente y derivados identificados por categoría;
- identidad y relaciones tipadas preservadas;
- ningún campo fuente duplicado en un registro paralelo;
- dependencias reconstruibles y deterministas;
- responsabilidades del ChangeSet e historial acordadas;
- diagnóstico y rollback definidos.

### P1 — Persistencia nativa evolucionada
Documento:
- `BIM_NATIVE_FORMAT_EVOLUTION.md`
- `BIM_NATIVE_FORMAT_REVIEW.md`

Criterios de cierre:
- versión de contenedor/esquema separadas de versiones de categorías, reglas y derivación;
- esquema destino y canonicalización definidos;
- compatibilidad de lectura v1 y estrategia de conversión nativa probada con fixtures;
- copia original preservada hasta confirmar migración;
- fail-closed ante contenido crítico desconocido/corrupto;
- sin migración desde el formato legacy excluido por D3;
- D7 embebido/versionado de forma portable offline, sin referencias externas obligatorias.

Recomendación de migración: herramienta explícita de conversión con backup y reporte; abrir un documento v1 nunca lo modifica. El número de versión destino no se fija hasta cerrar el esquema.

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
- atribución exacta por ID y publicación atómica.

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

## 3. Pruebas de aceptación de arquitectura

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

## 4. Secuencia de implementación propuesta, después de aprobación

1. **Fundación paramétrica nativa mínima:** descriptores tipados/adaptadores, índice inverso reconstruible, invalidación y ChangeSet ampliado. Sin DSL universal ni solver.
2. **Persistencia nativa evolucionada:** nuevo esquema/codec versionado y conversión explícita desde v1.
3. **Kernel constructivo BIM-3:** perfiles, uniones, bandas Z, huecos, espacios y geometría derivada sobre el modelo paramétrico.
4. **D7/BIM-6:** definición visual, tipos, instancias, composición, AST y biblioteca offline, independiente de la fase BIM-3.
5. **BIM-4:** renderer/edición 3D sobre geometría BIM-3, según su alcance.

La ubicación exacta de la fundación paramétrica y la persistencia en el roadmap (incremento preparatorio o primera entrega BIM-3) debe resolverse antes de crear ramas o tocar código. No reabrir BIM-1 como fase; se trata de evolución compatible del núcleo.

## 5. Gobierno, verificación y publicación

- Primera revisión técnica por OpenCode sobre el repositorio y contratos.
- Revisión especializada Nemotron si está disponible; no atribuirle revisión si no se ejecutó.
- Cualquier implementación debe realizarse en rama aislada desde el HEAD de main confirmado.
- Pruebas locales sirven como diagnóstico; aceptación oficial requiere GitHub Actions sobre el SHA exacto y artefactos reales.
- No hacer merge, commit de código, tags, releases ni limpiezas sin autorización explícita.
- Documentación de fase y `AGENTS.md`/`PROJECT_STATUS.md` deben mantenerse sincronizados.
- Mantener la app offline y sin cuentas/servidores obligatorios.

## 6. Puerta final de entrada a BIM-3

BIM-3 podrá iniciar código cuando:
1. P0–P3 estén revisados y sus decisiones críticas resueltas;
2. el esquema y estrategia de persistencia estén cerrados;
3. el corpus de aceptación tenga casos y resultados esperados;
4. la revisión técnica independiente esté registrada o su indisponibilidad esté explícitamente documentada;
5. exista un plan incremental con límites de alcance y rollback.

Hasta entonces, solo especificación, auditoría y revisión documental.

## Revisión de dependencias de publicación y corpus

P0 debe cerrar el pipeline de publicación agregado descrito en `BIM_TRANSACTION_DERIVATION_CONTRACT.md`, no solo los campos del ChangeSet. P2 debe convertir la matriz `BIM_GEOMETRY_ACCEPTANCE_MATRIX.md` en fixtures con niveles de evidencia G0.5. El perfil centrado en eje y los límites de espacio simples son contratos ya ratificados en BIM-0/D11; no deben reabrirse como decisiones pendientes.

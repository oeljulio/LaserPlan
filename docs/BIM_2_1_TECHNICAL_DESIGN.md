# BIM-2.1 — Herramientas de precisión del editor de planta

**Estado:** implementación en curso en `bim/2.1-precision-tools`; no integrada ni validada por CI todavía.

## 1. Objetivo

Añadir herramientas de captura y restricciones de dirección al editor BIM-2 sin reactivar el editor CAD heredado ni introducir una segunda geometría editable. Toda coordenada resuelta procede de `BimDocument`; los cambios confirmados siguen entrando por `BimWallEditorCommands` y `BimDocumentSession`.

## 2. Alcance

- Snap a nodos BIM, puntos medios de ejes, intersecciones geométricas de ejes, perpendicular, paralela y extensión.
- Orto horizontal/vertical (incrementos de 90°).
- Rastreo polar configurable en incrementos 15°, 30°, 45° y 90°.
- Snap a rejilla con tamaño inicial de 100 mm; la rejilla visible sigue siendo adaptativa al zoom.
- Tolerancia de captura expresada en píxeles de pantalla y convertida a mm mediante la escala vigente del viewport.
- Indicador visual del candidato capturado.
- Entrada opcional de longitud exacta en mm durante la creación de muros.
- Controles independientes para Snap, Orto, rejilla y Polar.

## 3. Fronteras e invariantes

- `BimSnapEngine` vive en `:geometry`, consulta nodos y muros de un `BimDocument` y no depende de Android, Compose, JTS ni `GeometryModel`.
- Candidatos y ajustes son estado temporal de interacción: no se persisten ni crean entidades.
- Los candidatos conservan los IDs BIM de origen. Solo un candidato de tipo nodo puede reutilizar un `BimNodeId`.
- Capturar una intersección interior no divide muros ni crea conectividad. Si el comando no es topológicamente válido, el núcleo BIM lo rechaza atómicamente. La división general de muros pertenece a una fase posterior.
- Prioridad determinista: nodo, intersección, punto medio, perpendicular, extensión/paralela; después alineación polar y rejilla. Dentro de prioridad: menor distancia y, en empate, IDs ordenados.
- Snap geométrico explícito prevalece sobre Orto/Polar; los fallbacks de alineación/rejilla sí se proyectan sobre la dirección restringida.
- Orto y Polar son mutuamente excluyentes en la interfaz. Orto fija 90°; Polar utiliza el paso seleccionado.
- La longitud dinámica modifica únicamente la previsualización y el punto enviado al comando. Si la longitud cambia el punto capturado, no se reutiliza el ID del nodo capturado.
- No se redondean coordenadas BIM ni se aplica tolerancia global a la geometría persistida.

## 4. Contrato de interacción

1. El viewport convierte el puntero de pantalla a XY en mm.
2. La tolerancia de pantalla se convierte a mm con `toleranceMm = tolerancePx / scaleForViewport`.
3. `BimSnapEngine` consulta candidatos del nivel activo.
4. `BimAngularConstraint` aplica Orto/Polar respetando la prioridad de las referencias explícitas.
5. La previsualización muestra el punto resultante y el marcador del candidato.
6. Al confirmar, el ViewModel crea un comando BIM; la sesión y el validador deciden si la operación es válida.
7. El Undo/Redo y el guardado permanecen bajo la sesión BIM-2 existente.

## 5. Rendimiento y determinismo

La primera implementación utiliza barrido determinista de nodos y muros del nivel activo; las intersecciones se buscan únicamente entre ejes próximos al puntero. No se añade índice espacial ni dependencia adicional sin evidencia de que el coste real lo requiera. Las pruebas deben cubrir empates, orden de inserción, segmentos finitos y límites de tolerancia.

## 6. Pruebas y aceptación

- Captura de nodo y conservación de identidad BIM.
- Punto medio, intersección de segmentos y rechazo de intersección de rectas infinitas.
- Perpendicular y paralela respecto del punto de referencia.
- Rejilla apagada/encendida y fallback correcto.
- Orto 90° y pasos polares configurables, incluidos empates angulares.
- Precedencia de Snap explícito frente a Orto/Polar.
- Longitud dinámica, coma decimal y valores inválidos sin mutación.
- Conversión px↔mm estable con zoom y pan.
- Previsualización sin incrementar la revisión; confirmación por comando; Undo/Redo y persistencia sin cambios de contrato.
- Compose/UI: toggles, marcador y campo numérico utilizables en dispositivo.
- GitHub Actions verde sobre el HEAD final de PR: `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`; inspección de informes y APK real.
- Actualización de `AGENTS.md`, `docs/PROJECT_STATUS.md`, `docs/PLAN_EDITOR_2D.md`, diseño y cierre BIM-2.1.

## 7. Fuera de alcance

Offset, recortar, extender como operaciones de edición, chaflán, empalme, cotas asociativas completas, edición de primitivas, topología general L/T/cruz/oblicua, secciones/alzados, sólidos 3D y renderer. Estas capacidades se planifican para BIM-2.2, BIM-3 y BIM-4 según corresponda.

## 8. Referencias de investigación

- Autodesk, *Object Snap Tab*: catálogo y comportamiento de capturas a extremos, puntos medios, centros, intersecciones y perpendicularidad: https://help.autodesk.com/view/ACD/2027/ENU/?caas=caas%2Fdocumentation%2FCIV3D%2F2014%2FENU%2FfilesACD%2FGUID-50383F73-4F23-4F70-B4FC-52D5748D80AF-htm.html
- Autodesk, *Object Snap Tracking*: adquisición de puntos de referencia y trayectorias de alineación para localizar puntos sin entidades coincidentes: https://help.autodesk.com/cloudhelp/2025/ENU/AutoCAD-DidYouKnow/files/GUID-6FB309A8-2696-4383-8277-950E9E2756A8.htm
- LocationTech JTS 1.20.0, *STRtree*: referencia para evaluar un índice espacial 2D si futuras mediciones demuestran que el barrido lineal no alcanza el presupuesto de interacción. No se integra ni se usa en esta fase: https://locationtech.github.io/jts/javadoc/org/locationtech/jts/index/strtree/STRtree.html

Estas referencias documentan convenciones y opciones técnicas; no implican compatibilidad con AutoCAD ni incorporación de código de terceros.

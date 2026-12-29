# BIM-2 — Cierre de implementación

> **Histórico (archivado el 2026-12-29).** No describe el estado actual; ver `docs/README.md`.

**Fecha:** 2026-12-23  
**Estado:** implementación integrada y CI de PR satisfactoria; aceptación física pendiente.

## Integración

- PR #5: https://github.com/oeljulio/LaserPlan/pull/5
- Rama: `bim/2-document-session-editor`
- HEAD final validado por CI: `fe39cc4ecb3857f12649e434a655d97c26f921ea`
- Squash en `main`: `3a252855421948c1627443d351e862b044913016`
- PR fusionada: 2026-12-23.

## Verificación CI

- GitHub Actions run `51353472762`: **SUCCESS** sobre el HEAD final de PR #5.
- Tareas ejecutadas: `:geometry:test`, `:app:testDebugUnitTest`,
  `:app:lintDebug` y `:app:assembleDebug`.
- Informes de geometría: artefacto `17670449534`; 59 suites, 536 pruebas,
  0 fallos, 0 errores y 0 omitidas.
- Las pruebas unitarias Android, lint y assembleDebug finalizaron correctamente
  en la misma ejecución. El artefacto de informes publicado por el workflow
  contiene los resultados de `:geometry:test`; no se infiere un recuento
  Android que el artefacto no publica.
- APK Debug: artefacto `17671692406`, ZIP 14.419.299 bytes,
  SHA-256 `9c0aac710bbf0eda61942d068450a9dad412d49eceb1af516f620f5500cc0fad`.
  APK extraída: 15.165.540 bytes, SHA-256
  `7e40f6aee7d72206addd279e93d50baf4d674add09582ae4f709b9dc843fbd14`.
- La ejecución de push post-merge `51356381489` terminó **SUCCESS** sobre el
  commit de integración `3a252855421948c1627443d351e862b044913016`.

## Resultado técnico

- `MainActivity` abre la ruta del editor BIM y crea una única sesión documental.
- `BimDocument` permanece como única fuente editable y persistente.
- La planta se deriva mediante `BimPlanProjector`; la caché LRU separa
  documento, revisión, nivel y versión de algoritmo.
- `BimDocumentSession` posee historial, comandos, Undo/Redo y el escritor FIFO.
- El editor permite crear muros, seleccionarlos, editar longitud/espesor/altura,
  previsualizar el eje, encuadrar, desplazar y aplicar zoom.
- Las mutaciones se envían al núcleo mediante comandos transaccionales.
  Los límites topológicos no soportados se rechazan sin modificar parcialmente
  el documento.
- Persistencia offline mediante `BimNativeFileStore`, sin un segundo modelo
  geométrico editable ni sincronización con el editor heredado.
- No se añadieron módulos, dependencias ni cambios de Gradle.

## Límites y aceptación pendiente

BIM-2 no incorpora todavía edición completa de huecos/espacios, cotas
asociativas, edición de primitivas gráficas, operaciones topológicas generales,
secciones/alzados, sólidos constructivos 3D, componentes paramétricos, BLE,
importación legacy ni gestión multiproyecto. No se atribuyen a esta fase:
BIM-3 (kernel constructivo), BIM-4 (renderer 3D) ni aceptación de producto.

**Aceptación física parcial:** el usuario instaló el APK BIM-2 y confirmó que
la aplicación está funcionando correctamente en términos generales. Queda
pendiente la revisión visual y la lista completa de operaciones de aceptación
(Undo/Redo, persistencia tras reinicio y demás casos); CI/Robolectric no sustituye
esa comprobación.

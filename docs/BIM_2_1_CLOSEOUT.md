# BIM-2.1 — Cierre de implementación

**Estado:** implementación completa y validada por CI en PR #6. Código HEAD
`b59cea8c2bd697370efd9a4781d4d80ea3a78631`. PR pendiente de integración en
`main`; aceptación física pendiente.

## Alcance entregado

Herramientas de precisión 2D sobre la única fuente de verdad `BimDocument`:
Snap a nodos BIM y primitivas gráficas (extremos, vértices, puntos medios,
centros, cuadrantes y puntos de referencia), intersecciones en planta,
perpendicular, paralela y extensión; Orto 90°; Polar 15°/30°/45°/90°;
ajuste a rejilla adaptativa; marcador visual y entrada opcional de longitud
exacta en mm.

El motor es Kotlin/JVM en `:geometry`; consulta el documento, no crea un
modelo geométrico paralelo, no persiste candidatos y no modifica topología.
Las intersecciones en planta no implican unión 3D ni división de muros.
Las mutaciones siguen bajo comandos BIM y validación transaccional.

## Integración

- PR #6: https://github.com/oeljulio/LaserPlan/pull/6
- Rama: `bim/2.1-precision-tools`
- Código HEAD validado: `b59cea8c2bd697370efd9a4781d4d80ea3a78631`
- Pendiente: merge de PR #6 y verificación de CI post-merge sobre el commit
  integrado.

## Verificación CI

- GitHub Actions PR run: `51379201204` — **SUCCESS** sobre el código HEAD.
- Tareas completadas: `:geometry:test`, `:app:testDebugUnitTest`,
  `:app:lintDebug`, `:app:assembleDebug`.
- Informes JUnit de geometría: 60 suites, 551 pruebas, 0 fallos, 0 errores,
  0 omitidas. `BimSnapEngineTest`: 15 pruebas, todas correctas.
- La tarea `:app:testDebugUnitTest` terminó SUCCESS; el workflow no publica
  sus XML en el artefacto de informes de geometría, por lo que no se atribuye
  un recuento no verificado de pruebas Android.

## Artefactos verificados

- APK Debug, artefacto `LaserPlan-debug` ID `17682581688`, ZIP 14.439.698
  bytes, SHA-256 ZIP:
  `07f11ee71cc4b36facb9f12e99e65dde870e999dff0c2ad494bf67654a50e1d7`.
- APK extraída: 15.181.924 bytes, SHA-256:
  `ff020072c52701931861a2d1b204382af38b4815d4c580f9a81ce4119f359612`.
- Informes de geometría, artefacto ID `17680779235`, ZIP 210.333 bytes,
  SHA-256:
  `5365e996e1746b17d1fd59d73afbf32ac8e70264bdbac398266a3990467d478b`.

## Aceptación física

Pendiente: instalar esta APK en un dispositivo Android real y comprobar
visualmente el marcador Snap, captura de primitivas, Orto/Polar, rejilla,
longitud dinámica, persistencia y Undo/Redo. El usuario ya confirmó que la
APK BIM-2 base funciona en su dispositivo; eso no sustituye la aceptación
física de esta nueva versión.

## Límites

No implementa operaciones topológicas generales, cotas asociativas,
Offset/Trim/Extend como operaciones de edición, chaflán, empalme, secciones,
alzado, sólidos 3D ni renderer. No modifica la fuente de verdad, el formato
nativo, los contratos de persistencia ni introduce módulos/dependencias.

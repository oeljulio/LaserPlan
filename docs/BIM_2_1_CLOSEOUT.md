# BIM-2.1 — Cierre de implementación

**Estado:** en curso. No declarar cerrada hasta que el código esté integrado, CI verde y los criterios de aceptación documentados.

## Alcance

Herramientas de precisión 2D sobre la única fuente de verdad `BimDocument`: Snap geométrico, Orto, rastreo polar, ajuste a rejilla, marcador de captura y entrada numérica de longitud.

## Integración

Pendiente: PR, HEAD final, commit de merge y CI post-merge.

## Verificación

Pendiente: informes JUnit, lint, assembleDebug, artefactos y SHA-256 de APK verificados desde GitHub Actions.

## Aceptación física

Pendiente: instalación en Android real y comprobación de captura visual, restricciones, entrada de longitud, persistencia, Undo/Redo y ausencia de cambios geométricos inesperados.

## Límites

No implementa operaciones topológicas generales, cotas asociativas, Offset/Trim/Extend, sólidos 3D ni renderer. No modifica la fuente de verdad, el formato nativo, los contratos de persistencia ni introduce módulos/dependencias.

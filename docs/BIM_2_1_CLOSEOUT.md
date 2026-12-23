# BIM-2.1 — Cierre de implementación

**Estado:** en curso. PR #6 abierta (`https://github.com/oeljulio/LaserPlan/pull/6`), HEAD actual `67fb2996a74f44a8d6749476928b2c3b12f07181`. No declarar cerrada hasta CI verde, integración y aceptación física.

## Alcance

Herramientas de precisión 2D sobre la única fuente de verdad `BimDocument`: Snap geométrico, Orto, rastreo polar, ajuste a rejilla, marcador de captura y entrada numérica de longitud.

## Integración

PR #6 abierta. La primera CI de PR (`51376927944`) está en curso sobre el HEAD anterior `bc357aa4407c97b4d3d2add401442a3747fb7022`; los cambios posteriores de ajuste de rejilla/intersección (`67fb299`) todavía requieren una ejecución sobre el HEAD actualizado.

## Verificación

Pendiente: informes JUnit, lint, assembleDebug, artefactos y SHA-256 de APK verificados desde GitHub Actions.

## Aceptación física

Pendiente: instalación en Android real y comprobación de captura visual, restricciones, entrada de longitud, persistencia, Undo/Redo y ausencia de cambios geométricos inesperados.

## Límites

No implementa operaciones topológicas generales, cotas asociativas, Offset/Trim/Extend, sólidos 3D ni renderer. No modifica la fuente de verdad, el formato nativo, los contratos de persistencia ni introduce módulos/dependencias.

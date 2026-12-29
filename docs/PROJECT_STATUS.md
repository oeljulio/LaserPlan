# LaserPlan — Estado del proyecto

Actualizado: 2026-12-29. Solo el estado vigente; el historial está en
`history/PROJECT_STATUS_hasta_2026-12-29.md`. Los pendientes, en el documento
`pendientes-priorizados.md` del proyecto de claude.ai.

## Ramas

`main` (`4502501`) incluye `bim/laminas` desde el 2026-12-29, unida a petición del usuario.
CI #564 `52631677134` correcta sobre ese commit, APK Debug (artefacto `18192212078`) con la
firma habitual. Probado en móvil hasta `5bdf9ab`; **las láminas, sin probar**.

El push a `main` ya lanza la CI: no lanzarla además a mano.

## Qué hace la app

- Proyectos: crear, abrir, papelera, exportar e importar.
- Replanteo: ejes y plantas, también bajo rasante.
- Estructura: cimentación y zapatas, pilares, vigas, zunchos y datos estructurales sin cálculo.
- Arquitectura: muros por tipos y capas, puertas, ventanas y pasos, recintos.
- Forjados, cubiertas planas e inclinadas, petos, barandillas, escaleras y huecos.
- Planta cortada del 3D, vista 3D (Filament), ocultar por elemento o categoría.
- Cotas, textos y áreas; plano de planta y PDF a escala.
- Láminas A4–A1 con cajetín, vistas de trabajo por recuadro, escala y detalle
  por vista, cotas y notas propias, norte, escala gráfica y cuadros de carpintería y pilares.

## Límites conocidos de láminas

- El ↶ ↷ de la lámina solo recuerda mientras no se sale de la pantalla.
- Los textos anteriores a la CI #563 toman la escala que haya al abrir el proyecto.
- En un recuadro, una cota por la izquierda o por arriba desplaza el dibujo en la lámina.
- El cuadro de pilares queda ligado a la planta más baja.
- La pantalla «Plano» recorta las cotas fuera de la zona.
- Sin prueba de pantalla: acotar, ocultar, duplicar, cuadros, aviso del PDF y doble toque.

## Formatos

Ver `FORMATOS.md`.

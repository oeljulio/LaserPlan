# LaserPlan — Estado del proyecto

Actualizado: 2026-12-30. Solo el estado vigente; el historial está en
`history/PROJECT_STATUS_hasta_2026-12-29.md`. Los pendientes, en el documento
`pendientes-priorizados.md` del proyecto de claude.ai.

## Ramas

`main` (`03e4243`) incluye `bim/cotas-snap` desde el 2026-12-30, unida a petición del usuario.
CI #572 `52761672184` correcta sobre ese commit, APK Debug (artefacto `18246125979`) con la
firma habitual. El usuario probó las cotas en el móvil con la CI #571 y las da por buenas.
**Las vistas sobre la planta, sin probar.**

El push a `main` ya lanza la CI: no lanzarla además a mano.

## Cotas

- Se enganchan a puntos (muros, huecos, pilares, escaleras, contornos, cruces de ejes) y a
  líneas (cara o eje de muro, eje de replanteo, borde). A una línea miden a escuadra; entre
  dos paralelas, su separación.
- Se ve la cota completa al apuntar; la primera de cada cadena se coloca con un tercer toque.
- Al cambiar el número se mueve el extremo de menor rango (ejes nunca; luego pilares, muros y,
  por último, puertas, ventanas, escaleras, huecos y contornos); la flecha elige el otro.
- Formato 25 solo si hay una cota del tipo nuevo; una APK anterior no abre ese archivo.
- Límites: no se enganchan vigas ni zapatas; la anchura de una escalera se cambia en su ficha.

## Qué hace la app

- Proyectos: crear, abrir, papelera, exportar e importar.
- Replanteo: ejes y plantas, también bajo rasante.
- Estructura: cimentación y zapatas, pilares, vigas, zunchos y datos estructurales sin cálculo.
- Arquitectura: muros por tipos y capas, puertas, ventanas y pasos, recintos.
- Forjados, cubiertas planas e inclinadas, petos, barandillas, escaleras y huecos.
- Planta cortada del 3D, vista 3D (Filament), ocultar por elemento o categoría.
- Cotas, textos y áreas; plano de planta y PDF a escala.
- Lista de vistas; cada vista se edita sobre la planta real, con su recuadro ajustable,
  su escala, sus ocultos y sus cotas y notas.
- Láminas A4–A1 con cajetín, norte, escala gráfica y cuadros de carpintería y pilares.

## Límites conocidos de láminas

- El ↶ ↷ de la lámina solo recuerda mientras no se sale de la pantalla.
- Los textos anteriores a la CI #563 toman la escala que haya al abrir el proyecto.
- En un recuadro, una cota por la izquierda o por arriba desplaza el dibujo en la lámina.
- El cuadro de pilares queda ligado a la planta más baja.
- La pantalla «Plano» recorta las cotas fuera de la zona.
- Sin prueba de pantalla: acotar, ocultar, cuadros, aviso del PDF y doble toque.
- Las vistas de Estructura y Cimentación se editan viendo la planta completa.
- El giro y el detalle de muros de una vista solo se ven en la lámina; cubiertas y cuadros
  no se abren.

## Formatos

Ver `FORMATOS.md`.

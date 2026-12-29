# LaserPlan — Estado del proyecto

Actualizado: 2026-12-29. Solo el estado vigente; el historial está en
`history/PROJECT_STATUS_hasta_2026-12-29.md`. Los pendientes, en el documento
`pendientes-priorizados.md` del proyecto de claude.ai.

## Ramas

| Rama | Contenido | Verificación |
|---|---|---|
| `main` (`5bdf9ab`) | Modelado, 3D, planta, plano PDF, ocultar elementos | Probado en móvil |
| `bim/laminas` | Láminas, vistas de trabajo, cuadros, esta documentación | CI #563 `52628075184` correcta sobre `ad5ffed`, APK Debug con la firma habitual. **Sin probar en móvil y sin unir** |

## Qué hace la app

- Proyectos: crear, abrir, papelera, exportar e importar.
- Replanteo: ejes y plantas, también bajo rasante.
- Estructura: cimentación y zapatas, pilares, vigas, zunchos y datos estructurales sin cálculo.
- Arquitectura: muros por tipos y capas, puertas, ventanas y pasos, recintos.
- Forjados, cubiertas planas e inclinadas, petos, barandillas, escaleras y huecos.
- Planta cortada del 3D, vista 3D (Filament), ocultar por elemento o categoría.
- Cotas, textos y áreas; plano de planta y PDF a escala.
- En `bim/laminas`: láminas A4–A1 con cajetín, vistas de trabajo por recuadro, escala y detalle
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

# Formatos de archivo

Fuente de verdad: el código (`BimNativeCodec` para el edificio). Esta tabla se actualiza en el
mismo cambio que añada una versión.

## Edificio: `laserplan-bim`

JSON determinista con SHA-256. Se escribe la versión más baja que admite el contenido (mínimo
2) y se leen de la 1 a la 43. Guardado atómico con copia de seguridad. No se acepta el formato
anterior a BIM (`laserplan-plan`).

| Versión | Se usa cuando hay |
|---|---|
| 1 | Primera versión (solo lectura) |
| 2 | Base que se escribe |
| 3 | Muros de varios tramos y encuentros elegidos |
| 4 | Tipos de muro |
| 5 | Materiales, capas y muros volteados |
| 6 | Propiedades físicas |
| 7 | Bisagra o lado de apertura cambiados |
| 8 | Tipos de puerta y ventana |
| 9 | Prestaciones de carpinterías, accesibilidad y evacuación |
| 10 | Recintos |
| 11 | Líneas divisorias |
| 12 | Cotas permanentes |
| 13 | Forjados |
| 14 | Tipos de forjado con capas |
| 15 | Pilares, cubiertas, escaleras y huecos de forjado |
| 16 | Muros y pilares de altura fija |
| 17 | Hueco de escalera por altura libre o a medida |
| 18 | Remates unidos a un nivel |
| 19 | Escaleras unidas a un nivel o según norma |
| 20 | Ejes de replanteo |
| 21 | Contorno propio de forjados y cubiertas |
| 22 | Zunchos |
| 23 | Cimentación de planta y petos |
| 24 | Tipos de zapata, datos estructurales, azotea y umbrales |
| 25 | Cotas sujetas a pilares, escaleras, huecos, contornos o ejes (`index` en el punto) |
| 26 | Muros que arrancan de la estructura del forjado (`onStructure`) |
| 27 | Emplazamiento (`site`): municipio, referencia, latitud, longitud, altitud del 0,00, norte, coordenadas UTM del origen, parcela y puntos del terreno |
| 28 | Cimentación detallada (`footingTopMm`, `automaticBeams`, `pads`, `ties`) y vigas inclinadas (`startTopMm`, `endTopMm`). Solo se escribe si se usa alguno |
| 29 | Meseta de arranque en escaleras (`startLandingMm`) |
| 30 | Desvío lateral de vigas (`offsetMm`) |
| 31 | Pluviales (`drainage`): sumidero, canalón y bajante |
| 32 | Hormigón de limpieza y zapatas corridas (`blindingMm`, `strips`) |
| 33 | Cerrajería (`railing`, `gate`); solo si hay alguna |
| 34 | Forjado sanitario (`sanitary` en `foundation`, con sus rejillas). En `main` (`a549917`) |
| 35 | Contraventanas y lamas en los tipos de hueco (`louvred`, `shutter*`), remates de peto (`parapetFinish`) y rebosadero (`OVERFLOW`); solo si se usa alguno. En `main` |
| 36 | Falsos techos (`ceiling`), alicatados (`tiling`) y canaleta (`CHANNEL`); solo si se usa alguno. En `main` |
| 37 | Tipos de pilar y viga (`sectionTypes` y `typeId` en la pieza); solo si hay alguno. En `main` |
| 38 | Tipos de escalera, barandilla y puerta de cerrajería (`partTypes` y `typeId` en la pieza); solo si hay alguno |
| 39 | Tipos de falso techo y alicatado; solo si hay alguno |
| 40 | Peto rematado con el enfoscado, sin albardilla; solo si se usa |
| 41 | Pendientes automáticas de cubiertas planas; solo si se activan |
| 42 | Etiquetas de puertas, ventanas, pilares y recintos; solo si hay alguna |
| 43 | Objetos paramétricos y sus definiciones; solo si hay alguno. En `bim/editor-objetos`, sin unir |

Si el archivo principal no se puede leer (dañado o de una versión más nueva), se abre la copia
anterior y, antes de guardar encima, el ilegible se conserva como `model.bim.ilegible-<id>`.

## Láminas: `laminas.json` (`laserplan-sheets`)

Vistas y láminas, aparte del edificio. Lee de la 1 a la 10 (8: opciones de vista; 9: detalle por vista; 10: alturas de corte propias); una APK anterior no lee una versión
mayor que la suya ni la sobrescribe. Un archivo ilegible se conserva.

| Versión | Añade |
|---|---|
| 1 | Láminas y vistas |
| 2 | Cotas, notas y detalle propios de cada vista |
| 3 | Vistas de cuadro (carpintería y pilares) |
| 4 | Escala con la que se escribió cada texto (`textScales`) |
| 5 | Secciones (línea de corte) y alzados; solo si hay alguno |
| 6 | Vistas de emplazamiento; solo si hay alguna |
| 7 | Vistas 3D (cámara, caja de recorte, terreno solo en la parcela y ocultos); solo si hay alguna |

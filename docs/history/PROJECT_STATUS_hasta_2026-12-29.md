# LaserPlan — Estado del proyecto

## Situación actual (2026-12-29)

- `main` (`5bdf9ab`): modelado, 3D, planta, plano PDF y ocultar elementos; probado en móvil.
- `bim/laminas`: láminas y vistas de impresión; CI #563 `52628075184` correcta sobre
  `ad5ffed`, APK Debug con la firma habitual, **sin probar en móvil y sin unir**.
- Corregido en #563: los textos guardan la escala con la que se escribieron (los antiguos, la
  que hubiera al abrir); ↶ ↷ en la lámina mientras se está en esa pantalla; cambiar una escala
  ya no modifica textos del modelo; aviso de vistas superpuestas o sobre el cajetín; el
  cajetín no corta textos. `laminas.json` versión 4 (lee 1 a 3; una APK anterior no la lee ni
  la sobrescribe).
- Pendiente de láminas: ver «Segunda auditoría» abajo, puntos quinto en adelante.
- Después: secciones con niveles y cotas de altura, alzados, cuadro de superficies e índice.
- Resto: copiar, simetría y desfase; armado, cuadro de vigas y cálculo; instalaciones
  (aplazadas); tabla de habitabilidad de Canarias; fórmula del módulo de elasticidad.
- Las secciones posteriores son el historial; lo último de `bim/tiempos-planta` y
  `bim/visibilidad` está anotado al final del documento.

## Auditoría y correcciones de láminas (2026-12-29, rama `bim/laminas`)

Aprobado por el usuario tras la primera auditoría. CI #561 `52624751720` SUCCESS sobre
`8bfeafd`, APK Debug con la firma habitual (artefacto `18187379274`).

Corregido:

- ↶ ↷ de la vista abierta deshacen solo lo hecho en ella (vista y sus cotas y notas).
- El nombre escrito al duplicar una vista se conserva; cada cota de la copia se corresponde
  con la original por identificador.
- Una copia del proyecto con `laminas.json` ilegible recupera el edificio; el archivo se
  conserva sin modificar y la pantalla avisa.
- Las notas propias de una vista mantienen su tamaño en papel al cambiar su escala.
- En un recuadro, las cotas y notas propias no se recortan.
- No se acota lo oculto y la cota de algo oculto se oculta con ello.
- Las cotas rotas se ven en rojo en la vista y se pueden borrar.
- Un área se ofrece en cada planta, para elegirla.
- El PDF avisa antes de guardar de vistas fuera del papel o que no se pueden dibujar.

Añadido: escala gráfica y norte bajo cada vista (el norte, si el cajetín lo tiene) y cuadros
de carpintería (por planta) y de pilares como vistas. Los cuadros ya no cortan textos.
`laminas.json` pasa a versión 3 y lee la 1 y la 2; la APK anterior no lee la 3 y no la
sobrescribe.

### Segunda auditoría (revisión de código; nada probado en móvil)

- Los textos escritos en la planta del modelo (no en una vista) siguen cambiando de tamaño en
  papel con la escala de la vista: no guardan la escala con la que se escribieron.
- Cambiar la escala desde la lámina modifica la altura de los textos propios en el modelo; la
  lámina no tiene deshacer y «Deshacer» del modelo revierte los textos pero no la escala.
- El aviso del PDF no detecta vistas superpuestas entre sí o con el cajetín.
- El cajetín corta los textos largos sin avisar (68 caracteres; 75 en «Plano»).
- En un recuadro, una cota añadida por la izquierda o por arriba desplaza el dibujo en la
  lámina.
- El cuadro de pilares queda ligado a la planta más baja: si se borra, hay que añadirlo otra vez.
- «Plano» (pantalla anterior) sigue recortando las cotas fuera de la zona.
- La vista abierta calcula proyección y puntos de cota en el hilo de la interfaz (sin medir).
- Sin prueba de pantalla: acotar, ocultar, duplicar, cuadros, aviso del PDF y doble toque.
- Falta: botón «Vistas» en planta y 3D; cambiar o fijar el valor de una cota; borrar vistas;
  cotas en cubiertas; mover muros desde la vista; deshacer en láminas; imprimir directo.

## Láminas, primera parte (2026-12-29, rama `bim/laminas`, sin unir a main; pendiente de prueba en móvil)

Aprobado por el usuario: vistas de trabajo y láminas como en Revit (etapa 1).

Hecho:

- Planos → «Láminas»: varias láminas (A4–A1, apaisadas o no), cajetín común y PDF con una
  página por lámina.
- «+ Vista»: planta de cada nivel, cubiertas, cimentación, estructura y las áreas dibujadas
  con Vista → Área (son el recuadro). Se arrastran con el dedo y se alinean entre sí.
- Escala, familias visibles, trama, etiquetas y nombre por vista. Una vista puede estar en
  varias láminas; al cambiarla se elige «Duplicar para esta lámina» o «Cambiar en todas».
- Se guardan en `laminas.json`, dentro del proyecto y de su copia. El formato del edificio
  no cambia. Un archivo ilegible no se sobrescribe.
- Los dibujos solo se rehacen si cambia la vista o el modelo.
- CI #554 `52612545499` SUCCESS sobre `56d17fa`, firma comprobada.

### Vista abierta desde la lámina (aprobado por el usuario, 2026-12-29)

- Doble toque (o «Abrir») sobre una vista: pantalla con el mismo dibujo que el papel. «Plano»
  y el modelado siguen con la proyección del modelo.
- En ella: ocultar un elemento o los iguales, visibilidad por categorías, cotas y notas propias
  (mover, cambiar, borrar), detalle bajo (muros macizos), medio (capas) y alto (capas y
  trama), etiquetas, escala y deshacer.
- El edificio no se mueve desde la vista: «Editar edificio» abre la planta del modelo.
- Cotas y notas propias viven en el modelo y `laminas.json` (versión 2; lee la 1) anota de qué
  vista son: la planta del modelo no las muestra. La app anterior sí las vería.
- Las cotas y notas que ya existían son de la planta: salen en las vistas de planta completa,
  no en las de recuadro. Una copia de vista recibe copias propias.
- Quitar una vista de una lámina no la borra: se puede volver a añadir.
- Cubiertas: solo visibilidad y escala, sin cotas ni notas.

Pendiente: prueba en móvil; cambiar el valor o fijar una cota desde la vista; botón «Vistas» en
planta y 3D; borrar vistas. La pantalla «Plano» anterior se mantiene.

## Apertura del 3D y planta sin rehacer (2026-12-29, rama `bim/apertura-3d`, unida a main a petición del usuario, que ve bien la app en el móvil)

Pedido y aprobado por el usuario: no recalcular ni recargar lo que no cambia.

- El motor 3D y sus piezas se conservan mientras dura el editor (`Bim3DHost`); al volver se
  cargan solo las piezas cambiadas. Se sueltan al salir del editor o si Android pide memoria
  con el 3D oculto.
- Una sola escena: «Ocultar cubiertas» la filtra, no la recalcula.
- Se guarda la última planta montada de cada nivel.
- Las uniones de muros las comparten la escena y la planta; los recintos se detectan una vez
  y fuera del hilo de la interfaz.
- «Ver tiempos del 3D» muestra la apertura (hasta el primer fotograma) y el último cálculo.
- Sin cambios en el modelo ni en el formato.

La CI no puede crear el motor 3D: recolocar su superficie, la pantalla partida y la
liberación por memoria no tienen prueba automática. No se han anotado tiempos en el móvil.
«Ocultar cubiertas» no llegaba a mostrarse en el 3D: sustituido después por ocultar por
elemento, tipo o categoría (`bim/visibilidad`), probado en móvil.

### Estudio de la optimización restante

- Referencias: recálculo incremental con corte temprano (Salsa, computación autoajustable),
  regeneración de Revit al confirmar cada transacción, documentación de `UiHelper` de Filament.
- No se ha hecho el recálculo por planta: en un edificio de dos plantas un cambio de muro
  afecta a la suya y a lo que depende de ella (pilares, vigas, forjados, cubierta), así que
  se ahorraría poco y una dependencia olvidada dejaría piezas sin actualizar. Antes hay que
  ver en el móvil cuánto cuesta un cambio y qué parte pesa más.
- Las aristas siguen siendo una sola pieza y se recargan en cada cambio.

En el móvil (2026-12-29, usuario): un cambio de muro se calcula en 191 ms. Abrir el 3D sigue
tardando ~2,6 s (muros 1101, preparación 921, cimientos 313): pendiente.

## Muros de capas: cálculo del 3D (2026-12-29, rama bim/3d-fluido, unida a main a petición del usuario)

El desglose en el móvil señaló a los muros (537 de 701 ms). La casa de medición no tenía
muros de capas; con ellos, CI reprodujo el caso. Se guardan las partes comunes de cada capa
y se amplía la memoria de resultados: el recálculo medio pasó de ~680 a ~150 ms en CI.
Sin medir en un móvil. El corte de muro bajo forjado se vio correcto en el móvil.

## Muro bajo forjado y desglose de tiempos (2026-12-28, rama bim/3d-fluido, unida a main a petición del usuario)

Aprobado por el usuario: un muro de altura escrita ya no invade el forjado ni la cubierta
plana que lo cubre; se corta por debajo y la ficha avisa. El modelo conserva la altura
escrita, que vuelve a valer si sube la cota de la planta. Sin cubierta ni forjado encima
respeta la altura. El rótulo de tiempos del 3D muestra las cuatro partes que más pesan.
Límite: la regla mira el punto medio del muro; longitudes, masa y mediciones que usen la
altura escrita no descuentan el corte.

## Cálculo del 3D, segunda mejora (2026-12-28, rama bim/3d-fluido, unida a main a petición del usuario)

Commit 74c812f, CI #521 correcto, firma fija. Además de las restas, se reutilizan las
triangulaciones y las uniones de contornos (`GeometryMemo`). En la casa de medición de CI,
el recálculo tras cambiar la altura de un muro promedió ~50 ms (antes ~100 ms). Sin medir
en un móvil.

## 3D por piezas (2026-12-28, rama bim/3d-rapido, unida a main a petición del usuario)

`bim/replanteo` se unió a `main` (aac6959, CI #511 correcto, firma fija). Esa unión no
cuenta como aceptación en dispositivo de lo que incluye.

En `bim/3d-rapido` (c681f7f, CI #512 correcto, firma fija):

- El motor dibuja una pieza por elemento (más una de aristas) y solo vuelve a cargar las
  que cambian; seleccionar recarga las afectadas. El origen del dibujo es fijo.
- Menú ⋮ → «Ver tiempos del 3D»: cálculo de la escena, carga en el motor y piezas.

Cálculo de la escena (commit 9b33f31, CI #517 correcto, firma fija): cada resta de
volúmenes descarta los cortes cuya caja no alcanza la pieza y reutiliza las ya hechas. En
la casa de medición de CI (3 plantas), recalcular tras un cambio pasó de ~1100 ms a
~100 ms. En el móvil no está medido; antes del cambio el usuario vio 2515 ms.

Límites: sin medidas del cambio en un móvil; abrir el 3D sigue cargando todas las piezas;
las aristas se recargan enteras con cada cambio de forma; el cálculo y la carga siguen en
el hilo de la interfaz en planos pequeños.

En el móvil (2026-12-28, «Vivienda Tipo»): el cálculo marca 500-600 ms (antes 2515 ms).

Pendiente, detectado por el usuario en el móvil: al escribir una altura de muro mayor que la
libre (2500 → 3000), el muro invade el forjado y la planta superior, sin aviso, y en 3D se
ve a manchas. Regla propuesta, sin implementar: el forjado corta el muro y se avisa de que
para una planta más alta hay que cambiar la cota del nivel.

## Editor y manejo (2026-12-28, rama bim/replanteo, pendiente de aceptación en el móvil)

Última compilación de código: GitHub Actions #510, commit 9449c87, APK Debug con la firma fija.

- #493 (planta derivada solo del 3D y limpieza): aceptada por el usuario.
- El editor se dividió por herramientas (ficheros `BimEditor*.kt`), sin cambiar su comportamiento.
- Todas las herramientas de dibujo usan el mismo gesto: apuntar, ver la vista previa y la lupa,
  y crear al soltar; dos dedos mueven el plano.
- Guía del paso siguiente y barra de acciones al seleccionar (Propiedades, Girar, Borrar).
- Tiradores en muros y cotas editables a la cara de muro en pilares, escaleras y huecos.
- Vista de planta y 3D a la vez; en 3D lo seleccionado se arrastra sobre el suelo de su planta.

Limitaciones: no se ha probado en un móvil; los gestos nuevos (tiradores, pantalla partida y
arrastre en 3D) no tienen prueba automática de pantalla; en 3D no se arrastra mirando el suelo
de canto ni las cubiertas y forjados.

## Velocidad de la planta (2026-12-28, rama bim/replanteo, pendiente de aceptación)

- El usuario aceptó la APK #493 y pidió acelerar las vistas 2D.
- La escena 3D se conserva por documento, los encuentros y contornos de muros
  por planta, y las piezas sin cambios no se vuelven a recortar (en paralelo).
- La hoja del plano se calcula fuera del hilo de la interfaz.
- Medido en la JVM de GitHub Actions (no en Android) con 120 muros en 3 plantas:
  rehacer la escena en caliente pasó de unos 103 ms a 37 ms.

## Limpieza de código y planta sin duplicados (2026-12-28, rama bim/replanteo, pendiente de aceptación)

- La planta de trabajo ya no tiene respaldo calculado aparte: capas, cimentación,
  huecos y puertas salen de la escena 3D. Las capas de muro son piezas reales en
  el 3D. El PDF conserva su método propio.
- Eliminado el kernel de sólidos BIM-3 (sólidos, topología, contactos,
  autointersecciones y derivación `wall-solids`), que la app no consumía, con sus
  pruebas. Las filas SOL-001…007 de la matriz pasan a NO APLICA y el corpus
  restante comprueba volúmenes con la partición del kernel de muros.
- Eliminadas tres excepciones de persistencia y dos miembros sin ningún uso.

## Planta de trabajo desde el 3D (2026-12-28, rama bim/replanteo, pendiente de aceptación)

- La planta corta y proyecta la escena 3D (`BimPlanViewBuilder`): sección de muros sin rayas en los encuentros, proyección bajo el corte y rayas por encima. El símbolo de puerta o ventana solo se muestra al seleccionarla.
- El plano PDF no cambia (salvo el contorno de porches y balcones): conserva los símbolos.
- Corregidos: forjado sin muros visible y seleccionable, forjado en L, y «Duplicar» copia las vigas.
- Pendiente: que el plano PDF use el mismo corte; alzados y secciones.

## Contorno libre y planos de cimentación y estructura (2026-12-28, unido a main; aceptación en dispositivo pendiente)

- Forjado o cubierta «Sin muros (2 esquinas)»: rectángulo orientado con el muro más largo, con enganche; se recorta para no solapar lo que hay. La forma se retoca después con la edición de contorno.
- Plano: Arquitectura, Cimentación o Estructura. «Cuadro» añade el de pilares. La elección no se guarda con las vistas.
- Pendiente: cuadro de vigas y armado, voladizos sin cálculo.

## Barandilla desde el peto y vigas (2026-12-28, rama bim/replanteo, pendiente de aceptación)

- La barandilla se escribe sobre el peto; el modelo sigue guardando la altura total desde el pavimento.
- Cubierta «Solo mantenimiento»: no pide barrera. Aviso de peto escalable (300–500 mm).
- Vigas rectas de dos toques, sin cálculo: rematan bajo la capa resistente, pasan continuas sobre pilares; forjados, cubiertas planas, muros y cerramientos les ceden el volumen. A rayas en planta; no salen en el PDF.
- Pendiente: forjados sin muros, planos de cimentación y estructura, armado, cálculo, vigas inclinadas.

## Uniones, zapatas, azotea, datos de cálculo y revisión (2026-12-28, rama bim/replanteo, pendiente de aceptación)

- La capa resistente del forjado o cubierta plana pasa continua; el pilar inferior llega a su cara inferior y las demás capas se abren alrededor del pilar superior.
- Tipos de zapata (Z1 general, Z2…) con medidas escritas, asignables por pilar; zapatas y riostras se seleccionan en planta. Cuadro de pilares (no sale en el PDF).
- Cubierta plana: remonte de impermeabilización, barandilla y peldaño exterior bajo puertas con umbral. El peldaño interior no se modela.
- Datos de cálculo por planta (hormigón, acero, exposición, recubrimiento, sobrecarga, terreno). Sin cálculo. La fórmula del módulo de elasticidad está sin contrastar con el Código Estructural.
- Revisión de obra con salto al problema. Formato nativo 24 solo si se usa algo de lo anterior.
- Pendiente: vigas, combinadas, armado, cuadro de pilares en plano, módulo de cálculo.

## Fase de obra: cimentación, unión del casetón, dinteles, petos y ejes (2026-12-28, rama bim/replanteo)

- Cimentación bajo la planta más baja (zapata por pilar, riostras, encachado y solera). Es un predimensionado declarado, sin cálculo geotécnico ni estructural.
- La cubierta continúa bajo el casetón; los muros inferiores rematan bajo ella y los del casetón arrancan encima. El cerramiento pasa continuo sobre los pilares.
- Dinteles automáticos (200 mm de canto y de apoyo) en muros de bloque; petos en cubierta plana.
- Ejes editables en el plano: mover, añadir, borrar y, opcionalmente, arrastrar muros y pilares.
- Formato nativo 23 (cimentación y petos).
- El pilar sin otro encima remata en la cara superior de la capa resistente del forjado o cubierta (sin tipo, en su cara inferior). El hormigón de pendientes no cuenta como resistente.
- Las piezas de cimentación se pueden tocar en 3D; las medidas siguen siendo comunes a todas. En planta aún no se seleccionan.
- Pendiente: escalón de la puerta a la azotea, impermeabilización, barandillas, armado de zapatas, cimentación en la vista de plano imprimible.
- Aceptación en dispositivo: pendiente del usuario.

## Recorrido de obra, paso 1: replanteo (2026-12-27, pendiente de aceptación)

- Ejes de replanteo por separaciones, con origen y giro; se ven en todas las plantas y en el plano PDF. Muros, pilares y objetos se enganchan a ellos. Los muros no quedan ligados: mover los ejes no los mueve.
- Nivel nuevo por debajo (Sótano N).
- Barra por fases de obra: Replanteo, Estructura, Albañilería, Carpintería, Anotar, Vista.
- Formato 20 solo en planos con ejes.
- Contorno editable de forjados y cubiertas (Forjado o Cubierta y tocar el existente): arrastrar bordes y esquinas, distancia escrita, añadir y quitar esquinas, volver a los muros. Formato 21 solo si hay contorno propio. Los huecos (escalera y manuales) se ven y se retocan al editar el forjado; el de escalera se guarda en ella, se mueve con ella y avisa si es menor que la norma. Pendiente: pendiente por borde.
- Enganche del contorno a caras y ejes de muro (planta e inferior), pilares, escaleras, ejes y otros contornos, con guía y nombre.
- Cerramientos (zuncho de coronación): propiedad del muro, dentro de su altura, ancho del muro completo; armado declarado sin cálculo. Formato 22 solo si hay cerramientos. Pendiente: dinteles.
- Escalera con losa inclinada de 150 mm editable (predimensionado, sin cálculo); meseta maciza. Huecos propios en cubierta (+ Hueco / Quitar hueco), también en forjado desde su edición.
- Selector de planta fijo sobre el plano.
- Escalera por recuadro: al tocar entre muros o ejes se encaja y se cambia con Recta/L/U, Girar, uso y «Repetir arriba». Sin recuadro se coloca libre.
- Asistente de ejes con dibujo en vivo, un campo por tramo y aviso «Empieza como en obra» en proyectos vacíos.

## Escaleras entre niveles, paso 2 (2026-12-27, pendiente de aceptación)

- La escalera sale de un nivel y llega a otro (o desnivel fijo) y se ajusta al mover niveles.
- Peldaños según CTE DB SUA 1 (uso general o restringido) o a mano; aviso si un tramo general salva más de 3,20 m.
- Abre también los forjados intermedios. Las escaleras anteriores no cambian al abrir.
- Formato 19. Pendiente: anclaje a caras de objetos.

## Propiedades al segundo toque (2026-12-27, pendiente de aceptación)

- Lo anterior (inicio, arrastre, hueco de escalera y niveles paso 1) está aceptado en el móvil y unido a `main`.
- En planta, el primer toque en puerta, ventana, pilar, escalera o hueco solo lo selecciona; el segundo abre sus propiedades.

## Muros y pilares unidos a niveles, paso 1 (2026-12-27, pendiente de aceptación)

- Remate: automático (como antes), altura fija o «Hasta <nivel>» con desfase. Al mover el nivel o la base se recalcula la altura.
- El diálogo de planta lista todos los niveles y permite cambiar la cota de cualquiera.
- Sin desfase, el muro para bajo el forjado del nivel. Borrar un nivel conserva la altura de lo unido.
- Formato 18 solo en planos con remates unidos; no hay migración de geometría.
- Pendiente: escaleras entre niveles y anclaje a caras.

## Hueco de escalera según altura libre (2026-12-27, pendiente de aceptación)

- El hueco abarca los peldaños que no dejan la altura libre (2200 mm por defecto, editable) bajo lo que hay encima.
- Puede fijarse a medida (largo y ancho); avisa si queda menor que el de la norma.
- Formato 17 solo en planos que cambian esos valores; los anteriores usan el cálculo según norma al abrirse,
  por lo que su hueco puede quedar algo más corto que antes.

## Arrastrar y girar objetos en planta (2026-12-27, pendiente de aceptación)

- Pilares, escaleras, huecos de forjado, puertas y ventanas se arrastran con un dedo.
- Junto a un muro el objeto se orienta y se apoya en su cara; si no, se alinea con otros objetos.
- Un tirador y el botón «Girar 90°» giran el objeto. El ajuste se desactiva con el snap.
- Sustituye al botón «Mover». Solo en planta; las cubiertas no se mueven.

## Estado vigente — 2026-12-26

- **Etapa 5, entregas 2 a 4 (integradas en `main`). Aceptadas por el usuario en
  dispositivo** (2026-12-26). APK acumulativa: `LaserPlan-debug` ID `17909796460`, CI #413
  `51941417297` SUCCESS sobre `25f71a0`.
  - `bim/barra-categorias` (#408, `30de6bd`): barra por categorías, esquina en L
    (±10°, activada por defecto) y muros encadenados.
  - `bim/cotas-al-tocar` (#410, `02921a9`): cotas al tocar muro o hueco, por cara
    interior, exterior o eje, editables.
  - `bim/herramienta-cotas` (#411, `0f2da61`): cotas permanentes asociativas,
    editables, con candado. Formato nativo v12.
  - `bim/vistas-de-impresion` (#413, `25f71a0`): vistas de impresión con zona,
    familias, elementos ocultos, papel y escala. Se guardan en las preferencias
    de la app, no en el archivo del proyecto.
  - Zona de impresión girable (a un muro o por ángulo): CI #414 `51954532265`
    SUCCESS sobre `e1e2979`, APK ID `17914822466`. Es la APK vigente.
  - Áreas de impresión sobre el plano de dibujo (Vista → Área): dibujar, mover,
    estirar, girar y nombrar. CI #415 `51956976136` SUCCESS sobre `db4c748`,
    APK ID `17915617299`. Es la APK vigente.
  - Sin hacer: editor de estilos, cotas exteriores automáticas, cotas a cara del
    núcleo.
- **Vista 3D (BIM-4, primera entrega), en `bim/vista-3d`, sin integrar;
  pendiente de aceptación en dispositivo.** Botón 3D/2D, giro, desplazamiento,
  zoom, toque para ver y cambiar propiedades. Filament 1.82.0 (aprobado, D8)
  tras `SpatialRenderer`. CI #421 `51967077543` SUCCESS sobre `c0f16fd`. La APK
  pasa de 15,4 a 27,5 MB. Sin comprobar: páginas de 16 KB y release con R8.
  Corrección tras la primera prueba: giro sobre el punto tocado, zoom anclado a
  los dedos y selección con margen. CI #423 `51974837178` SUCCESS sobre
  `c130828`; pendiente de aceptación.
- **Etapa 5, entrega 5: anotaciones (integrada en `main`,
  aceptada en dispositivo el 2026-12-26).** Textos (Anotar → Texto), etiquetas P1/V1 con
  cuadro de carpinterías, cajetín y norte. CI #418 `51961064472` SUCCESS sobre
  `fe1b250`, APK ID `17917715582`. Las marcas se derivan del modelo (pueden
  renumerarse); cajetín y norte se guardan en las preferencias de la app.
- **Etapa 5, entrega 1: vista de plano (integrado en `main`, `a6358b6`, CI #406 SUCCESS).**
  Diseño aprobado. Lámina derivada del modelo con símbolos de puertas y
  ventanas, plumas, tramas por función de capa, recintos, marco, rótulo y escala
  gráfica; A4-A1, 1:20-1:200; PDF vectorial e impresión sin dependencias nuevas.
  Ajustes por proyecto, sin cambio de formato. CI SUCCESS sobre
  `93e7dcf666297be69d4cb8261c15c23193c219e0` (ejecución #405 `51921064617`,
  artefacto `LaserPlan-debug` ID `17901518755`). **Aceptado por el usuario en
  dispositivo**; pide cotas editables y selección de lo que se imprime.
- **Etapa 4, entrega 3: líneas divisorias y superficie construida (integrado en
  `main`).** Formato v11. Avisos de
  habitabilidad de Canarias pendientes de obtener el texto oficial de la Tabla 1
  del Anexo I (Decreto 117/2006). **Aceptado por el usuario en dispositivo.**
- **Etapa 4, entrega 2: cuadro de superficies (integrado en `main`).** Lista con total útil, altura libre editable, volumen y superficie de
  huecos por recinto. Sin cambio de formato. **Aceptado por el usuario en dispositivo.**
- **Etapa 4, entrega 1: recintos (integrado en `main`).**
  Diseño aprobado. Crear tocando dentro, nombrar, borrar; superficie útil entre
  caras interiores que sigue a los muros. Formato v10. **Aceptado por el usuario en dispositivo.**
- **Editar longitudes sin deformar (integrado en `main`).**
  Al cambiar la longitud, los muros transversales del extremo se desplazan en
  paralelo y los longitudinales se estiran, sin cambiar ángulos; se elige qué
  extremo se mueve. **Aceptado por el usuario en dispositivo.**
- **Etapa 3, APK 3: plano de corte, propiedades y avisos (rama
  `bim/etapa-3-propiedades`, integrado en `main`).** Plano de corte de planta editable por
  proyecto (1200 mm): cortado, discontinuo si queda encima, sin abrir si queda
  debajo. U de ventanas (Catálogo CTE y DA DB-HE/1) o declarada, RA y EI,
  marcas de accesibilidad y evacuación y avisos. Formato v9. **Aceptado por el usuario en
  dispositivo.**
- **Etapa 3, APK 2: tipos de puerta y ventana (rama `bim/etapa-3-tipos-huecos`,
  2026-12-26).** El usuario observó que el APK 1 dibujaba símbolos y no el modelo;
  la vista de modelo pasa a mostrar el corte de la carpintería cerrada (marco,
  hoja, vidrio, bordes del alféizar) y el arco queda como guía al seleccionar.
  Tipos editables y duplicables; formato v8 solo si se usan. CI SUCCESS sobre
  `22c34e9b3316ef39c3bc6a3f265294c29eb80c77` (ejecución #393 `51869051358`,
  artefacto `LaserPlan-debug` ID `17880817013`). **Pendiente: prueba física.**
  **Aceptado por el usuario en dispositivo; APK 1 y 2 integrados en `main`.**
- **Etapa 3, APK 1: huecos (rama `bim/etapa-3-huecos`).** Puertas, ventanas y
  pasos: colocar deslizando sobre el muro, editar medidas y distancias, voltear,
  borrar y corte visible en planta. Sin tipos todavía. Formato v7 solo si una
  puerta cambia bisagra o lado. CI SUCCESS sobre
  `97d1d690ce5c04cc27365678d0013271dbcdc6c8` (ejecución #392 `51862214610`,
  artefacto `LaserPlan-debug` ID `17878651471`). **Pendiente: prueba física.**
  Sin comprobar: un muro nuevo unido junto a un hueco puede invadirlo.
- **Etapa 2, APK 3: propiedades físicas (rama `bim/etapa-2-fisicas`).** Datos por
  material con su fuente y «sin dato», materiales propios, RA y EI por tipo,
  masa y U de la sección (sin puentes térmicos) y aviso orientativo del límite
  del DB-HE1. Las capas se emparejan en esquinas entre tipos distintos. Formato
  v6 solo si hay datos físicos. La zona climática se guarda en las preferencias
  del proyecto, no en el plano. CI SUCCESS sobre
  `22ac48e4393fcfb2237da026b0d0d282bc00cab8` (ejecución #390 `51859585139`,
  artefacto `LaserPlan-debug` ID `17876749574`). **Aceptado por el usuario en
  dispositivo e integrado en `main`. Etapa 2 completa.**
- **Etapa 2, APK 2: materiales y capas (rama `bim/etapa-2-capas`).** Capas por tipo (material, grosor, función), plantillas, «Voltear»,
  capas visibles en planta; en esquinas de tipos iguales se unen capa con capa y
  en T la capa prioritaria atraviesa los acabados. Formato v5 solo si se usa.
  Pendiente: esquinas entre tipos distintos (hoy inglete sin emparejar por
  función), materiales propios y propiedades físicas (APK 3). CI SUCCESS sobre
  `79ad107a58480626c633369714fabfd2d87c0482` (ejecución #386 `51852817521`,
  artefacto `LaserPlan-debug` ID `17874118211`). **Pendiente: prueba física.**
  Después: el tipo elegido (al dibujar o desde un muro) se mantiene, por
  proyecto, hasta cambiarlo a mano; CI SUCCESS sobre
  `6310ff3081239a8507fdee84cb4482bea64668d8` (#387, artefacto `17876483321`).
  **APK 2 aceptado por el usuario en dispositivo e integrado en `main`.**
- **Etapa 2, APK 1: tipos de muro (rama `bim/etapa-2-tipos-de-muro`).** Crear, duplicar, asignar, editar y borrar tipos (nombre, función y
  grosor); cambiar un tipo cambia sus muros. Un muro sin tipo es genérico, con
  grosor libre, así que los planos anteriores no se reescriben; el formato v4
  solo se usa cuando hay tipos. Sin capas ni materiales todavía. CI SUCCESS sobre
  `c3505571cba7fffb9d5b8a54ee5ce7a380f2f2a9` (ejecución #384 `51850450973`,
  artefacto `LaserPlan-debug` ID `17872724482`). **Aceptado por el usuario en
  dispositivo e integrado en `main`.**
- **Etapa 1 integrada en `main`** (`1b5b59c`, CI SUCCESS, ejecución #383).
- **Cruces, uniones y propiedades (rama `bim/etapa-1-manejo`).** Ningún muro
  atraviesa a otro: el existente sigue entero y el nuevo queda en dos; «Este muro
  manda» los intercambia. Por Eje, un extremo apoyado en una cara se une al eje.
  En muros inclinados el corte admite hasta 0,001 mm de quiebro (antes exigía un
  punto exacto y fallaba). Los paneles flotan sobre el plano, que ya no se mueve;
  al tocar un muro salen solo sus propiedades. Los cruces ya guardados en planos
  anteriores no se modifican solos. CI SUCCESS sobre `44794d1` (#382).
  **Pendiente: prueba física.**
- **Corrección tras prueba física (rama `bim/etapa-1-manejo`).** Los muros que
  llegan a menos de 30° no se recortaban: el límite de unión pasa a 5° y una
  esquina muy aguda se resuelve a tope. Pantalla despejada: una barra arriba,
  plano, y «Muro» / «Ayudas» abajo; propiedades en una línea hasta tocar
  «Editar». CI SUCCESS (#381). **Pendiente: prueba física.**
- **Línea de trazado de muros (rama `bim/etapa-1-manejo`).** Se dibuja por el eje,
  cara izquierda o cara derecha, con grosor elegido antes; ambos, los ajustes y la
  mira quedan guardados. Por cara, una esquina ajusta el extremo libre del muro
  existente hasta el cruce de ejes y una T lo divide. El plano sigue guardando el
  eje: cambiar después el grosor mueve las dos caras (Revit conserva la línea
  elegida; queda para los tipos de muro). CI SUCCESS sobre `0511491` (#380).
  **Pendiente: prueba física.**
- **Precisión táctil (misma rama `bim/etapa-1-manejo`).** Capturas nuevas de
  esquina de muro, cara, sobre el eje y alineado, seleccionables en «Ajustes»,
  con marca propia y nombre. Al dibujar: lupa, mira por encima del dedo
  (desactivable), dos dedos para desplazar y acercar. El punto se fija al soltar;
  solo se pregunta si hay varios nodos coincidentes. Los cruces dividen todos los
  muros afectados. Cara y esquina colocan el punto sin unirlo al eje.
  CI SUCCESS sobre `c43fb8267136c4a7050c6ed80705c8c3ed288a8d` (ejecución #379).
  **Pendiente: prueba física.**
- **Etapa 1, manejo básico (rama `bim/etapa-1-manejo`, sin fusionar).** Borrar y
  mover el muro entero (los unidos se estiran sin girar) y varios proyectos
  locales (`bim/` sigue siendo el principal). Sin borrar proyectos todavía.
  Pendiente: firma estable del APK (requiere autorización) y prueba física.
- **Aceptación física e integración en `main`.** El usuario probó el APK de la
  ejecución #373 (`e2fb70a`) y confirmó que va bien. Aprobó integrar
  `bim/muros-enteros` en `main`, cerrar la PR #12 sin fusionar (sustituida) y
  borrar las ramas de trabajo. Las notas «pendiente» o «sin fusionar» de las
  entradas siguientes quedan superadas por esta.
- **Muros enteros (rama `bim/muros-enteros`, sobre `bim/esquinas-limpias`; sin PR
  ni fusionar).** Aprobado por el usuario. Un muro dividido por encuentros se
  selecciona y edita como uno (`runId`); en T y cruce sigue entero el que ya lo
  era y puede elegirse quién manda (`throughRunId`); los tramos de planos
  anteriores se unen solo al pulsar el botón. **Pendiente: prueba física.**
- **Esquina exterior cerrada (misma rama).** Cuando los muros de un nodo salen
  hacia un mismo lado, los extremos se prolongan en inglete. CI SUCCESS sobre
  `ceea700cbb35f3129483421485a6e1da524fabf4` (ejecución #371 `51828404688`,
  artefacto `LaserPlan-debug` ID `17864493335`). **Pendiente: prueba física** y
  decidir si un muro debe seguir entero en los encuentros (hoy se parte en dos).
- **Uniones de tres o más muros (misma rama).** Tras la prueba física de #367:
  en T y cruce continúa el par colineal y el resto termina en su cara; en Y se
  separan por la línea del nodo; la planta ya no se pinta sobre los controles.
  CI SUCCESS sobre `d07ab69aee1bf5037a212c5f86007a7c689dd8cc` (ejecución #369
  `51820095002`, segundo intento; artefacto `LaserPlan-debug` ID `17862461379`).
  **Pendiente: prueba física.**
- **Esquinas en inglete, rama `bim/esquinas-limpias` (parte de PR #12, sin PR
  propia ni fusionar).** Aprobado por el usuario. Nodos de dos muros unidos en
  diagonal y planta pintada sin costuras. CI SUCCESS sobre
  `77c08d3f0040f11aa35ecc70ad0821f69ab22205` (ejecución #367 `51817364955`,
  artefacto `LaserPlan-debug` ID `17861455474`). **Pendiente: prueba física.**
  Límites en `Bim3WallJoins` y `docs/BIM_3_P4_TOPOLOGY.md` §6.
- **BIM-3 P4 (comandos topológicos y conexión de muros), PR #12 en borrador
  y sin fusionar.** La auditoría física detectó fallos L/T/X, oblicuos e Y.
  Rama `bim/3-p4-topology-commands`: proyección y kernel comparten ahora el
  arreglo planar exacto; selección sin contornos de partición; cruces múltiples
  exigen todos los anfitriones. Regresiones T-034/T-035/T-036; matriz v6: 93
  aprobadas, 31 no implementadas y 5 no aplican (129 filas). CI SUCCESS sobre
  `ae04746c3e06d3f63dc2f5cbb585eb6370f2693d` (ejecución `51812726737`, artefacto
  `LaserPlan-debug` ID `17858648365`). **Pendiente: repetición física**
  (`docs/BIM_3_P4_TOPOLOGY.md` §§6–7). No fusionar.
- PR #10 y #11 (P3.1 y P3.2) fusionadas en `main` (`5359973`, CI post-merge
  `51791420249` SUCCESS); las viñetas «sin fusionar» siguientes son anteriores.
- **BIM-3 P3.2 (coordinación, invalidación y publicación de derivaciones), en
  `bim/3-p3-derivation-coordinator`, PR #11 sin fusionar** (incluye P3.1,
  PR #10). La planta del editor consume el coordinador; bandas y sólidos siguen
  sin consumidor y las cantidades, deshabilitadas. Corrige el segundo Deshacer
  consecutivo, que también está en `main`. Matriz: 68 aprobadas, 53 no
  implementadas, 5 no aplican (corpus v3). Límites: T-001 sin granularidad por
  grupo; T-008 sin consumidor de mediciones; `ChangeSet` de contratos §2.4
  incompleto. Siguiente etapa propuesta, no aprobada:
  `docs/BIM_3_P4_TOPOLOGY_PROPOSAL.md`. BIM-3 sigue abierta. Detalle y límites:
  `docs/BIM_3_P3_2_DERIVATION_COORDINATION.md`. CI: ver la PR.
- **BIM-3 P3.1 (contratos e identidad de derivaciones), en rama propia y PR sin
  fusionar.** Solo tipos, reglas puras y pruebas en `:geometry`; sin
  coordinador, publicación ni consumidores; cantidades deshabilitadas.
  Ver `docs/BIM_3_P3_1_DERIVATION_CONTRACTS.md`.
- **PR #9 fusionada** en `main` (`2b3fc1b38019ebd023826859f852c12235322b3b`,
  CI post-merge `51759969314` SUCCESS); las notas «sin fusionar» de abajo son
  anteriores a la fusión.
- **Repositorio público** por autorización del usuario. Auditoría previa de
  historial, PR, logs y artefactos: sin secretos ni claves. Quedan públicos, con
  aceptación del usuario, el correo de los autores en commits anteriores, rutas
  locales de la documentación y los APK Debug. Sin LICENSE propio.
- **BIM-3 P2 (solo kernel de muros): PR #9, sin fusionar.** Estado en
  `docs/BIM_3_P2_WALL_KERNEL.md`; matriz fila a fila en
  `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md` §13. Cantidades deshabilitadas.
- El validador del documento cambia respecto a `main`: huecos apilados, encaje
  en decimal y conservación del conflicto `UNSET`.
- Cierre de criterios de P2: corpus de aceptación v1 (63 filas aprobadas, 58
  no implementadas, 5 no aplican, 0 parciales), arreglo exacto ratificado
  (contratos §7.1.1) y `W-018` ajustada a `INVALID`. `T-002` queda no
  implementada: falta la publicación de derivaciones.
- `T-003` y `T-012`: aprobadas solo como garantías negativas del kernel
  (contratos §2.5). Publicación transaccional, estados de derivación y
  consumidores pendientes. **BIM-3 sigue abierta e incompleta.**
- Verificación oficial: GitHub Actions sobre el HEAD de la PR; SHA, run y
  artefactos en la descripción de PR #9.
- Resto de BIM-3 (espacios, comandos topológicos, BVH, picking, snapping,
  proyecciones, publicación de derivaciones) no implementado. BIM-4 no iniciada.

Las secciones siguientes son históricas.

## Histórico — estado a 2026-12-24 (superado)

- `main` integra BIM-0, BIM-1, BIM-2 y BIM-2.1, incluida la corrección móvil PR #7. Commit de integración PR #7: `642e8421c29f01a42791662963a8a5f962cc88c5`.
- CI post-merge #214 (`51438967454`): SUCCESS sobre el commit exacto `642e8421c29f01a42791662963a8a5f962cc88c5`; pasó tests JVM/Android, lint, `assembleDebug` y publicación de artefactos.
- Aceptación física: el usuario confirmó que la aplicación funciona correctamente en el dispositivo tras la corrección móvil.
- **BIM-0, BIM-1, BIM-2 y BIM-2.1: CERRADAS.** Sus alcances y límites históricos se detallan en las secciones inferiores y documentos de cierre.
- **BIM-3 P1 CERRADA:** PR #8 integrada en main mediante squash `abadd813480dfea91e07825f1e7efc507b80b7b9`; CI post-merge #244 (`51484108258`) SUCCESS sobre ese commit. Schema `laserplan-bim` v2, procedencia numérica tipada y migración explícita v1→v2.
- **BIM-3 P2 EN DESARROLLO en PR #9**: kernel JVM de muros con perfiles/bandas Z, recortes host-scoped, atribución planar, grupos topológicos explícitos, diagnósticos de calidad, conectividad prismática y B-rep poligonal candidata. CI #292 (run `51599956375`) validó exactamente el HEAD `299b45e9bc7546ba5b370373133e8b6f5f2d8ebb`: 62 suites / 597 pruebas geométricas, 0 fallos, 0 errores y 0 omitidas; `Bim3WallSolidKernelTest` 18/18 y `Bim3WallKernelTest` 21/21. Incluye pruebas seleccionadas de cruce casi coplanar, cara degenerada rechazada y contacto vértice-arista sin vértice compartido. Tests app, lint, `assembleDebug` y publicación de artefactos correctos; APK artefacto `17773018678`, informes `17772934004`. Los predicados coplanares usan SAT/orientación/intersección de segmentos con `BigDecimal` sobre las representaciones decimales canónicas de los `Double` almacenados; JTS permanece para triangulación restringida. Auditoría detectó que la B-rep actual confunde igualdad de coordenadas con identidad topológica en validación de aristas/vértices y autointersecciones; contrato de `docs/BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md` aprobado el 2026-12-24 (este hallazgo describe el estado de CI #292; ver la viñeta de identidad topológica). Las comprobaciones de CI #292 no demuestran conectividad topológica explícita. No es una certificación universal: faltan corpus adversarial ampliado, validación volumétrica completa y evaluación de escalabilidad espacial. `isClosedManifold=false` e `isValidForQuantities=false`; no se autorizan cantidades BIM. Véase `docs/BIM_3_P2_WALL_KERNEL.md`.
- **Correcciones locales de BIM-3 P2 en `bim/3-p2-wall-kernel` (2026-12-24, no publicadas en GitHub):**
  - `nodeRing()` en `BimPlanarOverlayAdapter.kt` ahora usa `Bim3ProvenancePredicates.pointOnSourceSegment` en lugar de `RobustLineIntersector.getIntersection()`, que no inicializaba el punto de intersección y por tanto nunca insertaba vértices de interfaz.
  - Los filtros de noding de las tapas horizontal (`BOTTOM_CAP`/`TOP_CAP`) se corrigieron (`key.first == firstBandIndex` / `key.second == lastBandIndex`).
  - `addHorizontalFaces()` para `regions.upperOnly` ahora recibe `vertexFeatureContext` (faltaba el parámetro; causaba el error de compilación `No value passed for parameter 'vertexFeatureContext'` en CI #339).
  - Pruebas locales (sin CI oficial): `:geometry:test` 614/614 (incluido `windowOpeningProducesClosedBoundaryWithTwoExposedHorizontalReturns`, `isolatedWallProducesClosedSixFaceBoundary`, `obliqueJunctionKeepsExplicitTopologyAndCompleteOwnerAttribution`), `:app:testDebugUnitTest` 446/446, `:app:lintDebug` sin errores, `:app:assembleDebug` correcto (APK 15.312.996 bytes, SHA-256 `4e5d18dec1f91f95d21202998e2375ac03a6f3a3e3b50e1d971f358f9b086f5e`). Las ejecuciones locales no sustituyen las verificaciones oficiales de CI. GitHub Actions está temporalmente suspendido por limitación de cuota.
- **Aceptación física básica (2026-12-24):** el usuario confirmó que la APK Debug local, instalada y probada, funciona correctamente. No valida el kernel BIM-3, que `app/src/main` no referencia.
- **BIM-3 P2 publicada en PR #9 con `[skip ci]` (2026-12-24; estado vigente; sin CI oficial):** contactos por cara/arista entre cuerpos permitidos e informativos, sin unión automática; el solape volumétrico invalida los cuerpos afectados. Geometría 641/641. **BIM-3 P2 abierta; cantidades deshabilitadas.** Bloqueos en el resumen final de `docs/BIM_3_P2_WALL_KERNEL.md`. Las viñetas siguientes son registro histórico, incluido su estado «no publicada».
- **Auditoría de la geometría exacta (2026-12-24):** malla `Double` retenida cuando no es usable, cobertura y volumen exactos, contactos entre cuerpos diagnosticados, jambas y normales corregidas; geometría 640/640. **P2 abierta.** Detalle al final de `docs/BIM_3_P2_WALL_KERNEL.md`; sustituye las viñetas siguientes.
- **Posiciones exactas en toda la cadena (2026-12-24, local):** los muros casi colineales ya cierran sin soldar vértices; geometría 634/634, app 446/446, lint 0 errores. **P2 abierta:** contactos entre cuerpos, validación volumétrica, corpus adversarial y rendimiento. Detalle al final de `docs/BIM_3_P2_WALL_KERNEL.md`; sustituye las cifras y pendientes de las viñetas siguientes.
- **Cálculo único de intersecciones (2026-12-24, local):** arreglo planar exacto por grupo; geometría 630/630, app 446/446, lint 0 errores. La unión triple oblicua ya cierra. **P2 abierta:** muros casi colineales quedan `INVALID` (regresión frente a la soldadura de JTS, pendiente de decisión), además de contactos entre cuerpos y validación volumétrica. Resumen de continuidad al final de `docs/BIM_3_P2_WALL_KERNEL.md`; sustituye las cifras y pendientes de la viñeta siguiente.
- **Identidad topológica explícita integrada (local, sin CI oficial):** kernel y validador deciden conectividad por IDs, con subdivisión explícita propagada y rechazo de contactos sin nodo compartido. Geometría 625/625, app 446/446, lint 0 errores. **BIM-3 P2 sigue abierta**: pendientes la unión triple oblicua (hoy `INVALID`), contactos entre cuerpos, corpus adversarial y validación volumétrica. Sin manifold ni cantidades. Detalle y continuidad en `docs/BIM_3_P2_WALL_KERNEL.md`, sección final. Sustituye a las notas anteriores de identidad de este documento.
- **BIM-4: NO INICIADA.** Renderer Filament y edición 3D, sujetos a las verificaciones técnicas ya establecidas en D8/D9.
- **Arquitectura de vistas aclarada el 2026-12-23:** modelo BIM 3D único; vistas geométricas 2D/3D derivadas y editables por comandos comunes; representación técnica/documentación separada. Especificación: `docs/BIM_VIEWS_AND_REPRESENTATION.md`.
- **Auditoría paramétrica transversal completada:** docs/BIM_PARAMETRIC_AUDIT.md. BIM-0/1/2/2.1 se conservan; el modelo tiene objetos nativos tipados y derivaciones específicas, pero no un sistema general de parámetros/dependencias ni persistencia D7. P1 añade al formato v2 la procedencia numérica tipada; no implementa todavía tipos constructivos, materiales ni el evaluador paramétrico general. D7 está aprobada arquitectónicamente, pero no implementada.
- La vista de planta actual es una derivación 2D especializada. No es todavía un motor genérico de proyecciones ortogonales, secciones ni alzados. La representación normativa 2D/3D tampoco está implementada.
- No es necesario completar todas las herramientas 2D antes de BIM-3. Antes de código sí deben cerrarse los contratos técnicos de geometría constructiva, topología, uniones L/T/cruz/oblicuas, bandas Z, perfiles y huecos. BIM-2.2 no es un bloqueo automático para BIM-3.
- La revisión de código no encontró una corrección necesaria en BIM-2.1 para esta aclaración: el estado actual coincide con el alcance implementado. No se modificó código, Gradle, dependencias, módulos ni workflows.
- D1–D11 están aprobadas en su alcance arquitectónico; D12 está resuelta documentalmente. Los detalles técnicos no definidos siguen sujetos a especificación y validación por fase. El cierre de P1 no implica aceptación del kernel geométrico BIM-3.

## Historial y evidencia de fases

Las secciones siguientes conservan el registro histórico de decisiones, commits, pruebas y fases. Cuando un estado fechado antiguo contradiga el bloque «Estado vigente», prevalece el estado vigente y los cierres posteriores documentados.

## Cierre BIM-0 — 2026-12-23

- **BIM-0 cerrada** como fase de contratos técnicos, diseño y evidencia
  experimental G0.1–G0.6. Decisiones y límites: `docs/BIM_0_CLOSEOUT.md`.
- **PR #3** (`bim-0/closure`) porta el harness de corpus y experimentos
  integrado en `main` mediante squash commit `9a75f35ee7cd75bc1ee12dc165e82ef4c9e59a82`. CI #139 / run `51207462272`: SUCCESS sobre el HEAD final del PR.
  (tests geometry/app, lint y assembleDebug). Informes ID `17610537311`:
  495 tests, 0 fallos, 0 errores, 0 omitidos (48 BIM-0). APK ID
  `17610557160`; SHA-256 del APK extraído
  `64500ea634c28d447a43fbb01278b4bea4a89dcb1c3fd2cf981f8198fde04994`.
  CI de push posterior al merge #140 / run `51208734388`: SUCCESS sobre el commit `9a75f35`.
- **Evidencia previa verificada:** CI #112 / run `51165476289`, sobre el
  harness anterior, terminó SUCCESS; su artefacto de informes
  `G0.1-geometry-test-reports` ID `17593481174` contiene 489 tests
  totales, 0 fallos, 0 errores y 0 omitidos, incluidos 42 tests BIM-0.
- **Decisión G0.1:** no usar rejilla fija global; `OverlayNGRobust` en el
  adaptador JTS 2D, con validación de resultados y diagnóstico/rechazo ante
  pérdida de invariantes; marcos locales solo si evidencia futura los justifica.
  No existe tolerancia universal.
- **G0.2–G0.4:** contratos de bandas Z, perfiles, huecos host-scoped,
  contribución/regiones, estados de derivación y publicación transaccional
  definidos en el documento de cierre. Los nuevos ensayos de PR #3 son
  test-only, no código de producción.
- **BIM-1 CERRADA:** el núcleo documental y formato nativo están integrados;
  ver el cierre BIM-1 al final de este documento. No equivale al kernel
  constructivo 3D productivo de BIM-3.
- **BIM-2 IMPLEMENTACIÓN CERRADA:** PR #5 integrada en `main`; sesión,
  proyección y editor de planta sobre `BimDocument`. La evidencia, alcance y
  límites se documentan en `docs/BIM_2_CLOSEOUT.md`.
- **Siguiente etapa prevista:** BIM-2.2 (edición geométrica avanzada y cotas
  asociativas), seguida de BIM-3 (kernel constructivo 3D y conformidad
  geométrica); Filament se evalúa en BIM-4.

## Estado actual
- **Rama oficial y sincronización:** `main` contiene la especificación
  revisada G0.1–G0.6 (`9eeb3b8`, `56e5857`) y la actualización de este estado;
  todas estas publicaciones son documentales con `[skip ci]`. No generan CI ni
  APK y no se presentan como verificadas por compilación. El estado del harness
  de pruebas se registra por separado en el siguiente apartado.
  **D1–D11 aprobadas en su alcance arquitectónico; D11 aprobada expresamente
  por el usuario el 22/12/2026 y no pendiente de aprobación; los contratos y
  detalles técnicos no definidos de D3/D4/D5/D6/D10/D11 siguen pendientes de
  validación y desarrollo por fases; la aprobación no autoriza por sí misma
  implementación, código, dependencias ni cambios de Gradle; D12 resuelta
  documentalmente (no es decisión arquitectónica ni se reabre; deuda KDoc
  heredada como tarea técnica independiente no bloqueante para BIM); KDoc
  obligatorio para el nuevo código Kotlin BIM.**
  La implementación de F6.5.1.2 es el commit
  `b7d75260e0bb8586e6f5c51a72dd5587cfdad497` y su commit documental de
  auditoría `69ee2bf52af0a3dc8e4eacc56990e10447cfc655`. Sin tags ni releases.
  La implementación de F6.5.1.1 es
  `bc46f4ddca1ccc664cbf8cffe0941d816b510899` (documental `cec2521`).
  **F6.5.1.2 completada y cerrada**: publicada (implementación `b7d7526`,
  documentación `69ee2bf`), verificada por CI oficial (run `50915316938`, APK
  `LaserPlan-debug` ID `17488655167`) y con **validación física confirmada por
  el usuario** (constancia registrada 2026-12-22). Las referencias a
  `raw-union-candidate`, `f1-f2-candidate`, `f6.1-integration` y estados
  anteriores en secciones fechadas son registro histórico de la línea ya
  integrada en `main`.
- **Estado de fases:** F0–F5.2.3 cerradas; F5.4 aplazada hasta completar la
  aplicación; F6.0 completada y cerrada (documentación integrada en `8f4d7f5`);
  F6.1 y F6.2 completadas, publicadas en `main`, verificadas por CI oficial y
  validadas físicamente en dispositivo Android por el usuario; **F6.3
  completada, publicada en `main` (`28f6442`), verificada por CI oficial y
  validada físicamente en dispositivo Android por el usuario (cerrada)**;
  **F6.4 completada, publicada en `main` (`16dbec5`), verificada por CI
  oficial, APK oficial verificado y validada físicamente por el usuario
  (cerrada)**; **F6.5.1.1 completada y cerrada**: publicada en `main`
  (`bc46f4d`), verificada por CI oficial (run `50859480057`, APK
  `LaserPlan-debug` ID `17463114597`) y validada físicamente por el usuario;
  **F6.5.1.2 completada y cerrada**: publicada en `main` (`b7d7526`, documental
  `69ee2bf`), auditada APTO por Nemotron con observaciones menores no
  bloqueantes, verificada por CI oficial (run `50915316938`, APK
  `LaserPlan-debug` ID `17488655167`) y validada físicamente por el usuario
  (constancia registrada 2026-12-22). **D2 aprobada (congelar y absorber,
  2026-12-22):** se detienen nuevas funcionalidades del modelo heredado; F6.5
  queda **parcialmente completada** (F6.5.1.1/F6.5.1.2 cerradas y no
  reabiertas; resto no implementado/congelado); F6.6–F6.9 se absorben en BIM-5 y
  F6.10–F6.12 en BIM-7 con dependencias granulares; el editor heredado es opcional
  y solo se conserva temporalmente por una necesidad técnica u operativa
  demostrable, sin puerta de paridad BIM-2. La **especificación gráfica
  arquitectónica 2D** está actualizada en
  `docs/ARCHITECTURAL_GRAPHICS_SPEC.md` con las decisiones
  D-B1/D-L1/D-H1/D-H2/D-E1/D-V1 (§6.0), el diseño F6.5.1.1 T1–T7 (§8) y el
  desarrollo de F6.5.1.2 (§9). La **arquitectura BIM v1.12** está en
  `docs/BIM_ARCHITECTURE_V1.md` (documentación y decisiones; sin implementación
  ni modificación de Gradle). **Decisiones aprobadas (2026-12-22):** **D1**
  (modelo BIM espacial 3D como única fuente de verdad; todas las vistas 2D/3D
  editan el mismo modelo mediante comandos comunes; geometría independiente de
  Android, mm internos, topología compartida), **D2** (congelar y absorber;
  F6.5 parcialmente completada; F6.6–F6.9→BIM-5, F6.10–F6.12→BIM-7 con
  dependencias granulares; editor heredado opcional, sin puerta de paridad BIM-2), **D3**
  (formato BIM nativo propio desde cero, sin migración ni compatibilidad legacy;
  identificación de formato/versión; persistencia offline con guardado atómico,
  recuperación, backups e integridad; objetos paramétricos, parámetros,
  relaciones y versiones como datos persistentes; geometría derivada
  reconstruible; futura importación legacy independiente; detalles técnicos
  concretos no aprobados), **D4** (posición vertical de huecos nativos:
  `sillHeightMm` relativo a la base real del muro `zBase = level.elevationMm +
  wall.baseOffsetMm` incluyendo `baseOffsetMm`; puertas y pasos con
  `Defined(0)`; ventanas con alféizar explícito; datos antiguos sin valor como
  `UNSET`; el núcleo BIM valida límites y compatibilidad y, según el tipo de
  modificación, rechaza la operación o emite un diagnóstico; conservación de la
  posición relativa y revalidación al cambiar el muro; sin modificaciones
  geométricas silenciosas; detalles de implementación pendientes), **D5**
  (extensión vertical de espacios: `LevelHeight` derivada de la altura del nivel
  sin persistir una altura artificial; `Unconnected(heightMm)` opcional;
  independencia vertical entre muros y espacios; diagnósticos derivados no
  bloqueantes; ausencia de ajustes geométricos automáticos; detalles técnicos
  pendientes), **D6** (separación entre elementos BIM y primitivas gráficas 2D:
  persistencia diferenciada, edición 2D, sin sólidos 3D, sin modificar topología
  y sin conversión automática a elementos BIM; detalles técnicos pendientes),
  **D7** (componentes paramétricos declarativos,
  seguros y controlados transaccionalmente por el núcleo BIM; separación entre
  muros/`Opening` nativos y componentes/piezas derivadas sin duplicidad;
  capacidades cerradas v1 `HOST_ATTACH`/`HOST_OPENING`; evaluador declarativo
  acotado; límites 4/32/128 propuestos pendientes de validación), **D8**
  (**Filament** como motor 3D manteniendo `SpatialRenderer`; **SceneView no
  aprobado**), **D9** (mantener inicialmente `:app` y `:geometry`; justificar
  cualquier módulo/dependencia nueva) y **D10** (sesión única y vistas
  desacopladas: alternativa 1; modelo central único; ambas vistas editables;
  edición bidireccional; comandos comunes; estados desacoplados sin duplicar el
  modelo; coherencia transaccional con `ChangeSet`, Undo/Redo, previsualizaciones
  y derivaciones por revisión/descarte de obsoletos; migración gradual BIM-2
  2D/BIM-4 3D sin reescritura completa; detalles técnicos pendientes) y **D11**
  (aprobada expresamente por el usuario el 22/12/2026 en su alcance
  arquitectónico: alternativa 1 de geometría constructiva propia en Kotlin/JVM y
  JTS 2D encapsulado, alcance BIM v1 con límites precisos, gradual
  BIM-3/BIM-5/BIM-6 y encuentros 3D validados en BIM-0; contratos y detalles
  técnicos no definidos pendientes de validación y desarrollo por fases).
  **Decisiones pendientes:** no hay decisiones D1–D11 pendientes de aprobación;
  los contratos y detalles técnicos no definidos de D3/D4/D5/D6/D10/D11 siguen
  pendientes de validación y desarrollo por fases; la aprobación de D11 no
  autoriza por sí misma implementación, código, dependencias ni cambios de
  Gradle. **D12:** resuelta documentalmente en v1.1;
  no es decisión arquitectónica ni se reabre; la deuda KDoc heredada del código
  legado es una tarea técnica independiente no bloqueante para BIM. **Norma de
  ingeniería KDoc (no decisión):** obligatoria en el nuevo código Kotlin BIM
  (sección «Norma de ingeniería KDoc y estado D12»). **Detalles técnicos
  propuestos no aprobados en D3:**
  nombre/identificador interno del formato, esquema de campos, serialización,
  algoritmo de integridad y estrategia concreta de escritura/backups. **Detalles
  de implementación propuestos no aprobados en D4:** representación/DTO/
  serialización de la posición vertical, identificadores y mensajes exactos de
  diagnóstico, UI guiada, tolerancia literal, criterio concreto de rechazo o
  diagnóstico según la modificación, tratamiento/representación 3D de huecos
  antiguos `UNSET` (propuesta pendiente) y pruebas. **Detalles técnicos
  propuestos no aprobados en D5:** representación/DTO/serialización, plano base
  y fórmulas derivadas (p. ej. `zBaseSpace`/`zTopSpace` propuestos),
  identificadores/mensajes/tolerancia de diagnóstico (`SPACE_VERTICAL_*`
  propuestos), invalidez dura, volumen/superficies y convenciones brutas/netas,
  futura referencia a forjado/cubierta, UI/listados y pruebas. **Detalles
  técnicos propuestos no aprobados en D6:** tipo/campos/DTO/serialización de la
  persistencia diferenciada (p. ej. `DraftingItem` propuesto), conjunto exacto
  de primitivas, estilos/capas, render/selección/leyenda/listados/exportación,
  mapeo de la futura importación legacy independiente y pruebas. **Detalles
  técnicos propuestos no aprobados en D10:** APIs/clases de sesión y vistas,
  `ChangeSet`/historial, cola/concurrencia y `CommandDispatcher`, planificador
  de derivación/caché por revisión y descarte de obsoletos, estados de
  vista/selección/cámara/herramientas, migración incremental del legado con
  feature flag, UI/comandos 2D/3D y pruebas/rendimiento. Son
  obligatorios offline, persistencia local, geometría independiente de Android,
  mm internos, topología compartida y seguridad/integridad de los datos; el
  formato nativo no incluye migración legacy. **Principio esencial de BIM de objetos
  paramétricos:** las futuras entidades constructivas se diseñarán
  prioritariamente mediante parámetros, restricciones y reglas declarativas,
  evitando implementaciones rígidas e independientes; el núcleo BIM controla y
  valida todas las operaciones y los objetos no modifican directamente la
  topología. La aprobación arquitectónica no inicia implementación ni añade
  dependencias/módulos; la integración de Filament requiere
  verificación/justificación previa. Los cambios documentales previos se
  conservan.
- **BIM-0 — estado de especificación y corpus (2026-12-22):** `docs/BIM_0_GEOMETRY_CONTRACTS.md` precisa G0.1–G0.6 sin convertir propuestas en decisiones aprobadas. Añade la separación entre valor de origen, representación `Double`, resolución y exactitud/incertidumbre; límites verticales de huecos en bandas Z; distinción entre contribución interior y frontera compartida; estados por derivación y precondiciones por comando; madurez de cobertura (declarada, materializada, ejecutada, oráculo verificado y aprobada); y G0.6 como frontera transversal. Se añaden invariantes transversales propuestos de determinismo, revisión/atomicidad y separación modelo/derivación. **No se aprueban automáticamente:** tolerancias, rejillas JTS, APIs, estructuras, fórmulas, diagnósticos ni contratos G0.1–G0.6.
  **Corpus aislado:** rama `bim-0/corpus-harness`, PR draft #1 (abierto, no fusionado), HEAD `9438ea8dd2e9f9ccd34ac7b0380d09d16e9f7882`; solo dos archivos Kotlin de tests/fixtures, sin producción, Gradle ni documentación. Incluye oráculos de dominio y 28 escenarios declarativos pendientes JOIN/SRC/OPN/VAL/META; estos últimos no son fixtures geométricos ejecutables. GitHub Actions run `51097615498` concluyó `success` para tests, lint y build Debug; artefacto `LaserPlan-debug` ID `17563916782`, 14.250.281 bytes, digest `sha256:0a2530d63d554736c86a208baa4cdec98158ec0a1e56816988136859f47197fc`. La CI verifica el harness y la compilación de esa rama, no conformidad geométrica del motor BIM. No fusionar el PR sin autorización expresa.
- **Trabajo y publicación F6.5.1.1 (2026-12-21):** implementación completa
  de T1–T7 en `:geometry`/`:app` (tokens dp/sp/papel y `GraphicStyleResolver`
  puros, validación atómica D-H1 con tolerancia 1e-4 mm y rechazo en carga,
  esquema v4 `frameDepthMm: Double?` con migración v3→v4/v1→v4, vista derivada
  `WallCutGeometry` con caché/fallback/diagnósticos y frontera visible recortada
  sin interfaces internas, símbolos D-B1/D-V1, creación/edición de ventana con
  marco explícito válido y diálogo real probado, render/orden de dibujo/vacío/
  rejilla y fallback `NON_ZERO`), corregida tras auditoría NO APTO (B-1/I-1/I-2
  y seguimientos) y publicada en el commit
  `bc46f4ddca1ccc664cbf8cffe0941d816b510899`; commit documental `cec2521`.
  Sin ramas, worktrees, tags, releases, dependencias ni módulos nuevos.
  Detalle y pruebas en la sección fechada «F6.5.1.1 — Implementación y
  publicación T1–T7».
- **Implementación y publicación F6.5.1.2 (2026-12-21/22, cerrada y validada
  físicamente):** puertas batientes de una hoja con bisagra (`START`/`END`) y
  giro (`LEFT`/`RIGHT`) configurables, `DoorConfig` obligatorio en `DOOR` y
  `null` en `WINDOW`/`PASSAGE`, persistencia v5 (`doorHinge`/`doorSwing`,
  migración v4→v5 con `START`/`LEFT` en puertas existentes y `null` en
  ventanas/pasos), invariancia física en `reverseWall` y simetría,
  conservación en el resto de transformaciones, casos de uso transaccionales
  con Undo/Redo, controles accesibles en propiedades Completo solo para
  puertas y pruebas JVM/Compose/Robolectric. Sin modificar
  RAW_UNION/WallCutGeometry/cotas; sin dependencias ni módulos nuevos.
  Implementación publicada en `main` (`b7d7526`), commit documental de
  auditoría `69ee2bf`; auditoría independiente Nemotron **APTO para publicar**
  con observaciones menores no bloqueantes; **validación física confirmada por
  el usuario** (constancia registrada 2026-12-22). Detalle en la sección
  «F6.5.1.2 — Puertas batientes configurables».
- **Evidencia CI oficial vigente (F6.5.1.2):** commit de implementación
  `b7d75260e0bb8586e6f5c51a72dd5587cfdad497`, GitHub Actions run
  **`50915316938`**, conclusión **`success`** (`createdAt`
  2026-12-21T22:32:14Z, `updatedAt` 2026-12-21T22:37:53Z), job
  **`157170151331`** ("Build, tests and APK") en `success`; artefacto
  `LaserPlan-debug` ID **`17488655167`**, **14.250.281 bytes**, digest
  `sha256:4ec4624b2905b970e01e5dd5ce13860154c75f681b3ba84152374acae842b66a`,
  creado 2026-12-21T22:37:49Z, expira **2027-01-04T22:37:48Z**; metadatos de
  artefacto verificados mediante API de GitHub, sin descargar ni descomprimir
  el APK en la actualización documental v1.1. El commit documental de auditoría
  `69ee2bf` tiene run **`50916402529`** `success` (job `157173823130`,
  artefacto `LaserPlan-debug` ID `17488316178`, 14.250.281 bytes). El commit
  documental de BIM v1 `6d7014c` se publicó con `[skip ci]` y no tiene run ni
  APK. **Validación física del usuario confirmada (constancia registrada
  2026-12-22); F6.5.1.2 cerrada.**
- **Evidencia CI oficial histórica (F6.5.1.1):** commit de implementación
  `bc46f4ddca1ccc664cbf8cffe0941d816b510899` (documental `cec2521`), GitHub
  Actions run **`50859480057`**, conclusión **`success`** (`createdAt`
  2026-12-21T17:35:28Z, `updatedAt` 2026-12-21T17:41:58Z), job
  **`156977188611`** ("Build, tests and APK", 6m22s, 17:35:36Z–17:41:58Z):
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug` (`BUILD SUCCESSFUL in 5m 29s`), pasos
  `Run unit tests, lint and build debug APK` y `Upload debug APK` en
  `success`. Artefacto `LaserPlan-debug` ID **`17463114597`**, ZIP de
  **14.235.736 bytes**, SHA-256/digest
  `0480a00a177e9a211050e87f11206d3ed76d3314f2216d22016e34c18aaf652e`,
  creado 2026-12-21T17:41:55Z, expira **2027-01-04T17:41:53Z**; descarga y
  `unzip -t` correctos (`app-debug.apk` único). APK `app-debug.apk`
  **14.978.893 bytes**, SHA-256
  `2b144e281fc4e8d286b9ccbf29f6ebc4beb6e4e8ef956d77d6edf8b7f67a56b3`,
  `unzip -t` correcto, paquete `com.personal.laserplan` versión `0.1.0`
  (`versionCode=1`, compileSdk 37, minSdk 26, targetSdk 36), firma Android
  Debug APK Signature Scheme v2 (firmante único `C=US, O=Android, CN=Android
  Debug`, certificado SHA-256
  `85eef5d031f5a269bcc8a6f3ff8d8d5196bed4c710ef19201d67d9e125035b50`),
  4 assets `assets/third_party/` presentes. **Validación física del usuario
  confirmada (2026-12-21); F6.5.1.1 cerrada.** El commit documental `cec2521`
  no está probado por esta ejecución CI.
- **Evidencia CI oficial (F6.4):** commit de implementación
  `16dbec5479400982aacf12418a12bd31c036b410`, GitHub Actions run
  **`50679102587`**, conclusión **`success`** (`createdAt`
  2026-12-20T20:58:48Z, `updatedAt` 2026-12-20T21:04:20Z), job
  **`156380406603`** ("Build, tests and APK", 5m23s, 20:58:56Z–21:04:19Z):
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug` (`BUILD SUCCESSFUL in 4m 37s`), pasos
  `Run unit tests, lint and build debug APK` y `Upload debug APK` en
  `success`. Artefacto `LaserPlan-debug` ID **`17387054014`**, ZIP de
  **14.156.395 bytes**, SHA-256/digest
  `d88be5b1fe594b8171af485305b3afbf57ff3fac38cc6e431488ef7786298e02`,
  creado 2026-12-20T21:04:16Z, expira **2027-01-03T21:04:15Z**; descarga y
  `unzip -t` correctos (`app-debug.apk` único). APK `app-debug.apk`
  **14.893.230 bytes**, SHA-256
  `c5357da66f8f8e1d94511fb64771e3a1df3fe93e8eed8668f82dea5061ea1a2e`,
  `unzip -t` correcto, paquete `com.personal.laserplan` versión `0.1.0`
  (`versionCode=1`, compileSdk 37, minSdk 26, targetSdk 36), firma Android
  Debug APK Signature Scheme v2 (firmante único `C=US, O=Android, CN=Android
  Debug`, certificado SHA-256
  `9e9f7e714fea3bc22fa8a27ec5eda0293aecabd30127f59899931b7a8aa3be81`),
  4 assets `assets/third_party/` presentes. **Validación física del usuario
  confirmada (2026-12-20); F6.4 cerrada.**
- **Evidencia CI oficial del commit documental (`91f179f`):** run
  **`50680064002`** `success`, job `156383353097` ("Build, tests and APK",
  4m49s); artefacto `LaserPlan-debug` ID `17387438825`, ZIP 14.156.389 bytes,
  SHA-256/digest
  `09b86ab3164f69055384d6bdc38c377d57cb5221a67d6cd9c9fb555c9a8fe85b`;
  APK descargado 14.893.230 bytes, SHA-256
  `d814c87f3028a786d1109a09a1c77f745bcd5bbab1574010f2eb3373c374d6a4`,
  `unzip -t` correcto. El commit documental posterior que registre este
  trabajo de diseño no está probado por esta ejecución.
- **Evidencia CI oficial histórica (F6.3):** commit
  `28f644220f6006528fc98fdeab3a96778cded4f2`, run `50651701726` `success`
  (job `156294505469`, APK `LaserPlan-debug` ID `17376643415`).
- **Validación física:** F6.1, F6.2, F6.3, F6.4, F6.5.1.1 y F6.5.1.2
  confirmadas en dispositivo Android por el usuario (constancia de F6.5.1.2
  registrada 2026-12-22); las validaciones físicas de F3.2, F5.0, F5.1,
  F5.2.1 y F5.2.2/F5.2.3 se conservan en sus secciones fechadas. TalkBack no
  es requisito de aceptación.
- **Pendientes reales:** F6.5 parcialmente completada (F6.5.1.1/F6.5.1.2
  cerradas; resto congelado por D2); F6.6–F6.9 absorbidas en BIM-5 y
  F6.10–F6.12 en BIM-7 con dependencias granulares (D2 aprobada, sin
  implementación); arquitectura `docs/BIM_ARCHITECTURE_V1.md` v1.11 con
  D1–D11 aprobadas en su alcance arquitectónico (D11 aprobada el 22/12/2026; no
  pendiente de aprobación; contratos y detalles técnicos no definidos de
  D3/D4/D5/D6/D10/D11 pendientes de validación y desarrollo por fases; sin
  implementación ni cambios de Gradle/código; la aprobación de D11 no autoriza
  por sí misma implementación, código, dependencias ni cambios de Gradle);
  F5.4 aplazada y
  requisitos de una futura Release (firma definitiva, revalidación R8/JTS,
  revisión legal y APK Release firmado con validación física). No hay pendientes
  funcionales de F3, F4, F6.0, F6.1, F6.2, F6.3, F6.4, F6.5.1.1 ni F6.5.1.2.
  **Tarea técnica independiente no bloqueante para BIM:** corregir la deuda KDoc
  heredada del código legado (p. ej. `PlanDocumentDto` «esquema 4»/`PlanCodec.encode`
  «esquema v3»); D12 queda resuelta documentalmente y no se reabre como decisión
  arquitectónica; el KDoc es obligatorio en el nuevo código Kotlin BIM (ver
  «Norma de ingeniería KDoc y estado D12»).
- **Métricas de código relevantes (ejecución local diagnóstica F6.5.1.2, no
  oficial):** **871 pruebas estáticas** (`447` en `:geometry` y `424` en
  `:app`), 0 fallos; `:app:lintDebug` sin errores (11 advertencias
  preexistentes) y `:app:assembleDebug` correcto. La evidencia oficial vigente
  es la CI de F6.5.1.2 (run `50915316938`).
- **Antecedentes:** los detalles técnicos, auditorías, evidencias CI/APK y
  decisiones históricas de F5.0–F5.2.3, F3, F4, RAW_UNION, navegación y fases
  previas se conservan en las secciones fechadas siguientes y en `## Evidencia CI`.

### Documentación D10 — Sesión única y vistas desacopladas (2026-12-22, solo documentación; sin implementación)
- **Estado:** **decisión arquitectónica D10 aprobada y documentada** en
  `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.11) y sincronizada en `AGENTS.md`,
  `docs/PLAN_EDITOR_2D.md` y este documento; **sin implementación, pruebas,
  cambios de Gradle/dependencias/workflows ni APK**. Estado vigente verificado:
  `main` = `508bc3c1b9d566cfaed34f4d2557d642423c3e09` (precisión D7 publicada
  con `[skip ci]`, `total_count = 0` de workflows y sin APK); esta corrección
  documental de v1.11 se publica en el commit posterior con `[skip ci]`.
- **Decisión aprobada (alternativa 1):** sesión única y vistas desacopladas,
  arquitectura preparada para edición 2D/3D y crecimiento BIM frente a ampliar
  los monolitos actuales o reescribir todo el editor. Acuerdos:
  1. **Modelo central:** un único documento BIM espacial 3D es la fuente de
     verdad; no existen modelos geométricos editables independientes 2D/3D.
  2. **Ambas vistas editables:** la planta crea y modifica elementos BIM; la
     vista 3D crea y modifica esos mismos elementos directamente en el espacio
     tridimensional.
  3. **Edición bidireccional:** ambas vistas operan sobre los mismos
     identificadores, parámetros, relaciones y geometría; los cambios de una se
     reflejan en la otra.
  4. **Comandos comunes:** ambas vistas usan las operaciones y validaciones del
     núcleo BIM; ninguna modifica directamente la topología constructiva.
  5. **Estados desacoplados:** cada vista mantiene cámara, selección,
     herramientas y configuración visual propios, sin duplicar el modelo.
  6. **Coherencia transaccional:** sesión única, escritor serializado, comandos
     y transacciones; `ChangeSet` para cambios confirmados, Undo/Redo,
     previsualizaciones temporales y derivaciones identificadas por revisión,
     descartando resultados obsoletos.
  7. **Migración gradual:** BIM-2 incorpora sesión documental y edición 2D;
     BIM-4 incorpora edición 3D. El editor heredado no es requisito ni puerta
     de paridad; solo se conserva temporalmente por necesidad demostrable. No
     se exige paridad funcional ni convivencia de dos modelos; sin reescritura
     completa.
- **Condición de alcance:** D10 es una decisión arquitectónica; no declara
  funcionalidades implementadas ni autoriza código, dependencias o Gradle.
  D1–D10 aprobadas en aquel momento; D11 pendiente entonces (aprobada después
  el 22/12/2026). La precisión de transición v1.12 sustituye cualquier
  requisito previo de conservar el editor hasta paridad BIM-2.
- **Detalles técnicos propuestos (NO aprobados):** nombres/APIs/clases de
  sesión, `CommandDispatcher`, comandos, `ChangeSet`/historial y deltas,
  estados de vista y su persistencia/aislamiento, escenas/render,
  planificador/cola de concurrencia, integración con
  `ProjectTaskScheduler`/`ProjectWriteGuard`/autosave, cacheados/mecanismos de
  derivación asíncrona y descarte de obsoletos, extracción incremental del
  legado y feature flag, UI/comandos 2D/3D concretos, pruebas y rendimiento.
  Ninguno forma parte de la decisión aprobada ni debe presentarse como aprobado.
- **Alcance preservado (en aquel momento):** D11 seguía pendiente (registro
  histórico; aprobada después el 22/12/2026); D1/D2/D3/D4/D5/D6/D7/D8/D9/D10
  aprobadas en su alcance arquitectónico; F6.5 parcialmente completada y
  F6.6–F6.12 absorbidas por D2 sin implementación; sin cambios de código,
  dependencias, módulos, workflows, tags ni releases. Publicación exclusivamente
  documental en `main` con `[skip ci]` y verificación posterior de ausencia de
  workflows/APK.

### Precisión documental D11 — Propuesta de geometría constructiva 3D v1 (2026-12-22, registro histórico previo a la aprobación; solo documentación; sin implementación)
- **Registro histórico:** esta sección conserva la precisión de D11 cuando aún
  estaba pendiente de aprobación. **D11 fue aprobada después el 22/12/2026 (ver
  «Registro de aprobación de D11»); su alcance aprobado es el aquí precisado.**
- **Estado en el momento de esta precisión:** **D11 pendiente de aprobación expresa.** Se precisa su
  propuesta en `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.11, §0.1.1, §4.1,
  §4.3, §4.4, §6.2, §8.11, §8.12, §8.13) y se sincroniza en `AGENTS.md`,
  `docs/PLAN_EDITOR_2D.md` y este documento; **sin implementación, pruebas,
  cambios de Gradle/dependencias/módulos/workflows ni APK**. Estado vigente
  verificado: `main` =
  `524dee7fd651e1e512c55a9b460f285d5198b532` (`docs: aclarar escenas derivadas
  de solo lectura y vistas editables D10 [skip ci]`), sincronizado con
  `origin/main`; esta precisión se publica en el commit posterior con
  `[skip ci]`.
- **Alternativa 1 mantenida:** geometría constructiva propia en Kotlin/JVM
  (`:geometry` puro) y JTS 1.20.0 encapsulado solo para 2D; `Double`,
  milímetros internos y tolerancias centralizadas (`GeometryTolerances`);
  determinismo por ID. Sin `SolidKernel` abstracto sin consumidor real ni
  OCCT/Manifold o dependencias nativas en v1. Excluidos de D11/BIM v1:
  B-rep general, booleanas 3D generales, malla libre e interoperabilidad IFC
  (fuera de D11).
- **Alcance arquitectónico v1 e implementación gradual:** muros verticales,
  huecos, espacios, losas, pilares, cubiertas y escaleras paramétricas;
  componentes declarativos conforme a D7. Implementación gradual **BIM-3**
  (muros verticales, huecos y espacios con derivación 3D), **BIM-5** (losas,
  pilares, cubiertas y escaleras paramétricas) y **BIM-6** (componentes
  declarativos D7), sin crear fases ni cambiar la numeración; **BIM-0** valida
  encuentros 3D y límites geométricos/validez antes de implementar.
- **Encuentros 3D:** bandas Z y perfiles 2D activos por banda; contempla
  encuentros L/T/cruzados/oblicuos, distintas bases y alturas, `baseOffsetMm`,
  terminaciones y huecos próximos; sin solapes silenciosos, con diagnóstico y
  fallback marcado, nunca una unión presentada como correcta.
- **Validez geométrica e identidad:** sólidos cerrados y válidos cuando
  corresponda, sin degeneraciones ni autointersecciones no admitidas, con
  volúmenes finitos y positivos cuando proceda; identidad semántica por IDs BIM
  (nunca índices de malla); los fallbacks diagnósticos no pueden usarse como
  geometría válida para mediciones ni cálculos.
- **Límites geométricos precisos (sin «básico» ambiguo):** espacio =
  extrusión vertical de contorno planar simple entre `zBaseSpace`/`zTopSpace`
  según D5 (fórmulas concretas pendientes); losa/suelo = prisma horizontal de
  espesor constante finito positivo sobre contorno simple con huecos simples
  opcionales; pilar = prisma recto vertical rectangular o circular; cubierta =
  plana o inclinada de un único faldón sobre contorno simple con
  pendiente/alero/espesor constantes; escalera = composición de peldaños y
  descanso prismáticos rectos, sin compensados/curvos ni caracol; sin booleanas
  3D generales; variantes y validaciones exactas pendientes de BIM-0/BIM-5.
- **Alcance preservado (en aquel momento):** D1–D10 aprobadas sin cambios; se
  respetan D2, D7, D8 y D9; D11 seguía pendiente de aprobación expresa
  (aprobada después el 22/12/2026, ver «Registro de aprobación de D11»); los
  detalles concretos no definidos se mantienen identificados como pendientes;
  sin cambios de código,
  dependencias, módulos, workflows, tags ni releases y sin cambiar el roadmap
  más allá de aclarar el reparto gradual y la validación de casos en BIM-0.

### Norma de ingeniería KDoc y estado D12 (2026-12-22, solo documentación; sin implementación)
- **Estado:** **norma de ingeniería/documentación de código, no una decisión
  arquitectónica**. No modifica D1–D11 (aprobadas en su alcance arquitectónico;
  D11 aprobada el 22/12/2026 con contratos y detalles técnicos pendientes), D12
  (resuelta documentalmente) ni el roadmap; sin cambios de
  código, dependencias, Gradle, módulos, workflows ni APK. Registro de la
  actualización realizada con base `main` =
  `745d4d12322a3a89198c25b64d946904bbe739e7` (`docs: precisar propuesta D11 de
  geometría constructiva 3D [skip ci]`), sincronizado con `origin/main`; estado
  vigente posterior en «Registro de aprobación de D11».
- **D12:** queda registrada como resuelta documentalmente (cierre documental de
  F6.5.1.2 y correcciones de estado, v1.1); no es una decisión arquitectónica
  ni se reabre. La deuda KDoc heredada del código legado (p. ej.
  `PlanDocumentDto` «esquema 4», `PlanCodec.encode` «esquema v3») queda
  identificada como **tarea técnica independiente, no bloqueante para BIM**,
  fuera de D12 y no ejecutada en esta actualización.
- **KDoc obligatorio en nuevo código Kotlin BIM:** todo código Kotlin nuevo de
  la trayectoria BIM debe documentarse con KDoc, especialmente contratos
  públicos y código de geometría (`:geometry`), operaciones BIM,
  parametrización, persistencia y transacciones. Debe documentar cuando sea
  relevante unidades (mm internos y mm²/mm³ si se derivan), coordenadas y
  sistema de referencia (mundo/niveles/datum), tolerancias (referencia a
  `GeometryTolerances`/`InteractionTolerances` y semántica del epsilon),
  invariantes, precondiciones, efectos (mutación, pureza/inmutabilidad,
  transacción atómica, Undo/Redo, determinismo/orden por ID) y errores,
  diagnósticos y rechazo/fallback.
- **Calidad:** el KDoc debe describir el comportamiento real, actualizarse en el
  mismo cambio que el código y evitar comentarios redundantes o especulativos;
  no se documenta como implementado lo que siga pendiente de aprobación. El
  código legado no se reescribe retroactivamente por esta norma. Detalle en
  `docs/BIM_ARCHITECTURE_V1.md` §0.1.2/§1.2 y `AGENTS.md` sección «Estándar de
  documentación de código (KDoc) — trayectoria BIM».

### Registro de aprobación de D11 (2026-12-22, estado documental; sin implementación)
- **Estado:** **D11 fue aprobada expresamente por el usuario el 22/12/2026 en su
  alcance arquitectónico** (alternativa 1 precisada: geometría constructiva
  propia en Kotlin/JVM y JTS 1.20.0 encapsulado solo para 2D; `Double`, mm
  internos y tolerancias centralizadas; muros verticales, huecos, espacios,
  losas, pilares, cubiertas y escaleras paramétricas; componentes declarativos
  conforme a D7; gradual BIM-3/BIM-5/BIM-6; encuentros 3D con bandas Z y
  perfiles 2D activos validados en BIM-0; sólidos cerrados/válidos con volumen
  finito positivo, identidad por IDs BIM y fallback no válido para mediciones o
  cálculos; límites geométricos precisos; sin `SolidKernel` abstracto,
  OCCT/Manifold/nativas, B-rep general, booleanas 3D generales, malla libre ni
  interoperabilidad IFC, fuera de D11). **D1–D11 quedan aprobadas en su alcance
  arquitectónico; no hay decisiones D pendientes de aprobación.** Los contratos
  y detalles técnicos no definidos de D3/D4/D5/D6/D10/D11 siguen pendientes de
  validación y desarrollo por fases; la aprobación no autoriza por sí misma
  implementación, código, dependencias ni cambios de Gradle. D12 permanece
  resuelta documentalmente y KDoc obligatorio para el nuevo código Kotlin BIM.
- **Alcance material:** solo actualización documental del estado de D11; no
  modifica su alcance ni D1–D10, ni código, Gradle, dependencias, módulos,
  workflows ni APK. Base verificada: `main` =
  `f22b283d6d99cd0d6df3fa5c64fb85e42eb7dc8a` (`docs: formalizar KDoc BIM y
  aclarar D12 [skip ci]`), sincronizado con `origin/main`; publicación posterior
  con `[skip ci]`. Los registros históricos previos a la aprobación se
  conservan.

### Documentación D6 — Separación de primitivas gráficas 2D (2026-12-22, solo documentación; sin implementación)
- **Estado:** **decisión arquitectónica D6 aprobada y documentada** en
  `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.10) y sincronizada en `AGENTS.md`,
  `docs/PLAN_EDITOR_2D.md` y este documento; **sin implementación, pruebas,
  cambios de Gradle/dependencias/workflows ni APK**. Estado vigente verificado:
  `main` = `4ce3aae181268e5def78ddfb472bd81620b561ca` (**BIM v1.9/D5 publicada**
  con `[skip ci]`, `total_count = 0` de workflows y sin APK); esta corrección
  documental de v1.10 se publica en el commit posterior con `[skip ci]`.
- **Decisiones aprobadas de D6:** separación entre elementos BIM y primitivas
  gráficas 2D: las primitivas gráficas 2D permanecen como geometría de
  dibujo/documentación 2D separada de los elementos BIM, con **persistencia
  diferenciada** respecto de ellos, sin mezclarse ni persistirse como entidades
  constructivas; **edición 2D** en el flujo de dibujo; **ausencia de sólidos
  3D** (no generan sólidos, volúmenes ni cantidades constructivas); **ausencia
  de modificaciones de topología** (son no topológicas; no alteran vértices,
  muros, huecos, habitaciones ni topología planar); y **ausencia de conversiones
  automáticas a elementos BIM**. Cualquier conversión explícita futura queda
  fuera de D6 y requerirá contrato propio.
- **Detalles técnicos propuestos (NO aprobados):** tipo/nombre y campos del
  modelo, DTO/serialización/versionado del formato nativo para la persistencia
  diferenciada (p. ej. `DraftingItem` es una propuesta); conjunto exacto de
  primitivas y campos (`PointElement`, `SegmentElement`, `RectangleElement`,
  `CircleElement`, `FillStyle?`); tratamiento de `FillStyle`/estilos como
  metadato de dibujo y no material constructivo; relación con nivel/capa/
  visibilidad/selección; render/hit-test/snapping/edición 2D; presencia o
  exclusión en vista 3D/leyenda/listados/exportación y textos de UI/i18n;
  mapeo de la futura importación legacy independiente; pruebas concretas.
  Ninguno de estos detalles forma parte de la decisión aprobada ni debe
  presentarse como aprobado; se concretarán y aprobarán antes de implementar.
- **Alcance preservado (en aquel momento):** D10/D11 seguían pendientes;
  D1/D2/D3/D4/D5/D6/D7/D8/D9 aprobadas en su alcance arquitectónico; F6.5
  parcialmente completada y F6.6–F6.12 absorbidas por D2 sin implementación; sin
  cambios de código, dependencias, módulos, workflows, tags ni releases.
  Publicación exclusivamente documental en `main` con `[skip ci]` y verificación
  posterior de ausencia de workflows/APK. (D10 se aprobó posteriormente en la
  corrección documental v1.11.)

### Documentación D5 — Extensión vertical de los espacios (2026-12-22, solo documentación; sin implementación)
- **Estado:** **decisión arquitectónica D5 aprobada y documentada** en
  `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.9) y sincronizada en `AGENTS.md`,
  `docs/PLAN_EDITOR_2D.md` y este documento; **sin implementación, pruebas,
  cambios de Gradle/dependencias/workflows ni APK**. Estado vigente verificado:
  `main` = `338e92e08a9114878c2af91569351e2cd2f67e57` (corrección documental de
  BIM v1.8/D4 publicada con `[skip ci]`, `total_count = 0` de workflows y sin
  APK); esta corrección documental de v1.9 se publica en el commit posterior con
  `[skip ci]`.
- **Decisiones aprobadas de D5:** el espacio dispone de extensión vertical con
  `LevelHeight` derivada de la altura del nivel (sin persistir una altura
  artificial) y, opcionalmente, `Unconnected(heightMm)` para declarar un valor
  propio. La extensión vertical del espacio es independiente de la de sus muros
  delimitadores: el espacio no hereda ni fuerza el rango vertical de los muros y
  los muros no se recortan, estiran ni desplazan para coincidir con el espacio.
  Las diferencias entre rangos verticales se señalan mediante diagnósticos
  derivados no bloqueantes, sin impedir la edición ni la existencia del espacio
  (un espacio puede ser deliberadamente más alto o más bajo, p. ej. doble altura,
  tabique bajo o cielo abierto). El núcleo BIM no aplica ajustes geométricos
  automáticos: no recorta, estira, desplaza ni asigna alturas automáticamente;
  el usuario resuelve explícitamente y no se modifican geometrías ni medidas en
  silencio.
- **Detalles técnicos propuestos (NO aprobados):** representación concreta y
  nombres de tipos/campos del modelo y DTO/serialización/versionado del formato
  nativo; plano base del espacio y fórmulas derivadas (p. ej. `baseLevelId`,
  `zBaseSpace = levels[baseLevelId].elevationMm`, `zTopSpace` según
  `LevelHeight`/`Unconnected(heightMm)`); identificadores, mensajes, tolerancia
  vertical y agrupación de diagnósticos (`SPACE_VERTICAL_*` y
  `VERTICAL_MATCH_MM = 1e-4 mm` son propuestas); casos concretos de invalidez
  dura; cálculo/representación de volumen y superficies y convenciones
  brutas/netas; futura referencia a forjado/cubierta; UI/listados y pruebas.
  Ninguno de estos detalles forma parte de la decisión aprobada ni debe
  presentarse como aprobado; se concretarán y aprobarán antes de implementar.
- **Alcance preservado (en aquel momento):** D6/D10/D11 seguían pendientes;
  D1/D2/D3/D4/D5/D7/D8/D9 aprobadas en su alcance arquitectónico; F6.5
  parcialmente completada y F6.6–F6.12 absorbidas por D2 sin implementación; sin
  cambios de código, dependencias, módulos, workflows, tags ni releases.
  Publicación exclusivamente documental en `main` con `[skip ci]` y verificación
  posterior de ausencia de workflows/APK. (D6 se aprobó posteriormente en la
  corrección documental v1.10.)

### Documentación D4 — Posición vertical de los huecos (2026-12-22, solo documentación; sin implementación)
- **Estado:** **decisión arquitectónica D4 aprobada y documentada** en
  `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.8) y sincronizada en `AGENTS.md`,
  `docs/PLAN_EDITOR_2D.md` y este documento; **sin implementación, pruebas,
  cambios de Gradle/dependencias/workflows ni APK**. Estado vigente verificado:
  `main` = `338e92e08a9114878c2af91569351e2cd2f67e57` (BIM v1.8/D4 publicada en
  `f4a5063` y corrección documental posterior en `338e92e` con `[skip ci]`,
  `total_count = 0` de workflows y sin APK); esta corrección documental de v1.9
  se publica en el commit posterior con `[skip ci]`. **D4 publicada; no está
  pendiente** (solo lo están los detalles de implementación de abajo).
- **Decisiones aprobadas de D4:** `sillHeightMm` relativo a la base real del
  muro anfitrión `zBase = level.elevationMm + wall.baseOffsetMm` (incluye
  `baseOffsetMm`), no al datum del nivel; no se persiste Z absoluta. Puertas y
  pasos con `Defined(0)` explícito; ventanas con alféizar explícito; datos
  antiguos sin valor como `UNSET` (sin inventar alféizar, conservando apertura y
  símbolo 2D). `UNSET` no se admite en huecos nuevos. El núcleo BIM valida
  límites (`sillHeightMm` finito y `>= 0`, `heightMm > 0`,
  `sillHeightMm + heightMm <= zTop - zBase` con tolerancia geométrica
  explícita) y compatibilidad; según el tipo de modificación, rechaza la
  operación o emite un diagnóstico. Conservación de la posición relativa:
  cambiar `baseOffsetMm` desplaza muro y huecos juntos sin reinterpretar
  `sillHeightMm`; cambiar altura/extensión/nivel conectado u otra propiedad del
  rango vertical revalida todos los huecos. Prohibidas las modificaciones
  geométricas silenciosas (sin recorte, ajuste, clamp ni alféizar por defecto).
- **Detalles de implementación propuestos (NO aprobados):** representación
  concreta y nombres de tipos/campos del modelo, DTO/serialización/versionado
  del formato nativo (D3), identificadores y mensajes exactos de diagnóstico
  (los nombres citados `OPENING_VERTICAL_UNSET`/`OPENING_VERTICAL_OUT_OF_WALL`
  son propuestas), valor literal/constante de la tolerancia, criterio concreto
  de qué modificaciones rechazan la operación y cuáles emiten diagnóstico,
  tratamiento/representación 3D de huecos antiguos `UNSET` (propuesta
  pendiente: p. ej. no generar sólido/recorte 3D y diagnosticar hasta definir el
  alféizar), flujo/UI guiada, representación en listados/exportación, mapeo
  concreto de `HostOpeningRequest` y pruebas concretas. Ninguno de estos
  detalles forma parte de la decisión aprobada ni debe presentarse como
  aprobado; se concretarán y aprobarán antes de implementar.
- **Alcance preservado (en aquel momento):** D5/D6/D10/D11 seguían pendientes;
  D1/D2/D3/D4/D7/D8/D9 aprobadas en su alcance arquitectónico; F6.5 parcialmente
  completada y F6.6–F6.12 absorbidas por D2 sin implementación; sin cambios de
  código, dependencias, módulos, workflows, tags ni releases. Publicación
  exclusivamente documental en `main` con `[skip ci]` y verificación posterior
  de ausencia de workflows/APK. (D5 se aprobó posteriormente en la corrección
  documental v1.9.)

### Documentación D3 — Formato BIM nativo y persistencia (2026-12-22, solo documentación; sin implementación)
- **Estado:** **decisión arquitectónica D3 aprobada y documentada** en
  `docs/BIM_ARCHITECTURE_V1.md` (revisión v1.7) y sincronizada en `AGENTS.md`,
  `docs/PLAN_EDITOR_2D.md` y este documento; **sin implementación, pruebas,
  cambios de Gradle/dependencias/workflows ni APK**. Base verificada antes de la
  corrección documental: `main` =
  `1354674d6022433766cc853eb1008935007bdd67` (**BIM v1.7 publicada** con
  `[skip ci]`, `total_count = 0` de workflows y sin APK); esta corrección
  documental se publica en el commit posterior con `[skip ci]`.
- **Decisiones aprobadas de D3:** formato BIM nativo **desde cero**, **sin
  migración ni compatibilidad legacy**; la carga nativa no lee ni migra
  `laserplan-plan` v1–v5; identificación de formato y versión; persistencia
  offline con guardado atómico, recuperación, backups e integridad; objetos
  paramétricos, parámetros, relaciones y versiones como datos persistentes;
  geometría derivada reconstruible; y futura importación legacy independiente,
  explícita y sujeta a diseño/aprobación propios.
- **Detalles técnicos propuestos (NO aprobados):** nombre/identificador interno
  del formato y versión inicial, esquema de campos/DTOs y serialización,
  algoritmo y alcance de integridad, procedimiento concreto de escritura atómica
  (p. ej. temporal + `flush`/`fsync` + `ATOMIC_MOVE` + `fsync` de directorio),
  disposición/nombres de principal/backup/autoguardado, selección de carga por
  identidad/generación/secuencia, política de retención/recuperación, conjunto
  exacto de derivados excluidos y pruebas concretas. Ninguno de estos detalles
  forma parte de la decisión aprobada ni debe presentarse como aprobado; se
  decidirán y aprobarán antes de implementar.
- **Alcance preservado (en aquel momento):** D4/D5/D6/D10/D11 seguían
  pendientes; D1/D2/D3/D7/D8/D9 aprobadas en su alcance arquitectónico; F6.5
  parcialmente completada y F6.6–F6.12 absorbidas por D2 sin implementación; sin
  cambios de código, dependencias, módulos, workflows, tags ni releases.
  Publicación exclusivamente documental en `main` con `[skip ci]` y verificación
  posterior de ausencia de workflows/APK. (D4 se aprobó posteriormente en la
  corrección documental v1.8.)

### F6.4 — Edición CAD: selección múltiple, transformar y modificar (2026-12-20, cerrada y validada físicamente)

- **Estado:** completada y cerrada; publicada en `main` en el commit
  `16dbec5479400982aacf12418a12bd31c036b410` (`feat(edicion): implementar F6.4
  selección múltiple, transformar y modificar`), sincronizada con
  `origin/main`; sin tags ni releases. **Verificada por CI oficial, APK
  oficial verificado y validación física del usuario confirmada (2026-12-20);
  F6.4 cerrada.** Auditorías de cierre DeepSeek + Nemotron 3.5 Super VL:
  **APTO** sin bloqueantes. Persistencia sin cambios (esquema v3), sin
  dependencias ni módulos nuevos, sin cambios en RAW_UNION/JTS.
- **Evidencia CI oficial:** run **`50679102587`** (`success`, workflow
  `LaserPlan Android CI`, evento `push` a `main`, 2026-12-20T20:58:48Z –
  21:04:20Z), job **`156380406603`** "Build, tests and APK" (5m23s,
  20:58:56Z–21:04:19Z), pasos `Run unit tests, lint and build debug APK` y
  `Upload debug APK` en `success`; `BUILD SUCCESSFUL in 4m 37s` con
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug`. Artefacto `LaserPlan-debug` ID **`17387054014`**
  (14.156.395 bytes, digest ZIP
  `sha256:d88be5b1fe594b8171af485305b3afbf57ff3fac38cc6e431488ef7786298e02`,
  creado 2026-12-20T21:04:16Z, expira 2027-01-03T21:04:15Z; descarga y
  `unzip -t` correctos). APK `app-debug.apk` 14.893.230 bytes, SHA-256
  `c5357da66f8f8e1d94511fb64771e3a1df3fe93e8eed8668f82dea5061ea1a2e`,
  `unzip -t` correcto, paquete `com.personal.laserplan` versión `0.1.0`
  (`versionCode=1`, compileSdk 37, minSdk 26, targetSdk 36), firma V2 Android
  Debug (certificado SHA-256
  `9e9f7e714fea3bc22fa8a27ec5eda0293aecabd30127f59899931b7a8aa3be81`),
  4 assets `assets/third_party/` presentes. Nota: el commit documental
  posterior que registra esta evidencia no fue probado por la ejecución CI de
  `16dbec5`.
- **F6.4.1 Selección múltiple:** `Selection.Multiple(ids)` con IDs únicos y
  normalización a simple/`None`; submodo `EditorMode.SELECT_MULTIPLE` en
  catálogo (`Editar → Seleccionar → Múltiple`, `AVAILABLE`); toque alterna
  pertenencia sin lazo; `normalizeSelection` filtra IDs inexistentes, ocultos
  o bloqueados; resaltado renderizado de todos los elementos; panel de
  recuento sin campos ficticios; accesibilidad con plural
  `selection_multiple`; Eliminar en múltiple se rechaza (sin borrado múltiple).
- **F6.4.2 Transformar:** `CadTransformPlan` (`:geometry`) implementa
  `move`, `copy`, `rotate` y `mirror` con cierre determinista de vértices,
  paredes, huecos, habitaciones y cotas; rotación CCW en mm; simetría invierte
  `referenceFace` de huecos y `WallFaceRef` de cotas en paredes reflejadas;
  copia de habitación incluye paredes/vértices/huecos y número nuevo, copia de
  pared incluye vértices/huecos, cotas solo si sus anclas se copian; rechazo
  atómico de intersecciones/solapes/duplicados/cotas que pasen de `OK` a no
  `OK`/capas bloqueadas/niveles mezclados. `RectangleElement` no admite
  rotaciones/simetrías no axis-aligned: se rechazan sin cambios. Herramientas
  de panel propio (Aplicar/Cancelar vía salida) y un comando Undo/Redo.
- **F6.4.3 Modificar:** `CadModifyPlan` (`:geometry`) implementa `trim`,
  `extend` y `offset` sobre paredes y segmentos con intersección real,
  conservación física de huecos y anclas, propagación a paredes incidentes y
  contornos de habitaciones, división topológica de pared de corte interior y
  rechazo atómico de huecos afectados, cotas inválidas, intersecciones no
  resueltas y capas bloqueadas. Desfase crea copia paralela sin modificar el
  original.
- **Aplicación/UI:** casos de uso e intents `MoveSelection`, `CopySelection`,
  `RotateSelection`, `MirrorSelection`, `TrimElement`, `ExtendElement`,
  `OffsetElement`; `EditorViewModel` con selección múltiple, herramientas de dos
  toques para Recortar/Alargar, desfase con distancia numérica, paneles
  `EDIT_TRANSFORM`/`EDIT_MODIFY`, HUD activo, `BackHandler`/Escape y strings
  accesibles. Catálogo actualiza solo estas modalidades a `AVAILABLE`; el resto
  de planificadas permanece `PLANNED`.
- **Pruebas:** `:geometry:test` **389/389** y `:app:testDebugUnitTest`
  **387/387** (verificadas en CI oficial `50679102587`; antes también en local
  con `--offline`); nuevas pruebas `CadTransformPlanTest` (7),
  `CadModifyPlanTest` (8), `EditorF64Test` (5) y `EditorF64UiPolicyTest` (2),
  más adaptación de `EditorNavigationTest`. `:app:lintDebug` sin errores (11
  avisos preexistentes) y `:app:assembleDebug` correcto en CI oficial.
- **Cierre:** validación física del usuario confirmada (2026-12-20) con el APK
  oficial `LaserPlan-debug` ID `17387054014`; no hay pendientes funcionales ni
  de CI/APK.
- **Nota de continuidad:** el commit documental posterior `91f179f` fue
  verificado por CI oficial run `50680064002` (`success`).

### Especificación gráfica arquitectónica 2D y diseño técnico F6.5.1.1 (2026-12-20, Etapa A aprobada; implementación local posterior 2026-12-21)

- **Estado:** documentación actualizada en
  `docs/ARCHITECTURAL_GRAPHICS_SPEC.md` con decisiones arquitectónicas
  aprobadas D-B1/D-L1/D-H1/D-H2/D-E1/D-V1 (§6.0) y **diseño técnico de
  F6.5.1.1 aprobado con T1–T7 en §8 (Etapa A)**: contratos de tokens/estilos
  dp/sp/paper con `ScreenMetrics` y sin LOD; vista derivada `WallCutGeometry`
  con cobertura completa, recorte pared–huella, sin recortes parciales,
  slivers, fallback determinista, frontera atribuida, composición del vacío y
  selección/hit-test; validación D-H1 con tolerancia 1e-4 mm, rechazo atómico
  y rechazo en carga de proyectos conflictivos; símbolos D-B1/D-V1; T3 esquema
  v4 mínimo `frameDepthMm: Double?` con migración v3→v4 null para ventanas
  existentes; T5 `GraphicStyleResolver` puro en `:app`, clamp 0,75–4 dp, sin
  migrar cotas F4 ni primitivas; T6 ventanas nuevas con marco válido explícito
  y legacy sin marco conservando símbolo simplificado; T7 alcance y
  nomenclatura F6.5.1.1. Criterios §8.9, matriz §8.11, riesgos §8.12.
  **Aprobado en diseño en aquel trabajo documental (sin cambios de código,
  pruebas, persistencia ni Gradle entonces); su implementación local posterior
  se registra en la sección F6.5.1.1 anterior.**
- **Decisiones aprobadas (§8.10):** T1–T7 incorporadas como acuerdo del
  usuario; no quedan decisiones pendientes de aprobación para el diseño.
- **Decisiones diferidas fuera de F6.5.1.1:** configuración editable de
  puertas y tipologías, etiquetas/alzados, cotas F4 y primitivas al resolutor,
  listados, exportación DXF/SVG/PDF, suelos/cubiertas/pilares/escaleras,
  preferencias, SNAP configurable, línea de ubicación de paredes, tema oscuro,
  3D y resto de F6.5 (no existe F6.5.4 definida).
- **Estado de habilitación (registro histórico):** el diseño quedó aprobado el
  2026-12-20 y su implementación se autorizó posteriormente; el resultado se
  registra en la sección siguiente, verificada en CI oficial y posteriormente
  cerrada tras validación física del usuario. F6.5.1.2 se abordó como subfase
  siguiente y quedó cerrada (ver sección «F6.5.1.2»).

### F6.5.1.1 — Implementación y publicación T1–T7 (2026-12-21; cerrada y validada físicamente)

- **Estado:** completada y cerrada. Implementación publicada en `main` en el
  commit `bc46f4ddca1ccc664cbf8cffe0941d816b510899` (`feat(huecos): implementar
  F6.5.1.1 recorte derivado, marcos y estilos gráficos`), sincronizada con
  `origin/main`; commit documental de evidencias `cec2521`. **Sin merge, tag,
  release, ramas ni worktrees nuevos**. Tras las auditorías se corrigieron
  **B-1** (frontera recortada incluía interfaces internas entre propietarios),
  **I-1** (relleno fallback `EvenOdd` producía huecos en solapes L/T) e
  **I-2** (diálogo real de ventana sin prueba), además de los seguimientos de
  `CUTOUT_FAILED`, adaptador, precondicionado de capa, contención de caché,
  rendimiento 200+50, colapso de aristas cortas y documentación/limpieza.
  Verificada en CI oficial y **validada físicamente por el usuario**; F6.5.1.1
  cerrada.
- **Evidencia CI oficial (2026-12-21):** run **`50859480057`** (`success`,
  workflow `LaserPlan Android CI`, evento `push` a `main`, 2026-12-21T17:35:28Z
  – 17:41:58Z), job **`156977188611`** "Build, tests and APK" (6m22s,
  17:35:36Z–17:41:58Z), pasos `Run unit tests, lint and build debug APK` y
  `Upload debug APK` en `success`; `BUILD SUCCESSFUL in 5m 29s` con
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug`. Artefacto `LaserPlan-debug` ID **`17463114597`**
  (ZIP 14.235.736 bytes, digest SHA-256
  `0480a00a177e9a211050e87f11206d3ed76d3314f2216d22016e34c18aaf652e`,
  creado 2026-12-21T17:41:55Z, expira 2027-01-04T17:41:53Z; descarga y
  `unzip -t` correctos). APK `app-debug.apk` 14.978.893 bytes, SHA-256
  `2b144e281fc4e8d286b9ccbf29f6ebc4beb6e4e8ef956d77d6edf8b7f67a56b3`,
  `unzip -t` correcto, paquete `com.personal.laserplan` versión `0.1.0`
  (`versionCode=1`, compileSdk 37, minSdk 26, targetSdk 36), firma Android
  Debug APK Signature Scheme v2 (firmante único `C=US, O=Android, CN=Android
  Debug`, certificado SHA-256
  `85eef5d031f5a269bcc8a6f3ff8d8d5196bed4c710ef19201d67d9e125035b50`),
  4 assets `assets/third_party/` presentes. El commit documental posterior que
  registra esta evidencia no está probado por esta ejecución CI.
- **Archivos principales nuevos:** `:geometry`
  `OpeningValidation.kt`, `CutGeometryCleanup.kt`, `WallCutGeometry.kt`
  (incluye `WallCutCache` y `boundaryLoops`), `OpeningSymbols.kt`; `:app`
  `editor/graphics/GraphicsTokens.kt` (`ScreenMetrics`, roles/tokens/estilos/
  orden de dibujo y `WallFillPolicy`). Pruebas nuevas: `OpeningValidationTest`,
  `OpeningSymbolGeometryTest`, `WallCutGeometryTest`,
  `PlanPersistenceV4Test`, `GraphicsStyleResolverTest`, `WallFillPolicyTest`,
  `EditorF6511Test`, `F6511ProjectPersistenceTest`, `EditorF6511UiTest`.
- **T1/T5:** tokens dp/sp/papel con `ScreenMetrics` saneado; resolutor puro
  `GraphicStyleResolver` sin Android; precedencia D-L1 y clamp 0,75–4 dp;
  materiales/tramas/alpha `0x40`; estados selección/preview/fallback/locked
  como overlay no imprimible; sin LOD; `EditorUiState.fontScale` no persistido;
  Canvas consume tokens para rejilla, habitaciones, pared/recorte, símbolos,
  etiquetas, grips, selección/preview/fallback; **cotas F4 y primitivas
  genéricas no migradas** y con sus pruebas previas conservadas.
- **T2/D-H1:** `OpeningValidation` rechaza solapes/contigüidad con separación
  `<= 1e-4 mm` en misma pared/nivel (incluidos huecos ocultos/en capa
  bloqueada), de forma atómica en `FloorPlan.addOpening`, `validatePlan` y
  todas las rutas transaccionales; carga v1–v4 conflictiva rechazada con
  `PlanValidationException` sin alterar archivo ni proyecto activo; error
  localizado `error_overlapping_openings`; sin unión booleana de huellas.
- **T3:** esquema v4 (`CURRENT_SCHEMA_VERSION = 4`) con
  `WallOpeningElement.frameDepthMm: Double?` y `OpeningDto.frameDepthMm`;
  migración contigua v1→v2→v3→v4 (v3→v4 añade `frameDepthMm: null` a huecos
  existentes); validación de carga y round-trip; rechazo de campos
  desconocidos/faltantes, corrupción, truncado y versión futura; sin campos de
  puerta.
- **T4:** `WallCutGeometry`/`WallCutOutline`/`OpeningCut` puros con
  `boundaryLoops: List<BoundaryLoop>` (frontera visible de la unión recortada:
  exteriores y agujeros, `wallIds` atribuidos, **sin interfaces internas entre
  regiones propietarias**), huella compartida
  (`PlanGeometry.openingFootprint`), cobertura completa sin recorte parcial,
  comprobación de regiones de otras paredes, diferencia secuencial
  pared–huella dentro del adaptador JTS encapsulado (sin unión booleana de
  huellas), derivación de frontera recortada en el adaptador JTS
  (`cutUnionBoundaryRings`) solo con recortes aplicados y reutilización de
  `baseGeometry.boundaryLoops` sin recortes, limpieza de slivers
  (`CUTOUT_SLIVER_AREA_MM2 = 1e-4`), jambas deduplicadas, diagnósticos
  `CUTOUT_OPENING_NOT_CONTAINED/CONFLICT/FAILED/EMPTY_REGION` y
  `UNATTRIBUTED_BOUNDARY`, fallback determinista sin mutar modelo/RAW_UNION
  con `boundaryLoops` de la base y relleno `NON_ZERO` (`WallFillPolicy` puro),
  caché por revisión+ámbito con contención sostenida determinista sin cachear
  revisión inestable, precondicionado de visibilidad efectiva por capa
  documentado y probado, `HitTester` con vista recortada, `cutBoundarySegmentsForWall`
  como fuente única para render (normal/fallback), selección, resaltado y
  referencias, render con orden contractual/máscara de vacío/rejilla dentro
  del vacío y D-H2 oculto/bloqueado coherente. `boundarySegmentsForWall` de
  RAW_UNION permanece intacto.
- **T6/D-B1/D-V1:** `DOOR` determinista START/LEFT independiente de
  `referenceFace`, `PASSAGE` sin hoja, `WINDOW` legacy `frameDepthMm=null` con
  vidrio central y sin marco inventado, ventana nueva con marco explícito
  válido (diálogo sin valor por defecto, `SetOpeningFrameDepthUseCase`, campo
  en propiedades Completo), rechazo atómico de marco inválido o cambio de
  espesor que lo invalide y conservación del marco en transformaciones.
- **T7:** alcance y nomenclatura F6.5.1.1 respetados; sin puertas editables,
  etiquetas, listados, exportación, suelos/cubiertas/pilares/escaleras,
  preferencias, SNAP configurable, tema oscuro ni 3D; sin dependencias ni
  módulos nuevos.
- **Verificación local diagnóstica (NO evidencia oficial de CI):**
  ejecución local con `./gradlew :geometry:test :app:testDebugUnitTest
  :app:lintDebug :app:assembleDebug --offline` (entorno local) tras las
  correcciones B-1/I-1/I-2 y seguimientos: `:geometry:test` **432/432**
  pruebas (0 fallos), `:app:testDebugUnitTest` **415/415** pruebas (0 fallos),
  `:app:lintDebug` sin errores y `:app:assembleDebug` generó
  `app/build/outputs/apk/debug/app-debug.apk` local. Antes de las correcciones
  de auditoría, la ejecución local diagnóstica fue 425/425 y 411/411 con
  `BUILD SUCCESSFUL`; una repetición completa adicional previa sufrió timeouts
  intermitentes de Robolectric (`AppNotIdleException`/`waitForState`) en dos
  tests UI preexistentes sin cambios de lógica, por lo que no se usa como
  evidencia. No sustituye CI oficial, APK `LaserPlan-debug` ni validación
  física.
- **Auditoría independiente:** Nemotron 3.5 Super VL (revisor técnico auxiliar
  de solo lectura) emitió informe inicial con un hallazgo bloqueante HB-1
  (D-H2 no autónomo en `WallCutResolver.resolve` al no filtrar
  `opening.visible`), corregido con filtro en `:geometry` y prueba pura nueva;
  su reauditoría previa dio APTO. La auditoría final posterior emitió **NO
  APTO** por **B-1** (`cutBoundarySegmentsForWall` devolvía interfaces internas
  de propietarios en lugar de la frontera visible de la unión recortada),
  **I-1** (`EvenOdd` en relleno fallback creaba huecos en solapes L/T) e
  **I-2** (diálogo real de `WindowFrameCreationDialog` sin prueba UI). Las
  tres correcciones se implementaron localmente con pruebas de regresión. La
  reauditoría independiente posterior confirmó estáticamente B-1/I-1/I-2 sin
  bloqueantes ni importantes de código; la auditoría final del diff antes de
  publicar fue **APTO estático** con observaciones menores no bloqueantes sobre
  integración visual de tokens en overlays secundarios y cobertura de pruebas;
  se atendió además la observación menor M-1 (pared con `polygons=[]` devolvía
  jambas como frontera de pared; ahora `cutBoundarySegmentsForWall` devuelve
  lista vacía y las jambas siguen en `OpeningCut.jambSegments` con prueba
  nueva).
- **Cierre:** validación física del usuario confirmada con el APK oficial
  verificado; **F6.5.1.1 cerrada**. Resto de F6.5 pendiente; F6.5.1.2 se abordó
  como subfase siguiente y quedó cerrada (ver sección siguiente).

### F6.5.1.2 — Puertas batientes configurables (2026-12-21/22, cerrada y validada físicamente)

- **Estado:** **completada y cerrada**. Implementación publicada en `main` en el
  commit `b7d75260e0bb8586e6f5c51a72dd5587cfdad497`, sobre la base `cec2521`;
  commit documental de auditoría `69ee2bf52af0a3dc8e4eacc56990e10447cfc655`; sin
  merge, tag, release, ramas ni worktrees nuevos; sin dependencias ni módulos
  nuevos. Auditada como **APTO** para publicar con observaciones menores no
  bloqueantes; verificada por CI oficial (run `50915316938`, job
  `157170151331`, `success`; artefacto `LaserPlan-debug` ID `17488655167`,
  14.250.281 bytes, digest
  `sha256:4ec4624b2905b970e01e5dd5ce13860154c75f681b3ba84152374acae842b66a`,
  creado 2026-12-21T22:37:49Z, expira 2027-01-04T22:37:48Z; metadatos
  verificados por API, sin descargar/descomprimir el APK en esta actualización)
  y **validada físicamente por el usuario** (constancia registrada 2026-12-22).
  El commit documental `69ee2bf` también tiene CI verde (run `50916402529`, job
  `157173823130`, artefacto `LaserPlan-debug` ID `17488316178`).
- **Contrato implementado:**
  - `DoorConfig(hinge: DoorHinge {START, END}, swing: DoorSwing {LEFT, RIGHT})`
    en `WallOpeningElement`; obligatorio en `DOOR` y prohibido (`null`) en
    `WINDOW`/`PASSAGE` (invariante de construcción, `OpeningValidation`,
    `addOpening` y mapeador de persistencia). `DoorConfig.DEFAULT = START/LEFT`
    para puertas nuevas, reproduciendo el símbolo D-B1 previo.
  - Semántica local: eje inicio→fin; `LEFT` = normal izquierda; pivote en la
    cara de pared del lado de giro sobre la jamba de bisagra; hoja cerrada
    hacia la jamba opuesta; hoja abierta perpendicular de longitud `widthMm`;
    arco de cuarto de círculo radio `widthMm` con sentido derivado del cruce
    de vectores. `referenceFace`/`FlipOpeningFace` no alteran el símbolo.
  - `reverseWall` intercambia bisagra y giro conservando físicamente pivote,
    hoja y arco; la simetría de pared conserva bisagra e invierte giro; mover,
    girar, copiar, dividir, recortar y alargar conservan configuración y
    posición física. RAW_UNION, `WallCutGeometry`, recortes, cotas y demás
    contratos permanecen intactos.
  - Persistencia v5: `OpeningDto.doorHinge`/`doorSwing` nullable;
    `PlanPersistence.CURRENT_SCHEMA_VERSION = 5`; migración explícita v4→v5
    asigna `START`/`LEFT` a puertas existentes y `null` a ventanas/pasos,
    rechaza `doorHinge`/`doorSwing` ya presentes en v4 y mantiene la cadena
    estricta v1→v5; round-trip exacto y validación de ambos campos juntos,
    enum válido, obligatorio en `DOOR` y prohibido en no-puertas.
  - App/UI: `SetOpeningDoorHingeUseCase`/`SetOpeningDoorSwingUseCase`
    transaccionales con `EditRecorder`/Undo-Redo; intents
    `SetOpeningDoorHinge`/`SetOpeningDoorSwing`; ViewModel con estados y
    errores localizados; propiedades Completo con controles accesibles
    (`Role.RadioButton`, 48 dp, descripción y estado seleccionado) solo para
    puertas; capas bloqueadas rechazan atómicamente.
- **Archivos principales:** `:geometry` `WallOpeningElement.kt`,
  `OpeningSymbols.kt`, `OpeningValidation.kt`, `FloorPlan.kt`,
  `TopologyEditor.kt`, `CadTransformPlan.kt`, `OpeningDto.kt`, `PlanCodec.kt`,
  `PlanDtoMapper.kt`, `PlanPersistence.kt`; `:app` `EditorUseCases.kt`,
  `EditorIntent.kt`, `EditorViewModel.kt`, `EditorPropertySheetPolicy.kt`,
  `EditorScreen.kt`, `EditorErrorMessages.kt`, `strings.xml`.
- **Pruebas locales diagnósticas (histórico, no evidencia oficial de CI):**
  `./gradlew :geometry:test :app:testDebugUnitTest :app:lintDebug
  :app:assembleDebug --offline`: `:geometry:test` **447/447**, `:app:testDebugUnitTest`
  **424/424**, 0 fallos/errores/omisiones; `:app:lintDebug` sin errores (11
  advertencias preexistentes: `OldTargetApi`, `DataExtractionRules`,
  `MissingApplicationIcon` y 8 `UnusedResources`); `:app:assembleDebug`
  correcto con APK Debug local de 15.569.813 bytes. Nuevas pruebas:
  `DoorConfigTest` (9: cuatro combinaciones en paredes horizontal/vertical/
  diagonal, invariancia física de `reverseWall` y simetría, mover/girar/copiar,
  dividir/recortar/alargar, defaults y rechazo, `FlipOpeningFace`, lado de
  giro), `PlanPersistenceV5Test` (6: round-trip v5, migración v4→v5, rechazo
  de campos door* en v4, validación estricta v5, campos desconocidos/versión
  futura/corrupción, cadena v1→v5), `EditorF6512Test` (6), `EditorF6512UiTest`
  (1 Compose/Robolectric) y `F6512ProjectPersistenceTest` (2). Adaptadas
  `OpeningSymbolGeometryTest`, persistencia v3/v4/niveles/capas y pruebas de
  proyecto al esquema v5. No sustituyen CI oficial, APK `LaserPlan-debug` ni
  validación física; la evidencia oficial es la CI de `b7d7526` (run
  `50915316938`).
- **Auditoría independiente (Nemotron 3.5 Super VL 120B, solo lectura):**
  dictamen final **APTO para publicar**, sin bloqueantes ni importantes; los
  hallazgos importantes propuestos (capa bloqueada en casos de uso,
  `splitWall`/`extendWall` y `DoorConfig`, capa bloqueada en
  `SetOpeningFrameDepthUseCase`) se contrastaron con el código como falsos
  positivos. Observaciones menores no bloqueantes conservadas como deuda:
  mensaje de estado impreciso al pulsar la opción de bisagra/giro ya
  seleccionada; KDoc obsoleto «esquema v3» en `PlanPersistence.encode`
  (preexistente; deuda KDoc heredada, tarea técnica independiente no bloqueante
  para BIM); huecos de cobertura (pared vertical en `reverseWall`,
  `splitWall`/`extendWall` con `hinge=START`, recuperación de autosave con
  puerta no-default y riesgo parcial de oráculo correlacionado en
  `DoorConfigTest`); registro documental del dictamen en el commit documental.
- **Limitaciones y deuda técnica:** solo puerta batiente de una hoja; quedan
  fuera doble hoja, corredera, plegable, vaivén, marco de puerta, etiquetas,
  alféizar, divisiones/correderas de ventana, listado de puertas/ventanas,
  creación de `PASSAGE` en UI y ampliación de hit a hoja/arco. El esquema v5
  no es legible por builds anteriores (avance de esquema documentado).
- **Cierre:** implementación y documentación publicadas, CI oficial y APK Debug
  verificados por metadatos, y validación física confirmada por el usuario
  (constancia registrada 2026-12-22); **F6.5.1.2 cerrada**. Resto de F6.5 y
  F6.6–F6.12 pendientes.

### F6.3 — Capas y materiales arquitectónicos (2026-12-20, cerrada y validada físicamente)

- **Estado:** publicada en `main` en el commit
  `28f644220f6006528fc98fdeab3a96778cded4f2` (`feat(capas): implementar capas
  y materiales F6.3`), sincronizada con `origin/main`; sin tags ni releases.
  **Verificada por CI oficial, APK oficial verificado y validada físicamente
  por el usuario; F6.3 cerrada.**
- **Evidencia CI oficial:** run **`50651701726`** (`success`, workflow
  `LaserPlan Android CI`, evento `push` a `main`, 2026-12-20T16:40:40Z –
  16:47:31Z), job **`156294505469`** "Build, tests and APK" (6m43s,
  16:40:48Z–16:47:31Z), pasos `Run unit tests, lint and build debug APK` y
  `Upload debug APK` en `success`; `BUILD SUCCESSFUL in 5m 52s` con
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug`. Artefacto `LaserPlan-debug` ID **`17376643415`**
  (14.077.753 bytes, digest ZIP
  `sha256:411e6f07aaa59bb57fddaf1d5c3674b5930eef48cfea4c9efb52b4931ed861d1`,
  creado 2026-12-20T16:47:26Z, expira 2027-01-03T16:47:24Z; descarga y
  `unzip -t` correctos). APK `app-debug.apk` 14.797.090 bytes, SHA-256
  `82e7564a3de515a163f886ff5667dcd7c03e57c909b6d474a27739888b3ac398`,
  `unzip -t` correcto, paquete `com.personal.laserplan` versión `0.1.0`
  (`versionCode=1`, compileSdk 37, minSdk 26, targetSdk 36), firma V2 Android
  Debug (certificado SHA-256
  `3164eaf0cff5a8fbe39a593e289b0f8fdf5456eb170d77a8ab1ef14611be3034`),
  4 assets `assets/third_party/` presentes. Nota: el commit documental
  posterior que registra esta evidencia no fue probado por la ejecución de CI
  de `28f6442`.
- **Verificación local diagnóstica previa (NO evidencia oficial):** `:geometry:test`
  **374/374**, `:app:testDebugUnitTest` **380/380** (con `--offline`),
  `:app:lintDebug` sin errores y `:app:assembleDebug` correcto.
- **Dominio `:geometry`:**
  - `LayerId` (`DEFAULT="default"`, `generate()`), `LayerElement` (`id`,
    `name`, `visible`, `locked`, `colorArgb` 32 bits, `lineWidthMm` > 0,
    `printEnabled`) y `LayerPlan` (crear/actualizar/eliminar/validar; capa
    predeterminada `Capa 0` protegida; rechazo de eliminación referenciada).
  - `MaterialId`, `MaterialElement` (`name`, `category`, `colorArgb`,
    `pattern: MaterialPattern`), `MaterialPlan` (sin materiales
    predeterminados; rechazo de eliminación referenciada).
  - `materialId: MaterialId?` explícito solo en `WallElement` y
    `WallOpeningElement`; `layerId = null` conserva ausencia explícita.
  - `GeometryModel` incorpora catálogos `layers`/`materials` bajo la misma
    revisión y transacción optimista; `add`/`updateMetadata`/`remove` validan
    referencias y bloqueo.
  - `TransactionCandidate` admite cambios/eliminaciones de capas y materiales,
    valida catálogos, referencias y guardia de bloqueo (`validateNoLockedLayerMutations`),
    con excepción acotada `allowLockedLayerMutationsForProjectLoad()` usada solo
    por la sustitución atómica de proyecto (`replaceModelState`).
  - `ElementStylePolicy` define visibilidad efectiva, bloqueo efectivo,
    filtros `visibleElements`/`interactiveElements` y estilo resuelto;
    `ElementStylePlan` realiza asignaciones transaccionales (`setLayer`,
    `setVisible`, `setMaterial` solo paredes/huecos) conservando geometría e
    IDs; `copyStyle` exhaustivo rechaza `TestOnlyTopologicalElement`.
  - `FloorPlan.addOpening` rechaza pared en capa bloqueada;
    `TopologyEditor.findCurrentWallCoveringPoint` incluye `materialId`;
    `splitWall`/`reverseWall`/huecos conservan `layerId` y `materialId` vía
    `copy`. `HitTester` y `SnapEngine` ignoran elementos con `visible=false`.
  - Pruebas nuevas: `LayerMaterialDomainTest` (6) y
    `PlanPersistenceLayersMaterialsTest` (6); adaptaciones en pruebas F1–F6.2
    por validación estricta de capas (helper `TestLayers.kt`).
- **Persistencia (esquema v3):** `CURRENT_SCHEMA_VERSION = 3`; raíz con
  `levels`, `layers`, `materials`, `elements`; nuevos `LayerDto`/`MaterialDto`;
  `materialId` nullable en `WallDto`/`OpeningDto`; claves estrictas. Migración
  explícita v2→v3: capa predeterminada determinista + capas sintetizadas para
  cada `layerId` no nulo heredado conservando ID exacto, `layerId = null`
  preservado, `materials: []`, `materialId: null`; cadena v1→v2→v3. Round-trip
  y `LoadedPlan`/`ProjectRepository`/`ProjectLibrary`/autosave verifican los
  cuatro estados (`elements`, `levels`, `layers`, `materials`).
- **Aplicación y UI:** `EditHistory` incorpora `LayerDelta`/`MaterialDelta`;
  `EditRecorder` captura los cuatro estados; casos de uso y `EditorIntent`
  para crear/editar/eliminar capas y materiales, alternar visibilidad/bloqueo y
  asignar capa/visibilidad/material. `EditorUiState` expone `layers`/`materials`
  y `planSnapshot` visible filtrado por nivel; hit/snap usan snapshot
  interactivo (visible y desbloqueado); `WallJoinCache` recibe el snapshot
  visible con invalidación por revisión. Gestor `LayerMaterialManagerDialog`
  en barra superior con iconos ojo/ojo tachado y candado/desbloqueado con
  descripciones accesibles; panel Completo con capa/visibilidad/material;
  render de paredes/huecos/primitivas/círculos/etiquetas usa color/grosor de
  capa y color de material sin alterar RAW_UNION; cadenas en `strings.xml`;
  `Listados → Materiales` sigue `PLANNED`.
  Pruebas nuevas: `LayerMaterialEditorTest` (5),
  `LayerMaterialProjectPersistenceTest` (3), `LayerMaterialUiTest` (1), con
  adaptación de `EditorPropertySheetPolicyTest` y pruebas de persistencia F6.1/F6.2
  al esquema v3.
- **Incidencias corregidas durante la implementación:** la carga de proyectos
  con capas bloqueadas + elementos fallaba con la guardia de bloqueo; se
  resolvió con bypass acotado exclusivo para sustitución atómica de proyecto
  (no para ediciones de usuario). Los tests heredados que usaban `LayerId`
  ad hoc se adaptaron creando capas explícitas (contrato F6.3 de referencias
  validadas).
- **Cierre F6.3:** validación física en dispositivo Android confirmada por el
  usuario; F6.3 cerrada. CI oficial y verificación de `LaserPlan-debug`
  completadas en run `50651701726`. Sin ramas ni worktrees nuevas; sin force
  push.

### F6.1 — Persistencia local versionada y ciclo de proyecto (2026-12-19, integrada en `main`, cerrada y validada físicamente)

- **Estado:** completada y cerrada; integrada en `main` (`837e247`) tras su
  publicación histórica en la línea de desarrollo (código
  `8f4d7f5a258ea40c099a60f98b96244efce13175`, base `0f1cb95`, F2–F5.2.3,
  worktree histórico `f6.1-integration`); sin tags ni releases.
  CI oficial histórica run **`50525653810`** (`success`, job `155900594343`
  "Build, tests and APK", 5m42s; `:geometry:test`, `:app:testDebugUnitTest`,
  `:app:lintDebug`, `:app:assembleDebug`, `BUILD SUCCESSFUL in 5m 18s`,
  `Upload debug APK`); evidencia vigente de `main` en `Estado actual`.
  Verificación local no oficial previa: `:geometry` **349/349** pruebas (336
  previas + 13 persistencia), `:app` no-UI **272/272** (224 previas + 48 F6.1:
  26 repositorio + 22 ciclo) y compilación completa de UI Compose exit 0.
  **Validación física Android confirmada por el usuario.**
- **Esquema v1 histórico y DTOs (`:geometry/persistence`; migrado a esquema
  vigente v2 con niveles en F6.2):** JSON estricto propio sin
  dependencias nuevas, determinista, con `project{name, savedAtEpochMs,
  projectId, generation}` y arrays actuales `vertices`, `walls`, `openings`,
  `rooms` (incluye `number`), `circles`/`rectangles` (con `fill` opcional),
  `points`, `segments` y `dimensions` (anclas `VERTEX`/`WALL_POINT`/`WALL_FACE`/
  `OPENING_EDGE`, orientación, offset, tier, chainId, generated). Se
  recalcula lo derivado (`axis`, `placement`, contornos, resolución de cotas);
  no se anticipan niveles/materiales/BLE. Validación completa, rechazo de
  corrupción/truncado/versión futura, migraciones contiguas v→v+1 y round-trip
  de todas las entidades F2–F5 (incluidas cotas huérfanas permitidas por el
  modelo).
- **Ciclo de proyecto (`:app/project` y `EditorViewModel`):**
  - `AtomicFileStorage` privado y sincronizado con escritura temporal +
    `fsync` + rename atómico (fallback `REPLACE_EXISTING`) + `fsync` de
    directorio best-effort; `writeAtomicGuarded` evalúa `AtomicCommitGate`
    justo antes del rename.
  - `ProjectRepository` con principal/copia/autoguardado, round-trip previo,
    publicación principal-first y copia best-effort (fallo de principal
    preserva principal y copia; fallo de copia preserva copia previa y
    principal nuevo), selección por `projectId`/`generation`/timestamp
    monótono, ignorando autosaves de otra identidad y sin modificar ficheros al
    cargar.
  - `AndroidProjectTaskScheduler` con un hilo de fondo FIFO y `Handler`
    principal, cierre ordenado (`shutdown` + espera acotada 2 s) sin descartar
    tareas aceptadas; `ProjectWriteGuard` cancela autosaves antes del commit en
    disco; `onCleared()` solo deja de publicar UI y permite terminar escrituras
    aceptadas; `latestAutosave` se libera con `compareAndSet`; fallos de
    `executeIo` revierten flags; carga exitosa resetea Undo/Redo, selección,
    borrador, arrastre, medición y previsualizaciones y reenlaza historial.
- **Pruebas:** `PlanPersistenceTest` (13, adaptado a entidades actuales),
  `ProjectRepositoryTest` (26) y `EditorProjectCycleTest` (22) con
  `AndroidProjectTaskScheduler` real + `QueueMainPoster`, reproduciendo
  destrucción del ViewModel con guardados pendientes, autosave bloqueado en
  curso durante `LoadProject`, puerta de confirmación en disco, backups,
  concurrencia, reinicios, reloj retrógrado y rechazo de scheduler. Se
  conservan sin regresiones las pruebas previas de `:geometry` y `:app`
  no-UI.
- **Documentación y worktrees:** se integró el WIP documental F6.0/F5.2.3 del
  worktree `raw-union-candidate` sin modificar ese worktree; `main` y los
  worktrees `LaserPlan-f1f2-candidate` y `LaserPlan-raw-union-candidate`
  permanecen intactos. Regla permanente añadida a `AGENTS.md`: verificar rama,
  worktree, commit base y estado Git antes de implementar cada fase.
- **Auditoría independiente (solo lectura, Nemotron):** sin hallazgos
  bloqueantes ni graves; se atendieron las observaciones aplicables: selección
  autosave/copia por generación también cuando difieren identidades (con aviso
  de autosave ajeno), rama defensiva en `load()` e invariantes documentadas
  sobre guardado manual FIFO previo a carga y verificación round-trip. Las
  cadenas F6.1 ya están externalizadas en `strings.xml` (la observación sobre
  textos inline correspondía al worktree antiguo de `main`).
- **Artefacto y APK oficiales (run `50525653810`):** artefacto
  `LaserPlan-debug` ID `17325510842`, 13.827.000 bytes, digest ZIP
  `sha256:5321cfbec1210aa98e44bdc57a2fbe1264679794a2f32551167bd802d60bfe98`;
  descarga y `unzip -t` correctos (`app-debug.apk` único). APK
  `app-debug.apk` 14.496.766 bytes, SHA-256
  `147d03b719034c23c46f31acee72734511ec7e8e4512a60ad99896e9a94bd088`,
  `unzip -t` correcto, paquete `com.personal.laserplan` versión `0.1.0`
  (`versionCode=1`, compileSdk 37, minSdk 26, targetSdk 36), firma V2 Android
  Debug (certificado SHA-256
  `724f190684e7e3860317cf7b25c1733be47fef26f4e0c5c40d05526d8beb7226`),
  assets `assets/third_party/` (4) presentes. El commit documental posterior
  que registra esta evidencia no fue probado por la ejecución CI de `8f4d7f5`;
  el código verificado permanece en `8f4d7f5`.
- **Riesgos/limitaciones:** fallback sin `ATOMIC_MOVE` sin atomicidad adicional;
  `fsync` de directorio best-effort; espera de cierre acotada (2 s) con tareas
  que continúan si se supera; ajustes de vista/zoom no persistidos; sin niveles/
  materiales/mediciones BLE. Validación física Android confirmada por el
  usuario; CI oficial base verificada en run `50525653810`, commit `8f4d7f5`;
  evidencia vigente en `Estado actual`.

### F6.1 ampliación — Gestión multiproyecto (2026-12-19, integrada en `main`, cerrada y validada físicamente)

- **Estado:** completada y cerrada; integrada en `main` (`837e247`) tras su
  publicación histórica (código `b39791e4a5047b7ce69a0325ceb4f7013ee567f8`,
  base `8aeab1c`, F6.1, worktree histórico `f6.1-integration`); sin tags ni
  releases. CI oficial histórica run **`50538117988`** (`success`, job
  `155939544059`, 6m58s; `:geometry:test`, `:app:testDebugUnitTest`,
  `:app:lintDebug`, `:app:assembleDebug`, `BUILD SUCCESSFUL in 6m 26s`,
  `Upload debug APK`); evidencia vigente de `main` en `Estado actual`.
  **Validación física Android confirmada por el usuario.** Verificación local
  no oficial previa: `:geometry` 349/349,
  `:app` no-UI 297/297 (11 `ProjectLibraryTest`,
  33 `EditorProjectCycleTest`, 27 `ProjectRepositoryTest`, 2
  `ProjectWriteGuardTest`) y UI/Robolectric `editor.ui` 63/63 (incluidos
  `ProjectManagementUiTest` 4/4 y los 10 flujos UI F5 adaptados al inicio),
  compilación UI Compose exit 0. Incluye `ProjectLibrary`, `ProjectScreens`, pantalla inicial sin
  apertura automática, menú único de carpeta, selector de proyectos, creación
  con nombre/identidad y diálogo de protección de cambios pendientes.
- **Almacenamiento multiproyecto (`ProjectLibrary`):** cada proyecto nuevo se
  guarda en `filesDir/projects/p-<sha256(projectId)>` con `project.plan`,
  `project.plan.bak` y `project.autosave` dentro, reutilizando sin cambios el
  motor F6.1 `ProjectRepository` (principal/copia/autosave, `projectId`,
  generación, timestamps monótonos, backup principal-first, round-trip previo
  y escritura atómica). La clave solo acepta `p-` + 64 hex o `legacy`; se
  rechazan claves inválidas/traversal y se ignoran directorios ajenos. Crear
  proyecto valida nombre no vacío, evita `projectId` duplicado, publica un
  principal vacío inicial y limpia el directorio si falla la escritura. El
  listado lee sin modificar ficheros, es determinista y expone proyectos con
  todos los ficheros dañados como no válidos sin ocultar los demás.
  Compatibilidad F6.1: los ficheros de la raíz (`project.plan` y compañía) se
  conservan y exponen como proyecto legado (`legacy`), conviviendo con los
  nuevos sin mezclar ni sobrescribir. Se añadió el aviso
  `BACKUP_FROM_OTHER_PROJECT` para diagnósticos de copia ajena.
- **Inicio y UI:** al arrancar se muestra la pantalla LaserPlan con «Nuevo
  proyecto» y «Cargar proyecto»; ningún proyecto se abre automáticamente y la
  pantalla inicial bloquea intents de edición/guardado. El selector carga la
  lista de forma asíncrona (nombre, fecha, fuente/aviso de recuperación,
  proyecto actual) y permite elegir proyectos válidos. En el editor, un único
  icono de carpeta sustituye al de guardado y abre Guardar proyecto / Cargar
  proyecto / Nuevo proyecto; el proyecto activo se identifica en la etiqueta
  accesible. Nuevo proyecto pide nombre visible.
- **Protección de cambios pendientes:** `hasUncommittedChanges` distingue
  cambios o estado recuperado no confirmados en el principal (aunque el
  autosave ya los haya protegido). Antes de cambiar o crear proyecto se
  muestra un diálogo modal con «Guardar y continuar», «Continuar sin guardar»
  y «Cancelar»; mientras está pendiente se bloquean ediciones. «Guardar y
  continuar» ejecuta en la misma tarea FIFO el guardado del proyecto anterior
  y después la carga/creación destino; si falla el guardado permanece el
  proyecto actual con marcas de cambios, y si falla el destino permanece el
  proyecto actual (ya guardado si correspondió). «Continuar sin guardar»
  invalida `ProjectWriteGuard`, cancela el autoguardado pendiente/en curso y
  cambia sin mezclar datos; «Cancelar» permanece en el proyecto actual.
- **Concurrencia y aislamiento:** cada tarea captura su repositorio/proyecto;
  la generación de sustitución descarta callbacks antiguos; cerrar el
  ViewModel mantiene el cierre ordenado del scheduler sin descartar escrituras
  aceptadas; un cambio fallido no altera el proyecto activo ni destruye
  ficheros. Se conservan las pruebas F6.1 de repositorio (27 con el nuevo
  diagnóstico de copia ajena) y se amplían las de biblioteca, ciclo,
  `ProjectWriteGuard` y UI/Robolectric. El diálogo de nombre de proyecto no
  tiene prueba Robolectric interactiva por el ciclo de foco/parpadeo del campo
  de texto bajo Robolectric; su creación/validación se cubre en ViewModel y
  biblioteca.
- **Auditoría independiente (solo lectura, Nemotron):** veredicto APROBADO
  CON OBSERVACIONES, sin bloqueantes ni graves. Observaciones aplicadas:
  limpieza de `pendingProjectAction` y error en salida temprana obsoleta de
  `applyProjectSwitchOutcome`, diagnóstico de copia ajena en `load()`, pruebas
  directas de `ProjectWriteGuard` y cobertura UI de guardado desde el menú
  carpeta y «Guardar y continuar». La doble escritura tras un guardado manual
  en vuelo se considera inofensiva por el orden FIFO y se documenta como
  límite menor.
- **Artefacto y APK oficiales (run `50538117988`):** artefacto
  `LaserPlan-debug` ID `17329819329`, 13.878.956 bytes, digest ZIP
  `sha256:f107f23708ba6af3a6141cd4669f58ee210843c1c8725aeeb2f7a13f9c1e2bc4`;
  descarga y `unzip -t` correctos (`app-debug.apk` único). APK
  `app-debug.apk` 14.556.938 bytes, SHA-256
  `38fa42f64d862b563deb1a0ca88234978d399263dddde20769f0f134b8ca82c4`,
  `unzip -t` correcto, paquete `com.personal.laserplan` versión `0.1.0`
  (`versionCode=1`, compileSdk 37, minSdk 26, targetSdk 36), firma V2 Android
  Debug (certificado SHA-256
  `07cd1daada493bc36c9bcb1d2462fd2a3013a6679666570a4800de6882de1156`),
  4 assets `assets/third_party/` presentes.
- **Riesgos/limitaciones:** sin renombrado/borrado/duplicado de proyectos ni
  orden manual del listado; los nombres visibles pueden repetirse (la
  identidad estable es `projectId`/clave y el selector muestra fecha/estado);
  el proyecto legado permanece en la raíz sin migración automática; límites F6.1
  heredados (fallback `REPLACE_EXISTING` sin atomicidad extra, `fsync` de
  directorio best-effort, espera de cierre acotada a 2 s, ajustes de vista/zoom
  no persistidos). Validación física Android confirmada por el usuario.

### F6.2 — Gestión de niveles (2026-12-19, integrada en `main`, cerrada y validada físicamente)

- **Estado:** completada y cerrada; integrada en `main` (`837e247`) tras su
  publicación histórica (código `e646b260897b58208d2f049172cb80f41b2a3d02`,
  base `93d3bca`, F6.1); sin tags ni releases. **CI oficial histórica run
  `50552154843` `success`** (job `155983443152` "Build, tests and APK",
  `2026-12-19T23:11:18Z`–`23:19:54Z`; `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`,
  `BUILD SUCCESSFUL in 7m 58s`, `Upload debug APK`). **Evidencia CI oficial
  vigente en `main`: run `50556242401` `success`, job `155996178757`,
  artefacto `LaserPlan-debug` ID `17337168252` (detalle en `Estado actual`).
  Validación física Android confirmada por el usuario; F6.2 cerrada.** Verificación
  local no oficial con Gradle offline: `:geometry:test` **362/362** pruebas
  (349 previas + 13 nuevas de niveles/aislamiento/persistencia),
  `:app:testDebugUnitTest` **371/371** (297 no-UI previas + 10 nuevas no-UI +
  63 UI previas + 1 UI nueva), `:app:lintDebug` sin errores y
  `:app:assembleDebug` correcto (APK local de diagnóstico, no oficial).
- **Dominio (`:geometry`):** `LevelId`, `LevelElement` y `LevelPlan`; catálogo
  de niveles en `GeometryModel` separado de elementos y bajo la misma revisión
  y transacción. `LevelElement`: `id`, `name`, `elevationMm` (admite negativos),
  `heightMm` (por defecto 2600 mm), `order` único y contiguo 0..n-1.
  Operaciones atómicas crear/actualizar/reordenar/eliminar (rechaza el último
  y los no vacíos). `levelId` en todas las entidades con
  `LevelId.DEFAULT="default"` por compatibilidad. Topología por nivel en
  `TopologyValidation` (vértices duplicados, solapes, intersecciones, extremos,
  numeración de habitaciones); referencias cruzadas entre niveles rechazadas
  en `FloorPlan.validatePlan`, `DimensionValidation`, transacciones integradas
  y carga. `WorkingPlan`/`FloorPlan` crean y editan en el nivel indicado sin
  reutilizar vértices ni dividir paredes de otro nivel; `RoomFaceFinder`,
  `DimensionPlan`/`DimensionPlanner` y `RoomNaming` trabajan por nivel.
- **Persistencia (esquema v2):** `PlanDocumentDto` incluye `levels`;
  los DTO de elementos incluyen `levelId` obligatorio; `PlanCodec` migra v1→v2
  creando el nivel por defecto determinista y rechazando campos desconocidos;
  validación estricta de niveles (IDs únicos/no vacíos, orden contiguo,
  elevación finita, altura positiva), referencias y topología por nivel;
  `PlanPersistence.encode(metadata, elements, levels)` y sobrecarga compatible
  para el nivel por defecto; `LoadedPlan.levels`; determinismo independiente
  del orden. `ProjectRepository`/`ProjectLibrary` guardan/autoguardan/cargan y
  verifican niveles en round-trip.
- **Aplicación y UI:** `EditHistory` con `ElementDelta` + `LevelDelta` para
  Undo/Redo atómico de niveles; casos de uso de niveles y casos de creación
  con `levelId`; `EditorUiState` expone `levels`, `activeLevelId` y
  `planSnapshot` filtrado al nivel activo; render/hit/snap/cotas/listados/
  RAW_UNION filtrados (caché de unión con clave de revisión + ámbito de
  nivel); selección/borrador/mediciones se limpian al cambiar de nivel;
  guardado/carga/autosave/sustitución conservan y aplican niveles; selector de
  nivel en barra superior y `LevelManagerDialog` accesible con crear,
  seleccionar, editar, reordenar y eliminar niveles vacíos; cadenas en
  `strings.xml`. Limitación: el nivel activo no se persiste.
- **Pruebas nuevas:** `LevelIsolationTest` (8), `PlanPersistenceLevelsTest`
  (5), `PlanPersistenceTest` actualizado a esquema v2 con migración v1 real,
  `LevelEditorTest` (6), `LevelProjectPersistenceTest` (4), `LevelUiTest` (1).
- **Auditoría independiente (solo lectura, Nemotron):** veredicto **APTO CON
  OBSERVACIONES**, sin defectos bloqueantes ni graves. Observaciones aplicadas:
  `currentElements` filtra por nivel activo también ante revisión
  desincronizada; `DimensionPlan.addExteriorDimensions` acota el reemplazo de
  cotas generadas al nivel indicado (o al nivel único de los candidatos);
  `DimensionValidation.findDuplicates` agrupa duplicados por nivel; prueba
  directa de `ProjectRepository` con niveles en principal/autosave/copia; y
  documentación del comportamiento del overload de compatibilidad. Se documenta
  que los nombres visibles de nivel pueden repetirse (identidad por `LevelId`).
- **Artefacto y APK oficiales (run `50552154843`, commit `e646b26`):**
  artefacto `LaserPlan-debug` ID `17335134847`, 13.954.447 bytes, digest ZIP
  `sha256:6031d6f99750d6294ef6c1a89e39026051f824702756e4f8168567ba3deb3cb9`;
  descarga y `unzip -t` correctos (`app-debug.apk` único). APK
  `app-debug.apk` 14.651.354 bytes, SHA-256
  `75613fabc46de95016ab0efc5a8b415927655ab8e95988da84f0c0693458dd91`,
  `unzip -t` correcto, paquete `com.personal.laserplan` versión `0.1.0`
  (`versionCode=1`, compileSdk 37, minSdk 26, targetSdk 36), firma V2 Android
  Debug (certificado SHA-256
  `35fcc15a4ac4f09c475c4c58a20ba2677ebb331b5d68784387f5f53a7d777c32`),
  4 assets `assets/third_party/` presentes. El commit documental posterior que
  registra esta evidencia no fue probado por la ejecución CI de `e646b26`; el
  código verificado permanece en `e646b26`.

### F6.0 — Auditoría y planificación arquitectónica (2026-12-19, completada y cerrada, documentación integrada en `main`)

- **Estado:** completada y cerrada como cambio documental sobre `0f1cb95`,
  posteriormente integrado en `main` (`837e247`) en el commit `8f4d7f5`
  (comprobado por Git); no hubo cambios de código de producción,
  dependencias, Gradle, compilaciones, tag ni release. En el cierre de F6.0
  ninguna fase F6.1–F6.12 estaba implementada; posteriormente F6.1 y F6.2
  quedaron completadas, publicadas, verificadas por CI y validadas físicamente.
- **Auditoría de solo lectura:** revisados `AGENTS.md`,
  `docs/PROJECT_STATUS.md`, `docs/PLAN_EDITOR_2D.md`, código de `:geometry` y
  `:app`, Gradle y Git. Base contrastada: rama `raw-union-candidate`, commit
  `0f1cb95` (código F5.2.3 verificado en CI oficial `50480854489` `success`
  sobre `42fef1c`, artefacto `LaserPlan-debug` ID `17307570611`; commit
  documental `0f1cb95` no probado por esa ejecución). Informes locales
  existentes (diagnósticos, no oficiales): `:geometry:test` 336/336 y
  `:app:testDebugUnitTest` 283/283. No se ejecutó Gradle en esta tarea.
- **Hechos de código comprobados:** `:geometry` es Kotlin/JVM puro con JTS
  1.20.0 encapsulado en `jts/JtsOverlayAdapter.kt`; entidades actuales:
  `VertexElement`, `WallElement` (incluye `heightMm`), `WallOpeningElement`
  (`DOOR`/`WINDOW`/`PASSAGE`), `RoomElement`, `PointElement`,
  `SegmentElement`, `RectangleElement`, `CircleElement`,
  `DimensionElement` (lineal/alineada; angular/radial/diametral planificadas).
  Transacciones/`validatePlan`/Undo-Redo y RAW_UNION derivado con caché por
  revisión existen; no hay persistencia, niveles, capas como catálogo,
  materiales, pilares, suelos, cubiertas, escaleras, mediciones persistentes
  ni exportación. El catálogo de navegación declara esas herramientas como
  `PLANNED`. En `837e247`, `EditorScreen.kt` (~4007 líneas) y
  `EditorViewModel.kt` (~3463 líneas) concentran acoplamiento a vigilar en
  F6.3/F6.4.
- **Decisiones aprobadas e incorporadas al plan:**
  - F6 es el programa general F6.0–F6.12; la persistencia local y el ciclo de
    proyecto pasan a **F6.1**.
  - Persistencia F6.1 con esquema versionado, migraciones explícitas y
    **DTOs/versionado de persistencia propios independientes de las clases
    internas del dominio**; el esquema v1 cubre solo lo existente y evoluciona
    con F6.2–F6.12 sin anticipar entidades; evaluar el mecanismo de
    serialización en F6.1 antes de elegir dependencia.
  - Modelo único de proyecto con niveles identificados y topología
    independiente por nivel; elementos que cruzan niveles usan referencias por
    ID; el 3D no se implementa.
  - Exportación desde el modelo en **DXF** (prioritario para intercambio CAD:
    entidades editables, mm, capas, geometría y cotas), **SVG** (vectorial
    complementario) y **PDF vectorial** (documentación e impresión); nunca por
    captura ni exportación del Canvas Compose. DWG nativo fuera del alcance
    inicial. La evaluación preliminar de mecanismos/bibliotecas está en
    `docs/PLAN_EDITOR_2D.md` §F6.12.2; no se seleccionó dependencia.
  - BLE dentro de F6 en F6.10, con puerto desacoplado en `:app`, cuando
    niveles y mediciones estén preparados.
  - Capas y materiales con alcance arquitectónico práctico (sin BIM completo,
    cálculos de ingeniería ni bibliotecas externas).
- **Documentos actualizados:** `AGENTS.md` (sección permanente del programa
  F6 y correcciones de nomenclatura F6.1), `docs/PLAN_EDITOR_2D.md` (fases
  F6.0–F6.12, contratos, dependencias, riesgos, aceptación, §F6.12.1 de
  exportación y §F6.12.2 de evaluación preliminar de mecanismos) y
  `docs/PROJECT_STATUS.md` (este registro). Sin cambios en código, tests,
  Gradle, assets, workflows ni `docs/THIRD_PARTY_NOTICES.md`.
- **Riesgos abiertos en F6.0 (registro histórico):** elección de mecanismo de
  serialización (resuelta en F6.1 con códec JSON estricto propio sin
  dependencias) y de exportadores (pendiente en F6.12); migraciones de esquema;
  aislamiento por niveles; control del crecimiento de `when`/UI al añadir
  entidades; interoperabilidad real DXF/SVG/PDF; anclas huérfanas y precisión
  de `canonicalAnchorKey`; rendimiento en proyectos grandes (F5.4 sigue
  aplazada); revisión legal/R8 de JTS antes de Release. F5.2.3 está cerrada y
  validada físicamente por el usuario (2026-12-19). Detalle en
  `docs/PLAN_EDITOR_2D.md` §F6 y §5.
- **Nota histórica:** al cierre de F6.0 quedaba pendiente la aprobación de
  F6.1; posteriormente F6.1 y F6.2 se completaron y cerraron. Las referencias
  históricas a «F6» como persistencia local equivalen a F6.1.

### F3 — Cierre técnico: splitWall, reverseWall, cotas F4 y Undo/Redo (2026-12-18, rama `raw-union-candidate`)

- **Estado:** implementado y publicado en la rama `raw-union-candidate`
  (commit `540c1821c813fedd00590724bae4321262c70faf`, base `add1ae9`);
  integrado en `main` (`837e247`); sin tags ni releases. F3 y F4 cerradas
  como completadas, incluida la validación física de F3.2 (división e
  inversión de eje de pared) reconocida por dirección el 2026-12-18; verificado
  en CI oficial run `50331995242` (`success`, `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`, artefacto
  `LaserPlan-debug` ID `17242863570`). F3 reconocida como completada;
  seguimientos no bloqueantes: pruebas Compose UI instrumentadas (F5),
  reparación guiada de ancla huérfana y precisión de offsets en
  `canonicalAnchorKey` (F6). El commit documental posterior que registra esta
  evidencia no fue probado por la ejecución CI de `540c182`.
- **Cambios en `:geometry`:**
  1. `splitWall`: se conserva el contrato existente (la pared original
     desaparece y se crean dos tramos nuevos; IDs de huecos, habitaciones y
     vértices conservados; corte a través de hueco y puntos fuera de pared o
     extremos rechazados atómicamente). Se añade migración determinista de
     anclas `DimensionElement`: `WallPointRef`/`WallFaceRef` se migran al tramo
     que conserva el punto físico; un ancla exactamente en el corte no se
     reasigna y queda `ORPHANED`; `OpeningEdgeRef`/`VertexRef` no cambian.
  2. `reverseWall(model, wallId): WallElement` nuevo (transaccional y validado
     con `validatePlan`): conserva `wallId`, intercambia vértices/`axis`,
     recalcula cada hueco como `L - offset - ancho`, intercambia
     `referenceFace`, deriva el nuevo `placement` conservando el segmento
     físico, migra anclas `WallPointRef`/`WallFaceRef` con `L - offset` (y cara
     intercambiada en `WallFaceRef`) y `OpeningEdgeRef` con `START/END`
     intercambiados para huecos de la pared; recalcula el contorno de todas las
     habitaciones que referencian la pared. `VertexRef` no cambia.
  3. Nuevo `DimensionAnchorMigration` puro con reglas documentadas: nunca
     reasigna anclas a elementos ajenos ni adivina tramos; un ancla fuera de
     rango o ambigua se deja sin cambios (`ORPHANED`/`INVALID` según
     `DimensionResolver`).
  4. `TopologyEditor.WorkingPlan.splitWall` y `WorkingPlan.reverseWall`
     concentran las mutaciones sobre copia de trabajo; `FloorPlan` publica en
     una única transacción validada (`commitWorkingMap`), garantizando rollback
     atómico y consistencia de huecos, habitaciones y cotas.
- **Cambios en `:app`:**
  1. Nuevos `SplitWallUseCase` y `ReverseWallUseCase` con `EditRecorder`
     (etiquetas de historial «Dividir pared» e «Invertir eje de pared»);
     Undo/Redo completo mediante deltas de `EditHistory` y `validatePlan`.
  2. Intents `SplitWall(offsetFromStartMm)` y `ReverseWall`; handlers en
     `EditorViewModel` (cálculo del punto sobre el eje, selección del primer
     tramo tras dividir, actualización de `unresolvedDimensionIds`) y mapeo de
     errores específicos (`WALL_SPLIT_POINT`, `WALL_REVERSE`, conservando
     `WALL_CROSSES_OPENING`).
  3. Exposición UI: campo «Dividir en (mm)» y botón «Invertir eje» en panel de
     pared; acción contextual `REVERSE_WALL` para pared seleccionada.
  4. Pruebas de edición/regresión: `F3WallOperationsTest` (10 pruebas en
     `:geometry`) y `F3EditorWallOperationsTest` (5 pruebas en `:app`), además
     de la actualización de expectativas en `EditorNavigationTest`.
- **Archivos modificados:** `geometry/.../FloorPlan.kt`,
  `geometry/.../TopologyEditor.kt`, `app/.../application/EditorUseCases.kt`,
  `app/.../navigation/EditorNavigationModel.kt`,
  `app/.../presentation/EditorErrorMessages.kt`,
  `app/.../presentation/EditorIntent.kt`,
  `app/.../presentation/EditorViewModel.kt`,
  `app/.../ui/EditorScreen.kt`,
  `app/.../test/.../EditorNavigationTest.kt`, `AGENTS.md`,
  `docs/PLAN_EDITOR_2D.md`.
- **Archivos nuevos:** `geometry/.../DimensionAnchorMigration.kt`,
  `geometry/.../test/.../F3WallOperationsTest.kt`,
  `app/.../test/.../F3EditorWallOperationsTest.kt`.
- **Pruebas locales diagnósticas (previas a CI):** `:geometry:test` **323
  pruebas, 0 fallos** (313 previas + 10 nuevas); `:app:testDebugUnitTest`
  **208 pruebas, 0 fallos** (203 previas + 5 nuevas); `git diff --check`
  correcto. No son evidencia oficial.
- **Verificación oficial CI (run `50331995242`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-18T15:55:27Z–16:01:43Z), commit verificado
  `540c1821c813fedd00590724bae4321262c70faf`, conclusión `success`, job
  `155261807174` "Build, tests and APK" (6m6s). `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`
  (`BUILD SUCCESSFUL in 5m 35s`) y `Upload debug APK` correctos; solo avisos
  de compilación preexistentes/no bloqueantes. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/50331995242
- **Artefacto `LaserPlan-debug` (run `50331995242`):** ID `17242863570`
  (13.659.860 bytes en API; digest zip
  `sha256:457b893c2f851031117cbb7d96dace6aad008cc670fe2d703e116a3a7a9932bc`,
  creado `2026-12-18T16:01:39Z`, expira `2027-01-01T16:01:37Z`);
  APK descargado `app-debug.apk` 14.155.952 bytes, SHA-256
  `189b103d6b696c849623bc3f754d05877ff72b8a893b83d434fd8a93690c56c9`;
  `unzip -t` sin errores; 4 assets `assets/third_party/` (JTS-LICENSES.md,
  THIRD_PARTY_NOTICES.txt, EDL 1.0, EPL 2.0). Metadatos con `aapt2`:
  paquete `com.personal.laserplan`, versionCode 1, versionName 0.1.0,
  compileSdkVersion 37, minSdkVersion 26, targetSdkVersion 36; firma Android
  Debug Scheme v2 (único firmante `CN=Android Debug`, certificado SHA-256
  `e1c9f6df9e532b5f23d4d6556d397e12e508f5040ff26e8222d194ae7c766fb9`).
- **Auditoría final Nemotron 3.5 Super VL 120B:** revisión independiente de solo
  lectura; dictamen **APTO** sin bloqueantes. Confirmó atomicidad de
  `splitWall`/`reverseWall`, conservación de identidades y posición física de
  huecos, actualización de habitaciones compartidas y contornos, migración de
  cotas con `ORPHANED` sin reasignación silenciosa, integración con
  `validatePlan`, Undo/Redo completo en `:app`, cobertura de pruebas y
  ausencia de cambios en RAW_UNION/JTS, dependencias o `main`. Observaciones
  no bloqueantes: la división se expone por panel (no como acción contextual
  `SPLIT_WALL`) y el rechazo de vértice en extremo cae en el mensaje genérico
  de error.
- **Pendientes y riesgos (no bloqueantes):** pruebas Compose UI instrumentadas
  (F5); reparación guiada de ancla huérfana; precisión de offsets en
  `canonicalAnchorKey` (F6); los anclas de pared/hueco de elementos eliminados
  siguen quedando `ORPHANED` (se ofrece regenerar/borrar); Angular/Radial/
  Diametral; no se añadieron dependencias, NOMINAL_SUM, ingletes constructivos
  ni 3D. El commit documental posterior que registra esta evidencia no fue
  probado por la ejecución CI de `540c182`.

### F4 — Acotación arquitectónica (2026-12-18, rama `raw-union-candidate`)

- **Estado:** implementada, publicada en la rama `raw-union-candidate` (commit
  `db7d9e8e3450d82b262c7f6b42dbff746bd3d8fc`) y verificada en CI oficial run
  `50266693219` (`success`, `workflow_dispatch`, job `155038443835`, 7m41s).
  integrado en `main` (`837e247`); sin tags ni releases. El commit
  documental posterior que registra esta evidencia no fue probado por esa
  ejecución. F3 y F4 reconocidas como completadas por dirección (2026-12-18), incluida la validación física de F3.2.
- **Modelo `:geometry`:**
  1. `DimensionElement` (derivado, no topológico; no implementa
     `NonTopologicalElement`) con `anchorA`/`anchorB` tipadas, `orientation`
     (`HORIZONTAL`/`VERTICAL`/`ALIGNED`), `offsetMm` firmado, `tier >= 1`,
     `chainId`, `generated`, `layerId` y `visible`. **No almacena el valor**; el
     valor se resuelve siempre desde las anclas.
  2. Anclas tipadas: `VertexRef`, `WallPointRef(wallId, offsetFromStartMm)`,
     `WallFaceRef(wallId, face, offsetFromStartMm)` y
     `OpeningEdgeRef(openingId, START/END)`. La cara se deriva con
     `PlanGeometry.facePoint` y el borde de hueco con `PlanGeometry.openingSpan`;
     no se usa ni altera RAW_UNION.
  3. `DimensionResolver`: estados `OK`/`ORPHANED`/`INVALID`, `valueMm = null`
     cuando no es `OK`, proyección para HORIZONTAL/VERTICAL, distancia para
     ALIGNED, normal canónica, línea de cota, extensiones y `bounds` derivados.
     `fitToContent` usa `DimensionResolver.bounds`; `DimensionElement.bounds()`
     es degenerado para no almacenar coordenadas.
  4. `DimensionValidation` integrada en `FloorPlan.validatePlan`: rechaza
     `offsetMm` no finito, `tier < 1`, ancla existente de tipo incorrecto y
     duplicados (mismo par de anclas sin orden + misma orientación); tolera IDs
     inexistentes para conservar `ORPHANED` (borrar pared/hueco/vértice no se
     bloquea y la cota queda con aviso). Creación/edición exigen resolución `OK`,
     valor `> epsilon` y no duplicado.
  5. `DimensionPlan`: `create`, `updateOffset`, `updateTier`, `flipSide`,
     `delete` y `addExteriorDimensions(candidates, replaceGenerated)` en
     transacciones validadas; `replaceGenerated` sustituye en una sola
     transacción/historial solo las `generated = true` conservando las manuales.
  6. `DimensionPlanner.exterior`: contorno exterior cerrado simple vía
     `PlanarFaceTraversal` (área firmada negativa), agrupación de aristas
     colineales en tramos, hasta 3 niveles (tier 1 huecos/parciales, tier 2
     tramos, tier 3 total), offsets hacia el exterior, `chainId` determinista y
     deduplicación por par de anclas + orientación. La separación de niveles
     (600 mm) y el offset manual (600 mm) son valores de producto configurables,
     no cifras normativas ISO.
  7. `HitTester.hitDimension` y `GeometryHit.Dimension` con prioridad vértice >
     hueco > dimensión > pared > círculo > rectángulo > segmento > habitación;
     `DimensionAnchorSnapper` con prioridad vértice > borde de hueco >
     cara/eje según distancia real (empate: cara).
- **Aplicación `:app`:**
  1. Medir → Acotación: Lineal y Alineada `AVAILABLE` con
     `EditorMode.DIMENSION_LINEAR`/`DIMENSION_ALIGNED`; Angular, Radial y
     Diametral permanecen `PLANNED`. Catálogo y pruebas de navegación
     actualizados.
  2. Creación manual tap-tap con snapping tipado; Lineal elige orientación por
     eje dominante y Alineada usa `ALIGNED`; offset inicial 600 mm. Selección
     con `Selection.Dimension`; panel para editar offset, tier, invertir lado y
     eliminar; arrastre de cota seleccionada en `SELECT` con preview y
     cancelación (incluido botón Atrás); aviso visual y en estado
     (`unresolvedDimensionIds`) ante cotas sin ancla válida.
  3. Exterior: previsualización punteada, confirmación atómica y regeneración
     explícita de solo generadas; conserva manuales; Undo/Redo de un solo paso.
  4. Render ISO verificable: línea de cota y auxiliares finas, trazos oblicuos,
     texto centrado encima/paralelo legible, coma decimal, preview punteada y
     huérfanas/inválidas sin valor numérico («Ancla perdida»/«Cota degenerada»).
  5. Casos de uso `CreateDimensionUseCase`, `UpdateDimensionOffsetUseCase`,
     `UpdateDimensionTierUseCase`, `FlipDimensionSideUseCase`,
     `AddExteriorDimensionsUseCase` y rama de `DeleteElementUseCase`, todos con
     `EditRecorder`/`EditHistory`; intents y handlers en `EditorViewModel`;
     mensajes de error específicos en `EditorErrorMessages`.
- **Archivos nuevos:** `geometry/.../DimensionElement.kt`, `DimensionResolver.kt`,
  `DimensionValidation.kt`, `DimensionPlan.kt`, `DimensionPlanner.kt`,
  `geometry/.../edit/DimensionAnchorSnapper.kt`; tests
  `geometry/.../DimensionResolverTest.kt` (10),
  `DimensionValidationTest.kt` (7), `DimensionPlannerTest.kt` (7),
  `DimensionAnchorSnapperTest.kt` (4); `app/.../EditorDimensionUseCases.kt`,
  `ui/EditorDimensionRenderPolicy.kt`, tests `EditorDimensionTest.kt` (11),
  `ui/EditorDimensionRenderPolicyTest.kt` (4).
- **Archivos modificados:** `FloorPlan.kt` (llamada a `DimensionValidation` en
  `validatePlan`), `edit/GeometryHit.kt`, `edit/HitTester.kt`, `Selection.kt`,
  `EditorNavigationModel.kt`, `EditorIntent.kt`, `EditorUiState.kt`,
  `EditorViewModel.kt`, `EditorErrorMessages.kt`, `EditorUseCases.kt`,
  `EditorScreen.kt`, `EditorInteractionPolicy.kt`, `EditorNavigationTest.kt`,
  `AGENTS.md`, `docs/PLAN_EDITOR_2D.md` §12.7. Sin cambios en RAW_UNION,
  `WallJoin*`, `TopologyEditor`, habitaciones, huecos ni dependencias/módulos.
- **Pruebas y comprobaciones locales (diagnósticas, no oficiales):**
  - `:geometry:test`: **313 pruebas, 0 fallos** (285 previas + 28 nuevas).
  - `:app:testDebugUnitTest`: **203 pruebas, 0 fallos** (188 previas + 15 nuevas).
  - `:app:lintDebug`: `BUILD SUCCESSFUL` (solo 5 avisos preexistentes de
    versión/icono; sin avisos nuevos de F4).
  - `git diff --check` correcto.
- **Verificación oficial CI (run `50266693219`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-18T09:29:42Z–09:37:34Z), commit verificado
  `db7d9e8e3450d82b262c7f6b42dbff746bd3d8fc`, conclusión `success`, job
  `155038443835` "Build, tests and APK" (09:29:52Z–09:37:33Z, 7m41s).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:assembleDebug`,
  `:app:lintDebug` (`BUILD SUCCESSFUL in 7m 5s`, 55 tareas) y
  `Upload debug APK` correctos; sin fallos de tests ni errores de lint
  (solo avisos de compilación no bloqueantes). URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/50266693219
- **Artefacto `LaserPlan-debug` (run `50266693219`):** ID `17213657532`
  (13.650.639 bytes en API; digest zip
  `sha256:ee21c41fb22726c5b9fc2004ed480d1c2d69444514c2371f2710da24f74ba628`,
  creado 2026-12-18T09:37:30Z, expira 2027-01-01T09:37:27Z, URL
  https://github.com/oeljulio/LaserPlan/actions/runs/50266693219/artifacts/17213657532);
  APK descargado `app-debug.apk` 14.139.568 bytes, SHA-256
  `5bef03efda08f89d0cb67c3929b7d4fed8ec2b7a5745d26de5d26834847b2a77`
  (dos descargas con el mismo SHA-256; `unzip -t` sin errores). Metadatos
  `com.personal.laserplan`, versionCode 1, versionName 0.1.0, compileSdk 37,
  targetSdk 36, minSdk 26, firma Android Debug v2 (certificado SHA-256
  `77e37e2585397c3ad0d097e3e03e53e77a68baa7e0c02691471a0fb5a26081b3`) y 4
  assets `assets/third_party/` de licencias/avisos JTS 1.20.0.
- **Auditoría Nemotron 3.5 Super VL 120B:** revisión independiente de solo
  lectura; **sin bloqueantes**. Confirmó corrección geométrica/signos, anclas
  estables, huérfanas toleradas, duplicados, atomicidad/Undo/Redo, navegación,
  render ISO, ausencia de regresiones RAW_UNION y separación `:geometry`/`:app`.
  Correcciones mínimas aplicadas: mensaje de error exterior mapeado a
  `DIMENSION_EXTERIOR`, cancelación de arrastre de cota con `BackHandler` y
  mensaje específico para cota degenerada. Revisión final previa al commit sin
  bloqueantes. Riesgo documentado para F6: `canonicalAnchorKey` usa `Double`
  para offsets y conviene unificar precisión al serializar.
- **Pendientes/seguimientos (no bloqueantes):** pruebas UI Compose
  instrumentadas; configuración de tamaño de texto en mm de papel y escala
  (1:50/1:100) y resolución básica de colisiones de texto/líneas del plan §F4;
  reparación guiada de ancla huérfana (se ofrece eliminar o regenerar);
  Angular/Radial/Diametral; las anclas de pared/hueco desaparecidas quedan
  `ORPHANED`; F6 deberá persistir anclas por ID, offset/tier/chainId/generated y
  nunca el valor.

### F5 — Pulido de UX móvil, accesibilidad y rendimiento (P4)

#### Corrección de regresión visual F5.1 (2026-12-18, rama `raw-union-candidate`, publicado)

- **Estado:** implementado y publicado en la rama `raw-union-candidate` (commit `2012e64f0452323d87451f40bb16bb06a65d31cd`); sin merge, tag ni release. Detectada en el APK oficial F5.0+F5.1 (commit `263cd9acdb6220496fde0af3b103d9fa682be1da`; CI oficial run `50373253101` `success`; artefacto `LaserPlan-debug` ID `17261436413`; APK `app-debug.apk` 14.351.848 bytes, SHA-256 `63b3b68fff512a2a24796da75f17d197e8bfb3ecb413da93514eabf2417eac2f`). Validación funcional física en dispositivo confirmada por el usuario; no se confunde con la medición de rendimiento de F5.4 (aplazada) ni con seguimientos históricos no bloqueantes. Estado histórico de la rama candidata, hoy integrado en `main` (`837e247`); evidencia histórica CI/APK intacta.
- **Defecto (síntomas, reproducidos por usuario y confirmados por captura):** barra inferior de categorías desplazada/centrada a media altura inferior con hueco hasta navegación del sistema; botón de rejilla resaltado en violeta pero sin cuadrícula apreciable; al seleccionar categorías no aparece menú contextual; lienzo vacío.
- **Causa raíz comprobada:** en F5.1 `EditorScreen` cambió la ranura inferior de `.height(52.dp)` a `.heightIn(min = 52.dp)` pero mantuvo `Modifier.fillMaxSize()` en `EditorBottomBar` y `ActiveToolHud`. En `Column(fillMaxSize)` raíz, el hijo no ponderado se mide contra la altura máxima de la columna; `fillMaxSize()` ocupa toda esa altura, dejando el `Box` del Canvas `.weight(1f)` con altura 0, centrando los chips de 48 dp (`barTop=446.5` sobre `rootHeight=891.0` en prueba Robolectric w411dp-h891dp) y dejando el menú contextual con altura 0 (hijo del Box del Canvas); `drawGrid` se ejecuta sobre un Canvas de altura 0. Los estados `selectedCategory`/`openMenuCategory`/`contextMenuCategory`/`isNavigationChromeVisible` eran correctos y no se modificaron; `combinedClickable`/`selectable` sí ejecutan callbacks (barra superior de rejilla cambia estado), por lo que el fallo no estaba en la lógica de navegación.
- **Corrección mínima (implementado):** en `EditorScreen.kt`, `EditorBottomBar` y `ActiveToolHud` reciben `Modifier.fillMaxWidth()` (altura wrap-content) dentro de la ranura `.heightIn(min = 52.dp)`, conservando el crecimiento por escalado de fuente. Nueva `app/.../editor/ui/EditorGridRenderPolicy.kt` con `EditorGridRenderPolicy.lines(viewport, gridMm, gridEnabled)` extraída de `drawGrid` para conservar exactamente la semántica original (histéresis de paso mínimo 24 px, paso en mm, rango) y permitir prueba JVM de que rejilla desactivada no genera líneas y activa sí. El motor RAW_UNION, Undo/Redo y la arquitectura no se modifican.
- **Pruebas nuevas:** `app/src/test/java/com/personal/laserplan/editor/ui/EditorF51RegressionTest.kt` (5 casos Robolectric+Compose UI: cinco categorías equidistantes/ancladas al fondo con Canvas útil; selección de cada categoría abre su menú con herramientas visibles y toggle; rejilla alterna estado visual/semántico y Canvas disponible; interacción accesible al activar herramienta de lienzo/HUD y salir; barra anclada y operativa con fontScale 1.5). `EditorGridRenderPolicyTest.kt` (3 casos JVM de líneas de rejilla). Dependencias SOLO de test añadidas y justificadas para pruebas UI: `androidx.compose.ui:ui-test-junit4` vía Compose BOM, `org.robolectric:robolectric:4.12`, `androidx.test:core:1.7.0`, `androidx.test.ext:junit:1.3.0`; `testOptions.unitTests.isIncludeAndroidResources = true`. En Linux aarch64 se usó `@ConscryptMode(OFF)` y `@GraphicsMode(LEGACY)` porque el runtime nativo de Robolectric no soporta Linux aarch64.
- **Verificación local (NO oficial):** antes de la corrección, revirtiendo temporalmente a `fillMaxSize`, `EditorF51RegressionTest` 5/5 falló con: `El Canvas debe conservar altura útil; altura=0.0` (2 casos), `Barra inferior debe estar en la zona inferior (barTop=446.5, rootHeight=891.0)`, `Failed to inject touch input` (herramienta/HUD), y barra no anclada con fontScale 1.5. Después de la corrección: `EditorF51RegressionTest` 5/5 correcto. Suite `:app:testDebugUnitTest` ejecutó 229 pruebas: 228 correctas y 1 fallo inicial en una aserción nueva de `EditorGridRenderPolicyTest` (exigía que todas las líneas estuvieran dentro de bounds; el algoritmo original también dibuja líneas fuera de bounds que el Canvas recorta); corregida la aserción, `EditorGridRenderPolicyTest` 3/3 correcto en ejecución dirigida. No se cambió código de producción tras la suite completa. Build local diagnóstico `:app:assembleDebug` correcto (`BUILD SUCCESSFUL in 5m 5s`): `app/build/outputs/apk/debug/app-debug.apk`, 14.368.232 bytes, SHA-256 `f8140310238e9e13c382d456b0545cc34bbe2f5008c86a167c3fcda8c50e05ce`; no es evidencia oficial ni se ha publicado.
- **Verificación oficial CI y APK (2026-12-18):** CI run `50395239934` `success` (`workflow_dispatch` sobre `raw-union-candidate`, 2026-12-18T21:47:48Z–21:54:04Z; job `155483406238` "Build, tests and APK", 6m8s; `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`, `BUILD SUCCESSFUL in 5m 39s`, `Upload debug APK`). URL: https://github.com/oeljulio/LaserPlan/actions/runs/50395239934 · Artefacto `LaserPlan-debug` ID `17270802885` (API 13.704.308 bytes, digest zip `sha256:47f2ca5351b9b60c897f44e131677f5142eeeb88333b238fa22c963d4bba3fac`, creado 2026-12-18T21:54:00Z, expira 2027-01-01T21:53:59Z, URL https://github.com/oeljulio/LaserPlan/actions/runs/50395239934/artifacts/17270802885). APK descargado `app-debug.apk` 14.368.232 bytes, SHA-256 `6be9c1c44b7074dc5417d9bf71153ef810befc33326ada54602d7c4e5b4fd33c`; `unzip -t` sin errores y 4 assets `assets/third_party/` presentes; `aapt2`: paquete `com.personal.laserplan`, versionCode 1, versionName 0.1.0, compileSdkVersion 37, minSdkVersion 26, targetSdkVersion 36; `apksigner verify`: APK Signature Scheme v2 correcto, firmante único `CN=Android Debug` (certificado SHA-256 `9680d8a5783a0fc91048f0ce9c97a13e44b1688b157382e40d717aab4d263b51`, RSA 2048).
- **Auditoría independiente final previa al commit (Nemotron 3.5 Super VL 120B):** dictamen **APTO** sin bloqueantes; confirmó la causa raíz compartida, la preservación de navegación/accesibilidad/i18n/RAW_UNION-JTS/Undo-Redo/offline y la equivalencia semántica de `EditorGridRenderPolicy` con `drawGrid`. Observaciones no bloqueantes: vigilar la combinación Robolectric 4.12/API 37 y la dependencia del texto de descripción del Canvas en la prueba (la CI oficial Linux x86_64 pasó correctamente).
- **Estado en ese corte histórico:** la verificación física en dispositivo Android quedaba pendiente en ese momento; posteriormente fue confirmada por el usuario con el APK oficial y F5.1 quedó cerrada. TalkBack no es requisito de aceptación.

#### F5.0 — Medición y rendimiento (cerrada; sin dependencias nuevas; medición Android real de rendimiento en F5.4 aplazada)
- **Estado:** cerrada (implementación, CI oficial y validación física confirmadas); la medición Android real de rendimiento (FPS/frame time/jank) corresponde a **F5.4, aplazada**, y no se declara cubierta. Escenario
  reproducible 200 paredes + 50 huecos basado en
  `geometry/src/test/kotlin/com/personal/laserplan/geometry/WallJoinModelIntegrationTest.kt`
  `buildLargeElements` (rejilla 10×9 de celdas 3000 mm, 111 vértices, 200
  paredes, 50 huecos de 600 mm con offset 300+(idx%3)*50 mm, puerta/ventana y
  cara LEFT/RIGHT alternas; espesores 240 mm bordes / 120 mm interiores).
- **Prueba JVM:** `doscientasParedesYCincuentaHuecosConCachePorRevision` mide
  solo unión JTS/caché (~58 ms citado en `docs/PROJECT_STATUS.md`); **NO mide
  Compose/Canvas/FPS/recomposición/R8/dispositivo**. No es benchmark Android.
- **Separación exigida:** (A) FPS/renderizado Compose+Android en dispositivo;
  (B) operaciones geométricas (snap, hit-test, unión JTS, validación,
  refresh/commit); (C) benchmark JVM existente (solo host/JDK 17, no FPS).
- **Opciones evaluadas de instrumentación (sin añadirse, requieren aprobación y
  disponibilidad offline):** Macrobenchmark
  `androidx.benchmark:benchmark-macro-junit4` + `profileinstaller`, JankStats
  `androidx.metrics:metrics-jankstats`, Perfetto/tracing, Compose UI test
  `ui-test-junit4`/Robolectric; `adb shell dumpsys gfxinfo`/FrameMetrics no
  requiere dependencia nueva. CI oficial existente `.github/workflows/android-ci.yml`
  ejecuta solo `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug` y publica `LaserPlan-debug` (Debug, no Release/R8 ni
  benchmark).
- **Protocolo propuesto (no ejecutado):** dispositivo/emulador API 36 de gama
  media, build Release con R8, 1080×1920 aprox., calentamiento ≥30 s, secuencia
  fija pan/zoom/drag/tap ≥10 s, métricas p50/p90/p99 frame time, % jank >16,67
  ms, frames perdidos; umbrales propuestos p50≤12 ms, p90≤16,67 ms, p99≤25 ms,
  jank<5%. **No hay medición Android real todavía.**
- **Evidencia local diagnóstica (NO oficial):** `:geometry:test` 323/0;
  `:app:testDebugUnitTest` 221/0 (208 previas + 13 nuevas: 5
  `EditorAccessibilityTest`, 4 `EditorKeyboardShortcutsTest`, 4
  `EditorMessageTest`); la base de 208 pruebas corresponde al estado de
  `e1ada10` (las cifras de las secciones F3/F4 son de commits anteriores);
  `:app:lintDebug` 0 errores y 5 warnings preexistentes;
  `:app:assembleDebug` local OK (APK diagnóstica 14.705.020 bytes, no es
  evidencia oficial).
- **Verificación oficial CI (run `50373253101`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-18T19:37:11Z–19:43:18Z), commit verificado
  `263cd9acdb6220496fde0af3b103d9fa682be1da`, conclusión `success`, job
  `155405406160` "Build, tests and APK" (5m58s; 19:37:19Z–19:43:17Z).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug` (`BUILD SUCCESSFUL in 5m 30s`) y `Upload debug APK`
  correctos. URL: https://github.com/oeljulio/LaserPlan/actions/runs/50373253101
- **Artefacto `LaserPlan-debug` (run `50373253101`):** ID `17261436413`
  (13.702.416 bytes en API; digest zip
  `sha256:1b5df42c0e4127caa2103d6e20c0d0f8975591e405167c97f16c5c93502e277d`,
  creado `2026-12-18T19:43:14Z`, expira `2027-01-01T19:43:12Z`);
  APK descargado `app-debug.apk` 14.351.848 bytes, SHA-256
  `63b3b68fff512a2a24796da75f17d197e8bfb3ecb413da93514eabf2417eac2f`;
  `unzip -t` sin errores; 4 assets `assets/third_party/`
  (JTS-LICENSES.md, THIRD_PARTY_NOTICES.txt, EDL 1.0, EPL 2.0). Metadatos con
  `aapt2`: paquete `com.personal.laserplan`, versionCode 1, versionName 0.1.0,
  compileSdkVersion 37, minSdkVersion 26, targetSdkVersion 36; firma Android
  Debug V2 (`CN=Android Debug`, certificado SHA-256
  `6c25abd9174928c1c529b0384555650b3a0080fda5e419a77d6f29045d009d87`).
  F5.0 cerrada; la medición Android real de 60 FPS/rendimiento corresponde a
  **F5.4, aplazada**, y no se declara cubierta.

##### Optimización de rendimiento F5.0 (2026-12-19, rama `raw-union-candidate`, publicado)

- **Estado:** implementada y publicada en la rama `raw-union-candidate`
  (commit `8a31feda04c343ac1bd2afc4c2fc5cd23714d7ce`, base `9cee7ff`); sin
  merge, tag ni release (estado histórico; hoy integrado en `main` `837e247`).
  CI oficial y APK Debug verificados; validación funcional física en
  dispositivo confirmada por el usuario. F5.0 cerrada; la medición Android real
  de rendimiento (FPS/frame time/jank) corresponde a **F5.4, aplazada**, y no se
  declara cubierta.
- **Auditoría inicial y problemas demostrables:** en `EditorScreen` se
  recalculaban por frame filtros/ordenaciones/mapas de elementos, resoluciones
  de todas las cotas (incluida la previsualización exterior), estilos y estilos
  de texto, `visibleWorldBounds()` dentro del bucle de huecos, y claves
  `remember(state)` demasiado amplias que reconstruían el menú contextual y
  `TopBar` recibía el estado completo (recomposición en pan/zoom/arrastre). En
  `EditorViewModel` se copiaba `model.snapshot()` en cada movimiento de snap y
  se filtraba el mapa completo en cada arrastre de vértice. En `:geometry`,
  `HitTester.hit` capturaba hasta 8 snapshots por golpe y reordenaba listas;
  `SnapEngine` construía candidatos y ordenaba listas por movimiento, recorría
  `WallFace.values()` y calculaba todas las intersecciones O(n²) aunque el
  cursor estuviera lejos; `WallJoinGeometry.outlineFor` y
  `boundarySegmentsForWall` recorrían listas linealmente; `DimensionAnchorSnapper`
  ordenaba tres listas en cada llamada. La caché RAW_UNION por revisión y el
  paso de `wallJoinResult` ya evitaban recalcular JTS en render/pan/zoom/drag.
- **Optimizaciones implementadas (semántica conservada):**
  - `WallJoinGeometry`: índice lazy de `outlines` por `wallId` (conserva el
    primer contorno si hubiera duplicados) y caché `@Synchronized` por pared de
    `boundarySegmentsForWall`; `copy()` y consultas mantienen resultados.
  - `HitTester`: sobrecargas por snapshot para todos los tipos y `hit()`;
    `hit(model, ...)` captura un solo snapshot y delega; bucles manuales con
    desempate por ID/distancia equivalentes, `hitWall` conserva coincidencia
    exacta, fallback y prioridad; se evita ordenar y recalcular distancias.
  - `SnapEngine`: seguimiento del mejor candidato sin lista ni objetos por
    candidato descartado, mismo orden de prioridad/distancia/IDs/tipo;
    `WallFace.entries` y normal de pared reutilizada; intersecciones pares solo
    entre paredes cuya distancia al eje está dentro de tolerancia + epsilon
    (equivalente porque una intersección dentro de tolerancia implica ambos
    segmentos cerca), manteniendo el orden determinista de sourceIds; parámetro
    opcional `excludedIds` para excluir vértice/paredes/huecos incidentes.
  - `DimensionAnchorSnapper`: eliminadas las tres ordenaciones por ID porque
    los comparadores de cada fase ya desempatan por ID/cara/borde.
  - `EditorViewModel`: `currentElements(state)` reutiliza `planSnapshot` solo
    si `model.currentRevision() == state.planRevision` y recurre a
    `model.snapshot()` ante mutación externa (preserva semántica y evita copias
    por evento normal); `previewIntersectionsFor` recibe el snapshot;
    `vertexDragExcludedIds` se precomputa al iniciar el arrastre y se limpia al
    terminar/cancelar; `HitTester`/`SnapEngine` usan la variante por snapshot.
  - `EditorScreen`: `remember` por `planSnapshot` para orden y resoluciones de
    cotas, resoluciones de previsualización exterior, índice de listados de
    habitaciones, banner/joinDisplay, descripción del canvas, `onIntent` y menú
    contextual con claves suficientes; `TopBar` recibe parámetros primitivos;
    bucles `drawRooms`/`drawOpenings`/`drawVertices` sin `filter` intermedio y
    `visibleWorldBounds()` movido fuera del bucle de huecos; etiqueta de
    habitación dibujada con el `TextLayoutResult` ya medido;
    `rememberTextMeasurer(cacheSize=256)`; `ToolCategory.entries` en la barra.
  - `EditorDimensionRenderPolicy`: helpers puros `dimensionsInDrawOrder` y
    `resolveDimensions` para cachear por snapshot sin cambiar formato,
    prioridad ni estado de cotas.
- **Pruebas:** nuevas regresiones `WallJoinGeometryLookupTest` (índice, caché y
  `copy`), `HitTesterSnapshotTest` (equivalencia snapshot/modelo en todos los
  tipos y desempate por ID), `SnapEngineTest.exclusionIgnoraVerticeParedYHuecosIndicados`,
  `DimensionAnchorSnapperTest.snapEsIndependienteDelOrdenDelMapaYDesempataPorId`,
  `EditorF2Test.arrastreDeVerticeExcluyeParedYVerticeIncidentesPeroNoParedesAjenas`
  y `EditorDimensionRenderPolicyTest.preparaCotasEnOrdenDeIdYResolucionesCoincidenConElResolver`.
  Verificación local diagnóstica (NO oficial) ejecutada por tareas separadas
  con `--max-workers=2`: `:geometry:test` 330 pruebas, 0 fallos/errores;
  `:app:testDebugUnitTest` 231 pruebas, 0 fallos/errores. Una ejecución
  combinada previa de ambas tareas sufrió timeout de conexión del worker de
  Gradle bajo carga de la máquina (sin fallo de test); la repetición separada
  fue correcta. No se añadió benchmark, generador artificial, dependencia ni
  código de prueba en producción.
- **Verificación oficial CI y APK (2026-12-19):** CI run `50417964297`
  `success` (`workflow_dispatch` sobre `raw-union-candidate`,
  2026-12-19T00:25:54Z–00:31:14Z; job `155560778924` "Build, tests and APK",
  5m12s; `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug`, `BUILD SUCCESSFUL in 4m 49s`, `Upload debug APK`).
  URL: https://github.com/oeljulio/LaserPlan/actions/runs/50417964297 ·
  Artefacto `LaserPlan-debug` ID `17279199590` (API 13.705.590 bytes, digest
  zip `sha256:1112a0f248acbef23f027332280176addb76564b55c75e6718e674dd07381da8`,
  creado 2026-12-19T00:31:11Z, expira 2027-01-02T00:31:10Z, URL
  https://github.com/oeljulio/LaserPlan/actions/runs/50417964297/artifacts/17279199590).
  APK descargado `app-debug.apk` 14.368.232 bytes, SHA-256
  `351ef4fbf4cf933a86a731edd3476b4fd42bcbc4168bb886cec90da32945bace`;
  `unzip -t` sin errores; 4 assets `assets/third_party/`
  (JTS-LICENSES.md, THIRD_PARTY_NOTICES.txt, EDL 1.0, EPL 2.0). Metadatos con
  `aapt2`: paquete `com.personal.laserplan`, versionCode 1, versionName 0.1.0,
  compileSdkVersion 37, minSdkVersion 26, targetSdkVersion 36; `apksigner
  verify`: APK Signature Scheme v2 correcto, firmante único `CN=Android Debug`,
  certificado SHA-256
  `44ace335bb6f6a64782666fa2ff2a27f7722874cf3146565e18b025d33f8d0af` (RSA
  2048). El commit documental posterior que registra esta evidencia no fue
  probado por la ejecución CI de `8a31fed`.
- **Limitaciones y seguimientos históricos no bloqueantes de F5.0:** no hay
  medición Android real de frame time/FPS/jank ni build Release/R8 (la medición
  de rendimiento corresponde a **F5.4, aplazada**); no se declara 60 FPS.
  Siguen sin optimizar las asignaciones de `Path` por frame en paredes/habitaciones/
  primitivas, el formateo de etiquetas de pared/cotas más allá de la caché de
  `TextMeasurer`, la recomposición de paneles de selección y del `EditorScreen`
  ante cada cambio de estado, el coste del bucle de intersecciones sobre el
  subconjunto de paredes cercanas en planos muy densos y la validación O(n²) en
  commits (fuera del bucle de puntero); no se hicieron cambios especulativos
  sin evidencia. Auditoría independiente Nemotron 3.5 Super VL 120B: **APTO**
  sin bloqueantes (observación no bloqueante: limpiar `vertexDragExcludedIds`
  también en `setMode`; inofensivo porque el siguiente `beginVertexDrag` lo
  reemplaza y no se usa con `dragVertexId` nulo). Validación funcional física
  en dispositivo confirmada por el usuario; F5.0 cerrada. La medición Android
  real de FPS/frame time/jank corresponde a **F5.4, aplazada**.

#### F5.1 — Accesibilidad e internacionalización (publicado, verificado en CI y validado funcionalmente en dispositivo)
- **Estado:** alcance F5.1 implementado en `:app`, publicado en
  `raw-union-candidate` (commit `263cd9a`, CI oficial `50373253101` `success`);
  validación funcional física en dispositivo confirmada por el usuario. Los
  seguimientos históricos no bloqueantes (incluida la medición de rendimiento
  de F5.4 aplazada) se documentan aparte y no se confunden con esa validación;
  `:geometry` no modificado; RAW_UNION, Undo/Redo y arquitectura intactos.
- **Archivos nuevos:** `EditorMessage.kt`, `ui/EditorAccessibility.kt`,
  `ui/EditorKeyboard.kt`, `ui/EditorText.kt`; tests nuevos
  `EditorMessageTest.kt`, `ui/EditorAccessibilityTest.kt`,
  `ui/EditorKeyboardShortcutsTest.kt`.
- **Archivos modificados principales:** `Selection.kt`
  (`ToolCategory.label -> EditorMessage`); `EditorNavigationModel.kt` (todas las
  etiquetas/descripciones a `EditorMessage(R.string.nav_*)`; catálogo sin textos
  hardcodeados); `EditorErrorMessages.kt` (constantes y mensajes a
  `EditorMessage`); `EditorIntent.kt` (`ReportError(EditorMessage)`);
  `EditorUiState.kt` (`statusMessage/errorMessage/undoLabel/redoLabel:
  EditorMessage?`); `EditorViewModel.kt` (mensajes de estado/error a
  `EditorMessage`/`pluralEditorMessage`); `EditHistory.kt` +
  `EditorUseCases.kt` + `EditorDimensionUseCases.kt` (etiquetas de historial a
  `EditorMessage(R.string.undo_*)`); `WallJoinUiPresentation.kt` (`banner` se
  compone en UI con `wallJoinBannerText(info, fallbackBanner)`; diagnósticos
  técnicos se conservan); `EditorDimensionRenderPolicy.kt`
  (`formatValueMm(value, locale)` con separador decimal del locale;
  `label(resolution, orphanLabel, degenerateLabel, locale)` sin textos
  hardcodeados); `EditorBottomBar.kt`, `EditorContextMenu.kt`, `EditorScreen.kt`,
  `strings.xml` (418 strings + 4 plurals; incluye `nav_*` generados por catálogo
  y plurales para avisos/estados con cantidad).
- **i18n:** textos de UI/catálogo/errores/estados/etiquetas Undo/Redo extraídos
  a `strings.xml`; resolución en Compose con `resolveEditorMessage`/
  `editorMessageText`/`rememberEditorMessageResolver`; soporte de plurales en
  `EditorMessage` (`pluralEditorMessage`, `isPlural`, `quantity`,
  `pluralsResId`); formato numérico de campos y textos con
  `Locale.getDefault()`/recursos; `EditorDimensionRenderPolicy.formatValueMm`
  usa locale (pruebas con `es-ES` coma y `en-US` punto). Se conservan como datos
  de dominio pendientes de decisión: nombres automáticos de habitación `"Área N"`
  (`geometry/.../RoomNaming.kt`) y `roomName: String = "Habitación"`
  (`FloorPlan.kt`/`EditorUseCases.kt`); los detalles técnicos de excepciones/
  diagnósticos (`errorDetail`, mensajes de `:geometry`) siguen siendo diagnósticos
  en español (no son textos de chrome localizados).
- **Accesibilidad:** `ToolIconButton` sustituyó `pointerInput`/`detectTapGestures`
  por `combinedClickable` con `Role.Button`, `semantics(mergeDescendants=true)`
  con `contentDescription`, `stateDescription` (rejilla Activada/Desactivada),
  `selected`/`disabled`; tamaño 48 dp. Canvas:
  `semantics { contentDescription = ... }` con herramienta activa + selección,
  `focusable()`, atajos de teclado físico (`onKeyEvent`) vía
  `EditorKeyboardShortcuts` (flechas pan 40 px, `=`,`+`,NumPadAdd zoom 1.2,
  `-`,NumPadSubtract 0.8, Escape cancelar/salir/limpiar selección,
  Delete/Backspace abrir confirmación de borrado). Barra inferior: `selectable`
  con `Role.Tab`, `selected`, `contentDescription`, `heightIn(min=48.dp)`,
  etiquetas con `maxLines=2` y la ranura inferior pasó de `height(52.dp)` a
  `heightIn(min=52.dp)` para escalado de fuente. Menú contextual:
  `clickable(role=Role.Button)`, `selected`/`disabled`, descripciones accesibles
  localizadas, `heightIn(min=48.dp)`, `maxLines=3`. HUD activo con
  `liveRegion=Polite`. Descripción de selección anunciada con
  `AccessibilityManager`/`AccessibilityEvent` (compatible API 26-36; sin
  dependencia nueva). Status y banner RAW_UNION con `liveRegion=Polite` en el
  `Text`; banner de error con `liveRegion=Assertive`; aviso de cotas huérfanas
  con `clearAndSetSemantics`; rellenos con `selectable(role=Role.RadioButton)`.
  Banner RAW_UNION pasó de colores rojo/ámbar hardcodeados a
  `errorContainer/onErrorContainer` y `tertiaryContainer/onTertiaryContainer`.
  Botones TextButton de "Ver detalles" y "Aplicar" con `heightIn(min=48.dp)`.
  Objetivo táctil centralizado en `EditorAccessibility.MIN_TOUCH_TARGET_DP` y
  usado por la UI. No se añadieron dependencias de test UI.
- **Auditoría final Nemotron 3.5 Super VL 120B:** dictamen **APTO** sin
  bloqueantes; confirmó alcance F5.0+F5.1, ausencia de cambios en `:geometry`,
  RAW_UNION/JTS, Undo/Redo, offline y coherencia documental. Observaciones no
  bloqueantes: `EditorViewModel` conserva un mensaje de aserción interno en
  español (diagnóstico no visible); `strings.xml` solo cubre el locale por
  defecto; `EditorErrorMessages.fromThrowable` depende de patrones de texto de
  excepciones en español; el Canvas usa `focusable()` sin `FocusRequester`
  (foco por Tab, verificación en dispositivo pendiente); `compileSdk 37` en
  metadatos/`PROJECT_STATUS` frente a `37.2` en `AGENTS.md`/workflow es
  inconsistencia documental conocida. Se corrigió antes de publicar el uso de
  `EditorAccessibility.MIN_TOUCH_TARGET_DP` y se aclaró la base 208->221.

#### Seguimientos históricos de F5 y F5.4 (fases cerradas; F5.4 aplazada)
- F5.0, F5.1, F5.2.1, F5.2.2 y F5.2.3 están cerradas y con validación física
  confirmada por el usuario. Las mediciones específicas de rendimiento Android
  (60 FPS/frame time/jank) permanecen dentro de **F5.4 aplazada**; no se
  declaran cubiertas ni se añadieron dependencias de medición. Las tareas
  descartadas (háptica, RTL, idiomas adicionales y tareas de orientación) no
  son pendientes; TalkBack no es requisito de aceptación.
- F5.2.1 (GRID/SNAP/ORTO) y F5.2.2 (visibilidad de panel de propiedades)
  publicados en `raw-union-candidate` (commit `41625959de61c43467ae2e5d53fe0726548b7edc`, CI oficial `50472455910`
  `success`, artefacto APK ID `17303289722`, SHA-256 `317ac398deda30c156fc6d3a24a70582d61c0b7c7342528f23dac630688991ec`); validación
  física en dispositivo confirmada por el usuario (2026-12-19); detalle en
  `docs/PLAN_EDITOR_2D.md` §F5.2 y en el historial de esta sección.
- F5.2.3 publicado en commit `42fef1c` (CI oficial `50480854489` `success`,
  artefacto `LaserPlan-debug` ID `17307570611`, APK SHA-256
  `02b436fb17600e864f58f4e2c078a92e88a54996f40399a859dbc95dc10ae4ba`) con
  bottom sheet de propiedades de exactamente dos estados (Principal/Completo) y
  SNAP independiente junto a ORTO; validación física en dispositivo confirmada
  por el usuario (2026-12-19; funcionamiento completo, TalkBack no es
  requisito). F5.2.3 cerrada y validada.
- F5.2+ descartado por decisión de producto (no pendiente): gestión
  avanzada del bottom sheet fuera de los dos estados de F5.2.3, háptica,
  teclado numérico propio/IME, orientación/estado transitorio, RTL y corrección
  de contraste canvas.
- F5.4 (caché por revisión, culling general, sin allocaciones, lupa) aplazada
  hasta completar la aplicación; no implementada y no reabre F0–F5.2.3.
- Riesgo documentado: `EditorErrorMessages.fromThrowable` mapea patrones de
  texto de excepciones en español; es frágil si cambian esos mensajes en
  `:geometry`.
- Mensaje de aserción interno de `EditorViewModel` (invariante de captura
  inicial) permanece en español como diagnóstico no visible en UI;
  `compileSdk` 37/37.2 es inconsistencia documental conocida (no bloqueante).
- Corrección de regresión visual F5.1 publicada (commit
  `2012e64f0452323d87451f40bb16bb06a65d31cd`; CI oficial `50395239934`
  `success`; APK oficial `LaserPlan-debug` ID `17270802885`, SHA-256
  `6be9c1c44b7074dc5417d9bf71153ef810befc33326ada54602d7c4e5b4fd33c`):
  validación funcional física en dispositivo confirmada por el usuario; no se
  confunde con pruebas específicas ni mediciones pendientes. Estado histórico
  de la rama candidata, hoy integrado en `main` (`837e247`); sin tags ni releases.
- F5.0/F5.1 publicados históricamente en la línea hoy integrada en `main`
  (commit `263cd9a`; commit documental posterior no probado por la ejecución CI
  de `263cd9a`); sin tags ni releases.
- Optimización de rendimiento F5.0 publicada en `raw-union-candidate`
  (commit `8a31fed`; CI oficial `50417964297` `success`; APK oficial
  `LaserPlan-debug` ID `17279199590`, SHA-256
  `351ef4fbf4cf933a86a731edd3476b4fd42bcbc4168bb886cec90da32945bace`):
  validación funcional física en dispositivo confirmada por el usuario; queda
  pendiente la medición Android real de FPS/frame time (no declarar FPS ni
  F5.0 cerrada en rendimiento).

#### F5.2.1 — GRID, SNAP y ORTO (2026-12-19, `raw-union-candidate`, publicado)

- **Estado:** implementado y publicado en `raw-union-candidate` (commit
  `41625959de61c43467ae2e5d53fe0726548b7edc`, base `b00bf89`); estado histórico de la rama candidata, hoy integrado en `main` (`837e247`); sin tags ni releases. CI oficial run `50472455910` `success`; validación física en dispositivo
  confirmada por el usuario (2026-12-19).
- **Decisiones y cambios:**
  - `:geometry` incorpora `AngularConstraint` puro (sin Android ni tipos de
    presentación): restringe a los 8 incrementos de 45° (0°…315°) mediante
    dirección unitaria exacta, referencia y vector nulo deterministas; ORTO no
    es exclusivo de 90°.
  - La restricción se separa de `SnapEngine`: el ViewModel deja de usar
    `alignmentAnglesDeg` para ORTO y aplica `AngularConstraint.applyToSnap`
    después del snapping. Un candidato explícito a referencia geométrica
    (vértice, extremo, intersección, punto medio, eje, cara, hueco,
    perpendicular, extensión) se preserva; sin snap o con fallback de
    rejilla/alineación se proyecta el punto sobre la dirección de 45° más
    cercana y se descarta el candidato si el punto cambia. GRID, SNAP y ORTO
    conservan estados independientes.
  - `EditorScreen`: botón ORTO `∠` inmediatamente a la derecha de GRID en la
    barra superior, con `selected`, `stateDescription`, etiquetas accesibles y
    tooltip; controles independientes de GRID (`▦`/`▢`). Se retira el botón
    ORTO duplicado del `DraftPanel`; nuevas cadenas
    `editor_enable_ortho`/`editor_disable_ortho`/`editor_ortho_state_on/off`.
  - ORTO se aplica a la creación interactiva (pared, línea, rectángulo
    geométrico/arquitectónico y círculo) respecto del punto de inicio y al
    arrastre de vértices respecto de la posición original del vértice
    arrastrado; el modelo solo cambia al soltar. La entrada numérica explícita
    de ángulo/longitud no se redondea; la medición, huecos y el arrastre de
    cota (offset escalar normal ya restringido) no se alteran.
- **Pruebas añadidas:** `AngularConstraintTest` (6 casos `:geometry`),
  `EditorF521OrthoTest` (16 casos JVM `:app`: 8 ángulos, proyección
  intermedia, on/off, recomputación de borrador, snap explícito en toque y
  arrastre, entrada numérica, arrastre de vértice con/sin ORTO, línea,
  rectángulos arquitectónico/geométrico, círculo, GRID+SNAP combinados),
  `EditorF521OrthoUiTest` (Robolectric/Compose: botón ORTO junto a GRID,
  símbolos, estados semánticos y conmutación independiente) y actualización de
  `DrawingF1Test` (ORTO ya no genera candidato `ALIGNMENT`).
- **Verificación local diagnóstica (NO oficial):** pruebas dirigidas
  `AngularConstraintTest` 6/6, `EditorF521OrthoTest` 16/16,
  `EditorF521OrthoUiTest` 1/1 y `DrawingF1Test` correctas; suite `:geometry`
  336/336 correcta y suite `:app:testDebugUnitTest` 264/264 correcta en
  ejecución local combinada. Revisión independiente Nemotron 3.5 Super VL 120B:
  **APTO** con observaciones no bloqueantes; se corrigió la conservación
  inconsistente de `snapCandidate` en arrastre de rectángulo/círculo con
  ORTO+grid fuera de eje y se añadieron pruebas de arrastre con snap explícito
  y rectángulo arquitectónico.
- **Verificación oficial CI y APK (2026-12-19):** CI run `50472455910` `success`
  (`workflow_dispatch` sobre `raw-union-candidate`, 2026-12-19T09:46:13Z–09:51:23Z;
  commit verificado `41625959de61c43467ae2e5d53fe0726548b7edc`; job `155736402627` "Build, tests and APK", 5m2s;
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug`, `BUILD SUCCESSFUL in 4m 35s`, `Upload debug APK`).
  URL: https://github.com/oeljulio/LaserPlan/actions/runs/50472455910 · Artefacto
  `LaserPlan-debug` ID `17303289722` (API 13.708.439 bytes, digest zip
  `sha256:7125b23db1c41358cb069ea476a32de10a43d71369a8711865f6f4b8b8fa10`, creado 2026-12-19T09:51:20Z, expira
  2027-01-02T09:51:19Z). Descargado y verificado: `LaserPlan-debug.zip`
  13.708.439 bytes con SHA-256 coincidente y `unzip -t` correcto;
  `app-debug.apk` 14.369.072 bytes, SHA-256 `317ac398deda30c156fc6d3a24a70582d61c0b7c7342528f23dac630688991ec`, `unzip -t` correcto;
  `aapt2`: paquete `com.personal.laserplan`, versionCode 1, versionName
  0.1.0, compileSdkVersion 37, minSdkVersion 26, targetSdkVersion 36;
  `apksigner verify`: APK Signature Scheme v2 correcto, firmante único
  `CN=Android Debug`, certificado SHA-256 `29864bfa1ec56813cfd1bb2088d917d74f67fb5c379a1f9b0174c143240b5a2f`; 4 assets
  `assets/third_party/` presentes. La validación física en dispositivo fue
  confirmada por el usuario (2026-12-19) y el commit documental posterior no
  fue probado por esta ejecución.

#### F5.2.2 — Visibilidad del panel de propiedades (2026-12-19, `raw-union-candidate`, publicado)

- **Estado:** implementado y publicado en `raw-union-candidate` (commit
  `41625959de61c43467ae2e5d53fe0726548b7edc`, base `b00bf89`); CI oficial run `50472455910` `success`; validación
  física en dispositivo confirmada por el usuario (2026-12-19).
- **Decisiones y cambios:**
  - `EditorInteractionPolicy.kt` centraliza `EditorPanelPolicy` pura y
    `EditorPanelKind` (`NONE`, `EXTERIOR_DIMENSION_PREVIEW`, `DRAFT`,
    `ROOM_CREATION`, `DIMENSION_TOOL`, `PROPERTIES`). Un único panel puede
    mostrarse; las propiedades solo aparecen en `SELECT` con selección y sin
    operación activa.
  - Operaciones activas que ocultan propiedades: herramienta activa (modo
    distinto de `SELECT`), borrador, arrastre de vértice, arrastre de cota,
    previsualización de cotas exteriores y creación de habitación. Se conservan
    los paneles de operación necesarios (borrador, habitación, acotación) sin
    superponer propiedades; `WALL` mantiene solo el HUD con «Salir».
  - `EditorScreen` renderiza un único `EditorPanel` según el `EditorPanelKind`
    calculado por la política; se elimina la lógica booleana duplicada.
  - `EditorViewModel` conserva la selección válida al entrar en una herramienta
    (`selectionBeforeTool`) y la restaura al salir si la herramienta no dejó
    una selección nueva válida; los borradores/gestos se cancelan sin crear
    geometría ni alterar historial.
- **Pruebas añadidas:** `EditorPanelPolicyTest` (9 casos puros: selección en
  reposo, WALL, borradores, herramientas activas, habitación, acotación,
  arrastres de vértice/cota y prioridades),
  `EditorF522PanelVisibilityTest` (7 secuencias completas de selección,
  creación, modificación, arrastre de vértice/cota, habitación,
  confirmación/cancelación y conservación de selección).
- **Verificación local diagnóstica (NO oficial):** pruebas dirigidas
  `EditorPanelPolicyTest` 9/9 y `EditorF522PanelVisibilityTest` 7/7 correctas;
  suite combinada local `:geometry:test` 336/336 y
  `:app:testDebugUnitTest` 264/264 correctas; `:app:lintDebug` y
  `:app:assembleDebug` locales correctos (APK diagnóstico no oficial, no
  publicado); CI oficial `50472455910` `success` con APK oficial verificado
  (artefacto `17303289722`, APK SHA-256 `317ac398deda30c156fc6d3a24a70582d61c0b7c7342528f23dac630688991ec`).

#### F5.2.3 — Panel de propiedades en dos estados y SNAP (2026-12-19, `raw-union-candidate`, publicado y validado físicamente)

- **Estado:** implementado y publicado en `raw-union-candidate` (commit
  `42fef1c2cd3cf44247b361a3e854a51de9a9c563`, base `ee8b8a3`; F5.2.1/F5.2.2
  publicados en CI `50472455910`); estado histórico de la rama candidata, hoy integrado en `main` (`837e247`); sin tags ni releases. CI oficial run `50480854489` `success` y APK verificado;
  validación física en dispositivo confirmada por el usuario (2026-12-19;
  funcionamiento completo). F5.2.3 cerrada y validada. Sin dependencias nuevas
  y sin cambios en `:geometry`/`SnapEngine`.
- **Panel de propiedades (`EditorPropertySheetPolicy.kt`, `EditorScreen.kt`):**
  - `EditorPropertySheetPolicy` pura define exactamente dos estados
    (`PropertySheetState.PRINCIPAL`/`COMPLETO`), los `PropertyField` reales por
    entidad y la transición por gesto vertical
    (`stateAfterVerticalDrag`, umbral `24 dp`).
  - Bottom sheet no modal propio en la columna del layout (no
    `ModalBottomSheet`/`BottomSheetScaffold` de Material 3) con asa/gesto
    vertical y control segmentado Principal/Completo (`Role.Tab`, `selected`,
    `contentDescription`), título del objeto, contenido con scroll vertical,
    alto máximo 42 % del alto útil (tope 340 dp) y Eliminar en pie. Al cambiar
    de selección se reinicia a Principal y el scroll vuelve al inicio al
    cambiar de estado. `safeDrawingPadding` cubre IME/teclado; al ser hijo de
    la columna no se superpone a HUD, borradores ni banners.
  - Contenido real por entidad (sin campos ficticios; métricas/valores
    derivados solo lectura):
    - Pared: Principal Longitud y Espesor; Completo añade Altura, Ángulo,
      Inicio X/Y, Dividir en e Invertir eje.
    - Hueco puerta/ventana/paso: Principal Ancho y Alto; Completo añade
      Posición e Invertir cara.
    - Habitación: Principal Nombre y métricas; Completo añade Número;
      Guardar actualiza identidad.
    - Círculo: Principal Radio y Centro X/Y; Completo añade Relleno.
    - Rectángulo geométrico: Principal métricas; Completo añade Relleno.
    - Línea geométrica: Longitud derivada; Vértice: X/Y.
    - Cota: Principal valor y Offset; Completo añade Nivel e Invertir lado.
  - Todos los controles emiten intents existentes hacia casos de uso con
    validación/transacción/`EditRecorder`/Undo-Redo; se conserva
    `EditorPanelPolicy` de F5.2.2 (propiedades ocultas durante herramienta,
    borrador, arrastres, previsualizaciones y creación de habitación).
  - `NumericPropertyField` compacto en fila con botón Aplicar de 48 dp y
    `contentDescription` «Aplicar <campo>»; controles de estado y Eliminar de
    48 dp.
- **SNAP (`EditorUiState.kt`, `EditorIntent.kt`, `EditorViewModel.kt`,
  `EditorScreen.kt`):**
  - `EditorUiState.snapEnabled` (sustituye el antiguo `snapToVertices` no
    usado) y `EditorIntent.ToggleSnap`; botón `🧲` inmediatamente a la derecha
    de ORTO `∠` (orden GRID, ORTO, SNAP, zoom−/+, ajustar) con
    `selected`/`stateDescription` y etiquetas accesibles
    (`editor_enable_snap`/`editor_disable_snap`/`editor_snap_state_on/off`).
  - `EditorViewModel.snapAt` y el arrastre de vértices pasan `emptyMap()` a
    `SnapEngine` cuando SNAP está desactivado, sin duplicar ni alterar el
    motor; GRID conserva rejilla visual y fallback de rejilla; ORTO sigue
    aplicando `AngularConstraint` tras el snap; los tres controles son
    independientes y `toggleSnap()` recalcula el borrador activo.
  - Barra superior con `horizontalScroll` y hueco central adaptativo: en
    `w411dp` se mantiene el agrupado y en `w360dp` GRID/ORTO/SNAP quedan
    visibles y operativos (el resto se desplaza).
- **Pruebas añadidas (19):**
  - `EditorPropertySheetPolicyTest` (9 JVM): estados, campos por entidad,
    superset Completo, umbral de gesto y selección vacía.
  - `EditorF523PrecisionControlsTest` (6 JVM): independencia GRID/ORTO/SNAP;
    snap a vértice on/off; fallback GRID con SNAP off; arrastre de vértice;
    edición de pared en Principal/Completo con selección y Undo/Redo; edición
    de hueco, habitación, círculo, rectángulo y cota con Undo/Redo.
  - `EditorF523PropertySheetUiTest` (4 Robolectric/Compose): botón SNAP junto
    a ORTO con estados semánticos independientes; panel con dos estados por
    control y gesto, adaptación pared→círculo, no solapamiento con canvas/barra
    inferior; edición con Invertir eje + Undo/Redo conservando selección y
    estado; controles visibles en pantalla de 360 dp.
- **Verificación local diagnóstica (NO oficial):** `:app:testDebugUnitTest`
  283/283 correctas (264 previas + 19 nuevas; 0 fallos/errores),
  `:app:lintDebug` correcto con 0 errores y 4 avisos preexistentes
  (`OldTargetApi`, `AndroidGradlePluginVersion`, `DataExtractionRules`,
  `MissingApplicationIcon`); `:app:compileDebugKotlin` correcto. No se ejecutó
  `:geometry:test` (sin cambios en `:geometry`) ni `:app:assembleDebug` local
  en la sesión previa. La compilación local no se considera evidencia oficial.
- **Verificación oficial CI y APK (2026-12-19):** CI run `50480854489`
  `success` (`workflow_dispatch` sobre `raw-union-candidate`,
  2026-12-19T11:18:00Z–11:23:39Z; commit verificado
  `42fef1c2cd3cf44247b361a3e854a51de9a9c563`; job `155762396361` "Build,
  tests and APK", 5m31s; `:geometry:test`, `:app:testDebugUnitTest`,
  `:app:lintDebug`, `:app:assembleDebug`, `BUILD SUCCESSFUL in 5m 6s`,
  `Upload debug APK`). URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/50480854489 · Artefacto
  `LaserPlan-debug` ID `17307570611` (API 13.724.153 bytes, digest zip
  `sha256:9eafbce72acf48140c5d1d5fabca21f45a7b5e170cc176ab4eccd4b39556366d`,
  creado 2026-12-19T11:23:36Z, expira 2027-01-02T11:23:35Z). Descargado y
  verificado: `app-debug.apk` 14.390.128 bytes, SHA-256
  `02b436fb17600e864f58f4e2c078a92e88a54996f40399a859dbc95dc10ae4ba`,
  `unzip -t` sin errores; `aapt2`: paquete `com.personal.laserplan`,
  versionCode 1, versionName 0.1.0, compileSdkVersion 37, minSdkVersion 26,
  targetSdkVersion 36; `apksigner verify`: APK Signature Scheme v2 correcto,
  firmante único `CN=Android Debug`, certificado SHA-256
  `23ce345455b9213341dd03caebb2e29ad8cf12a44c9e3ec48a9f9c31758fd288`; 4 assets
  `assets/third_party/` presentes. El commit documental posterior que registra
  esta evidencia no fue probado por la ejecución CI de `42fef1c`.
- **Auditoría independiente Nemotron 3.5 Super VL 120B (solo lectura):**
  **APTO con observaciones no bloqueantes**. Confirmó dos estados, transición
  por gesto/control, contenido por entidad sin controles ficticios, F5.2.2
  intacto, SNAP independiente sin tocar `SnapEngine`, transacciones/Undo-Redo,
  accesibilidad 48 dp/semantics y strings. Observaciones no bloqueantes:
  implementación de sheet propio documentada (no `ModalBottomSheet` M3),
  emoji `🧲` y teclado físico a validar en dispositivo físico (posteriormente
  confirmados por el usuario el 2026-12-19), `WALL_START_POSITION` funcional
  existente; TalkBack no es requisito. No detectó defectos de lógica ni de
  compilación.
- **Validación física:** confirmada por el usuario (2026-12-19) con
  funcionamiento completo, incluidos SNAP `🧲`, gesto/scroll del sheet,
  teclado/IME y escalado de fuente; TalkBack no es requisito. F5.2.1/F5.2.2 y
  F5.2.3 cerradas y validadas físicamente. Sin pendientes de F5.2.3.

### F2 — Relleno opcional de rectángulos y círculos (2026-12-17, rama `raw-union-candidate`)

- **Estado:** implementado, publicado en la rama `raw-union-candidate` (commit
  `185cc54e06d0d7ff6bb942a3050c6ff6b567bd19`) y verificado en CI oficial run
  `50165764050` (`success`, `workflow_dispatch`, job `154700430753`, 5m27s).
  Sin merge a `main`, tags ni releases. El commit documental posterior que
  registra esta evidencia no fue probado por esa ejecución.
- **Decisiones y cambios:**
  1. Nuevo `FillStyle(colorArgb: Long = DEFAULT_COLOR_ARGB)` puro en `:geometry`
     (sin Android/Compose), con validación ARGB de 32 bits. `RectangleElement` y
     `CircleElement` incorporan `fill: FillStyle? = null` al final de sus
     parámetros; `null` es el valor por defecto (sin relleno). `FloorPlan` y los
     casos de uso de creación aceptan `fill` opcional; los dibujos nuevos de
     Paredes/Rectángulo/Círculo nacen con `fill = null`.
  2. `GeometryModel.updateMetadata` admite `fill` como metadato no geométrico
     (la comparación geométrica ya no lo incluye); los tests verifican que
     cambiar `fill` no modifica geometría y que la geometría sigue protegida.
  3. Nuevos casos de uso transaccionales `SetCircleFillUseCase` y
     `SetRectangleFillUseCase` con `EditRecorder` (`Cambiar relleno de
     círculo/rectángulo`), integrados con `EditHistory` (Undo/Redo). Nuevos
     intents `SetCircleFill` y `SetRectangleFill` y handlers en
     `EditorViewModel`; no alteran ID, geometría, paredes, habitaciones ni
     huecos.
  4. Render: `EditorPrimitiveRenderPolicy` deriva `PrimitiveRenderStyle`
     (contorno siempre presente; `fillColorArgb` solo si `fill != null`).
     `EditorScreen` dibuja relleno opcional debajo del contorno en rectángulos y
     círculos; `drawDraftPreview` usa `draftPrimitiveRenderStyle()` con
     `fillColorArgb = null` y solo contorno discontinuo.
  5. Panel de propiedades: `FillPropertyControl` en `CirclePanel` y
     `RectanglePanel` permite activar relleno, elegir entre 4 presets de color
     (Marrón, Azul gris, Verde, Ámbar) y quitarlo; controles de 48 dp con
     `contentDescription`. Si el relleno actual es un color personalizado no
     incluido en los presets, se muestra un preset «Personalizado» con su color.
     `RectanglePanel` recibe `onIntent`.
- **Archivos:** `geometry/.../FillStyle.kt` (nuevo), `RectangleElement.kt`,
  `CircleElement.kt`, `FloorPlan.kt`, `GeometryModel.kt`,
  `EditorUseCases.kt`, `EditorIntent.kt`, `EditorViewModel.kt`,
  `EditorScreen.kt`, `EditorPrimitiveRenderPolicy.kt` (nuevo); pruebas nuevas
  `geometry/.../FillStyleTest.kt` (5), `EditorPrimitiveFillTest.kt` (6),
  `ui/EditorPrimitiveRenderPolicyTest.kt` (5); `AGENTS.md` y
  `docs/PLAN_EDITOR_2D.md` §12.6 actualizados.
- **Pruebas y comprobaciones locales (diagnósticas, no oficiales):**
  - `:geometry:test`: **285 pruebas, 0 fallos** (280 previas + 5 nuevas).
  - `:app:testDebugUnitTest`: **188 pruebas, 0 fallos** (177 previas + 11 nuevas).
  - `:app:lintDebug`: `BUILD SUCCESSFUL`.
  - `git diff --check` correcto.
- **Verificación oficial CI (run `50165764050`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-17T21:48:47Z–21:54:19Z), commit verificado
  `185cc54e06d0d7ff6bb942a3050c6ff6b567bd19`, conclusión `success`, job
  `154700430753` "Build, tests and APK" (21:48:51Z–21:54:18Z, 5m27s).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:assembleDebug`,
  `:app:lintDebug` (`BUILD SUCCESSFUL in 4m 55s` en la tarea Gradle) y
  `Upload debug APK` correctos; única anotación no bloqueante: Gradle 9.6.0
  out-of-date. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/50165764050
- **Artefacto `LaserPlan-debug` (run `50165764050`):** ID `17166909134`
  (13.566.591 bytes en API; digest zip
  `sha256:851c9d7e56d6d561ed68d88ae57ebe5e6e1038d252bbfd8e4bce932a3099fb5b`,
  creado 2026-12-17T21:54:16Z, expira 2026-12-31T21:54:14Z); APK descargado
  14.057.648 bytes, SHA-256
  `a74e09dc571cc2b4eb7b774c45585abfde345d38a7b13c0c1db680226ecd6872`
  (descarga repetida con el mismo SHA-256; `unzip -t` sin errores). Metadatos
  `com.personal.laserplan`, versionCode 1, versionName 0.1.0, compileSdk 37,
  targetSdk 36, minSdk 26, firma Android Debug v2 (certificado SHA-256
  `7e08d23484ab2815c93355ddeb5235c14399476615bd11f77ec4ed36304cc312`) y 4
  assets `assets/third_party/` de licencias/avisos JTS 1.20.0.
- **Auditoría Nemotron 3.5 Super VL 120B:** revisión independiente de solo
  lectura; **sin bloqueantes**. Confirmó la pureza de `FillStyle` en `:geometry`,
  compatibilidad de constructores, render condicional con contorno siempre y
  borradores sin relleno, panel accesible, Undo/Redo transaccional y ausencia de
  cambios en paredes/RAW_UNION/topología/hit-testing. Observaciones no
  bloqueantes: `updateMetadata` no registra historial (consistente con
  `layerId`/`visible`; la UI usa los use cases con recorder), y conservar un
  relleno personalizado no preset en el panel (atendido con el preset
  «Personalizado»).
- **Riesgos/pendientes:** verificación física en dispositivo Android de panel,
  render y contraste; no hay prueba Compose UI instrumentada del canvas/panel;
  persistencia F6.1 futura deberá conservar `fill`; la selección de
  círculo/rectángulo no se resalta en `drawSelectionHighlight` (comportamiento
  preexistente, fuera del alcance). No modificados: paredes, RAW_UNION,
  topología, habitaciones, huecos, hit-testing, dependencias ni módulos.

### F1 — Simplificación de Construir → Paredes → Lineal y errores de construcción (2026-12-17, rama `raw-union-candidate`)

- **Estado:** implementado, publicado en la rama `raw-union-candidate`
  (commit `4d5c7b7f7ed3500390124b69db8b089d3032de96`) y verificado en CI oficial
  run `50143567761` (`success`, `workflow_dispatch`, job `154622074800`,
  7m37s). En esa fecha sin merge a `main`, tags ni releases; posteriormente
  integrado en `main` (`837e247`). El commit documental posterior que registra
  esta evidencia no fue probado por esa ejecución.
- **Alcance y decisiones:**
  1. Paredes → Lineal: primer toque fija el punto inicial; segundo toque crea
     inmediatamente la pared mediante `CreateWallBetweenUseCase` (transacción,
     `validatePlan`, topología, snapping e historial); cada toque posterior
     inicia automáticamente el siguiente tramo desde el extremo anterior, sin
     confirmaciones intermedias.
  2. Durante la construcción en modo `WALL` no se muestra el cuadro de acciones
     ni botones Crear/Terminar/Cancelar: solo el HUD con «Salir». Se ocultó
     `SelectionPanel`/`DraftPanel` para `WALL` (`shouldShowSelectionPanel`);
     `DraftPanel` compartido se conserva sin cambios para las demás
     herramientas de dibujo (fuera del alcance).
  3. «Salir» finaliza la cadena, descarta cualquier tramo incompleto y vuelve a
     `SELECT`; las paredes ya creadas permanecen y se eliminan desde Editar.
     Se eliminó `FinishWallChain` (intent, handler y botón) y la rama `WALL` de
     `ConfirmDraft`; no queda confirmación intermedia de pared en la UI.
  4. Fiabilidad: multitouch en `WALL` emite `CancelDraft` y bloquea
     `Tap`/`DragEnd` posteriores; `pointerInput(state.mode)` cancela gestos al
     cambiar de modo; `ExitTool`/cambio de herramienta cancelan borradores,
     previews y arrastres sin crear elementos ni mutar modelo/revisión; el
     `DragEnd` tardío no crea si el borrador ya no existe.
  5. Errores: nuevo `EditorErrorMessages` mapea excepciones de dominio a
     mensajes breves en español y conserva el detalle técnico en
     `EditorUiState.errorDetail`. `EditorErrorBanner` usa
     `errorContainer`/`onErrorContainer`, borde, `liveRegion=Assertive` y
     detalle expandible con «Ver detalles»/«Ocultar detalles». `update` y
     `refresh` normalizan y limpian error/detalle al cancelar o iniciar una
     operación válida; los fallos de creación no crean geometría parcial.
  6. Se conservan internos los intents numéricos/Orto y el arrastre de pared
     (`SetDraftLengthText`, `SetDraftAngleText`, `ToggleOrtho`, `DragStart/Move/End`)
     usados por Línea/otras modalidades y pruebas de precisión; en Paredes
     Lineal no hay controles UI para ellos. Queda como decisión pendiente de
     revisión si se desea retirarlos también del motor interno.
- **Archivos:** `EditorIntent.kt`, `EditorUiState.kt`, `EditorViewModel.kt`,
  `EditorScreen.kt`, nuevos `EditorErrorMessages.kt` y
  `EditorInteractionPolicy.kt`; pruebas nuevas
  `WallConstructionSimplificationTest.kt` (10), `EditorErrorMessagesTest.kt`
  (3), `ui/EditorInteractionPolicyTest.kt` (4); actualizados `DrawingF1Test.kt`
  y `EditorToolFunctionalAuditTest.kt`; `AGENTS.md` actualizado.
- **Pruebas y comprobaciones locales (diagnósticas, no oficiales):**
  - `:app:testDebugUnitTest`: **177 pruebas, 0 fallos**.
  - `:geometry:test`: **280 pruebas, 0 fallos** (sin modificaciones en
    `:geometry`; tarea `UP-TO-DATE`).
  - `:app:lintDebug`: `BUILD SUCCESSFUL`.
  - `git diff --check` correcto.
- **Verificación oficial CI (run `50143567761`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-17T19:54:07Z–20:01:49Z), commit verificado
  `4d5c7b7f7ed3500390124b69db8b089d3032de96`, conclusión `success`, job
  `154622074800` "Build, tests and APK" (19:54:11Z–20:01:48Z, 7m37s).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:assembleDebug`,
  `:app:lintDebug` (`BUILD SUCCESSFUL in 7m 4s` en la tarea Gradle) y
  `Upload debug APK` correctos; única anotación no bloqueante: Gradle 9.6.0
  out-of-date. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/50143567761
- **Artefacto `LaserPlan-debug` (run `50143567761`):** ID `17158836397`
  (13.553.090 bytes en API; digest zip
  `sha256:3d24174232617dca7a961bacb087ca68813c8e2089cc6bfbbfb148bcddc361c2`,
  creado 2026-12-17T20:01:45Z, expira 2026-12-31T20:01:43Z); APK descargado
  14.041.264 bytes, SHA-256
  `4338ebe09621859969a1c8ebac5e67ebdc1482ff67966b00d93ce67df4821fb2`
  (descarga repetida con el mismo SHA-256; `unzip -t` sin errores). Metadatos
  `com.personal.laserplan`, versionCode 1, versionName 0.1.0, compileSdk 37,
  targetSdk 36, minSdk 26, firma Android Debug v2 (certificado SHA-256
  `ba62e4a9baa84657310b54b9bf79542bf0196abe5f584e2aaafc74c038cb8df2`) y 4
  assets `assets/third_party/` de licencias/avisos JTS 1.20.0.
- **Auditoría Nemotron 3.5 Super VL 120B:** revisión independiente de solo
  lectura; **sin bloqueantes**. Confirmó tap-tap/cadena, ausencia de panel y
  botones en `WALL`, cancelación de multitouch/cambios de herramienta,
  errores breves con detalle y ausencia de regresiones en snapping/topología/
  RAW_UNION/Undo-Redo. Señaló dos mejoras no bloqueantes: normalización de
  `errorDetail` en errores consecutivos con el mismo detalle (resuelta
  limpiando `errorDetail` solo al borrar el mensaje y declarando
  explícitamente `errorDetail` en cada error nuevo, más normalización en
  `refresh`) y pérdida de detalle en `endVertexDrag` (corregida usando el
  mapper y `setError`); también advirtió que el mapeo por mensajes de
  `:geometry` es frágil si cambian esos textos (riesgo aceptado/documentado).
  Una verificación posterior de Nemotron no detectó bloqueantes y recomendó
  evitar un flag mutable compartido; se eliminó dicho flag antes de cerrar.
  La auditoría final independiente sobre el código actual confirmó
  directamente **sin bloqueantes**: `update` limpia `errorDetail` solo con
  `errorMessage == null`, los 22 puntos que asignan `errorMessage != null`
  declaran `errorDetail` explícito, `refresh` limpia/preserva correctamente y
  no existe `writingErrorDetail`.
- **Riesgos/pendientes:** verificación física en dispositivo Android de toques,
  multitouch, HUD «Salir», banner y contraste; no hay prueba Compose UI
  instrumentada; el mapeo de errores por texto requiere mantenimiento si
  cambian mensajes de `:geometry`; no hay prueba explícita de preservación de
  `errorDetail` tras un `refresh()` exitoso ajeno; quedan intents numéricos/Orto
  internos para otras herramientas y pruebas; verificación física en
  dispositivo Android pendiente. No modificados: `:geometry`, RAW_UNION,
  topología, habitaciones, huecos, primitivas, representación, materiales,
  dependencias ni módulos.

### F0 — Navegación y separación categoría/menú (2026-12-17)

- **Estado:** implementado, publicado en rama `raw-union-candidate` (commit
  `ed32c40a12b7c14772673db26af750a8e0488e20`) y verificado en CI oficial run
  `50128092390` (`success`, `workflow_dispatch`, job `154567710651`, 7m18s).
  Sin merge a `main`, tags ni releases. El commit documental posterior que
  registra esta evidencia no fue probado por esa ejecución. Verificación
  física en dispositivo Android pendiente.
- **Causa raíz:** `toolCategory` actuaba a la vez como categoría seleccionada y
  estado del menú contextual; Directa no cerraba el menú ni limpiaba estados
  temporales; Habitaciones se mostraba con el menú derecho; Salir conservaba la
  categoría y reabría el menú; `pointerInput(Unit)` no cancelaba gestos al
  cambiar de modo.
- **Cambios:**
  1. `EditorUiState`: `selectedCategory` y `openMenuCategory` separados;
     `contextMenuCategory`; `isContextMenuOpen` excluye listado abierto y chrome
     oculto; se conserva `isCanvasPointerBlockedByOverlay`.
  2. `EditorToolCatalog.directSelectionModalityId`; Directa ejecuta
     `activateDirectSelection`: SELECT, menú cerrado, temporales limpios,
     selección válida conservada, sin mutar modelo/historial.
  3. Listados → Habitaciones: `selectedCategory = LISTINGS`, menú contextual
     oculto (`openMenuCategory = null`) y bloqueo de puntero limitado al overlay.
  4. `ExitTool`: cancela borradores, previews de habitación, medición, arrastre
     y gestos sin crear elementos; vuelve a SELECT, cierra menú y mantiene
     categoría/barra inferior.
  5. `EditorScreen`: menú derivado de `contextMenuCategory`, `BackHandler` con
     `isContextMenuOpen`, barra con `selectedCategory`, `pointerInput(state.mode)`
     para cancelar gestos activos.
- **Pruebas:** nuevo `EditorF0NavigationTest.kt` (12 pruebas); actualización de
  `EditorNavigationTest`, `EditorToolFunctionalAuditTest`, `EditorF2Test` y
  `RoomListingsEditorTest`. Verificación local diagnóstica: `:app:testDebugUnitTest`
  correcta (160 pruebas); `:geometry` sin cambios (280 pruebas).
- **Verificación oficial CI (run `50128092390`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-17T18:36:43Z–18:44:11Z), commit verificado
  `ed32c40a12b7c14772673db26af750a8e0488e20`, conclusión `success`, job
  `154567710651` "Build, tests and APK" (18:36:52Z–18:44:10Z, 7m18s).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:assembleDebug`,
  `:app:lintDebug` (`BUILD SUCCESSFUL in 6m 42s` en la tarea Gradle) y
  `Upload debug APK` correctos; única anotación no bloqueante: Gradle 9.6.0
  out-of-date. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/50128092390
- **Artefacto `LaserPlan-debug` (run `50128092390`):** ID `17152250861`
  (13.544.419 bytes en API; digest zip
  `sha256:9b02df93c91fe5ee8bab461c98050295abdfef2beea231d653084809c56a7b93`,
  creado 2026-12-17T18:44:06Z, expira 2026-12-31T18:44:03Z). Descargado con
  `gh run download`: `app-debug.apk` 14.041.264 bytes, SHA-256
  `720d4405ba35a74dae257e3a5c73bea8ce0e760813bc8c826f23ad83aae0b7bf`
  (descarga repetida con el mismo SHA-256; `unzip -t` sin errores).
  Metadatos comprobados con `aapt2`/`apksigner`: paquete
  `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`,
  compileSdkVersion 37, targetSdk 36, minSdk 26; firmado Android Debug
  (esquema v2, certificado SHA-256
  `d8929cf721a3306b7a71c163352f3dcaa9ae4adba8e761b71e327d00ea66abd9`);
  incluye los 4 assets `assets/third_party/` de licencias/avisos JTS 1.20.0.
- **Auditoría Nemotron 3.5 Super VL 120B:** sin bloqueantes; confirmó
  consistencia de estados, Directa, Listados, ExitTool y bloqueo de puntero;
  ambigüedades menores sobre `CloseMenu` y `ExitTool` en SELECT con listado
  resueltas en documentación/prueba. Deja como riesgo bajo no bloqueante el
  reinicio del detector de puntero al cambiar de modo.
- **Pendiente:** verificación física en dispositivo Android.
- **No modificado:** `main`, `:geometry`, RAW_UNION, gestos de paredes,
  primitivas, representación, topología, historial, dependencias ni módulos.

### Auditoría funcional de herramientas y corrección de bloqueo táctil (2026-12-17)

- **Estado:** implementado, publicado en rama `raw-union-candidate` (commit
  `1d4be08332993a3a3e2239a976875c7dff7620bb`) y verificado en CI oficial run
  `50079576217` (`success`, `workflow_dispatch`, job `154396338663`, 5m48s).
  Sin merge a `main`, tags ni releases. El commit documental posterior que
  registra esta evidencia no fue probado por esa ejecución. Verificación física
  en dispositivo Android con gestos reales pendiente.
- **Causa raíz:** guarda global en `EditorScreen.kt` que bloqueaba todos los gestos del Canvas cuando
  `isContextMenuOpen = (toolCategory != null)`, ignorando que el chrome estaba oculto al activar herramientas
  modales (WALL, RECTANGLE, ROOM, DOOR, WINDOW, MEASURE, LINE, GEOMETRY_RECTANGLE, CIRCLE, SELECT).
- **Correcciones:**
  1. `EditorUiState.isContextMenuOpen = toolCategory != null && isNavigationChromeVisible`
  2. `isCanvasPointerBlockedByOverlay(pointerInContextMenu, pointerInListingOverlay)` como helper puro
     que solo bloquea si el puntero está dentro del área visible del overlay.
  3. `EditorScreen.kt`: bounds en coordenadas root con `onGloballyPositioned`, conversión a root para
     el down del Canvas y uso del helper de bloqueo. Menú y overlay con `Modifier.clickable` estándar.
- **Inventario/clasificación:**
  - **IMPLEMENTADAS Y FUNCIONALES (11 modalidades):** SELECT, WALL, RECTANGLE, ROOM, DOOR, WINDOW,
    MEASURE, LINE, GEOMETRY_RECTANGLE, CIRCLE, PANEL (Habitaciones).
  - **ACCESOS CONTEXTUALES IMPLEMENTADOS:** Eliminar, Invertir cara del hueco, Invertir eje de pared (`REVERSE_WALL`), Deshacer, Rehacer.
  - **PENDIENTES (PLANNED):** Selección Múltiple, Transformar, Modificar, Suelos, Cubiertas, Pilares,
    Escaleras, Acotación, Superficies, Perímetros, Medición láser BLE, Polilínea, Arco, Polígono,
    Elipse, y listados adicionales.
- **Pruebas:** 27 nuevas pruebas en `EditorToolFunctionalAuditTest.kt`; 148 pruebas en `:app`, 280 en `:geometry`.
- **Verificación local diagnóstica (no oficial):** `:app:compileDebugKotlin` y
  `:app:testDebugUnitTest` correctos (148 pruebas `:app`); `:geometry` conserva
  sus 280 pruebas sin cambios en esta tarea.
- **Verificación oficial CI (run `50079576217`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-17T14:45:43Z–14:51:36Z), commit verificado
  `1d4be08332993a3a3e2239a976875c7dff7620bb`, conclusión `success`, job
  `154396338663` "Build, tests and APK" (14:45:47Z–14:51:35Z, 5m48s).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:assembleDebug`,
  `:app:lintDebug` (`BUILD SUCCESSFUL in 5m 23s` en la tarea Gradle) y
  `Upload debug APK` correctos; única anotación no bloqueante: Gradle 9.6.0
  out-of-date. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/50079576217
- **Artefacto `LaserPlan-debug` (run `50079576217`):** ID `17130115645`
  (13.543.350 bytes en API; digest zip
  `sha256:62992f70739381c1e18af4fb4bbe6dbcf3d4e415d78512c801755b0993b0519a`,
  creado 2026-12-17T14:51:33Z, expira 2026-12-31T14:51:31Z). Descargado con
  `gh run download`: `app-debug.apk` 14.041.264 bytes, SHA-256
  `76a7382891efe7b237c1e88dd4e6bb21448d66acf032cd470750624ccc779ac5`
  (descarga repetida con el mismo SHA-256; `unzip -t` sin errores).
  Metadatos comprobados con `aapt2`/`apksigner`: paquete
  `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`,
  compileSdkVersion 37, targetSdk 36, minSdk 26; firmado Android Debug
  (esquema v2, certificado SHA-256
  `be7747b0d85a4faad027cc82ffc6ade54597e2ef24d8a8a1821dff30afc820ce`);
  incluye los 4 assets `assets/third_party/` de licencias/avisos JTS 1.20.0.
- **Auditoría Nemotron 3.5 Super VL 120B:** sin bloqueantes; confirma solución determinista. Recomienda documentar
  y deja como no bloqueante la falta de prueba instrumentada Compose.
- **No modificado:** `main`, `:geometry`, RAW_UNION, topología, habitaciones, huecos, historial,
  dependencias, módulos, pruebas existentes de dominio.

## F0 — Base de presentación y reubicación de algoritmos (2026-12-14)
- **Estado:** implementado, publicado en `main` (commit `5bc6721`) y verificado
  en CI 49299871956 (`success`): `:geometry:test`, `:app:testDebugUnitTest`,
  `:app:lintDebug` y `:app:assembleDebug` correctos (`BUILD SUCCESSFUL in 4m 5s`);
  artefacto `LaserPlan-debug` (ID 16760021565, 12.686.020 bytes) publicado y
  descargado (`app-debug.apk`, 13.180.535 bytes, SHA-256
  `906aa51c54f524eee57f07808d0a09ad1516dba5841ab3589013d0f72414b905`).
- Plan aprobado con decisiones: sin `kotlinx.serialization` todavía; círculos
  futuros como geometría no topológica; cotas derivadas; selección múltiple
  aplazada; tolerancias resueltas explícitamente.
- Dependencias: **sin cambios**. Se comprobó que `lifecycle-viewmodel-compose`
  no está en el classpath de compilación (solo `lifecycle-viewmodel` vía
  `activity-compose`); se usa la alternativa disponible `ViewModelProvider` +
  `collectAsState`, sin añadir dependencias.
- Arquitectura:
  - `:geometry` incorpora `GeometryTolerances` (identidad de vértice 1 mm,
    epsilon geométrico 1e-6, epsilon de contorno 1e-9) y el paquete
    `geometry.edit` con `Snapping`, `HitTester` (devuelve `GeometryHit`),
    `LoopFinder` y `GeometryHit`, sin dependencias Android.
  - `:app` se divide en `editor/ui` (`EditorRoute`/`EditorScreen`), `editor/presentation`
    (`EditorViewModel`, `EditorUiState`, `EditorIntent`), `editor/application`
    (casos de uso e `EditHistory`) y `InteractionTolerances`.
  - `EditorScreen` ya no importa `GeometryModel` ni consulta el modelo: recibe
    `EditorUiState` con snapshot y emite intents.
  - `MainActivity` obtiene el ViewModel con `ViewModelProvider` y fábrica explícita.
- Edición e historial: casos de uso (`CreateWall`, `CreateRoomFromWall`,
  `AddOpening`, `MoveVertex`, `SetWallThickness`, `SetOpeningWidth`,
  `SetOpeningHeight`, `FlipOpeningFace`, `RenameRoom`, `DeleteElement`,
  `Undo`, `Redo`) con `EditRecorder` y `EditHistory` (capacidad 100, deltas por
  elemento, undo/redo mediante transacciones validadas con `FloorPlan.validatePlan`,
  control de revisión para detectar estado obsoleto, sincronización en
  operaciones sin cambio efectivo).
- UI: botones Deshacer/Rehacer en barra superior conectados al historial.
- Auditoría final F0 y corrección en `FloorPlan.moveVertex`: se reprodujo que
  mover un vértice compartido en un plano con habitaciones fallaba con
  `TransactionException: RoomElement ... outline no coincide con contorno derivado`
  (el modelo quedaba intacto y la revisión no cambiaba). Causa raíz: `moveVertex`
  actualizaba vértice, ejes de paredes y placements de huecos, pero no
  recalculaba los contornos derivados de `RoomElement`. Corrección: en la misma
  transacción se recalculan los contornos de las habitaciones afectadas mediante
  `PlanGeometry.traceClosedLoop` usando las nuevas posiciones de vértices,
  preservando `id`, `wallIds` y orientación; `validatePlan` sigue validando el
  resultado. Añadidas pruebas de movimiento del vértice inferior y superior del
  tabique compartido (orientación de contorno) y de undo/redo con dos
  habitaciones compartidas.
- Pruebas: `EditorSessionTest` sustituido por `EditorViewModelTest` (10 casos);
  nuevos `EditHistoryTest` (12 casos: undo/redo de creación, movimiento con hueco,
  espesor en pared compartida con dos habitaciones, movimiento de vértice con
  habitaciones compartidas, limpieza de rehacer, estado obsoleto, undo/redo
  múltiple, delta mixto alta/baja, capacidad, habitación, operación fallida y
  operación sin cambio efectivo); `FloorPlanTest` ampliado a 17 casos (2 nuevos
  de movimiento de vértice con habitaciones compartidas); tests de
  `Snapping`/`HitTester`/`LoopFinder` adaptados a `geometry.edit`.
- Verificación estática local previa (no oficial, sin Gradle): compilación con
  `kotlinc` de la caché de `:geometry` y del código no-UI de `:app` correcta;
  `:geometry` 127/127 pruebas y `:app` 52/52 pruebas JUnit 4 correctas; la UI
  resuelve tipos hasta la fase de generación de código Compose.
- Verificación oficial: CI 49299871956 (commit `5bc6721`), `success`;
  `:geometry:test` (127 pruebas) y `:app:testDebugUnitTest` (52 pruebas)
  correctos junto con `lintDebug` y `assembleDebug`; artefacto `LaserPlan-debug`
  publicado (ID 16760021565) y comprobado tras descarga.

## F1 — Dibujo preciso y snapping (2026-12-14)
- **Estado:** implementado, publicado en `main` (commit `46d06ed`) y verificado
  en CI 49372566366 (`success`): `:geometry:test` (183 pruebas),
  `:app:testDebugUnitTest` (71 pruebas), `:app:lintDebug` y
  `:app:assembleDebug` correctos (`BUILD SUCCESSFUL in 3m 27s`); artefacto
  `LaserPlan-debug` (ID 16800223280, 12.770.121 bytes) publicado y descargado
  (`app-debug.apk`, 13.262.455 bytes, SHA-256
  `91ae841561b7ca03cbd598753ade35db5b33976a34c9e7e7540e8707134e5d53`).
- Geometría (`:geometry`, sin Android ni dependencias nuevas):
  - `GeometryTolerances` (F0) y `PlanGeometry` ampliados con proyección sobre
    recta/segmento, `lineIntersection` (rectas infinitas) y
    `segmentIntersection` (intersección válida acotada a segmentos), ángulo
    agudo y pertenencia a segmento.
  - `SnapEngine` (`geometry.edit`): candidatos VERTEX, WALL_ENDPOINT, MIDPOINT,
    INTERSECTION, WALL_AXIS, WALL_FACE, OPENING_EDGE, OPENING_CENTER,
    PERPENDICULAR, EXTENSION (limitada), GRID y ALIGNMENT. Prioridad
    determinista: puntos explícitos > curvas > alineación > rejilla; desempate
    por distancia, IDs de origen y tipo. Rejilla y alineación actúan como
    fallback; nunca fusiona ni duplica geometría.
  - `IntersectionDetector` (`geometry.edit`): clasificación L, T, CROSS y
    OBLIQUE de intersecciones válidas de segmentos (solo segmentos, no rectas
    infinitas), detección con el plano y ajuste/proyección sobre paredes.
  - `FloorPlan.createWallBetween()`/`createWallBetweenDetailed()` con `WallAnchor`
    (vértice existente o punto nuevo resuelto a vértice existente dentro de 1 mm
    o nuevo en la misma transacción), `FloorPlan.createRectangle()` atómico con
    vértices compartidos y paredes (opcionalmente habitación), y
    `FloorPlan.createCircle()`.
  - **Corrección topológica (`TopologyEditor.kt`/`WorkingPlan`, `TopologyValidation.kt`)**:
    - `createWallAt`, `createWallBetween`/`createWallBetweenDetailed` y
      `createRectangle` resuelven intersecciones antes de publicar: L comparte
      el vértice existente; T divide la pared receptora; cruz y oblicuas dividen
      las paredes afectadas (incluida la nueva si es interior) creando un único
      vértice compartido; `createWallBetweenDetailed` devuelve todos los tramos
      creados en orden. Todo ocurre en una copia de trabajo publicada en una
      única transacción validada con rollback.
    - `FloorPlan.splitWall(model, wallId, point)` público y transaccional.
    - Al dividir una pared, los huecos conservan identidad, tipo, dimensiones,
      cara y posición física (offset ajustado a la mitad correspondiente); si
      el corte atraviesa un hueco, la operación se rechaza sin modificar el
      modelo. Las habitaciones afectadas, incluidas las que comparten pared,
      actualizan `wallIds` preservando su orden/orientación y recalculan el
      contorno; se preservan IDs de habitación y huecos.
    - `TopologyValidation` dentro de `validatePlan` rechaza paredes duplicadas,
      solapes colineales, intersecciones T/cruz/oblicuas sin vértice compartido,
      vértices duplicados dentro de 1 mm, extremos desconectados a ≤1 mm de otra
      pared y habitaciones con contorno no simple; permite encuentros legales
      L/T/cruz/oblicuos, continuación colineal con vértice compartido y paredes
      finales libres.
  - `CircleElement` no topológico (`NonTopologicalElement`), con centro, radio,
    bounds y validación; `GeometryModel.updateMetadata` soporta metadatos de
    círculos y rechaza cambios geométricos; no participa en paredes ni
    habitaciones.
- App:
  - Tolerancia táctil de snapping de 24 dp convertida a mm con densidad y
    escala del viewport (`InteractionTolerances.snapToleranceMm`), independiente
    del zoom percibido; densidad enviada desde Compose con `SetDensity`.
  - Modos nuevos `RECTANGLE` y `CIRCLE`; dibujo de pared con toque-toque y
    arrastre, previsualización fantasma, entrada numérica de longitud/ángulo
    con coma o punto decimal (`DecimalInput`), bloqueo numérico, orto 0°/45°/90°
    y cierre automático de contorno al volver al vértice origen de la cadena.
  - Casos de uso `CreateWallBetweenUseCase` (usa `createWallBetweenDetailed` y
    la cadena continúa desde el último tramo creado), `CreateRectangleUseCase` y
    `CreateCircleUseCase` integrados con `EditRecorder`/`EditHistory` (undo/redo
    por deltas transaccionales). `EditorUiState`/`EditorIntent` ampliados con
    borrador, snap, intersecciones de previsualización, densidad y orto.
  - UI: indicadores de snapping con etiqueta, guía de alineación/extensión,
    referencias de paredes/vértices/huecos implicados, marcadores de
    intersecciones L/T/cruz/oblicua en la previsualización, panel de borrador y
    lupa táctil circular durante el arrastre.
  - La resolución física de caras, ingletes y biseles sigue correspondiendo a
    F3; F1 resuelve la integridad topológica (división de paredes y vértices
    compartidos).
- Pruebas añadidas: `SnapEngineTest` (17), `IntersectionGeometryTest` (11),
  `FloorPlanF1Test` (11) y `TopologyCorrectionTest` (17) en `:geometry`;
  `DrawingF1Test` (17) y `DecimalInputTest` (2) en `:app`. Se corrigieron
  pruebas previas que aceptaban solapes/cruces sin topología
  (`FloorPlanTest.createWallAtSnappingTolerancia`, pruebas de snap/intersección
  con mapas sintéticos y el caso T de `DrawingF1Test`, ahora con split real).
- Corrección tras auditoría final F1 (Nemotron): se implementó la conectividad
  topológica real para L/T/cruz/oblicuas, la actualización atómica de huecos y
  habitaciones, la prevención de duplicados/solapes y las nuevas invariantes de
  `validatePlan`; se añadieron pruebas de identidades compartidas, paredes
  divididas, longitudes, huecos, habitaciones compartidas, rollback, undo/redo
  y rechazo de geometrías inconsistentes. El arrastre de vértices sin snap es
  comportamiento heredado de F0 y pertenece a F2 (no se adelanta en F1).
- Verificación local no oficial previa (sin Gradle): compilación con `kotlinc`
  de la caché de `:geometry` y del código no-UI de `:app` correcta; `:geometry`
  183/183 pruebas JUnit y `:app` 71/71 pruebas JUnit correctas.
- Verificación oficial: CI 49372566366 (commit `46d06ed`), `success`;
  `:geometry:test` (183 pruebas), `:app:testDebugUnitTest` (71 pruebas),
  `:app:lintDebug` y `:app:assembleDebug` correctos; artefacto
  `LaserPlan-debug` publicado (ID 16800223280, 12.770.121 bytes) y comprobado
  tras descarga (`app-debug.apk`, 13.262.455 bytes, SHA-256
  `91ae841561b7ca03cbd598753ade35db5b33976a34c9e7e7540e8707134e5d53`).
  Única anotación de CI: Gradle 9.6.0 notificado como out-of-date (no
  bloqueante).

- Auditoría final F1 (2026-12-14, solo lectura, con Nemotron): **apta con
  observaciones**, sin defectos bloqueantes detectados en la corrección
  topológica; posteriormente verificada en CI 49372566366. Comprobado: T/T inversa/cruz/oblicuas dividen
  paredes y comparten un único vértice; huecos y habitaciones compartidas se
  actualizan atómicamente; undo/redo y rollback restauran snapshot/IDs exactos;
  `validatePlan` detecta duplicados, solapes, intersecciones sin vértice y
  extremos desconectados sin rechazar uniones legales. Observaciones no
  bloqueantes: `createWallBetween()` mantiene su firma devolviendo el primer
  tramo (todos los tramos quedan en el modelo y `createWallBetweenDetailed()`
  devuelve la lista completa; el ViewModel usa el detalle); el contador de
  cadena cuenta paredes dibujadas, no tramos físicos; `moveVertex` con
  inversión de eje y reinterpretación de huecos sigue pendiente de F3;
  `TopologyValidation` es O(n²) (rendimiento F5); faltan pruebas automatizadas
  específicas de splits sucesivos, >2 habitaciones compartiendo pared y
  `splitWallIds` en la suite (verificado puntualmente fuera de la suite durante
  la auditoría). CI oficial sigue pendiente.

## Candidato aislado F1/F2 (2026-12-15, rama `f1-f2-candidate`)
- **Estado:** implementado y verificado en CI oficial para el commit
  `1b6671520e6c207fb9a3771ba1e5a148ee847230` en la rama remota
  `f1-f2-candidate` (worktree `/tmp/opencode/LaserPlan-f1f2-candidate`),
  basado en el commit histórico de `main` previo a la integración en `837e247`.
  **Integrado posteriormente en `main`; sin tags ni releases.** El WIP original
  y su copia de seguridad permanecen intactos como registro histórico.
- **Incluido (solo F1/F2):** KDoc de `FloorPlan.createWallBetween()` y
  `createWallBetweenDetailed()`, `FloorPlanF1ObservationsTest`,
  `WallElement.heightMm` y validación, `RoomElement.perimeterMm()`/
  `perimeterM()`, validación de altura en `FloorPlan.validatePlan`,
  `Selection`, `GeometryHit.Circle`, `HitTester.hitCircle`,
  `EditorIntent`, `EditorUseCases`, `EditorUiState` (solo campos F2),
  `EditorViewModel`, `EditorScreen` y `EditorF2Test`.
- **Excluido:** implementación de uniones derivadas, dependencias nuevas,
  adaptadores asociados, pruebas de integración de esa fase e integración
  correspondiente en `HitTester`/`EditorUiState`/`EditorViewModel`/
  `EditorScreen`; no se modificaron dependencias Gradle.
- **Verificación oficial:** GitHub Actions run `49507709796`
  (`workflow_dispatch`, 2026-12-15), conclusión `success`, job
  `152414086389` (`Build, tests and APK`, 5m 27s):
  `:geometry:test`, `:app:testDebugUnitTest`, `lintDebug` y
  `assembleDebug` correctos (`BUILD SUCCESSFUL in 4m 51s`), sin fallos
  reportados. Artefacto `LaserPlan-debug` ID `16863656630`
  (12.825.835 bytes en API; digest de archivo
  `sha256:935a31f2b2d8ffe095653ab60ebee6c63a6eb152871e00dbf3bc3fa184a7263c`);
  APK descargado `app-debug.apk`: 13.311.607 bytes, SHA-256
  `20454fe2b606274b7b3b5b9eae63b12bd4e2c0a8d84756ac5bf7281ee7aa7a4f`.
  Advertencias no bloqueantes: casts/conversiones redundantes en compilación,
  aviso de librería nativa no strip y Gradle 9.6.0 out-of-date.
  No se ejecutó Gradle local.

## Integración candidata RAW_UNION sobre F1/F2 (2026-12-15, rama `raw-union-candidate`)
- **Estado:** implementación candidata en worktree
  `/tmp/opencode/LaserPlan-raw-union-candidate`, rama remota
  `raw-union-candidate`, commit de código
  `a89084c908f6c7099cd8102fc98e1c8472ec582e`, verificada en CI debug
  (`49541895703`) y ampliada con R8/release/avisos en el commit
  `74d1a0161f94435dabcbef8c1560ae179c179e51`, verificado en CI
  `49548216101`; creada desde `f1-f2-candidate` HEAD documental
  `571b29981bf6c47ff40469c207de0d187f0aae45` (código F1/F2 verificado
  `1b6671520e6c207fb9a3771ba1e5a148ee847230`, CI F1/F2 `49507709796`
  `success`). **En esa fecha aún no integrado en `main` (hoy integrado en
  `837e247`); sin tags ni releases.** Los requisitos de una futura Release
  (validación física con APK Release firmado y revisión legal final de
  licencia/avisos) siguen pendientes y se separan del cierre funcional de F3,
  ya cerrada. El WIP original y la copia congelada permanecen intactos como
  registro histórico.
- **Dependencia y aislamiento:** JTS 1.20.0 en `gradle/libs.versions.toml` y
  `geometry/build.gradle.kts` (solo `:geometry`); tipos JTS encapsulados en
  `geometry/jts/JtsOverlayAdapter.kt` (`internal`), sin exposición a `:app`.
  `GeometryTolerances` incorpora `JOIN_BOUNDARY_MATCH_MM` y
  `JOIN_OPENING_COVERAGE_EPSILON`.
- **Motor y API (`WallJoinGeometry.kt`, `WallJoinCache.kt`, `JtsOverlayAdapter.kt`):**
  - `WallPolygon`, `WallOutline`, `BoundaryLoop(points, isHole, wallIds)`,
    `RoomWallRelation`, `WallJoinDiagnostic`/`WallJoinDiagnosticCode`,
    `OpeningJoinPolicy` (`DIAGNOSE`/`FAIL`), `WallJoinOptions` y
    `WallJoinResult.Success/Failure`.
  - `WallJoinResolver.resolve(snapshot, options)` es puro: unión sólida
    RAW_UNION de perfiles rectangulares (sin NOMINAL_SUM, ingletes
    constructivos, biseles ni prioridades de materiales); propietarios únicos
    disjuntos con orden espesor desc, longitud desc, ID; overlay robusto
    flotante por defecto o rejilla fija explícita; validación de salida y
    errores; diagnóstico de huecos próximos a uniones por cobertura de huella
    (ancho×espesor) con `DIAGNOSE` por defecto y `FAIL` explícito; `Failure`
    con diagnóstico y fallback determinista de perfiles crudos; `unionAreaMm2`
    y `roomRelations`; nunca modifica el modelo ni el historial.
  - `UNATTRIBUTED_BOUNDARY` rechaza fronteras total o parcialmente sin
    propietario sin asignación arbitraria; `EMPTY_WALL_REGION`,
    `INVALID_INPUT`, `INVALID_PRECISION`, `INVALID_OPTIONS`, `OVERLAY_FAILED`
    e `INVALID_OUTPUT_GEOMETRY` se diagnostican con fallback determinista.
  - **Atomicidad de estado y caché:** `WallJoinSnapshot(snapshot, revision,
    result)` y `WallJoinCache.resolveConsistent(model)` capturan snapshot y
    revisión mediante lecturas verificadas (`before == after`) con reintentos,
    calculan exclusivamente sobre ese snapshot, comprueban que la revisión no
    cambió durante el cálculo y solo entonces devuelven el resultado asociado
    a esa revisión. `EditorViewModel` usa este resultado coherente en
    inicialización y `refresh()`; si la revisión no es estable no publica un
    resultado obsoleto (conserva el último estado coherente y notifica error)
    y la caché nunca asocia un resultado a una clave incorrecta.
  - No se implementaron NOMINAL_SUM, ingletes constructivos, biseles,
    prioridades materiales ni 3D.
- **Integración app:** `EditorUiState` incorpora `planRevision` y
  `wallJoinResult`; `EditorViewModel` pasa el resultado coherente a
  `HitTester`; `EditorScreen` consume la misma geometría derivada para
  relleno/trazo/referencias/selección y muestra diagnósticos/fallback sin
  ocultar errores. `WallJoinUiPresentation.kt` separa la información de
  presentación pura (`isFallback`, banner y diagnósticos); en fallback el
  render usa relleno diferenciado, trazo rojo discontinuo y banner
  `FALLBACK: ...`, sin presentar perfiles crudos como unión correcta.
  `HitTester.hit/hitWall` aceptan el resultado precomputado y usan propietarios
  únicos con desempate determinista por ID; `hitOpening` desempata por
  distancia e ID; se conservan `Selection.Circle`, `GeometryHit.Circle` y
  `hitCircle` de F2.
- **Pruebas RAW_UNION añadidas:** `WallJoinGeometryTest` (16),
  `WallJoinHitTesterTest` (6), `WallJoinModelIntegrationTest` (21, incluidas
  3 pruebas deterministas nuevas de captura/cálculo concurrente) y
  `WallJoinEditorIntegrationTest` (7): RAW_UNION, Y/agudos/casi paralelos,
  anillo, regiones desconectadas, determinismo, transformaciones/IDs, precisión
  fija/inválida, habitaciones (2/3/4/L), alturas, huecos normales/cercanos,
  pared dividida por cruces, política DIAGNOSE/FAIL con fallback, `moveVertex`
  real, rollback, caché por revisión y concurrencia determinista, frontera sin
  propietario, 200 paredes + 50 huecos, HitTester, presentación de fallback y
  undo/redo en ViewModel.
- **Investigación y validación previas (contexto histórico, prototipos aislados):**
  la comparativa de algoritmos midió fallos de cobertura/solapes del resolver
  local frente a la unión booleana robusta JTS; la validación en 7 escenarios
  reales verificó `snapshot_unchanged`, propietarios sin solapes, atribución de
  aristas 100 %, contornos de habitación estables y la limitación de huecos
  próximos a uniones (huella dentro del propietario en fracciones 0,659–0,922
  en 5 huecos). El benchmark JVM aislado (200 paredes + 50 huecos) midió ~58 ms
  para atribución localizada; no es benchmark Android ni de 60 fps. La
  evidencia D8/R8 aislada previa no sustituye la validación oficial Android.
- **Prueba de fallo de captura en ViewModel (2026-12-15):** añadida
  `refreshConservaEstadoYReportaErrorCuandoResolverDevuelveNull` en
  `WallJoinEditorIntegrationTest`, con el punto de inyección mínimo
  `resolveJoined`/`wallJoinCache` en `EditorViewModel`. Cuando la resolución
  coherente devuelve `null`, la prueba verifica que se conservan
  `planSnapshot`, `planRevision` y la misma instancia `wallJoinResult`, se
  mantiene la coherencia del historial (`canUndo`/etiqueta), se comunica el
  error, la caché no se consulta ni modifica, y al recuperarse la resolución se
  publica el estado actual y `Undo` sigue operativo. La prueba adicional hace
  que `WallJoinEditorIntegrationTest` tenga 7 casos.
- **Verificación oficial CI (RAW_UNION):** GitHub Actions run `49541895703`
  (`workflow_dispatch`, 2026-12-15), conclusión `success`, job `152533015791`
  (`Build, tests and APK`, 12:38:58–12:45:27), commit verificado
  `a89084c908f6c7099cd8102fc98e1c8472ec582e`: `:geometry:test`,
  `:app:testDebugUnitTest`, `lintDebug` y `assembleDebug` correctos
  (`BUILD SUCCESSFUL in 6m 2s`, 55 tareas: 54 ejecutadas y 1 de caché), sin
  fallos reportados. Artefacto `LaserPlan-debug` ID `16880054338`
  (13.396.845 bytes en API; digest
  `sha256:d3f7e931a438ace4c010d0db3163387a2033f75ce3eed5a675d4d34075ed7750`);
  APK descargado `app-debug.apk`: 13.885.165 bytes, SHA-256
  `3786b61a8bab1a801dadef4bd6c3ebcfc2585383331a43ed5f56e99969ff5062`.
  Frente a F1/F2: artefacto +571.010 bytes (+4,45 %) y APK +573.558 bytes
  (+4,31 %). Advertencias no bloqueantes: casts/`!!` redundantes en tests y
  `EditorScreen`, librería nativa `libandroidx.graphics.path.so` empaquetada sin
  strip, `sdkmanager` deprecado y aviso Gradle 9.6.0 out-of-date. No se
  ejecutó Gradle local.
- **Verificación R8, release y avisos de terceros (2026-12-15):**
  - `app/build.gradle.kts` activa `isMinifyEnabled` y `isShrinkResources` solo
    en `release`, con `app/proguard-rules.pro` de reglas acotadas a
    `org.locationtech.jts.geom.**`, `org.locationtech.jts.operation.overlayng.**`,
    `org.locationtech.jts.operation.valid.IsValidOp` y
    `-dontwarn org.locationtech.jts.**` (sin reglas keep globales).
  - **[Histórico, reemplazado por la estrategia Debug del 2026-12-15]** El
    workflow oficial de la fase R8/release añadía `lintRelease` y
    `assembleRelease`, verificaba en el APK release la presencia de clases JTS
    en DEX y los cuatro assets de licencias/avisos, y publicaba los artefactos
    `LaserPlan-debug` y `LaserPlan-release`. Desde la nueva estrategia, el
    workflow habitual solo compila y publica Debug (ver sección "Estrategia de
    APK Debug y preparación de primera Release").
  - **CI oficial run `49548216101`** (`workflow_dispatch`, 2026-12-15),
    conclusión `success`, job `152555087174` (13:13:03–13:21:28), commit
    `74d1a0161f94435dabcbef8c1560ae179c179e51`: `:geometry:test`,
    `testDebugUnitTest`, `lintDebug`, `lintRelease`, `assembleDebug` y
    `assembleRelease`/`minifyReleaseWithR8` correctos (`BUILD SUCCESSFUL in
    7m 50s`), sin fallos; paso de verificación release correcto.
  - Artefacto debug ID `16884825596` (13.407.711 bytes API; digest
    `sha256:fa7f862cbf3434645e12725fbcbdfa95a669acbf9c7b336617c242871c597885`);
    APK debug 13.893.749 bytes, SHA-256
    `86a9d538652b2183dcc7599c6fac1ed50fd3d65c15ec3def344489d121639c8d`.
  - Artefacto release ID `16883438926` (1.271.904 bytes API; digest
    `sha256:e6b8fde8e08913cb3b5f484952b774d69da7f6efcc78ac4b95ab7ab161886afe`);
    APK release **unsigned** `app-release-unsigned.apk`: 1.430.320 bytes,
    SHA-256 `942b4ee32963c429d3efbcd2a113bcc3e34e98ff8d33f5a3e88b2e5f23c23894`.
    Diferencia release vs debug actual: -12.463.429 bytes (-89,71 %).
  - Licencias/avisos: `docs/THIRD_PARTY_NOTICES.md` actualizado con datos
    contrastados; se incorporan en `app/src/main/assets/third_party/` los textos
    EDL-1.0, EPL-2.0, `JTS-LICENSES.md` (incluye aviso GeoTools/OSGeo BSD) y
    `THIRD_PARTY_NOTICES.txt`, verificados dentro del APK release. Se declara
    EDL-1.0 como opción de distribución, con revisión legal final pendiente.
  - Correcciones concretas durante la fase: `shrinkResources` →
    `isShrinkResources` (Kotlin DSL), retirada de `testReleaseUnitTest`
    inexistente en AGP 9, y corrección de `PrecisionModel` a
    `org.locationtech.jts.geom.PrecisionModel` en reglas/verificación.
  - **Auditoría final Nemotron (2026-12-15, R8/release/licencias):** **APTO CON
    CONDICIONES** para cerrar técnicamente RAW_UNION. Confirmó configuración R8
    acotada, log CI sin fallos (`:geometry:test`, `testDebugUnitTest`,
    `lintDebug`, `lintRelease`, `assembleDebug`, `assembleRelease`/
    `minifyReleaseWithR8`), presencia de las 6 clases JTS requeridas y los 4
    assets de licencias/avisos en el APK release, coherencia de
    `docs/THIRD_PARTY_NOTICES.md`, y ausencia de defectos bloqueantes.
    **Condiciones pendientes:** validación física en dispositivo Android real
    con APK release firmado, firma release (el artefacto CI es unsigned) y
    revisión legal final EDL-1.0/EPL-2.0/avisos antes de distribución pública.
  - **Pendiente:** validación física en dispositivo Android real con APK release
    firmado fuera de CI; revisión legal final de licencia/avisos; no se declara
    superada la validación en dispositivo.
- **Verificación de diagnóstico local (no oficial, sin Gradle):** compilación
  aislada con Kotlin 2.5.0 de la caché y `jts-core-1.20.0` para `:geometry`
  (main y tests) y código no-UI de `:app` (sin `MainActivity`/`EditorScreen`
  Compose); JUnit local **230/230** pruebas de `:geometry` y **87/87** pruebas
  de `:app` correctas, incluidas las 3 pruebas deterministas de concurrencia,
  la prueba del camino `null` de `refresh()` y `WallJoinEditorIntegrationTest`.
  `git diff --check` correcto.
- **Auditoría final Nemotron (2026-12-15):** APTO CON CONDICIONES para solicitar
  CI (confirmó inyección mínima, `requireNotNull`, camino `null` de `refresh()`,
  prueba determinista y compatibilidad `MainActivity`/F1/F2); **auditoría del CI
  oficial: APTO CON CONDICIONES para declarar el CI de RAW_UNION superado**,
  confirmando tareas sin fallos, warnings no bloqueantes, consistencia del
  artefacto/APK, ausencia de evidencia de problemas JTS/Android en debug/dex y
  aumento observado de ~573 KB (~4,3 %) en el APK. Condiciones pendientes:
  `assembleRelease` con R8/minificación, validación en dispositivo Android real
  y revisión de licencia dual EDL/EPL/avisos/tamaño APK. Recomendación no
  bloqueante: limpiar warnings menores.
- **Nota de alcance:** el run `49541895703` verificó el commit de código
  `a89084c908f6c7099cd8102fc98e1c8472ec582e`; cualquier commit documental
  posterior no fue probado por esa ejecución.
- **Limitaciones y riesgos pendientes:** sin evidencia CI oficial de esta
  rama (`:geometry:test`, `:app:testDebugUnitTest`, `lintDebug`,
  `assembleDebug`), sin R8/minificación, APK release, dispositivo Android real
  ni benchmark Android; revisión legal de licencia dual EDL/EPL y avisos en
  APK pendiente; JTS contiene clases AWT/XML no usadas por el overlay que
  deben validarse en Android/R8; el modelo no impide colocar huecos en zona de
  unión (solo diagnóstico/FAIL del motor); no se inició F3 ni fases posteriores.

## Estrategia de APK Debug y preparación de primera Release (2026-12-15, rama `raw-union-candidate`)
- **Estado:** implementado y publicado en la rama `raw-union-candidate` en el
  commit `91bc4f650fbac87f9ef27200af3a62d4de9f1975`, verificado en CI oficial
  run `49598362757` (`success`). El commit documental posterior que registra
  esta evidencia no fue probado por esa ejecución. No se ejecutó Gradle local,
  no se generó keystore, no se configuraron secretos, no se crearon tags ni
  releases. El contrato RAW_UNION no se modificó y no se inició F3 ni 3D.
- **CI de desarrollo (`.github/workflows/android-ci.yml`):** reducido a
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug`; eliminados `lintRelease`, `assembleRelease`, el paso de
  verificación del APK release y la subida del artefacto `LaserPlan-release`.
  Publica únicamente `LaserPlan-debug`
  (`app/build/outputs/apk/debug/*.apk`) con retención de 14 días. Triggers sin
  cambios (`push`/`pull_request` sobre `main` y `workflow_dispatch`; en la rama
  candidata se lanza a demanda). Se conservan las pruebas y protecciones de
  calidad que no dependen de Release.
- **Firma futura:** `app/build.gradle.kts` incorpora un bloque condicional de
  `signingConfigs.release` que solo se activa si están definidas fuera de Git
  `RELEASE_KEYSTORE_PATH`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` y
  `RELEASE_KEY_PASSWORD` (variables de entorno o propiedades de Gradle); si
  falta alguna, Release sigue generándose sin firmar y Debug no cambia. Sin
  valores por defecto ni secretos ficticios. `.gitignore` excluye `/keystore/`,
  `*.keystore`, `*.jks`, `*.p12` y `keystore.properties`. Firma Debug
  independiente de la futura firma Release; keystore definitivo no generado.
- **R8/JTS:** se conservan `isMinifyEnabled = true`,
  `isShrinkResources = true` en `release` y `app/proguard-rules.pro` sin
  debilitar. No se ejecutan verificaciones R8 en el CI de desarrollo. La
  compatibilidad definitiva de JTS 1.20.0 con R8 deberá revalidarse antes de la
  primera Release (evidencia histórica: run `49548216101` `success` sobre
  commit `74d1a01`, con 6 clases JTS y 4 assets de licencias/avisos en APK
  release unsigned).
- **Documentación:** nueva `docs/RELEASE_STRATEGY.md` con estrategia Debug,
  descarga e instalación del APK desde GitHub Actions, firma futura (PKCS12,
  RSA 4096 recomendado/mínimo 2048 o EC `prime256v1`, validez ≥25 años, alias
  `laserplan-release`, custodia y copias 3-2-1, pérdida de clave, compatibilidad
  de actualización Android, nombres de GitHub Secrets sin valores), checklist de
  primera Release y estado real de RAW_UNION/CI/licencias. Actualizados
  `AGENTS.md`, `docs/PLAN_EDITOR_2D.md` y `docs/THIRD_PARTY_NOTICES.md`.
- **Verificación oficial CI (run `49598362757`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-15), commit verificado
  `91bc4f650fbac87f9ef27200af3a62d4de9f1975`, conclusión `success`, job
  `152734494131` "Build, tests and APK" (17:08:04–17:12:39 UTC).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug` correctos (`BUILD SUCCESSFUL in 4m 9s`, 55 tareas: 54
  ejecutadas y 1 de caché), sin fallos reportados. Se publicó únicamente el
  artefacto `LaserPlan-debug` ID `16907798214` (13.406.710 bytes en API;
  digest `sha256:eee5cf70e2b75c1ee630b6121936f4653b4c60c2a6d83b3a2c8cebbb76453025`,
  retención 14 días); descargado `app-debug.apk`: 13.893.749 bytes, SHA-256
  `113aec2f814e8cf213f159cc554d3d6ec902733de2d9b379623114aeafff2c97`.
  Advertencias no bloqueantes: casts/`!!` redundantes en tests y
  `EditorScreen`, `libandroidx.graphics.path.so` empaquetada sin strip y aviso
  Gradle 9.6.0 out-of-date. No se publicó `LaserPlan-release` ni se ejecutaron
  tareas Release.
- **Verificación local previa:** `actionlint` y `git diff --check` correctos;
  revisión final Nemotron sin bloqueantes tras corregir la lectura de
  propiedades Gradle de la firma condicional a `project.findProperty(...)`.
  `main` y `f1-f2-candidate` permanecen sin cambios.
- **Nota de alcance:** el run `49598362757` verificó el commit `91bc4f6`; el
  commit documental posterior que registra esta evidencia no fue probado por
  esa ejecución.
- **Estado histórico en ese corte:** RAW_UNION todavía no formaba parte de
  `main` (hoy integrado en `837e247`); revisión legal final y validación física
  en dispositivo Android real con APK Release firmado pendientes para una
  futura Release. F3 está cerrada y este requisito de Release no la reabre.

## Corrección de insets Android 15 (2026-12-15, rama `raw-union-candidate`)
- **Estado:** implementado y publicado en la rama `raw-union-candidate` en el
  commit `8b2a86a5778fa00a3dbb1715453b7137b7b83797`, verificado en CI oficial
  run `49604602165` (`success`). El commit documental posterior que registra
  esta evidencia no fue probado por esa ejecución. No se ejecutó Gradle local,
  no se generó keystore, no se configuraron secretos y no se tocaron `main`, el
  WIP original ni los backups. El contrato RAW_UNION no se modificó.
- **Causa raíz:** con `targetSdk = 36`, Android 15 impone edge-to-edge; la
  Activity no explicitaba `enableEdgeToEdge` y `EditorScreen` usaba una
  `Column(fillMaxSize())` sin `WindowInsets` ni `Scaffold`, por lo que
  `TopBar` quedaba bajo la barra de estado, `BottomToolBar`/paneles bajo la
  barra de navegación (gestos o tres botones) y el `Canvas` recibía en
  `onSizeChanged` el tamaño completo de la ventana en lugar del área útil.
- **Corrección:**
  - `MainActivity` llama `enableEdgeToEdge` con
    `SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)` para barras
    transparentes e iconos oscuros coherentes con el tema claro en minSdk 26.
  - `EditorScreen` aplica `Modifier.safeDrawingPadding()` una sola vez en la
    `Column` raíz; cubre barras del sistema, display cutout e IME sin márgenes
    fijos ni doble consumo, y deja el fondo de `Surface` cubriendo toda la
    ventana. El `Canvas`, la lupa, paneles y overlays heredan el área útil.
  - Sin `Scaffold` ni `consumeWindowInsets`; `AlertDialog` conserva el
    comportamiento estándar de Dialog.
- **Pruebas añadidas:** `ViewportTest` (2 casos: cambio de orientación y área
  útil reducida por insets, preservando centro/escala y roundtrip) y
  `EditorViewModelTest` (2 casos: `SetCanvasSize` en cambio de orientación y
  reducción por insets con mapeo de toques y creación de pared). No se añadieron
  dependencias; las pruebas JVM existentes no cubren `WindowInsets` de Android,
  por lo que en el corte histórico del 15/12/2026 la comprobación física en
  dispositivo Android 15 (HONOR) quedaba pendiente para el usuario.
- **Auditoría:** Nemotron 3.5 Super VL 120B investigó la causa raíz, revisó el
  diff final y auditó el commit/CI sin bloqueantes: confirmó compatibilidad de
  imports/APIs con activity-compose 1.13.0 y Compose BOM 2026.12.00, ausencia
  de doble consumo de insets y corrección de las 4 pruebas nuevas.
- **Verificación oficial CI (run `49604602165`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-15), commit verificado
  `8b2a86a5778fa00a3dbb1715453b7137b7b83797`, conclusión `success`, job
  `152756951991` "Build, tests and APK" (17:37:05–17:43:52 UTC).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug` correctos (`BUILD SUCCESSFUL in 6m 13s`, 55 tareas: 54
  ejecutadas y 1 de caché), sin fallos; no se ejecutaron tareas Release ni se
  publicó `LaserPlan-release`. Advertencias no bloqueantes ya existentes:
  casts/`!!` redundantes en tests y `EditorScreen`, librería
  `libandroidx.graphics.path.so` empaquetada sin strip y aviso Gradle 9.6.0
  out-of-date.
- **Artefacto `LaserPlan-debug` (run `49604602165`):** ID `16909214891`
  (13.406.976 bytes en API; digest del zip
  `sha256:d8e99147ab305b50bb793b5e869cbbaa2181d668f1d498f69a758fd012f8f978`,
  retención 14 días). Descargado por API (`gh api .../artifacts/16909214891/zip`)
  y por `gh run download`, con APK idéntico por ambas vías y verificado con
  `cmp`: `app-debug.apk` 13.893.749 bytes, SHA-256
  `13c39eca085cb82d0b3fba47cd91fa1498a02309ff092420647db8ad2686c117`.
  Metadatos comprobados con `aapt2`: paquete `com.personal.laserplan`,
  `versionCode 1`, `versionName 0.1.0`, minSdk 26, targetSdk 36; firmado como
  Android Debug (certificado SHA-256
  `3d5faf5d87556d0ca7819c5e1598c88ed6adefe3091d24e99ad0aac16ff9f5ab`).
  En el corte histórico del 15/12/2026 quedaba pendiente la prueba física del
  usuario en HONOR Android 15; no se realizaron pruebas físicas ni instalación
  en esa sesión. No es un pendiente actual.
- **Documentación:** `AGENTS.md` actualizado con la regla de integración
  edge-to-edge/insets.

## Corrección de uniones L, selección y cuadro de borrador (2026-12-15, rama `raw-union-candidate`)
- **Estado:** implementado y publicado en la rama `raw-union-candidate` en el
  commit `101b0a2c054acdeaafe86653c4fbac8e91f9600a`, verificado en CI oficial
  run `49622373406` (`success`). El commit documental posterior que registra
  esta evidencia no fue probado por esa ejecución. No se ejecutó Gradle local,
  no se generó keystore, no se configuraron secretos y no se tocaron `main`, el
  WIP original ni los backups. No se realizaron pruebas físicas ni instalación
  (las hará el usuario).
- **A. Uniones L incorrectas:** causa raíz: en una esquina L ortogonal de dos
  paredes los perfiles rectangulares con cap cuadrado terminaban en el eje del
  vértice compartido, dejando sin cubrir la esquina convexa exterior (hueco
  5.000 mm² en L 200/100 y 10.000 mm² en L 200/200) y pudiendo fragmentar
  regiones propietarias en L con paredes cortas. Solución:
  `WallJoinResolver.lCornerEndpointExtensions` detecta vértices con exactamente
  dos paredes visibles y ángulo 90°±1° y prolonga cada perfil hasta la cara
  exterior de la pared concurrente (`other.thickness/2·sin(ángulo)`). T, cruz,
  oblicuas, Y, continuaciones colineales y el fallback crudo no se modifican;
  no cambian modelo, IDs, medidas, ejes, habitaciones, huecos ni relaciones. El
  contrato RAW_UNION queda documentado en `AGENTS.md` con esta extensión L.
- **B. Solapamientos al seleccionar paredes:** causa raíz: el resaltado de
  pared usaba `PlanGeometry.corners(wall)` como fallback crudo y el contorno
  del propietario podía incluir aristas internas/cortes de unión; con región
  vacía se redibujaba el perfil original sobre la geometría unificada. Solución:
  `WallJoinGeometry.boundarySegmentsForWall(wallId)` devuelve solo segmentos de
  `boundaryLoops` atribuidos a la frontera del propietario (vacío si no hay
  región visible); `drawSelectionHighlight` dibuja esos segmentos y
  `addWallOutlineToPath` deja de usar perfiles crudos como fallback (también en
  referencias de snapping). La unión, propietarios e IDs no se alteran.
- **C. Saltos del cuadro informativo durante el dibujo:** causa raíz: el texto
  de longitud/ángulo del borrador se dibujaba en el punto medio del segmento
  `start→current`, que cambia con cada `DragMove`/snap, sin anclaje ni límites
  de pantalla. Solución: `DraftInfoLabelPlacement.placeForWallDraft` ancla el
  cuadro al inicio de la pared (`wallChainStart`, estable durante el arrastre)
  y lo recorta al canvas con margen; `drawDraftPreview` usa el layout medido y
  mantiene la posición aunque el extremo se mueva rápidamente.
- **Pruebas modificadas/añadidas:** `WallJoinGeometryTest` actualizado
  (L 415.000→420.000, anillo 760.000→800.000, invariante de propietario contra
  área de unión, precisión L/anillo) y nuevas
  `seleccionL_T_cruzYOblicuaResaltanSoloFronteraVisible` y
  `paredAbsorbidaNoGeneraPerfilCrudoParaSeleccion`;
  `DraftInfoLabelPlacementTest` (3 casos: estabilidad con movimientos rápidos,
  bordes/rotación, cambio de tamaño) y
  `seleccionarParedesEnUnionesNoAlteraGeometriaYResaltaFronteraVisible` en
  `WallJoinEditorIntegrationTest`.
- **Verificación local de diagnóstico (no oficial, sin Gradle):** compilación
  manual con Kotlin 2.5.0/JTS de `:geometry` y sus tests → JUnit **232/232**
  correctas; app no-UI y tests JUnit → **95/95** correctas; compilación
  diagnóstica de toda la UI con plugin Compose cacheado 2.4.21 correcta. No
  sustituye la compilación oficial con Kotlin 2.5.0 en CI.
- **Verificación oficial CI (run `49622373406`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-15), commit verificado
  `101b0a2c054acdeaafe86653c4fbac8e91f9600a`, conclusión `success`, job
  `152820883000` "Build, tests and APK" (19:03:04–19:09:40 UTC).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug` correctos (`BUILD SUCCESSFUL in 6m 2s`, 55 tareas: 54
  ejecutadas y 1 de caché), sin fallos; sin tareas Release ni artefacto
  `LaserPlan-release`. Advertencias no bloqueantes preexistentes: casts/`!!`
  redundantes en tests y `EditorScreen`, `libandroidx.graphics.path.so`
  empaquetada sin strip y aviso Gradle 9.6.0 out-of-date.
- **Artefacto `LaserPlan-debug` (run `49622373406`):** ID `16918558503`
  (13.410.885 bytes en API; digest del zip
  `sha256:44032e74a957c40737d7db42f7d7f95e51a0933a305d71e4470127e85b493bca`,
  retención 14 días). Descargado por API y por `gh run download`, con APK
  idéntico por ambas vías (`cmp`): `app-debug.apk` 13.910.133 bytes, SHA-256
  `67d3fa7772329fe96550d128a83b96394f882d77ddc4e8d91d87ce1f0044273a`.
  Metadatos comprobados con `aapt2`/`apksigner`: paquete
  `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`, minSdk 26,
  targetSdk 36; firmado como Android Debug (certificado SHA-256
  `bae2d21351da32a8691c470843a2f69dcdd99fcbb7adc541af795821bc56b25e`).
- **Auditoría Nemotron 3.5 Super VL 120B:** investigó causas raíz, revisó
  diseño/diff, tests y resultados CI/APK: **sin bloqueantes**; riesgos no
  bloqueantes anotados: tolerancia estricta `JOIN_BOUNDARY_MATCH_MM` (1e-4 mm)
  en selección, inicio fuera de pantalla en zoom/pan extremo, y extensión L
  documentada en AGENTS (hecho).
- **Pendiente histórico en el corte del 15/12/2026:** prueba física del
  usuario en HONOR Android 15. En esa fecha aún no integrado en `main` (hoy
  integrado en `837e247`), sin tags ni releases.

## Corrección de cuadro informativo y vértices huérfanos (2026-12-15, rama `raw-union-candidate`)
- **Estado:** implementado y publicado en la rama `raw-union-candidate`
  (worktree `/tmp/opencode/LaserPlan-raw-union-candidate`) en el commit
  `cc562ccecd4526af736d980fa98eddfaeabca8e5`, verificado en CI oficial run
  `49657771609` (`success`). El commit documental posterior que registra esta
  evidencia no fue probado por esa ejecución. **En esa fecha aún no integrado
  en `main` (hoy integrado en `837e247`); sin tags ni releases.** No se tocó
  `main`, backups ni otros worktrees; no se
  modificó geometría RAW_UNION, medidas ni identidades válidas.
- **A. Borde superior del cuadro informativo inestable al dibujar rápido:**
  - **Causa raíz:** el `Text(draftLabel)` del panel inferior (`DraftPanel` en
    `EditorScreen.kt`) no tenía `maxLines = 1` ni `softWrap = false`; durante
    el arrastre rápido el texto de longitud/ángulo cambiaba de ancho y podía
    envolver en más líneas, aumentando la altura de `SelectionPanel` y
    reduciendo el `Box`/`Canvas` con `weight(1f)`. `onSizeChanged` enviaba
    `SetCanvasSize`, `Viewport.withSize` cambiaba `heightPx` y
    `worldToScreen(wallChainStart).y` se desplazaba, de modo que
    `preferredTop = anchor.y - gap - labelHeightPx` subía temporalmente y
    volvía al tamaño original. Además `drawDraftPreview` medía el texto sin
    `maxLines = 1` y `drawText` volvía a medirlo con constraints del canvas.
  - **Corrección:** `DraftPanel` usa `maxLines = 1`, `softWrap = false` y
    `overflow = TextOverflow.Ellipsis`; `drawDraftPreview` mide con
    `maxLines = 1`, `softWrap = false` y dibuja el mismo `TextLayoutResult`
    medido (`drawText(textLayoutResult = ...)`) en lugar de remensurarlo. El
    ancla al inicio y el recorte de `DraftInfoLabelPlacement` no cambian.
- **B. Vértices huérfanos al eliminar una pared:**
  - **Causa raíz:** `DeleteElementUseCase` eliminaba la pared y sus huecos en
    cascada, pero no eliminaba `startVertexId`/`endVertexId`; los vértices
    quedaban sin referencias, visibles en `drawVertices` y seleccionables por
    `HitTester`/`SnapEngine`.
  - **Corrección:** dentro de la misma transacción de eliminación de pared se
    calculan los extremos sin referencia en las paredes restantes y se aplica
    `applyRemoval` solo a esos vértices, antes de `validatePlan`/commit. Los
    vértices compartidos se preservan; las habitaciones que usan la pared
    siguen rechazando la eliminación y las demás habitaciones no se alteran.
    `EditRecorder` registra el delta completo (pared, huecos y vértices), por
    lo que Undo/Redo restaura y reaplica la operación atómicamente.
- **Pruebas añadidas:**
  - `EditorF2Test.eliminarParedAisladaLimpiaVerticesHuerfanosYEsReversible`:
    pared aislada con hueco; tras eliminar comprueba pared/hueco/vértices
    ausentes del modelo y del snapshot, `HitTester.hitVertex` y
    `SnapEngine.snap` sin candidatos, `validatePlan`, Undo exacto y Redo.
  - `EditorF2Test.eliminarParedPreservaVerticesCompartidosYRelacionesDeHabitacion`:
    dos paredes con vértice compartido y habitación independiente; elimina una
    pared y verifica que solo desaparece el vértice libre, se preservan el
    compartido, la pared restante y la habitación con su contorno, con
    `validatePlan`, Undo y Redo.
  - `DraftInfoLabelPlacementTest.cuadroMantieneBordeSuperiorConAnchosVariablesDeTextoDuranteArrastreRapido`
    y `cuadroBordeSuperiorDependeSoloDeAlturaDeLinea`: verifican que el
    viewport no cambia de tamaño durante `DragMove`, que el borde superior es
    estable con anchos de texto variables y que depende únicamente de la altura
    de línea.
- **Verificación local (diagnóstica, no oficial):** Gradle local no pudo
  configurar `:app` porque el SDK local solo tiene `platforms/android-37.0`
  (el `compileSdk` con `minorApiLevel = 2` exige el hash `android-37.2`); el
  workflow oficial instala `platforms;android-37.2` sin cambiar versiones.
  Compilación diagnóstica con Kotlin 2.5.0 de `:geometry` y del código no-UI de
  `:app`, y ejecución JUnit 4.13.2 de `EditorF2Test`,
  `DraftInfoLabelPlacementTest` y `EditorViewModelTest`: **28/28 pruebas
  correctas**. Compilación diagnóstica de `EditorScreen.kt` con Kotlin 2.5.0 +
  plugin Compose 2.5.0 contra los artefactos del BOM 2026.12.00 (Compose
  1.13.1, Material3 1.5.0): correcta. `git diff --check` correcto.
- **Verificación oficial CI (run `49657771609`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-15), commit verificado
  `cc562ccecd4526af736d980fa98eddfaeabca8e5`, conclusión `success`, job
  `152947819946` "Build, tests and APK" (21:59:00–22:04:41 UTC).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y
  `:app:assembleDebug` correctos (`BUILD SUCCESSFUL in 5m 8s`, 55 tareas: 54
  ejecutadas y 1 de caché), sin fallos; sin tareas Release ni artefacto
  `LaserPlan-release`. Advertencias no bloqueantes preexistentes:
  `sdkmanager` deprecado, casts/`!!`/conversiones redundantes en tests y
  `EditorScreen.kt:519-520` (líneas no modificadas), aviso Gradle 9.6.0
  out-of-date y `libandroidx.graphics.path.so` empaquetada sin strip.
- **Artefacto `LaserPlan-debug` (run `49657771609`):** ID `16935456563`
  (13.411.682 bytes en API; digest del zip
  `sha256:861e266acee44163b12e44fcc34005fd396089a793b993746ac74bcdddfee395`,
  retención hasta 2026-12-29, no expirado). Descargado por API
  (`.../artifacts/16935456563/zip`) y por `gh run download`, con APK idéntico
  por ambas vías (`cmp`): `app-debug.apk` 13.910.133 bytes, SHA-256
  `e879bd951c8536d68634ce79085cd7b87e51b6d8255bbdc1317a515687d0f56b`.
  Metadatos comprobados con `aapt2`/`apksigner`: paquete
  `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`,
  compileSdkVersion 37, targetSdk 36; firmado como Android Debug (esquema v2,
  certificado SHA-256
  `216ddad2a4f71ddb02399a8971434f4699eb683a2d680086dcbe2eccaaa1d010`);
  incluye los 4 assets `assets/third_party/` de licencias/avisos JTS 1.20.0.
- **Auditoría Nemotron 3.5 Super VL 120B (commit, CI y APK):** **sin
  bloqueantes**. Confirmó que `cc562cc` contiene exactamente los 6 archivos
  revisados sin tocar RAW_UNION/medidas/identidades; que el run `49657771609`
  corresponde al commit/rama/evento declarados y ejecutó las 4 tareas críticas
  sin fallos; y que el artefacto `LaserPlan-debug` ID `16935456563`, su digest,
  el APK y las dos vías de descarga son coherentes. En el corte histórico del
  15/12/2026 quedaba pendiente la prueba física en dispositivo Android; en esa
  fecha aún no integrado en `main` (hoy integrado en `837e247`), sin tags ni
  releases.

## Corrección de uniones oblicuas RAW_UNION (2026-12-15, rama `raw-union-candidate`)
- **Estado:** implementado y publicado en la rama `raw-union-candidate`
  (commit `e9368f9af56b61c171c5658c71b8f085b894cd7b`, push
  `bc687a5..e9368f9`), **en esa fecha sin fusionar a `main`, sin tags ni
  releases** (hoy integrado en `837e247`); no se tocó `main` (commit histórico
  previo a `837e247`), backups ni otros worktrees. Solo cambia geometría derivada, pruebas y documentación; no
  se modifican ejes, longitudes, espesores, alturas, IDs, habitaciones, huecos
  ni historial.
- **Causa raíz:** `WallJoinGeometry.lCornerEndpointExtensions` solo extendía
  perfiles cuando el ángulo agudo era 90°±1° y usaba `t_otra / (2·sinθ)`. Para
  uniones oblicuas no había tratamiento: los perfiles terminaban con cap
  cuadrado en el vértice compartido y JTS unía ambos perfiles dejando una
  muesca triangular en el ángulo exterior, entre las caras exteriores y el
  vértice; además la fórmula anterior no tenía en cuenta la orientación
  saliente de cada eje ni el término `cosθ` de la intersección real de caras.
- **Solución:** en vértices con exactamente dos paredes visibles y ángulo no
  colineal se calculan las direcciones salientes desde V, se ordenan con
  `cross(uA,uB) > 0`, se toman como caras exteriores la derecha de A y la
  izquierda de B, se intersectan sus rectas en `P`, se define `Q = 2V - P` y se
  recorta cada perfil por la recta de inglete `P-Q` conservando el lado del
  extremo lejano. Se reemplazan las esquinas del perfil según el lado
  izquierdo/derecho y el normal exterior; el área de cada perfil se conserva
  (`L·t`), sin extensiones arbitrarias. El corte solo se aplica si las
  intersecciones caen estrictamente dentro de la longitud de cada pared
  (`|t_i| < L_i - eps`); si una pared tiene inglete en ambos extremos y los
  cortes se solapan (`|t_inicio| + |t_fin| > L + eps`), se descartan las
  esquinas afectadas iterativamente para evitar perfiles inválidos. T, cruz, Y
  (más de dos paredes), continuaciones colineales y casos casi paralelos donde
  el inglete excede la longitud conservan la unión directa de perfiles (por
  ejemplo 5°, 1° y 0,1° del test existente). La unión JTS, la partición de
  propietarios, `boundarySegmentsForWall`, habitaciones, huecos y caché no
  cambian.
- **Pruebas añadidas/modificadas:** `WallJoinGeometryTest` actualizado para
  15° (inglete válido, área 540.000 mm²) y nuevos casos
  `oblicuoConvexoAgudoCierraInterseccionDeCarasExteriores` (60°),
  `oblicuoConcavoOblicuoConEspesoresDesigualesCierraEsquinas` (120° 200/200,
  45° 300/100 y 120° 400/100 con proyección negativa),
  `oblicuoConGiroOpuestoReflejaLaMismaGeometriaLimpia` (-60°),
  `anilloTriangularOblicuoMantieneContornosCerradosSinHuecos`,
  `oblicuoConEjeInvertidoYOtroSentidoConservaUnionYContorno`,
  `paredCortaConIngletesSolapadosConservaPerfilValidoYContornoCerrado`
  (150/200/250 con espesor 200) y
  `continuacionColinealOpuestaYOblicuoCasiRectoLimpianContorno` (180° y 179°).
  Se añadieron comprobaciones de contorno cerrado y simple, atribución,
  cobertura del punto P, conservación de área de cada perfil y ausencia de
  huecos/solapamientos.
- **Verificación local (diagnóstica, no oficial):** compilación con Kotlin
  2.5.0 + JTS 1.20.0 de `:geometry` y ejecución JUnit 4.13.2 de toda la suite:
  **239/239 pruebas de `:geometry` correctas**; **99/99 pruebas de `:app`
  correctas**. `git diff --check` correcto. Gradle local no se ejecutó (el SDK
  local carece de `platforms/android-37.2`).
- **Verificación oficial CI (run `49680682181`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-16T00:09:18Z–00:14:05Z), commit verificado
  `e9368f9af56b61c171c5658c71b8f085b894cd7b`, conclusión `success`, job
  `153028846832` "Build, tests and APK" (4m43s). Pasos
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug` y `Upload debug APK` correctos (`BUILD SUCCESSFUL in
  4m 17s`); sin fallos. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/49680682181
- **Artefacto `LaserPlan-debug` (run `49680682181`):** ID `16945794184`
  (13.416.890 bytes en API; digest zip
  `sha256:f13fb604193c0924499caeba80ff4aba0187ce03617301c456c5c4182cba215e`,
  creado 2026-12-16T00:14:02Z, no expirado). Descargado con
  `gh run download`: `app-debug.apk` 13.910.133 bytes, SHA-256
  `c4b7182c2ff2056a7116528fa645130d7bc80ba85baf76007148ed0b7efb8050`.
  Metadatos comprobados con `aapt2`/`apksigner`: paquete
  `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`,
  compileSdkVersion 37, targetSdk 36, minSdk 26; firmado como Android Debug
  (esquema v2); incluye los 4 assets `assets/third_party/` de licencias/avisos
  JTS 1.20.0.
- **Auditoría Nemotron 3.5 Super VL 120B:** sin bloqueantes demostrados en la
  construcción P/Q, orientaciones, ángulos/espesores, preservación y pruebas;
  señaló como no bloqueante la falta de validación conjunta de ingletes en
  ambos extremos, que se comprobó como defecto real en una pared corta
  (ancho 150 < espesor 200 devolvía fallback) y se corrigió con la guardia
  iterativa y el test correspondiente. Revisión final de solo lectura del
  commit `e9368f9`, CI, artefacto y APK: **APTO**, sin defectos demostrados y
  con evidencia coherente. En el corte histórico del 15/12/2026 quedaba
  pendiente la validación física en dispositivo Android.

## Corrección de unión de tres paredes en Y invertida (2026-12-16, rama `raw-union-candidate`)
- **Estado:** implementado y publicado en la rama `raw-union-candidate`
  (commit `4b6181473d2d134d602f98f07b2bbedff1bf2c04`, push
  `f986bad..4b61814`), **en esa fecha sin merge a `main`, tag ni release**
  (hoy integrado en `837e247`); no se tocó `main` (commit histórico previo a
  `837e247`), backups ni otros worktrees. Solo cambia geometría derivada, adaptador JTS interno, pruebas y
  documentación; no se modifican ejes, longitudes, espesores, alturas, IDs,
  habitaciones, huecos ni historial.
- **Causa raíz:** `WallJoinResolver.cornerEndpointMiters` solo aplicaba ingletes
  P–Q a vértices con exactamente dos paredes (`incident.size == 2`). En vértices
  con tres o más paredes se unían los perfiles rectangulares crudos con cap
  cuadrado en V. En una Y invertida con espesores/ángulos desiguales, la
  intersección de las caras exteriores de un par angular adyacente puede caer
  detrás del extremo real de una pared (`t < 0`: p. ej. tallo 200 y ramas 100
  dan P=(±100,−29,29), o tallo 100 y ramas 200 dan P=(±50,91,42)). El cap
  cuadrado queda entonces expuesto entre lado y tapa y JTS dibuja un escalón o
  muesca en el vértice (el "cuadro cortado" reportado; 10–11 vértices en lugar
  de los 9 exteriores limpios). La Y simétrica de espesor igual ya era limpia
  (9 vértices, sin pasar por V).
- **Solución:** `multiWallFillerProfiles` / `vertexFillerProfiles` ordenan las
  direcciones salientes de cada vértice con tres o más paredes visibles. Para
  cada par adyacente con hueco angular en `(0, π)` calculan `P` como
  intersección de la cara izquierda de A y la cara derecha de B (las que miran
  al sector). Si `t < 0` para una pared y `|t| < L − eps`, se añade a su perfil
  un relleno triangular local `V–C–P` (C = esquina del cap en esa cara), sin
  recortar ni prolongar el resto del perfil; pares colineales o con hueco ≥180°
  (T, continuaciones), intersecciones fuera de longitud y vértices inválidos
  conservan la unión directa. `JtsOverlayAdapter.resolve` admite ahora rellenos
  por pared, los reduce con la rejilla de precisión si existe y los une al perfil
  antes del overlay y de la partición de propietarios; el cálculo de dueños,
  atribución, contornos, huecos y habitaciones no cambia. L, T, cruz, Y
  simétrica, oblicuas existentes y paredes cortas conservan su comportamiento
  validado.
- **Corrección del fallo con `precisionGridMm = 0.1`:** con rejilla fija, JTS
  (`OverlayNG`/`UnaryUnionNG`) aplica snap-rounding no asociativo; al redondear
  por separado perfiles y rellenos, aristas casi coincidentes (p. ej. el punto
  `P` del relleno redondeado a `y=-29,3` frente a la cara de rama redondeada
  que pasa por `y≈-29,2`) generaban micro-huecos/solapes y la unión no sumaba
  igual que las diferencias secuenciales (Δ≈1,77 mm²), devolviendo
  `INVALID_OUTPUT_GEOMETRY` y fallback. Ahora, solo cuando hay rejilla fija,
  cada perfil se reconcilia con la unión calculada mediante la misma rejilla
  (`intersección` y recorte a componente poligonal con `polygonalOnly`), y la
  atribución usa esos dominios recortados como claims de prioridad. No se
  debilitan `PARTITION_ABS_EPS`/`PARTITION_REL_EPS`, validaciones ni prioridad;
  el camino flotante por defecto no cambia. La Y invertida objeto del fallo
  (200/100/100, 100/200/200, 200/150/150 y Y oblicua del test) completa con
  rejilla 0.1 y partición exacta.
- **Pruebas añadidas:** `yInvertidaConEspesoresDesigualesCierraVerticeSinCuadroCortado`
  (tallo/ramas 200/100/100, 100/200/200 y 200/150/150; área, 9 esquinas tras
  podar colineales, sin V en contorno, propietarios no vacíos y snapshot
  intacto; además repite con `precisionGridMm = 0.1` comprobando Success,
  invariantes, 9 esquinas, ausencia de diagnósticos y snapshot intacto),
  `yInvertidaAngulosEspesoresOrientacionesYReflejoConservanContorno`
  (ángulos 95°/220°/325°, espesores 250/100/175, longitudes asimétricas,
  inversión de ejes, permutación de orden y reflexión+traslación) y
  `yInvertidaConservaHuecosYAtribucionTrasInvertirEjes` (hueco en tallo y ejes
  invertidos) y
  `verticeOblicuoTresParedesConRejillaGrusaDevuelveFallbackExplicito`
  (vértice 0°/100°/240° con espesor 200: overlay flotante limpio de 9 esquinas
  y, con rejilla 0.1, `Failure` con diagnóstico `INVALID_OUTPUT_GEOMETRY` y
  fallback determinista sin modificar el modelo). Se comprueban contorno
  cerrado/simple, atribución a las tres paredes, invariantes de propietarios y
  ausencia de diagnósticos.
- **Verificación local (diagnóstica, no oficial):** compilación manual con
  Kotlin 2.5.0 + JTS 1.20.0 y JUnit 4.13.2: **243/243 pruebas de `:geometry`
  correctas** y **99/99 pruebas de `:app` correctas**. Barrido adicional de 343
  combinaciones de espesores en Y invertida (50–400 mm) más ángulos/permutaciones:
  9 esquinas exteriores limpias sin V ni fallback en el overlay flotante por
  defecto; con rejilla 0.1, la Y invertida en eje y la Y oblicua del test no
  presentan fallos de partición. `git diff --check` correcto.
- **Verificación oficial CI (run `49761746306`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-16T09:15:07Z–09:21:22Z), commit verificado
  `4b6181473d2d134d602f98f07b2bbedff1bf2c04`, conclusión `success`, job
  `153298117714` "Build, tests and APK" (6m10s). Pasos `:geometry:test`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` y
  `Upload debug APK` correctos (`BUILD SUCCESSFUL in 5m 38s`); sin fallos.
  URL: https://github.com/oeljulio/LaserPlan/actions/runs/49761746306
- **Artefacto `LaserPlan-debug` (run `49761746306`):** ID `16982135931`
  (13.421.042 bytes en API; digest zip
  `sha256:dc2a6de2af96181ee81fe9a19328ded8ac047e39731372c152b71136b84a0194`,
  creado 2026-12-16T09:21:18Z, expira 2026-12-30T09:21:17Z). Descargado con
  `gh run download`: `app-debug.apk` 13.910.133 bytes, SHA-256
  `e833b0c6f5eba088e0c98401035c721416c3b10049b0878e9b1316a3c0481d72`.
  Metadatos comprobados con `aapt2`/`apksigner`: paquete
  `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`,
  compileSdkVersion 37, targetSdk 36, minSdk 26; firmado como Android Debug
  (esquema v2); incluye los 4 assets `assets/third_party/` de licencias/avisos
  JTS 1.20.0.
- **Limitación residual:** con rejilla fija gruesa (p. ej. 0.1 mm),
  algunos vértices de tres paredes con ángulos arbitrarios y sin rellenos (p.
  ej. 0°/100°/240° con espesor 200) aún pueden devolver
  `INVALID_OUTPUT_GEOMETRY` por discrepancia de partición (≈8 mm²) debido a la
  no-asociatividad del snap-rounding de JTS; el motor devuelve fallback
  determinista y explícito sin modificar el modelo. No afecta al overlay
  flotante por defecto (`precisionGridMm = null`) ni a la Y invertida corregida.
- **Auditoría Nemotron 3.5 Super VL 120B (corrección Y):** **APTO** para la
  corrección de vértices con ≥3 paredes (Y invertida), sin defectos
  bloqueantes. Confirmó la corrección del orden angular, caras que miran al
  sector, P/t, relleno local V–C–P y la preservación de L, T, cruz, Y simétrica,
  oblicuas, paredes cortas, habitaciones/huecos, IDs, ejes y espesores.
  Observaciones no bloqueantes: vértices de 4+ paredes con un hueco ≥180°
  abortan el relleno de todo el vértice (fuera del alcance de Y de 3 paredes),
  limitación residual de rejilla fija gruesa y validación física/Release
  pendientes.
- **Auditoría final Nemotron 3.5 Super VL 120B (rejilla fija):** **APTO** para
  la reconciliación `profile ∩ union` con claims recortados y `polygonalOnly`;
  sin defectos bloqueantes. Confirmó que preserva prioridad, disjunción y
  cobertura, que el camino flotante no cambia y que las tolerancias siguen
  estrictas; la limitación residual de rejilla gruesa fija es aceptable como
  modo opcional con fallback explícito. Se añadió la prueba de fallback
  determinista para ese caso residual.
- **Estado histórico de ese corte:** quedaba pendiente la prueba física en
  dispositivo Android; en esa fecha no fusionar a `main`, ni tags/releases.

## Correcciones geométricas y topológicas A/B/C (2026-12-16, rama `raw-union-candidate`)
- **Estado:** implementado y publicado en la rama `raw-union-candidate`
  (commit `fb81d32c1e3de02eb6129b71d0e8e7b6a76f171e`, push
  `5f17d70..fb81d32`), con auditoría Nemotron final **APTO** y CI oficial
  `49815317194` `success`; **en esa fecha sin merge a `main`, tag ni release**
  (hoy integrado en `837e247`); no se tocó `main` (commit histórico previo a
  `837e247`), backups ni otros worktrees.
- **A. Uniones de tres o más paredes sin mordiscos (solución general):**
  - **Causa raíz:** `WallJoinResolver.cornerEndpointMiters` solo resolvía
    vértices de dos paredes; en vértices de tres o más se unían perfiles con
    cap cuadrado y `multiWallFillerProfiles` añadía triángulos `V–C–P` solo a
    pares con hueco angular `< 180°` y `t < 0`. Eso dejaba muescas/escalones en
    la cara exterior en configuraciones con huecos reflexivos (p. ej. paredes
    a 0°, 45° y 90°, o 0°, 45°, 90° y 135°) y tapaba el síntoma con rellenos
    locales dependientes del caso.
  - **Solución:** se elimina `multiWallFillerProfiles`/`vertexFillerProfiles`.
    Para cada vértice con tres o más paredes visibles se ordenan las
    direcciones salientes y, por cada sector entre paredes adyacentes, se
    intersecan la cara izquierda de la primera y la cara derecha de la segunda
    (`multiWallVertexResult`), asignando a cada pared los puntos de los dos
    sectores que la flanquean como esquinas de su perfil. El polígono central
    formado por esos puntos (`núcleo`) se adjunta al perfil de la pared de
    mayor prioridad provisional y completa la unión; los propietarios, huecos,
    contornos y tolerancias no cambian. T/continuaciones colineales, sectores
    paralelos y configuraciones donde una intersección excede la longitud real
    conservan la unión directa; L mantiene su inglete P–Q. `JtsOverlayAdapter`
    recibe los núcleos como perfiles adicionales de su pared propietaria y
    mantiene la reconciliación de rejilla fija.
  - **Pruebas:** `unionesDeTresParedesConAngulosRecto45YOblicuosNoDejanMordiscos`
    (0°/45°/90° con espesores iguales y desiguales, 0°/90°/135°, 0°/30°/150°,
    0°/100°/240°, overlay flotante y rejilla 0.1 mm; 9 esquinas exteriores,
    sin vértice expuesto, contornos cerrados/simples, invariantes y snapshot
    intacto), `unionesDeMasDeTresParedesNoDejanMordiscos` (0°/45°/90°/135°,
    0°/60°/180°/240°, cruz 0°/90°/180°/270°, 0°/30°/120°/250°; 12 esquinas,
    ambos modos), `verticeOblicuoTresParedesConRejillaGrusaMantieneUnionValida`
    (0°/100°/240° con rejilla 0.1 mm ahora Success limpio) y
    `verticeCuatroParedesOblicuoConRejillaGrusaDevuelveFallbackExplicito`
    (configuración extrema 0°/20°/160°/280°, espesores 50/150/250/50: overlay
    flotante válido sin vértice expuesto y, con rejilla 0.1 mm, `Failure` con
    `INVALID_OUTPUT_GEOMETRY` y fallback determinista sin modificar el modelo).
    Se mantienen las regresiones previas de L, T, cruz, Y, oblicuas, paredes
    cortas, determinismo y atribución independiente de ejes/orden/IDs.
  - **Casos límite:** `multiWallVertexMiters` descarta iterativamente vértices
    multi-pared cuando la suma de extensiones de una pared en ambos extremos
    supera su longitud, conservando la unión directa como en los ingletes P–Q.
  - **Limitación residual:** con rejilla fija gruesa (0.1 mm) y vértices
    oblicuos de 4+ paredes con espesores muy dispares puede persistir
    `INVALID_OUTPUT_GEOMETRY` por no-asociatividad del snap-rounding de JTS; el
    motor devuelve fallback determinista explícito y el overlay flotante por
    defecto sigue siendo el modo robusto. La limitación anterior de 0°/100°/240°
    con rejilla 0.1 mm queda resuelta por la construcción general.
- **B. Reutilización de paredes en rectángulos interiores/exteriores:**
  - **Causa raíz:** `WorkingPlan.insertWall` rechazaba cualquier solape
    colineal (`collinearOverlapLength > eps`), por lo que `createRectangle` no
    podía compartir tramos parciales o completos de paredes existentes.
  - **Solución:** nuevo `WorkingPlan.insertWallReusingCollinear` (usado por
    `createRectangle`): detecta paredes colineales solapadas, exige espesor
    compatible, añade puntos de acuerdo (extremos existentes interiores,
    extremos del tramo nuevo dentro de paredes existentes y cruces no
    colineales), divide paredes existentes de forma sucesiva (incluidas varias
    divisiones de la misma pared), actualiza huecos y habitaciones mediante
    `splitWall`, reutiliza los tramos cubiertos conservando su ID y crea solo
    los tramos descubiertos. `createRectangle` construye el perímetro ordenado
    con tramos reutilizados y nuevos, rechaza perímetros con paredes duplicadas,
    espesores incompatibles, cortes que atraviesan huecos y rectángulos ya
    existentes sin geometría nueva, y conserva la atomicidad de
    `commitWorkingMap`. `WallCreationResult` expone `reusedWallIds`.
  - **Pruebas:** `RectangleWallReuseTest` (adyacente con pared completa
    compartida; interior con tramo parcial y actualización de habitación
    existente; exterior con pared existente conservada y hueco reanclado;
    rectángulo que comparte varias paredes; división con hueco fuera de los
    cortes; rechazo atómico de corte que atraviesa hueco, espesor incompatible
    y rectángulo duplicado). `WallReuseRoomExpansionEditorTest` verifica el
    flujo del editor, historial Undo/Redo y conservación de identidades.
- **C. Habitaciones: borrado sin cascada y ampliación segura:**
  - **Causa raíz:** `DeleteElementUseCase` eliminaba habitaciones correctamente
    (solo el `RoomElement`), pero `deleteWall` rechazaba toda pared referenciada
    por una habitación y no existía cálculo de la cara adyacente para ampliar
    la vecina.
  - **Solución:** `FloorPlan.deleteRoom` elimina solo la habitación.
    `FloorPlan.deleteWall` usa `PlanarFaceTraversal` (recorrido determinista de
    caras con media-arista, caras acotadas CCW) para identificar la cara de la
    habitación y la cara opuesta de la pared. Si ninguna habitación referencia
    la pared, mantiene la eliminación en cascada de huecos y vértices huérfanos.
    Si exactamente una la referencia, exige que la cara opuesta sea acotada,
    simple, de área positiva, no ocupada por otra habitación y con incorporación
    única; construye el nuevo ciclo de paredes sin la pared eliminada,
    recalcula contorno y área en la misma transacción y elimina huecos/vértices
    huérfanos. Si hay dos o más habitaciones o cualquier condición no es segura
    (pared exterior, cara no cerrada, ocupada o ambigua), rechaza atómicamente
    sin modificar el modelo. `DeleteElementUseCase` delega en estas operaciones
    y `EditRecorder` registra el delta reversible de pared, huecos, vértices y
    habitación ampliada.
  - **Pruebas:** `RoomExpansionTest` (borrado de habitación sin tocar paredes ni
    vecina; ampliación al liberar la habitación y eliminar la divisoria, con
    hueco en cascada; ampliación de espacio libre conservando otra habitación
    separada; ampliación con paredes de habitación previamente divididas por un
    ramal exterior y contorno invertido CW; rechazo atómico con dos
    habitaciones, pared exterior y espacio adyacente ocupado por habitación
    independiente).
    `WallReuseRoomExpansionEditorTest` cubre borrado/ampliación con Undo/Redo y
    rechazo sin cambios en el ViewModel. `EditAtomicityConcurrencyTest` añade
    rollback y lectores concurrentes sin estados parciales en reutilización
    fallida y ampliación atómica.
- **Verificación local (diagnóstica, no oficial):** compilación manual con
  Kotlin 2.5.0 + JTS 1.20.0 + JUnit 4.13.2: **266/266 pruebas de `:geometry`
  correctas** y **103/103 pruebas de `:app` correctas**; `git diff --check`
  correcto. Gradle local no se ejecutó (falta `platforms/android-37.2`); la
  evidencia oficial será la ejecución CI tras publicar.
- **Auditoría independiente Nemotron 3.5 Super VL 120B:** dictamen inicial
  **NO APTO** por dos bloqueantes y una observación: B1 (división múltiple de
  una misma pared colineal y contrato de `splitWallIds`), C1 (identificación
  de la cara de habitación limitada a igualdad exacta de `wallIds`) y A2
  (falta de guarda de suma de extensiones en paredes cortas de vértices 3+).
  Se resolvieron: B1 con `findCurrentWallCoveringPoint` y prueba explícita de
  doble división con hueco entre cortes y exactamente entre cortes; C1
  identificando la cara por punto interior estricto y área coincidente
  (con `interiorPointOf` corregido para CW) y prueba con paredes previamente
  divididas y contorno invertido; A2 con descarte iterativo por suma de
  extensiones. Reauditoría final: **APTO**, sin defectos bloqueantes; quedan
  como observaciones no bloqueantes que `splitWallIds` contiene IDs históricos
  de paredes ya reemplazadas y que A2 descarta el vértice multi-pared completo
  cuando las extensiones superan la longitud (conservador y documentado).
- **Verificación oficial CI (run `49815317194`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-16T14:06:22Z–14:13:21Z), commit verificado
  `fb81d32c1e3de02eb6129b71d0e8e7b6a76f171e`, conclusión `success`, job
  `153482926529` "Build, tests and APK" (inicio 14:06:26Z, fin 14:13:19Z).
  Pasos `:geometry:test`, `:app:testDebugUnitTest`, `:app:compileDebugKotlin`,
  `:app:lintDebug`, `:app:assembleDebug` y `Upload debug APK` correctos
  (`BUILD SUCCESSFUL in 6m 12s`); sin fallos. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/49815317194
- **Artefacto `LaserPlan-debug` (run `49815317194`):** ID `17008787567`
  (13.442.744 bytes en API; digest zip
  `sha256:9f69b7a9043620052e753094800aef56cde901534fdd47ef564c282dc232fc2d`,
  creado 2026-12-16T14:13:15Z, expira 2026-12-30T14:13:13Z). Descargado con
  `gh run download`: `app-debug.apk` 13.942.901 bytes, SHA-256
  `1a33466434ece35b78048fd324df860fa146a254b85929051b9c9275d4fdba0d`.
  Metadatos comprobados con `aapt2`/`apksigner`: paquete
  `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`,
  compileSdkVersion 37, targetSdk 36, minSdk 26; firmado como Android Debug
  (esquema v2); incluye los 4 assets `assets/third_party/` de licencias/avisos
  JTS 1.20.0.
- **Estado histórico de ese corte:** quedaba pendiente la prueba física en
  dispositivo Android; en esa fecha no fusionar a `main`, ni tags/releases.

## Habitaciones por toque interior y Listados (2026-12-16, rama `raw-union-candidate`)
- **Estado:** implementado y publicado en la rama `raw-union-candidate`
  (commit `04f21550a1d2ece0ac3ecbad6728061171c82c04`, push
  `6091e9c..04f2155`), con auditoría Nemotron **APTO** y CI oficial
  `49838108278` `success`; autorización expresa recibida únicamente para
  commit/push en la rama candidata. **En esa fecha sin merge a `main`, tag ni
  release** (hoy integrado en `837e247`); no se tocó `main` (commit histórico
  previo a `837e247`), backups ni otros worktrees.
- **1. Creación por toque interior sobre cara topológica exacta:**
  - **Causa raíz:** `EditorViewModel.handleRoomTap` seleccionaba una pared por
    hit-test y `CreateRoomFromWallUseCase` usaba `LoopFinder` para inferir un
    ciclo, de modo que la creación dependía de proximidad/selección de pared y
    no de la cara cerrada que contiene el punto.
  - **Solución:** `RoomFaceFinder` recorre las caras de la red con
    `PlanarFaceTraversal` y localiza la cara acotada CCW que contiene
    estrictamente el punto; exige aristas y vértices únicos, polígono simple y
    ausencia de vértices interiores ajenos (islas, puentes o huecos). Rechaza
    puntos exteriores, sobre pared o vértice, cadenas abiertas, caras no simples
    o ambiguas y caras ya ocupadas por una habitación (`sameWallSet`, punto
    interior o etiqueta candidata dentro de una habitación existente).
    `FloorPlan.previewRoomAt` devuelve `RoomFaceCandidate` sin mutar el modelo;
    el ViewModel mantiene `roomCreationPreview`/`roomCreationPoint`, el canvas
    dibuja la cara candidata y el panel permite confirmar o cancelar. La
    confirmación `FloorPlan.createRoomFromPoint` abre una transacción desde el
    snapshot candidato, vuelve a detectar la cara, valida y confirma
    atómicamente; un conflicto concurrente se rechaza por optimistic locking.
    No se usan paredes, vértices ni huecos de forma destructiva: las paredes
    compartidas se conservan sin duplicar geometría.
  - **Pruebas:** `RoomCreationTest` cubre rectángulo, puntos exterior/pared/
    vértice, cadena abierta, duplicado, isla interior y puente interior;
    habitaciones contiguas con unión T y hueco en la pared compartida; cruz
    (4 cuadrantes, 16 m²) y oblicua/diagonal (dos triángulos de 6 m²); forma
    irregular en L; y creación concurrente en la misma cara (solo confirma una
    transacción) en `EditAtomicityConcurrencyTest`.
- **2. Identificación y 3. Posición de la etiqueta:**
  - `RoomElement` conserva el `GeometryId` interno estable y añade `number`
    visible editable; `name` sigue siendo editable. El número se normaliza
    (`"1"` -> `"001"`, `"010"` conserva tres dígitos) y `TopologyValidation`
    rechaza números vacíos o duplicados entre habitaciones (comparación sin
    distinguir mayúsculas).
  - `RoomLabelPlacement.labelPointMm` calcula el centro de la mayor esfera
    inscrita (pole of inaccessibility, polylabel determinista con rejilla,
    cola de prioridad, precisión relativa y respaldo interior) para que el
    número quede dentro y visualmente centrado incluso en formas cóncavas, en U
    o estrechas; nunca asume que el centroide esté dentro. `RoomElement`
    expone `labelPointMm()` derivado del contorno; `RoomListing` agrega
    `roomId`, `number`, `name`, `areaM2`, `perimeterM` y `labelPointMm`.
    `EditorViewModel` recalcula `roomListings` en cada `refresh`, por lo que la
    etiqueta se actualiza al mover vértices, editar longitudes, ampliar o
    deshacer/rehacer. En el plano `drawLabels` dibuja únicamente el número de
    habitación en ese punto (se elimina nombre/superficie del lienzo).
  - **Pruebas:** `RoomCreationTest` verifica L, U, corredor estrecho, etiqueta
    estrictamente interior, rechazo del centroide de vértices fuera del
    polígono y recálculo tras mover un vértice; `RoomListingsEditorTest`
    verifica el recálculo en el ViewModel y la conservación con Undo/Redo.
- **4. Numeración y nombres automáticos/edición:**
  - `RoomNaming.nextAvailableNumber` toma el mayor número numérico existente y
    avanza al siguiente libre, por lo que eliminar habitaciones no renumera las
    existentes ni provoca colisiones. Nombres automáticos usan `"Área N"` libre
    (`defaultNameForNumber` mantiene correspondencia con el número cuando es
    numérico). La confirmación admite número y nombre opcionales; si ambos se
    dejan vacíos se asignan automáticamente. `FloorPlan.updateRoom` y
    `UpdateRoomUseCase` editan ambos campos conservando identidad, paredes y
    contorno; `RenameRoomUseCase` delega conservando el número. Los cambios se
    registran como deltas de `RoomElement` en `EditRecorder`/`EditHistory`.
  - **Pruebas:** `RoomCreationTest.numeracionNombresAutomaticosDuplicadosYEdicionAtomica`
    (001/Área 1, 002/Área 2, 003/Área 3; borrar 002 conserva 001/003; nueva
    004/Área 4; duplicado `"1"` rechazado; `"10"` -> `"010"`/`"Salón"`; edición
    a `"011"`/`"Cocina"`; rechazo de duplicado/vacíos; listados ordenados con
    superficie y perímetro). `RoomListingsEditorTest` cubre creación, edición,
    duplicados, `RenameRoom`, Undo/Redo y rechazo atómico.
- **5. Listados en la barra inferior:**
  - `ToolCategory` añade `LISTINGS("Listados")` y la barra inferior lo muestra
    junto a las categorías existentes (símbolo `≡`, `contentDescription`
    "Listados"). `RoomsListPanel` lista todas las habitaciones ordenadas por
    número, nombre e identidad con campos editables de número y nombre y acción
    "Guardar" (`UpdateRoom`); `RoomPanel` permite editar ambos campos.
    `EditorUiState.roomListings` expone el listado derivado para la UI y futuros
    listados de superficies/perímetros/PDF sin almacenar datos duplicados.
  - **Pruebas:** `RoomListingsEditorTest` cubre el estado `LISTINGS`, el orden de
    los listados, la edición y los errores sin mutación del modelo.
- **6. Integridad, persistencia y límites:**
  - Se mantienen paredes compartidas, vértices, huecos, contornos derivados,
    validación completa (`validatePlan`), transacciones atómicas y Undo/Redo
    mediante deltas. `EditorScreen` fue verificado sintácticamente con
    compilación Kotlin hasta la fase de generación de código Compose (plugin
    Compose no disponible en el compilador manual local).
  - **Persistencia:** el repositorio sigue sin persistencia local (F6
    pendiente según `docs/PLAN_EDITOR_2D.md`); no se añadieron dependencias ni
    almacenamiento ficticio. El modelo deja número/nombre/identidad/contorno en
    `RoomElement` y `RoomListing` derivado, preparado para el futuro esquema
    versionado.
- **Verificación local (diagnóstica, no oficial):** compilación manual con
  Kotlin 2.5.0 + JTS 1.20.0 + JUnit 4.13.2: **276/276 pruebas de `:geometry`
  correctas** y **106/106 pruebas de `:app` correctas**; `git diff --check`
  correcto. Gradle local no se ejecutó (falta `platforms/android-37.2`); la
  evidencia oficial será la ejecución CI tras autorización y publicación.
- **Auditoría independiente Nemotron 3.5 Super VL 120B:** **APTO**, sin
  defectos bloqueantes en geometría, numeración/nombres, atomicidad, Undo/Redo,
  arquitectura Clean/MVVM, independencia de `:geometry`, compatibilidad de API
  ni pruebas. Observaciones no bloqueantes registradas: (i)
  `RoomFaceFinder.hasInteriorForeignVertex` inspecciona vértices interiores y
  la comprobación de arista/vértice único y simplicidad cubre los puentes
  ordinarios, pero no hay invariante adicional para un puente que toque el
  borde en un vértice existente (caso extremo); (ii) `expandRoomAcrossDeletedWall`
  conserva `interiorPointOf` con respaldo para polígonos muy cóncavos (afecta
  solo a la ampliación al borrar pared, no a la creación por toque); (iii)
  `RoomNaming.nextAvailableNumber` usa un bucle sin cota teórica; (iv) en ese
  corte histórico la persistencia local F6 seguía pendiente (posteriormente
  implementada como F6.1 y completada con niveles en F6.2); (v) la validación
  física en dispositivo y la revisión legal de licencias JTS quedaban
  pendientes para ese corte/Release. No se consideró necesario modificar código
  adicional tras el dictamen.
- **Verificación oficial CI (run `49838108278`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-16T15:51:07Z–15:56:10Z), commit verificado
  `04f21550a1d2ece0ac3ecbad6728061171c82c04`, conclusión `success`, job
  `153563985772` "Build, tests and APK" (inicio 15:51:11Z, fin 15:56:10Z).
  Pasos `:geometry:test`, `:app:compileDebugKotlin`,
  `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` y
  `Upload debug APK` correctos (`BUILD SUCCESSFUL in 4m 31s`); sin fallos.
  URL: https://github.com/oeljulio/LaserPlan/actions/runs/49838108278
- **Artefacto `LaserPlan-debug` (run `49838108278`):** ID `17018442562`
  (13.476.921 bytes en API; digest zip
  `sha256:9d5e83976545175766b5c72df42e01b49a2af0f1262b8f9b98a62ded852934ad`,
  creado 2026-12-16T15:56:06Z, expira 2026-12-30T15:56:05Z). Descargado con
  `gh run download`: `app-debug.apk` 13.975.669 bytes, SHA-256
  `bb2d665f7e6e18aff7a29bd9a25137769791d6b6a96469d2ef6c36913ac4c4f7`.
  Metadatos comprobados con `aapt2`/`apksigner`: paquete
  `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`,
  compileSdkVersion 37, targetSdk 36, minSdk 26; firmado como Android Debug
  (esquema v2); incluye los 4 assets `assets/third_party/` de licencias/avisos
  JTS 1.20.0.
- **Estado histórico de ese corte:** persistencia local F6 y prueba física en
  dispositivo Android pendientes en ese momento (F6.1/F6.2 se implementaron
  después); validación futura de Release firmado según
  `docs/RELEASE_STRATEGY.md` y autorización expresa. En esa fecha no fusionar a
  `main`; posteriormente integrado en `837e247`; no crear tags/releases.

## Auditoría de arquitectura y navegación extensible (2026-12-16, rama `raw-union-candidate`, solo lectura)
- **Estado:** auditoría de solo lectura y diseño; **sin implementar ni cambios
  de código**. Base: rama `raw-union-candidate`, commit `792f0c9`. No se
  modificaron fuentes, Gradle, dependencias, assets ni workflows; no se ejecutó
  Gradle ni CI; sin commit, push, merge, tag ni release. Solo se actualizaron
  `docs/PLAN_EDITOR_2D.md` (nueva §10) y `docs/PROJECT_STATUS.md`.
- **Método:** inspección de `AGENTS.md`, `docs/PROJECT_STATUS.md`, código y Git;
  investigación, razonamiento y auditoría crítica con Nemotron 3.5 Super VL 120B
  A12B; coordinación y síntesis con DeepSeek. Todas las afirmaciones se
  contrastaron con archivos y líneas del árbol.
- **Hallazgos principales (comprobados):** la barra inferior actual usa
  `ToolCategory` con orden/etiquetas `Dibujo, Elementos, Edición, Medición,
  Listados` (`Selection.kt:16-22`) y un `when` por categoría en
  `EditorScreen.kt:695-795`; `EditorMode` mezcla selección, dibujo geométrico,
  objetos arquitectónicos y medición; el mapeo modo→categoría está duplicado
  entre UI (`categoryForMode`, `EditorScreen.kt:851-856`) y ViewModel
  (`setMode`, `EditorViewModel.kt:263-288`); `EditorUiState` tiene ~39 campos
  planos (`EditorUiState.kt:23-67`); no existe menú contextual derecho ni
  ocultación de barra al seleccionar herramienta; `Listados` ya muestra
  `RoomsListPanel` sin modo de lienzo; no hay manejo del botón Atrás en
  `MainActivity.kt`.
- **Diseño propuesto (detalle en `docs/PLAN_EDITOR_2D.md` §10):**
  cinco categorías exactas y en orden Editar, Objetos, Medir, Dibujar, Listados
  (reutilizando `ToolCategory` como fuente única, sin enum paralelo); barra
  inferior fija; menú contextual derecho con acciones puras derivadas de
  categoría/selección; ocultación de barra y menú derecho al activar herramienta
  de lienzo, conservando `DraftPanel`/controles de borrador, HUD de salida y
  `BackHandler`; catálogo declarativo `EditorToolSpec` con
  `ToolActivation`/`ToolTarget` y mapeo legado temporal; router/handlers sin
  referencia a `EditorViewModel` en N2 y migración opcional a `InteractionState`
  sellado sin big-bang. Separación explícita geometría independiente
  (vértices, paredes, círculo no topológico, RAW_UNION) frente a objetos
  arquitectónicos (huecos alojados, habitaciones y listados derivados), sin
  modificar `:geometry` ni casos de uso.
- **Fases futuras pendientes de aprobación:** N0 catálogo/categorías/estado
  derivado y actualización atómica de tests; N1a extracción de barra inferior
  fija; N1b menú contextual derecho, ocultación de chrome, HUD y Atrás; N2
  router/handlers y retirada del mapeo legado (N2b opcional para estado sellado).
- **Límites y pendientes:** sin implementación; pendiente aprobación, CI oficial
  futuro (`:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug`) y verificación manual en dispositivo del menú/ocultación
  (no hay test Compose UI en esta fase). No tocar `main`, no hacer commit/push,
  ni tags/releases. `:geometry`, JTS/RAW_UNION y Undo/Redo permanecen sin
  cambios de comportamiento.

## Implementación de arquitectura de navegación y herramientas (2026-12-17, rama `raw-union-candidate`)
- **Estado:** implementado, publicado en la rama `raw-union-candidate` (commit
  `a0db02961fdc131009fe22c3a78048c7bca59c93`) y verificado en CI oficial run
  `49945617725` (`success`, `workflow_dispatch` sobre `raw-union-candidate`,
  commit verificado `a0db029...`, job `153944471517`, `BUILD SUCCESSFUL in
  6m 36s`). **Sin merge a `main`, tag ni release.** El commit documental
  posterior que registra esta evidencia no fue probado por esa ejecución.
- **Arquitectura y organización:**
  - `ToolCategory` reordenado/renombrado como única fuente: Editar, Objetos,
    Medir, Dibujar y Listados. Barra inferior fija `EditorBottomBar.kt` con
    destinos de 48 dp, icono, nombre y descripción accesible.
  - Catálogo puro `editor/navigation/EditorNavigationModel.kt` con
    `EditorToolSpec`/`EditorModalitySpec`, activación (`CANVAS`,
    `INSTANT_ACTION`, `PANEL`), objetivo (`GEOMETRY`, `ARCHITECTURAL_OBJECT`,
    `MEASUREMENT`, `LISTING`, `EDIT`) y disponibilidad (`AVAILABLE`/`PLANNED`).
  - Modalidades agrupadas: Objetos→Pared→Lineal/Rectangular;
    Objetos→Puertas y ventanas; Dibujar→Formas (Línea/Rectángulo/Círculo
    disponibles; Polilínea/Arco/Polígono/Elipse planificadas);
    Medir→Cotas (Lineal/Alineada/Angular/Radial/Diametral), Áreas y perímetros,
    Medición láser BLE; Editar→Selección, Transformar
    (Mover/Copiar/Girar/Reflejar), Recortar y alargar
    (Recortar/Alargar/Offset); Listados con todas las entradas dentro de la
    categoría. Suelo, cubierta, pilares/columnas, escaleras y listados
    adicionales quedan `PLANNED` (deshabilitados y etiquetados como próximos).
  - `EditorContextMenuModel` puro y menú vertical derecho `EditorContextMenu.kt`
    derivado de categoría, selección y estado; acciones Eliminar (con
    confirmación), Invertir cara y Deshacer/Rehacer en Editar.
  - Estados derivados en `EditorUiState` (`activeCanvasTool`,
    `activeCanvasModality`, `isCanvasToolActive`, `isNavigationChromeVisible`);
    nuevos intents `ExpandTool`, `ActivateModality`, `InvokeContextAction`,
    `ExitTool`. Ocultación de barra/menú con herramientas de lienzo; HUD de
    herramienta activa y `BackHandler` con cancelación segura; Editar/Listados
    conservan chrome; se mantienen barra superior, borradores y botones
    Crear/Cancelar/Terminar; insets únicos y viewport/escala preservados.
- **Geometría vs objetos arquitectónicos:**
  - Dibujar→Rectángulo crea `RectangleElement` no topológico (nunca paredes);
    Dibujar→Línea crea `SegmentElement`; Dibujar→Círculo crea `CircleElement`.
    Nuevos `FloorPlan.createSegment`, `FloorPlan.createGeometricRectangle`,
    validaciones en `validatePlan`, `HitTester`/`Selection` para primitivas,
    casos de uso y render/borrado con Undo/Redo.
  - Objetos→Pared Lineal/Rectangular siguen creando `WallElement` reales con
    topología compartida y reutilización; Habitación, puertas y ventanas sin
    cambios funcionales. `:geometry` RAW_UNION/topología/habitaciones/huecos no
    modificaron su comportamiento; pruebas existentes verdes.
  - Suelo y Cubierta están preparados como objetos arquitectónicos `PLANNED`
    con objetivo `ARCHITECTURAL_OBJECT`; su implementación funcional (geometría,
    propiedades, relación con habitaciones/superficies, pendientes) queda
    pendiente sin introducir 3D prematuro.
- **Pruebas nuevas/actualizadas:** `EditorNavigationTest.kt` (navegación,
  catálogo, modalidades, menú, ocultación/HUD/BackHandler, rectángulo geométrico
  sin paredes, pared rectangular real, línea, círculo, acciones, viewport) y
  `GeometricPrimitiveTest.kt` en `:geometry`; `EditorF2Test.kt` adaptado a las
  nuevas categorías/etiquetas.
- **Verificación local diagnóstica (no oficial):** `:geometry:test` correcto
  (280 pruebas); `:app:testDebugUnitTest` correcto con 119 pruebas;
  `:app:lintDebug` y `:app:assembleDebug` correctos (`BUILD SUCCESSFUL`).
- **Verificación oficial CI (run `49945617725`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-17T00:53:43Z–01:00:53Z), commit verificado
  `a0db02961fdc131009fe22c3a78048c7bca59c93`, conclusión `success`, job
  `153944471517` "Build, tests and APK" (00:53:47Z–01:00:52Z). Pasos
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug` y `Upload debug APK` correctos (`BUILD SUCCESSFUL in
  6m 36s`); única anotación no bloqueante: Gradle 9.6.0 out-of-date. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/49945617725
- **Artefacto `LaserPlan-debug` (run `49945617725`):** ID `17068270362`
  (13.536.232 bytes en API; digest zip
  `sha256:78ce219de92f0e5ab7dc7605a5ef37fbf190362673bb44a9a054c9af3667b855`,
  creado 2026-12-17T01:00:50Z, expira 2026-12-31T01:00:49Z). Descargado con
  `gh run download`: `app-debug.apk` 14.024.880 bytes, SHA-256
  `8fe0b5124a25b200c04efb963d0b6fd32a75d4b66871bc94a53b910737e3851d`.
  Metadatos comprobados con `aapt2`/`apksigner`: paquete
  `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`,
  compileSdkVersion 37, targetSdk 36, minSdk 26; firmado Android Debug
  (esquema v2, certificado SHA-256
  `2acfd1cbbb45206b2e5f46625746482c11abf78b39a2e48fe4e5a0516ad2412f`);
  incluye los 4 assets `assets/third_party/` de licencias/avisos JTS 1.20.0.
- **Auditoría Nemotron 3.5 Super VL 120B A12B (implementación):** sin
  bloqueantes de compilación/arquitectura; observaciones aplicadas antes del
  commit: ranura inferior fija de 52 dp que aloja barra o HUD para no cambiar la
  altura del canvas al ocultar/mostrar chrome, altura fija 48 dp de objetivos
  de categoría, consumo de todos los eventos de puntero en el menú derecho,
  etiquetado visible "(próximamente)" de herramientas/modalidades planificadas
  y documentación de que solo las modalidades con `legacyMode` son ejecutables
  en esta fase.
- **Pendientes/riesgos:** implementación funcional de herramientas `PLANNED`
  (suelo/cubierta, pilares/escaleras, cotas, áreas/perímetros, BLE, primitivas
  superiores, transformaciones/recorte, selección múltiple, listados
  adicionales), verificación manual en dispositivo de menú/ocultación,
  persistencia F6 y fases previas F3/F4/F5. No se declara nada verificado sin
  CI oficial.

## Corrección profesional de navegación y taxonomía (2026-12-17, rama `raw-union-candidate`)
- **Estado:** implementado, publicado en rama `raw-union-candidate` (commit
  `4ed66f9eb2b67dc8086f28a5494658b15dcc37f7`) y verificado en CI oficial run
  `49954362029` (`success`, `workflow_dispatch`, job `153973789334`, 5m29s).
  Sin merge a `main`, tags ni releases. El commit documental posterior que
  registra esta evidencia no fue probado por esa ejecución. No se añadieron
  dependencias ni módulos; no se modificaron RAW_UNION, geometría, topología,
  habitaciones, huecos, selección ni historial.
- **Taxonomía definitiva:** barra inferior fija **Editar · Construir · Medir ·
  Dibujar · Listados**. Catálogo reorganizado (máximo 3 niveles):
  - Editar: Seleccionar (Directa disponible / Múltiple planificada);
    Transformar (Mover, Copiar, Girar, Simetría); Modificar (Recortar, Alargar,
    Desfase); acciones contextuales solo en Editar y solo aplicables.
  - Construir: Paredes (Lineal/Rectangular disponibles; `WallElement` reales y
    reutilización), Habitaciones, Huecos (Puertas/Ventanas disponibles), Suelos,
    Cubiertas, Pilares y columnas, Escaleras (planificadas).
  - Medir: Distancia temporal (disponible), Acotación (Lineal/Alineada/Angular/
    Radial/Diametral planificadas), Superficies, Perímetros, Medición láser BLE
    (planificadas).
  - Dibujar: Formas geométricas (Línea/Rectángulo/Círculo disponibles;
    Polilínea/Arco/Polígono/Elipse planificadas). Rectángulo de Dibujar sigue
    creando `RectangleElement` sin paredes.
  - Listados: Habitaciones (disponible), Superficies, Perímetros, Puertas y
    ventanas, Pilares, Materiales, Mediciones, Informes (planificados). Todos
    dentro de Listados.
- **Defectos corregidos y causas raíz:**
  - Inicialización con `toolCategory = EDIT` y menú de Editar siempre visible →
    `toolCategory: ToolCategory? = null`; menú solo si hay categoría
    seleccionada; barra inferior sin resalte inicial.
  - Tocar categoría salía de herramientas/mostraba contenido y no permitía
    cerrar menú → `SetToolCategory` solo abre/cierra (toggle) el menú, sin
    cambiar modo, herramienta, selección ni borrador; `CloseMenu` explícito.
  - Listados aparecía automáticamente en `SelectionPanel` al abrir categoría →
    `selectedListingToolId`/`isRoomsListingOpen`, activación expresa del
    listado de habitaciones, `CloseListing`/toggle, overlay dentro del canvas sin
    cambiar su tamaño; `SelectionPanel` ya no depende de Listados.
  - Apartado genérico «Acciones»/acciones deshabilitadas en todas las categorías
    → modelo puro genera acciones solo en Editar y solo si corresponden a
    selección (Eliminar/Invertir cara) o historial (Deshacer/Rehacer); sin
    título genérico.
  - Opciones que no responden a toques → eliminado `pointerInput` contenedor de
    `EditorContextMenu` que consumía eventos en `PointerEventPass.Final` y
    entradas con `pointerInput+detectTapGestures` dentro de `verticalScroll`;
    ahora entradas y barra usan `Modifier.clickable`, sin scroll horizontal en
    barra, menú overlay topmost y cierre explícito.
  - Nomenclatura/agrupación mejorada (`Construir`, `Paredes`, `Huecos`,
    `Acotación`, `Formas geométricas`, `Superficies`/`Perímetros`, `Simetría`,
    `Desfase`, `Modificar`); planificadas deshabilitadas y etiquetadas
    «(próximamente)»; grupos planificados expandibles solo para consulta.
- **Pruebas actualizadas:** `EditorNavigationTest` (estado inicial, taxonomía,
  apertura/cierre de menús, Listados explícito, grupos/modalidades, acciones
  contextuales, planificadas no ejecutables, HUD/chrome, herramientas reales,
  Back/Close, viewport), `EditorF2Test` y `RoomListingsEditorTest`.
- **Verificación local diagnóstica (no oficial):** `:app:compileDebugKotlin`
  y `:app:testDebugUnitTest` correctos (121 pruebas `:app`); `:geometry` sin
  cambios (280 pruebas previas).
- **Verificación oficial CI (run `49954362029`):** `workflow_dispatch` sobre
  `raw-union-candidate` (2026-12-17T01:52:08Z–01:57:43Z), commit verificado
  `4ed66f9eb2b67dc8086f28a5494658b15dcc37f7`, conclusión `success`, job
  `153973789334` "Build, tests and APK" (01:52:13Z–01:57:42Z, 5m29s).
  `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug` y `Upload debug APK` correctos; única anotación no
  bloqueante: Gradle 9.6.0 out-of-date. URL:
  https://github.com/oeljulio/LaserPlan/actions/runs/49954362029
- **Artefacto `LaserPlan-debug` (run `49954362029`):** ID `17070704930`
  (13.539.254 bytes en API; digest zip
  `sha256:9b935dc3562701f7397ef218f15dc47718807237cba7bbd22c9842072090cdd8`,
  creado 2026-12-17T01:57:37Z, expira 2026-12-31T01:57:35Z). Descargado con
  `gh run download`: `app-debug.apk` 14.024.880 bytes, SHA-256
  `1a0ead787634fd07d153fb8f8faa1e5dc65c9bab52ea7b72f611421bbd029066`.
  Metadatos comprobados con `aapt2`/`apksigner`: paquete
  `com.personal.laserplan`, `versionCode 1`, `versionName 0.1.0`,
  compileSdkVersion 37, targetSdk 36, minSdk 26; firmado Android Debug
  (esquema v2, certificado SHA-256
  `f0d819b9e89d4ae83479b34da5847146adeb1feea39aba68abc00c55df494536`);
  incluye los 4 assets `assets/third_party/` de licencias/avisos JTS 1.20.0.
- **Auditoría Nemotron 3.5 Super VL 120B A12B:** auditoría previa de patrones
  CAD/nomenclatura/usabilidad y auditoría posterior de la implementación; sin
  bloqueantes. Observaciones aplicadas: guarda del Canvas para no iniciar
  gestos mientras el menú contextual o el overlay de listado están abiertos
  (evita competencia con `awaitFirstDown(requireUnconsumed = false)`),
  actualización de la taxonomía en `docs/PLAN_EDITOR_2D.md` §10 y
  documentación de que solo Habitaciones es el listado ejecutable actual.
- **Pendientes:** verificación manual en dispositivo de toques/menús/HUD/overlay;
  herramientas planificadas sin implementar; persistencia F6 y fases F3/F4/F5.

## Diagnóstico base del editor 2D (2026-12-14)
- **PLAN APROBADO** el 2026-12-14 con ajustes; solo se autorizó implementar F0.
  No autoriza por sí mismo commits, push, tags o releases.
- Auditoría de solo lectura en `main` (commit `12c1c35`, árbol limpio) con
  evidencia CI 49196597109 (`success`, commit `502978e`).
- Documento completo: `docs/PLAN_EDITOR_2D.md` (diagnóstico, causas raíz, plan
  F0–F6, dependencias, riesgos, pruebas y criterios de aceptación).
- Hallazgos principales: `EditorSession` y `EditorScreen` concentran
  responsabilidades y acoplan la UI al modelo (sin ViewModel); snapping limitado
  a rejilla/vértice; sin operaciones topológicas (split/merge/encuentros) ni
  cotas como entidad; sin undo/redo ni persistencia; validación sin solapes ni
  auto-intersecciones.
- Inconsistencias documentales detectadas y corregidas en la actualización de F0: `compileSdk 37` frente a 37.2;
  fases 6.2–6.6 y «desarrollar editor 2D» figuran como pendientes pese a la
  Fase 7; el último commit citado (`633f2b4`) no es el actual (`12c1c35`); los
  XML locales de pruebas son anteriores a la Fase 7 (110 pruebas) y no
  constituyen evidencia del estado actual.
- No se ha ejecutado Gradle ni se ha modificado código.

## Entorno comprobado
- Andronix Debian 13 ARM64.
- Temurin JDK 17.0.21.
- Gradle global 9.5.0.
- Android SDK: /home/oel/Android/Sdk.
- Plataforma Android 37.0 instalada en platforms/android-37.0.
- Build Tools 36.0.0 y 37.0.0 instaladas.
- Git y GitHub CLI disponibles.
- Repositorio remoto oeljulio/LaserPlan privado.
- Rama principal remota: main.

## Decisiones
- Aplicación 100 % offline.
- Kotlin, Jetpack Compose y Material 3.
- Clean Architecture y MVVM.
- app: interfaz e integración Android.
- geometry: motor geométrico Kotlin/JVM independiente.
- Unidad geométrica interna: milímetros.
- Modelo geométrico único para 2D y futuro 3D.
- BLE desacoplado del motor geométrico.
- minSdk 26, compileSdk 37.2 (API 37.2), targetSdk 36 inicialmente.
- applicationId: com.personal.laserplan.

## Versiones configuradas
- AGP 9.4.1.
- compileSdk API 37.2 (Android 17), verificado en CI oficial.
- Gradle Wrapper 9.6.0.
- Kotlin 2.5.0.
- Compose Compiler Plugin 2.5.0.
- Compose BOM 2026.12.00.
- Activity Compose 1.13.0.
- JDK 17.

Compatibilidad de AGP, Gradle y Kotlin contrastada con
documentación oficial. La compilación se verifica en CI oficial (ver
`Estado actual` y `Evidencia CI`).

## Implementado
- Directorio local nuevo.
- Repositorio Git local inicializado en main.
- Primer commit local: 1283c95 (Initial LaserPlan Android project foundation).
- 17 archivos incluidos en el primer commit.
- Diagnóstico del entorno.
- Configuración Gradle raíz.
- Catálogo de versiones.
- Módulo Android app.
- Módulo Kotlin/JVM geometry.
- Dependencia app -> geometry.
- Actividad inicial con Jetpack Compose.
- AndroidManifest.xml y strings.xml.
- Gradle Wrapper 9.6.0 generado y copiado.
- Workflow android-ci.yml configurado para GitHub Actions.
- Acciones CI fijadas a checkout v7.0.1, setup-java v6, setup-android v4.0.4, setup-gradle v6 y upload-artifact v7.0.2.
- Workflow actualizado para instalar Android SDK 37.2, requerido por las dependencias Compose actuales; se elimina el workaround anterior de android-37.0.
- Workflow actualizado para ejecutar :geometry:test junto con testDebugUnitTest, lintDebug y assembleDebug.
- SHA-256 de gradle-wrapper.jar comprobado.
- SHA-256 de distribución Gradle configurado en el Wrapper.
- .gitignore.
- Primitivas geométricas en :geometry: Point2D (punto inmutable en milímetros, rechaza NaN/infinito, distancia euclídea por hypot, igualdad por valor) y Segment (segmento entre dos Point2D, longitud, punto medio, permite degenerados).
- Pruebas unitarias en :geometry: Point2DTest (10 casos) y SegmentTest (8 casos).
- Motor geométrico base: GeometryModel con CRUD, capas, visibilidad, identidad estable (GeometryId), excepciones de dominio.
- Sistema transaccional corregido: TransactionCandidate con estado candidato, snapshot inmutable, revisión base (optimistic locking), validación técnica integrada + validadores adicionales, commit atómico con validación de revisión bajo mismo bloqueo, rollback automático en fallo de validación (markFailed), control de revisión, rechazo de transacciones obsoletas/cerradas.
- Revisión atómica (AtomicLong) incrementada en cada modificación efectiva (add, remove, updateMetadata, transacción).
- API updateMetadata() restringida a NonTopologicalElement (PointElement, SegmentElement); entidades topológicas (Vertex, Wall, RoomElement, WallOpening) requieren transacción.
- Validación técnica integrada (coherencia mapa-ID, elementos nulos) + validadores técnicos adicionales + validadores de dominio; obligatorias en commit. Comprobación de IDs duplicados eliminada (redundante en Map).
- Transacciones con optimistic locking: rechazo de transacciones obsoletas, rollback automático en fallo de validación (transacción cerrada vía markFailed, rollback rechazado), protección contra lost updates.
- Protección de entidades topológicas: updateMetadata() rechazado para entidades sin NonTopologicalElement.
- commit() es atómico: comprueba lifecycle y revisión y publica el resultado bajo un único synchronized del modelo; updateMetadata() sincronizado e incrementa revisión.
- Lecturas sincronizadas; snapshots y colecciones devueltas como copias defensivas inmutables.
- Pruebas transaccionales completas: commit, rollback, rollback automático en excepción, estado original intacto, sin modificaciones parciales, rechazo transacciones obsoletas/cerradas, optimistic locking, colisión IDs, eliminación ID inexistente, validación técnica integrada + adicional/de dominio, updateMetadata() restringido a no topológicos, incremento revisión, transacción obsoleta tras modificación directa, reutilización ID tras eliminación rechazada, validadores técnicos integrados + adicionales/de dominio, reutilización cerrada, funcionalidades Fase 2/2.1.
- Pruebas de concurrencia real (8 tests): lectores concurrentes durante commits, 2 transacciones mismo revision commit simultáneo, altas concurrentes IDs únicos, lecturas simultáneas todos métodos, ningún lector ve estado vacío/parcial, transacciones concurrentes elementos distintos, validación fallida cierra transacción, reutilización de ID tras eliminación en la misma transacción rechazada.
- Pruebas de encapsulación (12 tests): snapshot/beginTransaction/allElements/elementsInLayer/visibleElements/preview devuelven copias independientes, elementos inmutables (data classes), commit no expone mapa interno, getOrNull no expone referencia mutable, transacción aislada de modificaciones externas.
- Pruebas de validación y excepciones (17 tests): validación técnica integrada obligatoria, validadores técnicos/dominio, semántica TransactionException/ElementNotFoundException/InvalidGeometryException, estados terminales transacción, reutilización transacciones cerradas rechazada, updateMetadata solo metadatos, rechazo entidades topológicas.

### Fase 7 — Editor 2D de viviendas (verificado en CI 49196597109)
- Modelo topológico en :geometry: `VertexElement` (vértices compartidos), `WallElement` (espesor, eje derivado validado, caras LEFT/RIGHT), `WallOpeningElement` (puerta/ventana/paso, offset desde el vértice inicial, ancho, alto, cara de referencia), `RoomElement` (paredes ordenadas, contorno derivado, área por cordelero en mm²).
- `PlanGeometry`: dirección, normal izquierda, esquinas de pared, span/centro de huecos, proyección sobre segmento, área y bounds de polígono, pertenencia a polígono.
- `FloorPlan`: creación atómica de paredes con reutilización de vértices por tolerancia, movimiento de vértices con actualización de ejes, huecos y contornos de habitaciones afectadas (contornos corregidos en F0), alta de huecos validada, creación de habitaciones por ciclo cerrado de paredes (admite recorrido invertido para paredes compartidas) y `validatePlan` como validador de dominio.
- Editor en :app: `Viewport` (mm↔px, zoom con foco, pan), `Snapping` (vértice > rejilla), `HitTester` (vértice > hueco > pared > habitación), `LoopFinder` (DFS determinista), `EditorSession` (modos SELECT/WALL/ROOM/DOOR/WINDOW, cadena de paredes, colocación y edición de huecos, edición de espesor, renombrado, borrado de huecos/habitaciones, ajuste de vista) y `EditorScreen` Compose que dibuja rejilla, habitaciones, paredes con espesor, huecos, vértices, cotas de longitud y superficies.
- Pruebas nuevas: FloorPlanTest (15 en :geometry), ViewportTest (10), SnappingTest (7), HitTesterTest (7), LoopFinderTest (6) y EditorSessionTest (10) en :app con JUnit4.
- Totales: 125 pruebas en :geometry y 40 en :app.
- Verificado en CI 49196597109: :geometry:test (125), :app:testDebugUnitTest (40), :app:lintDebug y :app:assembleDebug correctos; artefacto "LaserPlan-debug" (ID 16710138530, 12.648.317 bytes).

## Verificado
- Los dos archivos XML parsean correctamente.
- El SHA-256 del Wrapper JAR coincide con el valor de referencia.
- El Wrapper apunta a Gradle 9.6.0.
- El workflow referencia el paquete Android 37.0 instalado localmente.
- Revisión manual del workflow y comprobación de espacios completadas.
- Workflow validado con actionlint 1.7.12, sin errores y código de salida 0.
- Tras añadir la normalización del SDK Android 37.0, actionlint volvió a finalizar con código 0.
- git diff --check del cambio actual finalizó con código 0.
- SHA-256 del archivo actionlint descargado verificado.
- La dependencia app -> geometry está declarada.
- AGP 9.4.1 requiere Gradle 9.6.0 como mínimo.
- Kotlin 2.5.0 es compatible con AGP 9.4.1 y Gradle 9.6.0.
- Primer commit local verificado: 1283c95.
- API 37.2, dependencias y código actual están publicados y sincronizados en `origin/main` (`837e247`).
- La ejecución CI 49108064149 fue satisfactoria.
- El APK "LaserPlan-debug" se publicó como artefacto de CI.
- El usuario confirmó la instalación y apertura del APK.
- CI 49196597109 (Fase 7) generó y publicó el APK "LaserPlan-debug" (ID 16710138530) tras incluir :geometry:test. F0 y las fases posteriores tienen ejecución CI oficial registrada en este documento.

## Historial de incidencias y correcciones
- Primera ejecución CI del proyecto nuevo: fallo en :app:checkDebugAarMetadata (run 49105244216).
- Evidencia: seis dependencias Compose 1.13.1 requieren compileSdk API 37.1 o superior; CI compilaba con API 37.0.
- Corrección aplicada: compileSdk API 37.2 y workflow actualizado.
- Ejecución CI 49108064149: satisfactoria; APK "LaserPlan-debug" publicado como artefacto; usuario confirmó instalación y apertura.
- Fase 6.1 corregida definitivamente tras auditoría completa: concurrencia corregida (lecturas sincronizadas, snapshots inmutables), optimistic locking atómico, validación técnica integrada, rollback automático en fallo (markFailed cierra transacción), protección topológica por interfaz, reutilización de ID rechazada.
- Bug crítico corregido: validateAll() no llamaba a markFailed() → transacción no se cerraba tras fallo validación.
- Bug crítico corregido en TransactionCandidate.commit(): preview() se llamaba tras establecer committed=true, pero preview() llama a checkState() que rechaza cuando committed==true. Se reordenó para llamar preview() ANTES de committed=true. Todas las garantías de atomicidad y lifecycle se conservan.
- Añadidas 37 nuevas pruebas: 8 concurrencia real con hilos, 12 encapsulación/copias defensivas, 17 validación/excepciones.
- Verificado en CI 49185841332: :geometry:test (110 pruebas, 0 fallos), testDebugUnitTest (sin fuentes), lintDebug y assembleDebug correctos; APK "LaserPlan-debug" publicado (12.546.531 bytes).
- Siete pruebas de Fase 6.1 corregidas en local, alineadas al contrato real de las transacciones:
  - conservacionTodasLasFuncionalidadesValidasFase2: los contadores de visibilidad no consideraban que PointElement y SegmentElement son visibles por defecto (4 visibles; 5 tras habilitar hiddenId).
  - reutilizacionDeIdExistenteEnTransaccionEsModificacion (antes colisionDeIdentificadoresNuevos): reutilizar el ID existente en un cambio de transacción se trata como modificación del elemento existente (misma identidad), no como adición duplicada; la transacción valida y commitea y el modelo refleja el nuevo estado.
  - excepcionDuranteValidacionEstadoOriginalIntactoYTransaccionCerrada, falloDeValidacionCommitYRollbackPosterioresRechazados, todasLasOperacionesSobreTransaccionesCerradasRechazadas (parte tx3), validadorDeDominioQueFallaCierraTransaccion y transaccionCerradaPorFalloValidacionNoReutilizable: llamaban validateAll dos veces en la misma transacción; el contrato exige una sola validación, así que se movió el validador fallido a la primera (única) llamada, de modo que el fallo cierra la transacción (markFailed) y commit/rollback posteriores se rechazan.
- Implementación ajustada: validateAll() ahora lanza TransactionException (no IllegalArgumentException) cuando la transacción ya fue validada, conforme a su contrato documentado.
- Fallo CI 49180986898: único test fallido `ConcurrencyTest.transaccionesConcurrentesDesdeSnapshotDiferente` con TransactionException en `commit()`. Diagnóstico: (a) `commit()` liberaba el bloqueo entre la comprobación de revisión y la publicación en `applyCommittedTransaction(result)`, dejando una ventana en la que dos transacciones de la misma revisión podían superar la validación y publicarse ambas (lost update); (b) el test creaba los snapshots dentro de los hilos, de modo que la revisión base era arbitraria y un rechazo legítimo por obsolescencia se propagaba como error inesperado.
- Corrección aplicada: `TransactionCandidate.commit()` y `GeometryModel.applyCommittedTransaction()` fusionados en una única operación atómica bajo `synchronized(model)` que valida lifecycle, comprueba la revisión base, publica el resultado y solo entonces marca la transacción como confirmada. Eliminada la publicación manual del mapa (firma antigua `applyCommittedTransaction(Map)` suprimida); `validateCommitLocked()` y `markCommitted()` son internos.
- Test rediseñado con sincronización determinista: snapshots creados en el hilo principal antes de lanzar los hilos y arranque simultáneo con CountDownLatch. Verifica exactamente 1 commit y 1 rechazo por obsolescencia (comportamiento esperado), que la transacción perdedora no publica cambios y que la revisión avanza exactamente +1. Número total de pruebas sin cambios: 110 (49 GeometryModelTest + 8 ConcurrencyTest + 12 EncapsulationTest + 17 ValidationTest + 10 Point2DTest + 8 SegmentTest + 6 BoundingBoxTest); el commit 8ebf83f eliminó un test duplicado, por lo que la cifra anterior de 111 estaba desactualizada.
- Verificado en CI 49185841332 (commit bf3c6f1): la corrección de atomicidad y el test determinista de obsolescencia superan la suite completa. Fase 6.1.1 verificada.

## Pendiente
- **F6.5 parcial y F6.6–F6.12 (D2 aprobada, congelar y absorber):** se detienen
  nuevas funcionalidades del modelo heredado; **F6.5.1.1 completada y cerrada**
  (`main` documental `cec2521`, implementación `bc46f4d`, CI oficial
  `50859480057`, APK `LaserPlan-debug` ID `17463114597`, validación física
  confirmada); **F6.5.1.2 completada y cerrada** (`main` implementación `b7d7526`,
  documental `69ee2bf`, CI oficial `50915316938`, APK `LaserPlan-debug` ID
  `17488655167`, validación física confirmada con constancia 2026-12-22);
  **F6.5 parcialmente completada** (resto no implementado/congelado en el
  legado, sin reabrir fases cerradas). **F6.6–F6.9 se absorben en BIM-5** y
  **F6.10–F6.12 en BIM-7** con dependencias granulares, sin implementación ni
  cambios de código/Gradle por esta aprobación; el editor heredado no debe mantenerse hasta paridad BIM-2 y solo se conserva
  por necesidad técnica u operativa demostrable. F6.0, F6.1, F6.2, F6.3, F6.4,
  F6.5.1.1 y F6.5.1.2 están completadas y cerradas; F3, F4 y F5.2.3 no están
  pendientes y no se reabren.
- **Arquitectura BIM v1.12:** `docs/BIM_ARCHITECTURE_V1.md` registra decisiones
  arquitectónicas aprobadas y propuestas pendientes, sin implementación.
  **Aprobadas:** D1 (modelo BIM espacial 3D único; vistas 2D/3D editables sobre
  el mismo modelo; geometría independiente de Android, mm internos, topología
  compartida), **D2 (congelar y absorber: detener nuevas funcionalidades del
  legado; F6.6–F6.9→BIM-5 y F6.10–F6.12→BIM-7 con dependencias granulares;
  F6.5 parcialmente completada; editor heredado opcional, sin puerta de paridad BIM-2)**,
  **D3 (formato BIM nativo propio desde cero, sin migración ni compatibilidad
  legacy; identificación de formato/versión; persistencia offline con guardado
  atómico, recuperación, backups e integridad; objetos paramétricos, parámetros,
  relaciones y versiones persistentes; geometría derivada reconstruible; futura
  importación legacy independiente; detalles técnicos concretos propuestos y no
  aprobados)**, **D4 (posición vertical de huecos: `sillHeightMm` relativo a
  `zBase` incluyendo `baseOffsetMm`; puertas y pasos `Defined(0)`; ventanas con
  alféizar explícito; datos antiguos sin valor `UNSET`; validación de límites y
  compatibilidad por el núcleo BIM, que según el tipo de modificación rechaza la
  operación o emite un diagnóstico; conservación de posición relativa y
  revalidación al cambiar el muro; sin modificaciones geométricas silenciosas;
  detalles de implementación propuestos y no aprobados; D4 publicada en
  `f4a5063`, no pendiente)**, **D5 (extensión vertical de espacios: `LevelHeight`
  derivada, `Unconnected(heightMm)` opcional, independencia vertical entre
  muros y espacios, diagnósticos no bloqueantes y ausencia de ajustes
  geométricos automáticos; detalles técnicos propuestos y no aprobados)**,
  **D6 (separación entre elementos BIM y primitivas gráficas 2D: persistencia
  diferenciada, edición 2D, sin sólidos 3D, sin modificar topología y sin
  conversión automática a elementos BIM; detalles técnicos propuestos y no
  aprobados)**, **D7 (componentes declarativos, seguros y transaccionales por el
  núcleo BIM; capacidades cerradas v1 `HOST_ATTACH`/`HOST_OPENING`; sin
  duplicidad de elementos nativos; evaluador acotado; límites 4/32/128
  propuestos pendientes de validación)**, **D10 (sesión única y vistas
  desacopladas: alternativa 1; modelo central único; ambas vistas editables;
  edición bidireccional; comandos comunes; estados desacoplados sin duplicar el
  modelo; coherencia transaccional con `ChangeSet`, Undo/Redo, previsualizaciones
  y derivaciones por revisión; migración gradual BIM-2 2D/BIM-4 3D sin
  reescritura completa; detalles técnicos propuestos y no aprobados)**, D8
  (Filament tras `SpatialRenderer`; SceneView no aprobado), D9
  (`:app`/`:geometry`; justificar módulos/dependencias nuevas) y **D11
  (aprobada expresamente por el usuario el 22/12/2026 en su alcance
  arquitectónico: alternativa 1 de geometría constructiva propia en Kotlin/JVM y
  JTS 2D encapsulado; muros verticales, huecos, espacios, losas, pilares,
  cubiertas y escaleras paramétricas; componentes declarativos D7; gradual
  BIM-3/BIM-5/BIM-6; encuentros 3D con bandas Z y perfiles 2D activos validados
  en BIM-0; sólidos cerrados/válidos con volumen finito positivo, identidad por
  IDs BIM y fallback no válido para mediciones/cálculos; límites geométricos
  precisos; sin `SolidKernel` abstracto, OCCT/Manifold/nativas, B-rep general,
  booleanas 3D generales, malla libre ni IFC; contratos y detalles técnicos no
  definidos pendientes de validación y desarrollo por fases)**. **Decisiones
  pendientes:** no hay decisiones D1–D11 pendientes de aprobación; los contratos
  y detalles técnicos no definidos de D3/D4/D5/D6/D10/D11 siguen pendientes de
  validación y desarrollo por fases. La aprobación de D11 no autoriza por sí
  misma cambios de código,
  dependencias, Gradle, módulos, workflows, tags ni releases; la integración de
  Filament y cualquier dependencia/módulo nuevo requiere justificación y
  verificación previas.
  **Detalles técnicos propuestos no aprobados en D3:** nombre/identificador
  interno del formato, esquema, serialización, algoritmo de integridad y
  estrategia concreta de escritura/backups/recuperación. **Detalles de
  implementación propuestos no aprobados en D4:** representación/DTO/
  serialización, identificadores y mensajes exactos de diagnóstico, UI guiada,
  tolerancia literal, criterio concreto de rechazo o diagnóstico según la
  modificación, tratamiento/representación 3D de huecos antiguos `UNSET`,
  listados/exportación, mapeo de `HostOpeningRequest` y pruebas. **Detalles
  técnicos propuestos no aprobados en D5:** representación/DTO/serialización,
  plano base y fórmulas derivadas, identificadores/mensajes/tolerancia de
  diagnóstico, invalidez dura, volumen/superficies y convenciones, futura
  referencia a forjado/cubierta, UI/listados y pruebas. **Detalles técnicos
  propuestos no aprobados en D6:** tipo/campos/DTO/serialización de la
  persistencia diferenciada (p. ej. `DraftingItem` propuesto), conjunto exacto
  de primitivas, estilos/capas, render/selección/leyenda/listados/exportación,
  mapeo de la futura importación legacy independiente y pruebas. **Detalles
  técnicos propuestos no aprobados en D10:** APIs/clases, `ChangeSet`/historial,
  cola/concurrencia, caché/derivación, estados de vista, migración incremental
  del legado y pruebas. **D11 (aprobada en su alcance arquitectónico el
  22/12/2026; no pendiente de aprobación):** alternativa 1 (geometría
  constructiva propia Kotlin/JVM + JTS 2D encapsulado; `Double`, mm y
  tolerancias centralizadas; sin `SolidKernel` abstracto,
  OCCT/Manifold/nativas, B-rep general, booleanas 3D generales, malla libre ni
  IFC), alcance arquitectónico y gradual BIM-3/BIM-5/BIM-6, encuentros 3D con
  bandas Z/perfiles 2D activos validados en BIM-0, validez geométrica/IDs
  BIM/fallback no válido para mediciones o cálculos, y límites precisos de
  espacios/losas/cubiertas/escaleras (detalle en las secciones «Precisión
  documental D11» —registro histórico— y «Registro de aprobación de D11», y en
  `docs/BIM_ARCHITECTURE_V1.md` §8.11); sus contratos y detalles técnicos no
  definidos siguen pendientes de validación y desarrollo por fases, y la
  aprobación no autoriza por sí misma implementación, código, dependencias ni
  cambios de Gradle. **D12 (no es decisión
  arquitectónica; resuelta documentalmente en v1.1, no se reabre):** cierre
  documental de F6.5.1.2 y correcciones de estado; la deuda KDoc heredada
  (`PlanDocumentDto` «esquema 4»/`PlanCodec.encode` «esquema v3») es una tarea
  técnica independiente no bloqueante para BIM; KDoc obligatorio en el nuevo
  código Kotlin BIM (ver §1.2 de BIM y sección «Norma de ingeniería KDoc y
  estado D12»). D4, D5, D6, D10 y D11 no están
  pendientes de aprobación: están publicadas/aprobadas; solo quedan pendientes
  sus contratos y detalles técnicos de implementación y validación/desarrollo
  por fases.
  **Principio de BIM de objetos paramétricos:** futuras entidades constructivas
  mediante parámetros, restricciones y reglas declarativas; núcleo BIM
  controla/valida; los objetos no modifican directamente la topología.
- **Precisión documental D7 (sin cambiar las decisiones aprobadas):** los muros
  (`Wall`) y huecos (`Opening`) son elementos BIM nativos con contrato fijo y
  fuente única de sus campos canónicos; los componentes paramétricos y sus
  piezas derivadas (p. ej. marcos, hojas y herrajes) son entidades/geometría
  derivada que no duplican entidades ni geometría del `Wall` o del `Opening` y
  consumen anfitrión/`Opening` en solo lectura. En v1 las únicas capacidades
  cerradas son `HOST_ATTACH` y `HOST_OPENING` (solo en la definición raíz;
  piezas puras); cualquier ampliación exige nueva aprobación explícita. El
  evaluador declarativo debe limitar y validar complejidad, profundidad del DAG,
  operaciones, valores numéricos (finitos, rango, unidades) y recursos
  (pasos/tiempo/memoria, piezas/slots, salida), rechazando de forma determinista
  y *fail-closed* con diagnóstico, sin evaluación descontrolada ni efectos
  laterales. Profundidad 4, 32 slots por definición y 128 piezas derivadas por
  instancia son límites propuestos configurables pendientes de validación
  (BIM-0/BIM-6), no decisiones definitivas. Se conservan la composición DAG, el
  control transaccional del núcleo BIM, la seguridad offline y el versionado;
  sin implementación.
- **Especificación gráfica arquitectónica 2D:**
  `docs/ARCHITECTURAL_GRAPHICS_SPEC.md` contiene el diseño técnico de
  F6.5.1.1 (Etapa A, §8, T1–T7) y el de F6.5.1.2 (§9), ambos cerrados y
  validados físicamente. Preferencias de usuario, SNAP configurable, línea de
  ubicación de paredes y resto de fases quedan fuera de F6.5.1.1/F6.5.1.2.
- **F5.4:** aplazada hasta completar la aplicación (caché por revisión,
  culling general, sin allocaciones y lupa). No se reabren fases cerradas
  F0–F5.2.3. Las tareas descartadas (háptica, RTL, idiomas adicionales y
  tareas de orientación) no son pendientes ni se reintroducen; TalkBack no es
  requisito de aceptación.
- **Primera Release:** firma definitiva (keystore fuera de CI), revalidación
  R8/JTS, revisión legal final de licencias/avisos EDL-1.0/EPL-2.0,
  actualización de versión, APK Release firmado y validación física en
  dispositivo real; requiere autorización expresa. Esta actualización no
  autoriza preparar ni publicar una Release.
- **Seguimientos no bloqueantes:** los registrados históricamente en las
  secciones F3/F4/F5/F6 (p. ej. pruebas UI Compose instrumentadas y precisión
  de offsets en `canonicalAnchorKey`) permanecen como notas de seguimiento sin
  reabrir fases cerradas.
- **Evidencia histórica resuelta:** RAW_UNION, F1/F2, F3, F4, F5.0–F5.2.3,
  F6.0, F6.1, F6.2, F6.3, F6.4, F6.5.1.1 y F6.5.1.2 están
  integrados/publicados/verificados y validados físicamente según corresponda;
  la especificación gráfica arquitectónica 2D conserva las decisiones
  arquitectónicas aprobadas D-B1/D-L1/D-H1/D-H2/D-E1/D-V1, el diseño técnico
  F6.5.1.1 T1–T7 en §8 (Etapa A) y F6.5.1.2 en §9. **F6.5.1.1 está cerrada**
  (`main` documental `cec2521`, implementación `bc46f4d`, CI oficial
  `50859480057`, validación física confirmada). **F6.5.1.2 está cerrada**
  (`main` implementación `b7d7526`, documental `69ee2bf`, CI oficial
  `50915316938`, APK Debug verificado por metadatos, validación física
  confirmada con constancia 2026-12-22). **F6.5 parcialmente completada** (no
  cerrada; resto congelado por D2). Las evidencias CI/APK se conservan en las
  secciones fechadas y en `## Evidencia CI`.

## Evidencia CI
- Ejecución inicial: 49105244216.
- Resultado: failure.
- Causa confirmada: seis dependencias Compose 1.13.1 requieren compileSdk API 37.1 o superior.
- Ejecución 49108064149: satisfactoria tras corrección a API 37.2.
- Artefacto: APK "LaserPlan-debug" publicado; usuario confirmó instalación y apertura.
- CI 49185841332: :geometry:test supera las 110 pruebas (Point2D 10, Segment 8, BoundingBox 6, GeometryModel 49, ConcurrencyTest 8, EncapsulationTest 12, ValidationTest 17); lintDebug y assembleDebug correctos.
- Ejecución 49180986898: failure; único fallo `ConcurrencyTest.transaccionesConcurrentesDesdeSnapshotDiferente` (TransactionException en commit).
- Ejecución 49185841332 (commit bf3c6f1): satisfactoria; 110 pruebas superadas, lintDebug y assembleDebug correctos; artefacto "LaserPlan-debug" publicado (ID 16705094755, 12.546.531 bytes).
- Ejecución 49193228264 (commit cf439b0, Fase 7): failure en :geometry:compileKotlin. Causa: `compareBy<VertexElement>` con dos lambdas finales en FloorPlan.kt:33-35; patrón repetido en Snapping.kt e HitTester.kt. Corregido y publicado en 890ae74; el APK no se generó.
- Ejecución 49193664409 (commit 890ae74): failure en :geometry:compileTestKotlin. Causa confirmada: FloorPlanTest.kt:303 `assertEquals(Point2D(...), center, 1e-9)` usa la sobrecarga de tolerancia, que exige Double. Corrección local preparada (assertEquals sin tolerancia), sin commit ni push; el APK no se generó.
- Ejecución 49194214618 (commit 99220d0): failure en :geometry:test. `125 tests completed, 1 failed`: createWallAtSnappingTolerancia (FloorPlanTest.kt:100) comparaba el total de vértices esperando que no se creara ninguno, pero el extremo final de la segunda pared es un vértice nuevo legítimo. Corrección: comparar identidad del vértice compartido y recuentos exactos (3 y 5). Aplicada en local y publicada.
- Ejecución 49195768416 (commit 14b3b8a): :geometry compila y sus 125 pruebas pasan; falla :app:compileDebugKotlin. Causas: `onSizeChanged` con dos parámetros (la API entrega IntSize), `StrokeCap` en paquete incorrecto, `wallChainStart` sin smart cast, referencias `::FloorPlan.validatePlan` inválidas y `fold<BoundingBox?>` con parámetro de tipo mal aplicado. Correcciones aplicadas en el árbol de trabajo (publicadas en el siguiente commit).
- Ejecución 49196208882 (commit f59f5d7): :app compila; `40 tests completed, 5 failed`: cuatro pruebas de HitTester (commits de prueba sin validateAll, hueco medido a 200 mm con tolerancia 50, punto de habitación dentro del espesor de pared) y ViewportTest (esperaba sy=250 cuando la fórmula da 150). Correcciones de test aplicadas en el árbol de trabajo (publicadas en el siguiente commit).
- Ejecución 49196597109 (commit 502978e): satisfactoria. :geometry:test (125) y :app:testDebugUnitTest (40) correctos; lintDebug y assembleDebug correctos; artefacto "LaserPlan-debug" publicado (ID 16710138530, 12.648.317 bytes). Fase 7 verificada.
- CI 49299871956 (commit `5bc6721`, F0): satisfactoria; `:geometry:test`, `testDebugUnitTest`, `lintDebug` y `assembleDebug` correctos; artefacto "LaserPlan-debug" publicado (ID 16760021565, 12.686.020 bytes) y descargado para comprobación.
- CI 49372566366 (commit `46d06ed`, F1): satisfactoria; `:geometry:test` (183), `testDebugUnitTest` (71), `lintDebug` y `assembleDebug` correctos; artefacto "LaserPlan-debug" publicado (ID 16800223280, 12.770.121 bytes) y descargado para comprobación.
- **CI oficial vigente (2026-12-21, `main`, F6.5.1.2):** commit `b7d75260e0bb8586e6f5c51a72dd5587cfdad497`, run `50915316938`, `success`, job `157170151331` ("Build, tests and APK"): `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y `:app:assembleDebug` y subida de artefacto en `success`; artefacto `LaserPlan-debug` ID `17488655167`, 14.250.281 bytes, digest `sha256:4ec4624b2905b970e01e5dd5ce13860154c75f681b3ba84152374acae842b66a`, creado 2026-12-21T22:37:49Z, expiración 2027-01-04T22:37:48Z (metadatos verificados por API; APK no descargado/descomprimido en la actualización documental v1.1). Commit documental `69ee2bf`: run `50916402529` `success`, job `157173823130`, artefacto ID `17488316178`. Commits documentales BIM v1 `6d7014c`, v1.1 `7d8efdf`, v1.2 `c64a9a6`, v1.3 `96e81f4`, v1.4 `9a54034`, v1.5 `b341dcf`, v1.6 `d2da3d9`, v1.7 `1354674`, corrección documental v1.7 `2297856`, corrección documental v1.8 (D4) `f4a5063`, corrección documental v1.8 `338e92e`, BIM v1.9 (D5) `4ce3aae`, BIM v1.10 (D6) `dfe0d28`, ejemplos D6 `d14bb42` y precisión D7 `508bc3c` publicados con `[skip ci]`: `total_count = 0` de workflows y sin APK verificado para sus SHA. Las revisiones v1.6/v1.7 mantienen la arquitectura BIM como documentación sin implementación; las correcciones documentales de v1.7, v1.8 (D4, `f4a5063`/`338e92e`), v1.9 (D5 `4ce3aae`), v1.10 (D6 `dfe0d28`), ejemplos D6 `d14bb42`, precisión D7 `508bc3c` y esta corrección documental de v1.11 (D10) también usan `[skip ci]`, sin workflow ni APK para sus commits. **Validación física del usuario confirmada (constancia 2026-12-22); F6.5.1.2 cerrada.**
- **CI oficial histórica (2026-12-21, `main`, F6.5.1.1):** commit `bc46f4ddca1ccc664cbf8cffe0941d816b510899` (documental `cec2521`), run `50859480057`, `success`, job `156977188611` ("Build, tests and APK", 6m22s): `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y `:app:assembleDebug` (`BUILD SUCCESSFUL in 5m 29s`); artefacto `LaserPlan-debug` ID `17463114597`, ZIP 14.235.736 bytes, SHA-256 `0480a00a177e9a211050e87f11206d3ed76d3314f2216d22016e34c18aaf652e`, expiración 2027-01-04T17:41:53Z; APK descargado 14.978.893 bytes, SHA-256 `2b144e281fc4e8d286b9ccbf29f6ebc4beb6e4e8ef956d77d6edf8b7f67a56b3`, firma Android Debug v2 (certificado SHA-256 `85eef5d031f5a269bcc8a6f3ff8d8d5196bed4c710ef19201d67d9e125035b50`), 4 assets `assets/third_party/`. **Validación física del usuario confirmada; F6.5.1.1 cerrada.**
- **CI oficial histórica (2026-12-20, `main`):** commit `837e2470487fb304c014456cd284545fa37cedf6`, run `50556242401`, `success`, job `155996178757` ("Build, tests and APK"): `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug` y `:app:assembleDebug`; artefacto `LaserPlan-debug` ID `17337168252`, ZIP 13.954.446 bytes, SHA-256 `c384e0eb87097a52f72c42aa16b1aae0563dbc875728a60d095cea06a3b59cf2`, expiración 2027-01-03. F6.1 y F6.2 tienen validación física confirmada por el usuario; esta evidencia CI no es validación física.


## BIM-0 — contratos geométricos y aceptación (2026-12-22)

- **Estado:** definición documental en curso; BIM-0 no está cerrada y no hay
  implementación de estos contratos.
- **Decisiones aprobadas:** procedencia compartida por conjunto exacto de
  wallId contribuyentes; tolerancias determinadas experimentalmente mediante
  corpus reproducible, separadas por finalidad y magnitud.
- **Especificación:** docs/BIM_0_GEOMETRY_CONTRACTS.md contiene G0.1–G0.6,
  matriz de aceptación, pruebas metamórficas, estados de validez y puerta de
  cierre. docs/BIM_ARCHITECTURE_V1.md §4.4, §6.2 y §8.11.1 enlaza el contrato.
- **G0.1/G0.5 — diseño documental del corpus ampliado:** docs/BIM_0_GEOMETRY_CONTRACTS.md
  §2.4 y §6 definen estructura de fixtures, cobertura de fronteras para todas
  las cifras aprobadas (DOM-01–DOM-13), métricas, oráculos independientes,
  campañas C0–C5, clasificación de fallos y matriz de aceptación. Es diseño:
  el corpus completo aún no se ha materializado ni ejecutado y no hay resultados
  experimentales ni tolerancias calibradas. La rama aislada
  bim-0/corpus-harness contiene fixtures y pruebas parciales, sin motor BIM.
- **Dominio numérico de producto v1 — alcance y cifras aprobados
  (2026-12-22):** edificación residencial y comercial, incluidos edificios de
  varias plantas; infraestructura territorial y GIS excluidos de v1. Se
  aprueban los límites de docs/BIM_0_GEOMETRY_CONTRACTS.md §2.6: extensión
  horizontal de hasta 2.000.000 mm por eje; coordenadas X/Y del marco local
  entre -2.000.000 y +2.000.000 mm; elevación Z entre -100.000 y +500.000 mm;
  extensión vertical total de hasta 600.000 mm; dimensión lineal positiva desde
  1 mm; rasgo geométrico objetivo de 1 mm en operaciones/categorías que
  declaren soporte; entrada manual habitual de 1 mm con valor explícito de
  0,1 mm; e importación/BLE conservando valor y resolución de origen. La
  aprobación no demuestra conformidad geométrica ni fija tolerancias; estas
  siguen pendientes de calibración experimental. Detalle en §2.6.
- **Pendiente:** materializar/versionar y ejecutar el corpus definido en
  §2.4/§6 de docs/BIM_0_GEOMETRY_CONTRACTS.md; validar conformidad con los
  límites aprobados; calibrar tolerancias por finalidad; decidir el modelo de
  precisión JTS y la estrategia de coordenadas locales; cerrar semántica de
  diagnósticos, presupuestos de rendimiento y viabilidad de integración
  Filament/persistencia.
- **No realizado:** no se modificó código, Gradle, dependencias, módulos,
  configuración ni workflows; no se ejecutaron pruebas ni compilaciones. La
  matriz documental no equivale a resultados de pruebas.


## BIM-0 — ratificación de decisiones G0.1–G0.6 (2026-12-22)

- **Confirmación expresa del usuario:** se registra la matriz de aprobación
  revisada en `docs/BIM_0_GEOMETRY_CONTRACTS.md`.
- **G0.6 aprobado:** separación transversal entre modelo BIM, motor geométrico
  Kotlin/JVM, persistencia offline y adaptador Filament tras `SpatialRenderer`.
  No autoriza integrar dependencias ni implementar el adaptador.
- **G0.3 ratificado:** cada región conserva exactamente sus `wallId`
  contribuyentes y la partición física se representa una sola vez. Se aprueba
  la distinción conceptual entre contribución interior, delimitación y frontera
  compartida; la representación e identidad de regiones siguen pendientes.
- **G0.1 aprobado parcialmente:** principios de unidades, cálculo `Double`,
  valores finitos, ausencia de redondeo geométrico silencioso, conectividad
  explícita y tolerancias separadas. Precisión JTS, rejillas, marcos locales y
  persistencia del valor de origen siguen pendientes.
- **G0.4 aprobado parcialmente:** validez por derivación/revisión, requisitos
  dependientes del comando, fallback solo diagnóstico y ausencia de
  modificaciones silenciosas. Taxonomía, transiciones, diagnósticos y matriz
  comando × derivaciones siguen pendientes.
- **G0.5 aprobado parcialmente:** niveles de madurez y trazabilidad de la
  evidencia del corpus. Umbrales, tolerancias, oráculos y aceptación final
  requieren validación experimental.
- **G0.2 aprobado solo como dirección arquitectónica:** conectividad explícita,
  bandas Z y perfiles 2D JTS para muros/huecos. La secuencia algorítmica
  completa, reglas de límites, continuidad e interfaces siguen pendientes.
- **Invariantes transversales aprobados:** determinismo geométrico-semántico,
  revisión/atomicidad sin exigir regeneración global en cada comando,
  separación entre semántica BIM y geometría física, e identificación de
  derivaciones por revisión/configuración.
- **Alcance autorizado:** registrar estas decisiones y continuar el diseño
  técnico/documental de BIM-0. No se autoriza código de producción, cambios de
  Gradle/dependencias/workflows, ni operaciones Git de código. No se declara
  BIM-0 cerrada ni se inicia implementación geométrica.


## BIM-0 — diseño técnico integrado (2026-12-22)

- **Documento:** `docs/BIM_0_TECHNICAL_DESIGN.md`, propuesta técnica integrada
  vinculada desde `docs/BIM_ARCHITECTURE_V1.md` §8.11.1.
- **Contenido:** modelo conceptual de derivación por revisión; auditoría de
  reutilización del código legado; estrategia experimental G0.1; pipeline
  conceptual G0.2; regiones y procedencia G0.3; validez y ciclo transaccional
  G0.4; corpus/oráculos G0.5; fronteras G0.6; secuencia y puertas de salida.
- **Hallazgos de diseño:** el código actual ofrece snapshots, transacciones
  candidatas, control optimista y JTS encapsulado, pero sus clases y tolerancias
  pertenecen al editor legado y no se trasladan automáticamente al núcleo BIM.
  En particular, la tolerancia heredada de identidad de vértice de 1 mm no es
  una tolerancia BIM universal.
- **Pendiente de aprobación:** precisión/rejillas y conservación del valor de
  origen; reglas exactas de bandas, caras y huecos en encuentros; identidad de
  regiones/fronteras; taxonomía de diagnósticos y matriz comando × derivaciones;
  oráculos y umbrales experimentales.
- **Estado:** diseño documental; no hay implementación BIM geométrica ni
  conformidad demostrada. No se modificaron código, Gradle, dependencias,
  módulos ni workflows. No se inicia BIM-1/BIM-3 ni se integra Filament.

 
## BIM-1 — estado de cierre y evidencia (2026-12-23)

- BIM-1 está en la PR #4 (`bim/1-spatial-document-core`); no marcar cerrada hasta merge y CI post-merge satisfactorio.
- El núcleo incluye documento espacial JVM, entidades/topología compartida, validación, comandos transaccionales, ChangeSet, Undo/Redo, proyección 2D derivada y formato nativo `laserplan-bim` v1 con digest SHA-256.
- Persistencia: `model.bim` + `model.bim.bak`; temporal en mismo directorio, force de bytes y reemplazo obligatorio `ATOMIC_MOVE + REPLACE_EXISTING`, sin borrar previamente el destino. Un fallo de atomic move debe preservar el archivo previo. Recuperación desde backup no modifica silenciosamente los archivos.
- Diseño técnico detallado: `docs/BIM_1_TECHNICAL_DESIGN.md`.
- BIM-1 no incluye UI/sesión Android (BIM-2), kernel constructivo 3D (BIM-3) ni renderer 3D (BIM-4).
- Criterio de cierre: revisión del diff y corpus/oráculos, pruebas JVM de geometría y app, lint, assembleDebug y artefactos; CI verde sobre el HEAD final de PR #4, merge y verificación post-merge. El run #148 verde sobre `9573313c` es evidencia histórica de ese SHA, no valida commits posteriores.


### Evidencia CI BIM-1 — workflow #150 (2026-12-23)

- Run: `51218943915`, conclusión `success`, commit probado
  `93b250b74584dc1a15dff594444d8b446ab316e9`.
- El job ejecutó `:geometry:test`, `:app:testDebugUnitTest`,
  `:app:lintDebug` y `:app:assembleDebug`; Gradle informa
  `BUILD SUCCESSFUL`. Los pasos de publicación de informes y APK también
  terminaron correctamente.
- Informe JUnit adjunto: 58 suites / 531 pruebas de geometría, 0 fallos,
  0 errores y 0 omitidas. Incluye 5 pruebas de `BimNativeFileStoreTest`,
  4 de `BimNativeCodecTest` y 4 de conformidad del corpus BIM-0 en BIM-1.
- APK Debug: artefacto `LaserPlan-debug`, ID `17614408787`, 14.346.875 bytes.
  Informe geometry: artefacto `17616235207`, 205.587 bytes.
- Los commits documentales posteriores al SHA probado no cambian código.
  Aun así, el cierre requiere una ejecución verde asociada al HEAD definitivo
  de la PR, seguida de merge y CI post-merge.


## Cierre BIM-1 — 2026-12-23

- **PR #4** (`bim/1-spatial-document-core`) fusionada mediante squash en
  `main`: `027aba4e837cd8eecd47aa1ed953c913bc0d604a`.
- **CI #152 / run `51307199066`: SUCCESS** sobre el HEAD final de la PR,
  `d0e83d36ca3b1e0c8a64de6cc43760e0e56f6648`. Pasaron tests, lint,
  compilación y publicación de artefactos. El ZIP JUnit contiene 58 suites /
  531 pruebas, 0 fallos, 0 errores y 0 omitidas.
- Artefactos: informes ID `17651299985`; APK `LaserPlan-debug` ID
  `17651783438` (14.346.876 bytes; SHA-256 del ZIP
  `66646df5dde2bdaae8b943645588d2c2267ae1d0ceed75869195dfbf7cbe4157`).
- GitHub confirma PR cerrada/fusionada y `main` en el squash commit indicado.
  No se encontró una ejecución `push` post-merge; por tanto, la evidencia
  CI se atribuye al HEAD exacto de la PR, no a una ejecución posterior.
- Alcance completado: documento espacial JVM, entidades/topología compartida,
  validación, comandos transaccionales, ChangeSet, Undo/Redo, proyección 2D
  derivada y formato nativo `laserplan-bim` v1 con digest SHA-256 y
  persistencia atómica con backup/recuperación.
- Límites: no integra todavía sesión/editor Android (BIM-2), kernel
  constructivo 3D productivo (BIM-3), renderer (BIM-4), ni aceptación
  física en dispositivo. No declarar la aplicación BIM completa.
- Próximo paso: BIM-2 requiere planificación y autorización independientes.


## Corrección de usabilidad móvil BIM-2.1 — 2026-12-23

- **Estado:** corrección implementada en la rama `fix/mobile-bim-toolbar`, PR #7 abierta; no fusionada en `main`.
- **Causa raíz:** la pantalla agrupaba Muro, Deshacer, Rehacer, Guardar, Snap, Orto, Rejilla, Polar, ángulo y Ajustar en una única `Row` con desplazamiento horizontal. En móviles estrechos, las herramientas de precisión quedaban fuera del área inicialmente visible.
- **Corrección:** se elimina el desplazamiento horizontal como mecanismo para descubrir herramientas. Acciones principales y herramientas de precisión se distribuyen en filas visibles; Snap, Orto, Rejilla y Polar muestran su selección mediante `FilterChip`; el paso angular queda accesible junto a Polar. Los controles principales tienen altura mínima de 48 dp. El panel de propiedades distribuye Longitud y Espesor en una fila y Altura Z en otra para evitar comprimir tres campos en pantallas estrechas.
- **Pruebas añadidas:** prueba Compose con ancho de referencia 360 dp para comprobar que Muro, Deshacer, Rehacer, Guardar, Ajustar, Snap, Orto, Rejilla, Polar y el paso angular están visibles; prueba de estado seleccionado de Snap, exclusión mutua Orto/Polar y avance del paso Polar.
- **CI oficial:** run [51386230813](https://github.com/oeljulio/LaserPlan/actions/runs/51386230813), SUCCESS sobre el commit de código `c526f9e3bbb2db7ec34fb772baa5651f6b5304b6`. Pasaron `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` y la publicación de artefactos.
- **Artefactos:** APK `LaserPlan-debug`, ID `17685656882`, ZIP 14.446.376 bytes, digest `sha256:4ce8da506cb4854f59d480e5f6da36bade803fc9b5945ad943d565a85996df1c`. Informes de geometría ID `17685482206`, ZIP 210.578 bytes, digest `sha256:9f4131911fb0f4b9bf731d9d6e63667bf8b6e0b8d3549b648f2c886184ff6886`.
- **Pendiente:** aceptación física de esta APK en un teléfono real, especialmente accesibilidad de todos los controles, legibilidad, área útil del lienzo, teclado/entrada de medidas y panel de propiedades. CI verde acredita compilación y pruebas automatizadas, no la ergonomía real. PR #7 debe revisarse antes de integrar; `main` permanece sin cambios.


## Corrección de edición de propiedades y dibujo por arrastre — 2026-12-23

- **Creación interactiva:** el modo Muro ahora distingue el toque del primer punto del arrastre del extremo final. `detectDragGestures` actualiza la previsualización temporal del extremo y confirma la operación BIM al soltar; el toque simple del segundo punto se conserva. El detector de pan/zoom no compite con el arrastre en modo Muro; las transformaciones de cámara siguen disponibles en Selección.
- **Integridad:** la previsualización sigue siendo estado temporal. La creación se confirma únicamente mediante `BimWallEditorCommands.create` y `BimDocumentSession`; no se persiste ni muta topología durante el arrastre.
- **Edición de propiedades/teclado:** se añade `imePadding` a la pantalla y desplazamiento vertical al panel de propiedades para que el teclado no tape los campos ni la acción Aplicar. Se añaden pruebas Compose para introducir y aplicar longitud, espesor y altura, y para crear un muro arrastrando el segundo extremo.
- **Cierre inesperado reportado en dispositivo:** el repositorio no contiene el logcat/stack trace del teléfono, por lo que no se atribuye una causa de crash que no se haya reproducido. La prueba automatizada cubre la ruta de edición; si la nueva APK siguiera cerrándose, el stack trace será necesario para identificar la excepción exacta del dispositivo.
- **Estado:** cambios en PR #7, rama `fix/mobile-bim-toolbar`; CI oficial de esta revisión pendiente. No integrado en `main`.

## Corrección CI #191 — PR #7 (2026-12-23)

- Run #191, ID `51391297315`, falló exclusivamente al compilar tests Android en `:app:compileDebugUnitTestKotlin`.
- Errores confirmados en `BimEditorScreenTest.kt`: referencia no resuelta `click`; firma incorrecta de `moveTo` (usa `delayMillis`, no `durationMillis`); y encadenamiento inválido de `performTextClearance()` con `performTextInput()`, porque la primera devuelve `Unit`.
- Corregido en commit `d3f20120efe378c888b5a8c877b80eb4fe208957`: test de arrastre activa modo Muro y simula primer toque/arrastre con APIs disponibles; las operaciones de texto se separan.
- **Pendiente:** CI del nuevo HEAD y revisión de su resultado. Run #191 no produjo APK; no distribuir artefactos de esa ejecución. PR #7 permanece abierta, sin merge; `main` intacta.


## CI #192 — prueba de propiedades (2026-12-23)

- Run `51393763482`: 440 tests ejecutados, 1 fallo: `wallPropertiesRemainEditableAndApplyThroughTheBimDocument`, línea 96. La compilación de producción y la compilación de tests sí llegaron a completarse.
- Causa: selector de prueba basado en el texto `2000.0` después de que `performTextClearance()` lo eliminara. El fallo es del selector inestable; no prueba un defecto del comando BIM.
- Añadidos test tags estables a longitud, espesor y altura; test actualizado para localizar campos por tag antes y después de borrar/introducir texto.
- Commits: `57a606f0454b08f8b8419a1dd0a6eb2d9456fc9d`, `f6408bb7927f8b4686b2f9c3bbfa026583f22764`. CI nuevo pendiente; PR #7 sin merge, `main` intacta.


## PR #7 — verificación CI #193 (2026-12-23)

- Run 51396345388: SUCCESS sobre el commit de código f6408bb7927f8b4686b2f9c3bbfa026583f22764.
- El job Build, tests and APK terminó correctamente; tests unitarios, lint, compilación Debug y publicación de artefactos completados.
- APK LaserPlan-debug, artefacto 17688733588; informes de geometría 17690640656.
- Los estados «CI pendiente» de los apartados #191/#192 quedan superados por esta ejecución. PR #7 sigue abierta y no fusionada; main intacta.
- Pendiente: aceptación en el teléfono del usuario: edición de longitud/espesor/altura y creación por arrastre con previsualización. Si persiste el cierre, recopilar logcat/stack trace; no se ha confirmado todavía una causa de crash en dispositivo.


## PR #7 — corrección de cierre al abrir el teclado (CI #195)

El usuario confirmó que la aplicación se cerraba inmediatamente al tocar un campo de propiedades y abrir el teclado, antes de aplicar valores. La corrección elimina el `imePadding()` redundante de la raíz del editor y declara `windowSoftInputMode="adjustResize"` en `MainActivity`, manteniendo el `safeDrawingPadding()` existente como única gestión raíz de insets y el scroll vertical del panel. Se añadió test de configuración de ajuste de ventana. No se conoce aún la excepción exacta del dispositivo: la corrección debe aceptarse físicamente.

CI #195, run `51401418936`, terminó SUCCESS sobre commit `2e8f46e2394e10b115cf8055dc7ee754ecb4717e`. El job completó tests, lint, `assembleDebug` y publicación. APK `LaserPlan-debug` artefacto `17690319805` (ZIP 14.447.292 bytes); informes de geometría `17692886043` (ZIP 210.648 bytes). PR #7 sigue abierta y `main` no se ha modificado. Pendiente instalar y probar la APK en el dispositivo, especialmente apertura del teclado en Longitud, Espesor y Altura Z, aplicación de valores y creación de muro por arrastre.


### Evidencia materializada de CI #195

- Informes JUnit geometry descargados e inspeccionados: 60 suites, 551 pruebas, 0 fallos, 0 errores y 0 omitidas. ZIP `LaserPlan-CI195-geometry-reports.zip`, SHA-256 `c697310ad69a7a1d15d31293cb61e2b4c1f3b7e1a2c6bbada717d024b77e7721`.
- APK extraída del artefacto oficial `LaserPlan-debug`: 15.198.340 bytes; SHA-256 `37886a0a0f4df5630221d3e0033bc27b47a25de3a749eac8e39e830cd81d4522`. ZIP del artefacto: 14.447.292 bytes; SHA-256 `de0d1dfb5a9c91b5c3aa60b3c225ae2c0a457a3c8e65b6b3ccc2132b1c03d76f`.


## Revisión de regresión teclado — PR #7 (2026-12-23)

- Ante el cierre persistente al abrir el teclado, se comparó la implementación de la PR #7 con CI #185, referencia que el usuario confirma funcional.
- Se revirtieron en la rama `fix/mobile-bim-toolbar` dos diferencias relacionadas con ventana/panel: `adjustResize` en `MainActivity` y `verticalScroll()` en el contenedor interno de propiedades. Se conserva la distribución de campos en dos filas y la reorganización de herramientas móviles.
- Se actualizó el test Compose para verificar que la actividad mantiene el modo soft-input predeterminado de la referencia #185.
- **No es una causa raíz demostrada:** el cambio aísla las diferencias más directamente asociadas al ciclo de insets/IME sin logcat del dispositivo. Pendientes CI sobre el nuevo HEAD y nueva prueba de aceptación física. PR #7 abierta; `main` sin cambios.


## Protección del lienzo durante la apertura del teclado — 2026-12-23

- **Hallazgo de código:** el `Canvas` del editor calcula inmediatamente la escala de cámara mediante `BimViewportTransform.scaleFor(width, height)`, que exige dimensiones estrictamente positivas. La raíz usa un `Column` con un `Box(weight(1f))` para el lienzo; al abrir el IME, la altura disponible puede reducirse hasta dejar temporalmente el lienzo sin área medible. Si Compose entrega altura cero, la precondición de `scaleFor` lanza una excepción durante el dibujo. Es una ruta de fallo reproducible por contrato del código y coherente con el momento del cierre, pero no se dispone del stack trace del teléfono para afirmar que sea la excepción observada.
- **Corrección defensiva:** antes de cualquier transformación geométrica, `BimEditorScreen` omite el frame si ancho o alto no son positivos o finitos. `BimViewportTransform.hasRenderableArea` centraliza esa condición; las transformaciones normales conservan su precondición estricta.
- **Regresión:** prueba JVM para lienzo cero, ancho cero, dimensión no finita y dimensiones válidas. Pendiente CI del HEAD y nueva aceptación física en Android.
- **Estado:** PR #7 abierta en `fix/mobile-bim-toolbar`; `main` intacta. Esta mitigación no se declara causa raíz confirmada hasta disponer de logcat o de una reproducción instrumentada equivalente.


## CI #206 y aceptación física inicial — 2026-12-23

- Run `51422885895` terminó `SUCCESS` sobre HEAD `afd535b0607ab675905a54697f038c4b7c47d122`. El job completo pasó configuración Android, tests, lint, `:app:assembleDebug` y publicación de artefactos.
- Informes JUnit de `:geometry:test`: 60 suites, 551 pruebas, 0 fallos, 0 errores y 0 omitidas. Artefacto `G0.1-geometry-test-reports` ID `17699713956`.
- APK oficial `LaserPlan-debug`, artefacto ID `17701685667`. ZIP 14.447.309 bytes, SHA-256 `9116df04b9345a90d8e46790e17a905f96d8ad33298fa93d0ed6509f68a2798f`. APK extraída 15.198.308 bytes, SHA-256 `2e1b084c9bc15906765735406b06618771641993501a2e6b1d7d44b0d2204a24`.
- **Aceptación física inicial:** el usuario instaló/probó la APK de esta ejecución y confirma que ya no se cierra al editar propiedades/abrir el teclado. Esto confirma el síntoma principal para esta prueba, no la causa exacta de la excepción ni la aceptación completa de todos los gestos y operaciones.
- La protección omite el dibujo mientras el lienzo no tiene dimensiones positivas y finitas, evitando ejecutar transformaciones de cámara durante una posible reducción temporal a cero por el IME. Se mantiene la validación estricta de dimensiones en las operaciones geométricas normales.
- PR #7 continúa abierta y sin merge; `main` no se ha modificado. Pendiente completar aceptación de edición/aplicación de los tres parámetros y creación de muro mediante arrastre con previsualización antes de cerrar la incidencia de usabilidad.


### Corrección en curso — aplicación de propiedades y precisión (2026-12-23)
- En `BimEditorScreen`, el botón Aplicar limpia el foco y solicita ocultar el IME antes de actualizar el documento; se mantiene el modelo BIM como única fuente de verdad.
- Los campos Longitud, Espesor y Altura Z muestran como máximo tres decimales. El redondeo es exclusivamente de presentación; la geometría conserva los valores Double completos. Se admiten coma y punto al introducir datos.
- `BimWallEditorCommands.updateProperties` conserva el extremo compartido y redimensiona desde el extremo libre; rechaza únicamente cuando ambos extremos tienen referencias externas.
- Pruebas añadidas para precisión visual y topología compartida. CI y prueba en dispositivo pendientes; no declarar corregido el síntoma hasta verificar ambos.


## Cierre de la corrección móvil BIM-2.1 — 2026-12-23

- **Aceptación física:** el usuario confirma que la aplicación funciona correctamente en el dispositivo tras instalar la APK de la rama `fix/mobile-bim-toolbar`.
- **CI oficial:** ejecución #213, run `51436782874`, SUCCESS sobre el HEAD exacto `9b249b6ef421fd117ff37af714b6d4b85436110e`. El job completo terminó correctamente: `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` y publicación de artefactos.
- **Artefactos:** APK `LaserPlan-debug`, ID `17707336226`; informes de geometría ID `17707646391`.
- **Cambios aceptados:** herramientas de precisión accesibles en móvil; creación de muro mediante toque y arrastre con previsualización, conservando el segundo toque; protección del lienzo ante dimensiones no renderizables; edición de longitud/espesor/altura; presentación con máximo tres decimales; preservación de nodos compartidos al modificar longitud.
- **Integridad:** previsualización temporal sin mutación del documento; confirmación por comandos BIM transaccionales. No se crea un modelo editable paralelo.
- **Estado de integración en esta revisión documental:** PR #7 lista para integración, pendiente de merge y CI post-merge. No declarar esta rama integrada hasta verificar el commit y la ejecución sobre `main`.


## Integración en main — PR #7 (2026-12-23)

- PR #7 fusionada mediante squash el 2026-12-23; commit de integración `642e8421c29f01a42791662963a8a5f962cc88c5`.
- La revisión de código fue validada por GitHub Actions #213 (`51436782874`), SUCCESS sobre el código `9b249b6ef421fd117ff37af714b6d4b85436110e`; los commits documentales posteriores usan `[skip ci]`.
- El usuario confirma que la aplicación funciona correctamente en el dispositivo.
- **CI post-merge:** ejecución #214 (`51438967454`) sobre el commit de integración `642e8421c29f01a42791662963a8a5f962cc88c5`: **SUCCESS**. Job completo y todos sus pasos en verde, incluidas `:geometry:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` y publicación de artefactos.
- **Artefactos post-merge:** APK `LaserPlan-debug`, ID `17708770107` (ZIP 14.447.991 bytes); informes geometry ID `17706913037` (ZIP 211.365 bytes).

## Actualización de continuidad paramétrica — 2026-12-23

- Se completó una primera especificación técnica del principio paramétrico transversal: [contrato de objetos BIM](BIM_PARAMETRIC_OBJECT_CONTRACT.md), [evolución del formato nativo](BIM_NATIVE_FORMAT_EVOLUTION.md) y [diseño paramétrico de BIM-3](BIM_3_PARAMETRIC_DESIGN.md).
- Estos documentos son propuestas técnicas para revisión; desarrollan D1/D3/D7/D10/D11, pero no convierten sus detalles en decisiones aprobadas ni autorizan implementación.
- El contrato preserva entidades nativas tipadas; separa parámetros fuente de derivados; define relaciones/restricciones diferenciadas; propone evaluación determinista, transacciones atómicas y ChangeSet de dependencias. D7 continúa separado para componentes personalizados sin código.
- El formato nativo v1 y su lector se conservan. Se propone diseñar una evolución explícita y migración nativa v1 segura; «v2» no está decidida. No se reabre BIM-1 ni se habilita importar el formato legacy excluido por D3.
- BIM-3 permanece NO INICIADA. El diseño se limita a muros verticales, huecos y espacios. Puertas de entrada: aprobar contratos paramétricos/persistencia, cerrar topología y geometría (L/T/cruz/oblicuas, perfiles, bandas Z, terminaciones y huecos) y corpus de aceptación.
- No se ha modificado código ni se han ejecutado pruebas/Actions. Publicación exclusivamente documental con `[skip ci]`.

### Auditoría técnica del código y recomendaciones paramétricas — 2026-12-23

La lectura directa de `BimModel.kt`, `BimCommands.kt`, `BimAngularConstraint.kt`, `BimNativeCodec.kt` y `BimDocumentSession.kt` confirma los límites reales de la implementación. Se documentan evidencias y recomendaciones R1–R9 en [BIM_PARAMETRIC_TECHNICAL_DECISIONS.md](BIM_PARAMETRIC_TECHNICAL_DECISIONS.md). En particular, el ChangeSet actual solo registra IDs de elementos modificados directamente; Orto/Polar son restricciones temporales de entrada; el codec v1 persiste campos nativos tipados, no un metamodelo paramétrico genérico. Se recomienda conservar tipado por categoría, no duplicar relaciones nativas, usar derivaciones específicas para objetos nativos y reservar el evaluador declarativo acotado para D7. Sin cambios de código ni inicio de BIM-3.

### Contratos paramétricos detallados y frontera D7 — 2026-12-23

- Publicada [matriz de parámetros nativos](BIM_NATIVE_PARAMETER_MATRIX.md), contrastada con `BimModel.kt`: Level, Node, Wall, Opening y Space mantienen sus campos tipados; identifica parámetros fuente, relaciones y derivados, sin duplicar datos. Propone índice inverso reconstruible, evaluación incremental y ChangeSet ampliado.
- Publicada [integración D7 con el modelo nativo](BIM_D7_NATIVE_INTEGRATION.md): D7 es un sistema separado de definiciones personalizadas; composición interna DAG no equivale a hosting; las únicas capacidades v1 siguen siendo `HOST_ATTACH` y `HOST_OPENING`, solo en la raíz. BIM-3 no implementa D7.
- Se mantiene pendiente aprobación técnica de los detalles y del plan de fases. No hay código ni pruebas nuevas; solo documentación `[skip ci]`.

### Roadmap de preparación BIM-3 — 2026-12-23

Publicado `BIM_PARAMETRIC_ROADMAP.md` con puertas P0–P3, pruebas de aceptación y secuencia de implementación propuesta. Se amplía con `BIM_TRANSACTION_DERIVATION_CONTRACT.md` (publicación atómica semántica/geométrica), `BIM_GEOMETRY_ACCEPTANCE_MATRIX.md` (corpus de casos) y `BIM_NATIVE_FORMAT_REVIEW.md` (correcciones a la organización conceptual del formato). La fundación paramétrica nativa se integra en BIM-3 sobre el modelo tipado existente. La evolución de persistencia es condicional y no bloquea BIM-3 si se conserva el esquema v1 sin nuevos campos semánticos; D7/BIM-6 sí requiere resolverla. BIM-3 continúa NO INICIADA.  Trabajo de esta actualización exclusivamente documental.

### Revisión crítica de transacciones, persistencia y geometría — 2026-12-23

- Auditoría del flujo actual: `BimCommandProcessor` prepara/valida un candidato semántico; `BimCommandHistory` y `BimDocumentSession` lo publican antes de cualquier kernel constructivo (que aún no existe). El `ChangeSet` actual solo incluye revisiones, comando directo/inverso e IDs directos. El guardado FIFO es asíncrono y persiste únicamente el snapshot semántico.
- Publicado `BIM_TRANSACTION_DERIVATION_CONTRACT.md`: exige preparar candidato, evaluar derivaciones obligatorias, revalidar revisión y publicar un único agregado documento+derivaciones+historial. Separa atomicidad en memoria de guardado atómico en disco.
- Publicado `BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`: casos W/Z/O/S/T de muros, bandas, huecos, espacios, procedencia, transacciones y metamorfismos; mantiene niveles de evidencia G0.5. Es inventario requerido, no evidencia de pruebas ya ejecutadas.
- Publicado `BIM_NATIVE_FORMAT_REVIEW.md`: corrige el esquema conceptual para evitar contenedores duplicados `relations`, `types` o `constraints` no aprobados. `laserplan-bim` v1 permanece intacto.
- Corregida la matriz de parámetros y el diseño BIM-3 para respetar D4/D5 y G0.2: elevación de nivel no muta XY de nodos; huecos `UNSET` no producen corte 3D; espacios usan datum de nivel; perfil de muro centrado en eje ya está ratificado.
- No se modificó código ni se ejecutaron Actions; commits documentales `[skip ci]`. BIM-3 sigue sin iniciar.

### Ajuste de dependencias de fase — 2026-12-23

La revisión determinó que exigir una migración de formato antes de BIM-3 sería prematuro: `BimNativeCodec` v1 ya persiste los parámetros fuente y relaciones de Level/Node/Wall/Opening/Space, y D11 exige geometría derivada reconstruible, no sólidos persistidos. BIM-3 puede conservar v1 si no introduce nuevos campos semánticos persistentes. La evolución del formato será obligatoria antes de añadir esos campos y, en cualquier caso, antes de D7/BIM-6. P3/D7 no bloquea BIM-3. La fundación paramétrica nativa se integra en BIM-3 sin crear un framework ni una fase artificial.

### Cobertura de alcance D11 en BIM-3

Se detectó que el diseño BIM-3 detallaba sólidos pero no explicitaba todas las entregas D11 de consultas espaciales. Se añadió contrato para índice espacial derivado, picking/snapping 3D deterministas y proyecciones, separado de renderer Filament y documentación. La matriz de aceptación incluye Q-001–Q-008. El diseño no decide aún la estructura BVH interna ni sus prioridades/tolerancias exactas.

### Auditoría de procedencia numérica G0.1 — 2026-12-23

- Hallazgo: el modelo (`BimLevel`, `BimWall`, `BimOpening`, `BimSpace`, `BimPoint2`) y `BimNativeCodec` persisten valores numéricos como `Double`/JSON number, pero no metadatos de valor/representación de origen cuando deban conservarse, resolución declarada, incertidumbre ni procedencia.
- La UI actual normaliza coma/punto, convierte a `Double` y vuelve a presentar con `DecimalFormat("0.###")`; normaliza la entrada; si la política de producto usa la escala decimal introducida para declarar resolución, esa información se pierde.
- G0.1 separa valor recibido, Double de cálculo, resolución y exactitud/incertidumbre. La forma de conservar el dato de origen quedó pendiente en `BIM_0_GEOMETRY_CONTRACTS.md` §2.5.1. El nuevo `BIM_NUMERIC_PROVENANCE_AUDIT.md` registra evidencia, riesgo, contrato recomendado y pruebas.
- Este hallazgo no reabre BIM-0/BIM-1/BIM-2, pero impide declarar P0 completamente cerrado hasta decidir alcance y persistencia. Si se incorpora metadata persistente, el formato nativo debe evolucionar; valores históricos migrados quedan con origen desconocido, nunca inventado.
- No se ha modificado código, codec ni esquema. BIM-3 continúa sin iniciar.

### Revisión del contrato numérico y del ChangeSet

La implementación actual sí aplica los límites de dominio aprobados (coordenadas XY/Z, extensión y rasgo lineal mínimo) mediante `BimDomainLimits`/`BimDocumentValidator`; las pruebas BIM-0 declaran límites y fixtures exactos. La laguna identificada no son esos límites, sino la conservación en el documento de la representación decimal/resolución/procedencia del valor fuente.

### Auditoría de comparación vertical D5 — 2026-12-23

El validador actual compara cotas absolutas con igualdad Double. Se propuso comparar los parámetros relativos al datum del nivel (`baseOffsetMm == 0` y `heightMm == spaceHeightMm`), sin epsilon geométrico; la propuesta está en `BIM_NATIVE_PARAMETER_MATRIX.md` y requiere ratificación/pruebas de traslación Z. No se cambia código.

### Política propuesta de fallos geométricos y fallback BIM-3 — 2026-12-23

Se añadió al diseño BIM-3 una propuesta explícita para estados VALID/DEGRADED/INVALID/STALE, fallback de prismas individuales no unidos, exclusión de fallback de cantidades/BVH, huecos próximos a uniones, oclusión por muros no anfitriones e interfaces entre bandas. La matriz incluye O-012/O-013, Z-008 y T-009–T-012. Son propuestas pendientes de ratificación técnica, no comportamiento implementado ni decisión aprobada.


### Reconciliación G0.1 para BIM-3 — 2026-12-23 (histórico)

La auditoría completa de §2.5.1–2.6 de `BIM_0_GEOMETRY_CONTRACTS.md` acota el requisito: entrada manual de 1 mm habitual y décimas explícitas (0,1 mm), sin redondeo; no se exige conservar texto literal/ceros finales. Valor y resolución realmente suministrados por importación/BLE se preservarán cuando esas vías se incorporen, pero quedan fuera de BIM-3. La procedencia histórica desconocida no se inventa. Esta corrección elimina el bloqueo artificial de migración/metadata antes de BIM-3; la evidencia de entrada manual y el corpus de tolerancias siguen pendientes.

### Taxonomía G0.4 — dos ejes

Se corrige la propuesta que mezclaba estados de calidad y de ciclo de vida: NOT_REQUESTED/PENDING/CURRENT/STALE/FAILED describen disponibilidad/actualidad; VALID/DEGRADED/INVALID describen calidad de una derivación CURRENT para una finalidad. Véase `BIM_TRANSACTION_DERIVATION_CONTRACT.md`.


### Revisión D4 — compatibilidad WINDOW/UNSET

Confirmado en código: una ventana nueva con UNSET es rechazada por `BimCommandProcessor`; un dato preexistente puede conservar UNSET, el validador lo diagnostica como warning y el codec v1 serializa el estado. BIM-3 debe preservar esa compatibilidad, no generar corte ni cantidades completas desde ese anfitrión, y mantener el diagnóstico. La matriz de aceptación ahora distingue creación nueva de datos heredados.

### Revisión topológica BIM-3 — división explícita de muros

La inspección confirma que `BimWall` representa un segmento recto entre dos nodos; un cruce geométrico con el interior de otro muro no crea un nodo ni una relación. Para T/cruz, el modelo debe dividir el muro principal y compartir el ID del nodo de encuentro. Se documentó una propuesta SplitWall/ReverseWall con preservación de IDs y remapeo de huecos, además de casos de solape desconectado y bandas Z límite. No se implementó código.

### Separación consultas espaciales y teselación

Se documentó una propuesta para BIM-3: BVH/picking/snapping sobre superficies analíticas de celdas prismáticas; teselación para Filament queda en BIM-4. No se requiere malla como fuente ni como identidad para cumplir las consultas D11. Casos Q-009–Q-014 añadidos a la matriz, pendientes de materializar.

### Auditoría de conectividad desde la herramienta de muro — 2026-12-23

Código inspeccionado: BimSnapEngine ofrece intersecciones entre ejes existentes, pero no candidato de proyección a punto interior de un muro; BimWallEditorCommands.create reutiliza nodos explícitos o crea nodos nuevos, sin dividir anfitriones. Un T/cruz creado por coincidencia visual no queda topológicamente conectado. Se documentó la solución propuesta: snap tipado a wallId/estación, preview explícito y transacción atómica SplitWall + nodo compartido + nueva rama, con remapeo de huecos y Undo/Redo. Pendiente de diseño aprobado e implementación futura; no se modificó código.

### Auditoría de identidades topológicas coincidentes — 2026-12-23

Además de dividir muros para T/cruz, dos extremos con coordenadas iguales pero IDs distintos permanecen desconectados. Se documentó `JoinNodes` explícito, sin desplazamiento, con ID superviviente y reescritura transaccional de referencias de muros/espacios. Añadidos T-023–T-027. No hay comando implementado actualmente.

### Auditoría de upsert y preservación de huecos — 2026-12-23

`BimCommandProcessor.PutWall` sustituye el muro completo por ID y no transforma offsets cuando se invierten start/end. La operación puede pasar validación y desplazar físicamente huecos. Se documentó la restricción propuesta: cambios de orientación/topología solo mediante ReverseWall/SplitWall/JoinNodes tipados; upsert existente no cambia extremos/nivel. Se añadieron T-028–T-033. No se modificó código.

### Auditoría de solape de huecos — 2026-12-23

`BimDocumentValidator` detecta `OPENINGS_OVERLAP` solo con intervalos longitudinales y no considera alféizar/altura. Esto puede rechazar huecos separados verticalmente. Se propone definir solape por intersección de área positiva en el plano local del muro; los UNSET heredados requieren tratamiento conservador. Casos O-014–O-019 añadidos. No se modificó código; decisión pendiente D4/BIM-3.

### Investigación oficial JTS 1.20.0 — 2026-12-23

Se contrastaron OverlayNGRobust, OverlayNG, Polygonizer y STRtree en Javadoc oficial. OverlayNGRobust aplica estrategias de snapping automáticas como fallback; Polygonizer reporta errores si linework no está correctamente noded; STRtree es 2D y query-only. La documentación BIM-3 registra implicaciones y pruebas NUM-001–003/SRC-010/011/Q-015. No se añadió dependencia ni se cambió código.

### Revisión consolidada de entrada a BIM-3 — 2026-12-23

Creado `BIM_3_ENTRY_REVIEW.md` como resumen normativo de hallazgos de código, contratos P0/P2, decisiones pendientes y puerta de implementación. Dictamen: BIM-3 NO INICIADA y NO LISTA para código; las fases cerradas no se reabren. No se modificó código.

### Auditoría de cuerpos derivados — 2026-12-23

Se completó la propuesta de salida analítica con invariantes de orientación de caras, aristas manifold, anillos interiores, cuerpos conectados por cara y eliminación de interfaces entre bandas. Casos SOL-001–SOL-008 añadidos. No se implementó geometría ni malla.

### Resolución de contratos BIM-3 — 2026-12-23

Los seis bloques de diseño pendientes quedan resueltos documentalmente en `docs/BIM_3_CONTRACTS_RESOLVED.md`: matriz comando-derivación, operaciones topológicas y conexión del editor, solape/UNSET/oclusión de huecos, bandas Z/interfaces/fallback, precisión/tolerancias y corpus independiente.

Corpus v1 materializado: 20 fixtures; 14 oráculos matemáticos exactos y 6 verificaciones contractuales. No se ejecutó JTS ni código productivo; no afirmar conformidad del kernel. La política no adopta rejilla fija ni epsilon universal; D5 usa 0,0001 mm solo como warning. Los umbrales métricos de overlay quedan pendientes de calibración en ejecución futura.

G0.1 obliga a preservar procedencia numérica; por ello la migración nativa `laserplan-bim` v1→v2 es prerrequisito P1 obligatorio antes de BIM-3. No afecta al formato legacy `laserplan-plan`.

**Estado:** BIM-3 NO INICIADA. Se detiene la revisión antes de implementar código, pruebas Kotlin o cambios de dependencias/configuración. Próxima entrega de implementación, cuando se autorice: P1 schema v2 y migración.


## BIM-3 P1 — cierre de implementación (2026-12-24)

PR #8 (`bim/3-native-v2-migration`) desarrolla el formato nativo `laserplan-bim` v2 y su migración explícita desde v1. La implementación añade metadatos numéricos tipados por `elementId + parameterId` al snapshot BIM y a los comandos transaccionales; el valor fuente efectivo continúa en el campo tipado de cada entidad. Cambiar un parámetro invalida su procedencia y Undo/Redo restaura el estado anterior.

El codec escribe v2 y mantiene lectura estricta v1. Abrir v1 es de solo lectura; el guardado ordinario no migra silenciosamente. `migrateToV2` valida, crea backup con el original y reemplaza atómicamente. Los datos históricos reciben `MIGRATED_UNKNOWN`, sin inferir decimales, resolución ni exactitud. No existe migración desde `laserplan-plan`.

**Estado de integración:** PR #8 fusionada en main mediante squash `abadd813480dfea91e07825f1e7efc507b80b7b9`. CI #242 (`51482563715`) SUCCESS sobre el SHA de código `d0ac4cfadf9dc3f99e5265fb88ff82d8ad39d38d`; 60 suites / 558 pruebas de geometría, 0 fallos, 0 errores y 0 omitidas; tests de app, lint y APK correctos. CI post-merge #244 está en curso sobre el commit de integración. El kernel geométrico BIM-3 P2 aún no se ha iniciado.


## Decisión arquitectónica aprobada — tipos constructivos y parámetros (2026-12-24)

Se aprueba como principio vinculante la separación entre definición/tipo e instancia para los objetos paramétricos. Los parámetros se clasifican como de tipo, de instancia, derivados, heredados, restringidos o sobrescribibles solo bajo autorización explícita. Los tipos constructivos definen composición, materiales, espesores y comportamiento; la instancia conserva colocación, relaciones y propiedades particulares permitidas. El espesor total multicapa y otras magnitudes equivalentes son derivados, no valores libres duplicados.

Editar un tipo debe mostrar el alcance de instancias afectadas, permitir revisar el impacto y confirmar una transacción BIM única. Duplicar tipo y cambiar tipo de instancia son acciones explícitas. El inspector contextual separa propiedades de instancia/tipo y explica el origen y condición de edición de cada parámetro. Materiales serán definiciones tipadas reutilizables; sus propiedades físicas se referencian, no se copian a las capas.

Referencia normativa de diseño: `docs/BIM_PARAMETRIC_OBJECT_CONTRACT.md`, decisión del 2026-12-24. Roadmap: `docs/BIM_PARAMETRIC_ROADMAP.md`. Esta aprobación fija el principio, no declara implementados el sistema de tipos/materiales, el editor, el catálogo físico ni el evaluador paramétrico. D7 continúa separado de las categorías BIM nativas.


### Verificación CI #242 — BIM-3 P1

- Run: `51482563715`, ejecución #242, conclusión SUCCESS.
- SHA validado: `d0ac4cfadf9dc3f99e5265fb88ff82d8ad39d38d` (HEAD de PR #8 en ese momento).
- Job `Build, tests and APK`: SUCCESS; completó verificación de entorno, tests unitarios, lint, compilación APK y publicación de artefactos.
- Informes descargados e inspeccionados: 60 suites / 558 pruebas de geometría; 0 fallos, 0 errores, 0 omitidas.
- Artefacto APK: `LaserPlan-debug`, ID `17725697388`, 15.214.692 bytes; SHA-256 de `app-debug.apk`: `65ccc833153843fe23ade1c48f4c065047432050ef06526a141b99b05bbc23c2`.
- Artefacto de informes: ID `17724888975`.
- La verificación cubre el SHA indicado; cambios documentales posteriores usan `[skip ci]` y no alteran ese código.
- PR #8 se cerró mediante merge squash. CI #242 valida el código P1; CI post-merge #244 debe confirmar el commit de integración. Ninguna de estas pruebas certifica el kernel geométrico BIM-3 P2.


### Cierre BIM-3 P1 — integración en main (2026-12-24)

- PR #8: [BIM-3 P1: formato nativo v2 y migración explícita desde v1](https://github.com/oeljulio/LaserPlan/pull/8), fusionada mediante squash.
- Commit de integración: `abadd813480dfea91e07825f1e7efc507b80b7b9`.
- SHA de código cubierto por CI #242: `d0ac4cfadf9dc3f99e5265fb88ff82d8ad39d38d`. El árbol de código del commit squash coincide con el árbol probado; la diferencia corresponde al commit de integración/documentación.
- CI #242: SUCCESS; 60 suites / 558 pruebas de geometría, 0 fallos, 0 errores, 0 omitidas; tests de app, lint y `assembleDebug` completados.
- Artefacto APK #242 ID `17725697388`, 15.214.692 bytes; SHA-256 `65ccc833153843fe23ade1c48f4c065047432050ef06526a141b99b05bbc23c2`.
- CI post-merge #244, run `51484108258`: SUCCESS sobre el commit de integración `abadd813480dfea91e07825f1e7efc507b80b7b9`; job completo, tests, lint, `assembleDebug` y publicación de artefactos correctos. Run #243 (`51484083835`, pull_request) también terminó SUCCESS sobre `fe1e8482efa3ca9519af3b2df96ae8c0e2e13ae5`.
- Alcance cerrado: procedencia numérica tipada, schema nativo v2, lectura estricta v1, migración explícita v1→v2, procedencia histórica desconocida sin inferencias, backup original y sustitución atómica, bloqueo de edición/guardado hasta migración confirmada y Undo/Redo coherente.
- Fuera de alcance: kernel geométrico productivo, sólidos constructivos, renderer 3D, sistema general de tipos/materiales y D7.


### Verificación post-merge CI #244 — BIM-3 P1 (2026-12-24)

- Run #244: `51484108258`, evento `push`, rama `main`, SHA exacto `abadd813480dfea91e07825f1e7efc507b80b7b9`, conclusión SUCCESS.
- Job `Build, tests and APK`: SUCCESS en todos los pasos; tests JVM, lint, `assembleDebug` y subida de artefactos completados.
- Informes descargados e inspeccionados: 60 suites / 558 pruebas de geometría, 0 fallos, 0 errores y 0 omitidas.
- Artefacto APK: `LaserPlan-debug`, ID `17725858483`, 14.465.540 bytes (ZIP); APK `app-debug.apk` de 15.214.692 bytes; SHA-256 `bb01b4a8455b521a1883548aa4aa9ee3dcb031660618dcc658aa24985e739d03`.
- Artefacto de informes: `G0.1-geometry-test-reports`, ID `17727330629`, 212.672 bytes (ZIP).
- Run #243 (`51484083835`, evento `pull_request`) también terminó SUCCESS sobre SHA `fe1e8482efa3ca9519af3b2df96ae8c0e2e13ae5`; #244 es la verificación decisiva del commit integrado en `main`.
- Con esta verificación queda confirmada la integración de BIM-3 P1. No acredita todavía el kernel geométrico constructivo 3D de BIM-3 P2.


### Aprobación del contrato de identidad topológica — 2026-12-24

El usuario aprueba expresamente el contrato de `docs/BIM_3_P2_TOPOLOGY_IDENTITY_PROPOSAL.md`. Pasa de propuesta pendiente a contrato arquitectónico vinculante para BIM-3 P2. Se exige separar identidad topológica y coordenadas: IDs tipados de vértices/aristas, usos orientados, registro canónico con procedencia determinista, prohibición de soldar por coincidencia geométrica, subdivisión explícita propagada a todas las incidencias y validadores basados en IDs para manifold, enlaces de vértices y características compartidas en autointersecciones. Los IDs derivados quedan ligados a documento, revisión y versión de algoritmo; no se persisten en el formato nativo v2 si se regeneran determinísticamente.

La aprobación autoriza implementar y probar este contrato dentro de la PR #9. No autoriza merge. No habilita por sí sola `isClosedManifold`, cantidades BIM, picking/snapping 3D ni edición geométrica. Estas capacidades siguen bloqueadas hasta superar todas las puertas geométricas y volumétricas con evidencia.


### BIM-3 P2 — primera infraestructura de identidad topológica (2026-12-24)

Tras la aprobación del contrato, se añadió `Bim3Topology.kt` con IDs tipados de vértices/aristas/caras, procedencia semántica, ámbito ligado a documento/revisión/algoritmo, registro canónico, bucles de usos orientados, subdivisión explícita propagada, validación exacta de puntos interiores sobre aristas y comprobaciones de incidencia de aristas/enlaces de vértices por ID. `Bim3TopologyTest.kt` añade casos adversariales para IDs coincidentes/no coincidentes, aristas con extremos coincidentes, orientación compartida, subdivisión propagada, subdivisiones fuera de arista/desordenadas y shells pinzados por un único vértice.

**Estado:** infraestructura inicial añadida a PR #9; todavía no está conectada a `Bim3WallSolidKernel` ni a `Bim3SelfIntersectionValidator`. La B-rep productiva candidata aún usa coordenadas como identidad, por lo que el hallazgo de auditoría permanece abierto. CI #303 (run `51602722837`) verificó exactamente el SHA de código `173bc65f2c59e92937e7b592db0e31a25bb78077`: SUCCESS. Informes descargados e inspeccionados: 63 suites / 606 pruebas, 0 fallos, 0 errores y 0 omitidas; `Bim3TopologyTest` 9/9. Tests JVM, tests Android, lint, `assembleDebug` y publicación de artefactos: SUCCESS. APK artefacto `17774703538` (15.296.612 bytes), SHA-256 `8ad8f1bf77746ec0dc564902cc01e67c5561adbf3fb7484e0f5bfebf519c634b`; informes `17775281948`. No habilitar cantidades, manifold certificado, picking/snapping ni edición geométrica.


### Verificación CI #303 — infraestructura inicial de identidad topológica (2026-12-24)

- Run #303: `51602722837`, evento `pull_request`, SUCCESS sobre SHA exacto de código `173bc65f2c59e92937e7b592db0e31a25bb78077`.
- 63 suites / 606 pruebas de geometría; 0 fallos, 0 errores y 0 omitidas. `Bim3TopologyTest`: 9/9; `Bim3WallKernelTest`: 21/21; `Bim3WallSolidKernelTest`: 18/18.
- Tests JVM, tests Android, lint, `assembleDebug` y publicación de artefactos: SUCCESS.
- Artefacto de informes ID `17775281948`, SHA-256 `a020b5431589c364c9a557638209b19e0e4b37fdc2652884b6e4ecb080c7674e`.
- APK artefacto ID `17774703538`, 15.296.612 bytes; SHA-256 `8ad8f1bf77746ec0dc564902cc01e67c5561adbf3fb7484e0f5bfebf519c634b`.
- El SHA de código verificado precede a los commits documentales posteriores; no hubo cambios de código después de ese SHA.
- Esta CI verifica solo la infraestructura de registro topológico inicial. No demuestra que la B-rep productiva haya dejado de usar coordenadas como identidad; la integración sigue pendiente.


### Verificación CI #306 — registro topológico atómico (2026-12-24)

- Run #306: `51604439477`, evento `pull_request`, SUCCESS sobre SHA exacto `0766ca475c927215922f557cac833a43d141d62b`, PR #9 contra base `main` en `69de4a9f93485d043a42b636239242d432fb8ad6`.
- Job completo: JDK 17, Android SDK, Gradle, tests JVM/Android, lint, `assembleDebug` y publicación de informes/APK: SUCCESS en todos los pasos.
- Informes JUnit descargados e inspeccionados: 63 suites / 608 pruebas, 0 fallos, 0 errores y 0 omitidas. `Bim3TopologyTest`: 11/11; `Bim3WallKernelTest`: 21/21; `Bim3WallSolidKernelTest`: 18/18.
- Artefacto de informes ID `17776671616`, ZIP 221.075 bytes, SHA-256 `f573a9c11114f98f5ca220cd7dee5e477172579af830e13de089c92e80aca85a`.
- Artefacto APK ID `17776412479`, ZIP 14.547.801 bytes; APK extraída 15.296.612 bytes, SHA-256 `eafe1821f78de89973913dcabd8098956d4c5bad3f21638c33fee1ca7695c93a`.
- La mejora verificada incluye preparación atómica de subdivisiones antes de mutar el registro, comprobación de pertenencia/orden exacto de puntos interiores, eliminación de la arista padre al confirmar, y rechazo de registros con aristas/vértices huérfanos. Los fallos de subdivisión no dejan mutaciones parciales.
- Esta CI verifica el registro topológico explícito y su atomicidad, no su integración con el constructor B-rep ni con el validador de autointersecciones. La identidad topológica productiva sigue pendiente; no habilitar manifold, cantidades, picking/snapping 3D ni edición geométrica.


### Verificación local de correcciones BIM-3 P2 — 2026-12-24 (no CI oficial)

Esta sección registra ejecuciones locales en `/home/oel/proyectos/LaserPlan`, rama `bim/3-p2-wall-kernel`, HEAD `be3b1ebafda53c9bf327de4cf1a8fc61881b56b5`. **No son verificaciones de CI oficial**; GitHub Actions está temporalmente suspendido por limitación de cuota. No sustituyen a las verificaciones oficiales ni avanzan la fase.

- **Causa raíz confirmada (CI #339, run `51638075310`, falló compilando Kotlin):** `No value passed for parameter 'vertexFeatureContext'` en `geometry/src/main/kotlin/com/personal/laserplan/geometry/bim/Bim3WallSolidKernel.kt:174`. La llamada a `addHorizontalFaces()` para `regions.upperOnly` no pasaba `vertexFeatureContext`.
- **Archivos modificados (locales, sin publicar):**
  - `geometry/src/main/kotlin/com/personal/laserplan/geometry/bim/Bim3WallSolidKernel.kt`: se pasa `vertexFeatureContext` a la cara horizontal `regions.upperOnly`; se corrigen los filtros de noding de tapas inferior/superior (`key.first == firstBandIndex`, `key.second == lastBandIndex`).
  - `geometry/src/main/kotlin/com/personal/laserplan/geometry/jts/BimPlanarOverlayAdapter.kt`: `nodeRing()` usa `Bim3ProvenancePredicates.pointOnSourceSegment` en lugar de `RobustLineIntersector.getIntersection()` (que no inicializaba el punto de intersección y nunca insertaba vértices de interfaz). No se introducen tolerancias geométricas nuevas ni soldadura por coordenadas.
  - `app/src/test/java/com/personal/laserplan/bim/presentation/BimEditorViewModelTest.kt`: se añade `@ConscryptMode(ConscryptMode.Mode.OFF)` por limitación de Robolectric 4.12 en Linux aarch64 (igual que el resto de pruebas Robolectric del proyecto); no altera aserciones ni código de producción.
  - `gradle.properties`: se añade `org.gradle.configuration-cache=true`.
- **Resultados de pruebas locales:**
  - `:geometry:test`: **614/614** (64 suites; 0 fallos, 0 errores, 0 omitidas). `Bim3WallSolidKernelTest` 18/18; `Bim3WallKernelTest` 21/21; `Bim3TopologyTest` 13/13; `Bim3ProvenancePredicatesTest` 4/4. Incluyen `windowOpeningProducesClosedBoundaryWithTwoExposedHorizontalReturns` y `obliqueJunctionKeepsExplicitTopologyAndCompleteOwnerAttribution`.
  - `:app:testDebugUnitTest`: **446/446** (62 suites; 0 fallos, 0 errores, 0 omitidas).
  - `:app:lintDebug`: **BUILD SUCCESSFUL**, 15 resultados informativos/avisos, sin errores.
  - `:app:assembleDebug`: **BUILD SUCCESSFUL**. APK `app/build/outputs/apk/debug/app-debug.apk`, 15.312.996 bytes, SHA-256 `4e5d18dec1f91f95d21202998e2375ac03a6f3a3e3b50e1d971f358f9b086f5e`.
- **Mediciones de compilación (con Configuration Cache):**
  - Primera ejecución completa (almacena entrada CC): ~46,9 s.
  - Ejecución consecutiva (reutiliza CC): ~5,7–6,4 s.
  - Sin Configuration Cache (misma condición, todo UP-TO-DATE): ~9,4 s consecutivo.
  - Configuration Cache reduce el coste de configuración; no acelera por sí solo la compilación de Kotlin.
- **Aceptación física básica de la APK:** confirmada por el usuario el 2026-12-24 (instalada y probada; funciona correctamente). APK entregada en `/home/oel/Android/Documents/Andronix/LaserPlan/LaserPlan-BIM3-P2-debug.apk`, con el mismo SHA-256 que la salida de compilación. No constituye validación del kernel.
- BIM-3 P2 permanece abierta. El registro topológico ya está cableado con el kernel y el validador (`95e9051`; las notas anteriores de CI #303/#306 sobre falta de integración son históricas), pero la conexión correcta de identidades de vértices y aristas sigue pendiente de completar y validar; no se habilitan cantidades ni manifold certificado.


### Auditoría correctiva BIM-3 P4 — 2026-12-25

El usuario autorizó corregir código y publicar commits en la rama de PR #12,
sin modificar `main`, sin fusionar y minimizando ejecuciones CI. La PR #12
permanece en borrador. Auditoría del HEAD inicial
`05d8cbced3e1f848378edbec082e5dffc39013e7`:

- La proyección de planta construía perfiles sin `planarGroup` y usaba la ruta
  JTS robusta independiente, a diferencia del arreglo planar exacto de
  `Bim3WallKernel`.
- La selección trazaba cada región de atribución; las fronteras entre regiones
  se convertían en líneas interiores visibles.
- La conexión de cruces múltiples admitía seleccionar solo algunos anfitriones,
  dejando ramas sin dividir dentro del mismo encuentro.

Correcciones preparadas en la rama P4: compartir el arreglo exacto entre kernel
y proyección; mantener separados grupos topológicos distintos aunque sus proyecciones XY coincidan; resaltar
selección sin trazar fronteras internas; exigir todos los anfitriones en un
cruce múltiple. Se añaden regresiones T-034 (Y de 150 mm), T-035 (cruce de tres anfitriones y
atomicidad) y T-036 (grupos con cotas Z disjuntas). Corpus/matriz v6: 129 filas,
93 aprobadas, 31 no implementadas y 5 no aplican.

**Estado de verificación:** todavía pendiente CI del SHA correctivo y prueba
física repetida. No declarar P4 cerrada ni fusionar PR #12 hasta demostrar
ambos criterios.

### 3D: cubo de vistas y selección (2026-12-26, pendiente de aceptación)

- Commit cb5e7bd en `bim/vista-3d`; CI #424 (run 51979439521) correcto en el 2.º intento (el 1.º falló al descargar Robolectric por red).
- Cubo de vistas (caras, aristas, esquinas y arrastre), botón Isométrica y cambio perspectiva/paralela.
- Giro sobre el centro de lo seleccionado o del modelo.
- Selección: posprocesado de Filament activado con tono lineal (causa probable de selección errónea: orden de dibujo sin profundidad; no verificada en dispositivo), margen de toque de 16 dp y propiedades a petición.
- El dibujo 3D no se prueba en CI.
- Corrección (cb5e7bd probado en dispositivo: toque desplazado y giro excéntrico): la causa era que la cámara de dibujo cambiaba altura por profundidad en ojo y objetivo, desde la primera versión 3D. Commit 69bae64, CI #425 (run 51982820777) correcto, con prueba de coincidencia dibujo/toque. Pendiente de aceptación.
- **Aceptado en dispositivo por el usuario (2026-12-26):** vista 3D (69bae64). Unida a `main`.

### Forjados, entrega 1 (2026-12-26, pendiente de aceptación)

- Rama `bim/forjados`, commit 839c5a2, CI #429 (run 52004830755) correcto en el 2.º intento (el 1.º falló al descargar Robolectric).
- Elemento `BimSlab`: punto interior, espesor y cota superior; el contorno es la cara exterior de los muros y los sigue. Formato v13 solo si hay forjados.
- Herramienta «Forjado», dibujo y selección en 3D, propiedades y borrado.
- Sin tipos ni capas, sin huecos de escalera, sin dibujo en planta.
- **Aceptado en dispositivo por el usuario (2026-12-26):** forjados, entrega 1. Unida a `main`.

### Forjados, entrega 2: tipos con capas (2026-12-26, aceptada)

- Rama `bim/tipos-forjado`, commit d138f16, CI #431 (run 52008917619) correcto.
- `BimSlabType`: uso (entre plantas, planta baja, exterior) y capas de arriba abajo; el espesor es la suma. Formato v14 solo si hay tipos.
- Plantillas: unidireccional cerámico y de hormigón, reticular, losa maciza, losa alveolar, forjado sanitario y solera (CEC del CTE v06).
- Peso propio y U (flujo ascendente y descendente); sin U sobre terreno o cámara. Lo que no tiene dato se indica.
- El tipo elegido se recuerda por proyecto.
- Limitaciones: valores orientativos de catálogo; las capas no se dibujan por separado en 3D.
- **Aceptado en dispositivo por el usuario (2026-12-26).** Unida a `main`.

### Pilares, cubiertas, escaleras, huecos y plantas (2026-12-26, pendiente de aceptación)

- Rama `bim/pilares-cubiertas`, commit 3e27d47, CI #434 (run 52014765307) correcto (#433 falló por un parámetro repetido).
- Formato v15 solo si hay elementos o tipos de cubierta.
- Pilar rectangular o circular (hormigón armado o acero). Cubierta plana, a un agua, a dos aguas y a cuatro aguas (esta solo en plantas sin entrantes), con tipos por capas.
- Escalera recta, en L y en U con hueco automático en el forjado superior; avisos informativos de CTE DB-SUA 1. Hueco rectangular manual.
- Plantas: añadir vacía o copiando muros, subir y bajar.
- Limitaciones: los muros no suben hasta la cubierta inclinada; pilares y muros no se recortan entre sí; la cubierta no se dibuja en planta; sin barandillas; los elementos se mueven borrando y colocando de nuevo; no se borran plantas (solo deshacer).
- **Correcciones tras la primera prueba (commit 725e9c8, CI #435, run 52017677676, correcto; pendiente de aceptación):** el pilar se enrasa con la cara exterior al colocarlo o moverlo y recorta los muros; los muros suben hasta la cubierta inclinada (derivado, el dato del muro no cambia); la escalera abre hueco en la cubierta plana que alcanza; pilares, escaleras y huecos se pueden mover en planta; las cotas al tocar ya no se salen del plano.
- **Plantas enlazadas (commit 792a07a, CI #437, run 52023096574, correcto; pendiente de aceptación):** muros y pilares llegan a la planta superior (muro bajo su forjado, pilar hasta su cota) salvo «Altura fija»; una planta nueva deja el espesor del forjado elegido; la cubierta no se genera bajo otra planta; el pilar atraviesa plantas, se ve en sus plantas y perfora forjado y cubierta; «+ Planta» copiando lleva pilares y sube la cubierta. Formato v16 solo si hay alturas fijas. Altura, masa y cortes de plano siguen usando la altura guardada.
- **Aceptado en dispositivo por el usuario (2026-12-26).** Unida a `main`.

### Firma fija de pruebas (2026-12-27, pendiente del secreto)

- Rama `bim/firma-estable`, c44b516, CI #439 correcto. La CI firma Debug con el secreto `LASERPLAN_KEYSTORE_B64` si existe; la clave no está en el repositorio.

### Correcciones de la auditoría (2026-12-27, pendiente de aceptación)

- Rama `bim/correcciones-auditoria`, c3f6a11, CI #442 (run 52031524907) correcto, firmado con la clave fija (huella 95:13…4C:0F).
- Exportar e importar proyectos (`.laserplan`), papelera recuperable (el principal no se borra); editar y borrar plantas; aviso de forjado o cubierta sin contorno; planta y 3D sin recálculos innecesarios; altura en obra del muro y plano de corte con ella; pilares alineados entre plantas se mueven juntos.
- El punto de la auditoría sobre muros con recintos era erróneo: los recintos de la app se definen por un punto y no bloquean. La masa del muro es por m² y no depende de la altura.
- Sin hacer: retirar el editor heredado (requiere autorización) y fijar las acciones de CI por SHA (sin acceso a esos repositorios).
- **Aceptado en dispositivo por el usuario (2026-12-27), con la firma fija.** Unida a `main`.

### Retirada del editor 2D heredado (2026-12-27, pendiente de aceptación)

- Autorizada por el usuario, en la rama `bim/retirar-editor-antiguo`; no se une a `main` hasta que la pruebe.
- Borrados 223 archivos (69.296 líneas): `editor/`, `project/`, `LegacyEditorActivity`, la geometría y persistencia que solo usaban, y sus pruebas; también los textos del editor antiguo en `strings.xml`. Recuperables desde el historial (`b2e0ce5`).
- Acciones de CI fijadas por SHA.
- d97141f, CI #444 (run 52035312670) correcto, con la firma fija.


### Inicio y correcciones de la segunda auditoría (2026-12-27, pendiente de aceptación)

- Rama `bim/inicio-y-correcciones`. No se une a `main` hasta que el usuario la pruebe.
- Pantalla de inicio: continuar, proyecto nuevo, cargar `.laserplan`, abrir recientes (por fecha de guardado) y papelera. «Nuevo objeto paramétrico» visible y desactivado: el editor de objetos está en diseño y sin aprobar.
- Importar crea una identidad de documento nueva y traslada sus preferencias. Las copias importadas antes siguen compartiéndolas.
- Preferencias con sustitución atómica y copia anterior. Aviso y licencia de Filament en los assets. El plano muestra por qué falla.

## Interfaz (2026-12-29, rama `bim/interfaz`, unida a main; aceptada por el usuario en el móvil)

- Aprobado por el usuario. Al primer toque, ficha compacta: hasta tres medidas, «Más», Borrar. Segundo toque o «Más»: ficha completa, con apartados plegados y como máximo un 55 % de la pantalla. Antes un muro abría la ficha completa al primer toque.
- La planta se desplaza si la ficha tapa el muro, hueco o elemento tocado (en 3D la cámara no se mueve).
- Barra: Replanteo, Estructura, Arquitectura, Forjados y Planos. «Cerramiento» pasa a llamarse «Zuncho». Niveles incluye añadir y duplicar; «Cuadros» reúne superficies y pilares. Revisar, Corte y Ajustar, en ⋮. «Unir tramos» está en Encuentros de la ficha del muro.
- La línea fija de estado se sustituye por avisos de 5 s; el estado del guardado se ve en ⋮ y los errores de guardado quedan fijos.
- Sin cambios en el modelo ni en el formato.

### Auditoría de la tanda

- Corregido: texto sin aplicar que pasaba a otro objeto igual; aceptar sin cambios creaba una revisión; la planta se desplazaba al salir el teclado; el forjado se reabría en ficha completa; tocar en 3D con pantalla partida abría la ficha completa; código sin uso (`selectWallAt`, `changeLevel`).
- Pendiente: primera apertura del 3D (~2,6 s); unión en L (sin aprobar); PDF con geometría propia; gestos de arrastre sin pruebas; `BimEditorScreen.kt` supera las 1.200 líneas; 10 avisos menores del compilador; la ficha de cimentación no muestra campos de medida (van en su cuadro); `AGENTS.md` conserva texto histórico.

## Medida del tiempo de la planta (rama `bim/tiempos-planta`)

- La primera visita a cada planta la proyecta cortando la escena 3D; el modelo 3D no se recalcula.
- «⋮ → Ver tiempos» muestra en planta el total y las fases del corte, y aparte los recintos y datos.
- Medido en el móvil (Vivienda Tipo): Nivel 0 1736 ms, de ellos 1022 en fundir muros y capas; apertura 3122 ms, de ellos 2824 en el modelo 3D.
- La pantalla ya no funde muros ni capas: pinta contornos y rellenos de cada pieza cortada. La fusión queda bajo demanda (pruebas y futura exportación). Confirmado en el móvil: Nivel 0 704 ms, cambio de muro 309 ms y uniones correctas (esquinas en punta corregidas).
- Apertura: las uniones de muros de cada planta y los volúmenes de cada muro se calculan en paralelo y se recogen en orden; misma geometría. Medido en el móvil, dos arranques: cálculo 2810 → 2175 y 2188 ms; primera planta 3088 → 2462 y 2455 ms; 3D sin cambios visibles.

### Tanda del 2026-12-29 (pendiente de prueba en el móvil)

Aprobada por el usuario en la rama `bim/tiempos-planta`, sin unir a `main`.

- La APK `debug` no es depurable (`isDebuggable = false`); no admite depurador. Falta medir cuánto mejora.
- «Ver tiempos» separa en «corte» lo que se tarda en cortar y en mirar hacia abajo (sumado de todos los núcleos).
- Esquinas en L por capas como en obra: la fábrica de un muro pasa, la otra llega a tope y acabados y aislamientos doblan la esquina. Pasa el muro que manda; sin elección, el más grueso y luego el más largo. Antes: inglete en todas las capas. Sin cambio de formato. No se ofrece volver al inglete.
- CI #541 correcta (628e466), firma fija. No se pudo descargar la APK desde el entorno para inspeccionar el manifiesto. En la prueba de la CI (modelo sintético): cortar 268 ms y mirar hacia abajo 32 ms, sumados de todos los núcleos.
- Fallo detectado en el móvil con #541: Nivel 0 y Planta 1 perdían las capas. Causa: el corte en escalón dejaba líneas sueltas y JTS fallaba en los encuentros en T; el fallo se ocultaba mostrando los muros macizos. Corregido y con prueba de una planta completa. CI #545 correcta (4fd98c8), firma fija. Las medidas de #541 no valen como referencia.
- Pendiente: el resaltado del muro seleccionado sigue dibujando su huella a inglete; si el reparto en capas falla, la app sigue sin avisar.
- Móvil con #545 (capas correctas): planta real Sótano 1 518 ms, Nivel 0 123, Planta 1 96, Planta 2 43; 3D cálculo 476, apertura 182, carga 138. El total en pantalla sumaba dos veces el corte; corregido en la rama, pendiente de compilar con la próxima tanda.
- Aprobado el 2026-12-29 (17:43): resaltado de selección con la junta por capas; aviso en planta si las capas fallan (antes, muros macizos sin avisar; en 3D sigue sin aviso); categorías de la barra todas visibles. CI #546 correcta (105330f), firma fija; pendiente de prueba en el móvil.
- El usuario prueba la #546 en el móvil (18:22-18:25): resaltado y barra correctos; pide unir a `main`. Pendiente menor: «Planos» y «Ayudas» quedan muy juntas. Siguiente propuesta (sin aprobar): ocultar elementos.

### Ocultar elementos (2026-12-29, rama `bim/visibilidad`, aprobado, pendiente de prueba en el móvil)

- «Ocultar» en la ficha (este elemento o todos los de su tipo), «Visibilidad» en ⋮ por categorías, aviso «Mostrar todo». Sustituye a «Ocultar cubiertas», que no llegaba a verse.
- Solo afecta a la planta y al 3D: no cambia el modelo ni el formato, no se guarda al cerrar la app; recintos, cuadros y PDF no lo usan. El enganche al dibujar sigue usando los nodos de muros ocultos.
- CI #549 correcta (11fb1d1), firma fija.

Aviso de elementos ocultos: el texto inferior tapaba las categorías; ahora es un ojo tachado junto al selector de planta y arriba a la izquierda en 3D, con «Mostrar todo» y «Visibilidad…».
Compilación #550 (1d74786) correcta, APK Debug con la firma habitual. Falta la prueba en móvil.
Ocultar elementos y el ojo: probados en móvil por el usuario y unidos a main (2026-12-29).

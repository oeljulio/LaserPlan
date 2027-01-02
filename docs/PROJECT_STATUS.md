# LaserPlan — Estado del proyecto

Actualizado: 2027-01-02. Solo el estado vigente; el historial está en
`history/PROJECT_STATUS_hasta_2026-12-29.md`. Los pendientes, en el documento
`pendientes-priorizados.md` del proyecto de claude.ai.

## Objetos paramétricos y editor (en `main` desde el 2027-01-02; sin probar en teléfono)

- Herramienta «Objeto» (Arquitectura): 23 objetos de baño, cocina y muebles. Los de pared se apoyan en la cara del muro y se arriman al rincón o al objeto vecino; se mueven, giran, copian y borran.
- Ficha: ancho, fondo, alto, altura sobre el suelo, tipos y «Editar objeto».
- Editor: piezas (cajas, cilindros y contornos) sujetas a un lado, al centro o estiradas; acabados; tipos; vista previa giratoria. Al guardar uno usado se elige cambiar todos o hacer una copia.
- Dibujo en planta derivado de las piezas (lo tapado no se dibuja; lo que está sobre el corte, a rayas).
- Las definiciones usadas y las propias se guardan dentro del proyecto. Formato nativo 43, solo si hay objetos.
- Huecos reales (cualquier pieza puede ser «Hueco» y vacía las anteriores), cilindros tumbados a lo ancho o a lo fondo y contornos libres con puntos rectos o curvos, extruidos en planta, de frente o de lado.
- Fórmulas en posiciones y tamaños de piezas con ancho, fondo, alto y medidas propias (`+ - * / ( ) min max`); las medidas propias se cambian por objeto y por tipo.
- Un objeto «Contra muro» que toca un muro lo sigue al moverlo, girarlo o engrosarlo, también el muro del rincón. No sigue si estaba separado ni si el muro se borra.
- Colocación desde la vista 3D («Objeto»), apuntando al suelo del nivel activo.
- Límites: sin importación todavía; sin superficies de doble curvatura ni revolución; las fórmulas no calculan las medidas generales del objeto; es una parte reducida de D7 (sin revisiones ni huella de contenido).
- Verificación: `215f8e5`, CI 53225194087 (#743) correcta, firma comprobada.

## Conexión con Claude, vistas para inspeccionar (rama `bim/claude-modelar`; sin probar en el móvil, sin unir)

- `ver` admite planta, estructura, cimentación, cubiertas, alzados, sección por dos puntos y 3D. Servidor 0.4.0.
- El 3D lo dibuja la app por software (`BimLinkImage3d`): paralelo, color por tipo de pieza y aristas; permite elegir ángulo, ocultar grupos y encuadrar un nudo. No es la vista 3D de pantalla, y no muestra terreno ni texturas. Solo se ejecuta cuando Claude pide la imagen, fuera del hilo de pantalla. Consumo no medido en el móvil.
- Verificación: `57b88a0`, CI 53282082722 (#750) correcta, firma comprobada.

## Conexión con Claude, entrega 3 «el resto» (rama `bim/claude-modelar`; sin probar en el móvil, sin unir)

- `modelar` añade pilares, vigas, forjados, huecos de forjado, cubiertas, escaleras (libres o encajadas), cimentación y objetos; mover, girar, cambiar medidas y borrar. `tipos` los lista. Servidor 0.3.0.
- Fuera: desagües, barandillas, cerrajería, falsos techos, alicatados, acabados y `ver` en 3D.
- Los pilares se ponen donde se indica, sin alinearse solos a los muros como al tocar.
- Verificación: `8e94380`, CI 53269648466 (#749) correcta, firma comprobada.

## Conexión con Claude, entrega 2 «modelar lo básico» (rama `bim/claude-modelar`; probada por el usuario el 2027-01-02, sin unir)

- Órdenes (`modelar`) para niveles, muros, puertas, ventanas, pasos y recintos; consulta nueva `tipos`. Cada lote entra entero o no entra, usa las validaciones de la app y se revierte con un solo «Deshacer». No se borran niveles.
- «Permitir que Claude modifique», apagado por defecto (añadido sobre el diseño). Antes del primer cambio de cada conexión se guarda una copia del proyecto, «(antes de Claude dd-MM HH:mm)».
- Se rechaza un lote calculado sobre una revisión antigua; un lote repetido no se aplica dos veces.
- Falta: órdenes pendientes 24 h (hoy la llamada caduca a los 60 s), `comprobar`, `ver` en 3D y la entrega 3 (estructura, cubiertas, escaleras y objetos).
- El servidor se publica también desde esta rama (versión 0.2.0).
- Verificación: `964d9c9`, CI 53266107665 (#748) correcta, firma comprobada; servidor, CI 53265797126.

## Conexión con Claude, entrega 1 «solo mirar» (en `main` desde el 2027-01-02; probada y aceptada por el usuario)

- `server/`: buzón MCP para Cloudflare Workers, sin dependencias en ejecución, con OAuth propio de un solo usuario. Puesta en marcha en `server/README.md`. Publicado el 2027-01-02 en `https://laserplan-buzon.oeljulio.workers.dev`.
- App: «Conectar con Claude» en el inicio, apagada por defecto; aviso fijo con «Parar»; clave cifrada en el almacén de Android. Permisos nuevos: internet, servicio en primer plano y notificaciones.
- Consultas `estado`, `listar` y `ver` (planta, sin rótulo, situación ni textos libres). No hay órdenes que modifiquen.
- Pendiente de la entrega 2: copia automática al conectar (antes de que Claude pueda modificar). `ver` no dibuja el 3D.
- Sin verificar: conexión real con claude.ai y comportamiento en segundo plano.
- Verificación: `0a778d3`, CI 53227579011 (#745) correcta, firma comprobada; servidor, CI 53226955025 (8 pruebas).

## Etiquetas (en `main`; probadas y aprobadas el 2027-01-01)

- Herramienta «Etiqueta» en Planos para puertas, ventanas, pilares y recintos: «Una» (se toca el elemento, se arrastra y se suelta), «Todas», «Línea» opcional y código editable.
- Códigos: puertas PT y ventanas V (los del cuadro de carpintería, que deja de usar P para puertas), pilares su nombre, recintos nombre y superficie. Los huecos iguales comparten código.
- Las plantas no rotulan solas puertas, ventanas ni recintos: solo se ven las etiquetas puestas, que siguen al elemento y se mueven, editan y borran (también tocándolas con Seleccionar). Los nombres de recinto se ven además con la herramienta Recinto, y el aviso «sin cerrar» se mantiene. Las plantas de cimentación y estructura conservan sus nombres. Formato nativo 42, solo si hay etiquetas.
- La flecha de pendiente ya existía en la planta de cubiertas en detalle Bajo.
- Los recintos tienen número (correlativo, editable) además de nombre; su etiqueta es un rombo apaisado con solo el número. Los recintos antiguos lo reciben al etiquetarlos.
- Verificación: `5ea8882`, CI 53209207100 correcta, firma comprobada.

## Unificación de vistas, entrega 1 (en `main`; aprobada el 2027-01-01)

CI `53185730574` (#716) correcta sobre `8d8505b`: pruebas, lint y APK Debug con la firma de siempre.

- La pantalla de planta tiene botones de corte (planta, cubiertas, cimentación u otra altura) y de
  detalle (Bajo, Medio, Alto): es la misma proyección editable, sin abrir vistas. Pedido por el usuario.

- Lista «Vistas y planos»: automáticas (plantas, cubiertas, cimentación, estructura por nivel, cuatro
  alzados con nombre según el norte, cuadros, emplazamiento, 3D general) y las del usuario. Láminas
  ofrece las mismas, salvo las 3D.
- Nivel de detalle por vista: Bajo (símbolos de plano), Medio y Alto (proyección del modelo). Los muros
  (macizo, capas, trama) se eligen aparte en Bajo. Formato de láminas 9; los archivos anteriores abren
  en Bajo y sus láminas se ven igual.
- La pantalla y la lámina se dibujan con el mismo código en Bajo, cimentación, estructura y cubiertas.
- Arco de apertura al colocar o elegir una puerta batiente sobre el modelo.

Limitaciones: Medio y Alto aún se ven igual (entrega 2); alzados solo de consulta, sin acotado manual;
en cubiertas solo se eligen las del nivel más alto con cubierta; la cimentación solo se puede poner en
la planta más baja; las vistas 3D todavía no van a láminas.

## Cotas, entrega 1 (en `main`; probada y aprobada el 2027-01-01)

CI `53201487040` (#722) correcta sobre `1110907`: pruebas, lint y APK Debug con la firma de siempre.

- Dos botones, «Elemento» (predeterminado) y «Puntos». Adivinar cuál se quería por el sitio tocado no
  funcionó con el dedo (probado por el usuario el 2027-01-01).
- Elemento: tocar un muro lo acota entero con sus huecos; un hueco, su anchura y lo que hay a cada lado;
  un pilar, su posición a los ejes o, sin ellos, a los muros. No repite cotas ya puestas.
- Puntos: dos puntos o líneas y la línea de cota; se encadenan y «Listo» termina.
- La línea de cota sigue al dedo y se fija al soltar, en los dos modos; «Listo» la deja donde salió.
- Mismo formato de proyecto.
- Falta: el resto de cotas (entre muros con un toque, forjado, cubierta, escalera) y acotar en alzados.

## Rango «Desde, Corte, Hasta», cubiertas y menús (en `main`; aprobado el 2027-01-01)

CI `53191164348` (#718) correcta sobre `bc9ec0f`: pruebas, lint y APK Debug con la firma de siempre.
Sustituye lo dicho arriba sobre los botones de corte.

- Cada planta nace con su rango. El botón «Corte 1,20 m» (o «Rango» en cubiertas y cimentación) abre un
  alzado táctil con «Desde», «Corte» y «Hasta», sin cruces entre ellas, números exactos y «Restablecer».
- Lo que queda sobre «Desde» o bajo «Hasta» no se dibuja ni se selecciona; si el rango se cambió a mano,
  un aviso lo cuenta y lo recupera. La cimentación deja de enseñar muros que arrancan sobre el suelo.
- Vistas con alturas propias: formato de láminas 10. Sin cambiarlas se escribe como antes.
- Cubiertas en Medio y Alto: superficies con color y un tono por faldón, sin contornos ni anotaciones.
  Bajo sigue siendo el plano técnico.
- Menú de niveles: Cubiertas, plantas con su cota y Cimentación. Fuera «Bajar/Subir», «Vistas y planos…»
  y «Plano de corte» del menú ⋮.

Limitaciones: las alturas puestas a mano son fijas respecto al suelo de su planta (solo lo automático
sigue a las referencias); el color de las cubiertas es solo de pantalla, las láminas no cambian.

## Fase 2, forma de las piezas: pendientes de azotea, entrega 1 (en `main`; probada por el usuario el 2027-01-01)

- Ficha de la cubierta plana: «Pendientes automáticas», con la pendiente del paño más largo (2 %) y el
  hormigón en el sumidero (30 mm). La losa no cambia; la capa `hormigon-pendientes` pasa a espesor variable
  hasta un borde a nivel. 3D y sección. Formato 41 (solo si se activa).
- Recogen agua los sumideros (varios, con limatesa) o un canalón solo. Sin ellos, o sin capa de pendientes,
  la cubierta sigue plana y se avisa. Avisos de paño > 5 % y sumidero a menos de 500 mm.
- Peto, barandilla, remonte y umbrales se miden desde el pavimento que resulta. Las bajantes de los
  sumideros se ajustan en el mismo paso.
- Falta: planta de cubiertas con flechas y limas (entrega 2). Sin cubrir: canaletas, entrantes que no se ven
  desde el sumidero, juntas de dilatación y número de sumideros.

## Ramas

- `main`: todo lo de este documento salvo lo indicado como no unido. El push de código a `main` ya lanza la CI: no lanzarla además a mano.
- Ya unidas a `main`, se pueden borrar: `bim/conexion-claude`, `bim/editor-objetos`, `bim/3d-pilares`, `bim/cotas`, `bim/etiquetas`, `bim/pendientes-azotea`, `bim/vistas-unificadas`.

## Nudo pilar-zuncho y maqueta de uniones (en `main`; probado en el móvil)

- El zuncho que llega bajo el forjado o la cubierta pasa continuo y el pilar, también lo que sobresale del muro, acaba bajo él. Solo cambia el dibujo: alturas y volúmenes de la ficha, igual.
- Un zuncho más bajo que la cabeza del pilar (peto) sigue muriendo contra sus caras.
- `BimBenchyTest` genera la maqueta de uniones (proyecto importable) y deja el archivo en su salida.

### Petos y uniones (aprobado el 2027-01-01)
- Albardilla con 10° hacia la cubierta (CTE DB-HS 1, 2.3.3.7) y goterón a 2 cm del paramento; la altura del peto se mide al borde alto. Alternativa «Enfoscado», sin vuelo. Predeterminado: albardilla en petos nuevos; los petos sin remate existentes no cambian. Formato 40 solo si se usa «Enfoscado».
- Cubierta plana: el forjado se dibuja como hormigón, el peto arranca de él y las capas mueren contra el peto.
- Uniones: los dos muros principales (más altos; a igualdad, más gruesos) cierran su esquina y los demás mueren contra sus caras, solo si no se pierde volumen. La referencia de volumen de `Bim3AdversarialCorpusTest` incorpora esa regla.
- Verificado: CI #701 (run 53151344246, commit `024f4f2`) en verde, firma correcta. Incluye el cierre del muro bajo cubierta sobre el pilar (visto en el móvil el 2027-01-01) y del peto bajo que subía por la esquina hasta el tejado. Probado en el móvil y unido a `main` el 2027-01-01.

## Pie del pilar y solera (en `main`; aprobado el 2027-01-01)

- El solado y el mortero ya no dejan una lámina sin espesor delante de muros y pilares, ni una raya a cota de piso terminado que los cruce.
- La solera usa los contornos de muro con la unión recortada: ya no asoma en el chaflán.
- Pendiente de decidir: junta perimetral de 3 cm en la solera (no modelada).
- Verificado en CI #703 (`a3138ff`); probado en el móvil por el usuario; unido a main el 2027-01-01.

## Modelar en 3D, entrega 3: pilares (en `main`; probada en el móvil)

- Botón «Pilar» en 3D: un dedo apunta al suelo de la planta activa y al soltar se coloca, con los mismos imanes que en planta. Dos dedos desplazan y acercan; se gira con el cubo.
- Se ve el pilar antes de soltar y a trazos con qué pilares queda alineado. Con la vista casi de canto no coloca y lo avisa.
- Mientras tanto se apartan las plantas superiores y la cubierta; no cambia el modelo. Sin cambio de formato.
- Verificado: CI #705 (`cc04314`) en verde, firma habitual.

## Modelar en 3D, entrega 4: muros (en `main`; probada en el móvil)

- Botón «Muro» en 3D: se apunta al suelo de la planta activa y cada punto se fija al soltar, con los imanes, la longitud en vivo, el tipo, el eje o cara, «Encadenar» y la longitud fija de la planta.
- Antes de soltar se ve el muro con su grosor y sus 2500 mm de altura, y la guía de alineación.
- En un proyecto vacío la vista mira el suelo de la planta para poder empezar (muros y pilares).
- Verificado: CI #707 (`c2633be`) en verde, firma habitual. Probadas por el usuario y unidas a `main` el 2027-01-01.

## Visibilidad y plano de corte (en `main`; probado en el móvil el 2027-01-01)

- «Visibilidad»: plantas enteras, ejes y niveles en 3D, y lista de lo ocultado a mano con «Mostrar» por fila.
- Botón «Caja» en 3D para mostrar u ocultar la caja sin quitar el recorte.
- Altura de corte propia de cada planta y de cada vista guardada. Las que no tienen una usan la general, así que lo existente no cambia.
- Formato de láminas 8 (solo si se usa lo nuevo); los archivos anteriores se leen igual.
- Límites: ejes y niveles se dibujan por encima del modelo, sin taparse con él; los ejes, en la planta activa.

## Modelar en 3D, entrega 2: puertas, ventanas y pasos (en `main`; probada en el móvil)

- En 3D, botones «Puerta», «Ventana» y «Paso». Un dedo apunta a la cara de un muro (mira por encima del dedo) y coloca al soltar; dos desplazan y acercan; se gira con el cubo.
- Contorno del hueco sobre el muro con las distancias libres a cada lado. La puerta abre hacia la cara que se toca.
- Al colocar se ocultan temporalmente las plantas superiores, las cubiertas y los falsos techos (`BimCreationView`).
- Límites: solo muros de la planta activa; sin lupa; las medidas exactas se escriben después, en la ficha.

## Modelar en 3D, entrega 1: mover con precisión (en `main`)

- Giro: ya no busca en todo el modelo al empezar a arrastrar; solo si el dedo está sobre lo seleccionado (`BimOrbitCamera.touches`). Causa deducida del código, sin medir en el teléfono.
- Al mover en 3D: guías de alineación, posición de partida a trazos, medida en la barra superior y «Movido N mm» editable.
- «Movido N mm» también para muros desplazados (2D y 3D).
- Límites: sin lupa en 3D; tocar en vacío para deseleccionar no se ha acelerado.

## Mejora táctil, tanda C (en `main`)

- Barra: nuevas categorías «Pluviales» y «Cerrajería»; las categorías se deslizan y miden 48 dp; «Ayudas» queda fija.
- Ficha compacta: botón «Tipo» (muro, hueco, forjado y objetos con tipos guardados en el proyecto).
- «Copiar»: huecos a lo largo de su muro y objetos en cuatro direcciones, con separación y número de copias (1–50).
- «Varios» (solo en planta 2D): elegir objetos tocando, moverlos o copiarlos juntos. Un solo Deshacer.
- `BimCopies` en `:geometry`; no cambia el formato de archivo.
- Límites: no se copian ni se agrupan muros, forjados, cubiertas, techos ni alicatados; los huecos no entran en grupos; las copias no llevan zapatas ni huecos de forjado.
- El punto «ocultar asas de estirar en pilares con tipo» no requirió cambios: los pilares no tienen asas de estirar.

## Mejora táctil, tanda B (en `main`)

01-01-2027. CI #672 (`608b745`) correcta, APK Debug (artefacto `18370827878`) con la firma habitual.
Corregida tras la primera prueba del usuario, probada de nuevo y unida a `main` el 01-01-2027 (`9317cb8`);
CI #673 correcta y firma habitual. No cambia el formato de archivo.

- Lupa al arrastrar objetos y tiradores de muro en la planta.
- Mientras el dedo está en el plano, las medidas ocupan la barra superior; al soltar, «Movido N mm ✎»,
  junto a la ficha, permite escribir la exacta (objetos y huecos; los muros siguen con su ficha).
- Las cotas se dibujan apartadas del objeto y de sus tiradores; tocar una abre directamente el teclado.
- Teclado numérico propio, bajo y sin oscurecer el plano, con ±10 y ±100 en las medidas en milímetros.
- Toque con dos dedos en la planta: cancela lo empezado o deshace; se desactiva en el menú. No actúa en 3D
  ni con las herramientas de ejes, contorno o área.

## Mejora táctil, tanda A (en `main`)

31-12-2026. CI #666 (`87f1a4e`) correcta, APK Debug (artefacto `18364013084`) con la firma habitual.
Probada en el móvil por el usuario y unida a `main` el 31-12-2026 (`3a5df84`); CI `53052005078` correcta y
firma habitual. No cambia el formato de archivo.

- Un toque junto a un muro (hasta 12 dp de su cara) lo selecciona, también dentro de una estancia.
- Solo se arrastra lo seleccionado (y la escalera recién puesta por el asistente); lo demás desplaza el plano.
- La selección se conserva al pasar de 2D a 3D y al revés.
- Con varias cosas bajo el dedo aparece «Hay N aquí» para elegir.
- Pendientes: tandas B, C y D.

Entregas 3 y 4 unidas a `main` el 31-12-2026 (`90cb125`), CI `53048536675` correcta y firma habitual.

## Tipos de falso techo y alicatado (en `main`)

Entrega 4 y última de la fase de tipos (31-12-2026). Parte de `bim/escaleras-barandillas`. CI #664
(`d98440f`) correcta, APK Debug (artefacto `18362833012`) con la firma habitual. Pendiente de
prueba en el móvil.

- Falso techo: el tipo fija acabado y placa; altura, contorno, trampillas y faldón son de cada pieza.
- Alicatado: el tipo fija el espesor; estancia y altura son de cada pieza.
- El techo exterior («Sin muros») no toma el último tipo de los interiores.
- Formato 39, solo si el proyecto tiene estos tipos. Una APK anterior no lo abre.

## Tipos de escalera, barandilla y puerta de cerrajería (en `main`)

Entrega 3 de la fase de tipos (31-12-2026). CI #663 (`7a3d9ab`) correcta, APK Debug (artefacto
`18363287619`) con la firma habitual. Pendiente de prueba en el móvil.

- Escalera: el tipo fija ancho, huella, losa, altura libre y uso; contrahuellas, desnivel, forma,
  giro, meseta y hueco son de cada pieza. El asistente respeta el ancho del tipo.
- Barandilla y pasamanos: clase, altura, barrotes, separación y barandal.
- Puerta de cerrajería: alto, hojas y relleno; el ancho es el del trazado.
- Crear, editar (todas o solo esta), duplicar, borrar sin usar, plantillas y biblioteca.
- Cambiar el uso desde el asistente de escalera la deja sin tipo.
- Formato 38, solo si el proyecto tiene estos tipos. Una APK anterior no lo abre.

## Tipos de pilar y viga (en `main`)

Entrega 2 de la fase de tipos, aprobada el 31-12-2026. CI #661 (`ba60039`) correcta, APK Debug
(artefacto `18358689326`) con la firma habitual. El usuario dio la prueba por buena («está perfecto») y se unió a `main` el
2026-12-31, a petición suya.

- Tipo de pilar: forma, medidas y material. Tipo de viga: ancho, canto y material. La pieza conserva
  posición, giro, altura, extremos, cotas y desfase. El núcleo comprueba que coinciden.
- En la ficha: elegir, plantillas, «Crear tipo con estas medidas», editar (cambiar todas o crear otro
  para esta), duplicar, borrar sin usar y biblioteca. Las piezas nuevas salen con el último tipo usado.
- Formato 37, solo si el proyecto tiene tipos de sección. Una APK anterior no lo abre.
- La biblioteca con tipos de pilar o viga tampoco la abre una APK anterior.

Límites: las asas de cota de un pilar con tipo siguen visibles y al usarlas se avisa de que la
medida la fija el tipo; traer un tipo de la biblioteca a una pieza son dos pasos de «Deshacer».

## Biblioteca de tipos (en `main`)

Aprobado el 31-12-2026 (entrega 1 de la fase de tipos). CI #656 (`0171b80`) correcta, APK Debug
(artefacto `18357883024`) con la firma habitual. El usuario la probó en el móvil («todo funciona
bien») y se unió a `main` el 2026-12-31, a petición suya. En `main` (`e08742f`) la CI #657 fue correcta, con la misma firma.

- Biblioteca común de tipos de muro, forjado o cubierta, puerta y ventana, con sus materiales. El
  proyecto guarda su copia. Se exporta e importa como `.laserlib` (mismo formato que un proyecto).
- Lo que choca se pregunta: conservar, guardar las dos o reemplazar.
- Al guardar un tipo usado por varias piezas: cambiarlas todas o crear otro para la seleccionada.
- «Crear tipo» desde una puerta, ventana, forjado o cubierta sin tipo (el forjado, con una capa de
  hormigón armado). El formato de proyecto no cambia: el 37 previsto queda para la entrega 2.

Límites: añadir desde la biblioteca a una pieza seleccionada son dos pasos de «Deshacer»; la
biblioteca se pierde al desinstalar si no se exporta.

## Vivienda de prueba: cinco añadidos (en `main`)

En `main` desde el 2026-12-31. CI #648 verde en `97f9464`, APK Debug firmada. El usuario probó en el móvil la
compilación #647 y la dio por buena salvo la albardilla recortada sobre el canalón, corregida en
#648 y pendiente de ver.

- Contraventanas de lamas y puertas o ventanas de lamas, como opción del tipo de hueco (formato 35).
  No se comprueba el choque de las hojas abiertas.
- Petos con albardilla, correa, pilaretes y enfoscado, como datos de la cubierta. Se activa en la
  cubierta con peto. El grosor total sigue siendo de 15 cm.
- Rebosadero de peto, pieza nueva en «Forjados y cubiertas». El tubo cruza el peto sin taladrarlo.
- Con forjado sanitario, la losa de la escalera de esa planta baja 15 cm de grueso hasta la zapata
  o la solera. Es automático.
- Casa de prueba: solera del patio a -0,20 (43,8 m²; el plano dice 43,96), su sumidero, pavimento de
  planta alta y fachadas de calle y este, que tenían las capas del revés. El imbornal lateral se añadió
  después (ver acabados).

## Acabados y drenaje (en `main`)

Aprobado el 31-12-2026. Falsos techos (por estancia o contorno, horizontales o inclinados 7 cm
bajo la cubierta, con trampillas y faldón de bloque), alicatados con huecos descontados,
canaleta con rejilla y cazoleta empotrada en cubiertas planas con lámina declarada. Formato 36.
CI #653 (`0713354`) en verde, 519 pruebas; probado por el usuario en el móvil el 2026-12-31.

Límites: sin perfiles ni cuelgues del falso techo ni rastreles del friso; sin jambas alicatadas;
el falso techo inclinado solo sigue cubiertas inclinadas; no se comprueban choques entre techo,
ventanas y contraventanas; en 2D solo se marcan trampillas y alicatado (el techo se selecciona en
3D o tocando la estancia con su herramienta).

Alicatado de la vivienda a 2,30 m: 76,90 m² (cocina 21,91, lavadero 10,51, aseo 9,69, baños 16,38
y 18,41). La medición del proyecto da 61,45 m² a 2,20 m y no incluye el segundo baño.

## Forjado sanitario (en `main`, `a549917`)

- Se activa en «Cimientos». De la cota de planta hacia abajo: suelo, losa, rasillón, correa, tabiques
  palomeros a matajunta y solera; muro perimetral hasta la cimentación. Los muros apoyan en la losa.
- Rejillas con conducto acodado en el muro, con el botón «Rejilla»; se quitan en «Cimientos».
- Comprueba los 10 cm²/m del CTE DB HS6 y avisa de la relación de HS1 V1. No comprueba la posición
  en paredes enfrentadas ni la separación entre aberturas. Sin cálculo estructural.
- No resuelve el paso de instalaciones por la cámara.
- Vivienda de prueba: cámara 52 cm (memoria; los planos dicen 53), solera a -0,85, cuatro rejillas.
  El hueco de 15 cm entre bloques y las cotas de las rejillas son supuestos.

## Cerrajería

- Barandilla de barrotes libre o sobre escalera, pasamanos y puerta exterior de una o dos hojas
  (formato 33), categoría «Cerrajería». En la barra: «Forjados y cubiertas» → Barandilla y Verja.
- Avisos del CTE DB SUA 1 sin bloquear. Sin cálculo resistente, herrajes, anclajes ni recorte contra
  muros o pilares. En escaleras en L o U hay un tramo por tiro, sin continuidad en la meseta.
- Las láminas dibujan el barrido de las hojas; la planta cortada del 3D muestra la puerta cerrada.
- Vivienda de prueba (PC-15, PA-04): barandilla B-1 2,80 × 0,85 m, portón P-E 2,30 × 1,40 m con
  hojas 1,30 + 1,00 m y pasamanos a 1,00 m. Relleno ciego y sentido de apertura son supuestos.

## Caso de referencia

- Zapatas rectangulares, descentradas y combinadas, cota de cimentación, riostras a mano con
  desvío lateral y vigas inclinadas (formato 28).
- `BimReferenceHouseTest` modela la vivienda publicada en RIULL (915/36969). Zapatas 6,520 m³
  (proyecto 6,52); riostras 5,01 (5,03); pilares desde zapata 4,23 (3,94).
- Pluviales reales (formato 31), categoría «Instalaciones · Pluviales»: sumidero, canalón con
  pendiente que abre la cubierta y bajante con quiebro; planta de cubiertas. Sin cálculo
  hidráulico, rebosadero ni hueco en forjados al paso del tubo. Parrilla Ø200 y fondo de canalón
  100 mm son valores de partida, el proyecto no los da.
- Con tipo por capas, el canalón apoya en la cara resistente y no entra en vigas; el peto de
  faldón arranca del forjado (vivienda: +6,40, sin albardilla). Los pilares ya no se trocean con
  piezas que no los tocan.
- El canto del forjado bajo el peto se dibuja como hormigón, el fondo del canalón es plano y la
  zapata corrida y la limpieza se dibujan sin juntas.
- Hormigón de limpieza y zapata corrida bajo muro (formato 32), editable desde el muro. Muro del
  solar según PC-10 (13 + 8 + 3 m, pilaretes, correa): zapata corrida 5,75 m³ (proyecto 6,00),
  limpieza 3,58 (2,46 + 1,20). Los 1,60 m de las medianeras son un supuesto.
- Límites vistos al modelar: sin forjado sanitario sobre cámara, persianas, ni albardillas.
- Corregido: las vigas planas bajo un forjado sin tipo quedan dentro de su canto (en proyectos
  existentes suben ese canto), y un muro de altura automática que asoma sobre el apoyo de un
  faldón, dentro de su espesor, sube hasta él; la junta entre ambos ya no se dibuja y los
  rótulos de recintos no se pisan. Un pilar que acaba bajo la teja ya no abre muesca en el
  faldón: solo lo atraviesa si asoma por encima (no hay opción por pilar para elegirlo). Pendiente: la planta «Cubierta» no muestra un faldón
  asignado a la planta inferior.
- Dos recrecidos en línea no dibujan junta entre sí. Sin ventana de lamas (se modela como fija).
  Si una viga apoya en la cabeza de un hueco (5 cm o menos) no se crea dintel, y los dinteles se
  recortan también con las vigas de cotas propias a nivel. Las inclinadas siguen sin contar.
- Meseta de arranque: primer peldaño macizo de fondo editable (formato 29). Los muros cuyo eje
  pasa bajo una escalera se recortan solos contra su losa.
- Nudos de vigas con cotas propias: llegan a la cara exterior del pilar, se funden entre sí y el
  pilar acaba contra su cara inferior (baja o sube hasta 6 cm sin cambiar el modelo). Límites:
  solo estas vigas forman nudos.
- Las riostras sobre su zapata acaban en el eje del pilar. Las vigas tienen desvío lateral
  editable (formato 30) y en extremos sobre pilar llegan hasta su cara. Las vigas con cotas
  propias recortan la cubierta inclinada y los muros que tienen debajo.
- CI #624 `52873822501` sobre `2966b89` correcta, APK Debug y firma comprobadas: lindero como línea
  fina de 6 cm a inglete (era la «franja» de fachada); muros bajo viga o escalera descuentan los
  pilares (eran las manchas, con prueba que lo vigila); aristas adelantadas hacia la cámara contra
  las rayas discontinuas; P4-P6 altos de 25×25 en el eje 6025 (dato de la vivienda).
- CI #625 (`a602508`, aprobado): el pilar de abajo llega a la cara resistente del forjado (la viga
  queda entera en el nudo) y el de arriba arranca ahí, sin subir hasta el piso terminado; la ficha
  muestra la «Altura en obra».
- Pendiente de confirmar en el móvil: manchas, rayas, bloques y encuentro pilar-viga.

## Cotas

- Se enganchan a puntos (muros, huecos, pilares, escaleras, contornos, cruces de ejes) y a
  líneas (cara o eje de muro, eje de replanteo, borde). A una línea miden a escuadra; entre
  dos paralelas, su separación.
- Se ve la cota completa al apuntar; la primera de cada cadena se coloca con un tercer toque.
- Al cambiar el número se mueve el extremo de menor rango (ejes nunca; luego pilares, muros y,
  por último, puertas, ventanas, escaleras, huecos y contornos); la flecha elige el otro.
- Formato 25 solo si hay una cota del tipo nuevo; una APK anterior no abre ese archivo.
- Límites: no se enganchan vigas ni zapatas; la anchura de una escalera se cambia en su ficha.

## Niveles

- La cota de una planta es el piso terminado; la de estructura se deduce de las capas del
  forjado y no se guarda. Cuadro «Niveles» con azotea, alero y cumbrera calculados.
- Los muros nuevos arrancan del forjado; los existentes no cambian. Se elige en la ficha del
  muro (también para todos los de su tipo). Se guarda en cada muro (formato 26).
- La altitud del 0,00 se guarda con el cajetín, en las preferencias del proyecto: **no viaja
  al exportar**.
- Las cantidades y alturas de muro siguen contando desde el piso terminado.
- CI #575 `52769401524` correcta sobre `c4e68f7`, APK Debug (artefacto `18248697355`) con la
  firma habitual.

## Secciones y alzados

- Vistas → Nueva vista → «Sección…» o los cuatro alzados. Salen del modelo 3D: corte relleno,
  caras ordenadas de lejos a cerca, líneas de nivel y cadena de cotas entre pisos terminados.
- Se colocan en láminas y PDF; las plantas marcan las líneas de sección.
- Límites: solo se ven (no se acota a mano ni se edita desde ellas); carpinterías sin marcos en
  alzado; sin terreno (en los alzados lo que hay bajo la cota 0 va en discontinua); sin tramas de material;
  sin prueba de pantalla.
- CI #578 `52774902383` correcta sobre `80779fb`, APK Debug (artefacto `18250882778`) con la
  firma habitual. Ocultación comprobada por puntos con cubiertas a una, dos y cuatro aguas sobre
  una caja simple.

## Qué hace la app

- Proyectos: crear, abrir, papelera, exportar e importar.
- Replanteo: ejes y plantas, también bajo rasante.
- Estructura: cimentación y zapatas, pilares, vigas, zunchos y datos estructurales sin cálculo.
- Arquitectura: muros por tipos y capas, puertas, ventanas y pasos, recintos.
- Forjados, cubiertas planas e inclinadas, petos, barandillas, escaleras y huecos.
- Planta cortada del 3D, vista 3D (Filament), ocultar por elemento o categoría.
- Cotas, etiquetas, textos y áreas; plano de planta y PDF a escala.
- Lista de vistas; cada vista se edita sobre la planta real, con su recuadro ajustable,
  su escala, sus ocultos y sus cotas y notas.
- Láminas A4–A1 con cajetín, norte, escala gráfica y cuadros de carpintería y pilares.

## Interfaz compacta

Barra superior con proyecto y planta juntos, herramientas en una fila, ficha reducida con
iconos, panel inferior que se aparta al dibujar y pantalla de inicio nueva.

## Emplazamiento

- Replanteo · Parcela: datos de ubicación, norte, parcela (GML del Catastro, lados con acimut o
  coordenadas) y terreno (CSV x, y, z).
- En 3D la parcela se pinta sobre el terreno, con contorno, curvas de nivel y relieve.
- El cuadro de sección muestra la planta real y la planta del editor marca los cortes.
- La parcela se dibuja en planta; el terreno en 3D (se oculta en Visibilidad) y como perfil en
  secciones y alzados; lámina «Emplazamiento» con parcela, huella, curvas y norte.
- El GML se prueba con una parcela real (`7589316CS7478N`, 913 m² oficiales; CI #591).
- Límites: sin probar con parcelas de varios contornos o con huecos reales; se
  ignora la convergencia de cuadrícula UTM; los huecos interiores de una parcela no se
  importan; el terreno cubre la envolvente de los puntos, sin líneas de rotura ni
  desmontes; una parcela hecha por lados no gira si el norte se cambia después; los alzados
  separan lo enterrado en la cota 0, no en la línea del terreno.

## Recorte 3D

- Botón «Recorte» en la vista 3D: caja sobre todo el edificio, lo seleccionado o una planta, con
  las seis caras arrastrables (pasos de 50 mm). Lo cortado se cierra con cara oscura; el corte se
  calcula al soltar. No cambia el modelo.
- «Terreno solo en la parcela»: recorta el dibujo del terreno y las curvas; no borra puntos.
- «Guardar como vista 3D»: cámara, caja, terreno y ocultos, en la lista de Vistas.
- CI #594 `52817971679` correcta sobre `9cafe89`, APK Debug (artefacto `18268617229`) con la
  firma habitual. Probado en el móvil por el usuario.
- Límites: las vistas 3D no se colocan en láminas; el modelo 3D se sigue calculando entero; el
  ahorro de recursos no está medido.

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

### Revisión de la casita en todas las vistas (2027-01-02)

Corregido en `a76b286` (CI #751 correcto, firma verificada; servidor 0.4.1; sin probar en el móvil):

- La cubierta creada desde el chat con peto no llevaba albardilla.
- Las listas enviadas como texto se rechazaban o se ignoraban (`desde`, `hasta`, `ocultar`, `centro`).
- Los rótulos salían cortados en las imágenes de vistas.

Observado y sin corregir:

- La sección no muestra cortadas las capas de la cubierta sobre el hormigón (causa por confirmar).
- Los alzados dibujan puerta y ventanas sin marcos ni hojas en la imagen generada.
- Rótulos de estructura y cimentación montados sobre las líneas.
- En la casita de prueba no hay solado y los frentes de pilares y vigas quedan sin forrar.

### Selector de todas las vistas (2027-01-02, aprobado: opción A)

En `bim/claude-modelar`, `a29c16b`, CI #757 correcta; sin probar en el móvil y sin unir.

- El selector de la barra superior abre la lista de todas las vistas: cubiertas, plantas, cimentación, estructura, alzados, secciones, 3D, cuadros y propias. También con una vista abierta.
- Un toque abre; mantener pulsado o «⋮» permite nombrar, duplicar, borrar o poner en lámina. «+ Vista» de las láminas sale agrupado igual.
- «Vistas» deja de estar en «Planos».
- Corregido un fallo anterior: abrir o renombrar una vista automática que no estaba en ninguna lámina no hacía nada.
- Límite: alzados y secciones solo se consultan.

## Alzados y secciones en la pantalla principal (2027-01-02, aprobado)

Aprobadas tres entregas en `bim/claude-modelar`: (1) trabajar en ellos, (2) editar con el dedo y (3) anotar.

Entrega 1 (`761d1cd`, CI #758 correcto, APK Debug con la firma fija): los alzados y secciones se abren en la
pantalla principal desde el selector o desde una lámina, con título, Deshacer/Rehacer y escala. Un toque elige
el elemento (`BimElevationBuilder.pick`), lo resalta (`outline`) y abre su ficha; lo oculto se guarda en la
vista. Sin cambios de formato ni de MCP. Pendiente de prueba en el móvil.

Unida a `main` (`270e0a8`) y probada en el móvil por el usuario.

Entrega 2, junto con el MCP (en `bim/claude-modelar`, sin unir): en el alzado o la sección se arrastra una
puerta o ventana ya elegida (en horizontal por su muro, y en altura si es ventana, en pasos de 10 mm; con
dos dedos se cancela), se colocan puertas, ventanas y pasos tocando un muro visto de frente y el botón
Niveles cambia las alturas de planta. El arrastre solo guarda si el hueco cabe. Pendiente de prueba en el móvil.

MCP (misma entrega, servidor 0.5.0 publicado desde la rama): órdenes `desague`, `barandilla`, `cancela`,
`falso_techo`, `alicatado`, `ejes`, `mover_eje`, `borrar_eje`, `quitar_ejes` y `borrar_nivel`;
`cambiar_elemento` y `listar` cubren las piezas nuevas; consulta `revisar` con los avisos de obra y los
recintos sin cerrar. Los desagües se crean con la misma función que al tocar (`BimDrainagePlacement`).
No hay un «acabado» aparte: son falsos techos, alicatados y las propiedades de cubiertas y objetos.

Fallo abierto: en las pruebas automáticas, Compose no queda en reposo con el cuadro «Niveles» abierto,
también desde la planta (que no cambió). Prueba `theLevelDialogOpensAndClosesFromThePlan` desactivada;
causa por hallar.

Conexión que no se rinde (2027-01-02, aprobado): si el servidor no responde, la app reintenta sola (hasta
cada minuto) y lo dice en el cuadro, la pantalla de inicio y el aviso. Motivo: con DIGI, la conexión a la
dirección de Cloudflare del servidor (188.114.96.5) caducaba; coincide con los bloqueos ordenados durante
los partidos de LaLiga. Si conviene otro alojamiento está en estudio, sin decidir.

Puente (2027-01-02, aprobado): `puente/` en Google Cloud Run, proyecto `laserplan`. La app lo usa solo si el
buzón no responde y vuelve al directo cada diez minutos. Publicado el 2027-01-02 (`870f6f2`, permiso dado por
el usuario; responde 401 sin clave y 404 fuera de `/app`). Pendiente de probar con la app durante un bloqueo.

Pendiente: entrega 3 (cotas, niveles y textos, con ampliación del formato y órdenes del MCP).

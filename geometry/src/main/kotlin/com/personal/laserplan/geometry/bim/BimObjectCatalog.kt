package com.personal.laserplan.geometry.bim

/**
 * Objetos habituales en obra. Están hechos con las mismas piezas y anclajes que ofrece el
 * editor, así que cualquiera se puede abrir, copiar y cambiar.
 */
object BimObjectCatalog {
    private fun from(a: Int, size: Int) = BimSpan(BimAnchor.START, a.toDouble(), size.toDouble())
    private fun to(a: Int, size: Int) = BimSpan(BimAnchor.END, a.toDouble(), size.toDouble())
    private fun mid(shift: Int, size: Int) = BimSpan(BimAnchor.CENTER, shift.toDouble(), size.toDouble())
    private fun fill(start: Int = 0, end: Int = 0) = BimSpan(BimAnchor.STRETCH, start.toDouble(), end.toDouble())

    private fun box(name: String, x: BimSpan, y: BimSpan, z: BimSpan, finish: BimPartFinish) =
        BimObjectPart(name, BimPartShape.BOX, x, y, z, finish)

    private fun round(name: String, x: BimSpan, y: BimSpan, z: BimSpan, finish: BimPartFinish) =
        BimObjectPart(name, BimPartShape.CYLINDER, x, y, z, finish)

    /** Hueco de caja o cilindro: vacía las piezas que van antes. */
    private fun hollow(
        name: String, x: BimSpan, y: BimSpan, z: BimSpan, shape: BimPartShape = BimPartShape.CYLINDER
    ) = BimObjectPart(name, shape, x, y, z, BimPartFinish.CERAMIC, void = true)

    private fun define(
        id: String, name: String, category: BimObjectCategory, mount: BimObjectMount,
        width: Int, depth: Int, height: Int, parts: List<BimObjectPart>,
        elevation: Int = 0, types: List<Triple<Int, Int, Int>> = emptyList()
    ) = BimObjectDefinition(
        "cat:$id", name, category, mount, width.toDouble(), depth.toDouble(), height.toDouble(),
        elevation.toDouble(), parts,
        types.map { (w, d, h) -> BimObjectType("$name ${w / 10}×${d / 10}", w.toDouble(), d.toDouble(), h.toDouble()) }
    )

    private fun legs(height: BimSpan, inset: Int, side: Int) = listOf(
        box("Pata trasera izquierda", from(inset, side), from(inset, side), height, BimPartFinish.WOOD),
        box("Pata trasera derecha", to(inset, side), from(inset, side), height, BimPartFinish.WOOD),
        box("Pata delantera izquierda", from(inset, side), to(inset, side), height, BimPartFinish.WOOD),
        box("Pata delantera derecha", to(inset, side), to(inset, side), height, BimPartFinish.WOOD)
    )

    /** Mueble bajo de cocina: zócalo, cuerpo, frente y encimera. */
    private fun baseUnit(extra: List<BimObjectPart>) = listOf(
        box("Zócalo", fill(), fill(0, 60), from(0, 100), BimPartFinish.DARK),
        box("Cuerpo", fill(), fill(0, 20), fill(100, 40), BimPartFinish.WHITE),
        box("Puerta", fill(2, 2), to(0, 18), fill(102, 42), BimPartFinish.WHITE),
        box("Tirador", mid(0, 160), to(-20, 20), to(90, 15), BimPartFinish.METAL),
        box("Encimera", fill(), fill(0, -20), to(0, 40), BimPartFinish.DARK)
    ) + extra

    private fun bed(pillows: List<BimObjectPart>) = listOf(
        box("Cabecero", fill(), from(0, 60), fill(), BimPartFinish.WOOD),
        box("Somier", fill(), fill(60, 0), from(120, 200), BimPartFinish.WOOD),
        box("Colchón", fill(20, 20), fill(80, 20), from(320, 220), BimPartFinish.WHITE),
        box("Colcha", fill(15, 15), fill(750, 15), from(540, 20), BimPartFinish.FABRIC)
    ) + pillows

    /** Interior de bañera: recto en la zona del grifo y redondeado en la cabecera. */
    private val tub = listOf(
        BimProfilePoint(0.0, 0.12), BimProfilePoint(0.06, 0.0), BimProfilePoint(0.7, 0.0),
        BimProfilePoint(1.0, 0.5, smooth = true), BimProfilePoint(0.7, 1.0), BimProfilePoint(0.06, 1.0),
        BimProfilePoint(0.0, 0.88)
    )

    val all: List<BimObjectDefinition> by lazy {
        val bathroom = BimObjectCategory.BATHROOM
        val kitchen = BimObjectCategory.KITCHEN
        val furniture = BimObjectCategory.FURNITURE
        val wall = BimObjectMount.WALL
        val floor = BimObjectMount.FLOOR
        listOf(
            define("inodoro", "Inodoro", bathroom, wall, 370, 660, 780, listOf(
                box("Cisterna", fill(), from(0, 180), fill(360, 0), BimPartFinish.CERAMIC),
                round("Pie", mid(0, 240), from(150, 320), from(0, 250), BimPartFinish.CERAMIC),
                round("Taza", fill(), fill(160, 0), from(250, 150), BimPartFinish.CERAMIC),
                round("Asiento", fill(10, 10), fill(190, 10), from(400, 25), BimPartFinish.WHITE),
                hollow("Hueco de la taza", fill(75, 75), fill(265, 75), from(270, 160))
            )),
            define("bide", "Bidé", bathroom, wall, 360, 560, 400, listOf(
                round("Pie", mid(0, 240), from(60, 320), from(0, 250), BimPartFinish.CERAMIC),
                round("Taza", fill(), fill(), from(250, 150), BimPartFinish.CERAMIC),
                hollow("Seno", fill(60, 60), fill(130, 60), to(0, 100)),
                round("Grifo", mid(0, 40), from(60, 40), to(-90, 90), BimPartFinish.METAL)
            )),
            define("lavabo", "Lavabo", bathroom, wall, 600, 460, 150, listOf(
                box("Lavabo", fill(), fill(), fill(), BimPartFinish.CERAMIC),
                hollow("Seno", fill(70, 70), fill(110, 50), to(0, 120)),
                round("Grifo", mid(0, 40), from(40, 40), to(-140, 140), BimPartFinish.METAL)
            ), elevation = 700, types = listOf(Triple(500, 420, 150), Triple(600, 460, 150), Triple(800, 460, 150))),
            define("lavabo-mueble", "Lavabo con mueble", bathroom, wall, 800, 460, 850, listOf(
                box("Patas", fill(40, 40), fill(40, 60), from(0, 250), BimPartFinish.METAL),
                box("Mueble", fill(), fill(0, 10), fill(250, 120), BimPartFinish.WOOD),
                box("Encimera con lavabo", fill(), fill(), to(0, 120), BimPartFinish.CERAMIC),
                hollow("Seno", mid(0, 500), fill(110, 50), to(0, 100)),
                round("Grifo", mid(0, 40), from(40, 40), to(-140, 140), BimPartFinish.METAL)
            ), types = listOf(Triple(600, 460, 850), Triple(800, 460, 850), Triple(1000, 460, 850))),
            define("plato-ducha", "Plato de ducha", bathroom, wall, 1200, 800, 40, listOf(
                box("Plato", fill(), fill(), fill(), BimPartFinish.CERAMIC),
                hollow("Zona de uso", fill(40, 40), fill(40, 40), to(0, 20), BimPartShape.BOX),
                round("Desagüe", from(120, 90), mid(0, 90), from(18, 4), BimPartFinish.METAL)
            ), types = listOf(Triple(800, 800, 40), Triple(1000, 800, 40), Triple(1200, 800, 40), Triple(1400, 800, 40))),
            define("banera", "Bañera", bathroom, wall, 1700, 700, 560, listOf(
                box("Vaso", fill(), fill(), fill(), BimPartFinish.CERAMIC),
                BimObjectPart(
                    "Interior", BimPartShape.PROFILE, fill(70, 70), fill(70, 70), to(0, 420),
                    BimPartFinish.CERAMIC, void = true, profile = tub
                ),
                round("Grifo", from(20, 40), mid(0, 40), to(-100, 100), BimPartFinish.METAL)
            ), types = listOf(Triple(1500, 700, 560), Triple(1600, 700, 560), Triple(1700, 750, 560))),
            define("mueble-bajo", "Mueble bajo", kitchen, wall, 600, 600, 900, baseUnit(emptyList()),
                types = listOf(Triple(400, 600, 900), Triple(600, 600, 900), Triple(900, 600, 900))),
            define("fregadero", "Mueble fregadero", kitchen, wall, 800, 600, 900, baseUnit(listOf(
                // El seno: una cubeta metálica dentro del hueco de la encimera.
                hollow("Hueco de la encimera", mid(0, 500), from(110, 400), to(0, 180), BimPartShape.BOX),
                box("Cubeta", mid(0, 500), from(110, 400), to(2, 180), BimPartFinish.METAL),
                hollow("Interior de la cubeta", mid(0, 440), from(140, 340), to(0, 170), BimPartShape.BOX),
                round("Grifo", mid(0, 40), from(50, 40), to(-250, 250), BimPartFinish.METAL)
            )), types = listOf(Triple(600, 600, 900), Triple(800, 600, 900), Triple(1200, 600, 900))),
            define("placa", "Mueble con placa", kitchen, wall, 600, 600, 900, baseUnit(listOf(
                box("Placa", mid(0, 560), mid(0, 490), to(-6, 6), BimPartFinish.DARK),
                round("Fuego trasero izquierdo", mid(-130, 180), mid(-110, 180), to(-8, 2), BimPartFinish.METAL),
                round("Fuego trasero derecho", mid(130, 140), mid(-110, 140), to(-8, 2), BimPartFinish.METAL),
                round("Fuego delantero izquierdo", mid(-130, 140), mid(120, 140), to(-8, 2), BimPartFinish.METAL),
                round("Fuego delantero derecho", mid(130, 180), mid(120, 180), to(-8, 2), BimPartFinish.METAL)
            ))),
            define("mueble-alto", "Mueble alto", kitchen, wall, 600, 350, 700, listOf(
                box("Cuerpo", fill(), fill(0, 20), fill(), BimPartFinish.WHITE),
                box("Puerta", fill(2, 2), to(0, 18), fill(2, 2), BimPartFinish.WHITE),
                box("Tirador", mid(0, 160), to(-20, 20), from(40, 15), BimPartFinish.METAL)
            ), elevation = 1500, types = listOf(Triple(400, 350, 700), Triple(600, 350, 700), Triple(900, 350, 700))),
            define("columna-horno", "Columna de horno", kitchen, wall, 600, 600, 2200, listOf(
                box("Zócalo", fill(), fill(0, 60), from(0, 100), BimPartFinish.DARK),
                box("Cuerpo", fill(), fill(0, 20), fill(100, 0), BimPartFinish.WHITE),
                box("Horno", fill(20, 20), to(0, 20), from(800, 600), BimPartFinish.DARK),
                box("Tirador del horno", mid(0, 440), to(-20, 20), from(1340, 20), BimPartFinish.METAL)
            )),
            define("frigorifico", "Frigorífico", kitchen, wall, 600, 650, 1850, listOf(
                box("Cuerpo", fill(), fill(0, 50), fill(), BimPartFinish.METAL),
                box("Puerta", fill(), to(0, 45), fill(650, 0), BimPartFinish.METAL),
                box("Congelador", fill(), to(0, 45), from(10, 630), BimPartFinish.METAL),
                box("Tirador", from(40, 30), to(-30, 30), from(800, 500), BimPartFinish.DARK)
            ), types = listOf(Triple(600, 650, 1850), Triple(900, 700, 1800))),
            define("lavadora", "Lavadora", kitchen, wall, 600, 600, 850, listOf(
                box("Cuerpo", fill(), fill(0, 20), fill(), BimPartFinish.WHITE),
                box("Panel", fill(), to(0, 20), to(0, 120), BimPartFinish.METAL),
                round("Aro de la puerta", mid(0, 380), to(0, 20), from(160, 380), BimPartFinish.METAL)
                    .copy(shape = BimPartShape.CYLINDER_Y),
                hollow("Hueco del ojo", mid(0, 280), to(0, 15), from(210, 280), BimPartShape.CYLINDER_Y),
                round("Vidrio", mid(0, 280), to(5, 12), from(210, 280), BimPartFinish.GLASS)
                    .copy(shape = BimPartShape.CYLINDER_Y)
            )),
            define("cama", "Cama doble", furniture, wall, 1500, 2000, 900, bed(listOf(
                box("Almohada izquierda", from(100, 550), from(140, 350), from(540, 90), BimPartFinish.FABRIC),
                box("Almohada derecha", to(100, 550), from(140, 350), from(540, 90), BimPartFinish.FABRIC)
            )), types = listOf(Triple(1350, 2000, 900), Triple(1500, 2000, 900), Triple(1800, 2000, 900))),
            define("cama-individual", "Cama individual", furniture, wall, 900, 2000, 900, bed(listOf(
                box("Almohada", mid(0, 550), from(140, 350), from(540, 90), BimPartFinish.FABRIC)
            )), types = listOf(Triple(900, 2000, 900), Triple(1050, 2000, 900))),
            define("mesilla", "Mesilla", furniture, wall, 450, 400, 500, listOf(
                box("Cuerpo", fill(), fill(0, 18), fill(80, 20), BimPartFinish.WOOD),
                box("Tapa", fill(), fill(), to(0, 20), BimPartFinish.WOOD),
                box("Cajón", fill(15, 15), to(0, 18), to(40, 160), BimPartFinish.WHITE),
                box("Base", fill(30, 30), fill(30, 30), from(0, 80), BimPartFinish.DARK)
            )),
            define("armario", "Armario", furniture, wall, 1800, 600, 2400, listOf(
                box("Cuerpo", fill(), fill(0, 30), fill(), BimPartFinish.WOOD),
                box("Puerta izquierda", BimSpan(BimAnchor.STRETCH, 5.0, 905.0), to(0, 20), fill(80, 10), BimPartFinish.WHITE),
                box("Puerta derecha", to(5, 890), to(0, 10), fill(80, 10), BimPartFinish.WHITE)
            ), types = listOf(Triple(1800, 600, 2400))),
            define("mesa", "Mesa", furniture, floor, 1400, 850, 750, listOf(
                box("Tablero", fill(), fill(), to(0, 40), BimPartFinish.WOOD)
            ) + legs(fill(0, 40), 60, 60), types = listOf(Triple(1200, 800, 750), Triple(1400, 850, 750), Triple(1800, 900, 750))),
            define("mesa-redonda", "Mesa redonda", furniture, floor, 1100, 1100, 750, listOf(
                round("Tablero", fill(), fill(), to(0, 40), BimPartFinish.WOOD),
                round("Pie", mid(0, 100), mid(0, 100), fill(30, 40), BimPartFinish.METAL),
                round("Base", mid(0, 550), mid(0, 550), from(0, 30), BimPartFinish.METAL)
            )),
            define("silla", "Silla", furniture, floor, 450, 500, 900, listOf(
                box("Asiento", fill(), fill(), from(430, 50), BimPartFinish.WOOD),
                box("Respaldo", fill(), from(0, 40), fill(480, 0), BimPartFinish.WOOD)
            ) + legs(from(0, 430), 20, 40)),
            define("sofa", "Sofá", furniture, wall, 2000, 900, 850, listOf(
                box("Base", fill(), fill(), from(80, 220), BimPartFinish.FABRIC),
                box("Respaldo", fill(), from(0, 220), fill(300, 0), BimPartFinish.FABRIC),
                box("Brazo izquierdo", from(0, 180), fill(220, 0), from(300, 320), BimPartFinish.FABRIC),
                box("Brazo derecho", to(0, 180), fill(220, 0), from(300, 320), BimPartFinish.FABRIC),
                box("Cojín", fill(190, 190), fill(230, 10), from(300, 140), BimPartFinish.FABRIC),
                box("Patas", fill(60, 60), fill(60, 60), from(0, 80), BimPartFinish.DARK)
            ), types = listOf(Triple(1400, 900, 850), Triple(2000, 900, 850), Triple(2600, 950, 850))),
            define("escritorio", "Escritorio", furniture, wall, 1400, 700, 750, listOf(
                box("Tablero", fill(), fill(), to(0, 30), BimPartFinish.WOOD),
                box("Costado izquierdo", from(0, 30), fill(50, 50), fill(0, 30), BimPartFinish.WOOD),
                box("Cajonera", to(0, 400), fill(50, 30), fill(0, 30), BimPartFinish.WHITE)
            )),
            define("mueble-tv", "Mueble de televisión", furniture, wall, 1800, 400, 500, listOf(
                box("Cuerpo", fill(), fill(), fill(120, 0), BimPartFinish.WOOD),
                box("Patas izquierdas", from(60, 40), fill(40, 40), from(0, 120), BimPartFinish.DARK),
                box("Patas derechas", to(60, 40), fill(40, 40), from(0, 120), BimPartFinish.DARK)
            ))
        )
    }
}

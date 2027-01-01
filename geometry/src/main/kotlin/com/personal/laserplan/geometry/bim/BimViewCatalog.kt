package com.personal.laserplan.geometry.bim

import kotlin.math.roundToInt

/** Grupo de la lista «Vistas». */
enum class BimViewGroup(val label: String) {
    PLANS("Plantas (plano)"), STRUCTURE("Cubiertas, cimentación y estructura"), ELEVATIONS("Alzados"),
    SECTIONS("Secciones"), TABLES("Cuadros"), SITE("Emplazamiento"), SPATIAL("3D"), OWN("Otras vistas")
}

/** Vista que el programa ofrece sin que nadie la cree. */
data class BimAutomaticView(val group: BimViewGroup, val title: String, val view: BimDrawingView)

/**
 * Las vistas que salen solas del modelo. Su identificador es fijo: al abrirlas o colocarlas
 * se guardan como cualquier otra y no se repiten.
 */
object BimViewCatalog {
    private const val PREFIX = "auto"
    private val COMPASS = listOf("norte", "noreste", "este", "sureste", "sur", "suroeste", "oeste", "noroeste")

    fun isAutomatic(view: BimDrawingView): Boolean = view.id.startsWith("$PREFIX-")

    fun automatic(document: BimDocument, northDegrees: Double?): List<BimAutomaticView> {
        val levels = document.levels().sortedBy { it.elevationMm }
        val lowest = levels.firstOrNull() ?: return emptyList()
        val result = ArrayList<BimAutomaticView>()
        fun add(group: BimViewGroup, key: String, name: String, kind: BimViewKind, level: BimLevel) =
            BimDrawingView("$PREFIX-$key", name, kind, level.id.value).also {
                result += BimAutomaticView(group, name, it)
            }
        levels.forEach {
            add(BimViewGroup.PLANS, "plan-" + it.id.value, it.name, BimViewKind.ARCHITECTURE, it)
        }
        // La cubierta se edita en la planta de la cubierta más alta.
        val roofLevels = document.elements().filterIsInstance<BimRoof>().map { it.levelId }.toSet()
        val top = levels.lastOrNull { it.id in roofLevels } ?: levels.last()
        add(BimViewGroup.STRUCTURE, "roof", "Cubiertas", BimViewKind.ROOF, top)
        add(BimViewGroup.STRUCTURE, "foundation", "Cimentación", BimViewKind.FOUNDATION, lowest)
        levels.forEach {
            add(BimViewGroup.STRUCTURE, "structure-" + it.id.value, "Estructura " + it.name, BimViewKind.STRUCTURE, it)
        }
        BimElevationBuilder.SIDES.forEach { (side, degrees) ->
            val name = "Alzado " + (northDegrees?.let { compass(degrees, it) } ?: side)
            result += BimAutomaticView(
                BimViewGroup.ELEVATIONS, name,
                BimDrawingView(
                    "$PREFIX-elevation-" + degrees.roundToInt(), name, BimViewKind.ELEVATION, lowest.id.value,
                    rotationDegrees = degrees
                )
            )
        }
        levels.filter { BimCarpentrySchedule.rows(document, it.id).isNotEmpty() }.forEach {
            add(BimViewGroup.TABLES, "carpentry-" + it.id.value, "Carpintería " + it.name, BimViewKind.CARPENTRY, it)
        }
        if (BimColumnSchedule.rows(document).isNotEmpty()) {
            add(BimViewGroup.TABLES, "columns", "Cuadro de pilares", BimViewKind.COLUMNS, lowest)
        }
        if (document.site.parcel.isNotEmpty() || document.site.terrain.isNotEmpty()) {
            result += BimAutomaticView(
                BimViewGroup.SITE, "Emplazamiento",
                BimDrawingView("$PREFIX-site", "Emplazamiento", BimViewKind.SITE, lowest.id.value, scale = 200)
            )
        }
        return result
    }

    /**
     * Orientación de la fachada que enseña el alzado de [facingDegrees], con el norte real a
     * [northDegrees] en sentido horario desde arriba de la planta.
     */
    fun compass(facingDegrees: Double, northDegrees: Double): String {
        // A 0° se ve la fachada de abajo de la planta, que mira a 180°; girar suma en antihorario.
        val bearing = ((180.0 - facingDegrees - northDegrees) % 360.0 + 360.0) % 360.0
        return COMPASS[(bearing / 45.0).roundToInt() % 8]
    }
}

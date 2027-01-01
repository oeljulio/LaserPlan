package com.personal.laserplan.geometry.bim

/**
 * La planta proyectada del volumen 3D, como trazos para una lámina: es la misma que enseña
 * la pantalla en detalle medio y alto. Las medidas van en mm de modelo.
 */
object BimProjectedDrawing {
    private const val PEN_CUT = 0.35
    private const val PEN_FINE = 0.13
    private const val WHITE = -0x1
    private const val CUT_FILL = -0x47392a
    private const val COLUMN_FILL = -0xcbbfac
    private val MASONRY = setOf(BimMeshKind.WALL, BimMeshKind.RING_BEAM, BimMeshKind.LINTEL)
    private val OPENINGS = setOf(BimMeshKind.DOOR, BimMeshKind.WINDOW, BimMeshKind.SHUTTER)

    /**
     * [floorMm] es la cota de la planta: lo que sobresale de ella tapa lo de debajo.
     * [categories] son las categorías que la vista oculta.
     */
    fun items(
        document: BimDocument, plan: BimPlanView, floorMm: Double,
        categories: Set<BimPrintCategory> = emptySet()
    ): List<BimSheetItem> {
        val items = ArrayList<BimSheetItem>()
        fun shows(piece: BimPlanPiece) = when {
            piece.kind in OPENINGS -> BimPrintCategory.OPENINGS !in categories
            piece.kind in MASONRY -> BimPrintCategory.WALLS !in categories
            else -> true
        }
        fun put(piece: BimPlanPiece, fill: Int?, pen: Double, dashed: Boolean = false) {
            items += BimSheetPath(piece.rings, true, fill, pen, dashed)
        }
        plan.below.filter(::shows).forEach {
            put(it, if (it.heightMm > floorMm + 1.0) WHITE else null, PEN_FINE)
        }
        plan.foundation.forEach { put(it, null, PEN_FINE, dashed = true) }
        plan.cut.filter(::shows).forEach { piece ->
            when (piece.kind) {
                in MASONRY -> put(piece, piece.materialId?.let { colorOf(document, it) } ?: CUT_FILL, PEN_CUT)
                BimMeshKind.COLUMN -> put(piece, COLUMN_FILL, PEN_CUT)
                in OPENINGS -> put(piece, WHITE, PEN_FINE)
                else -> put(piece, CUT_FILL, PEN_CUT)
            }
        }
        plan.voids.forEach { piece ->
            put(piece, null, PEN_FINE)
            val ring = piece.rings.first()
            if (ring.size >= 4) listOf(ring[0] to ring[2], ring[1] to ring[3]).forEach { (a, b) ->
                items += BimSheetPath(listOf(listOf(a, b)), false, null, PEN_FINE)
            }
        }
        plan.above.filter(::shows).forEach { put(it, null, PEN_FINE, dashed = true) }
        return items
    }

    /**
     * Pasa trazos en mm de modelo a mm de papel a 1:[scale], con el origen del modelo en (0, 0)
     * y el eje vertical hacia abajo.
     */
    fun onPaper(items: List<BimSheetItem>, scale: Double): List<BimSheetItem> {
        fun move(p: BimPoint2) = BimPoint2(p.xMm / scale, -p.yMm / scale)
        fun rings(source: List<List<BimPoint2>>) = source.map { ring -> ring.map(::move) }
        return items.map { item ->
            when (item) {
                is BimSheetPath -> item.copy(rings = rings(item.rings))
                is BimSheetHatch -> item.copy(rings = rings(item.rings))
                is BimSheetArc -> item.copy(center = move(item.center), radiusMm = item.radiusMm / scale)
                is BimSheetText -> item.copy(anchor = move(item.anchor))
            }
        }
    }

    /** Los trazos de [sheet] con el origen del modelo en (0, 0), para pintarlos sobre la pantalla. */
    fun fromOrigin(sheet: BimPlanSheet): List<BimSheetItem> {
        val dx = sheet.modelCenter.xMm / sheet.scale - sheet.paperCenter.xMm
        val dy = -sheet.modelCenter.yMm / sheet.scale - sheet.paperCenter.yMm
        fun move(p: BimPoint2) = BimPoint2(p.xMm + dx, p.yMm + dy)
        fun rings(source: List<List<BimPoint2>>) = source.map { ring -> ring.map(::move) }
        return sheet.items.map { item ->
            when (item) {
                is BimSheetPath -> item.copy(rings = rings(item.rings))
                is BimSheetHatch -> item.copy(rings = rings(item.rings))
                is BimSheetArc -> item.copy(center = move(item.center))
                is BimSheetText -> item.copy(anchor = move(item.anchor))
            }
        }
    }

    private fun colorOf(document: BimDocument, id: BimMaterialId): Int? =
        document.material(id)?.color?.removePrefix("#")?.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
}

package com.personal.laserplan.geometry.bim

import java.util.UUID
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Identidad de un pilar, cubierta, escalera o hueco de forjado. */
@JvmInline
value class BimBuildingId(val value: String) {
    init { require(value.isNotBlank()) { "El ID del elemento no puede estar vacío." } }
    companion object { fun generate() = BimBuildingId(UUID.randomUUID().toString()) }
}

/** Forma de una cubierta. */
enum class BimRoofForm(val label: String) {
    FLAT("Plana"), SHED("A un agua"), GABLE("A dos aguas"), HIP("A cuatro aguas")
}

/** Trazado de una escalera. */
enum class BimStairShape(val label: String) { STRAIGHT("Recta"), L("En L"), U("En U") }

/** Elemento de una planta situado por un punto. */
sealed interface BimBuildingElement {
    val id: BimBuildingId
    val name: String
    val levelId: BimLevelId
    val location: BimPoint2
}

/** Pilar vertical. En los circulares [widthMm] es el diámetro y [depthMm] no se usa. */
data class BimColumn(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val circular: Boolean,
    val widthMm: Double,
    val depthMm: Double,
    val rotationDeg: Double,
    val heightMm: Double,
    val materialId: BimMaterialId,
    /** Si no, su remate sigue a la planta superior cuando hay una encima. */
    val fixedHeight: Boolean = false,
    /** Nivel al que se une la cabeza del pilar; tiene prioridad sobre [fixedHeight]. */
    val topLink: BimTopLink? = null,
    /** Tipo de zapata bajo este pilar; nulo usa la general (Z1). */
    val footing: String? = null,
    /** Tipo de sección; si lo tiene, fija forma, medidas y material. */
    val typeId: BimSectionTypeId? = null
) : BimBuildingElement

/**
 * Cubierta sobre el edificio que contiene [location]. [baseOffsetMm] es la
 * altura de apoyo sobre la planta, a la cara de los muros. [directionDeg] es
 * hacia dónde sube (un agua) o la dirección de la cumbrera (dos aguas).
 * [thicknessMm] se mide perpendicular al faldón.
 */
data class BimRoof(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val form: BimRoofForm,
    val slopePercent: Double,
    val directionDeg: Double,
    val overhangMm: Double,
    val baseOffsetMm: Double,
    val thicknessMm: Double,
    val typeId: BimSlabTypeId? = null,
    /** Contorno de apoyo editado a mano; vacío sigue a los muros. */
    val outline: List<BimPoint2> = emptyList(),
    /** Huecos propios: lucernarios, salidas, patinillos. */
    val holes: List<BimRoofHole> = emptyList(),
    /** Altura del peto perimetral sobre una cubierta plana; 0 sin peto. */
    val parapetMm: Double = 0.0,
    /** Altura que sube la impermeabilización por los paramentos; 0 no la dibuja. */
    val upstandMm: Double = DEFAULT_UPSTAND_MM,
    /** Altura de protección con barandilla desde el pavimento; 0 sin barandilla. */
    val railingMm: Double = 0.0,
    /** Solo se sube a mantenerla: el CTE DB SUA no le exige barrera. */
    val maintenanceOnly: Boolean = false,
    /** Albardilla, correa, pilaretes y enfoscado del peto; nulo es un peto macizo sin ellos. */
    val parapetFinish: BimParapetFinish? = null,
    /** Pendientes automáticas de una cubierta plana; nulo es plana, sin ellas. */
    val falls: BimRoofFalls? = null
) : BimBuildingElement {
    companion object {
        const val DEFAULT_UPSTAND_MM = 200.0
    }
}

/**
 * Escalera que arranca en [location] (centro del primer peldaño) y sube
 * [riseMm] con [riserCount] contrahuellas iguales.
 */
data class BimStair(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val shape: BimStairShape,
    val directionDeg: Double,
    val widthMm: Double,
    val riseMm: Double,
    val riserCount: Int,
    val treadMm: Double,
    val turnsLeft: Boolean = true,
    /** Abre su hueco en el forjado de la planta a la que llega. */
    val cutsSlab: Boolean = true,
    /** Altura libre que debe quedar sobre cada peldaño; 2200 mm en uso general (CTE DB SUA 2). */
    val headroomMm: Double = DEFAULT_HEADROOM_MM,
    /** Largo del hueco a medida, en el sentido de arranque; nulo lo calcula la norma. */
    val holeLengthMm: Double? = null,
    /** Ancho del hueco a medida; nulo lo calcula la norma. */
    val holeWidthMm: Double? = null,
    /** Nivel al que llega; el desnivel se recalcula al moverlo. Nulo es un desnivel fijo. */
    val topLink: BimTopLink? = null,
    /** Contrahuellas y huella se calculan solas según la norma al cambiar el desnivel. */
    val autoSteps: Boolean = false,
    /** Escalera de uso restringido (interior de una vivienda), CTE DB SUA 1, 4.1. */
    val restrictedUse: Boolean = false,
    /** Hueco dibujado a mano, en los ejes de la escalera (se mueve y gira con ella); vacío es automático. */
    val holeOutline: List<BimPoint2> = emptyList(),
    /** Espesor de la losa inclinada, perpendicular a ella. Predimensionado: no está calculado. */
    val waistMm: Double = DEFAULT_WAIST_MM,
    /** Fondo del primer peldaño cuando es una meseta de arranque; 0 es un peldaño como los demás. */
    val startLandingMm: Double = 0.0,
    /** Tipo; si lo tiene, fija ancho, huella, losa, altura libre y uso. */
    val typeId: BimPartTypeId? = null
) : BimBuildingElement {
    /** Lo que la meseta de arranque alarga la escalera respecto a un primer peldaño normal. */
    val landingExtraMm: Double get() = if (startLandingMm > 0.0) startLandingMm - treadMm else 0.0

    init {
        require(headroomMm.isFinite() && headroomMm >= 1800.0) { "La altura libre debe ser de 1800 mm o más." }
        require(waistMm.isFinite() && waistMm in 60.0..500.0) { "La losa de escalera debe medir de 60 a 500 mm." }
        require((holeLengthMm == null) == (holeWidthMm == null)) { "El hueco a medida necesita largo y ancho." }
        require(listOfNotNull(holeLengthMm, holeWidthMm).all { it.isFinite() && it >= 100.0 }) {
            "El hueco debe medir 100 mm o más."
        }
    }

    companion object {
        const val DEFAULT_HEADROOM_MM = 2200.0
        const val DEFAULT_WAIST_MM = 150.0
    }

    val riserMm: Double get() = riseMm / riserCount

    /**
     * Con [autoSteps], las menos contrahuellas que admite la norma (185 mm en uso general,
     * 200 en restringido) y una huella que acerque 2C+H a 630 mm sin bajar del mínimo.
     * Con [typeId] la huella la fija su tipo y solo se calculan las contrahuellas.
     */
    fun adapted(): BimStair {
        if (!autoSteps) return this
        val count = ceil(riseMm / (if (restrictedUse) 200.0 else 185.0) - 1e-9).toInt().coerceIn(3, 100)
        if (typeId != null) return copy(riserCount = count)
        val tread = ((630.0 - 2.0 * riseMm / count) / 10.0).roundToInt() * 10.0
        return copy(riserCount = count, treadMm = maxOf(tread, if (restrictedUse) 220.0 else 280.0))
    }
}

/**
 * Viga de [location] a [end]. Sin cálculo: sus medidas las escribe el usuario.
 *
 * Sin [startTopMm] y [endTopMm] es horizontal y remata bajo lo que cubre su
 * planta. Con ambos, su cara superior va de uno a otro, en mm sobre la cota de
 * la planta; esta viga inclinada no recorta a los elementos que toca.
 */
data class BimBeam(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val end: BimPoint2,
    val widthMm: Double,
    val depthMm: Double,
    val materialId: BimMaterialId,
    val startTopMm: Double? = null,
    val endTopMm: Double? = null,
    /** Desvío del volumen respecto al eje, positivo a la izquierda al ir de [location] a [end]. */
    val offsetMm: Double = 0.0,
    /** Tipo de sección; si lo tiene, fija ancho, canto y material. */
    val typeId: BimSectionTypeId? = null
) : BimBuildingElement {
    /** Si tiene cotas propias en sus extremos. */
    val inclined: Boolean get() = startTopMm != null && endTopMm != null

    companion object {
        const val DEFAULT_WIDTH_MM = 300.0
        const val DEFAULT_DEPTH_MM = 300.0
    }
}

/** Pieza de la evacuación de aguas pluviales. */
enum class BimDrainPart(val label: String) { DRAIN("Sumidero"), GUTTER("Canalón"), CHANNEL("Canaleta"), DOWNPIPE("Bajante"), OVERFLOW("Rebosadero") }

/**
 * Sumidero, canalón oculto, bajante o rebosadero del peto. Sin cálculo: las medidas las declara el usuario.
 *
 * El sumidero y el canalón se apoyan en la cubierta que tengan debajo, así que no
 * guardan cota. La bajante sigue [route].
 *
 * @property diameterMm salida del sumidero o diámetro del tubo.
 * @property widthMm diámetro del paragravillas o ancho del canalón.
 * @property depthMm fondo del canalón en su desagüe, bajo la cara superior de la cubierta;
 * en el rebosadero, altura de su eje sobre ella.
 * @property end final del canalón y lado del desagüe; en las demás piezas repite [location].
 * @property slopePercent pendiente del canalón hacia [end].
 * @property route vértices de la bajante de arriba abajo; la cota va en mm sobre la planta.
 */
data class BimDrainage(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val part: BimDrainPart,
    val diameterMm: Double,
    val widthMm: Double = 0.0,
    val depthMm: Double = 0.0,
    val end: BimPoint2 = location,
    val slopePercent: Double = 0.0,
    val route: List<BimPoint3> = emptyList()
) : BimBuildingElement {
    /** Metros que miden el canalón o la bajante; 0 en un sumidero. */
    val lengthMm: Double get() = when (part) {
        BimDrainPart.DRAIN -> 0.0
        BimDrainPart.GUTTER, BimDrainPart.CHANNEL, BimDrainPart.OVERFLOW -> location.distanceTo(end)
        BimDrainPart.DOWNPIPE -> route.zipWithNext().sumOf { (a, b) ->
            val dx = b.xMm - a.xMm
            val dy = b.yMm - a.yMm
            val dz = b.zMm - a.zMm
            kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
        }
    }

    /** La bajante con un tramo horizontal a la cota [atMm] que la lleva hasta [to]. */
    fun diverted(to: BimPoint2, atMm: Double): BimDrainage {
        require(part == BimDrainPart.DOWNPIPE && route.size >= 2) { "Solo una bajante puede desviarse." }
        val top = route.first()
        val bottom = route.last().zMm
        require(atMm < top.zMm && atMm > bottom) { "El quiebro debe quedar entre el arranque y el final." }
        return copy(
            route = listOf(
                top, BimPoint3(top.xMm, top.yMm, atMm), BimPoint3(to.xMm, to.yMm, atMm),
                BimPoint3(to.xMm, to.yMm, bottom)
            )
        )
    }

    companion object {
        const val OVERFLOW_MM = 50.0
        const val OVERFLOW_HEIGHT_MM = 125.0
        /** Lo que vuela el rebosadero por fuera del peto. */
        const val OVERFLOW_PROJECTION_MM = 20.0
        const val DRAIN_OUTLET_MM = 80.0
        const val DRAIN_GRATE_MM = 200.0
        const val CHANNEL_WIDTH_MM = 130.0
        const val CHANNEL_DEPTH_MM = 100.0
        const val CHANNEL_OUTLET_MM = 75.0
        const val GUTTER_WIDTH_MM = 390.0
        const val GUTTER_DEPTH_MM = 100.0
        const val GUTTER_SLOPE_PERCENT = 1.0
        const val PIPE_MM = 63.0
    }
}

/** Hueco de una cubierta: contorno antihorario en el plano. */
data class BimRoofHole(val id: BimBuildingId, val ring: List<BimPoint2>)

/** Hueco rectangular en los forjados de su planta. */
data class BimSlabHole(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val widthMm: Double,
    val depthMm: Double,
    val rotationDeg: Double,
    /** Contorno a mano en los ejes del hueco; vacío es el rectángulo de sus medidas. */
    val outline: List<BimPoint2> = emptyList()
) : BimBuildingElement

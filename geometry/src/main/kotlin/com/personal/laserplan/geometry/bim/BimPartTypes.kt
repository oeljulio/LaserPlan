package com.personal.laserplan.geometry.bim

import java.util.UUID

/** Identificador de un tipo de escalera, cerrajería o acabado. */
@JvmInline
value class BimPartTypeId(val value: String) {
    init { require(value.isNotBlank()) { "El ID de tipo no puede estar vacío." } }
    companion object { fun generate() = BimPartTypeId(UUID.randomUUID().toString()) }
}

/** Para qué elemento es un tipo. */
enum class BimPartKind(val label: String, val plural: String) {
    STAIR("Escalera", "escaleras"), RAILING("Barandilla", "barandillas"), GATE("Puerta", "puertas"),
    CEILING("Falso techo", "falsos techos"), TILING("Alicatado", "alicatados")
}

/**
 * Tipo de un elemento paramétrico sin capas ni sección: las medidas comunes a
 * sus piezas, en mm. Cada pieza guarda además su trazado y lo que depende de
 * dónde está.
 */
sealed interface BimPartType {
    val id: BimPartTypeId
    val name: String
    val kind: BimPartKind
}

/**
 * Tipo de escalera. La contrahuella y el número de peldaños son de cada pieza,
 * porque dependen de su desnivel.
 */
data class BimStairType(
    override val id: BimPartTypeId,
    override val name: String,
    val widthMm: Double,
    val treadMm: Double,
    val waistMm: Double,
    val headroomMm: Double,
    val restrictedUse: Boolean
) : BimPartType {
    override val kind: BimPartKind get() = BimPartKind.STAIR
}

/** Tipo de barandilla o pasamanos. */
data class BimRailingType(
    override val id: BimPartTypeId,
    override val name: String,
    val railingKind: BimRailingKind,
    val heightMm: Double,
    val barMm: Double,
    val clearMm: Double,
    val railMm: Double
) : BimPartType {
    override val kind: BimPartKind get() = BimPartKind.RAILING
}

/** Tipo de puerta de cerrajería. Su anchura es la de cada trazado. */
data class BimGateType(
    override val id: BimPartTypeId,
    override val name: String,
    val heightMm: Double,
    val leaves: Int,
    val infill: BimGateInfill
) : BimPartType {
    override val kind: BimPartKind get() = BimPartKind.GATE
}

/** Tipo de falso techo. La altura y el contorno son de cada pieza. */
data class BimCeilingType(
    override val id: BimPartTypeId,
    override val name: String,
    val finish: BimCeilingFinish,
    val boardMm: Double
) : BimPartType {
    override val kind: BimPartKind get() = BimPartKind.CEILING
}

/** Tipo de alicatado. La estancia y la altura son de cada pieza. */
data class BimTilingType(
    override val id: BimPartTypeId,
    override val name: String,
    /** Azulejo más adhesivo. */
    val thicknessMm: Double
) : BimPartType {
    override val kind: BimPartKind get() = BimPartKind.TILING
}

/** Tipo que usa la pieza, si es de las que lo admiten. */
val BimBuildingElement.partTypeId: BimPartTypeId?
    get() = when (this) {
        is BimStair -> typeId
        is BimRailing -> typeId
        is BimGate -> typeId
        is BimCeiling -> typeId
        is BimTiling -> typeId
        else -> null
    }

/** Tipos de partida, editables. Son medidas habituales, no un cálculo. */
object BimPartTypeCatalog {
    private val id = BimPartTypeId("plantilla")

    val templates: List<BimPartType> = listOf(
        BimStairType(id, "Escalera de vivienda 90", 900.0, 280.0, 150.0, 2200.0, true),
        BimStairType(id, "Escalera de uso general 100", 1000.0, 280.0, 160.0, 2200.0, false),
        BimRailingType(id, "Barandilla 90 cm", BimRailingKind.BARS, 900.0, 30.0, 100.0, 40.0),
        BimRailingType(id, "Barandilla 110 cm", BimRailingKind.BARS, 1100.0, 30.0, 100.0, 40.0),
        BimRailingType(id, "Pasamanos Ø40", BimRailingKind.HANDRAIL, 1000.0, 30.0, 100.0, 40.0),
        BimGateType(id, "Puerta de chapa 140", 1400.0, 1, BimGateInfill.SHEET),
        BimGateType(id, "Portón de dos hojas 180", 1800.0, 2, BimGateInfill.BARS),
        BimCeilingType(id, "Placa de yeso 12,5", BimCeilingFinish.PLASTERBOARD, 12.5),
        BimCeilingType(id, "Placa hidrófuga 12,5", BimCeilingFinish.MOISTURE, 12.5),
        BimCeilingType(id, "Friso de madera 12", BimCeilingFinish.WOOD, 12.0),
        BimTilingType(id, "Azulejo 10 mm", 10.0),
        BimTilingType(id, "Porcelánico 15 mm", 15.0)
    )
}

/**
 * Comandos de estos tipos. La pieza guarda las medidas, iguales a las de su
 * tipo; editar el tipo las cambia todas en un paso o ninguna.
 */
object BimPartTypeCommands {
    /** Tipo de la clase [kind] con [id]; nulo si no lo hay. */
    fun find(document: BimDocument, id: String?, kind: BimPartKind): BimPartType? =
        id?.let { value -> document.partTypes().firstOrNull { it.id.value == value && it.kind == kind } }

    /** Nombre libre entre los tipos de la clase [kind]. */
    fun freeName(document: BimDocument, kind: BimPartKind, base: String): String {
        val used = document.partTypes().filter { it.kind == kind }.map { it.name.trim().lowercase() }.toSet()
        val clean = base.trim()
        if (clean.lowercase() !in used) return clean
        return generateSequence(2) { it + 1 }.map { "$clean $it" }.first { it.lowercase() !in used }
    }

    /** El mismo tipo con otro ID y nombre. */
    fun renamed(type: BimPartType, id: BimPartTypeId = type.id, name: String = type.name): BimPartType =
        when (type) {
            is BimStairType -> type.copy(id = id, name = name)
            is BimRailingType -> type.copy(id = id, name = name)
            is BimGateType -> type.copy(id = id, name = name)
            is BimCeilingType -> type.copy(id = id, name = name)
            is BimTilingType -> type.copy(id = id, name = name)
        }

    /** Si las medidas de la pieza son las de [type]. */
    fun matches(element: BimBuildingElement, type: BimPartType): Boolean = when (type) {
        is BimStairType -> element is BimStair && element.widthMm == type.widthMm &&
            element.treadMm == type.treadMm && element.waistMm == type.waistMm &&
            element.headroomMm == type.headroomMm && element.restrictedUse == type.restrictedUse
        is BimRailingType -> element is BimRailing && element.kind == type.railingKind &&
            element.heightMm == type.heightMm && element.barMm == type.barMm &&
            element.clearMm == type.clearMm && element.railMm == type.railMm
        is BimGateType -> element is BimGate && element.heightMm == type.heightMm &&
            element.leaves == type.leaves && element.infill == type.infill
        is BimCeilingType -> element is BimCeiling && element.finish == type.finish &&
            element.boardMm == type.boardMm
        is BimTilingType -> element is BimTiling && element.thicknessMm == type.thicknessMm
    }

    /**
     * La pieza con las medidas de [type], sin mover su trazado. En una escalera
     * con peldaños según norma se recalcula su número; si cambia su forma, el
     * hueco dibujado a mano vuelve a ser automático.
     */
    fun applied(element: BimBuildingElement, type: BimPartType): BimBuildingElement = when {
        element is BimStair && type is BimStairType -> {
            val stair = element.copy(
                typeId = type.id, widthMm = type.widthMm, treadMm = type.treadMm, waistMm = type.waistMm,
                headroomMm = type.headroomMm, restrictedUse = type.restrictedUse
            ).adapted()
            val reshaped = stair.widthMm != element.widthMm || stair.treadMm != element.treadMm ||
                stair.riserCount != element.riserCount
            if (reshaped && element.holeOutline.isNotEmpty()) stair.copy(holeOutline = emptyList()) else stair
        }
        element is BimRailing && type is BimRailingType -> element.copy(
            typeId = type.id, kind = type.railingKind, heightMm = type.heightMm, barMm = type.barMm,
            clearMm = type.clearMm, railMm = type.railMm
        )
        element is BimGate && type is BimGateType -> element.copy(
            typeId = type.id, heightMm = type.heightMm, leaves = type.leaves, infill = type.infill,
            firstLeafMm = element.firstLeafMm.takeIf { type.leaves == 2 }
        )
        element is BimCeiling && type is BimCeilingType ->
            element.copy(typeId = type.id, finish = type.finish, boardMm = type.boardMm)
        element is BimTiling && type is BimTilingType ->
            element.copy(typeId = type.id, thicknessMm = type.thicknessMm)
        else -> throw BimModelException("Ese tipo es para otra clase de pieza.")
    }

    /** Un tipo con las medidas que ya tiene la pieza. */
    fun draftFrom(element: BimBuildingElement, id: BimPartTypeId, name: String): BimPartType? = when (element) {
        is BimStair -> BimStairType(
            id, name, element.widthMm, element.treadMm, element.waistMm, element.headroomMm,
            element.restrictedUse
        )
        is BimRailing -> BimRailingType(
            id, name, element.kind, element.heightMm, element.barMm, element.clearMm, element.railMm
        )
        is BimGate -> BimGateType(id, name, element.heightMm, element.leaves, element.infill)
        is BimCeiling -> BimCeilingType(id, name, element.finish, element.boardMm)
        is BimTiling -> BimTilingType(id, name, element.thicknessMm)
        else -> null
    }

    /** Piezas que usan [id]. */
    fun uses(document: BimDocument, id: BimPartTypeId): List<BimBuildingElement> =
        document.elements().filter { it.partTypeId == id }

    /** Cambia un tipo y todas sus piezas; se rechaza entero si alguna no lo admite. */
    fun update(document: BimDocument, type: BimPartType): BimCommand = BimCommand.Batch(
        listOf<BimCommand>(BimCommand.PutPartType(type)) +
            uses(document, type.id).map { BimCommand.PutElement(applied(it, type)) }
    )

    /**
     * Pone [typeId] a la pieza [elementId]. Con nulo la deja sin tipo y conserva
     * sus medidas. [newType] se crea en el mismo paso.
     */
    fun assign(
        document: BimDocument,
        elementId: BimBuildingId,
        typeId: BimPartTypeId?,
        newType: BimPartType? = null
    ): BimCommand {
        val element = document.element(elementId) ?: throw BimModelException("La pieza ya no existe.")
        if (typeId == null) {
            return BimCommand.PutElement(
                when (element) {
                    is BimStair -> element.copy(typeId = null)
                    is BimRailing -> element.copy(typeId = null)
                    is BimGate -> element.copy(typeId = null)
                    is BimCeiling -> element.copy(typeId = null)
                    is BimTiling -> element.copy(typeId = null)
                    else -> throw BimModelException("Esta pieza no tiene tipo.")
                }
            )
        }
        val type = newType?.takeIf { it.id == typeId } ?: document.partType(typeId)
            ?: throw BimModelException("El tipo ya no existe.")
        val creation = listOfNotNull<BimCommand>(newType?.let { BimCommand.PutPartType(it) })
        return BimCommand.Batch(creation + BimCommand.PutElement(applied(element, type)))
    }
}

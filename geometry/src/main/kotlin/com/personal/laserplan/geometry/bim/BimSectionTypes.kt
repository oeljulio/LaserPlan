package com.personal.laserplan.geometry.bim

/** Tipos de partida de pilar y viga, editables. Son medidas habituales, no un cálculo. */
object BimSectionTypeCatalog {
    private fun type(name: String, kind: BimSectionKind, width: Double, depth: Double, circular: Boolean = false) =
        BimSectionType(
            BimSectionTypeId("plantilla"), name, kind, width, depth, BimMaterialId("hormigon-armado"), circular
        )

    val templates: List<BimSectionType> = listOf(
        type("Pilar 30×30", BimSectionKind.COLUMN, 300.0, 300.0),
        type("Pilar 25×25", BimSectionKind.COLUMN, 250.0, 250.0),
        type("Pilar 30×40", BimSectionKind.COLUMN, 300.0, 400.0),
        type("Pilar redondo Ø30", BimSectionKind.COLUMN, 300.0, 300.0, true),
        type("Viga plana 30×30", BimSectionKind.BEAM, 300.0, 300.0),
        type("Viga de canto 30×50", BimSectionKind.BEAM, 300.0, 500.0)
    )
}

/**
 * Comandos de los tipos de pilar y viga. La pieza guarda su forma, medidas y
 * material, iguales a los de su tipo; editar el tipo los cambia todos en un paso.
 */
object BimSectionTypeCommands {
    /** Tipo de la clase [kind] con [id]; nulo si no lo hay. */
    fun find(document: BimDocument, id: String?, kind: BimSectionKind): BimSectionType? =
        id?.let { value -> document.sectionTypes().firstOrNull { it.id.value == value && it.kind == kind } }

    /** Nombre libre entre los tipos de la clase [kind]. */
    fun freeName(document: BimDocument, kind: BimSectionKind, base: String): String {
        val used = document.sectionTypes().filter { it.kind == kind }.map { it.name.trim().lowercase() }.toSet()
        val clean = base.trim()
        if (clean.lowercase() !in used) return clean
        return generateSequence(2) { it + 1 }.map { "$clean $it" }.first { it.lowercase() !in used }
    }

    /** El pilar con la forma, medidas y material de [type]. */
    fun applied(column: BimColumn, type: BimSectionType): BimColumn = column.copy(
        typeId = type.id, circular = type.circular, widthMm = type.widthMm, depthMm = type.depthMm,
        materialId = type.materialId
    )

    /** La viga con las medidas y material de [type]; no cambia su eje ni sus cotas. */
    fun applied(beam: BimBeam, type: BimSectionType): BimBeam = beam.copy(
        typeId = type.id, widthMm = type.widthMm, depthMm = type.depthMm, materialId = type.materialId
    )

    /** Pilares y vigas que usan [id]. */
    fun uses(document: BimDocument, id: BimSectionTypeId): List<BimBuildingElement> = document.elements().filter {
        it is BimColumn && it.typeId == id || it is BimBeam && it.typeId == id
    }

    private fun missingMaterial(document: BimDocument, type: BimSectionType): List<BimCommand> =
        listOfNotNull(
            type.materialId.takeIf { document.material(it) == null }?.let(BimSlabCatalog::material)
        ).map { BimCommand.PutMaterial(it) }

    /** Crea un tipo junto con su material de catálogo si aún no está. */
    fun create(document: BimDocument, type: BimSectionType): BimCommand =
        BimCommand.Batch(missingMaterial(document, type) + BimCommand.PutSectionType(type))

    /** Cambia un tipo y todas sus piezas; se rechaza entero si alguna no lo admite. */
    fun update(document: BimDocument, type: BimSectionType): BimCommand = BimCommand.Batch(
        missingMaterial(document, type) + BimCommand.PutSectionType(type) +
            uses(document, type.id).map { BimCommand.PutElement(retyped(it, type)) }
    )

    /**
     * Pone [typeId] al pilar o viga [elementId]. Con nulo lo deja sin tipo y
     * conserva sus medidas. [newType] se crea en el mismo paso.
     */
    fun assign(
        document: BimDocument,
        elementId: BimBuildingId,
        typeId: BimSectionTypeId?,
        newType: BimSectionType? = null
    ): BimCommand {
        val element = document.element(elementId) ?: throw BimModelException("La pieza ya no existe.")
        if (typeId == null) {
            return BimCommand.PutElement(
                when (element) {
                    is BimColumn -> element.copy(typeId = null)
                    is BimBeam -> element.copy(typeId = null)
                    else -> throw BimModelException("Solo pilares y vigas tienen tipo de sección.")
                }
            )
        }
        val type = newType?.takeIf { it.id == typeId } ?: document.sectionType(typeId)
            ?: throw BimModelException("El tipo ya no existe.")
        val kind = if (element is BimColumn) BimSectionKind.COLUMN else BimSectionKind.BEAM
        if (type.kind != kind) throw BimModelException("Ese tipo es para otra clase de pieza.")
        val creation = newType?.let { missingMaterial(document, it) + BimCommand.PutSectionType(it) }.orEmpty()
        return BimCommand.Batch(creation + BimCommand.PutElement(retyped(element, type)))
    }

    private fun retyped(element: BimBuildingElement, type: BimSectionType): BimBuildingElement = when (element) {
        is BimColumn -> applied(element, type)
        is BimBeam -> applied(element, type)
        else -> throw BimModelException("Solo pilares y vigas tienen tipo de sección.")
    }
}

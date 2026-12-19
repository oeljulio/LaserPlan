package com.personal.laserplan.geometry

/**
 * Elemento de prueba que NO implementa [NonTopologicalElement].
 *
 * Existe únicamente para tests que verifican que [GeometryModel.updateMetadata]
 * rechaza entidades topológicas. No debe usarse en código de producción.
 *
 * NOTA: Al estar en el módulo principal (no en test), puede extender [GeometryElement]
 * sellado. Los tests de otros módulos no pueden extender clases selladas de este módulo.
 */
class TestOnlyTopologicalElement(
    override val id: GeometryId,
    override val layerId: LayerId?,
    override val visible: Boolean,
    override val levelId: LevelId = LevelId.DEFAULT
) : GeometryElement(id, layerId, visible, levelId) {

    override fun bounds(): BoundingBox = BoundingBox(Point2D(0.0, 0.0), Point2D(0.0, 0.0))
}
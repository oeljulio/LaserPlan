package com.personal.laserplan.geometry

/**
 * Helper de pruebas: registra una capa con el ID exacto indicado mediante una
 * transacción validada, para construcciones de modelo que luego asignan esa
 * capa a elementos.
 */
internal fun GeometryModel.ensureTestLayer(id: LayerId): LayerId {
    if (containsLayer(id)) return id
    val tx = beginTransaction()
    tx.applyLayerChange(LayerElement(id = id, name = id.value))
    tx.validateAll(emptyList(), emptyList())
    tx.commit(this)
    return id
}

package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.BimChangeSet
import com.personal.laserplan.geometry.bim.BimDocument

/** Efecto de un ChangeSet sobre una derivación concreta. */
data class BimDerivationImpact(
    val kind: BimDerivationKind,
    val scope: BimDerivationScope,
    /**
     * Elementos tocados por el ChangeSet cuyo registro de entrada cambió, apareció
     * o desapareció. Son las causas: otros elementos pueden entrar o salir de las
     * dependencias como consecuencia (p. ej. el nodo de un muro nuevo).
     */
    val changedInputs: List<BimElementRef>
) {
    val invalidates: Boolean get() = changedInputs.isNotEmpty()
}

/**
 * Invalidación a partir de los cambios tipados de un [BimChangeSet].
 *
 * Contrato: para un ChangeSet y sus documentos anterior y posterior,
 * `invalidates` equivale a que cambie el fingerprint de esa derivación. Un lote
 * que modifica y restaura un valor no invalida. No analiza versiones de
 * algoritmo: esas se comparan con [BimDerivationId.hasSameInputs].
 */
object BimDerivationInvalidation {
    /**
     * Elementos que difieren entre las dos revisiones, en orden canónico. La
     * procedencia numérica queda fuera: ninguna derivación la lee.
     */
    fun touchedElements(changeSet: BimChangeSet): List<BimElementRef> =
        changeSet.changes.map { it.element }.sorted()

    /**
     * Impacto sobre una derivación. [before] y [after] deben ser los snapshots de
     * las revisiones de origen y destino del ChangeSet.
     */
    fun impact(
        changeSet: BimChangeSet,
        before: BimDocument,
        after: BimDocument,
        kind: BimDerivationKind,
        scope: BimDerivationScope
    ): BimDerivationImpact {
        require(before.id == after.id) { "Los snapshots pertenecen a documentos distintos." }
        require(before.revision == changeSet.sourceRevision && after.revision == changeSet.committedRevision) {
            "Los snapshots no corresponden a las revisiones del ChangeSet."
        }
        val old = BimDerivationInputs.recordsOf(before, kind, scope)
        val new = BimDerivationInputs.recordsOf(after, kind, scope)
        return BimDerivationImpact(kind, scope, touchedElements(changeSet).filter { old[it] != new[it] })
    }
}

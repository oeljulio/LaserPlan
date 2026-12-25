package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.BimChangeSet
import com.personal.laserplan.geometry.bim.BimCommand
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
 * Invalidación a partir de los comandos tipados de un [BimChangeSet].
 *
 * Contrato: para un ChangeSet y sus documentos anterior y posterior,
 * `invalidates` equivale a que cambie el fingerprint de esa derivación. Un lote
 * que modifica y restaura un valor no invalida. No analiza versiones de
 * algoritmo: esas se comparan con [BimDerivationId.hasSameInputs].
 */
object BimDerivationInvalidation {
    /**
     * Elementos que nombra el comando directo, sin duplicados y en orden
     * canónico. La procedencia numérica queda fuera: ninguna derivación la lee.
     */
    fun touchedElements(changeSet: BimChangeSet): List<BimElementRef> {
        val out = sortedSetOf<BimElementRef>()
        collect(changeSet.forwardCommand, out)
        return out.toList()
    }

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

    /** Exhaustivo a propósito: un comando nuevo obliga a declarar qué toca. */
    private fun collect(command: BimCommand, out: MutableSet<BimElementRef>) {
        when (command) {
            is BimCommand.Batch -> command.commands.forEach { collect(it, out) }
            is BimCommand.PutLevel -> out += BimElementRef.of(command.value.id)
            is BimCommand.RemoveLevel -> out += BimElementRef.of(command.id)
            is BimCommand.PutNode -> out += BimElementRef.of(command.value.id)
            is BimCommand.RemoveNode -> out += BimElementRef.of(command.id)
            is BimCommand.PutWall -> out += BimElementRef.of(command.value.id)
            is BimCommand.RemoveWall -> out += BimElementRef.of(command.id)
            is BimCommand.PutOpening -> out += BimElementRef.of(command.value.id)
            is BimCommand.RemoveOpening -> out += BimElementRef.of(command.id)
            is BimCommand.PutSpace -> out += BimElementRef.of(command.value.id)
            is BimCommand.RemoveSpace -> out += BimElementRef.of(command.id)
            is BimCommand.PutDocumentation -> out += BimElementRef.of(command.value.id)
            is BimCommand.RemoveDocumentation -> out += BimElementRef.of(command.id)
            is BimCommand.PutDrafting -> out += BimElementRef.of(command.value.id)
            is BimCommand.RemoveDrafting -> out += BimElementRef.of(command.id)
            is BimCommand.PutParameterProvenance -> Unit
            is BimCommand.RemoveParameterProvenance -> Unit
        }
    }
}

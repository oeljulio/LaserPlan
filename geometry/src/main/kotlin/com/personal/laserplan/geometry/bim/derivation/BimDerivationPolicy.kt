package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimWallId

/** Derivación que pide un consumidor, sin documento ni revisión. */
data class BimDerivationTarget(
    val kind: BimDerivationKind,
    val scope: BimDerivationScope,
    val purpose: BimDerivationPurpose
) {
    init {
        require(kind.isLevelScoped == (scope is BimDerivationScope.Level)) {
            "El ámbito $scope no corresponde a la derivación $kind."
        }
    }

    companion object {
        /** Vista de planta del editor: único consumidor real hoy. */
        fun planView(levelId: BimLevelId) = BimDerivationTarget(
            BimDerivationKind.PLAN_PROJECTION,
            BimDerivationScope.Level(levelId),
            BimDerivationPurpose.PRESENTATION
        )
    }
}

/**
 * Derivación que debe ser VALID sobre el documento candidato para publicarlo.
 * Con [walls], solo se exige la calidad de los grupos de esos muros; sin ellos,
 * la del resultado completo. Su finalidad es siempre
 * [BimDerivationPurpose.COMMAND_PRECONDITION].
 */
data class BimDerivationRequirement(
    val kind: BimDerivationKind,
    val scope: BimDerivationScope,
    val walls: Set<BimWallId> = emptySet()
) {
    val target = BimDerivationTarget(kind, scope, BimDerivationPurpose.COMMAND_PRECONDITION)

    init {
        require(walls.isEmpty() || kind != BimDerivationKind.PLAN_PROJECTION) {
            "La planta no tiene grupos de muros."
        }
    }
}

/**
 * Derivaciones que cada comando exige por sí mismo (contratos BIM-3 §2.2). Ningún
 * comando existente consume geometría derivada para decidir su resultado: la
 * validez se garantiza con el validador semántico. Las que consuma una intención
 * concreta las declara su llamador.
 */
object BimCommandDerivationPolicy {
    /** Exhaustivo a propósito: un comando nuevo obliga a declarar qué consume. */
    fun requiredBeforePublishing(command: BimCommand): List<BimDerivationRequirement> = when (command) {
        is BimCommand.Batch -> command.commands.flatMap(::requiredBeforePublishing)
        is BimCommand.PutWallType, is BimCommand.RemoveWallType,
        is BimCommand.PutOpeningStyle, is BimCommand.RemoveOpeningStyle,
        is BimCommand.PutMaterial, is BimCommand.RemoveMaterial,
        is BimCommand.PutLevel, is BimCommand.RemoveLevel,
        is BimCommand.PutNode, is BimCommand.RemoveNode,
        is BimCommand.PutWall, is BimCommand.RemoveWall,
        is BimCommand.PutOpening, is BimCommand.RemoveOpening,
        is BimCommand.PutSpace, is BimCommand.RemoveSpace,
        is BimCommand.PutSlab, is BimCommand.RemoveSlab,
        is BimCommand.PutSlabType, is BimCommand.RemoveSlabType,
        is BimCommand.PutSectionType, is BimCommand.RemoveSectionType,
        is BimCommand.PutPartType, is BimCommand.RemovePartType,
        is BimCommand.PutSite,
        is BimCommand.PutObjectDefinition, is BimCommand.RemoveObjectDefinition,
        is BimCommand.PutElement, is BimCommand.RemoveElement,
        is BimCommand.PutDocumentation, is BimCommand.RemoveDocumentation,
        is BimCommand.PutDrafting, is BimCommand.RemoveDrafting,
        is BimCommand.PutParameterProvenance, is BimCommand.RemoveParameterProvenance,
        // Contratos BIM-3 §2.2: los comandos topológicos solo consumen topología.
        is BimCommand.SplitWall, is BimCommand.ReverseWall,
        is BimCommand.JoinNodes, is BimCommand.RehostOpening -> emptyList()
    }
}

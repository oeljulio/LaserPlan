package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimCommandResult
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimDocumentId
import com.personal.laserplan.geometry.bim.BimLevel
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimNode
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningId
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSillHeight
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallId

/** Dos niveles: un triángulo de muros con una puerta abajo y un muro suelto arriba. */
internal object BimDerivationFixtures {
    val ground = BimLevelId("level-0")
    val upper = BimLevelId("level-1")

    val a = BimNode(BimNodeId("a"), ground, BimPoint2(0.0, 0.0))
    val b = BimNode(BimNodeId("b"), ground, BimPoint2(4_000.0, 0.0))
    val c = BimNode(BimNodeId("c"), ground, BimPoint2(4_000.0, 3_000.0))
    val d = BimNode(BimNodeId("d"), upper, BimPoint2(0.0, 0.0))
    val e = BimNode(BimNodeId("e"), upper, BimPoint2(2_000.0, 0.0))

    val w1 = BimWall(BimWallId("w1"), a.id, b.id, ground, 0.0, 150.0, 2_800.0)
    val w2 = BimWall(BimWallId("w2"), b.id, c.id, ground, 0.0, 150.0, 2_800.0)
    val w4 = BimWall(BimWallId("w4"), c.id, a.id, ground, 0.0, 150.0, 2_800.0)
    val w3 = BimWall(BimWallId("w3"), d.id, e.id, upper, 0.0, 150.0, 2_500.0)

    val door = BimOpening(
        BimOpeningId("o1"), w1.id, BimOpeningType.DOOR, 1_000.0, 900.0, BimSillHeight.Defined(0.0), 2_100.0
    )

    val commands: List<BimCommand> = listOf(
        BimCommand.PutLevel(BimLevel(upper, "Nivel 1", 3_000.0)),
        BimCommand.PutNode(a), BimCommand.PutNode(b), BimCommand.PutNode(c),
        BimCommand.PutNode(d), BimCommand.PutNode(e),
        BimCommand.PutWall(w1), BimCommand.PutWall(w2), BimCommand.PutWall(w3), BimCommand.PutWall(w4),
        BimCommand.PutOpening(door)
    )

    fun empty(): BimDocument = BimDocument.empty(id = BimDocumentId("doc"))

    fun document(order: List<BimCommand> = commands): BimDocument =
        BimCommandProcessor.execute(empty(), BimCommand.Batch(order)).document

    fun apply(document: BimDocument, vararg command: BimCommand): BimCommandResult =
        BimCommandProcessor.execute(document, BimCommand.Batch(command.toList()))
}

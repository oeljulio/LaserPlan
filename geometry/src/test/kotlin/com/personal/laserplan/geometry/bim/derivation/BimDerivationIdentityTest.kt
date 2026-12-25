package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimDocumentId
import com.personal.laserplan.geometry.bim.BimNode
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.derivation.BimDerivationFixtures as F
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BimDerivationIdentityTest {
    private fun id(
        document: BimDocument,
        kind: BimDerivationKind = BimDerivationKind.WALL_BANDS,
        scope: BimDerivationScope = BimDerivationScope.Document,
        purpose: BimDerivationPurpose = BimDerivationPurpose.PRESENTATION
    ) = BimDerivationId.of(document, kind, scope, purpose)

    private fun plan(document: BimDocument) = id(
        document, BimDerivationKind.PLAN_PROJECTION, BimDerivationScope.Level(F.ground)
    )

    @Test
    fun fingerprintMatchesIndependentReferenceEncoding() {
        // Digests calculados fuera de Kotlin desde la codificación documentada.
        val document = BimCommandProcessor.execute(
            BimDocument.empty(id = BimDocumentId("golden")),
            BimCommand.Batch(listOf(
                BimCommand.PutNode(BimNode(BimNodeId("n1"), F.ground, BimPoint2(0.0, 0.0))),
                BimCommand.PutNode(BimNode(BimNodeId("n2"), F.ground, BimPoint2(1_000.0, 0.0))),
                BimCommand.PutWall(
                    BimWall(BimWallId("w1"), BimNodeId("n1"), BimNodeId("n2"), F.ground, 0.0, 100.0, 2_500.0)
                )
            ))
        ).document
        assertEquals(
            "d041908181d6db0930e682366dfc0cbd13fcb1070aae67d6927677fb5c369ec4",
            id(document).fingerprint.value
        )
        assertEquals(
            "39a4bbe726efdb3d52df1df3b5557fdc88049d0eac517cdfd44ca4112c9fd5c8",
            plan(document).fingerprint.value
        )
    }

    @Test
    fun identityDoesNotDependOnInsertionOrderInstancesOrLocale() {
        val first = F.document()
        val second = F.document(F.commands.reversed())
        assertEquals(id(first), id(second))
        assertEquals(plan(first), plan(second))

        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals(id(first), id(F.document()))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun negativeZeroIsTheSameInput() {
        val negative = F.apply(F.document(), BimCommand.PutNode(F.a.copy(position = BimPoint2(-0.0, -0.0)))).document
        assertTrue(id(F.document()).hasSameInputs(id(negative)))
    }

    @Test
    fun identifiesDocumentRevisionKindScopePurposeAndAlgorithm() {
        val document = F.document()
        val base = id(document)

        assertEquals(document.revision, base.sourceRevision)
        assertEquals(document.id, base.key.documentId)
        assertNotEquals(base, id(document, purpose = BimDerivationPurpose.SPATIAL_QUERY))
        assertNotEquals(base, id(document, kind = BimDerivationKind.WALL_SOLIDS))
        assertEquals(
            listOf("wall-kernel", "wall-solid"),
            id(document, kind = BimDerivationKind.WALL_SOLIDS).algorithmVersions.map { it.component }
        )
        assertFalseSameInputs(base, base.copy(algorithmVersions = listOf(BimComponentVersion("wall-kernel", 4))))
        assertFalseSameInputs(
            plan(document),
            id(document, BimDerivationKind.PLAN_PROJECTION, BimDerivationScope.Level(F.upper))
        )

        val other = BimCommandProcessor.execute(
            BimDocument.empty(id = BimDocumentId("other")), BimCommand.Batch(F.commands)
        ).document
        assertFalseSameInputs(base, id(other))
        // Las entradas son las mismas: solo la clave separa los documentos.
        assertEquals(base.fingerprint, id(other).fingerprint)

        assertFailsWith<IllegalArgumentException> {
            id(document, BimDerivationKind.WALL_BANDS, BimDerivationScope.Level(F.ground))
        }
        assertFailsWith<IllegalArgumentException> { id(document, BimDerivationKind.PLAN_PROJECTION) }
    }

    private fun assertFalseSameInputs(first: BimDerivationId, second: BimDerivationId) =
        assertTrue(!first.hasSameInputs(second), "No deberían compartir entradas: $first / $second")

    @Test
    fun dependenciesAreTypedSortedAndLimitedToWhatIsRead() {
        val document = F.document()
        val dependencies = plan(document).dependencies

        assertEquals(dependencies.sorted(), dependencies)
        assertTrue(BimElementRef.of(F.w1.id) in dependencies)
        assertTrue(BimElementRef.of(F.door.id) in dependencies)
        assertTrue(BimElementRef.of(F.w3.id) !in dependencies)
        assertTrue(BimElementRef.of(F.d.id) !in dependencies)
        assertTrue(BimElementRef.of(F.w3.id) in id(document).dependencies)
    }
}

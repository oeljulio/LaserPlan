package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimPoint2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BimDocumentPersistenceTest {
    @Test
    fun roundTripPreservesParametersIdentityAndRevision() {
        val first = BimDocument.empty().createWall(
            BimPoint2(0.125, -10.75), BimPoint2(1_200.5, 0.25),
            thicknessMm = 180.25, heightMm = 2_850.75
        ).document
        val second = first.createWallFromVertex(
            first.walls().single().endVertexId, BimPoint2(1_200.5, 900.125)
        ).document

        val decoded = BimDocumentPersistence.decode(BimDocumentPersistence.encode(second))

        assertEquals(second.revision, decoded.revision)
        assertEquals(second.levels(), decoded.levels())
        assertEquals(second.vertices(), decoded.vertices())
        assertEquals(second.walls(), decoded.walls())
        assertEquals(second.wallFootprint(second.walls().first().id),
            decoded.wallFootprint(decoded.walls().first().id))
    }

    @Test
    fun rejectsTamperedPayload() {
        val encoded = BimDocumentPersistence.encode(BimDocument.empty())
        val tampered = encoded.replace("\"Nivel 0\"", "\"Nivel alterado\"")
        assertFailsWith<PlanFormatException> {
            BimDocumentPersistence.decode(tampered)
        }
    }

    @Test
    fun rejectsLegacyPlanFormat() {
        assertFailsWith<PlanFormatException> {
            BimDocumentPersistence.decode("""{"format":"laserplan-plan","schemaVersion":5}""")
        }
    }

    @Test
    fun rejectsUnknownSchemaVersion() {
        val encoded = BimDocumentPersistence.encode(BimDocument.empty())
            .replace("\"schemaVersion\":1", "\"schemaVersion\":2")
        assertFailsWith<PlanUnsupportedVersionException> {
            BimDocumentPersistence.decode(encoded)
        }
    }
}

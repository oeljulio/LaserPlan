package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimPoint2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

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
        assertThrows(PlanFormatException::class.java) {
            BimDocumentPersistence.decode(tampered)
        }
    }

    @Test
    fun rejectsLegacyPlanFormat() {
        assertThrows(PlanFormatException::class.java) {
            BimDocumentPersistence.decode("""{"format":"laserplan-plan","schemaVersion":5}""")
        }
    }

    @Test
    fun rejectsUnknownSchemaVersion() {
        val encoded = BimDocumentPersistence.encode(BimDocument.empty())
            .replace("\"schemaVersion\":1", "\"schemaVersion\":2")
        assertThrows(PlanUnsupportedVersionException::class.java) {
            BimDocumentPersistence.decode(encoded)
        }
    }
}

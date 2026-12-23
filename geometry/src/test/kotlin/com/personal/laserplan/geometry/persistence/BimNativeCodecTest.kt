package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.bim.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

class BimNativeCodecTest {
    private fun completeDocument(): BimDocument {
        val document = BimDocument.empty("Casa de prueba")
        val levelId = document.levels().single().id
        val level = BimLevel(levelId, "Planta baja", 125.5, 2_800.0)
        val nodes = listOf(
            BimNode(BimNodeId("n1"), levelId, BimPoint2(0.125, 0.25)),
            BimNode(BimNodeId("n2"), levelId, BimPoint2(4_000.125, 0.25)),
            BimNode(BimNodeId("n3"), levelId, BimPoint2(4_000.125, 3_000.25)),
            BimNode(BimNodeId("n4"), levelId, BimPoint2(0.125, 3_000.25)),
            BimNode(BimNodeId("n5"), levelId, BimPoint2(8_000.125, 0.25)),
            BimNode(BimNodeId("n6"), levelId, BimPoint2(8_000.125, 3_000.25))
        )
        val walls = listOf(
            BimWall(BimWallId("w1"), nodes[0].id, nodes[1].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("w2"), nodes[1].id, nodes[2].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("w3"), nodes[2].id, nodes[3].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("w4"), nodes[3].id, nodes[0].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("w5"), nodes[1].id, nodes[4].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("w6"), nodes[4].id, nodes[5].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("w7"), nodes[5].id, nodes[2].id, levelId, 0.0, 150.0, 2_700.0)
        )
        val space = BimSpace(
            BimSpaceId("space-1"), "Estancia izquierda", levelId,
            listOf(nodes[0].id, nodes[1].id, nodes[2].id, nodes[3].id),
            listOf(walls[0].id, walls[1].id, walls[2].id, walls[3].id),
            BimSpaceVerticalExtent.LevelHeight
        )
        val unconnectedSpace = BimSpace(
            BimSpaceId("space-2"), "Estancia derecha", levelId,
            listOf(nodes[1].id, nodes[4].id, nodes[5].id, nodes[2].id),
            listOf(walls[4].id, walls[5].id, walls[6].id, walls[1].id),
            BimSpaceVerticalExtent.Unconnected(2_500.0)
        )
        val items = listOf<BimDraftingItem>(
            BimDraftingLine(BimDraftingId("d-line"), levelId, BimPoint2(20.0, 30.0), BimPoint2(120.0, 30.0)),
            BimDraftingPolyline(BimDraftingId("d-poly"), levelId, listOf(
                BimPoint2(10.0, 10.0), BimPoint2(20.0, 20.0), BimPoint2(40.0, 10.0)
            )),
            BimDraftingCircle(BimDraftingId("d-circle"), levelId, BimPoint2(200.0, 200.0), 25.0),
            BimDraftingPoint(BimDraftingId("d-point"), levelId, BimPoint2(225.0, 225.0)),
            BimDraftingRectangle(BimDraftingId("d-rect"), levelId, BimPoint2(300.0, 300.0), 80.0, 60.0),
            BimDraftingText(BimDraftingId("d-text"), levelId, BimPoint2(250.0, 250.0), "Nota", 20.0)
        )
        val commands = listOf(BimCommand.PutLevel(level)) +
            nodes.map { BimCommand.PutNode(it) } +
            walls.map { BimCommand.PutWall(it) } +
            listOf(
                BimCommand.PutOpening(BimOpening(
                    BimOpeningId("door-1"), walls.first().id, BimOpeningType.DOOR,
                    500.0, 900.0, BimSillHeight.Defined(0.0), 2_100.0
                )),
                BimCommand.PutOpening(BimOpening(
                    BimOpeningId("window-1"), walls.first().id, BimOpeningType.WINDOW,
                    1_800.0, 1_000.0, BimSillHeight.Defined(900.0), 1_200.0
                )),
                BimCommand.PutSpace(space),
                BimCommand.PutSpace(unconnectedSpace),
                BimCommand.PutDocumentation(BimDocumentationItem(
                    BimDocumentationId("note-1"), levelId, BimPoint2(300.0, 400.0), "Eje A", 18.0
                ))
            ) + items.map { BimCommand.PutDrafting(it) }
        return BimCommandProcessor.execute(document, BimCommand.Batch(commands)).document
    }

    @Test
    fun roundTripPreservesAllSemanticEntitiesAndIsDeterministic() {
        val source = completeDocument()
        val encoded = BimNativeCodec.encode(source)
        val decoded = BimNativeCodec.decode(encoded)
        assertEquals(source.id, decoded.id)
        assertEquals(source.name, decoded.name)
        assertEquals(source.revision, decoded.revision)
        assertEquals(source.levels(), decoded.levels())
        assertEquals(source.nodes(), decoded.nodes())
        assertEquals(source.walls(), decoded.walls())
        assertEquals(source.openings(), decoded.openings())
        assertEquals(source.spaces(), decoded.spaces())
        assertEquals(source.documentation(), decoded.documentation())
        assertEquals(source.draftingItems(), decoded.draftingItems())
        assertEquals(encoded, BimNativeCodec.encode(decoded))
    }

    @Test
    fun rejectsLegacyFormatAndUnsupportedSchemaWithoutMigration() {
        val encoded = BimNativeCodec.encode(BimDocument.empty())
        assertFailsWith<BimNativeFormatException> {
            BimNativeCodec.decode(encoded.replace("laserplan-bim", "laserplan-plan"))
        }
        assertFailsWith<BimNativeFormatException> {
            BimNativeCodec.decode(encoded.replace("\"schemaVersion\":2", "\"schemaVersion\":99"))
        }
    }

    private fun legacyV1(document: BimDocument): String {
        val encodedV2 = BimNativeCodec.encode(document)
        val root = JsonParser(JsonLexer(encodedV2).tokenize()).parse() as MutableMap<String, Any?>
        val payloadV2 = root["payload"] as MutableMap<String, Any?>
        val payloadV1 = payloadV2.toMutableMap().apply { remove("parameterProvenance") }
        val canonicalPayload = JsonWriter().write(payloadV1)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonicalPayload.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        return JsonWriter().write(linkedMapOf(
            "format" to "laserplan-bim",
            "schemaVersion" to 1,
            "payload" to payloadV1,
            "integrity" to digest
        ))
    }

    @Test
    fun v2RoundTripPreservesTypedNumericProvenance() {
        val source = completeDocument()
        val wall = source.walls().first()
        val withProvenance = BimCommandProcessor.execute(
            source,
            BimCommand.PutParameterProvenance(
                BimParameterProvenance(
                    wall.id.value,
                    BimNumericParameterIds.WALL_THICKNESS,
                    BimNumericOrigin.MANUAL,
                    "150.00",
                    resolutionMm = 0.1,
                    accuracyMm = 0.5
                )
            )
        ).document
        val encoded = BimNativeCodec.encode(withProvenance)
        val decoded = BimNativeCodec.decode(encoded)
        assertEquals(2, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(withProvenance.parameterProvenance(), decoded.parameterProvenance())
        assertEquals(encoded, BimNativeCodec.encode(decoded))
    }

    @Test
    fun changedSourceInvalidatesProvenanceAndUndoRestoresIt() {
        val source = completeDocument()
        val wall = source.walls().first()
        val tagged = BimCommandProcessor.execute(
            source,
            BimCommand.PutParameterProvenance(
                BimParameterProvenance(
                    wall.id.value, BimNumericParameterIds.WALL_THICKNESS,
                    BimNumericOrigin.MANUAL, "150.0"
                )
            )
        ).document
        val edit = BimCommandProcessor.execute(tagged, BimCommand.PutWall(wall.copy(thicknessMm = 175.0)))
        assertTrue(edit.document.parameterProvenance().isEmpty())
        val undone = BimCommandProcessor.undo(edit.document, edit.changeSet)
        assertEquals(tagged.parameterProvenance(), undone.document.parameterProvenance())
        assertEquals(150.0, undone.document.wall(wall.id)?.thicknessMm)
    }

    @Test
    fun explicitV1MigrationPreservesValuesAndMarksProvenanceUnknown() {
        val source = completeDocument()
        val legacy = legacyV1(source)
        val opened = BimNativeCodec.decode(legacy)
        assertTrue(opened.parameterProvenance().isEmpty())
        val migratedText = BimNativeCodec.migrateV1ToV2(legacy)
        val migrated = BimNativeCodec.decode(migratedText)
        assertEquals(2, BimNativeCodec.schemaVersionOf(migratedText))
        assertEquals(source.id, migrated.id)
        assertEquals(source.revision, migrated.revision)
        assertEquals(source.walls(), migrated.walls())
        assertFalse(migrated.parameterProvenance().isEmpty())
        assertTrue(migrated.parameterProvenance().all {
            it.origin == BimNumericOrigin.MIGRATED_UNKNOWN &&
                it.sourceDecimal == null && it.resolutionMm == null && it.accuracyMm == null
        })
        assertEquals(migratedText, BimNativeCodec.migrateV1ToV2(legacy))
    }

    @Test
    fun rejectsTamperingUnknownFieldsAndDuplicateKeys() {
        val encoded = BimNativeCodec.encode(BimDocument.empty())
        assertFailsWith<BimNativeFormatException> {
            BimNativeCodec.decode(encoded.replace("Proyecto BIM", "Documento alterado"))
        }
        assertFailsWith<BimNativeFormatException> {
            BimNativeCodec.decode(encoded.replace("\"format\":", "\"unknown\":0,\"format\":"))
        }
        assertFailsWith<BimNativeFormatException> {
            BimNativeCodec.decode("{\"format\":\"laserplan-bim\",\"format\":\"laserplan-bim\"}")
        }
    }

    @Test
    fun unsetSillIsPersistedExplicitlyRatherThanInvented() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val a = BimNode(BimNodeId("a"), levelId, BimPoint2(0.0, 0.0))
        val b = BimNode(BimNodeId("b"), levelId, BimPoint2(2_000.0, 0.0))
        val wall = BimWall(BimWallId("wall"), a.id, b.id, levelId, 0.0, 150.0, 2_700.0)
        val opening = BimOpening(
            BimOpeningId("old-window"), wall.id, BimOpeningType.WINDOW,
            500.0, 1_000.0, BimSillHeight.Unset, 1_000.0
        )
        val restored = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(listOf(
                BimCommand.PutNode(a), BimCommand.PutNode(b), BimCommand.PutWall(wall)
            ))
        ).document
        val raw = BimDocument(
            restored.id, restored.name, restored.revision,
            restored.levels().associateBy { it.id },
            restored.nodes().associateBy { it.id },
            restored.walls().associateBy { it.id },
            mapOf(opening.id to opening),
            restored.spaces().associateBy { it.id },
            restored.documentation().associateBy { it.id },
            restored.draftingItems().associateBy { it.id }
        )
        val decoded = BimNativeCodec.decode(BimNativeCodec.encode(raw))
        assertEquals(BimSillHeight.Unset, decoded.opening(opening.id)?.sillHeightMm)
    }
}

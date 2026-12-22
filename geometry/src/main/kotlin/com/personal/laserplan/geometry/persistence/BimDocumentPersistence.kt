package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLevel
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimModelException
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimVertex
import com.personal.laserplan.geometry.bim.BimVertexId
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallId
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Serialización nativa BIM v1.
 *
 * Persiste únicamente parámetros, identidades y relaciones del modelo; las
 * huellas 2D y cualquier representación 3D se reconstruyen desde el documento.
 * El hash SHA-256 detecta corrupción accidental, no autentica al autor.
 */
object BimDocumentPersistence {
    const val FORMAT_ID = "laserplan-bim"
    const val CURRENT_SCHEMA_VERSION = 1

    fun encode(document: BimDocument): String {
        val payload = linkedMapOf<String, Any?>(
            "revision" to document.revision,
            "levels" to document.levels().sortedBy { it.id.value }.map {
                mapOf("id" to it.id.value, "name" to it.name, "elevationMm" to it.elevationMm)
            },
            "vertices" to document.vertices().sortedBy { it.id.value }.map {
                mapOf("id" to it.id.value, "xMm" to it.position.xMm, "yMm" to it.position.yMm)
            },
            "walls" to document.walls().sortedBy { it.id.value }.map {
                mapOf(
                    "id" to it.id.value,
                    "startVertexId" to it.startVertexId.value,
                    "endVertexId" to it.endVertexId.value,
                    "levelId" to it.levelId.value,
                    "baseOffsetMm" to it.baseOffsetMm,
                    "thicknessMm" to it.thicknessMm,
                    "heightMm" to it.heightMm
                )
            }
        )
        val canonicalPayload = JsonWriter().write(payload)
        val root = linkedMapOf<String, Any?>(
            "format" to FORMAT_ID,
            "schemaVersion" to CURRENT_SCHEMA_VERSION,
            "payload" to payload,
            "integrity" to sha256(canonicalPayload)
        )
        return JsonWriter().write(root)
    }

    fun decode(text: String): BimDocument {
        try {
            val root = parseObject(text, "raíz")
            exactKeys(root, setOf("format", "schemaVersion", "payload", "integrity"), "raíz")
            if (string(root, "format", "raíz") != FORMAT_ID) {
                throw PlanFormatException("El identificador de formato no corresponde a un documento BIM.")
            }
            val version = integer(root, "schemaVersion", "raíz")
            if (version != CURRENT_SCHEMA_VERSION.toLong()) {
                throw PlanUnsupportedVersionException(version.toInt(), CURRENT_SCHEMA_VERSION)
            }
            val payload = objectValue(root["payload"], "payload")
            val integrity = string(root, "integrity", "raíz")
            val canonicalPayload = JsonWriter().write(payload)
            if (!constantTimeEquals(integrity, sha256(canonicalPayload))) {
                throw PlanFormatException("La integridad SHA-256 del documento BIM no coincide.")
            }
            exactKeys(payload, setOf("revision", "levels", "vertices", "walls"), "payload")
            val revision = integer(payload, "revision", "payload")
            if (revision < 0L) throw PlanFormatException("La revisión BIM no puede ser negativa.")

            val levels = array(payload, "levels", "payload").mapIndexed { index, value ->
                val path = "payload.levels[$index]"
                val item = objectValue(value, path)
                exactKeys(item, setOf("id", "name", "elevationMm"), path)
                BimLevel(
                    BimLevelId(string(item, "id", path)),
                    string(item, "name", path),
                    number(item, "elevationMm", path)
                )
            }
            val vertices = array(payload, "vertices", "payload").mapIndexed { index, value ->
                val path = "payload.vertices[$index]"
                val item = objectValue(value, path)
                exactKeys(item, setOf("id", "xMm", "yMm"), path)
                BimVertex(
                    BimVertexId(string(item, "id", path)),
                    BimPoint2(number(item, "xMm", path), number(item, "yMm", path))
                )
            }
            val walls = array(payload, "walls", "payload").mapIndexed { index, value ->
                val path = "payload.walls[$index]"
                val item = objectValue(value, path)
                exactKeys(
                    item,
                    setOf("id", "startVertexId", "endVertexId", "levelId",
                        "baseOffsetMm", "thicknessMm", "heightMm"),
                    path
                )
                BimWall(
                    id = BimWallId(string(item, "id", path)),
                    startVertexId = BimVertexId(string(item, "startVertexId", path)),
                    endVertexId = BimVertexId(string(item, "endVertexId", path)),
                    levelId = BimLevelId(string(item, "levelId", path)),
                    baseOffsetMm = number(item, "baseOffsetMm", path),
                    thicknessMm = number(item, "thicknessMm", path),
                    heightMm = number(item, "heightMm", path)
                )
            }
            return BimDocument.restore(revision, levels, vertices, walls)
        } catch (error: PlanPersistenceException) {
            throw error
        } catch (error: BimModelException) {
            throw PlanValidationException("El documento BIM no supera la validación del modelo: ${error.message}", error)
        } catch (error: Exception) {
            throw PlanFormatException("No se pudo decodificar el documento BIM: ${error.message}", error)
        }
    }

    private fun parseObject(text: String, label: String): Map<String, Any?> {
        if (text.isBlank()) throw PlanFormatException("El documento BIM está vacío.")
        val parsed = JsonParser(JsonLexer(text).tokenize()).parse()
        return objectValue(parsed, label)
    }

    private fun objectValue(value: Any?, path: String): Map<String, Any?> =
        value as? Map<String, Any?> ?: throw PlanFormatException("$path debe ser un objeto JSON.")

    private fun exactKeys(value: Map<String, Any?>, expected: Set<String>, path: String) {
        if (value.keys != expected) {
            val missing = expected - value.keys
            val extra = value.keys - expected
            throw PlanFormatException("$path tiene campos incorrectos. Faltan: $missing; sobran: $extra.")
        }
    }

    private fun string(value: Map<String, Any?>, key: String, path: String): String =
        value[key] as? String ?: throw PlanFormatException("$path.$key debe ser texto.")

    private fun integer(value: Map<String, Any?>, key: String, path: String): Long =
        (value[key] as? Long) ?: (value[key] as? Int)?.toLong()
        ?: throw PlanFormatException("$path.$key debe ser un entero.")

    private fun number(value: Map<String, Any?>, key: String, path: String): Double {
        val result = when (val raw = value[key]) {
            is Double -> raw
            is Long -> raw.toDouble()
            is Int -> raw.toDouble()
            else -> throw PlanFormatException("$path.$key debe ser numérico.")
        }
        if (!result.isFinite()) throw PlanFormatException("$path.$key debe ser finito.")
        return result
    }

    private fun array(value: Map<String, Any?>, key: String, path: String): List<Any?> =
        value[key] as? List<Any?> ?: throw PlanFormatException("$path.$key debe ser una lista.")

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun constantTimeEquals(left: String, right: String): Boolean =
        MessageDigest.isEqual(
            left.toByteArray(StandardCharsets.US_ASCII),
            right.toByteArray(StandardCharsets.US_ASCII)
        )
}

package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimDocument
import java.nio.file.Files
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.nio.file.AtomicMoveNotSupportedException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BimNativeFileStoreTest {
    @Test
    fun firstSaveAndSubsequentSaveKeepLastValidBackup() {
        val directory = Files.createTempDirectory("laserplan-bim-store")
        try {
            val first = BimDocument.empty("Primero")
            BimNativeFileStore.save(directory, first)
            assertTrue(Files.exists(directory.resolve(BimNativeFileStore.MAIN_FILE_NAME)))
            assertFalse(Files.exists(directory.resolve(BimNativeFileStore.BACKUP_FILE_NAME)))

            val level = first.levels().single()
            val second = BimCommandProcessor.execute(
                first,
                BimCommand.PutLevel(level.copy(name = "Segundo"))
            ).document
            BimNativeFileStore.save(directory, second)

            val backup = BimNativeCodec.decode(
                Files.readAllBytes(directory.resolve(BimNativeFileStore.BACKUP_FILE_NAME)).toString(Charsets.UTF_8)
            )
            assertEquals(first.revision, backup.revision)
            assertEquals(second.revision, BimNativeFileStore.load(directory).document.revision)
        } finally {
            deleteTree(directory)
        }
    }

    @Test
    fun corruptMainRecoversBackupWithoutMutatingEitherFile() {
        val directory = Files.createTempDirectory("laserplan-bim-recovery")
        try {
            val first = BimDocument.empty("Último válido")
            BimNativeFileStore.save(directory, first)
            val second = BimCommandProcessor.execute(
                first,
                BimCommand.PutLevel(first.levels().single().copy(name = "Nuevo"))
            ).document
            BimNativeFileStore.save(directory, second)

            val main = directory.resolve(BimNativeFileStore.MAIN_FILE_NAME)
            Files.writeString(main, "contenido dañado")
            val mainBefore = Files.readAllBytes(main)
            val backup = directory.resolve(BimNativeFileStore.BACKUP_FILE_NAME)
            val backupBefore = Files.readAllBytes(backup)

            val loaded = BimNativeFileStore.load(directory)
            assertEquals(BimNativeLoadSource.BACKUP, loaded.source)
            assertEquals(first.name, loaded.document.name)
            assertEquals(first.revision, loaded.document.revision)
            assertTrue(loaded.warning!!.isNotBlank())
            assertTrue(mainBefore.contentEquals(Files.readAllBytes(main)))
            assertTrue(backupBefore.contentEquals(Files.readAllBytes(backup)))
        } finally {
            deleteTree(directory)
        }
    }

    @Test
    fun anUnreadableMainIsKeptAsideBeforeSavingOverIt() {
        val directory = Files.createTempDirectory("laserplan-bim-unreadable")
        try {
            val first = BimDocument.empty("Válido")
            BimNativeFileStore.save(directory, first)
            val second = BimCommandProcessor.execute(
                first, BimCommand.PutLevel(first.levels().single().copy(name = "Nuevo"))
            ).document
            BimNativeFileStore.save(directory, second)
            val main = directory.resolve(BimNativeFileStore.MAIN_FILE_NAME)
            Files.writeString(main, "de una versión más nueva")

            val recovered = BimNativeFileStore.load(directory).document
            BimNativeFileStore.save(directory, recovered)

            val kept = Files.list(directory).use { files ->
                files.filter { it.fileName.toString().startsWith(BimNativeFileStore.UNREADABLE_PREFIX) }.toList()
            }
            assertEquals(1, kept.size)
            assertEquals("de una versión más nueva", Files.readString(kept.single()))
            assertEquals(recovered.revision, BimNativeFileStore.load(directory).document.revision)
        } finally {
            deleteTree(directory)
        }
    }

    @Test
    fun refusesToOverwriteWhenAllExistingCopiesAreInvalid() {
        val directory = Files.createTempDirectory("laserplan-bim-no-overwrite")
        try {
            val main = directory.resolve(BimNativeFileStore.MAIN_FILE_NAME)
            val backup = directory.resolve(BimNativeFileStore.BACKUP_FILE_NAME)
            Files.writeString(main, "main roto")
            Files.writeString(backup, "backup roto")
            val mainBefore = Files.readAllBytes(main)
            val backupBefore = Files.readAllBytes(backup)

            assertFailsWith<BimNativeFileStoreException> {
                BimNativeFileStore.save(directory, BimDocument.empty("No sobrescribir"))
            }
            assertTrue(mainBefore.contentEquals(Files.readAllBytes(main)))
            assertTrue(backupBefore.contentEquals(Files.readAllBytes(backup)))
        } finally {
            deleteTree(directory)
        }
    }

    @Test
    fun failedAtomicReplacementLeavesPreviousDestinationUntouched() {
        val directory = Files.createTempDirectory("laserplan-bim-atomic-failure")
        try {
            val target = directory.resolve(BimNativeFileStore.MAIN_FILE_NAME)
            val temporary = directory.resolve("model.bim.tmp-test")
            val previous = "documento anterior íntegro".toByteArray(Charsets.UTF_8)
            Files.write(target, previous)
            Files.writeString(temporary, "documento nuevo")

            assertFailsWith<BimNativeFileStoreException> {
                BimNativeFileStore.replaceAtomically(temporary, target, mover = { _, _ ->
                    throw AtomicMoveNotSupportedException(
                        temporary.toString(),
                        target.toString(),
                        "fallo simulado del proveedor"
                    )
                })
            }

            assertTrue(previous.contentEquals(Files.readAllBytes(target)))
            assertTrue(Files.exists(temporary))
        } finally {
            deleteTree(directory)
        }
    }

    @Test
    fun migrationUsesValidV1BackupWhenMainIsCorrupt() {
        val directory = Files.createTempDirectory("laserplan-bim-backup-migration")
        try {
            val legacy = legacyV1(BimDocument.empty("Recuperado desde v1"))
            val main = directory.resolve(BimNativeFileStore.MAIN_FILE_NAME)
            val backup = directory.resolve(BimNativeFileStore.BACKUP_FILE_NAME)
            Files.writeString(main, "principal dañado")
            Files.writeString(backup, legacy)

            val loaded = BimNativeFileStore.load(directory)
            assertEquals(BimNativeLoadSource.BACKUP, loaded.source)
            assertEquals(1, loaded.schemaVersion)
            assertTrue(BimNativeFileStore.migrateLoadedToV2(directory))

            assertEquals(2, BimNativeCodec.schemaVersionOf(Files.readString(main)))
            assertTrue(legacy.toByteArray(Charsets.UTF_8).contentEquals(Files.readAllBytes(backup)))
            assertEquals("Recuperado desde v1", BimNativeFileStore.load(directory).document.name)
        } finally {
            deleteTree(directory)
        }
    }

    @Test
    fun directorySyncFailureReportsThatAtomicReplacementIsAlreadyVisible() {
        val directory = Files.createTempDirectory("laserplan-bim-post-rename")
        try {
            val target = directory.resolve(BimNativeFileStore.MAIN_FILE_NAME)
            val temporary = directory.resolve("model.bim.tmp-test")
            Files.writeString(target, "anterior")
            Files.writeString(temporary, "nuevo")

            val error = assertFailsWith<BimNativeFileStoreException> {
                BimNativeFileStore.replaceAtomically(
                    temporary,
                    target,
                    syncDirectory = { throw java.io.IOException("fallo fsync directorio") }
                )
            }

            assertTrue(error.replacementCommitted)
            assertEquals("nuevo", Files.readString(target))
            assertFalse(Files.exists(temporary))
        } finally {
            deleteTree(directory)
        }
    }

    @Test
    fun emptyDirectoryReturnsAnUnsavedDocument() {
        val directory = Files.createTempDirectory("laserplan-bim-empty")
        try {
            val loaded = BimNativeFileStore.load(directory)
            assertEquals(BimNativeLoadSource.EMPTY, loaded.source)
            assertEquals(0L, loaded.document.revision)
            assertFalse(Files.exists(directory.resolve(BimNativeFileStore.MAIN_FILE_NAME)))
        } finally {
            deleteTree(directory)
        }
    }

    @Test
    fun explicitMigrationKeepsV1BackupAndNormalLoadDoesNotRewrite() {
        val directory = Files.createTempDirectory("laserplan-bim-migration")
        try {
            val source = BimDocument.empty("Documento v1")
            val legacy = legacyV1(source)
            val main = directory.resolve(BimNativeFileStore.MAIN_FILE_NAME)
            Files.writeString(main, legacy)
            val original = Files.readAllBytes(main)

            val loaded = BimNativeFileStore.load(directory)
            assertEquals(BimNativeLoadSource.MAIN, loaded.source)
            assertTrue(original.contentEquals(Files.readAllBytes(main)))
            assertFailsWith<BimNativeFileStoreException> {
                BimNativeFileStore.save(directory, loaded.document)
            }

            assertTrue(BimNativeFileStore.migrateToV2(directory))
            val backup = directory.resolve(BimNativeFileStore.BACKUP_FILE_NAME)
            assertTrue(original.contentEquals(Files.readAllBytes(backup)))
            val migratedText = Files.readString(main)
            assertEquals(2, BimNativeCodec.schemaVersionOf(migratedText))
            val migrated = BimNativeCodec.decode(migratedText)
            assertEquals(source.id, migrated.id)
            assertTrue(migrated.parameterProvenance().all {
                it.origin == com.personal.laserplan.geometry.bim.BimNumericOrigin.MIGRATED_UNKNOWN
            })
            assertFalse(BimNativeFileStore.migrateToV2(directory))
        } finally {
            deleteTree(directory)
        }
    }

    private fun legacyV1(source: BimDocument): String {
        val encodedV2 = BimNativeCodec.encode(source)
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

    private fun deleteTree(directory: java.nio.file.Path) {
        if (!Files.exists(directory)) return
        Files.walk(directory).use { paths ->
            paths.sorted(Comparator.reverseOrder<java.nio.file.Path>()).forEach { path ->
                Files.deleteIfExists(path)
            }
        }
    }
}

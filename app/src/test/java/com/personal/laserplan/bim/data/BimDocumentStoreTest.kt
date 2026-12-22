package com.personal.laserplan.bim.data

import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.project.AtomicFileStorage
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BimDocumentStoreTest {
    @Test fun savesAndLoadsNativeDocument() {
        val dir=Files.createTempDirectory("laserplan-bim-store").toFile()
        try {
            val store=BimDocumentStore(AtomicFileStorage(dir))
            val doc=BimDocument.empty().createWall(BimPoint2(0.0,0.0),BimPoint2(2500.0,0.0)).document
            store.save(doc)
            val loaded=store.load()
            assertEquals(BimDocumentSource.MAIN,loaded.source)
            assertEquals(doc.walls(),loaded.document.walls())
            assertEquals(doc.vertices(),loaded.document.vertices())
        } finally { dir.deleteRecursively() }
    }

    @Test fun recoversPreviousValidRevisionWhenMainIsCorrupt() {
        val dir=Files.createTempDirectory("laserplan-bim-recovery").toFile()
        try {
            val storage=AtomicFileStorage(dir); val store=BimDocumentStore(storage)
            val first=BimDocument.empty().createWall(BimPoint2(0.0,0.0),BimPoint2(1000.0,0.0)).document
            val second=first.createWall(BimPoint2(0.0,1000.0),BimPoint2(1000.0,1000.0)).document
            store.save(first); store.save(second)
            storage.writeAtomic(BimDocumentStore.MAIN_FILE,"{corrupt".toByteArray())
            val loaded=store.load()
            assertEquals(BimDocumentSource.BACKUP,loaded.source)
            assertEquals(first.revision,loaded.document.revision)
            assertEquals(1,loaded.document.walls().size)
            assertEquals(true,loaded.warning != null)
        } finally { dir.deleteRecursively() }
    }

    @Test fun refusesToLoadWhenBothCopiesAreInvalid() {
        val dir=Files.createTempDirectory("laserplan-bim-invalid").toFile()
        try {
            val storage=AtomicFileStorage(dir)
            storage.writeAtomic(BimDocumentStore.MAIN_FILE,"{bad".toByteArray())
            storage.writeAtomic(BimDocumentStore.BACKUP_FILE,"{also bad".toByteArray())
            assertThrows(BimDocumentStoreException::class.java) { BimDocumentStore(storage).load() }
        } finally { dir.deleteRecursively() }
    }

    @Test fun refusesToOverwriteDamagedMainAndBackup() {
        val dir=Files.createTempDirectory("laserplan-bim-preserve").toFile()
        try {
            val storage=AtomicFileStorage(dir)
            val main = "{damaged-main".toByteArray()
            val backup = "{damaged-backup".toByteArray()
            storage.writeAtomic(BimDocumentStore.MAIN_FILE, main)
            storage.writeAtomic(BimDocumentStore.BACKUP_FILE, backup)

            assertThrows(BimDocumentStoreException::class.java) {
                BimDocumentStore(storage).save(BimDocument.empty())
            }
            assertArrayEquals(main, requireNotNull(storage.read(BimDocumentStore.MAIN_FILE)))
            assertArrayEquals(backup, requireNotNull(storage.read(BimDocumentStore.BACKUP_FILE)))
        } finally { dir.deleteRecursively() }
    }
}

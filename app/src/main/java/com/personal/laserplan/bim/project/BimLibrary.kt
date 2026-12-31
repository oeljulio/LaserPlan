package com.personal.laserplan.bim.project

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLibraryItem
import com.personal.laserplan.geometry.bim.BimLibraryResolution
import com.personal.laserplan.geometry.bim.BimTypeLibrary
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import com.personal.laserplan.geometry.persistence.BimNativeFileStore
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path

/** Lo ocurrido al pedir un cambio en la biblioteca. */
sealed interface BimLibraryOutcome {
    /** Hecho, o no hacía falta; [message] lo cuenta. */
    data class Done(val message: String) : BimLibraryOutcome

    /** Nada se ha cambiado: hay que elegir una [BimLibraryResolution]. */
    data class Conflict(val conflicts: List<String>) : BimLibraryOutcome

    /** Nada se ha cambiado por el motivo de [message]. */
    data class Failed(val message: String) : BimLibraryOutcome
}

/**
 * Biblioteca de tipos de la app, guardada en [directory] con el mismo formato y
 * el mismo guardado atómico con copia que un proyecto. Cada operación se guarda
 * entera o no cambia nada. Si el archivo no se puede leer, no se sobrescribe.
 */
class BimLibrary(private val directory: Path) {
    private val loaded = runCatching { BimNativeFileStore.load(directory) }

    /** Motivo por el que la biblioteca no se puede usar; nulo si está bien. */
    val error: String? = loaded.exceptionOrNull()?.let { "No se puede leer la biblioteca: " + it.message }

    /** Aviso si se ha recuperado la última copia íntegra en lugar del archivo principal. */
    val warning: String? = loaded.getOrNull()?.warning

    /** Contenido actual: solo materiales y tipos. */
    var document by mutableStateOf(loaded.getOrNull()?.document ?: BimDocument.empty("Biblioteca"))
        private set

    /** Guarda en la biblioteca una copia del tipo [item] de [source]. */
    fun add(source: BimDocument, item: BimLibraryItem, resolution: BimLibraryResolution? = null) = change {
        val transfer = BimTypeLibrary.transfer(source, document, item, resolution)
        val command = transfer.command
        when {
            command == null && transfer.conflicts.isNotEmpty() && resolution == null ->
                BimLibraryOutcome.Conflict(transfer.conflicts)
            command == null && transfer.conflicts.isNotEmpty() ->
                BimLibraryOutcome.Done("Se conserva lo que había en la biblioteca.")
            command == null -> BimLibraryOutcome.Done("«" + item.name + "» ya estaba en la biblioteca.")
            else -> {
                store(run(document, command))
                BimLibraryOutcome.Done("«" + item.name + "» guardado en la biblioteca.")
            }
        }
    }

    /** Quita un tipo de la biblioteca; los proyectos conservan su copia. */
    fun remove(item: BimLibraryItem) = change {
        store(run(document, BimTypeLibrary.remove(document, item)))
        BimLibraryOutcome.Done("«" + item.name + "» quitado de la biblioteca.")
    }

    /** Escribe en [output] una copia de la biblioteca. */
    fun export(output: OutputStream?): BimLibraryOutcome = try {
        requireNotNull(output) { "No se pudo crear el archivo." }.use {
            check(error == null) { "La biblioteca no se puede leer; no se copia." }
            it.write(BimNativeCodec.encode(document).toByteArray(Charsets.UTF_8))
        }
        BimLibraryOutcome.Done("Copia de la biblioteca guardada.")
    } catch (failure: Exception) {
        BimLibraryOutcome.Failed("No se pudo exportar: " + failure.message)
    }

    /** Lee una copia exportada sin cambiar nada; rechaza lo que no sea una biblioteca. */
    fun read(input: InputStream?): BimDocument {
        val bytes = ByteArrayOutputStream()
        requireNotNull(input) { "No se pudo leer el archivo." }.use { stream ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                bytes.write(buffer, 0, count)
                if (bytes.size() > MAX_BYTES) throw IOException("El archivo es demasiado grande.")
            }
        }
        val found = BimNativeCodec.decode(bytes.toByteArray().toString(Charsets.UTF_8))
        val building = found.walls().isNotEmpty() || found.slabs().isNotEmpty() ||
            found.elements().isNotEmpty() || found.draftingItems().isNotEmpty() || found.spaces().isNotEmpty()
        if (building) throw IOException("Ese archivo es un proyecto, no una biblioteca.")
        return found
    }

    /**
     * Añade todos los tipos de [source]. Si alguno choca y no hay [resolution],
     * no se añade ninguno.
     */
    fun merge(source: BimDocument, resolution: BimLibraryResolution? = null) = change {
        var next = document
        val conflicts = LinkedHashSet<String>()
        var changed = 0
        for (item in BimTypeLibrary.items(source)) {
            val transfer = BimTypeLibrary.transfer(source, next, item, resolution)
            conflicts += transfer.conflicts
            transfer.command?.let { next = run(next, it); changed++ }
        }
        if (conflicts.isNotEmpty() && resolution == null) {
            BimLibraryOutcome.Conflict(conflicts.toList())
        } else {
            if (changed > 0) store(next)
            BimLibraryOutcome.Done(
                if (changed == 0) "No había nada nuevo que importar." else "Biblioteca importada."
            )
        }
    }

    private fun run(base: BimDocument, command: BimCommand) = BimCommandProcessor.execute(base, command).document

    private fun store(next: BimDocument) {
        Files.createDirectories(directory)
        BimNativeFileStore.save(directory, next)
        document = next
    }

    private fun change(action: () -> BimLibraryOutcome): BimLibraryOutcome {
        error?.let { return BimLibraryOutcome.Failed(it) }
        return try {
            action()
        } catch (failure: Exception) {
            BimLibraryOutcome.Failed(failure.message ?: "No se pudo cambiar la biblioteca.")
        }
    }

    private companion object {
        const val MAX_BYTES = 16 * 1024 * 1024
    }
}

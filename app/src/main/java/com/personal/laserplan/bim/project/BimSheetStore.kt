package com.personal.laserplan.bim.project

import com.personal.laserplan.geometry.bim.BimSheetSet
import com.personal.laserplan.geometry.persistence.BimSheetCodec
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/** Guarda las vistas y láminas junto al documento del proyecto. */
internal object BimSheetStore {
    /** Sin archivo no hay láminas; un archivo que no se lee es un fallo, no un proyecto vacío. */
    fun load(directory: Path): Result<BimSheetSet> = runCatching {
        val file = directory.resolve(BimSheetCodec.FILE_NAME)
        if (Files.isRegularFile(file)) BimSheetCodec.decode(Files.readAllBytes(file).toString(Charsets.UTF_8))
        else BimSheetSet()
    }

    /** Escribe en un temporal y lo sustituye de una vez. */
    fun save(directory: Path, set: BimSheetSet) {
        Files.createDirectories(directory)
        val file = directory.resolve(BimSheetCodec.FILE_NAME)
        val temporary = file.resolveSibling(BimSheetCodec.FILE_NAME + ".tmp")
        Files.write(temporary, BimSheetCodec.encode(set).toByteArray(Charsets.UTF_8))
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }
}

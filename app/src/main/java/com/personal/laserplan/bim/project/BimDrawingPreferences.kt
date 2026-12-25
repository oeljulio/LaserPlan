package com.personal.laserplan.bim.project

import com.personal.laserplan.geometry.bim.BimSnapKind
import com.personal.laserplan.geometry.bim.BimWallReference
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

/** Preferencias de dibujo; null en un campo conserva el valor por defecto. */
data class BimDrawingSettings(
    val wallReference: BimWallReference? = null,
    val wallThicknessMm: Double? = null,
    val offsetAim: Boolean? = null,
    val snapKinds: Set<BimSnapKind>? = null,
    /** Identidad del último tipo de muro usado para dibujar. */
    val wallTypeId: String? = null
)

/** Archivo de preferencias, común a todos los proyectos. */
class BimDrawingPreferences(private val file: Path) {
    /** Preferencias guardadas; un archivo ausente o ilegible no cambia nada. */
    fun load(): BimDrawingSettings {
        val values = Properties()
        try {
            Files.newInputStream(file).use(values::load)
        } catch (_: IOException) {
            return BimDrawingSettings()
        } catch (_: IllegalArgumentException) {
            return BimDrawingSettings()
        }
        return BimDrawingSettings(
            wallReference = BimWallReference.values().firstOrNull { it.name == values.getProperty("reference") },
            wallThicknessMm = values.getProperty("thickness")?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 },
            offsetAim = values.getProperty("offsetAim")?.toBoolean(),
            snapKinds = values.getProperty("snaps")?.split(',')
                ?.mapNotNull { name -> BimSnapKind.values().firstOrNull { it.name == name } }?.toSet(),
            wallTypeId = values.getProperty("wallType")?.takeIf { it.isNotBlank() }
        )
    }

    /** Guarda las preferencias completas; si falla, solo duran esta sesión. */
    fun save(settings: BimDrawingSettings) {
        val values = Properties()
        settings.wallReference?.let { values.setProperty("reference", it.name) }
        settings.wallThicknessMm?.let { values.setProperty("thickness", it.toString()) }
        settings.offsetAim?.let { values.setProperty("offsetAim", it.toString()) }
        settings.snapKinds?.let { kinds -> values.setProperty("snaps", kinds.joinToString(",") { it.name }) }
        settings.wallTypeId?.let { values.setProperty("wallType", it) }
        try {
            Files.newOutputStream(file).use { values.store(it, null) }
        } catch (_: IOException) {
            // La preferencia no es parte del plano: no se interrumpe el dibujo.
        }
    }
}

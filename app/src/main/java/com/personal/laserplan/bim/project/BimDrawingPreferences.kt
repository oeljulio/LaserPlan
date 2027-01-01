package com.personal.laserplan.bim.project

import com.personal.laserplan.geometry.bim.BimSnapKind
import com.personal.laserplan.geometry.bim.BimWallReference
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

/** Preferencias de dibujo; null en un campo conserva el valor por defecto. */
data class BimDrawingSettings(
    val wallReference: BimWallReference? = null,
    val wallThicknessMm: Double? = null,
    val offsetAim: Boolean? = null,
    val snapKinds: Set<BimSnapKind>? = null,
    /** Identidad del tipo de muro elegido para dibujar; nulo es genérico. */
    val wallTypeId: String? = null,
    /** Zona climática del proyecto. */
    val climateZone: String? = null,
    /** Medidas de huecos elegidas en el proyecto, como «DOOR:900:2100:0;…». */
    val openingSizes: String? = null,
    /** Tipos de puerta y ventana elegidos, como «DOOR=id;…». */
    val openingStyles: String? = null,
    /** Altura del plano de corte de la planta en el proyecto. */
    val cutHeightMm: Double? = null,
    /** Lámina del proyecto, como «A4:100:true». */
    val plan: String? = null,
    /** Cada muro empieza donde acaba el anterior. */
    val chainWalls: Boolean? = null,
    /** Ajuste de esquina en L a 90°. */
    val cornerSnap: Boolean? = null,
    /** Línea por la que miden las cotas al tocar. */
    val dimensionReference: String? = null,
    /** Ajustes de la herramienta Cota. */
    val cota: String? = null,
    /** Vistas de impresión del proyecto y la elegida. */
    val printViews: String? = null,
    val printView: Int? = null,
    /** Cajetín y norte del proyecto. */
    val titleBlock: String? = null,
    /** Espesor elegido para los forjados nuevos. */
    val slabThicknessMm: Double? = null,
    /** Tipo de forjado elegido en el proyecto. */
    val slabTypeId: String? = null,
    /** Valores de pilares, cubiertas, escaleras y huecos nuevos. */
    val building: String? = null,
    val roofTypeId: String? = null,
    /** Toque con dos dedos para deshacer o cancelar. */
    val twoFingerUndo: Boolean? = null,
    /** Altura de corte propia de cada planta, como «planta=mm;…». */
    val levelCuts: String? = null,
    /** Rangos cambiados a mano en las plantas, como «planta=desde,corte,hasta;…». */
    val viewRanges: String? = null
)

/** Archivo de preferencias, común a todos los proyectos. */
class BimDrawingPreferences(private val file: Path) {
    /** Ajustes propios del documento [id], para incluirlos en su copia de seguridad. */
    fun exportProject(id: String): Properties {
        val values = readAll()
        val result = Properties()
        values.stringPropertyNames().filter { it.endsWith(".$id") }
            .forEach { result.setProperty(it, values.getProperty(it)) }
        return result
    }

    /** Recupera los ajustes de una copia sin pisar los que ya existan. */
    fun importProject(id: String, copy: Properties) {
        val values = readAll()
        copy.stringPropertyNames().filter { it.endsWith(".$id") && !values.containsKey(it) }
            .forEach { values.setProperty(it, copy.getProperty(it)) }
        write(values)
    }

    private val backup: Path get() = file.resolveSibling(file.fileName.toString() + ".bak")

    private fun readAll(): Properties = read(file) ?: read(backup) ?: Properties()

    /** `null` si el archivo no existe o no se puede leer. */
    private fun read(source: Path): Properties? = try {
        Properties().apply { Files.newInputStream(source).use(::load) }
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    /**
     * Sustituye el archivo de una vez y conserva la versión anterior: un corte a mitad de
     * escritura no puede perder las vistas de impresión ni los cajetines.
     */
    private fun write(values: Properties) {
        if (read(file) != null) replace(backup, Files.readAllBytes(file))
        replace(file, ByteArrayOutputStream().also { values.store(it, null) }.toByteArray())
    }

    private fun replace(target: Path, bytes: ByteArray) {
        val temporary = target.resolveSibling(target.fileName.toString() + ".tmp")
        FileOutputStream(temporary.toFile()).use {
            it.write(bytes)
            it.fd.sync()
        }
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    /** Preferencias guardadas; un archivo ausente o ilegible no cambia nada. */
    fun load(projectId: String? = null): BimDrawingSettings {
        val values = readAll()
        return BimDrawingSettings(
            wallReference = BimWallReference.values().firstOrNull { it.name == values.getProperty("reference") },
            wallThicknessMm = values.getProperty("thickness")?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 },
            offsetAim = values.getProperty("offsetAim")?.toBoolean(),
            snapKinds = values.getProperty("snaps")?.split(',')
                ?.mapNotNull { name -> BimSnapKind.values().firstOrNull { it.name == name } }?.toSet(),
            wallTypeId = projectId?.let { values.getProperty("wallType.$it") },
            climateZone = projectId?.let { values.getProperty("zone.$it") },
            openingSizes = projectId?.let { values.getProperty("openings.$it") },
            openingStyles = projectId?.let { values.getProperty("styles.$it") },
            cutHeightMm = projectId?.let { values.getProperty("cut.$it") }?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it > 0.0 },
            plan = projectId?.let { values.getProperty("plan.$it") },
            chainWalls = values.getProperty("chain")?.toBoolean(),
            cornerSnap = values.getProperty("corner")?.toBoolean(),
            dimensionReference = values.getProperty("dimensionReference"),
            cota = values.getProperty("cota"),
            printViews = projectId?.let { values.getProperty("views.$it") },
            printView = projectId?.let { values.getProperty("view.$it") }?.toIntOrNull(),
            titleBlock = projectId?.let { values.getProperty("block.$it") },
            building = values.getProperty("building"),
            roofTypeId = projectId?.let { values.getProperty("roofType.$it") },
            twoFingerUndo = values.getProperty("twoFingerUndo")?.toBoolean(),
            slabTypeId = projectId?.let { values.getProperty("slabType.$it") },
            levelCuts = projectId?.let { values.getProperty("cuts.$it") },
            viewRanges = projectId?.let { values.getProperty("ranges.$it") },
            slabThicknessMm = values.getProperty("slab")?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 1.0 }
        )
    }

    /** Guarda las preferencias completas; si falla, solo duran esta sesión. */
    fun save(settings: BimDrawingSettings, projectId: String? = null) {
        // El tipo elegido es de cada proyecto: se conservan los de los demás.
        val values = readAll()
        settings.wallReference?.let { values.setProperty("reference", it.name) }
        settings.wallThicknessMm?.let { values.setProperty("thickness", it.toString()) }
        settings.offsetAim?.let { values.setProperty("offsetAim", it.toString()) }
        settings.snapKinds?.let { kinds -> values.setProperty("snaps", kinds.joinToString(",") { it.name }) }
        settings.chainWalls?.let { values.setProperty("chain", it.toString()) }
        settings.twoFingerUndo?.let { values.setProperty("twoFingerUndo", it.toString()) }
        settings.cornerSnap?.let { values.setProperty("corner", it.toString()) }
        settings.dimensionReference?.let { values.setProperty("dimensionReference", it) }
        settings.cota?.let { values.setProperty("cota", it) }
        settings.slabThicknessMm?.let { values.setProperty("slab", it.toString()) }
        if (projectId != null) {
            val key = "wallType.$projectId"
            settings.wallTypeId?.let { values.setProperty(key, it) } ?: values.remove(key)
            val zone = "zone.$projectId"
            settings.climateZone?.let { values.setProperty(zone, it) } ?: values.remove(zone)
            settings.openingSizes?.let { values.setProperty("openings.$projectId", it) }
            settings.openingStyles?.let { values.setProperty("styles.$projectId", it) }
            settings.cutHeightMm?.let { values.setProperty("cut.$projectId", it.toString()) }
            settings.levelCuts?.let { values.setProperty("cuts.$projectId", it) }
            settings.viewRanges?.let { values.setProperty("ranges.$projectId", it) }
            settings.plan?.let { values.setProperty("plan.$projectId", it) }
            settings.printViews?.let { values.setProperty("views.$projectId", it) }
            settings.printView?.let { values.setProperty("view.$projectId", it.toString()) }
            settings.titleBlock?.let { values.setProperty("block.$projectId", it) }
            settings.building?.let { values.setProperty("building", it) }
            settings.roofTypeId?.let { values.setProperty("roofType.$projectId", it) }
                ?: values.remove("roofType.$projectId")
            settings.slabTypeId?.let { values.setProperty("slabType.$projectId", it) }
                ?: values.remove("slabType.$projectId")
        }
        try {
            write(values)
        } catch (_: IOException) {
            // La preferencia no es parte del plano: no se interrumpe el dibujo.
        }
    }
}

package com.personal.laserplan.project

import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LayerPlan
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.LevelPlan
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.persistence.LoadedPlan
import com.personal.laserplan.geometry.persistence.PlanMetadata
import com.personal.laserplan.geometry.persistence.PlanPersistence
import com.personal.laserplan.geometry.persistence.PlanPersistenceException
import com.personal.laserplan.geometry.persistence.PlanValidationException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Origen del documento recuperado al cargar el proyecto activo.
 */
enum class ProjectSource {
    MAIN,
    AUTOSAVE,
    BACKUP
}

/**
 * Códigos de aviso no bloqueantes durante la carga.
 */
enum class ProjectLoadWarningCode {
    /** No existía el fichero principal y se usó otra fuente. */
    MAIN_MISSING,

    /** Se recuperó un autoguardado más reciente que el guardado manual. */
    AUTOSAVE_RECOVERED,

    /** Se recuperó la copia de seguridad por no haber una fuente más reciente válida. */
    BACKUP_RECOVERED,

    /** Un fichero existente estaba corrupto o era inválido y se ignoró. */
    INVALID_FILE_IGNORED,

    /** Se ignoró un autoguardado válido que pertenece a otra identidad de proyecto. */
    AUTOSAVE_FROM_OTHER_PROJECT,

    /** Se ignoró una copia válida que pertenece a otra identidad de proyecto. */
    BACKUP_FROM_OTHER_PROJECT
}

/**
 * Aviso de carga con el fichero implicado y un mensaje legible.
 */
data class ProjectLoadWarning(
    val code: ProjectLoadWarningCode,
    val fileName: String,
    val message: String
)

/**
 * Diagnóstico de un fichero que no pudo interpretarse durante una carga fallida.
 */
data class ProjectFileDiagnostic(
    val fileName: String,
    val message: String
)

/**
 * Resultado de una operación de carga. Una carga fallida nunca modifica los
 * ficheros almacenados ni el proyecto activo.
 */
sealed interface ProjectLoadResult {
    /** No existe ningún fichero de proyecto almacenado. */
    data object Empty : ProjectLoadResult

    /** Documento válido recuperado desde [source]. */
    data class Success(
        val plan: LoadedPlan,
        val source: ProjectSource,
        val warnings: List<ProjectLoadWarning> = emptyList()
    ) : ProjectLoadResult

    /** Existen ficheros, pero ninguno es válido. */
    data class Failure(
        val diagnostics: List<ProjectFileDiagnostic>
    ) : ProjectLoadResult
}

/**
 * Resultado de guardar o autoguardar un proyecto.
 */
data class ProjectSaveResult(
    val projectName: String,
    val savedAtEpochMs: Long,
    val projectId: String,
    val generation: Long
)

/**
 * Repositorio del ciclo de proyecto local y offline.
 *
 * Gestiona tres ficheros en almacenamiento privado:
 * - principal (`project.plan`): último guardado manual confirmado;
 * - copia (`project.plan.bak`): copia del principal manual anterior;
 * - autoguardado (`project.autosave`): última edición persistida
 *   automáticamente.
 *
 * Garantías:
 * - Toda escritura valida el documento codificado antes de tocar el disco y
 *   usa escritura atómica (temporal + sincronización + reemplazo atómico).
 * - El guardado manual publica primero el principal nuevo y después actualiza
 *   la copia con el principal anterior. Si falla la escritura del principal, el
 *   principal y la copia previa permanecen intactos. Si falla la actualización
 *   de la copia tras publicar el principal, el principal nuevo queda válido y
 *   la copia anterior se conserva (la copia se actualiza best-effort).
 * - Se persisten identidad (`projectId`) y generación lógica (`generation`)
 *   además del timestamp. La generación decide qué documento es más reciente
 *   dentro del mismo proyecto; el timestamp efectivo se mantiene monótono
 *   frente a retrocesos del reloj del sistema. Nunca se elige un autoguardado
 *   de otra identidad sobre el principal válido.
 * - Cargar nunca modifica ni elimina ficheros. Ante un fallo total devuelve
 *   [ProjectLoadResult.Failure] y el llamador conserva intacto el proyecto
 *   activo.
 * - Los temporales abandonados (`*.tmp`) se ignoran.
 * - Las operaciones públicas están serializadas en el repositorio, de modo que
 *   una lectura nunca observa una secuencia de guardado a medias aunque otro
 *   llamador no use el planificador del ViewModel.
 */
class ProjectRepository(
    private val storage: ProjectStorage,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val projectIdGenerator: () -> String = { UUID.randomUUID().toString() }
) {

    private var activeProjectId: String? = null
    private var activeGeneration: Long = 0L

    /**
     * Guardado manual. Devuelve el resultado o lanza [PlanPersistenceException]
     * / [ProjectStorageException].
     *
     * [projectId] permite iniciar explícitamente una identidad de proyecto
     * nueva; si se omite se conserva la identidad activa o la del principal
     * existente. El timestamp efectivo puede ser mayor que [savedAtEpochMs]
     * para mantenerse monótono respecto a los ficheros existentes.
     */
    @Synchronized
    fun save(
        projectName: String,
        elements: Map<GeometryId, GeometryElement>,
        savedAtEpochMs: Long = clock(),
        projectId: String? = null,
        levels: Map<LevelId, LevelElement>? = null,
        layers: Map<LayerId, LayerElement>? = null,
        materials: Map<MaterialId, MaterialElement>? = null
    ): ProjectSaveResult {
        val resolvedLevels = levels ?: LevelPlan.implicitDefaultLevels(elements)
        val resolvedLayers = layers ?: LayerPlan.implicitLayers(elements)
        val resolvedMaterials = materials ?: emptyMap()
        val mainBytes = storage.read(MAIN_FILE_NAME)
        val mainPlan = mainBytes?.let { decodePlanOrNull(it) }
        val autosavePlan = storage.read(AUTOSAVE_FILE_NAME)?.let { decodePlanOrNull(it) }
        val backupPlan = storage.read(BACKUP_FILE_NAME)?.let { decodePlanOrNull(it) }
        val existing = listOfNotNull(mainPlan, autosavePlan, backupPlan)

        val chosenId = resolveProjectId(projectId, mainPlan, autosavePlan, backupPlan)
        val generation = nextGeneration(chosenId, existing)
        val effectiveSavedAt = effectiveTimestamp(savedAtEpochMs, existing)
        val metadata = PlanMetadata(projectName, effectiveSavedAt, chosenId, generation)
        val bytes = encodeVerified(
            metadata,
            elements,
            resolvedLevels,
            resolvedLayers,
            resolvedMaterials
        )

        // Publicar primero el principal: si falla, la copia previa queda intacta.
        // El guardado manual aceptado no se cancela por una carga posterior:
        // FIFO lo ejecuta antes de la tarea de carga, que leerá este principal.
        storage.writeAtomic(MAIN_FILE_NAME, bytes)
        activeProjectId = chosenId
        activeGeneration = generation

        // Copia del principal anterior solo si pertenece al mismo proyecto.
        // Es best-effort: un fallo conserva la copia previa y no invalida el
        // principal ya confirmado.
        if (mainBytes != null && mainPlan != null && mainPlan.projectId == chosenId) {
            try {
                storage.writeAtomic(BACKUP_FILE_NAME, mainBytes)
            } catch (_: ProjectStorageException) {
                // La copia anterior permanece intacta; el principal nuevo es válido.
            }
        }

        // El autoguardado ya no es necesario; limpieza best-effort.
        try {
            storage.delete(AUTOSAVE_FILE_NAME)
        } catch (_: ProjectStorageException) {
            // La generación del principal ya lo hace preferible en la carga.
        }
        return ProjectSaveResult(
            projectName = metadata.projectName,
            savedAtEpochMs = metadata.savedAtEpochMs,
            projectId = metadata.projectId,
            generation = metadata.generation
        )
    }

    /**
     * Autoguardado. Solo escribe el fichero de autoguardado de forma atómica;
     * nunca modifica el guardado manual ni su copia de seguridad.
     *
     * Si se proporciona [commitGate] y la puerta se invalida antes de la
     * confirmación atómica en disco, no se publica el autoguardado y se
     * devuelve null (el fichero previo permanece intacto).
     */
    @Synchronized
    fun autosave(
        projectName: String,
        elements: Map<GeometryId, GeometryElement>,
        savedAtEpochMs: Long = clock(),
        projectId: String? = null,
        commitGate: AtomicCommitGate? = null,
        levels: Map<LevelId, LevelElement>? = null,
        layers: Map<LayerId, LayerElement>? = null,
        materials: Map<MaterialId, MaterialElement>? = null
    ): ProjectSaveResult? {
        if (commitGate != null && !commitGate.isCurrent()) return null
        val resolvedLevels = levels ?: LevelPlan.implicitDefaultLevels(elements)
        val resolvedLayers = layers ?: LayerPlan.implicitLayers(elements)
        val resolvedMaterials = materials ?: emptyMap()
        val mainPlan = storage.read(MAIN_FILE_NAME)?.let { decodePlanOrNull(it) }
        val autosavePlan = storage.read(AUTOSAVE_FILE_NAME)?.let { decodePlanOrNull(it) }
        val backupPlan = storage.read(BACKUP_FILE_NAME)?.let { decodePlanOrNull(it) }
        val existing = listOfNotNull(mainPlan, autosavePlan, backupPlan)

        val chosenId = resolveProjectId(projectId, mainPlan, autosavePlan, backupPlan)
        val generation = nextGeneration(chosenId, existing)
        val effectiveSavedAt = effectiveTimestamp(savedAtEpochMs, existing)
        val metadata = PlanMetadata(projectName, effectiveSavedAt, chosenId, generation)
        val bytes = encodeVerified(
            metadata,
            elements,
            resolvedLevels,
            resolvedLayers,
            resolvedMaterials
        )

        val committed = if (commitGate != null) {
            storage.writeAtomicGuarded(AUTOSAVE_FILE_NAME, bytes, commitGate)
        } else {
            storage.writeAtomic(AUTOSAVE_FILE_NAME, bytes)
            true
        }
        if (!committed) return null
        activeProjectId = chosenId
        activeGeneration = generation
        return ProjectSaveResult(
            projectName = metadata.projectName,
            savedAtEpochMs = metadata.savedAtEpochMs,
            projectId = metadata.projectId,
            generation = metadata.generation
        )
    }

    /**
     * Carga el proyecto recuperable más reciente sin modificar ficheros.
     */
    @Synchronized
    fun load(): ProjectLoadResult {
        val main = inspect(MAIN_FILE_NAME)
        val autosave = inspect(AUTOSAVE_FILE_NAME)
        val backup = inspect(BACKUP_FILE_NAME)

        val inspected = listOf(main, autosave, backup)
        val existingInvalid = inspected.filterIsInstance<Inspected.Invalid>()
        val valid = inspected.filterIsInstance<Inspected.Valid>()

        if (valid.isEmpty()) {
            if (existingInvalid.isEmpty()) return ProjectLoadResult.Empty
            return ProjectLoadResult.Failure(
                existingInvalid.map { ProjectFileDiagnostic(it.fileName, it.message) }
            )
        }

        val mainValid = main as? Inspected.Valid
        val autosaveValid = autosave as? Inspected.Valid
        val backupValid = backup as? Inspected.Valid

        val chosen: Pair<Inspected.Valid, ProjectSource> = when {
            mainValid != null -> {
                val sameProject = listOfNotNull(mainValid, autosaveValid, backupValid)
                    .filter { it.plan.projectId == mainValid.plan.projectId }
                val newest = sameProject.fold(mainValid) { best, candidate ->
                    if (isNewer(candidate.plan, best.plan)) candidate else best
                }
                val source = when (newest.fileName) {
                    MAIN_FILE_NAME -> ProjectSource.MAIN
                    AUTOSAVE_FILE_NAME -> ProjectSource.AUTOSAVE
                    else -> ProjectSource.BACKUP
                }
                newest to source
            }
            autosaveValid != null && backupValid != null ->
                if (isNewerOrEqual(autosaveValid.plan, backupValid.plan)) {
                    autosaveValid to ProjectSource.AUTOSAVE
                } else {
                    backupValid to ProjectSource.BACKUP
                }
            autosaveValid != null -> autosaveValid to ProjectSource.AUTOSAVE
            backupValid != null -> backupValid to ProjectSource.BACKUP
            else -> {
                // Defensivo: valid no está vacío y todas las combinaciones
                // relevantes están cubiertas; nunca se lanza desde load().
                val fallback = valid.first()
                val source = when (fallback.fileName) {
                    MAIN_FILE_NAME -> ProjectSource.MAIN
                    AUTOSAVE_FILE_NAME -> ProjectSource.AUTOSAVE
                    else -> ProjectSource.BACKUP
                }
                fallback to source
            }
        }

        activeProjectId = chosen.first.plan.projectId
        activeGeneration = chosen.first.plan.generation

        val warnings = mutableListOf<ProjectLoadWarning>()
        if (chosen.second != ProjectSource.MAIN && main is Inspected.Missing) {
            warnings += ProjectLoadWarning(
                code = ProjectLoadWarningCode.MAIN_MISSING,
                fileName = MAIN_FILE_NAME,
                message = "No existe el guardado principal; se recuperó ${chosen.first.fileName}"
            )
        }
        if (chosen.second == ProjectSource.AUTOSAVE) {
            warnings += ProjectLoadWarning(
                code = ProjectLoadWarningCode.AUTOSAVE_RECOVERED,
                fileName = AUTOSAVE_FILE_NAME,
                message = "Se recuperó el autoguardado más reciente"
            )
        }
        if (chosen.second == ProjectSource.BACKUP) {
            warnings += ProjectLoadWarning(
                code = ProjectLoadWarningCode.BACKUP_RECOVERED,
                fileName = BACKUP_FILE_NAME,
                message = "Se recuperó la copia de seguridad"
            )
        }
        if (autosaveValid != null &&
            chosen.second != ProjectSource.AUTOSAVE &&
            chosen.first.plan.projectId != autosaveValid.plan.projectId
        ) {
            warnings += ProjectLoadWarning(
                code = ProjectLoadWarningCode.AUTOSAVE_FROM_OTHER_PROJECT,
                fileName = AUTOSAVE_FILE_NAME,
                message = "Se ignoró el autoguardado de otro proyecto"
            )
        }
        if (backupValid != null &&
            chosen.second != ProjectSource.BACKUP &&
            chosen.first.plan.projectId != backupValid.plan.projectId
        ) {
            warnings += ProjectLoadWarning(
                code = ProjectLoadWarningCode.BACKUP_FROM_OTHER_PROJECT,
                fileName = BACKUP_FILE_NAME,
                message = "Se ignoró la copia de seguridad de otro proyecto"
            )
        }
        for (invalid in existingInvalid) {
            if (invalid.fileName != chosen.first.fileName) {
                warnings += ProjectLoadWarning(
                    code = ProjectLoadWarningCode.INVALID_FILE_IGNORED,
                    fileName = invalid.fileName,
                    message = "Se ignoró ${invalid.fileName}: ${invalid.message}"
                )
            }
        }

        return ProjectLoadResult.Success(
            plan = chosen.first.plan,
            source = chosen.second,
            warnings = warnings
        )
    }

    private fun isNewer(candidate: LoadedPlan, reference: LoadedPlan): Boolean =
        candidate.generation > reference.generation ||
            (candidate.generation == reference.generation &&
                candidate.savedAtEpochMs > reference.savedAtEpochMs)

    private fun isNewerOrEqual(candidate: LoadedPlan, reference: LoadedPlan): Boolean =
        candidate.generation > reference.generation ||
            (candidate.generation == reference.generation &&
                candidate.savedAtEpochMs >= reference.savedAtEpochMs)

    private fun resolveProjectId(
        requested: String?,
        main: LoadedPlan?,
        autosave: LoadedPlan?,
        backup: LoadedPlan?
    ): String {
        val explicit = requested ?: activeProjectId ?: main?.projectId
            ?: autosave?.projectId ?: backup?.projectId
        val id = explicit ?: projectIdGenerator()
        if (id.isBlank()) {
            throw PlanValidationException("El identificador de proyecto no puede estar vacío")
        }
        return id
    }

    private fun nextGeneration(projectId: String, existing: List<LoadedPlan>): Long {
        val maxExisting = existing
            .filter { it.projectId == projectId }
            .maxOfOrNull { it.generation } ?: 0L
        val activeBase = if (activeProjectId == projectId) activeGeneration else 0L
        val base = maxOf(maxExisting, activeBase)
        if (base == Long.MAX_VALUE) {
            throw PlanValidationException("La generación del proyecto está agotada")
        }
        return base + 1L
    }

    private fun effectiveTimestamp(requested: Long, existing: List<LoadedPlan>): Long {
        if (requested < 0L) {
            throw PlanValidationException(
                "savedAtEpochMs no puede ser negativo: $requested"
            )
        }
        val maxExisting = existing.maxOfOrNull { it.savedAtEpochMs } ?: -1L
        val minimum = if (maxExisting == Long.MAX_VALUE) Long.MAX_VALUE else maxExisting + 1L
        return maxOf(requested, minimum)
    }

    /**
     * Verifica el round-trip antes de tocar disco. Todas las entidades
     * persistibles actuales son data classes inmutables cuya igualdad de valor
     * es reproducible desde DTO (los derivados `axis`/`placement` se recalculan
     * de forma exacta); si una entidad futura deja de cumplirlo, el fallo es
     * seguro (no se escribe) y debe añadirse su migración/verificación.
     */
    private fun encodeVerified(
        metadata: PlanMetadata,
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>,
        layers: Map<LayerId, LayerElement>,
        materials: Map<MaterialId, MaterialElement>
    ): ByteArray {
        val text = PlanPersistence.encode(metadata, elements, levels, layers, materials)
        // Verificar antes de escribir: un fallo de codificación jamás debe
        // llegar al almacenamiento ni sustituir el último guardado válido.
        val decoded = PlanPersistence.decode(text)
        if (decoded.projectName != metadata.projectName ||
            decoded.savedAtEpochMs != metadata.savedAtEpochMs ||
            decoded.projectId != metadata.projectId ||
            decoded.generation != metadata.generation ||
            decoded.elements != elements ||
            decoded.levels != levels ||
            decoded.layers != layers ||
            decoded.materials != materials
        ) {
            throw PlanValidationException(
                "El documento codificado no reproduce exactamente el proyecto"
            )
        }
        return text.toByteArray(StandardCharsets.UTF_8)
    }

    private fun decodePlanOrNull(bytes: ByteArray): LoadedPlan? {
        val text = decodeUtf8(bytes) ?: return null
        return try {
            PlanPersistence.decode(text)
        } catch (_: PlanPersistenceException) {
            null
        }
    }

    private fun inspect(fileName: String): Inspected {
        val bytes = try {
            storage.read(fileName)
        } catch (e: ProjectStorageException) {
            return Inspected.Invalid(fileName, e.message ?: "Error de lectura")
        } ?: return Inspected.Missing(fileName)

        val text = decodeUtf8(bytes)
            ?: return Inspected.Invalid(fileName, "El fichero no es UTF-8 válido")
        return try {
            Inspected.Valid(fileName, PlanPersistence.decode(text))
        } catch (e: PlanPersistenceException) {
            Inspected.Invalid(fileName, e.message ?: "Documento inválido")
        }
    }

    private fun decodeUtf8(bytes: ByteArray): String? {
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }

    private sealed interface Inspected {
        data class Missing(val fileName: String) : Inspected
        data class Valid(val fileName: String, val plan: LoadedPlan) : Inspected
        data class Invalid(val fileName: String, val message: String) : Inspected
    }

    companion object {
        const val DEFAULT_PROJECT_NAME: String = "Proyecto"
        const val MAIN_FILE_NAME: String = "project.plan"
        const val BACKUP_FILE_NAME: String = "project.plan.bak"
        const val AUTOSAVE_FILE_NAME: String = "project.autosave"
    }
}

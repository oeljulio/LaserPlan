package com.personal.laserplan.project

import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.persistence.PlanValidationException
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Resumen de solo lectura de un proyecto almacenado, usado para listarlo y
 * seleccionarlo sin abrirlo en el editor.
 *
 * [key] es el identificador interno de almacenamiento (no depende del nombre
 * visible). [isValid] es verdadero cuando existe al menos un fichero válido y
 * [ProjectRepository.load] puede recuperar un plano. Un proyecto con todos sus
 * ficheros dañados se lista con [isValid] falso para no ocultar datos, pero no
 * se abre.
 */
data class ProjectSummary(
    val key: String,
    val projectId: String?,
    val name: String?,
    val savedAtEpochMs: Long?,
    val generation: Long?,
    val source: ProjectSource?,
    val hasMain: Boolean,
    val hasBackup: Boolean,
    val hasAutosave: Boolean,
    val isValid: Boolean,
    val warnings: List<ProjectLoadWarning> = emptyList(),
    val diagnostics: List<ProjectFileDiagnostic> = emptyList()
)

/**
 * Resultado de crear un proyecto nuevo con su documento principal inicial.
 */
data class CreatedProject(
    val key: String,
    val projectId: String,
    val projectName: String,
    val savedAtEpochMs: Long,
    val repository: ProjectRepository
)

/**
 * Biblioteca local de proyectos independientes.
 *
 * Cada proyecto nuevo se almacena en su propio subdirectorio
 * `p-<sha256(projectId)>` bajo el directorio raíz privado de la aplicación,
 * con los mismos tres ficheros F6.1 dentro (`project.plan`,
 * `project.plan.bak` y `project.autosave`). Así el aislamiento entre proyectos
 * es estructural: un guardado o autoguardado de un proyecto nunca puede leer,
 * sobrescribir ni mezclarse con otro.
 *
 * Compatibilidad F6.1: los ficheros antiguos situados directamente en la raíz
 * (`filesDir/projects/project.plan`, `.plan.bak`, `.autosave`) se conservan sin
 * migración destructiva y se exponen como un proyecto legado con clave
 * [LEGACY_KEY]. Cargar desde la biblioteca nunca modifica ni elimina ficheros.
 *
 * Todas las operaciones de catálogo están sincronizadas. El acceso a los
 * ficheros de un proyecto se hace a través de su [ProjectRepository], cuyas
 * operaciones también están sincronizadas.
 */
class ProjectLibrary(
    private val rootDirectory: File,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val projectIdGenerator: () -> String = { UUID.randomUUID().toString() },
    private val storageFactory: (File) -> ProjectStorage = { AtomicFileStorage(it) }
) {

    /**
     * Lista los proyectos almacenados de forma determinista: más recientes por
     * `savedAtEpochMs` (los dañados al final), luego por nombre y clave.
     */
    @Synchronized
    fun listProjects(): List<ProjectSummary> {
        val summaries = mutableListOf<ProjectSummary>()

        inspectNamespace(LEGACY_KEY, rootDirectory)?.let { summaries.add(it) }

        val children = rootDirectory.listFiles()
            ?.filter { it.isDirectory && isProjectDirectoryKey(it.name) }
            ?.sortedBy { it.name }
            .orEmpty()
        for (child in children) {
            inspectNamespace(child.name, child)?.let { summaries.add(it) }
        }

        return summaries.sortedWith(
            compareByDescending<ProjectSummary> { it.savedAtEpochMs ?: Long.MIN_VALUE }
                .thenBy { it.name ?: "" }
                .thenBy { it.key }
        )
    }

    /**
     * Devuelve un repositorio nuevo ligado al espacio de almacenamiento de
     * [key], o null si la clave no es válida. El repositorio se entrega sin
     * cargar; el llamador debe ejecutar `load()` si desea abrir el proyecto.
     */
    @Synchronized
    fun repositoryFor(key: String): ProjectRepository? {
        val directory = resolveDirectory(key) ?: return null
        return newRepository(directory)
    }

    /**
     * Crea un proyecto nuevo con identidad propia y nombre visible. El plano
     * inicial (normalmente vacío) se valida y publica de forma atómica como
     * documento principal; ante un fallo no queda ningún proyecto parcial.
     */
    @Synchronized
    fun createProject(
        projectName: String,
        elements: Map<GeometryId, GeometryElement> = emptyMap(),
        levels: Map<LevelId, LevelElement>? = null,
        layers: Map<LayerId, LayerElement>? = null,
        materials: Map<MaterialId, MaterialElement>? = null
    ): CreatedProject {
        val trimmedName = projectName.trim()
        if (trimmedName.isEmpty()) {
            throw PlanValidationException("El nombre del proyecto no puede estar vacío")
        }

        val existing = listProjects()
        val existingIds = existing.mapNotNull { it.projectId }.toMutableSet()
        var projectId: String? = null
        var key: String? = null
        for (attempt in 0 until MAX_ID_ATTEMPTS) {
            val candidate = projectIdGenerator()
            if (candidate.isBlank()) {
                throw PlanValidationException(
                    "El identificador generado para el proyecto no puede estar vacío"
                )
            }
            val candidateKey = projectKeyFor(candidate)
            val candidateDirectory = File(rootDirectory, candidateKey)
            if (existingIds.add(candidate) &&
                candidateKey != LEGACY_KEY &&
                !candidateDirectory.exists()
            ) {
                projectId = candidate
                key = candidateKey
                break
            }
        }
        val chosenId = projectId
        val chosenKey = key
        if (chosenId == null || chosenKey == null) {
            throw PlanValidationException(
                "No se pudo generar un identificador único para el proyecto"
            )
        }

        val projectDirectory = File(rootDirectory, chosenKey)
        val repository = newRepository(projectDirectory)
        try {
            val saved = repository.save(
                projectName = trimmedName,
                elements = elements,
                projectId = chosenId,
                levels = levels,
                layers = layers,
                materials = materials
            )
            return CreatedProject(
                key = chosenKey,
                projectId = chosenId,
                projectName = trimmedName,
                savedAtEpochMs = saved.savedAtEpochMs,
                repository = repository
            )
        } catch (e: Exception) {
            cleanupFailedProjectDirectory(projectDirectory)
            throw e
        }
    }

    private fun inspectNamespace(key: String, directory: File): ProjectSummary? {
        val storage = storageFactory(directory)
        val hasMain = storageFileExists(storage, ProjectRepository.MAIN_FILE_NAME)
        val hasBackup = storageFileExists(storage, ProjectRepository.BACKUP_FILE_NAME)
        val hasAutosave = storageFileExists(storage, ProjectRepository.AUTOSAVE_FILE_NAME)
        if (!hasMain && !hasBackup && !hasAutosave) return null

        val repository = ProjectRepository(
            storage = storage,
            clock = clock,
            projectIdGenerator = projectIdGenerator
        )
        return when (val loaded = repository.load()) {
            is ProjectLoadResult.Success -> ProjectSummary(
                key = key,
                projectId = loaded.plan.projectId,
                name = loaded.plan.projectName,
                savedAtEpochMs = loaded.plan.savedAtEpochMs,
                generation = loaded.plan.generation,
                source = loaded.source,
                hasMain = hasMain,
                hasBackup = hasBackup,
                hasAutosave = hasAutosave,
                isValid = true,
                warnings = loaded.warnings
            )
            is ProjectLoadResult.Failure -> ProjectSummary(
                key = key,
                projectId = null,
                name = null,
                savedAtEpochMs = null,
                generation = null,
                source = null,
                hasMain = hasMain,
                hasBackup = hasBackup,
                hasAutosave = hasAutosave,
                isValid = false,
                diagnostics = loaded.diagnostics
            )
            ProjectLoadResult.Empty -> null
        }
    }

    private fun storageFileExists(storage: ProjectStorage, name: String): Boolean = try {
        storage.exists(name)
    } catch (_: ProjectStorageException) {
        false
    }

    private fun newRepository(directory: File): ProjectRepository = ProjectRepository(
        storage = storageFactory(directory),
        clock = clock,
        projectIdGenerator = projectIdGenerator
    )

    private fun resolveDirectory(key: String): File? = when {
        key == LEGACY_KEY -> rootDirectory
        isProjectDirectoryKey(key) -> File(rootDirectory, key)
        else -> null
    }

    private fun cleanupFailedProjectDirectory(projectDirectory: File) {
        try {
            val children = projectDirectory.listFiles().orEmpty()
            if (children.all { it.isFile && it.name.endsWith(".tmp") }) {
                children.forEach { it.delete() }
                projectDirectory.delete()
            }
        } catch (_: SecurityException) {
            // Limpieza best-effort: no oculta el fallo original de creación.
        }
    }

    companion object {
        const val LEGACY_KEY: String = "legacy"

        private const val PROJECT_KEY_PREFIX = "p-"
        private const val MAX_ID_ATTEMPTS = 1_000

        /**
         * Clave segura y determinista para un directorio de proyecto. Usa
         * SHA-256 para admitir cualquier `projectId` no vacío sin permitir
         * traversal ni nombres de ruta arbitrarios.
         */
        fun projectKeyFor(projectId: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(projectId.toByteArray(Charsets.UTF_8))
            val hex = buildString(digest.size * 2) {
                for (byte in digest) {
                    val value = byte.toInt() and 0xFF
                    append(HEX[value ushr 4])
                    append(HEX[value and 0x0F])
                }
            }
            return PROJECT_KEY_PREFIX + hex
        }

        private const val HEX = "0123456789abcdef"

        private fun isProjectDirectoryKey(key: String): Boolean {
            if (!key.startsWith(PROJECT_KEY_PREFIX)) return false
            val hash = key.substring(PROJECT_KEY_PREFIX.length)
            return hash.length == 64 && hash.all { it in '0'..'9' || it in 'a'..'f' }
        }
    }
}

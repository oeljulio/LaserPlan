package com.personal.laserplan.bim.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.link.BimLink
import com.personal.laserplan.bim.project.BimProject
import com.personal.laserplan.bim.project.BimProjectsViewModel
import com.personal.laserplan.geometry.persistence.BimNativeFileStore
import java.io.IOException
import java.nio.file.Files
import java.text.DateFormat
import java.util.Date

/** Instante del último guardado del modelo; `null` si todavía no se ha guardado. */
private fun lastSaved(project: BimProject): Long? = try {
    Files.getLastModifiedTime(project.directory.resolve(BimNativeFileStore.MAIN_FILE_NAME)).toMillis()
} catch (_: IOException) {
    null
}

/**
 * Pantalla de inicio: continuar, proyecto nuevo o importado, recientes, papelera plegada
 * (restaurar no abre el proyecto) y el aviso del editor de objetos (aún en diseño).
 *
 * @param onEnter pasa al editor con el proyecto abierto.
 */
@Composable
fun BimHomeScreen(projects: BimProjectsViewModel, onEnter: () -> Unit) {
    var creating by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null &&
            projects.import(runCatching { context.contentResolver.openInputStream(uri) }.getOrNull())
        ) onEnter()
    }
    val current = projects.current.id
    var trashOpen by rememberSaveable { mutableStateOf(false) }
    var libraryOpen by rememberSaveable { mutableStateOf(false) }
    if (libraryOpen) BimLibraryManager(projects.library) { libraryOpen = false }
    var linkOpen by rememberSaveable { mutableStateOf(false) }
    if (linkOpen) BimLinkDialog { linkOpen = false }
    // Recientes primero, como en la pantalla de inicio de otros programas BIM.
    val others = remember(current, projects.notice, projects.listRevision) {
        projects.list().filter { it.id != current }
            .map { it to lastSaved(it) }
            .sortedByDescending { it.second ?: 0L }
    }
    val trashed = remember(current, projects.notice, projects.listRevision) {
        projects.deleted().map { it to lastSaved(it) }.sortedByDescending { it.second ?: 0L }
    }
    val dates = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    // La fecha distingue los proyectos con el mismo nombre.
    fun savedText(saved: Long?) = saved?.let { "Guardado " + dates.format(Date(it)) } ?: "Sin dibujo todavía"
    val currentSaved = remember(current, projects.notice) { lastSaved(projects.current) }
    val touch = Modifier.heightIn(min = 48.dp)

    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("LaserPlan", style = MaterialTheme.typography.headlineMedium)

        Card(
            onClick = onEnter, modifier = Modifier.fillMaxWidth().testTag("home-continue"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Continuar: " + projects.current.name, style = MaterialTheme.typography.titleMedium)
                Text(savedText(currentSaved), style = MaterialTheme.typography.bodySmall)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { creating = !creating }, modifier = touch.weight(1f)) { Text("Nuevo proyecto") }
            OutlinedButton(onClick = { import.launch(arrayOf("*/*")) }, modifier = touch.weight(1f)) {
                Text("Importar copia")
            }
        }
        if (creating) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre (opcional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("home-project-name")
                )
                Button(onClick = {
                    projects.create(name)
                    name = ""
                    creating = false
                    onEnter()
                }) { Text("Crear") }
            }
        }

        OutlinedButton(onClick = { libraryOpen = true }, modifier = touch.fillMaxWidth().testTag("home-library")) {
            Text("Biblioteca de tipos")
        }

        OutlinedButton(onClick = { linkOpen = true }, modifier = touch.fillMaxWidth().testTag("home-claude")) {
            Text(
                when {
                    !BimLink.active -> "Conectar con Claude"
                    BimLink.reached -> "● Claude conectado"
                    else -> "○ Claude: buscando el servidor"
                }
            )
        }

        projects.notice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        if (others.isNotEmpty()) {
            Text("Recientes", style = MaterialTheme.typography.titleMedium)
            others.forEach { (project, saved) ->
                Card(
                    onClick = {
                        projects.open(project.id)
                        onEnter()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(project.name, style = MaterialTheme.typography.titleSmall)
                        Text(savedText(saved), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (trashed.isNotEmpty()) {
            TextButton(onClick = { trashOpen = !trashOpen }, modifier = touch.testTag("home-trash")) {
                Text((if (trashOpen) "▾ " else "▸ ") + "Papelera (" + trashed.size + ")")
            }
            if (trashOpen) trashed.forEach { (project, saved) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(project.name, style = MaterialTheme.typography.titleSmall)
                        Text(savedText(saved), style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { projects.restore(project.id) }, modifier = touch) { Text("Restaurar") }
                }
            }
        }

        Text("Nuevo objeto paramétrico", style = MaterialTheme.typography.titleSmall)
        Text("En diseño: todavía no está disponible.", style = MaterialTheme.typography.bodySmall)
    }
}

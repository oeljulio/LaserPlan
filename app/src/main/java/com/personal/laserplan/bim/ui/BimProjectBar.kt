package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.project.BimProjectsViewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.personal.laserplan.bim.project.BimProjectStore

/** Nombre del proyecto abierto y diálogo para crear, renombrar o abrir otro. */
@Composable
fun BimProjectBar(projects: BimProjectsViewModel) {
    var shown by remember { mutableStateOf(false) }
    var deleting by remember(projects.current.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val export = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) projects.export(runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull())
        shown = true
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) projects.import(runCatching { context.contentResolver.openInputStream(uri) }.getOrNull())
        shown = true
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // El nombre abre los proyectos.
        TextButton(onClick = { shown = true }) {
            Text(
                projects.current.name + " ▾",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    if (!shown) return
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { shown = false },
        title = { Text("Proyectos") },
        text = {
            Column(modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("project-name-field")
                )
                Row {
                    TextButton(
                        onClick = { projects.create(name); shown = false },
                        enabled = name.isNotBlank()
                    ) { Text("Crear nuevo") }
                    TextButton(
                        onClick = { projects.rename(name); shown = false },
                        enabled = name.isNotBlank()
                    ) { Text("Renombrar actual") }
                }
                Text("Copia de seguridad", style = MaterialTheme.typography.titleSmall)
                Row {
                    TextButton(onClick = { export.launch(projects.current.name + ".laserplan") }) {
                        Text("Exportar")
                    }
                    TextButton(onClick = { import.launch(arrayOf("*/*")) }) { Text("Importar") }
                }
                projects.notice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (projects.current.id != BimProjectStore.MAIN_ID) {
                    TextButton(onClick = {
                        if (deleting) projects.deleteCurrent() else deleting = true
                    }) { Text(if (deleting) "Confirmar: a la papelera" else "Borrar este proyecto") }
                }
                Text("Abrir", style = MaterialTheme.typography.titleSmall)
                projects.list().forEach { project ->
                    TextButton(
                        onClick = { projects.open(project.id); shown = false },
                        enabled = project.id != projects.current.id,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(project.name) }
                }
                val trashed = projects.deleted()
                if (trashed.isNotEmpty()) {
                    Text("Papelera (toca para recuperar)", style = MaterialTheme.typography.titleSmall)
                    trashed.forEach { project ->
                        TextButton(
                            onClick = { projects.restore(project.id); shown = false },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(project.name) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { shown = false }) { Text("Cerrar") } }
    )
}

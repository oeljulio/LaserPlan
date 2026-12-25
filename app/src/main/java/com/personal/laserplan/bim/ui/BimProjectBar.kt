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

/** Nombre del proyecto abierto y diálogo para crear, renombrar o abrir otro. */
@Composable
fun BimProjectBar(projects: BimProjectsViewModel) {
    var shown by remember { mutableStateOf(false) }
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
                Text("Abrir", style = MaterialTheme.typography.titleSmall)
                projects.list().forEach { project ->
                    TextButton(
                        onClick = { projects.open(project.id); shown = false },
                        enabled = project.id != projects.current.id,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(project.name) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { shown = false }) { Text("Cerrar") } }
    )
}

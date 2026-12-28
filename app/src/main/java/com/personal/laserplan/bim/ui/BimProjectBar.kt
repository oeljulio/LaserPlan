package com.personal.laserplan.bim.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.PaddingValues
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

/** Vuelta al inicio, nombre del proyecto abierto y sus opciones: renombrar, exportar y borrar. */
@Composable
fun BimProjectBar(projects: BimProjectsViewModel, onHome: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    var deleting by remember(projects.current.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val export = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) projects.export(runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull())
        shown = true
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = onHome,
            modifier = Modifier.testTag("go-home").semantics { contentDescription = "Inicio" },
            contentPadding = PaddingValues(horizontal = 6.dp)
        ) { Text("⌂", style = MaterialTheme.typography.titleLarge) }
        // El nombre abre las opciones del proyecto abierto.
        TextButton(onClick = { shown = true }, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Text(
                projects.current.name + " ▾",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    if (!shown) return
    var name by remember(projects.current.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { shown = false },
        title = { Text("Proyecto") },
        text = {
            Column(modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("project-name-field")
                )
                TextButton(
                    onClick = { projects.rename(name); shown = false },
                    enabled = name.isNotBlank()
                ) { Text("Renombrar") }
                Text("Copia de seguridad", style = MaterialTheme.typography.titleSmall)
                Row {
                    TextButton(onClick = { export.launch(projects.current.name + ".laserplan") }) {
                        Text("Exportar")
                    }
                }
                projects.notice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (projects.current.id != BimProjectStore.MAIN_ID) {
                    TextButton(onClick = {
                        if (deleting) {
                            projects.deleteCurrent()
                            shown = false
                            onHome()
                        } else {
                            deleting = true
                        }
                    }) { Text(if (deleting) "Confirmar: a la papelera" else "Borrar este proyecto") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { shown = false }) { Text("Cerrar") } }
    )
}

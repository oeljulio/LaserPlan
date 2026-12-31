package com.personal.laserplan.bim.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.addFromLibrary
import com.personal.laserplan.bim.project.BimLibrary
import com.personal.laserplan.bim.project.BimLibraryOutcome
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLibraryItem
import com.personal.laserplan.geometry.bim.BimLibraryKind
import com.personal.laserplan.geometry.bim.BimLibraryResolution
import com.personal.laserplan.geometry.bim.BimTypeLibrary

/** Biblioteca de tipos de la app; nula donde no hay almacenamiento, como en algunas pruebas. */
val LocalBimLibrary = staticCompositionLocalOf<BimLibrary?> { null }

/** Pregunta qué hacer cuando lo que llega choca con lo que ya hay. */
@Composable
private fun BimConflictDialog(
    conflicts: List<String>,
    onChoose: (BimLibraryResolution) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ya hay algo distinto") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                conflicts.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                listOf(
                    BimLibraryResolution.KEEP_EXISTING to "Conservar lo que hay",
                    BimLibraryResolution.KEEP_BOTH to "Guardar las dos versiones",
                    BimLibraryResolution.REPLACE to "Reemplazar (cambia también lo que lo usa)"
                ).forEach { (resolution, label) ->
                    OutlinedButton(onClick = { onChoose(resolution) }, modifier = Modifier.fillMaxWidth()) {
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

/**
 * Lista los tipos de la biblioteca que admite [accepts] y añade al proyecto el
 * elegido; [onAdded] recibe el ID con el que queda en el proyecto.
 */
@Composable
internal fun BimLibraryPicker(
    library: BimLibrary,
    viewModel: BimEditorViewModel,
    accepts: (BimDocument, BimLibraryItem) -> Boolean,
    onAdded: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pending by remember { mutableStateOf<Pair<BimLibraryItem, List<String>>?>(null) }
    fun add(item: BimLibraryItem, resolution: BimLibraryResolution?) {
        val addition = viewModel.addFromLibrary(library.document, item, resolution)
        if (addition.typeId == null && addition.conflicts.isNotEmpty()) {
            pending = item to addition.conflicts
        } else {
            addition.typeId?.let(onAdded)
            onDismiss()
        }
    }
    val asked = pending
    if (asked != null) {
        BimConflictDialog(asked.second, onChoose = { add(asked.first, it) }, onDismiss = onDismiss)
        return
    }
    val items = BimTypeLibrary.items(library.document).filter { accepts(library.document, it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Desde la biblioteca") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                library.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (items.isEmpty()) {
                    Text("No hay ninguno todavía. Guarda un tipo desde su editor con «Guardar en biblioteca».")
                }
                items.forEach { item ->
                    TextButton(
                        onClick = { add(item, null) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(item.name) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

/** Guarda en la biblioteca el tipo [typeId] de [document], tal como está guardado. */
@Composable
internal fun BimSaveToLibraryButton(document: BimDocument, kind: BimLibraryKind, typeId: String) {
    val library = LocalBimLibrary.current ?: return
    var outcome by remember(typeId) { mutableStateOf<BimLibraryOutcome?>(null) }
    fun save(resolution: BimLibraryResolution?) {
        val item = BimTypeLibrary.items(document).firstOrNull { it.kind == kind && it.id == typeId } ?: return
        outcome = library.add(document, item, resolution)
    }
    OutlinedButton(
        onClick = { save(null) }, modifier = Modifier.fillMaxWidth().testTag("library-save")
    ) { Text("Guardar en biblioteca") }
    when (val result = outcome) {
        is BimLibraryOutcome.Done -> Text(result.message, style = MaterialTheme.typography.bodySmall)
        is BimLibraryOutcome.Failed -> Text(
            result.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall
        )
        is BimLibraryOutcome.Conflict ->
            BimConflictDialog(result.conflicts, onChoose = ::save, onDismiss = { outcome = null })
        null -> Unit
    }
}

/** Al guardar un tipo usado por varias piezas: cambiarlas todas o crear otro tipo para una. */
@Composable
internal fun BimTypeScopeDialog(
    count: Int,
    pieces: String,
    onAll: () -> Unit,
    onOne: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Este tipo lo usan $count $pieces") },
        text = {
            Column {
                OutlinedButton(onClick = onAll, modifier = Modifier.fillMaxWidth()) {
                    Text("Cambiar los $count")
                }
                OutlinedButton(onClick = onOne, modifier = Modifier.fillMaxWidth()) {
                    Text("Tipo nuevo solo para el seleccionado")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

/** Consultar, quitar, exportar e importar la biblioteca desde el inicio. */
@Composable
internal fun BimLibraryManager(library: BimLibrary, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<BimLibraryItem?>(null) }
    var pending by remember { mutableStateOf<Pair<BimDocument, List<String>>?>(null) }
    fun show(outcome: BimLibraryOutcome) {
        message = when (outcome) {
            is BimLibraryOutcome.Done -> outcome.message
            is BimLibraryOutcome.Failed -> outcome.message
            is BimLibraryOutcome.Conflict -> null
        }
    }
    fun merge(source: BimDocument, resolution: BimLibraryResolution?) {
        val outcome = library.merge(source, resolution)
        pending = if (outcome is BimLibraryOutcome.Conflict) source to outcome.conflicts else null
        show(outcome)
    }
    val export = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            show(library.export(runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()))
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { library.read(context.contentResolver.openInputStream(uri)) }
                .onSuccess { merge(it, null) }
                .onFailure { message = "No se pudo importar: " + it.message }
        }
    }
    val asked = pending
    if (asked != null) {
        BimConflictDialog(asked.second, onChoose = { merge(asked.first, it) }, onDismiss = { pending = null })
        return
    }
    val items = BimTypeLibrary.items(library.document)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Biblioteca de tipos") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                library.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                library.warning?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (items.isEmpty()) {
                    Text("Vacía. Guarda tipos desde su editor con «Guardar en biblioteca».")
                }
                BimLibraryKind.values().forEach { kind ->
                    val group = items.filter { it.kind == kind }
                    if (group.isNotEmpty()) Text(kind.label, style = MaterialTheme.typography.titleSmall)
                    group.forEach { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(item.name, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                if (removing == item) {
                                    show(library.remove(item))
                                    removing = null
                                } else {
                                    removing = item
                                }
                            }) { Text(if (removing == item) "Confirmar" else "Quitar") }
                        }
                    }
                }
                Row {
                    TextButton(
                        onClick = { export.launch("biblioteca.laserlib") }, enabled = library.error == null
                    ) { Text("Exportar") }
                    TextButton(
                        onClick = { import.launch(arrayOf("*/*")) }, enabled = library.error == null
                    ) { Text("Importar") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}

package com.personal.laserplan.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.personal.laserplan.R
import com.personal.laserplan.editor.DecimalInput
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId

private fun formatLevelInput(value: Double): String =
    if (value.isFinite() && value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        value.toString()
    }

/**
 * Gestor de niveles del proyecto: seleccionar activo, crear, editar
 * nombre/elevación/altura, reordenar y eliminar niveles vacíos.
 *
 * La UI solo emite intents; el ViewModel valida y registra Undo/Redo.
 */
@Composable
internal fun LevelManagerDialog(
    levels: List<LevelElement>,
    activeLevelId: LevelId,
    busy: Boolean,
    errorText: String?,
    onIntent: (EditorIntent) -> Unit,
    onDismiss: () -> Unit
) {
    var editingLevelId by remember { mutableStateOf<LevelId?>(null) }
    var showCreateForm by remember { mutableStateOf(false) }
    val activeSuffix = stringResource(R.string.level_manager_active)
    val moveUpDescription = stringResource(R.string.level_manager_up)
    val moveDownDescription = stringResource(R.string.level_manager_down)
    val editDescription = stringResource(R.string.level_manager_edit)
    val deleteDescription = stringResource(R.string.level_manager_delete)

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.level_manager_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.level_manager_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (errorText != null) {
                    Text(
                        text = errorText,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                levels.forEachIndexed { index, level ->
                    if (editingLevelId == level.id) {
                        LevelEditorForm(
                            key = "edit-${level.id.value}",
                            title = stringResource(R.string.level_edit_title),
                            initialName = level.name,
                            initialElevation = formatLevelInput(level.elevationMm),
                            initialHeight = formatLevelInput(level.heightMm),
                            confirmLabel = stringResource(R.string.level_manager_save),
                            enabled = !busy,
                            onCancel = { editingLevelId = null },
                            onConfirm = { name, elevation, height ->
                                onIntent(
                                    EditorIntent.UpdateLevel(
                                        level.id,
                                        name,
                                        elevation,
                                        height
                                    )
                                )
                                editingLevelId = null
                            }
                        )
                    } else {
                        val summary = stringResource(
                            R.string.level_manager_summary,
                            formatLevelInput(level.elevationMm),
                            formatLevelInput(level.heightMm)
                        )
                        val displayName = if (level.id == activeLevelId) {
                            "${level.name} $activeSuffix"
                        } else {
                            level.name
                        }
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onIntent(EditorIntent.SetActiveLevel(level.id))
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        Text(
                                            text = displayName,
                                            fontWeight = if (level.id == activeLevelId) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            }
                                        )
                                        Text(
                                            text = summary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { editingLevelId = level.id },
                                    enabled = !busy,
                                    modifier = Modifier.semantics {
                                        contentDescription = "$editDescription: ${level.name}"
                                    }
                                ) { Text("✎") }
                                TextButton(
                                    onClick = {
                                        onIntent(
                                            EditorIntent.ReorderLevel(level.id, index - 1)
                                        )
                                    },
                                    enabled = !busy && index > 0,
                                    modifier = Modifier.semantics {
                                        contentDescription = "$moveUpDescription: ${level.name}"
                                    }
                                ) { Text("↑") }
                                TextButton(
                                    onClick = {
                                        onIntent(
                                            EditorIntent.ReorderLevel(level.id, index + 1)
                                        )
                                    },
                                    enabled = !busy && index < levels.lastIndex,
                                    modifier = Modifier.semantics {
                                        contentDescription = "$moveDownDescription: ${level.name}"
                                    }
                                ) { Text("↓") }
                                TextButton(
                                    onClick = { onIntent(EditorIntent.DeleteLevel(level.id)) },
                                    enabled = !busy && levels.size > 1,
                                    modifier = Modifier.semantics {
                                        contentDescription = "$deleteDescription: ${level.name}"
                                    }
                                ) { Text("🗑") }
                            }
                        }
                    }
                    HorizontalDivider()
                }
                if (showCreateForm) {
                    LevelEditorForm(
                        key = "create",
                        title = stringResource(R.string.level_create_title),
                        initialName = "",
                        initialElevation = "0",
                        initialHeight = LevelElement.DEFAULT_LEVEL_HEIGHT_MM.toLong().toString(),
                        confirmLabel = stringResource(R.string.level_manager_add),
                        enabled = !busy,
                        onCancel = { showCreateForm = false },
                        onConfirm = { name, elevation, height ->
                            onIntent(EditorIntent.CreateLevel(name, elevation, height))
                            showCreateForm = false
                        }
                    )
                } else {
                    OutlinedButton(
                        onClick = { showCreateForm = true },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.level_manager_add))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun LevelEditorForm(
    key: String,
    title: String,
    initialName: String,
    initialElevation: String,
    initialHeight: String,
    confirmLabel: String,
    enabled: Boolean,
    onCancel: () -> Unit,
    onConfirm: (String, Double, Double) -> Unit
) {
    var name by remember(key) { mutableStateOf(initialName) }
    var elevationText by remember(key) { mutableStateOf(initialElevation) }
    var heightText by remember(key) { mutableStateOf(initialHeight) }
    val trimmedName = name.trim()
    val elevation = DecimalInput.parse(elevationText)
    val height = DecimalInput.parse(heightText)
    val nameValid = trimmedName.isNotEmpty()
    val elevationValid = elevation != null
    val heightValid = height != null && height > 0.0
    val valid = nameValid && elevationValid && heightValid
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = title, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.level_name_label)) },
            singleLine = true,
            enabled = enabled,
            isError = name.isNotEmpty() && !nameValid,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = elevationText,
            onValueChange = { elevationText = it },
            label = { Text(stringResource(R.string.level_elevation_label)) },
            singleLine = true,
            enabled = enabled,
            isError = elevationText.isNotEmpty() && !elevationValid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = heightText,
            onValueChange = { heightText = it },
            label = { Text(stringResource(R.string.level_height_label)) },
            singleLine = true,
            enabled = enabled,
            isError = heightText.isNotEmpty() && !heightValid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        if (!nameValid && name.isNotEmpty()) {
            Text(
                text = stringResource(R.string.error_level_name_required),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        } else if (!elevationValid && elevationText.isNotEmpty()) {
            Text(
                text = stringResource(R.string.error_level_elevation_invalid),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        } else if (!heightValid && heightText.isNotEmpty()) {
            Text(
                text = stringResource(R.string.error_level_height_invalid),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onCancel, enabled = enabled) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = {
                    if (valid && elevation != null && height != null) {
                        onConfirm(trimmedName, elevation, height)
                    }
                },
                enabled = enabled && valid
            ) {
                Text(confirmLabel)
            }
        }
    }
}

package com.personal.laserplan.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.project.ProjectSource
import com.personal.laserplan.project.ProjectSummary
import java.text.DateFormat
import java.util.Date

/**
 * Pantalla inicial de LaserPlan. No abre ningún proyecto automáticamente:
 * ofrece crear uno nuevo o elegir uno guardado.
 */
@Composable
fun ProjectHomeScreen(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    val busy = state.isLoadingProject || state.isSavingProject
    val errorMessage = state.errorMessage
    val errorText = errorMessage?.let { editorMessageText(it) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = { showNewProjectDialog = true },
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Text(stringResource(R.string.action_new_project))
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                showPicker = true
                onIntent(EditorIntent.RefreshProjects)
            },
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Text(stringResource(R.string.action_load_project))
        }
        if (state.isLoadingProject) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.action_loading_project),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        if (errorText != null) {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = errorText,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    if (showNewProjectDialog) {
        NewProjectDialog(
            isBusy = busy,
            onDismiss = { showNewProjectDialog = false },
            onConfirm = { name ->
                showNewProjectDialog = false
                onIntent(EditorIntent.RequestCreateProject(name))
            }
        )
    }
    if (showPicker) {
        ProjectPickerDialog(
            state = state,
            onDismiss = { showPicker = false },
            onSelect = { key ->
                showPicker = false
                onIntent(EditorIntent.RequestOpenProject(key))
            }
        )
    }
}

@Composable
internal fun NewProjectDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val initialName = stringResource(R.string.default_project_name)
    var name by remember { mutableStateOf(initialName) }
    val trimmed = name.trim()
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(stringResource(R.string.new_project_dialog_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.field_project_name)) },
                singleLine = true,
                enabled = !isBusy,
                isError = trimmed.isEmpty()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (trimmed.isNotEmpty() && !isBusy) onConfirm(trimmed) },
                enabled = trimmed.isNotEmpty() && !isBusy
            ) {
                Text(stringResource(R.string.action_create_project))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
internal fun ProjectPickerDialog(
    state: EditorUiState,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val busy = state.isLoadingProject || state.isSavingProject
    val listError = state.projectListErrorMessage
    val dateFormatter = remember {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.project_picker_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    state.isLoadingProjects -> {
                        Text(stringResource(R.string.project_picker_loading))
                    }
                    listError != null -> {
                        Text(
                            text = editorMessageText(listError),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    state.availableProjects.isEmpty() -> {
                        Text(stringResource(R.string.project_picker_empty))
                    }
                    else -> {
                        state.availableProjects.forEach { summary ->
                            ProjectPickerRow(
                                summary = summary,
                                isCurrent = summary.key == state.activeProjectKey,
                                enabled = summary.isValid && !busy,
                                dateFormatter = dateFormatter,
                                onSelect = { onSelect(summary.key) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun ProjectPickerRow(
    summary: ProjectSummary,
    isCurrent: Boolean,
    enabled: Boolean,
    dateFormatter: DateFormat,
    onSelect: () -> Unit
) {
    val damagedLabel = stringResource(R.string.project_damaged)
    val unreadableLabel = stringResource(R.string.project_unreadable)
    val currentSuffix = if (isCurrent) {
        " " + stringResource(R.string.project_picker_current_suffix)
    } else {
        ""
    }
    val displayName = (summary.name ?: damagedLabel) + currentSuffix
    val savedAt = summary.savedAtEpochMs
    val detail = if (!summary.isValid) {
        unreadableLabel
    } else {
        val lines = mutableListOf<String>()
        if (savedAt != null) {
            lines += stringResource(
                R.string.project_saved_at,
                dateFormatter.format(Date(savedAt))
            )
        }
        if (summary.source == ProjectSource.AUTOSAVE) {
            lines += stringResource(R.string.project_recovered_autosave)
        } else if (summary.source == ProjectSource.BACKUP) {
            lines += stringResource(R.string.project_recovered_backup)
        }
        lines.joinToString(separator = " · ")
    }
    OutlinedButton(
        onClick = onSelect,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = displayName,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyLarge
            )
            if (detail.isNotEmpty()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Confirmación previa a cambiar o crear un proyecto con cambios pendientes:
 * ofrece guardar, continuar sin guardar o cancelar.
 */
@Composable
internal fun PendingProjectActionDialog(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    if (state.pendingProjectAction == null) return
    val busy = state.isLoadingProject || state.isSavingProject
    AlertDialog(
        onDismissRequest = {
            if (!busy) onIntent(EditorIntent.CancelPendingProjectAction)
        },
        title = { Text(stringResource(R.string.save_before_switch_title)) },
        text = {
            Text(
                text = stringResource(
                    R.string.save_before_switch_message,
                    state.projectName
                )
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                Button(
                    onClick = { onIntent(EditorIntent.ConfirmPendingProjectAction) },
                    enabled = !busy
                ) {
                    Text(stringResource(R.string.action_save_and_continue))
                }
                TextButton(
                    onClick = { onIntent(EditorIntent.DiscardPendingProjectAction) },
                    enabled = !busy
                ) {
                    Text(stringResource(R.string.action_continue_without_saving))
                }
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = { onIntent(EditorIntent.CancelPendingProjectAction) },
                    enabled = !busy
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}

package com.personal.laserplan.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.R
import com.personal.laserplan.editor.navigation.ContextActionId
import com.personal.laserplan.editor.navigation.ContextMenuModel
import com.personal.laserplan.editor.navigation.ToolAvailability
import com.personal.laserplan.editor.presentation.EditorIntent

/**
 * Menú contextual vertical derecho derivado del catálogo y del estado.
 *
 * Máximo tres niveles: categoría → herramienta → modalidad. El menú se muestra
 * dentro del área del lienzo (misma raíz con insets únicos), es desplazable
 * verticalmente y usa `clickable` estándar por entrada para que los toques no
 * compitan con gestos del Canvas y para que TalkBack/teclado físico operen con
 * semántica de botón. Las acciones contextuales solo aparecen en Editar y
 * únicamente cuando corresponden a la selección o al historial. Las funciones
 * planificadas se muestran deshabilitadas y etiquetadas como próximas, sin
 * fingir funcionalidad.
 */
@Composable
internal fun EditorContextMenu(
    model: ContextMenuModel,
    onIntent: (EditorIntent) -> Unit,
    onAction: (ContextActionId) -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryLabel = editorMessageText(model.category.label)
    val closeMenuDescription = stringResource(
        R.string.context_close_menu_description,
        categoryLabel
    )
    val plannedSuffix = stringResource(R.string.planned_suffix)
    val plannedDescriptionSuffix = stringResource(R.string.planned_description_suffix)
    Column(
        modifier = modifier
            .width(184.dp)
            .heightIn(max = 520.dp)
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
                RoundedCornerShape(12.dp)
            )
            .verticalScroll(rememberScrollState())
            .padding(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = categoryLabel,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Box(
                modifier = Modifier
                    .size(EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                    .semantics {
                        contentDescription = closeMenuDescription
                    }
                    .clickable(role = Role.Button) {
                        onIntent(EditorIntent.CloseMenu)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✕",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        for (item in model.tools) {
            val tool = item.tool
            val toolCanExecute = tool.availability == ToolAvailability.AVAILABLE &&
                tool.hasAvailableModality()
            // Los grupos planificados pueden expandirse para consultar sus
            // modalidades; cada modalidad mantiene su propio estado deshabilitado.
            val toolInteractive = tool.isGrouped || toolCanExecute
            val toolSelected = item.activeModalityId != null || item.expanded
            val singleModality = tool.modalities.singleOrNull()
            val toolLabel = editorMessageText(tool.label)
            val toolBaseDescription = editorMessageText(tool.description)
            val toolDescription = if (tool.availability == ToolAvailability.PLANNED) {
                "$toolBaseDescription $plannedDescriptionSuffix"
            } else {
                toolBaseDescription
            }
            val onClick: () -> Unit = {
                when {
                    !toolInteractive -> Unit
                    tool.isGrouped -> onIntent(EditorIntent.ExpandTool(tool.id))
                    singleModality != null -> {
                        onIntent(EditorIntent.ActivateModality(singleModality.id))
                    }
                }
            }
            val visibleToolLabel = if (tool.availability == ToolAvailability.PLANNED) {
                stringResource(R.string.planned_label, toolLabel)
            } else {
                toolLabel
            }
            ContextMenuButton(
                symbol = tool.symbol,
                label = visibleToolLabel,
                description = toolDescription,
                selected = toolSelected,
                enabled = toolInteractive,
                trailing = if (tool.isGrouped) {
                    if (item.expanded) "▾" else "▸"
                } else {
                    null
                },
                onClick = onClick
            )
            if (item.expanded) {
                for (modalityItem in item.modalities) {
                    val modality = modalityItem.modality
                    val enabled = modality.availability == ToolAvailability.AVAILABLE
                    val modalityLabel = editorMessageText(modality.label)
                    val visibleModalityLabel = if (!enabled) {
                        stringResource(R.string.planned_label, modalityLabel)
                    } else {
                        modalityLabel
                    }
                    val modalityBaseDescription = editorMessageText(modality.description)
                    val modalityDescription = if (!enabled) {
                        modalityBaseDescription + plannedSuffix
                    } else {
                        modalityBaseDescription
                    }
                    ContextMenuButton(
                        symbol = modality.symbol,
                        label = visibleModalityLabel,
                        description = modalityDescription,
                        selected = modalityItem.selected,
                        enabled = enabled,
                        indented = true,
                        onClick = {
                            if (enabled) {
                                onIntent(EditorIntent.ActivateModality(modality.id))
                            }
                        }
                    )
                }
            }
        }

        if (model.actions.isNotEmpty()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            for (action in model.actions) {
                ContextMenuButton(
                    symbol = action.symbol,
                    label = editorMessageText(action.label),
                    description = editorMessageText(action.description),
                    selected = false,
                    enabled = action.enabled,
                    disabledReason = action.disabledReason,
                    onClick = { onAction(action.id) }
                )
            }
        }
    }
}

@Composable
private fun ContextMenuButton(
    symbol: String,
    label: String,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    disabledReason: String? = null,
    indented: Boolean = false,
    trailing: String? = null
) {
    val background = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0f)
    }
    val contentAlpha = if (enabled) 1f else 0.55f
    val selectedSuffix = if (selected) {
        stringResource(R.string.context_menu_selected_suffix)
    } else {
        ""
    }
    val accessibleDescription = if (!enabled && disabledReason != null) {
        stringResource(
            R.string.context_menu_button_description_disabled,
            label,
            selectedSuffix,
            description,
            disabledReason
        )
    } else {
        stringResource(
            R.string.context_menu_button_description,
            label,
            selectedSuffix,
            description
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
            .padding(start = if (indented) 12.dp else 0.dp)
            .background(background, RoundedCornerShape(8.dp))
            .semantics {
                contentDescription = accessibleDescription
                if (selected) this.selected = true
                if (!enabled) disabled()
            }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = symbol,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            modifier = Modifier.width(22.dp)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = trailing,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
            )
        }
    }
}

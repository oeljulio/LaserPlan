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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * compitan con gestos del Canvas. Las acciones contextuales solo aparecen en
 * Editar y únicamente cuando corresponden a la selección o al historial.
 * Las funciones planificadas se muestran deshabilitadas y etiquetadas como
 * próximas, sin fingir funcionalidad.
 */
@Composable
internal fun EditorContextMenu(
    model: ContextMenuModel,
    onIntent: (EditorIntent) -> Unit,
    onAction: (ContextActionId) -> Unit,
    modifier: Modifier = Modifier
) {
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
                text = model.category.label,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "Cerrar menú de ${model.category.label}" }
                    .clickable { onIntent(EditorIntent.CloseMenu) },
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
            val toolDescription = if (tool.availability == ToolAvailability.PLANNED) {
                "${tool.description} Próximamente."
            } else {
                tool.description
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
                "${tool.label} (próximamente)"
            } else {
                tool.label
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
                    val visibleModalityLabel = if (!enabled) {
                        "${modality.label} (próximamente)"
                    } else {
                        modality.label
                    }
                    ContextMenuButton(
                        symbol = modality.symbol,
                        label = visibleModalityLabel,
                        description = modality.description,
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
                val accessibleDescription = buildString {
                    append(action.description)
                    if (!action.enabled && action.disabledReason != null) {
                        append(" No disponible: ")
                        append(action.disabledReason)
                    }
                }
                ContextMenuButton(
                    symbol = action.symbol,
                    label = action.label,
                    description = accessibleDescription,
                    selected = false,
                    enabled = action.enabled,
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
    indented: Boolean = false,
    trailing: String? = null
) {
    val background = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0f)
    }
    val contentAlpha = if (enabled) 1f else 0.55f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = if (indented) 12.dp else 0.dp)
            .background(background, RoundedCornerShape(8.dp))
            .semantics {
                contentDescription = buildString {
                    append(label)
                    if (selected) append(", seleccionado")
                    append(". ")
                    append(description)
                }
            }
            .clickable(enabled = enabled, onClick = onClick)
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
            maxLines = 2,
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

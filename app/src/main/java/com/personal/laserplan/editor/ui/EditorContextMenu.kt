package com.personal.laserplan.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
 * Se muestra dentro del área del lienzo (misma raíz con insets únicos), es
 * desplazable verticalmente y consume sus propios toques. Las herramientas
 * agrupadas muestran sus modalidades con icono, nombre, descripción accesible y
 * estado propios. Las funciones planificadas se muestran deshabilitadas y
 * etiquetadas como próximas, sin fingir funcionalidad.
 */
@Composable
internal fun EditorContextMenu(
    model: ContextMenuModel,
    onIntent: (EditorIntent) -> Unit,
    onAction: (ContextActionId) -> Unit,
    modifier: Modifier = Modifier
) {
    var tooltip by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = modifier
            .width(172.dp)
            .heightIn(max = 520.dp)
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
                RoundedCornerShape(12.dp)
            )
            .verticalScroll(rememberScrollState())
            // Bloquea la propagación de cualquier gesto (tap, arrastre o
            // multitouch) al Canvas subyacente mientras el menú está visible.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Final).changes.forEach { it.consume() }
                    }
                }
            }
            .padding(4.dp)
    ) {
        Text(
            text = model.category.label,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )

        for (item in model.tools) {
            val tool = item.tool
            val toolCanExecute = tool.availability == ToolAvailability.AVAILABLE &&
                tool.hasAvailableModality()
            // Las herramientas agrupadas pueden expandirse aunque sean
            // planificadas para mostrar sus modalidades y descripciones propias;
            // cada modalidad mantiene su propio estado habilitado/planificado.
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
                onClick = onClick,
                onLongPress = { tooltip = toolDescription }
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
                        },
                        onLongPress = { tooltip = modality.description }
                    )
                }
            }
        }

        if (model.actions.isNotEmpty()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = "Acciones",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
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
                    onClick = { onAction(action.id) },
                    onLongPress = { tooltip = accessibleDescription }
                )
            }
        }

        tooltip?.let { message ->
            Text(
                text = message,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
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
    onLongPress: () -> Unit,
    indented: Boolean = false
) {
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val background = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0f)
    }
    val contentAlpha = if (enabled) 1f else 0.45f
    Box(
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
            .pointerInput(label, enabled) {
                detectTapGestures(
                    onTap = { if (enabled) latestOnClick() },
                    onLongPress = { latestOnLongPress() }
                )
            }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        androidx.compose.foundation.layout.Row(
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
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

package com.personal.laserplan.editor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.R
import com.personal.laserplan.editor.DecimalInput
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.MaterialPattern

private fun parseArgb(text: String): Long? {
    val trimmed = text.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
    if (trimmed.isEmpty() || trimmed.length > 8) return null
    val value = trimmed.toLongOrNull(16) ?: return null
    return if (value in 0L..0xFFFF_FFFFL) value else null
}

private fun formatArgb(value: Long): String =
    "%08X".format(value and 0xFFFF_FFFFL)

private fun patternLabel(pattern: MaterialPattern): Int = when (pattern) {
    MaterialPattern.NONE -> R.string.material_pattern_none
    MaterialPattern.SOLID -> R.string.material_pattern_solid
    MaterialPattern.DIAGONAL_HATCH -> R.string.material_pattern_diagonal
    MaterialPattern.CROSS_HATCH -> R.string.material_pattern_cross
    MaterialPattern.DOTS -> R.string.material_pattern_dots
}

@Composable
private fun EyeIcon(modifier: Modifier = Modifier, off: Boolean = false) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx())
        val color = Color(0xFF263238)
        val path = Path().apply {
            moveTo(w * 0.08f, h * 0.5f)
            cubicTo(w * 0.28f, h * 0.18f, w * 0.72f, h * 0.18f, w * 0.92f, h * 0.5f)
            cubicTo(w * 0.72f, h * 0.82f, w * 0.28f, h * 0.82f, w * 0.08f, h * 0.5f)
        }
        drawPath(path, color, style = stroke)
        drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.5f))
        if (off) {
            drawLine(
                color,
                start = Offset(w * 0.15f, h * 0.15f),
                end = Offset(w * 0.85f, h * 0.85f),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

@Composable
private fun LockIcon(modifier: Modifier = Modifier, unlocked: Boolean = false) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val color = Color(0xFF263238)
        val stroke = Stroke(width = 1.8.dp.toPx())
        val bodyTop = h * 0.46f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.2f, bodyTop),
            size = Size(w * 0.6f, h * 0.42f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.06f),
            style = stroke
        )
        val shackle = Path().apply {
            if (unlocked) {
                moveTo(w * 0.28f, bodyTop)
                lineTo(w * 0.28f, h * 0.28f)
                cubicTo(w * 0.28f, h * 0.04f, w * 0.68f, h * 0.04f, w * 0.68f, h * 0.28f)
                lineTo(w * 0.68f, h * 0.38f)
            } else {
                moveTo(w * 0.28f, bodyTop)
                lineTo(w * 0.28f, h * 0.28f)
                cubicTo(w * 0.28f, h * 0.04f, w * 0.72f, h * 0.04f, w * 0.72f, h * 0.28f)
                lineTo(w * 0.72f, bodyTop)
            }
        }
        drawPath(shackle, color, style = stroke)
    }
}

@Composable
private fun LayerIconButton(
    description: String,
    selected: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
            .semantics {
                contentDescription = description
                if (selected) this.selected = true
            }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Gestor de capas y materiales integrado en el editor.
 *
 * Las capas controlan visibilidad y bloqueo con iconos ojo/ojo tachado y
 * candado/desbloqueado; los materiales admiten nombre, categoría, color y
 * trama. La UI solo emite intents y no muta el modelo.
 */
@Composable
internal fun LayerMaterialManagerDialog(
    layers: List<LayerElement>,
    materials: List<MaterialElement>,
    errorText: String?,
    onIntent: (EditorIntent) -> Unit,
    onDismiss: () -> Unit
) {
    var showMaterials by remember { mutableStateOf(false) }
    val layersTabLabel = stringResource(R.string.layer_material_manager_layers)
    val materialsTabLabel = stringResource(R.string.layer_material_manager_materials)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.layer_material_manager_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                            .background(
                                if (!showMaterials) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                },
                                RoundedCornerShape(8.dp)
                            )
                            .semantics {
                                contentDescription = layersTabLabel
                                selected = !showMaterials
                            }
                            .clickable(role = Role.Tab) { showMaterials = false },
                        contentAlignment = Alignment.Center
                    ) { Text(layersTabLabel, fontWeight = FontWeight.Bold) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                            .background(
                                if (showMaterials) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                },
                                RoundedCornerShape(8.dp)
                            )
                            .semantics {
                                contentDescription = materialsTabLabel
                                selected = showMaterials
                            }
                            .clickable(role = Role.Tab) { showMaterials = true },
                        contentAlignment = Alignment.Center
                    ) { Text(materialsTabLabel, fontWeight = FontWeight.Bold) }
                }
                if (errorText != null) {
                    Text(
                        text = errorText,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showMaterials) {
                        MaterialsManagerContent(
                            materials = materials,
                            onIntent = onIntent
                        )
                    } else {
                        LayersManagerContent(
                            layers = layers,
                            onIntent = onIntent
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun LayersManagerContent(
    layers: List<LayerElement>,
    onIntent: (EditorIntent) -> Unit
) {
    var editingLayerId by remember { mutableStateOf<LayerId?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    val editLabel = stringResource(R.string.layer_manager_edit_title)
    val deleteLabel = stringResource(R.string.action_delete)
    val defaultLabel = stringResource(R.string.layer_default_protected)

    layers.forEach { layer ->
        if (editingLayerId == layer.id) {
            LayerForm(
                key = "layer-edit-${layer.id.value}",
                title = stringResource(R.string.layer_manager_edit_title),
                initialName = layer.name,
                initialColor = formatArgb(layer.colorArgb),
                initialWidth = layer.lineWidthMm.toString(),
                initialPrint = layer.printEnabled,
                confirmLabel = stringResource(R.string.level_manager_save),
                onCancel = { editingLayerId = null },
                onConfirm = { name, color, width, print ->
                    onIntent(
                        EditorIntent.UpdateLayer(
                            layerId = layer.id,
                            name = name,
                            colorArgb = color,
                            lineWidthMm = width,
                            printEnabled = print,
                            visible = layer.visible,
                            locked = layer.locked
                        )
                    )
                    editingLayerId = null
                }
            )
        } else {
            val hideDesc = stringResource(R.string.layer_hide_description, layer.name)
            val showDesc = stringResource(R.string.layer_show_description, layer.name)
            val lockDesc = stringResource(R.string.layer_lock_description, layer.name)
            val unlockDesc = stringResource(R.string.layer_unlock_description, layer.name)
            val editDesc = stringResource(R.string.layer_edit_description, layer.name)
            val deleteDesc = stringResource(R.string.layer_delete_description, layer.name)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .background(Color(layer.colorArgb), RoundedCornerShape(3.dp))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(3.dp)
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = layer.name,
                        modifier = Modifier.weight(1f),
                        fontWeight = if (layer.visible) FontWeight.Bold else FontWeight.Normal
                    )
                    if (layer.id == LayerId.DEFAULT) {
                        Text(defaultLabel, fontSize = 9.sp)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LayerIconButton(
                        description = if (layer.visible) hideDesc else showDesc,
                        selected = layer.visible,
                        onClick = {
                            onIntent(
                                EditorIntent.SetLayerVisibility(layer.id, !layer.visible)
                            )
                        }
                    ) {
                        EyeIcon(off = !layer.visible)
                    }
                    LayerIconButton(
                        description = if (layer.locked) unlockDesc else lockDesc,
                        selected = layer.locked,
                        onClick = {
                            onIntent(EditorIntent.SetLayerLocked(layer.id, !layer.locked))
                        }
                    ) {
                        LockIcon(unlocked = !layer.locked)
                    }
                    LayerIconButton(
                        description = "$editLabel: ${layer.name}",
                        onClick = { editingLayerId = layer.id }
                    ) { Text("✎", fontSize = 16.sp) }
                    LayerIconButton(
                        description = "$deleteLabel: ${layer.name}",
                        onClick = { onIntent(EditorIntent.DeleteLayer(layer.id)) }
                    ) { Text("🗑", fontSize = 24.sp) }
                }
                HorizontalDivider()
            }
        }
    }
    if (showCreate) {
        LayerForm(
            key = "layer-create",
            title = stringResource(R.string.layer_manager_create_title),
            initialName = "",
            initialColor = formatArgb(LayerElement.DEFAULT_COLOR_ARGB),
            initialWidth = LayerElement.DEFAULT_LINE_WIDTH_MM.toString(),
            initialPrint = true,
            confirmLabel = stringResource(R.string.layer_manager_add),
            onCancel = { showCreate = false },
            onConfirm = { name, color, width, print ->
                onIntent(
                    EditorIntent.CreateLayer(
                        name = name,
                        colorArgb = color,
                        lineWidthMm = width,
                        printEnabled = print
                    )
                )
                showCreate = false
            }
        )
    } else {
        OutlinedButton(
            onClick = { showCreate = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.layer_manager_add))
        }
    }
}

@Composable
private fun LayerForm(
    key: String,
    title: String,
    initialName: String,
    initialColor: String,
    initialWidth: String,
    initialPrint: Boolean,
    confirmLabel: String,
    onCancel: () -> Unit,
    onConfirm: (String, Long, Double, Boolean) -> Unit
) {
    var name by remember(key) { mutableStateOf(initialName) }
    var colorText by remember(key) { mutableStateOf(initialColor) }
    var widthText by remember(key) { mutableStateOf(initialWidth) }
    var print by remember(key) { mutableStateOf(initialPrint) }
    val color = parseArgb(colorText)
    val width = DecimalInput.parse(widthText)
    val valid = name.trim().isNotEmpty() && color != null && width != null && width > 0.0
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.layer_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = colorText,
            onValueChange = { colorText = it },
            label = { Text(stringResource(R.string.layer_color_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = widthText,
            onValueChange = { widthText = it },
            label = { Text(stringResource(R.string.layer_line_width_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = print, onCheckedChange = { print = it })
            Text(stringResource(R.string.layer_print_label))
        }
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = { onConfirm(name, color!!, width!!, print) },
                enabled = valid
            ) {
                Text(confirmLabel)
            }
        }
    }
}

@Composable
private fun MaterialsManagerContent(
    materials: List<MaterialElement>,
    onIntent: (EditorIntent) -> Unit
) {
    var editingMaterialId by remember { mutableStateOf<MaterialId?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    val editLabel = stringResource(R.string.material_manager_edit_title)
    val deleteLabel = stringResource(R.string.action_delete)
    val emptyLabel = stringResource(R.string.material_empty)

    if (materials.isEmpty() && !showCreate) {
        Text(emptyLabel, style = MaterialTheme.typography.bodySmall)
    }
    materials.forEach { material ->
        if (editingMaterialId == material.id) {
            MaterialForm(
                key = "material-edit-${material.id.value}",
                title = stringResource(R.string.material_manager_edit_title),
                initialName = material.name,
                initialCategory = material.category,
                initialColor = formatArgb(material.colorArgb),
                initialPattern = material.pattern,
                confirmLabel = stringResource(R.string.level_manager_save),
                onCancel = { editingMaterialId = null },
                onConfirm = { name, category, color, pattern ->
                    onIntent(
                        EditorIntent.UpdateMaterial(
                            materialId = material.id,
                            name = name,
                            category = category,
                            colorArgb = color,
                            pattern = pattern
                        )
                    )
                    editingMaterialId = null
                }
            )
        } else {
            val editDesc = stringResource(R.string.material_edit_description, material.name)
            val deleteDesc = stringResource(R.string.material_delete_description, material.name)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .background(Color(material.colorArgb), RoundedCornerShape(3.dp))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(3.dp)
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(material.name, fontWeight = FontWeight.Bold)
                        Text(
                            "${material.category} · ${stringResource(patternLabel(material.pattern))}",
                            fontSize = 10.sp
                        )
                    }
                    LayerIconButton(
                        description = "$editLabel: ${material.name}",
                        onClick = { editingMaterialId = material.id }
                    ) { Text("✎", fontSize = 16.sp) }
                    LayerIconButton(
                        description = "$deleteLabel: ${material.name}",
                        onClick = { onIntent(EditorIntent.DeleteMaterial(material.id)) }
                    ) { Text("🗑", fontSize = 24.sp) }
                }
                HorizontalDivider()
            }
        }
    }
    if (showCreate) {
        MaterialForm(
            key = "material-create",
            title = stringResource(R.string.material_manager_create_title),
            initialName = "",
            initialCategory = MaterialElement.DEFAULT_CATEGORY,
            initialColor = formatArgb(MaterialElement.DEFAULT_COLOR_ARGB),
            initialPattern = MaterialPattern.NONE,
            confirmLabel = stringResource(R.string.material_manager_add),
            onCancel = { showCreate = false },
            onConfirm = { name, category, color, pattern ->
                onIntent(
                    EditorIntent.CreateMaterial(
                        name = name,
                        category = category,
                        colorArgb = color,
                        pattern = pattern
                    )
                )
                showCreate = false
            }
        )
    } else {
        OutlinedButton(
            onClick = { showCreate = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.material_manager_add))
        }
    }
}

@Composable
private fun MaterialForm(
    key: String,
    title: String,
    initialName: String,
    initialCategory: String,
    initialColor: String,
    initialPattern: MaterialPattern,
    confirmLabel: String,
    onCancel: () -> Unit,
    onConfirm: (String, String, Long, MaterialPattern) -> Unit
) {
    var name by remember(key) { mutableStateOf(initialName) }
    var category by remember(key) { mutableStateOf(initialCategory) }
    var colorText by remember(key) { mutableStateOf(initialColor) }
    var pattern by remember(key) { mutableStateOf(initialPattern) }
    val color = parseArgb(colorText)
    val valid = name.trim().isNotEmpty() && category.trim().isNotEmpty() && color != null
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.material_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text(stringResource(R.string.material_category_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = colorText,
            onValueChange = { colorText = it },
            label = { Text(stringResource(R.string.material_color_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = {
                val values = MaterialPattern.values()
                pattern = values[(pattern.ordinal + 1) % values.size]
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                stringResource(R.string.material_pattern_label) +
                    ": " + stringResource(patternLabel(pattern))
            )
        }
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = { onConfirm(name, category, color!!, pattern) },
                enabled = valid
            ) {
                Text(confirmLabel)
            }
        }
    }
}

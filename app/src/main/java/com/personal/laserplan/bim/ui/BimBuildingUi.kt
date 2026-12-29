package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.addLevel
import com.personal.laserplan.bim.presentation.deleteLevel
import com.personal.laserplan.bim.presentation.deleteSelectedElement
import com.personal.laserplan.bim.presentation.editSlabType
import com.personal.laserplan.bim.presentation.selectElement
import com.personal.laserplan.bim.presentation.turnSelectedElement
import com.personal.laserplan.bim.presentation.updateLevel
import com.personal.laserplan.geometry.bim.BimBeam
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimBuildingGeometry
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimRoofForm
import com.personal.laserplan.geometry.bim.BimSlabCatalog
import com.personal.laserplan.geometry.bim.BimSlabHole
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimTopLink
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimStairShape
import com.personal.laserplan.geometry.bim.BimLevelCommands
import androidx.compose.material3.AlertDialog

/** Campo numérico con su valor de partida. */
private class Field(val label: String, val start: Double)

@Composable
private fun Choice(current: String, options: List<Pair<String, () -> Unit>>) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(current + "  ▾")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (label, action) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; action() })
            }
        }
    }
}

/** Salida, llegada y cálculo de los peldaños. */
@Composable
private fun StairLevels(document: BimDocument, stair: BimStair, viewModel: BimEditorViewModel) {
    val base = document.level(stair.levelId) ?: return
    val levels = document.levels().sortedBy { it.elevationMm }
    fun link(changed: BimStair, link: BimTopLink?) {
        runCatching { BimLevelCommands.linked(document, changed, link) }
            .onSuccess(viewModel::updateElement)
            .onFailure { viewModel.showMessage(it.message ?: "No se pudo cambiar la escalera.") }
    }
    if (levels.size > 1) {
        Choice("Desde " + base.name, levels.map { level ->
            ("Desde " + level.name) to {
                val keep = stair.topLink?.takeIf {
                    (document.level(it.levelId)?.elevationMm ?: 0.0) > level.elevationMm + 1.0
                }
                link(stair.copy(levelId = level.id), keep)
            }
        })
        val top = stair.topLink
        Choice(
            top?.let { "Hasta " + document.level(it.levelId)?.name } ?: "Desnivel fijo",
            listOf<Pair<String, () -> Unit>>("Desnivel fijo" to { link(stair, null) }) +
                levels.filter { it.elevationMm > base.elevationMm + 1.0 }.map { level ->
                    ("Hasta " + level.name) to { link(stair, BimTopLink(level.id)) }
                }
        )
    }
    Choice(if (stair.autoSteps) "Peldaños según norma" else "Peldaños a mano", listOf(
        "Peldaños según norma" to { viewModel.updateElement(stair.copy(autoSteps = true).adapted()) },
        "Peldaños a mano" to { viewModel.updateElement(stair.copy(autoSteps = false)) }
    ))
    Choice(if (stair.restrictedUse) "Uso restringido (vivienda)" else "Uso general", listOf(
        "Uso general" to { viewModel.updateElement(stair.copy(restrictedUse = false).adapted()) },
        "Uso restringido (vivienda)" to { viewModel.updateElement(stair.copy(restrictedUse = true).adapted()) }
    ))
}

/** Hueco que abre la escalera: según la altura libre de la norma o a medida. */
@Composable
private fun StairOpening(document: BimDocument, stair: BimStair, viewModel: BimEditorViewModel) {
    val underside = BimBuildingGeometry.stairUnderside(document, stair)
    val norm = BimBuildingGeometry.openingSize(stair, underside)
    val length = stair.holeLengthMm
    val width = stair.holeWidthMm
    val manual = length != null && width != null
    val drawn = stair.holeOutline.isNotEmpty()
    Choice(if (drawn) "Hueco dibujado" else if (manual) "Hueco a medida" else "Hueco según norma", listOf(
        "Hueco según norma" to {
            viewModel.updateElement(stair.copy(holeLengthMm = null, holeWidthMm = null, holeOutline = emptyList()))
        },
        "Hueco a medida" to {
            // Empieza en las medidas de la norma para retocarlas.
            viewModel.updateElement(stair.copy(
                holeOutline = emptyList(),
                holeLengthMm = length ?: norm?.first ?: (stair.widthMm * 2),
                holeWidthMm = width ?: norm?.second ?: stair.widthMm
            ))
        }
    ))
    Text(
        "La norma pide " + (norm?.let { millimeters(it.first) + " × " + millimeters(it.second) + " mm" }
            ?: "que no haya hueco") + " (altura libre " + millimeters(stair.headroomMm) + " mm)." +
            if (manual && norm != null && (length!! < norm.first - 1 || width!! < norm.second - 1))
                " El hueco a medida es menor: no cumple." else "",
        style = MaterialTheme.typography.bodySmall,
        color = if (manual && norm != null && (length!! < norm.first - 1 || width!! < norm.second - 1))
            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    )
    if (drawn) {
        Text("Se retoca en planta: herramienta Forjado y toca el forjado al que llega.",
            style = MaterialTheme.typography.bodySmall)
    } else if (manual) {
        Numbers(stair, listOf(Field("Largo hueco mm", length!!), Field("Ancho hueco mm", width!!)), viewModel) {
            stair.copy(holeLengthMm = it[0], holeWidthMm = it[1])
        }
    } else {
        Numbers(stair, listOf(Field("Altura libre mm", stair.headroomMm)), viewModel) {
            stair.copy(headroomMm = it[0])
        }
    }
}

/** Remate de un muro o pilar: automático, altura fija o hasta un nivel con desfase. */
@Composable
internal fun BimTopChoice(
    document: BimDocument, baseId: BimLevelId, link: BimTopLink?, fixed: Boolean,
    choose: (BimTopLink?, Boolean) -> Unit
) {
    val base = document.level(baseId) ?: return
    val above = document.levels().filter { it.elevationMm > base.elevationMm + 1.0 }.sortedBy { it.elevationMm }
    val current = when {
        link != null -> "Hasta " + document.level(link.levelId)?.name
        fixed -> "Altura fija"
        else -> "Remate automático"
    }
    Choice(current, listOf<Pair<String, () -> Unit>>(
        "Remate automático" to { choose(null, false) }, "Altura fija" to { choose(null, true) }
    ) + above.map { level ->
        ("Hasta " + level.name) to { choose(BimTopLink(level.id, link?.offsetMm ?: 0.0), false) }
    })
    if (link != null) {
        var text by remember(link) { mutableStateOf(millimeters(link.offsetMm)) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, label = { Text("Desfase mm") }, singleLine = true,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                text.trim().replace(',', '.').toDoubleOrNull()?.let { choose(link.copy(offsetMm = it), false) }
            }) { Text("Aplicar") }
        }
    }
}

/** Fila de números y botón Guardar; [build] recibe los valores en el mismo orden. */
@Composable
private fun Numbers(
    element: BimBuildingElement, fields: List<Field>, viewModel: BimEditorViewModel,
    build: (List<Double>) -> BimBuildingElement
) {
    var texts by remember(element) { mutableStateOf(fields.map { millimeters(it.start) }) }
    val focus = LocalFocusManager.current
    fields.indices.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pair.forEach { index ->
                OutlinedTextField(
                    value = texts.getOrElse(index) { "" },
                    onValueChange = { new -> texts = texts.toMutableList().also { it[index] = new } },
                    label = { Text(fields[index].label) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            val values = texts.map { it.trim().replace(',', '.').toDoubleOrNull() }
            if (values.any { it == null || !it.isFinite() }) {
                viewModel.showMessage("Revisa los números.")
            } else {
                focus.clearFocus()
                viewModel.updateElement(build(values.filterNotNull()))
            }
        }) { Text("Guardar") }
        if (element !is BimRoof && element !is BimBeam && !(element is BimColumn && element.circular)) {
            TextButton(onClick = viewModel::turnSelectedElement) { Text("Girar 90°") }
        }
        TextButton(onClick = viewModel::deleteSelectedElement) {
            Text("Borrar", color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = { viewModel.selectElement(null) }) { Text("Cerrar") }
    }
}

/** Propiedades del pilar, cubierta, escalera o hueco seleccionado. */
@Composable
internal fun BimElementProperties(document: BimDocument, element: BimBuildingElement, viewModel: BimEditorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(element.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(4.dp))
        when (element) {
            is BimColumn -> {
                BimSection("Forma, material y remate") {
                Choice(if (element.circular) "Circular" else "Rectangular", listOf(
                    "Rectangular" to { viewModel.updateElement(element.copy(circular = false)) },
                    "Circular" to { viewModel.updateElement(element.copy(circular = true)) }
                ))
                val materials = listOf("hormigon-armado", "acero").map(::BimMaterialId)
                fun name(id: BimMaterialId) = (document.material(id) ?: BimSlabCatalog.material(id))?.name ?: id.value
                Choice(name(element.materialId), materials.map { id ->
                    name(id) to { viewModel.updateElement(element.copy(materialId = id)) }
                })
                if (document.levels().size > 1) {
                    BimTopChoice(document, element.levelId, element.topLink, element.fixedHeight) { link, fixed ->
                        runCatching { BimLevelCommands.linked(document, element.copy(fixedHeight = fixed), link) }
                            .onSuccess(viewModel::updateElement)
                            .onFailure { viewModel.showMessage(it.message ?: "No se pudo cambiar el remate.") }
                    }
                }
                }
                if (element.circular) {
                    Numbers(element, listOf(
                        Field("Diámetro mm", element.widthMm), Field("Altura mm", element.heightMm)
                    ), viewModel) {
                        element.copy(
                            widthMm = it[0], heightMm = it[1],
                            fixedHeight = element.fixedHeight || it[1] != element.heightMm,
                            topLink = element.topLink.takeIf { _ -> it[1] == element.heightMm }
                        )
                    }
                } else {
                    Numbers(element, listOf(
                        Field("Ancho mm", element.widthMm), Field("Fondo mm", element.depthMm),
                        Field("Altura mm", element.heightMm), Field("Giro °", element.rotationDeg)
                    ), viewModel) {
                        element.copy(
                            widthMm = it[0], depthMm = it[1], heightMm = it[2], rotationDeg = it[3],
                            fixedHeight = element.fixedHeight || it[2] != element.heightMm,
                            topLink = element.topLink.takeIf { _ -> it[2] == element.heightMm }
                        )
                    }
                }
            }
            is BimRoof -> {
                BimSection("Forma y tipo") {
                Choice(element.form.label, BimRoofForm.values().map { form ->
                    form.label to { viewModel.updateElement(element.copy(form = form)) }
                })
                BimSlabTypeSelector(document, element.typeId, viewModel, viewModel::assignRoofType, roof = true)
                element.typeId?.let { id ->
                    TextButton(onClick = { viewModel.editSlabType(id) }) { Text("Editar capas del tipo") }
                }
                }
                Numbers(element, listOf(
                    Field("Pendiente %", element.slopePercent), Field("Orientación °", element.directionDeg),
                    Field("Alero mm", element.overhangMm), Field("Apoyo mm", element.baseOffsetMm)
                ) + if (element.form == BimRoofForm.FLAT) listOf(
                    Field("Peto mm", element.parapetMm), Field("Remonte mm", element.upstandMm),
                    Field("Barandilla sobre peto mm", maxOf(0.0, element.railingMm - element.parapetMm))
                )
                else emptyList(), viewModel) {
                    element.copy(
                        slopePercent = it[0], directionDeg = it[1], overhangMm = it[2], baseOffsetMm = it[3],
                        parapetMm = it.getOrNull(4)?.coerceAtLeast(0.0) ?: element.parapetMm,
                        upstandMm = it.getOrNull(5)?.coerceAtLeast(0.0) ?: element.upstandMm,
                        // Se escribe lo que se encarga; se guarda la altura desde el pavimento.
                        railingMm = it.getOrNull(6)?.let { over -> if (over > 0.0) it[4].coerceAtLeast(0.0) + over else 0.0 }
                            ?: element.railingMm
                    )
                }
                if (element.form == BimRoofForm.FLAT) {
                    Text(
                        "Protección total desde el pavimento: " +
                            millimeters(maxOf(element.parapetMm, element.railingMm)) + " mm.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    FilterChip(
                        selected = element.maintenanceOnly,
                        onClick = { viewModel.updateElement(element.copy(maintenanceOnly = !element.maintenanceOnly)) },
                        label = { Text("Solo mantenimiento") }
                    )
                    Text(
                        "El total debe llegar a 900 mm si la caída es de 6 m o menos, o 1100 mm si es mayor " +
                            "(CTE DB-SUA).",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            is BimStair -> {
                BimSection("Forma y niveles") {
                Choice(element.shape.label, BimStairShape.values().map { shape ->
                    shape.label to { viewModel.updateElement(element.copy(shape = shape)) }
                })
                if (element.shape != BimStairShape.STRAIGHT) {
                    Choice(if (element.turnsLeft) "Gira a la izquierda" else "Gira a la derecha", listOf(
                        "Gira a la izquierda" to { viewModel.updateElement(element.copy(turnsLeft = true)) },
                        "Gira a la derecha" to { viewModel.updateElement(element.copy(turnsLeft = false)) }
                    ))
                }
                Choice(if (element.cutsSlab) "Abre hueco arriba" else "Sin hueco arriba", listOf(
                    "Abre hueco arriba" to { viewModel.updateElement(element.copy(cutsSlab = true)) },
                    "Sin hueco arriba" to { viewModel.updateElement(element.copy(cutsSlab = false)) }
                ))
                StairLevels(document, element, viewModel)
                }
                Text(BimBuildingGeometry.stairNotes(element), style = MaterialTheme.typography.bodySmall)
                if (element.cutsSlab) BimSection("Hueco del forjado") { StairOpening(document, element, viewModel) }
                Text(
                    "Losa inclinada: predimensionado, sin cálculo estructural.",
                    style = MaterialTheme.typography.bodySmall
                )
                Numbers(element, listOf(
                    Field("Ancho mm", element.widthMm), Field("Huella mm", element.treadMm),
                    Field("Contrahuellas", element.riserCount.toDouble()), Field("Desnivel mm", element.riseMm),
                    Field("Giro °", element.directionDeg), Field("Espesor losa mm", element.waistMm)
                ), viewModel) {
                    // Tocar los peldaños los deja a mano; escribir el desnivel lo suelta del nivel.
                    val byHand = it[1] != element.treadMm || it[2].toInt() != element.riserCount
                    element.copy(
                        widthMm = it[0], treadMm = it[1], riserCount = it[2].toInt(), riseMm = it[3],
                        directionDeg = it[4], waistMm = it[5], autoSteps = element.autoSteps && !byHand,
                        topLink = element.topLink.takeIf { _ -> it[3] == element.riseMm }
                    ).adapted()
                }
            }
            is BimBeam -> {
                Text(
                    "Luz entre ejes " + millimeters(element.location.distanceTo(element.end)) +
                        " mm. Canto igual al forjado: viga plana; mayor: de cuelgue. Sin cálculo.",
                    style = MaterialTheme.typography.bodySmall
                )
                Numbers(element, listOf(Field("Ancho mm", element.widthMm), Field("Canto mm", element.depthMm)),
                    viewModel) { element.copy(widthMm = it[0], depthMm = it[1]) }
            }
            is BimSlabHole -> Numbers(element, listOf(
                Field("Ancho mm", element.widthMm), Field("Fondo mm", element.depthMm),
                Field("Giro °", element.rotationDeg)
            ), viewModel) { element.copy(widthMm = it[0], depthMm = it[1], rotationDeg = it[2]) }
        }
    }
}

/** Nombre, cota y borrado de la planta activa. */
@Composable
internal fun BimLevelDialog(state: BimEditorUiState, viewModel: BimEditorViewModel, onClose: () -> Unit) {
    var editing by remember(state.activeLevelId) { mutableStateOf(state.activeLevelId) }
    val level = state.document.level(editing) ?: return
    var name by remember(level.id) { mutableStateOf(level.name) }
    var elevation by remember(level.id) { mutableStateOf(level.elevationMm.toInt().toString()) }
    var deleting by remember(level.id) { mutableStateOf(false) }
    val value = elevation.trim().replace(',', '.').toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (deleting) "Borrar " + level.name else "Planta") },
        text = {
            Column {
                if (deleting) {
                    Text(
                        "Se borran sus muros, huecos, recintos, forjados, elementos (" +
                            BimLevelCommands.contentCount(state.document, level.id) + " en total) y anotaciones. " +
                            "Puedes deshacerlo mientras no cierres la app."
                    )
                } else {
                    if (state.document.levels().size > 1) {
                        state.document.levels().sortedByDescending { it.elevationMm }.forEach { other ->
                            TextButton(onClick = { editing = other.id }) {
                                Text(
                                    (if (other.id == editing) "● " else "○ ") + other.name + " · " +
                                        millimeters(other.elevationMm) + " mm"
                                )
                            }
                        }
                    }
                    OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, singleLine = true)
                    OutlinedTextField(
                        elevation, { elevation = it }, label = { Text("Cota (mm)") }, singleLine = true
                    )
                    Row {
                        TextButton(onClick = { viewModel.addLevel(false); onClose() }) { Text("+ Arriba") }
                        TextButton(onClick = { viewModel.addLevelBelow(); onClose() }) { Text("+ Abajo") }
                        TextButton(onClick = { viewModel.addLevel(true); onClose() }) { Text("Duplicar") }
                    }
                    if (state.document.levels().size > 1 && level.id == state.activeLevelId) {
                        TextButton(onClick = { deleting = true }) { Text("Borrar planta") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = deleting || (value != null && name.isNotBlank()),
                onClick = {
                    if (deleting) viewModel.deleteLevel()
                    else viewModel.updateLevel(name, if (elevation == level.elevationMm.toInt().toString()) {
                        level.elevationMm
                    } else value!!, level.id)
                    onClose()
                }
            ) { Text(if (deleting) "Borrar" else "Guardar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}

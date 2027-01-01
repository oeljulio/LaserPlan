package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.createSlabTypeFromSelection
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimCeiling
import com.personal.laserplan.geometry.bim.BimTiling
import com.personal.laserplan.geometry.bim.BimCeilingFinish
import com.personal.laserplan.bim.presentation.addTrapdoor
import com.personal.laserplan.bim.presentation.divertDownpipe
import com.personal.laserplan.geometry.bim.BimDrainage
import com.personal.laserplan.geometry.bim.BimParapetFinish
import com.personal.laserplan.geometry.bim.BimGate
import com.personal.laserplan.geometry.bim.BimGateInfill
import com.personal.laserplan.geometry.bim.BimMetalwork
import com.personal.laserplan.geometry.bim.BimRailing
import com.personal.laserplan.geometry.bim.BimRailingKind
import com.personal.laserplan.geometry.bim.BimDrainPart
import com.personal.laserplan.bim.presentation.deleteSelectedElement
import com.personal.laserplan.bim.presentation.editSlabType
import com.personal.laserplan.bim.presentation.selectElement
import com.personal.laserplan.bim.presentation.turnSelectedElement
import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimBeams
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
import com.personal.laserplan.geometry.bim.BimRoofFalls
import com.personal.laserplan.geometry.bim.BimRoofSlopes
import com.personal.laserplan.geometry.bim.BimRoofForm
import com.personal.laserplan.geometry.bim.BimSlabCatalog
import com.personal.laserplan.geometry.bim.BimSlabHole
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimTopLink
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimStairShape
import com.personal.laserplan.geometry.bim.BimLevelCommands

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
    if (stair.typeId == null) Choice(if (stair.restrictedUse) "Uso restringido (vivienda)" else "Uso general", listOf(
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
    } else if (stair.typeId == null) {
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
            BimNumberField(
                value = text, onValueChange = { text = it }, label = { Text("Desfase mm") },
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                text.trim().replace(',', '.').toDoubleOrNull()?.let { choose(link.copy(offsetMm = it), false) }
            }) { Text("Aplicar") }
        }
    }
}

private fun tenths(value: Double) = kotlin.math.round(value * 10.0) / 10.0

/** Pendientes automáticas de una cubierta plana: activarlas, medidas y lo que resulta. */
@Composable
private fun RoofFallsControls(document: BimDocument, roof: BimRoof, viewModel: BimEditorViewModel) {
    val falls = roof.falls
    FilterChip(
        selected = falls != null,
        onClick = { viewModel.updateElement(roof.copy(falls = if (falls == null) BimRoofFalls() else null)) },
        label = { Text("Pendientes automáticas") }
    )
    if (falls == null) return
    Numbers(roof, listOf(
        Field("Pendiente del paño más largo %", falls.slopePercent),
        Field("Hormigón en el sumidero mm", falls.drainMm)
    ), viewModel) {
        roof.copy(falls = BimRoofFalls(it[0].coerceIn(0.5, 15.0), it[1].coerceIn(10.0, 200.0)))
    }
    val plan = remember(document.revision, roof.id) { BimRoofSlopes.plan(document, roof) }
    val problem = plan.problem
    Text(
        if (problem != null) "Sin pendientes: $problem"
        else "El borde sube " + millimeters(tenths(plan.riseMm)) + " mm sobre el sumidero. Paños entre " +
            millimeters(tenths(plan.faces.minOfOrNull { it.slopePercent } ?: 0.0)) + " y " +
            millimeters(tenths(plan.faces.maxOfOrNull { it.slopePercent } ?: 0.0)) + " %.",
        style = MaterialTheme.typography.bodyMedium
    )
    for (warning in plan.warnings) {
        Text("Aviso: $warning", style = MaterialTheme.typography.bodySmall)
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
                BimNumberField(
                    value = texts.getOrElse(index) { "" },
                    onValueChange = { new -> texts = texts.toMutableList().also { it[index] = new } },
                    label = { Text(fields[index].label) },
                    steps = bimMillimetreSteps(fields[index].label),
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
        if (element !is BimRoof && element !is BimBeam && !(element is BimColumn && element.circular) &&
            !(element is BimRailing && element.stairId != null)
        ) {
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
                // El tipo queda a la vista: sus medidas ya no están en los campos de abajo.
                BimSectionTypeRow(document, element, viewModel)
                BimSection(if (element.typeId == null) "Forma, material y remate" else "Remate") {
                // Con tipo, la forma, las medidas y el material se cambian en el tipo.
                if (element.typeId == null) {
                    Choice(if (element.circular) "Circular" else "Rectangular", listOf(
                        "Rectangular" to { viewModel.updateElement(element.copy(circular = false)) },
                        "Circular" to { viewModel.updateElement(element.copy(circular = true)) }
                    ))
                    val materials = listOf("hormigon-armado", "acero").map(::BimMaterialId)
                    fun name(id: BimMaterialId) =
                        (document.material(id) ?: BimSlabCatalog.material(id))?.name ?: id.value
                    Choice(name(element.materialId), materials.map { id ->
                        name(id) to { viewModel.updateElement(element.copy(materialId = id)) }
                    })
                }
                if (document.levels().size > 1) {
                    BimTopChoice(document, element.levelId, element.topLink, element.fixedHeight) { link, fixed ->
                        runCatching { BimLevelCommands.linked(document, element.copy(fixedHeight = fixed), link) }
                            .onSuccess(viewModel::updateElement)
                            .onFailure { viewModel.showMessage(it.message ?: "No se pudo cambiar el remate.") }
                    }
                }
                }
                if (element.typeId != null) {
                    Numbers(element, listOfNotNull(
                        Field("Altura mm", element.heightMm),
                        Field("Giro °", element.rotationDeg).takeIf { !element.circular }
                    ), viewModel) {
                        element.copy(
                            heightMm = it[0], rotationDeg = it.getOrElse(1) { element.rotationDeg },
                            fixedHeight = element.fixedHeight || it[0] != element.heightMm,
                            topLink = element.topLink.takeIf { _ -> it[0] == element.heightMm }
                        )
                    }
                } else if (element.circular) {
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
                if (element.typeId == null) {
                    TextButton(onClick = { viewModel.createSlabTypeFromSelection() }) {
                        Text("Crear tipo: hormigón con este espesor")
                    }
                }
                }
                // En una cubierta plana no hay pendiente ni orientación de faldón: van sus pendientes aparte.
                val flat = element.form == BimRoofForm.FLAT
                Numbers(element, (if (flat) emptyList() else listOf(
                    Field("Pendiente %", element.slopePercent), Field("Orientación °", element.directionDeg)
                )) + listOf(
                    Field("Alero mm", element.overhangMm), Field("Apoyo mm", element.baseOffsetMm)
                ) + if (flat) listOf(
                    Field("Peto mm", element.parapetMm), Field("Remonte mm", element.upstandMm),
                    Field("Barandilla sobre peto mm", maxOf(0.0, element.railingMm - element.parapetMm))
                )
                else listOf(Field("Peto sobre forjado mm", element.parapetMm)), viewModel) {
                    // Los dos primeros campos solo existen en las inclinadas.
                    val from = if (flat) 0 else 2
                    val parapet = it.getOrNull(from + 2)
                    element.copy(
                        slopePercent = if (flat) element.slopePercent else it[0],
                        directionDeg = if (flat) element.directionDeg else it[1],
                        overhangMm = it[from], baseOffsetMm = it[from + 1],
                        parapetMm = parapet?.coerceAtLeast(0.0) ?: element.parapetMm,
                        // Un peto nuevo nace con albardilla.
                        parapetFinish = if (element.parapetMm <= 0.0 && (parapet ?: 0.0) > 0.0) {
                            element.parapetFinish ?: BimParapetFinish()
                        } else element.parapetFinish,
                        upstandMm = it.getOrNull(from + 3)?.coerceAtLeast(0.0) ?: element.upstandMm,
                        // Se escribe lo que se encarga; se guarda la altura desde el pavimento.
                        railingMm = it.getOrNull(from + 4)?.let { over ->
                            if (over > 0.0) (parapet ?: 0.0).coerceAtLeast(0.0) + over else 0.0
                        } ?: element.railingMm
                    )
                }
                if (flat) RoofFallsControls(document, element, viewModel)
                val finish = element.parapetFinish
                if (element.parapetMm > 0.0) {
                    FilterChip(
                        selected = finish != null,
                        onClick = {
                            viewModel.updateElement(
                                element.copy(parapetFinish = if (finish == null) BimParapetFinish() else null)
                            )
                        },
                        label = { Text("Peto con correa y enfoscado") }
                    )
                }
                if (element.parapetMm > 0.0 && finish != null) {
                    Text("Remate del peto (cae 10° hacia la cubierta)", style = MaterialTheme.typography.bodyMedium)
                    for ((rendered, label) in listOf(false to "Albardilla", true to "Enfoscado")) {
                        FilterChip(
                            selected = finish.rendered == rendered,
                            onClick = {
                                viewModel.updateElement(element.copy(parapetFinish = finish.copy(rendered = rendered)))
                            },
                            label = { Text(label) }
                        )
                    }
                    Numbers(element, listOf(
                        Field("Albardilla ancho mm", finish.copingWidthMm),
                        Field("Albardilla grueso mm", finish.copingMm),
                        Field("Enfoscado mm", finish.renderMm),
                        Field("Pilaretes cada mm (0: sin)", finish.postSpacingMm),
                        Field("Correa mm", finish.bandMm)
                    ), viewModel) {
                        element.copy(parapetFinish = finish.copy(
                            copingWidthMm = it[0].coerceIn(150.0, 600.0), copingMm = it[1].coerceIn(0.0, 100.0),
                            renderMm = it[2].coerceIn(0.0, 40.0), postSpacingMm = it[3].coerceAtLeast(0.0),
                            bandMm = it[4].coerceIn(0.0, 400.0)
                        ))
                    }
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
                BimPartTypeRow(document, element, viewModel)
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
                // Con tipo, ancho, huella y losa se cambian en el tipo.
                if (element.typeId != null) Numbers(element, listOf(
                    Field("Contrahuellas", element.riserCount.toDouble()), Field("Desnivel mm", element.riseMm),
                    Field("Giro °", element.directionDeg),
                    Field("Meseta de arranque mm (0 sin ella)", element.startLandingMm)
                ), viewModel) {
                    element.copy(
                        riserCount = it[0].toInt(), riseMm = it[1], directionDeg = it[2], startLandingMm = it[3],
                        autoSteps = element.autoSteps && it[0].toInt() == element.riserCount,
                        topLink = element.topLink.takeIf { _ -> it[1] == element.riseMm }
                    ).adapted()
                } else Numbers(element, listOf(
                    Field("Ancho mm", element.widthMm), Field("Huella mm", element.treadMm),
                    Field("Contrahuellas", element.riserCount.toDouble()), Field("Desnivel mm", element.riseMm),
                    Field("Giro °", element.directionDeg), Field("Espesor losa mm", element.waistMm),
                    Field("Meseta de arranque mm (0 sin ella)", element.startLandingMm)
                ), viewModel) {
                    // Tocar los peldaños los deja a mano; escribir el desnivel lo suelta del nivel.
                    val byHand = it[1] != element.treadMm || it[2].toInt() != element.riserCount
                    element.copy(
                        widthMm = it[0], treadMm = it[1], riserCount = it[2].toInt(), riseMm = it[3],
                        directionDeg = it[4], waistMm = it[5], startLandingMm = it[6], autoSteps = element.autoSteps && !byHand,
                        topLink = element.topLink.takeIf { _ -> it[3] == element.riseMm }
                    ).adapted()
                }
            }
            is BimCeiling -> {
                BimPartTypeRow(document, element, viewModel)
                Text(
                    "Placa o friso bajo el forjado. Sin perfiles ni cuelgues dibujados.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (element.typeId == null) Choice(element.finish.label, BimCeilingFinish.values().map { finish ->
                    finish.label to { viewModel.updateElement(element.copy(finish = finish)) }
                })
                val height = element.heightMm
                Choice(if (height == null) "Inclinado como la cubierta" else "Horizontal", listOf(
                    "Horizontal" to { viewModel.updateElement(element.copy(heightMm = height ?: 2500.0)) },
                    "Inclinado como la cubierta" to { viewModel.updateElement(element.copy(heightMm = null)) }
                ))
                if (height != null) {
                    // Con tipo, la placa se cambia en el tipo.
                    if (element.typeId != null) Numbers(element, listOf(
                        Field("Altura libre mm", height)
                    ), viewModel) { element.copy(heightMm = it[0]) }
                    else Numbers(element, listOf(
                        Field("Altura libre mm", height), Field("Placa mm", element.boardMm)
                    ), viewModel) { element.copy(heightMm = it[0], boardMm = it[1]) }
                }
                if (element.outline.isNotEmpty()) {
                    TextButton(onClick = { viewModel.updateElement(element.copy(fascia = !element.fascia)) }) {
                        Text(if (element.fascia) "Quitar faldón de bloque" else "Poner faldón de bloque")
                    }
                }
                TextButton(onClick = { viewModel.addTrapdoor(element.id) }) { Text("Añadir trampilla") }
                if (element.trapdoors.isNotEmpty()) {
                    TextButton(onClick = {
                        viewModel.updateElement(element.copy(trapdoors = element.trapdoors.dropLast(1)))
                    }) { Text("Quitar la última trampilla (" + element.trapdoors.size + ")") }
                }
            }
            is BimTiling -> {
                BimPartTypeRow(document, element, viewModel)
                Text(
                    "Alicatado de las paredes de la estancia, sin las jambas de los huecos.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (element.typeId != null) Numbers(element, listOf(
                    Field("Altura mm", element.heightMm)
                ), viewModel) { element.copy(heightMm = it[0]) }
                else Numbers(element, listOf(
                    Field("Altura mm", element.heightMm), Field("Espesor mm", element.thicknessMm)
                ), viewModel) { element.copy(heightMm = it[0], thicknessMm = it[1]) }
            }
            is BimDrainage -> {
                Text(
                    "Pluviales, sin cálculo de caudal: las medidas son las que escribas.",
                    style = MaterialTheme.typography.bodySmall
                )
                when (element.part) {
                    BimDrainPart.CHANNEL -> Numbers(element, listOf(
                        Field("Ancho mm", element.widthMm), Field("Fondo mm", element.depthMm),
                        Field("Salida Ø mm", element.diameterMm)
                    ), viewModel) { element.copy(widthMm = it[0], depthMm = it[1], diameterMm = it[2]) }
                    BimDrainPart.DRAIN -> Numbers(element, listOf(
                        Field("Salida Ø mm", element.diameterMm), Field("Rejilla Ø mm", element.widthMm)
                    ), viewModel) { element.copy(diameterMm = it[0], widthMm = it[1]) }
                    BimDrainPart.GUTTER -> Numbers(element, listOf(
                        Field("Ancho mm", element.widthMm), Field("Fondo mm", element.depthMm),
                        Field("Pendiente %", element.slopePercent)
                    ), viewModel) { element.copy(widthMm = it[0], depthMm = it[1], slopePercent = it[2]) }
                    BimDrainPart.OVERFLOW -> Numbers(element, listOf(
                        Field("Diámetro mm", element.diameterMm), Field("Altura sobre cubierta mm", element.depthMm),
                        Field("Pendiente %", element.slopePercent)
                    ), viewModel) { element.copy(diameterMm = it[0], depthMm = it[1], slopePercent = it[2]) }
                    BimDrainPart.DOWNPIPE -> {
                        Numbers(element, listOf(Field("Diámetro mm", element.diameterMm)), viewModel) {
                            element.copy(diameterMm = it[0])
                        }
                        TextButton(onClick = { viewModel.divertDownpipe(element.id) }) { Text("Desviar en el falso techo") }
                    }
                }
            }
            is BimBeam -> {
                Text(
                    "Luz entre ejes " + millimeters(element.location.distanceTo(element.end)) +
                        " mm. Canto igual al forjado: viga plana; mayor: de cuelgue. Sin cálculo.",
                    style = MaterialTheme.typography.bodySmall
                )
                BimSectionTypeRow(document, element, viewModel)
                // Con tipo, el ancho y el canto se cambian en el tipo.
                val section = if (element.typeId != null) emptyList()
                    else listOf(Field("Ancho mm", element.widthMm), Field("Canto mm", element.depthMm))
                fun sized(values: List<Double>) =
                    if (section.isEmpty()) element else element.copy(widthMm = values[0], depthMm = values[1])
                val first = section.size
                if (element.inclined) {
                    Numbers(element, section + listOf(
                        Field("Cara superior al inicio mm", element.startTopMm ?: 0.0),
                        Field("Cara superior al final mm", element.endTopMm ?: 0.0),
                        Field("Desvío lateral mm", element.offsetMm)
                    ), viewModel) {
                        sized(it).copy(startTopMm = it[first], endTopMm = it[first + 1], offsetMm = it[first + 2])
                    }
                    TextButton(onClick = { viewModel.updateElement(element.copy(startTopMm = null, endTopMm = null)) }) {
                        Text("Volver a horizontal")
                    }
                } else {
                    Numbers(element, section + Field("Desvío lateral mm", element.offsetMm), viewModel) {
                        sized(it).copy(offsetMm = it[first])
                    }
                    TextButton(onClick = {
                        // Parte de la altura que ya tiene, para no moverla al inclinarla.
                        val top = BimBeams.top(document, element) - (document.level(element.levelId)?.elevationMm ?: 0.0)
                        viewModel.updateElement(element.copy(startTopMm = top, endTopMm = top))
                    }) { Text("Inclinar") }
                }
            }
            is BimRailing -> {
                BimPartTypeRow(document, element, viewModel)
                Text(
                    element.kind.label + ". Sin cálculo resistente. " + BimMetalwork.notes(element),
                    style = MaterialTheme.typography.bodySmall
                )
                if (element.stairId != null) {
                    Choice(if (element.rightSide) "Lado derecho al subir" else "Lado izquierdo al subir", listOf(
                        "Lado derecho al subir" to { viewModel.updateElement(element.copy(rightSide = true)) },
                        "Lado izquierdo al subir" to { viewModel.updateElement(element.copy(rightSide = false)) }
                    ))
                    if (element.typeId == null) Choice(element.kind.label, BimRailingKind.values().map { kind ->
                        kind.label to { viewModel.updateElement(element.copy(kind = kind)) }
                    })
                }
                if (element.typeId != null) {
                    if (element.kind == BimRailingKind.BARS) Numbers(element, listOf(
                        Field("Hueco inferior mm", element.bottomGapMm),
                        Field("Suelo sobre la planta mm", element.baseOffsetMm)
                    ), viewModel) { element.copy(bottomGapMm = it[0], baseOffsetMm = it[1]) }
                    else Numbers(element, listOf(
                        Field("Separación de la pared mm", element.wallGapMm)
                    ), viewModel) { element.copy(wallGapMm = it[0]) }
                } else if (element.kind == BimRailingKind.BARS) {
                    Numbers(element, listOf(
                        Field("Altura mm", element.heightMm), Field("Hueco máximo mm", element.clearMm),
                        Field("Barrote mm", element.barMm), Field("Barandal mm", element.railMm),
                        Field("Hueco inferior mm", element.bottomGapMm),
                        Field("Suelo sobre la planta mm", element.baseOffsetMm)
                    ), viewModel) {
                        element.copy(
                            heightMm = it[0], clearMm = it[1], barMm = it[2], railMm = it[3], bottomGapMm = it[4],
                            baseOffsetMm = it[5]
                        )
                    }
                } else {
                    Numbers(element, listOf(
                        Field("Altura mm", element.heightMm), Field("Diámetro mm", element.railMm),
                        Field("Separación de la pared mm", element.wallGapMm)
                    ), viewModel) { element.copy(heightMm = it[0], railMm = it[1], wallGapMm = it[2]) }
                }
            }
            is BimObject -> Text(
                element.definition.name + ". " + element.definition.parts.size + " piezas, " +
                    element.definition.mount.label.lowercase() + ". Las medidas se cambian en la ficha.",
                style = MaterialTheme.typography.bodySmall
            )
            is BimGate -> {
                BimPartTypeRow(document, element, viewModel)
                Text(
                    "Puerta de cerrajería. Ancho " + millimeters(element.widthMm) + " mm.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (element.typeId == null) Choice(if (element.leaves == 1) "Una hoja" else "Dos hojas", listOf(
                    "Una hoja" to { viewModel.updateElement(element.copy(leaves = 1, firstLeafMm = null)) },
                    "Dos hojas" to { viewModel.updateElement(element.copy(leaves = 2)) }
                ))
                if (element.typeId == null) Choice(element.infill.label, BimGateInfill.values().map { infill ->
                    infill.label to { viewModel.updateElement(element.copy(infill = infill)) }
                })
                TextButton(onClick = { viewModel.updateElement(element.copy(opensLeft = !element.opensLeft)) }) {
                    Text("Abrir hacia el otro lado")
                }
                if (element.typeId != null) Numbers(element, listOf(
                    Field("Hueco inferior mm", element.bottomGapMm),
                    Field("Suelo sobre la planta mm", element.baseOffsetMm)
                ) + if (element.leaves == 2) listOf(Field("Primera hoja mm", element.leafWidths().first()))
                else emptyList(), viewModel) {
                    element.copy(
                        bottomGapMm = it[0], baseOffsetMm = it[1],
                        firstLeafMm = it.getOrNull(2) ?: element.firstLeafMm
                    )
                } else Numbers(element, listOf(
                    Field("Alto de hoja mm", element.heightMm), Field("Hueco inferior mm", element.bottomGapMm),
                    Field("Suelo sobre la planta mm", element.baseOffsetMm)
                ) + if (element.leaves == 2) listOf(Field("Primera hoja mm", element.leafWidths().first()))
                else emptyList(), viewModel) {
                    element.copy(
                        heightMm = it[0], bottomGapMm = it[1], baseOffsetMm = it[2],
                        firstLeafMm = it.getOrNull(3) ?: element.firstLeafMm
                    )
                }
            }
            is BimSlabHole -> Numbers(element, listOf(
                Field("Ancho mm", element.widthMm), Field("Fondo mm", element.depthMm),
                Field("Giro °", element.rotationDeg)
            ), viewModel) { element.copy(widthMm = it[0], depthMm = it[1], rotationDeg = it[2]) }
        }
    }
}

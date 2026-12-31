package com.personal.laserplan.bim.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimPad
import com.personal.laserplan.geometry.bim.BimTieBeam

/** Texto en edición de una zapata a mano; [columns] en orden, la primera fija la posición. */
internal data class BimPadText(
    val name: String,
    val columns: List<com.personal.laserplan.geometry.bim.BimBuildingId>,
    val width: String,
    val length: String,
    val depth: String,
    val offsetX: String,
    val offsetY: String,
    val rotation: String
) {
    /** Zapata validada; falla con el motivo si algún texto no sirve. */
    fun toPad(): BimPad = BimPad(
        name, columns, decimal(width), decimal(length), decimal(depth),
        decimal(offsetX), decimal(offsetY), decimal(rotation)
    )

    companion object {
        fun of(pad: BimPad) = BimPadText(
            pad.name, pad.columns, millimeters(pad.widthMm), millimeters(pad.lengthMm), millimeters(pad.depthMm),
            millimeters(pad.offsetXMm), millimeters(pad.offsetYMm), millimeters(pad.rotationDeg)
        )
    }
}

/** Texto en edición de una riostra declarada; [top] vacío la iguala a las zapatas. */
internal data class BimTieText(
    val name: String,
    val from: com.personal.laserplan.geometry.bim.BimBuildingId,
    val to: com.personal.laserplan.geometry.bim.BimBuildingId,
    val width: String,
    val depth: String,
    val top: String,
    val offset: String = "0"
) {
    fun toTie(): BimTieBeam = BimTieBeam(
        name, from, to, decimal(width), decimal(depth), top.takeIf { it.isNotBlank() }?.let(::decimal),
        decimal(offset)
    )

    companion object {
        fun of(tie: BimTieBeam) = BimTieText(
            tie.name, tie.from, tie.to, millimeters(tie.widthMm), millimeters(tie.depthMm),
            tie.topMm?.let(::millimeters) ?: "", millimeters(tie.offsetMm)
        )
    }
}

internal fun decimal(text: String): Double = text.trim().replace(',', '.').toDouble()

@Composable
private fun NumberText(value: String, label: String, tag: String, onChange: (String) -> Unit) = OutlinedTextField(
    value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.testTag(tag)
)

@Composable
private fun ColumnChips(
    columns: List<BimColumn>, chosen: (BimColumn) -> Boolean, enabled: (BimColumn) -> Boolean, pick: (BimColumn) -> Unit
) {
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        columns.forEach { column ->
            FilterChip(
                selected = chosen(column), enabled = enabled(column),
                onClick = { pick(column) }, label = { Text(column.name) }
            )
        }
    }
}

/** Lista editable de las zapatas colocadas a mano. */
@Composable
internal fun BimPadEditor(columns: List<BimColumn>, pads: List<BimPadText>, onChange: (List<BimPadText>) -> Unit) {
    HorizontalDivider()
    Text("Zapatas a mano (rectangulares o combinadas)", style = MaterialTheme.typography.titleSmall)
    pads.forEachIndexed { index, pad ->
        fun put(changed: BimPadText) = onChange(pads.toMutableList().also { it[index] = changed })
        Text(pad.name)
        ColumnChips(
            columns, chosen = { it.id in pad.columns },
            enabled = { column -> pads.none { it !== pad && column.id in it.columns } }
        ) { column ->
            val next = if (column.id in pad.columns) pad.columns - column.id else pad.columns + column.id
            if (next.isNotEmpty()) put(pad.copy(columns = next))
        }
        NumberText(pad.width, pad.name + ": ancho X mm", "pad-width-$index") { put(pad.copy(width = it)) }
        NumberText(pad.length, pad.name + ": largo Y mm", "pad-length-$index") { put(pad.copy(length = it)) }
        NumberText(pad.depth, pad.name + ": canto mm", "pad-depth-$index") { put(pad.copy(depth = it)) }
        NumberText(pad.offsetX, pad.name + ": centro desde el pilar X mm", "pad-x-$index") { put(pad.copy(offsetX = it)) }
        NumberText(pad.offsetY, pad.name + ": centro desde el pilar Y mm", "pad-y-$index") { put(pad.copy(offsetY = it)) }
        TextButton(onClick = { onChange(pads.filterIndexed { i, _ -> i != index }) }) { Text("Quitar " + pad.name) }
    }
    val free = columns.firstOrNull { column -> pads.none { column.id in it.columns } }
    TextButton(
        enabled = free != null,
        onClick = {
            val name = generateSequence(1) { it + 1 }.map { "ZM$it" }.first { n -> pads.none { it.name == n } }
            onChange(pads + BimPadText(name, listOf(free!!.id), "1200", "1200", "500", "0", "0", "0"))
        }
    ) { Text("+ Zapata a mano") }
}

/** Lista editable de las riostras declaradas entre dos pilares. */
@Composable
internal fun BimTieEditor(columns: List<BimColumn>, ties: List<BimTieText>, onChange: (List<BimTieText>) -> Unit) {
    HorizontalDivider()
    Text("Riostras a mano", style = MaterialTheme.typography.titleSmall)
    ties.forEachIndexed { index, tie ->
        fun put(changed: BimTieText) = onChange(ties.toMutableList().also { it[index] = changed })
        Text(tie.name + ": desde")
        ColumnChips(columns, { it.id == tie.from }, { it.id != tie.to }) { put(tie.copy(from = it.id)) }
        Text(tie.name + ": hasta")
        ColumnChips(columns, { it.id == tie.to }, { it.id != tie.from }) { put(tie.copy(to = it.id)) }
        NumberText(tie.width, tie.name + ": ancho mm", "tie-width-$index") { put(tie.copy(width = it)) }
        NumberText(tie.depth, tie.name + ": canto mm", "tie-depth-$index") { put(tie.copy(depth = it)) }
        NumberText(tie.top, tie.name + ": cara superior bajo la planta mm (opcional)", "tie-top-$index") {
            put(tie.copy(top = it))
        }
        NumberText(tie.offset, tie.name + ": desvío lateral mm", "tie-offset-$index") { put(tie.copy(offset = it)) }
        TextButton(onClick = { onChange(ties.filterIndexed { i, _ -> i != index }) }) { Text("Quitar " + tie.name) }
    }
    TextButton(
        enabled = columns.size >= 2,
        onClick = {
            val name = generateSequence(1) { it + 1 }.map { "R$it" }.first { n -> ties.none { it.name == n } }
            onChange(ties + BimTieText(name, columns[0].id, columns[1].id, "400", "400", ""))
        }
    ) { Text("+ Riostra a mano") }
}

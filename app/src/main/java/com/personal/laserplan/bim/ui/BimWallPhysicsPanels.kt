package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.geometry.bim.BimMaterial
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimMaterialProperty
import com.personal.laserplan.geometry.bim.BimPropertyValue
import com.personal.laserplan.geometry.bim.BimWallAnalysis
import com.personal.laserplan.geometry.bim.BimWallCatalog
import com.personal.laserplan.geometry.bim.BimWallPhysics
import java.util.Locale
import java.util.UUID

private fun decimals(value: Double, digits: Int) = String.format(Locale("es", "ES"), "%.${digits}f", value)

/** Valores calculados del tipo y, en fachadas, comparación con el límite de la zona. */
@Composable
internal fun BimWallResults(analysis: BimWallAnalysis, zone: String?, onZone: (String?) -> Unit) {
    var zonesOpen by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            "Masa: " + (analysis.massKgM2?.let { decimals(it, 0) + " kg/m²" } ?: "sin dato"),
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            "U: " + (analysis.transmittanceWM2K?.let { decimals(it, 2) + " W/m²·K" } ?: "sin dato") +
                (if (analysis.exterior) " (contra el exterior)" else " (entre interiores)") +
                (analysis.resistanceM2KW?.let { " · R " + decimals(it, 2) } ?: ""),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.testTag("wall-type-u")
        )
        if (analysis.missing.isNotEmpty()) {
            Text("Faltan datos de: " + analysis.missing.joinToString(), style = MaterialTheme.typography.labelSmall)
        }
        if (analysis.exterior) {
            Box {
                TextButton(onClick = { zonesOpen = true }) {
                    Text("Zona climática: " + (zone ?: "sin elegir") + "  ▾")
                }
                DropdownMenu(expanded = zonesOpen, onDismissRequest = { zonesOpen = false }) {
                    BimWallPhysics.wallLimits.keys.forEach { item ->
                        DropdownMenuItem(text = { Text(item) }, onClick = { zonesOpen = false; onZone(item) })
                    }
                }
            }
            val limit = zone?.let(BimWallPhysics.wallLimits::get)
            val value = analysis.transmittanceWM2K
            if (limit != null && value != null) {
                Text(
                    (if (value <= limit) "Dentro del" else "Supera el") + " límite U " + decimals(limit, 2) +
                        " del DB-HE1. Orientativo: sin puentes térmicos ni justificación del CTE.",
                    color = if (value <= limit) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

/** Datos de un material. Un campo vacío es «sin dato». */
@Composable
internal fun BimMaterialDialog(
    material: BimMaterial,
    onSave: (BimMaterial) -> Unit,
    onDismiss: () -> Unit
) {
    fun text(value: Double?) = value?.toString()?.removeSuffix(".0") ?: ""
    var name by remember { mutableStateOf(material.name) }
    var values by remember {
        mutableStateOf(BimMaterialProperty.values().associateWith { text(material.properties[it]?.value) })
    }
    var fireClass by remember { mutableStateOf(material.fireClass ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    /** Lo escrito; un valor cambiado queda con el usuario como fuente. */
    fun edited(): BimMaterial? {
        if (name.isBlank()) return null
        val properties = LinkedHashMap<BimMaterialProperty, BimPropertyValue>()
        values.forEach { (key, written) ->
            if (written.isBlank()) return@forEach
            val number = written.trim().replace(',', '.').toDoubleOrNull()
                ?.takeIf { it.isFinite() && it > 0.0 } ?: return null
            val previous = material.properties[key]
            properties[key] = if (previous?.value == number) previous else BimPropertyValue(number, "Usuario")
        }
        return material.copy(name = name.trim(), properties = properties, fireClass = fireClass.trim().ifEmpty { null })
    }

    fun save(change: (BimMaterial) -> BimMaterial) {
        val result = edited()
        if (result == null) error = "Revisa el nombre y los números: deben ser mayores que cero."
        else onSave(change(result))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Material") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, label = { Text("Nombre") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                BimMaterialProperty.values().forEach { property ->
                    OutlinedTextField(
                        value = values.getValue(property),
                        onValueChange = { values = values + (property to it) },
                        label = {
                            Text(property.label + if (property.unit.isEmpty()) "" else " (" + property.unit + ")")
                        },
                        supportingText = { Text(material.properties[property]?.source ?: "sin dato") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("material-" + property.name)
                    )
                }
                OutlinedTextField(
                    value = fireClass, onValueChange = { fireClass = it },
                    label = { Text("Reacción al fuego (A1, B-s1,d0…)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedButton(
                    onClick = {
                        save { it.copy(id = BimMaterialId(UUID.randomUUID().toString()), name = it.name + " (copia)") }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Guardar como material nuevo") }
                BimWallCatalog.material(material.id)?.let { original ->
                    OutlinedButton(onClick = { onSave(original) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Restaurar datos del catálogo")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { save { it } }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}

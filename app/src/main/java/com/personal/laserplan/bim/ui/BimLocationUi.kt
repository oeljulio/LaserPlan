package com.personal.laserplan.bim.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.documentWithSite
import com.personal.laserplan.bim.presentation.setSite
import com.personal.laserplan.bim.presentation.setTitleBlock
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSite
import com.personal.laserplan.geometry.bim.BimSiteCommands
import com.personal.laserplan.geometry.bim.BimSiteImport
import com.personal.laserplan.geometry.bim.BimSiteImportResult
import com.personal.laserplan.geometry.bim.BimSiteRules

/** Sistemas UTM que se ofrecen al importar puntos sueltos. */
private val SYSTEMS = listOf(
    4083 to "Canarias REGCAN95", 32628 to "Canarias WGS84",
    25829 to "Península 29", 25830 to "Península 30", 25831 to "Península 31"
)

private val PARCEL_INK = Color(0xFF2E7D32)

private enum class LocationPage { DATA, SIDES, POINTS, MOVE }

private fun shown(value: Double?) = value?.toString()?.removeSuffix(".0")?.replace('.', ',').orEmpty()

/** Número escrito con coma o punto; nulo si está vacío. */
private fun number(text: String): Double? = text.trim().replace(',', '.').replace('−', '-').toDoubleOrNull()

private fun valid(text: String) = text.isBlank() || number(text)?.isFinite() == true

/** Texto del archivo elegido, con un tope para no leer algo enorme. */
private fun read(context: Context, uri: Uri): String {
    val stream = context.contentResolver.openInputStream(uri) ?: error("No se puede abrir el archivo.")
    return stream.use { input ->
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        while (true) {
            val count = input.read(chunk)
            if (count < 0) break
            buffer.write(chunk, 0, count)
            require(buffer.size() <= 4_000_000) { "El archivo es demasiado grande." }
        }
        buffer.toString("UTF-8")
    }
}

/** Ubicación, norte, parcela y terreno del proyecto. */
@Composable
internal fun BimLocationDialog(state: BimEditorUiState, viewModel: BimEditorViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val site = state.document.site
    var page by rememberSaveable { mutableStateOf(LocationPage.DATA) }
    var notice by rememberSaveable { mutableStateOf("") }
    // Los datos aún sin declarar en el modelo parten de los del cajetín, donde se guardaban antes.
    val oldNorth = state.titleBlock.northDegrees
    val oldZero = state.titleBlock.zeroAltitudeM
    var municipality by remember(site) { mutableStateOf(site.municipality) }
    var reference by remember(site) { mutableStateOf(site.cadastralReference) }
    var latitude by remember(site) { mutableStateOf(shown(site.latitude)) }
    var longitude by remember(site) { mutableStateOf(shown(site.longitude)) }
    var altitude by remember(site) { mutableStateOf(shown(site.zeroAltitudeM ?: oldZero)) }
    var north by remember(site) { mutableStateOf(shown(site.northDegrees ?: oldNorth)) }
    var relative by rememberSaveable { mutableStateOf(false) }
    var system by rememberSaveable { mutableStateOf(site.georeference?.epsg ?: 4083) }
    var written by rememberSaveable { mutableStateOf("") }
    var right by rememberSaveable { mutableStateOf("") }
    var up by rememberSaveable { mutableStateOf("") }

    val numbers = listOf(latitude, longitude, altitude, north)
    val edited: BimSite = BimSiteCommands.setNorth(site, number(north)).copy(
        municipality = municipality.trim(), cadastralReference = reference.trim(),
        latitude = number(latitude), longitude = number(longitude), zeroAltitudeM = number(altitude)
    )
    val problem = if (!numbers.all(::valid)) "Hay un número mal escrito."
    else BimSiteRules.problems(edited).firstOrNull()

    /** Guarda un resultado y muestra su aviso; si no es válido, explica por qué. */
    fun save(result: BimSiteImportResult) {
        val wrong = BimSiteRules.problems(result.site).firstOrNull()
        if (wrong != null) {
            notice = wrong
            return
        }
        viewModel.setSite(result.site, result.message)
        // Si no se ha podido guardar, se dice por qué en vez de darlo por hecho.
        if (viewModel.state.document.site != result.site) {
            notice = viewModel.state.message
            return
        }
        notice = result.message
        page = LocationPage.DATA
        written = ""
    }

    /** Importa sobre el documento con los datos escritos, para no perderlos. */
    fun attempt(build: (com.personal.laserplan.geometry.bim.BimDocument) -> BimSiteImportResult) {
        if (problem != null) {
            notice = problem
            return
        }
        runCatching { build(viewModel.documentWithSite(edited)) }
            .onSuccess(::save)
            .onFailure { notice = it.message ?: "No se pudo importar." }
    }

    val cadastre = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) attempt { BimSiteImport.withCadastre(it, BimSiteImport.cadastreGml(read(context, uri))) }
    }
    val terrain = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) attempt {
            BimSiteImport.withTerrain(it, BimSiteImport.pointList(read(context, uri), true), system, !relative)
        }
    }

    @Composable
    fun field(label: String, value: String, tag: String, update: (String) -> Unit) = OutlinedTextField(
        value, update, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag(tag)
    )

    @Composable
    fun systems() {
        Text("Sistema de las coordenadas UTM", style = MaterialTheme.typography.labelMedium)
        Row(
            Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SYSTEMS.forEach { (code, label) ->
                FilterChip(selected = system == code, onClick = { system = code }, label = { Text(label) })
            }
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Emplazamiento") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (notice.isNotEmpty()) {
                    Text(notice, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("site-notice"))
                }
                when (page) {
                    LocationPage.DATA -> {
                        field("Municipio", municipality, "site-municipality") { municipality = it }
                        field("Referencia catastral", reference, "site-reference") { reference = it }
                        field("Latitud (grados)", latitude, "site-latitude") { latitude = it }
                        field("Longitud (grados, oeste negativo)", longitude, "site-longitude") { longitude = it }
                        field("Altitud del 0,00 (m s.n.m.)", altitude, "site-altitude") { altitude = it }
                        field("Norte: grados a la derecha de arriba", north, "site-north") { north = it }
                        if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)

                        Text("Parcela", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (site.parcel.isEmpty()) "Sin parcela." else
                                "%.2f m² · ${site.parcel.size} lados".format(site.parcelAreaM2()),
                            modifier = Modifier.testTag("site-area")
                        )
                        OutlinedButton(onClick = { cadastre.launch(arrayOf("*/*")) }) {
                            Text("Importar GML del Catastro")
                        }
                        Row {
                            TextButton(onClick = { written = ""; page = LocationPage.SIDES }) { Text("Por lados") }
                            TextButton(onClick = { written = ""; page = LocationPage.POINTS }) {
                                Text("Por coordenadas")
                            }
                        }
                        if (site.parcel.isNotEmpty() || site.terrain.isNotEmpty()) {
                            TextButton(onClick = { page = LocationPage.MOVE }) { Text("Mover parcela y terreno") }
                        }
                        if (site.parcel.isNotEmpty()) {
                            TextButton(onClick = {
                                save(BimSiteImportResult(
                                    edited.copy(
                                        parcel = emptyList(),
                                        georeference = edited.georeference.takeIf { edited.terrain.isNotEmpty() }
                                    ),
                                    "Parcela borrada."
                                ))
                            }) { Text("Borrar parcela") }
                        }

                        Text("Terreno", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (site.terrain.isEmpty()) "Sin terreno." else "${site.terrain.size} puntos",
                            modifier = Modifier.testTag("site-terrain")
                        )
                        systems()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(relative, { relative = it })
                            Text("Las alturas ya son respecto a 0,00")
                        }
                        OutlinedButton(onClick = { terrain.launch(arrayOf("*/*")) }) {
                            Text("Importar puntos (CSV: x, y, z)")
                        }
                        if (site.terrain.isNotEmpty()) {
                            TextButton(onClick = {
                                save(BimSiteImportResult(
                                    edited.copy(
                                        terrain = emptyList(),
                                        georeference = edited.georeference.takeIf { edited.parcel.isNotEmpty() }
                                    ),
                                    "Terreno borrado."
                                ))
                            }) { Text("Borrar terreno") }
                        }
                    }
                    LocationPage.SIDES -> {
                        Text("Un lado por línea: longitud en metros y acimut (grados desde el norte, hacia la derecha).")
                        Text(
                            "Guarda antes el norte: sin coordenadas reales, la parcela no gira si lo cambias después.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            written, { written = it }, label = { Text("Ejemplo: 12,50 90") }, minLines = 5,
                            modifier = Modifier.fillMaxWidth().testTag("site-sides")
                        )
                    }
                    LocationPage.POINTS -> {
                        Text("Un vértice por línea, en orden: X Y en metros (locales o UTM).")
                        OutlinedTextField(
                            written, { written = it }, label = { Text("Vértices") }, minLines = 5,
                            modifier = Modifier.fillMaxWidth().testTag("site-points")
                        )
                        systems()
                    }
                    LocationPage.MOVE -> {
                        Text("El edificio no se mueve. Se desplazan la parcela y el terreno.")
                        field("Hacia la derecha (m)", right, "site-right") { right = it }
                        field("Hacia arriba (m)", up, "site-up") { up = it }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = page != LocationPage.DATA || problem == null,
                modifier = Modifier.testTag("site-save"),
                onClick = {
                    when (page) {
                        LocationPage.DATA -> {
                            if (edited != site) viewModel.setSite(edited, "Emplazamiento guardado.")
                            // Un dato borrado aquí no debe volver a salir de la copia antigua del cajetín.
                            val removedNorth = oldNorth != null && edited.northDegrees == null
                            val removedZero = oldZero != null && edited.zeroAltitudeM == null
                            if (removedNorth || removedZero) {
                                val block = viewModel.state.titleBlock
                                viewModel.setTitleBlock(block.copy(
                                    northDegrees = block.northDegrees.takeUnless { removedNorth },
                                    zeroAltitudeM = block.zeroAltitudeM.takeUnless { removedZero }
                                ))
                            }
                            onClose()
                        }
                        LocationPage.SIDES -> attempt {
                            val traverse = BimSiteImport.traverse(written)
                            BimSiteImport.withParcel(it, traverse.ring, traverse.message)
                        }
                        LocationPage.POINTS -> attempt { document ->
                            val list = BimSiteImport.pointList(written, false)
                            val ring = list.points.map { BimPoint2(it.xMm, it.yMm) }
                            if (list.projected) BimSiteImport.withUtmParcel(document, ring, system)
                            else BimSiteImport.withParcel(
                                document, ring.map { BimPoint2(it.xMm * 1000.0, it.yMm * 1000.0) }, ""
                            )
                        }
                        LocationPage.MOVE -> {
                            val dx = if (right.isBlank()) 0.0 else number(right)
                            val dy = if (up.isBlank()) 0.0 else number(up)
                            if (dx == null || dy == null) notice = "Hay un número mal escrito."
                            else {
                                save(BimSiteImportResult(
                                    BimSiteCommands.move(edited, dx * 1000.0, dy * 1000.0), "Parcela movida."
                                ))
                                right = ""
                                up = ""
                            }
                        }
                    }
                }
            ) { Text(if (page == LocationPage.DATA) "Guardar" else "Aceptar") }
        },
        dismissButton = {
            TextButton(onClick = {
                if (page == LocationPage.DATA) onClose() else page = LocationPage.DATA
            }) { Text(if (page == LocationPage.DATA) "Cerrar" else "Volver") }
        }
    )
}

/** Lindero de la parcela sobre la planta, con la longitud de cada lado. */
internal fun DrawScope.drawParcel(state: BimEditorUiState, measurer: TextMeasurer) {
    val parcel = state.document.site.parcel
    if (parcel.isEmpty()) return
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    val dashes = PathEffect.dashPathEffect(floatArrayOf(18f, 8f))
    state.document.site.parcelSides().forEach { (from, to) ->
        val a = screen(from)
        val b = screen(to)
        drawLine(PARCEL_INK, a, b, 2.dp.toPx(), pathEffect = dashes)
        val layout = measurer.measure(
            "%.2f".format(from.distanceTo(to) / 1000.0), TextStyle(color = PARCEL_INK, fontSize = 11.sp)
        )
        val topLeft = Offset((a.x + b.x - layout.size.width) / 2f, (a.y + b.y - layout.size.height) / 2f)
        // Solo si el lado da de sí y el rótulo cae dentro del lienzo.
        if ((b - a).getDistance() > layout.size.width * 1.5f && topLeft.x >= 0f && topLeft.y >= 0f &&
            topLeft.x + layout.size.width < size.width && topLeft.y + layout.size.height < size.height
        ) {
            drawRect(Color.White, topLeft, Size(layout.size.width.toFloat(), layout.size.height.toFloat()))
            drawText(layout, topLeft = topLeft)
        }
    }
}

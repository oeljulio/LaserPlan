package com.personal.laserplan.bim.ui

import com.personal.laserplan.geometry.bim.BimLevelId
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Alignment
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.personal.laserplan.bim.presentation.effectiveTitleBlock
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.addViewNotes
import com.personal.laserplan.bim.presentation.openSpatialView
import com.personal.laserplan.bim.presentation.openView
import com.personal.laserplan.bim.presentation.opensOnPlan
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimPaperBox
import com.personal.laserplan.geometry.bim.BimSheetComposer
import com.personal.laserplan.geometry.bim.BimSheetSet
import com.personal.laserplan.geometry.bim.BimViewCatalog
import com.personal.laserplan.geometry.bim.BimViewGroup
import com.personal.laserplan.geometry.bim.BimViewKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** [name], o con un número si ya lo tiene otra vista. */
private fun freeName(name: String, used: Set<String>): String =
    if (name !in used) name else generateSequence(2) { it + 1 }.map { "$name ($it)" }.first { it !in used }

/**
 * Selector de todas las vistas del proyecto: se abre desde la barra superior. Un toque abre la
 * vista; mantener pulsado (o «⋮») la renombra, duplica, borra o la pone en una lámina.
 * [cut] es la planta de trabajo que se ve y [onPlant] la cambia.
 */
@Composable
internal fun BimViewsDialog(
    viewModel: BimEditorViewModel,
    cut: BimPlanCut,
    onPlant: (BimPlanCut, BimLevelId?) -> Unit,
    onGeneral3D: () -> Unit,
    /** Opciones del proyecto; nulo si no se ofrecen. */
    onOptions: (() -> Unit)?,
    onClose: () -> Unit
) {
    val state = viewModel.state
    val set = viewModel.sheets
    var chosen by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var placing by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<BimDrawingView?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var viewing by remember { mutableStateOf<String?>(null) }
    var drawingSection by remember { mutableStateOf(false) }

    val automatic = BimViewCatalog.automatic(state.document, state.effectiveTitleBlock.northDegrees)
    val entries = automatic.map { entry ->
        // La guardada conserva su nombre y lo cambiado; la planta, la que ahora corresponde.
        entry.group to (set.view(entry.view.id)?.copy(levelId = entry.view.levelId) ?: entry.view)
    } + set.views.filterNot { view -> automatic.any { it.view.id == view.id } }.map { view ->
        when (view.kind) {
            BimViewKind.SECTION -> BimViewGroup.SECTIONS
            BimViewKind.SPATIAL -> BimViewGroup.SPATIAL
            else -> BimViewGroup.OWN
        } to view
    }

    /** Guarda la vista automática la primera vez que se usa. */
    fun ensure(view: BimDrawingView) {
        val current = viewModel.sheets
        // «withView» solo cambia las que ya existen: la automática hay que añadirla.
        if (current.view(view.id) == null) viewModel.updateSheets(current.copy(views = current.views + view))
        else if (current.view(view.id) != view) viewModel.updateSheets(current.withView(view))
    }

    fun open(view: BimDrawingView) {
        ensure(view)
        onClose()
        if (view.kind == BimViewKind.SPATIAL) viewModel.openSpatialView(view.id) else viewModel.openView(view.id)
    }

    fun place(view: BimDrawingView, sheetId: String?) {
        placing = false
        ensure(view)
        val base = viewModel.sheets.let { if (sheetId == null) it.withNewSheet() else it }
        val sheet = sheetId?.let(base::sheet) ?: base.sheets.last()
        scope.launch {
            // El tamaño de cada dibujo decide el hueco libre.
            val boxes = withContext(Dispatchers.Default) {
                sheet.placements.mapNotNull { placement ->
                    base.view(placement.viewId)?.let {
                        val drawn = viewModel.contentOf(state.document, state.generalCutHeightMm, it, base.ownedIds)
                        BimPaperBox(placement.xMm, placement.yMm, drawn.widthMm, drawn.heightMm)
                    }
                }
            }
            val drawn = withContext(Dispatchers.Default) {
                viewModel.contentOf(state.document, state.generalCutHeightMm, view, base.ownedIds)
            }
            val spot = BimSheetComposer.freeSpot(
                sheet, boxes, drawn.widthMm, drawn.heightMm,
                BimSheetComposer.blockHeight(sheet, state.effectiveTitleBlock, "")
            )
            viewModel.updateSheets(base.placed(sheet.id, view, spot.xMm, spot.yMm))
            note = "«${view.name}» puesta en ${sheet.name}."
        }
    }

    fun actions(id: String) {
        chosen = id.takeIf { chosen != id }
        renaming = null
        placing = false
    }

    /** Acciones de la vista elegida con una pulsación larga o con «⋮». */
    @Composable
    fun Actions(view: BimDrawingView) {
        val saved = set.view(view.id) != null
        val automaticView = BimViewCatalog.isAutomatic(view)
                    Row {
                        if (view.kind.opensOnPlan || view.kind == BimViewKind.SPATIAL) {
                            TextButton(onClick = { open(view) }) {
                                Text(if (view.kind == BimViewKind.SPATIAL) "Abrir" else "Abrir como plano")
                            }
                        }
                        if (view.kind.isVertical) {
                            TextButton(onClick = { ensure(view); viewing = view.id }) { Text("Ver") }
                        }
                        TextButton(onClick = { renaming = view.name }) { Text("Nombre") }
                        TextButton(onClick = {
                            ensure(view)
                            val current = viewModel.sheets
                            current.duplicated(viewModel.state.document, view.id)?.let { copy ->
                                val name = freeName(view.name, current.views.map { it.name }.toSet())
                                viewModel.updateSheets(
                                    copy.set.withView(copy.set.view(copy.viewId)!!.copy(name = name))
                                )
                                viewModel.addViewNotes(copy.notes, "Vista duplicada.")
                                chosen = copy.viewId
                            }
                        }) { Text("Duplicar") }
                    }
                    Row {
                        if (view.kind != BimViewKind.SPATIAL) Box {
                            TextButton(onClick = { placing = true }) { Text("A lámina") }
                            DropdownMenu(expanded = placing, onDismissRequest = { placing = false }) {
                                set.sheets.forEach { sheet ->
                                    DropdownMenuItem(
                                        text = { Text(sheet.name) }, onClick = { place(view, sheet.id) }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Lámina nueva") }, onClick = { place(view, null) }
                                )
                            }
                        }
                        if (saved && !automaticView) TextButton(onClick = { deleting = view }) { Text("Borrar") }
                    }
                    renaming?.let { name ->
                        OutlinedTextField(
                            value = name, onValueChange = { renaming = it }, singleLine = true,
                            label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth().testTag("view-name")
                        )
                        TextButton(
                            onClick = {
                                viewModel.updateSheets(viewModel.sheets.withView(view.copy(name = name.trim())))
                                renaming = null
                            },
                            enabled = name.isNotBlank()
                        ) { Text("Guardar nombre") }
                    }
    }

    /** Fila de una vista: [onTap] la abre; mantener pulsado enseña sus acciones. */
    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    fun Entry(view: BimDrawingView, title: String, tag: String?, onTap: () -> Unit) {
        val sheets = set.sheets.filter { it.placements.any { p -> p.viewId == view.id } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .then(if (tag != null) Modifier.testTag(tag) else Modifier)
                    .combinedClickable(onClick = onTap, onLongClick = { actions(view.id) })
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (sheets.isNotEmpty()) Text(
                    sheets.joinToString { it.name }, style = MaterialTheme.typography.labelSmall
                )
            }
            TextButton(
                onClick = { actions(view.id) },
                modifier = Modifier.semantics { contentDescription = "Acciones de $title" }
            ) { Text("⋮") }
        }
        if (chosen == view.id) Actions(view)
    }

    fun plant(which: BimPlanCut, level: BimLevelId?) {
        onClose()
        onPlant(which, level)
    }
    fun mark(shown: Boolean) = if (shown && state.openView == null) "● " else ""

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Vistas") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                note?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                Text("Plantas", style = MaterialTheme.typography.labelLarge)
                val levels = state.document.levels().sortedByDescending { it.elevationMm }
                fun entry(kind: BimViewKind, levelId: String? = null) = entries.map { it.second }.firstOrNull {
                    BimViewCatalog.isAutomatic(it) && it.kind == kind && (levelId == null || it.levelId == levelId)
                }
                entry(BimViewKind.ROOF)?.let {
                    Entry(it, mark(cut == BimPlanCut.ROOFS) + BimPlanCut.ROOFS.title, "menu-roofs") {
                        plant(BimPlanCut.ROOFS, null)
                    }
                }
                levels.forEach { level ->
                    entry(BimViewKind.ARCHITECTURE, level.id.value)?.let {
                        val here = level.id == state.activeLevelId && cut == BimPlanCut.LEVEL
                        Entry(it, mark(here) + level.name + " · " + elevationLabel(level.elevationMm), null) {
                            plant(BimPlanCut.LEVEL, level.id)
                        }
                    }
                }
                entry(BimViewKind.FOUNDATION)?.let {
                    Entry(it, mark(cut == BimPlanCut.FOUNDATION) + BimPlanCut.FOUNDATION.title, "menu-foundation") {
                        plant(BimPlanCut.FOUNDATION, null)
                    }
                }
                levels.forEach { level ->
                    entry(BimViewKind.STRUCTURE, level.id.value)?.let { Entry(it, it.name, null) { open(it) } }
                }
                BimViewGroup.values()
                    .filter { it != BimViewGroup.PLANS && it != BimViewGroup.STRUCTURE }
                    .forEach { group ->
                        val members = entries.filter { it.first == group }.map { it.second }
                        if (members.isNotEmpty() || group == BimViewGroup.SPATIAL) {
                            Text(group.label, style = MaterialTheme.typography.labelLarge)
                        }
                        if (group == BimViewGroup.SPATIAL) {
                            TextButton(onClick = { onClose(); onGeneral3D() }) { Text("3D general") }
                        }
                        members.forEach { view ->
                            Entry(view, view.name, null) {
                                when {
                                    view.kind.opensOnPlan || view.kind == BimViewKind.SPATIAL -> open(view)
                                    view.kind.isVertical -> { ensure(view); viewing = view.id }
                                    else -> actions(view.id)
                                }
                            }
                        }
                    }
                Box {
                    TextButton(onClick = { creating = true }) { Text("Nueva vista") }
                    DropdownMenu(expanded = creating, onDismissRequest = { creating = false }) {
                        DropdownMenuItem(text = { Text("Sección…") }, onClick = {
                            creating = false
                            drawingSection = true
                        })
                        elevationViews(state).forEach { (label, view) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                creating = false
                                val current = viewModel.sheets
                                val named = view.copy(
                                    name = freeName(view.name, current.views.map { it.name }.toSet())
                                )
                                viewModel.updateSheets(current.copy(views = current.views + named))
                                viewing = named.id
                            })
                        }
                        newViews(state, set).forEach { (label, view) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                creating = false
                                val current = viewModel.sheets
                                val named = view.copy(
                                    name = freeName(view.name, current.views.map { it.name }.toSet())
                                )
                                viewModel.updateSheets(current.copy(views = current.views + named))
                                open(named)
                            })
                        }
                    }
                }
                onOptions?.let { options ->
                    HorizontalDivider()
                    TextButton(onClick = { onClose(); options() }) { Text("Opciones del proyecto") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )

    viewing?.let { id -> BimVerticalViewDialog(viewModel, id) { viewing = null } }
    if (drawingSection) {
        BimSectionLineDialog(viewModel, null, { drawingSection = false }) { line ->
            drawingSection = false
            val current = viewModel.sheets
            val used = current.views.map { it.name }.toSet()
            val name = ('A'..'Z').map { "Sección $it" }.firstOrNull { it !in used }
                ?: freeName("Sección", used)
            val view = BimDrawingView(
                BimSheetSet.newId(), name, BimViewKind.SECTION, state.activeLevelId.value,
                scale = 100, section = line
            )
            viewModel.updateSheets(current.copy(views = current.views + view))
            viewing = view.id
        }
    }

    deleting?.let { view ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("¿Borrar «${view.name}»?") },
            text = { Text("Se quita también de las láminas y se borran sus cotas y notas. El edificio no cambia.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    chosen = null
                    val next = viewModel.sheets.withoutView(view.id)
                    val gone = viewModel.state.document.draftingItems()
                        .filter { it.id.value in view.draftingIds && it.id.value !in next.ownedIds }
                    viewModel.updateSheets(next)
                    if (gone.isNotEmpty()) viewModel.runWallCommand(
                        BimCommand.Batch(gone.map { BimCommand.RemoveDrafting(it.id) }), "Vista borrada."
                    )
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } }
        )
    }
}

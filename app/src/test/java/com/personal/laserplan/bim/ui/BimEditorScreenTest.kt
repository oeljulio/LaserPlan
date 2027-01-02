package com.personal.laserplan.bim.ui

import androidx.compose.ui.test.performSemanticsAction
import com.personal.laserplan.bim.presentation.deleteTag
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.bim.presentation.setOpeningType
import com.personal.laserplan.geometry.bim.BimTag
import com.personal.laserplan.geometry.bim.BimTags
import com.personal.laserplan.bim.presentation.setTagCode
import com.personal.laserplan.bim.presentation.setTagLeader
import com.personal.laserplan.bim.presentation.tagAll
import org.junit.Ignore
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf
import android.os.Looper
import androidx.compose.ui.test.hasText
import com.personal.laserplan.geometry.bim.BimLevel
import com.personal.laserplan.geometry.bim.BimSheetSet
import com.personal.laserplan.geometry.bim.BimPrintZone
import com.personal.laserplan.geometry.bim.BimViewKind
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimViewDetail
import com.personal.laserplan.bim.presentation.dropViewHandle
import com.personal.laserplan.bim.presentation.dragViewHandle
import com.personal.laserplan.bim.presentation.saveText
import com.personal.laserplan.bim.presentation.openView
import com.personal.laserplan.bim.presentation.openSpatialView
import com.personal.laserplan.bim.presentation.setCropBox
import com.personal.laserplan.bim.presentation.changeView
import com.personal.laserplan.bim.presentation.selectDimension
import com.personal.laserplan.bim.presentation.setCotaReference
import com.personal.laserplan.bim.presentation.setCotaByPoints
import android.view.WindowManager

import androidx.compose.ui.test.assertIsDisplayed
import com.personal.laserplan.bim.presentation.addLevel
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.MainActivity
import com.personal.laserplan.bim.project.BimProjectsViewModel
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.selectElement
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimDraftingText
import com.personal.laserplan.geometry.bim.BimDimensionReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/** Verifica la entrada principal y el flujo de herramientas del editor BIM nativo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class BimEditorScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun enterEditor() {
        composeRule.onNodeWithTag("home-continue").performClick()
    }

    @Test
    fun aColumnCardCreatesAndEditsItsType() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.COLUMN)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.selectElement(viewModel.state.document.elements().single().id)
        }
        composeRule.onNodeWithTag("card-more").performClick()
        composeRule.onNodeWithText("Crear tipo con estas medidas").performScrollTo().performClick()
        composeRule.onNodeWithTag("section-type-edit").performScrollTo().performClick()
        composeRule.onNodeWithTag("section-type-width").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("section-type-width").performTextInput("350")
        composeRule.onNodeWithTag("section-type-save").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(350.0, viewModel.state.document.sectionTypes().single().widthMm, 0.0)
        }
    }

    @Test
    fun aGateCardCreatesAndEditsItsType() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.GATE)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.selectElement(viewModel.state.document.elements().single().id)
        }
        composeRule.onNodeWithTag("card-more").performClick()
        composeRule.onNodeWithText("Crear tipo con estas medidas").performScrollTo().performClick()
        composeRule.onNodeWithTag("part-type-edit").performScrollTo().performClick()
        composeRule.onNodeWithTag("part-type-field-0").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("part-type-field-0").performTextInput("1600")
        composeRule.onNodeWithTag("part-type-save").performScrollTo().performClick()
        composeRule.runOnIdle {
            val gate = viewModel.state.document.elements().single() as com.personal.laserplan.geometry.bim.BimGate
            assertEquals(1600.0, gate.heightMm, 0.0)
        }
    }

    @Test
    fun theTypeLibraryOpensFromTheHomeScreen() {
        composeRule.onNodeWithTag("go-home").performClick()
        composeRule.onNodeWithTag("home-library").performScrollTo().performClick()
        composeRule.onNodeWithText("Importar").assertExists()
        composeRule.onNodeWithText("Cerrar").performClick()
        composeRule.onNodeWithText("Importar").assertDoesNotExist()
    }

    @Test
    fun theHomeScreenCreatesAProjectAndComesBack() {
        composeRule.onNodeWithTag("go-home").performClick()
        composeRule.onNodeWithText("Nuevo objeto paramétrico").assertIsDisplayed()
        composeRule.onNodeWithText("Nuevo proyecto").performClick()
        composeRule.onNodeWithTag("home-project-name").performTextInput("Local")
        composeRule.onNodeWithText("Crear").performClick()
        composeRule.onNodeWithText("Local").assertIsDisplayed()

        composeRule.onNodeWithTag("go-home").performClick()
        composeRule.onNodeWithText("Continuar: Local").assertIsDisplayed()
    }

    @Test
    fun editorKeepsDefaultSoftInputModeFromKnownWorkingBaseline() {
        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED,
            composeRule.activity.window.attributes.softInputMode and
                WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
        )
    }

    @Test
    fun mainActivityShowsAllPrecisionControlsOnCompactPhoneWidth() {
        composeRule.onNodeWithText("Muro").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Deshacer").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Rehacer").assertIsDisplayed()
        composeRule.onNodeWithText("Snap").assertDoesNotExist()

        composeRule.onNodeWithText("Ayudas").performClick()
        listOf("Snap", "Orto", "Rejilla", "Polar", "Paso 15°", "Capturas").forEach {
            composeRule.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun precisionControlsExposeSelectionAndKeepOrthoAndPolarExclusive() {
        composeRule.onNodeWithText("Ayudas").performClick()
        composeRule.onNodeWithText("Snap").assertIsSelected().performClick().assertIsNotSelected()
        composeRule.onNodeWithText("Orto").performClick().assertIsSelected()
        composeRule.onNodeWithText("Polar").performClick().assertIsSelected()
        composeRule.onNodeWithText("Orto").assertIsNotSelected()

        composeRule.onNodeWithText("Paso 15°").performClick()
        composeRule.onNodeWithText("Paso 30°").assertIsDisplayed()
    }

    @Test
    fun wallCanBeCreatedByDraggingTheSecondEndpoint() {
        composeRule.onNodeWithText("Muro").performClick()
        val canvas = composeRule.onNodeWithTag("bim-plan-canvas")
        canvas.performTouchInput {
            down(center)
            up()
        }
        canvas.performTouchInput {
            down(center)
            moveTo(center + Offset(120f, 0f), delayMillis = 500)
            up()
        }
        composeRule.runOnIdle {
            val viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            assertEquals(1, viewModel.state.document.walls().size)
            assertFalse(composeRule.activity.isFinishing)
        }
    }

    @Test
    fun aWallCanBeTouchedInThe3DViewAndShowsItsProperties() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
        }
        composeRule.onNodeWithTag("toggle-3d").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bim-3d-view").performTouchInput {
            down(center)
            up()
        }
        composeRule.runOnIdle {
            assertEquals(viewModel.state.document.walls().single().id, viewModel.state.selectedWallId)
        }
        composeRule.onNodeWithText("▸ Tipo").assertDoesNotExist()
        composeRule.onNodeWithTag("wall-length-field").assertExists()
        composeRule.onNodeWithTag("card-more").performClick()
        composeRule.onNodeWithTag("wall-length-field").assertExists()
        composeRule.onNodeWithTag("view-cube").assertExists()
        composeRule.onNodeWithText("Isométrica").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Paralela").assertExists()
        composeRule.onNodeWithTag("toggle-3d").performClick()
        composeRule.onNodeWithTag("bim-plan-canvas").assertExists()
    }

    @Test
    fun the3DViewCanBeCroppedSavedAndReopened() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
        }
        composeRule.onNodeWithTag("toggle-3d").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bim-3d-crop").performClick()
        composeRule.onNodeWithTag("crop-all").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bim-3d-crop-box").assertExists()
        composeRule.onNodeWithTag("bim-3d-crop").performClick()
        composeRule.onNodeWithTag("crop-save").performScrollTo().performClick()
        composeRule.waitForIdle()
        val box = viewModel.state.crop3d.box
        composeRule.onNodeWithTag("toggle-3d").performClick()
        composeRule.runOnIdle {
            val view = viewModel.sheets.views.single { it.kind == BimViewKind.SPATIAL }
            assertEquals(box, view.spatial?.crop?.box)
            // Guardar no cambia lo que se estaba viendo.
            assertEquals(box, viewModel.state.crop3d.box)
            viewModel.setCropBox(null)
            viewModel.openSpatialView(view.id)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bim-3d-view").assertExists()
        composeRule.runOnIdle { assertEquals(box, viewModel.state.crop3d.box) }
        composeRule.onNodeWithTag("toggle-3d").performClick()
        // Al salir de una vista abierta vuelve lo que había antes de abrirla.
        composeRule.runOnIdle { assertEquals(null, viewModel.state.crop3d.box) }
    }

    @Test
    fun wallPropertiesRemainEditableAndApplyThroughTheBimDocument() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
            val wall = viewModel.state.document.walls().single()
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.selectWall(wall.id)
        }
        // Con el muro tocado solo quedan sus propiedades.
        composeRule.onNodeWithText("Muro").assertDoesNotExist()
        composeRule.onNodeWithText("Ayudas").assertDoesNotExist()
        composeRule.onNodeWithTag("wall-length-field").performTextClearance()
        composeRule.onNodeWithTag("wall-length-field").performTextInput("3200")
        composeRule.onNodeWithTag("wall-thickness-field").performTextClearance()
        composeRule.onNodeWithTag("wall-thickness-field").performTextInput("200")
        composeRule.onNodeWithTag("wall-height-field").performTextClearance()
        composeRule.onNodeWithTag("wall-height-field").performTextInput("2800")
        composeRule.onNodeWithText("Aplicar propiedades").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            val wall = viewModel.state.document.walls().single()
            assertEquals(3200.0, viewModel.state.document.wallLengthMm(wall.id), 0.01)
            assertEquals(200.0, wall.thicknessMm, 0.01)
            assertEquals(2800.0, wall.heightMm, 0.01)
            assertFalse(composeRule.activity.isFinishing)
        }
    }
    @Test
    fun wallPropertiesPreserveSourceDecimalsAndFormatDerivedLength() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(2000.123456, 0.0))
            val wall = viewModel.state.document.walls().single()
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.selectWall(wall.id)
            viewModel.updateSelectedWall(2000.123456, 150.123456, 2500.123456, "150.123456", "2500.123456")
        }
        composeRule.onNodeWithTag("wall-length-field").assertTextContains("2000.123")
        composeRule.onNodeWithTag("wall-thickness-field").assertTextContains("150.123456")
        composeRule.onNodeWithTag("wall-height-field").assertTextContains("2500.123456")
    }

    @Test
    fun selectedWallCanBeMovedAndDeletedAndAnotherProjectStartsEmpty() {
        lateinit var projects: BimProjectsViewModel
        composeRule.runOnIdle {
            projects = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java]
            val viewModel = projects.editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.selectWall(viewModel.state.document.walls().single().id)
        }
        composeRule.onNodeWithText("▸ Mover o borrar").performScrollTo().performClick()
        composeRule.onNodeWithTag("wall-move-↑").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(100.0, 100.0), projects.editor.state.document.nodes().map { it.position.yMm })
        }
        composeRule.onNodeWithText("Borrar muro").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(0, projects.editor.state.document.walls().size)
            projects.editor.undo()
            projects.create("Casa")
            assertEquals(0, projects.editor.state.document.walls().size)
            projects.open("principal")
            assertEquals(1, projects.editor.state.document.walls().size)
        }
    }

    @Test
    fun chainedWallsSquareTheCornerNearNinetyDegrees() {
        composeRule.runOnIdle {
            val viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            if (!viewModel.state.chainWalls) viewModel.toggleChainWalls()
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(4000.0, 0.0))
            assertEquals(BimEditorTool.WALL, viewModel.state.activeTool)
            viewModel.onCanvasTap(BimPoint2(4200.0, 3000.0))

            val xs = viewModel.state.document.nodes().map { it.position.xMm }.sorted()
            assertEquals(listOf(0.0, 4000.0, 4000.0), xs)
        }
    }

    @Test
    fun tappingTheDimensionChangesTheWallLength() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.selectWall(viewModel.state.document.walls().single().id)
        }
        composeRule.onNodeWithTag("dimension-length").performClick()
        // El teclado de la app sale solo: la primera cifra sustituye la medida actual.
        listOf("2", "5", "0", "0").forEach { composeRule.onNodeWithTag("keypad-$it").performClick() }
        composeRule.onNodeWithTag("keypad-accept").performClick()
        composeRule.runOnIdle {
            val wall = viewModel.state.document.walls().single()
            assertEquals(2500.0, viewModel.state.document.wallLengthMm(wall.id), 0.01)
        }
    }

    @Test
    fun theDimensionLabelsLeaveTheWallHandlesFree() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.selectWall(viewModel.state.document.walls().single().id)
        }
        val canvas = composeRule.onNodeWithTag("bim-plan-canvas").fetchSemanticsNode().boundsInRoot
        val handles = listOf(0.0, 1500.0, 3000.0).map { x ->
            val at = viewModel.state.viewport.modelToScreen(
                BimPoint2(x, 0.0), canvas.width.toDouble(), canvas.height.toDouble()
            )
            Offset(canvas.left + at.xPx.toFloat(), canvas.top + at.yPx.toFloat())
        }
        val reach = 12f * composeRule.activity.resources.displayMetrics.density
        listOf("dimension-length", "dimension-reference", "dimension-moving-end").forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.inflate(reach)
            handles.forEach { assertFalse("$tag tapa un tirador", bounds.contains(it)) }
        }
    }

    @Test
    fun theDimensionToolChainsDimensionsBetweenWallCorners() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
            viewModel.setTool(BimEditorTool.DIMENSION)
            viewModel.setCotaByPoints(true)
            viewModel.setCotaReference(BimDimensionReference.AXIS)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
            // Falta colocar la línea: hasta el tercer toque no hay cota.
            assertEquals(0, viewModel.state.document.draftingItems().size)
            viewModel.onCanvasTap(BimPoint2(1500.0, 800.0))
            val line = viewModel.state.document.draftingItems().single() as BimDimensionLine
            assertEquals(800.0, line.offsetMm, 0.01)
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.selectDimension(line.id)
        }
        composeRule.onNodeWithTag("dimension-value").assertIsDisplayed()
    }

    @Test
    fun anElementDimensionIsPlacedWhereTheFingerIsReleased() {
        lateinit var viewModel: BimEditorViewModel
        fun lines() = viewModel.state.document.draftingItems().filterIsInstance<BimDimensionLine>()
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
            viewModel.setTool(BimEditorTool.DIMENSION)
            // Elemento es lo predeterminado y no hace falta acertar dentro del muro.
            viewModel.onCanvasTap(BimPoint2(1500.0, 200.0))
            assertEquals(0, lines().size)
            assertEquals(1, viewModel.state.cotaElement.size)
            viewModel.onCanvasTap(BimPoint2(1500.0, 900.0))
            assertEquals(900.0, Math.abs(lines().single().offsetMm), 150.0)
            // Tocarlo otra vez no repite la cota.
            viewModel.onCanvasTap(BimPoint2(1500.0, 0.0))
            assertEquals(1, lines().size)
            assertEquals(0, viewModel.state.cotaElement.size)
        }
    }

    @Test
    fun pointsCanBeDimensionedOnAWallAlreadyDimensionedAndEndWithListo() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
            viewModel.setTool(BimEditorTool.DIMENSION)
            viewModel.onCanvasTap(BimPoint2(1500.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(1500.0, 900.0))
            viewModel.setCotaByPoints(true)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(0.0, 2000.0))
        }
        composeRule.onNodeWithTag("cota-done").performClick()
        composeRule.runOnIdle {
            assertEquals(2, viewModel.state.document.draftingItems().size)
            assertEquals(null, viewModel.state.cotaStart)
        }
    }

    @Test
    fun aDoorTagIsPlacedWhereTheFingerIsReleasedAndCanHaveALeader() {
        lateinit var viewModel: BimEditorViewModel
        fun tags() = viewModel.state.document.draftingItems().filterIsInstance<BimTag>()
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
            viewModel.setOpeningType(BimOpeningType.DOOR)
            viewModel.setTool(BimEditorTool.OPENING)
            viewModel.onCanvasTap(BimPoint2(1500.0, 0.0))
            viewModel.setTool(BimEditorTool.TAG)
            viewModel.onCanvasTap(BimPoint2(1500.0, 0.0))
            assertEquals(0, tags().size)
            viewModel.onCanvasTap(BimPoint2(1500.0, 900.0))
            val door = viewModel.state.document.openings().single()
            val tag = tags().single()
            assertEquals(door.id.value, tag.targetId)
            assertEquals(900.0, BimTags.position(viewModel.state.document, tag)!!.yMm, 1.0)
            // Tocar la etiqueta puesta la coge para darle línea y código.
            viewModel.onCanvasTap(BimPoint2(BimTags.position(viewModel.state.document, tag)!!.xMm, 900.0))
            viewModel.setTagLeader(true)
            viewModel.setTagCode("PT1")
        }
        composeRule.onNodeWithTag("tag-done").performClick()
        composeRule.runOnIdle {
            assertEquals("PT1", tags().single().code)
            assertEquals(true, tags().single().leader)
            viewModel.tagAll()
            assertEquals(1, tags().size)
            // Con Seleccionar se toca la etiqueta, se borra y se vuelve a Seleccionar.
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.onCanvasTap(BimTags.position(viewModel.state.document, tags().single())!!)
            assertEquals(BimEditorTool.TAG, viewModel.state.activeTool)
            viewModel.deleteTag()
            assertEquals(0, tags().size)
            assertEquals(BimEditorTool.SELECT, viewModel.state.activeTool)
        }
    }

    @Test
    fun aPrintViewCanBeAddedFromThePlan() {
        composeRule.onNodeWithText("Planos").performScrollTo().performClick()
        composeRule.onNodeWithText("Plano").performScrollTo().performClick()
        composeRule.onNodeWithText("+ Vista").performClick()
        composeRule.onNodeWithTag("print-view-name").assertTextContains("Vista 1")
        composeRule.onNodeWithText("Cotas").assertIsDisplayed()
        composeRule.onNodeWithText("Zona").performClick()
        composeRule.onNodeWithText("+5°").performClick()
        composeRule.onNodeWithTag("print-view-angle").assertTextContains("5")
    }

    @Test
    fun aPrintAreaDrawnOnThePlanIsNamedAndOpensInPrint() {
        composeRule.onNodeWithText("Planos").performScrollTo().performClick()
        composeRule.onNodeWithText("Área").performClick()
        composeRule.onNodeWithTag("bim-plan-canvas").performTouchInput {
            down(Offset(width * 0.2f, height * 0.1f))
            moveTo(Offset(width * 0.7f, height * 0.4f), delayMillis = 300)
            up()
        }
        composeRule.onNodeWithTag("print-area-name").assertTextContains("Área 1")
        composeRule.onNodeWithText("Ver impresión").performClick()
        composeRule.onNodeWithTag("print-view-name").assertTextContains("Área 1")
    }

    @Test
    fun aSheetTakesAViewAndItsScaleCanBeChanged() {
        composeRule.onNodeWithText("Planos").performScrollTo().performClick()
        composeRule.onNodeWithText("Láminas").performScrollTo().performClick()
        composeRule.onNodeWithText("+ Lámina").performClick()
        composeRule.onNodeWithText("+ Vista").performClick()
        composeRule.onNodeWithText("Planta: Nivel 0").performClick()
        fun editor() = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
        composeRule.waitUntil(5_000) { editor().sheets.views.size == 1 }
        composeRule.onNodeWithText("1:50").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(50, editor().sheets.views.single().scale)
            assertEquals(1, editor().sheets.sheets.single().placements.size)
        }
        // La vista se abre sobre la planta, admite una nota propia y vuelve a su lámina.
        composeRule.onNodeWithText("Abrir").performScrollTo().performClick()
        composeRule.onNodeWithTag("view-bar").assertIsDisplayed()
        composeRule.onNodeWithTag("bim-plan-canvas").assertIsDisplayed()
        composeRule.runOnIdle {
            val vm = editor()
            vm.setTool(BimEditorTool.TEXT)
            vm.onCanvasTap(BimPoint2(0.0, 0.0), 50.0, 100.0)
            vm.saveText("Patio")
        }
        composeRule.runOnIdle {
            val note = editor().state.document.draftingItems().single() as BimDraftingText
            assertEquals(setOf(note.id.value), editor().sheets.views.single().draftingIds)
            assertEquals(50, editor().sheets.textScales[note.id.value])
            // En la vista se ve; en el modelo no.
            assertEquals(emptySet<String>(), editor().state.ownedDrafting)
            editor().changeView { it.copy(detail = BimViewDetail.HIGH) }
        }
        // ↶ deshace lo hecho en la vista: primero el detalle y después la nota.
        composeRule.onNodeWithText("↶").performClick()
        composeRule.runOnIdle {
            assertEquals("LOW", editor().sheets.views.single().detail.name)
            assertEquals(1, editor().state.document.draftingItems().size)
        }
        composeRule.onNodeWithText("↶").performClick()
        composeRule.runOnIdle {
            assertEquals(0, editor().state.document.draftingItems().size)
            assertEquals(emptySet<String>(), editor().sheets.views.single().draftingIds)
        }
        composeRule.onNodeWithText("↶").assertIsNotEnabled()
        composeRule.onNodeWithText("↷").performClick()
        composeRule.runOnIdle { assertEquals(1, editor().state.document.draftingItems().size) }
        composeRule.onNodeWithText("Lámina").performClick()
        composeRule.runOnIdle {
            assertEquals(null, editor().state.openView)
            assertEquals(1, editor().state.ownedDrafting.size)
        }
        composeRule.onNodeWithText("+ Lámina").assertIsDisplayed()
        // La lámina también se deshace.
        composeRule.onNodeWithText("↶").assertIsNotEnabled()
        composeRule.onNodeWithText("A2").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals("A2", editor().sheets.sheets.single().paper.name) }
        composeRule.onNodeWithText("↶").performClick()
        composeRule.runOnIdle { assertEquals("A3", editor().sheets.sheets.single().paper.name) }
    }

    @Test
    fun aSharedViewIsCopiedWhenItChangesAndItsFrameGrowsFromThePlan() {
        fun editor() = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
        composeRule.runOnIdle {
            val vm = editor()
            val view = BimDrawingView(
                "v", "Cocina", BimViewKind.ARCHITECTURE, vm.state.activeLevelId.value, 100,
                BimPrintZone(0.0, 0.0, 4000.0, 3000.0)
            )
            vm.updateSheets(
                BimSheetSet().withNewSheet("s").placed("s", view, 20.0, 20.0).placed("s", view, 150.0, 20.0)
            )
            vm.openView("v", "s", 1)
        }
        composeRule.onNodeWithTag("view-frame").assertIsDisplayed()
        composeRule.runOnIdle {
            val vm = editor()
            // Fuera del recuadro no se trabaja.
            vm.setTool(BimEditorTool.WALL)
            vm.onCanvasTap(BimPoint2(9000.0, 9000.0), 50.0, 100.0)
            assertEquals(null, vm.state.pendingWallStart)
            vm.setTool(BimEditorTool.SELECT)
            // Tocar el borde enseña los tiradores y arrastrar una esquina lo agranda.
            vm.onCanvasTap(BimPoint2(4000.0, 1500.0), 200.0, 100.0)
            assertEquals(true, vm.state.openView?.handles)
            vm.dragViewHandle(2, BimPoint2(5000.0, 3500.0))
            vm.dropViewHandle()
        }
        // Está en dos sitios: se pregunta antes de cambiarla.
        composeRule.onNodeWithText("Duplicar para esta lámina").performClick()
        composeRule.runOnIdle {
            val sheets = editor().sheets
            assertEquals(2, sheets.views.size)
            assertEquals(4000.0, sheets.view("v")!!.zone!!.maxXmm, 0.001)
            val copy = sheets.view(sheets.sheet("s")!!.placements[1].viewId)!!
            assertEquals(5000.0, copy.zone!!.maxXmm, 0.001)
            assertEquals(3500.0, copy.zone!!.maxYmm, 0.001)
        }
        composeRule.onNodeWithText("↶").performClick()
        composeRule.runOnIdle {
            assertEquals(1, editor().sheets.views.size)
            assertEquals("v", editor().state.openView?.viewId)
        }
        composeRule.onNodeWithText("Cerrar").performClick()
        composeRule.runOnIdle { assertEquals(null, editor().state.openView) }
    }

    @Test
    fun aViewIsCreatedAndOpenedFromTheList() {
        fun editor() = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
        composeRule.onNodeWithTag("level-current").performClick()
        composeRule.onNodeWithText("Nueva vista").performScrollTo().performClick()
        composeRule.onNodeWithText("Planta: Nivel 0").performClick()
        composeRule.onNodeWithTag("view-bar").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(1, editor().sheets.views.size) }
        composeRule.onNodeWithText("Cerrar").performClick()
        composeRule.runOnIdle { assertEquals(null, editor().state.openView) }
    }

    @Test
    fun everyViewIsReachedFromTheTopBarAlsoWithAViewOpen() {
        fun editor() = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
        composeRule.onNodeWithTag("level-current").performClick()
        composeRule.onNodeWithText("Estructura Nivel 0").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals("auto-structure-level-0", editor().state.openView?.viewId) }
        composeRule.onNodeWithTag("view-current").performClick()
        composeRule.onNodeWithText("Alzados").performScrollTo().assertExists()
        composeRule.onNodeWithContentDescription("Acciones de Cimentación").performScrollTo().performClick()
        composeRule.onNodeWithText("A lámina").performScrollTo().assertExists()
        composeRule.onNodeWithTag("menu-foundation").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(null, editor().state.openView) }
    }

    @Test
    fun theSamePlanChangesItsCutAndItsDetailWithoutOpeningViews() {
        fun editor() = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
        composeRule.onNodeWithTag("level-current").performClick()
        composeRule.onNodeWithTag("menu-foundation").performScrollTo().performClick()
        composeRule.onNodeWithText("Rango").assertIsDisplayed()
        composeRule.onNodeWithTag("plan-detail").performClick()
        composeRule.onNodeWithText("Bajo").performClick()
        composeRule.onNodeWithText("Detalle: Bajo ▾").assertIsDisplayed()
        composeRule.onNodeWithTag("level-current").performClick()
        composeRule.onNodeWithTag("menu-roofs").performScrollTo().performClick()
        composeRule.onNodeWithText("Rango").assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(null, editor().state.openView)
            assertEquals(0, editor().sheets.views.size)
        }
    }

    @Test
    fun anElevationOpensOnTheMainScreenWithItsTitleAndUndo() {
        fun editor() = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
        composeRule.onNodeWithTag("level-current").performClick()
        composeRule.onNodeWithText("Alzado frontal").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals("auto-elevation-0", editor().vertical?.viewId)
            assertEquals(1, editor().sheets.views.size)
        }
        composeRule.onNodeWithTag("vertical-canvas").assertIsDisplayed()
        composeRule.onNodeWithText("Vista: Alzado frontal ▾").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Deshacer").assertExists()
        composeRule.onNodeWithTag("vertical-window").performClick()
        composeRule.runOnIdle { assertEquals(BimEditorTool.OPENING, editor().state.activeTool) }
        composeRule.onNodeWithTag("vertical-done").performClick()
        composeRule.onNodeWithTag("vertical-levels").assertIsDisplayed()
        composeRule.onNodeWithTag("view-current").performClick()
        composeRule.onNodeWithTag("menu-roofs").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(null, editor().vertical) }
    }

    // Compose no llega a quedar en reposo con el cuadro de niveles abierto en Robolectric.
    // Pendiente de hallar la causa (ver docs/PROJECT_STATUS.md); se comprueba en el móvil.
    @Ignore("El cuadro de niveles no queda en reposo en las pruebas")
    @Test
    fun theLevelDialogOpensAndClosesFromThePlan() {
        composeRule.onNodeWithText("Replanteo").performScrollTo().performClick()
        composeRule.onNodeWithText("Niveles").performScrollTo().performClick()
        composeRule.onNodeWithText("Cancelar").performClick()
        composeRule.onNodeWithTag("level-elevation").assertDoesNotExist()
    }

    /** Espera un cálculo en segundo plano, entregando en el hilo principal lo que vaya llegando. */
    private fun awaitState(condition: () -> Boolean) {
        repeat(500) {
            composeRule.waitForIdle()
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(10)
        }
        assertTrue("El cálculo en segundo plano no terminó", condition())
    }

    @Test
    fun theFoundationPlanLeavesOutTheWallsThatStandAboveIt() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
        }
        composeRule.onNodeWithTag("level-current").performClick()
        composeRule.onNodeWithTag("menu-foundation").performScrollTo().performClick()
        val wall = { viewModel.state.document.walls().single().id.value }
        awaitState { wall() in viewModel.state.rangeHidden }
        composeRule.onNodeWithTag("level-current").performClick()
        composeRule.onNode(hasText("Nivel 0 · ", substring = true)).performScrollTo().performClick()
        awaitState { viewModel.state.rangeHidden.isEmpty() }
    }

    @Test
    fun aTextIsWrittenOnThePlanAndTheTitleBlockIsFilled() {
        composeRule.onNodeWithText("Planos").performScrollTo().performClick()
        composeRule.onNodeWithText("Texto").performClick()
        composeRule.onNodeWithTag("bim-plan-canvas").performTouchInput {
            down(Offset(width * 0.3f, height * 0.2f))
            up()
        }
        composeRule.onNodeWithTag("text-field").performTextInput("Patio")
        composeRule.onNodeWithText("Guardar texto").performClick()
        composeRule.runOnIdle {
            val viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            val item = viewModel.state.document.draftingItems().single() as BimDraftingText
            assertEquals("Patio", item.text)
        }
        composeRule.onNodeWithText("Terminar").performClick()
        composeRule.onNodeWithText("Planos").performScrollTo().performClick()
        composeRule.onNodeWithText("Plano").performScrollTo().performClick()
        composeRule.onNodeWithText("Cajetín").performClick()
        composeRule.onNodeWithTag("title-project").performTextInput("Casa")
        composeRule.runOnIdle {
            val viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            assertEquals("Casa", viewModel.state.titleBlock.project)
        }
    }

    @Test
    fun mainActivityOpensNativeBimEditorAndSelectionNeedsNoToolbarAction() {
        composeRule.onNodeWithText("Muro").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Más opciones").performClick()
        composeRule.onNodeWithText("Guardar").assertIsDisplayed().performClick()

        composeRule.onNodeWithText("Muro").performClick()
        composeRule.onNodeWithText("Cancelar").assertIsDisplayed()
        composeRule.runOnIdle {
            val viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            assertEquals(BimEditorTool.WALL, viewModel.state.activeTool)
        }
    }

    @Test
    fun theCompactCardShowsTheMainMeasuresAndAppliesThem() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
            // Como al primer toque: seleccionado y sin abrir la ficha completa.
            viewModel.onCanvasTap(BimPoint2(1000.0, 0.0))
        }
        composeRule.onNodeWithTag("card-more").assertIsDisplayed()
        composeRule.onNodeWithText("Aplicar propiedades").assertDoesNotExist()
        composeRule.onNodeWithTag("wall-height-field").performTextClearance()
        composeRule.onNodeWithTag("wall-height-field").performTextInput("2800")
        composeRule.onNodeWithTag("card-apply").performClick()
        composeRule.runOnIdle {
            assertEquals(2800.0, viewModel.state.document.walls().single().heightMm, 0.01)
        }
        composeRule.onNodeWithTag("card-more").performClick()
        composeRule.onNodeWithText("▸ Encuentros").assertExists()
    }

    @Test
    fun theLevelIsChangedFromTheProjectBlockOfTheTopBar() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.addLevel(copyWalls = false)
            viewModel.goToLevel(viewModel.state.document.levels().minBy { it.elevationMm }.id)
        }
        fun choose(level: BimLevel) {
            composeRule.onNodeWithTag("level-current").performClick()
            composeRule.onNode(hasText(level.name + " · ", substring = true)).performScrollTo().performClick()
            composeRule.runOnIdle { assertEquals(level.id, viewModel.state.activeLevelId) }
        }
        choose(viewModel.state.document.levels().maxBy { it.elevationMm })
        choose(viewModel.state.document.levels().minBy { it.elevationMm })
    }

    @Test
    fun restoringFromTheTrashDoesNotOpenTheProject() {
        lateinit var projects: BimProjectsViewModel
        composeRule.runOnIdle {
            projects = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java]
            projects.create("Borrable")
            projects.deleteCurrent()
        }
        composeRule.onNodeWithTag("go-home").performClick()
        composeRule.onNodeWithText("Restaurar").assertDoesNotExist()
        composeRule.onNodeWithTag("home-trash").performScrollTo().performClick()
        composeRule.onNodeWithText("Restaurar").performScrollTo().performClick()
        composeRule.onNodeWithText("Borrable").assertExists()
        composeRule.onNodeWithTag("home-trash").assertDoesNotExist()
        composeRule.runOnIdle {
            assertEquals("principal", projects.current.id)
            assertEquals(listOf<String>(), projects.deleted().map { it.name })
        }
    }

    @Test
    fun theCompactCardDeletesAndCloses() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.onCanvasTap(BimPoint2(1000.0, 0.0))
        }
        // La ficha ocupa el sitio de las herramientas y lleva sus acciones arriba.
        composeRule.onNodeWithText("Recinto").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Cerrar").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Recinto").assertIsDisplayed()
        composeRule.runOnIdle { viewModel.onCanvasTap(BimPoint2(1000.0, 0.0)) }
        composeRule.onNodeWithContentDescription("Borrar").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(0, viewModel.state.document.walls().size) }
    }

    @Test
    fun theBottomPanelStepsAsideWhileTheFingerDraws() {
        composeRule.onNodeWithText("Muro").performClick()
        composeRule.onNodeWithTag("bim-active-tool").assertTextContains("Muro")
        val canvas = composeRule.onNodeWithTag("bim-plan-canvas")
        canvas.performTouchInput { down(center) }
        composeRule.onNodeWithTag("bim-bottom-bar-hidden").assertExists()
        canvas.performTouchInput { up() }
        composeRule.onNodeWithTag("bim-bottom-bar").assertExists()
    }

    @Test
    fun theLastPlanToolIsReachedBySliding() {
        composeRule.onNodeWithText("Planos").performScrollTo().performClick()
        composeRule.onNodeWithText("Cuadros").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Superficies útiles").assertIsDisplayed()
    }

    @Test
    fun theToolBarGroupsToolsByWhatIsBeingBuilt() {
        listOf("Muro", "Puerta", "Ventana", "Paso", "Recinto").forEach {
            composeRule.onNodeWithText(it).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Forjados").performScrollTo().performClick()
        listOf("Forjado", "Cubierta", "Escalera", "Hueco").forEach {
            composeRule.onNodeWithText(it).assertIsDisplayed()
        }
        composeRule.onNodeWithContentDescription("Más opciones").performClick()
        composeRule.onNodeWithText("Revisar obra").assertIsDisplayed()
    }

    @Test
    fun theCardOfAColumnOffersCopyingAndChoosingSeveral() {
        composeRule.runOnIdle {
            val viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.COLUMN)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.selectElement(viewModel.state.document.elements().single().id)
        }
        composeRule.onNodeWithTag("card-copy").assertIsDisplayed()
        composeRule.onNodeWithTag("card-group").performClick()
        composeRule.onNodeWithTag("group-count").assertTextContains("1 elegido", substring = true)
        composeRule.onNodeWithTag("group-end").performClick()
        composeRule.onNodeWithTag("group-count").assertDoesNotExist()
    }

    @Test
    fun the3dViewOffersDoorsAndWindowsAndLeavesTheToolWithDone() {
        composeRule.onNodeWithTag("toggle-3d").performClick()
        composeRule.onNodeWithTag("bim-3d-window").performScrollTo().performClick()
        composeRule.onNodeWithTag("bim-3d-aim").assertExists()
        composeRule.onNodeWithTag("bim-3d-done").performScrollTo().performClick()
        composeRule.onNodeWithTag("bim-3d-aim").assertDoesNotExist()
    }

    @Test
    fun aWallOpensCompactOnTheFirstTapAndFullOnTheSecond() {
        composeRule.runOnIdle {
            val viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.selectWall(null)
            val revision = viewModel.state.document.revision
            viewModel.onCanvasTap(BimPoint2(1000.0, 0.0))
            assertFalse(viewModel.state.propertiesOpen)
            viewModel.onCanvasTap(BimPoint2(1000.0, 0.0))
            assertEquals(true, viewModel.state.propertiesOpen)
            assertEquals(revision, viewModel.state.document.revision)
        }
    }

    @Test
    fun aHiddenWallCannotBeTouchedAndComesBackWithShowAll() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
            viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
            viewModel.setTool(BimEditorTool.SELECT)
            viewModel.onCanvasTap(BimPoint2(1000.0, 0.0))
        }
        composeRule.onNodeWithTag("card-hide").performClick()
        composeRule.onNodeWithText("Este elemento").performClick()
        composeRule.runOnIdle {
            viewModel.onCanvasTap(BimPoint2(1000.0, 0.0))
            assertEquals(null, viewModel.state.selectedWallId)
            // Sigue en el modelo: solo deja de verse.
            assertEquals(1, viewModel.state.document.walls().size)
        }
        composeRule.onNodeWithTag("hidden-eye").performClick()
        composeRule.onNodeWithText("Mostrar todo").performClick()
        composeRule.runOnIdle {
            viewModel.onCanvasTap(BimPoint2(1000.0, 0.0))
            assertEquals(viewModel.state.document.walls().single().id, viewModel.state.selectedWallId)
        }
    }

    @Test
    fun theObjectEditorAddsAPartAndSavesItsOwnObject() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.OBJECT)
        }
        composeRule.onNodeWithTag("object-category-FURNITURE").performClick()
        composeRule.onNodeWithTag("object-cat:silla").performScrollTo().performClick()
        composeRule.onNodeWithTag("object-edit").performScrollTo().performClick()
        composeRule.onNodeWithTag("object-preview").assertIsDisplayed()
        composeRule.onNodeWithTag("object-add-cylinder").performScrollTo().performClick()
        composeRule.onNodeWithTag("object-save").performClick()
        composeRule.runOnIdle {
            val own = viewModel.state.document.objectDefinitions().single()
            assertEquals(7, own.parts.size)
            assertEquals(own.id, viewModel.state.objectId)
        }
    }

    @Test
    fun anOutlinedHollowWithAFormulaCanBeMadeByTouch() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
            viewModel.setTool(BimEditorTool.OBJECT)
        }
        composeRule.onNodeWithTag("object-category-FURNITURE").performClick()
        composeRule.onNodeWithTag("object-cat:silla").performScrollTo().performClick()
        composeRule.onNodeWithTag("object-edit").performScrollTo().performClick()
        composeRule.onNodeWithTag("object-add-box").performScrollTo().performClick()
        composeRule.onNodeWithTag("object-shape-PROFILE").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag("object-profile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("object-point-smooth").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag("object-void").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag("object-a-0-fx").performScrollTo().performClick()
        composeRule.onNodeWithTag("object-formula").performScrollTo().performTextReplacement("ancho / 4")
        composeRule.onNodeWithTag("object-formula-accept").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag("object-save").performClick()
        composeRule.runOnIdle {
            val part = viewModel.state.document.objectDefinitions().single().parts.last()
            assertEquals("ancho / 4", part.x.aFormula)
            assertEquals(true, part.void)
            assertEquals(true, part.profile.first().smooth)
        }
    }

    @Test
    fun anObjectCanBeChosenFromTheThreeDimensionalView() {
        lateinit var viewModel: BimEditorViewModel
        composeRule.runOnIdle {
            viewModel = ViewModelProvider(composeRule.activity)[BimProjectsViewModel::class.java].editor
        }
        composeRule.onNodeWithTag("toggle-3d").performClick()
        composeRule.onNodeWithTag("bim-3d-object").performScrollTo().performClick()
        composeRule.onNodeWithTag("object-category-FURNITURE").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(BimEditorTool.OBJECT, viewModel.state.activeTool) }
        composeRule.onNodeWithTag("bim-3d-done").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(BimEditorTool.SELECT, viewModel.state.activeTool) }
    }
}


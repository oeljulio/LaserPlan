package com.personal.laserplan.editor.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.testing.LegacyEditorTestActivity
import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * Regresiones de la corrección F5.1 del layout de la barra inferior y de la
 * interacción accesible de categorías, rejilla y menú contextual.
 *
 * La regresión original (commit 263cd9a) combinaba `heightIn(min = 52.dp)` en
 * la ranura inferior con `Modifier.fillMaxSize()` en su contenido. En un
 * `Column`, ese hijo no ponderado se medía contra la altura máxima disponible:
 * ocupaba todo el espacio restante, colapsaba el Canvas a altura 0 y centraba
 * los chips de 48 dp a media altura. El menú contextual (hijo del Box del
 * Canvas) quedaba con altura 0 y la rejilla no podía dibujarse.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class EditorF51RegressionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<LegacyEditorTestActivity>()

    private fun categoryDescription(labelRes: Int): String {
        val label = composeRule.activity.getString(labelRes)
        return composeRule.activity.getString(
            R.string.category_content_description,
            label
        )
    }

    private fun bounds(description: String): DpRect =
        composeRule.onNodeWithContentDescription(description)
            .getUnclippedBoundsInRoot()

    private fun widthDp(rect: DpRect): Float = (rect.right - rect.left).value
    private fun heightDp(rect: DpRect): Float = (rect.bottom - rect.top).value

    private fun canvasBounds(): DpRect =
        composeRule.onNode(
            hasContentDescription("Lienzo del plano", substring = true)
        ).getUnclippedBoundsInRoot()

    private fun assertCanvasUsable(root: DpRect) {
        val canvas = canvasBounds()
        assertTrue(
            "El Canvas debe conservar altura útil; altura=${heightDp(canvas)}",
            heightDp(canvas) > heightDp(root) * 0.5f
        )
        assertTrue(
            "El Canvas debe empezar por debajo de la barra superior",
            canvas.top.value >= root.top.value
        )
    }

    private fun enterEditor() {
        val viewModel = ViewModelProvider(composeRule.activity)[EditorViewModel::class.java]
        composeRule.runOnIdle {
            viewModel.onIntent(EditorIntent.RequestCreateProject("Prueba UI"))
        }
        composeRule.waitForState(message = "No se abrió el editor de prueba") {
            val state = viewModel.state.value
            !state.isHomeVisible && !state.isLoadingProject
        }
    }

    @Test
    fun cincoCategoriasEquidistantesYAncladasAlFondoConCanvasUtil() {
        enterEditor()
        composeRule.waitForIdle()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        val rootHeight = heightDp(root)
        val categoryResources = listOf(
            R.string.category_edit,
            R.string.category_build,
            R.string.category_measure,
            R.string.category_drawing,
            R.string.category_listings
        )

        val rects = categoryResources.map { res ->
            val description = categoryDescription(res)
            composeRule.onNodeWithContentDescription(description).assertIsDisplayed()
            bounds(description)
        }

        // Orden horizontal obligatorio: Editar · Construir · Medir · Dibujar · Listados.
        for (index in 1 until rects.size) {
            assertTrue(
                "Categoría $index debe estar a la derecha de la anterior",
                rects[index].left.value > rects[index - 1].left.value
            )
        }

        // Reparto uniforme: mismo ancho y misma banda vertical.
        val reference = rects.first()
        val referenceWidth = widthDp(reference)
        for (rect in rects) {
            assertTrue(
                "Anchos de categoría deben ser iguales: $referenceWidth vs ${widthDp(rect)}",
                abs(widthDp(rect) - referenceWidth) < 2f
            )
            assertTrue(
                "Categorías deben alinearse en la misma banda vertical",
                abs(rect.top.value - reference.top.value) < 2f &&
                    abs(rect.bottom.value - reference.bottom.value) < 2f
            )
        }

        // La barra debe quedar anclada al fondo del área segura, no centrada.
        val barTop = rects.minOf { it.top.value }
        val barBottom = rects.maxOf { it.bottom.value }
        assertTrue(
            "Barra inferior debe estar en la zona inferior (barTop=$barTop, rootHeight=$rootHeight)",
            barTop > root.top.value + rootHeight * 0.70f
        )
        assertTrue(
            "Barra inferior debe terminar cerca del límite inferior del área segura " +
                "(barBottom=$barBottom, rootBottom=${root.bottom.value})",
            root.bottom.value - barBottom < 100f
        )

        assertCanvasUsable(root)
        val canvas = canvasBounds()
        assertTrue(
            "El Canvas debe terminar antes de la barra inferior",
            canvas.bottom.value <= barTop + 2f
        )
    }

    @Test
    fun cadaCategoriaAbreSuMenuContextualConHerramientasVisibles() {
        enterEditor()
        composeRule.waitForIdle()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        val expectations = listOf(
            R.string.category_edit to R.string.nav_tool_edit_selection_label,
            R.string.category_build to R.string.nav_tool_build_wall_label,
            R.string.category_measure to R.string.nav_tool_measure_distance_label,
            R.string.category_drawing to R.string.nav_tool_draw_shapes_label,
            R.string.category_listings to R.string.nav_tool_listings_rooms_label
        )
        var lastCategoryDescription = ""
        var lastToolLabel = ""

        for ((categoryRes, toolRes) in expectations) {
            val description = categoryDescription(categoryRes)
            composeRule.onNodeWithContentDescription(description).performClick()
            composeRule.waitForIdle()

            val toolLabel = composeRule.activity.getString(toolRes)
            val toolNode = composeRule.onNode(
                hasContentDescription(toolLabel, substring = true)
            )
            toolNode.assertExists()
            val toolBounds = toolNode.getUnclippedBoundsInRoot()
            assertTrue(
                "Herramienta '$toolLabel' debe tener altura visible",
                heightDp(toolBounds) > 1f
            )
            assertTrue(
                "Herramienta '$toolLabel' debe estar dentro del área útil",
                toolBounds.top.value >= root.top.value - 1f &&
                    toolBounds.bottom.value <= root.bottom.value + 1f
            )
            assertCanvasUsable(root)

            lastCategoryDescription = description
            lastToolLabel = toolLabel
        }

        // Toggle: tocar de nuevo la misma categoría cierra el menú contextual.
        composeRule.onNodeWithContentDescription(lastCategoryDescription).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(
            hasContentDescription(lastToolLabel, substring = true)
        ).assertCountEquals(0)
    }

    @Test
    fun rejillaAlternaEstadoVisualYElCanvasSigueDisponible() {
        enterEditor()
        composeRule.waitForIdle()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()

        val gridOn = composeRule.onNodeWithContentDescription("Ocultar rejilla")
        gridOn.assertIsDisplayed()
        gridOn.assertIsSelected()
        gridOn.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        gridOn.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                composeRule.activity.getString(R.string.editor_grid_state_on)
            )
        )
        composeRule.onNodeWithText("▦", useUnmergedTree = true).assertExists()
        assertCanvasUsable(root)

        gridOn.performClick()
        composeRule.waitForIdle()
        val gridOff = composeRule.onNodeWithContentDescription("Mostrar rejilla")
        gridOff.assertIsDisplayed()
        gridOff.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                composeRule.activity.getString(R.string.editor_grid_state_off)
            )
        )
        gridOff.assert(
            SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected)
        )
        composeRule.onNodeWithText("▢", useUnmergedTree = true).assertExists()
        assertCanvasUsable(root)

        gridOff.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Ocultar rejilla")
            .assertIsSelected()
        composeRule.onNodeWithText("▦", useUnmergedTree = true).assertExists()
        assertCanvasUsable(root)
    }

    @Test
    fun interaccionAccesibleConservadaAlActivarHerramientaDeLienzo() {
        enterEditor()
        composeRule.waitForIdle()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        val buildDescription = categoryDescription(R.string.category_build)

        val buildTab = composeRule.onNodeWithContentDescription(buildDescription)
        buildTab.assertIsDisplayed()
        buildTab.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        buildTab.performClick()
        composeRule.waitForIdle()

        val wallsLabel = composeRule.activity.getString(R.string.nav_tool_build_wall_label)
        composeRule.onNode(
            hasContentDescription(wallsLabel, substring = true)
        ).performClick()
        composeRule.waitForIdle()

        val linearLabel = composeRule.activity.getString(
            R.string.nav_modality_build_wall_linear_label
        )
        composeRule.onNode(
            hasContentDescription(linearLabel, substring = true)
        ).performClick()
        composeRule.waitForIdle()

        // HUD activo visible, barra inferior oculta y Canvas con altura útil.
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.action_exit),
            useUnmergedTree = true
        ).assertExists()
        assertCanvasUsable(root)
        composeRule.onAllNodes(
            hasContentDescription("Categoría ", substring = true),
            useUnmergedTree = true
        ).assertCountEquals(0)

        // Salir restaura la barra inferior y su interacción.
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.action_exit),
            useUnmergedTree = true
        ).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(buildDescription)
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasContentDescription(wallsLabel, substring = true)
        ).assertExists()
        assertCanvasUsable(root)
    }

    @Test
    @Config(fontScale = 1.5f)
    fun barraInferiorSigueAncladaYOperativaConFuenteEscalada() {
        enterEditor()
        composeRule.waitForIdle()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        val editDescription = categoryDescription(R.string.category_edit)
        val editBounds = bounds(editDescription)
        assertTrue(
            "Con fontScale 1.5 la barra debe seguir anclada abajo",
            editBounds.top.value > root.top.value + heightDp(root) * 0.65f
        )

        composeRule.onNodeWithContentDescription(editDescription).performClick()
        composeRule.waitForIdle()
        val selectLabel = composeRule.activity.getString(R.string.nav_tool_edit_selection_label)
        composeRule.onNode(
            hasContentDescription(selectLabel, substring = true)
        ).assertExists()
        assertCanvasUsable(root)
    }
}

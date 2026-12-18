package com.personal.laserplan.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.R
import com.personal.laserplan.editor.ToolCategory

/**
 * Barra inferior fija con las cinco categorías en el orden funcional
 * obligatorio: Editar, Construir, Medir, Dibujar y Listados.
 *
 * Cada destino ocupa un ancho igual, tiene objetivo táctil mínimo de 48 dp y
 * etiqueta/símbolo visibles. Es un componente sin estado de negocio: renderiza
 * la categoría seleccionada (que puede permanecer activa con el menú cerrado,
 * p. ej. al abrir un listado) y emite la selección para abrir/cerrar el menú
 * contextual. Usa `selectable` con rol de pestaña para que TalkBack anuncie el
 * estado seleccionado y el teclado físico pueda recorrer/activar las categorías.
 */
@Composable
internal fun EditorBottomBar(
    selectedCategory: ToolCategory?,
    onSelectCategory: (ToolCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToolCategory.values().forEach { category ->
            val selected = category == selectedCategory
            val background = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
            val labelText = editorMessageText(category.label)
            val description = stringResource(
                R.string.category_content_description,
                labelText
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                    .padding(horizontal = 2.dp)
                    .background(background, RoundedCornerShape(8.dp))
                    .semantics { contentDescription = description }
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = { onSelectCategory(category) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 2.dp)
                ) {
                    Text(
                        text = categorySymbol(category),
                        fontSize = 17.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = labelText,
                        fontSize = 10.sp,
                        maxLines = 2,
                        softWrap = true,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

internal fun categorySymbol(category: ToolCategory): String = when (category) {
    ToolCategory.EDIT -> "⚒"
    ToolCategory.BUILD -> "◫"
    ToolCategory.MEASURE -> "↔"
    ToolCategory.DRAWING -> "✎"
    ToolCategory.LISTINGS -> "≡"
}

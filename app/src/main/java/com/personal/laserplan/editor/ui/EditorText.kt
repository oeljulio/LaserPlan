package com.personal.laserplan.editor.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.personal.laserplan.editor.EditorMessage

/**
 * Resuelve un [EditorMessage] con los recursos y el locale activos.
 *
 * Los argumentos que son [EditorMessage] se resuelven primero, permitiendo
 * mensajes compuestos sin concatenar texto en las capas puras. El formateo de
 * números y placeholders usa el locale de los recursos Android.
 */
internal fun resolveEditorMessage(context: Context, message: EditorMessage): String {
    val resolvedArgs = message.args.map { arg ->
        if (arg is EditorMessage) resolveEditorMessage(context, arg) else arg
    }.toTypedArray()
    if (message.isPlural) {
        return context.resources.getQuantityString(
            message.pluralsResId,
            message.quantity,
            *resolvedArgs
        )
    }
    return if (resolvedArgs.isEmpty()) {
        context.getString(message.resId)
    } else {
        context.getString(message.resId, *resolvedArgs)
    }
}

/**
 * Resuelve un [EditorMessage] dentro de una composición, recomponiendo cuando
 * cambian el mensaje, el contexto o la configuración/localización.
 */
@Composable
internal fun editorMessageText(message: EditorMessage): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(message, context, configuration) {
        resolveEditorMessage(context, message)
    }
}

/**
 * Devuelve una función estable que resuelve [EditorMessage] con el contexto y
 * la configuración actuales. Se usa en funciones de dibujo (`DrawScope`) que
 * no son composables pero necesitan etiquetas localizadas.
 */
@Composable
internal fun rememberEditorMessageResolver(): (EditorMessage) -> String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        { message -> resolveEditorMessage(context, message) }
    }
}

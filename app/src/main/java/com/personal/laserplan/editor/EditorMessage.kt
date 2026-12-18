package com.personal.laserplan.editor

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * Texto de interfaz localizable expresado como recurso Android más argumentos
 * opcionales.
 *
 * Permite que las capas puras (`:app` sin `Context`: navegación, presentación,
 * historial y estado) describan mensajes visibles sin hardcodear texto en
 * español. La resolución a `String` se realiza únicamente en la capa Compose
 * (`resolveEditorMessage`). Los argumentos pueden ser a su vez [EditorMessage]
 * para componer mensajes (p. ej. «Deshacer: <etiqueta>»). Un mensaje puede ser
 * una cadena simple (`resId`) o un recurso de plurales (`pluralsResId` +
 * `quantity`).
 */
data class EditorMessage(
    @StringRes val resId: Int = 0,
    val args: List<Any> = emptyList(),
    @PluralsRes val pluralsResId: Int = 0,
    val quantity: Int = 0
) {
    init {
        require((resId != 0) != (pluralsResId != 0)) {
            "EditorMessage debe declarar exactamente un recurso de cadena o de plurales"
        }
    }

    val isPlural: Boolean get() = pluralsResId != 0
}

/**
 * Crea un mensaje basado en un recurso de plurales. [quantity] determina la
 * forma gramatical; [args] son los argumentos de formato (normalmente incluyen
 * la cantidad como primer argumento).
 */
fun pluralEditorMessage(
    @PluralsRes resId: Int,
    quantity: Int,
    vararg args: Any
): EditorMessage = EditorMessage(
    resId = 0,
    args = args.toList(),
    pluralsResId = resId,
    quantity = quantity
)

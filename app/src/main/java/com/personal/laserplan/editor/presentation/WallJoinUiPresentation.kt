package com.personal.laserplan.editor.presentation

import com.personal.laserplan.geometry.WallJoinDiagnostic
import com.personal.laserplan.geometry.WallJoinGeometry
import com.personal.laserplan.geometry.WallJoinResult

/**
 * Información de presentación pura para el resultado RAW_UNION.
 *
 * Mantiene explícita la distinción entre geometría derivada válida y fallback:
 * un resultado de fallback nunca se presenta como una unión correcta.
 */
data class WallJoinDisplayInfo(
    val isFallback: Boolean,
    val banner: String?,
    val diagnostics: List<WallJoinDiagnostic>
)

fun wallJoinDisplayInfo(result: WallJoinResult?): WallJoinDisplayInfo {
    if (result == null) {
        return WallJoinDisplayInfo(
            isFallback = false,
            banner = null,
            diagnostics = emptyList()
        )
    }
    val geometry: WallJoinGeometry = when (result) {
        is WallJoinResult.Success -> result.geometry
        is WallJoinResult.Failure -> result.fallback
    }
    val diagnostics: List<WallJoinDiagnostic> = when (result) {
        is WallJoinResult.Success -> result.geometry.diagnostics
        is WallJoinResult.Failure -> result.diagnostics
    }
    val isFallback = result is WallJoinResult.Failure || geometry.isFallback
    val banner = buildString {
        if (isFallback) {
            append("FALLBACK: unión RAW_UNION no disponible; se muestran perfiles crudos independientes sin unir.")
        }
        if (diagnostics.isNotEmpty()) {
            if (isNotEmpty()) append('\n')
            append(diagnostics.joinToString("\n") { it.message })
        }
    }.ifEmpty { null }
    return WallJoinDisplayInfo(
        isFallback = isFallback,
        banner = banner,
        diagnostics = diagnostics
    )
}

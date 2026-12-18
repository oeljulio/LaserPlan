package com.personal.laserplan.editor.presentation

import com.personal.laserplan.geometry.WallJoinDiagnostic
import com.personal.laserplan.geometry.WallJoinGeometry
import com.personal.laserplan.geometry.WallJoinResult

/**
 * Información de presentación pura para el resultado RAW_UNION.
 *
 * Mantiene explícita la distinción entre geometría derivada válida y fallback:
 * un resultado de fallback nunca se presenta como una unión correcta. El texto
 * del banner de fallback se aporta desde la capa de UI localizada; los
 * diagnósticos conservan el mensaje técnico emitido por `:geometry`.
 */
data class WallJoinDisplayInfo(
    val isFallback: Boolean,
    val diagnostics: List<WallJoinDiagnostic>
)

fun wallJoinDisplayInfo(result: WallJoinResult?): WallJoinDisplayInfo {
    if (result == null) {
        return WallJoinDisplayInfo(
            isFallback = false,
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
    return WallJoinDisplayInfo(
        isFallback = isFallback,
        diagnostics = diagnostics
    )
}

/**
 * Compone el texto visible del banner RAW_UNION: prefijo localizado de
 * fallback (si aplica) y diagnósticos técnicos, separados por saltos de línea.
 */
fun wallJoinBannerText(
    info: WallJoinDisplayInfo,
    fallbackBanner: String
): String? = buildString {
    if (info.isFallback) append(fallbackBanner)
    if (info.diagnostics.isNotEmpty()) {
        if (isNotEmpty()) append('\n')
        append(info.diagnostics.joinToString("\n") { it.message })
    }
}.ifEmpty { null }

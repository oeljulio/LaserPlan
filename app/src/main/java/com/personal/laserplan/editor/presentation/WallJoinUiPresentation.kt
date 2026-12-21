package com.personal.laserplan.editor.presentation

import com.personal.laserplan.geometry.WallCutGeometry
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

fun wallJoinDisplayInfo(
    result: WallJoinResult?,
    cutGeometry: WallCutGeometry? = null
): WallJoinDisplayInfo {
    if (result == null && cutGeometry == null) {
        return WallJoinDisplayInfo(
            isFallback = false,
            diagnostics = emptyList()
        )
    }
    val joinGeometry: WallJoinGeometry? = when (result) {
        null -> null
        is WallJoinResult.Success -> result.geometry
        is WallJoinResult.Failure -> result.fallback
    }
    val joinDiagnostics: List<WallJoinDiagnostic> = when (result) {
        null -> emptyList()
        is WallJoinResult.Success -> result.geometry.diagnostics
        is WallJoinResult.Failure -> result.diagnostics
    }
    val cutDiagnostics = cutGeometry?.diagnostics ?: emptyList()
    val diagnostics = (joinDiagnostics + cutDiagnostics).distinctBy { diagnostic ->
        listOf(
            diagnostic.code.name,
            diagnostic.wallId?.value ?: "",
            diagnostic.openingId?.value ?: "",
            diagnostic.elementIds.joinToString(",") { it.value },
            diagnostic.message
        ).joinToString("|")
    }
    val isFallback = result is WallJoinResult.Failure ||
        joinGeometry?.isFallback == true ||
        cutGeometry?.isFallback == true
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

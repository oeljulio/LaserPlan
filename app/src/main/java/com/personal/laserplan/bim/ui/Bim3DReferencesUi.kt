package com.personal.laserplan.bim.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimReferenceLine

/** Dibuja ejes o niveles encima de la vista 3D, con su nombre en el primer punto. */
internal fun DrawScope.draw3DReferences(
    lines: List<BimReferenceLine>, camera: BimOrbitCamera, colour: Color, measurer: TextMeasurer
) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))
    lines.forEach { line ->
        val points = line.points.map { point ->
            camera.project(point, size.width.toDouble(), size.height.toDouble())
                ?.let { Offset(it.first.toFloat(), it.second.toFloat()) }
        }
        val last = if (line.closed) points.size else points.size - 1
        for (i in 0 until last) {
            val from = points[i] ?: continue
            val to = points[(i + 1) % points.size] ?: continue
            drawLine(colour, from, to, 1.5.dp.toPx(), pathEffect = dash)
        }
        val at = points.firstOrNull() ?: return@forEach
        // Un texto fuera de la pantalla no se puede medir.
        if (at.x < 0f || at.y < 0f || at.x >= size.width || at.y >= size.height) return@forEach
        drawText(
            measurer, line.label, at,
            TextStyle(color = colour, fontSize = 13.sp, background = Color(0xCCFFFFFF))
        )
    }
}

package com.personal.laserplan.bim.plan

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.personal.laserplan.geometry.bim.BimPlanSheet
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSheetArc
import com.personal.laserplan.geometry.bim.BimSheetHatch
import com.personal.laserplan.geometry.bim.BimSheetItem
import com.personal.laserplan.geometry.bim.BimSheetPath
import com.personal.laserplan.geometry.bim.BimSheetText
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Puntos PostScript por milímetro. */
private const val POINTS_PER_MM = 72.0 / 25.4

/** Pinta la lámina; la pantalla y el PDF usan este mismo código. */
internal object BimSheetRenderer {
    private const val INK = -0x1000000

    /**
     * [unit] son las unidades del lienzo por mm de papel; [minimumStroke] evita
     * que las plumas finas desaparezcan en pantalla.
     */
    fun draw(canvas: Canvas, sheet: BimPlanSheet, unit: Float, minimumStroke: Float) {
        val (from, to) = sheet.drawing
        canvas.save()
        canvas.clipRect(
            (from.xMm * unit).toFloat(), (from.yMm * unit).toFloat(),
            (to.xMm * unit).toFloat(), (to.yMm * unit).toFloat()
        )
        sheet.items.forEach { draw(canvas, it, unit, minimumStroke) }
        canvas.restore()
        sheet.frame.forEach { draw(canvas, it, unit, minimumStroke) }
    }

    /** Trazos sueltos, sin recorte ni marco: la pantalla de trabajo usa los mismos de la lámina. */
    fun drawItems(canvas: Canvas, items: List<BimSheetItem>, unit: Float, minimumStroke: Float) {
        items.forEach { draw(canvas, it, unit, minimumStroke) }
    }

    private fun draw(canvas: Canvas, item: BimSheetItem, unit: Float, minimumStroke: Float) {
        fun x(point: BimPoint2) = (point.xMm * unit).toFloat()
        fun y(point: BimPoint2) = (point.yMm * unit).toFloat()
        fun stroke(penMm: Double) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = INK
            strokeWidth = max((penMm * unit).toFloat(), minimumStroke)
        }
        fun path(rings: List<List<BimPoint2>>, closed: Boolean) = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            rings.forEach { ring ->
                ring.forEachIndexed { index, point ->
                    if (index == 0) moveTo(x(point), y(point)) else lineTo(x(point), y(point))
                }
                if (closed) close()
            }
        }
        when (item) {
            is BimSheetPath -> {
                val shape = path(item.rings, item.closed)
                item.fill?.let { fill ->
                    canvas.drawPath(shape, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
                }
                item.penMm?.let { pen ->
                    val paint = stroke(pen)
                    if (item.dashed) paint.pathEffect = DashPathEffect(floatArrayOf(2f * unit, unit), 0f)
                    canvas.drawPath(shape, paint)
                }
            }
            is BimSheetHatch -> {
                val bounds = RectF()
                val shape = path(item.rings, true)
                shape.computeBounds(bounds, true)
                canvas.save()
                canvas.clipPath(shape)
                val paint = stroke(item.penMm)
                val step = (item.spacingMm * unit * 1.4142).toFloat()
                // Rayas ancladas al papel para que las zonas contiguas casen.
                var k = step * kotlin.math.floor((bounds.left + bounds.top) / step)
                while (k <= bounds.right + bounds.bottom) {
                    canvas.drawLine(k - bounds.top, bounds.top, k - bounds.bottom, bounds.bottom, paint)
                    k += step
                }
                if (item.cross) {
                    var c = step * kotlin.math.floor((bounds.left - bounds.bottom) / step)
                    while (c <= bounds.right - bounds.top) {
                        canvas.drawLine(c + bounds.top, bounds.top, c + bounds.bottom, bounds.bottom, paint)
                        c += step
                    }
                }
                canvas.restore()
            }
            is BimSheetArc -> {
                val radius = (item.radiusMm * unit).toFloat()
                val oval = RectF(
                    x(item.center) - radius, y(item.center) - radius,
                    x(item.center) + radius, y(item.center) + radius
                )
                canvas.drawArc(
                    oval, item.startDegrees.toFloat(), item.sweepDegrees.toFloat(), false, stroke(item.penMm)
                )
            }
            is BimSheetText -> canvas.drawText(
                item.text, x(item.anchor), y(item.anchor),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
                    color = INK
                    textSize = (item.sizeMm * unit).toFloat()
                    textAlign = if (item.centered) Paint.Align.CENTER else Paint.Align.LEFT
                }
            )
        }
    }

    /** PDF vectorial de una página, a escala exacta si se imprime al 100 %. */
    fun writePdf(sheet: BimPlanSheet, output: OutputStream) = writePages(listOf(listOf(sheet)), output)

    /** Un PDF con una página por lámina; cada una se pinta por capas, de la primera a la última. */
    fun writePages(pages: List<List<BimPlanSheet>>, output: OutputStream) {
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, layers ->
                val size = layers.first()
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(
                        (size.widthMm * POINTS_PER_MM).roundToInt(), (size.heightMm * POINTS_PER_MM).roundToInt(),
                        index + 1
                    ).create()
                )
                layers.forEach { draw(page.canvas, it, POINTS_PER_MM.toFloat(), 0f) }
                document.finishPage(page)
            }
            document.writeTo(output)
        } finally {
            document.close()
        }
    }
}

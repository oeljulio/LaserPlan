package com.personal.laserplan.bim.plan

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.personal.laserplan.geometry.bim.BimPaper
import com.personal.laserplan.geometry.bim.BimPlanSheet
import java.io.FileOutputStream
import java.io.IOException

/** Envía la lámina al servicio de impresión de Android. */
internal fun printSheet(context: Context, sheet: BimPlanSheet, paper: BimPaper, name: String) {
    val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
    val size = when (paper) {
        BimPaper.A4 -> PrintAttributes.MediaSize.ISO_A4
        BimPaper.A3 -> PrintAttributes.MediaSize.ISO_A3
        BimPaper.A2 -> PrintAttributes.MediaSize.ISO_A2
        BimPaper.A1 -> PrintAttributes.MediaSize.ISO_A1
    }
    val attributes = PrintAttributes.Builder()
        .setMediaSize(if (sheet.widthMm > sheet.heightMm) size.asLandscape() else size.asPortrait())
        .build()
    manager.print(name, object : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?, newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            callback.onLayoutFinished(
                PrintDocumentInfo.Builder("$name.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(),
                oldAttributes != newAttributes
            )
        }

        override fun onWrite(
            pages: Array<out PageRange>, destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?, callback: WriteResultCallback
        ) {
            try {
                FileOutputStream(destination.fileDescriptor).use { BimSheetRenderer.writePdf(sheet, it) }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (error: IOException) {
                callback.onWriteFailed(error.message)
            }
        }
    }, attributes)
}

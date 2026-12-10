package vn.hp.anhthe.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class Paper(val name: String, val wMm: Float, val hMm: Float) {
    fun media(): PrintAttributes.MediaSize = when (name) {
        "A4" -> PrintAttributes.MediaSize.ISO_A4
        "A5" -> PrintAttributes.MediaSize.ISO_A5
        "A6" -> PrintAttributes.MediaSize.ISO_A6
        "Letter" -> PrintAttributes.MediaSize.NA_LETTER
        else -> PrintAttributes.MediaSize(
            "hp_$name", name, (wMm / 25.4f * 1000).roundToInt(), (hMm / 25.4f * 1000).roundToInt()
        )
    }
}

data class SheetOpts(
    val paper: Paper = PAPERS[0],
    /** 0 = in kín tờ */
    val copies: Int = 0,
    val gapMm: Float = 2f,
    val marginMm: Float = 4f,
    val cutLines: Boolean = true,
    val rotate: Boolean = false,
    /** Dòng phân cách: đường kẻ mảnh xuyên tờ giữa các hàng/cột để cắt bằng thước */
    val dividers: Boolean = false,
)

private fun inch(name: String, w: Float, h: Float) = Paper(name, w * 25.4f, h * 25.4f)

val PAPERS = listOf(
    inch("4R (10×15)", 4f, 6f),
    inch("3R (9×13)", 3.5f, 5f),
    inch("5R (13×18)", 5f, 7f),
    inch("6R (15×20)", 6f, 8f),
    inch("8R (20×25)", 8f, 10f),
    inch("8R+ (20×30)", 8f, 12f),
    inch("10R (25×30)", 10f, 12f),
    Paper("A4", 210f, 297f),
    Paper("A5", 148f, 210f),
    Paper("A6", 105f, 148f),
)

class SheetLayout(val cells: List<RectF>, val maxCount: Int, val pw: Float, val ph: Float)

object PrintSheet {

    fun layout(paperW: Float, paperH: Float, spec: PhotoSpec, o: SheetOpts): SheetLayout {
        val pw = if (o.rotate) spec.heightMm else spec.widthMm
        val ph = if (o.rotate) spec.widthMm else spec.heightMm
        val cols = max(0, floor((paperW - 2 * o.marginMm + o.gapMm) / (pw + o.gapMm)).toInt())
        val rows = max(0, floor((paperH - 2 * o.marginMm + o.gapMm) / (ph + o.gapMm)).toInt())
        val maxCount = cols * rows
        val n = if (o.copies <= 0) maxCount else min(o.copies, maxCount)
        val cells = ArrayList<RectF>()
        for (i in 0 until n) {
            val c = i % cols
            val r = i / cols
            val x = o.marginMm + c * (pw + o.gapMm)
            val y = o.marginMm + r * (ph + o.gapMm)
            cells += RectF(x, y, x + pw, y + ph)
        }
        return SheetLayout(cells, maxCount, paperW, paperH)
    }

    /** Vẽ tờ in, đơn vị canvas = mm. */
    fun draw(c: Canvas, l: SheetLayout, photo: Bitmap, o: SheetOpts) {
        c.drawColor(Color.WHITE)
        val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 0.1f; color = 0xFFB0B0B0.toInt()
        }
        for (r in l.cells) {
            if (o.rotate) {
                c.save()
                c.translate(r.left, r.bottom)
                c.rotate(-90f)
                c.drawBitmap(photo, null, RectF(0f, 0f, r.height(), r.width()), p)
                c.restore()
            } else {
                c.drawBitmap(photo, null, r, p)
            }
            if (o.cutLines) c.drawRect(r.left - 0.05f, r.top - 0.05f, r.right + 0.05f, r.bottom + 0.05f, line)
        }
        if (o.dividers && l.cells.isNotEmpty()) {
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 0.15f; color = 0xFF9E9E9E.toInt()
                pathEffect = android.graphics.DashPathEffect(floatArrayOf(1.2f, 0.8f), 0f)
            }
            val xs = l.cells.flatMap { listOf(it.left, it.right) }.distinct().sorted()
            val ys = l.cells.flatMap { listOf(it.top, it.bottom) }.distinct().sorted()
            xs.forEach { x -> c.drawLine(x, 0f, x, l.ph, dp) }
            ys.forEach { y -> c.drawLine(0f, y, l.pw, y, dp) }
        }
    }

    fun preview(photo: Bitmap, spec: PhotoSpec, o: SheetOpts, widthPx: Int): Pair<Bitmap, SheetLayout> {
        val l = layout(o.paper.wMm, o.paper.hMm, spec, o)
        val s = widthPx / o.paper.wMm
        val b = Bitmap.createBitmap(widthPx, (o.paper.hMm * s).roundToInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.scale(s, s)
        draw(c, l, photo, o)
        return b to l
    }

    fun jpg(photo: Bitmap, spec: PhotoSpec, o: SheetOpts, dpi: Int = 300): Bitmap =
        preview(photo, spec, o, (o.paper.wMm / 25.4f * dpi).roundToInt()).first

    fun writePdf(out: OutputStream, photo: Bitmap, spec: PhotoSpec, o: SheetOpts, paperW: Float, paperH: Float) {
        val pt = 72f / 25.4f
        val doc = PdfDocument()
        val page = doc.startPage(
            PdfDocument.PageInfo.Builder((paperW * pt).roundToInt(), (paperH * pt).roundToInt(), 1).create()
        )
        page.canvas.scale(pt, pt)
        draw(page.canvas, layout(paperW, paperH, spec, o), photo, o)
        doc.finishPage(page)
        doc.writeTo(out)
        doc.close()
    }

    fun print(ctx: Context, photo: Bitmap, spec: PhotoSpec, o: SheetOpts) {
        val pm = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val attrs = PrintAttributes.Builder()
            .setMediaSize(o.paper.media())
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        pm.print("Ảnh thẻ ${spec.name}", Adapter(photo, spec, o), attrs)
    }

    private class Adapter(val photo: Bitmap, val spec: PhotoSpec, val o: SheetOpts) : PrintDocumentAdapter() {
        private var attrs: PrintAttributes? = null

        override fun onLayout(
            old: PrintAttributes?, new: PrintAttributes, cancel: CancellationSignal,
            cb: LayoutResultCallback, extras: Bundle?,
        ) {
            if (cancel.isCanceled) { cb.onLayoutCancelled(); return }
            attrs = new
            cb.onLayoutFinished(
                PrintDocumentInfo.Builder("anh_the.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                    .setPageCount(1).build(),
                true
            )
        }

        override fun onWrite(
            pages: Array<out PageRange>, dest: ParcelFileDescriptor,
            cancel: CancellationSignal, cb: WriteResultCallback,
        ) {
            try {
                // Xếp theo đúng khổ giấy chọn trong hộp thoại in, giữ kích thước thật 1:1
                val m = attrs?.mediaSize
                val w = m?.let { it.widthMils * 0.0254f } ?: o.paper.wMm
                val h = m?.let { it.heightMils * 0.0254f } ?: o.paper.hMm
                FileOutputStream(dest.fileDescriptor).use { writePdf(it, photo, spec, o, w, h) }
                cb.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                cb.onWriteFailed(e.message)
            }
        }
    }
}

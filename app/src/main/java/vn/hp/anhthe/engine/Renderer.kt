package vn.hp.anhthe.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.roundToInt

data class EditParams(
    val spec: PhotoSpec,
    val removeBg: Boolean = true,
    val bgColor: Int = Color.WHITE,
    /** -1..1: âm = giữ nhiều viền tóc hơn, dương = cắt sát hơn */
    val edge: Float = 0f,
    val shirtId: String? = null,
    val shirtScale: Float = 1f,
    val shirtWidth: Float = 1f,
    val shirtDy: Float = 0f,
    val shirtDx: Float = 0f,
    val autoStraighten: Boolean = true,
    val zoom: Float = 1f,
    val rotate: Float = 0f,
    val dx: Float = 0f,
    val dy: Float = 0f,
    val smooth: Float = 0.35f,
    val whiten: Float = 0.15f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val sharpen: Float = 0.3f,
)

/** Vị trí khuôn mặt trong ảnh xuất (px). */
class Geo(
    val matrix: Matrix,
    val faceCx: Float,
    val crownY: Float,
    val chinY: Float,
    val faceW: Float,
    val headH: Float,
)

object Renderer {

    fun geometry(a: Analysis, p: EditParams, w: Int, h: Int): Geo {
        val s = p.spec.headRatio * h / a.headH * p.zoom
        val angle = (if (p.autoStraighten) -a.roll else 0f) + p.rotate
        val tx = w / 2f + p.dx * w
        val crownY = p.spec.topRatio * h + p.dy * h
        val m = Matrix().apply {
            postTranslate(-a.cx, -a.cy)
            postRotate(angle)
            postScale(s, s)
            postTranslate(tx, crownY - a.crownOff * s)
        }
        return Geo(m, tx, crownY, crownY + a.headH * s, a.faceW * s, a.headH * s)
    }

    /** Ảnh người với kênh alpha từ mặt nạ. */
    fun cutout(src: Bitmap, mask: FloatArray, edge: Float): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val lo = 0.30f + edge * 0.22f
        val hi = lo + 0.35f
        val inv = 1f / (hi - lo)
        for (i in px.indices) {
            val t = ((mask[i] - lo) * inv).coerceIn(0f, 1f)
            val al = t * t * (3f - 2f * t)
            px[i] = ((al * 255f + 0.5f).toInt() shl 24) or (px[i] and 0xFFFFFF)
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).also { it.setHasMipMap(true) }
    }

    private fun colorMatrix(p: EditParams): ColorMatrix? {
        if (p.brightness == 0f && p.contrast == 0f && p.saturation == 0f) return null
        val cm = ColorMatrix()
        cm.setSaturation(1f + p.saturation)
        val c = 1f + p.contrast * 0.5f
        val off = 128f * (1f - c) + p.brightness * 45f
        cm.postConcat(
            ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, off,
                    0f, c, 0f, 0f, off,
                    0f, 0f, c, 0f, off,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
        )
        return cm
    }

    fun outHeight(spec: PhotoSpec, w: Int) = (w * spec.heightMm / spec.widthMm).roundToInt()

    fun render(
        src: Bitmap,
        cut: Bitmap?,
        a: Analysis,
        p: EditParams,
        w: Int,
        shirt: ShirtInfo?,
    ): Bitmap {
        val h = outHeight(p.spec, w)
        val g = geometry(a, p, w, h)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        colorMatrix(p)?.let { paint.colorFilter = ColorMatrixColorFilter(it) }

        val person = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(person).drawBitmap(if (p.removeBg && cut != null) cut else src, g.matrix, paint)
        Beauty.skin(person, g, p.smooth, p.whiten)

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(if (p.removeBg) p.bgColor or 0xFF000000.toInt() else Color.WHITE)
        c.drawBitmap(person, 0f, 0f, null)
        person.recycle()

        if (shirt != null) {
            // Khớp độ rộng cổ áo với cổ người (~0.78 bề ngang mặt), đặt cổ áo ngay dưới cằm.
            val k = 0.78f * g.faceW * p.shirtScale / shirt.neckW
            val kx = k * p.shirtWidth
            val ty = g.chinY + (0.08f + p.shirtDy) * g.headH - shirt.neckRow * k
            val tx = g.faceCx + p.shirtDx * w - shirt.gapX * kx
            val m = Matrix().apply { postScale(kx, k); postTranslate(tx, ty) }
            c.drawBitmap(shirt.bmp, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        }
        if (p.sharpen > 0.01f) Beauty.sharpen(out, p.sharpen)
        return out
    }
}

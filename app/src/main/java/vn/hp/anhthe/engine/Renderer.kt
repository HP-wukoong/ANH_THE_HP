package vn.hp.anhthe.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.roundToInt

data class EditParams(
    val spec: PhotoSpec,
    val removeBg: Boolean = true,
    val bgColor: Int = Color.WHITE,
    /** Nền chuyển màu: màu dưới (0 = tắt) */
    val bgColor2: Int = 0,
    /** -1..1: âm = giữ nhiều viền tóc hơn, dương = cắt sát hơn */
    val edge: Float = 0f,
    val shirtId: String? = null,
    val shirtScale: Float = 1f,
    val shirtWidth: Float = 1f,
    val shirtDy: Float = 0f,
    val shirtDx: Float = 0f,
    val shirtRot: Float = 0f,
    val autoStraighten: Boolean = true,
    val zoom: Float = 1f,
    val rotate: Float = 0f,
    val dx: Float = 0f,
    val dy: Float = 0f,
    val smooth: Float = 0.2f,
    val whiten: Float = 0.08f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val sharpen: Float = 0.3f,
    val exposure: Float = 0f,
    val temperature: Float = 0f,
    val shadows: Float = 0f,
    val highlights: Float = 0f,
    val border: Boolean = false,
    val borderColor: Int = 0xFF1565C0.toInt(),
    val borderMm: Float = 0.5f,
    val text: String = "",
    val textColor: Int = Color.BLACK,
    val textSize: Float = 0.07f,
    val textStrip: Boolean = true,
)

/** Vị trí khuôn mặt trong ảnh xuất (px). */
class Geo(
    val matrix: Matrix,
    val scale: Float,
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
        return Geo(m, s, tx, crownY, crownY + a.headH * s, a.faceW * s, a.headH * s)
    }

    private fun alphaOf(m: Float, lo: Float, inv: Float): Int {
        val t = ((m - lo) * inv).coerceIn(0f, 1f)
        return (t * t * (3f - 2f * t) * 255f + 0.5f).toInt()
    }

    // Mặt nạ alpha mềm (MODNet) giữ gần tuyến tính để tóc tự nhiên; mặt nạ ML Kit thì làm gắt hơn.
    var matte = false
    private fun lo(edge: Float) = if (matte) 0.04f + edge * 0.3f else 0.25f + edge * 0.2f
    private val SPAN get() = if (matte) 0.86f else 0.5f

    /** Ảnh người với kênh alpha từ mặt nạ. */
    fun cutout(src: Bitmap, mask: FloatArray, edge: Float): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val lo = lo(edge)
        val inv = 1f / SPAN
        for (i in px.indices) px[i] = (alphaOf(mask[i], lo, inv) shl 24) or (px[i] and 0xFFFFFF)
        // Phải là bitmap ghi được: bút tẩy sẽ sửa trực tiếp từng vùng (createBitmap(int[]) trả về bitmap chỉ đọc)
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            it.setPixels(px, 0, w, 0, 0, w, h)
            it.setHasMipMap(true)
        }
    }

    /** Cập nhật một vùng của ảnh tách nền sau khi dùng bút tẩy. */
    fun updateCut(src: Bitmap, mask: FloatArray, edge: Float, cut: Bitmap, r: IntArray) {
        if (!cut.isMutable) return
        val w = src.width
        val rw = r[2] - r[0] + 1
        val rh = r[3] - r[1] + 1
        val px = IntArray(rw * rh)
        src.getPixels(px, 0, rw, r[0], r[1], rw, rh)
        val lo = lo(edge)
        val inv = 1f / SPAN
        for (y in 0 until rh) for (x in 0 until rw) {
            val i = y * rw + x
            px[i] = (alphaOf(mask[(r[1] + y) * w + r[0] + x], lo, inv) shl 24) or (px[i] and 0xFFFFFF)
        }
        cut.setPixels(px, 0, rw, r[0], r[1], rw, rh)
        cut.prepareToDraw()
    }

    private fun colorMatrix(p: EditParams): ColorMatrix? {
        if (p.saturation == 0f) return null
        return ColorMatrix().apply { setSaturation(1f + p.saturation) }
    }

    fun outHeight(spec: PhotoSpec, w: Int) = (w * spec.heightMm / spec.widthMm).roundToInt()

    /**
     * Vị trí áo trong ảnh xuất cỡ w×h: khớp độ rộng cổ áo với cổ người, đặt cổ áo ngay dưới cằm,
     * cộng thêm chỉnh tay (kích cỡ, độ rộng vai, dịch, xoay quanh cổ áo).
     */
    fun shirtMatrix(a: Analysis, p: EditParams, shirt: ShirtInfo, w: Int, h: Int): Matrix {
        val g = geometry(a, p, w, h)
        val k = 0.92f * g.faceW * p.shirtScale / shirt.neckW
        val kx = k * 1.12f * p.shirtWidth
        val ax = g.faceCx + p.shirtDx * w
        val ay = g.chinY + (0.03f + p.shirtDy) * g.headH
        return Matrix().apply {
            postTranslate(-shirt.gapX, -shirt.neckRow)
            postScale(kx, k)
            postRotate(p.shirtRot)
            postTranslate(ax, ay)
        }
    }

    /**
     * Ảnh gốc đặt theo khung, có thêm lề `margin` (tỉ lệ) quanh khung để thấy phần ảnh bên ngoài
     * (màn Điều chỉnh – phần ngoài khung sẽ được làm tối trên giao diện).
     */
    fun renderContext(src: Bitmap, a: Analysis, p: EditParams, w: Int, margin: Float): Bitmap {
        val h = outHeight(p.spec, w)
        val mx = (w * margin).toInt()
        val my = (h * margin).toInt()
        val out = Bitmap.createBitmap(w + 2 * mx, h + 2 * my, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(0xFF2B2F33.toInt())
        val m = Matrix(geometry(a, p, w, h).matrix).apply { postTranslate(mx.toFloat(), my.toFloat()) }
        c.drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /** fast = bản xem nhanh khi đang kéo: bỏ làm mịn da và làm nét (nặng nhất). */
    fun render(
        src: Bitmap,
        cut: Bitmap?,
        a: Analysis,
        p: EditParams,
        w: Int,
        shirt: ShirtInfo?,
        fast: Boolean = false,
    ): Bitmap {
        val h = outHeight(p.spec, w)
        val g = geometry(a, p, w, h)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        colorMatrix(p)?.let { paint.colorFilter = ColorMatrixColorFilter(it) }

        val person = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(person).drawBitmap(if (p.removeBg && cut != null) cut else src, g.matrix, paint)
        Beauty.tune(person, p)
        if (!fast) Beauty.skin(person, g, p.smooth, p.whiten)

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        if (p.removeBg) {
            if (p.bgColor2 != 0) {
                val gp = Paint().apply {
                    shader = android.graphics.LinearGradient(
                        0f, 0f, 0f, h.toFloat(), p.bgColor or 0xFF000000.toInt(), p.bgColor2 or 0xFF000000.toInt(),
                        android.graphics.Shader.TileMode.CLAMP
                    )
                }
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), gp)
            } else c.drawColor(p.bgColor or 0xFF000000.toInt())
        } else c.drawColor(Color.WHITE)
        c.drawBitmap(person, 0f, 0f, null)
        person.recycle()

        if (shirt != null) {
            c.drawBitmap(shirt.bmp, shirtMatrix(a, p, shirt, w, h), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        }
        if (!fast && p.sharpen > 0.01f) Beauty.sharpen(out, p.sharpen)

        if (p.text.isNotBlank()) {
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.textColor or 0xFF000000.toInt()
                textSize = h * p.textSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val lines = p.text.trim().lines().take(3)
            val lh = tp.textSize * 1.15f
            val blockH = lh * lines.size + tp.textSize * 0.35f
            if (p.textStrip) {
                c.drawRect(0f, h - blockH, w.toFloat(), h.toFloat(), Paint().apply { color = Color.WHITE })
            }
            lines.forEachIndexed { i, line ->
                // Thu nhỏ chữ nếu dòng quá dài
                val maxW = w * 0.94f
                val tw = tp.measureText(line)
                val sp = Paint(tp).apply { if (tw > maxW) textSize = tp.textSize * maxW / tw }
                c.drawText(line, w / 2f, h - blockH + lh * (i + 1) - tp.textSize * 0.1f, sp)
            }
        }
        if (p.border) {
            val bw = max(1f, p.borderMm / p.spec.widthMm * w)
            val bp = Paint().apply { style = Paint.Style.STROKE; strokeWidth = bw; color = p.borderColor or 0xFF000000.toInt() }
            c.drawRect(bw / 2, bw / 2, w - bw / 2, h - bw / 2, bp)
        }
        return out
    }
}

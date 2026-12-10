package vn.hp.anhthe.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max

data class Shirt(
    val id: String,
    val name: String,
    val group: String,
    val asset: String? = null,
    val file: File? = null,
) {
    val custom get() = file != null
}

/** neckW: độ rộng khe cổ áo, neckRow: hàng đo, gapX: tâm cổ áo (px trong ảnh mẫu). */
class ShirtInfo(val bmp: Bitmap, val neckW: Float, val neckRow: Float, val gapX: Float)

object Shirts {
    val groups = listOf("Nam", "Nữ", "Trẻ em")

    private val builtIn = listOf(
        Shirt("m_somi_trang", "Sơ mi trắng", "Nam", asset = "shirts/shirt_male_somi.webp"),
        Shirt("f_somi_cavat", "Sơ mi sọc + cà vạt", "Nữ", asset = "shirts/shirt_female_somi_cavat.webp"),
    )

    private val infoCache = HashMap<String, ShirtInfo>()
    private val thumbCache = HashMap<String, Bitmap>()

    private fun dir(ctx: Context) = File(ctx.filesDir, "shirts").apply { mkdirs() }

    /** Tên file: <nhóm>__<tên>__<id>.png */
    fun list(ctx: Context): List<Shirt> {
        val custom = dir(ctx).listFiles { f -> f.name.endsWith(".png") }.orEmpty()
            .sortedBy { it.lastModified() }
            .mapNotNull { f ->
                val parts = f.nameWithoutExtension.split("__")
                if (parts.size != 3) null else Shirt("c_" + parts[2], parts[1], parts[0], file = f)
            }
        return builtIn + custom
    }

    private fun decode(ctx: Context, s: Shirt, sample: Int = 1): Bitmap? {
        val o = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        return try {
            if (s.asset != null) ctx.assets.open(s.asset).use { BitmapFactory.decodeStream(it, null, o) }
            else BitmapFactory.decodeFile(s.file!!.path, o)
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun info(ctx: Context, s: Shirt): ShirtInfo? {
        infoCache[s.id]?.let { return it }
        val b = decode(ctx, s) ?: return null
        b.setHasMipMap(true)
        return analyze(b).also { infoCache[s.id] = it }
    }

    @Synchronized
    fun thumb(ctx: Context, s: Shirt): Bitmap? {
        thumbCache[s.id]?.let { return it }
        val b = decode(ctx, s, 4) ?: return null
        return b.also { thumbCache[s.id] = it }
    }

    fun delete(s: Shirt) {
        s.file?.delete()
        infoCache.remove(s.id); thumbCache.remove(s.id)
    }

    /** Nhập ảnh áo: tự xoá nền phẳng nếu ảnh chưa trong suốt, cắt sát, thu về rộng ≤ 1400 px. */
    fun import(ctx: Context, uri: Uri, group: String, name: String): Shirt {
        var b = ImageIO.load(ctx, uri, 3000)
        b = removeFlatBackground(b)
        b = trim(b) ?: error("Ảnh áo trống")
        if (b.width > 1400) b = Bitmap.createScaledBitmap(b, 1400, b.height * 1400 / b.width, true)
        val id = UUID.randomUUID().toString().take(8)
        val safeName = name.replace(Regex("[\\\\/:*?\"<>|_]"), " ").trim().ifEmpty { "Mẫu áo" }
        val f = File(dir(ctx), "${group}__${safeName}__$id.png")
        f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Shirt("c_$id", safeName, group, file = f)
    }

    private fun trim(b: Bitmap): Bitmap? {
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
        for (y in 0 until h) for (x in 0 until w) if ((px[y * w + x] ushr 24) > 16) {
            if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
        }
        if (x1 < 0) return null
        return Bitmap.createBitmap(b, x0, y0, x1 - x0 + 1, y1 - y0 + 1)
    }

    /** Ảnh không có nền trong suốt: loang từ mép trên + hai mép bên (nửa trên) để xoá nền một màu. */
    fun removeFlatBackground(src: Bitmap): Bitmap {
        val w = src.width; val h = src.height
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        var transparent = 0
        for (i in px.indices step 97) if ((px[i] ushr 24) < 250) transparent++
        if (transparent > 20) return src
        val ref = px[0]
        val rr = (ref shr 16) and 255; val rg = (ref shr 8) and 255; val rb = ref and 255
        fun near(c: Int) = abs(((c shr 16) and 255) - rr) + abs(((c shr 8) and 255) - rg) + abs((c and 255) - rb) < 36
        val seen = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var qh = 0; var qt = 0
        fun push(i: Int) { if (!seen[i] && near(px[i])) { seen[i] = true; queue[qt++] = i } }
        for (x in 0 until w) push(x)
        for (y in 0 until h / 2) { push(y * w); push(y * w + w - 1) }
        while (qh < qt) {
            val i = queue[qh++]
            val x = i % w; val y = i / w
            if (x > 0) push(i - 1); if (x < w - 1) push(i + 1)
            if (y > 0) push(i - w); if (y < h - 1) push(i + w)
        }
        for (i in px.indices) if (seen[i]) px[i] = 0
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    /** Dò khe cổ áo: đi từ đỉnh xuống theo khe trong suốt giữa hai bên cổ áo. */
    fun analyze(b: Bitmap): ShirtInfo {
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        fun op(x: Int, y: Int) = (px[y * w + x] ushr 24) > 128
        var top = 0
        while (top < h - 1 && (0 until w step 2).none { op(it, top) }) top++
        var gx = w / 2
        var bestW = 0
        var bestRow = top
        val start = top + max(2, (h * 0.01f).toInt())
        val win = max(4, (w * 0.06f).toInt())
        var y = start
        while (y < h && y - start < h * 0.6f) {
            if (op(gx, y)) {
                var found = -1
                for (d in 1..win) {
                    if (gx - d >= 0 && !op(gx - d, y)) { found = gx - d; break }
                    if (gx + d < w && !op(gx + d, y)) { found = gx + d; break }
                }
                if (found < 0) break // khe khép lại: tới điểm chữ V
                gx = found
            }
            var l = gx; while (l > 0 && !op(l - 1, y)) l--
            var r = gx; while (r < w - 1 && !op(r + 1, y)) r++
            if (l > 0 && r < w - 1 && r - l > bestW && r - l < w * 0.6f) { bestW = r - l; bestRow = y }
            gx = (l + r) / 2
            y++
        }
        if (bestW < w * 0.05f) { bestW = (w * 0.25f).toInt(); bestRow = top; gx = w / 2 }
        return ShirtInfo(b, bestW.toFloat(), bestRow.toFloat(), gx.toFloat())
    }
}

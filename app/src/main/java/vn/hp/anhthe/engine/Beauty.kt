package vn.hp.anhthe.engine

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object Beauty {

    /**
     * Chỉnh tông: độ sáng, phơi sáng, tương phản, vùng tối, vùng sáng (đường cong 256 mức)
     * và nhiệt độ màu (lệch kênh đỏ/xanh). Chỉ áp lên người, nền giữ đúng màu chuẩn.
     */
    fun tune(b: Bitmap, p: EditParams) {
        if (p.brightness == 0f && p.exposure == 0f && p.contrast == 0f && p.shadows == 0f &&
            p.highlights == 0f && p.temperature == 0f
        ) return
        val base = IntArray(256)
        val ev = Math.pow(2.0, p.exposure * 1.2).toFloat()
        val c = 1f + p.contrast * 0.6f
        for (i in 0 until 256) {
            var v = i / 255f
            v *= ev
            v += p.brightness * 0.18f
            v = (v - 0.5f) * c + 0.5f
            // Vùng tối / vùng sáng: nâng hạ phần dưới/trên của đường cong
            val sh = (1f - v).coerceIn(0f, 1f)
            v += p.shadows * 0.35f * sh * sh * v.coerceIn(0f, 1f) * 4f * 0.5f
            val hl = v.coerceIn(0f, 1f)
            v += p.highlights * 0.3f * hl * hl * (1f - hl) * 4f
            base[i] = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
        }
        val t = p.temperature * 28f
        val lr = IntArray(256) { (base[it] + t).toInt().coerceIn(0, 255) }
        val lg = IntArray(256) { (base[it] + t * 0.15f).toInt().coerceIn(0, 255) }
        val lb = IntArray(256) { (base[it] - t).toInt().coerceIn(0, 255) }
        val w = b.width
        val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val col = px[i]
            if (col ushr 24 == 0) continue
            px[i] = (col and 0xFF000000.toInt()) or (lr[(col shr 16) and 255] shl 16) or
                (lg[(col shr 8) and 255] shl 8) or lb[col and 255]
        }
        b.setPixels(px, 0, w, 0, 0, w, h)
    }

    /** Làm mịn da (giữ chi tiết mắt, môi, tóc) và làm sáng da. */
    fun skin(b: Bitmap, g: Geo, smooth: Float, whiten: Float) {
        if (smooth < 0.01f && whiten < 0.01f) return
        val w = b.width
        val h = b.height
        val x0 = max(0, (g.faceCx - g.faceW * 1.0f).toInt())
        val x1 = min(w, (g.faceCx + g.faceW * 1.0f).toInt())
        val y0 = max(0, g.crownY.toInt())
        val y1 = min(h, (g.chinY + g.headH * 0.45f).toInt())
        val rw = x1 - x0
        val rh = y1 - y0
        if (rw < 8 || rh < 8) return
        val px = IntArray(rw * rh)
        b.getPixels(px, 0, rw, x0, y0, rw, rh)
        val r = max(1, (g.faceW * 0.014f).toInt())
        val blur = px.copyOf()
        boxBlur(blur, rw, rh, r)
        for (i in px.indices) {
            val c = px[i]
            val a = c ushr 24
            if (a == 0) continue
            val cr = (c shr 16) and 255
            val cg = (c shr 8) and 255
            val cb = c and 255
            // Vùng màu da theo YCbCr
            val vcb = 128 - 0.168736f * cr - 0.331264f * cg + 0.5f * cb
            val vcr = 128 + 0.5f * cr - 0.418688f * cg - 0.081312f * cb
            val skin = band(vcr, 133f, 178f, 8f) * band(vcb, 75f, 130f, 8f)
            if (skin <= 0f) continue
            val bc = blur[i]
            val br = (bc shr 16) and 255
            val bg = (bc shr 8) and 255
            val bb = bc and 255
            val diff = abs((cr + cg + cg + cb) - (br + bg + bg + bb)) / 4f
            // Giữ chi tiết: chỗ có cạnh (mắt, lông mày, môi, tóc) gần như không bị làm mịn
            val keep = (1f - diff / 12f).coerceIn(0f, 1f)
            val t = smooth * skin * keep
            var nr = cr + (br - cr) * t
            var ng = cg + (bg - cg) * t
            var nb = cb + (bb - cb) * t
            if (whiten > 0f) {
                // Đường cong sáng da: nâng mạnh vùng trung tính, giữ vùng sáng không cháy
                val wt = whiten * 0.9f * skin
                nr += nr * (255 - nr) / 255f * wt; ng += ng * (255 - ng) / 255f * wt * 1.02f; nb += nb * (255 - nb) / 255f * wt * 1.05f
            }
            px[i] = (a shl 24) or (nr.toInt().coerceIn(0, 255) shl 16) or
                (ng.toInt().coerceIn(0, 255) shl 8) or nb.toInt().coerceIn(0, 255)
        }
        b.setPixels(px, 0, rw, x0, y0, rw, rh)
    }

    private fun band(v: Float, lo: Float, hi: Float, f: Float): Float = when {
        v < lo - f || v > hi + f -> 0f
        v < lo -> (v - (lo - f)) / f
        v > hi -> ((hi + f) - v) / f
        else -> 1f
    }

    /** Làm nét kiểu unsharp mask. */
    fun sharpen(b: Bitmap, amount: Float) {
        val w = b.width
        val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        val bl = px.copyOf()
        boxBlur(bl, w, h, 1)
        val k = amount * 1.6f
        for (i in px.indices) {
            val c = px[i]
            val d = bl[i]
            val r = ((c shr 16) and 255) + (((c shr 16) and 255) - ((d shr 16) and 255)) * k
            val g = ((c shr 8) and 255) + (((c shr 8) and 255) - ((d shr 8) and 255)) * k
            val bb = (c and 255) + ((c and 255) - (d and 255)) * k
            px[i] = (c and 0xFF000000.toInt()) or (r.toInt().coerceIn(0, 255) shl 16) or
                (g.toInt().coerceIn(0, 255) shl 8) or bb.toInt().coerceIn(0, 255)
        }
        b.setPixels(px, 0, w, 0, 0, w, h)
    }

    /** Làm mờ hộp tách hai chiều trên kênh RGB (giữ alpha). */
    fun boxBlur(px: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(px.size)
        val div = 2 * r + 1
        for (y in 0 until h) {
            val row = y * w
            var sr = 0; var sg = 0; var sb = 0
            for (k in -r..r) {
                val c = px[row + k.coerceIn(0, w - 1)]
                sr += (c shr 16) and 255; sg += (c shr 8) and 255; sb += c and 255
            }
            for (x in 0 until w) {
                tmp[row + x] = (px[row + x] and 0xFF000000.toInt()) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val cOut = px[row + (x - r).coerceIn(0, w - 1)]
                val cIn = px[row + (x + r + 1).coerceIn(0, w - 1)]
                sr += ((cIn shr 16) and 255) - ((cOut shr 16) and 255)
                sg += ((cIn shr 8) and 255) - ((cOut shr 8) and 255)
                sb += (cIn and 255) - (cOut and 255)
            }
        }
        for (x in 0 until w) {
            var sr = 0; var sg = 0; var sb = 0
            for (k in -r..r) {
                val c = tmp[k.coerceIn(0, h - 1) * w + x]
                sr += (c shr 16) and 255; sg += (c shr 8) and 255; sb += c and 255
            }
            for (y in 0 until h) {
                px[y * w + x] = (tmp[y * w + x] and 0xFF000000.toInt()) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val cOut = tmp[(y - r).coerceIn(0, h - 1) * w + x]
                val cIn = tmp[(y + r + 1).coerceIn(0, h - 1) * w + x]
                sr += ((cIn shr 16) and 255) - ((cOut shr 16) and 255)
                sg += ((cIn shr 8) and 255) - ((cOut shr 8) and 255)
                sb += (cIn and 255) - (cOut and 255)
            }
        }
    }
}

package vn.hp.anhthe.engine

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object Beauty {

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
        val r = max(2, (g.faceW * 0.022f).toInt())
        val blur = px.copyOf()
        boxBlur(blur, rw, rh, r)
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
            val keep = (1f - diff / 28f).coerceIn(0f, 1f)
            val t = smooth * skin * keep
            var nr = cr + (br - cr) * t
            var ng = cg + (bg - cg) * t
            var nb = cb + (bb - cb) * t
            if (whiten > 0f) {
                val wt = whiten * 0.45f * skin
                nr += (255 - nr) * wt; ng += (255 - ng) * wt; nb += (255 - nb) * wt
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

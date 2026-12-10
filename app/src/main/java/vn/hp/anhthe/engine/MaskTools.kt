package vn.hp.anhthe.engine

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min

object MaskTools {

    /**
     * Guided filter (He et al.): dùng ảnh gốc làm "hướng dẫn" để kéo viền mặt nạ thô
     * của model 256px bám sát đường viền tóc/vai thật.
     */
    fun refine(src: Bitmap, mask: FloatArray): FloatArray {
        val w = src.width
        val h = src.height
        val n = w * h
        val px = IntArray(n)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val i = FloatArray(n)
        for (k in 0 until n) {
            val c = px[k]
            i[k] = (((c shr 16) and 255) * 0.299f + ((c shr 8) and 255) * 0.587f + (c and 255) * 0.114f) / 255f
        }
        val r = max(4, max(w, h) / 160)
        val eps = 1e-4f
        val tmp = FloatArray(n)
        val mI = i.copyOf(); box(mI, w, h, r, tmp)
        val mP = mask.copyOf(); box(mP, w, h, r, tmp)
        val ip = FloatArray(n) { i[it] * mask[it] }; box(ip, w, h, r, tmp)
        val ii = FloatArray(n) { i[it] * i[it] }; box(ii, w, h, r, tmp)
        // a = cov(I,p) / (var(I)+eps), b = mean(p) - a*mean(I)
        for (k in 0 until n) {
            val a = (ip[k] - mI[k] * mP[k]) / (ii[k] - mI[k] * mI[k] + eps)
            ip[k] = a
            ii[k] = mP[k] - a * mI[k]
        }
        box(ip, w, h, r, tmp)
        box(ii, w, h, r, tmp)
        val out = FloatArray(n)
        for (k in 0 until n) out[k] = (ip[k] * i[k] + ii[k]).coerceIn(0f, 1f)
        return out
    }

    /** Lọc trung bình hộp tách hai chiều, tại chỗ. */
    private fun box(a: FloatArray, w: Int, h: Int, r: Int, tmp: FloatArray) {
        val inv = 1f / (2 * r + 1)
        for (y in 0 until h) {
            val row = y * w
            var s = 0f
            for (k in -r..r) s += a[row + k.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[row + x] = s * inv
                s += a[row + min(x + r + 1, w - 1)] - a[row + max(x - r, 0)]
            }
        }
        for (x in 0 until w) {
            var s = 0f
            for (k in -r..r) s += tmp[k.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                a[y * w + x] = s * inv
                s += tmp[min(y + r + 1, h - 1) * w + x] - tmp[max(y - r, 0) * w + x]
            }
        }
    }

    /**
     * Chấm cọ lên mặt nạ tại (cx, cy) bán kính rad (px ảnh gốc), cạnh mềm.
     * Trả về vùng bị đổi [x0, y0, x1, y1] hoặc null.
     */
    fun brush(mask: FloatArray, w: Int, h: Int, cx: Float, cy: Float, rad: Float, erase: Boolean): IntArray? {
        val x0 = max(0, (cx - rad).toInt()); val x1 = min(w - 1, (cx + rad).toInt() + 1)
        val y0 = max(0, (cy - rad).toInt()); val y1 = min(h - 1, (cy + rad).toInt() + 1)
        if (x0 > x1 || y0 > y1) return null
        val r2 = rad * rad
        val hard = 0.6f
        for (y in y0..y1) for (x in x0..x1) {
            val dx = x - cx; val dy = y - cy
            val d2 = dx * dx + dy * dy
            if (d2 > r2) continue
            val d = kotlin.math.sqrt(d2) / rad
            val wgt = if (d < hard) 1f else 1f - (d - hard) / (1f - hard)
            val k = y * w + x
            mask[k] = if (erase) mask[k] * (1f - wgt) else max(mask[k], wgt)
        }
        return intArrayOf(x0, y0, x1, y1)
    }
}

package vn.hp.anhthe.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * MODNet – model tách người (portrait matting) mã nguồn mở, Apache-2.0.
 * Cho ra kênh alpha mềm, giữ được sợi tóc. Model được CI tải khi build vào assets/models/modnet.onnx.
 */
object Modnet {
    private const val ASSET = "models/modnet.onnx"
    private const val REF = 512
    private var session: OrtSession? = null
    private var failed = false

    fun available(ctx: Context): Boolean =
        !failed && runCatching { ctx.assets.list("models")?.contains("modnet.onnx") == true }.getOrDefault(false)

    @Synchronized
    private fun session(ctx: Context): OrtSession? {
        session?.let { return it }
        if (failed) return null
        return try {
            val bytes = ctx.assets.open(ASSET).use { it.readBytes() }
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(max(2, Runtime.getRuntime().availableProcessors() / 2))
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            OrtEnvironment.getEnvironment().createSession(bytes, opts).also { session = it }
        } catch (e: Throwable) {
            failed = true
            ErrorLog.log(ctx, "Nạp MODNet", e)
            null
        }
    }

    /** Nạp model trước (gọi nền khi mở app) để lần xử lý ảnh đầu không bị chờ. */
    fun preload(ctx: Context) { session(ctx) }

    /** Trả về alpha 0..1 cỡ w*h của ảnh nguồn, hoặc null nếu không chạy được. */
    @Synchronized
    fun matte(ctx: Context, src: Bitmap): FloatArray? {
        val s = session(ctx) ?: return null
        return try {
            val w = src.width
            val h = src.height
            val k = REF.toFloat() / max(w, h)
            val nw = max(32, ((w * k) / 32f).roundToInt() * 32)
            val nh = max(32, ((h * k) / 32f).roundToInt() * 32)
            val small = Bitmap.createScaledBitmap(src, nw, nh, true)
            val px = IntArray(nw * nh)
            small.getPixels(px, 0, nw, 0, 0, nw, nh)
            val plane = nw * nh
            val data = FloatArray(3 * plane)
            for (i in 0 until plane) {
                val c = px[i]
                data[i] = ((c shr 16) and 255) / 127.5f - 1f
                data[plane + i] = ((c shr 8) and 255) / 127.5f - 1f
                data[2 * plane + i] = (c and 255) / 127.5f - 1f
            }
            val env = OrtEnvironment.getEnvironment()
            val input = OnnxTensor.createTensor(env, FloatBuffer.wrap(data), longArrayOf(1, 3, nh.toLong(), nw.toLong()))
            val out = FloatArray(plane)
            input.use {
                s.run(mapOf(s.inputNames.first() to it)).use { r ->
                    (r[0] as OnnxTensor).floatBuffer.get(out)
                }
            }
            upscale(out, nw, nh, w, h)
        } catch (e: Throwable) {
            ErrorLog.log(ctx, "Chạy MODNet", e)
            null
        }
    }

    /** Phóng song tuyến mặt nạ nhỏ lên cỡ ảnh gốc. */
    fun upscale(m: FloatArray, mw: Int, mh: Int, w: Int, h: Int): FloatArray {
        val out = FloatArray(w * h)
        val sx = mw.toFloat() / w
        val sy = mh.toFloat() / h
        for (y in 0 until h) {
            val fy = ((y + 0.5f) * sy - 0.5f).coerceIn(0f, mh - 1f)
            val y0 = fy.toInt(); val y1 = minOf(y0 + 1, mh - 1); val ty = fy - y0
            val r0 = y0 * mw; val r1 = y1 * mw
            for (x in 0 until w) {
                val fx = ((x + 0.5f) * sx - 0.5f).coerceIn(0f, mw - 1f)
                val x0 = fx.toInt(); val x1 = minOf(x0 + 1, mw - 1); val tx = fx - x0
                val a = m[r0 + x0] + (m[r0 + x1] - m[r0 + x0]) * tx
                val b = m[r1 + x0] + (m[r1 + x1] - m[r1 + x0]) * tx
                out[y * w + x] = (a + (b - a) * ty).coerceIn(0f, 1f)
            }
        }
        return out
    }
}

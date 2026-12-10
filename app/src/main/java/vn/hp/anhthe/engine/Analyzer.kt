package vn.hp.anhthe.engine

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Kết quả phân tích ảnh gốc.
 * (cx, cy) là tâm khuôn mặt – điểm xoay khi căn thẳng.
 * crownOff/headH đo trong hệ toạ độ đã căn thẳng, tính từ cy.
 */
class Analysis(
    val w: Int,
    val h: Int,
    val hasFace: Boolean,
    val cx: Float,
    val cy: Float,
    val roll: Float,
    val faceW: Float,
    val crownOff: Float,
    val headH: Float,
    /** Độ tin cậy "là người" cho từng điểm ảnh (0..1), cỡ w*h. Có thể bị sửa bằng cọ. */
    val mask: FloatArray?,
    /** true = mặt nạ là alpha mềm từ MODNet (giữ tóc); false = mặt nạ ML Kit */
    val matte: Boolean = false,
)

object Analyzer {
    private val faceDetector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .build()
        )
    }
    private val segmenter by lazy {
        Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
        )
    }

    suspend fun analyze(ctx: android.content.Context, bmp: Bitmap): Analysis = coroutineScope {
        val img = InputImage.fromBitmap(bmp, 0)
        val facesJob = async { runCatching { faceDetector.process(img).await() }.getOrNull() }
        val matteJob = async { Modnet.matte(ctx, bmp) }
        val faces = facesJob.await()
        var matte = true
        val mask = matteJob.await() ?: run {
            matte = false
            runCatching { mask(bmp, img) }.getOrNull()?.let { m -> runCatching { MaskTools.refine(bmp, m) }.getOrDefault(m) }
        }
        val w = bmp.width
        val h = bmp.height
        val f = faces?.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
        if (f == null) {
            val headH = h * 0.42f
            return@coroutineScope Analysis(
                w, h, false, w / 2f, h * 0.38f, 0f, w * 0.32f,
                crownOff = -headH * 0.55f, headH = headH, mask = mask, matte = matte
            )
        }
        val box = f.boundingBox
        val cx = box.exactCenterX()
        val cy = box.exactCenterY()
        val chinOff = box.height() / 2f
        val le = f.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val re = f.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        var roll = 0f
        val headH: Float
        if (le != null && re != null) {
            val a = if (le.x < re.x) le else re
            val b = if (le.x < re.x) re else le
            roll = (atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble()) * 180.0 / PI).toFloat()
            // Toạ độ y của trung điểm hai mắt sau khi căn thẳng (xoay -roll quanh tâm mặt)
            val mx = (a.x + b.x) / 2f - cx
            val my = (a.y + b.y) / 2f - cy
            val r = -roll * PI.toFloat() / 180f
            val eyeOff = mx * sin(r) + my * cos(r)
            // Mắt nằm khoảng giữa đầu: đỉnh đầu → cằm ≈ 2.2 × (mắt → cằm)
            headH = 2.2f * (chinOff - eyeOff)
        } else {
            headH = box.height() * 1.52f
        }
        Analysis(
            w, h, true, cx, cy, roll, box.width().toFloat(),
            crownOff = chinOff - headH, headH = headH, mask = mask, matte = matte
        )
    }

    private suspend fun mask(bmp: Bitmap, img: InputImage): FloatArray {
        val m = segmenter.process(img).await()
        val buf = m.buffer
        buf.rewind()
        if (buf.order() != ByteOrder.nativeOrder()) buf.order(ByteOrder.nativeOrder())
        val mw = m.width
        val mh = m.height
        val raw = FloatArray(mw * mh)
        buf.asFloatBuffer().get(raw)
        if (mw == bmp.width && mh == bmp.height) return raw
        // Phóng mặt nạ về đúng cỡ ảnh (nội suy song tuyến)
        val w = bmp.width
        val h = bmp.height
        val out = FloatArray(w * h)
        val sx = mw.toFloat() / w
        val sy = mh.toFloat() / h
        for (y in 0 until h) {
            val fy = ((y + 0.5f) * sy - 0.5f).coerceIn(0f, mh - 1f)
            val y0 = fy.toInt(); val y1 = minOf(y0 + 1, mh - 1); val ty = fy - y0
            for (x in 0 until w) {
                val fx = ((x + 0.5f) * sx - 0.5f).coerceIn(0f, mw - 1f)
                val x0 = fx.toInt(); val x1 = minOf(x0 + 1, mw - 1); val tx = fx - x0
                val top = raw[y0 * mw + x0] * (1 - tx) + raw[y0 * mw + x1] * tx
                val bot = raw[y1 * mw + x0] * (1 - tx) + raw[y1 * mw + x1] * tx
                out[y * w + x] = top * (1 - ty) + bot * ty
            }
        }
        return out
    }
}

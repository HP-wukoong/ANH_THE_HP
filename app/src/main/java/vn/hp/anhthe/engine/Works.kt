package vn.hp.anhthe.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONObject
import java.io.File

/** Một ảnh đã lưu trong "Công việc của tôi". */
data class Work(
    val id: String,
    val spec: PhotoSpec,
    val time: Long,
    val file: File,
    val galleryUri: Uri?,
    val galleryPath: String,
    val widthPx: Int,
    val heightPx: Int,
    val dpi: Int,
)

object Works {
    private fun dir(ctx: Context) = File(ctx.filesDir, "works").apply { mkdirs() }

    fun add(ctx: Context, bmp: Bitmap, spec: PhotoSpec, dpi: Int, galleryUri: Uri?, galleryPath: String): Work {
        val id = System.currentTimeMillis().toString()
        val f = File(dir(ctx), "$id.jpg")
        f.writeBytes(ImageIO.jpegBytes(bmp, dpi, 95))
        val meta = JSONObject()
            .put("spec", spec.toJson()).put("time", id.toLong())
            .put("uri", galleryUri?.toString() ?: "").put("path", galleryPath)
            .put("w", bmp.width).put("h", bmp.height).put("dpi", dpi)
        File(dir(ctx), "$id.json").writeText(meta.toString())
        return Work(id, spec, id.toLong(), f, galleryUri, galleryPath, bmp.width, bmp.height, dpi)
    }

    fun list(ctx: Context): List<Work> =
        dir(ctx).listFiles { f -> f.name.endsWith(".json") }.orEmpty().mapNotNull { jf ->
            try {
                val o = JSONObject(jf.readText())
                val id = jf.nameWithoutExtension
                val img = File(dir(ctx), "$id.jpg")
                if (!img.exists()) return@mapNotNull null
                Work(
                    id, PhotoSpec.fromJson(o.getJSONObject("spec")), o.getLong("time"), img,
                    o.optString("uri").takeIf { it.isNotEmpty() }?.let(Uri::parse),
                    o.optString("path"), o.optInt("w"), o.optInt("h"), o.optInt("dpi", 300)
                )
            } catch (_: Exception) {
                null
            }
        }.sortedByDescending { it.time }

    fun delete(ctx: Context, w: Work) {
        w.file.delete()
        File(dir(ctx), "${w.id}.json").delete()
        thumbs.remove(w.id)
    }

    fun load(w: Work): Bitmap? = BitmapFactory.decodeFile(w.file.path)

    private val thumbs = HashMap<String, Bitmap>()

    @Synchronized
    fun thumb(w: Work): Bitmap? {
        thumbs[w.id]?.let { return it }
        val o = BitmapFactory.Options().apply { inSampleSize = 4 }
        return BitmapFactory.decodeFile(w.file.path, o)?.also { thumbs[w.id] = it }
    }
}

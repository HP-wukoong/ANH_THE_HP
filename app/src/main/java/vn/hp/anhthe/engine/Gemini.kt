package vn.hp.anhthe.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Gọi Gemini để sửa ảnh. Chỉ dùng khi người dùng nhập API key. */
object Gemini {
    private const val KEEP = " Keep the person's face, identity, facial features, skin tone, hairstyle and expression exactly the same. " +
        "Front-facing portrait, photorealistic, natural lighting. Return only the edited image."

    val ENHANCE = "Restore and enhance this portrait photo: remove noise, blur, scratches and compression artifacts, " +
        "improve sharpness and lighting, correct white balance." + KEEP
    val SUIT_MEN = "Dress this person in a dark navy business suit with a white shirt and a dark tie, " +
        "fitted naturally to the neck and shoulders." + KEEP
    val SHIRT_MEN = "Dress this person in a crisp white collared dress shirt, fitted naturally to the neck and shoulders." + KEEP
    val BLOUSE_WOMEN = "Dress this woman in an elegant white collared blouse with a dark blazer, " +
        "fitted naturally to the neck and shoulders." + KEEP
    val AO_DAI = "Dress this woman in a traditional white Vietnamese ao dai with a high mandarin collar." + KEEP
    val KIDS = "Dress this child in a white school shirt with a collar." + KEEP

    suspend fun edit(apiKey: String, model: String, src: Bitmap, prompt: String): Bitmap = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw IOException("Chưa nhập API key trong Cài đặt")
        val img = ImageIO.scaleToMax(src, 1536)
        val bos = ByteArrayOutputStream()
        img.compress(Bitmap.CompressFormat.JPEG, 92, bos)
        val b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray()
                .put(JSONObject().put("text", prompt))
                .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", b64))))))
            .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("TEXT").put("IMAGE")))

        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 150_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrNull() ?: text.take(300)
                throw IOException("Gemini lỗi $code: $msg")
            }
            val json = JSONObject(text)
            val cands = json.optJSONArray("candidates") ?: throw IOException("AI không trả về kết quả (có thể bị chặn bởi bộ lọc an toàn)")
            var reply = ""
            for (i in 0 until cands.length()) {
                val parts = cands.getJSONObject(i).optJSONObject("content")?.optJSONArray("parts") ?: continue
                for (j in 0 until parts.length()) {
                    val p = parts.getJSONObject(j)
                    val data = (p.optJSONObject("inlineData") ?: p.optJSONObject("inline_data"))?.optString("data")
                    if (!data.isNullOrEmpty()) {
                        val bytes = Base64.decode(data, Base64.DEFAULT)
                        val out = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            ?: throw IOException("Ảnh AI trả về bị lỗi")
                        return@withContext ImageIO.ensureArgb(out)
                    }
                    reply += p.optString("text")
                }
            }
            throw IOException("AI không trả ảnh. ${reply.take(200)}")
        } finally {
            conn.disconnect()
        }
    }
}

package vn.hp.anhthe.engine

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Nhật ký lỗi: ghi mọi lỗi + crash vào file, gửi lên GitHub Issues của repo
 * (tự động nếu có token, nếu không thì mở trang tạo issue đã điền sẵn).
 */
object ErrorLog {
    private fun file(ctx: Context) = File(ctx.filesDir, "errors.log")
    private fun crashFlag(ctx: Context) = File(ctx.filesDir, "crash.flag")
    private fun sentMark(ctx: Context) = File(ctx.filesDir, "errors.sent")

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                log(app, "CRASH (luồng ${t.name})", e)
                crashFlag(app).writeText(e.toString())
            }
            prev?.uncaughtException(t, e)
        }
    }

    @Synchronized
    fun log(ctx: Context, where: String, e: Throwable) {
        runCatching {
            val sw = StringWriter()
            e.printStackTrace(PrintWriter(sw))
            val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val f = file(ctx)
            if (f.length() > 300_000) f.writeText(f.readText().takeLast(150_000))
            f.appendText("\n=== $time · $where ===\n${sw.toString().take(6000)}\n")
        }
    }

    fun hasCrash(ctx: Context) = crashFlag(ctx).exists()
    fun crashSummary(ctx: Context) = runCatching { crashFlag(ctx).readText() }.getOrDefault("")
    fun clearCrash(ctx: Context) { crashFlag(ctx).delete() }

    /** Phần nhật ký chưa gửi. */
    fun unsent(ctx: Context): String {
        val f = file(ctx)
        if (!f.exists()) return ""
        val sentAt = runCatching { sentMark(ctx).readText().toLong() }.getOrDefault(0L)
        val all = f.readText()
        return if (sentAt in 1..all.length.toLong()) all.substring(sentAt.toInt()) else all
    }

    private fun markSent(ctx: Context) {
        sentMark(ctx).writeText(file(ctx).let { if (it.exists()) it.readText().length else 0 }.toString())
    }

    fun deviceInfo(ctx: Context): String {
        val v = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
        return "- App: Ảnh Thẻ HP v$v\n- Máy: ${Build.MANUFACTURER} ${Build.MODEL}\n- Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
    }

    fun buildBody(ctx: Context, note: String): String {
        val log = unsent(ctx).takeLast(50_000).ifBlank { "(không có lỗi mới)" }
        return "### Thiết bị\n${deviceInfo(ctx)}\n\n### Ghi chú\n${note.ifBlank { "(không)" }}\n\n### Nhật ký lỗi\n```\n$log\n```"
    }

    /** Gửi thẳng lên GitHub Issues bằng token. Trả về link issue. */
    suspend fun sendWithToken(ctx: Context, token: String, title: String, note: String): String = withContext(Dispatchers.IO) {
        val body = JSONObject().put("title", title).put("body", buildBody(ctx, note))
            .put("labels", JSONArray().put("bao-loi"))
        val c = URL("https://api.github.com/repos/$REPO/issues").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.connectTimeout = 15_000; c.readTimeout = 20_000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("Authorization", "Bearer ${token.trim()}")
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        try {
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw java.io.IOException("GitHub lỗi $code: ${runCatching { JSONObject(txt).getString("message") }.getOrDefault(txt.take(200))}")
            markSent(ctx)
            JSONObject(txt).optString("html_url")
        } finally {
            c.disconnect()
        }
    }

    /** Không có token: link mở trang tạo issue đã điền sẵn (đăng nhập GitHub rồi bấm Submit). */
    fun issueUrl(ctx: Context, title: String, note: String): String {
        val body = buildBody(ctx, note).let { if (it.length > 6000) it.take(5900) + "\n…(đã cắt bớt)\n```" else it }
        markSent(ctx)
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        return "https://github.com/$REPO/issues/new?labels=bao-loi&title=${enc(title)}&body=${enc(body)}"
    }
}

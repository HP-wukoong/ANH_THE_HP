package vn.hp.anhthe.engine

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

const val REPO = "HP-wukoong/ANH_THE_HP"

/** Trạng thái cập nhật hiển thị trên giao diện. */
sealed class UpdateState {
    data object Idle : UpdateState()
    data object Checking : UpdateState()
    data class Available(val r: Updater.Release) : UpdateState()
    data class Downloading(val r: Updater.Release, val done: Long, val total: Long) : UpdateState()
    data class Installing(val r: Updater.Release, val progress: Float) : UpdateState()
    data object WaitingConfirm : UpdateState()
    data class Failed(val msg: String) : UpdateState()
    data object UpToDate : UpdateState()
}

object Updater {
    class Release(val tag: String, val code: Int, val title: String, val notes: String, val url: String, val size: Long)

    var state by mutableStateOf<UpdateState>(UpdateState.Idle)

    fun currentCode(ctx: Context): Long =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (c.responseCode != 200) return@withContext null
            val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val tag = o.getString("tag_name")
            val assets = o.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".apk")) {
                    return@withContext Release(
                        tag, tag.substringAfterLast('.').toIntOrNull() ?: 0, o.optString("name", tag),
                        o.optString("body", ""), a.getString("browser_download_url"), a.optLong("size", 0)
                    )
                }
            }
            null
        } finally {
            c.disconnect()
        }
    }

    /** Kiểm tra; quiet = không báo "đã mới nhất". */
    suspend fun check(ctx: Context, quiet: Boolean) {
        if (state is UpdateState.Downloading || state is UpdateState.Installing) return
        if (!quiet) state = UpdateState.Checking
        state = try {
            val r = latest()
            when {
                r == null -> if (quiet) UpdateState.Idle else UpdateState.Failed("Không đọc được thông tin bản mới")
                r.code > currentCode(ctx) -> UpdateState.Available(r)
                else -> if (quiet) UpdateState.Idle else UpdateState.UpToDate
            }
        } catch (e: Exception) {
            if (quiet) UpdateState.Idle else UpdateState.Failed("Không kết nối được GitHub: ${e.message}")
        }
    }

    suspend fun downloadAndInstall(ctx: Context, r: Release) {
        try {
            val f = download(ctx, r)
            install(ctx, f, r)
        } catch (e: Exception) {
            ErrorLog.log(ctx, "Cập nhật", e)
            state = UpdateState.Failed(e.message ?: "Lỗi cập nhật")
        }
    }

    private suspend fun download(ctx: Context, r: Release): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "update").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "AnhTheHP-${r.tag}.apk")
        var url = URL(r.url)
        var conn: HttpURLConnection
        var hops = 0
        while (true) {
            conn = url.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15_000; conn.readTimeout = 30_000
            val code = conn.responseCode
            if (code in 300..399 && hops < 5) {
                url = URL(url, conn.getHeaderField("Location")); conn.disconnect(); hops++; continue
            }
            if (code != 200) throw IOException("Tải bản mới lỗi HTTP $code")
            break
        }
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: r.size
        var done = 0L
        var last = 0L
        conn.inputStream.use { input ->
            f.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (done - last > 128 * 1024 || done == total) {
                        last = done
                        withContext(Dispatchers.Main) { state = UpdateState.Downloading(r, done, total) }
                    }
                }
            }
        }
        conn.disconnect()
        if (total > 0 && done < total) throw IOException("Tải chưa đủ dữ liệu, thử lại")
        f
    }

    private suspend fun install(ctx: Context, f: File, r: Release) = withContext(Dispatchers.IO) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            setSize(f.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            val total = f.length().toFloat()
            var done = 0L
            s.openWrite("base.apk", 0, f.length()).use { out ->
                f.inputStream().use { input ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        s.setStagingProgress(done / total)
                        withContext(Dispatchers.Main) { state = UpdateState.Installing(r, done / total) }
                    }
                }
                s.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pending = PendingIntent.getBroadcast(ctx, id, Intent(ctx, UpdateReceiver::class.java), flags)
            withContext(Dispatchers.Main) { state = UpdateState.WaitingConfirm }
            s.commit(pending.intentSender)
        }
    }
}

/** Nhận kết quả cài đặt từ hệ thống. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                Updater.state = UpdateState.WaitingConfirm
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.state = UpdateState.Idle
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "mã $status"
                val hint = if (status == PackageInstaller.STATUS_FAILURE_CONFLICT || msg.contains("signature", true))
                    " – bản đang cài ký bằng khoá khác, hãy gỡ app rồi cài bản mới một lần" else ""
                Updater.state = UpdateState.Failed("Cài đặt không thành công: $msg$hint")
                ErrorLog.log(ctx, "Cài cập nhật", RuntimeException("status=$status $msg"))
            }
        }
    }
}

package vn.hp.anhthe.engine

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Một cỡ ảnh thẻ.
 * headRatio: chiều cao đầu (đỉnh đầu → cằm) / chiều cao ảnh.
 * topRatio : khoảng trống phía trên đỉnh đầu / chiều cao ảnh.
 * pxW/pxH  : cỡ theo pixel (cho các mẫu nộp online), 0 = tính theo mm × DPI.
 */
data class PhotoSpec(
    val id: String,
    val name: String,
    val group: String,
    val widthMm: Float,
    val heightMm: Float,
    val headRatio: Float = 0.60f,
    val topRatio: Float = 0.10f,
    val note: String = "",
    val bg: Int = 0xFFFFFFFF.toInt(),
    val pxW: Int = 0,
    val pxH: Int = 0,
    val dpi: Int = 0,
    val country: String? = null,
    val homePos: Int = 0,
) {
    val label: String get() = if (pxW > 0) "$pxW × $pxH px" else "${fmt(widthMm)} × ${fmt(heightMm)} mm"
    val shortLabel: String get() = if (pxW > 0) "${pxW}x$pxH" else "${fmt(widthMm / 10f)}x${fmt(heightMm / 10f)}"

    /** Cỡ ảnh xuất theo pixel. */
    fun outWidth(userDpi: Int): Int = if (pxW > 0) pxW else (widthMm / 25.4f * userDpi).toInt()

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("group", group).put("w", widthMm.toDouble()).put("h", heightMm.toDouble())
        .put("head", headRatio.toDouble()).put("top", topRatio.toDouble()).put("bg", bg)
        .put("pxW", pxW).put("pxH", pxH)

    companion object {
        fun fmt(v: Float): String =
            if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v).trimEnd('0').trimEnd('.')

        fun fromJson(o: JSONObject) = PhotoSpec(
            id = o.getString("id"), name = o.getString("name"), group = o.optString("group", Specs.CUSTOM),
            widthMm = o.getDouble("w").toFloat(), heightMm = o.getDouble("h").toFloat(),
            headRatio = o.optDouble("head", 0.6).toFloat(), topRatio = o.optDouble("top", 0.1).toFloat(),
            bg = o.optInt("bg", 0xFFFFFFFF.toInt()), pxW = o.optInt("pxW", 0), pxH = o.optInt("pxH", 0),
        )
    }
}

object Specs {
    const val VN = "Việt Nam"
    const val COMMON = "Chung"
    const val IDCARD = "Thẻ căn cước"
    const val PASSPORT = "Hộ chiếu"
    const val VISA = "Thị thực"
    const val OTHER = "Khác"
    const val SOCIAL = "Mạng xã hội"
    const val CUSTOM = "Tự tạo"
    val groups = listOf(VN, COMMON, IDCARD, PASSPORT, VISA, OTHER, SOCIAL, CUSTOM)

    private const val W = 0xFFFFFFFF.toInt()
    private const val B = 0xFF428EDA.toInt()

    private fun s(id: String, name: String, w: Float, h: Float, head: Float, top: Float, note: String = "", bg: Int = W) =
        PhotoSpec(id, name, VN, w, h, head, top, note, bg, country = "VN")

    /** Nhóm Việt Nam dùng nhiều. */
    private val vietnam = listOf(
        s("vn_3x4", "Ảnh thẻ 3x4", 30f, 40f, 0.60f, 0.10f, "Hồ sơ, bằng cấp, lý lịch"),
        s("vn_4x6", "Ảnh thẻ 4x6", 40f, 60f, 0.55f, 0.11f, "Hồ sơ, giấy tờ"),
        s("vn_2x3", "Ảnh thẻ 2x3", 20f, 30f, 0.58f, 0.10f, "Thẻ học sinh, nhân viên"),
        s("vn_3_5x4_5", "Ảnh 3.5x4.5", 35f, 45f, 0.70f, 0.08f),
        s("id_vn", "Căn cước Việt Nam", 30f, 40f, 0.62f, 0.09f),
        s("pp_vn", "Hộ chiếu Việt Nam", 40f, 60f, 0.58f, 0.09f, "Nền trắng, đầu trần, không đeo kính"),
        s("gplx_vn", "Hồ sơ học lái xe (GPLX)", 30f, 40f, 0.60f, 0.10f, "Kiểm tra màu nền theo yêu cầu nơi nộp"),
        s("vs_vn", "Thị thực Việt Nam", 40f, 60f, 0.56f, 0.10f),
    )

    var loaded: List<PhotoSpec> = emptyList()
        private set
    var countries: Map<String, String> = emptyMap()
        private set

    val builtIn: List<PhotoSpec> get() = vietnam + loaded

    /** Nạp 521 cỡ từ assets/specs.json (gọi một lần khi mở app). */
    fun init(ctx: Context) {
        if (loaded.isNotEmpty()) return
        try {
            val o = JSONObject(ctx.assets.open("specs.json").bufferedReader().use { it.readText() })
            val arr = o.getJSONArray("specs")
            loaded = (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                val px = j.optJSONArray("px")
                PhotoSpec(
                    id = j.getString("id"), name = j.getString("n"), group = j.getString("g"),
                    widthMm = j.getDouble("w").toFloat(), heightMm = j.getDouble("h").toFloat(),
                    headRatio = j.getDouble("hd").toFloat(), topRatio = j.getDouble("tp").toFloat(),
                    bg = (0xFF000000 or j.getString("bg").toLong(16)).toInt(),
                    pxW = px?.getInt(0) ?: 0, pxH = px?.getInt(1) ?: 0,
                    dpi = j.optInt("dpi", 300), country = j.optString("c").ifEmpty { null },
                    homePos = j.optInt("home", 0),
                )
            }
            val c = o.getJSONObject("countries")
            countries = c.keys().asSequence().associateWith { c.getString(it) }
                .toList().sortedBy { it.second }.toMap()
        } catch (e: Exception) {
            ErrorLog.log(ctx, "Nạp danh sách cỡ ảnh", e)
        }
    }

    /** Định dạng hiện ở trang chủ (giống app gốc) + nhóm Việt Nam. */
    val home: List<PhotoSpec> get() = vietnam.take(4) + loaded.filter { it.homePos > 0 }.sortedBy { it.homePos }

    fun all(custom: List<PhotoSpec>) = builtIn + custom
    fun find(id: String?, custom: List<PhotoSpec>) = all(custom).firstOrNull { it.id == id }

    fun parseCustom(json: String?): List<PhotoSpec> = try {
        val a = JSONArray(json ?: "[]")
        (0 until a.length()).map { PhotoSpec.fromJson(a.getJSONObject(it)).copy(group = CUSTOM) }
    } catch (_: Exception) {
        emptyList()
    }

    fun customToJson(list: List<PhotoSpec>): String =
        JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()
}

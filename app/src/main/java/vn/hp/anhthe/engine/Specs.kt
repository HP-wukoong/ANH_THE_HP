package vn.hp.anhthe.engine

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Một cỡ ảnh thẻ.
 * headRatio: chiều cao đầu (đỉnh đầu → cằm) / chiều cao ảnh.
 * topRatio : khoảng trống phía trên đỉnh đầu / chiều cao ảnh.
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
) {
    val label: String get() = "${fmt(widthMm)} × ${fmt(heightMm)} mm"

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("w", widthMm.toDouble()).put("h", heightMm.toDouble())
        .put("head", headRatio.toDouble()).put("top", topRatio.toDouble())

    companion object {
        fun fmt(v: Float): String =
            if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v)

        fun fromJson(o: JSONObject) = PhotoSpec(
            id = o.getString("id"), name = o.getString("name"), group = Specs.CUSTOM,
            widthMm = o.getDouble("w").toFloat(), heightMm = o.getDouble("h").toFloat(),
            headRatio = o.optDouble("head", 0.6).toFloat(), topRatio = o.optDouble("top", 0.1).toFloat(),
        )
    }
}

object Specs {
    const val CUSTOM = "Tự tạo"
    private const val VN = "Việt Nam"
    private const val VISA = "Hộ chiếu & Visa"

    val builtIn: List<PhotoSpec> = listOf(
        PhotoSpec("vn_3x4", "Ảnh thẻ 3x4", VN, 30f, 40f, 0.58f, 0.10f, "Hồ sơ, bằng cấp, CV"),
        PhotoSpec("vn_4x6", "Ảnh thẻ 4x6", VN, 40f, 60f, 0.52f, 0.11f, "Hồ sơ, giấy tờ"),
        PhotoSpec("vn_2x3", "Ảnh thẻ 2x3", VN, 20f, 30f, 0.55f, 0.10f, "Thẻ học sinh, thẻ nhân viên"),
        PhotoSpec("vn_3_5x4_5", "Ảnh 3.5x4.5", VN, 35f, 45f, 0.70f, 0.08f),
        PhotoSpec("vn_passport", "Hộ chiếu Việt Nam", VN, 40f, 60f, 0.60f, 0.09f, "Nền trắng, đầu để trần, không đeo kính"),
        PhotoSpec("vn_5x5", "Ảnh 5x5", VN, 50f, 50f, 0.60f, 0.12f),
        PhotoSpec("us", "Mỹ (Hộ chiếu / Visa)", VISA, 51f, 51f, 0.60f, 0.10f, "2 × 2 inch, nền trắng"),
        PhotoSpec("schengen", "Schengen (châu Âu)", VISA, 35f, 45f, 0.75f, 0.07f),
        PhotoSpec("uk", "Anh (UK)", VISA, 35f, 45f, 0.70f, 0.08f),
        PhotoSpec("de", "Đức", VISA, 35f, 45f, 0.75f, 0.07f),
        PhotoSpec("fr", "Pháp", VISA, 35f, 45f, 0.75f, 0.07f),
        PhotoSpec("cn", "Trung Quốc", VISA, 33f, 48f, 0.64f, 0.08f),
        PhotoSpec("jp", "Nhật Bản", VISA, 35f, 45f, 0.76f, 0.07f),
        PhotoSpec("kr", "Hàn Quốc", VISA, 35f, 45f, 0.75f, 0.08f),
        PhotoSpec("tw", "Đài Loan", VISA, 35f, 45f, 0.76f, 0.07f),
        PhotoSpec("sg", "Singapore", VISA, 35f, 45f, 0.75f, 0.08f),
        PhotoSpec("my", "Malaysia", VISA, 35f, 50f, 0.65f, 0.09f),
        PhotoSpec("th", "Thái Lan", VISA, 35f, 45f, 0.72f, 0.08f),
        PhotoSpec("au", "Úc", VISA, 35f, 45f, 0.75f, 0.07f),
        PhotoSpec("nz", "New Zealand", VISA, 35f, 45f, 0.75f, 0.07f),
        PhotoSpec("ca", "Canada", VISA, 50f, 70f, 0.48f, 0.10f),
        PhotoSpec("in", "Ấn Độ", VISA, 51f, 51f, 0.62f, 0.10f),
        PhotoSpec("ru", "Nga", VISA, 35f, 45f, 0.75f, 0.07f),
        PhotoSpec("ae", "UAE", VISA, 43f, 55f, 0.70f, 0.08f),
        PhotoSpec("sa", "Ả Rập Xê Út", VISA, 40f, 60f, 0.58f, 0.10f),
    )

    fun all(custom: List<PhotoSpec>) = builtIn + custom
    fun find(id: String?, custom: List<PhotoSpec>) = all(custom).firstOrNull { it.id == id }

    fun parseCustom(json: String?): List<PhotoSpec> = try {
        val a = JSONArray(json ?: "[]")
        (0 until a.length()).map { PhotoSpec.fromJson(a.getJSONObject(it)) }
    } catch (_: Exception) {
        emptyList()
    }

    fun customToJson(list: List<PhotoSpec>): String =
        JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()
}

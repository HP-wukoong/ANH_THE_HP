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
    val bg: Int = 0xFFFFFFFF.toInt(),
) {
    val label: String get() = "${fmt(widthMm)} × ${fmt(heightMm)} mm"
    val shortLabel: String get() = "${fmt(widthMm / 10f)}x${fmt(heightMm / 10f)}"

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("group", group).put("w", widthMm.toDouble()).put("h", heightMm.toDouble())
        .put("head", headRatio.toDouble()).put("top", topRatio.toDouble())

    companion object {
        fun fmt(v: Float): String =
            if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v).trimEnd('0').trimEnd('.')

        fun fromJson(o: JSONObject) = PhotoSpec(
            id = o.getString("id"), name = o.getString("name"), group = o.optString("group", Specs.CUSTOM),
            widthMm = o.getDouble("w").toFloat(), heightMm = o.getDouble("h").toFloat(),
            headRatio = o.optDouble("head", 0.6).toFloat(), topRatio = o.optDouble("top", 0.1).toFloat(),
        )
    }
}

object Specs {
    const val COMMON = "Chung"
    const val IDCARD = "Thẻ căn cước"
    const val PASSPORT = "Hộ chiếu"
    const val VISA = "Thị thực"
    const val OTHER = "Khác"
    const val CUSTOM = "Tự tạo"
    val groups = listOf(COMMON, IDCARD, PASSPORT, VISA, OTHER, CUSTOM)

    private const val W = 0xFFFFFFFF.toInt()
    private const val B = 0xFF2D7FE0.toInt()
    private const val G = 0xFFE4E6E9.toInt()

    private fun s(id: String, name: String, g: String, w: Float, h: Float, head: Float, top: Float, note: String = "", bg: Int = W) =
        PhotoSpec(id, name, g, w, h, head, top, note, bg)

    val builtIn: List<PhotoSpec> = listOf(
        // Chung
        s("vn_3x4", "Ảnh thẻ 3x4", COMMON, 30f, 40f, 0.58f, 0.10f, "Hồ sơ, bằng cấp, lý lịch"),
        s("vn_4x6", "Ảnh thẻ 4x6", COMMON, 40f, 60f, 0.52f, 0.11f, "Hồ sơ, giấy tờ"),
        s("vn_2x3", "Ảnh thẻ 2x3", COMMON, 20f, 30f, 0.55f, 0.10f, "Thẻ học sinh, nhân viên"),
        s("vn_3_5x4_5", "Ảnh 3.5x4.5", COMMON, 35f, 45f, 0.70f, 0.08f),
        s("vn_2_5x3_5", "Ảnh 2.5x3.5", COMMON, 25f, 35f, 0.62f, 0.09f),
        s("vn_5x5", "Ảnh 5x5", COMMON, 50f, 50f, 0.60f, 0.12f),
        s("in_2x2", "Ảnh 2x2 inch", COMMON, 50.8f, 50.8f, 0.60f, 0.10f),
        s("cv", "Ảnh CV / hồ sơ xin việc", COMMON, 35f, 45f, 0.62f, 0.10f, bg = G),
        // Thẻ căn cước
        s("id_vn", "Căn cước Việt Nam", IDCARD, 30f, 40f, 0.62f, 0.09f),
        s("id_vn_4x6", "Hồ sơ căn cước (4x6)", IDCARD, 40f, 60f, 0.55f, 0.10f),
        s("id_cn", "Thẻ ID Trung Quốc", IDCARD, 26f, 32f, 0.66f, 0.08f),
        s("id_tw", "Thẻ ID Đài Loan", IDCARD, 35f, 45f, 0.76f, 0.07f),
        s("id_sg", "Thẻ ID Singapore", IDCARD, 35f, 45f, 0.75f, 0.08f),
        s("id_ph", "Thẻ ID Philippines", IDCARD, 35f, 45f, 0.72f, 0.08f),
        s("id_de", "Thẻ ID Đức", IDCARD, 35f, 45f, 0.75f, 0.07f),
        s("id_fr", "Thẻ ID Pháp", IDCARD, 35f, 45f, 0.75f, 0.07f),
        // Hộ chiếu
        s("pp_vn", "Hộ chiếu Việt Nam", PASSPORT, 40f, 60f, 0.60f, 0.09f, "Nền trắng, đầu trần, không đeo kính"),
        s("pp_vn_us", "Hộ chiếu Việt Nam (tại Mỹ)", PASSPORT, 50.8f, 50.8f, 0.60f, 0.10f),
        s("pp_us", "Hộ chiếu Mỹ", PASSPORT, 50.8f, 50.8f, 0.60f, 0.10f, "2x2 inch"),
        s("pp_uk", "Hộ chiếu Anh", PASSPORT, 35f, 45f, 0.70f, 0.08f, bg = G),
        s("pp_schengen", "Hộ chiếu châu Âu (35x45)", PASSPORT, 35f, 45f, 0.75f, 0.07f),
        s("pp_cn", "Hộ chiếu Trung Quốc", PASSPORT, 33f, 48f, 0.64f, 0.08f),
        s("pp_jp", "Hộ chiếu Nhật Bản", PASSPORT, 35f, 45f, 0.76f, 0.07f),
        s("pp_kr", "Hộ chiếu Hàn Quốc", PASSPORT, 35f, 45f, 0.75f, 0.08f),
        s("pp_au", "Hộ chiếu Úc", PASSPORT, 35f, 45f, 0.75f, 0.07f),
        s("pp_ca", "Hộ chiếu Canada", PASSPORT, 50f, 70f, 0.48f, 0.10f),
        s("pp_in", "Hộ chiếu Ấn Độ", PASSPORT, 35f, 45f, 0.75f, 0.07f),
        s("pp_ru", "Hộ chiếu Nga", PASSPORT, 35f, 45f, 0.75f, 0.07f),
        // Thị thực
        s("vs_vn", "Thị thực Việt Nam", VISA, 40f, 60f, 0.58f, 0.10f),
        s("vs_us", "Visa Mỹ", VISA, 50.8f, 50.8f, 0.60f, 0.10f),
        s("vs_schengen", "Visa Schengen", VISA, 35f, 45f, 0.75f, 0.07f),
        s("vs_uk", "Visa Anh", VISA, 35f, 45f, 0.70f, 0.08f),
        s("vs_cn", "Visa Trung Quốc", VISA, 33f, 48f, 0.64f, 0.08f),
        s("vs_jp", "Visa Nhật Bản", VISA, 45f, 45f, 0.65f, 0.10f),
        s("vs_kr", "Visa Hàn Quốc", VISA, 35f, 45f, 0.75f, 0.08f),
        s("vs_tw", "Visa Đài Loan", VISA, 35f, 45f, 0.76f, 0.07f),
        s("vs_th", "Visa Thái Lan", VISA, 35f, 45f, 0.72f, 0.08f),
        s("vs_sg", "Visa Singapore", VISA, 35f, 45f, 0.75f, 0.08f),
        s("vs_my", "Visa Malaysia", VISA, 35f, 50f, 0.65f, 0.09f),
        s("vs_au", "Visa Úc", VISA, 35f, 45f, 0.75f, 0.07f),
        s("vs_ca", "Visa Canada", VISA, 35f, 45f, 0.75f, 0.07f),
        s("vs_in", "Visa Ấn Độ", VISA, 50.8f, 50.8f, 0.62f, 0.10f),
        s("vs_ru", "Visa Nga", VISA, 35f, 45f, 0.75f, 0.07f),
        s("vs_ae", "Visa UAE", VISA, 43f, 55f, 0.70f, 0.08f),
        s("vs_sa", "Visa Ả Rập Xê Út", VISA, 40f, 60f, 0.58f, 0.10f),
        // Khác
        s("gplx_vn", "Hồ sơ học lái xe (GPLX)", OTHER, 30f, 40f, 0.58f, 0.10f, "Kiểm tra màu nền theo yêu cầu nơi nộp"),
        s("gplx_qt", "Bằng lái quốc tế (IDP)", OTHER, 35f, 45f, 0.70f, 0.08f),
        s("apec_vn", "Thẻ APEC Việt Nam", OTHER, 35f, 45f, 0.70f, 0.08f),
        s("jlpt", "Thi tiếng Nhật JLPT", OTHER, 30f, 40f, 0.62f, 0.10f),
        s("topik", "Thi tiếng Hàn TOPIK", OTHER, 30f, 40f, 0.62f, 0.10f),
        s("hsk", "Thi tiếng Trung HSK", OTHER, 33f, 48f, 0.62f, 0.08f),
        s("kr_alien", "Thẻ người nước ngoài Hàn Quốc", OTHER, 35f, 45f, 0.75f, 0.08f),
        s("jp_residence", "Thẻ cư trú Nhật Bản", OTHER, 30f, 40f, 0.65f, 0.09f),
    )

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

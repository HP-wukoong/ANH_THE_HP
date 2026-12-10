package vn.hp.anhthe.engine

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("anhthe", Context.MODE_PRIVATE)

    var apiKey: String
        get() = sp.getString("apiKey", "") ?: ""
        set(v) = sp.edit().putString("apiKey", v.trim()).apply()

    var model: String
        get() = sp.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(v) = sp.edit().putString("model", v.trim().ifEmpty { DEFAULT_MODEL }).apply()

    var dpi: Int
        get() = sp.getInt("dpi", 600)
        set(v) = sp.edit().putInt("dpi", v).apply()

    var specId: String?
        get() = sp.getString("specId", "vn_3x4")
        set(v) = sp.edit().putString("specId", v).apply()

    var customSpecs: String?
        get() = sp.getString("customSpecs", "[]")
        set(v) = sp.edit().putString("customSpecs", v).apply()

    var bgColor: Int
        get() = sp.getInt("bgColor", 0xFFFFFFFF.toInt())
        set(v) = sp.edit().putInt("bgColor", v).apply()

    var shirtGroup: String
        get() = sp.getString("shirtGroup", "Nam") ?: "Nam"
        set(v) = sp.edit().putString("shirtGroup", v).apply()

    /** Mức làm đẹp yêu thích: smooth, whiten, brightness, contrast, saturation, sharpen */
    var beauty: FloatArray
        get() {
            val s = sp.getString("beauty2", null) ?: return floatArrayOf(0.2f, 0.08f, 0f, 0f, 0f, 0.3f)
            return s.split(",").mapNotNull { it.toFloatOrNull() }.toFloatArray()
                .takeIf { it.size == 6 } ?: floatArrayOf(0.2f, 0.08f, 0f, 0f, 0f, 0.3f)
        }
        set(v) = sp.edit().putString("beauty2", v.joinToString(",")).apply()

    /** Chỉnh áo đã nhớ cho từng mẫu: scale, width, dy, dx */
    fun shirtAdjust(id: String): FloatArray? =
        sp.getString("shirt_$id", null)?.split(",")?.mapNotNull { it.toFloatOrNull() }
            ?.toFloatArray()?.takeIf { it.size == 4 }

    fun setShirtAdjust(id: String, v: FloatArray) =
        sp.edit().putString("shirt_$id", v.joinToString(",")).apply()

    /** Các cỡ ảnh dùng gần đây (mới nhất trước) */
    var recentSpecs: List<String>
        get() = (sp.getString("recentSpecs", "") ?: "").split(",").filter { it.isNotBlank() }
        set(v) = sp.edit().putString("recentSpecs", v.take(8).joinToString(",")).apply()

    var autoCapture: Boolean
        get() = sp.getBoolean("autoCapture", false)
        set(v) = sp.edit().putBoolean("autoCapture", v).apply()

    var backCamera: Boolean
        get() = sp.getBoolean("backCamera", false)
        set(v) = sp.edit().putBoolean("backCamera", v).apply()

    var guideShown: Boolean
        get() = sp.getBoolean("guideShown", false)
        set(v) = sp.edit().putBoolean("guideShown", v).apply()

    var githubToken: String
        get() = sp.getString("githubToken", "") ?: ""
        set(v) = sp.edit().putString("githubToken", v.trim()).apply()

    var fx: Boolean
        get() = sp.getBoolean("fx", true)
        set(v) = sp.edit().putBoolean("fx", v).apply()

    companion object {
        const val DEFAULT_MODEL = "gemini-2.5-flash-image"
    }
}

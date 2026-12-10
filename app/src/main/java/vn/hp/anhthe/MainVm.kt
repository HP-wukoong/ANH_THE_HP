package vn.hp.anhthe

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import vn.hp.anhthe.engine.Analysis
import vn.hp.anhthe.engine.Analyzer
import vn.hp.anhthe.engine.EditParams
import vn.hp.anhthe.engine.Gemini
import vn.hp.anhthe.engine.ImageIO
import vn.hp.anhthe.engine.PhotoSpec
import vn.hp.anhthe.engine.Prefs
import vn.hp.anhthe.engine.PrintSheet
import vn.hp.anhthe.engine.Renderer
import vn.hp.anhthe.engine.SheetOpts
import vn.hp.anhthe.engine.Shirt
import vn.hp.anhthe.engine.Shirts
import vn.hp.anhthe.engine.Specs
import kotlin.math.roundToInt

enum class Screen { Home, Sizes, Editor, Print, Settings }

class MainVm(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    private val ctx get() = getApplication<Application>()

    var screen by mutableStateOf(Screen.Home)
    var sizesFrom = Screen.Home
    var customSpecs by mutableStateOf(Specs.parseCustom(prefs.customSpecs))
    var spec by mutableStateOf(Specs.find(prefs.specId, customSpecs) ?: Specs.builtIn[0])
        private set
    var params by mutableStateOf(defaultParams())
        private set
    var preview by mutableStateOf<Bitmap?>(null)
        private set
    var busy by mutableStateOf<String?>(null)
    var toast by mutableStateOf<String?>(null)
    var shirts by mutableStateOf(Shirts.list(app))
        private set
    var shirtGroup by mutableStateOf(prefs.shirtGroup)
    var showGuides by mutableStateOf(false)
    var hasFace by mutableStateOf(true)
        private set
    var aiApplied by mutableStateOf(false)
        private set

    // Màn in
    var sheet by mutableStateOf(SheetOpts())
    var sheetPreview by mutableStateOf<Bitmap?>(null)
        private set
    var sheetInfo by mutableStateOf("")
        private set
    private var finalPhoto: Bitmap? = null

    private var original: Bitmap? = null
    private var src: Bitmap? = null
    private var analysis: Analysis? = null
    private var cut: Bitmap? = null
    private var cutEdge = Float.NaN
    private var previewJob: Job? = null
    private val renderLock = Mutex()

    private fun defaultParams(): EditParams {
        val b = prefs.beauty
        return EditParams(
            spec = spec, bgColor = prefs.bgColor,
            smooth = b[0], whiten = b[1], brightness = b[2], contrast = b[3], saturation = b[4], sharpen = b[5],
        )
    }

    fun go(s: Screen) { screen = s }

    fun openSizes(from: Screen) { sizesFrom = from; screen = Screen.Sizes }

    fun pickSpec(s: PhotoSpec) {
        spec = s
        prefs.specId = s.id
        params = params.copy(spec = s)
        requestPreview()
        if (screen == Screen.Sizes) screen = sizesFrom
    }

    fun addCustomSpec(name: String, w: Float, h: Float, head: Float) {
        val s = PhotoSpec("c_${System.currentTimeMillis()}", name.ifBlank { "Cỡ ${PhotoSpec.fmt(w)}x${PhotoSpec.fmt(h)}" },
            Specs.CUSTOM, w, h, head, 0.10f)
        customSpecs = customSpecs + s
        prefs.customSpecs = Specs.customToJson(customSpecs)
        pickSpec(s)
    }

    fun deleteCustomSpec(s: PhotoSpec) {
        customSpecs = customSpecs - s
        prefs.customSpecs = Specs.customToJson(customSpecs)
        if (spec.id == s.id) { spec = Specs.builtIn[0]; params = params.copy(spec = spec) }
    }

    // ---------- Ảnh nguồn ----------

    fun loadImage(uri: Uri) {
        viewModelScope.launch {
            busy = "Đang nhận diện khuôn mặt và tách nền…"
            try {
                val b = withContext(Dispatchers.IO) { ImageIO.load(ctx, uri, 2000) }
                original = b
                aiApplied = false
                setSource(b)
                params = params.copy(spec = spec, zoom = 1f, rotate = 0f, dx = 0f, dy = 0f)
                screen = Screen.Editor
                requestPreview()
            } catch (e: Exception) {
                toast = "Không mở được ảnh: ${e.message}"
            } finally {
                busy = null
            }
        }
    }

    private suspend fun setSource(b: Bitmap) {
        b.setHasMipMap(true)
        val a = withContext(Dispatchers.Default) { Analyzer.analyze(b) }
        renderLock.withLock {
            src = b
            analysis = a
            cut = null
            cutEdge = Float.NaN
        }
        hasFace = a.hasFace
        if (!a.hasFace) toast = "Không tìm thấy khuôn mặt – hãy kéo/phóng ảnh để căn tay"
        if (a.mask == null) toast = "Không tách được nền – vẫn có thể căn cỡ và in"
    }

    // ---------- Chỉnh sửa ----------

    fun update(f: (EditParams) -> EditParams) {
        params = f(params)
        requestPreview()
    }

    fun gesture(panX: Float, panY: Float, zoom: Float, rot: Float) = update {
        it.copy(
            dx = (it.dx + panX).coerceIn(-0.6f, 0.6f),
            dy = (it.dy + panY).coerceIn(-0.6f, 0.6f),
            zoom = (it.zoom * zoom).coerceIn(0.4f, 3f),
            rotate = (it.rotate + rot).coerceIn(-45f, 45f),
        )
    }

    fun resetAlign() = update { it.copy(zoom = 1f, rotate = 0f, dx = 0f, dy = 0f, autoStraighten = true) }

    fun setBg(color: Int) {
        prefs.bgColor = color
        update { it.copy(bgColor = color, removeBg = true) }
    }

    fun selectShirt(s: Shirt?) {
        if (s == null) { update { it.copy(shirtId = null) }; return }
        val adj = prefs.shirtAdjust(s.id)
        update {
            it.copy(
                shirtId = s.id,
                shirtScale = adj?.get(0) ?: 1f, shirtWidth = adj?.get(1) ?: 1f,
                shirtDy = adj?.get(2) ?: 0f, shirtDx = adj?.get(3) ?: 0f,
            )
        }
    }

    fun rememberShirtAdjust() {
        val p = params
        val id = p.shirtId ?: return
        prefs.setShirtAdjust(id, floatArrayOf(p.shirtScale, p.shirtWidth, p.shirtDy, p.shirtDx))
        toast = "Đã nhớ vị trí áo cho mẫu này"
    }

    fun setGroup(g: String) { shirtGroup = g; prefs.shirtGroup = g }

    fun importShirt(uri: Uri, name: String) {
        viewModelScope.launch {
            busy = "Đang xử lý mẫu áo…"
            try {
                val s = withContext(Dispatchers.IO) { Shirts.import(ctx, uri, shirtGroup, name) }
                shirts = Shirts.list(ctx)
                selectShirt(s)
                toast = "Đã thêm mẫu \"${s.name}\""
            } catch (e: Exception) {
                toast = "Không thêm được áo: ${e.message}"
            } finally {
                busy = null
            }
        }
    }

    fun deleteShirt(s: Shirt) {
        Shirts.delete(s)
        shirts = Shirts.list(ctx)
        if (params.shirtId == s.id) selectShirt(null)
    }

    fun saveBeautyDefault() {
        val p = params
        prefs.beauty = floatArrayOf(p.smooth, p.whiten, p.brightness, p.contrast, p.saturation, p.sharpen)
        toast = "Đã lưu mức làm đẹp yêu thích"
    }

    fun resetBeauty() = update {
        it.copy(smooth = 0.35f, whiten = 0.15f, brightness = 0f, contrast = 0f, saturation = 0f, sharpen = 0.3f)
    }

    // ---------- Dựng ảnh ----------

    private fun requestPreview() {
        if (src == null) return
        previewJob?.cancel()
        previewJob = viewModelScope.launch(Dispatchers.Default) {
            delay(25)
            val b = renderAt(560) ?: return@launch
            withContext(Dispatchers.Main) { preview = b }
        }
    }

    private suspend fun renderAt(w: Int): Bitmap? = renderLock.withLock {
        val s = src ?: return@withLock null
        val a = analysis ?: return@withLock null
        val p = params
        val c = if (p.removeBg && a.mask != null) {
            if (cut == null || cutEdge != p.edge) {
                cut = Renderer.cutout(s, a.mask, p.edge)
                cutEdge = p.edge
            }
            cut
        } else null
        val shirt = p.shirtId?.let { id -> shirts.firstOrNull { it.id == id } }?.let { Shirts.info(ctx, it) }
        Renderer.render(s, c, a, p, w, shirt)
    }

    private fun finalWidth() = (spec.widthMm / 25.4f * prefs.dpi).roundToInt()

    fun save(png: Boolean = false) {
        viewModelScope.launch {
            busy = "Đang lưu ảnh…"
            try {
                val b = withContext(Dispatchers.Default) { renderAt(finalWidth()) } ?: return@launch
                val path = withContext(Dispatchers.IO) {
                    ImageIO.saveImage(ctx, b, "AnhThe_${spec.id}", prefs.dpi, png)
                }
                toast = "Đã lưu: $path"
            } catch (e: Exception) {
                toast = "Lỗi lưu ảnh: ${e.message}"
            } finally {
                busy = null
            }
        }
    }

    // ---------- AI ----------

    fun runAi(prompt: String) {
        val s = src ?: return
        viewModelScope.launch {
            busy = "AI đang xử lý (10–60 giây)…"
            try {
                val out = Gemini.edit(prefs.apiKey, prefs.model, s, prompt)
                setSource(ImageIO.scaleToMax(out, 2000).let(ImageIO::ensureArgb))
                aiApplied = true
                requestPreview()
                toast = "AI đã xử lý xong"
            } catch (e: Exception) {
                toast = e.message ?: "Lỗi AI"
            } finally {
                busy = null
            }
        }
    }

    fun undoAi() {
        val o = original ?: return
        viewModelScope.launch {
            busy = "Đang khôi phục ảnh gốc…"
            setSource(o)
            aiApplied = false
            requestPreview()
            busy = null
        }
    }

    // ---------- In ----------

    fun openPrint() {
        viewModelScope.launch {
            busy = "Đang chuẩn bị ảnh in…"
            finalPhoto = withContext(Dispatchers.Default) { renderAt(finalWidth()) }
            busy = null
            if (finalPhoto != null) { screen = Screen.Print; refreshSheet() }
        }
    }

    fun updateSheet(f: (SheetOpts) -> SheetOpts) { sheet = f(sheet); refreshSheet() }

    private fun refreshSheet() {
        val ph = finalPhoto ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val (b, l) = PrintSheet.preview(ph, spec, sheet, 900)
            withContext(Dispatchers.Main) {
                sheetPreview = b
                sheetInfo = "${l.cells.size} ảnh / tối đa ${l.maxCount} ảnh trên khổ ${sheet.paper.name}"
            }
        }
    }

    fun printSheet() {
        val ph = finalPhoto ?: return
        try { PrintSheet.print(ctx.mainActivity ?: return, ph, spec, sheet) } catch (e: Exception) { toast = "Lỗi in: ${e.message}" }
    }

    fun saveSheet(pdf: Boolean) {
        val ph = finalPhoto ?: return
        viewModelScope.launch {
            busy = "Đang xuất tờ in…"
            try {
                val path = withContext(Dispatchers.IO) {
                    if (pdf) ImageIO.savePdf(ctx, "ToIn_${spec.id}") {
                        PrintSheet.writePdf(it, ph, spec, sheet, sheet.paper.wMm, sheet.paper.hMm)
                    } else ImageIO.saveImage(ctx, PrintSheet.jpg(ph, spec, sheet), "ToIn_${spec.id}", 300)
                }
                toast = "Đã lưu: $path"
            } catch (e: Exception) {
                toast = "Lỗi: ${e.message}"
            } finally {
                busy = null
            }
        }
    }
}

/** Activity hiện tại – PrintManager cần context của Activity. */
private val Application.mainActivity get() = MainActivity.current?.get()

object BuildConfigInfo {
    fun version(vm: MainVm): String = try {
        val app = vm.getApplication<Application>()
        "v" + (app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "")
    } catch (_: Exception) {
        ""
    }
}

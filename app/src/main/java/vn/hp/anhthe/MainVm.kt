package vn.hp.anhthe

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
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
import vn.hp.anhthe.engine.ErrorLog
import vn.hp.anhthe.engine.Updater
import vn.hp.anhthe.ui.Fx
import vn.hp.anhthe.engine.EditParams
import vn.hp.anhthe.engine.Gemini
import vn.hp.anhthe.engine.ImageIO
import vn.hp.anhthe.engine.MaskTools
import vn.hp.anhthe.engine.Modnet
import vn.hp.anhthe.engine.PhotoSpec
import vn.hp.anhthe.engine.Prefs
import vn.hp.anhthe.engine.PrintSheet
import vn.hp.anhthe.engine.Renderer
import vn.hp.anhthe.engine.SheetOpts
import vn.hp.anhthe.engine.Shirt
import vn.hp.anhthe.engine.Shirts
import vn.hp.anhthe.engine.Specs
import vn.hp.anhthe.engine.Work
import vn.hp.anhthe.engine.Works
import kotlin.math.max
import kotlin.math.roundToInt

enum class Screen { Home, Works, Camera, Sizes, Position, Editor, Saved, Print, Settings, WorkView }

/** Bước Căn vị trí dẫn tới đâu: trình sửa, hay cắt-lưu luôn (công cụ Cắt). */
enum class PosMode { Edit, Trim }

enum class Tool(val label: String) {
    Adjust("Điều chỉnh"), Background("Nền"), Clothes("Thay đồ"), Beauty("Làm đẹp"),
    Border("Khung"), Eraser("Bút tẩy"), Text("Chữ"), Ai("AI")
}

const val CONTEXT_MARGIN = 0.22f

class MainVm(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    private val ctx get() = getApplication<Application>()

    var screen by mutableStateOf(Screen.Home)
    var sizesFrom = Screen.Home
    var sizesQuery by mutableStateOf("")
    var customSpecs by mutableStateOf(Specs.parseCustom(prefs.customSpecs))
    var spec by mutableStateOf(Specs.find(prefs.specId, customSpecs) ?: Specs.builtIn[0])
        private set
    var recentSpecs by mutableStateOf(prefs.recentSpecs)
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
    var tool by mutableStateOf<Tool?>(null)
    var posMode by mutableStateOf(PosMode.Edit)
    /** Đang ở bước căn vị trí / đang giữ nút So sánh: xem ảnh gốc chưa xử lý. */
    var rawMode by mutableStateOf(false)
        private set
    var comparing by mutableStateOf(false)
        private set
    private var nextTool: Tool? = null
    var eraseMode by mutableStateOf(true)
    var brushSize by mutableStateOf(0.06f)
    var works by mutableStateOf(Works.list(app))
        private set
    var lastSaved by mutableStateOf<Work?>(null)
        private set
    var viewing by mutableStateOf<Work?>(null)

    // Màn in
    var sheet by mutableStateOf(SheetOpts())
    var sheetPreview by mutableStateOf<Bitmap?>(null)
        private set
    var sheetInfo by mutableStateOf("")
        private set
    var printFrom = Screen.Editor
    private var printPhoto: Bitmap? = null
    private var printSpec: PhotoSpec = spec

    private var original: Bitmap? = null
    private var src: Bitmap? = null
    private var analysis: Analysis? = null
    private var maskOrig: FloatArray? = null
    private var cut: Bitmap? = null
    private var cutEdge = Float.NaN
    private val renderLock = Mutex()

    private fun defaultParams(): EditParams {
        val b = prefs.beauty
        return EditParams(
            spec = spec, bgColor = prefs.bgColor,
            smooth = b[0], whiten = b[1], brightness = b[2], contrast = b[3], saturation = b[4], sharpen = b[5],
        )
    }

    fun go(s: Screen) { screen = s }

    /** Báo lỗi lên màn hình và ghi vào nhật ký lỗi (để gửi GitHub). */
    fun fail(msg: String, e: Throwable) {
        ErrorLog.log(ctx, msg, e)
        toast = "$msg: ${e.message ?: e.javaClass.simpleName}"
    }

    var crashDialog by mutableStateOf(false)
    private var started = false

    /** Gọi một lần khi mở app: kiểm tra crash lần trước và bản cập nhật. */
    fun onStart() {
        if (started) return
        started = true
        Fx.enabled = prefs.fx && android.provider.Settings.Global.getFloat(
            ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) != 0f
        if (ErrorLog.hasCrash(ctx)) {
            if (prefs.githubToken.isNotBlank()) sendReport("App bị dừng đột ngột", auto = true) else crashDialog = true
        }
        viewModelScope.launch { Updater.check(ctx, quiet = true) }
        viewModelScope.launch(Dispatchers.Default) { Modnet.preload(ctx) }
    }

    fun checkUpdate() { viewModelScope.launch { Updater.check(ctx, quiet = false) } }

    fun startUpdate(r: Updater.Release) {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            toast = "Hãy cho phép \"Cài ứng dụng không rõ nguồn\" cho Ảnh Thẻ HP rồi bấm Cập nhật lại"
            MainActivity.current?.get()?.startActivity(
                android.content.Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + ctx.packageName)
                )
            )
            return
        }
        viewModelScope.launch { Updater.downloadAndInstall(ctx, r) }
    }

    /** Gửi nhật ký lỗi lên GitHub. Có token: gửi thẳng; không có: mở trang issue điền sẵn. */
    fun sendReport(title: String, note: String = "", auto: Boolean = false) {
        val crash = ErrorLog.crashSummary(ctx)
        val fullTitle = "[Báo lỗi] $title" + if (crash.isNotBlank()) " – ${crash.take(80)}" else ""
        val token = prefs.githubToken
        if (token.isBlank()) {
            val url = ErrorLog.issueUrl(ctx, fullTitle, note)
            ErrorLog.clearCrash(ctx)
            MainActivity.current?.get()?.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))
            )
            return
        }
        viewModelScope.launch {
            try {
                val link = ErrorLog.sendWithToken(ctx, token, fullTitle, note)
                ErrorLog.clearCrash(ctx)
                toast = if (auto) "Đã tự gửi báo lỗi lần trước lên GitHub" else "Đã gửi báo lỗi: $link"
            } catch (e: Exception) {
                ErrorLog.log(ctx, "Gửi báo lỗi", e)
                toast = "Không gửi được báo lỗi: ${e.message}"
            }
        }
    }

    var openCustom by mutableStateOf(false)

    fun openSizes(from: Screen, query: String = "", custom: Boolean = false) {
        sizesFrom = from; sizesQuery = query; openCustom = custom; screen = Screen.Sizes
    }

    fun pickSpec(s: PhotoSpec, thenCamera: Boolean = false, stay: Boolean = false) {
        spec = s
        prefs.specId = s.id
        recentSpecs = (listOf(s.id) + recentSpecs.filter { it != s.id }).take(8)
        prefs.recentSpecs = recentSpecs
        // Mỗi cỡ có màu nền chuẩn riêng (giống app gốc)
        params = params.copy(spec = s, bgColor = s.bg, bgColor2 = 0)
        requestPreview()
        when {
            thenCamera -> screen = Screen.Camera
            stay -> {}
            screen == Screen.Sizes -> screen = sizesFrom
        }
    }

    fun addCustomSpec(name: String, w: Float, h: Float, head: Float) {
        val s = PhotoSpec(
            "c_${System.currentTimeMillis()}", name.ifBlank { "Cỡ ${PhotoSpec.fmt(w)}x${PhotoSpec.fmt(h)} mm" },
            Specs.CUSTOM, w, h, head, 0.10f
        )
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

    /** Từ hộp công cụ: chọn ảnh rồi mở thẳng công cụ tương ứng. */
    fun loadImage(uri: Uri, openTool: Tool? = null, mode: PosMode = PosMode.Edit) {
        posMode = mode
        viewModelScope.launch {
            busy = "Đang nhận diện khuôn mặt và tách nền…"
            try {
                val b = withContext(Dispatchers.IO) { ImageIO.load(ctx, uri, 1600) }
                startEditing(b, openTool)
            } catch (e: Exception) {
                fail("Không mở được ảnh", e)
            } finally {
                busy = null
            }
        }
    }

    fun onCaptured(b: Bitmap) {
        posMode = PosMode.Edit
        viewModelScope.launch {
            busy = "Đang xử lý ảnh vừa chụp…"
            try {
                startEditing(ImageIO.ensureArgb(ImageIO.scaleToMax(b, 1600)), null)
            } catch (e: Exception) {
                fail("Lỗi xử lý ảnh", e)
            } finally {
                busy = null
            }
        }
    }

    private suspend fun startEditing(b: Bitmap, openTool: Tool?) {
        original = b
        aiApplied = false
        setSource(b)
        params = params.copy(
            spec = spec, zoom = 1f, rotate = 0f, dx = 0f, dy = 0f, text = "",
            removeBg = analysis?.mask != null
        )
        tool = null
        nextTool = openTool
        rawMode = true
        screen = Screen.Position
        requestPreview()
    }

    /** Từ bước Căn vị trí sang trình sửa (hoặc lưu luôn nếu là công cụ Cắt). */
    fun positionNext() {
        rawMode = false
        if (posMode == PosMode.Trim) { save(); return }
        tool = nextTool
        screen = Screen.Editor
        requestPreview()
    }

    fun backToPosition() {
        rawMode = true
        tool = null
        screen = Screen.Position
        requestPreview()
    }

    fun setCompare(on: Boolean) {
        if (comparing == on) return
        comparing = on
        requestPreview(0)
    }

    /** Phản chiếu ngang hoặc xoay 90° ảnh nguồn rồi phân tích lại. */
    fun transformSource(mirror: Boolean) {
        val s = src ?: return
        viewModelScope.launch {
            busy = if (mirror) "Đang phản chiếu…" else "Đang xoay…"
            try {
                val m = android.graphics.Matrix().apply { if (mirror) postScale(-1f, 1f) else postRotate(90f) }
                val b = withContext(Dispatchers.Default) { Bitmap.createBitmap(s, 0, 0, s.width, s.height, m, true) }
                original = b
                setSource(ImageIO.ensureArgb(b))
                params = params.copy(zoom = 1f, rotate = 0f, dx = 0f, dy = 0f)
                requestPreview()
            } catch (e: Exception) {
                fail("Lỗi xoay ảnh", e)
            } finally {
                busy = null
            }
        }
    }

    private suspend fun setSource(b: Bitmap) {
        b.setHasMipMap(true)
        val a = withContext(Dispatchers.Default) { Analyzer.analyze(ctx, b) }
        renderLock.withLock {
            Renderer.matte = a.matte
            src = b
            analysis = a
            maskOrig = a.mask?.copyOf()
            cut = null
            cutEdge = Float.NaN
        }
        hasFace = a.hasFace
        if (!a.hasFace) toast = "Không tìm thấy khuôn mặt – dùng 2 ngón tay để căn ảnh trong khung"
        else if (a.mask == null) toast = "Không tách được nền – vẫn có thể căn cỡ và in"
    }

    // ---------- Chỉnh sửa ----------

    fun update(f: (EditParams) -> EditParams) {
        params = f(params)
        requestPreview(interactive = true)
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

    fun setBg(color: Int, color2: Int = 0) {
        prefs.bgColor = color
        update { it.copy(bgColor = color, bgColor2 = color2, removeBg = true) }
    }

    /** Bút tẩy: (nx, ny) toạ độ chuẩn hoá trong khung ảnh, nr = bán kính theo bề rộng khung. */
    fun brush(nx: Float, ny: Float, erase: Boolean) {
        viewModelScope.launch(Dispatchers.Default) {
            renderLock.withLock {
                val s = src ?: return@withLock
                val a = analysis ?: return@withLock
                val mask = a.mask ?: return@withLock
                val p = params
                val w = 1000
                val h = Renderer.outHeight(p.spec, w)
                val g = Renderer.geometry(a, p, w, h)
                val inv = Matrix()
                if (!g.matrix.invert(inv)) return@withLock
                val pt = floatArrayOf(nx * w, ny * h)
                inv.mapPoints(pt)
                val rad = brushSize * w / g.scale
                val r = MaskTools.brush(mask, a.w, a.h, pt[0], pt[1], rad, erase) ?: return@withLock
                val c = cut
                try {
                    if (c != null && c.isMutable && cutEdge == p.edge) Renderer.updateCut(s, mask, p.edge, c, r) else cut = null
                } catch (e: Throwable) {
                    // Không để lỗi vẽ làm văng app: dựng lại ảnh tách nền ở lần xem tới
                    ErrorLog.log(ctx, "Bút tẩy", e)
                    cut = null
                }
            }
            requestPreview(interactive = true)
        }
    }

    fun resetMask() {
        viewModelScope.launch(Dispatchers.Default) {
            renderLock.withLock {
                val m = analysis?.mask ?: return@withLock
                maskOrig?.copyInto(m)
                cut = null
            }
            requestPreview(0)
        }
    }

    fun selectShirt(s: Shirt?) {
        if (s == null) { update { it.copy(shirtId = null) }; return }
        val adj = prefs.shirtAdjust(s.id)
        update {
            it.copy(
                shirtId = s.id,
                shirtScale = adj?.get(0) ?: 1f, shirtWidth = adj?.get(1) ?: 1f,
                shirtDy = adj?.get(2) ?: 0f, shirtDx = adj?.get(3) ?: 0f, shirtRot = 0f,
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
                fail("Không thêm được áo", e)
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

    fun beautyPreset(level: Int) = update {
        when (level) {
            0 -> it.copy(smooth = 0f, whiten = 0f, brightness = 0f, contrast = 0f, saturation = 0f, sharpen = 0.15f)
            1 -> it.copy(smooth = 0.3f, whiten = 0.12f, brightness = 0.05f, contrast = 0.05f, saturation = 0f, sharpen = 0.3f)
            2 -> it.copy(smooth = 0.55f, whiten = 0.25f, brightness = 0.1f, contrast = 0.08f, saturation = 0.05f, sharpen = 0.35f)
            else -> it.copy(smooth = 0.8f, whiten = 0.4f, brightness = 0.15f, contrast = 0.1f, saturation = 0.08f, sharpen = 0.4f)
        }
    }

    // ---------- Dựng ảnh ----------

    // ---- Lịch dựng ảnh xem trước: một vòng duy nhất, luôn lấy thông số mới nhất ----
    private val renderSignal = kotlinx.coroutines.flow.MutableStateFlow(0L)
    @Volatile private var fastUntil = 0L
    private var idleJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.Default) {
            // StateFlow tự gộp: khi đang dựng, các yêu cầu dồn lại chỉ còn cái mới nhất
            renderSignal.collect {
                if (src == null) return@collect
                val fast = System.currentTimeMillis() < fastUntil
                val b = try { renderAt(if (fast) 360 else 720, fast) } catch (e: Throwable) {
                    ErrorLog.log(ctx, "Dựng ảnh xem trước", e); null
                } ?: return@collect
                withContext(Dispatchers.Main) { preview = b }
            }
        }
    }

    /** interactive = đang kéo/chạm: dựng bản nhanh ngay, rồi bản nét khi dừng tay. */
    private fun requestPreview(@Suppress("UNUSED_PARAMETER") wait: Long = 0, interactive: Boolean = false) {
        if (src == null) return
        if (interactive) {
            fastUntil = System.currentTimeMillis() + 220
            idleJob?.cancel()
            idleJob = viewModelScope.launch { delay(250); renderSignal.value++ }
        }
        renderSignal.value++
    }

    /** Lớp áo đang chỉnh trực tiếp bằng tay (vẽ đè lên xem trước, không dựng lại ảnh). */
    val shirtLive: Boolean get() = screen == Screen.Editor && tool == Tool.Clothes && !comparing

    fun refreshPreview() = requestPreview()

    /** Ma trận đặt áo cho khung xem trước cỡ w×h px. */
    fun shirtOverlay(w: Int, h: Int): Pair<Bitmap, android.graphics.Matrix>? {
        val a = analysis ?: return null
        val id = params.shirtId ?: return null
        val sh = shirts.firstOrNull { it.id == id }?.let { Shirts.info(ctx, it) } ?: return null
        return sh.bmp to Renderer.shirtMatrix(a, params, sh, w, h)
    }

    /** Chạm-kéo / 2 ngón trên áo: chỉ đổi thông số, lớp áo vẽ lại tức thì. */
    fun shirtGesture(panX: Float, panY: Float, zoom: Float, rot: Float) {
        val hr = (params.spec.headRatio * params.zoom).coerceAtLeast(0.1f)
        params = params.copy(
            shirtDx = (params.shirtDx + panX).coerceIn(-0.6f, 0.6f),
            shirtDy = (params.shirtDy + panY / hr).coerceIn(-1.5f, 1.5f),
            shirtScale = (params.shirtScale * zoom).coerceIn(0.3f, 3f),
            shirtRot = ((params.shirtRot + rot + 540f) % 360f) - 180f,
        )
    }

    private suspend fun renderAt(w: Int, fast: Boolean = false, forSave: Boolean = false): Bitmap? = renderLock.withLock {
        val s = src ?: return@withLock null
        val a = analysis ?: return@withLock null
        // Màn Điều chỉnh: hiện cả ảnh gốc quanh khung (giống app gốc)
        if (!forSave && rawMode && screen == Screen.Position) return@withLock Renderer.renderContext(s, a, params, w, CONTEXT_MARGIN)
        val p = if (rawMode || comparing || posMode == PosMode.Trim) params.copy(
            removeBg = posMode != PosMode.Trim && !rawMode && !comparing && params.removeBg,
            shirtId = null, smooth = 0f, whiten = 0f, brightness = 0f, contrast = 0f, saturation = 0f,
            exposure = 0f, temperature = 0f, shadows = 0f, highlights = 0f,
            sharpen = if (posMode == PosMode.Trim && !rawMode) params.sharpen else 0f,
            border = false, text = ""
        ) else params
        val c = if (p.removeBg && a.mask != null) {
            if (cut == null || cutEdge != p.edge) {
                cut = Renderer.cutout(s, a.mask, p.edge)
                cutEdge = p.edge
            }
            cut
        } else null
        val shirt = if (!forSave && shirtLive) null
        else p.shirtId?.let { id -> shirts.firstOrNull { it.id == id } }?.let { Shirts.info(ctx, it) }
        Renderer.render(s, c, a, p, w, shirt, fast)
    }

    private fun finalWidth(sp: PhotoSpec = spec) = sp.outWidth(prefs.dpi)

    /** Hộp chọn DPI hiện khi bấm Lưu (giống app gốc). */
    var askDpi by mutableStateOf(false)

    fun saveWithDpi(dpi: Int) {
        prefs.dpi = dpi
        askDpi = false
        save()
    }

    fun save() {
        viewModelScope.launch {
            busy = "Đang tạo ảnh chất lượng cao…"
            try {
                val b = withContext(Dispatchers.Default) { renderAt(finalWidth(), forSave = true) } ?: return@launch
                val w = withContext(Dispatchers.IO) {
                    val (path, uri) = ImageIO.saveImage(ctx, b, "AnhThe_${spec.shortLabel}", prefs.dpi)
                    Works.add(ctx, b, spec, prefs.dpi, uri, path)
                }
                works = Works.list(ctx)
                lastSaved = w
                screen = Screen.Saved
            } catch (e: Exception) {
                fail("Lỗi lưu ảnh", e)
            } finally {
                busy = null
            }
        }
    }

    fun deleteWork(w: Work) {
        Works.delete(ctx, w)
        works = Works.list(ctx)
        if (viewing?.id == w.id) { viewing = null; screen = Screen.Works }
    }

    // ---------- AI ----------

    fun runAi(prompt: String) {
        val s = src ?: return
        viewModelScope.launch {
            busy = "AI đang xử lý (10–60 giây)…"
            try {
                val out = Gemini.edit(prefs.apiKey, prefs.model, s, prompt)
                setSource(ImageIO.ensureArgb(ImageIO.scaleToMax(out, 1600)))
                aiApplied = true
                requestPreview()
                toast = "AI đã xử lý xong"
            } catch (e: Exception) {
                fail("Lỗi AI", e)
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
            val b = withContext(Dispatchers.Default) { renderAt(finalWidth(), forSave = true) }
            busy = null
            if (b != null) showPrint(b, spec, Screen.Editor)
        }
    }

    fun openPrintWork(w: Work, from: Screen) {
        viewModelScope.launch {
            val b = withContext(Dispatchers.IO) { Works.load(w) } ?: run { toast = "Không đọc được ảnh"; return@launch }
            showPrint(b, w.spec, from)
        }
    }

    /** In một ảnh có sẵn: cắt giữa theo tỉ lệ cỡ đang chọn. */
    fun openPrintImage(uri: Uri) {
        viewModelScope.launch {
            busy = "Đang mở ảnh…"
            try {
                val b = withContext(Dispatchers.IO) {
                    val src = ImageIO.load(ctx, uri, 2400)
                    val ratio = spec.widthMm / spec.heightMm
                    val cw: Int; val ch: Int
                    if (src.width.toFloat() / src.height > ratio) { ch = src.height; cw = (ch * ratio).roundToInt() }
                    else { cw = src.width; ch = (cw / ratio).roundToInt() }
                    val out = Bitmap.createBitmap(max(1, cw), max(1, ch), Bitmap.Config.ARGB_8888)
                    Canvas(out).drawBitmap(
                        src, null as android.graphics.Rect?,
                        RectF(-(src.width - cw) / 2f, -(src.height - ch) / 2f, (src.width + cw) / 2f, (src.height + ch) / 2f),
                        Paint(Paint.FILTER_BITMAP_FLAG)
                    )
                    out
                }
                showPrint(b, spec, Screen.Home)
            } catch (e: Exception) {
                fail("Không mở được ảnh", e)
            } finally {
                busy = null
            }
        }
    }

    private fun showPrint(b: Bitmap, sp: PhotoSpec, from: Screen) {
        printPhoto = b
        printSpec = sp
        printFrom = from
        screen = Screen.Print
        refreshSheet()
    }

    val printSpecLabel get() = "${printSpec.name} · ${printSpec.label}"

    fun updateSheet(f: (SheetOpts) -> SheetOpts) { sheet = f(sheet); refreshSheet() }

    private fun refreshSheet() {
        val ph = printPhoto ?: return
        val sp = printSpec
        val o = sheet
        viewModelScope.launch(Dispatchers.Default) {
            val (b, l) = PrintSheet.preview(ph, sp, o, 900)
            withContext(Dispatchers.Main) {
                sheetPreview = b
                sheetInfo = "${l.cells.size} ảnh / tối đa ${l.maxCount} ảnh trên khổ ${o.paper.name}"
            }
        }
    }

    fun printSheet() {
        val ph = printPhoto ?: return
        val act = MainActivity.current?.get() ?: return
        try { PrintSheet.print(act, ph, printSpec, sheet) } catch (e: Exception) { fail("Lỗi in", e) }
    }

    fun saveSheet(pdf: Boolean) {
        val ph = printPhoto ?: return
        val sp = printSpec
        viewModelScope.launch {
            busy = "Đang xuất tờ in…"
            try {
                val path = withContext(Dispatchers.IO) {
                    if (pdf) ImageIO.savePdf(ctx, "ToIn_${sp.shortLabel}") {
                        PrintSheet.writePdf(it, ph, sp, sheet, sheet.paper.wMm, sheet.paper.hMm)
                    } else ImageIO.saveImage(ctx, PrintSheet.jpg(ph, sp, sheet), "ToIn_${sp.shortLabel}", 300).first
                }
                toast = "Đã lưu: $path"
            } catch (e: Exception) {
                fail("Lỗi", e)
            } finally {
                busy = null
            }
        }
    }
}

object BuildConfigInfo {
    fun version(vm: MainVm): String = try {
        val app = vm.getApplication<Application>()
        "v" + (app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "")
    } catch (_: Exception) {
        ""
    }
}

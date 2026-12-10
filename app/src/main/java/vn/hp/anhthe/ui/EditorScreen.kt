@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package vn.hp.anhthe.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BorderOuter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.Screen
import vn.hp.anhthe.Tool
import vn.hp.anhthe.engine.Gemini
import vn.hp.anhthe.engine.Shirt
import vn.hp.anhthe.engine.Shirts

private val BG_COLORS = listOf(
    "Xanh" to 0xFF428EDA.toInt(),
    "Trắng" to 0xFFFFFFFF.toInt(),
    "Đỏ" to 0xFFFD0100.toInt(),
    "Xám nhạt" to 0xFFF3F3F3.toInt(),
    "Xám" to 0xFFC0C0C0.toInt(),
    "Xanh tím" to 0xFF1F527D.toInt(),
)
private val GRADIENTS = listOf(
    Triple("Xanh trời", 0xFF67B6EF.toInt(), 0xFFC9E8FA.toInt()),
    Triple("Xám", 0xFFA3AABC.toInt(), 0xFF646B7D.toInt()),
    Triple("Đỏ rượu", 0xFF940111.toInt(), 0xFF9C2133.toInt()),
    Triple("Xanh hoàng gia", 0xFF3955C0.toInt(), 0xFF4564DB.toInt()),
    Triple("Xanh xám", 0xFF9FC1DF.toInt(), 0xFFB3C4D3.toInt()),
    Triple("Nâu be", 0xFFBDA899.toInt(), 0xFFD9BDA7.toInt()),
)
private val ADV_COLORS = listOf(
    "Đào" to 0xFFEDC3AD.toInt(),
    "Vàng kem" to 0xFFFBF2B9.toInt(),
    "Xanh bạc hà" to 0xFFC8E6E6.toInt(),
    "Xanh phấn" to 0xFFD4E2FF.toInt(),
    "Tím phấn" to 0xFFE4D7F1.toInt(),
)
private val TEXT_COLORS = listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF0D47A1.toInt(), 0xFFC62828.toInt())
private val BORDER_COLORS = listOf(0xFF1565C0.toInt(), 0xFF000000.toInt(), 0xFFD32F2F.toInt(), 0xFF2E7D32.toInt(), 0xFF9E9E9E.toInt())

private fun icon(t: Tool): ImageVector = when (t) {
    Tool.Adjust -> Icons.Default.Crop
    Tool.Background -> Icons.Default.FormatColorFill
    Tool.Beauty -> Icons.Default.Face
    Tool.Clothes -> Icons.Default.Checkroom
    Tool.Eraser -> Icons.Default.AutoFixNormal
    Tool.Border -> Icons.Default.BorderOuter
    Tool.Text -> Icons.Default.TextFields
    Tool.Ai -> Icons.Default.AutoAwesome
}

@Composable
fun EditorScreen(vm: MainVm) {
    var confirmExit by remember { mutableStateOf(false) }
    BackHandler { if (vm.tool != null) vm.tool = null else confirmExit = true }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = GlassBarColors,
                navigationIcon = { IconButton(onClick = { confirmExit = true }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") } },
                title = {
                    Row(
                        Modifier.glass(RoundedCornerShape(20.dp), elevation = 2.dp)
                            .clickable { vm.openSizes(Screen.Editor) }.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(vm.spec.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(vm.spec.label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                },
                actions = {
                    TextButton(onClick = { vm.openPrint() }) { Text("In") }
                    Button(onClick = { vm.askDpi = true }, modifier = Modifier.padding(end = 8.dp).sakuga(FxKind.Impact, "LƯU!")) { Text("Lưu") }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            PreviewBox(vm, Modifier.weight(1f).fillMaxWidth())
            AnimatedVisibility(vm.tool != null) {
                Box(Modifier.padding(horizontal = 10.dp).glass(RoundedCornerShape(26.dp), alpha = 0.8f)) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        when (vm.tool) {
                            Tool.Adjust -> AdjustPanel(vm)
                            Tool.Background -> BackgroundPanel(vm)
                            Tool.Beauty -> BeautyPanel(vm)
                            Tool.Clothes -> ClothesPanel(vm)
                            Tool.Eraser -> EraserPanel(vm)
                            Tool.Border -> BorderPanel(vm)
                            Tool.Text -> TextPanel(vm)
                            Tool.Ai -> AiPanel(vm)
                            null -> {}
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp)
                    .glass(RoundedCornerShape(30.dp), alpha = 0.75f, elevation = 12.dp)
                    .horizontalScroll(rememberScrollState()).padding(vertical = 6.dp, horizontal = 4.dp)
            ) {
                Tool.entries.forEach { t ->
                    val sel = vm.tool == t
                    Column(
                        Modifier.width(76.dp).sakuga().clip(RoundedCornerShape(10.dp))
                            .clickable {
                                vm.tool = if (sel) null else t
                                if (t == Tool.Eraser && !vm.params.removeBg) vm.update { it.copy(removeBg = true) }
                            }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(icon(t), t.label, tint = if (sel) Teal else Color(0xFF5F6368))
                        Text(t.label, style = MaterialTheme.typography.labelSmall, color = if (sel) Teal else Color(0xFF5F6368), maxLines = 1)
                    }
                }
            }
        }
    }
    if (vm.askDpi) DpiDialog(vm)
    if (confirmExit) AlertDialog(
        onDismissRequest = { confirmExit = false },
        title = { Text("Thoát chỉnh sửa?") },
        text = { Text("Ảnh chưa lưu sẽ bị bỏ.") },
        confirmButton = { TextButton(onClick = { confirmExit = false; vm.tool = null; vm.go(Screen.Home) }, modifier = Modifier.sakuga(FxKind.Smoke)) { Text("Thoát") } },
        dismissButton = { TextButton(onClick = { confirmExit = false; vm.askDpi = true }) { Text("Lưu ảnh") } }
    )
}

@Composable
private fun PreviewBox(vm: MainVm, modifier: Modifier) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    var cursor by remember { mutableStateOf<Offset?>(null) }
    val erasing = vm.tool == Tool.Eraser
    val clothes = vm.tool == Tool.Clothes && vm.params.shirtId != null
    androidx.compose.runtime.LaunchedEffect(vm.tool) { vm.refreshPreview() }
    Box(modifier.padding(horizontal = 30.dp, vertical = 26.dp), contentAlignment = Alignment.Center) {
        // Nút So sánh (giữ để xem ảnh gốc) và Bút tẩy, góc phải như app gốc
        Column(Modifier.align(Alignment.BottomEnd), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Color.White)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown()
                            vm.setCompare(true)
                            waitForUpOrCancellation()
                            vm.setCompare(false)
                        }
                    },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Compare, "Giữ để so sánh", tint = Color(0xFF5F6368)) }
            Box(
                Modifier.size(40.dp).sakuga().clip(CircleShape).background(if (erasing) Teal else Color.White)
                    .clickable {
                        vm.tool = if (erasing) null else Tool.Eraser
                        if (!vm.params.removeBg) vm.update { it.copy(removeBg = true) }
                    },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.AutoFixNormal, "Bút tẩy", tint = if (erasing) Color.White else Color(0xFF5F6368)) }
        }
        val ratio = vm.spec.widthMm / vm.spec.heightMm
        Box(
            Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = true)
                .shadow(10.dp)
                .background(Color.White)
                .onSizeChanged { box = it }
                .pointerInput(erasing, clothes) {
                    if (erasing) {
                        detectDragGestures(
                            onDragStart = { o -> cursor = o; vm.brush(o.x / box.width, o.y / box.height, vm.eraseMode) },
                            onDragEnd = { cursor = null },
                            onDragCancel = { cursor = null },
                        ) { change, _ ->
                            val o = change.position
                            cursor = o
                            vm.brush(o.x / box.width, o.y / box.height, vm.eraseMode)
                        }
                    } else if (clothes) {
                        // Chạm vào áo kéo đi; 2 ngón: phóng to, thu nhỏ, xoay áo
                        detectTransformGestures(panZoomLock = false) { _, pan, zoom, rotation ->
                            if (box.width > 0) vm.shirtGesture(pan.x / box.width, pan.y / box.height, zoom, rotation)
                        }
                    } else {
                        detectTransformGestures { _, pan, zoom, rotation ->
                            if (box.width > 0) vm.gesture(pan.x / box.width, pan.y / box.height, zoom, rotation)
                        }
                    }
                }
                .pointerInput(erasing) {
                    if (erasing) detectTapGestures { o -> vm.brush(o.x / box.width, o.y / box.height, vm.eraseMode) }
                }
        ) {
            vm.preview?.let {
                Image(it.asImageBitmap(), "Xem trước", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            }
            if (vm.shirtLive) {
                val paint = remember { android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG) }
                Canvas(Modifier.fillMaxSize().clipToBounds()) {
                    val o = vm.shirtOverlay(size.width.toInt(), size.height.toInt()) ?: return@Canvas
                    drawIntoCanvas { it.nativeCanvas.drawBitmap(o.first, o.second, paint) }
                }
            }
            if (vm.showGuides || vm.tool == Tool.Adjust) {
                val s = vm.spec
                Canvas(Modifier.fillMaxSize()) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                    val c = Color(0xCCFF1744)
                    val yTop = size.height * s.topRatio
                    val yChin = size.height * (s.topRatio + s.headRatio)
                    drawLine(c, Offset(0f, yTop), Offset(size.width, yTop), 2f, pathEffect = dash)
                    drawLine(c, Offset(0f, yChin), Offset(size.width, yChin), 2f, pathEffect = dash)
                    drawLine(c, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2f, pathEffect = dash)
                }
            }
            DimensionRulers(vm.spec, vm.prefs.dpi)
            val cur = cursor
            // Kính lúp khi tô bút tẩy: phóng to vùng dưới ngón tay, chấm đỏ là đầu bút
            val pv = vm.preview
            if (erasing && cur != null && pv != null && box.width > 0) {
                val img = remember(pv) { pv.asImageBitmap() }
                val onLeft = cur.x > box.width / 2f || cur.y > box.height * 0.35f
                Canvas(
                    Modifier.align(if (onLeft) Alignment.TopStart else Alignment.TopEnd).size(118.dp)
                        .shadow(8.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp))
                ) {
                    val zoom = 2.2f
                    val sx = pv.width.toFloat() / box.width
                    val sy = pv.height.toFloat() / box.height
                    val srcW = size.width / zoom * sx
                    val srcH = size.height / zoom * sy
                    val cx = cur.x * sx
                    val cy = cur.y * sy
                    val l = (cx - srcW / 2).toInt().coerceIn(0, (pv.width - srcW).toInt().coerceAtLeast(0))
                    val t = (cy - srcH / 2).toInt().coerceIn(0, (pv.height - srcH).toInt().coerceAtLeast(0))
                    drawRect(Color.White)
                    drawImage(
                        img, androidx.compose.ui.unit.IntOffset(l, t), androidx.compose.ui.unit.IntSize(srcW.toInt(), srcH.toInt()),
                        dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())
                    )
                    val dot = Offset((cx - l) / srcW * size.width, (cy - t) / srcH * size.height)
                    drawCircle(Color(0x55FF1744), vm.brushSize * box.width * zoom, dot)
                    drawCircle(Color(0xFFFF1744), 6.dp.toPx(), dot)
                    drawRect(Color.White, style = Stroke(3.dp.toPx()))
                }
            }
            if (vm.comparing) Text(
                "Ảnh gốc", color = Color.White,
                modifier = Modifier.align(Alignment.TopCenter).padding(6.dp).clip(RoundedCornerShape(8.dp))
                    .background(Color(0x99000000)).padding(horizontal = 8.dp, vertical = 2.dp)
            )
            if (erasing && cur != null) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = vm.brushSize * size.width
                    drawCircle(Color.White, r, cur, style = Stroke(3f))
                    drawCircle(Color(0xFF19A589), r, cur, style = Stroke(1.5f))
                }
            }
        }
    }
}

// ---------------- Bảng công cụ ----------------

private enum class Tune(val label: String) {
    Brightness("Độ sáng"), Exposure("Độ phơi sáng"), Contrast("Độ tương phản"), Saturation("Độ bão hòa"),
    Sharpen("Độ sắc nét"), Temperature("Nhiệt độ màu"), Shadows("Bóng"), Highlights("Vùng sáng")
}

private fun tuneValue(p: vn.hp.anhthe.engine.EditParams, t: Tune) = when (t) {
    Tune.Brightness -> p.brightness; Tune.Exposure -> p.exposure; Tune.Contrast -> p.contrast
    Tune.Saturation -> p.saturation; Tune.Sharpen -> p.sharpen; Tune.Temperature -> p.temperature
    Tune.Shadows -> p.shadows; Tune.Highlights -> p.highlights
}

private fun withTune(p: vn.hp.anhthe.engine.EditParams, t: Tune, v: Float) = when (t) {
    Tune.Brightness -> p.copy(brightness = v); Tune.Exposure -> p.copy(exposure = v); Tune.Contrast -> p.copy(contrast = v)
    Tune.Saturation -> p.copy(saturation = v); Tune.Sharpen -> p.copy(sharpen = v); Tune.Temperature -> p.copy(temperature = v)
    Tune.Shadows -> p.copy(shadows = v); Tune.Highlights -> p.copy(highlights = v)
}

/** Tab Điều chỉnh giống app gốc: hàng mục chỉnh + một thanh trượt hai chiều. */
@Composable
private fun AdjustPanel(vm: MainVm) {
    var sel by remember { mutableStateOf(Tune.Brightness) }
    val p = vm.params
    val v = tuneValue(p, sel)
    val range = if (sel == Tune.Sharpen) 0f..1f else -1f..1f
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(sel.label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(signedPct(v), color = Teal)
        IconButton(onClick = { vm.update { withTune(it, sel, if (sel == Tune.Sharpen) 0.3f else 0f) } }) {
            Icon(androidx.compose.material.icons.Icons.Default.Refresh, "Đặt lại")
        }
    }
    androidx.compose.material3.Slider(value = v, onValueChange = { nv -> vm.update { withTune(it, sel, nv) } }, valueRange = range)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tune.entries.forEach { t ->
            val changed = tuneValue(p, t) != (if (t == Tune.Sharpen) 0.3f else 0f)
            FilterChip(
                selected = sel == t, onClick = { sel = t },
                label = { Text(t.label + if (changed) " •" else "") },
                modifier = Modifier.sakuga()
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        OutlinedButton(onClick = { vm.backToPosition() }) { Text("Căn lại vị trí") }
        OutlinedButton(onClick = { vm.showGuides = !vm.showGuides }) { Text(if (vm.showGuides) "Ẩn đường căn" else "Hiện đường căn") }
    }
}

@Composable
private fun OldAdjustPanel(vm: MainVm) {
    val p = vm.params
    Text(
        "Dùng 2 ngón tay trên ảnh để kéo, phóng, xoay. Đường đỏ: đỉnh đầu, cằm, trục giữa theo chuẩn.",
        style = MaterialTheme.typography.bodySmall, color = Color.Gray
    )
    SwitchRow("Tự căn thẳng đầu", p.autoStraighten, "Theo đường nối hai mắt") { v -> vm.update { it.copy(autoStraighten = v) } }
    LabeledSlider("Thu phóng", p.zoom, 0.4f..2.5f) { v -> vm.update { it.copy(zoom = v) } }
    LabeledSlider("Xoay", p.rotate, -20f..20f, ::deg) { v -> vm.update { it.copy(rotate = v) } }
    LabeledSlider("Ngang", p.dx, -0.4f..0.4f, ::signedPct) { v -> vm.update { it.copy(dx = v) } }
    LabeledSlider("Dọc", p.dy, -0.4f..0.4f, ::signedPct) { v -> vm.update { it.copy(dy = v) } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { vm.resetAlign() }) { Text("Căn tự động lại") }
        OutlinedButton(onClick = { vm.showGuides = !vm.showGuides }) { Text(if (vm.showGuides) "Ẩn đường căn" else "Luôn hiện đường căn") }
    }
    if (!vm.hasFace) Text("Không nhận ra khuôn mặt: hãy căn tay.", color = MaterialTheme.colorScheme.error)
}

@Composable
private fun ColorDot(c: Int, selected: Boolean, label: String?, c2: Int = 0, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(42.dp).sakuga().clip(CircleShape)
                .background(
                    if (c2 == 0) androidx.compose.ui.graphics.SolidColor(Color(c))
                    else androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(c), Color(c2)))
                )
                .border(if (selected) 3.dp else 1.dp, if (selected) Teal else Color(0xFFBDBDBD), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { if (selected) Icon(Icons.Default.Check, null, tint = if (c == 0xFFFFFFFF.toInt()) Color.Black else Color.White) }
        if (label != null) Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun BackgroundPanel(vm: MainVm) {
    val p = vm.params
    SwitchRow("Tách nền", p.removeBg, "Tắt để giữ nguyên nền ảnh gốc") { v -> vm.update { it.copy(removeBg = v) } }
    if (!p.removeBg) return
    SectionTitle("Màu thông thường")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BG_COLORS.forEach { (name, c) -> ColorDot(c, p.bgColor == c && p.bgColor2 == 0, name) { vm.setBg(c) } }
    }
    SectionTitle("Màu nâng cao")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GRADIENTS.forEach { (name, a, b) -> ColorDot(a, p.bgColor == a && p.bgColor2 == b, name, b) { vm.setBg(a, b) } }
        ADV_COLORS.forEach { (name, c) -> ColorDot(c, p.bgColor == c && p.bgColor2 == 0, name) { vm.setBg(c) } }
    }
    SectionTitle("Tự pha màu")
    HsvPicker(p.bgColor) { vm.setBg(it) }
    LabeledSlider("Viền tóc (− giữ nhiều, + cắt sát)", p.edge, -1f..1f, ::signedPct) { v -> vm.update { it.copy(edge = v) } }
    Text("Còn sót nền hoặc mất tóc? Dùng công cụ \"Bút tẩy\".", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
}

/** Bộ pha màu: sắc độ (dải cầu vồng), độ đậm, độ sáng. */
@Composable
private fun HsvPicker(color: Int, onChange: (Int) -> Unit) {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }
    var h by remember { mutableStateOf(hsv[0]) }
    var sat by remember { mutableStateOf(hsv[1]) }
    var v by remember { mutableStateOf(hsv[2]) }
    fun emit() = onChange(android.graphics.Color.HSVToColor(floatArrayOf(h, sat, v)))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(color)).border(1.dp, Color.Gray, CircleShape))
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(
                androidx.compose.ui.graphics.Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) })
            )
        )
    }
    LabeledSlider("Sắc độ", h, 0f..359f, { "${it.toInt()}°" }) { h = it; emit() }
    LabeledSlider("Độ đậm", sat, 0f..1f) { sat = it; emit() }
    LabeledSlider("Độ sáng", v, 0f..1f) { v = it; emit() }
}

@Composable
private fun EraserPanel(vm: MainVm) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Kích cỡ", modifier = Modifier.width(56.dp))
        androidx.compose.material3.Slider(
            value = vm.brushSize, onValueChange = { vm.brushSize = it }, valueRange = 0.01f..0.15f,
            modifier = Modifier.weight(1f)
        )
        Text("${((vm.brushSize - 0.01f) / 0.14f * 100).toInt()}", modifier = Modifier.width(36.dp), color = Teal, fontWeight = FontWeight.SemiBold)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        EraseAction(Icons.Default.AutoFixNormal, "Bút Tẩy", vm.eraseMode) { vm.eraseMode = true }
        EraseAction(Icons.Default.Brush, "Khôi phục", !vm.eraseMode) { vm.eraseMode = false }
        EraseAction(Icons.Default.Refresh, "Đặt lại", false) { vm.resetMask() }
        EraseAction(Icons.Default.Check, "Xong", false) { vm.tool = null }
    }
    Text(
        "Tô lên ảnh: kính lúp góc trên hiện vùng đang tô. Bút Tẩy xoá nền còn sót, Khôi phục vẽ lại tóc/vai bị mất.",
        style = MaterialTheme.typography.bodySmall, color = Color.Gray
    )
}

@Composable
private fun EraseAction(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.sakuga().clip(RoundedCornerShape(12.dp)).background(if (selected) Color(0xFFD5F2EB) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = if (selected) Teal else Color(0xFF5F6368))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) Teal else Color(0xFF5F6368))
    }
}

@Composable
private fun ClothesPanel(vm: MainVm) {
    val p = vm.params
    var askName by remember { mutableStateOf<Uri?>(null) }
    var toDelete by remember { mutableStateOf<Shirt?>(null) }
    val picker = rememberGalleryPicker { askName = it }
    val labels = mapOf("Nam" to "Thời trang Nam", "Nữ" to "Thời trang Nữ", "Trẻ em" to "Trẻ em")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Shirts.groups.forEach { g -> FilterChip(selected = vm.shirtGroup == g, onClick = { vm.setGroup(g) }, label = { Text(labels[g] ?: g) }) }
    }
    val list = vm.shirts.filter { it.group == vm.shirtGroup }
    LazyRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ShirtCell(p.shirtId == null, "Không thay", { vm.selectShirt(null) }) {
                Icon(Icons.Default.Block, null, Modifier.size(32.dp), tint = Color.Gray)
            }
        }
        items(list, key = { it.id }) { s ->
            ShirtCell(p.shirtId == s.id, s.name, { vm.selectShirt(s) }, if (s.custom) ({ toDelete = s }) else null) { ShirtThumb(s) }
        }
        item {
            ShirtCell(false, "Thêm mẫu", { picker() }) {
                Icon(Icons.Default.Add, null, Modifier.size(32.dp), tint = Teal)
            }
        }
    }
    if (p.shirtId != null) {
        LabeledSlider("Kích cỡ áo", p.shirtScale, 0.3f..3f) { v -> vm.update { it.copy(shirtScale = v) } }
        LabeledSlider("Độ rộng vai", p.shirtWidth, 0.7f..1.5f) { v -> vm.update { it.copy(shirtWidth = v) } }
        LabeledSlider("Lên / xuống", p.shirtDy, -1.5f..1.5f, ::signedPct) { v -> vm.update { it.copy(shirtDy = v) } }
        LabeledSlider("Trái / phải", p.shirtDx, -0.4f..0.4f, ::signedPct) { v -> vm.update { it.copy(shirtDx = v) } }
        LabeledSlider("Xoay áo", p.shirtRot, -30f..30f, ::deg) { v -> vm.update { it.copy(shirtRot = v) } }
        Text(
            "Mẹo: chạm vào áo rồi kéo để di chuyển; dùng 2 ngón để phóng to, thu nhỏ, xoay.",
            style = MaterialTheme.typography.bodySmall, color = Teal
        )
        OutlinedButton(onClick = { vm.rememberShirtAdjust() }) { Text("Nhớ vị trí này cho mẫu áo") }
    }
    Text("Mẫu tự thêm: nhấn giữ để xoá. Nên dùng ảnh áo PNG nền trong.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)

    askName?.let { uri ->
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askName = null },
            title = { Text("Thêm mẫu áo – ${labels[vm.shirtGroup]}") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("Tên mẫu") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { askName = null; vm.importShirt(uri, name) }) { Text("Thêm") } },
            dismissButton = { TextButton(onClick = { askName = null }) { Text("Huỷ") } }
        )
    }
    toDelete?.let { s ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Xoá mẫu \"${s.name}\"?") },
            confirmButton = { TextButton(onClick = { vm.deleteShirt(s); toDelete = null }, modifier = Modifier.sakuga(FxKind.Slash)) { Text("Xoá") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Huỷ") } }
        )
    }
}

@Composable
private fun ShirtCell(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(Modifier.width(80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFE3EAF2),
            border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) Teal else Color(0xFFD0D5DA)),
            modifier = Modifier.size(72.dp).sakuga().clip(RoundedCornerShape(12.dp))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        ) { Box(contentAlignment = Alignment.Center) { content() } }
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ShirtThumb(s: Shirt) {
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(null, s.id) { value = withContext(Dispatchers.IO) { Shirts.thumb(ctx, s) } }
    bmp?.let { Image(it.asImageBitmap(), s.name, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit) }
}

@Composable
private fun BeautyPanel(vm: MainVm) {
    val p = vm.params
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Gốc", "Tự nhiên", "Vừa", "Đậm").forEachIndexed { i, n ->
            FilterChip(selected = false, onClick = { vm.beautyPreset(i) }, label = { Text(n) })
        }
    }
    LabeledSlider("Mịn da", p.smooth, 0f..1f) { v -> vm.update { it.copy(smooth = v) } }
    LabeledSlider("Sáng da", p.whiten, 0f..1f) { v -> vm.update { it.copy(whiten = v) } }
    LabeledSlider("Độ sáng", p.brightness, -1f..1f, ::signedPct) { v -> vm.update { it.copy(brightness = v) } }
    LabeledSlider("Tương phản", p.contrast, -1f..1f, ::signedPct) { v -> vm.update { it.copy(contrast = v) } }
    LabeledSlider("Độ bão hoà màu", p.saturation, -1f..1f, ::signedPct) { v -> vm.update { it.copy(saturation = v) } }
    LabeledSlider("Độ nét", p.sharpen, 0f..1f) { v -> vm.update { it.copy(sharpen = v) } }
    OutlinedButton(onClick = { vm.saveBeautyDefault() }) { Text("Lưu làm mức mặc định") }
}

@Composable
private fun BorderPanel(vm: MainVm) {
    val p = vm.params
    SwitchRow("Viền ảnh", p.border, "Viền nằm trong ảnh, giữ đúng kích thước in") { v -> vm.update { it.copy(border = v) } }
    if (!p.border) return
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
        BORDER_COLORS.forEach { c -> ColorDot(c, p.borderColor == c, null) { vm.update { it.copy(borderColor = c) } } }
    }
    LabeledSlider("Độ dày", p.borderMm, 0.2f..2f, { String.format(java.util.Locale.US, "%.1f mm", it) }) { v -> vm.update { it.copy(borderMm = v) } }
}

@Composable
private fun TextPanel(vm: MainVm) {
    val p = vm.params
    OutlinedTextField(
        p.text, { v -> vm.update { it.copy(text = v) } },
        label = { Text("Chú thích (họ tên, ngày chụp…)") },
        modifier = Modifier.fillMaxWidth(), maxLines = 3
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
        TEXT_COLORS.forEach { c -> ColorDot(c, p.textColor == c, null) { vm.update { it.copy(textColor = c) } } }
    }
    LabeledSlider("Cỡ chữ", p.textSize, 0.03f..0.12f, { "${(it * 1000).toInt() / 10f}%" }) { v -> vm.update { it.copy(textSize = v) } }
    SwitchRow("Dải nền trắng dưới chữ", p.textStrip) { v -> vm.update { it.copy(textStrip = v) } }
}

@Composable
private fun AiPanel(vm: MainVm) {
    if (vm.prefs.apiKey.isBlank()) {
        Text("Chưa có API key Gemini.", fontWeight = FontWeight.SemiBold)
        Text(
            "Vào Cài đặt nhập key để dùng AI làm nét, phục hồi ảnh cũ, mặc vest/áo sơ mi/áo dài. " +
                "Không có key, các tính năng offline vẫn dùng bình thường.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = { vm.go(Screen.Settings) }) { Text("Mở Cài đặt") }
        return
    }
    Text(
        "AI xử lý ảnh gốc rồi app tự tách nền và căn lại. Ảnh được gửi lên Google Gemini.",
        style = MaterialTheme.typography.bodySmall, color = Color.Gray
    )
    val actions = listOf(
        "Làm nét & phục hồi" to Gemini.ENHANCE,
        "Mặc vest (nam)" to Gemini.SUIT_MEN,
        "Sơ mi trắng (nam)" to Gemini.SHIRT_MEN,
        "Sơ mi + vest (nữ)" to Gemini.BLOUSE_WOMEN,
        "Áo dài trắng" to Gemini.AO_DAI,
        "Áo học sinh" to Gemini.KIDS,
    )
    actions.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (label, prompt) ->
                OutlinedButton(onClick = { vm.runAi(prompt) }, modifier = Modifier.weight(1f)) {
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    var custom by remember { mutableStateOf("") }
    OutlinedTextField(custom, { custom = it }, label = { Text("Yêu cầu riêng") }, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
        Button(enabled = custom.isNotBlank(), onClick = {
            vm.runAi(custom + ". Keep the person's face and identity exactly the same, photorealistic portrait.")
        }) { Text("Chạy AI") }
        if (vm.aiApplied) OutlinedButton(onClick = { vm.undoAi() }) { Text("Về ảnh gốc") }
    }
}

/** Hộp chọn độ phân giải khi Lưu (giống app gốc: 300 / 350 / 450 / 600 / HD). */
@Composable
private fun DpiDialog(vm: MainVm) {
    val spec = vm.spec
    var sel by remember { mutableStateOf(vm.prefs.dpi) }
    val opts = listOf(300 to "300", 350 to "350", 450 to "450", 600 to "600", 1200 to "HD (1200)")
    AlertDialog(
        onDismissRequest = { vm.askDpi = false },
        title = { Text("Độ phân giải hình ảnh (DPI)") },
        text = {
            Column {
                if (spec.pxW > 0) Text("Cỡ này nộp online, luôn lưu đúng ${spec.pxW} × ${spec.pxH} px.", color = Teal)
                opts.forEach { (d, label) ->
                    val w = spec.outWidth(d)
                    val h = if (spec.pxH > 0) spec.pxH else (spec.heightMm / 25.4f * d).toInt()
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { sel = d }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.RadioButton(selected = sel == d, onClick = { sel = d })
                        Text(label, Modifier.weight(1f), fontWeight = if (sel == d) FontWeight.SemiBold else FontWeight.Normal)
                        Text("$w × $h px", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (sel >= 1200) Text("Ảnh HD rất lớn – dùng khi cần in khổ to.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        },
        confirmButton = { Button(onClick = { vm.saveWithDpi(sel) }, modifier = Modifier.sakuga(FxKind.Impact, "LƯU!")) { Text("OK") } },
        dismissButton = { TextButton(onClick = { vm.askDpi = false }) { Text("Huỷ") } }
    )
}

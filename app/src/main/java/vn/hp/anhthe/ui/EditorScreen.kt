@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package vn.hp.anhthe.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.Screen
import vn.hp.anhthe.engine.Gemini
import vn.hp.anhthe.engine.Shirt
import vn.hp.anhthe.engine.Shirts
import vn.hp.anhthe.engine.Specs

private val BG_COLORS = listOf(
    "Trắng" to 0xFFFFFFFF.toInt(),
    "Xanh" to 0xFF2D7FE0.toInt(),
    "Xanh nhạt" to 0xFF9CCBF2.toInt(),
    "Xanh đậm" to 0xFF0D47A1.toInt(),
    "Xám nhạt" to 0xFFE4E6E9.toInt(),
    "Xám" to 0xFFB9BDC2.toInt(),
    "Kem" to 0xFFF3EEE3.toInt(),
    "Đỏ" to 0xFFD32F2F.toInt(),
)

@Composable
fun EditorScreen(vm: MainVm) {
    BackTo(vm, Screen.Home)
    var tab by rememberSaveable { mutableIntStateOf(1) }
    val tabs = listOf("Cỡ ảnh", "Nền", "Áo", "Làm đẹp", "Căn chỉnh", "AI")
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(vm.spec.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(vm.spec.label, style = MaterialTheme.typography.bodySmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { vm.go(Screen.Home) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
                },
                actions = {
                    IconButton(onClick = { vm.save() }) { Icon(Icons.Default.Save, "Lưu ảnh") }
                    IconButton(onClick = { vm.openPrint() }) { Icon(Icons.Default.Print, "In") }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            PreviewBox(vm, Modifier.weight(1f).fillMaxWidth())
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
            }
            Column(
                Modifier.fillMaxWidth().height(270.dp).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                when (tab) {
                    0 -> SizeTab(vm)
                    1 -> BackgroundTab(vm)
                    2 -> ShirtTab(vm)
                    3 -> BeautyTab(vm)
                    4 -> AlignTab(vm)
                    5 -> AiTab(vm)
                }
            }
        }
    }
}

@Composable
private fun PreviewBox(vm: MainVm, modifier: Modifier) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    Box(modifier.background(Color(0xFFDDE4EC)).padding(16.dp), contentAlignment = Alignment.Center) {
        val ratio = vm.spec.widthMm / vm.spec.heightMm
        Box(
            Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = true)
                .shadow(8.dp)
                .background(Color.White)
                .onSizeChanged { box = it }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, rotation ->
                        if (box.width > 0) vm.gesture(pan.x / box.width, pan.y / box.height, zoom, rotation)
                    }
                }
        ) {
            vm.preview?.let {
                Image(it.asImageBitmap(), "Xem trước", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            }
            if (vm.showGuides) {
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
        }
    }
}

// ---------------- Tabs ----------------

@Composable
private fun SizeTab(vm: MainVm) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(vm.spec.name, fontWeight = FontWeight.SemiBold)
            Text(vm.spec.label + if (vm.spec.note.isNotEmpty()) " · ${vm.spec.note}" else "", style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = { vm.openSizes(Screen.Editor) }) { Text("Tất cả cỡ") }
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (Specs.builtIn.take(6) + vm.customSpecs).forEach { s ->
            FilterChip(selected = vm.spec.id == s.id, onClick = { vm.pickSpec(s) }, label = { Text(s.name) })
        }
    }
    SwitchRow("Hiện đường căn", vm.showGuides, "Đỉnh đầu, cằm và trục giữa theo chuẩn cỡ ảnh") { vm.showGuides = it }
    if (!vm.hasFace) Text(
        "Không nhận ra khuôn mặt: dùng 2 ngón tay để kéo, phóng, xoay ảnh trong khung.",
        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun BackgroundTab(vm: MainVm) {
    val p = vm.params
    SwitchRow("Tách nền", p.removeBg, "Tắt để giữ nguyên nền ảnh gốc") { v -> vm.update { it.copy(removeBg = v) } }
    if (!p.removeBg) return
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BG_COLORS.forEach { (name, c) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Color(c))
                        .border(if (p.bgColor == c) 3.dp else 1.dp, if (p.bgColor == c) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                        .clickable { vm.setBg(c) },
                    contentAlignment = Alignment.Center
                ) { if (p.bgColor == c) Icon(Icons.Default.Check, null, tint = if (c == 0xFFFFFFFF.toInt()) Color.Black else Color.White) }
                Text(name, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    SectionTitle("Màu tự chọn")
    val r = (p.bgColor shr 16) and 255
    val g = (p.bgColor shr 8) and 255
    val b = p.bgColor and 255
    fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    LabeledSlider("Đỏ", r / 255f, 0f..1f, { "${(it * 255).toInt()}" }) { vm.setBg(rgb((it * 255).toInt(), g, b)) }
    LabeledSlider("Xanh lá", g / 255f, 0f..1f, { "${(it * 255).toInt()}" }) { vm.setBg(rgb(r, (it * 255).toInt(), b)) }
    LabeledSlider("Xanh dương", b / 255f, 0f..1f, { "${(it * 255).toInt()}" }) { vm.setBg(rgb(r, g, (it * 255).toInt())) }
    LabeledSlider("Viền tóc (− giữ nhiều, + cắt sát)", p.edge, -1f..1f, ::signedPct) { v -> vm.update { it.copy(edge = v) } }
}

@Composable
private fun ShirtTab(vm: MainVm) {
    val p = vm.params
    var askName by remember { mutableStateOf<Uri?>(null) }
    var toDelete by remember { mutableStateOf<Shirt?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { u -> askName = u } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Shirts.groups.forEach { g -> FilterChip(selected = vm.shirtGroup == g, onClick = { vm.setGroup(g) }, label = { Text(g) }) }
    }
    val list = vm.shirts.filter { it.group == vm.shirtGroup }
    LazyRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ShirtCell(selected = p.shirtId == null, label = "Không thay", onClick = { vm.selectShirt(null) }) {
                Icon(Icons.Default.Block, null, Modifier.size(32.dp), tint = Color.Gray)
            }
        }
        items(list, key = { it.id }) { s ->
            ShirtCell(
                selected = p.shirtId == s.id, label = s.name,
                onClick = { vm.selectShirt(s) },
                onLongClick = if (s.custom) ({ toDelete = s }) else null
            ) { ShirtThumb(s) }
        }
        item {
            ShirtCell(selected = false, label = "Thêm mẫu", onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Icon(Icons.Default.Add, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary) }
        }
    }
    if (list.isEmpty()) Text(
        "Nhóm này chưa có mẫu. Bấm \"Thêm mẫu\" để nạp ảnh áo PNG nền trong (hoặc nền trắng).",
        style = MaterialTheme.typography.bodySmall
    )
    if (p.shirtId != null) {
        LabeledSlider("Kích cỡ áo", p.shirtScale, 0.6f..1.6f) { v -> vm.update { it.copy(shirtScale = v) } }
        LabeledSlider("Độ rộng vai", p.shirtWidth, 0.7f..1.5f) { v -> vm.update { it.copy(shirtWidth = v) } }
        LabeledSlider("Lên / xuống", p.shirtDy, -0.4f..0.4f, ::signedPct) { v -> vm.update { it.copy(shirtDy = v) } }
        LabeledSlider("Trái / phải", p.shirtDx, -0.2f..0.2f, ::signedPct) { v -> vm.update { it.copy(shirtDx = v) } }
        OutlinedButton(onClick = { vm.rememberShirtAdjust() }) { Text("Nhớ vị trí này cho mẫu áo") }
    }
    Text("Nhấn giữ mẫu tự thêm để xoá.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

    askName?.let { uri ->
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askName = null },
            title = { Text("Thêm mẫu áo – nhóm ${vm.shirtGroup}") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("Tên mẫu") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { askName = null; vm.importShirt(uri, name) }) { Text("Thêm") } },
            dismissButton = { TextButton(onClick = { askName = null }) { Text("Huỷ") } }
        )
    }
    toDelete?.let { s ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Xoá mẫu \"${s.name}\"?") },
            confirmButton = { TextButton(onClick = { vm.deleteShirt(s); toDelete = null }) { Text("Xoá") } },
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
    Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFE3EAF2),
            border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color(0xFFC5CED8)),
            modifier = Modifier.size(76.dp).clip(RoundedCornerShape(12.dp))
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
private fun BeautyTab(vm: MainVm) {
    val p = vm.params
    LabeledSlider("Mịn da", p.smooth, 0f..1f) { v -> vm.update { it.copy(smooth = v) } }
    LabeledSlider("Sáng da", p.whiten, 0f..1f) { v -> vm.update { it.copy(whiten = v) } }
    LabeledSlider("Độ sáng", p.brightness, -1f..1f, ::signedPct) { v -> vm.update { it.copy(brightness = v) } }
    LabeledSlider("Tương phản", p.contrast, -1f..1f, ::signedPct) { v -> vm.update { it.copy(contrast = v) } }
    LabeledSlider("Độ bão hoà màu", p.saturation, -1f..1f, ::signedPct) { v -> vm.update { it.copy(saturation = v) } }
    LabeledSlider("Độ nét", p.sharpen, 0f..1f) { v -> vm.update { it.copy(sharpen = v) } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { vm.saveBeautyDefault() }) { Text("Lưu làm mặc định") }
        OutlinedButton(onClick = { vm.resetBeauty() }) { Text("Đặt lại") }
    }
}

@Composable
private fun AlignTab(vm: MainVm) {
    val p = vm.params
    Text(
        "Mẹo: dùng 2 ngón tay trên khung ảnh để kéo, phóng to/nhỏ và xoay.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    SwitchRow("Tự căn thẳng đầu", p.autoStraighten, "Dựa theo đường nối hai mắt") { v -> vm.update { it.copy(autoStraighten = v) } }
    LabeledSlider("Thu phóng", p.zoom, 0.4f..2.5f) { v -> vm.update { it.copy(zoom = v) } }
    LabeledSlider("Xoay", p.rotate, -20f..20f, ::deg) { v -> vm.update { it.copy(rotate = v) } }
    LabeledSlider("Ngang", p.dx, -0.4f..0.4f, ::signedPct) { v -> vm.update { it.copy(dx = v) } }
    LabeledSlider("Dọc", p.dy, -0.4f..0.4f, ::signedPct) { v -> vm.update { it.copy(dy = v) } }
    SwitchRow("Hiện đường căn", vm.showGuides) { vm.showGuides = it }
    OutlinedButton(onClick = { vm.resetAlign() }) { Text("Căn tự động lại") }
}

@Composable
private fun AiTab(vm: MainVm) {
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
        "AI xử lý ảnh gốc rồi tự tách nền và căn lại. Ảnh được gửi lên Google Gemini.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(6.dp))
    val actions = listOf(
        "Làm nét & phục hồi ảnh" to Gemini.ENHANCE,
        "Mặc vest (nam)" to Gemini.SUIT_MEN,
        "Mặc sơ mi trắng (nam)" to Gemini.SHIRT_MEN,
        "Sơ mi + vest (nữ)" to Gemini.BLOUSE_WOMEN,
        "Áo dài trắng (nữ)" to Gemini.AO_DAI,
        "Áo sơ mi học sinh" to Gemini.KIDS,
    )
    actions.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (label, prompt) ->
                OutlinedButton(onClick = { vm.runAi(prompt) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    var custom by remember { mutableStateOf("") }
    OutlinedTextField(
        custom, { custom = it }, label = { Text("Yêu cầu riêng (tiếng Việt hoặc Anh)") },
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
        Button(enabled = custom.isNotBlank(), onClick = {
            vm.runAi(custom + ". Keep the person's face and identity exactly the same, photorealistic portrait.")
        }) { Text("Chạy AI") }
        if (vm.aiApplied) OutlinedButton(onClick = { vm.undoAi() }) { Text("Về ảnh gốc") }
    }
}

@file:OptIn(ExperimentalMaterial3Api::class)

package vn.hp.anhthe.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.PosMode
import vn.hp.anhthe.Screen

/** Bước "Căn chỉnh chân dung vào khung": zoom 2 ngón, phản chiếu, xoay, sửa nghiêng. */
@Composable
fun PositionScreen(vm: MainVm) {
    BackHandler { vm.go(Screen.Home) }
    var panel by remember { mutableStateOf(1) } // 0 = không, 1 = sửa nghiêng, 2 = thu phóng
    var box by remember { mutableStateOf(IntSize.Zero) }
    val p = vm.params
    Scaffold(
        containerColor = Color(0xFF1E2124),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E2124), titleContentColor = Color.White),
                navigationIcon = { IconButton(onClick = { vm.go(Screen.Home) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color.White) } },
                title = { Text(if (vm.posMode == PosMode.Trim) "Cắt ảnh · ${vm.spec.shortLabel}" else "Căn vị trí · ${vm.spec.shortLabel}") },
                actions = {
                    Button(onClick = { vm.positionNext() }, modifier = Modifier.padding(end = 8.dp).sakuga(FxKind.Impact)) {
                        Text(if (vm.posMode == PosMode.Trim) "Lưu" else "Tiếp theo")
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            val dens = androidx.compose.ui.platform.LocalDensity.current
            Box(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().padding(horizontal = 56.dp, vertical = 64.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.aspectRatio(vm.spec.widthMm / vm.spec.heightMm, matchHeightConstraintsFirst = true)
                        .onSizeChanged { box = it }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, rotation ->
                                if (box.width > 0) vm.gesture(pan.x / box.width, pan.y / box.height, zoom, rotation)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Ảnh gốc tràn ra ngoài khung (phần ngoài khung bị làm tối)
                    val k = 1f + 2f * vn.hp.anhthe.CONTEXT_MARGIN
                    vm.preview?.let {
                        with(dens) {
                            Image(
                                it.asImageBitmap(), null,
                                Modifier.requiredSize((box.width * k).toDp(), (box.height * k).toDp()),
                                contentScale = ContentScale.FillBounds
                            )
                        }
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        val mx = size.width * vn.hp.anhthe.CONTEXT_MARGIN
                        val my = size.height * vn.hp.anhthe.CONTEXT_MARGIN
                        val dim = Color(0xB3000000)
                        drawRect(dim, Offset(-mx, -my), Size(size.width + 2 * mx, my))
                        drawRect(dim, Offset(-mx, size.height), Size(size.width + 2 * mx, my))
                        drawRect(dim, Offset(-mx, 0f), Size(mx, size.height))
                        drawRect(dim, Offset(size.width, 0f), Size(mx, size.height))
                        // Lưới chia 3 trong khung
                        val g = Color(0x40FFFFFF)
                        for (i in 1..2) {
                            drawLine(g, Offset(size.width * i / 3, 0f), Offset(size.width * i / 3, size.height), 1.5f)
                            drawLine(g, Offset(0f, size.height * i / 3), Offset(size.width, size.height * i / 3), 1.5f)
                        }
                        drawRect(Color.White, Offset.Zero, size, style = Stroke(2f))
                    }
                    HeadOutline(vm)
                    DimensionRulers(vm.spec, vm.prefs.dpi, Color(0xFFB8C0C8))
                }
                Column(
                    Modifier.align(Alignment.TopCenter).clip(RoundedCornerShape(12.dp)).background(Color(0x99000000))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Dùng hai ngón tay để zoom ảnh", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    Text("Căn chỉnh chân dung vào khung", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (panel == 1) Column(Modifier.background(Color(0xFF2A2E33)).padding(horizontal = 16.dp, vertical = 4.dp)) {
                BubbleSlider("Sửa chữa", p.rotate, -45f..45f, dark = true) { v -> vm.update { it.copy(rotate = v) } }
            }
            if (panel == 2) Column(Modifier.background(Color(0xFF2A2E33)).padding(horizontal = 16.dp, vertical = 4.dp)) {
                DarkSlider("Thu phóng", p.zoom, 0.4f..2.5f, ::pct) { v -> vm.update { it.copy(zoom = v) } }
                Row {
                    TextButton(onClick = { vm.resetAlign() }) { Text("Căn tự động lại", color = Teal) }
                    TextButton(onClick = { vm.update { it.copy(autoStraighten = !it.autoStraighten) } }) {
                        Text(if (p.autoStraighten) "Tắt tự căn thẳng" else "Bật tự căn thẳng", color = Teal)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Color(0xFF16181B)).navigationBarsPadding().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                PosButton(Icons.Default.Tune, "Chỉnh sửa", panel == 2) { panel = if (panel == 2) 0 else 2 }
                PosButton(Icons.Default.Flip, "Phản chiếu", false) { vm.transformSource(mirror = true) }
                PosButton(Icons.Default.RotateRight, "Xoay", false) { vm.transformSource(mirror = false) }
                PosButton(Icons.Default.Straighten, "Sửa chữa", panel == 1) { panel = if (panel == 1) 0 else 1 }
            }
        }
    }
}

@Composable
private fun DarkSlider(label: String, v: Float, r: ClosedFloatingPointRange<Float>, f: (Float) -> String, on: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, modifier = Modifier.weight(1f))
        Text(f(v), color = Teal, fontWeight = FontWeight.SemiBold)
    }
    androidx.compose.material3.Slider(value = v, onValueChange = on, valueRange = r)
}

@Composable
private fun PosButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.sakuga().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = if (selected) Teal else Color.White)
        Text(label, color = if (selected) Teal else Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

/** Khung đầu + vai theo chuẩn cỡ ảnh (giống HeadOutlineView). */
@Composable
fun HeadOutline(vm: MainVm) {
    val s = vm.spec
    Canvas(Modifier.fillMaxSize()) {
        val c = Color(0xEEFFFFFF)
        val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
        val headH = s.headRatio * size.height
        val headW = headH * 0.74f
        val top = s.topRatio * size.height
        val cx = size.width / 2
        drawOval(Color(0x55000000), Offset(cx - headW / 2, top), Size(headW, headH), style = Stroke(6f))
        drawOval(c, Offset(cx - headW / 2, top), Size(headW, headH), style = Stroke(3f, pathEffect = dash))
        val ovalBottom = top + headH
        val shoulderY = ovalBottom + (size.height - ovalBottom) * 0.5f
        val path = Path().apply {
            moveTo(size.width * 0.02f, size.height)
            cubicTo(size.width * 0.05f, shoulderY, cx - headW * 0.6f, shoulderY, cx - headW * 0.28f, ovalBottom - headH * 0.03f)
            moveTo(size.width * 0.98f, size.height)
            cubicTo(size.width * 0.95f, shoulderY, cx + headW * 0.6f, shoulderY, cx + headW * 0.28f, ovalBottom - headH * 0.03f)
        }
        drawPath(path, c, style = Stroke(3f, pathEffect = dash))
        // Đường đỉnh đầu và cằm
        drawLine(Color(0xAAFF5252), Offset(0f, top), Offset(size.width, top), 2f, pathEffect = dash)
        drawLine(Color(0xAAFF5252), Offset(0f, ovalBottom), Offset(size.width, ovalBottom), 2f, pathEffect = dash)
    }
}

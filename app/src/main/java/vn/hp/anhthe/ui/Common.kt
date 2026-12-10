package vn.hp.anhthe.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import vn.hp.anhthe.engine.Work
import java.util.Locale

val Teal = Color(0xFF19A589)
val TealDark = Color(0xFF0F7A66)
val PageBg = Color(0xFFF6F7F9)

private val Scheme = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F2EB),
    onPrimaryContainer = Color(0xFF00382D),
    secondary = Color(0xFF3D7BF7),
    secondaryContainer = Color(0xFFDCE7FF),
    background = Color.Transparent,
    surface = Color.White,
    surfaceVariant = Color(0xFFF0F2F5),
    surfaceContainer = Color(0xFFF2F4F6),
    surfaceContainerHigh = Color(0xFFECEFF2),
    surfaceContainerLow = Color(0xFFF8F9FA),
    surfaceContainerLowest = Color.White,
)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Scheme, content = content)

fun pct(v: Float) = "${(v * 100).toInt()}%"
fun signedPct(v: Float) = (if (v > 0) "+" else "") + "${(v * 100).toInt()}%"
fun deg(v: Float) = String.format(Locale.US, "%.1f°", v)

@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String = ::pct,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(format(value), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, sub: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

/** Nút tròn có biểu tượng + chữ bên dưới, kiểu lưới công cụ. */
@Composable
fun ToolCircle(icon: ImageVector, label: String, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.sakuga(FxKind.Impact).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(Color.White)
                .padding(1.dp).clip(CircleShape).background(Color(0xFFF7F8FA)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, Modifier.size(30.dp), tint = tint) }
        Text(
            label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp), maxLines = 2
        )
    }
}

/** Ô số có nút − / + (nhấn giữ hoặc bấm nhiều lần). */
@Composable
fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        RepeatButton(Icons.Default.Remove, "Giảm", onMinus)
        Text(value, Modifier.width(72.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
        RepeatButton(Icons.Default.Add, "Tăng", onPlus)
    }
}

fun shareWork(ctx: Context, w: Work) {
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", w.file)
    val i = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(i, "Chia sẻ ảnh thẻ").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

val CardShape = RoundedCornerShape(16.dp)
val Spacing = Arrangement.spacedBy(12.dp)

@Composable
fun BackTo(vm: vn.hp.anhthe.MainVm, s: vn.hp.anhthe.Screen) = androidx.activity.compose.BackHandler { vm.go(s) }

/** Nút nhấn giữ để lặp nhanh (giống "nhấn và giữ − hoặc +" của app gốc). */
@Composable
fun RepeatButton(icon: ImageVector, desc: String, action: () -> Unit) {
    val latest = androidx.compose.runtime.rememberUpdatedState(action)
    Box(
        Modifier.size(44.dp).sakuga().clip(CircleShape).background(Color(0xFFE3F4EF))
            .pointerInput(Unit) {
                kotlinx.coroutines.coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown()
                        latest.value()
                        val job = launch {
                            kotlinx.coroutines.delay(420)
                            while (true) { latest.value(); kotlinx.coroutines.delay(70) }
                        }
                        waitForUpOrCancellation()
                        job.cancel()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) { Icon(icon, desc, tint = TealDark) }
}

// ================= Giao diện 2026: kính mờ (Liquid Glass) =================

/** Nền gradient pha màu nhẹ với các "đốm sáng" – nền cho toàn app. */
@Composable
fun AppBackground() {
    androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) {
        drawRect(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(Color(0xFFEFF7F5), Color(0xFFF2F1FB), Color(0xFFF7F3EE))
            )
        )
        fun blob(cx: Float, cy: Float, r: Float, c: Color) = drawCircle(
            androidx.compose.ui.graphics.Brush.radialGradient(listOf(c, Color.Transparent), androidx.compose.ui.geometry.Offset(cx, cy), r),
            r, androidx.compose.ui.geometry.Offset(cx, cy)
        )
        blob(size.width * 0.1f, size.height * 0.08f, size.width * 0.75f, Color(0x5539D3A8))
        blob(size.width * 0.95f, size.height * 0.3f, size.width * 0.7f, Color(0x447C6CF2))
        blob(size.width * 0.2f, size.height * 0.85f, size.width * 0.8f, Color(0x3348B5FF))
    }
}

/** Mặt kính: nền trắng trong mờ + viền sáng chuyển sắc + bóng mềm. */
fun Modifier.glass(
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp),
    alpha: Float = 0.62f,
    elevation: androidx.compose.ui.unit.Dp = 10.dp,
): Modifier = this
    .shadow(elevation, shape, ambientColor = Color(0x3319A589), spotColor = Color(0x2219A589))
    .clip(shape)
    .background(
        androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(Color.White.copy(alpha = alpha + 0.12f), Color.White.copy(alpha = alpha))
        )
    )
    .border(
        1.dp,
        androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.25f), Color(0x5519A589))),
        shape
    )

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
val GlassBarColors @Composable get() = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent
)

/**
 * Thước kích thước quanh khung ảnh (giống app gốc): trên = rộng px, trái = cao px,
 * phải = cao mm, dưới = rộng mm. Vẽ ra ngoài mép khung.
 */
@Composable
fun DimensionRulers(spec: vn.hp.anhthe.engine.PhotoSpec, dpi: Int, color: Color = Color(0xFF8A9199)) {
    val pw = spec.outWidth(dpi)
    val ph = if (spec.pxH > 0) spec.pxH else (spec.heightMm / 25.4f * dpi).toInt()
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val gap = 8.dp.toPx()
        val tick = 4.dp.toPx()
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgbCompat(); textSize = 10.dp.toPx(); textAlign = android.graphics.Paint.Align.CENTER
        }
        val lw = 1.dp.toPx()
        fun hLine(y: Float, label: String) {
            drawLine(color, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), lw)
            drawLine(color, androidx.compose.ui.geometry.Offset(0f, y - tick), androidx.compose.ui.geometry.Offset(0f, y + tick), lw)
            drawLine(color, androidx.compose.ui.geometry.Offset(size.width, y - tick), androidx.compose.ui.geometry.Offset(size.width, y + tick), lw)
            val tw = paint.measureText(label) + 8.dp.toPx()
            drawRect(Color(0xFFF4F6F8), androidx.compose.ui.geometry.Offset(size.width / 2 - tw / 2, y - 6.dp.toPx()), androidx.compose.ui.geometry.Size(tw, 12.dp.toPx()))
            drawContext.canvas.nativeCanvas.drawText(label, size.width / 2, y + 3.5f.dp.toPx(), paint)
        }
        fun vLine(x: Float, label: String) {
            drawLine(color, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), lw)
            drawLine(color, androidx.compose.ui.geometry.Offset(x - tick, 0f), androidx.compose.ui.geometry.Offset(x + tick, 0f), lw)
            drawLine(color, androidx.compose.ui.geometry.Offset(x - tick, size.height), androidx.compose.ui.geometry.Offset(x + tick, size.height), lw)
            val nc = drawContext.canvas.nativeCanvas
            nc.save(); nc.rotate(-90f, x, size.height / 2)
            val tw = paint.measureText(label) + 8.dp.toPx()
            nc.drawRect(x - tw / 2, size.height / 2 - 6.dp.toPx(), x + tw / 2, size.height / 2 + 6.dp.toPx(),
                android.graphics.Paint().apply { this.color = 0xFFF4F6F8.toInt() })
            nc.drawText(label, x, size.height / 2 + 3.5f.dp.toPx(), paint)
            nc.restore()
        }
        hLine(-gap, "$pw px")
        vLine(-gap, "$ph px")
        vLine(size.width + gap, "${vn.hp.anhthe.engine.PhotoSpec.fmt(spec.heightMm)} mm")
        hLine(size.height + gap, "${vn.hp.anhthe.engine.PhotoSpec.fmt(spec.widthMm)} mm")
    }
}

private fun Color.toArgbCompat(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()
)

/** Thanh trượt hai chiều có bong bóng số ở giữa (giống "Sửa chữa" của app gốc). */
@Composable
fun BubbleSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, dark: Boolean = false, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "$label ${value.toInt()}", color = Color.White, style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (value.toInt() != 0) Teal else Color(0xFF8A9199))
                .padding(horizontal = 10.dp, vertical = 2.dp)
        )
        androidx.compose.material3.Slider(
            value = value, onValueChange = { onChange(kotlin.math.round(it)) }, valueRange = range,
            colors = androidx.compose.material3.SliderDefaults.colors(
                inactiveTrackColor = if (dark) Color(0x44FFFFFF) else Color(0xFFD9DEE3)
            )
        )
    }
}

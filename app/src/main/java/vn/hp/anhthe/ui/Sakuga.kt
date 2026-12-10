package vn.hp.anhthe.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Các loại hiệu ứng kiểu anime (sakuga). */
enum class FxKind(val ms: Int) { Pop(380), Impact(560), Shutter(720), Success(950), Slash(480), Smoke(650) }

class FxItem(val kind: FxKind, val x: Float, val y: Float, val start: Long, val seed: Int, val text: String?)

object Fx {
    val items = mutableStateListOf<FxItem>()
    var enabled by mutableStateOf(true)
    var tick by mutableIntStateOf(0)
        private set

    private val impactWords = listOf("BỤP!", "CỐP!", "BÙM!", "PẶC!")

    fun spawn(kind: FxKind, pos: Offset, text: String? = null) {
        if (!enabled) return
        val t = text ?: when (kind) {
            FxKind.Impact -> impactWords.random()
            FxKind.Shutter -> "TÁCH!"
            FxKind.Success -> "XONG!"
            FxKind.Slash -> "XOẸT!"
            else -> null
        }
        items += FxItem(kind, pos.x, pos.y, System.nanoTime(), Random.nextInt(), t)
        while (items.size > 10) items.removeAt(0)
        tick++
    }
}

private val Yellow = Color(0xFFFFD60A)
private val Ink = Color(0xFF111111)
private val Pink = Color(0xFFFF4D8D)

/**
 * Chuyển động kiểu anime cho nút: nhấn thì bẹp (squash), thả thì nảy vượt (overshoot),
 * đồng thời bắn hiệu ứng tại điểm chạm. Không chặn sự kiện click của nút.
 */
fun Modifier.sakuga(kind: FxKind = FxKind.Pop, text: String? = null): Modifier = composed {
    val squash = remember { Animatable(1f) }
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val scope = rememberCoroutineScope()
    this
        .graphicsLayer {
            val s = squash.value
            scaleY = s
            scaleX = 1f + (1f - s) * 0.55f
        }
        .onGloballyPositioned { coords = it }
        .pointerInput(kind, text) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (Fx.enabled) scope.launch { squash.animateTo(0.86f, tween(70)) }
                val up = waitForUpOrCancellation(PointerEventPass.Initial)
                scope.launch { squash.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = 650f)) }
                val c = coords
                if (up != null && c != null && c.isAttached) Fx.spawn(kind, c.localToRoot(up.position), text)
            }
        }
}

/** Lớp phủ vẽ mọi hiệu ứng, đặt trên cùng giao diện. */
@Composable
fun FxOverlay() {
    var now by remember { mutableLongStateOf(System.nanoTime()) }
    LaunchedEffect(Fx.tick) {
        while (Fx.items.isNotEmpty()) {
            withFrameNanos { now = it }
            Fx.items.removeAll { (now - it.start) / 1_000_000 > it.kind.ms }
        }
    }
    if (Fx.items.isEmpty()) return
    Canvas(Modifier.fillMaxSize()) {
        val n = now
        for (it in Fx.items.toList()) {
            val t = ((n - it.start) / 1_000_000f / it.kind.ms).coerceIn(0f, 1f)
            drawFx(it, t)
        }
    }
}

private fun easeOut(t: Float) = 1f - (1f - t) * (1f - t) * (1f - t)

private fun DrawScope.drawFx(f: FxItem, t: Float) {
    val c = Offset(f.x, f.y)
    val rnd = Random(f.seed)
    val e = easeOut(t)
    val u = 1.dp.toPx()
    when (f.kind) {
        FxKind.Pop -> {
            drawCircle(Teal.copy(alpha = 1f - t), 10 * u + 26 * u * e, c, style = Stroke(4 * u * (1 - t)))
            sparks(c, rnd, 6, 90 * u, t, u)
        }
        FxKind.Impact -> impact(c, rnd, t, e, u, 1f)
        FxKind.Shutter -> {
            impact(c, rnd, t, e, u, 1.8f)
            speedLines(rnd, t, u)
        }
        FxKind.Success -> {
            star(c, 30 * u + 60 * u * e, 1f - t)
            repeat(16) {
                val a = rnd.nextFloat() * 2 * PI.toFloat()
                val v = (120 + rnd.nextInt(160)) * u
                val p = Offset(c.x + cos(a) * v * e, c.y + sin(a) * v * e + 160 * u * t * t)
                val col = listOf(Teal, Yellow, Pink, Color.White)[it % 4]
                drawCircle(Ink.copy(alpha = 1 - t), (7 - 4 * t) * u + 1.5f * u, p)
                drawCircle(col.copy(alpha = 1 - t), (7 - 4 * t) * u, p)
            }
        }
        FxKind.Slash -> {
            val len = 140 * u
            val prog = (t * 2.2f).coerceAtMost(1f)
            val a = -0.6f
            val dx = cos(a) * len
            val dy = sin(a) * len
            val start = Offset(c.x - dx / 2, c.y - dy / 2)
            val end = Offset(start.x + dx * prog, start.y + dy * prog)
            val w = 14 * u * (1 - t)
            drawLine(Ink.copy(alpha = 1 - t), start, end, w + 4 * u)
            drawLine(Color.White.copy(alpha = 1 - t), start, end, w)
            sparks(end, rnd, 8, 110 * u, t, u)
        }
        FxKind.Smoke -> repeat(7) {
            val a = rnd.nextFloat() * 2 * PI.toFloat()
            val p = Offset(c.x + cos(a) * 40 * u * e, c.y + sin(a) * 30 * u * e - 20 * u * t)
            drawCircle(Color(0xFFBFC4CA).copy(alpha = 0.7f * (1 - t)), (10 + rnd.nextInt(10)) * u * (0.6f + e), p)
        }
    }
    f.text?.let { sfx(it, Offset(c.x + 26 * u, c.y - 38 * u), t, u, if (f.kind == FxKind.Shutter) 1.5f else 1f) }
}

private fun DrawScope.impact(c: Offset, rnd: Random, t: Float, e: Float, u: Float, k: Float) {
    // Chớp sáng lõi
    drawCircle(Color.White.copy(alpha = 0.9f * (1 - t)), (16 + 26 * t) * u * k, c)
    // Vòng sóng xung kích
    drawCircle(Teal.copy(alpha = 1 - t), (20 + 80 * e) * u * k, c, style = Stroke(7 * u * (1 - t) + 0.5f))
    // Tia gai (speed spikes)
    val n = 14
    for (i in 0 until n) {
        val a = (i + rnd.nextFloat() * 0.5f) / n * 2 * PI.toFloat()
        val r0 = (22 + 44 * e) * u * k
        val r1 = r0 + (44 * (1 - t) + 8) * u * k * (0.6f + rnd.nextFloat() * 0.6f)
        val bw = 5 * u * (1 - t) * k
        val nx = -sin(a); val ny = cos(a)
        val p = Path().apply {
            moveTo(c.x + cos(a) * r0 + nx * bw, c.y + sin(a) * r0 + ny * bw)
            lineTo(c.x + cos(a) * r1, c.y + sin(a) * r1)
            lineTo(c.x + cos(a) * r0 - nx * bw, c.y + sin(a) * r0 - ny * bw)
            close()
        }
        drawPath(p, (if (i % 2 == 0) Ink else Yellow).copy(alpha = 1 - t))
    }
    sparks(c, rnd, 10, 200 * u * k, t, u)
}

private fun DrawScope.sparks(c: Offset, rnd: Random, n: Int, speed: Float, t: Float, u: Float) {
    repeat(n) {
        val a = rnd.nextFloat() * 2 * PI.toFloat()
        val v = speed * (0.5f + rnd.nextFloat() * 0.6f)
        val d = v * easeOut(t) * 0.6f
        val p = Offset(c.x + cos(a) * d, c.y + sin(a) * d + 90 * u * t * t)
        drawCircle((if (it % 3 == 0) Color.White else Yellow).copy(alpha = 1 - t), 3.2f * u * (1 - t) + 0.6f * u, p)
    }
}

private fun DrawScope.speedLines(rnd: Random, t: Float, u: Float) {
    val cx = size.width / 2; val cy = size.height / 2
    val r = maxOf(size.width, size.height)
    repeat(46) {
        val a = rnd.nextFloat() * 2 * PI.toFloat()
        val inner = r * (0.42f + rnd.nextFloat() * 0.18f) + r * 0.1f * t
        drawLine(
            Ink.copy(alpha = 0.55f * (1 - t)),
            Offset(cx + cos(a) * inner, cy + sin(a) * inner),
            Offset(cx + cos(a) * r, cy + sin(a) * r),
            (2 + rnd.nextInt(5)) * u
        )
    }
}

private fun DrawScope.star(c: Offset, r: Float, alpha: Float) {
    val p = Path()
    for (i in 0 until 16) {
        val a = i / 16f * 2 * PI.toFloat() - PI.toFloat() / 2
        val rr = if (i % 2 == 0) r else r * 0.45f
        val x = c.x + cos(a) * rr; val y = c.y + sin(a) * rr
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, Yellow.copy(alpha = alpha))
    drawPath(p, Ink.copy(alpha = alpha), style = Stroke(3f))
}

/** Chữ tượng thanh kiểu manga: viền đen dày, nền vàng, nghiêng, bật nảy. */
private fun DrawScope.sfx(text: String, at: Offset, t: Float, u: Float, k: Float) {
    val pop = when {
        t < 0.22f -> t / 0.22f * 1.35f
        t < 0.38f -> 1.35f - (t - 0.22f) / 0.16f * 0.35f
        else -> 1f
    }
    val alpha = if (t > 0.7f) (1 - t) / 0.3f else 1f
    if (pop <= 0.01f || alpha <= 0f) return
    val size = 24 * u * k * pop
    val tf = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = tf; textSize = size; style = Paint.Style.STROKE; strokeWidth = size * 0.22f
        strokeJoin = Paint.Join.ROUND; color = Ink.copy(alpha = alpha).toArgb(); textAlign = Paint.Align.CENTER
    }
    val fill = Paint(stroke).apply { style = Paint.Style.FILL; color = Yellow.copy(alpha = alpha).toArgb() }
    rotate(-12f, at) {
        drawContext.canvas.nativeCanvas.apply {
            drawText(text, at.x, at.y - 6 * u * t, stroke)
            drawText(text, at.x, at.y - 6 * u * t, fill)
        }
    }
}

/** Thanh tiến độ kiểu anime: sọc chéo chạy, đầu thanh loé sáng. progress < 0 = chạy vô định. */
@Composable
fun SakugaProgress(progress: Float, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "sk")
    val shift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Restart), label = "shift")
    val glow by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "glow")
    Canvas(modifier.fillMaxWidth().height(22.dp)) {
        val h = size.height
        val r = CornerRadius(h / 2, h / 2)
        drawRoundRect(Ink, size = size, cornerRadius = r)
        drawRoundRect(Color(0xFF2B2F33), Offset(3f, 3f), Size(size.width - 6, h - 6), cornerRadius = r)
        val p = if (progress < 0f) 1f else progress.coerceIn(0f, 1f)
        val w = (size.width - 6) * p
        if (w <= 1f) return@Canvas
        val clip = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(3f, 3f, 3f + w, h - 3f, r))
        }
        clipPath(clip) {
            drawRect(Brush.horizontalGradient(listOf(Teal, Color(0xFF3DDC97), Yellow), 0f, size.width), Offset(3f, 3f), Size(w, h - 6))
            val step = h * 1.2f
            var x = -step * 2 + shift * step
            while (x < w + step) {
                val s = Path().apply {
                    moveTo(x, h); lineTo(x + step * 0.45f, h); lineTo(x + step * 0.45f + h, 0f); lineTo(x + h, 0f); close()
                }
                drawPath(s, Color.White.copy(alpha = 0.22f))
                x += step
            }
            if (progress < 0f) {
                val bx = (shift * 1.4f - 0.2f) * size.width
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.6f), Color.Transparent), bx - 60f, bx + 60f), Offset(bx - 60f, 0f), Size(120f, h))
            }
        }
        if (progress >= 0f) {
            val hx = 3f + w
            drawCircle(Color.White.copy(alpha = glow), h * 0.42f, Offset(hx - h * 0.3f, h / 2))
            drawLine(Yellow.copy(alpha = glow), Offset(hx - h * 0.3f, 0f), Offset(hx - h * 0.3f, h), 3f)
        }
    }
}

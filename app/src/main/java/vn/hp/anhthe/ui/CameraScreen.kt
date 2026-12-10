package vn.hp.anhthe.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size as CSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.launch
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.Screen
import vn.hp.anhthe.engine.PhotoSpec
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Khung ảnh thẻ trên màn hình camera. */
private fun frameRect(vw: Float, vh: Float, spec: PhotoSpec): Rect {
    val ratio = spec.widthMm / spec.heightMm
    var fw = vw * 0.80f
    var fh = fw / ratio
    val maxH = vh * 0.62f
    if (fh > maxH) { fh = maxH; fw = fh * ratio }
    val left = (vw - fw) / 2f
    val top = (vh - fh) / 2f - vh * 0.03f
    return Rect(left, top, left + fw, top + fh)
}

private class FaceState(val tip: String, val good: Boolean)

private fun evaluate(faces: List<Face>, iw: Int, ih: Int, vw: Float, vh: Float, front: Boolean, spec: PhotoSpec): FaceState {
    if (faces.isEmpty()) return FaceState("Đưa khuôn mặt vào khung", false)
    if (faces.size > 1) return FaceState("Chỉ để một người trong khung", false)
    val f = faces[0]
    val scale = max(vw / iw, vh / ih)
    val ox = (vw - iw * scale) / 2f
    val oy = (vh - ih * scale) / 2f
    val b = f.boundingBox
    var cx = b.exactCenterX() * scale + ox
    if (front) cx = vw - cx
    val bottom = b.bottom * scale + oy
    val headH = b.height() * scale * 1.52f
    val fr = frameRect(vw, vh, spec)
    val target = spec.headRatio * fr.height
    val r = headH / target
    val crown = bottom - headH
    val targetCrown = fr.top + spec.topRatio * fr.height
    return when {
        r < 0.78f -> FaceState("Lại gần hơn một chút", false)
        r > 1.25f -> FaceState("Lùi ra xa hơn một chút", false)
        abs(cx - fr.center.x) > fr.width * 0.12f -> FaceState("Đưa mặt vào giữa khung", false)
        crown - targetCrown > fr.height * 0.10f -> FaceState("Nâng máy lên / hạ thấp đầu theo khung", false)
        targetCrown - crown > fr.height * 0.10f -> FaceState("Hạ máy xuống theo khung", false)
        abs(f.headEulerAngleZ) > 7f -> FaceState("Giữ đầu thẳng", false)
        abs(f.headEulerAngleY) > 12f -> FaceState("Nhìn thẳng vào máy ảnh", false)
        else -> FaceState("Tốt! Giữ yên và bấm chụp", true)
    }
}

@Composable
fun CameraScreen(vm: MainVm) {
    val ctx = LocalContext.current
    BackHandler { vm.go(Screen.Home) }
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val gallery = rememberGalleryPicker { vm.loadImage(it) }
    LaunchedEffect(Unit) { if (!granted) perm.launch(Manifest.permission.CAMERA) }

    if (!granted) {
        Column(
            Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Cần quyền máy ảnh để chụp ảnh thẻ", color = Color.White, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { perm.launch(Manifest.permission.CAMERA) }) { Text("Cho phép máy ảnh") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = gallery) { Text("Chọn ảnh từ Album", color = Color.White) }
            TextButton(onClick = { vm.go(Screen.Home) }) { Text("Quay lại", color = Color.White) }
        }
        return
    }
    CameraContent(vm, gallery)
}

@Composable
private fun CameraContent(vm: MainVm, gallery: () -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val spec = vm.spec
    var back by remember { mutableStateOf(vm.prefs.backCamera) }
    var flash by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(vm.prefs.autoCapture) }
    var tip by remember { mutableStateOf("Đưa khuôn mặt vào khung") }
    var good by remember { mutableStateOf(false) }
    var goodSince by remember { mutableLongStateOf(0L) }
    var capturing by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(!vm.prefs.guideShown) }
    var viewW by remember { mutableStateOf(1f) }
    var viewH by remember { mutableStateOf(1f) }
    val flashAnim = remember { Animatable(0f) }
    var timer by remember { mutableStateOf(0) }      // 0 / 3 / 5 / 10 giây
    var countdown by remember { mutableStateOf(0) }
    var grid by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(true) }
    var screenFlash by remember { mutableStateOf(false) }

    val executor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(ctx).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val detector = remember {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST).build()
        )
    }
    val selector4x3 = remember {
        ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(Size(3264, 2448), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
            .build()
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setResolutionSelector(selector4x3)
            .build()
    }
    val analysis = remember {
        ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                    .build()
            )
            .build()
    }

    fun doCapture() {
        scope.launch { flashAnim.snapTo(0.9f); flashAnim.animateTo(0f, tween(350)) }
        imageCapture.flashMode = if (flash && back) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        imageCapture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                ContextCompat.getMainExecutor(ctx).execute { screenFlash = false }
                val rot = image.imageInfo.rotationDegrees
                var bmp: Bitmap = image.toBitmap()
                image.close()
                // Thu nhỏ + xoay đúng chiều
                val m = Matrix()
                val s = min(1f, 2000f / max(bmp.width, bmp.height))
                if (s < 1f) m.postScale(s, s)
                if (rot != 0) m.postRotate(rot.toFloat())
                if (!m.isIdentity) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                ContextCompat.getMainExecutor(ctx).execute {
                    capturing = false
                    vm.onCaptured(bmp)
                }
            }

            override fun onError(exception: ImageCaptureException) {
                ContextCompat.getMainExecutor(ctx).execute {
                    screenFlash = false
                    capturing = false
                    vm.fail("Chụp lỗi", exception)
                }
            }
        })
    }

    /** Chụp: đếm ngược nếu bật hẹn giờ; camera trước + flash thì chớp màn hình trắng để rọi sáng mặt. */
    fun capture() {
        if (capturing) return
        capturing = true
        scope.launch {
            for (i in timer downTo 1) { countdown = i; kotlinx.coroutines.delay(1000) }
            countdown = 0
            if (flash && !back) { screenFlash = true; kotlinx.coroutines.delay(350) }
            doCapture()
        }
    }

    DisposableEffect(back, spec.id) {
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().setResolutionSelector(selector4x3).build()
            preview.setSurfaceProvider(previewView.surfaceProvider)
            analysis.setAnalyzer(executor) { proxy ->
                val rot = proxy.imageInfo.rotationDegrees
                val bmp = try { proxy.toBitmap() } catch (_: Exception) { proxy.close(); return@setAnalyzer }
                val upW = if (rot % 180 == 0) bmp.width else bmp.height
                val upH = if (rot % 180 == 0) bmp.height else bmp.width
                detector.process(InputImage.fromBitmap(bmp, rot))
                    .addOnSuccessListener { faces ->
                        val st = evaluate(faces, upW, upH, viewW, viewH, !back, spec)
                        tip = st.tip
                        val now = System.currentTimeMillis()
                        if (st.good && !good) goodSince = now
                        good = st.good
                        if (auto && good && !capturing && now - goodSince > 1500) capture()
                    }
                    .addOnCompleteListener { proxy.close() }
            }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(
                    owner,
                    if (back) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA,
                    preview, imageCapture, analysis
                )
            } catch (e: Exception) {
                vm.fail("Không khởi động được camera (hãy chọn ảnh từ Album)", e)
            }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose {
            analysis.clearAnalyzer()
            runCatching { future.get().unbindAll() }
        }
    }
    DisposableEffect(Unit) { onDispose { executor.shutdown(); detector.close() } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize().onSizeChanged { viewW = it.width.toFloat(); viewH = it.height.toFloat() }
        )
        if (showGuide) GuideOverlay(spec, good)
        if (grid) Canvas(Modifier.fillMaxSize()) {
            val c = Color(0x66FFFFFF)
            for (i in 1..2) {
                drawLine(c, Offset(size.width * i / 3, 0f), Offset(size.width * i / 3, size.height), 1.5f)
                drawLine(c, Offset(0f, size.height * i / 3), Offset(size.width, size.height * i / 3), 1.5f)
            }
        }
        if (countdown > 0) Text(
            "$countdown", color = Color.White, fontWeight = FontWeight.Black,
            style = MaterialTheme.typography.displayLarge, modifier = Modifier.align(Alignment.Center)
        )
        if (screenFlash) Box(Modifier.fillMaxSize().background(Color.White))
        Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flashAnim.value)))

        // Thanh trên
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.go(Screen.Home) }) { Icon(Icons.Default.Close, "Đóng", tint = Color.White) }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0x66000000))
                    .clickable { vm.openSizes(Screen.Camera) }.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Đã chọn: ${spec.name}", color = Color.White, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Default.ArrowDropDown, null, tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { showHelp = true }) { Icon(Icons.AutoMirrored.Filled.HelpOutline, "Hướng dẫn", tint = Color.White) }
        }
        // Hàng công cụ phụ: hẹn giờ, lưới, khung hướng dẫn
        Row(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 60.dp)
                .clip(RoundedCornerShape(20.dp)).background(Color(0x55000000)).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { timer = when (timer) { 0 -> 3; 3 -> 5; 5 -> 10; else -> 0 } }) {
                Text(if (timer == 0) "⏱ Tắt" else "⏱ ${timer}s", color = if (timer > 0) Teal else Color.White)
            }
            TextButton(onClick = { grid = !grid }) { Text("▦ Lưới", color = if (grid) Teal else Color.White) }
            TextButton(onClick = { showGuide = !showGuide }) { Text("◯ Khung", color = if (showGuide) Teal else Color.White) }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                tip, color = Color.White, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(20.dp))
                    .background(if (good) Teal.copy(alpha = 0.9f) else Color(0x99000000))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RoundIcon(Icons.Default.PhotoLibrary, "Album") { gallery() }
                    RoundIcon(if (auto) Icons.Default.Timer else Icons.Default.TimerOff, if (auto) "Tự chụp: bật" else "Tự chụp") {
                        auto = !auto; vm.prefs.autoCapture = auto
                        vm.toast = if (auto) "Tự chụp khi tư thế chuẩn trong 1,5 giây" else "Đã tắt tự chụp"
                    }
                }
                Box(
                    Modifier.size(78.dp).sakuga(FxKind.Shutter).border(4.dp, Color.White, CircleShape).padding(7.dp)
                        .clip(CircleShape).background(if (good) Teal else Color.White)
                        .clickable { capture() }
                )
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RoundIcon(if (flash) Icons.Default.FlashOn else Icons.Default.FlashOff, "Đèn") {
                        flash = !flash
                        if (!back && flash) vm.toast = "Camera trước: màn hình sẽ chớp trắng để rọi sáng khi chụp"
                    }
                    RoundIcon(Icons.Default.Cameraswitch, "Đổi camera") { back = !back; vm.prefs.backCamera = back }
                }
            }
        }
    }

    if (showHelp) AlertDialog(
        onDismissRequest = { showHelp = false; vm.prefs.guideShown = true },
        title = { Text("Hướng dẫn chụp ảnh thẻ") },
        text = {
            Text(
                "1. Ưu tiên camera sau (nhờ người chụp) để ảnh nét nhất\n" +
                    "2. Đứng thẳng, cách tường 20–50 cm, tránh bóng đổ lên tường\n" +
                    "3. Dùng tường một màu, khác màu quần áo\n" +
                    "4. Ánh sáng đều, không để bóng trên mặt\n" +
                    "5. Nhìn thẳng, lộ hai tai, đặt đầu vừa khung nét đứt\n\n" +
                    "App tự cắt đúng cỡ và đổi nền sau khi chụp."
            )
        },
        confirmButton = { TextButton(onClick = { showHelp = false; vm.prefs.guideShown = true }) { Text("Đã hiểu") } }
    )
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
        Box(
            Modifier.size(46.dp).sakuga().clip(CircleShape).background(Color(0x55FFFFFF)).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = Color.White) }
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun GuideOverlay(spec: PhotoSpec, good: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val fr = frameRect(size.width, size.height, spec)
        val dim = Color(0x99000000)
        drawRect(dim, Offset.Zero, CSize(size.width, fr.top))
        drawRect(dim, Offset(0f, fr.bottom), CSize(size.width, size.height - fr.bottom))
        drawRect(dim, Offset(0f, fr.top), CSize(fr.left, fr.height))
        drawRect(dim, Offset(fr.right, fr.top), CSize(size.width - fr.right, fr.height))
        val line = if (good) Teal else Color.White
        drawRect(line, fr.topLeft, fr.size, style = Stroke(3f))

        val headH = spec.headRatio * fr.height
        val headW = headH * 0.72f
        val top = fr.top + spec.topRatio * fr.height
        val cx = fr.center.x
        val dash = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))
        drawOval(line, Offset(cx - headW / 2, top), CSize(headW, headH), style = Stroke(4f, pathEffect = dash))
        val ovalBottom = top + headH
        val shoulderY = ovalBottom + (fr.bottom - ovalBottom) * 0.45f
        val p = Path().apply {
            moveTo(fr.left + fr.width * 0.02f, fr.bottom)
            cubicTo(fr.left + fr.width * 0.06f, shoulderY, cx - headW * 0.6f, shoulderY, cx - headW * 0.3f, ovalBottom - headH * 0.03f)
            moveTo(fr.right - fr.width * 0.02f, fr.bottom)
            cubicTo(fr.right - fr.width * 0.06f, shoulderY, cx + headW * 0.6f, shoulderY, cx + headW * 0.3f, ovalBottom - headH * 0.03f)
        }
        drawPath(p, line, style = Stroke(4f, pathEffect = dash))
    }
}

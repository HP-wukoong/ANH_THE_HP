@file:OptIn(ExperimentalMaterial3Api::class)

package vn.hp.anhthe.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.Screen
import vn.hp.anhthe.engine.Specs
import java.io.File

@Composable
fun App(vm: MainVm) {
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm.toast) {
        vm.toast?.let { snack.showSnackbar(it); vm.toast = null }
    }
    Box(Modifier.fillMaxSize()) {
        when (vm.screen) {
            Screen.Home -> HomeScreen(vm)
            Screen.Sizes -> SizesScreen(vm)
            Screen.Editor -> EditorScreen(vm)
            Screen.Print -> PrintScreen(vm)
            Screen.Settings -> SettingsScreen(vm)
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp))
        vm.busy?.let { msg ->
            Box(
                Modifier.fillMaxSize().background(Color(0x88000000)).clickable(enabled = true, onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp) {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                        Spacer(Modifier.width(16.dp))
                        Text(msg, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun rememberImagePickers(onPicked: (Uri) -> Unit): Pair<() -> Unit, () -> Unit> {
    val ctx = LocalContext.current
    val camUri = remember {
        val f = File(ctx.cacheDir, "camera").apply { mkdirs() }.let { File(it, "chup.jpg") }
        FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) onPicked(camUri)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onPicked)
    }
    return Pair(
        { camera.launch(camUri) },
        { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
    )
}

@Composable
fun HomeScreen(vm: MainVm) {
    val (takePhoto, pickPhoto) = rememberImagePickers { vm.loadImage(it) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ảnh Thẻ HP", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { vm.go(Screen.Settings) }) { Icon(Icons.Default.Settings, "Cài đặt") }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                Modifier.fillMaxWidth().clickable { vm.openSizes(Screen.Home) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Cỡ ảnh đang chọn", style = MaterialTheme.typography.labelMedium)
                        Text(vm.spec.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(vm.spec.label, style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.Default.ChevronRight, null)
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Specs.builtIn.take(5).forEach { s ->
                    FilterChip(
                        selected = vm.spec.id == s.id,
                        onClick = { vm.pickSpec(s) },
                        label = { Text(s.name.removePrefix("Ảnh thẻ ").removePrefix("Ảnh ")) }
                    )
                }
            }
            BigAction(Icons.Default.PhotoCamera, "Chụp ảnh", "Mở camera, chụp thẳng mặt, đủ sáng", takePhoto)
            BigAction(Icons.Default.PhotoLibrary, "Chọn ảnh có sẵn", "Lấy ảnh trong máy để làm ảnh thẻ", pickPhoto)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Mẹo để ảnh đẹp", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "• Đứng trước nền trơn, cách tường 0,5–1 m\n" +
                            "• Ánh sáng đều hai bên mặt, không bị bóng\n" +
                            "• Chụp ngang tầm mắt, lấy cả vai\n" +
                            "• Nhìn thẳng, không nghiêng đầu",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun BigAction(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primary) {
                Icon(icon, null, Modifier.padding(12.dp).size(30.dp), tint = Color.White)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}

@Composable
fun BackTo(vm: MainVm, s: Screen) = BackHandler { vm.go(s) }

package vn.hp.anhthe.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.Screen

@Composable
fun App(vm: MainVm) {
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.onStart() }
    LaunchedEffect(vm.toast) {
        vm.toast?.let { snack.showSnackbar(it); vm.toast = null }
    }
    Box(Modifier.fillMaxSize()) {
        AppBackground()
        when (vm.screen) {
            Screen.Home -> HomeScreen(vm)
            Screen.Works -> WorksScreen(vm)
            Screen.Camera -> CameraScreen(vm)
            Screen.Sizes -> SizesScreen(vm)
            Screen.Position -> PositionScreen(vm)
            Screen.Editor -> EditorScreen(vm)
            Screen.Saved -> SavedScreen(vm)
            Screen.Print -> PrintScreen(vm)
            Screen.Settings -> SettingsScreen(vm)
            Screen.WorkView -> WorkViewScreen(vm)
        }
        FxOverlay()
        UpdateDialog(vm)
        CrashDialog(vm)
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 90.dp))
        vm.busy?.let { msg ->
            Box(
                Modifier.fillMaxSize().background(Color(0x88000000)).clickable(enabled = true, onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp) {
                    Column(Modifier.padding(20.dp).width(260.dp)) {
                        Text(msg, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        SakugaProgress(-1f)
                    }
                }
            }
        }
    }
}

/** Chọn ảnh từ Album. */
@Composable
fun rememberGalleryPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onPicked)
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

/** Thanh điều hướng nổi dạng viên kính, nút chụp tròn lớn ở giữa (giao diện 2026). */
@Composable
fun BottomNav(vm: MainVm) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp).height(66.dp).glass(RoundedCornerShape(33.dp), alpha = 0.72f, elevation = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(Icons.Default.Home, "Trang chủ", vm.screen == Screen.Home, Modifier.weight(1f)) { vm.go(Screen.Home) }
            NavItem(Icons.Default.Folder, "Công việc", vm.screen == Screen.Works, Modifier.weight(1f)) { vm.go(Screen.Works) }
            Spacer(Modifier.weight(1f))
            NavItem(Icons.Default.PhotoSizeSelectLarge, "Cỡ ảnh", false, Modifier.weight(1f)) { vm.openSizes(vm.screen) }
            NavItem(Icons.Default.Settings, "Cài đặt", false, Modifier.weight(1f)) { vm.go(Screen.Settings) }
        }
        Box(
            Modifier.align(Alignment.TopCenter).size(68.dp)
                .sakuga(FxKind.Impact, "CHỤP!")
                .shadow(14.dp, CircleShape, spotColor = Teal)
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF3DDC97), Teal, Color(0xFF138A73))), CircleShape)
                .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                .clickable { vm.go(Screen.Camera) },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.PhotoCamera, "Chụp ảnh thẻ", Modifier.size(32.dp), tint = Color.White) }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = if (selected) Teal else Color(0xFF9AA0A6)
    Column(modifier.sakuga().clickable(onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label, tint = c)
        Text(label, style = MaterialTheme.typography.labelSmall, color = c)
    }
}

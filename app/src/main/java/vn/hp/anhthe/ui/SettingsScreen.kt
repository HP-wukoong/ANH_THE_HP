@file:OptIn(ExperimentalMaterial3Api::class)

package vn.hp.anhthe.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import vn.hp.anhthe.BuildConfigInfo
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.Screen
import vn.hp.anhthe.engine.Prefs

@Composable
fun SettingsScreen(vm: MainVm) {
    BackTo(vm, Screen.Home)
    var key by remember { mutableStateOf(vm.prefs.apiKey) }
    var model by remember { mutableStateOf(vm.prefs.model) }
    var dpi by remember { mutableIntStateOf(vm.prefs.dpi) }
    var showKey by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cài đặt") },
                navigationIcon = {
                    IconButton(onClick = {
                        vm.prefs.apiKey = key; vm.prefs.model = model; vm.go(Screen.Home)
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card {
                Column(Modifier.padding(16.dp)) {
                    SectionTitle("Độ phân giải ảnh lưu")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(300, 600).forEach { d ->
                            FilterChip(selected = dpi == d, onClick = { dpi = d; vm.prefs.dpi = d }, label = { Text("$d DPI") })
                        }
                    }
                    Text(
                        "600 DPI cho ảnh nét nhất khi in; 300 DPI cho file nhẹ hơn.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Card {
                Column(Modifier.padding(16.dp)) {
                    SectionTitle("Máy ảnh")
                    var auto by remember { mutableStateOf(vm.prefs.autoCapture) }
                    var backCam by remember { mutableStateOf(vm.prefs.backCamera) }
                    SwitchRow("Tự chụp khi tư thế chuẩn", auto, "Giữ yên 1,5 giây trong khung là tự chụp") { auto = it; vm.prefs.autoCapture = it }
                    SwitchRow("Mặc định dùng camera sau", backCam, "Nét hơn khi có người chụp giúp") { backCam = it; vm.prefs.backCamera = it }
                    TextButton(onClick = { vm.prefs.guideShown = false; vm.toast = "Hướng dẫn chụp sẽ hiện lại ở lần mở camera tới" }) {
                        Text("Xem lại hướng dẫn chụp")
                    }
                }
            }
            Card {
                Column(Modifier.padding(16.dp)) {
                    SectionTitle("AI (tuỳ chọn) – Google Gemini")
                    Text(
                        "Nhập API key để bật tab AI: làm nét/phục hồi ảnh, mặc vest, áo sơ mi, áo dài… " +
                            "Khi dùng AI, ảnh được gửi lên máy chủ Google. Không có key thì app vẫn chạy offline đầy đủ.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        key, { key = it; vm.prefs.apiKey = it },
                        label = { Text("Gemini API key") }, singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Ẩn" else "Hiện") } },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    OutlinedTextField(
                        model, { model = it; vm.prefs.model = it },
                        label = { Text("Model") }, singleLine = true,
                        supportingText = { Text("Mặc định: ${Prefs.DEFAULT_MODEL}") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    TextButton(onClick = { uri.openUri("https://aistudio.google.com/apikey") }) {
                        Text("Lấy API key miễn phí tại aistudio.google.com")
                    }
                }
            }
            Text(
                "Ảnh Thẻ HP ${BuildConfigInfo.version(vm)} · Ảnh lưu ở Ảnh/AnhTheHP, PDF ở Tải về/AnhTheHP",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

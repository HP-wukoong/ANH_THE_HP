@file:OptIn(ExperimentalMaterial3Api::class)

package vn.hp.anhthe.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.Screen
import vn.hp.anhthe.engine.PAPERS
import java.util.Locale

@Composable
fun PrintScreen(vm: MainVm) {
    androidx.activity.compose.BackHandler { vm.go(vm.printFrom) }
    val o = vm.sheet
    Scaffold(
        topBar = {
            TopAppBar(
                colors = GlassBarColors,
                title = { Text("Xếp ảnh lên giấy in") },
                navigationIcon = {
                    IconButton(onClick = { vm.go(vm.printFrom) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(
                Modifier.fillMaxWidth().background(Color(0xFFDDE4EC)).padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                vm.sheetPreview?.let {
                    Image(
                        it.asImageBitmap(), "Tờ in",
                        Modifier.heightIn(max = 380.dp).shadow(6.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            }
            Column(Modifier.padding(16.dp)) {
                Text(vm.printSpecLabel, style = MaterialTheme.typography.titleSmall)
                Text(vm.sheetInfo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                SectionTitle("Khổ giấy")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PAPERS.forEach { p ->
                        FilterChip(selected = o.paper == p, onClick = { vm.updateSheet { it.copy(paper = p) } }, label = { Text(p.name) })
                    }
                }
                Stepper(
                    "Số ảnh", if (o.copies <= 0) "Kín tờ" else "${o.copies}",
                    onMinus = { vm.updateSheet { it.copy(copies = (it.copies - 1).coerceAtLeast(0)) } },
                    onPlus = { vm.updateSheet { it.copy(copies = (it.copies + 1).coerceAtMost(99)) } }
                )
                Stepper(
                    "Khoảng cách", mm(o.gapMm),
                    onMinus = { vm.updateSheet { it.copy(gapMm = (it.gapMm - 0.1f).coerceAtLeast(0f)) } },
                    onPlus = { vm.updateSheet { it.copy(gapMm = (it.gapMm + 0.1f).coerceAtMost(15f)) } }
                )
                Stepper(
                    "Lề giấy", mm(o.marginMm),
                    onMinus = { vm.updateSheet { it.copy(marginMm = (it.marginMm - 1f).coerceAtLeast(0f)) } },
                    onPlus = { vm.updateSheet { it.copy(marginMm = (it.marginMm + 1f).coerceAtMost(20f)) } }
                )
                SwitchRow("Đường cắt", o.cutLines, "Viền xám mảnh quanh mỗi ảnh để dễ cắt") { v -> vm.updateSheet { it.copy(cutLines = v) } }
                SwitchRow("Dòng phân cách", o.dividers, "Kẻ đường mảnh xuyên tờ để cắt bằng thước") { v -> vm.updateSheet { it.copy(dividers = v) } }
                SwitchRow("Xoay ngang ảnh", o.rotate, "Thử bật nếu xếp được nhiều ảnh hơn") { v -> vm.updateSheet { it.copy(rotate = v) } }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { vm.printSheet() }, modifier = Modifier.fillMaxWidth().sakuga(FxKind.Impact, "IN!")) {
                    Icon(Icons.Default.Print, null)
                    Spacer(Modifier.width(8.dp))
                    Text("In ngay")
                }
                Text("Mẹo: nhấn và giữ − hoặc + để chỉnh nhanh.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Trong hộp thoại in: chọn đúng khổ giấy và tắt \"Vừa trang\"/\"Fit to page\" để in đúng kích thước thật.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.saveSheet(pdf = true) }, modifier = Modifier.weight(1f)) { Text("Lưu PDF") }
                    OutlinedButton(onClick = { vm.saveSheet(pdf = false) }, modifier = Modifier.weight(1f)) { Text("Lưu JPG 300 DPI") }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun mm(v: Float) = String.format(Locale.US, "%.1f mm", v)

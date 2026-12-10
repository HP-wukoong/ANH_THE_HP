@file:OptIn(ExperimentalMaterial3Api::class)

package vn.hp.anhthe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.Screen
import vn.hp.anhthe.engine.PhotoSpec
import vn.hp.anhthe.engine.Specs
import kotlin.math.roundToInt

private const val HISTORY = "Lịch sử"

@Composable
fun SizesScreen(vm: MainVm) {
    androidx.activity.compose.BackHandler { vm.go(vm.sizesFrom) }
    var query by remember { mutableStateOf(vm.sizesQuery) }
    val tabs = listOf(HISTORY) + Specs.groups
    var tab by remember { mutableIntStateOf(if (vm.recentSpecs.isEmpty()) 1 else 0) }
    var showCustom by remember { mutableStateOf(vm.openCustom) }
    var detail by remember { mutableStateOf<PhotoSpec?>(null) }
    var country by remember { mutableStateOf<String?>(null) }
    var pickCountry by remember { mutableStateOf(false) }
    val all = Specs.all(vm.customSpecs).filter { country == null || it.country == country }
    val list = when {
        country != null && query.isBlank() -> all
        query.isNotBlank() -> all.filter {
            it.name.contains(query, true) || it.label.contains(query, true) || it.shortLabel.contains(query, true) ||
                it.group.contains(query, true)
        }
        tabs[tab] == HISTORY -> vm.recentSpecs.mapNotNull { id -> all.firstOrNull { it.id == id } }
        else -> all.filter { it.group == tabs[tab] }
    }
    val pickFromSpec = rememberGalleryPicker { vm.loadImage(it) }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = GlassBarColors,
                title = { Text("Định dạng") },
                navigationIcon = {
                    IconButton(onClick = { vm.go(vm.sizesFrom) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCustom = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Tuỳ chỉnh") }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text("Tên / Kích thước: 3x4, visa, Nhật…") },
                singleLine = true, shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            )
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = country != null, onClick = { pickCountry = true },
                    label = { Text("Quốc gia: " + (country?.let { Specs.countries[it] ?: it } ?: "Tất cả")) }
                )
                if (country != null) TextButton(onClick = { country = null }) { Text("Bỏ lọc") }
                Spacer(Modifier.weight(1f))
                Text("${all.size} cỡ", color = Color.Gray, style = MaterialTheme.typography.labelMedium)
            }
            if (query.isBlank() && country == null) ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp, containerColor = Color.Transparent) {
                tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
            }
            LazyColumn(Modifier.fillMaxSize()) {
                if (list.isEmpty()) item {
                    Text(
                        if (query.isBlank() && tabs[tab] == HISTORY) "Chưa dùng cỡ nào." else "Không có cỡ phù hợp.",
                        Modifier.padding(24.dp), color = Color.Gray
                    )
                }
                items(list, key = { it.id }) { s -> SpecRow(vm, s) { detail = s } }
                item { Spacer(Modifier.height(96.dp)) }
            }
        }
    }
    if (pickCountry) CountryDialog(onDismiss = { pickCountry = false }) { country = it; pickCountry = false }
    if (showCustom) CustomSpecDialog(vm.prefs.dpi, onDismiss = { showCustom = false; vm.openCustom = false }) { name, w, h, head ->
        showCustom = false
        vm.openCustom = false
        vm.addCustomSpec(name, w, h, head)
    }
    detail?.let { s ->
        ModalBottomSheet(onDismissRequest = { detail = null }, containerColor = Color.White) {
            SpecDetail(
                vm, s,
                onCamera = { detail = null; vm.pickSpec(s, thenCamera = true) },
                onAlbum = { detail = null; vm.pickSpec(s, stay = true); pickFromSpec() },
                onUse = { detail = null; vm.pickSpec(s) }
            )
        }
    }
}

@Composable
private fun RatioIcon(s: PhotoSpec) {
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        val r = s.widthMm / s.heightMm
        Box(
            Modifier.height(if (r < 1f) 42.dp else (42 / r).dp).aspectRatio(r)
                .clip(RoundedCornerShape(3.dp)).background(Color(0xFFDCEFF9))
                .border(1.dp, Color(0xFF8CB4D8), RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Face, null, Modifier.size(20.dp), tint = Color(0xFF6E9BC7)) }
    }
}

@Composable
private fun SpecRow(vm: MainVm, s: PhotoSpec, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).glass(RoundedCornerShape(16.dp), elevation = 2.dp)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RatioIcon(s)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(s.label + (if (s.note.isNotEmpty()) " · ${s.note}" else ""), style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
        if (vm.spec.id == s.id) Icon(Icons.Default.Check, "Đang chọn", tint = Teal)
        if (s.group == Specs.CUSTOM) IconButton(onClick = { vm.deleteCustomSpec(s) }) { Icon(Icons.Default.Delete, "Xoá") }
    }
}

@Composable
private fun SpecDetail(vm: MainVm, s: PhotoSpec, onCamera: () -> Unit, onAlbum: () -> Unit, onUse: () -> Unit) {
    val dpi = vm.prefs.dpi
    val pw = s.outWidth(dpi)
    val ph = if (s.pxH > 0) s.pxH else (s.heightMm / 25.4f * dpi).roundToInt()
    Column(Modifier.fillMaxWidth().padding(20.dp, 0.dp, 20.dp, 28.dp)) {
        Text(s.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Yêu cầu kỹ thuật ảnh", color = Color.Gray)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RatioIcon(s)
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Kích thước: ${s.label}")
                Text(if (s.pxW > 0) "Nộp online: $pw × $ph px" else "Pixel ($dpi DPI): $pw × $ph")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Màu nền chuẩn: ")
                    Box(Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)).background(Color(s.bg)).border(1.dp, Color.Gray, RoundedCornerShape(4.dp)))
                }
                s.country?.let { c -> Text("Quốc gia: ${Specs.countries[c] ?: c}") }
                Text("Đầu chiếm: ${(s.headRatio * 100).roundToInt()}% chiều cao ảnh")
                if (s.note.isNotEmpty()) Text(s.note, color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(18.dp))
        if (vm.sizesFrom == Screen.Home || vm.sizesFrom == Screen.Works) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onAlbum, modifier = Modifier.weight(1f).height(50.dp)) {
                    Icon(Icons.Default.PhotoLibrary, null); Text("  Album")
                }
                Button(onClick = onCamera, modifier = Modifier.weight(1f).height(50.dp)) {
                    Icon(Icons.Default.PhotoCamera, null); Text("  Chụp ảnh")
                }
            }
        } else {
            Button(onClick = onUse, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Dùng cỡ này") }
        }
    }
}

@Composable
private fun CustomSpecDialog(dpi: Int, onDismiss: () -> Unit, onOk: (String, Float, Float, Float) -> Unit) {
    var name by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("mm") }
    var w by remember { mutableStateOf("30") }
    var h by remember { mutableStateOf("40") }
    var head by remember { mutableStateOf(0.6f) }
    val factor = when (unit) { "cm" -> 10f; "inch" -> 25.4f; "px" -> 25.4f / dpi; else -> 1f }
    val wv = w.replace(',', '.').toFloatOrNull()?.times(factor)
    val hv = h.replace(',', '.').toFloatOrNull()?.times(factor)
    val ok = wv != null && hv != null && wv in 10f..300f && hv in 10f..300f
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tuỳ chỉnh ảnh định danh") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Tên (tuỳ chọn)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    listOf("mm", "cm", "inch", "px").forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                    }
                }
                Row {
                    OutlinedTextField(
                        w, { w = it }, label = { Text("Rộng ($unit)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                    )
                    OutlinedTextField(
                        h, { h = it }, label = { Text("Cao ($unit)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).padding(start = 4.dp)
                    )
                }
                if (unit == "px") Text("Quy đổi theo $dpi DPI (đổi trong Cài đặt)", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                LabeledSlider("Đầu chiếm (so với chiều cao ảnh)", head, 0.4f..0.85f) { head = it }
            }
        },
        confirmButton = { TextButton(enabled = ok, onClick = { onOk(name, wv!!, hv!!, head) }) { Text("Dùng cỡ này") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
    )
}

@Composable
private fun CountryDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chọn quốc gia") },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, placeholder = { Text("Tìm nước…") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.height(360.dp)) {
                    val list = Specs.countries.entries.filter { q.isBlank() || it.value.contains(q, true) }.toList()
                    items(list, key = { it.key }) { (code, name) ->
                        Text(
                            name, Modifier.fillMaxWidth().clickable { onPick(code) }.padding(vertical = 12.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

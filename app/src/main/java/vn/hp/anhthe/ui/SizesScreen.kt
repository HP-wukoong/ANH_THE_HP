@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package vn.hp.anhthe.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.engine.PhotoSpec
import vn.hp.anhthe.engine.Specs

@Composable
fun SizesScreen(vm: MainVm) {
    BackTo(vm, vm.sizesFrom)
    var query by remember { mutableStateOf("") }
    var showCustom by remember { mutableStateOf(false) }
    val all = Specs.all(vm.customSpecs).filter {
        query.isBlank() || it.name.contains(query, true) || it.label.contains(query, true) || it.group.contains(query, true)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Chọn cỡ ảnh") },
                navigationIcon = {
                    IconButton(onClick = { vm.go(vm.sizesFrom) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCustom = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Cỡ tuỳ chỉnh") }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text("Tìm: 3x4, visa, Nhật…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyColumn(Modifier.fillMaxSize()) {
                all.groupBy { it.group }.forEach { (group, list) ->
                    stickyHeader {
                        Text(
                            group, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    items(list, key = { it.id }) { s -> SpecRow(vm, s) }
                }
                item { Spacer(Modifier.height(96.dp)) }
            }
        }
    }
    if (showCustom) CustomSpecDialog(onDismiss = { showCustom = false }) { name, w, h, head ->
        showCustom = false
        vm.addCustomSpec(name, w, h, head)
    }
}

@Composable
private fun SpecRow(vm: MainVm, s: PhotoSpec) {
    Row(
        Modifier.fillMaxWidth().clickable { vm.pickSpec(s) }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(s.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                s.label + (if (s.note.isNotEmpty()) " · ${s.note}" else ""),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (vm.spec.id == s.id) Icon(Icons.Default.Check, "Đang chọn", tint = MaterialTheme.colorScheme.primary)
        if (s.group == Specs.CUSTOM) IconButton(onClick = { vm.deleteCustomSpec(s) }) { Icon(Icons.Default.Delete, "Xoá") }
    }
    HorizontalDivider(Modifier.padding(start = 16.dp))
}

@Composable
private fun CustomSpecDialog(onDismiss: () -> Unit, onOk: (String, Float, Float, Float) -> Unit) {
    var name by remember { mutableStateOf("") }
    var w by remember { mutableStateOf("30") }
    var h by remember { mutableStateOf("40") }
    var head by remember { mutableStateOf(0.6f) }
    val wv = w.replace(',', '.').toFloatOrNull()
    val hv = h.replace(',', '.').toFloatOrNull()
    val ok = wv != null && hv != null && wv in 10f..300f && hv in 10f..300f
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cỡ ảnh tuỳ chỉnh") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Tên (tuỳ chọn)") }, singleLine = true)
                Row {
                    OutlinedTextField(
                        w, { w = it }, label = { Text("Rộng (mm)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                    )
                    OutlinedTextField(
                        h, { h = it }, label = { Text("Cao (mm)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).padding(start = 4.dp)
                    )
                }
                LabeledSlider("Đầu chiếm (so với chiều cao ảnh)", head, 0.4f..0.85f) { head = it }
            }
        },
        confirmButton = { TextButton(enabled = ok, onClick = { onOk(name, wv!!, hv!!, head) }) { Text("Dùng cỡ này") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
    )
}

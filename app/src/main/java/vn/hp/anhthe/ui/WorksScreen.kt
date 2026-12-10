@file:OptIn(ExperimentalMaterial3Api::class)

package vn.hp.anhthe.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.BorderOuter
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.Screen
import vn.hp.anhthe.engine.Work
import vn.hp.anhthe.engine.Works

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun WorksScreen(vm: MainVm) {
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()
    BackHandler { if (selecting) selected = emptySet() else vm.go(Screen.Home) }
    Scaffold(
        containerColor = PageBg,
        topBar = {
            TopAppBar(
                title = { Text(if (selecting) "Đã chọn ${selected.size}" else "Công việc của tôi", fontWeight = FontWeight.Bold) },
                actions = {
                    if (selecting) {
                        TextButton(onClick = { selected = if (selected.size == vm.works.size) emptySet() else vm.works.map { it.id }.toSet() }) {
                            Text(if (selected.size == vm.works.size) "Bỏ chọn" else "Chọn hết")
                        }
                        IconButton(onClick = { confirm = true }) { Icon(Icons.Default.Delete, "Xoá") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PageBg)
            )
        },
        bottomBar = { BottomNav(vm) }
    ) { pad ->
        if (vm.works.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Chưa có ảnh thẻ nào", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { vm.go(Screen.Camera) }) { Text("Tạo ảnh thẻ ngay") }
                }
            }
            return@Scaffold
        }
        LazyVerticalGrid(
            GridCells.Fixed(3), Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(vm.works, key = { it.id }) { w ->
                val isSel = w.id in selected
                Column(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(if (isSel) Color(0xFFD5F2EB) else Color.White)
                        .sakuga()
                        .combinedClickable(
                            onClick = {
                                if (selecting) selected = if (isSel) selected - w.id else selected + w.id
                                else { vm.viewing = w; vm.go(Screen.WorkView) }
                            },
                            onLongClick = { selected = selected + w.id }
                        ).padding(6.dp)
                ) {
                    Box {
                        WorkThumb(w, Modifier.fillMaxWidth().aspectRatio(0.8f).clip(RoundedCornerShape(6.dp)))
                        if (selecting) Icon(
                            Icons.Default.CheckCircle, null,
                            tint = if (isSel) Teal else Color(0x66000000),
                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                        )
                    }
                    Text(w.spec.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(fmtTime(w.time), style = MaterialTheme.typography.labelSmall, color = Color.Gray, maxLines = 1)
                }
            }
        }
    }
    WorksDeleteHost(vm, selected, confirm, onDone = { confirm = false; selected = emptySet() }, onCancel = { confirm = false })
}

@Composable
private fun WorksDeleteHost(vm: MainVm, ids: Set<String>, show: Boolean, onDone: () -> Unit, onCancel: () -> Unit) {
    if (show) DeleteManyDialog(ids.size, onCancel) {
        vm.works.filter { it.id in ids }.forEach { vm.deleteWork(it) }
        onDone()
    }
}

@Composable
private fun DeleteManyDialog(n: Int, onDismiss: () -> Unit, onOk: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Xoá tệp") },
    text = { Text("Xoá $n ảnh đã chọn khỏi Công việc của tôi? Bản trong thư viện Ảnh vẫn giữ nguyên.") },
    confirmButton = { TextButton(onClick = onOk, modifier = Modifier.sakuga(FxKind.Slash)) { Text("Xoá") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
)

@Composable
private fun BigImage(w: Work, modifier: Modifier) {
    val bmp by produceState<Bitmap?>(null, w.id) { value = withContext(Dispatchers.IO) { Works.load(w) } }
    Box(modifier, contentAlignment = Alignment.Center) {
        bmp?.let {
            Image(
                it.asImageBitmap(), "Ảnh thẻ",
                Modifier.heightIn(max = 380.dp).aspectRatio(it.width.toFloat() / it.height).shadow(8.dp),
                contentScale = ContentScale.Fit
            )
        }
    }
}

@Composable
private fun InfoRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(k, Modifier.weight(1f), color = Color.Gray)
        Text(v, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun WorkInfo(w: Work) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White).padding(14.dp)) {
        InfoRow("Định dạng", w.spec.name)
        InfoRow("Kích thước", w.spec.label)
        InfoRow("Kích thước pixel", "${w.widthPx} × ${w.heightPx} px")
        InfoRow("Độ phân giải", "${w.dpi} DPI")
        InfoRow("Thời gian lưu", fmtTime(w.time))
        if (w.galleryPath.isNotEmpty()) InfoRow("Đường dẫn", w.galleryPath.substringBeforeLast('/'))
    }
}

/** "Lưu hoàn thành" – sau khi bấm Lưu trong trình sửa. */
@Composable
fun SavedScreen(vm: MainVm) {
    val ctx = LocalContext.current
    val w = vm.lastSaved ?: run { vm.go(Screen.Home); return }
    val back = { if (vm.posMode == vn.hp.anhthe.PosMode.Trim) vm.backToPosition() else vm.go(Screen.Editor) }
    BackHandler { back() }
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val dens = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.LaunchedEffect(w.id) {
        with(dens) { Fx.spawn(FxKind.Success, androidx.compose.ui.geometry.Offset(cfg.screenWidthDp.dp.toPx() / 2, 220.dp.toPx())) }
    }
    Scaffold(
        containerColor = PageBg,
        topBar = {
            TopAppBar(
                title = { Text("Lưu hoàn thành") },
                navigationIcon = { IconButton(onClick = { back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Chỉnh tiếp") } },
                actions = { TextButton(onClick = { vm.go(Screen.Home) }) { Text("Trang chủ") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PageBg)
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, null, tint = Teal, modifier = Modifier.size(22.dp))
                Text("  Đã lưu vào Ảnh/AnhTheHP", color = TealDark, fontWeight = FontWeight.SemiBold)
            }
            BigImage(w, Modifier.fillMaxWidth())
            if (vm.posMode != vn.hp.anhthe.PosMode.Trim) Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                QuickEdit(androidx.compose.material.icons.Icons.Default.FormatColorFill, "Đổi nền") { vm.tool = vn.hp.anhthe.Tool.Background; vm.go(Screen.Editor) }
                QuickEdit(androidx.compose.material.icons.Icons.Default.BorderOuter, "Khung") { vm.tool = vn.hp.anhthe.Tool.Border; vm.go(Screen.Editor) }
                QuickEdit(androidx.compose.material.icons.Icons.Default.TextFields, "Thêm văn bản") { vm.tool = vn.hp.anhthe.Tool.Text; vm.go(Screen.Editor) }
                QuickEdit(androidx.compose.material.icons.Icons.Default.Checkroom, "Thay đồ") { vm.tool = vn.hp.anhthe.Tool.Clothes; vm.go(Screen.Editor) }
            }
            WorkInfo(w)
            Button(onClick = { vm.openPrintWork(w, Screen.Saved) }, modifier = Modifier.fillMaxWidth().height(52.dp).sakuga(FxKind.Impact, "IN!")) {
                Icon(Icons.Default.Print, null); Text("  In ảnh")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { shareWork(ctx, w) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Share, null); Text("  Chia sẻ")
                }
                OutlinedButton(onClick = { vm.go(Screen.Camera) }, modifier = Modifier.weight(1f)) { Text("Chụp ảnh mới") }
            }
            Text("Xem lại ở Trang chủ → Công việc của tôi", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
    }
}

@Composable
fun WorkViewScreen(vm: MainVm) {
    val ctx = LocalContext.current
    val w = vm.viewing ?: run { vm.go(Screen.Works); return }
    var confirmDelete by remember { mutableStateOf(false) }
    BackHandler { vm.go(Screen.Works) }
    Scaffold(
        containerColor = PageBg,
        topBar = {
            TopAppBar(
                title = { Text(w.spec.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { vm.go(Screen.Works) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") } },
                actions = { IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Xoá") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PageBg)
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BigImage(w, Modifier.fillMaxWidth())
            WorkInfo(w)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GreyButton("Chia sẻ", Modifier.weight(1f)) { shareWork(ctx, w) }
                GreyButton("In", Modifier.weight(1f)) { vm.openPrintWork(w, Screen.WorkView) }
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Xoá tệp") },
        text = { Text("Xoá ảnh này khỏi Công việc của tôi? Bản đã lưu trong thư viện Ảnh vẫn giữ nguyên.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteWork(w) }, modifier = Modifier.sakuga(FxKind.Slash)) { Text("Xoá") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Huỷ") } }
    )
}

@Suppress("unused")
private val dotShape = CircleShape

@Composable
private fun QuickEdit(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.sakuga().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = Teal)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

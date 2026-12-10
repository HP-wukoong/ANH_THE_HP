package vn.hp.anhthe.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import vn.hp.anhthe.Tool
import vn.hp.anhthe.engine.PhotoSpec
import vn.hp.anhthe.engine.Specs
import vn.hp.anhthe.engine.Work
import vn.hp.anhthe.engine.Works
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(vm: MainVm) {
    val ctx = LocalContext.current
    val pickForBg = rememberGalleryPicker { vm.loadImage(it, Tool.Background) }
    val pickForClothes = rememberGalleryPicker { vm.loadImage(it, Tool.Clothes) }
    val pickForBeauty = rememberGalleryPicker { vm.loadImage(it, Tool.Beauty) }
    val pickForAi = rememberGalleryPicker { vm.loadImage(it, Tool.Ai) }
    val pickForPrint = rememberGalleryPicker { vm.openPrintImage(it) }
    val pickPlain = rememberGalleryPicker { vm.loadImage(it, null) }
    val pickTrim = rememberGalleryPicker { vm.loadImage(it, null, vn.hp.anhthe.PosMode.Trim) }
    val pickForText = rememberGalleryPicker { vm.loadImage(it, Tool.Text) }

    Scaffold(containerColor = Color.Transparent, bottomBar = { BottomNav(vm) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            item {
                Row(
                    Modifier.statusBarsPadding().padding(16.dp, 12.dp, 16.dp, 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.weight(1f).height(50.dp).glass(RoundedCornerShape(25.dp), elevation = 4.dp)
                            .clickable { vm.openSizes(Screen.Home) }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, null, tint = Color.Gray)
                        Spacer(Modifier.width(10.dp))
                        Text("Tên / Kích thước (3x4, visa…)", color = Color.Gray)
                    }
                }
            }
            // Nút lớn "ẢNH MỚI" + Hộp công cụ (giống app gốc)
            item {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp, 8.dp).height(96.dp).sakuga(FxKind.Impact, "BẮT ĐẦU!")
                        .shadow(14.dp, RoundedCornerShape(26.dp), spotColor = Teal)
                        .clip(RoundedCornerShape(26.dp))
                        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Teal, Color(0xFF3DDC97))))
                        .clickable { vm.go(Screen.Camera) }.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("ẢNH MỚI", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                        Text("Tạo ảnh định danh · ${vm.spec.name}", color = Color.White.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Default.PhotoCamera, null, Modifier.size(40.dp), tint = Color.White)
                }
            }
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp, 6.dp).glass()) {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Text("Hộp công cụ", fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
                        Row(Modifier.fillMaxWidth()) {
                            ToolCircle(Icons.Default.Crop, "Cắt", Teal, Modifier.weight(1f)) { pickTrim() }
                            ToolCircle(Icons.Default.Face, "Làm đẹp", Color(0xFFEC407A), Modifier.weight(1f)) { pickForBeauty() }
                            ToolCircle(Icons.Default.FormatColorFill, "Đổi nền", Color(0xFFE8613C), Modifier.weight(1f)) { pickForBg() }
                            ToolCircle(Icons.Default.AutoFixHigh, "Cải thiện", Color(0xFFF4A300), Modifier.weight(1f)) { pickForAi() }
                        }
                        Row(Modifier.fillMaxWidth()) {
                            ToolCircle(Icons.Default.Straighten, "Tùy chỉnh", Color(0xFF5C6BC0), Modifier.weight(1f)) { vm.openSizes(Screen.Home, custom = true) }
                            ToolCircle(Icons.Default.AutoAwesome, "Xưởng AI", Color(0xFF8E24AA), Modifier.weight(1f)) { pickForAi() }
                            ToolCircle(Icons.Default.TextFields, "Chú thích", Color(0xFF3D7BF7), Modifier.weight(1f)) { pickForText() }
                            ToolCircle(Icons.Default.Checkroom, "Thay đồ", Color(0xFF7E57C2), Modifier.weight(1f)) { pickForClothes() }
                        }
                        Row(Modifier.fillMaxWidth()) {
                            ToolCircle(Icons.Default.PhotoLibrary, "Từ Album", Color(0xFF26A69A), Modifier.weight(1f)) { pickPlain() }
                            ToolCircle(Icons.Default.Print, "In ảnh", Color(0xFF607D8B), Modifier.weight(1f)) { pickForPrint() }
                            Spacer(Modifier.weight(2f))
                        }
                    }
                }
            }
            // Định dạng thông thường
            item {
                Row(Modifier.padding(16.dp, 12.dp, 8.dp, 0.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Định dạng thông thường", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { vm.openSizes(Screen.Home) }) { Text("Tất cả") }
                }
                val common = (vm.recentSpecs.mapNotNull { Specs.find(it, vm.customSpecs) } + Specs.home)
                    .distinctBy { it.id }.take(16)
                LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(common, key = { it.id }) { s -> SpecCard(s, s.id == vm.spec.id) { vm.pickSpec(s, thenCamera = true) } }
                }
            }
            // Gần đây
            item {
                Row(Modifier.padding(16.dp, 18.dp, 8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Công việc của tôi", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { vm.go(Screen.Works) }) {
                        Text("Xem tất cả", color = Color.Gray)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.Gray)
                    }
                }
            }
            if (vm.works.isEmpty()) item {
                Text(
                    "Chưa có ảnh thẻ nào. Bấm nút máy ảnh bên dưới để tạo ngay.",
                    Modifier.padding(16.dp), color = Color.Gray
                )
            }
            items(vm.works.take(6), key = { it.id }) { w ->
                WorkRow(w, expanded = w == vm.works.first(),
                    onShare = { shareWork(ctx, w) },
                    onPrint = { vm.openPrintWork(w, Screen.Home) },
                    onOpen = { vm.viewing = w; vm.go(Screen.WorkView) })
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }
}

@Composable
fun SpecCard(s: PhotoSpec, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = 0.7f),
        modifier = Modifier.width(112.dp).clip(RoundedCornerShape(18.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) Teal else Color(0xFFE6E8EB), RoundedCornerShape(14.dp))
            .sakuga(FxKind.Impact)
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(56.dp), contentAlignment = Alignment.Center) {
                val r = s.widthMm / s.heightMm
                Box(
                    Modifier.height(if (r < 1f) 52.dp else (52 / r).dp).aspectRatio(r)
                        .clip(RoundedCornerShape(4.dp)).background(Color(0xFFDCEFF9))
                        .border(1.dp, Color(0xFF8CB4D8), RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Face, null, tint = Color(0xFF6E9BC7)) }
            }
            Text(s.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.label, style = MaterialTheme.typography.labelSmall, color = Color.Gray, maxLines = 1)
        }
    }
}

private val df = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)
fun fmtTime(t: Long): String = df.format(Date(t))

@Composable
fun WorkThumb(w: Work, modifier: Modifier) {
    val bmp by produceState<Bitmap?>(null, w.id) { value = withContext(Dispatchers.IO) { Works.thumb(w) } }
    Box(modifier.background(Color(0xFFEFF1F4)), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    }
}

@Composable
private fun WorkRow(w: Work, expanded: Boolean, onShare: () -> Unit, onPrint: () -> Unit, onOpen: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).glass(RoundedCornerShape(20.dp), elevation = 4.dp).clickable(onClick = onOpen).padding(14.dp, 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WorkThumb(w, Modifier.size(84.dp, 96.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(w.spec.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(fmtTime(w.time), style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                Text("${w.spec.label} · ${w.widthPx}×${w.heightPx} px", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        }
        if (expanded) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GreyButton("Chia sẻ", Modifier.weight(1f), onShare)
                GreyButton("In", Modifier.weight(1f), onPrint)
                GreyButton("Xem", Modifier.weight(1f), onOpen)
            }
        }
    }
}

@Composable
fun GreyButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(46.dp).sakuga(FxKind.Impact).clip(RoundedCornerShape(23.dp)).background(Color(0xFFE6F4F0)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}

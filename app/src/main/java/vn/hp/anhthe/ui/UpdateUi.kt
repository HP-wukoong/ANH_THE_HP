package vn.hp.anhthe.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vn.hp.anhthe.MainVm
import vn.hp.anhthe.engine.UpdateState
import vn.hp.anhthe.engine.Updater
import java.util.Locale

private fun mb(b: Long) = String.format(Locale.US, "%.1f MB", b / 1_048_576f)

@Composable
fun UpdateDialog(vm: MainVm) {
    val st = Updater.state
    fun close() { Updater.state = UpdateState.Idle }
    when (st) {
        is UpdateState.Available -> AlertDialog(
            onDismissRequest = ::close,
            title = { Text("Có bản mới ${st.r.tag}", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    Text("Dung lượng: ${mb(st.r.size)}")
                    if (st.r.notes.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(st.r.notes.take(1500), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { Button(onClick = { vm.startUpdate(st.r) }, modifier = Modifier.sakuga(FxKind.Impact, "LÊN!")) { Text("Cập nhật ngay") } },
            dismissButton = { TextButton(onClick = ::close) { Text("Để sau") } }
        )
        is UpdateState.Downloading -> ProgressDialog(
            "Đang tải ${st.r.tag}",
            if (st.total > 0) st.done.toFloat() / st.total else -1f,
            if (st.total > 0) "${mb(st.done)} / ${mb(st.total)} · ${(st.done * 100 / st.total)}%" else mb(st.done)
        )
        is UpdateState.Installing -> ProgressDialog(
            "Đang cài đặt ${st.r.tag}", st.progress, "Chuẩn bị gói cài · ${(st.progress * 100).toInt()}%"
        )
        UpdateState.WaitingConfirm -> ProgressDialog(
            "Đang cài đặt", -1f, "Bấm \"Cập nhật\" / \"Cài đặt\" trên hộp thoại của hệ thống để hoàn tất. App sẽ tự khởi động lại."
        )
        UpdateState.Checking -> ProgressDialog("Đang kiểm tra bản mới", -1f, "Kết nối GitHub…")
        UpdateState.UpToDate -> AlertDialog(
            onDismissRequest = ::close,
            title = { Text("Đã là bản mới nhất") },
            confirmButton = { TextButton(onClick = ::close) { Text("OK") } }
        )
        is UpdateState.Failed -> AlertDialog(
            onDismissRequest = ::close,
            title = { Text("Cập nhật chưa thành công") },
            text = { Text(st.msg) },
            confirmButton = { TextButton(onClick = { close(); vm.checkUpdate() }) { Text("Thử lại") } },
            dismissButton = { TextButton(onClick = { close(); vm.sendReport("Lỗi cập nhật", st.msg) }) { Text("Gửi báo lỗi") } }
        )
        UpdateState.Idle -> {}
    }
}

@Composable
private fun ProgressDialog(title: String, progress: Float, sub: String) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                SakugaProgress(progress)
                Spacer(Modifier.height(10.dp))
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = Color.DarkGray)
            }
        },
        confirmButton = {}
    )
}

@Composable
fun CrashDialog(vm: MainVm) {
    if (!vm.crashDialog) return
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { vm.crashDialog = false },
        title = { Text("App vừa bị dừng đột ngột") },
        text = {
            Column {
                Text("Gửi nhật ký lỗi lên GitHub để sửa? Ghi thêm fen đang làm gì lúc đó (tuỳ chọn).")
                OutlinedTextField(note, { note = it }, label = { Text("Đang làm gì khi lỗi") })
            }
        },
        confirmButton = { Button(onClick = { vm.crashDialog = false; vm.sendReport("App bị dừng đột ngột", note) }) { Text("Gửi báo lỗi") } },
        dismissButton = { TextButton(onClick = { vm.crashDialog = false }) { Text("Bỏ qua") } }
    )
}

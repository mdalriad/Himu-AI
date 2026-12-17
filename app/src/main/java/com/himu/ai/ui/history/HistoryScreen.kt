@file:OptIn(ExperimentalMaterial3Api::class)

package com.himu.ai.ui.history

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himu.ai.data.ConversationEntity
import com.himu.ai.ui.components.ConfirmDialog
import com.himu.ai.util.Export
import com.himu.ai.viewmodel.HistoryViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun modeLabel(m: String) = when (m) { "code" -> "💻 কোড"; "voice" -> "🎙️ ভয়েস"; else -> "💬 চ্যাট" }

@Composable
fun HistoryScreen(vm: HistoryViewModel, onOpen: (ConversationEntity) -> Unit) {
    val list by vm.conversations.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    val df = remember { SimpleDateFormat("d MMM, hh:mm a", Locale.getDefault()) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val text = pendingExport
        if (uri != null && text != null) scope.launch {
            val ok = Export.writeText(ctx, uri, text)
            Toast.makeText(ctx, if (ok) "✅ এক্সপোর্ট হয়েছে" else "😔 এক্সপোর্ট ব্যর্থ", Toast.LENGTH_SHORT).show()
        }
        pendingExport = null
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🕘 ইতিহাস", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (list.isNotEmpty()) TextButton({ confirmAll = true }) { Text("সব মুছুন") }
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("এখনো কোনো কথোপকথন নেই 💜") }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.id }) { c ->
                    Card(Modifier.fillMaxWidth().clickable { onOpen(c) }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.title, maxLines = 1, style = MaterialTheme.typography.titleSmall)
                                Text("${modeLabel(c.mode)} • ${df.format(Date(c.updatedAt))}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton({
                                scope.launch {
                                    pendingExport = vm.exportText(c.id)
                                    exporter.launch("himu-chat-${c.id}.txt")
                                }
                            }) { Text("📤") }
                            TextButton({ vm.delete(c.id) }) { Text("🗑️") }
                        }
                    }
                }
            }
        }
    }
    if (confirmAll) ConfirmDialog("সব ইতিহাস মুছবে?", "সব কথোপকথন স্থায়ীভাবে মুছে যাবে।", { confirmAll = false; vm.deleteAll() }, { confirmAll = false })
}

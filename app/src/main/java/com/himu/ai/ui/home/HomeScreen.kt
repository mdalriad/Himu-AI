@file:OptIn(ExperimentalMaterial3Api::class)

package com.himu.ai.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himu.ai.data.ConversationEntity
import com.himu.ai.ui.components.YesminAvatar
import com.himu.ai.ui.history.modeLabel
import com.himu.ai.ui.theme.HimuGradient
import com.himu.ai.viewmodel.HistoryViewModel
import com.himu.ai.viewmodel.SettingsViewModel
import java.util.Calendar

private val quick = listOf(
    "▶️ YouTube খোলো" to "YouTube খোলো",
    "🎵 গান চালাও" to "একটা গান চালাও",
    "🧮 Calculator" to "Calculator খোলো",
    "🌐 Chrome" to "Chrome খোলো",
    "🈂️ জাপানি শেখো" to "আমাকে সহজ জাপানি শেখাও — আজকের জন্য ৫টি বাক্য দাও",
    "🕒 সময়/তারিখ" to "এখন কয়টা বাজে আর আজ কী তারিখ?"
)

@Composable
fun HomeScreen(
    hist: HistoryViewModel, settingsVm: SettingsViewModel,
    onQuick: (String) -> Unit, goVoice: () -> Unit, goCode: () -> Unit, goSettings: () -> Unit,
    onOpen: (ConversationEntity) -> Unit
) {
    val convs by hist.conversations.collectAsState()
    val sUi by settingsVm.ui.collectAsState()
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greet = when (hour) { in 5..11 -> "সুপ্রভাত"; in 12..15 -> "শুভ দুপুর"; in 16..18 -> "শুভ বিকেল"; in 19..22 -> "শুভ সন্ধ্যা"; else -> "শুভ রাত্রি" }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(HimuGradient).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                YesminAvatar(84.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("HIMU AI", color = Color.White.copy(alpha = .85f), fontSize = 12.sp, letterSpacing = 3.sp)
                    Text("$greet! 💜", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                    Text("আমি Yesmin। আজ কী করবে?", color = Color.White, fontSize = 14.sp)
                }
            }
        }

        if (!sUi.hasKey) {
            Card(Modifier.fillMaxWidth().clickable { goSettings() }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Text("🔑 শুরু করতে Settings-এ Gemini API key যোগ করো (এখানে চাপো)", Modifier.padding(14.dp), fontSize = 14.sp)
            }
        }

        Text("⚡ দ্রুত কাজ", style = MaterialTheme.typography.titleMedium)
        quick.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (label, cmd) ->
                    Card(Modifier.weight(1f).clickable { onQuick(cmd) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(label, Modifier.padding(16.dp), fontSize = 14.sp)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Card(Modifier.weight(1f).clickable { goVoice() }) { Column(Modifier.padding(16.dp)) { Text("🎙️", fontSize = 26.sp); Text("ভয়েস অ্যাসিস্ট্যান্ট", fontSize = 13.sp) } }
            Card(Modifier.weight(1f).clickable { goCode() }) { Column(Modifier.padding(16.dp)) { Text("💻", fontSize = 26.sp); Text("কোডিং অ্যাসিস্ট্যান্ট", fontSize = 13.sp) } }
        }

        Text("🕘 সাম্প্রতিক কথোপকথন", style = MaterialTheme.typography.titleMedium)
        if (convs.isEmpty()) Text("এখনো কিছু নেই — Yesmin-এর সাথে কথা শুরু করো!", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        convs.take(3).forEach { c ->
            Card(Modifier.fillMaxWidth().clickable { onOpen(c) }) {
                Column(Modifier.padding(12.dp)) {
                    Text(c.title, maxLines = 1, style = MaterialTheme.typography.titleSmall)
                    Text(modeLabel(c.mode), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

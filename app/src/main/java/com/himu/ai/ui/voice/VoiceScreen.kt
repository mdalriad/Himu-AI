@file:OptIn(ExperimentalMaterial3Api::class)

package com.himu.ai.ui.voice

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himu.ai.container
import com.himu.ai.data.AiSettings
import com.himu.ai.ui.components.*
import com.himu.ai.viewmodel.ChatViewModel
import com.himu.ai.voice.speechTag

@Composable
fun VoiceScreen(vm: ChatViewModel) {
    val c = LocalContext.current.container
    val settings by c.settings.flow.collectAsState(AiSettings())
    val ui by vm.ui.collectAsState()
    val msgs by vm.messages.collectAsState()
    val listening by c.speechIn.listening.collectAsState()
    val speaking by c.speechOut.speaking.collectAsState()
    val ttsWarning by c.speechOut.warning.collectAsState()
    var conv by rememberSaveable { mutableStateOf(false) }
    var partial by remember { mutableStateOf("") }
    var voiceError by remember { mutableStateOf<String?>(null) }
    val convNow by rememberUpdatedState(conv)
    val langNow by rememberUpdatedState(settings.language)

    fun listen() {
        voiceError = null; partial = ""
        c.speechOut.stop()
        c.speechIn.start(
            speechTag(langNow),
            onPartial = { partial = it },
            onFinal = { partial = ""; vm.send(it) },
            onError = { voiceError = it; partial = "" }
        )
    }
    val listenNow by rememberUpdatedState(::listen)
    val askMic = rememberMicAction { listen() }

    LaunchedEffect(vm) {
        vm.replies.collect { text ->
            c.speechOut.speak(text) { if (convNow && !c.speechIn.listening.value) listenNow() }
        }
    }

    val status = when {
        listening -> "শুনছি… 🎧"
        ui.loading -> "ভাবছি… 💭"
        speaking -> "বলছি… 🗣️"
        else -> "মাইক চাপো আর কথা বলো"
    }
    val lastReply = msgs.lastOrNull { it.role == "model" }?.text
    val lastUser = msgs.lastOrNull { it.role == "user" }?.text

    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("🎙️ ভয়েস অ্যাসিস্ট্যান্ট", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(20.dp))
        YesminAvatar(140.dp, pulse = listening || speaking)
        Spacer(Modifier.height(12.dp))
        Text(status, style = MaterialTheme.typography.titleMedium)
        if (partial.isNotBlank()) Text("“$partial”", color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
        voiceError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, textAlign = TextAlign.Center) }
        ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, textAlign = TextAlign.Center) }
        ttsWarning?.let { Text(it, color = MaterialTheme.colorScheme.tertiary, fontSize = 12.sp, textAlign = TextAlign.Center) }

        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
            lastUser?.let { Text("তুমি: $it", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.height(6.dp))
            if (!lastReply.isNullOrBlank()) MarkdownText(lastReply)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(conv, { conv = it })
            Spacer(Modifier.width(8.dp))
            Text("কথোপকথন মোড (উত্তরের পর আবার শুনবে)", fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (speaking) SoftCircleButton("🔇", 56.dp) { c.speechOut.stop() }
            if (ui.loading) GradientCircleButton("⏹", 72.dp) { vm.stop() }
            else if (listening) GradientCircleButton("⏹", 72.dp) { c.speechIn.stop() }
            else GradientCircleButton("🎤", 72.dp) { askMic() }
            SoftCircleButton("➕", 56.dp) { vm.newChat(); partial = "" }
        }
        Spacer(Modifier.height(8.dp))
        Text("মাইক চাপলে তবেই শুনি — ব্যাকগ্রাউন্ডে কখনো শুনি না 🔒", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PendingActionDialog(vm)
}

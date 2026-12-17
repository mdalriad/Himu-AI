@file:OptIn(ExperimentalMaterial3Api::class)

package com.himu.ai.ui.chat

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himu.ai.container
import com.himu.ai.data.AiSettings
import com.himu.ai.data.MessageEntity
import com.himu.ai.ui.components.*
import com.himu.ai.ui.theme.HimuGradient
import com.himu.ai.util.ImageUtil
import com.himu.ai.viewmodel.ChatViewModel
import com.himu.ai.voice.speechTag
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(vm: ChatViewModel) {
    ChatContent(
        vm = vm, title = "Yesmin 💜", speak = true,
        chips = listOf("আজকের দিনটা কেমন যাবে বলো 😊", "একটা মজার গল্প বলো", "আমাকে সহজ জাপানি শেখাও", "এই টেক্সটটা সংক্ষেপে লিখে দাও")
    )
}

@Composable
fun ChatContent(
    vm: ChatViewModel,
    title: String,
    chips: List<String>,
    speak: Boolean,
    modifier: Modifier = Modifier,
    onOpenInEditor: ((String, String) -> Unit)? = null
) {
    val ctx = LocalContext.current
    val c = ctx.container
    val msgs by vm.messages.collectAsState()
    val ui by vm.ui.collectAsState()
    val cid by vm.conversationId.collectAsState()
    val settings by c.settings.flow.collectAsState(AiSettings())
    val speaking by c.speechOut.speaking.collectAsState()
    val listening by c.speechIn.listening.collectAsState()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var input by rememberSaveable { mutableStateOf("") }
    var imageB64 by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val voiceOn by rememberUpdatedState(settings.voiceReply && speak)
    val listState = rememberLazyListState()

    LaunchedEffect(vm) { vm.replies.collect { if (voiceOn) c.speechOut.speak(it) } }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val b = ImageUtil.toBase64(ctx, uri)
            if (b == null) Toast.makeText(ctx, "ছবিটি লোড করা যায়নি", Toast.LENGTH_SHORT).show()
            imageB64 = b
        }
    }
    val askMic = rememberMicAction {
        c.speechIn.start(
            speechTag(settings.language),
            onPartial = { input = it },
            onFinal = { input = ""; vm.send(it, imageB64); imageB64 = null },
            onError = { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() }
        )
    }

    val itemCount = msgs.size + (if (ui.streaming != null) 1 else 0)
    LaunchedEffect(itemCount, ui.streaming?.length) {
        if (itemCount > 0) listState.scrollToItem(itemCount - 1)
    }

    Column(modifier.fillMaxSize().imePadding()) {
        // header
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            YesminAvatar(40.dp, pulse = ui.loading)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(if (ui.loading) "ভাবছি…" else "অনলাইন • ${settings.model}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (speaking) SoftCircleButton("🔇", 38.dp) { c.speechOut.stop() }
            Spacer(Modifier.width(6.dp))
            SoftCircleButton("➕", 38.dp) { vm.newChat(); input = "" }
            if (cid != null) { Spacer(Modifier.width(6.dp)); SoftCircleButton("🗑️", 38.dp) { confirmDelete = true } }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (msgs.isEmpty() && ui.streaming == null) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    YesminAvatar(96.dp)
                    Spacer(Modifier.height(12.dp))
                    Text("হাই! আমি Yesmin 💜", style = MaterialTheme.typography.titleLarge)
                    Text("যা খুশি জিজ্ঞেস করো, আমি আছি!", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    chips.forEach { s ->
                        AssistChip(onClick = { vm.send(s) }, label = { Text(s, fontSize = 13.sp) }, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            } else {
                LazyColumn(state = listState, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(msgs, key = { it.id }) { m ->
                        val isLast = m.id == msgs.lastOrNull()?.id
                        if (m.role == "user") UserBubble(m) else AiBubble(
                            text = m.text, onOpenInEditor = onOpenInEditor,
                            onCopy = {
                                clipboard.setText(AnnotatedString(m.text))
                                Toast.makeText(ctx, "কপি হয়েছে", Toast.LENGTH_SHORT).show()
                            },
                            onSpeak = { if (speaking) c.speechOut.stop() else c.speechOut.speak(m.text) },
                            onRegenerate = if (isLast && !ui.loading) ({ vm.regenerate() }) else null
                        )
                    }
                    ui.streaming?.let { s ->
                        item { AiBubble(text = s, loading = s.isEmpty(), onOpenInEditor = onOpenInEditor) }
                    }
                }
            }
        }

        ui.error?.let { e ->
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(e, Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                    TextButton(onClick = vm::clearError) { Text("ঠিক আছে") }
                }
            }
        }

        imageB64?.let { b ->
            val bmp = remember(b) { ImageUtil.decode(b) }
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                bmp?.let { Image(it.asImageBitmap(), null, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop) }
                TextButton({ imageB64 = null }) { Text("✕ সরাও") }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SoftCircleButton("📎") { pick.launch("image/*") }
            OutlinedTextField(
                value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                placeholder = { Text(if (listening) "শুনছি… 🎧" else "Yesmin-কে কিছু বলো…") },
                shape = RoundedCornerShape(24.dp), maxLines = 5
            )
            when {
                ui.loading -> GradientCircleButton("⏹") { vm.stop() }
                input.isBlank() && imageB64 == null ->
                    if (listening) GradientCircleButton("⏹") { c.speechIn.stop() } else GradientCircleButton("🎤") { askMic() }
                else -> GradientCircleButton("➤") { vm.send(input, imageB64); input = ""; imageB64 = null }
            }
        }
    }

    PendingActionDialog(vm)
    if (confirmDelete) ConfirmDialog("কথোপকথন মুছবে?", "এই চ্যাটের সব বার্তা মুছে যাবে।", { confirmDelete = false; vm.deleteCurrent() }, { confirmDelete = false })
}

@Composable
private fun UserBubble(m: MessageEntity) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Column(
            Modifier.widthIn(max = 300.dp)
                .clip(RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp))
                .background(HimuGradient).padding(12.dp)
        ) {
            m.imageBase64?.let { b ->
                val bmp = remember(m.id) { ImageUtil.decode(b) }
                bmp?.let {
                    Image(it.asImageBitmap(), null, Modifier.size(180.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                    Spacer(Modifier.height(6.dp))
                }
            }
            if (m.text.isNotBlank()) Text(m.text, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun AiBubble(
    text: String,
    loading: Boolean = false,
    onOpenInEditor: ((String, String) -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
    onSpeak: (() -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        YesminAvatar(30.dp)
        Spacer(Modifier.width(8.dp))
        Column(
            Modifier.widthIn(max = 320.dp)
                .clip(RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp)
        ) {
            if (loading) TypingDots() else MarkdownText(text, onOpenInEditor)
            if (onCopy != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 6.dp)) {
                    Text("📋", Modifier.clickable { onCopy() })
                    onSpeak?.let { Text("🔊", Modifier.clickable { it() }) }
                    onRegenerate?.let { Text("🔄", Modifier.clickable { it() }) }
                }
            }
        }
    }
}

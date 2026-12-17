@file:OptIn(ExperimentalMaterial3Api::class)

package com.himu.ai.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himu.ai.ai.Persona
import com.himu.ai.ai.YesminPrompt
import com.himu.ai.ui.components.*
import com.himu.ai.viewmodel.MemoryViewModel
import com.himu.ai.viewmodel.SettingsViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(vm: SettingsViewModel, openMemory: () -> Unit) {
    val s by vm.settings.collectAsState()
    val ui by vm.ui.collectAsState()
    var keyInput by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var modelMenu by remember { mutableStateOf(false) }
    var manualModel by remember(s.model) { mutableStateOf(s.model) }
    var temp by remember(s.temperature) { mutableFloatStateOf(s.temperature) }
    var tokens by remember(s.maxTokens) { mutableFloatStateOf(s.maxTokens.toFloat()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("⚙️ AI Brain / Gemini Settings", style = MaterialTheme.typography.titleLarge)

        SectionCard("🔑 Gemini API Key") {
            Text(
                if (ui.hasKey) "সংরক্ষিত ✅  ${ui.keyHint}" else "কোনো key সংরক্ষিত নেই",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = keyInput, onValueChange = { keyInput = it },
                label = { Text("নতুন API key") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = { TextButton({ show = !show }) { Text(if (show) "🙈" else "👁") } }
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ if (vm.saveKey(keyInput)) keyInput = "" }, enabled = keyInput.isNotBlank()) { Text("💾 সেভ") }
                OutlinedButton({ vm.test(keyInput) }, enabled = !ui.busy && (keyInput.isNotBlank() || ui.hasKey)) {
                    Text(if (ui.busy) "পরীক্ষা চলছে…" else "🔌 টেস্ট")
                }
                if (ui.hasKey) OutlinedButton({ vm.deleteKey() }) { Text("🗑️ মুছুন") }
            }
            ui.status?.let { Text(it, fontSize = 13.sp, color = if (ui.statusOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
            Text(
                "ℹ️ key এনক্রিপ্ট করে Android Keystore দিয়ে সংরক্ষিত হয়, লগে আসে না। তবে APK-তে থাকা key পুরোপুরি সুরক্ষিত করা যায় না — প্রোডাকশনে নিজের backend proxy ব্যবহার করো।",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard("🧠 মডেল") {
            Text("বর্তমান: ${s.model}", fontSize = 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ vm.test("", loadList = true); modelMenu = true }, enabled = ui.hasKey && !ui.busy) { Text("📋 মডেল তালিকা লোড") }
            }
            DropdownMenu(modelMenu && ui.models.isNotEmpty(), { modelMenu = false }) {
                ui.models.forEach { m -> DropdownMenuItem(text = { Text(m) }, onClick = { vm.setModel(m); modelMenu = false }) }
            }
            OutlinedTextField(manualModel, { manualModel = it }, label = { Text("মডেলের নাম (হাতে লেখো)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                trailingIcon = { TextButton({ if (manualModel.isNotBlank()) vm.setModel(manualModel) }) { Text("সেট") } })
        }

        SectionCard("🎛️ জেনারেশন") {
            Text("Temperature: ${"%.2f".format(temp)}  (কম = নির্ভুল, বেশি = সৃজনশীল)", fontSize = 13.sp)
            Slider(temp, { temp = it }, valueRange = 0f..2f, onValueChangeFinished = { vm.setTemperature(temp) })
            Text("সর্বোচ্চ রেসপন্স টোকেন: ${tokens.roundToInt()}", fontSize = 13.sp)
            Slider(tokens, { tokens = it }, valueRange = 256f..8192f, steps = 30,
                onValueChangeFinished = { vm.setMaxTokens(((tokens / 256).roundToInt() * 256).coerceIn(256, 8192)) })
        }

        SectionCard("🌐 AI-এর ভাষা") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YesminPrompt.languages.forEach { (id, label) -> FilterChip(s.language == id, { vm.setLanguage(id) }, label = { Text(label) }) }
            }
            Text("ভয়েস ইনপুট এই ভাষায় শোনে (অটো = বাংলা)।", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionCard("💜 AI পার্সোনালিটি") {
            Persona.entries.forEach { p ->
                Row(Modifier.fillMaxWidth().clickable { vm.setPersona(p.id) }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(s.persona == p.id, { vm.setPersona(p.id) })
                    Text(p.label)
                }
            }
        }

        SectionCard("🎙️ ভয়েস ও থিম") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(s.voiceReply, { vm.setVoiceReply(it) }); Spacer(Modifier.width(8.dp)); Text("চ্যাটে উত্তর জোরে পড়ে শোনাও", fontSize = 14.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("system" to "সিস্টেম", "light" to "লাইট", "dark" to "ডার্ক").forEach { (id, l) ->
                    FilterChip(s.theme == id, { vm.setTheme(id) }, label = { Text(l) })
                }
            }
        }

        SectionCard("💾 মেমোরি") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(s.memoryEnabled, { vm.setMemoryEnabled(it) }); Spacer(Modifier.width(8.dp)); Text("মেমোরি চালু (শুধু এই ফোনে থাকে)", fontSize = 14.sp)
            }
            OutlinedButton(openMemory) { Text("📖 মেমোরি দেখুন / এডিট করুন") }
            Text("চ্যাটে \"মনে রাখো: আমার নাম রাহিম\" লিখলেও সেভ হবে।", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton({ confirmClear = true }) { Text("🧹 সব AI কথোপকথন মুছুন") }
        }

        SectionCard("📋 ফিচার ও অনুমতি") {
            Text(
                "• ইন্টারনেট + Gemini key: সব AI ফিচার\n• মাইক্রোফোন অনুমতি: ভয়েস ইনপুট\n• নোটিফিকেশন অনুমতি: রিমাইন্ডার\n• YouTube: শুধু সার্চ/ওপেন, প্লেব্যাক কন্ট্রোল নয়\n• ওয়েব সার্চ API: এই সংস্করণে নেই",
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmClear) ConfirmDialog("সব কথোপকথন মুছবে?", "চ্যাট, ভয়েস ও কোড ইতিহাস মুছে যাবে। মেমোরি অক্ষত থাকবে।", { confirmClear = false; vm.clearConversations() }, { confirmClear = false })
}

@Composable
fun MemoryScreen(vm: MemoryViewModel, onBack: () -> Unit) {
    val list by vm.memories.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var confirmAll by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onBack) { Text("← পেছনে") }
            Text("📖 মেমোরি", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton({ adding = true }) { Text("➕ যোগ") }
        }
        if (list.isEmpty()) Text("কোনো মেমোরি নেই। যোগ করো বা চ্যাটে \"মনে রাখো: …\" লেখো।", Modifier.padding(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(list, key = { it.id }) { m ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(m.text, Modifier.weight(1f), fontSize = 14.sp)
                        TextButton({ editing = m.id to m.text }) { Text("✏️") }
                        TextButton({ vm.delete(m.id) }) { Text("🗑️") }
                    }
                }
            }
        }
        if (list.isNotEmpty()) OutlinedButton({ confirmAll = true }, Modifier.fillMaxWidth()) { Text("🧹 সব মেমোরি মুছুন") }
    }
    if (adding) TextEntryDialog("নতুন মেমোরি", "", { vm.add(it); adding = false }, { adding = false })
    editing?.let { (id, t) -> TextEntryDialog("মেমোরি এডিট", t, { vm.update(id, it); editing = null }, { editing = null }) }
    if (confirmAll) ConfirmDialog("সব মেমোরি মুছবে?", "এটি ফেরানো যাবে না।", { confirmAll = false; vm.clear() }, { confirmAll = false })
}

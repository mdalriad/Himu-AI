@file:OptIn(ExperimentalMaterial3Api::class)

package com.himu.ai.ui.coding

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himu.ai.coding.CodeRepository
import com.himu.ai.ui.chat.ChatContent
import com.himu.ai.ui.components.HighlightTransformation
import com.himu.ai.ui.theme.CodeBg
import com.himu.ai.util.Export
import com.himu.ai.viewmodel.ChatViewModel
import com.himu.ai.viewmodel.CodeViewModel
import kotlinx.coroutines.launch

@Composable
fun CodingScreen(chatVm: ChatViewModel, codeVm: CodeViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var code by rememberSaveable { mutableStateOf("") }
    var lang by rememberSaveable { mutableStateOf("kotlin") }
    var title by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("🤖 কোড সহকারী") })
            Tab(tab == 1, { tab = 1 }, text = { Text("📝 এডিটর") })
        }
        if (tab == 0) {
            ChatContent(
                vm = chatVm, title = "Yesmin Coding 💻", speak = false,
                chips = listOf(
                    "একটি সুন্দর HTML+CSS+JS টু-ডু অ্যাপ বানাও",
                    "Python-এ একটি ক্যালকুলেটর লেখো",
                    "Kotlin Android প্রজেক্টের ফোল্ডার স্ট্রাকচার দাও",
                    "এই এরর বাংলায় বুঝিয়ে ঠিক করে দাও:"
                ),
                onOpenInEditor = { l, c ->
                    code = c
                    lang = CodeRepository.languages.firstOrNull { it == l.lowercase() } ?: if (l.lowercase() == "js") "javascript" else if (l.lowercase() == "py") "python" else lang
                    tab = 1
                }
            )
        } else {
            EditorTab(
                code, { code = it }, lang, { lang = it }, title, { title = it }, codeVm,
                askAi = { prompt -> chatVm.send(prompt); tab = 0 }
            )
        }
    }
}

@Composable
private fun EditorTab(
    code: String, onCode: (String) -> Unit, lang: String, onLang: (String) -> Unit,
    title: String, onTitle: (String) -> Unit, codeVm: CodeViewModel, askAi: (String) -> Unit
) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val saved by codeVm.saved.collectAsState()
    val scope = rememberCoroutineScope()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            val ok = Export.writeText(ctx, uri, code)
            Toast.makeText(ctx, if (ok) "✅ ফাইল সংরক্ষিত হয়েছে" else "😔 ফাইল লেখা যায়নি", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CodeRepository.languages.forEach { l -> FilterChip(lang == l, { onLang(l) }, label = { Text(l) }) }
        }
        OutlinedTextField(title, onTitle, label = { Text("ফাইলের নাম / শিরোনাম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = code, onValueChange = onCode,
            modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp),
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = Color(0xFFE6E6F0)),
            visualTransformation = HighlightTransformation(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CodeBg, unfocusedContainerColor = CodeBg, cursorColor = Color.White
            ),
            placeholder = { Text("এখানে কোড লেখো বা পেস্ট করো…", color = Color(0xFF9AA0B5)) }
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ clipboard.setText(AnnotatedString(code)); Toast.makeText(ctx, "কপি হয়েছে", Toast.LENGTH_SHORT).show() }, enabled = code.isNotBlank()) { Text("📋 কপি") }
            Button({ codeVm.save(title.ifBlank { "code.${CodeRepository.extension(lang)}" }, lang, code); Toast.makeText(ctx, "💾 সংরক্ষিত", Toast.LENGTH_SHORT).show() }, enabled = code.isNotBlank()) { Text("💾 সেভ") }
            Button({ export.launch((title.ifBlank { "code" }.substringBefore('.')) + "." + CodeRepository.extension(lang)) }, enabled = code.isNotBlank()) { Text("📤 এক্সপোর্ট") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ askAi("নিচের $lang কোডটি লাইন ধরে বাংলায় ব্যাখ্যা করো:\n```$lang\n$code\n```") }, enabled = code.isNotBlank()) { Text("🧠 ব্যাখ্যা") }
            OutlinedButton({ askAi("নিচের $lang কোডে বাগ/এরর খুঁজে বাংলায় বুঝিয়ে সম্পূর্ণ ঠিক করা কোড দাও:\n```$lang\n$code\n```") }, enabled = code.isNotBlank()) { Text("🐞 ডিবাগ/ফিক্স") }
        }
        Text("⚠️ জেনারেট করা কোড কখনো অ্যাপের ভেতরে অটো-রান হয় না।", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (saved.isNotEmpty()) {
            Text("💾 সংরক্ষিত কোড", style = MaterialTheme.typography.titleMedium)
            saved.forEach { s ->
                Card(Modifier.fillMaxWidth().clickable { onCode(s.code); onLang(s.language); onTitle(s.title) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = MaterialTheme.typography.titleSmall)
                            Text(s.language, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton({ codeVm.delete(s.id) }) { Text("🗑️") }
                    }
                }
            }
        }
    }
}

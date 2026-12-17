package com.himu.ai.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himu.ai.ui.theme.CodeBg

sealed interface MdBlock {
    data class Txt(val s: String) : MdBlock
    data class Code(val lang: String, val code: String) : MdBlock
}

fun parseMarkdown(src: String): List<MdBlock> {
    val out = mutableListOf<MdBlock>()
    val buf = StringBuilder()
    var inCode = false
    var lang = ""
    for (l in src.lines()) {
        if (l.trimStart().startsWith("```")) {
            if (!inCode) {
                if (buf.isNotBlank()) out += MdBlock.Txt(buf.toString().trimEnd())
                buf.clear(); inCode = true; lang = l.trim().removePrefix("```").trim()
            } else {
                out += MdBlock.Code(lang, buf.toString().trimEnd('\n')); buf.clear(); inCode = false
            }
        } else buf.appendLine(l)
    }
    if (buf.isNotBlank()) out += if (inCode) MdBlock.Code(lang, buf.toString().trimEnd()) else MdBlock.Txt(buf.toString().trimEnd())
    return out
}

private val inlineRe = Regex("""\*\*(.+?)\*\*|`([^`]+)`|(?<![*\w])\*([^*\n]+)\*(?![*\w])""")

private fun AnnotatedString.Builder.appendInline(s: String, codeBg: Color) {
    var idx = 0
    for (m in inlineRe.findAll(s)) {
        append(s.substring(idx, m.range.first))
        when {
            m.groupValues[1].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
            m.groupValues[2].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) { append(m.groupValues[2]) }
            else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[3]) }
        }
        idx = m.range.last + 1
    }
    append(s.substring(idx))
}

fun inlineMd(text: String, codeBg: Color): AnnotatedString = buildAnnotatedString {
    val lines = text.lines()
    lines.forEachIndexed { i, raw ->
        val heading = Regex("^#{1,6}\\s+(.*)$").find(raw)
        val bullet = Regex("^\\s*[-*]\\s+(.*)$").find(raw)
        when {
            heading != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp)) { appendInline(heading.groupValues[1], codeBg) }
            bullet != null -> { append("• "); appendInline(bullet.groupValues[1], codeBg) }
            else -> appendInline(raw, codeBg)
        }
        if (i < lines.lastIndex) append("\n")
    }
}

// ---------- syntax highlighting (lightweight, regex based) ----------
private val cKeyword = Color(0xFFFF79C6)
private val cString = Color(0xFFA5D6A7)
private val cComment = Color(0xFF8A8FA3)
private val cNumber = Color(0xFFFFB86C)
private val keywords = setOf(
    "fun", "val", "var", "class", "object", "interface", "if", "else", "when", "for", "while", "return", "import",
    "package", "def", "lambda", "function", "const", "let", "async", "await", "try", "catch", "finally", "throw",
    "new", "public", "private", "protected", "static", "void", "int", "string", "true", "false", "null", "None",
    "True", "False", "in", "is", "as", "from", "with", "self", "this", "override", "data", "enum", "sealed",
    "suspend", "do", "switch", "case", "break", "continue", "elif", "except", "raise", "pass", "yield", "struct",
    "fn", "mut", "use", "pub", "match", "type", "extends", "implements", "echo", "print", "println", "export",
    "default", "and", "or", "not", "float", "double", "bool", "char", "long", "final", "abstract", "namespace"
)
private val tokenRe = Regex("""(//.*|#.*|/\*[\s\S]*?\*/)|("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*')|(\b\d+(?:\.\d+)?\b)|(\b[A-Za-z_]\w*\b)""")

fun highlight(code: String): AnnotatedString = buildAnnotatedString {
    var idx = 0
    for (m in tokenRe.findAll(code)) {
        append(code.substring(idx, m.range.first))
        val tok = m.value
        val color = when {
            m.groups[1] != null -> cComment
            m.groups[2] != null -> cString
            m.groups[3] != null -> cNumber
            tok in keywords -> cKeyword
            else -> null
        }
        if (color != null) withStyle(SpanStyle(color = color)) { append(tok) } else append(tok)
        idx = m.range.last + 1
    }
    append(code.substring(idx))
}

class HighlightTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString) = TransformedText(highlight(text.text), OffsetMapping.Identity)
}

@Composable
fun CodeBlock(lang: String, code: String, onOpenInEditor: ((String, String) -> Unit)? = null) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hl = remember(code) { highlight(code) }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(CodeBg)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(lang.ifBlank { "code" }, color = Color(0xFF9AA0B5), fontSize = 12.sp, modifier = Modifier.weight(1f))
            if (onOpenInEditor != null) {
                Text("✏️ এডিটর", color = Color(0xFFB69CFF), fontSize = 12.sp,
                    modifier = Modifier.clickable { onOpenInEditor(lang, code) }.padding(horizontal = 8.dp, vertical = 4.dp))
            }
            Text("📋 কপি", color = Color(0xFFB69CFF), fontSize = 12.sp,
                modifier = Modifier.clickable {
                    clipboard.setText(AnnotatedString(code))
                    Toast.makeText(ctx, "কোড কপি হয়েছে", Toast.LENGTH_SHORT).show()
                }.padding(horizontal = 8.dp, vertical = 4.dp))
        }
        Text(
            hl, color = Color(0xFFE6E6F0), fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, lineHeight = 18.sp,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
        )
    }
}

@Composable
fun MarkdownText(text: String, onOpenInEditor: ((String, String) -> Unit)? = null) {
    val blocks = remember(text) { parseMarkdown(text) }
    val codeBg = MaterialTheme.colorScheme.background
    Column {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Txt -> Text(
                    remember(b.s) { inlineMd(b.s, codeBg) },
                    color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, lineHeight = 22.sp
                )
                is MdBlock.Code -> CodeBlock(b.lang, b.code, onOpenInEditor)
            }
        }
    }
}

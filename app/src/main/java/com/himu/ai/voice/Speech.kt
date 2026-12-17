package com.himu.ai.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

fun speechTag(lang: String) = when (lang) { "en" -> "en-US"; "ja" -> "ja-JP"; else -> "bn-BD" }

/** Push-to-talk speech recognition (no background listening). Must be called from the main thread. */
class SpeechInput(private val ctx: Context) {
    private var rec: SpeechRecognizer? = null
    val listening = MutableStateFlow(false)

    fun isAvailable() = SpeechRecognizer.isRecognitionAvailable(ctx)

    fun start(tag: String, onPartial: (String) -> Unit, onFinal: (String) -> Unit, onError: (String) -> Unit) {
        stop()
        if (!isAvailable()) { onError("😔 এই ফোনে স্পিচ রিকগনিশন সার্ভিস পাওয়া যায়নি। Google অ্যাপ ইনস্টল/আপডেট আছে কি না দেখো।"); return }
        val r = SpeechRecognizer.createSpeechRecognizer(ctx)
        rec = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onPartialResults(b: Bundle?) {
                b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onPartial)
            }
            override fun onResults(b: Bundle?) {
                val text = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                stop()
                if (text.isNullOrBlank()) onError("🤔 কিছু শুনতে পাইনি, আবার বলো।") else onFinal(text)
            }
            override fun onError(code: Int) {
                stop()
                onError(when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "🤔 বুঝতে পারিনি, আবার বলো।"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "🎤 মাইক্রোফোনের অনুমতি দাও।"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "📡 ভয়েস চিনতে ইন্টারনেট লাগছে।"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "⏳ রিকগনাইজার ব্যস্ত, একটু পরে চেষ্টা করো।"
                    else -> "😔 ভয়েস ইনপুটে সমস্যা হয়েছে (কোড $code)।"
                })
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        listening.value = true
        r.startListening(i)
    }

    fun stop() {
        rec?.destroy()
        rec = null
        listening.value = false
    }
}

class SpeechOutput(ctx: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val main = Handler(Looper.getMainLooper())
    private val callbacks = ConcurrentHashMap<String, () -> Unit>()
    val speaking = MutableStateFlow(false)
    val warning = MutableStateFlow<String?>(null)

    init {
        tts = TextToSpeech(ctx.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (!ready) { warning.value = "😔 টেক্সট-টু-স্পিচ ইঞ্জিন চালু করা যায়নি।"; return@TextToSpeech }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) { speaking.value = true }
                override fun onDone(id: String?) {
                    speaking.value = false
                    id?.let { callbacks.remove(it) }?.let { main.post(it) }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { speaking.value = false; id?.let { callbacks.remove(it) } }
                override fun onStop(id: String?, interrupted: Boolean) { speaking.value = false; id?.let { callbacks.remove(it) } }
            })
        }
    }

    private fun clean(raw: String): String = raw
        .replace(Regex("```[\\s\\S]*?```"), " ")
        .replace(Regex("https?://\\S+"), " ")
        .replace(Regex("[*#`_>~|]"), "")
        .replace(Regex("[\\p{So}\\p{Cs}\u200D\uFE0F]"), "")
        .replace(Regex("\\s+"), " ").trim()

    private fun pickVoice(engine: TextToSpeech, text: String) {
        val loc = when {
            text.any { it in '\u0980'..'\u09FF' } -> Locale("bn", "BD")
            text.any { it in '\u3040'..'\u30FF' || it in '\u4E00'..'\u9FFF' } -> Locale.JAPAN
            else -> Locale.US
        }
        val r = engine.setLanguage(loc)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            warning.value = "🔈 ${loc.displayLanguage} ভয়েস ডেটা ইনস্টল নেই। ফোনের TTS সেটিংসে ভাষা যোগ করো।"
            return
        }
        warning.value = null
        // Best-effort female preference: only some engines expose gender in voice names.
        try {
            engine.voices?.firstOrNull { it.locale.language == loc.language && it.name.contains("female", true) }
                ?.let { engine.voice = it }
        } catch (e: Exception) { /* ignore */ }
    }

    fun speak(raw: String, onDone: (() -> Unit)? = null) {
        val engine = tts ?: return
        val t = clean(raw)
        if (!ready || t.isBlank()) return
        pickVoice(engine, t)
        engine.stop()
        val id = UUID.randomUUID().toString()
        if (onDone != null) callbacks[id] = onDone
        engine.speak(t.take(3900), TextToSpeech.QUEUE_FLUSH, null, id)
    }

    fun stop() {
        tts?.stop()
        speaking.value = false
    }
}

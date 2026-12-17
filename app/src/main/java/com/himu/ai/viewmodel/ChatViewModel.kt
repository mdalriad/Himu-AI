package com.himu.ai.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.himu.ai.AppContainer
import com.himu.ai.actions.Action
import com.himu.ai.actions.CommandParser
import com.himu.ai.actions.YouTubeLauncher
import com.himu.ai.data.MessageEntity
import com.himu.ai.reminder.ReminderScheduler
import com.himu.ai.util.ErrorMapper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class ChatUiState(
    val loading: Boolean = false,
    val streaming: String? = null,
    val error: String? = null,
    val pending: Action? = null
)

class ChatViewModel(private val c: AppContainer, val mode: String) : ViewModel() {
    private val repo = c.chatRepo
    private val _cid = MutableStateFlow<Long?>(null)
    val conversationId = _cid.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<MessageEntity>> = _cid
        .flatMapLatest { if (it == null) flowOf(emptyList()) else repo.messages(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _ui = MutableStateFlow(ChatUiState())
    val ui = _ui.asStateFlow()

    /** Emits every completed assistant reply (used for text-to-speech). */
    val replies = MutableSharedFlow<String>(extraBufferCapacity = 8)

    private var job: Job? = null
    private var pendingCid = 0L

    fun openConversation(id: Long) { if (job?.isActive != true) _cid.value = id }
    fun newChat() { job?.cancel(); _cid.value = null; _ui.value = ChatUiState() }
    fun clearError() = _ui.update { it.copy(error = null) }
    fun stop() { job?.cancel() }

    fun deleteCurrent() {
        val id = _cid.value ?: return
        newChat()
        viewModelScope.launch { try { repo.deleteConversation(id) } catch (e: Exception) { _ui.update { it.copy(error = ErrorMapper.message(e)) } } }
    }

    fun send(text: String, image: String? = null) {
        val t = text.trim()
        if (t.isEmpty() && image == null) return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            try {
                _ui.update { it.copy(error = null) }
                val cid = _cid.value?.takeIf { repo.exists(it) }
                    ?: repo.newConversation(mode, t.ifBlank { "ছবি" }).also { _cid.value = it }
                repo.addMessage(cid, "user", t, image)
                val action = if (image == null) CommandParser.parse(t) else null
                if (action != null) handleAction(cid, action) else generate(cid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(error = ErrorMapper.message(e)) }
            }
        }
    }

    fun regenerate() {
        if (job?.isActive == true) return
        val cid = _cid.value ?: return
        job = viewModelScope.launch {
            try {
                val last = repo.lastMessage(cid)
                if (last?.role == "model") repo.deleteMessage(last.id)
                _ui.update { it.copy(error = null) }
                generate(cid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(error = ErrorMapper.message(e)) }
            }
        }
    }

    private suspend fun generate(cid: Long) {
        _ui.update { it.copy(loading = true, streaming = "") }
        val sb = StringBuilder()
        try {
            repo.generate(cid, mode).collect { chunk ->
                sb.append(chunk)
                _ui.update { it.copy(streaming = sb.toString()) }
            }
            repo.addMessage(cid, "model", sb.toString())
            replies.tryEmit(sb.toString())
        } catch (e: Exception) {
            val cancelled = e is CancellationException || !currentCoroutineContext().isActive
            withContext(NonCancellable) {
                if (sb.isNotBlank()) try { repo.addMessage(cid, "model", sb.toString()) } catch (e: Exception) {}
            }
            if (cancelled) throw CancellationException("stopped")
            _ui.update { it.copy(error = ErrorMapper.message(e)) }
        } finally {
            _ui.update { it.copy(loading = false, streaming = null) }
        }
    }

    // ---------- local actions ----------
    private suspend fun handleAction(cid: Long, a: Action) {
        if (a.needsConfirm) {
            pendingCid = cid
            _ui.update { it.copy(pending = a) }
            reply(cid, "একটু অপেক্ষা করো 😊 ${a.describe()} — নিশ্চিত করবে?")
            return
        }
        reply(cid, execute(a))
    }

    private suspend fun reply(cid: Long, text: String) {
        repo.addMessage(cid, "model", text)
        replies.tryEmit(text)
    }

    fun confirmPending() {
        val a = _ui.value.pending ?: return
        _ui.update { it.copy(pending = null) }
        viewModelScope.launch { try { reply(pendingCid, execute(a)) } catch (e: Exception) { _ui.update { it.copy(error = ErrorMapper.message(e)) } } }
    }

    fun cancelPending() {
        if (_ui.value.pending == null) return
        _ui.update { it.copy(pending = null) }
        viewModelScope.launch { try { reply(pendingCid, "ঠিক আছে, বাতিল করলাম 😊") } catch (e: Exception) {} }
    }

    private suspend fun execute(a: Action): String = when (a) {
        is Action.OpenApp -> {
            val app = c.launcher.findApp(a.name)
            when {
                app == null -> "😔 \"${a.name}\" নামে কোনো অ্যাপ খুঁজে পেলাম না। অ্যাপটি ইনস্টল আছে তো? নামটা আবার বলো।"
                c.launcher.open(app) -> "ঠিক আছে! ${app.label} খুলছি 😊"
                else -> "😔 ${app.label} খুলতে পারলাম না।"
            }
        }
        is Action.PlayMusic -> when (c.youtube.search(a.query, a.music)) {
            YouTubeLauncher.Result.MUSIC_APP -> "🎵 YouTube Music-এ \"${a.query}\" সার্চ খুলেছি। (গান নিজে প্লে হয় না, তালিকা থেকে বেছে নাও 💜)"
            YouTubeLauncher.Result.YOUTUBE_APP -> "🎵 YouTube-এ \"${a.query}\" সার্চ রেজাল্ট খুলেছি। (গান নিজে প্লে হয় না, তালিকা থেকে বেছে নাও 💜)"
            YouTubeLauncher.Result.BROWSER -> "YouTube অ্যাপ পাইনি, তাই ব্রাউজারে \"${a.query}\" সার্চ খুলেছি 🌐"
            YouTubeLauncher.Result.FAILED -> "😔 YouTube খুলতে পারলাম না। অ্যাপ বা ব্রাউজার আছে কি না দেখো।"
        }
        is Action.OpenUrl -> if (c.launcher.openUrl(a.url)) "🌐 খুলছি: ${a.url}" else "😔 লিংকটি খুলতে পারলাম না।"
        is Action.OpenSettings -> if (c.launcher.openSettings(a.page)) "⚙️ সেটিংস খুলছি!" else "😔 সেটিংস পেজ খুলতে পারলাম না।"
        is Action.Remind -> {
            ReminderScheduler.schedule(c.appContext, a.minutes, a.text)
            "⏰ ঠিক আছে! ${a.minutes} মিনিট পরে মনে করিয়ে দেব। (নোটিফিকেশনের অনুমতি দেওয়া থাকতে হবে)"
        }
        is Action.Remember -> if (c.memory.isEnabled()) {
            c.memory.add(a.text); "💾 মনে রাখলাম: \"${a.text}\""
        } else "মেমোরি বন্ধ আছে 😅 Settings → মেমোরি থেকে চালু করো।"
    }

    companion object {
        fun factory(c: AppContainer, mode: String): ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatViewModel(c, mode) }
        }
    }
}

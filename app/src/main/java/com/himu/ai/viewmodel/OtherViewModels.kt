package com.himu.ai.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.himu.ai.AppContainer
import com.himu.ai.util.ErrorMapper
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class HistoryViewModel(private val c: AppContainer) : ViewModel() {
    val conversations = c.chatRepo.conversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun delete(id: Long) { viewModelScope.launch { runCatching { c.chatRepo.deleteConversation(id) } } }
    fun deleteAll() { viewModelScope.launch { runCatching { c.chatRepo.deleteAllConversations() } } }
    suspend fun exportText(id: Long) = c.chatRepo.exportText(id)

    companion object {
        fun factory(c: AppContainer): ViewModelProvider.Factory = viewModelFactory { initializer { HistoryViewModel(c) } }
    }
}

class CodeViewModel(private val c: AppContainer) : ViewModel() {
    val saved = c.codeRepo.saved().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun save(title: String, lang: String, code: String) { viewModelScope.launch { runCatching { c.codeRepo.save(title, lang, code) } } }
    fun delete(id: Long) { viewModelScope.launch { runCatching { c.codeRepo.delete(id) } } }

    companion object {
        fun factory(c: AppContainer): ViewModelProvider.Factory = viewModelFactory { initializer { CodeViewModel(c) } }
    }
}

class MemoryViewModel(private val c: AppContainer) : ViewModel() {
    val memories = c.memory.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun add(t: String) { viewModelScope.launch { runCatching { c.memory.add(t) } } }
    fun update(id: Long, t: String) { viewModelScope.launch { runCatching { c.memory.update(id, t) } } }
    fun delete(id: Long) { viewModelScope.launch { runCatching { c.memory.delete(id) } } }
    fun clear() { viewModelScope.launch { runCatching { c.memory.clear() } } }

    companion object {
        fun factory(c: AppContainer): ViewModelProvider.Factory = viewModelFactory { initializer { MemoryViewModel(c) } }
    }
}

data class SettingsUi(
    val hasKey: Boolean = false,
    val keyHint: String = "",
    val busy: Boolean = false,
    val status: String? = null,
    val statusOk: Boolean = true,
    val models: List<String> = emptyList()
)

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    val settings = c.settings.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.himu.ai.data.AiSettings())
    private val _ui = MutableStateFlow(SettingsUi(c.keys.hasKey(), c.keys.hint()))
    val ui = _ui.asStateFlow()

    fun saveKey(raw: String): Boolean {
        val k = raw.trim()
        if (k.length < 20 || k.any { it.isWhitespace() }) {
            _ui.update { it.copy(status = "⚠️ key টি সঠিক মনে হচ্ছে না। পুরোটা কপি করে বসাও।", statusOk = false) }
            return false
        }
        return try {
            c.keys.save(k)
            _ui.update { it.copy(hasKey = true, keyHint = c.keys.hint(), status = "✅ key নিরাপদে সংরক্ষিত হয়েছে।", statusOk = true) }
            true
        } catch (e: Exception) {
            _ui.update { it.copy(status = "💾 key সংরক্ষণ করা যায়নি (Keystore সমস্যা)।", statusOk = false) }
            false
        }
    }

    fun deleteKey() {
        c.keys.clear()
        _ui.update { it.copy(hasKey = false, keyHint = "", status = "🗑️ key মুছে ফেলা হয়েছে।", statusOk = true, models = emptyList()) }
    }

    fun test(inputKey: String, loadList: Boolean = false) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, status = null) }
            try {
                val key = inputKey.trim().ifBlank { c.keys.load() }
                    ?: throw com.himu.ai.ai.GeminiException("🔑 আগে API key দাও।")
                val m = c.gemini.listModels(key)
                _ui.update {
                    it.copy(
                        models = m, statusOk = true,
                        status = if (loadList) "✅ ${m.size}টি মডেল পাওয়া গেছে।" else "✅ সংযোগ সফল! ${m.size}টি মডেল পাওয়া গেছে।"
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(status = ErrorMapper.message(e), statusOk = false) }
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    fun setModel(v: String) { viewModelScope.launch { c.settings.setModel(v.trim()) } }
    fun setTemperature(v: Float) { viewModelScope.launch { c.settings.setTemperature(v) } }
    fun setMaxTokens(v: Int) { viewModelScope.launch { c.settings.setMaxTokens(v) } }
    fun setLanguage(v: String) { viewModelScope.launch { c.settings.setLanguage(v) } }
    fun setPersona(v: String) { viewModelScope.launch { c.settings.setPersona(v) } }
    fun setMemoryEnabled(v: Boolean) { viewModelScope.launch { c.settings.setMemoryEnabled(v) } }
    fun setVoiceReply(v: Boolean) { viewModelScope.launch { c.settings.setVoiceReply(v) } }
    fun setTheme(v: String) { viewModelScope.launch { c.settings.setTheme(v) } }
    fun clearConversations() { viewModelScope.launch { runCatching { c.chatRepo.deleteAllConversations() } } }

    companion object {
        fun factory(c: AppContainer): ViewModelProvider.Factory = viewModelFactory { initializer { SettingsViewModel(c) } }
    }
}

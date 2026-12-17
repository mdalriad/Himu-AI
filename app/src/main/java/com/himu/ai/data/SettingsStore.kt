package com.himu.ai.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.*
import java.io.IOException

private val Context.dataStore by preferencesDataStore("himu_settings")

data class AiSettings(
    val model: String = "gemini-2.5-flash",
    val temperature: Float = 0.9f,
    val maxTokens: Int = 2048,
    val language: String = "bn",     // bn | en | ja | auto
    val persona: String = "sweet",   // sweet | teacher | pro
    val memoryEnabled: Boolean = true,
    val voiceReply: Boolean = false,
    val theme: String = "system"     // system | dark | light
)

class SettingsStore(private val ctx: Context) {
    private val kModel = stringPreferencesKey("model")
    private val kTemp = floatPreferencesKey("temperature")
    private val kTokens = intPreferencesKey("max_tokens")
    private val kLang = stringPreferencesKey("language")
    private val kPersona = stringPreferencesKey("persona")
    private val kMemory = booleanPreferencesKey("memory_enabled")
    private val kVoice = booleanPreferencesKey("voice_reply")
    private val kTheme = stringPreferencesKey("theme")

    val flow: Flow<AiSettings> = ctx.dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { p ->
            val d = AiSettings()
            AiSettings(
                model = p[kModel] ?: d.model,
                temperature = p[kTemp] ?: d.temperature,
                maxTokens = p[kTokens] ?: d.maxTokens,
                language = p[kLang] ?: d.language,
                persona = p[kPersona] ?: d.persona,
                memoryEnabled = p[kMemory] ?: d.memoryEnabled,
                voiceReply = p[kVoice] ?: d.voiceReply,
                theme = p[kTheme] ?: d.theme
            )
        }

    suspend fun snapshot(): AiSettings = flow.first()

    private suspend fun <T> put(key: Preferences.Key<T>, v: T) {
        ctx.dataStore.edit { it[key] = v }
    }

    suspend fun setModel(v: String) = put(kModel, v)
    suspend fun setTemperature(v: Float) = put(kTemp, v)
    suspend fun setMaxTokens(v: Int) = put(kTokens, v)
    suspend fun setLanguage(v: String) = put(kLang, v)
    suspend fun setPersona(v: String) = put(kPersona, v)
    suspend fun setMemoryEnabled(v: Boolean) = put(kMemory, v)
    suspend fun setVoiceReply(v: Boolean) = put(kVoice, v)
    suspend fun setTheme(v: String) = put(kTheme, v)
}

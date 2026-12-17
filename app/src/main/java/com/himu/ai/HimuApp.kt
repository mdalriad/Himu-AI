package com.himu.ai

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.himu.ai.actions.AppLauncher
import com.himu.ai.actions.YouTubeLauncher
import com.himu.ai.ai.GeminiClient
import com.himu.ai.ai.MemoryManager
import com.himu.ai.coding.CodeRepository
import com.himu.ai.data.ChatRepository
import com.himu.ai.data.HimuDatabase
import com.himu.ai.data.SecureKeyStore
import com.himu.ai.data.SettingsStore
import com.himu.ai.reminder.ReminderScheduler
import com.himu.ai.voice.SpeechInput
import com.himu.ai.voice.SpeechOutput

class HimuApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderScheduler.createChannel(this)
    }
}

/** Simple manual dependency container (no DI framework => faster Termux builds). */
class AppContainer(val appContext: Context) {
    val db: HimuDatabase = Room.databaseBuilder(appContext, HimuDatabase::class.java, "himu.db").build()
    val settings = SettingsStore(appContext)
    val keys = SecureKeyStore(appContext)
    val gemini = GeminiClient()
    val memory = MemoryManager(db.dao(), settings)
    val chatRepo = ChatRepository(db.dao(), gemini, keys, settings, memory)
    val codeRepo = CodeRepository(db.dao())
    val launcher = AppLauncher(appContext)
    val youtube = YouTubeLauncher(appContext)
    val speechOut by lazy { SpeechOutput(appContext) }
    val speechIn by lazy { SpeechInput(appContext) }
}

val Context.container: AppContainer
    get() = (applicationContext as HimuApp).container

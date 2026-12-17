@file:OptIn(ExperimentalMaterial3Api::class)

package com.himu.ai.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.himu.ai.container
import com.himu.ai.data.ConversationEntity
import com.himu.ai.ui.chat.ChatScreen
import com.himu.ai.ui.coding.CodingScreen
import com.himu.ai.ui.history.HistoryScreen
import com.himu.ai.ui.home.HomeScreen
import com.himu.ai.ui.settings.MemoryScreen
import com.himu.ai.ui.settings.SettingsScreen
import com.himu.ai.ui.voice.VoiceScreen
import com.himu.ai.viewmodel.*

enum class Dest(val route: String, val label: String, val icon: String) {
    Home("home", "হোম", "🏠"),
    Chat("chat", "চ্যাট", "💬"),
    Voice("voice", "ভয়েস", "🎙️"),
    Code("code", "কোড", "💻"),
    History("history", "ইতিহাস", "🕘"),
    Settings("settings", "সেটিংস", "⚙️")
}

@Composable
fun AppRoot() {
    val c = LocalContext.current.container
    val nav = rememberNavController()

    // Activity-scoped so History/Home can open conversations in the right screen.
    val chatVm: ChatViewModel = viewModel(key = "chat", factory = ChatViewModel.factory(c, "chat"))
    val voiceVm: ChatViewModel = viewModel(key = "voice", factory = ChatViewModel.factory(c, "voice"))
    val codeChatVm: ChatViewModel = viewModel(key = "code", factory = ChatViewModel.factory(c, "code"))
    val histVm: HistoryViewModel = viewModel(factory = HistoryViewModel.factory(c))
    val codeVm: CodeViewModel = viewModel(factory = CodeViewModel.factory(c))
    val memVm: MemoryViewModel = viewModel(factory = MemoryViewModel.factory(c))
    val settingsVm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(c))

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val selected = if (route == "memory") "settings" else route
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    fun go(r: String) {
        nav.navigate(r) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openConv(conv: ConversationEntity) {
        when (conv.mode) {
            "code" -> { codeChatVm.openConversation(conv.id); go("code") }
            "voice" -> { voiceVm.openConversation(conv.id); go("voice") }
            else -> { chatVm.openConversation(conv.id); go("chat") }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        bottomBar = {
            if (!imeVisible) NavigationBar {
                Dest.entries.forEach { d ->
                    NavigationBarItem(
                        selected = selected == d.route, onClick = { go(d.route) },
                        icon = { Text(d.icon) }, label = { Text(d.label, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
            composable("home") {
                HomeScreen(
                    histVm, settingsVm,
                    onQuick = { chatVm.newChat(); chatVm.send(it); go("chat") },
                    goVoice = { go("voice") }, goCode = { go("code") }, goSettings = { go("settings") },
                    onOpen = ::openConv
                )
            }
            composable("chat") { ChatScreen(chatVm) }
            composable("voice") { VoiceScreen(voiceVm) }
            composable("code") { CodingScreen(codeChatVm, codeVm) }
            composable("history") { HistoryScreen(histVm, ::openConv) }
            composable("settings") { SettingsScreen(settingsVm, openMemory = { nav.navigate("memory") }) }
            composable("memory") { MemoryScreen(memVm, onBack = { nav.popBackStack() }) }
        }
    }
}

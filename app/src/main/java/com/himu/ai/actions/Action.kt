package com.himu.ai.actions

sealed class Action {
    data class OpenApp(val name: String) : Action()
    data class PlayMusic(val query: String, val music: Boolean) : Action()
    data class OpenUrl(val url: String) : Action()
    data class OpenSettings(val page: String) : Action()
    data class Remind(val minutes: Int, val text: String) : Action()
    data class Remember(val text: String) : Action()

    /** Sensitive actions need an explicit "yes" from the user. */
    val needsConfirm: Boolean get() = this is OpenUrl || this is OpenSettings

    fun describe(): String = when (this) {
        is OpenUrl -> "ওয়েবসাইট খুলতে চাও: $url"
        is OpenSettings -> "ফোনের সেটিংস ($page) খুলতে চাও"
        is OpenApp -> "\"$name\" অ্যাপ খুলতে চাও"
        is PlayMusic -> "\"$query\" গান সার্চ করতে চাও"
        is Remind -> "$minutes মিনিট পরে রিমাইন্ডার সেট করতে চাও"
        is Remember -> "এটি মনে রাখতে চাও"
    }
}

package com.himu.ai.actions

/** Rule-based local command detection (runs before Gemini). Returns null for normal chat. */
object CommandParser {
    private val IC = RegexOption.IGNORE_CASE
    private const val BN_DIGITS = "০১২৩৪৫৬৭৮৯"

    private val wake = Regex("(yesmin|ইয়েসমিন|ইয়াসমিন)[,:।]?\\s*", IC)
    private val remember = Regex("^(মনে রাখো|মনে রেখো|remember( that)?)[\\s,:-]*(.+)$", IC)
    private val remindWord = Regex("(মনে করিয়ে|remind)", IC)
    private val timeRe = Regex("(\\d+)\\s*(মিনিট|minutes?|mins?|ঘণ্টা|ঘন্টা|hours?|hrs?)", IC)
    private val songWord = Regex("(গানগুলো|গানটা|গান|songs?|music|মিউজিক)", IC)
    private val playWord = Regex("(চালিয়ে দাও|চালাও|চালান|বাজাও|শোনাও|শুনাও|শুনতে চাই|play|chalao)", IC)
    private val ytMusic = Regex("(youtube music|ইউটিউব মিউজিক|ytmusic)", IC)
    private val filler = Regex("(একটা|একটি|কোনো|ভালো|please|প্লিজ|youtube|ইউটিউবে|ইউটিউব|থেকে|দাও|দিন|me|some|a)(?=\\s|$)", IC)
    private val genitive = Regex("[-\\s]?এর(?=\\s|$)")
    private val openPre = Regex("^(?:open|launch|ওপেন)\\s+(.+)$", IC)
    private val openPost = Regex("^(.+?)\\s*(?:খুলে দাও|ওপেন করো|ওপেন কর|চালু করো|খোলো|খুলো|খোল|ওপেন|open)(?:\\s+না)?$", IC)
    private val domain = Regex("^[\\w-]+(\\.[\\w-]+)+(/\\S*)?$")

    private fun norm(s: String): String {
        val sb = StringBuilder()
        for (ch in s) { val i = BN_DIGITS.indexOf(ch); sb.append(if (i >= 0) '0' + i else ch) }
        return sb.toString()
    }

    fun parse(raw: String): Action? {
        val t = norm(raw).replace(wake, " ").trim().trim('।', '.', '!', '?', ' ')
        if (t.isBlank()) return null

        remember.find(t)?.let { m ->
            val v = m.groupValues[3].trim()
            if (v.isNotBlank()) return Action.Remember(v)
        }

        if (remindWord.containsMatchIn(t)) {
            timeRe.find(t)?.let { m ->
                val n = m.groupValues[1].toIntOrNull() ?: return@let
                val unit = m.groupValues[2].lowercase()
                val mins = if (unit.startsWith("ঘ") || unit.startsWith("h")) n * 60 else n
                if (mins in 1..1440) return Action.Remind(mins, t)
            }
        }

        if (songWord.containsMatchIn(t) && playWord.containsMatchIn(t)) {
            val music = ytMusic.containsMatchIn(t)
            var q = t.replace(ytMusic, " ").replace(playWord, " ").replace(genitive, " ")
                .replace(songWord, " ").replace(filler, " ")
                .replace(Regex("\\s+"), " ").trim(' ', '-', ',')
            q = if (q.isBlank()) "popular songs" else "$q song"
            return Action.PlayMusic(q, music)
        }

        if (t.split(Regex("\\s+")).size <= 6) {
            val name = (openPre.find(t) ?: openPost.find(t))?.groupValues?.get(1)?.trim() ?: return null
            if (name.isBlank()) return null
            val lower = name.lowercase()
            if (lower.startsWith("http://") || lower.startsWith("https://")) return Action.OpenUrl(name)
            if (domain.matches(name)) return Action.OpenUrl("https://$name")
            settingsKey(lower)?.let { return Action.OpenSettings(it) }
            return Action.OpenApp(name)
        }
        return null
    }

    private fun settingsKey(n: String): String? = when {
        n.contains("wifi") || n.contains("wi-fi") || n.contains("ওয়াইফাই") -> "wifi"
        n.contains("bluetooth") || n.contains("ব্লুটুথ") -> "bluetooth"
        n.contains("display") || n.contains("ডিসপ্লে") -> "display"
        n.contains("sound") || n.contains("সাউন্ড") -> "sound"
        n.contains("battery") || n.contains("ব্যাটারি") -> "battery"
        n == "settings" || n == "setting" || n.contains("সেটিংস") -> "settings"
        else -> null
    }
}

package com.himu.ai.actions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/** Uses only official YouTube / YouTube Music search URLs. It never controls playback. */
class YouTubeLauncher(private val ctx: Context) {
    enum class Result { MUSIC_APP, YOUTUBE_APP, BROWSER, FAILED }

    private fun tryStart(url: String, pkg: String?): Boolean = try {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (pkg != null) i.setPackage(pkg)
        ctx.startActivity(i); true
    } catch (e: ActivityNotFoundException) { false } catch (e: Exception) { false }

    fun search(query: String, preferMusic: Boolean): Result {
        val q = Uri.encode(query)
        if (preferMusic && tryStart("https://music.youtube.com/search?q=$q", "com.google.android.apps.youtube.music"))
            return Result.MUSIC_APP
        if (tryStart("https://www.youtube.com/results?search_query=$q", "com.google.android.youtube"))
            return Result.YOUTUBE_APP
        if (tryStart("https://www.youtube.com/results?search_query=$q", null)) return Result.BROWSER
        return Result.FAILED
    }
}

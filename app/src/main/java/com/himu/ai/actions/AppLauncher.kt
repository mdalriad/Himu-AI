package com.himu.ai.actions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

class AppLauncher(private val ctx: Context) {
    data class AppInfo(val label: String, val pkg: String)

    private val alias = mapOf(
        "ইউটিউব" to "youtube", "ক্রোম" to "chrome", "ক্যালকুলেটর" to "calculator", "ক্যামেরা" to "camera",
        "গ্যালারি" to "gallery", "ফোন" to "phone", "মেসেজ" to "messages", "ক্যালেন্ডার" to "calendar",
        "ঘড়ি" to "clock", "ফেসবুক" to "facebook", "হোয়াটসঅ্যাপ" to "whatsapp", "টেলিগ্রাম" to "telegram",
        "জিমেইল" to "gmail", "ম্যাপস" to "maps", "গুগল ম্যাপ" to "maps", "ইউটিউব মিউজিক" to "youtube music",
        "calc" to "calculator"
    )

    @Suppress("DEPRECATION")
    fun launchableApps(): List<AppInfo> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = if (Build.VERSION.SDK_INT >= 33)
            pm.queryIntentActivities(i, PackageManager.ResolveInfoFlags.of(0))
        else pm.queryIntentActivities(i, 0)
        return list.map { AppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .distinctBy { it.pkg }
    }

    fun findApp(name: String): AppInfo? {
        val n = name.trim().lowercase()
        val key = alias[n] ?: n
        val apps = launchableApps()
        return apps.firstOrNull { it.label.equals(key, true) }
            ?: apps.firstOrNull { it.label.contains(key, true) }
            ?: apps.firstOrNull { it.pkg.contains(key.replace(" ", ""), true) }
    }

    fun open(app: AppInfo): Boolean = try {
        val intent = ctx.packageManager.getLaunchIntentForPackage(app.pkg)
        if (intent == null) false else {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        }
    } catch (e: Exception) { false }

    fun openUrl(url: String): Boolean {
        val uri = Uri.parse(url)
        if (uri.scheme != "https" && uri.scheme != "http") return false
        return try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } catch (e: ActivityNotFoundException) { false }
    }

    fun openSettings(page: String): Boolean {
        val action = when (page) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
            else -> Settings.ACTION_SETTINGS
        }
        return try {
            ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } catch (e: Exception) { false }
    }
}

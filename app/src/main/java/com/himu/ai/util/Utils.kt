package com.himu.ai.util

import android.content.Context
import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.himu.ai.ai.GeminiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

object ErrorMapper {
    fun message(e: Throwable): String = when (e) {
        is GeminiException -> e.message ?: "AI-তে সমস্যা হয়েছে।"
        is UnknownHostException, is ConnectException ->
            "📡 ইন্টারনেট সংযোগ নেই। Wi-Fi বা মোবাইল ডেটা চালু আছে কি না দেখো।"
        is SocketTimeoutException -> "⌛ সংযোগ ধীর বা টাইম-আউট হয়েছে। আবার চেষ্টা করো।"
        is SSLException -> "🔐 নিরাপদ সংযোগ স্থাপন করা যায়নি। তারিখ-সময় ঠিক আছে কি না দেখো।"
        is SQLiteException -> "💾 ডেটাবেসে সমস্যা হয়েছে। অ্যাপটি রিস্টার্ট করে দেখো।"
        is SecurityException -> "🚫 এই কাজের অনুমতি নেই।"
        is IOException -> "📡 নেটওয়ার্কে সমস্যা হয়েছে। একটু পরে আবার চেষ্টা করো।"
        else -> "😔 একটু সমস্যা হয়েছে (${e.javaClass.simpleName})। আবার চেষ্টা করো।"
    }
}

object ImageUtil {
    /** Downscales to <=1024px and returns base64 JPEG (no wrap). */
    suspend fun toBase64(ctx: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2
            val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@withContext null
            val max = 1024f
            val ratio = minOf(max / bmp.width, max / bmp.height, 1f)
            val scaled = if (ratio < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt(), (bmp.height * ratio).toInt(), true) else bmp
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) { null }
    }

    fun decode(b64: String): Bitmap? = try {
        val b = Base64.decode(b64, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(b, 0, b.size)
    } catch (e: Exception) { null }
}

object Export {
    suspend fun writeText(ctx: Context, uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
        } catch (e: Exception) { false }
    }
}

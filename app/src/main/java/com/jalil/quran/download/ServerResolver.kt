package com.jalil.quran.download

import android.content.Context
import com.jalil.quran.data.AyahSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Finds the official download folder of Sheikh Khalid Al-Jalil's complete Mushaf on
 * mp3quran.net (the public Quran audio library that offers a free API for apps).
 * The folder is looked up by the reciter's name, so no other reciter can be used by mistake.
 */
object ServerResolver {

    private const val API_URL = "https://mp3quran.net/api/v3/reciters?language=ar"
    private const val PREFS = "server"
    private const val KEY_BASE = "base_url"

    /** Used only if the API cannot be reached; the API result always wins. */
    const val FALLBACK_BASE = "https://server10.mp3quran.net/jleel/"

    suspend fun resolve(context: Context): String = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_BASE, null)?.takeIf { it.isNotBlank() }?.let { return@withContext it }
        val fromApi = runCatching { parse(httpGet(API_URL)) }.getOrNull()
        if (fromApi != null) {
            prefs.edit().putString(KEY_BASE, fromApi).apply()
            fromApi
        } else {
            FALLBACK_BASE
        }
    }

    fun invalidate(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_BASE).apply()
    }

    /**
     * Returns the server folder of Khalid Al-Jalil's complete (114-surah) moshaf,
     * preferring the Hafs narration, or null if not found.
     */
    fun parse(json: String): String? {
        val reciters = JSONObject(json).optJSONArray("reciters") ?: return null
        for (i in 0 until reciters.length()) {
            val r = reciters.optJSONObject(i) ?: continue
            val name = r.optString("name")
            val isJalil = (name.contains("الجليل") && name.contains("خالد")) ||
                (name.contains("Jalil", ignoreCase = true) && name.contains("Khal", ignoreCase = true))
            if (!isJalil) continue

            val moshafs = r.optJSONArray("moshaf") ?: continue
            var best: String? = null
            for (j in 0 until moshafs.length()) {
                val m = moshafs.optJSONObject(j) ?: continue
                if (m.optInt("surah_total") != 114) continue
                val server = m.optString("server").trim()
                if (server.isEmpty()) continue
                val normalized = if (server.endsWith("/")) server else "$server/"
                val moshafName = m.optString("name")
                if (moshafName.contains("حفص") || moshafName.contains("Hafs", ignoreCase = true)) {
                    return normalized
                }
                if (best == null) best = normalized
            }
            if (best != null) return best
        }
        return null
    }

    /** mp3quran.net id of Sheikh Khalid Al-Jalil (needed by the ayah-timing endpoint), or null. */
    fun parseReciterId(json: String): Int? {
        val reciters = JSONObject(json).optJSONArray("reciters") ?: return null
        for (i in 0 until reciters.length()) {
            val r = reciters.optJSONObject(i) ?: continue
            val name = r.optString("name")
            val isJalil = (name.contains("الجليل") && name.contains("خالد")) ||
                (name.contains("Jalil", ignoreCase = true) && name.contains("Khal", ignoreCase = true))
            if (isJalil && r.has("id")) return r.optInt("id")
        }
        return null
    }

    /**
     * Official ayah start times (ms) for one surah from mp3quran.net, or null if the
     * reciter has no timing data (the caller then falls back to an estimate).
     */
    suspend fun fetchTimings(context: Context, surah: Int, ayahCount: Int, durationMs: Long): LongArray? =
        withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            var id = prefs.getInt("reciter_id", -1).takeIf { it > 0 }
            if (id == null) {
                id = parseReciterId(httpGet(API_URL)) ?: return@withContext null
                prefs.edit().putInt("reciter_id", id).apply()
            }
            AyahSync.parseTimings(httpGet("https://mp3quran.net/api/v3/ayat_timing?surah=$surah&read=$id"), ayahCount, durationMs)
        }

    private fun httpGet(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        c.setRequestProperty("Accept", "application/json")
        c.setRequestProperty("User-Agent", "JalilQuran/1.0 (Android)")
        try {
            if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}

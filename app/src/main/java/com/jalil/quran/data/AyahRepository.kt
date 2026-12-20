package com.jalil.quran.data

import android.content.Context
import com.jalil.quran.download.ServerResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

/** What the screen needs to show the ayah being recited. */
class AyahData(
    val surah: Int,
    val texts: List<String>,
    val starts: LongArray,
    /** true when the timing is estimated (no official timing was available). */
    val estimated: Boolean,
)

object AyahRepository {

    /** Surahs whose text is bundled in the app. */
    fun hasText(context: Context, surah: Int): Boolean =
        runCatching { context.assets.list("quran")?.contains(fileName(surah)) == true }.getOrDefault(false)

    private fun fileName(surah: Int) = String.format(java.util.Locale.US, "%03d.json", surah)

    suspend fun load(context: Context, surah: Int, durationMs: Long): AyahData? = withContext(Dispatchers.IO) {
        val texts = runCatching {
            val json = context.assets.open("quran/${fileName(surah)}").bufferedReader().use { it.readText() }
            val arr = JSONArray(json)
            List(arr.length()) { arr.getString(it) }
        }.getOrNull() ?: return@withContext null

        val cache = File(context.filesDir, "timings/${fileName(surah)}")
        readCache(cache, texts.size)?.let { return@withContext AyahData(surah, texts, it, estimated = false) }

        val official = runCatching { ServerResolver.fetchTimings(context, surah, texts.size, durationMs) }.getOrNull()
        if (official != null) {
            runCatching {
                cache.parentFile?.mkdirs()
                cache.writeText(JSONArray(official.toList()).toString())
            }
            return@withContext AyahData(surah, texts, official, estimated = false)
        }
        AyahData(surah, texts, AyahSync.estimateStarts(texts, durationMs), estimated = true)
    }

    private fun readCache(file: File, count: Int): LongArray? = runCatching {
        if (!file.exists()) return null
        val arr = JSONArray(file.readText())
        if (arr.length() != count) return null
        LongArray(count) { arr.getLong(it) }
    }.getOrNull()
}

package com.jalil.quran.data

import org.json.JSONArray
import org.json.JSONObject

/** Pure logic that maps the playback position to the ayah being recited. */
object AyahSync {

    /** Index (0-based) of the ayah being recited at [positionMs], or -1 before the first ayah. */
    fun indexAt(starts: LongArray, positionMs: Long): Int {
        var lo = 0
        var hi = starts.size - 1
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (starts[mid] <= positionMs) { ans = mid; lo = mid + 1 } else hi = mid - 1
        }
        return ans
    }

    private fun wordCount(s: String) = s.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

    /**
     * Fallback when no official timing exists: split the recording in proportion to
     * each ayah's word count, after a short opening (isti'adha + basmala).
     * Approximate only – drift of a few seconds is expected.
     */
    fun estimateStarts(texts: List<String>, durationMs: Long): LongArray {
        val leadWeight = 8.0
        val weights = texts.map { wordCount(it).coerceAtLeast(1).toDouble() }
        val total = leadWeight + weights.sum()
        val out = LongArray(texts.size)
        var acc = leadWeight
        for (i in texts.indices) {
            out[i] = (acc / total * durationMs).toLong()
            acc += weights[i]
        }
        return out
    }

    /**
     * Parses a mp3quran `ayat_timing` response into ayah start times (ms).
     * Returns null unless every ayah 1..[ayahCount] has a usable, ordered start time.
     */
    fun parseTimings(json: String, ayahCount: Int, durationMs: Long): LongArray? {
        val t = json.trim()
        val arr: JSONArray = (if (t.startsWith("[")) JSONArray(t) else {
            val o = JSONObject(t)
            o.optJSONArray("ayat_timing") ?: o.optJSONArray("timings") ?: o.optJSONArray("data")
        }) ?: return null

        val raw = DoubleArray(ayahCount) { -1.0 }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val ayah = o.optInt("ayah", o.optInt("aya", -1))
            if (ayah !in 1..ayahCount) continue
            val start = o.optDouble("start_time", o.optDouble("start", -1.0))
            if (start < 0 || raw[ayah - 1] >= 0) continue
            raw[ayah - 1] = start
        }
        if (raw.any { it < 0 }) return null
        for (i in 1 until raw.size) if (raw[i] < raw[i - 1]) return null

        // Some sources give seconds instead of milliseconds.
        val factor = if (durationMs > 0 && raw.last() < durationMs / 200.0) 1000.0 else 1.0
        val out = LongArray(ayahCount) { (raw[it] * factor).toLong() }
        if (durationMs > 0 && out.last() > durationMs * 1.05) return null
        return out
    }
}

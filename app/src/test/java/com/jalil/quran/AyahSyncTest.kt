package com.jalil.quran

import com.jalil.quran.data.AyahSync
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AyahSyncTest {

    private val starts = longArrayOf(5_000, 12_000, 20_000)

    @Test fun indexBeforeFirstAyahIsMinusOne() = assertEquals(-1, AyahSync.indexAt(starts, 4_999))
    @Test fun indexAtBoundaries() {
        assertEquals(0, AyahSync.indexAt(starts, 5_000))
        assertEquals(0, AyahSync.indexAt(starts, 11_999))
        assertEquals(1, AyahSync.indexAt(starts, 12_000))
        assertEquals(2, AyahSync.indexAt(starts, 9_999_999))
    }

    @Test fun estimateIsOrderedAndInsideDuration() {
        val texts = listOf("الم", "ذلك الكتاب لا ريب فيه هدى للمتقين", "الذين يؤمنون بالغيب")
        val e = AyahSync.estimateStarts(texts, 100_000)
        assertTrue(e[0] > 0)
        assertTrue(e[0] < e[1] && e[1] < e[2] && e[2] < 100_000)
    }

    @Test fun parsesMillisecondTimings() {
        val json = """[{"ayah":0,"start_time":0},{"ayah":1,"start_time":5000},{"ayah":2,"start_time":12000},{"ayah":3,"start_time":20000}]"""
        assertArrayEquals(starts, AyahSync.parseTimings(json, 3, 30_000))
    }

    @Test fun parsesWrappedObjectAndSeconds() {
        val json = """{"ayat_timing":[{"ayah":1,"start_time":5},{"ayah":2,"start_time":12},{"ayah":3,"start_time":20}]}"""
        assertArrayEquals(starts, AyahSync.parseTimings(json, 3, 7_200_000))
    }

    @Test fun rejectsIncompleteOrUnorderedTimings() {
        assertNull(AyahSync.parseTimings("""[{"ayah":1,"start_time":5000}]""", 3, 30_000))
        assertNull(AyahSync.parseTimings("""[{"ayah":1,"start_time":9000},{"ayah":2,"start_time":1000},{"ayah":3,"start_time":2000}]""", 3, 30_000))
        assertNotNull(AyahSync.parseTimings("""[{"ayah":1,"start_time":1000},{"ayah":2,"start_time":2000},{"ayah":3,"start_time":3000}]""", 3, 30_000))
    }
}

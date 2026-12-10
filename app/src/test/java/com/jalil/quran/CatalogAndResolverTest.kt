package com.jalil.quran

import com.jalil.quran.data.SurahCatalog
import com.jalil.quran.download.ServerResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogAndResolverTest {

    @Test fun catalogHas114UniqueSurahsInMushafOrder() {
        assertEquals(114, SurahCatalog.NAMES.size)
        assertEquals(114, SurahCatalog.NAMES.toSet().size)
        assertEquals("الفاتحة", SurahCatalog.name(1))
        assertEquals("البقرة", SurahCatalog.name(2))
        assertEquals("يس", SurahCatalog.name(36))
        assertEquals("الملك", SurahCatalog.name(67))
        assertEquals("الناس", SurahCatalog.name(114))
        assertTrue(SurahCatalog.NAMES.none { it.isBlank() })
    }

    @Test fun fileNamesAreZeroPadded() {
        assertEquals("001.mp3", SurahCatalog.fileName(1))
        assertEquals("036.mp3", SurahCatalog.fileName(36))
        assertEquals("114.mp3", SurahCatalog.fileName(114))
    }

    @Test fun resolverPicksJalilsCompleteHafsMoshafOnly() {
        val json = """
        {"reciters":[
          {"id":1,"name":"مشاري العفاسي","moshaf":[{"id":1,"name":"حفص عن عاصم - مرتل","server":"https://server8.mp3quran.net/afs/","surah_total":114}]},
          {"id":2,"name":"خالد الجليل","moshaf":[
             {"id":5,"name":"مختارات","server":"https://example.org/partial/","surah_total":20},
             {"id":6,"name":"حفص عن عاصم - مرتل","server":"https://server10.mp3quran.net/jleel","surah_total":114}
          ]}
        ]}
        """.trimIndent()
        assertEquals("https://server10.mp3quran.net/jleel/", ServerResolver.parse(json))
    }

    @Test fun resolverReturnsNullWhenReciterMissing() {
        val json = """{"reciters":[{"id":1,"name":"قارئ آخر","moshaf":[{"name":"حفص","server":"https://x/","surah_total":114}]}]}"""
        assertNull(ServerResolver.parse(json))
    }
}

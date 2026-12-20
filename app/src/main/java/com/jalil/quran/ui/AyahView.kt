package com.jalil.quran.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jalil.quran.data.AyahData
import com.jalil.quran.data.AyahSync
import com.jalil.quran.data.SurahCatalog

/** Shows the ayah currently being recited, large and centred. No navigation: it just follows the audio. */
@Composable
fun AyahView(data: AyahData, positionMs: Long, modifier: Modifier = Modifier) {
    val isTv = LocalIsTv.current
    val index = AyahSync.indexAt(data.starts, positionMs)

    Box(modifier.padding(horizontal = if (isTv) 64.dp else 18.dp), contentAlignment = Alignment.Center) {
        Crossfade(targetState = index, label = "ayah") { i ->
            val scroll = rememberScrollState()
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (i < 0) {
                    Text(
                        "سورة ${SurahCatalog.name(data.surah)}",
                        color = QGold, fontSize = if (isTv) 56.sp else 38.sp, fontWeight = FontWeight.Bold,
                    )
                } else {
                    val text = data.texts[i]
                    Text(
                        "الآية ${i + 1} من ${data.texts.size}",
                        color = QMuted, fontSize = if (isTv) 20.sp else 14.sp,
                    )
                    Spacer(Modifier.height(if (isTv) 18.dp else 12.dp))
                    val size = remember(text, isTv) { ayahFontSize(text.length, isTv) }
                    Text(
                        text,
                        color = QGoldLight,
                        fontSize = size,
                        lineHeight = size * 1.75f,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (data.estimated) {
                        Spacer(Modifier.height(12.dp))
                        Text("ظهور الآية تقريبي مع الصوت", color = QMuted, fontSize = if (isTv) 14.sp else 11.sp)
                    }
                }
            }
        }
    }
}

/** Longer ayahs (e.g. 2:282) get a smaller font so they still fit. */
internal fun ayahFontSize(length: Int, tv: Boolean) = when {
    length < 70 -> if (tv) 64.sp else 40.sp
    length < 160 -> if (tv) 52.sp else 33.sp
    length < 320 -> if (tv) 42.sp else 27.sp
    length < 600 -> if (tv) 34.sp else 22.sp
    else -> if (tv) 28.sp else 19.sp
}

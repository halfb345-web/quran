package com.jalil.quran.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.jalil.quran.MainViewModel
import com.jalil.quran.PlayerUiState
import com.jalil.quran.data.DownloadStatus
import com.jalil.quran.data.SurahCatalog
import com.jalil.quran.data.SurahEntity
import com.jalil.quran.data.isDownloaded
import com.jalil.quran.data.progress
import kotlin.math.roundToInt

@Composable
fun QuranScreen(vm: MainViewModel) {
    val surahs by vm.surahs.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val downloading by vm.isDownloading.collectAsStateWithLifecycle()
    val ayahData by vm.ayah.collectAsStateWithLifecycle()
    val isTv = LocalIsTv.current
    var toDelete by remember { mutableStateOf<SurahEntity?>(null) }
    val firstFocus = remember { FocusRequester() }
    val downloadedCount = surahs.count { it.isDownloaded }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(QBlack, QDeepGreen, QBlack)))
    ) {
        PatternBackground()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Player controls sit at the TOP so they are always visible when the app opens.
            if (player.currentNumber != null) PlayerPanel(player, vm)
            val showAyah = ayahData?.surah != null && ayahData?.surah == player.currentNumber
            if (showAyah) {
                // While a surah with bundled text plays, the recited ayah fills the screen.
                AyahView(ayahData!!, player.positionMs, Modifier.weight(1f).fillMaxWidth())
            } else LazyVerticalGrid(
                columns = GridCells.Adaptive(if (isTv) 300.dp else 280.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = if (isTv) 48.dp else 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 10.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) { Header() }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LibraryActions(
                        downloadedCount = downloadedCount,
                        total = surahs.size.coerceAtLeast(SurahCatalog.COUNT),
                        downloading = downloading,
                        onDownloadAll = vm::downloadAll,
                        onCancel = vm::cancelDownloads,
                        modifier = Modifier.focusRequester(firstFocus),
                    )
                }
                items(surahs, key = { it.number }) { s ->
                    SurahCard(
                        s = s,
                        isCurrent = player.currentNumber == s.number,
                        isPlaying = player.isPlaying && player.currentNumber == s.number,
                        onClick = { vm.onSurahClicked(s) },
                        onSecondary = { if (s.isDownloaded) toDelete = s else vm.download(s.number) },
                    )
                }
            }
        }
    }

    LaunchedEffect(surahs.isNotEmpty()) {
        if (surahs.isNotEmpty() && isTv) runCatching { firstFocus.requestFocus() }
    }

    toDelete?.let { s ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = QCard,
            title = { Text("حذف سورة ${s.name}؟", color = QGold) },
            text = { Text("سيُحذف الملف الصوتي من الجهاز ويمكنك تحميله لاحقاً.", color = QGoldLight) },
            confirmButton = {
                TextButton(onClick = { vm.delete(s.number); toDelete = null }) { Text("حذف", color = QError) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("إلغاء", color = QGold) }
            },
        )
    }
}

@Composable
private fun Header() {
    val isTv = LocalIsTv.current
    Column(
        Modifier.fillMaxWidth().padding(top = if (isTv) 20.dp else 10.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OrnamentLine()
        Spacer(Modifier.height(8.dp))
        Text(
            if (SurahCatalog.IS_SINGLE) "سورة ${SurahCatalog.name(SurahCatalog.NUMBERS.first())}" else "القرآن الكريم",
            color = QGold,
            fontSize = if (isTv) 52.sp else 38.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "بصوت ${SurahCatalog.RECITER_NAME}",
            color = QGoldLight,
            fontSize = if (isTv) 26.sp else 19.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(if (SurahCatalog.IS_SINGLE) "السورة كاملة – ٢٨٦ آية" else "المصحف المرتّل كاملاً – ١١٤ سورة", color = QMuted, fontSize = if (isTv) 18.sp else 13.sp)
        Spacer(Modifier.height(8.dp))
        OrnamentLine()
    }
}

@Composable
private fun LibraryActions(
    downloadedCount: Int,
    total: Int,
    downloading: Boolean,
    onDownloadAll: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalIsTv.current
    val allDone = downloadedCount >= total
    val button: @Composable () -> Unit = {
        GoldButton(
            text = when {
                downloading -> "إيقاف التحميل"
                allDone -> if (SurahCatalog.IS_SINGLE) "السورة محمّلة" else "جميع السور محمّلة"
                downloadedCount > 0 -> "استكمال تحميل جميع السور"
                else -> if (SurahCatalog.IS_SINGLE) "تحميل السورة" else "تحميل جميع السور"
            },
            icon = when {
                downloading -> Icons.Filled.Stop
                allDone -> Icons.Filled.CheckCircle
                else -> Icons.Filled.CloudDownload
            },
            onClick = if (downloading) onCancel else onDownloadAll,
            modifier = modifier,
        )
    }
    val status: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Text(
                if (SurahCatalog.IS_SINGLE) "المحمّل: $downloadedCount من $total" else "المحمّل: $downloadedCount من $total سورة",
                color = QGold, fontWeight = FontWeight.Bold, fontSize = if (isTv) 20.sp else 15.sp,
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { if (total > 0) downloadedCount / total.toFloat() else 0f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = QGold,
                trackColor = QGold.copy(alpha = 0.18f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (allDone) (if (SurahCatalog.IS_SINGLE) "✓ السورة على جهازك – تعمل دون إنترنت" else "✓ المصحف كامل على جهازك – يعمل دون إنترنت")
                else "حمّل السور مرة واحدة ثم استمع دون إنترنت نهائياً",
                color = if (allDone) QOk else QMuted,
                fontSize = if (isTv) 16.sp else 12.sp,
            )
        }
    }
    if (isTv) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            button()
            status(Modifier.weight(1f))
        }
    } else {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            status(Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            button()
        }
    }
}

@Composable
private fun SurahCard(
    s: SurahEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onSecondary: () -> Unit,
) {
    val isTv = LocalIsTv.current
    val shape = RoundedCornerShape(18.dp)
    val bg = if (isCurrent) Brush.horizontalGradient(listOf(QGreen, QGoldDark.copy(alpha = 0.45f)))
    else SolidColor(QCard.copy(alpha = 0.92f))
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (isTv) 116.dp else 92.dp)
            .focusFrame(shape, highlighted = isCurrent)
            .clip(shape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StarBadge(s.number, if (isTv) 66.dp else 54.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "سورة ${s.name}",
                color = QGoldLight,
                fontSize = if (isTv) 23.sp else 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            StatusLine(s, isPlaying)
        }
        Spacer(Modifier.width(8.dp))
        SecondaryAction(s, onSecondary)
    }
}

@Composable
private fun StatusLine(s: SurahEntity, isPlaying: Boolean) {
    val isTv = LocalIsTv.current
    val fs = if (isTv) 16.sp else 13.sp
    when (s.status) {
        DownloadStatus.DOWNLOADED -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (isPlaying) Icons.Filled.GraphicEq else Icons.Filled.CheckCircle,
                contentDescription = null, tint = if (isPlaying) QGold else QOk,
                modifier = Modifier.size(if (isTv) 20.dp else 16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                buildString {
                    append(formatDuration(s.durationMs))
                    if (s.totalBytes > 0) append("  •  ").append(formatSize(s.totalBytes))
                    if (isPlaying) append("  •  يُتلى الآن")
                },
                color = QMuted, fontSize = fs, maxLines = 1,
            )
        }
        DownloadStatus.DOWNLOADING -> Column {
            Text("جارٍ التحميل ${(s.progress * 100).roundToInt()}%", color = QGold, fontSize = fs)
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { s.progress },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = QGold,
                trackColor = QGold.copy(alpha = 0.18f),
            )
        }
        DownloadStatus.QUEUED -> Text("في قائمة الانتظار…", color = QMuted, fontSize = fs)
        DownloadStatus.FAILED -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.ErrorOutline, null, tint = QError, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("تعذّر التحميل – اضغط لإعادة المحاولة", color = QError, fontSize = fs, maxLines = 1)
        }
        else -> Text(
            if (s.bytesDownloaded > 0 && s.totalBytes > 0)
                "تحميل جزئي ${(s.progress * 100).roundToInt()}% – اضغط للاستكمال"
            else "غير محمّلة – اضغط للتحميل",
            color = QMuted, fontSize = fs, maxLines = 1,
        )
    }
}

@Composable
private fun SecondaryAction(s: SurahEntity, onClick: () -> Unit) {
    val isTv = LocalIsTv.current
    val size = if (isTv) 52.dp else 40.dp
    when (s.status) {
        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED ->
            CircularProgressIndicator(
                modifier = Modifier.size(size * 0.6f),
                color = QGold, strokeWidth = 2.dp,
            )
        else -> Box(
            Modifier
                .size(size)
                .focusFrame(CircleShape)
                .clip(CircleShape)
                .background(QBlack.copy(alpha = 0.35f))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (s.isDownloaded) Icons.Outlined.Delete else Icons.Filled.Download,
                contentDescription = if (s.isDownloaded) "حذف" else "تحميل",
                tint = if (s.isDownloaded) QMuted else QGold,
                modifier = Modifier.size(size * 0.55f),
            )
        }
    }
}

@Composable
private fun PlayerPanel(state: PlayerUiState, vm: MainViewModel) {
    val isTv = LocalIsTv.current
    val number = state.currentNumber ?: return
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(1L)

    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(QDeepGreen, QBlack)))
            .padding(horizontal = if (isTv) 48.dp else 16.dp, vertical = if (isTv) 16.dp else 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StarBadge(number, if (isTv) 60.dp else 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "سورة ${SurahCatalog.name(number)}",
                    color = QGold, fontWeight = FontWeight.Bold, fontSize = if (isTv) 26.sp else 19.sp,
                )
                Text(SurahCatalog.RECITER_NAME, color = QGoldLight, fontSize = if (isTv) 17.sp else 13.sp)
            }
            Text(
                when (state.repeatMode) {
                    Player.REPEAT_MODE_ONE -> "تكرار السورة"
                    Player.REPEAT_MODE_ALL -> "تكرار جميع السور"
                    else -> "تشغيل متسلسل"
                },
                color = QMuted, fontSize = if (isTv) 16.sp else 12.sp,
            )
        }

        Slider(
            value = dragging ?: (state.positionMs.toFloat() / duration).coerceIn(0f, 1f),
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { vm.seekTo((it * duration).toLong()) }
                dragging = null
            },
            // On TV the bar is display-only; seeking is done with the ±10 s buttons.
            modifier = Modifier.fillMaxWidth().focusProperties { canFocus = !isTv },
            colors = SliderDefaults.colors(
                thumbColor = QGold,
                activeTrackColor = QGold,
                inactiveTrackColor = QGold.copy(alpha = 0.22f),
            ),
        )
        Row(Modifier.fillMaxWidth()) {
            Text(formatDuration(state.positionMs), color = QMuted, fontSize = if (isTv) 15.sp else 12.sp)
            Spacer(Modifier.weight(1f))
            Text(formatDuration(state.durationMs), color = QMuted, fontSize = if (isTv) 15.sp else 12.sp)
        }
        Spacer(Modifier.height(6.dp))

        // Transport controls keep the universal left-to-right media layout.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 22.dp else 6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.Bottom,
            ) {
                ControlButton(
                    icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    label = when (state.repeatMode) {
                        Player.REPEAT_MODE_ONE -> "السورة"
                        Player.REPEAT_MODE_ALL -> "الكل"
                        else -> "تكرار"
                    },
                    onClick = vm::cycleRepeat,
                    active = state.repeatMode != Player.REPEAT_MODE_OFF,
                )
                ControlButton(Icons.Filled.SkipPrevious, "السابقة", vm::previous)
                ControlButton(Icons.Filled.Replay10, "-10 ث", vm::seekBack)
                ControlButton(
                    icon = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    label = if (state.isPlaying) "إيقاف مؤقت" else "تشغيل",
                    onClick = vm::togglePlay,
                    primary = true,
                )
                ControlButton(Icons.Filled.Forward10, "+10 ث", vm::seekForward)
                ControlButton(Icons.Filled.SkipNext, "التالية", vm::next)
                ControlButton(Icons.Filled.Stop, "إنهاء", vm::stop)
            }
        }
    }
}

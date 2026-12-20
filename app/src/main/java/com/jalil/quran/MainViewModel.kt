package com.jalil.quran

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.work.WorkManager
import com.google.common.util.concurrent.ListenableFuture
import com.jalil.quran.data.AyahData
import com.jalil.quran.data.AyahRepository
import com.jalil.quran.data.DownloadStatus
import com.jalil.quran.data.SurahEntity
import com.jalil.quran.data.isDownloaded
import com.jalil.quran.download.DownloadScheduler
import com.jalil.quran.player.PlaybackService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val currentNumber: Int? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as QuranApp).repository

    val surahs: StateFlow<List<SurahEntity>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val isDownloading: StateFlow<Boolean> = WorkManager.getInstance(app)
        .getWorkInfosByTagFlow(DownloadScheduler.TAG)
        .map { list -> list.any { !it.state.isFinished } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _player = MutableStateFlow(PlayerUiState())
    val player: StateFlow<PlayerUiState> = _player.asStateFlow()

    private val _ayah = MutableStateFlow<AyahData?>(null)
    /** Ayah texts + timings of the surah being played (null if its text isn't bundled). */
    val ayah: StateFlow<AyahData?> = _ayah.asStateFlow()
    private var ayahKey: Pair<Int, Boolean>? = null
    private val hasText = HashMap<Int, Boolean>()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh()
    }

    init {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener({
            controller = runCatching { future.get() }.getOrNull()?.also { it.addListener(listener) }
            refresh()
        }, ContextCompat.getMainExecutor(app))

        // Position ticker for the progress bar.
        viewModelScope.launch {
            while (isActive) {
                refresh()
                delay(200)
            }
        }
        // Keep the playlist in sync with newly downloaded / deleted surahs.
        viewModelScope.launch {
            surahs.collect { syncPlaylist(it) }
        }
    }

    // ---------- Library actions ----------

    fun onSurahClicked(s: SurahEntity) {
        when {
            s.isDownloaded -> play(s.number)
            s.status == DownloadStatus.QUEUED || s.status == DownloadStatus.DOWNLOADING -> Unit
            else -> DownloadScheduler.downloadOne(getApplication(), s.number)
        }
    }

    fun download(number: Int) = DownloadScheduler.downloadOne(getApplication(), number)
    fun downloadAll() = DownloadScheduler.downloadAll(getApplication())
    fun cancelDownloads() = DownloadScheduler.cancelAll(getApplication())

    fun delete(number: Int) {
        viewModelScope.launch { repo.delete(number) }
    }

    // ---------- Playback ----------

    private fun downloadedNumbers(list: List<SurahEntity> = surahs.value) =
        list.filter { it.isDownloaded }.map { it.number }

    private fun itemFor(number: Int) = MediaItem.Builder().setMediaId(number.toString()).build()

    fun play(number: Int) {
        val c = controller ?: return
        val playlist = downloadedNumbers()
        val index = playlist.indexOf(number)
        if (index < 0) return
        c.setMediaItems(playlist.map(::itemFor), index, 0L)
        c.prepare()
        c.play()
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0, 0L)
            c.prepare()
            c.play()
        }
    }

    fun next() { controller?.takeIf { it.hasNextMediaItem() }?.seekToNextMediaItem() }
    fun previous() {
        val c = controller ?: return
        if (c.hasPreviousMediaItem()) c.seekToPreviousMediaItem() else c.seekTo(0L)
    }
    fun seekForward() { controller?.seekForward() }
    fun seekBack() { controller?.seekBack() }
    fun seekTo(ms: Long) { controller?.seekTo(ms) }

    /** Sequential (off) → repeat surah (one) → repeat all → sequential. */
    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
        refresh()
    }

    fun stop() {
        controller?.run { stop(); clearMediaItems() }
        refresh()
    }

    private fun syncPlaylist(list: List<SurahEntity>) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        val wanted = downloadedNumbers(list).toSet()
        // remove deleted surahs (iterate backwards so indexes stay valid)
        for (i in c.mediaItemCount - 1 downTo 0) {
            val n = c.getMediaItemAt(i).mediaId.toIntOrNull()
            if (n == null || n !in wanted) c.removeMediaItem(i)
        }
        // insert newly downloaded surahs at their Mushaf position
        val present = (0 until c.mediaItemCount).mapNotNull { c.getMediaItemAt(it).mediaId.toIntOrNull() }.toMutableList()
        for (n in wanted.sorted()) {
            if (n in present) continue
            val at = present.count { it < n }
            c.addMediaItem(at, itemFor(n))
            present.add(at, n)
        }
    }

    private fun refresh() {
        val c = controller ?: return
        val duration = c.duration
        _player.value = PlayerUiState(
            currentNumber = c.currentMediaItem?.mediaId?.toIntOrNull(),
            isPlaying = c.isPlaying,
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = if (duration == C.TIME_UNSET) 0L else duration,
            repeatMode = c.repeatMode,
        )
        updateAyahData(_player.value)
    }

    /** Loads ayah text/timings when the surah changes, and again once its duration is known. */
    private fun updateAyahData(p: PlayerUiState) {
        val n = p.currentNumber
        if (n == null || !hasText.getOrPut(n) { AyahRepository.hasText(getApplication(), n) }) {
            ayahKey = null; _ayah.value = null; return
        }
        if (p.durationMs <= 0) return  // wait until the duration is known
        val key = n to true
        if (key == ayahKey) return
        ayahKey = key
        if (_ayah.value?.surah != n) _ayah.value = null
        val duration = p.durationMs
        viewModelScope.launch {
            val data = AyahRepository.load(getApplication(), n, duration)
            if (ayahKey == key) _ayah.value = data
        }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}

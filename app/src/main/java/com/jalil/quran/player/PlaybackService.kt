package com.jalil.quran.player

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.jalil.quran.MainActivity
import com.jalil.quran.QuranApp
import com.jalil.quran.data.SurahCatalog

/**
 * Background playback (screen off, app in background, TV screensaver) with a media
 * notification and remote / headset / TV media-key support through MediaSession.
 *
 * Only LOCAL files are ever played: controllers send a surah number as mediaId and the
 * service maps it to the file stored on the device. Nothing is streamed.
 */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setSeekBackIncrementMs(SEEK_MS)
            .setSeekForwardIncrementMs(SEEK_MS)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(LocalOnlyCallback())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /**
     * Keep the service in the foreground whenever the user wants playback (not only while
     * audio is actually flowing), so leaving the app / a short buffering or focus pause
     * never lets the system stop the service and the recitation.
     */
    @androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        super.onUpdateNotification(session, startInForegroundRequired || session.player.playWhenReady)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private fun localItem(number: Int): MediaItem? {
        val file = (application as QuranApp).repository.fileFor(number)
        if (!file.exists()) return null
        return MediaItem.Builder()
            .setMediaId(number.toString())
            .setUri(Uri.fromFile(file))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("سورة ${SurahCatalog.name(number)}")
                    .setArtist(SurahCatalog.RECITER_NAME)
                    .setAlbumTitle("القرآن الكريم")
                    .setTrackNumber(number)
                    .setTotalTrackCount(SurahCatalog.COUNT)
                    .build()
            )
            .build()
    }

    private inner class LocalOnlyCallback : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems
                .mapNotNull { it.mediaId.toIntOrNull()?.let(::localItem) }
                .toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }

    companion object {
        const val SEEK_MS = 10_000L
    }
}

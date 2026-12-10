package com.jalil.quran.data

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.work.WorkManager
import com.jalil.quran.download.DownloadScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Single source of truth for the surah library. Audio files live in the app's
 * private internal storage (filesDir/audio) so they survive restarts and reboots
 * and are removed only if the app is uninstalled or the user deletes them.
 */
class SurahRepository(private val context: Context, val dao: SurahDao) {

    val audioDir: File = File(context.filesDir, "audio").apply { mkdirs() }

    fun fileFor(number: Int): File = File(audioDir, SurahCatalog.fileName(number))
    fun partFileFor(number: Int): File = File(audioDir, SurahCatalog.fileName(number) + ".part")

    fun observeAll(): Flow<List<SurahEntity>> = dao.observeAll()

    suspend fun ensureSeeded() {
        if (dao.count() < SurahCatalog.COUNT) {
            dao.insertAll((1..SurahCatalog.COUNT).map { SurahEntity(it, SurahCatalog.name(it)) })
        }
    }

    /** Brings the database in line with what is actually on disk (after crash, reboot, kill…). */
    suspend fun reconcile() = withContext(Dispatchers.IO) {
        val workActive = runCatching {
            WorkManager.getInstance(context)
                .getWorkInfosByTagFlow(DownloadScheduler.TAG).first()
                .any { !it.state.isFinished }
        }.getOrDefault(false)

        for (s in dao.getAll()) {
            val f = fileFor(s.number)
            if (f.exists() && f.length() > 0) {
                if (!s.isDownloaded || s.durationMs <= 0L) {
                    dao.markDownloaded(s.number, f.absolutePath, readDurationMs(f), f.length())
                }
            } else {
                if (s.isDownloaded) {
                    dao.markNotDownloaded(s.number)
                } else if (!workActive &&
                    (s.status == DownloadStatus.QUEUED || s.status == DownloadStatus.DOWNLOADING)
                ) {
                    val part = partFileFor(s.number)
                    dao.setProgress(
                        s.number, DownloadStatus.NOT_DOWNLOADED,
                        if (part.exists()) part.length() else 0L, s.totalBytes,
                    )
                }
            }
        }
    }

    suspend fun delete(number: Int) = withContext(Dispatchers.IO) {
        fileFor(number).delete()
        partFileFor(number).delete()
        dao.markNotDownloaded(number)
    }

    companion object {
        fun readDurationMs(file: File): Long = try {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(file.absolutePath)
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                r.release()
            }
        } catch (e: Exception) {
            0L
        }
    }
}

package com.jalil.quran.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.jalil.quran.QuranApp
import com.jalil.quran.R
import com.jalil.quran.data.DownloadStatus
import com.jalil.quran.data.SurahCatalog
import com.jalil.quran.data.SurahRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val repo: SurahRepository get() = (applicationContext as QuranApp).repository

    override suspend fun doWork(): Result {
        val numbers = inputData.getIntArray(DownloadScheduler.KEY_SURAHS)?.toList()
            ?: (1..SurahCatalog.COUNT).toList()
        repo.ensureSeeded()

        val pending = numbers.filter { repo.dao.get(it)?.status != DownloadStatus.DOWNLOADED }
        if (pending.isEmpty()) return Result.success()
        pending.forEach { repo.dao.setStatus(it, DownloadStatus.QUEUED) }

        val base = ServerResolver.resolve(applicationContext)
        var failures = 0
        try {
            pending.forEachIndexed { index, number ->
                coroutineContext.ensureActive()
                showProgress(index, pending.size, number)
                try {
                    download(base, number)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: NotFoundException) {
                    ServerResolver.invalidate(applicationContext)
                    repo.dao.setStatus(number, DownloadStatus.FAILED)
                    failures++
                } catch (e: Exception) {
                    // Partial data is kept in the .part file; the next attempt resumes from it.
                    repo.dao.setStatus(number, DownloadStatus.FAILED)
                    failures++
                }
            }
        } finally {
            withContext(NonCancellable) {
                // Anything still marked as queued/downloading was interrupted (e.g. user cancelled).
                for (n in pending) {
                    val s = repo.dao.get(n) ?: continue
                    if (s.status == DownloadStatus.QUEUED || s.status == DownloadStatus.DOWNLOADING) {
                        val part = repo.partFileFor(n)
                        repo.dao.setProgress(
                            n, DownloadStatus.NOT_DOWNLOADED,
                            if (part.exists()) part.length() else 0L, s.totalBytes,
                        )
                    }
                }
            }
        }
        return when {
            failures == 0 -> Result.success()
            runAttemptCount < MAX_ATTEMPTS -> Result.retry()
            else -> Result.failure()
        }
    }

    private class NotFoundException(msg: String) : IOException(msg)

    private suspend fun download(base: String, number: Int) {
        val lock = locks.getOrPut(number) { Mutex() }
        lock.withLock {
            if (repo.dao.get(number)?.status == DownloadStatus.DOWNLOADED) return
            withContext(Dispatchers.IO) { transfer(base, number) }
        }
    }

    private suspend fun transfer(base: String, number: Int) {
        val part = repo.partFileFor(number)
        val dest = repo.fileFor(number)
        var existing = if (part.exists()) part.length() else 0L

        val conn = (URL(base + SurahCatalog.fileName(number)).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "JalilQuran/1.0 (Android)")
            if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
        }
        try {
            val code = conn.responseCode
            val append = when (code) {
                HttpURLConnection.HTTP_PARTIAL -> true
                HttpURLConnection.HTTP_OK -> { existing = 0L; false }
                416 -> {
                    // Requested range not satisfiable: the .part file is already complete.
                    if (existing > 0) { finish(number); return } else throw IOException("HTTP 416")
                }
                HttpURLConnection.HTTP_NOT_FOUND -> throw NotFoundException("HTTP 404")
                else -> throw IOException("HTTP $code")
            }
            val type = conn.contentType.orEmpty()
            if (type.contains("text/html", ignoreCase = true)) throw IOException("Unexpected content: $type")

            val length = conn.contentLengthLong
            val total = if (length > 0) existing + length else 0L
            repo.dao.setProgress(number, DownloadStatus.DOWNLOADING, existing, total)

            var done = existing
            conn.inputStream.use { input ->
                FileOutputStream(part, append).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var lastReported = done
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        done += read
                        if (done - lastReported >= 256 * 1024) {
                            repo.dao.setProgress(number, DownloadStatus.DOWNLOADING, done, total)
                            lastReported = done
                        }
                    }
                }
            }
            if (total > 0 && done < total) throw IOException("Connection closed early ($done/$total)")
            finish(number)
        } finally {
            conn.disconnect()
        }
        check(dest.exists())
    }

    private suspend fun finish(number: Int) {
        val part = repo.partFileFor(number)
        val dest = repo.fileFor(number)
        if (part.length() < 8 * 1024) {
            part.delete()
            throw IOException("File too small")
        }
        dest.delete()
        if (!part.renameTo(dest)) throw IOException("Rename failed")
        val duration = SurahRepository.readDurationMs(dest)
        if (duration <= 0L) {
            // Not a playable audio file – discard so it can be downloaded again cleanly.
            dest.delete()
            throw IOException("Downloaded file is not playable")
        }
        repo.dao.markDownloaded(number, dest.absolutePath, duration, dest.length())
    }

    private suspend fun showProgress(index: Int, count: Int, number: Int) {
        try {
            setForeground(foregroundInfo(index, count, number))
        } catch (e: Exception) {
            // Foreground start can be refused when the app is in the background (Android 12+);
            // the work still runs, just without the ongoing notification.
        }
    }

    private fun foregroundInfo(index: Int, count: Int, number: Int): ForegroundInfo {
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "تحميل السور", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_quran)
            .setContentTitle("تحميل القرآن الكريم – خالد الجليل")
            .setContentText("سورة ${SurahCatalog.name(number)} (${index + 1} من $count)")
            .setProgress(count, index, false)
            .setOngoing(true)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL = "downloads"
        private const val NOTIFICATION_ID = 1001
        private const val MAX_ATTEMPTS = 8
        private val locks = ConcurrentHashMap<Int, Mutex>()
    }
}

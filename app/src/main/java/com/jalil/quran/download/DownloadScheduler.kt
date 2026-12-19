package com.jalil.quran.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.jalil.quran.data.SurahCatalog
import java.util.concurrent.TimeUnit

object DownloadScheduler {
    const val TAG = "surah_download"
    const val KEY_SURAHS = "surahs"

    fun downloadAll(context: Context) =
        enqueue(context, "download_all", SurahCatalog.NUMBERS)

    fun downloadOne(context: Context, number: Int) =
        enqueue(context, "download_$number", listOf(number))

    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
    }

    private fun enqueue(context: Context, uniqueName: String, numbers: List<Int>) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(KEY_SURAHS to numbers.toIntArray()))
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            // If the connection drops, WorkManager retries and the download resumes (HTTP Range).
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, request)
    }
}

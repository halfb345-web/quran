package com.jalil.quran

import android.app.Application
import com.jalil.quran.data.QuranDatabase
import com.jalil.quran.data.SurahRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class QuranApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: QuranDatabase by lazy { QuranDatabase.build(this) }
    val repository: SurahRepository by lazy { SurahRepository(this, database.surahDao()) }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            repository.ensureSeeded()
            repository.reconcile()
        }
    }
}

package com.abdul3ziz.downloader

import android.app.Application
import androidx.room.Room
import com.abdul3ziz.downloader.data.AppDatabase
import com.abdul3ziz.downloader.data.SettingsStore
import com.abdul3ziz.downloader.engine.DownloadService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        db = Room.databaseBuilder(this, AppDatabase::class.java, "downloads.db")
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3).build()
        settings = SettingsStore(this)
        DownloadService.createChannel(this)
        // Restore state after process death: anything left RUNNING was interrupted.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { com.abdul3ziz.downloader.engine.CookieStore.purgeAnonymous(this@App) }
            db.downloads().markInterruptedAsPaused()
        }
    }

    companion object {
        lateinit var instance: App
            private set
        lateinit var db: AppDatabase
            private set
        lateinit var settings: SettingsStore
            private set
    }
}

package com.example

import android.app.Application
import com.example.data.downloader.DownloadManager
import com.example.data.local.AppDatabase
import com.example.data.network.EpisodeExtractor
import com.example.data.overlay.OverlayHelper
import com.example.data.repository.SettingsRepository

class EpisodeDownloaderApp : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var downloadManager: DownloadManager
        private set

    lateinit var episodeExtractor: EpisodeExtractor
        private set

    lateinit var overlayHelper: OverlayHelper
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        try {
            val locale = java.util.Locale.forLanguageTag("ar")
            java.util.Locale.setDefault(locale)
            val config = resources.configuration
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            @Suppress("DEPRECATION")
            resources.updateConfiguration(config, resources.displayMetrics)
        } catch (_: Exception) {}

        database = AppDatabase.getDatabase(this)
        settingsRepository = SettingsRepository(this)
        downloadManager = DownloadManager(this, database.downloadDao(), settingsRepository)
        episodeExtractor = EpisodeExtractor()
        overlayHelper = OverlayHelper(this)
    }

    companion object {
        lateinit var instance: EpisodeDownloaderApp
            private set
    }
}

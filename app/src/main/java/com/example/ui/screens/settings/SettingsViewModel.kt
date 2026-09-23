package com.example.ui.screens.settings

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.example.EpisodeDownloaderApp
import com.example.data.model.AppSettings
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as EpisodeDownloaderApp
    private val repo = app.settingsRepository
    private val overlayHelper = app.overlayHelper

    val settings: StateFlow<AppSettings> = repo.settings

    fun setMaxConcurrentDownloads(count: Int) {
        repo.updateMaxConcurrentDownloads(count)
    }

    fun setWifiOnly(enabled: Boolean) {
        repo.updateWifiOnly(enabled)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        repo.updateNotificationsEnabled(enabled)
    }

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        repo.updateFloatingOverlayEnabled(enabled)
    }

    fun setLanguage(langCode: String) {
        repo.updateLanguage(langCode)
    }

    fun canDrawOverlays(): Boolean {
        return overlayHelper.canDrawOverlays()
    }

    fun openOverlaySettings(context: Context) {
        val intent = overlayHelper.getOverlayPermissionIntent()
        if (intent != null) {
            context.startActivity(intent)
        }
    }
}

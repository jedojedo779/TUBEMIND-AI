package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadSettings(): AppSettings {
        return AppSettings(
            maxConcurrentDownloads = prefs.getInt("max_concurrent_downloads", 2),
            wifiOnly = prefs.getBoolean("wifi_only", false),
            notificationsEnabled = prefs.getBoolean("notifications_enabled", true),
            floatingOverlayEnabled = prefs.getBoolean("floating_overlay_enabled", false),
            languageCode = prefs.getString("language_code", "ar") ?: "ar"
        )
    }

    fun updateMaxConcurrentDownloads(value: Int) {
        val clamped = value.coerceIn(1, 5)
        prefs.edit().putInt("max_concurrent_downloads", clamped).apply()
        _settings.value = _settings.value.copy(maxConcurrentDownloads = clamped)
    }

    fun updateWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean("wifi_only", enabled).apply()
        _settings.value = _settings.value.copy(wifiOnly = enabled)
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("notifications_enabled", enabled).apply()
        _settings.value = _settings.value.copy(notificationsEnabled = enabled)
    }

    fun updateFloatingOverlayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("floating_overlay_enabled", enabled).apply()
        _settings.value = _settings.value.copy(floatingOverlayEnabled = enabled)
    }

    fun updateLanguage(langCode: String) {
        prefs.edit().putString("language_code", langCode).apply()
        _settings.value = _settings.value.copy(languageCode = langCode)
    }
}

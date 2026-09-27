package com.example.data.model

data class EpisodeSource(
    val id: String,
    val name: String,
    val url: String,
    val type: SourceType = SourceType.DOWNLOAD,
    val isDirectDownload: Boolean = false,
    val requiresSubscription: Boolean = false,
    val requiresPurchase: Boolean = false,
    val description: String = ""
)

enum class SourceType {
    DOWNLOAD,
    STREAM,
    SUBSCRIPTION,
    RENT,
    BUY
}

data class Episode(
    val id: String,
    val episodeNumber: Int,
    val title: String,
    val seriesName: String,
    val seasonNumber: Int = 1,

    // المصدر الأساسي القديم — نحتفظ به للتوافق مع الكود الحالي
    val downloadUrl: String,

    // المصادر المتعددة الجديدة للحلقة
    val sources: List<EpisodeSource> = emptyList(),

    val fileSizeFormatted: String = "150 ميجابايت",
    val fileSizeBytes: Long = 150 * 1024 * 1024L,
    val duration: String = "24:00",
    val formatQuality: String = "1080p عالي الدقة",
    val isSelected: Boolean = true
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class AppSettings(
    val maxConcurrentDownloads: Int = 2,
    val wifiOnly: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val floatingOverlayEnabled: Boolean = false,
    val languageCode: String = "ar" // "ar" (default), "en", "system"
)

package com.example.data.model

enum class ArabicSubtitleStatus {
    VERIFIED,
    NOT_AVAILABLE,
    UNKNOWN
}

enum class ArabicEvidenceType {
    API_CAPTION_TRACK,
    SUBTITLE_FILE_METADATA,
    OFFICIAL_PROVIDER_INFO,
    API_NO_ARABIC_TRACK,
    PROVIDER_NO_ARABIC,
    SOURCE_UNREACHABLE,
    INSUFFICIENT_EVIDENCE
}

enum class ArabicConflictType {
    NO_CONFLICT,
    SAME_SOURCE_CONFLICT,
    DIFFERENT_SOURCE_RESULTS,
    STALE_EVIDENCE,
    IDENTITY_MISMATCH,
    TEMPORARY_PROVIDER_ERROR
}

enum class ArabicStatusTransitionReason {
    VERIFIED_BY_STRONG_POSITIVE_EVIDENCE,
    NOT_AVAILABLE_BY_STRONG_NEGATIVE_EVIDENCE,
    STRONG_CONFLICT,
    INSUFFICIENT_EVIDENCE,
    VERIFICATION_EXPIRED,
    SOURCE_UNREACHABLE
}

data class ArabicSubtitleVerificationRecord(
    val id: String,
    val mediaId: String,
    val episodeId: String? = null,
    val sourceId: String,
    val status: ArabicSubtitleStatus,
    val evidenceType: ArabicEvidenceType,
    val evidenceProvider: String,
    val evidenceId: String? = null,
    val evidenceUrl: String? = null,
    val languageCode: String? = null,
    val checkedAt: Long,
    val validForMillis: Long,
    val expiresAt: Long,
    val previousStatus: ArabicSubtitleStatus? = null,
    val transitionReason: ArabicStatusTransitionReason,
    val conflictType: ArabicConflictType =
        ArabicConflictType.NO_CONFLICT,
    val notes: String? = null
)

data class ArabicSubtitleInfo(
    val status: ArabicSubtitleStatus =
        ArabicSubtitleStatus.UNKNOWN,

    val languageCode: String? = null,

    val verificationSource: String? = null,

    val evidenceId: String? = null,

    val checkedAt: Long? = null,

    val expiresAt: Long? = null,

    val verificationHistory:
        List<ArabicSubtitleVerificationRecord> =
            emptyList()
)

data class EpisodeSource(
    val id: String,
    val name: String,
    val url: String,
    val type: SourceType = SourceType.DOWNLOAD,
    val isDirectDownload: Boolean = false,
    val requiresSubscription: Boolean = false,
    val requiresPurchase: Boolean = false,
    val description: String = "",

    val arabicSubtitle:
        ArabicSubtitleInfo =
            ArabicSubtitleInfo()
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

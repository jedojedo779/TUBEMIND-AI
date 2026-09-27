
package com.example.data.network

import com.example.data.model.Episode

/**
 * مصدر قانوني لملفات الفيديو.
 *
 * يمكن للمصدر إرجاع مصدر واحد أو عدة مصادر
 * للحلقة نفسها.
 */
interface VideoSourceProvider {

    /**
     * يبحث عن مصدر فيديو واحد للحلقة.
     *
     * هذه الدالة القديمة نحافظ عليها حتى لا
     * نكسر الأجزاء الحالية من التطبيق.
     */
    suspend fun findEpisodeSource(
        seriesName: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String
    ): Episode?

    /**
     * يبحث عن جميع مصادر الفيديو المتاحة للحلقة.
     *
     * في الوقت الحالي تستخدم الدالة القديمة
     * تلقائيًا، وبعد ذلك سنجعل كل Provider
     * قادرًا على إرجاع عدة مصادر حقيقية.
     */
    suspend fun findEpisodeSources(
        seriesName: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String
    ): List<Episode> {

        val source =
            findEpisodeSource(
                seriesName = seriesName,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                episodeTitle = episodeTitle
            )

        return if (source != null) {
            listOf(source)
        } else {
            emptyList()
        }
    }
}

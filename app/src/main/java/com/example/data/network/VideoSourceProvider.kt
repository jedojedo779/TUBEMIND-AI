
package com.example.data.network

import com.example.data.model.Episode

/**
 * مصدر قانوني لملفات الفيديو.
 *
 * TVmaze مسؤول عن معلومات المسلسل والحلقات،
 * وهذا الـProvider مسؤول فقط عن محاولة إيجاد
 * رابط فيديو قابل للتنزيل عندما يكون متاحًا قانونيًا.
 */
interface VideoSourceProvider {

    /**
     * يبحث عن مصدر فيديو لحلقة معينة.
     *
     * يرجع Episode يحتوي على downloadUrl حقيقي
     * عند العثور على مصدر صالح، أو null إذا لم يوجد.
     */
    suspend fun findEpisodeSource(
        seriesName: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String
    ): Episode?
}

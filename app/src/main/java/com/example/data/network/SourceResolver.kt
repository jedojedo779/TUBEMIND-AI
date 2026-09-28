package com.example.data.network

import com.example.data.model.ArabicSubtitleStatus
import com.example.data.model.Episode
import com.example.data.model.EpisodeSource

class SourceResolver(
    private val providers: List<VideoSourceProvider> = listOf(
        InternetArchiveVideoSourceProvider(),
        WikimediaCommonsVideoSourceProvider()
    )
) {

    suspend fun findSources(
        episode: Episode
    ): List<EpisodeSource> {

        val sources = mutableListOf<EpisodeSource>()

        for (provider in providers) {

            try {

                val results =
                    provider.findEpisodeSources(
                        seriesName = episode.seriesName,
                        seasonNumber = episode.seasonNumber,
                        episodeNumber = episode.episodeNumber,
                        episodeTitle = episode.title
                    )

                for (result in results) {

                    /*
                     * نحافظ على حالة الترجمة العربية
                     * التي أعادها الـProvider نفسه.
                     *
                     * لا نعيد فحصها بقائمة أدلة فارغة،
                     * لأن ذلك كان يحول VERIFIED إلى UNKNOWN.
                     */
                    sources.addAll(
                        result.sources
                    )

                    /*
                     * توافق مع الـProviders القديمة
                     * التي قد تعيد downloadUrl فقط.
                     *
                     * هذا المصدر لا يملك دليلًا عربيًا،
                     * لذلك تبقى الحالة الافتراضية UNKNOWN.
                     */
                    if (
                        result.downloadUrl.isNotBlank() &&
                        result.sources.isEmpty()
                    ) {

                        sources.add(
                            EpisodeSource(
                                id =
                                    "${provider::class.simpleName}_${result.id}",

                                name =
                                    provider::class.simpleName
                                        ?: "مصدر تنزيل",

                                url =
                                    result.downloadUrl,

                                isDirectDownload =
                                    true,

                                description =
                                    "تنزيل مباشر من مصدر قانوني"
                            )
                        )
                    }
                }

            } catch (_: Exception) {
                // ننتقل للمصدر التالي
            }
        }

        /*
         * لا نعرض إلا المصادر التي لديها رابط صالح
         * وحالة ترجمة عربية مؤكدة.
         *
         * المطلوب في Batchy:
         * VERIFIED فقط.
         */
        return sources
            .filter {
                it.url.isNotBlank() &&
                    it.arabicSubtitle.status ==
                        ArabicSubtitleStatus.VERIFIED
            }
            .distinctBy { it.url }
    }
}

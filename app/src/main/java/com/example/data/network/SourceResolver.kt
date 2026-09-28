package com.example.data.network

import com.example.data.model.ArabicSubtitleInfo
import com.example.data.model.Episode
import com.example.data.model.EpisodeSource

class SourceResolver(
    private val providers: List<VideoSourceProvider> = listOf(
        InternetArchiveVideoSourceProvider(),
        WikimediaCommonsVideoSourceProvider()
    ),
    private val arabicSubtitleVerifier: ArabicSubtitleVerifier =
        ArabicSubtitleVerifier()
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

                    sources.addAll(
                        result.sources.map { source ->
                            verifyArabicStatus(
                                source = source,
                                episode = episode
                            )
                        }
                    )

                    if (
                        result.downloadUrl.isNotBlank() &&
                        result.sources.isEmpty()
                    ) {

                        val source =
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

                        sources.add(
                            verifyArabicStatus(
                                source = source,
                                episode = episode
                            )
                        )
                    }
                }

            } catch (_: Exception) {
                // ننتقل للمصدر التالي
            }
        }

        return sources
            .filter { it.url.isNotBlank() }
            .distinctBy { it.url }
    }

    private fun verifyArabicStatus(
        source: EpisodeSource,
        episode: Episode
    ): EpisodeSource {

        /*
         * في هذه المرحلة لا يوجد Provider يرسل دليلًا
         * حقيقيًا عن وجود ترجمة عربية.
         *
         * لذلك نبدأ بالحالة UNKNOWN.
         *
         * لن نضع VERIFIED إلا عندما يصل دليل فعلي
         * مرتبط بنفس المصدر/الفيديو.
         */

        val decision =
            arabicSubtitleVerifier.verify(
                evidence = emptyList()
            )

        val arabicInfo =
            ArabicSubtitleInfo(
                status =
                    when (decision.status) {

                        ArabicSubtitleStatus.VERIFIED ->
                            com.example.data.model.ArabicSubtitleStatus.VERIFIED

                        ArabicSubtitleStatus.NOT_AVAILABLE ->
                            com.example.data.model.ArabicSubtitleStatus.NOT_AVAILABLE

                        ArabicSubtitleStatus.UNKNOWN ->
                            com.example.data.model.ArabicSubtitleStatus.UNKNOWN
                    },

                verificationSource =
                    "ArabicSubtitleVerifier",

                checkedAt =
                    System.currentTimeMillis()
            )

        return source.copy(
            arabicSubtitle = arabicInfo
        )
    }
}

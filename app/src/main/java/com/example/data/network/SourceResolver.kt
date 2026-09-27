package com.example.data.network

import com.example.data.model.Episode
import com.example.data.model.EpisodeSource
import com.example.data.model.SourceType

class SourceResolver(
    private val providers: List<VideoSourceProvider> = listOf(
        InternetArchiveVideoSourceProvider()
    )
) {

    suspend fun findSources(
        episode: Episode
    ): List<EpisodeSource> {

        val sources = mutableListOf<EpisodeSource>()

        for (provider in providers) {

            try {

                val result =
                    provider.findEpisodeSource(
                        seriesName = episode.seriesName,
                        seasonNumber = episode.seasonNumber,
                        episodeNumber = episode.episodeNumber,
                        episodeTitle = episode.title
                    )

                if (result != null &&
                    result.downloadUrl.isNotBlank()
                ) {

                    sources.add(
                        EpisodeSource(
                            id =
                                "${provider::class.simpleName}_${episode.id}",

                            name =
                                provider::class.simpleName
                                    ?: "مصدر تنزيل",

                            url =
                                result.downloadUrl,

                            type =
                                SourceType.DOWNLOAD,

                            isDirectDownload =
                                true,

                            requiresSubscription =
                                false,

                            requiresPurchase =
                                false,

                            description =
                                "تنزيل مباشر من مصدر قانوني"
                        )
                    )
                }

            } catch (_: Exception) {
                // ننتقل للمصدر التالي
            }
        }

        return sources.distinctBy { it.url }
    }
}

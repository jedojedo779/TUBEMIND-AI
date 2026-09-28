package com.example.data.network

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

                    sources.addAll(
                        result.sources
                    )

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

        return sources
            .filter { it.url.isNotBlank() }
            .distinctBy { it.url }
    }
}

package com.example.data.network

import com.example.data.model.Episode
import com.example.data.model.EpisodeSource
import com.example.data.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

class InternetArchiveVideoSourceProvider(
    private val client: OkHttpClient = OkHttpClient()
) : VideoSourceProvider {

    override suspend fun findEpisodeSource(
        seriesName: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String
    ): Episode? {

        val sources =
            findEpisodeSources(
                seriesName = seriesName,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                episodeTitle = episodeTitle
            )

        return sources.firstOrNull()
    }

    override suspend fun findEpisodeSources(
        seriesName: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String
    ): List<Episode> = withContext(Dispatchers.IO) {

        try {

            val queries = buildList {

                add(
                    "\"${seriesName}\" \"S${
                        seasonNumber.toString().padStart(2, '0')
                    }E${
                        episodeNumber.toString().padStart(2, '0')
                    }\""
                )

                if (episodeTitle.isNotBlank()) {
                    add(
                        "\"${seriesName}\" \"${episodeTitle}\""
                    )
                }

                add(
                    "\"${seriesName}\" \"${episodeNumber}\""
                )
            }

            val results =
                mutableListOf<Episode>()

            val knownUrls =
                mutableSetOf<String>()

            for (query in queries) {

                val encodedQuery =
                    URLEncoder.encode(
                        "($query) AND mediatype:movies",
                        "UTF-8"
                    )

                val searchUrl =
                    "https://archive.org/advancedsearch.php" +
                            "?q=$encodedQuery" +
                            "&fl[]=identifier" +
                            "&fl[]=title" +
                            "&rows=20" +
                            "&output=json"

                val searchRequest =
                    Request.Builder()
                        .url(searchUrl)
                        .get()
                        .build()

                client.newCall(searchRequest)
                    .execute()
                    .use { response ->

                        if (!response.isSuccessful) {
                            return@use
                        }

                        val body =
                            response.body?.string()
                                ?: return@use

                        val searchJson =
                            JSONObject(body)

                        val responseObject =
                            searchJson.optJSONObject(
                                "response"
                            )
                                ?: return@use

                        val docs =
                            responseObject.optJSONArray(
                                "docs"
                            )
                                ?: return@use

                        for (i in 0 until docs.length()) {

                            val item =
                                docs.optJSONObject(i)
                                    ?: continue

                            val identifier =
                                item.optString(
                                    "identifier"
                                ).takeIf {
                                    it.isNotBlank()
                                }
                                    ?: continue

                            val metadataUrl =
                                "https://archive.org/metadata/$identifier"

                            val metadataRequest =
                                Request.Builder()
                                    .url(metadataUrl)
                                    .get()
                                    .build()

                            client.newCall(
                                metadataRequest
                            )
                                .execute()
                                .use { metadataResponse ->

                                    if (
                                        !metadataResponse.isSuccessful
                                    ) {
                                        return@use
                                    }

                                    val metadataBody =
                                        metadataResponse
                                            .body
                                            ?.string()
                                            ?: return@use

                                    val metadataJson =
                                        JSONObject(
                                            metadataBody
                                        )

                                    val rightsText =
                                        buildString {

                                            append(
                                                metadataJson.optString(
                                                    "rights",
                                                    ""
                                                )
                                            )

                                            append(" ")

                                            append(
                                                metadataJson.optString(
                                                    "licenseurl",
                                                    ""
                                                )
                                            )

                                            append(" ")

                                            append(
                                                metadataJson.optString(
                                                    "license",
                                                    ""
                                                )
                                            )
                                        }.lowercase()

                                    val hasOpenLicense =
                                        rightsText.contains(
                                            "creativecommons"
                                        ) ||
                                                rightsText.contains(
                                                    "creative commons"
                                                ) ||
                                                rightsText.contains(
                                                    "public domain"
                                                ) ||
                                                rightsText.contains(
                                                    "publicdomain"
                                                )

                                    if (!hasOpenLicense) {
                                        return@use
                                    }

                                    val files =
                                        metadataJson.optJSONArray(
                                            "files"
                                        )
                                            ?: return@use

                                    val itemTitle =
                                        item.optString(
                                            "title",
                                            ""
                                        )

                                    for (
                                        fileIndex in
                                        0 until files.length()
                                    ) {

                                        val file =
                                            files.optJSONObject(
                                                fileIndex
                                            )
                                                ?: continue

                                        val fileName =
                                            file.optString(
                                                "name",
                                                ""
                                            )

                                        if (
                                            !isSupportedVideo(
                                                fileName
                                            )
                                        ) {
                                            continue
                                        }

                                        if (
                                            !matchesEpisode(
                                                itemTitle =
                                                    itemTitle,
                                                fileName =
                                                    fileName,
                                                seriesName =
                                                    seriesName,
                                                seasonNumber =
                                                    seasonNumber,
                                                episodeNumber =
                                                    episodeNumber,
                                                episodeTitle =
                                                    episodeTitle
                                            )
                                        ) {
                                            continue
                                        }

                                        val downloadUrl =
                                            "https://archive.org/download/" +
                                                    "$identifier/" +
                                                    encodePath(
                                                        fileName
                                                    )

                                        if (
                                            !knownUrls.add(
                                                downloadUrl
                                            )
                                        ) {
                                            continue
                                        }

                                        val size =
                                            file.optString(
                                                "size",
                                                "0"
                                            )
                                                .toLongOrNull()
                                                ?: 0L

                                        val title =
                                            if (
                                                episodeTitle.isNotBlank()
                                            ) {
                                                episodeTitle
                                            } else {
                                                itemTitle.ifBlank {
                                                    fileName
                                                }
                                            }

                                        val sourceName =
                                            if (
                                                identifier.isNotBlank()
                                            ) {
                                                "Internet Archive — $identifier"
                                            } else {
                                                "Internet Archive"
                                            }

                                        results.add(
                                            Episode(
                                                id =
                                                    "ia_${identifier}_${episodeNumber}_${results.size}",

                                                episodeNumber =
                                                    episodeNumber,

                                                title =
                                                    title,

                                                seriesName =
                                                    seriesName,

                                                seasonNumber =
                                                    seasonNumber,

                                                downloadUrl =
                                                    downloadUrl,

                                                sources =
                                                    listOf(
                                                        EpisodeSource(
                                                            id =
                                                                "ia_source_${identifier}_${results.size}",

                                                            name =
                                                                sourceName,

                                                            url =
                                                                downloadUrl,

                                                            type =
                                                                SourceType.DOWNLOAD,

                                                            isDirectDownload =
                                                                true,

                                                            requiresSubscription =
                                                                false,

                                                            requiresPurchase =
                                                                false,

                                                            description =
                                                                "تنزيل مباشر من مادة مرخصة قانونيًا"
                                                        )
                                                    ),

                                                fileSizeFormatted =
                                                    formatFileSize(
                                                        size
                                                    ),

                                                fileSizeBytes =
                                                    size,

                                                duration =
                                                    "غير محدد",

                                                formatQuality =
                                                    "Internet Archive",

                                                isSelected =
                                                    true
                                            )
                                        )
                                    }
                                }
                        }
                    }
            }

            results.distinctBy {
                it.downloadUrl
            }

        } catch (_: Exception) {

            emptyList()
        }
    }

    private fun matchesEpisode(
        itemTitle: String,
        fileName: String,
        seriesName: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String
    ): Boolean {

        val combinedText =
            "$itemTitle $fileName".lowercase()

        val normalizedSeries =
            seriesName
                .lowercase()
                .replace(
                    Regex("[^\\p{L}\\p{N}]"),
                    " "
                )
                .trim()

        val seriesMatches =
            normalizedSeries.isBlank() ||
                    combinedText.contains(
                        normalizedSeries
                    ) ||
                    normalizedSeries
                        .split(" ")
                        .filter {
                            it.length >= 3
                        }
                        .any {
                            combinedText.contains(it)
                        }

        if (!seriesMatches) {
            return false
        }

        val seasonCode =
            "s${seasonNumber.toString().padStart(2, '0')}"

        val episodeCode =
            "e${episodeNumber.toString().padStart(2, '0')}"

        val seasonEpisodeCode =
            "$seasonCode$episodeCode"

        val hasStandardEpisodeCode =
            combinedText.contains(
                seasonEpisodeCode
            ) ||
                    combinedText.contains(
                        "${seasonNumber}x$episodeNumber"
                    )

        if (hasStandardEpisodeCode) {
            return true
        }

        if (episodeTitle.isNotBlank()) {

            val normalizedTitle =
                episodeTitle
                    .lowercase()
                    .trim()

            if (
                normalizedTitle.length >= 3 &&
                combinedText.contains(
                    normalizedTitle
                )
            ) {
                return true
            }
        }

        return false
    }

    private fun isSupportedVideo(
        fileName: String
    ): Boolean {

        val lower =
            fileName.lowercase()

        return lower.endsWith(".mp4") ||
                lower.endsWith(".mkv") ||
                lower.endsWith(".webm") ||
                lower.endsWith(".avi") ||
                lower.endsWith(".mov") ||
                lower.endsWith(".m4v")
    }

    private fun encodePath(
        fileName: String
    ): String {

        return fileName
            .split("/")
            .joinToString("/") {

                URLEncoder.encode(
                    it,
                    "UTF-8"
                ).replace(
                    "+",
                    "%20"
                )
            }
    }

    private fun formatFileSize(
        bytes: Long
    ): String {

        if (bytes <= 0L) {
            return "حجم غير معروف"
        }

        val mb =
            bytes /
                    (1024.0 * 1024.0)

        return if (mb < 1024) {

            String.format(
                "%.1f ميجابايت",
                mb
            )

        } else {

            val gb =
                mb / 1024.0

            String.format(
                "%.2f جيجابايت",
                gb
            )
        }
    }
}

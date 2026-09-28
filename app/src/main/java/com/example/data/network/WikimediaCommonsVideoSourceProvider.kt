package com.example.data.network

import com.example.data.model.Episode
import com.example.data.model.EpisodeSource
import com.example.data.model.SourceType
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class WikimediaCommonsVideoSourceProvider : VideoSourceProvider {

    private val client =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

    private val apiUrl =
        "https://commons.wikimedia.org/w/api.php"

    override suspend fun findEpisodeSource(
        seriesName: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String
    ): Episode? {

        return findEpisodeSources(
            seriesName = seriesName,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle
        ).firstOrNull()
    }

    override suspend fun findEpisodeSources(
        seriesName: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String
    ): List<Episode> {

        val query =
            "$seriesName $episodeTitle"

        val encodedQuery =
            URLEncoder.encode(query, "UTF-8")

        val url =
            "$apiUrl" +
                "?action=query" +
                "&format=json" +
                "&generator=search" +
                "&gsrsearch=$encodedQuery" +
                "&gsrnamespace=6" +
                "&gsrlimit=10" +
                "&prop=imageinfo" +
                "&iiprop=url%7Cmime%7Csize%7Cmediatype%7Cextmetadata"

        val request =
            Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Batchy/1.0 (Android app)"
                )
                .build()

        return try {

            client.newCall(request)
                .execute()
                .use { response ->

                    if (!response.isSuccessful) {
                        return emptyList()
                    }

                    val body =
                        response.body?.string()
                            ?: return emptyList()

                    parseResults(
                        body = body,
                        seriesName = seriesName,
                        seasonNumber = seasonNumber,
                        episodeNumber = episodeNumber,
                        episodeTitle = episodeTitle
                    )
                }

        } catch (_: Exception) {

            emptyList()
        }
    }

    private fun parseResults(
        body: String,
        seriesName: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String
    ): List<Episode> {

        val root =
            JSONObject(body)

        val queryObject =
            root.optJSONObject("query")
                ?: return emptyList()

        val pages =
            queryObject.optJSONObject("pages")
                ?: return emptyList()

        val results =
            mutableListOf<Episode>()

        val keys =
            pages.keys()

        while (keys.hasNext()) {

            val key =
                keys.next()

            val page =
                pages.optJSONObject(key)
                    ?: continue

            val title =
                page.optString("title")

            val imageInfo =
                page.optJSONArray("imageinfo")
                    ?: continue

            if (imageInfo.length() == 0) {
                continue
            }

            val info =
                imageInfo.optJSONObject(0)
                    ?: continue

            val mime =
                info.optString("mime")

            val mediaType =
                info.optString("mediatype")

            val fileUrl =
                info.optString("url")

            val size =
                info.optLong("size", 0L)

            if (fileUrl.isBlank()) {
                continue
            }

            if (!isVideoFile(mime, mediaType, title)) {
                continue
            }

            val source =
                EpisodeSource(
                    id =
                        "wikimedia_${key}",

                    name =
                        "Wikimedia Commons",

                    url =
                        fileUrl,

                    type =
                        SourceType.DOWNLOAD,

                    isDirectDownload =
                        true,

                    requiresSubscription =
                        false,

                    requiresPurchase =
                        false,

                    description =
                        "فيديو من Wikimedia Commons — تحقق من ترخيص الملف قبل الاستخدام"
                )

            results.add(
                Episode(
                    id =
                        "wikimedia_${key}",

                    episodeNumber =
                        episodeNumber,

                    title =
                        title.ifBlank {
                            episodeTitle
                        },

                    seriesName =
                        seriesName,

                    seasonNumber =
                        seasonNumber,

                    downloadUrl =
                        fileUrl,

                    sources =
                        listOf(source),

                    fileSizeFormatted =
                        formatFileSize(size),

                    fileSizeBytes =
                        size,

                    duration =
                        "غير معروف",

                    formatQuality =
                        mime.ifBlank {
                            "فيديو"
                        },

                    isSelected =
                        false
                )
            )
        }

        return results
            .distinctBy { it.downloadUrl }
    }

    private fun isVideoFile(
        mime: String,
        mediaType: String,
        title: String
    ): Boolean {

        if (mediaType.equals("VIDEO", ignoreCase = true)) {
            return true
        }

        if (mime.startsWith("video/", ignoreCase = true)) {
            return true
        }

        val lowerTitle =
            title.lowercase()

        return lowerTitle.endsWith(".mp4") ||
            lowerTitle.endsWith(".mkv") ||
            lowerTitle.endsWith(".webm") ||
            lowerTitle.endsWith(".avi") ||
            lowerTitle.endsWith(".mov") ||
            lowerTitle.endsWith(".m4v")
    }

    private fun formatFileSize(
        bytes: Long
    ): String {

        if (bytes <= 0) {
            return "الحجم غير معروف"
        }

        val megabytes =
            bytes / (1024.0 * 1024.0)

        return if (megabytes < 1024) {
            String.format(
                "%.1f ميجابايت",
                megabytes
            )
        } else {

            val gigabytes =
                megabytes / 1024.0

            String.format(
                "%.2f جيجابايت",
                gigabytes
            )
        }
    }
}

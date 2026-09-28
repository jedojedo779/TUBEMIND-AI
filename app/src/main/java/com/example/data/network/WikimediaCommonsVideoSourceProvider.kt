package com.example.data.network

import com.example.data.model.ArabicEvidenceType
import com.example.data.model.ArabicSubtitleInfo
import com.example.data.model.ArabicSubtitleStatus
import com.example.data.model.ArabicSubtitleVerificationRecord
import com.example.data.model.ArabicStatusTransitionReason
import com.example.data.model.ArabicConflictType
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

            val arabicSubtitle =
                findArabicSubtitle(
                    fileTitle = title
                )

            /*
             * Batchy لا يعرض مصدر Wikimedia
             * إلا إذا وجدنا ترجمة عربية فعلية
             * مرتبطة بنفس ملف الفيديو.
             */
            if (
                arabicSubtitle.status !=
                    ArabicSubtitleStatus.VERIFIED
            ) {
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
                        "فيديو من Wikimedia Commons مع ترجمة عربية مؤكدة",

                    arabicSubtitle =
                        arabicSubtitle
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

    private fun findArabicSubtitle(
        fileTitle: String
    ): ArabicSubtitleInfo {

        val checkedAt =
            System.currentTimeMillis()

        val validForMillis =
            24L * 60L * 60L * 1000L

        val expiresAt =
            checkedAt + validForMillis

        val mediaFileName =
            fileTitle.removePrefix("File:")

        if (mediaFileName.isBlank()) {

            return ArabicSubtitleInfo(
                status =
                    ArabicSubtitleStatus.UNKNOWN,

                verificationSource =
                    "Wikimedia Commons TimedText",

                checkedAt =
                    checkedAt,

                expiresAt =
                    expiresAt
            )
        }

        val encodedPrefix =
            URLEncoder.encode(
                "$mediaFileName.ar.",
                "UTF-8"
            )

        val url =
            "$apiUrl" +
                "?action=query" +
                "&format=json" +
                "&list=allpages" +
                "&apnamespace=102" +
                "&apprefix=$encodedPrefix" +
                "&aplimit=10"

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

                        return ArabicSubtitleInfo(
                            status =
                                ArabicSubtitleStatus.UNKNOWN,

                            verificationSource =
                                "Wikimedia Commons TimedText",

                            checkedAt =
                                checkedAt,

                            expiresAt =
                                expiresAt
                        )
                    }

                    val body =
                        response.body?.string()
                            ?: return ArabicSubtitleInfo(
                                status =
                                    ArabicSubtitleStatus.UNKNOWN,

                                verificationSource =
                                    "Wikimedia Commons TimedText",

                                checkedAt =
                                    checkedAt,

                                expiresAt =
                                    expiresAt
                            )

                    val root =
                        JSONObject(body)

                    val queryObject =
                        root.optJSONObject("query")

                    val pages =
                        queryObject?.optJSONArray("allpages")

                    if (
                        pages == null ||
                        pages.length() == 0
                    ) {

                        return ArabicSubtitleInfo(
                            status =
                                ArabicSubtitleStatus.NOT_AVAILABLE,

                            verificationSource =
                                "Wikimedia Commons TimedText",

                            checkedAt =
                                checkedAt,

                            expiresAt =
                                expiresAt
                        )
                    }

                    val subtitlePage =
                        pages.optJSONObject(0)

                    val subtitleTitle =
                        subtitlePage?.optString("title")
                            ?: ""

                    if (subtitleTitle.isBlank()) {

                        return ArabicSubtitleInfo(
                            status =
                                ArabicSubtitleStatus.NOT_AVAILABLE,

                            verificationSource =
                                "Wikimedia Commons TimedText",

                            checkedAt =
                                checkedAt,

                            expiresAt =
                                expiresAt
                        )
                    }

                    val evidenceId =
                        subtitleTitle

                    val evidenceUrl =
                        "https://commons.wikimedia.org/wiki/" +
                            URLEncoder.encode(
                                subtitleTitle
                                    .replace(" ", "_"),
                                "UTF-8"
                            )

                    val record =
                        ArabicSubtitleVerificationRecord(
                            id =
                                "wikimedia_ar_$evidenceId",

                            mediaId =
                                fileTitle,

                            episodeId =
                                null,

                            sourceId =
                                fileTitle,

                            status =
                                ArabicSubtitleStatus.VERIFIED,

                            evidenceType =
                                ArabicEvidenceType
                                    .SUBTITLE_FILE_METADATA,

                            evidenceProvider =
                                "Wikimedia Commons TimedText",

                            evidenceId =
                                evidenceId,

                            evidenceUrl =
                                evidenceUrl,

                            languageCode =
                                "ar",

                            checkedAt =
                                checkedAt,

                            validForMillis =
                                validForMillis,

                            expiresAt =
                                expiresAt,

                            previousStatus =
                                null,

                            transitionReason =
                                ArabicStatusTransitionReason
                                    .VERIFIED_BY_STRONG_POSITIVE_EVIDENCE,

                            conflictType =
                                ArabicConflictType
                                    .NO_CONFLICT,

                            notes =
                                "تم العثور على TimedText عربية مرتبطة بنفس ملف الفيديو"
                        )

                    ArabicSubtitleInfo(
                        status =
                            ArabicSubtitleStatus.VERIFIED,

                        languageCode =
                            "ar",

                        verificationSource =
                            "Wikimedia Commons TimedText",

                        evidenceId =
                            evidenceId,

                        checkedAt =
                            checkedAt,

                        expiresAt =
                            expiresAt,

                        verificationHistory =
                            listOf(record)
                    )
                }

        } catch (_: Exception) {

            ArabicSubtitleInfo(
                status =
                    ArabicSubtitleStatus.UNKNOWN,

                verificationSource =
                    "Wikimedia Commons TimedText",

                checkedAt =
                    checkedAt,

                expiresAt =
                    expiresAt
            )
        }
    }

    private fun isVideoFile(
        mime: String,
        mediaType: String,
        title: String
    ): Boolean {

        if (
            mediaType.equals(
                "VIDEO",
                ignoreCase = true
            )
        ) {
            return true
        }

        if (
            mime.startsWith(
                "video/",
                ignoreCase = true
            )
        ) {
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

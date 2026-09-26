package com.example.data.network

import com.example.data.model.Episode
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
    ): Episode? = withContext(Dispatchers.IO) {

        try {

            /*
             * نستخدم أكثر من صيغة بحث بدل البحث المطابق حرفيًا.
             *
             * الهدف هو العثور على مواد فيديو موجودة في
             * Internet Archive وتحمل إشارة واضحة إلى
             * Public Domain أو Creative Commons.
             */

            val queries = buildList {

                add(
                    "\"${seriesName}\" \"S${seasonNumber.toString().padStart(2, '0')}E${episodeNumber.toString().padStart(2, '0')}\""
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
                            searchJson.optJSONObject("response")
                                ?: return@use

                        val docs =
                            responseObject.optJSONArray("docs")
                                ?: return@use

                        for (i in 0 until docs.length()) {

                            val item =
                                docs.optJSONObject(i)
                                    ?: continue

                            val identifier =
                                item.optString("identifier")
                                    .takeIf {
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

                            client.newCall(metadataRequest)
                                .execute()
                                .use { metadataResponse ->

                                    if (!metadataResponse.isSuccessful) {
                                        return@use
                                    }

                                    val metadataBody =
                                        metadataResponse.body?.string()
                                            ?: return@use

                                    val metadataJson =
                                        JSONObject(metadataBody)

                                    /*
                                     * نتحقق من الترخيص قبل استخدام
                                     * أي ملف فيديو.
                                     */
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

                                        /*
                                         * نتأكد أيضًا أن الملف
                                         * مرتبط بالنتيجة التي
                                         * بحثنا عنها قبل اعتماده.
                                         */
                                        val itemTitle =
                                            item.optString(
                                                "title",
                                                ""
                                            )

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
                                                    encodePath(fileName)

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

                                        return@withContext Episode(

                                            id =
                                                "ia_${identifier}_$episodeNumber",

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

                                            fileSizeFormatted =
                                                formatFileSize(size),

                                            fileSizeBytes =
                                                size,

                                            duration =
                                                "غير محدد",

                                            formatQuality =
                                                "Internet Archive",

                                            isSelected =
                                                true
                                        )
                                    }
                                }
                        }
                    }
            }

            null

        } catch (_: Exception) {

            null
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

        /*
         * إذا كان اسم المسلسل موجودًا في النتيجة،
         * فهذا مؤشر جيد على التطابق.
         */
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

        /*
         * لو كانت النتيجة تحتوي S01E01 أو 1x01
         * نستخدمها كدليل قوي على التطابق.
         */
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

        /*
         * نحاول مطابقة عنوان الحلقة إذا كان متاحًا.
         */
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

        /*
         * إذا لم يكن هناك ترميز واضح للحلقة
         * ولا عنوان الحلقة، لا نعتمد الملف.
         */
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

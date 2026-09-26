
package com.example.data.network

import com.example.data.model.Episode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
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
            val searchText = buildString {
                append(seriesName)
                append(" ")
                append("S${seasonNumber.toString().padStart(2, '0')}")
                append("E${episodeNumber.toString().padStart(2, '0')}")
                if (episodeTitle.isNotBlank()) {
                    append(" ")
                    append(episodeTitle)
                }
            }

            val encodedQuery = URLEncoder.encode(
                "title:\"$searchText\" AND mediatype:movies",
                "UTF-8"
            )

            val searchUrl =
                "https://archive.org/advancedsearch.php" +
                    "?q=$encodedQuery" +
                    "&fl[]=identifier" +
                    "&fl[]=title" +
                    "&rows=10" +
                    "&output=json"

            val searchRequest = Request.Builder()
                .url(searchUrl)
                .get()
                .build()

            client.newCall(searchRequest).execute().use { response ->

                if (!response.isSuccessful) {
                    return@withContext null
                }

                val body = response.body?.string()
                    ?: return@withContext null

                val searchJson = JSONObject(body)
                val responseObject =
                    searchJson.optJSONObject("response")
                        ?: return@withContext null

                val docs =
                    responseObject.optJSONArray("docs")
                        ?: return@withContext null

                for (i in 0 until docs.length()) {

                    val item = docs.optJSONObject(i)
                        ?: continue

                    val identifier =
                        item.optString("identifier")
                            .takeIf { it.isNotBlank() }
                            ?: continue

                    val metadataUrl =
                        "https://archive.org/metadata/$identifier"

                    val metadataRequest = Request.Builder()
                        .url(metadataUrl)
                        .get()
                        .build()

                    client.newCall(metadataRequest).execute().use { metadataResponse ->

                        if (!metadataResponse.isSuccessful) {
                            return@use
                        }

                        val metadataBody =
                            metadataResponse.body?.string()
                                ?: return@use

                        val metadataJson =
                            JSONObject(metadataBody)

                        val files =
                            metadataJson.optJSONArray("files")
                                ?: return@use

                        val rightsText = buildString {
                            append(
                                metadataJson.optString("rights", "")
                            )
                            append(" ")
                            append(
                                metadataJson.optString("licenseurl", "")
                            )
                            append(" ")
                            append(
                                metadataJson.optString("license", "")
                            )
                        }.lowercase()

                        /*
                         * لا نعتبر المصدر صالحًا إذا لم توجد
                         * أي إشارة واضحة لترخيص حر/حقوق تسمح
                         * باستخدام المحتوى.
                         */
                        val hasOpenLicense =
                            rightsText.contains("creativecommons") ||
                            rightsText.contains("public domain") ||
                            rightsText.contains("publicdomain")

                        if (!hasOpenLicense) {
                            return@use
                        }

                        for (fileIndex in 0 until files.length()) {

                            val file = files.optJSONObject(fileIndex)
                                ?: continue

                            val fileName =
                                file.optString("name", "")

                            if (!isSupportedVideo(fileName)) {
                                continue
                            }

                            val downloadUrl =
                                "https://archive.org/download/" +
                                    "$identifier/" +
                                    encodePath(fileName)

                            val size =
                                file.optString("size", "0")
                                    .toLongOrNull()
                                    ?: 0L

                            val title =
                                if (episodeTitle.isNotBlank()) {
                                    episodeTitle
                                } else {
                                    fileName
                                }

                            /*
                             * وجدنا ملف فيديو فعليًا ومصدره
                             * يحمل إشارة إلى ترخيص مفتوح.
                             */
                            return@withContext Episode(
                                id = "ia_${identifier}_$episodeNumber",
                                episodeNumber = episodeNumber,
                                title = title,
                                seriesName = seriesName,
                                seasonNumber = seasonNumber,
                                downloadUrl = downloadUrl,
                                fileSizeFormatted = formatFileSize(size),
                                fileSizeBytes = size,
                                duration = "غير محدد",
                                formatQuality = "Internet Archive",
                                isSelected = true
                            )
                        }
                    }
                }
            }

            null

        } catch (_: Exception) {
            null
        }
    }

    private fun isSupportedVideo(fileName: String): Boolean {
        val lower = fileName.lowercase()

        return lower.endsWith(".mp4") ||
                lower.endsWith(".mkv") ||
                lower.endsWith(".webm") ||
                lower.endsWith(".avi") ||
                lower.endsWith(".mov") ||
                lower.endsWith(".m4v")
    }

    private fun encodePath(fileName: String): String {
        return fileName
            .split("/")
            .joinToString("/") {
                URLEncoder.encode(it, "UTF-8")
                    .replace("+", "%20")
            }
    }

    private fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) {
            return "حجم غير معروف"
        }

        val mb = bytes / (1024.0 * 1024.0)

        return if (mb < 1024) {
            String.format("%.1f ميجابايت", mb)
        } else {
            val gb = mb / 1024.0
            String.format("%.2f جيجابايت", gb)
        }
    }
}

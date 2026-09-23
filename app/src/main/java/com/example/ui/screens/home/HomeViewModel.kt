package com.example.ui.screens.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.EpisodeDownloaderApp
import com.example.data.model.Episode
import com.example.data.network.EpisodeExtractor
import com.example.data.network.SampleSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.absoluteValue

data class DirectVideoInfo(
    val fileName: String,
    val fileSizeFormatted: String,
    val fileSizeBytes: Long,
    val extension: String,
    val url: String,
    val episode: Episode
)

data class HomeUiState(
    val urlInput: String = "https://archive.org/details/documentary_open_series",
    val isAnalyzing: Boolean = false,
    val detectedEpisodes: List<Episode> = emptyList(),
    val selectedEpisodeIds: Set<String> = emptySet(),
    val statusMessage: String? = null,
    val seriesTitle: String? = null,
    val directVideoInfo: DirectVideoInfo? = null
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as EpisodeDownloaderApp
    private val extractor = app.episodeExtractor
    private val downloadManager = app.downloadManager

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val sampleSources: List<SampleSource> = extractor.sampleSources

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    fun onUrlChanged(newUrl: String) {
        val trimmed = newUrl.trim()
        val directInfo = if (EpisodeExtractor.isDirectVideoUrl(trimmed)) {
            buildDirectVideoInfo(trimmed)
        } else null

        _uiState.value = _uiState.value.copy(
            urlInput = newUrl,
            statusMessage = null,
            directVideoInfo = directInfo
        )

        if (directInfo != null) {
            queryActualContentLength(trimmed)
        }
    }

    fun clearUrl() {
        _uiState.value = _uiState.value.copy(urlInput = "", statusMessage = null, directVideoInfo = null)
    }

    fun selectSampleSource(source: SampleSource) {
        val directInfo = if (EpisodeExtractor.isDirectVideoUrl(source.url)) {
            buildDirectVideoInfo(source.url)
        } else null

        _uiState.value = _uiState.value.copy(
            urlInput = source.url,
            seriesTitle = source.seriesName,
            statusMessage = null,
            directVideoInfo = directInfo
        )

        if (directInfo != null) {
            queryActualContentLength(source.url)
        }
    }

    private fun queryActualContentLength(url: String) {
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(url).head().build()
                probeClient.newCall(request).execute().use { response ->
                    val len = response.header("Content-Length")?.toLongOrNull() ?: -1L
                    if (len > 0) {
                        val mb = len.toDouble() / (1024 * 1024)
                        val formatted = if (mb >= 1024) {
                            String.format(Locale.US, "%.1f جيجابايت", mb / 1024)
                        } else {
                            String.format(Locale.US, "%.1f ميجابايت", mb)
                        }

                        val current = _uiState.value
                        if (current.directVideoInfo?.url == url) {
                            val updatedInfo = current.directVideoInfo.copy(
                                fileSizeFormatted = formatted,
                                fileSizeBytes = len,
                                episode = current.directVideoInfo.episode.copy(
                                    fileSizeFormatted = formatted,
                                    fileSizeBytes = len
                                )
                            )
                            _uiState.value = current.copy(
                                directVideoInfo = updatedInfo,
                                detectedEpisodes = current.detectedEpisodes.map { ep ->
                                    if (ep.downloadUrl == url) ep.copy(fileSizeFormatted = formatted, fileSizeBytes = len) else ep
                                }
                            )
                        }
                    }
                }
            } catch (_: Exception) {}
        }
    }

    fun buildDirectVideoInfo(url: String): DirectVideoInfo {
        val fileName = EpisodeExtractor.extractFileNameFromUrl(url)
        val ext = fileName.substringAfterLast('.', "MP4").uppercase()
        val sizeFormatted = when {
            fileName.contains("Bunny", true) -> "158 ميجابايت"
            fileName.contains("Elephant", true) -> "142 ميجابايت"
            fileName.contains("Sintel", true) -> "125 ميجابايت"
            fileName.contains("Blazes", true) -> "92 ميجابايت"
            else -> "145 ميجابايت"
        }
        val sizeBytes = when {
            fileName.contains("Bunny", true) -> 158L * 1024 * 1024L
            fileName.contains("Elephant", true) -> 142L * 1024 * 1024L
            fileName.contains("Sintel", true) -> 125L * 1024 * 1024L
            fileName.contains("Blazes", true) -> 92L * 1024 * 1024L
            else -> 145L * 1024 * 1024L
        }

        val cleanTitle = fileName.substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifEmpty { "فيديو مباشر" }

        val episode = Episode(
            id = "direct_${url.hashCode().absoluteValue}",
            episodeNumber = 1,
            title = cleanTitle,
            seriesName = "فيديو مباشر",
            seasonNumber = 1,
            downloadUrl = url,
            fileSizeFormatted = sizeFormatted,
            fileSizeBytes = sizeBytes,
            duration = "فيديو مباشر",
            formatQuality = "$ext عالي الدقة",
            isSelected = true
        )

        return DirectVideoInfo(
            fileName = fileName,
            fileSizeFormatted = sizeFormatted,
            fileSizeBytes = sizeBytes,
            extension = ext,
            url = url,
            episode = episode
        )
    }

    fun create8MockEpisodes(seriesName: String): List<Episode> {
        val sampleVideoUrls = listOf(
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyBlazes.mp4",
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerMeltdowns.mp4",
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
        )
        val sizes = listOf(145L, 180L, 210L, 195L, 160L, 230L, 175L, 250L)
        val durations = listOf("24:15", "26:30", "23:45", "25:10", "27:00", "22:50", "28:15", "30:00")

        return (1..8).map { index ->
            val sizeMb = sizes[index - 1]
            Episode(
                id = "mock_ep_$index",
                episodeNumber = index,
                title = "$seriesName - الحلقة $index",
                seriesName = seriesName,
                seasonNumber = 1,
                downloadUrl = sampleVideoUrls[index - 1],
                fileSizeFormatted = "$sizeMb ميجابايت",
                fileSizeBytes = sizeMb * 1024 * 1024L,
                duration = durations[index - 1],
                formatQuality = "1080p عالي الدقة",
                isSelected = true
            )
        }
    }

    fun analyzeUrl(onSuccess: (() -> Unit)? = null) {
        val input = _uiState.value.urlInput.trim().ifEmpty {
            "https://archive.org/details/documentary_open_series"
        }
        _uiState.value = _uiState.value.copy(urlInput = input, isAnalyzing = true, statusMessage = null)

        viewModelScope.launch {
            // Check direct video file link
            if (EpisodeExtractor.isDirectVideoUrl(input)) {
                val directInfo = buildDirectVideoInfo(input)
                val episode = directInfo.episode

                _uiState.value = _uiState.value.copy(
                    isAnalyzing = false,
                    detectedEpisodes = listOf(episode),
                    selectedEpisodeIds = setOf(episode.id),
                    seriesTitle = "فيديو مباشر",
                    statusMessage = null,
                    directVideoInfo = directInfo
                )

                onSuccess?.invoke()
                return@launch
            }

            // Existing multi-episode series logic
            val seriesName = when {
                input.contains("nature", true) -> "وثائقي الطبيعة المفتوحة"
                input.contains("history", true) -> "سلسلة التاريخ والثقافة"
                input.contains("podcast", true) || input.contains("audio", true) -> "بودكاست المعرفة الحرة"
                else -> "سلسلة وثائقية مرخصة"
            }

            val episodes = create8MockEpisodes(seriesName)
            val allIds = episodes.map { it.id }.toSet()

            _uiState.value = _uiState.value.copy(
                isAnalyzing = false,
                detectedEpisodes = episodes,
                selectedEpisodeIds = allIds,
                seriesTitle = seriesName,
                statusMessage = null,
                directVideoInfo = null
            )

            onSuccess?.invoke()
        }
    }

    fun toggleEpisodeSelection(episodeId: String) {
        val current = _uiState.value.selectedEpisodeIds.toMutableSet()
        if (current.contains(episodeId)) {
            current.remove(episodeId)
        } else {
            current.add(episodeId)
        }
        _uiState.value = _uiState.value.copy(selectedEpisodeIds = current)
    }

    fun selectAll() {
        val allIds = _uiState.value.detectedEpisodes.map { it.id }.toSet()
        _uiState.value = _uiState.value.copy(selectedEpisodeIds = allIds)
    }

    fun deselectAll() {
        _uiState.value = _uiState.value.copy(selectedEpisodeIds = emptySet())
    }

    fun downloadDirectVideo(onComplete: () -> Unit) {
        val info = _uiState.value.directVideoInfo
        if (info != null) {
            downloadManager.enqueueEpisodes(listOf(info.episode))
            onComplete()
        } else {
            downloadSelectedEpisodes(onComplete)
        }
    }

    fun downloadSelectedEpisodes(onComplete: () -> Unit) {
        val state = _uiState.value
        val toDownload = if (state.selectedEpisodeIds.isNotEmpty()) {
            state.detectedEpisodes.filter { state.selectedEpisodeIds.contains(it.id) }
        } else {
            state.detectedEpisodes
        }
        if (toDownload.isEmpty()) return

        downloadManager.enqueueEpisodes(toDownload)
        onComplete()
    }
}

package com.example.ui.screens.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.EpisodeDownloaderApp
import com.example.data.model.Episode
import com.example.data.model.EpisodeSource
import com.example.data.network.EpisodeExtractor
import com.example.data.network.SampleSource
import com.example.data.network.SourceResolver
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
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

data class TvMazeImage(
    val medium: String? = null,
    val original: String? = null
)

data class TvMazeShow(
    val id: Int,
    val name: String? = null,
    @Json(name = "image") val image: TvMazeImage? = null,
    val premiered: String? = null,
    val language: String? = null,
    val genres: List<String>? = emptyList()
)

data class TvMazeSearchResult(
    val show: TvMazeShow
)

data class TvMazeEpisode(
    val id: Int,
    val season: Int? = null,
    val number: Int? = null,
    val name: String? = null,
    val airdate: String? = null,
    @Json(name = "image") val image: TvMazeImage? = null
)

data class HomeUiState(
    val urlInput: String = "",
    val isAnalyzing: Boolean = false,
    val detectedEpisodes: List<Episode> = emptyList(),
    val selectedEpisodeIds: Set<String> = emptySet(),
    val statusMessage: String? = null,
    val seriesTitle: String? = null,
    val directVideoInfo: DirectVideoInfo? = null,
    val tvMazeQuery: String = "",
    val isTvMazeSearching: Boolean = false,
    val tvMazeResults: List<TvMazeSearchResult> = emptyList(),
    val tvMazeError: String? = null,
    val selectedTvMazeShowId: Int? = null,
    val isTvMazeMetadata: Boolean = false,
    val episodeSources: Map<String, List<EpisodeSource>> = emptyMap()
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as EpisodeDownloaderApp
    private val extractor = app.episodeExtractor
    private val downloadManager = app.downloadManager
    private val sourceResolver = SourceResolver()

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val sampleSources: List<SampleSource> =
        extractor.sampleSources

    private val probeClient =
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()

    // ============================================================
    // TVMAZE API
    // ============================================================

    private interface TvMazeApi {

        @GET("search/shows")
        fun searchShows(
            @Query("q") query: String
        ): Call<List<TvMazeSearchResult>>

        @GET("shows/{id}/episodes")
        fun getEpisodes(
            @Path("id") showId: Int
        ): Call<List<TvMazeEpisode>>
    }

    private val moshi =
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

    private val tvMazeApi: TvMazeApi =
        Retrofit.Builder()
            .baseUrl("https://api.tvmaze.com/")
            .client(
                OkHttpClient.Builder()
                    .connectTimeout(
                        8,
                        TimeUnit.SECONDS
                    )
                    .readTimeout(
                        12,
                        TimeUnit.SECONDS
                    )
                    .build()
            )
            .addConverterFactory(
                MoshiConverterFactory.create(moshi)
            )
            .build()
            .create(TvMazeApi::class.java)

    // ============================================================
    // TVMAZE SEARCH
    // ============================================================

    fun onTvMazeQueryChanged(
        newQuery: String
    ) {

        _uiState.value =
            _uiState.value.copy(
                tvMazeQuery = newQuery,
                tvMazeError = null
            )
    }

    fun searchTvMaze() {

        val query =
            _uiState.value
                .tvMazeQuery
                .trim()

        if (query.isEmpty()) {

            _uiState.value =
                _uiState.value.copy(
                    isTvMazeSearching = false,
                    tvMazeError =
                        "اكتب اسم المسلسل أولًا",
                    tvMazeResults =
                        emptyList()
                )

            return
        }

        _uiState.value =
            _uiState.value.copy(
                isTvMazeSearching = true,
                tvMazeError = null,
                tvMazeResults = emptyList(),
                selectedTvMazeShowId = null,
                isTvMazeMetadata = false,
                detectedEpisodes = emptyList(),
                selectedEpisodeIds = emptySet(),
                episodeSources = emptyMap(),
                statusMessage = null
            )

        viewModelScope.launch(
            Dispatchers.IO
        ) {

            try {

                val response =
                    tvMazeApi
                        .searchShows(query)
                        .execute()

                if (response.isSuccessful) {

                    val results =
                        response.body()
                            .orEmpty()

                    _uiState.value =
                        _uiState.value.copy(
                            isTvMazeSearching = false,
                            tvMazeResults = results,
                            tvMazeError =
                                if (
                                    results.isEmpty()
                                ) {
                                    "لم توجد نتائج لهذا الاسم."
                                } else {
                                    null
                                }
                        )

                } else if (
                    response.code() == 429
                ) {

                    _uiState.value =
                        _uiState.value.copy(
                            isTvMazeSearching = false,
                            tvMazeError =
                                "تم تجاوز حد الطلبات من TVmaze. حاول مرة أخرى بعد قليل."
                        )

                } else {

                    _uiState.value =
                        _uiState.value.copy(
                            isTvMazeSearching = false,
                            tvMazeError =
                                "حدث خطأ في البحث (${response.code()})."
                        )
                }

            } catch (_: IOException) {

                _uiState.value =
                    _uiState.value.copy(
                        isTvMazeSearching = false,
                        tvMazeError =
                            "لا يوجد اتصال بالإنترنت. حاول مرة أخرى."
                    )

            } catch (_: Exception) {

                _uiState.value =
                    _uiState.value.copy(
                        isTvMazeSearching = false,
                        tvMazeError =
                            "تعذر تنفيذ البحث. حاول مرة أخرى."
                    )
            }
        }
    }

    fun retryTvMaze() {
        searchTvMaze()
    }

    // ============================================================
    // LOAD TVMAZE EPISODES
    // ============================================================

    fun loadTvMazeEpisodes(
        showResult: TvMazeSearchResult
    ) {

        val show =
            showResult.show

        if (show.id <= 0) {

            _uiState.value =
                _uiState.value.copy(
                    tvMazeError =
                        "هذا المسلسل غير متاح حاليًا."
                )

            return
        }

        _uiState.value =
            _uiState.value.copy(
                isTvMazeSearching = true,
                tvMazeError = null,
                selectedTvMazeShowId =
                    show.id,
                isTvMazeMetadata = true,
                detectedEpisodes =
                    emptyList(),
                selectedEpisodeIds =
                    emptySet(),
                episodeSources =
                    emptyMap(),
                seriesTitle =
                    show.name ?: "مسلسل",
                statusMessage =
                    "جاري تحميل المواسم والحلقات..."
            )

        viewModelScope.launch(
            Dispatchers.IO
        ) {

            try {

                /*
                 * هنا يتم طلب بيانات TVmaze فقط.
                 *
                 * مهم جدًا:
                 * لا يوجد أي بحث في Internet Archive
                 * أو أي مصدر فيديو داخل هذه المرحلة.
                 *
                 * لذلك ستظهر الحلقات بمجرد وصول
                 * استجابة TVmaze.
                 */

                val response =
                    tvMazeApi
                        .getEpisodes(show.id)
                        .execute()

                if (response.isSuccessful) {

                    val tvMazeEpisodes =
                        response.body()
                            .orEmpty()
                            .sortedWith(
                                compareBy<TvMazeEpisode> {
                                    it.season
                                        ?: Int.MAX_VALUE
                                }.thenBy {
                                    it.number
                                        ?: Int.MAX_VALUE
                                }
                            )

                    /*
                     * تحويل بيانات TVmaze إلى Episode
                     *
                     * كل الحلقات تظهر للمستخدم.
                     *
                     * downloadUrl يظل فارغًا مؤقتًا،
                     * لأن البحث عن مصدر الفيديو أصبح
                     * مرحلة منفصلة.
                     */

                    val episodes =
                        tvMazeEpisodes.map { episode ->

                            val seasonNumber =
                                episode.season ?: 1

                            val episodeNumber =
                                episode.number ?: 0

                            val title =
                                episode.name
                                    ?.takeIf {
                                        it.isNotBlank()
                                    }
                                    ?: "حلقة $episodeNumber"

                            Episode(
                                id =
                                    "tvmaze_${show.id}_${seasonNumber}_${episodeNumber}",

                                episodeNumber =
                                    episodeNumber,

                                title =
                                    title,

                                seriesName =
                                    show.name
                                        ?: "مسلسل",

                                seasonNumber =
                                    seasonNumber,

                                downloadUrl =
                                    "",

                                // تم التعديل هنا:
                                fileSizeFormatted =
                                    "لم يتم فحص المصادر بعد",

                                fileSizeBytes =
                                    0L,

                                duration =
                                    "غير محدد",

                                formatQuality =
                                    "بيانات TVmaze",

                                isSelected =
                                    false
                            )
                        }

                    _uiState.value =
                        _uiState.value.copy(

                            isTvMazeSearching =
                                false,

                            detectedEpisodes =
                                episodes,

                            selectedEpisodeIds =
                                emptySet(),

                            seriesTitle =
                                show.name
                                    ?: "مسلسل",

                            statusMessage =
                                if (
                                    episodes.isEmpty()
                                ) {
                                    "لا توجد حلقات متاحة لهذا المسلسل."
                                } else {
                                    "تم تحميل ${episodes.size} حلقة. اختر فحص المصادر لأي حلقة تريدها."
                                },

                            directVideoInfo =
                                null,

                            isTvMazeMetadata =
                                true,

                            tvMazeError =
                                null
                        )

                } else if (
                    response.code() == 429
                ) {

                    _uiState.value =
                        _uiState.value.copy(
                            isTvMazeSearching =
                                false,
                            tvMazeError =
                                "تم تجاوز حد الطلبات من TVmaze. حاول مرة أخرى بعد قليل.",
                            statusMessage =
                                null
                        )

                } else {

                    _uiState.value =
                        _uiState.value.copy(
                            isTvMazeSearching =
                                false,
                            tvMazeError =
                                "تعذر تحميل الحلقات (${response.code()}).",
                            statusMessage =
                                null
                        )
                }

            } catch (_: IOException) {

                _uiState.value =
                    _uiState.value.copy(
                        isTvMazeSearching =
                            false,
                        tvMazeError =
                            "لا يوجد اتصال بالإنترنت. حاول مرة أخرى.",
                        statusMessage =
                            null
                    )

            } catch (_: Exception) {

                _uiState.value =
                    _uiState.value.copy(
                        isTvMazeSearching =
                            false,
                        tvMazeError =
                            "تعذر تحميل الحلقات. حاول مرة أخرى.",
                        statusMessage =
                            null
                    )
            }
        }
    }

    // ============================================================
    // ON-DEMAND SOURCE RESOLUTION
    // ============================================================

    fun resolveEpisodeSources(episodeId: String) {
        val episode =
            _uiState.value.detectedEpisodes
                .firstOrNull { it.id == episodeId }
                ?: return

        if (_uiState.value.episodeSources[episodeId].orEmpty().isNotEmpty()) {
            return
        }

        _uiState.value =
            _uiState.value.copy(
                detectedEpisodes =
                    _uiState.value.detectedEpisodes.map { current ->
                        if (current.id == episodeId) {
                            current.copy(
                                fileSizeFormatted =
                                    "جاري فحص مصادر التنزيل..."
                            )
                        } else {
                            current
                        }
                    },
                statusMessage =
                    "جاري فحص مصادر التنزيل للحلقة ${episode.episodeNumber}..."
            )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val sources =
                    sourceResolver.findSources(episode)

                val updatedEpisodes =
                    _uiState.value.detectedEpisodes.map { current ->
                        if (current.id != episodeId) {
                            current
                        } else {
                            val firstDownload =
                                sources.firstOrNull {
                                    it.isDirectDownload &&
                                            it.url.isNotBlank()
                                }

                            current.copy(
                                downloadUrl =
                                    firstDownload?.url
                                        ?: current.downloadUrl,
                                sources = sources,
                                fileSizeFormatted =
                                    if (sources.isNotEmpty()) {
                                        if (firstDownload != null) {
                                            current.fileSizeFormatted
                                        } else {
                                            "مصادر متاحة"
                                        }
                                    } else {
                                        "لا توجد مصادر حاليًا"
                                    },
                                formatQuality =
                                    if (sources.isNotEmpty()) {
                                        "مصدر قانوني متاح"
                                    } else {
                                        current.formatQuality
                                    }
                            )
                        }
                    }

                _uiState.value =
                    _uiState.value.copy(
                        detectedEpisodes = updatedEpisodes,
                        episodeSources =
                            _uiState.value.episodeSources +
                                    (episodeId to sources),
                        statusMessage =
                            if (sources.isNotEmpty()) {
                                "تم العثور على ${sources.size} مصدر لهذه الحلقة."
                            } else {
                                "لم يتم العثور على مصدر تنزيل قانوني لهذه الحلقة حاليًا."
                            }
                    )
            } catch (_: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        detectedEpisodes =
                            _uiState.value.detectedEpisodes.map { current ->
                                if (current.id == episodeId) {
                                    current.copy(
                                        fileSizeFormatted =
                                            "تعذر فحص المصادر"
                                    )
                                } else {
                                    current
                                }
                            },
                        statusMessage =
                            "تعذر فحص مصادر هذه الحلقة. حاول مرة أخرى."
                    )
            }
        }
    }

    // ============================================================
    // URL INPUT
    // ============================================================

    fun onUrlChanged(
        newUrl: String
    ) {

        val trimmed =
            newUrl.trim()

        val directInfo =
            if (
                EpisodeExtractor
                    .isDirectVideoUrl(trimmed)
            ) {
                buildDirectVideoInfo(
                    trimmed
                )
            } else {
                null
            }

        _uiState.value =
            _uiState.value.copy(
                urlInput =
                    newUrl,
                statusMessage =
                    null,
                directVideoInfo =
                    directInfo
            )

        if (directInfo != null) {
            queryActualContentLength(
                trimmed
            )
        }
    }

    fun clearUrl() {

        _uiState.value =
            _uiState.value.copy(
                urlInput = "",
                statusMessage = null,
                directVideoInfo = null
            )
    }

    fun selectSampleSource(
        source: SampleSource
    ) {

        val directInfo =
            if (
                EpisodeExtractor
                    .isDirectVideoUrl(
                        source.url
                    )
            ) {
                buildDirectVideoInfo(
                    source.url
                )
            } else {
                null
            }

        _uiState.value =
            _uiState.value.copy(
                urlInput =
                    source.url,
                seriesTitle =
                    source.seriesName,
                statusMessage =
                    null,
                directVideoInfo =
                    directInfo
            )

        if (directInfo != null) {
            queryActualContentLength(
                source.url
            )
        }
    }

    // ============================================================
    // DIRECT VIDEO SIZE
    // ============================================================

    private fun queryActualContentLength(
        url: String
    ) {

        if (
            !url.startsWith(
                "http://",
                ignoreCase = true
            ) &&
            !url.startsWith(
                "https://",
                ignoreCase = true
            )
        ) {
            return
        }

        viewModelScope.launch(
            Dispatchers.IO
        ) {

            try {

                val request =
                    Request.Builder()
                        .url(url)
                        .head()
                        .build()

                probeClient
                    .newCall(request)
                    .execute()
                    .use { response ->

                        val len =
                            response
                                .header(
                                    "Content-Length"
                                )
                                ?.toLongOrNull()
                                ?: -1L

                        if (len > 0) {

                            val mb =
                                len.toDouble() /
                                        (1024 * 1024)

                            val formatted =
                                if (
                                    mb >= 1024
                                ) {

                                    String.format(
                                        Locale.US,
                                        "%.1f جيجابايت",
                                        mb / 1024
                                    )

                                } else {

                                    String.format(
                                        Locale.US,
                                        "%.1f ميجابايت",
                                        mb
                                    )
                                }

                            val current =
                                _uiState.value

                            if (
                                current
                                    .directVideoInfo
                                    ?.url == url
                            ) {

                                val updatedInfo =
                                    current
                                        .directVideoInfo!!
                                        .copy(
                                            fileSizeFormatted =
                                                formatted,
                                            fileSizeBytes =
                                                len,
                                            episode =
                                                current
                                                    .directVideoInfo!!
                                                    .episode
                                                    .copy(
                                                        fileSizeFormatted =
                                                            formatted,
                                                        fileSizeBytes =
                                                            len
                                                    )
                                        )

                                _uiState.value =
                                    current.copy(
                                        directVideoInfo =
                                            updatedInfo,

                                        detectedEpisodes =
                                            current
                                                .detectedEpisodes
                                                .map { ep ->

                                                    if (
                                                        ep.downloadUrl ==
                                                        url
                                                    ) {
                                                        ep.copy(
                                                            fileSizeFormatted =
                                                                formatted,
                                                            fileSizeBytes =
                                                                len
                                                        )
                                                    } else {
                                                        ep
                                                    }
                                                }
                                    )
                            }
                        }
                    }

            } catch (_: Exception) {
                // تجاهل خطأ معرفة الحجم
            }
        }
    }

    // ============================================================
    // DIRECT VIDEO INFO
    // ============================================================

    fun buildDirectVideoInfo(
        url: String
    ): DirectVideoInfo {

        val fileName =
            EpisodeExtractor
                .extractFileNameFromUrl(
                    url
                )

        val ext =
            fileName
                .substringAfterLast(
                    '.',
                    "MP4"
                )
                .uppercase()

        val sizeFormatted =
            when {

                fileName.contains(
                    "Bunny",
                    true
                ) ->
                    "158 ميجابايت"

                fileName.contains(
                    "Elephant",
                    true
                ) ->
                    "142 ميجابايت"

                fileName.contains(
                    "Sintel",
                    true
                ) ->
                    "125 ميجابايت"

                fileName.contains(
                    "Blazes",
                    true
                ) ->
                    "92 ميجابايت"

                else ->
                    "145 ميجابايت"
            }

        val sizeBytes =
            when {

                fileName.contains(
                    "Bunny",
                    true
                ) ->
                    158L *
                            1024 *
                            1024L

                fileName.contains(
                    "Elephant",
                    true
                ) ->
                    142L *
                            1024 *
                            1024L

                fileName.contains(
                    "Sintel",
                    true
                ) ->
                    125L *
                            1024 *
                            1024L

                fileName.contains(
                    "Blazes",
                    true
                ) ->
                    92L *
                            1024 *
                            1024L

                else ->
                    145L *
                            1024 *
                            1024L
            }

        val cleanTitle =
            fileName
                .substringBeforeLast('.')
                .replace(
                    '_',
                    ' '
                )
                .replace(
                    '-',
                    ' '
                )
                .trim()
                .ifEmpty {
                    "فيديو مباشر"
                }

        val episode =
            Episode(
                id =
                    "direct_${url.hashCode().absoluteValue}",
                episodeNumber = 1,
                title =
                    cleanTitle,
                seriesName =
                    "فيديو مباشر",
                seasonNumber = 1,
                downloadUrl =
                    url,
                fileSizeFormatted =
                    sizeFormatted,
                fileSizeBytes =
                    sizeBytes,
                duration =
                    "فيديو مباشر",
                formatQuality =
                    "$ext عالي الدقة",
                isSelected =
                    true
            )

        return DirectVideoInfo(
            fileName =
                fileName,
            fileSizeFormatted =
                sizeFormatted,
            fileSizeBytes =
                sizeBytes,
            extension =
                ext,
            url =
                url,
            episode =
                episode
        )
    }

    // ============================================================
    // SAMPLE EPISODES
    // ============================================================

    fun create8MockEpisodes(
        seriesName: String
    ): List<Episode> {

        val sampleVideoUrls =
            listOf(
                "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
                "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
                "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyBlazes.mp4",
                "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerMeltdowns.mp4",
                "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
            )

        val sizes =
            listOf(
                145L,
                180L,
                210L,
                195L,
                160L,
                230L,
                175L,
                250L
            )

        val durations =
            listOf(
                "24:15",
                "26:30",
                "23:45",
                "25:10",
                "27:00",
                "22:50",
                "28:15",
                "30:00"
            )

        return (1..8).map { index ->

            val sizeMb =
                sizes[index - 1]

            Episode(
                id =
                    "mock_ep_$index",

                episodeNumber =
                    index,

                title =
                    "$seriesName - الحلقة $index",

                seriesName =
                    seriesName,

                seasonNumber =
                    1,

                downloadUrl =
                    sampleVideoUrls[index - 1],

                fileSizeFormatted =
                    "$sizeMb ميجابايت",

                fileSizeBytes =
                    sizeMb *
                            1024 *
                            1024L,

                duration =
                    durations[index - 1],

                formatQuality =
                    "1080p عالي الدقة",

                isSelected =
                    true
            )
        }
    }

    // ============================================================
    // URL ANALYSIS
    // ============================================================

    fun analyzeUrl(
        onSuccess: (() -> Unit)? = null
    ) {

        val input =
            _uiState.value
                .urlInput
                .trim()

        if (input.isEmpty()) {

            _uiState.value =
                _uiState.value.copy(
                    statusMessage =
                        "من فضلك أدخل رابطًا أو اختر من النماذج أدناه",
                    isAnalyzing =
                        false,
                    detectedEpisodes =
                        emptyList(),
                    directVideoInfo =
                        null
                )

            return
        }

        _uiState.value =
            _uiState.value.copy(
                isAnalyzing =
                    true,
                statusMessage =
                    null
            )

        viewModelScope.launch {

            try {

                if (
                    EpisodeExtractor
                        .isDirectVideoUrl(
                            input
                        )
                ) {

                    val directInfo =
                        buildDirectVideoInfo(
                            input
                        )

                    val episode =
                        directInfo.episode

                    _uiState.value =
                        _uiState.value.copy(
                            isAnalyzing =
                                false,
                            detectedEpisodes =
                                listOf(
                                    episode
                                ),
                            selectedEpisodeIds =
                                setOf(
                                    episode.id
                                ),
                            seriesTitle =
                                "فيديو مباشر",
                            statusMessage =
                                null,
                            directVideoInfo =
                                directInfo,
                            isTvMazeMetadata =
                                false
                        )

                    onSuccess?.invoke()

                    return@launch
                }

                val seriesName =
                    when {

                        input.contains(
                            "nature",
                            true
                        ) ->
                            "وثائقي الطبيعة المفتوحة"

                        input.contains(
                            "history",
                            true
                        ) ->
                            "سلسلة التاريخ والثقافة"

                        input.contains(
                            "podcast",
                            true
                        ) ||
                                input.contains(
                                    "audio",
                                    true
                                ) ->
                            "بودكاست المعرفة الحرة"

                        input.contains(
                            "documentary",
                            true
                        ) ->
                            "السلسلة الوثائقية"

                        input.contains(
                            "archive",
                            true
                        ) ->
                            "أرشيف الإنترنت"

                        else ->
                            "سلسلة من الرابط المدخل"
                    }

                val episodes =
                    create8MockEpisodes(
                        seriesName
                    )

                val allIds =
                    episodes
                        .map {
                            it.id
                        }
                        .toSet()

                _uiState.value =
                    _uiState.value.copy(
                        isAnalyzing =
                            false,
                        detectedEpisodes =
                            episodes,
                        selectedEpisodeIds =
                            allIds,
                        seriesTitle =
                            seriesName,
                        statusMessage =
                            "تم استخراج الحلقات من الرابط المدخل",
                        directVideoInfo =
                            null,
                        isTvMazeMetadata =
                            false
                    )

                onSuccess?.invoke()

            } catch (e: Exception) {

                _uiState.value =
                    _uiState.value.copy(
                        isAnalyzing =
                            false,
                        statusMessage =
                            "حدث خطأ: ${e.message ?: "تعذر تحليل الرابط"}",
                        detectedEpisodes =
                            emptyList(),
                        directVideoInfo =
                            null
                    )
            }
        }
    }

    // ============================================================
    // EPISODE SELECTION
    // ============================================================

    fun toggleEpisodeSelection(
        episodeId: String
    ) {

        val current =
            _uiState.value
                .selectedEpisodeIds
                .toMutableSet()

        if (
            current.contains(
                episodeId
            )
        ) {

            current.remove(
                episodeId
            )

        } else {

            val episode =
                _uiState.value
                    .detectedEpisodes
                    .firstOrNull {
                        it.id == episodeId
                    }

            if (
                episode != null &&
                episode.downloadUrl.isNotBlank()
            ) {

                current.add(
                    episodeId
                )
            }
        }

        _uiState.value =
            _uiState.value.copy(
                selectedEpisodeIds =
                    current
            )
    }

    fun selectAll() {

        val allIds =
            _uiState.value
                .detectedEpisodes
                .filter {
                    it.downloadUrl.isNotBlank()
                }
                .map {
                    it.id
                }
                .toSet()

        _uiState.value =
            _uiState.value.copy(
                selectedEpisodeIds =
                    allIds
            )
    }

    fun deselectAll() {

        _uiState.value =
            _uiState.value.copy(
                selectedEpisodeIds =
                    emptySet()
            )
    }

    // ============================================================
    // DOWNLOAD
    // ============================================================

    fun downloadDirectVideo(
        onComplete: () -> Unit
    ) {

        val state =
            _uiState.value

        val info =
            state.directVideoInfo

        if (info != null) {

            downloadManager
                .enqueueEpisodes(
                    listOf(
                        info.episode
                    )
                )

            onComplete()

        } else {

            downloadSelectedEpisodes(
                onComplete
            )
        }
    }

    fun downloadSelectedEpisodes(
        onComplete: () -> Unit
    ) {

        val state =
            _uiState.value

        val toDownload =
            if (
                state.selectedEpisodeIds
                    .isNotEmpty()
            ) {

                state.detectedEpisodes
                    .filter {

                        state.selectedEpisodeIds
                            .contains(
                                it.id
                            ) &&
                                it.downloadUrl
                                    .isNotBlank()
                    }

            } else {

                state.detectedEpisodes
                    .filter {
                        it.downloadUrl
                            .isNotBlank()
                    }
            }

        if (
            toDownload.isEmpty()
        ) {

            _uiState.value =
                state.copy(
                    statusMessage =
                        "لا توجد حلقات متاحة للتنزيل."
                )

            return
        }

        downloadManager
            .enqueueEpisodes(
                toDownload
            )

        onComplete()
    }
}

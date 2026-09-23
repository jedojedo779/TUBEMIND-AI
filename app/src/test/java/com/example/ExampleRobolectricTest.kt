package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Batch Episode Downloader", appName)
  }

  @Test
  @Config(qualifiers = "ar")
  fun `read arabic strings from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Batch Episode Downloader", context.getString(R.string.app_name))
    assertEquals("تحليل", context.getString(R.string.nav_analyze))
    assertEquals("التنزيلات", context.getString(R.string.nav_downloads))
    assertEquals("المكتبة", context.getString(R.string.nav_library))
    assertEquals("الإعدادات", context.getString(R.string.nav_settings))
    assertEquals("تحليل الرابط", context.getString(R.string.btn_analyze))
    assertEquals("المكتبة", context.getString(R.string.library_title))
    assertEquals("التنزيلات", context.getString(R.string.downloads_title))
    assertEquals("الإعدادات", context.getString(R.string.settings_title))
    assertEquals("نماذج مسموح بها", context.getString(R.string.sample_sources_header))
    assertEquals("أدخل رابط صفحة أو مصدر مسموح", context.getString(R.string.url_input_hint))
    assertEquals(
      "افحص صفحات الويب ومصادر البودكاست وأرشيفات الفيديو العامة المسموح بها لتنزيل الحلقات بسهولة.",
      context.getString(R.string.home_hero_subtitle)
    )
    assertEquals(
      "تنبيه: يحترم التطبيق حقوق أصحاب المحتوى، ويكتشف وينزّل المحتوى من المصادر العامة المصرح بها فقط.",
      context.getString(R.string.legal_disclaimer)
    )
    assertEquals("الحلقات", context.getString(R.string.episodes_screen_title))
    assertEquals("تحديد الكل", context.getString(R.string.btn_select_all))
    assertEquals("إلغاء تحديد الكل", context.getString(R.string.btn_deselect_all))
    assertEquals("تنزيل المحدد", context.getString(R.string.btn_download_selected_plain))
  }

  @Test
  fun `verify 8 mock episodes are generated with required fields`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val app = context as EpisodeDownloaderApp
    val viewModel = com.example.ui.screens.home.HomeViewModel(app)
    val mockEpisodes = viewModel.create8MockEpisodes("مسلسل تجريبي")
    assertEquals(8, mockEpisodes.size)
    mockEpisodes.forEachIndexed { index, ep ->
      assertEquals(index + 1, ep.episodeNumber)
      org.junit.Assert.assertTrue(ep.title.isNotBlank())
      org.junit.Assert.assertTrue(ep.fileSizeFormatted.isNotBlank())
      org.junit.Assert.assertTrue(ep.fileSizeBytes > 0)
    }
  }

  @Test
  fun `verify episodes numerical sorting`() {
    val sampleEpisodes = listOf(
      com.example.data.model.Episode(
        id = "ep_3",
        episodeNumber = 3,
        title = "حلقة 3",
        seriesName = "مسلسل تجريبي",
        seasonNumber = 1,
        downloadUrl = "https://example.com/3.mp4"
      ),
      com.example.data.model.Episode(
        id = "ep_1",
        episodeNumber = 1,
        title = "حلقة 1",
        seriesName = "مسلسل تجريبي",
        seasonNumber = 1,
        downloadUrl = "https://example.com/1.mp4"
      ),
      com.example.data.model.Episode(
        id = "ep_2",
        episodeNumber = 2,
        title = "حلقة 2",
        seriesName = "مسلسل تجريبي",
        seasonNumber = 1,
        downloadUrl = "https://example.com/2.mp4"
      )
    )

    val sorted = sampleEpisodes.sortedBy { it.episodeNumber }
    assertEquals(1, sorted[0].episodeNumber)
    assertEquals(2, sorted[1].episodeNumber)
    assertEquals(3, sorted[2].episodeNumber)
  }

  @Test
  fun `verify download flow creates separate tasks and updates shared state`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val app = context as EpisodeDownloaderApp
    val downloadManager = app.downloadManager
    val homeViewModel = com.example.ui.screens.home.HomeViewModel(app)
    val mockEpisodes = homeViewModel.create8MockEpisodes("سلسلة وثائقية مرخصة")

    // Enqueue 4 episodes
    val selected4 = mockEpisodes.take(4)
    val tasks = downloadManager.enqueueEpisodes(selected4)

    assertEquals(4, tasks.size)
    tasks.forEachIndexed { idx, task ->
      assertEquals("سلسلة وثائقية مرخصة", task.seriesName)
      assertEquals(idx + 1, task.episodeNumber)
      org.junit.Assert.assertTrue(task.title.isNotBlank())
      org.junit.Assert.assertTrue(task.id.startsWith("task_"))
      assertEquals(com.example.data.model.DownloadStatus.DOWNLOADING, task.status)
      org.junit.Assert.assertTrue(task.totalBytes > 0)
    }

    // Verify shared state has these tasks immediately
    val state = downloadManager.downloadsState.value
    org.junit.Assert.assertTrue(state.size >= 4)

    // Test pause and resume controls
    val firstTaskId = tasks[0].id
    downloadManager.pauseDownload(firstTaskId)
    val pausedState = downloadManager.downloadsState.value.first { it.id == firstTaskId }
    assertEquals(com.example.data.model.DownloadStatus.PAUSED, pausedState.status)

    downloadManager.resumeDownload(firstTaskId)
    val resumedState = downloadManager.downloadsState.value.first { it.id == firstTaskId }
    assertEquals(com.example.data.model.DownloadStatus.DOWNLOADING, resumedState.status)
  }

  @Test
  fun `verify direct video url detection as single episode and download task`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val app = context as EpisodeDownloaderApp
    val homeViewModel = com.example.ui.screens.home.HomeViewModel(app)

    // Test MP4 direct URL
    val directUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
    homeViewModel.onUrlChanged(directUrl)

    val state = homeViewModel.uiState.value
    org.junit.Assert.assertNotNull(state.directVideoInfo)
    assertEquals("BigBuckBunny.mp4", state.directVideoInfo?.fileName)
    assertEquals("MP4", state.directVideoInfo?.extension)
    org.junit.Assert.assertTrue(state.directVideoInfo!!.fileSizeFormatted.contains("ميجابايت"))
    org.junit.Assert.assertTrue(state.directVideoInfo!!.fileSizeBytes > 0)

    // Test analyzing direct video URL produces exactly 1 episode
    homeViewModel.analyzeUrl()
    val analyzedState = homeViewModel.uiState.value
    assertEquals(1, analyzedState.detectedEpisodes.size)
    assertEquals("BigBuckBunny", analyzedState.detectedEpisodes[0].title)
    assertEquals(1, analyzedState.detectedEpisodes[0].episodeNumber)

    // Test downloading direct video creates an independent task
    var navigated = false
    homeViewModel.downloadDirectVideo { navigated = true }
    org.junit.Assert.assertTrue(navigated)

    val tasks = app.downloadManager.downloadsState.value
    val directTask = tasks.firstOrNull { it.downloadUrl == directUrl }
    org.junit.Assert.assertNotNull(directTask)
    assertEquals(com.example.data.model.DownloadStatus.DOWNLOADING, directTask?.status)
    org.junit.Assert.assertTrue(directTask?.localFilePath?.endsWith(".mp4") == true)
  }
}

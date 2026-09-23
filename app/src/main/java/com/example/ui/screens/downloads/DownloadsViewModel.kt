package com.example.ui.screens.downloads

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.EpisodeDownloaderApp
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DownloadFilterTab {
    ALL,
    ACTIVE,
    COMPLETED,
    FAILED
}

data class DownloadsUiState(
    val filterTab: DownloadFilterTab = DownloadFilterTab.ALL,
    val allDownloads: List<DownloadEntity> = emptyList(),
    val filteredDownloads: List<DownloadEntity> = emptyList(),
    val countAll: Int = 0,
    val countActive: Int = 0,
    val countCompleted: Int = 0,
    val countFailed: Int = 0
)

class DownloadsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as EpisodeDownloaderApp
    private val downloadManager = app.downloadManager

    private val _selectedTab = MutableStateFlow(DownloadFilterTab.ALL)

    val uiState: StateFlow<DownloadsUiState> = combine(
        downloadManager.downloadsState,
        _selectedTab
    ) { all, tab ->
        val active = all.filter {
            it.status == DownloadStatus.DOWNLOADING ||
            it.status == DownloadStatus.QUEUED ||
            it.status == DownloadStatus.PAUSED
        }
        val completed = all.filter { it.status == DownloadStatus.COMPLETED }
        val failed = all.filter { it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED }

        val filtered = when (tab) {
            DownloadFilterTab.ALL -> all
            DownloadFilterTab.ACTIVE -> active
            DownloadFilterTab.COMPLETED -> completed
            DownloadFilterTab.FAILED -> failed
        }

        DownloadsUiState(
            filterTab = tab,
            allDownloads = all,
            filteredDownloads = filtered,
            countAll = all.size,
            countActive = active.size,
            countCompleted = completed.size,
            countFailed = failed.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = DownloadsUiState()
    )

    fun setFilterTab(tab: DownloadFilterTab) {
        _selectedTab.value = tab
    }

    fun pauseDownload(id: String) {
        downloadManager.pauseDownload(id)
    }

    fun resumeDownload(id: String) {
        downloadManager.resumeDownload(id)
    }

    fun retryDownload(id: String) {
        downloadManager.retryDownload(id)
    }

    fun cancelDownload(id: String) {
        downloadManager.cancelDownload(id)
    }

    fun deleteDownload(id: String) {
        downloadManager.deleteDownload(id)
    }

    fun pauseAll() {
        downloadManager.pauseAll()
    }

    fun resumeAll() {
        downloadManager.resumeAll()
    }

    fun retryAllFailed() {
        downloadManager.retryAllFailed()
    }

    fun clearCompleted() {
        downloadManager.clearCompleted()
    }
}

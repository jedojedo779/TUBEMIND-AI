package com.example.ui.screens.library

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.EpisodeDownloaderApp
import com.example.R
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.File

data class SeriesGroup(
    val seriesName: String,
    val seasons: Map<Int, List<DownloadEntity>>,
    val totalEpisodes: Int,
    val totalSizeBytes: Long
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as EpisodeDownloaderApp
    private val downloadManager = app.downloadManager

    val seriesGroups: StateFlow<List<SeriesGroup>> = downloadManager.downloadsState.map { all ->
        val completed = all.filter { it.status == DownloadStatus.COMPLETED }
        val bySeries = completed.groupBy { it.seriesName }
        bySeries.map { (series, episodes) ->
            val bySeason = episodes.groupBy { it.seasonNumber }
            SeriesGroup(
                seriesName = series,
                seasons = bySeason,
                totalEpisodes = episodes.size,
                totalSizeBytes = episodes.sumOf { it.totalBytes }
            )
        }.sortedBy { it.seriesName }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    fun deleteEpisode(id: String) {
        downloadManager.deleteDownload(id)
    }

    fun playEpisode(context: Context, filePath: String) {
        val file = File(filePath)
        if (!file.exists()) {
            Toast.makeText(context, context.getString(R.string.error_file_not_found), Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "تشغيل الحلقة"))
        } catch (e: Exception) {
            val msg = context.getString(R.string.error_cannot_play, e.localizedMessage ?: "")
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    fun shareEpisode(context: Context, filePath: String, title: String) {
        val file = File(filePath)
        if (!file.exists()) {
            Toast.makeText(context, context.getString(R.string.error_file_not_found), Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "مشاركة $title"))
        } catch (e: Exception) {
            val msg = context.getString(R.string.error_cannot_share, e.localizedMessage ?: "")
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }
}

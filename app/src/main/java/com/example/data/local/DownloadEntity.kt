package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.example.data.model.DownloadStatus

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey
    val id: String,
    val episodeNumber: Int,
    val title: String,
    val seriesName: String,
    val seasonNumber: Int,
    val downloadUrl: String,
    val localFilePath: String,
    val status: DownloadStatus,
    val progressPercent: Int = 0,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val speedFormatted: String = "0 KB/s",
    val errorMessage: String? = null,
    val duration: String = "",
    val formatQuality: String = "1080p MP4",
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

class Converters {
    @TypeConverter
    fun fromStatus(value: DownloadStatus): String = value.name

    @TypeConverter
    fun toStatus(value: String): DownloadStatus = runCatching {
        DownloadStatus.valueOf(value)
    }.getOrDefault(DownloadStatus.QUEUED)
}

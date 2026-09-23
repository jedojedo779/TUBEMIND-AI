package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DownloadStatus
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusQueued
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun StatusBadge(status: DownloadStatus, modifier: Modifier = Modifier) {
    val (bgColor, dotColor, textRes) = when (status) {
        DownloadStatus.QUEUED -> Triple(
            StatusQueued.copy(alpha = 0.15f),
            StatusQueued,
            R.string.status_queued
        )
        DownloadStatus.DOWNLOADING -> Triple(
            StatusActive.copy(alpha = 0.15f),
            StatusActive,
            R.string.status_downloading
        )
        DownloadStatus.PAUSED -> Triple(
            StatusWarning.copy(alpha = 0.15f),
            StatusWarning,
            R.string.status_paused
        )
        DownloadStatus.COMPLETED -> Triple(
            StatusSuccess.copy(alpha = 0.15f),
            StatusSuccess,
            R.string.status_completed
        )
        DownloadStatus.FAILED -> Triple(
            StatusError.copy(alpha = 0.15f),
            StatusError,
            R.string.status_failed
        )
        DownloadStatus.CANCELLED -> Triple(
            Color.Gray.copy(alpha = 0.15f),
            Color.Gray,
            R.string.status_cancelled
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.labelSmall,
                color = dotColor
            )
        }
    }
}

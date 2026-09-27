package com.example.ui.screens.home

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.EpisodeSource
import com.example.data.model.SourceType
import com.example.ui.components.EpisodeCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToEpisodes: () -> Unit,
    onNavigateToDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val totalSelectedSize = state.detectedEpisodes
        .filter { state.selectedEpisodeIds.contains(it.id) }
        .sumOf { it.fileSizeBytes }

    val formattedTotalSize = formatTotalBytes(totalSelectedSize)

    Box(
        modifier = modifier.fillMaxSize()
    ) {

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                top = 16.dp,
                bottom = 100.dp
            )
        ) {

            // ============================================================
            // ITEM 1: HERO SECTION
            // ============================================================

            item {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    MaterialTheme.colorScheme.primaryContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(
                            modifier = Modifier.width(12.dp)
                        )

                        Column {

                            Text(
                                text = stringResource(
                                    R.string.home_hero_title
                                ),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Text(
                                text = stringResource(
                                    R.string.app_name
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(
                        modifier = Modifier.height(10.dp)
                    )

                    Text(
                        text = stringResource(
                            R.string.home_hero_subtitle
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(
                        modifier = Modifier.height(14.dp)
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                            .copy(alpha = 0.45f)
                    ) {

                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )

                            Spacer(
                                modifier = Modifier.width(10.dp)
                            )

                            Text(
                                text = stringResource(
                                    R.string.legal_disclaimer
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(
                        modifier = Modifier.height(20.dp)
                    )
                }
            }

            // ============================================================
            // ITEM 2: TVmaze SEARCH
            // ============================================================

            item {

                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Text(
                        text = "🎬 البحث عن مسلسل",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme.primaryContainer
                                    .copy(alpha = 0.25f)
                        ),
                        border = BorderStroke(
                            2.dp,
                            MaterialTheme.colorScheme.primary
                                .copy(alpha = 0.4f)
                        )
                    ) {

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {

                            OutlinedTextField(
                                value = state.tvMazeQuery,
                                onValueChange = {
                                    viewModel.onTvMazeQueryChanged(it)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(
                                        "tvmaze_search_input"
                                    ),
                                placeholder = {
                                    Text(
                                        text = "اكتب اسم المسلسل",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                label = {
                                    Text(
                                        text = "اسم المسلسل"
                                    )
                                },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Search
                                ),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboardController?.hide()
                                        viewModel.searchTvMaze()
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor =
                                        MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor =
                                        MaterialTheme.colorScheme.outlineVariant
                                )
                            )

                            Spacer(
                                modifier = Modifier.height(14.dp)
                            )

                            Button(
                                onClick = {
                                    keyboardController?.hide()
                                    viewModel.searchTvMaze()
                                },
                                enabled = !state.isTvMazeSearching,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag(
                                        "tvmaze_search_button"
                                    ),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor =
                                        MaterialTheme.colorScheme.primary
                                )
                            ) {

                                if (state.isTvMazeSearching) {

                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color =
                                            MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp
                                    )

                                    Spacer(
                                        modifier = Modifier.width(10.dp)
                                    )

                                    Text(
                                        text = "جاري البحث...",
                                        fontWeight = FontWeight.SemiBold
                                    )

                                } else {

                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )

                                    Spacer(
                                        modifier = Modifier.width(8.dp)
                                    )

                                    Text(
                                        text = "بحث",
                                        fontWeight = FontWeight.Bold,
                                        style =
                                            MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }

                    Spacer(
                        modifier = Modifier.height(12.dp)
                    )
                }
            }

            // ============================================================
            // TVmaze ERROR
            // ============================================================

            if (state.tvMazeError != null) {

                item {

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("tvmaze_error_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme.errorContainer
                                    .copy(alpha = 0.3f)
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            MaterialTheme.colorScheme.error
                                .copy(alpha = 0.5f)
                        )
                    ) {

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {

                            Text(
                                text =
                                    "⚠️ ${state.tvMazeError ?: "حدث خطأ غير معروف"}",
                                color =
                                    MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            Spacer(
                                modifier = Modifier.height(10.dp)
                            )

                            Button(
                                onClick = {
                                    viewModel.retryTvMaze()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor =
                                        MaterialTheme.colorScheme.error
                                )
                            ) {
                                Text(
                                    text = "إعادة المحاولة",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // ============================================================
            // TVmaze LOADING
            // ============================================================

            if (
                state.isTvMazeSearching &&
                state.tvMazeResults.isEmpty()
            ) {

                item {

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {

                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp
                        )

                        Spacer(
                            modifier = Modifier.width(12.dp)
                        )

                        Text(
                            text = "جاري البحث عن المسلسلات...",
                            style = MaterialTheme.typography.bodyMedium,
                            color =
                                MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // ============================================================
            // TVmaze SEARCH RESULTS
            // ============================================================

            if (state.tvMazeResults.isNotEmpty()) {

                item {

                    Text(
                        text =
                            "نتائج البحث (${state.tvMazeResults.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(
                            top = 12.dp,
                            bottom = 12.dp
                        )
                    )
                }

                items(
                    state.tvMazeResults,
                    key = { it.show.id }
                ) { result ->

                    val show = result.show

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .clickable {
                                viewModel.loadTvMazeEpisodes(result)
                            }
                            .testTag(
                                "tvmaze_result_${show.id}"
                            ),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            MaterialTheme.colorScheme.primary
                                .copy(alpha = 0.3f)
                        )
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment =
                                Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.spacedBy(12.dp)
                        ) {

                            if (show.image?.medium != null) {

                                AsyncImage(
                                    model = show.image.medium,
                                    contentDescription =
                                        show.name ?: "مسلسل",
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(
                                            RoundedCornerShape(10.dp)
                                        ),
                                    contentScale = ContentScale.Crop
                                )

                            } else {

                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(
                                            RoundedCornerShape(10.dp)
                                        )
                                        .background(
                                            MaterialTheme.colorScheme
                                                .surfaceVariant
                                        ),
                                    contentAlignment =
                                        Alignment.Center
                                ) {

                                    Icon(
                                        imageVector =
                                            Icons.Default.PlayCircle,
                                        contentDescription = null,
                                        modifier =
                                            Modifier.size(40.dp),
                                        tint =
                                            MaterialTheme.colorScheme
                                                .onSurfaceVariant
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {

                                Text(
                                    text =
                                        show.name ?: "اسم المسلسل",
                                    style =
                                        MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color =
                                        MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow =
                                        TextOverflow.Ellipsis
                                )

                                if (
                                    !show.premiered.isNullOrBlank()
                                ) {

                                    Text(
                                        text =
                                            "بدأ: ${show.premiered}",
                                        style =
                                            MaterialTheme.typography.bodySmall,
                                        color =
                                            MaterialTheme.colorScheme
                                                .onSurfaceVariant
                                    )
                                }

                                if (
                                    !show.language.isNullOrBlank()
                                ) {

                                    Text(
                                        text =
                                            "اللغة: ${show.language}",
                                        style =
                                            MaterialTheme.typography.bodySmall,
                                        color =
                                            MaterialTheme.colorScheme.primary,
                                        fontWeight =
                                            FontWeight.Medium
                                    )
                                }

                                if (
                                    !show.genres.isNullOrEmpty()
                                ) {

                                    Text(
                                        text =
                                            show.genres.joinToString(
                                                " • "
                                            ),
                                        style =
                                            MaterialTheme.typography.labelSmall,
                                        color =
                                            MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow =
                                            TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Icon(
                                imageVector =
                                    Icons.Default.PlayCircle,
                                contentDescription = "اختر",
                                modifier =
                                    Modifier.size(24.dp),
                                tint =
                                    MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                item {
                    Spacer(
                        modifier = Modifier.height(16.dp)
                    )
                }
            }

            // ============================================================
            // NO SEARCH RESULTS
            // ============================================================

            if (
                state.tvMazeResults.isEmpty() &&
                !state.isTvMazeSearching &&
                state.tvMazeError == null &&
                state.tvMazeQuery.isNotBlank()
            ) {

                item {

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {

                        Text(
                            text =
                                "🔍 لم توجد نتائج لاسم \"${state.tvMazeQuery}\"",
                            style =
                                MaterialTheme.typography.bodyMedium,
                            color =
                                MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                            fontWeight =
                                FontWeight.Medium
                        )
                    }
                }
            }

            // ============================================================
            // DIVIDER
            // ============================================================

            if (state.tvMazeQuery.isNotBlank()) {

                item {

                    HorizontalDivider(
                        modifier =
                            Modifier.padding(vertical = 16.dp),
                        color =
                            MaterialTheme.colorScheme
                                .outlineVariant
                                .copy(alpha = 0.3f)
                    )
                }
            }

            // ============================================================
            // URL ANALYSIS SECTION
            // ============================================================

            item {

                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Text(
                        text = "📎 تحليل الرابط",
                        style =
                            MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color =
                            MaterialTheme.colorScheme.onSurface,
                        modifier =
                            Modifier.padding(bottom = 12.dp)
                    )

                    OutlinedTextField(
                        value = state.urlInput,
                        onValueChange = {
                            viewModel.onUrlChanged(it)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("url_input_field"),
                        placeholder = {
                            Text(
                                text =
                                    stringResource(
                                        R.string.url_input_hint
                                    ),
                                style =
                                    MaterialTheme.typography.bodyMedium
                            )
                        },
                        label = {
                            Text(
                                text =
                                    "أدخل رابط الفيديو أو الموقع"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector =
                                    Icons.Default.Search,
                                contentDescription = null,
                                tint =
                                    MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {

                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {

                                if (state.urlInput.isNotEmpty()) {

                                    IconButton(
                                        onClick = {
                                            viewModel.clearUrl()
                                        },
                                        modifier =
                                            Modifier.testTag(
                                                "btn_clear_url"
                                            )
                                    ) {

                                        Icon(
                                            imageVector =
                                                Icons.Default.Clear,
                                            contentDescription =
                                                stringResource(
                                                    R.string.clear_url
                                                )
                                        )
                                    }

                                } else {

                                    IconButton(
                                        onClick = {

                                            val clipboard =
                                                context.getSystemService(
                                                    Context.CLIPBOARD_SERVICE
                                                ) as ClipboardManager

                                            val clip =
                                                clipboard.primaryClip

                                            if (
                                                clip != null &&
                                                clip.itemCount > 0
                                            ) {

                                                val text =
                                                    clip.getItemAt(0)
                                                        .text
                                                        ?.toString()
                                                        ?: ""

                                                viewModel.onUrlChanged(
                                                    text
                                                )
                                            }
                                        },
                                        modifier =
                                            Modifier.testTag(
                                                "btn_paste_url"
                                            )
                                    ) {

                                        Icon(
                                            imageVector =
                                                Icons.Default.ContentPaste,
                                            contentDescription =
                                                stringResource(
                                                    R.string.paste_url
                                                )
                                        )
                                    }
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                viewModel.analyzeUrl(
                                    onSuccess =
                                        onNavigateToEpisodes
                                )
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor =
                                MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor =
                                MaterialTheme.colorScheme
                                    .outlineVariant
                        )
                    )

                    Spacer(
                        modifier = Modifier.height(14.dp)
                    )

                    Button(
                        onClick = {
                            keyboardController?.hide()
                            viewModel.analyzeUrl(
                                onSuccess =
                                    onNavigateToEpisodes
                            )
                        },
                        enabled = !state.isAnalyzing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("btn_analyze_url"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor =
                                MaterialTheme.colorScheme.primary
                        )
                    ) {

                        if (state.isAnalyzing) {

                            CircularProgressIndicator(
                                modifier =
                                    Modifier.size(22.dp),
                                color =
                                    MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp
                            )

                            Spacer(
                                modifier = Modifier.width(10.dp)
                            )

                            Text(
                                text =
                                    stringResource(
                                        R.string.btn_analyzing
                                    )
                            )

                        } else {

                            Icon(
                                imageVector =
                                    Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier =
                                    Modifier.size(18.dp)
                            )

                            Spacer(
                                modifier = Modifier.width(8.dp)
                            )

                            Text(
                                text =
                                    stringResource(
                                        R.string.btn_analyze
                                    ),
                                fontWeight =
                                    FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(
                        modifier = Modifier.height(18.dp)
                    )
                }
            }

            // ============================================================
            // DIRECT VIDEO
            // ============================================================

            if (state.directVideoInfo != null) {

                val directInfo =
                    state.directVideoInfo!!

                item {

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .testTag("direct_video_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme
                                    .primaryContainer
                                    .copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            MaterialTheme.colorScheme.primary
                        )
                    ) {

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {

                            Row(
                                modifier =
                                    Modifier.fillMaxWidth(),
                                horizontalArrangement =
                                    Arrangement.SpaceBetween,
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {

                                Row(
                                    verticalAlignment =
                                        Alignment.CenterVertically,
                                    horizontalArrangement =
                                        Arrangement.spacedBy(8.dp)
                                ) {

                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                MaterialTheme.colorScheme
                                                    .primary
                                            ),
                                        contentAlignment =
                                            Alignment.Center
                                    ) {

                                        Icon(
                                            imageVector =
                                                Icons.Default.PlayCircle,
                                            contentDescription =
                                                null,
                                            tint =
                                                MaterialTheme.colorScheme
                                                    .onPrimary,
                                            modifier =
                                                Modifier.size(22.dp)
                                        )
                                    }

                                    Column {

                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.direct_video_detected_title
                                                ),
                                            style =
                                                MaterialTheme.typography
                                                    .titleSmall,
                                            fontWeight =
                                                FontWeight.Bold,
                                            color =
                                                MaterialTheme.colorScheme
                                                    .onSurface
                                        )

                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.direct_video_ready_hint
                                                ),
                                            style =
                                                MaterialTheme.typography
                                                    .bodySmall,
                                            color =
                                                MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                        )
                                    }
                                }

                                Surface(
                                    shape =
                                        RoundedCornerShape(8.dp),
                                    color =
                                        MaterialTheme.colorScheme
                                            .primary,
                                    modifier =
                                        Modifier.padding(start = 4.dp)
                                ) {

                                    Text(
                                        text =
                                            directInfo.extension,
                                        style =
                                            MaterialTheme.typography
                                                .labelMedium,
                                        fontWeight =
                                            FontWeight.Bold,
                                        color =
                                            MaterialTheme.colorScheme
                                                .onPrimary,
                                        modifier =
                                            Modifier.padding(
                                                horizontal = 8.dp,
                                                vertical = 4.dp
                                            )
                                    )
                                }
                            }

                            Spacer(
                                modifier =
                                    Modifier.height(14.dp)
                            )

                            Surface(
                                shape =
                                    RoundedCornerShape(12.dp),
                                color =
                                    MaterialTheme.colorScheme.surface,
                                modifier =
                                    Modifier.fillMaxWidth()
                            ) {

                                Column(
                                    modifier =
                                        Modifier.padding(14.dp)
                                ) {

                                    Row(
                                        modifier =
                                            Modifier.fillMaxWidth(),
                                        horizontalArrangement =
                                            Arrangement.SpaceBetween,
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {

                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.direct_video_file_name_label
                                                ),
                                            style =
                                                MaterialTheme.typography
                                                    .bodySmall,
                                            color =
                                                MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                        )

                                        Text(
                                            text =
                                                directInfo.fileName,
                                            style =
                                                MaterialTheme.typography
                                                    .bodyMedium,
                                            fontWeight =
                                                FontWeight.SemiBold,
                                            color =
                                                MaterialTheme.colorScheme
                                                    .onSurface,
                                            maxLines = 1,
                                            overflow =
                                                TextOverflow.Ellipsis,
                                            modifier =
                                                Modifier.padding(
                                                    start = 8.dp
                                                )
                                        )
                                    }

                                    Spacer(
                                        modifier =
                                            Modifier.height(8.dp)
                                    )

                                    HorizontalDivider(
                                        color =
                                            MaterialTheme.colorScheme
                                                .outlineVariant
                                                .copy(alpha = 0.5f)
                                    )

                                    Spacer(
                                        modifier =
                                            Modifier.height(8.dp)
                                    )

                                    Row(
                                        modifier =
                                            Modifier.fillMaxWidth(),
                                        horizontalArrangement =
                                            Arrangement.SpaceBetween,
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {

                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.direct_video_file_size_label
                                                ),
                                            style =
                                                MaterialTheme.typography
                                                    .bodySmall,
                                            color =
                                                MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                        )

                                        Text(
                                            text =
                                                directInfo.fileSizeFormatted,
                                            style =
                                                MaterialTheme.typography
                                                    .bodyMedium,
                                            fontWeight =
                                                FontWeight.Bold,
                                            color =
                                                MaterialTheme.colorScheme
                                                    .primary
                                        )
                                    }
                                }
                            }

                            Spacer(
                                modifier =
                                    Modifier.height(14.dp)
                            )

                            Row(
                                modifier =
                                    Modifier.fillMaxWidth(),
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {

                                Button(
                                    onClick = {
                                        viewModel.downloadDirectVideo(
                                            onNavigateToDownloads
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag(
                                            "btn_download_direct_video"
                                        ),
                                    shape =
                                        RoundedCornerShape(12.dp),
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor =
                                                MaterialTheme.colorScheme
                                                    .primary
                                        )
                                ) {

                                    Icon(
                                        imageVector =
                                            Icons.Default.Download,
                                        contentDescription =
                                            null,
                                        modifier =
                                            Modifier.size(18.dp)
                                    )

                                    Spacer(
                                        modifier =
                                            Modifier.width(6.dp)
                                    )

                                    Text(
                                        text =
                                            stringResource(
                                                R.string.btn_download_direct_video
                                            ),
                                        style =
                                            MaterialTheme.typography
                                                .labelLarge,
                                        fontWeight =
                                            FontWeight.Bold
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        viewModel.analyzeUrl(
                                            onSuccess =
                                                onNavigateToEpisodes
                                        )
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag(
                                            "btn_view_in_episodes"
                                        ),
                                    shape =
                                        RoundedCornerShape(12.dp)
                                ) {

                                    Icon(
                                        imageVector =
                                            Icons.AutoMirrored.Filled
                                                .ListAlt,
                                        contentDescription =
                                            null,
                                        modifier =
                                            Modifier.size(18.dp)
                                    )

                                    Spacer(
                                        modifier =
                                            Modifier.width(4.dp)
                                    )

                                    Text(
                                        text =
                                            stringResource(
                                                R.string.btn_view_in_episodes
                                            ),
                                        style =
                                            MaterialTheme.typography
                                                .labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ============================================================
            // SAMPLE SOURCES
            // ============================================================

            item {

                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Text(
                        text =
                            stringResource(
                                R.string.sample_sources_header
                            ),
                        style =
                            MaterialTheme.typography.titleSmall,
                        fontWeight =
                            FontWeight.SemiBold,
                        color =
                            MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(
                        modifier = Modifier.height(10.dp)
                    )

                    LazyRow(
                        horizontalArrangement =
                            Arrangement.spacedBy(8.dp),
                        contentPadding =
                            PaddingValues(vertical = 4.dp)
                    ) {

                        items(viewModel.sampleSources) { sample ->

                            val isSelected =
                                state.urlInput == sample.url

                            Surface(
                                modifier = Modifier
                                    .clip(
                                        RoundedCornerShape(12.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected)
                                            MaterialTheme.colorScheme
                                                .primary
                                        else
                                            MaterialTheme.colorScheme
                                                .outlineVariant,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        viewModel.selectSampleSource(
                                            sample
                                        )
                                    }
                                    .testTag(
                                        "sample_source_${sample.seriesName}"
                                    ),
                                color =
                                    if (isSelected)
                                        MaterialTheme.colorScheme
                                            .primaryContainer
                                    else
                                        MaterialTheme.colorScheme
                                            .surfaceVariant
                                            .copy(alpha = 0.5f)
                            ) {

                                Row(
                                    modifier =
                                        Modifier.padding(
                                            horizontal = 14.dp,
                                            vertical = 10.dp
                                        ),
                                    verticalAlignment =
                                        Alignment.CenterVertically
                                ) {

                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected)
                                                    MaterialTheme.colorScheme
                                                        .primary
                                                else
                                                    MaterialTheme.colorScheme
                                                        .secondary
                                            )
                                    )

                                    Spacer(
                                        modifier =
                                            Modifier.width(8.dp)
                                    )

                                    Column {

                                        Text(
                                            text = sample.title,
                                            style =
                                                MaterialTheme.typography
                                                    .labelMedium,
                                            fontWeight =
                                                FontWeight.SemiBold,
                                            color =
                                                if (isSelected)
                                                    MaterialTheme.colorScheme
                                                        .onPrimaryContainer
                                                else
                                                    MaterialTheme.colorScheme
                                                        .onSurface
                                        )

                                        Text(
                                            text =
                                                "${sample.episodes.size} حلقات • مجاني مرخص",
                                            style =
                                                MaterialTheme.typography
                                                    .labelSmall,
                                            color =
                                                MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(
                        modifier = Modifier.height(20.dp)
                    )
                }
            }

            // ============================================================
            // DETECTED EPISODES
            // ============================================================

            if (state.detectedEpisodes.isNotEmpty()) {

                // --------------------------------------------------------
                // Episodes banner
                // --------------------------------------------------------

                item {

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(
                                RoundedCornerShape(16.dp)
                            )
                            .border(
                                1.5.dp,
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                onNavigateToEpisodes()
                            }
                            .testTag(
                                "banner_go_to_episodes"
                            ),
                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme
                                    .primaryContainer
                                    .copy(alpha = 0.45f)
                        )
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement =
                                Arrangement.SpaceBetween,
                            verticalAlignment =
                                Alignment.CenterVertically
                        ) {

                            Column(
                                modifier =
                                    Modifier.weight(1f)
                            ) {

                                Text(
                                    text =
                                        state.seriesTitle
                                            ?: stringResource(
                                                R.string
                                                    .analysis_detected_header
                                            ),
                                    style =
                                        MaterialTheme.typography
                                            .titleMedium,
                                    fontWeight =
                                        FontWeight.Bold,
                                    color =
                                        MaterialTheme.colorScheme
                                            .onSurface
                                )

                                Spacer(
                                    modifier =
                                        Modifier.height(4.dp)
                                )

                                Text(
                                    text =
                                        stringResource(
                                            R.string
                                                .detected_episodes_count,
                                            state.detectedEpisodes.size
                                        ),
                                    style =
                                        MaterialTheme.typography
                                            .bodySmall,
                                    color =
                                        MaterialTheme.colorScheme
                                            .primary,
                                    fontWeight =
                                        FontWeight.SemiBold
                                )
                            }

                            Button(
                                onClick =
                                    onNavigateToEpisodes,
                                modifier =
                                    Modifier.testTag(
                                        "btn_open_episodes_list"
                                    ),
                                shape =
                                    RoundedCornerShape(10.dp)
                            ) {

                                Text(
                                    text =
                                        stringResource(
                                            R.string
                                                .episodes_screen_title
                                        ),
                                    style =
                                        MaterialTheme.typography
                                            .labelMedium
                                )
                            }
                        }
                    }

                    Spacer(
                        modifier =
                            Modifier.height(14.dp)
                    )
                }

                // --------------------------------------------------------
                // Episodes header
                // --------------------------------------------------------

                item {

                    Column(
                        modifier =
                            Modifier.fillMaxWidth()
                    ) {

                        Row(
                            modifier =
                                Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                Arrangement.SpaceBetween,
                            verticalAlignment =
                                Alignment.CenterVertically
                        ) {

                            Column {

                                Text(
                                    text =
                                        stringResource(
                                            R.string
                                                .analysis_detected_header
                                        ),
                                    style =
                                        MaterialTheme.typography
                                            .titleMedium,
                                    fontWeight =
                                        FontWeight.Bold,
                                    color =
                                        MaterialTheme.colorScheme
                                            .onSurface
                                )

                                Text(
                                    text =
                                        stringResource(
                                            R.string.selected_count,
                                            state.selectedEpisodeIds.size,
                                            state.detectedEpisodes.size
                                        ),
                                    style =
                                        MaterialTheme.typography
                                            .labelMedium,
                                    color =
                                        MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                )
                            }

                            Row {

                                TextButton(
                                    onClick = {
                                        viewModel.selectAll()
                                    },
                                    modifier =
                                        Modifier.testTag(
                                            "btn_select_all"
                                        )
                                ) {

                                    Text(
                                        text =
                                            stringResource(
                                                R.string.btn_select_all
                                            ),
                                        style =
                                            MaterialTheme.typography
                                                .labelMedium
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        viewModel.deselectAll()
                                    },
                                    modifier =
                                        Modifier.testTag(
                                            "btn_deselect_all"
                                        )
                                ) {

                                    Text(
                                        text =
                                            stringResource(
                                                R.string
                                                    .btn_deselect_all
                                            ),
                                        style =
                                            MaterialTheme.typography
                                                .labelMedium,
                                        color =
                                            MaterialTheme.colorScheme
                                                .error
                                    )
                                }
                            }
                        }

                        Spacer(
                            modifier =
                                Modifier.height(10.dp)
                        )
                    }
                }

                // ========================================================
                // TVmaze EPISODES GROUPED BY SEASON
                // ========================================================

                val episodesBySeason =
                    state.detectedEpisodes
                        .groupBy { it.seasonNumber }
                        .toSortedMap()

                episodesBySeason.forEach { (seasonNumber, seasonEpisodes) ->

                    item(
                        key = "season_$seasonNumber"
                    ) {

                        var isSeasonExpanded by remember(
                            seasonNumber
                        ) {
                            mutableStateOf(
                                seasonNumber ==
                                    episodesBySeason.keys.first()
                            )
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            shape =
                                RoundedCornerShape(16.dp),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor =
                                        MaterialTheme.colorScheme
                                            .primaryContainer
                                            .copy(alpha = 0.30f)
                                ),
                            border =
                                BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme
                                        .primary
                                        .copy(alpha = 0.35f)
                                )
                        ) {

                            Column(
                                modifier =
                                    Modifier.fillMaxWidth()
                            ) {

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            isSeasonExpanded =
                                                !isSeasonExpanded
                                        }
                                        .padding(16.dp),
                                    verticalAlignment =
                                        Alignment.CenterVertically,
                                    horizontalArrangement =
                                        Arrangement.SpaceBetween
                                ) {

                                    Column(
                                        modifier =
                                            Modifier.weight(1f)
                                    ) {

                                        Text(
                                            text =
                                                "الموسم $seasonNumber",
                                            style =
                                                MaterialTheme.typography
                                                    .titleMedium,
                                            fontWeight =
                                                FontWeight.Bold
                                        )

                                        Text(
                                            text =
                                                "${seasonEpisodes.size} حلقات",
                                            style =
                                                MaterialTheme.typography
                                                    .bodySmall,
                                            color =
                                                MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                        )
                                    }

                                    Text(
                                        text =
                                            if (isSeasonExpanded)
                                                "▼"
                                            else
                                                "▶",
                                        color =
                                            MaterialTheme.colorScheme
                                                .primary
                                    )
                                }

                                if (isSeasonExpanded) {

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                start = 8.dp,
                                                end = 8.dp,
                                                bottom = 8.dp
                                            )
                                    ) {

                                        seasonEpisodes
                                            .sortedBy {
                                                it.episodeNumber
                                            }
                                            .forEach { ep ->

                                                val isChecked =
                                                    state.selectedEpisodeIds
                                                        .contains(
                                                            ep.id
                                                        )

                                                EpisodeCard(
                                                    episode = ep,
                                                    isSelected =
                                                        isChecked,
                                                    onToggleSelect = {
                                                        viewModel
                                                            .toggleEpisodeSelection(
                                                                ep.id
                                                            )
                                                    },
                                                    modifier =
                                                        Modifier.padding(
                                                            vertical = 4.dp
                                                        )
                                                )

                                                val episodeSources =
                                                    state.episodeSources[ep.id]
                                                        .orEmpty()

                                                if (episodeSources.isNotEmpty()) {
                                                    EpisodeSourcesSection(
                                                        sources = episodeSources
                                                    )
                                                } else {
                                                    val isScanning =
                                                        ep.fileSizeFormatted ==
                                                            "جاري فحص مصادر التنزيل..."

                                                    Surface(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(
                                                                start = 8.dp,
                                                                end = 8.dp,
                                                                bottom = 6.dp
                                                            ),
                                                        shape =
                                                            RoundedCornerShape(10.dp),
                                                        color =
                                                            MaterialTheme.colorScheme
                                                                .surfaceVariant
                                                                .copy(alpha = 0.45f)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text =
                                                                    if (isScanning) {
                                                                        "🔎 جاري فحص مصادر التنزيل..."
                                                                    } else {
                                                                        "لم يتم فحص مصادر هذه الحلقة بعد"
                                                                    },
                                                                style =
                                                                    MaterialTheme.typography.labelSmall,
                                                                color =
                                                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.weight(1f)
                                                            )

                                                            if (!isScanning) {
                                                                OutlinedButton(
                                                                    onClick = {
                                                                        viewModel.resolveEpisodeSources(ep.id)
                                                                    },
                                                                    contentPadding = PaddingValues(
                                                                        horizontal = 12.dp,
                                                                        vertical = 4.dp
                                                                    )
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Search,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(16.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.width(4.dp))
                                                                    Text("فحص المصادر")
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                    }
                                }
                            }
                        }
                    }
                }

            } else {

                // --------------------------------------------------------
                // No episodes
                // --------------------------------------------------------

                item {

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment =
                            Alignment.Center
                    ) {

                        Text(
                            text =
                                stringResource(
                                    R.string.no_episodes_found
                                ),
                            style =
                                MaterialTheme.typography.bodyMedium,
                            color =
                                MaterialTheme.colorScheme
                                    .onSurfaceVariant
                        )
                    }
                }
            }
        }

        // ================================================================
        // BOTTOM DOWNLOAD BAR
        // ================================================================

        AnimatedVisibility(
            visible =
                state.selectedEpisodeIds.isNotEmpty(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
        ) {

            Surface(
                shape =
                    RoundedCornerShape(18.dp),
                shadowElevation = 8.dp,
                color =
                    MaterialTheme.colorScheme.primaryContainer,
                modifier =
                    Modifier.fillMaxWidth()
            ) {

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = 12.dp
                        ),
                    horizontalArrangement =
                        Arrangement.SpaceBetween,
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Column(
                        modifier =
                            Modifier.weight(1f)
                    ) {

                        Text(
                            text =
                                stringResource(
                                    R.string.btn_download_selected,
                                    state.selectedEpisodeIds.size,
                                    formattedTotalSize
                                ),
                            style =
                                MaterialTheme.typography.titleSmall,
                            fontWeight =
                                FontWeight.Bold,
                            color =
                                MaterialTheme.colorScheme
                                    .onPrimaryContainer
                        )

                        Text(
                            text =
                                state.seriesTitle
                                    ?: stringResource(
                                        R.string
                                            .status_ready_to_queue
                                    ),
                            style =
                                MaterialTheme.typography.labelSmall,
                            color =
                                MaterialTheme.colorScheme
                                    .onPrimaryContainer
                                    .copy(alpha = 0.8f)
                        )
                    }

                    Spacer(
                        modifier =
                            Modifier.width(12.dp)
                    )

                    Button(
                        onClick = {

                            viewModel.downloadSelectedEpisodes {
                                onNavigateToDownloads()
                            }
                        },
                        modifier =
                            Modifier.testTag(
                                "btn_start_batch_download"
                            ),
                        shape =
                            RoundedCornerShape(12.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor =
                                    MaterialTheme.colorScheme
                                        .primary
                            )
                    ) {

                        Icon(
                            imageVector =
                                Icons.Default.Download,
                            contentDescription =
                                null,
                            modifier =
                                Modifier.size(18.dp)
                        )

                        Spacer(
                            modifier =
                                Modifier.width(6.dp)
                        )

                        Text(
                            text =
                                stringResource(
                                    R.string.nav_downloads
                                ),
                            fontWeight =
                                FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}



@Composable
private fun EpisodeSourcesSection(
    sources: List<EpisodeSource>
) {
    val context = LocalContext.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 8.dp,
                end = 8.dp,
                bottom = 8.dp
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor =
                MaterialTheme.colorScheme.surfaceVariant
                    .copy(alpha = 0.35f)
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
                .copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = "📥 المصادر المتاحة (${sources.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            sources.forEach { source ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = source.name.toReadableSourceName(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = source.description.ifBlank {
                                source.type.toArabicLabel()
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val intent =
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(source.url)
                                )
                            context.startActivity(intent)
                        },
                        enabled = source.url.isNotBlank(),
                        contentPadding =
                            PaddingValues(
                                horizontal = 12.dp,
                                vertical = 0.dp
                            ),
                        modifier = Modifier.height(40.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector =
                                if (source.isDirectDownload) {
                                    Icons.Default.Download
                                } else {
                                    Icons.Default.PlayCircle
                                },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )

                        Spacer(
                            modifier = Modifier.width(5.dp)
                        )

                        Text(
                            text =
                                if (source.isDirectDownload) {
                                    "فتح التنزيل"
                                } else {
                                    "فتح المصدر"
                                },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun String.toReadableSourceName(): String {
    return when {
        contains("InternetArchive", ignoreCase = true) ->
            "Internet Archive"

        contains("Archive", ignoreCase = true) ->
            "Internet Archive"

        isBlank() ->
            "مصدر متاح"

        else ->
            this
                .replace("VideoSourceProvider", "")
                .replace("Provider", "")
                .trim()
                .ifBlank { "مصدر متاح" }
    }
}

private fun SourceType.toArabicLabel(): String {
    return when (this) {
        SourceType.DOWNLOAD ->
            "تنزيل مباشر"

        SourceType.STREAM ->
            "مشاهدة"

        SourceType.SUBSCRIPTION ->
            "يتطلب اشتراكًا"

        SourceType.RENT ->
            "إيجار"

        SourceType.BUY ->
            "شراء"
    }
}

private fun formatTotalBytes(
    bytes: Long
): String {

    if (bytes <= 0) {
        return "0 ميجابايت"
    }

    val mb =
        bytes / (1024.0 * 1024.0)

    return if (mb >= 1024) {

        String.format(
            "%.2f جيجابايت",
            mb / 1024.0
        )

    } else {

        String.format(
            "%d ميجابايت",
            mb.toInt()
        )
    }
}

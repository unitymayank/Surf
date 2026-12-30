package com.surf.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.DownloadItem
import com.surf.music.core.model.DownloadType
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.formatBytes
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular

@Composable
fun DownloadsScreen(
    downloads: List<DownloadItem>,
    cacheSizeMb: Int,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current
    var mode by rememberSaveable { mutableStateOf(DownloadType.AUDIO) }
    val totalBytes = remember(downloads) { downloads.sumOf { it.bytesDownloaded } }
    val maxBytes = cacheSizeMb.toLong() * 1024L * 1024L
    val visible = remember(downloads, mode) { downloads.filter { it.type == mode } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Downloads", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                Text("Offline Hi-Res audio & 4K video vault", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Storage manager card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(20.dp), strong = true)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Storage Used", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${formatBytes(totalBytes)} / $cacheSizeMb MB",
                        color = colors.accent,
                        style = MaterialTheme.typography.labelLarge.tabular()
                    )
                }
                LinearProgressIndicator(
                    progress = { if (maxBytes > 0L) (totalBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f) else 0f },
                    color = colors.accent,
                    trackColor = colors.glassBorder.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                )
            }
        }

        // Audio vs 4K Video toggle
        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChip(label = "Lossless Audio", selected = mode == DownloadType.AUDIO, onClick = { mode = DownloadType.AUDIO })
                GlassChip(label = "4K Video", selected = mode == DownloadType.VIDEO_4K, onClick = { mode = DownloadType.VIDEO_4K })
            }
        }

        if (visible.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                        .liquidGlass(RoundedCornerShape(18.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (mode == DownloadType.AUDIO) "No offline audio tracks yet" else "No 4K video downloads yet",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap download on any track or video to save it for offline playback.",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            items(visible, key = { it.id }) { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .liquidGlass(RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.track.title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                        Text(item.status.name, color = colors.accent, style = MaterialTheme.typography.labelSmall)
                    }
                    Text("${item.track.artist} · ${item.qualityLabel}", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(
                        progress = { item.progress.coerceIn(0f, 1f) },
                        color = colors.accent,
                        trackColor = colors.glassBorder.copy(alpha = 0.3f),
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                    )
                }
            }
        }
    }
}

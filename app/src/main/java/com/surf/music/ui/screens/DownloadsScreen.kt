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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.DownloadItem
import com.surf.music.core.model.DownloadStatus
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
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp),
    onPauseDownload: (DownloadItem) -> Unit = {},
    onResumeDownload: (DownloadItem) -> Unit = {},
    onRetryDownload: (DownloadItem) -> Unit = {},
    onCancelDownload: (DownloadItem) -> Unit = {},
    onDeleteDownload: (DownloadItem) -> Unit = {},
    onClearAllDownloads: () -> Unit = {},
    smartOfflineEnabled: Boolean = false,
    onToggleSmartOffline: (Boolean) -> Unit = {}
) {
    val colors = LocalSurfColors.current
    var mode by rememberSaveable { mutableStateOf(DownloadType.AUDIO) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var localSmartOffline by rememberSaveable(smartOfflineEnabled) { mutableStateOf(smartOfflineEnabled) }

    val audioBytes = remember(downloads) { downloads.filter { it.type == DownloadType.AUDIO }.sumOf { it.bytesDownloaded } }
    val videoBytes = remember(downloads) { downloads.filter { it.type == DownloadType.VIDEO_4K }.sumOf { it.bytesDownloaded } }
    val totalBytes = audioBytes + videoBytes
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Downloads", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                    Text("Offline Hi-Res audio & 4K video vault", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                if (downloads.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.danger)
                        Spacer(Modifier.width(4.dp))
                        Text("Clear All", color = colors.danger)
                    }
                }
            }
        }

        // Storage usage meter card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(20.dp), strong = true)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Audio: ${formatBytes(audioBytes)} (${downloads.count { it.type == DownloadType.AUDIO }})",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelSmall.tabular()
                    )
                    Text(
                        "4K Video: ${formatBytes(videoBytes)} (${downloads.count { it.type == DownloadType.VIDEO_4K }})",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelSmall.tabular()
                    )
                }
            }
        }

        // Smart Offline / Auto-download Liked toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(18.dp))
                    .toggleable(
                        value = localSmartOffline,
                        role = Role.Switch,
                        onValueChange = {
                            localSmartOffline = it
                            onToggleSmartOffline(it)
                        }
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.AutoMode, contentDescription = null, tint = colors.accent)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Smart Offline", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text("Auto-download liked tracks on Wi-Fi", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = localSmartOffline, onCheckedChange = null)
            }
        }

        // Audio / 4K Video tabs
        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChip(
                    label = "Audio (${downloads.count { it.type == DownloadType.AUDIO }})",
                    selected = mode == DownloadType.AUDIO,
                    onClick = { mode = DownloadType.AUDIO }
                )
                GlassChip(
                    label = "4K Video (${downloads.count { it.type == DownloadType.VIDEO_4K }})",
                    selected = mode == DownloadType.VIDEO_4K,
                    onClick = { mode = DownloadType.VIDEO_4K }
                )
            }
        }

        if (visible.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                        .liquidGlass(RoundedCornerShape(18.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        if (mode == DownloadType.AUDIO) Icons.Rounded.DownloadDone else Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = if (mode == DownloadType.AUDIO) "No offline audio tracks yet" else "No 4K video downloads yet",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Tap Download on any track, album, or video to save it for offline playback.",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            items(visible, key = { it.id }) { item ->
                DownloadItemCard(
                    item = item,
                    onPause = { onPauseDownload(item) },
                    onResume = { onResumeDownload(item) },
                    onRetry = { onRetryDownload(item) },
                    onCancel = { onCancelDownload(item) },
                    onDelete = { onDeleteDownload(item) }
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear All Downloads?") },
            text = { Text("This will remove ${downloads.size} offline item(s) (${formatBytes(totalBytes)}) from device storage.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAllDownloads()
                    }
                ) { Text("Clear All", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalSurfColors.current
    val pct = (item.progress.coerceIn(0f, 1f) * 100).toInt()
    val statusColor = when (item.status) {
        DownloadStatus.COMPLETED -> colors.success
        DownloadStatus.FAILED -> colors.danger
        DownloadStatus.DOWNLOADING -> colors.accent
        else -> colors.textSecondary
    }
    val bytesLine = if (item.totalBytes > 0L) {
        "${formatBytes(item.bytesDownloaded)} / ${formatBytes(item.totalBytes)} · $pct%"
    } else if (item.bytesDownloaded > 0L) {
        "${formatBytes(item.bytesDownloaded)} · $pct%"
    } else {
        "$pct%"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .liquidGlass(RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.track.title,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${item.track.artist} · ${item.qualityLabel}",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                item.status.name,
                color = statusColor,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        LinearProgressIndicator(
            progress = { item.progress.coerceIn(0f, 1f) },
            color = statusColor,
            trackColor = colors.glassBorder.copy(alpha = 0.3f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(bytesLine, color = colors.textTertiary, style = MaterialTheme.typography.labelSmall.tabular())
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (item.status) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                        IconButton(onClick = onPause, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = colors.textPrimary)
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = colors.textSecondary)
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        IconButton(onClick = onResume, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = colors.accent)
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger)
                        }
                    }
                    DownloadStatus.FAILED -> {
                        IconButton(onClick = onRetry, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = colors.accent)
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger)
                        }
                    }
                    DownloadStatus.COMPLETED -> {
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.danger)
                        }
                    }
                }
            }
        }
        if (!item.errorMessage.isNullOrBlank() && item.status == DownloadStatus.FAILED) {
            Text(item.errorMessage!!, color = colors.danger, style = MaterialTheme.typography.labelSmall)
        }
    }
}

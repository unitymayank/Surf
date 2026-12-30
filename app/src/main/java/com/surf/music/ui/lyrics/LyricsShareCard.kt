package com.surf.music.ui.lyrics

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.surf.music.core.model.LyricsLine
import com.surf.music.core.model.Track
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.theme.LocalArtworkPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class ShareCardTheme(
    val label: String,
    val colors: List<Color>,
    val textColor: Color = Color.White
) {
    ARTWORK("Artwork", listOf(Color(0xFF4F46E5), Color(0xFF0F172A))),
    OBSIDIAN("Obsidian", listOf(Color(0xFF18181B), Color(0xFF000000))),
    SUNSET("Sunset", listOf(Color(0xFFEA580C), Color(0xFF9D174D), Color(0xFF1E1B4B))),
    OCEAN("Ocean", listOf(Color(0xFF0284C7), Color(0xFF0F766E), Color(0xFF0B1120))),
    EMERALD("Emerald", listOf(Color(0xFF059669), Color(0xFF064E3B), Color(0xFF090D0B))),
    ROSE_GOLD("Rose", listOf(Color(0xFFBE185D), Color(0xFF7E22CE), Color(0xFF111827)))
}

private const val MAX_SELECTED_LINES = 4

@Composable
internal fun LyricsShareCardDialog(
    track: Track?,
    allLines: List<LyricsLine>,
    initialIndex: Int,
    includeTranslationDefault: Boolean,
    onDismiss: () -> Unit
) {
    val palette = LocalArtworkPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val safeInitial = initialIndex.coerceIn(0, (allLines.size - 1).coerceAtLeast(0))
    var selectedTheme by rememberSaveable { mutableStateOf(ShareCardTheme.ARTWORK) }
    var includeTranslation by rememberSaveable { mutableStateOf(includeTranslationDefault) }
    var includeWatermark by rememberSaveable { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }

    var selectedIndices by remember(safeInitial, allLines.size) {
        mutableStateOf(
            if (allLines.isEmpty()) emptySet()
            else setOf(safeInitial)
        )
    }

    val chosenLines = remember(selectedIndices, allLines) {
        selectedIndices.sorted().mapNotNull { allLines.getOrNull(it) }
    }

    val gradientColors = remember(selectedTheme, palette) {
        if (selectedTheme == ShareCardTheme.ARTWORK) {
            listOf(palette.primary, palette.secondary, Color(0xFF0B1020))
        } else {
            selectedTheme.colors
        }
    }

    val windowStart = (safeInitial - 2).coerceAtLeast(0)
    val windowEnd = (safeInitial + 5).coerceAtMost(allLines.size)
    val candidateIndices = (windowStart until windowEnd).toList()

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF11131A))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Share Lyric Card",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close share card", tint = Color.White)
                }
            }

            // Live Card Preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(gradientColors))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArtworkCard(
                        track = track,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(44.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track?.title ?: "Surf",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track?.artist ?: "Unknown Artist",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    chosenLines.forEach { line ->
                        Text(
                            text = line.text,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 28.sp
                            )
                        )
                        if (includeTranslation && !line.translation.isNullOrBlank()) {
                            Text(
                                text = line.translation,
                                color = Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                if (includeWatermark) {
                    Text(
                        text = "SURF · HI-RES AUDIO",
                        color = Color.White.copy(alpha = 0.68f),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp)
                    )
                }
            }

            // Theme Swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShareCardTheme.entries.forEach { theme ->
                    val swatchColors = if (theme == ShareCardTheme.ARTWORK) {
                        listOf(palette.primary, palette.secondary)
                    } else {
                        theme.colors
                    }
                    val active = theme == selectedTheme
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (active) 0.16f else 0.06f))
                            .border(
                                width = if (active) 1.5.dp else 0.5.dp,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.2f),
                                shape = CircleShape
                            )
                            .clickable(role = Role.RadioButton) { selectedTheme = theme }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(swatchColors))
                        )
                        Text(
                            text = theme.label,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            // Selectable lyric lines (up to 4)
            if (candidateIndices.size > 1) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 140.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Tap lines to include (${selectedIndices.size}/$MAX_SELECTED_LINES)",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                    candidateIndices.forEach { idx ->
                        val line = allLines[idx]
                        if (line.text.isBlank() || line.isInstrumental) return@forEach
                        val isSelected = idx in selectedIndices
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) Color.White.copy(alpha = 0.14f) else Color.Transparent
                                )
                                .clickable {
                                    selectedIndices = when {
                                        isSelected && selectedIndices.size > 1 -> selectedIndices - idx
                                        !isSelected && selectedIndices.size < MAX_SELECTED_LINES -> selectedIndices + idx
                                        else -> selectedIndices
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (isSelected) Color(0xFF7DD3FC) else Color.White.copy(alpha = 0.18f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = line.text,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Options row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (chosenLines.any { !it.translation.isNullOrBlank() }) {
                    OptionTogglePill(
                        label = "Translation",
                        checked = includeTranslation,
                        onClick = { includeTranslation = !includeTranslation }
                    )
                }
                OptionTogglePill(
                    label = "Surf watermark",
                    checked = includeWatermark,
                    onClick = { includeWatermark = !includeWatermark }
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = onDismiss) {
                    Text("Close", color = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    enabled = !isExporting && chosenLines.isNotEmpty(),
                    onClick = {
                        isExporting = true
                        scope.launch {
                            shareLyricsCardAsPngOrText(
                                context = context,
                                track = track,
                                lines = chosenLines,
                                gradientColors = gradientColors.map { it.toArgb() },
                                includeTranslation = includeTranslation,
                                includeWatermark = includeWatermark
                            )
                            isExporting = false
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0F172A)
                    )
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isExporting) "Rendering…" else "Share PNG")
                }
            }
        }
    }
}

@Composable
private fun OptionTogglePill(
    label: String,
    checked: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (checked) Color.White.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.06f))
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

private suspend fun shareLyricsCardAsPngOrText(
    context: Context,
    track: Track?,
    lines: List<LyricsLine>,
    gradientColors: List<Int>,
    includeTranslation: Boolean,
    includeWatermark: Boolean
) {
    val shareText = buildString {
        lines.forEachIndexed { idx, line ->
            if (idx > 0) append("\n")
            append(line.text)
            if (includeTranslation && !line.translation.isNullOrBlank()) {
                append("\n")
                append(line.translation)
            }
        }
        append("\n— ${track?.title ?: "Surf"} · ${track?.artist ?: "Unknown"}")
    }

    val pngFile = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderLyricsCardBitmap(
                title = track?.title ?: "Surf",
                artist = track?.artist ?: "Unknown Artist",
                lines = lines,
                gradientColors = gradientColors,
                includeTranslation = includeTranslation,
                includeWatermark = includeWatermark
            )
            val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
            val file = File(dir, "surf_lyrics_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()
            file
        }.getOrNull()
    }

    val authority = "${context.packageName}.fileprovider"
    val contentUri = if (pngFile != null) {
        runCatching {
            val hasProvider = context.packageManager.resolveContentProvider(authority, 0) != null
            if (hasProvider) FileProvider.getUriForFile(context, authority, pngFile) else null
        }.getOrNull()
    } else {
        null
    }

    val intent = if (contentUri != null) {
        Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
    }
    context.startActivity(Intent.createChooser(intent, "Share lyrics"))
}

private fun renderLyricsCardBitmap(
    title: String,
    artist: String,
    lines: List<LyricsLine>,
    gradientColors: List<Int>,
    includeTranslation: Boolean,
    includeWatermark: Boolean
): Bitmap {
    val width = 1080
    val paddingX = 96f
    val contentWidth = (width - paddingX * 2).toInt()

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 44f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(205, 255, 255, 255)
        textSize = 32f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 62f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val translationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(200, 255, 255, 255)
        textSize = 38f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    val watermarkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(175, 255, 255, 255)
        textSize = 28f
        letterSpacing = 0.14f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    val layouts = lines.map { line ->
        val mainLayout = StaticLayout.Builder
            .obtain(line.text, 0, line.text.length, lyricPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(8f, 1.12f)
            .build()
        val transLayout = if (includeTranslation && !line.translation.isNullOrBlank()) {
            StaticLayout.Builder
                .obtain(line.translation, 0, line.translation.length, translationPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.1f)
                .build()
        } else null
        mainLayout to transLayout
    }

    val lyricsHeight = layouts.sumOf { (main, trans) ->
        main.height + (trans?.height?.plus(12) ?: 0) + 34
    }
    val height = (280 + lyricsHeight + (if (includeWatermark) 110 else 50)).coerceIn(820, 1920)

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Gradient background
    val colorsArray = when {
        gradientColors.size >= 2 -> gradientColors.toIntArray()
        gradientColors.size == 1 -> intArrayOf(gradientColors[0], AndroidColor.parseColor("#0B1020"))
        else -> intArrayOf(AndroidColor.parseColor("#4F46E5"), AndroidColor.parseColor("#0F172A"))
    }
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            colorsArray, null, Shader.TileMode.CLAMP
        )
    }
    val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
    canvas.drawRoundRect(rect, 64f, 64f, bgPaint)

    // Subtle inner rim
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = AndroidColor.argb(72, 255, 255, 255)
    }
    canvas.drawRoundRect(RectF(2f, 2f, width - 2f, height - 2f), 64f, 64f, borderPaint)

    // Track header
    canvas.drawText(title.take(36), paddingX, 130f, titlePaint)
    canvas.drawText(artist.take(42), paddingX, 178f, artistPaint)

    // Lyric lines
    var y = 260f
    layouts.forEach { (main, trans) ->
        canvas.save()
        canvas.translate(paddingX, y)
        main.draw(canvas)
        canvas.restore()
        y += main.height + 12f
        if (trans != null) {
            canvas.save()
            canvas.translate(paddingX, y)
            trans.draw(canvas)
            canvas.restore()
            y += trans.height + 22f
        } else {
            y += 22f
        }
    }

    if (includeWatermark) {
        canvas.drawText("SURF · HI-RES AUDIO", paddingX, height - 72f, watermarkPaint)
    }

    return bitmap
}

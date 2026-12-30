package com.surf.music.ui.lyrics

import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.surf.music.core.model.LyricsDocument
import com.surf.music.core.model.LyricsLine
import com.surf.music.core.model.LyricsStyle
import com.surf.music.core.model.Track
import com.surf.music.core.rust.LyricsEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.theme.LocalArtworkPalette
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlin.math.abs

private const val HANDS_OFF_COOLDOWN_MS = 4000L

@Composable
fun SyncedLyricsPanel(
    lyrics: LyricsDocument,
    track: Track?,
    positionMs: Long,
    style: LyricsStyle,
    showTranslation: Boolean,
    showRomanization: Boolean,
    onSelectStyle: (LyricsStyle) -> Unit,
    onToggleTranslation: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSurfColors.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()

    var localOffsetMs by rememberSaveable(lyrics.trackId) { mutableLongStateOf(0L) }
    var showShareCard by rememberSaveable { mutableStateOf(false) }
    var shareLineIndex by rememberSaveable(lyrics.trackId) { mutableIntStateOf(0) }
    var showOffsetControls by rememberSaveable { mutableStateOf(false) }
    var userInteractingCooldown by remember { mutableStateOf(false) }

    val effectivePosMs = (positionMs - localOffsetMs).coerceAtLeast(0L)
    val activeIndex = remember(lyrics, effectivePosMs) {
        LyricsEngine.findActiveLineIndex(lyrics, effectivePosMs)
    }

    val centerScrollOffsetPx = remember(density) {
        with(density) { -48.dp.roundToPx() }
    }

    // Track user drag and apply a 4s hands-off cooldown before resuming auto-scroll
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            userInteractingCooldown = true
        } else if (userInteractingCooldown) {
            delay(HANDS_OFF_COOLDOWN_MS)
            userInteractingCooldown = false
        }
    }

    // Reset to top on track switch when pre-intro
    LaunchedEffect(lyrics.trackId) {
        if (activeIndex < 0 && lyrics.lines.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    // Smooth auto-scroll to active line unless user scrolled recently
    LaunchedEffect(activeIndex, userInteractingCooldown, lyrics.trackId) {
        if (activeIndex >= 0 && !userInteractingCooldown && lyrics.isSynced) {
            listState.animateScrollToItem(
                index = (activeIndex - 1).coerceAtLeast(0),
                scrollOffset = centerScrollOffsetPx
            )
        } else if (activeIndex < 0 && !userInteractingCooldown && lyrics.lines.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Style switcher bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LyricsStyle.entries.forEach { entry ->
                GlassChip(
                    label = entry.label,
                    selected = style == entry,
                    onClick = { onSelectStyle(entry) }
                )
            }
        }

        // Meta toolbar: source badge, translation toggle, offset, share card, refresh
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${lyrics.source.name.replace('_', ' ')} · ${lyrics.syncType.name.replace('_', ' ')}",
                color = colors.textTertiary,
                style = MaterialTheme.typography.labelSmall
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleTranslation, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = "Toggle translation",
                        tint = if (showTranslation) colors.accent else colors.textTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = if (localOffsetMs == 0L) "Sync" else "${if (localOffsetMs > 0) "+" else ""}${localOffsetMs}ms",
                    color = if (localOffsetMs != 0L) colors.accent else colors.textSecondary,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showOffsetControls = !showOffsetControls }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                IconButton(
                    onClick = {
                        shareLineIndex = activeIndex.coerceAtLeast(0).coerceAtMost((lyrics.lines.size - 1).coerceAtLeast(0))
                        showShareCard = true
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share lyrics card",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh lyrics",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = showOffsetControls) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .liquidGlass(RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Timing Offset", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = { localOffsetMs -= 100L }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Delay -100ms", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "${if (localOffsetMs > 0) "+" else ""}${localOffsetMs} ms",
                        color = colors.accent,
                        style = MaterialTheme.typography.labelLarge.tabular()
                    )
                    IconButton(onClick = { localOffsetMs += 100L }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Advance +100ms", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        when {
            lyrics.isInstrumental -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        InterludeDots()
                        Spacer(Modifier.height(12.dp))
                        Text("Instrumental", color = colors.textSecondary, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            lyrics.isEmpty -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No lyrics found for this track",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(
                        if (style == LyricsStyle.CENTERED_EDITORIAL) 24.dp else 18.dp
                    )
                ) {
                    itemsIndexed(
                        items = lyrics.lines,
                        key = { idx, line -> "${idx}_${line.startMs}" }
                    ) { index, line ->
                        val isActive = index == activeIndex
                        val distance = abs(index - activeIndex.coerceAtLeast(0))

                        val targetAlpha = when {
                            isActive -> 1f
                            distance == 1 -> 0.62f
                            distance == 2 -> 0.42f
                            else -> 0.28f
                        }
                        val targetScale = if (isActive) 1.03f else 0.96f
                        val animAlpha by animateFloatAsState(targetAlpha, spring(stiffness = 220f), label = "lyricAlpha")
                        val animScale by animateFloatAsState(targetScale, spring(stiffness = 240f), label = "lyricScale")

                        val blurMod = if (
                            style == LyricsStyle.APPLE_BLUR &&
                            !isActive &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        ) {
                            Modifier.blur((distance.coerceAtMost(3) * 1.4f).dp)
                        } else {
                            Modifier
                        }

                        if (line.isInstrumental) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSeekTo(line.startMs) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = if (style == LyricsStyle.CENTERED_EDITORIAL) Alignment.Center else Alignment.CenterStart
                            ) {
                                InterludeDots()
                            }
                        } else {
                            LyricLineItem(
                                line = line,
                                isActive = isActive,
                                positionMs = effectivePosMs,
                                offsetMs = lyrics.offsetMs,
                                style = style,
                                showTranslation = showTranslation,
                                showRomanization = showRomanization,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .scale(animScale)
                                    .alpha(animAlpha)
                                    .then(blurMod)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSeekTo(line.startMs) }
                                    .padding(vertical = 4.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    val shareLine = lyrics.lines.getOrNull(shareLineIndex)
    if (showShareCard && shareLine != null) {
        LyricsShareCardDialog(
            track = track,
            line = shareLine,
            onDismiss = { showShareCard = false }
        )
    }
}

@Composable
private fun LyricLineItem(
    line: LyricsLine,
    isActive: Boolean,
    positionMs: Long,
    offsetMs: Long,
    style: LyricsStyle,
    showTranslation: Boolean,
    showRomanization: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalSurfColors.current
    val palette = LocalArtworkPalette.current
    val align = if (style == LyricsStyle.CENTERED_EDITORIAL) TextAlign.Center else TextAlign.Start

    val baseFontSize = when (style) {
        LyricsStyle.CENTERED_EDITORIAL -> if (isActive) 30.sp else 21.sp
        LyricsStyle.KARAOKE_WORD, LyricsStyle.SYLLABLE_FLUID -> if (isActive) 26.sp else 20.sp
        LyricsStyle.APPLE_BLUR -> if (isActive) 25.sp else 20.sp
        LyricsStyle.TRANSLATION_DUAL -> if (isActive) 22.sp else 17.sp
    }

    Column(
        modifier = modifier,
        horizontalAlignment = if (style == LyricsStyle.CENTERED_EDITORIAL) Alignment.CenterHorizontally else Alignment.Start
    ) {
        if (style == LyricsStyle.TRANSLATION_DUAL && !line.translation.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = line.text,
                    color = if (isActive) colors.textPrimary else colors.textSecondary,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = baseFontSize,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                        lineHeight = (baseFontSize.value * 1.25f).sp
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = line.translation!!,
                    color = if (isActive) colors.accent else colors.textTertiary,
                    style = MaterialTheme.typography.titleMedium.copy(
                        lineHeight = (baseFontSize.value * 1.2f).sp
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        } else if ((style == LyricsStyle.KARAOKE_WORD || style == LyricsStyle.SYLLABLE_FLUID) && isActive && line.words.isNotEmpty()) {
            val activeWordIdx = LyricsEngine.findActiveWordIndex(line, positionMs, offsetMs = offsetMs)
            val glowColor = if (style == LyricsStyle.SYLLABLE_FLUID) palette.primary else colors.accent
            val unlitColor = colors.textSecondary.copy(alpha = 0.55f)
            val annotated = buildAnnotatedString {
                line.words.forEachIndexed { idx, word ->
                    val wordProg = LyricsEngine.wordProgress(word, positionMs, offsetMs = offsetMs)
                    val passed = idx < activeWordIdx || wordProg >= 1f
                    val singing = idx == activeWordIdx && wordProg in 0f..1f
                    val wordColor = when {
                        style == LyricsStyle.SYLLABLE_FLUID && singing -> lerp(unlitColor, glowColor, wordProg.coerceIn(0.15f, 1f))
                        singing -> glowColor
                        passed -> colors.textPrimary
                        else -> unlitColor
                    }
                    val blurRadius = if (style == LyricsStyle.SYLLABLE_FLUID && singing) {
                        8f + 18f * wordProg
                    } else if (singing) {
                        18f
                    } else 0f
                    withStyle(
                        SpanStyle(
                            color = wordColor,
                            fontWeight = if (singing || passed) FontWeight.ExtraBold else FontWeight.SemiBold,
                            shadow = if (singing) {
                                Shadow(color = glowColor.copy(alpha = 0.45f + 0.35f * wordProg), offset = Offset.Zero, blurRadius = blurRadius)
                            } else null
                        )
                    ) {
                        // LyricsEngine preserves original inter-word / syllable whitespace inside word.text
                        append(word.text)
                    }
                }
            }
            Text(
                text = annotated,
                textAlign = align,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = baseFontSize,
                    lineHeight = (baseFontSize.value * 1.28f).sp
                )
            )
        } else {
            Text(
                text = line.text,
                color = if (isActive) colors.textPrimary else colors.textSecondary,
                textAlign = align,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = baseFontSize,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    lineHeight = (baseFontSize.value * 1.25f).sp,
                    shadow = if (isActive && style == LyricsStyle.KARAOKE_WORD) {
                        Shadow(color = colors.accent.copy(alpha = 0.45f), blurRadius = 14f)
                    } else null
                )
            )
        }

        if (showRomanization && !line.romanization.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = line.romanization!!,
                color = colors.textTertiary,
                textAlign = align,
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (showTranslation && style != LyricsStyle.TRANSLATION_DUAL && !line.translation.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = line.translation!!,
                color = if (isActive) colors.accent else colors.textTertiary,
                textAlign = align,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun InterludeDots() {
    val colors = LocalSurfColors.current
    val transition = rememberInfiniteTransition(label = "interlude")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val pulse by transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 700, delayMillis = i * 160, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot$i"
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .scale(0.8f + pulse * 0.28f)
                    .alpha(pulse)
                    .clip(CircleShape)
                    .background(colors.textPrimary)
            )
        }
    }
}

@Composable
private fun LyricsShareCardDialog(
    track: Track?,
    line: LyricsLine,
    onDismiss: () -> Unit
) {
    val palette = LocalArtworkPalette.current
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(palette.primary, palette.secondary, Color(0xFF0F172A))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(28.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ArtworkCard(track = track, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(44.dp))
                    Column {
                        Text(
                            text = track?.title ?: "Surf",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = track?.artist ?: "Unknown Artist",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close share card", tint = Color.White)
                }
            }

            Text(
                text = "“${line.text}”",
                color = Color.White,
                style = MaterialTheme.typography.headlineLarge.copy(lineHeight = 32.sp)
            )
            if (!line.translation.isNullOrBlank()) {
                Text(
                    text = line.translation!!,
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SURF · HI-RES",
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Close", color = Color.White)
                    }
                    Button(
                        onClick = {
                            val shareText = buildString {
                                append("“${line.text}”")
                                if (!line.translation.isNullOrBlank()) append("\n${line.translation}")
                                append("\n— ${track?.title ?: "Surf"} · ${track?.artist ?: "Unknown"}")
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share lyrics"))
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0F172A))
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}

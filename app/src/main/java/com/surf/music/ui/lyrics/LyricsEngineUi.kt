package com.surf.music.ui.lyrics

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surf.music.core.model.LyricsDocument
import com.surf.music.core.model.LyricsLine
import com.surf.music.core.model.LyricsSource
import com.surf.music.core.model.LyricsStyle
import com.surf.music.core.model.Track
import com.surf.music.core.rust.LyricsEngine
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.theme.LocalArtworkPalette
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlin.math.abs

private const val HANDS_OFF_COOLDOWN_MS = 4000L
private const val INTERLUDE_GAP_MS = 3000L
private const val MIN_OFFSET_MS = -2000L
private const val MAX_OFFSET_MS = 2000L

private val BACKGROUND_VOCAL_REGEX = Regex("""^\s*\([^)]+\)\s*$""")

private sealed interface LyricDisplayItem {
    val key: String
    val seekMs: Long

    data class Line(val lineIndex: Int, val data: LyricsLine) : LyricDisplayItem {
        override val key: String get() = "line_${lineIndex}_${data.startMs}"
        override val seekMs: Long get() = data.startMs
    }

    data class InterludeGap(val id: String, val startMs: Long, val endMs: Long) : LyricDisplayItem {
        override val key: String get() = "gap_${id}_${startMs}"
        override val seekMs: Long get() = startMs
    }
}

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
    modifier: Modifier = Modifier,
    onSelectSource: ((LyricsSource) -> Unit)? = null
) {
    val colors = LocalSurfColors.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()

    var localOffsetMs by rememberSaveable(lyrics.trackId) { mutableLongStateOf(0L) }
    var showShareCard by rememberSaveable { mutableStateOf(false) }
    var shareLineIndex by rememberSaveable(lyrics.trackId) { mutableIntStateOf(0) }
    var showOffsetControls by rememberSaveable { mutableStateOf(false) }
    var showProviderSheet by rememberSaveable { mutableStateOf(false) }
    var userInteractingCooldown by remember { mutableStateOf(false) }

    val effectivePosMs = (positionMs - localOffsetMs).coerceAtLeast(0L)
    val activeLineIndex = remember(lyrics, effectivePosMs) {
        LyricsEngine.findActiveLineIndex(lyrics, effectivePosMs)
    }

    // Build display items with LyricGaps interlude dots wherever gap >= 3s
    val displayItems = remember(lyrics) {
        buildDisplayItems(lyrics)
    }

    val activeItemIndex = remember(displayItems, activeLineIndex, effectivePosMs) {
        if (activeLineIndex >= 0) {
            displayItems.indexOfFirst { it is LyricDisplayItem.Line && it.lineIndex == activeLineIndex }
        } else {
            displayItems.indexOfFirst {
                it is LyricDisplayItem.InterludeGap && effectivePosMs in it.startMs until it.endMs
            }
        }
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
        if (activeItemIndex < 0 && displayItems.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    // Smooth auto-scroll to active line/gap unless user scrolled recently
    LaunchedEffect(activeItemIndex, userInteractingCooldown, lyrics.trackId) {
        if (activeItemIndex >= 0 && !userInteractingCooldown && lyrics.isSynced) {
            listState.animateScrollToItem(
                index = (activeItemIndex - 1).coerceAtLeast(0),
                scrollOffset = centerScrollOffsetPx
            )
        } else if (activeItemIndex < 0 && !userInteractingCooldown && displayItems.isNotEmpty()) {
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

        // Meta toolbar: clickable source badge (opens provider picker), translation toggle, offset, share card, refresh
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showProviderSheet = true }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Lyrics providers",
                    tint = colors.accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${lyrics.source.name.replace('_', ' ')} · ${lyrics.syncType.name.replace('_', ' ')}",
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleTranslation, modifier = Modifier.size(48.dp)) {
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
                        shareLineIndex = activeLineIndex.coerceAtLeast(0).coerceAtMost((lyrics.lines.size - 1).coerceAtLeast(0))
                        showShareCard = true
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share lyrics card",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh lyrics",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Expanded timing offset adjuster (-2000ms .. +2000ms + Reset + Tap-to-sync)
        AnimatedVisibility(visible = showOffsetControls) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .liquidGlass(RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Timing Offset (-2s..+2s)",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = "${if (localOffsetMs > 0) "+" else ""}${localOffsetMs} ms",
                        color = colors.accent,
                        style = MaterialTheme.typography.labelLarge.tabular()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OffsetStepChip("-250") {
                            localOffsetMs = (localOffsetMs - 250L).coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
                        }
                        IconButton(
                            onClick = { localOffsetMs = (localOffsetMs - 100L).coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Delay -100ms", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { localOffsetMs = (localOffsetMs + 100L).coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Advance +100ms", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                        }
                        OffsetStepChip("+250") {
                            localOffsetMs = (localOffsetMs + 250L).coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (lyrics.isSynced && lyrics.lines.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.accent.copy(alpha = 0.16f))
                                    .clickable {
                                        val nextIdx = (activeLineIndex + 1).coerceIn(0, lyrics.lines.lastIndex)
                                        val targetLine = lyrics.lines[nextIdx]
                                        val delta = (positionMs - targetLine.startMs).coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
                                        localOffsetMs = delta
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, tint = colors.accent, modifier = Modifier.size(13.dp))
                                Text("Tap sync", color = colors.accent, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(onClick = { localOffsetMs = 0L }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset offset", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        when {
            lyrics.isInstrumental -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        InterludeDots(active = true)
                        Spacer(Modifier.height(12.dp))
                        Text("Instrumental", color = colors.textSecondary, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            lyrics.isEmpty -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "No lyrics found for this track",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        OutlinedButton(onClick = { showProviderSheet = true }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Try another provider")
                        }
                    }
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
                        items = displayItems,
                        key = { _, item -> item.key }
                    ) { itemIndex, item ->
                        when (item) {
                            is LyricDisplayItem.InterludeGap -> {
                                val isActiveGap = effectivePosMs in item.startMs until item.endMs
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSeekTo(item.seekMs) }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    contentAlignment = if (style == LyricsStyle.CENTERED_EDITORIAL) Alignment.Center else Alignment.CenterStart
                                ) {
                                    InterludeDots(active = isActiveGap || !lyrics.isSynced)
                                }
                            }
                            is LyricDisplayItem.Line -> {
                                val line = item.data
                                val isActive = item.lineIndex == activeLineIndex
                                val refIdx = activeItemIndex.coerceAtLeast(0)
                                val distance = abs(itemIndex - refIdx)

                                val isBackgroundVocal = line.isBackground || BACKGROUND_VOCAL_REGEX.matches(line.text)

                                val targetAlpha = when {
                                    isActive && isBackgroundVocal -> 0.85f
                                    isActive -> 1f
                                    distance == 1 -> if (isBackgroundVocal) 0.48f else 0.62f
                                    distance == 2 -> 0.40f
                                    else -> 0.26f
                                }
                                val targetScale = when {
                                    isActive && isBackgroundVocal -> 1.0f
                                    isActive -> 1.03f
                                    else -> 0.96f
                                }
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
                                        InterludeDots(active = isActive)
                                    }
                                } else {
                                    LyricLineItem(
                                        line = line,
                                        isActive = isActive,
                                        isBackgroundVocal = isBackgroundVocal,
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
                                            .padding(
                                                start = if (isBackgroundVocal && style != LyricsStyle.CENTERED_EDITORIAL) 18.dp else 4.dp,
                                                end = 4.dp,
                                                top = if (isBackgroundVocal) 1.dp else 4.dp,
                                                bottom = if (isBackgroundVocal) 2.dp else 4.dp
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShareCard && lyrics.lines.isNotEmpty()) {
        LyricsShareCardDialog(
            track = track,
            allLines = lyrics.lines,
            initialIndex = shareLineIndex,
            includeTranslationDefault = showTranslation,
            onDismiss = { showShareCard = false }
        )
    }

    if (showProviderSheet) {
        LyricsProviderSheet(
            lyrics = lyrics,
            onRefresh = {
                showProviderSheet = false
                onRefresh()
            },
            onSelectSource = { source ->
                showProviderSheet = false
                if (onSelectSource != null) onSelectSource(source) else onRefresh()
            },
            onDismiss = { showProviderSheet = false }
        )
    }
}

private fun buildDisplayItems(lyrics: LyricsDocument): List<LyricDisplayItem> {
    if (lyrics.lines.isEmpty()) return emptyList()
    val result = mutableListOf<LyricDisplayItem>()
    val first = lyrics.lines.first()
    if (lyrics.isSynced && first.startMs >= INTERLUDE_GAP_MS) {
        result.add(LyricDisplayItem.InterludeGap("intro", 0L, first.startMs))
    }
    lyrics.lines.forEachIndexed { idx, line ->
        result.add(LyricDisplayItem.Line(idx, line))
        val next = lyrics.lines.getOrNull(idx + 1)
        if (lyrics.isSynced && next != null && !line.isInstrumental && !next.isInstrumental) {
            val gapStart = if (line.endMs > line.startMs) line.endMs else line.startMs
            if (next.startMs - gapStart >= INTERLUDE_GAP_MS) {
                result.add(LyricDisplayItem.InterludeGap("after_$idx", gapStart, next.startMs))
            }
        }
    }
    return result
}

@Composable
private fun OffsetStepChip(label: String, onClick: () -> Unit) {
    val colors = LocalSurfColors.current
    Text(
        text = label,
        color = colors.textSecondary,
        style = MaterialTheme.typography.labelSmall.tabular(),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

@Composable
private fun LyricLineItem(
    line: LyricsLine,
    isActive: Boolean,
    isBackgroundVocal: Boolean,
    positionMs: Long,
    offsetMs: Long,
    style: LyricsStyle,
    showTranslation: Boolean,
    showRomanization: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalSurfColors.current
    val palette = LocalArtworkPalette.current

    val isSecondaryAgent = !line.agent.isNullOrBlank() && line.agent != "v1"
    val align = when {
        style == LyricsStyle.CENTERED_EDITORIAL -> TextAlign.Center
        isSecondaryAgent -> TextAlign.End
        else -> TextAlign.Start
    }
    val horizontalAlign = when {
        style == LyricsStyle.CENTERED_EDITORIAL -> Alignment.CenterHorizontally
        isSecondaryAgent -> Alignment.End
        else -> Alignment.Start
    }

    val rawFontSize = when (style) {
        LyricsStyle.CENTERED_EDITORIAL -> if (isActive) 30.sp else 21.sp
        LyricsStyle.KARAOKE_WORD, LyricsStyle.SYLLABLE_FLUID -> if (isActive) 26.sp else 20.sp
        LyricsStyle.APPLE_BLUR -> if (isActive) 25.sp else 20.sp
        LyricsStyle.TRANSLATION_DUAL -> if (isActive) 22.sp else 17.sp
    }
    val baseFontSize = if (isBackgroundVocal) (rawFontSize.value * 0.78f).sp else rawFontSize
    val fontStyle = if (isBackgroundVocal) FontStyle.Italic else FontStyle.Normal

    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlign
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
                        fontStyle = fontStyle,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                        lineHeight = (baseFontSize.value * 1.25f).sp
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = line.translation,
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
                    val isBgWord = isBackgroundVocal || word.isBackground
                    val wordColor = when {
                        style == LyricsStyle.SYLLABLE_FLUID && singing -> lerp(unlitColor, glowColor, wordProg.coerceIn(0.15f, 1f))
                        singing -> glowColor
                        passed -> if (isBgWord) colors.textPrimary.copy(alpha = 0.82f) else colors.textPrimary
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
                            fontStyle = if (isBgWord) FontStyle.Italic else FontStyle.Normal,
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
                    fontStyle = fontStyle,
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
                text = line.romanization,
                color = colors.textTertiary,
                textAlign = align,
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (showTranslation && style != LyricsStyle.TRANSLATION_DUAL && !line.translation.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = line.translation,
                color = if (isActive) colors.accent else colors.textTertiary,
                textAlign = align,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun InterludeDots(active: Boolean = true) {
    val colors = LocalSurfColors.current
    val transition = rememberInfiniteTransition(label = "interlude")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val pulse by transition.animateFloat(
                initialValue = if (active) 0.35f else 0.25f,
                targetValue = if (active) 1f else 0.42f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 700, delayMillis = i * 160, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot$i"
            )
            Box(
                modifier = Modifier
                    .size(if (active) 10.dp else 7.dp)
                    .scale(if (active) 0.8f + pulse * 0.28f else 0.9f)
                    .alpha(pulse)
                    .clip(CircleShape)
                    .background(if (active) colors.textPrimary else colors.textTertiary)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LyricsProviderSheet(
    lyrics: LyricsDocument,
    onRefresh: () -> Unit,
    onSelectSource: (LyricsSource) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSurfColors.current
    val providerItems = remember {
        listOf(
            LyricsSource.BETTER_LYRICS to "Word & syllable-synced TTML",
            LyricsSource.LRCLIB to "Community synced LRC database",
            LyricsSource.YTM_TIMED to "YouTube Music timed transcripts",
            LyricsSource.NETEASE to "NetEase word-synced fallback",
            LyricsSource.EMBEDDED to "Local file embedded tags"
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF14161F)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Lyrics Providers",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Active: ${lyrics.source.name.replace('_', ' ')} · ${lyrics.lines.size} lines",
                        color = colors.textTertiary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Button(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Refresh")
                }
            }

            providerItems.forEach { (source, subtitle) ->
                val isCurrent = source == lyrics.source
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) colors.accent.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
                        .border(
                            width = if (isCurrent) 1.dp else 0.5.dp,
                            color = if (isCurrent) colors.accent.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectSource(source) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = source.name.replace('_', ' '),
                            color = if (isCurrent) colors.accent else colors.textPrimary,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = subtitle,
                            color = colors.textTertiary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (isCurrent) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Active provider",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (lyrics.offsetMs != 0L || !lyrics.language.isNullOrBlank()) {
                Text(
                    text = buildString {
                        if (!lyrics.language.isNullOrBlank()) append("Language: ${lyrics.language}")
                        if (lyrics.offsetMs != 0L) {
                            if (isNotEmpty()) append(" · ")
                            append("Embedded offset: ${lyrics.offsetMs}ms")
                        }
                    },
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

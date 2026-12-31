package com.jellycine.ui.screens.player

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.*
import coil3.compose.*
import coil3.request.ImageRequest
import com.jellycine.player.core.ChapterMarker
import com.jellycine.player.core.PlayerConstants.PROGRESS_BAR_HEIGHT_DP
import com.jellycine.resources.*
import kotlin.math.*
import org.jetbrains.compose.resources.*
import com.jellycine.ui.theme.JellyShapes
import com.jellycine.ui.theme.JellyTokens
import com.jellycine.ui.theme.glassSurface

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ControlsOverlay(
    title: String,
    mediaLogoUrl: String? = null,
    seasonEpisodeLabel: String? = null,
    chapterMarkers: List<ChapterMarker> = emptyList(),
    isPlaying: Boolean,
    currentPosition: Long,
    bufferedPosition: Long = 0L,
    duration: Long,
    onBackClick: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isSpatialAudioEnabled: Boolean = false,
    isHdrEnabled: Boolean = false,
    hdrFormat: String = "",
    onShowMediaInfo: () -> Unit = {},
    isLocked: Boolean = false,
    onToggleLock: () -> Unit = {},
    currentStreamingQuality: String = "",
    showPlaybackSettingsButton: Boolean = true,
    onShowPlaybackSettings: () -> Unit = {},
    onShowAudioTrackSelection: () -> Unit = {},
    onShowSubtitleTrackSelection: () -> Unit = {},
    onCycleAspectRatio: () -> Unit = {},
    onSeekBackward: () -> Unit = {},
    onSeekForward: () -> Unit = {},
    seekBackwardSeconds: Int = 30,
    seekForwardSeconds: Int = 30,
    canPlayPreviousEpisode: Boolean = false,
    canPlayNextEpisode: Boolean = false,
    onPlayPreviousEpisode: () -> Unit = {},
    onPlayNextEpisode: () -> Unit = {},
    onScrubStateChange: (Boolean) -> Unit = {},
    // Settings/chapters sheets live in this overlay; the host pauses
    // its controls auto-hide while either sheet is open.
    onSheetOpenChange: (Boolean) -> Unit = {},
    // Existing player volume/brightness (gesture state in PlayerContent),
    // surfaced as sliders when the host provides them. Null = hidden.
    volumeLevel: Float? = null,
    onVolumeChange: ((Float) -> Unit)? = null,
    brightnessLevel: Float? = null,
    onBrightnessChange: ((Float) -> Unit)? = null
) {
    val context = LocalPlatformContext.current
    var scrubPreviewProgress by remember { mutableStateOf<Float?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var logoFailed by remember(mediaLogoUrl) { mutableStateOf(false) }
    val currentOnSheetOpenChange by rememberUpdatedState(onSheetOpenChange)
    LaunchedEffect(showSettingsSheet, showChaptersSheet) {
        currentOnSheetOpenChange(showSettingsSheet || showChaptersSheet)
    }
    DisposableEffect(Unit) {
        onDispose { currentOnSheetOpenChange(false) }
    }
    // Back closes an open sheet before the host's BackHandler exits.
    BackHandler(enabled = showSettingsSheet || showChaptersSheet) {
        showSettingsSheet = false
        showChaptersSheet = false
    }
    val logoRequest = remember(context, mediaLogoUrl) {
        mediaLogoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(coil3.size.Size(520, 160))
                .build()
        }
    }
    val displayedPosition = scrubPreviewProgress
        ?.takeIf { duration > 0L }
        ?.let { (duration * it).toLong() }
        ?: currentPosition
    val remainingPosition = (duration - displayedPosition).coerceAtLeast(0L)
    val hdrBadgeLabel = remember(isHdrEnabled, hdrFormat) {
        if (isHdrEnabled) osdHdrLabel(hdrFormat) else ""
    }
    val useHdr10PlusBadge = hdrBadgeLabel == "HDR10+"
    val useHdr10Badge = hdrBadgeLabel == "HDR10"
    val useHdrBadge = hdrBadgeLabel == "HDR"
    val useDolbyVisionBadge = hdrBadgeLabel == "DV"

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val narrowWidth = maxWidth < 560.dp
        // Top / bottom gradient scrims
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                    )
                )
        )

        // ---- Top bar: back + large logo/title | volume slider + speaker ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                .padding(start = 20.dp, end = 20.dp, top = 16.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isLocked) {
                GlassCircleButton(onClick = onBackClick, size = 44.dp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                if (logoRequest != null && !logoFailed) {
                    AsyncImage(
                        model = logoRequest,
                        contentDescription = "$title logo",
                        contentScale = ContentScale.Fit,
                        onError = { logoFailed = true },
                        modifier = Modifier
                            .height(42.dp)
                            .widthIn(min = 42.dp, max = if (narrowWidth) 150.dp else 200.dp)
                    )
                } else if (title.isNotBlank()) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (volumeLevel != null && onVolumeChange != null) {
                    Slider(
                        value = volumeLevel.coerceIn(0f, 1f),
                        onValueChange = { onVolumeChange(it.coerceIn(0f, 1f)) },
                        modifier = Modifier.width(if (narrowWidth) 72.dp else 120.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Volume",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
                GlassCircleButton(onClick = onToggleLock, size = 44.dp) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Unlock",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // ---- Right edge: brightness sun + vertical glass slider ----
        if (!isLocked && brightnessLevel != null && onBrightnessChange != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BrightnessHigh,
                    contentDescription = "Brightness",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                GlassVerticalSlider(
                    value = brightnessLevel.coerceIn(0.01f, 1f),
                    onValueChange = { onBrightnessChange(it.coerceIn(0.01f, 1f)) }
                )
            }
        }

        // ---- Centre: prev / -seek / 68dp glass play-pause / +seek / next ----
        if (!isLocked) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = if (narrowWidth) 16.dp else 32.dp),
                horizontalArrangement = Arrangement.spacedBy(if (narrowWidth) 14.dp else 28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canPlayPreviousEpisode) {
                    GlassCircleButton(onClick = onPlayPreviousEpisode, size = 54.dp) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = stringResource(Res.string.player_previous_episode),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                GlassCircleButton(onClick = onSeekBackward, size = 56.dp) {
                    Icon(
                        imageVector = replayIcon(seekBackwardSeconds),
                        contentDescription = "Replay $seekBackwardSeconds seconds",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                GlassCircleButton(onClick = onPlayPause, size = 68.dp, strong = true) {
                    if (isPlaying) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(9.dp)
                                    .height(34.dp)
                                    .background(Color.White, RoundedCornerShape(6.dp))
                            )
                            Box(
                                modifier = Modifier
                                    .width(9.dp)
                                    .height(34.dp)
                                    .background(Color.White, RoundedCornerShape(6.dp))
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.White,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
                GlassCircleButton(onClick = onSeekForward, size = 56.dp) {
                    Icon(
                        imageVector = replayforwardIcon(seekForwardSeconds),
                        contentDescription = "Forward $seekForwardSeconds seconds",
                        tint = Color.White,
                        modifier = Modifier
                            .size(34.dp)
                            .graphicsLayer {
                                if (seekForwardSeconds != 5 &&
                                    seekForwardSeconds != 10 &&
                                    seekForwardSeconds != 30
                                ) {
                                    scaleX = -1f
                                }
                            }
                    )
                }
                if (canPlayNextEpisode) {
                    GlassCircleButton(onClick = onPlayNextEpisode, size = 54.dp) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = stringResource(Res.string.player_next_episode),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }

        // ---- Bottom: title block + tabs | icon row, seek, timestamps ----
        if (!isLocked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 24.dp, end = 24.dp, bottom = 14.dp)
                    .align(Alignment.BottomCenter)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        if (!seasonEpisodeLabel.isNullOrBlank()) {
                            Text(
                                text = seasonEpisodeLabel,
                                color = JellyTokens.TextMuted,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                        if (title.isNotBlank()) {
                            Text(
                                text = title,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (hdrBadgeLabel.isNotBlank() || isSpatialAudioEnabled) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hdrBadgeLabel.isNotBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .glassSurface(shape = JellyShapes.Pill)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Image(
                                            painter = painterResource(
                                                when {
                                                    useDolbyVisionBadge -> Res.drawable.dolby_vision_badge
                                                    useHdr10PlusBadge -> Res.drawable.hdr10plus_badge
                                                    useHdr10Badge -> Res.drawable.hdr10_badge
                                                    else -> Res.drawable.hdr_badge
                                                }
                                            ),
                                            contentDescription = osdDescription(hdrBadgeLabel),
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .width(
                                                    when {
                                                        useDolbyVisionBadge -> 48.dp
                                                        useHdr10PlusBadge -> 78.dp
                                                        useHdrBadge -> 58.dp
                                                        else -> 68.dp
                                                    }
                                                )
                                                .height(if (useDolbyVisionBadge) 18.dp else 16.dp)
                                        )
                                    }
                                }
                                if (isSpatialAudioEnabled) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .glassSurface(shape = JellyShapes.Pill)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = vectorResource(Res.drawable.ic_spatial_audio),
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Spatial Audio",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                            Text(
                                text = "Info",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clickable(role = Role.Button) { onShowMediaInfo() }
                                    .padding(horizontal = 2.dp, vertical = 11.dp)
                            )
                            if (chapterMarkers.isNotEmpty()) {
                                Text(
                                    text = "Chapters",
                                    color = JellyTokens.TextSecondary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clickable(role = Role.Button) { showChaptersSheet = true }
                                        .padding(horizontal = 2.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassCircleButton(onClick = onToggleLock, size = 44.dp) {
                            Icon(
                                imageVector = Icons.Outlined.LockOpen,
                                contentDescription = "Lock",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        GlassCircleButton(onClick = onShowSubtitleTrackSelection, size = 44.dp) {
                            Icon(
                                imageVector = Icons.Outlined.Subtitles,
                                contentDescription = "Subtitles",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        GlassCircleButton(onClick = onShowAudioTrackSelection, size = 44.dp) {
                            Icon(
                                imageVector = Icons.Outlined.Audiotrack,
                                contentDescription = "Audio Tracks",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        GlassCircleButton(onClick = onCycleAspectRatio, size = 44.dp) {
                            Icon(
                                imageVector = Icons.Outlined.AspectRatio,
                                contentDescription = "Aspect Ratio",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        GlassCircleButton(onClick = { showSettingsSheet = true }, size = 44.dp) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Playback Settings ($currentStreamingQuality)",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                SeekBar(
                    progress = if (duration > 0 && currentPosition >= 0) {
                        (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    } else 0f,
                    bufferedProgress = if (duration > 0 && bufferedPosition >= 0) {
                        (bufferedPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    } else 0f,
                    duration = duration,
                    chapterMarkers = chapterMarkers,
                    onSeek = onSeek,
                    onScrubProgressChange = {
                        scrubPreviewProgress = it
                        onScrubStateChange(it != null)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTime(displayedPosition),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "-${formatTime(remainingPosition)} / ${formatTime(if (duration > 0) duration else 0L)}",
                        color = JellyTokens.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // ---- Settings sheet: existing controls only ----
        if (showSettingsSheet && !isLocked) {
            PlayerSheet(onDismiss = { showSettingsSheet = false }) {
                SheetRow(
                    label = "Aspect Ratio",
                    value = "Tap to cycle",
                    onClick = {
                        showSettingsSheet = false
                        onCycleAspectRatio()
                    }
                )
                if (showPlaybackSettingsButton) {
                    SheetRow(
                        label = "Quality",
                        value = currentStreamingQuality.ifBlank { "Original" },
                        onClick = {
                            showSettingsSheet = false
                            onShowPlaybackSettings()
                        }
                    )
                }
                SheetRow(
                    label = "Audio",
                    value = "",
                    onClick = {
                        showSettingsSheet = false
                        onShowAudioTrackSelection()
                    }
                )
                SheetRow(
                    label = "Subtitles",
                    value = "",
                    onClick = {
                        showSettingsSheet = false
                        onShowSubtitleTrackSelection()
                    }
                )
                SheetRow(
                    label = "Media Info",
                    value = "",
                    onClick = {
                        showSettingsSheet = false
                        onShowMediaInfo()
                    }
                )
            }
        }

        // ---- Chapters sheet: existing markers, seek via onSeek ----
        if (showChaptersSheet && !isLocked && chapterMarkers.isNotEmpty()) {
            PlayerSheet(onDismiss = { showChaptersSheet = false }) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    chapterMarkers.forEachIndexed { index, marker ->
                        SheetRow(
                            label = marker.label?.takeIf { it.isNotBlank() }
                                ?: "Chapter ${index + 1}",
                            value = formatTime(marker.positionMs),
                            onClick = {
                                showChaptersSheet = false
                                if (duration > 0L) {
                                    onSeek(
                                        (marker.positionMs.toFloat() / duration.toFloat())
                                            .coerceIn(0f, 1f)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassCircleButton(
    onClick: () -> Unit,
    size: Dp,
    strong: Boolean = false,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .glassSurface(
                shape = CircleShape,
                fill = if (strong) JellyTokens.GlassFillStrong else JellyTokens.GlassFill
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun GlassVerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var heightPx by remember { mutableIntStateOf(0) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    Box(
        modifier = modifier
            .width(36.dp)
            .height(150.dp)
            .clip(JellyShapes.Pill)
            .glassSurface(shape = JellyShapes.Pill)
            // Padding before size/pointer handling so tap/drag offsets
            // map onto the inner fill track, not the outer glass box.
            .padding(6.dp)
            .onSizeChanged { heightPx = it.height }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (heightPx > 0) {
                        currentOnValueChange(
                            (1f - offset.y / heightPx.toFloat()).coerceIn(0.01f, 1f)
                        )
                    }
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    if (heightPx > 0) {
                        currentOnValueChange(
                            (1f - change.position.y / heightPx.toFloat())
                                .coerceIn(0.01f, 1f)
                        )
                    }
                }
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(value.coerceIn(0f, 1f))
                .background(Color.White, JellyShapes.Pill)
        )
    }
}

@Composable
private fun BoxScope.PlayerSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val sheetMaxHeight = with(density) {
        LocalWindowInfo.current.containerSize.height.toDp() * 0.85f
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onDismiss)
    )
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .background(
                color = JellyTokens.ElevatedSurface.copy(alpha = 0.97f),
                shape = JellyShapes.Container
            )
            .border(
                width = JellyTokens.GlassStrokeWidth,
                color = JellyTokens.GlassStroke,
                shape = JellyShapes.Container
            )
            .heightIn(max = sheetMaxHeight)
            .clip(JellyShapes.Container)
            .verticalScroll(rememberScrollState())
            // Consume taps on the sheet itself so they do not fall
            // through to the scrim and dismiss it.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
            .padding(horizontal = 22.dp, vertical = 14.dp),
        content = content
    )
}

@Composable
private fun SheetRow(
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (value.isNotBlank()) {
                Text(
                    text = value,
                    color = JellyTokens.TextMuted,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = JellyTokens.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

fun replayIcon(seconds: Int): ImageVector {
    return when (seconds) {
        5 -> Icons.Filled.Replay5
        10 -> Icons.Filled.Replay10
        30 -> Icons.Filled.Replay30
        else -> Icons.Filled.Replay
    }
}

fun replayforwardIcon(seconds: Int): ImageVector {
    return when (seconds) {
        5 -> Icons.Filled.Forward5
        10 -> Icons.Filled.Forward10
        30 -> Icons.Filled.Forward30
        else -> Icons.Filled.Replay
    }
}

@Composable
private fun SeekBar(
    progress: Float,
    bufferedProgress: Float = 0f,
    duration: Long,
    chapterMarkers: List<ChapterMarker>,
    onSeek: (Float) -> Unit,
    onScrubProgressChange: (Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    var scrubProgress by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    var dragActive by remember { mutableStateOf(false) }
    var widthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentOnScrubProgressChange by rememberUpdatedState(onScrubProgressChange)
    val currentProgress by rememberUpdatedState(progress)
    val trackHeightFraction by animateFloatAsState(
        targetValue = if (dragActive) 0.95f else 0.55f,
        label = "seekTrackHeight"
    )
    val thumbRadiusFraction by animateFloatAsState(
        targetValue = if (dragActive) 0.52f else 0.36f,
        label = "seekThumbRadius"
    )
    // Hit area is 28dp tall with the 12dp canvas at the bottom, so the
    // bubble offset is 16dp less than it was for a 12dp-tall box.
    val bubbleYOffsetPx = with(density) { (-26).dp.roundToPx() }

    LaunchedEffect(progress) {
        if (!dragActive) {
            scrubProgress = progress.coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = modifier
            .height(28.dp)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(Unit) {
                awaitEachGesture {
                    if (widthPx <= 0) return@awaitEachGesture
                    val down = awaitFirstDown()
                    down.consume()
                    dragActive = true
                    scrubProgress = (down.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                    currentOnScrubProgressChange(scrubProgress)
                    val completed = drag(down.id) { change ->
                        change.consume()
                        scrubProgress = (change.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        currentOnScrubProgressChange(scrubProgress)
                    }
                    dragActive = false
                    if (completed) {
                        currentOnSeek(scrubProgress)
                    } else {
                        scrubProgress = currentProgress.coerceIn(0f, 1f)
                    }
                    currentOnScrubProgressChange(null)
                }
            }
    ) {
        val renderedProgress = scrubProgress.coerceIn(0f, 1f)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(PROGRESS_BAR_HEIGHT_DP.dp)
                .align(Alignment.BottomCenter)
        ) {
            val trackHeight = size.height * trackHeightFraction
            drawSeekTrack(
                progress = renderedProgress,
                bufferedProgress = bufferedProgress,
                duration = duration,
                chapterMarkers = chapterMarkers,
                trackHeight = trackHeight,
                trackInset = 2.dp.toPx(),
                style = PhoneSeekTrackStyle,
                thumbRadius = if (renderedProgress > 0f) size.height * thumbRadiusFraction else null
            )
        }

        AnimatedVisibility(
            visible = dragActive && duration > 0L && widthPx > 0,
            modifier = Modifier
                .align(Alignment.TopStart)
                .wrapContentSize(unbounded = true)
                .zIndex(1f)
                .offset {
                    val thumbCenterX = (widthPx * renderedProgress).roundToInt()
                    val bubbleHalfPx = 32.dp.roundToPx()
                    val bubbleX = (thumbCenterX - bubbleHalfPx)
                        .coerceIn(0, (widthPx - bubbleHalfPx * 2).coerceAtLeast(0))
                    IntOffset(bubbleX, bubbleYOffsetPx)
                },
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = JellyTokens.ElevatedSurface.copy(alpha = 0.95f),
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 4.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Text(
                    text = formatTime((duration * renderedProgress).toLong()),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

class SeekTrackStyle(
    val trackColor: Color,
    val bufferedColor: Color,
    val playedColor: Color,
    val markerColor: Color,
    val markerSpacing: Dp,
    val markerStrokeWidth: Dp
)

private val PhoneSeekTrackStyle = SeekTrackStyle(
    trackColor = Color.White.copy(alpha = 0.28f),
    bufferedColor = Color.White.copy(alpha = 0.55f),
    playedColor = JellyTokens.Accent,
    markerColor = Color.White.copy(alpha = 0.95f),
    markerSpacing = 6.dp,
    markerStrokeWidth = 1.5.dp
)

fun DrawScope.drawSeekTrack(
    progress: Float,
    bufferedProgress: Float,
    duration: Long,
    chapterMarkers: List<ChapterMarker>,
    trackHeight: Float,
    trackInset: Float,
    style: SeekTrackStyle,
    thumbRadius: Float? = null
) {
    val yOffset = size.height / 2
    val trackStart = Offset(trackInset, yOffset)
    val trackEnd = Offset(size.width - trackInset, yOffset)
    val trackWidth = trackEnd.x - trackStart.x
    val markerSpacingPx = style.markerSpacing.toPx()
    val markerStrokeWidth = style.markerStrokeWidth.toPx()
    val markerVerticalInset = 1.dp.toPx()

    drawLine(
        color = style.trackColor,
        start = trackStart,
        end = trackEnd,
        strokeWidth = trackHeight,
        cap = StrokeCap.Round
    )

    if (bufferedProgress > 0f) {
        drawLine(
            color = style.bufferedColor,
            start = trackStart,
            end = Offset(trackStart.x + trackWidth * bufferedProgress.coerceIn(0f, 1f), yOffset),
            strokeWidth = trackHeight,
            cap = StrokeCap.Round
        )
    }

    if (progress > 0f) {
        drawLine(
            color = style.playedColor,
            start = trackStart,
            end = Offset(trackStart.x + trackWidth * progress, yOffset),
            strokeWidth = trackHeight,
            cap = StrokeCap.Round
        )
    }

    if (duration > 0L && chapterMarkers.isNotEmpty()) {
        var lastMarkerX = Float.NEGATIVE_INFINITY
        chapterMarkers.forEach { marker ->
            val markerProgress = (marker.positionMs.toFloat() / duration.toFloat())
                .coerceIn(0f, 1f)
            if (markerProgress <= 0f || markerProgress >= 1f) return@forEach

            val markerX = trackStart.x + trackWidth * markerProgress
            if (abs(markerX - lastMarkerX) < markerSpacingPx) return@forEach

            drawLine(
                color = style.markerColor,
                start = Offset(markerX, yOffset - trackHeight / 2f + markerVerticalInset),
                end = Offset(markerX, yOffset + trackHeight / 2f - markerVerticalInset),
                strokeWidth = markerStrokeWidth,
                cap = StrokeCap.Round
            )
            lastMarkerX = markerX
        }
    }

    if (thumbRadius != null) {
        drawCircle(
            color = Color.White,
            radius = thumbRadius,
            center = Offset(trackStart.x + trackWidth * progress, yOffset)
        )
    }
}

fun formatTime(timeMs: Long): String {
    val totalSeconds = timeMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    } else {
        "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    }
}

@Preview(
    name = "Controls - Playing",
    showBackground = true,
    widthDp = 800,
    heightDp = 450,
    backgroundColor = 0xFF000000
)
@Composable
fun ControlsOverlayPreviewPlaying() {
    ControlsOverlay(
        title = "The Matrix Reloaded",
        chapterMarkers = listOf(
            ChapterMarker(positionMs = 540000L, label = "Chapter 1"),
            ChapterMarker(positionMs = 1740000L, label = "Chapter 2"),
            ChapterMarker(positionMs = 3120000L, label = "Chapter 3")
        ),
        isPlaying = true,
        currentPosition = 1800000L,
        duration = 8280000L,
        onBackClick = { },
        onPlayPause = { },
        onSeek = { },
        isSpatialAudioEnabled = true,
        onShowMediaInfo = { },
        isLocked = false,
        onToggleLock = { },
        onShowAudioTrackSelection = { },
        onShowSubtitleTrackSelection = { },
        onCycleAspectRatio = { },
        onSeekBackward = { },
        onSeekForward = { },
        canPlayPreviousEpisode = true,
        canPlayNextEpisode = true
    )
}

@Preview(
    name = "Controls - Paused",
    showBackground = true,
    widthDp = 800,
    heightDp = 450,
    backgroundColor = 0xFF000000
)
@Composable
fun ControlsOverlayPreviewPaused() {
    ControlsOverlay(
        title = "Inception",
        chapterMarkers = listOf(
            ChapterMarker(positionMs = 600000L, label = "Dream 1"),
            ChapterMarker(positionMs = 2520000L, label = "Dream 2"),
            ChapterMarker(positionMs = 5100000L, label = "Dream 3")
        ),
        isPlaying = false,
        currentPosition = 3600000L,
        duration = 8880000L,
        onBackClick = { },
        onPlayPause = { },
        onSeek = { },
        isSpatialAudioEnabled = false,
        onShowMediaInfo = { },
        isLocked = false,
        onToggleLock = { },
        onShowAudioTrackSelection = { },
        onShowSubtitleTrackSelection = { },
        onCycleAspectRatio = { },
        onSeekBackward = { },
        onSeekForward = { }
    )
}

@Preview(
    name = "Seekbar",
    showBackground = true,
    widthDp = 400,
    heightDp = 50,
    backgroundColor = 0xFF000000
)
@Composable
fun SeekBarPreview() {
    SeekBar(
        progress = 0.35f,
        bufferedProgress = 0.60f,
        duration = 7200000L,
        chapterMarkers = listOf(
            ChapterMarker(positionMs = 900000L, label = "Intro"),
            ChapterMarker(positionMs = 2400000L, label = "Chapter 2"),
            ChapterMarker(positionMs = 4800000L, label = "Chapter 3"),
            ChapterMarker(positionMs = 6300000L, label = "Credits")
        ),
        onSeek = { },
        onScrubProgressChange = { },
        modifier = Modifier.padding(16.dp)
    )
}

private fun osdHdrLabel(format: String): String {
    val trimmedFormat = format.trim()
    return when {
        trimmedFormat.contains("dolby vision", ignoreCase = true) -> "DV"
        trimmedFormat.contains("hdr10+", ignoreCase = true) -> "HDR10+"
        trimmedFormat.contains("hdr10", ignoreCase = true) -> "HDR10"
        trimmedFormat.equals("hdr", ignoreCase = true) -> "HDR"
        else -> ""
    }
}

private fun osdDescription(label: String): String {
    return if (label == "DV") "Dolby Vision" else label
}
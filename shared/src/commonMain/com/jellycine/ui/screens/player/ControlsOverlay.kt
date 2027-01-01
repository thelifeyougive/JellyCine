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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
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
    // Current aspect-ratio mode from PlayerState (host-threaded); the
    // settings sheet shows it as the row value instead of "Tap to cycle".
    aspectRatioMode: String = "Fit",
    // Host-computed playback-settings label/value: Quality + streaming
    // quality when video transcoding is allowed, otherwise
    // Audio Transcoding + the audio transcode mode. Blank value falls
    // back to currentStreamingQuality for previews/legacy callers.
    playbackSettingsLabel: String = "Quality",
    playbackSettingsValue: String = "",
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
    onBrightnessChange: ((Float) -> Unit)? = null,
    // Orientation override for the settings sheet (next to Aspect
    // Ratio): the host forces landscape on player entry, this lets
    // the user pin portrait instead (e.g. 9:16 video). Null callback
    // = host can't lock orientation, row hidden. The lock button
    // stays controls-only and is unaffected.
    portraitOrientation: Boolean = false,
    onToggleOrientation: (() -> Unit)? = null
) {
    val context = LocalPlatformContext.current
    var scrubPreviewProgress by remember { mutableStateOf<Float?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var logoFailed by remember(mediaLogoUrl) { mutableStateOf(false) }
    val currentOnSheetOpenChange by rememberUpdatedState(onSheetOpenChange)
    // Report only actual open/close transitions: the initial closed
    // state and disposal must not reset the host auto-hide timer.
    var lastReportedSheetOpen by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(showSettingsSheet, showChaptersSheet) {
        val sheetOpen = showSettingsSheet || showChaptersSheet
        if (lastReportedSheetOpen != sheetOpen) {
            val isInitialReport = lastReportedSheetOpen == null
            lastReportedSheetOpen = sheetOpen
            if (!isInitialReport || sheetOpen) {
                currentOnSheetOpenChange(sheetOpen)
            }
        }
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
    val effectivePlaybackSettingsValue = playbackSettingsValue.ifBlank {
        currentStreamingQuality.ifBlank { "Original" }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val narrowWidth = maxWidth < 560.dp
        // Portrait video frame (~200dp tall): compact overlay so
        // top/centre/bottom rows fit inside the picture.
        val compactFrame = maxHeight < 300.dp
        // Top / bottom gradient scrims: full width edge-to-edge
        // (including under the landscape cutout), heights capped as a
        // fraction of the frame so in landscape (~360dp tall) they
        // don't overlap and darken the whole picture; portrait keeps
        // the original 150/240dp.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(minOf(150.dp, maxHeight * 0.35f))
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
                .height(minOf(240.dp, maxHeight * 0.55f))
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
                // In landscape the punch-hole cutout sits on a side
                // edge, not the top: inset horizontally as well so
                // back/title/volume (and the unlock button) clear it.
                .windowInsetsPadding(
                    WindowInsets.displayCutout.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                    )
                )
                .padding(start = 16.dp, end = 16.dp, top = if (compactFrame) 8.dp else 16.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isLocked) {
                GlassCircleButton(onClick = onBackClick, size = 44.dp, label = "Back") {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                // Weighted slot so a long title/logo ellipsizes within the
                // remaining width instead of pushing the volume slider
                // off a narrow screen.
                Box(modifier = Modifier.weight(1f)) {
                    if (logoRequest != null && !logoFailed) {
                        AsyncImage(
                            model = logoRequest,
                            contentDescription = "$title logo",
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            onError = { logoFailed = true },
                            modifier = Modifier
                                .height(42.dp)
                                .widthIn(min = 42.dp, max = if (narrowWidth) 150.dp else 200.dp)
                        )
                    } else if (title.isNotBlank()) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = if (narrowWidth) 22.sp else 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!compactFrame && volumeLevel != null && onVolumeChange != null) {
                    Slider(
                        value = volumeLevel.coerceIn(0f, 1f),
                        onValueChange = { onVolumeChange(it.coerceIn(0f, 1f)) },
                        modifier = Modifier
                            .width(if (narrowWidth) 72.dp else 120.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Volume"
                            },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
                GlassCircleButton(onClick = onToggleLock, size = 44.dp, label = "Unlock") {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // ---- Right edge: brightness sun + vertical glass slider ----
        if (!compactFrame && !isLocked && brightnessLevel != null && onBrightnessChange != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    // Clear the cutout when it's on the end edge
                    // (landscape rotated the other way).
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.only(WindowInsetsSides.End)
                    )
                    .padding(end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BrightnessHigh,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                GlassVerticalSlider(
                    value = brightnessLevel.coerceIn(0.01f, 1f),
                    onValueChange = { onBrightnessChange(it.coerceIn(0.01f, 1f)) }
                )
            }
        }

        // ---- Centre: prev / -seek / glass play-pause / +seek / next ----
        // On narrow widths with both episode buttons present the whole
        // cluster shrinks so it fits instead of clipping at the edges.
        if (!isLocked) {
            val shrinkCentre = narrowWidth && canPlayPreviousEpisode && canPlayNextEpisode
            val episodeButtonSize = if (compactFrame) 40.dp else if (shrinkCentre) 44.dp else 54.dp
            val seekButtonSize = if (compactFrame) 44.dp else if (shrinkCentre) 48.dp else 56.dp
            val playButtonSize = if (compactFrame) 52.dp else if (shrinkCentre) 60.dp else 68.dp
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = if (narrowWidth) 16.dp else 32.dp),
                horizontalArrangement = Arrangement.spacedBy(
                    when {
                        shrinkCentre -> 10.dp
                        narrowWidth -> 14.dp
                        else -> 28.dp
                    }
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canPlayPreviousEpisode) {
                    GlassCircleButton(
                        onClick = onPlayPreviousEpisode,
                        size = episodeButtonSize,
                        label = stringResource(Res.string.player_previous_episode)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(if (shrinkCentre) 26.dp else 30.dp)
                        )
                    }
                }
                GlassCircleButton(
                    onClick = onSeekBackward,
                    size = seekButtonSize,
                    label = "Replay $seekBackwardSeconds seconds"
                ) {
                    Icon(
                        imageVector = replayIcon(seekBackwardSeconds),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (shrinkCentre) 30.dp else 34.dp)
                    )
                }
                GlassCircleButton(
                    onClick = onPlayPause,
                    size = playButtonSize,
                    strong = true,
                    label = stringResource(
                        if (isPlaying) Res.string.pause else Res.string.play
                    )
                ) {
                    if (isPlaying) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(9.dp)
                                    .height(if (shrinkCentre) 30.dp else 34.dp)
                                    .background(Color.White, RoundedCornerShape(6.dp))
                            )
                            Box(
                                modifier = Modifier
                                    .width(9.dp)
                                    .height(if (shrinkCentre) 30.dp else 34.dp)
                                    .background(Color.White, RoundedCornerShape(6.dp))
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(if (shrinkCentre) 38.dp else 44.dp)
                        )
                    }
                }
                GlassCircleButton(
                    onClick = onSeekForward,
                    size = seekButtonSize,
                    label = "Forward $seekForwardSeconds seconds"
                ) {
                    Icon(
                        imageVector = replayforwardIcon(seekForwardSeconds),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(if (shrinkCentre) 30.dp else 34.dp)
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
                    GlassCircleButton(
                        onClick = onPlayNextEpisode,
                        size = episodeButtonSize,
                        label = stringResource(Res.string.player_next_episode)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(if (shrinkCentre) 26.dp else 30.dp)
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
                    // Title/icon row/seek/timestamps also clear the
                    // side cutout in landscape, not just the nav bar.
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                    )
                    .padding(
                        start = if (narrowWidth) 16.dp else 24.dp,
                        end = if (narrowWidth) 16.dp else 24.dp,
                        bottom = 14.dp
                    )
                    .align(Alignment.BottomCenter)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Weighted (not fill=false) so title/tabs ellipsize
                    // inside the space left by the icon row on narrow
                    // widths instead of being clipped by it.
                    Column(modifier = Modifier.weight(1f)) {
                        if (!compactFrame && !seasonEpisodeLabel.isNullOrBlank()) {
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
                        if (!compactFrame && title.isNotBlank()) {
                            Text(
                                text = title,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!compactFrame && (hdrBadgeLabel.isNotBlank() || isSpatialAudioEnabled)) {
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(
                                if (narrowWidth) 16.dp else 22.dp
                            )
                        ) {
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

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(
                            if (narrowWidth) 6.dp else 10.dp
                        )
                    ) {
                        val bottomButtonSize = if (narrowWidth) 40.dp else 44.dp
                        GlassCircleButton(
                            onClick = onToggleLock,
                            size = bottomButtonSize,
                            label = "Lock"
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LockOpen,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        GlassCircleButton(
                            onClick = onShowSubtitleTrackSelection,
                            size = bottomButtonSize,
                            label = stringResource(Res.string.player_dialog_subtitles_title)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Subtitles,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        GlassCircleButton(
                            onClick = onShowAudioTrackSelection,
                            size = bottomButtonSize,
                            label = stringResource(Res.string.player_dialog_audio_title)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Audiotrack,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        GlassCircleButton(
                            onClick = onCycleAspectRatio,
                            size = bottomButtonSize,
                            label = "Aspect Ratio"
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AspectRatio,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        GlassCircleButton(
                            onClick = { showSettingsSheet = true },
                            size = bottomButtonSize,
                            label = "Playback Settings ($effectivePlaybackSettingsValue)"
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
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
            PlayerSheet(
                onDismiss = { showSettingsSheet = false },
                sheetMaxHeight = minOf(maxHeight * 0.85f, 420.dp)
            ) {
                // Cycling aspect stays in the sheet so the new mode is
                // visible as the row value.
                SheetRow(
                    label = "Aspect Ratio",
                    value = aspectRatioMode.ifBlank { "Fit" },
                    onClick = { onCycleAspectRatio() }
                )
                // Player entry forces landscape; this pins portrait
                // instead (9:16 video) or returns to landscape. Sheet
                // stays open across the rotation, like Aspect Ratio,
                // so the new value is visible as the row value.
                if (onToggleOrientation != null) {
                    SheetRow(
                        label = "Orientation",
                        value = if (portraitOrientation) "Portrait" else "Landscape",
                        onClick = { onToggleOrientation() }
                    )
                }
                if (showPlaybackSettingsButton) {
                    SheetRow(
                        label = playbackSettingsLabel,
                        value = effectivePlaybackSettingsValue,
                        onClick = {
                            showSettingsSheet = false
                            onShowPlaybackSettings()
                        }
                    )
                }
                SheetRow(
                    label = stringResource(Res.string.player_dialog_audio_title),
                    value = "",
                    onClick = {
                        showSettingsSheet = false
                        onShowAudioTrackSelection()
                    }
                )
                SheetRow(
                    label = stringResource(Res.string.player_dialog_subtitles_title),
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
            PlayerSheet(
                onDismiss = { showChaptersSheet = false },
                sheetMaxHeight = minOf(maxHeight * 0.85f, 420.dp)
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    chapterMarkers.sortedBy { it.positionMs }
                        .forEachIndexed { index, marker ->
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
    label: String? = null,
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
            // One merged button node: explicit label when given (icon
            // content descriptions are null at those call sites, e.g.
            // the pause bars have no icon at all).
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (label != null) contentDescription = label
            }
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
    val clampedValue = value.coerceIn(0.01f, 1f)
    // Pointer input lives on the outer 48dp-wide area (the visible
    // glass track is 36dp with 6dp inner padding, so the old inner
    // target was only ~24dp wide). The 6dp track padding is
    // subtracted in the value math so offsets map onto the fill.
    Box(
        modifier = modifier
            .width(48.dp)
            .height(150.dp)
            .onSizeChanged { heightPx = it.height }
            .semantics(mergeDescendants = true) {
                contentDescription = "Brightness"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = clampedValue,
                    range = 0.01f..1f
                )
                stateDescription = "${(clampedValue * 100).toInt()}%"
                setProgress { target ->
                    currentOnValueChange(target.coerceIn(0.01f, 1f))
                    true
                }
            }
            .pointerInput(Unit) {
                val trackPaddingPx = 6.dp.toPx()
                fun valueForY(y: Float): Float? {
                    val trackHeightPx = heightPx - trackPaddingPx * 2f
                    if (trackHeightPx <= 0f) return null
                    return (1f - (y - trackPaddingPx) / trackHeightPx)
                        .coerceIn(0.01f, 1f)
                }
                detectTapGestures { offset ->
                    valueForY(offset.y)?.let(currentOnValueChange)
                }
            }
            .pointerInput(Unit) {
                val trackPaddingPx = 6.dp.toPx()
                fun valueForY(y: Float): Float? {
                    val trackHeightPx = heightPx - trackPaddingPx * 2f
                    if (trackHeightPx <= 0f) return null
                    return (1f - (y - trackPaddingPx) / trackHeightPx)
                        .coerceIn(0.01f, 1f)
                }
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    valueForY(change.position.y)?.let(currentOnValueChange)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight()
                .clip(JellyShapes.Pill)
                .glassSurface(shape = JellyShapes.Pill)
                .padding(6.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(clampedValue)
                    .background(Color.White, JellyShapes.Pill)
            )
        }
    }
}

@Composable
private fun BoxScope.PlayerSheet(
    onDismiss: () -> Unit,
    // Derived by the caller from its BoxWithConstraints maxHeight, not
    // the window, so split-screen / embedded sizes cap correctly.
    sheetMaxHeight: Dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .semantics {
                contentDescription = "Dismiss"
                role = Role.Button
                onClick(label = "Dismiss") {
                    onDismiss()
                    true
                }
            }
            .pointerInput(onDismiss) {
                detectTapGestures { onDismiss() }
            }
    )
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            // Rotating with the sheet open (Orientation row) moves
            // the cutout to a side edge; keep the sheet clear of it.
            // Height cap + scroll already handle the shorter frame.
            .windowInsetsPadding(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
            )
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
            // through to the scrim and dismiss it. pointerInput (not
            // an anonymous clickable) keeps it out of the semantics
            // tree; row clicks still win as child gestures.
            .pointerInput(Unit) { detectTapGestures {} }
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
            .clickable(role = Role.Button, onClick = onClick)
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
            .semantics {
                contentDescription = "Seek bar"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = scrubProgress.coerceIn(0f, 1f),
                    range = 0f..1f
                )
                if (duration > 0L) {
                    stateDescription =
                        "${formatTime((duration * scrubProgress).toLong())} / ${formatTime(duration)}"
                }
                setProgress { target ->
                    if (duration > 0L) {
                        currentOnSeek(target.coerceIn(0f, 1f))
                        true
                    } else {
                        false
                    }
                }
            }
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
                // Clamp by the bubble's measured width (same approach
                // as the TV SeekTrack), not an assumed half-width, so
                // long timestamps stay on screen at both ends.
                .layout { measurable, _ ->
                    val placeable = measurable.measure(Constraints())
                    val maxX = (widthPx - placeable.width).coerceAtLeast(0)
                    val x = (widthPx * renderedProgress - placeable.width / 2f)
                        .roundToInt()
                        .coerceIn(0, maxX)
                    // Report the seek-bar width (constraints here are
                    // unbounded from wrapContentSize above).
                    layout(widthPx, 0) {
                        placeable.place(x, bubbleYOffsetPx)
                    }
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
        // Sorted so the minimum-spacing dedupe keeps the earliest tick
        // of a cluster regardless of the order markers arrive in.
        chapterMarkers.sortedBy { it.positionMs }.forEach { marker ->
            val markerProgress = (marker.positionMs.toFloat() / duration.toFloat())
                .coerceIn(0f, 1f)
            if (markerProgress <= 0f || markerProgress >= 1f) return@forEach

            val markerX = trackStart.x + trackWidth * markerProgress
            if (abs(markerX - lastMarkerX) < markerSpacingPx) return@forEach

            // Two-tone tick: dark underlay wider than the light core,
            // so it stays visible over the played (accent), buffered
            // (light) and unplayed track alike.
            drawLine(
                color = Color.Black.copy(alpha = 0.55f),
                start = Offset(markerX, yOffset - trackHeight / 2f + markerVerticalInset),
                end = Offset(markerX, yOffset + trackHeight / 2f - markerVerticalInset),
                strokeWidth = markerStrokeWidth + 2.dp.toPx(),
                cap = StrokeCap.Round
            )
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
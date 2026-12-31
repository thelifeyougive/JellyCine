package com.jellycine.app.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.*
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.jellycine.app.ui.screens.detail.*
import com.jellycine.shared.R
import com.jellycine.player.core.ChapterMarker
import com.jellycine.ui.screens.player.*
import kotlin.math.roundToInt
import com.jellycine.ui.theme.JellyShapes
import com.jellycine.ui.theme.JellyTokens
import com.jellycine.ui.theme.glassSurface

private const val SEEK_BAR_HEIGHT_DP = 20
private const val SEEK_STEP_FRACTION = 0.01f

private val RemoteSeekTrackStyle = SeekTrackStyle(
    trackColor = Color.White.copy(alpha = 0.28f),
    bufferedColor = Color.White.copy(alpha = 0.45f),
    playedColor = JellyTokens.Accent,
    markerColor = Color.White.copy(alpha = 0.95f),
    markerSpacing = 8.dp,
    markerStrokeWidth = 2.dp
)

enum class PlayerControl { PLAY_PAUSE, AUDIO, SUBTITLES, SETTINGS, ASPECT, MEDIA_INFO }

internal fun Modifier.onSelectKey(onSelect: () -> Unit) = onPreviewKeyEvent { event ->
    val isSelect = event.key == Key.Enter ||
        event.key == Key.NumPadEnter ||
        event.key == Key.DirectionCenter
    if (isSelect && event.type == KeyEventType.KeyDown) onSelect()
    isSelect
}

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
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    hdrLabel: String? = null,
    isSpatialAudioEnabled: Boolean = false,
    subtitleLabel: String = "",
    audioLabel: String = "",
    aspectRatioLabel: String = "",
    settingsLabel: String = "",
    settingsValue: String = "",
    showPlaybackSettingsButton: Boolean = true,
    onShowMediaInfo: () -> Unit = {},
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
    controlFocusRequesters: Map<PlayerControl, FocusRequester> = remember {
        PlayerControl.entries.associateWith { FocusRequester() }
    },
    promptFocusRequester: FocusRequester = FocusRequester.Default,
    returnControl: PlayerControl? = null
) {
    val playPauseFocus = controlFocusRequesters.getValue(PlayerControl.PLAY_PAUSE)
    val pillRowFocus = remember { FocusRequester() }
    val seekBarFocus = remember { FocusRequester() }

    val topScrim = remember {
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.78f),
            1f to Color.Transparent
        )
    }
    val bottomScrim = remember {
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.45f to Color.Black.copy(alpha = 0.55f),
            1f to Color.Black.copy(alpha = 0.94f)
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Gradient scrims only: no pointer input, so they never block
        // D-pad focus or the surface tap-to-toggle underneath.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(190.dp)
                .background(topScrim)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(300.dp)
                .background(bottomScrim)
        )

        PlayerTitle(
            title = title,
            mediaLogoUrl = mediaLogoUrl,
            seasonEpisodeLabel = seasonEpisodeLabel,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 48.dp, top = 32.dp, end = 300.dp)
        )

        if (hdrLabel != null || isSpatialAudioEnabled) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 48.dp, top = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hdrLabel != null) {
                    PlayerBadge(text = hdrLabel, color = JellyTokens.TextPrimary)
                }
                if (isSpatialAudioEnabled) {
                    PlayerBadge(
                        text = "Spatial Audio",
                        color = JellyTokens.TextPrimary,
                        icon = ImageVector.vectorResource(R.drawable.ic_spatial_audio)
                    )
                }
            }
        }

        val transportFocus = Modifier.focusProperties {
            up = promptFocusRequester
            down = pillRowFocus
        }

        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .focusRow(playPauseFocus),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (canPlayPreviousEpisode) {
                CircleButton(
                    onClick = onPlayPreviousEpisode,
                    icon = Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.player_previous_episode),
                    modifier = transportFocus
                )
            }

            CircleButton(
                onClick = onSeekBackward,
                icon = replayIcon(seekBackwardSeconds),
                contentDescription = "Rewind $seekBackwardSeconds seconds",
                modifier = transportFocus
            )

            Box(contentAlignment = Alignment.Center) {
                CircleButton(
                    onClick = onPlayPause,
                    icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                    modifier = transportFocus.focusRequester(playPauseFocus),
                    size = 68.dp,
                    iconSize = 42.dp
                )
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 3.dp,
                        modifier = Modifier.requiredSize(88.dp)
                    )
                }
            }

            CircleButton(
                onClick = onSeekForward,
                icon = replayforwardIcon(seekForwardSeconds),
                contentDescription = "Forward $seekForwardSeconds seconds",
                modifier = transportFocus,
                iconModifier = Modifier.graphicsLayer {
                    if (seekForwardSeconds != 5 &&
                        seekForwardSeconds != 10 &&
                        seekForwardSeconds != 30
                    ) {
                        scaleX = -1f
                    }
                }
            )

            if (canPlayNextEpisode) {
                CircleButton(
                    onClick = onPlayNextEpisode,
                    icon = Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.player_next_episode),
                    modifier = transportFocus
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp)
                .padding(bottom = 34.dp)
                .align(Alignment.BottomCenter),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val pillFocus = Modifier.focusProperties {
                up = playPauseFocus
                down = seekBarFocus
            }
            fun pill(control: PlayerControl, onClick: () -> Unit) = pillFocus
                .focusRequester(controlFocusRequesters.getValue(control))
                .onSelectKey(onClick)

            val pillRowFallback = returnControl?.takeIf { it != PlayerControl.PLAY_PAUSE }
                ?: PlayerControl.AUDIO

            Row(
                modifier = Modifier
                    .focusRequester(pillRowFocus)
                    .focusRow(controlFocusRequesters.getValue(pillRowFallback)),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassPill(
                    label = stringResource(R.string.player_dialog_audio_title),
                    value = audioLabel,
                    onClick = onShowAudioTrackSelection,
                    modifier = pill(PlayerControl.AUDIO, onShowAudioTrackSelection)
                )
                GlassPill(
                    label = stringResource(R.string.player_dialog_subtitles_title),
                    value = subtitleLabel,
                    onClick = onShowSubtitleTrackSelection,
                    modifier = pill(PlayerControl.SUBTITLES, onShowSubtitleTrackSelection)
                )
                if (showPlaybackSettingsButton) {
                    GlassPill(
                        label = settingsLabel,
                        value = settingsValue,
                    onClick = onShowPlaybackSettings,
                        modifier = pill(PlayerControl.SETTINGS, onShowPlaybackSettings)
                    )
                }
                GlassPill(
                    label = "Aspect",
                    value = aspectRatioLabel,
                    onClick = onCycleAspectRatio,
                    modifier = pill(PlayerControl.ASPECT, onCycleAspectRatio)
                )
                CircleButton(
                    onClick = onShowMediaInfo,
                    icon = Icons.Outlined.Info,
                    contentDescription = "Media Info",
                    modifier = pillFocus.focusRequester(
                        controlFocusRequesters.getValue(PlayerControl.MEDIA_INFO)
                    ),
                    size = 40.dp,
                    iconSize = 22.dp
                )
            }

            SeekBar(
                currentPosition = currentPosition,
                bufferedPosition = bufferedPosition,
                duration = duration,
                chapterMarkers = chapterMarkers,
                onSeek = onSeek,
                onScrubStateChange = onScrubStateChange,
                modifier = Modifier
                    .focusRequester(seekBarFocus)
                    .focusProperties { up = pillRowFocus }
            )
        }
    }
}

@Composable
private fun PlayerTitle(
    title: String,
    mediaLogoUrl: String?,
    seasonEpisodeLabel: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var logoFailed by remember(mediaLogoUrl) { mutableStateOf(false) }
    val logoRequest = remember(context, mediaLogoUrl) {
        mediaLogoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(coil3.size.Size(480, 140))
                .build()
        }
    }

    Column(
        modifier = modifier.widthIn(max = 640.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (logoRequest != null && !logoFailed) {
            AsyncImage(
                model = logoRequest,
                contentDescription = "$title logo",
                contentScale = ContentScale.Fit,
                onError = { logoFailed = true },
                alignment = Alignment.CenterStart,
                modifier = Modifier
                    .height(38.dp)
                    .widthIn(min = 38.dp, max = 260.dp)
            )
        } else if (title.isNotBlank()) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!seasonEpisodeLabel.isNullOrBlank()) {
            Text(
                text = seasonEpisodeLabel,
                color = JellyTokens.TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlayerBadge(
    text: String,
    color: Color,
    icon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .glassSurface(shape = JellyShapes.Pill, fill = JellyTokens.GlassFillStrong)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = text,
            color = color,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun CircleButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    iconSize: Dp = 30.dp,
    iconModifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .then(focusLift(isFocused, scale = 1.1f))
            .size(size)
            .semantics(mergeDescendants = true) { role = Role.Button }
            .onFocusChanged { isFocused = it.isFocused }
            .onSelectKey(onClick)
            .focusable()
            .clip(CircleShape)
            .background(
                // Dark frosted glass so the white glyph stays readable
                // over bright scenes; solid white when D-pad focused.
                color = if (isFocused) {
                    JellyTokens.PrimaryButtonFill
                } else {
                    Color.Black.copy(alpha = 0.42f)
                },
                shape = CircleShape
            )
            .border(
                width = if (isFocused) {
                    JellyTokens.FocusStrokeWidth
                } else {
                    JellyTokens.GlassStrokeWidth
                },
                // Focused fill is solid white, so the ring must be dark;
                // unfocused glass keeps the light glass stroke.
                color = if (isFocused) JellyTokens.Canvas else JellyTokens.GlassStroke,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isFocused) JellyTokens.PrimaryButtonText else JellyTokens.TextPrimary,
            modifier = iconModifier.size(iconSize)
        )
    }
}

/**
 * Bottom glass pill (Audio / Subtitles / Quality / Aspect). Local to the
 * player so the detail screen's TrackPill is untouched: frosted fill +
 * 1dp glass stroke unfocused, solid white + 2dp focus ring on D-pad focus.
 * Selection still arrives via the caller's onSelectKey in [modifier];
 * clickable keeps touch working and makes the pill focusable.
 */
@Composable
private fun GlassPill(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val contentColor = if (isFocused) JellyTokens.PrimaryButtonText else JellyTokens.TextPrimary

    Row(
        modifier = modifier
            .then(focusLift(isFocused))
            .semantics(mergeDescendants = true) { role = Role.Button }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(JellyShapes.Pill)
            .background(
                color = if (isFocused) {
                    JellyTokens.PrimaryButtonFill
                } else {
                    JellyTokens.SecondaryButtonFill
                },
                shape = JellyShapes.Pill
            )
            .border(
                width = if (isFocused) {
                    JellyTokens.FocusStrokeWidth
                } else {
                    JellyTokens.GlassStrokeWidth
                },
                // Focused fill is solid white, so the ring must be dark;
                // unfocused glass keeps the light glass stroke.
                color = if (isFocused) JellyTokens.Canvas else JellyTokens.GlassStroke,
                shape = JellyShapes.Pill
            )
            .clickable(role = Role.Button, onClick = onClick)
            .height(42.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label.uppercase(),
            fontSize = 10.sp,
            lineHeight = 13.sp,
            letterSpacing = 0.8.sp,
            fontWeight = FontWeight.Bold,
            color = if (isFocused) {
                JellyTokens.PrimaryButtonText.copy(alpha = 0.62f)
            } else {
                JellyTokens.TextSecondary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 120.dp)
        )
        if (value.isNotBlank()) {
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 96.dp)
            )
        }
    }
}

@Composable
private fun SeekBar(
    currentPosition: Long,
    bufferedPosition: Long,
    duration: Long,
    chapterMarkers: List<ChapterMarker>,
    onSeek: (Float) -> Unit,
    onScrubStateChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = progressOf(currentPosition, duration)
    var isFocused by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(progress) }
    var isScrubbing by remember { mutableStateOf(false) }

    LaunchedEffect(progress) {
        if (!isScrubbing) {
            scrubProgress = progress
        }
    }

    val scrubPosition = (duration * scrubProgress).toLong()

    fun cancelScrub() {
        isScrubbing = false
        scrubProgress = progress
        onScrubStateChange(false)
    }

    SeekRow(
        position = if (isScrubbing) scrubPosition else currentPosition,
        duration = duration,
        modifier = modifier
            .semantics {
                contentDescription = "Seek bar"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = scrubProgress.coerceIn(0f, 1f),
                    range = 0f..1f
                )
                if (duration > 0L) {
                    stateDescription =
                        "${formatTime(scrubPosition)} / ${formatTime(duration)}"
                }
                setProgress { target ->
                    if (duration > 0L) {
                        onSeek(target.coerceIn(0f, 1f))
                        true
                    } else {
                        false
                    }
                }
            }
            .then(
                if (isFocused) {
                    Modifier.border(
                        JellyTokens.FocusStrokeWidth,
                        JellyTokens.FocusStroke,
                        JellyShapes.Pill
                    )
                } else {
                    Modifier
                }
            )
            .onFocusChanged {
                isFocused = it.isFocused
                if (!it.isFocused && isScrubbing) {
                    cancelScrub()
                }
            }
            .onPreviewKeyEvent { event ->
                if (!isFocused) return@onPreviewKeyEvent false
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                when (event.key) {
                    Key.DirectionLeft, Key.DirectionRight -> {
                        if (!isScrubbing) {
                            isScrubbing = true
                            scrubProgress = progress
                            onScrubStateChange(true)
                        }
                        val step = if (event.key == Key.DirectionLeft) {
                            -SEEK_STEP_FRACTION
                        } else {
                            SEEK_STEP_FRACTION
                        }
                        scrubProgress = (scrubProgress + step).coerceIn(0f, 1f)
                        true
                    }
                    Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> {
                        if (isScrubbing) {
                            isScrubbing = false
                            onSeek(scrubProgress)
                            onScrubStateChange(false)
                        }
                        true
                    }
                    Key.Back -> {
                        if (isScrubbing) {
                            cancelScrub()
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .focusable()
    ) {
        SeekTrack(
            progress = scrubProgress,
            bufferedProgress = progressOf(bufferedPosition, duration),
            duration = duration,
            chapterMarkers = chapterMarkers,
            isFocused = isFocused,
            showThumb = isFocused || isScrubbing,
            bubbleText = formatTime(scrubPosition).takeIf { isScrubbing && duration > 0L },
            bubbleCaption = "Select to jump"
        )
    }
}

@Composable
fun QuickSeekOverlay(
    seekSeconds: Int,
    currentPosition: Long,
    bufferedPosition: Long,
    duration: Long,
    chapterMarkers: List<ChapterMarker>,
    modifier: Modifier = Modifier
) {
    val gradient = remember {
        Brush.verticalGradient(
            0.74f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.80f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(gradient)
    ) {
        SeekRow(
            position = currentPosition,
            duration = duration,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 48.dp, end = 48.dp, bottom = 34.dp)
        ) {
            SeekTrack(
                progress = progressOf(currentPosition, duration),
                bufferedProgress = progressOf(bufferedPosition, duration),
                duration = duration,
                chapterMarkers = chapterMarkers,
                isFocused = false,
                showThumb = true,
                bubbleText = if (seekSeconds > 0) "+${seekSeconds}s" else "${seekSeconds}s"
            )
        }
    }
}

@Composable
private fun SeekRow(
    position: Long,
    duration: Long,
    modifier: Modifier = Modifier,
    track: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formatTime(position),
            color = JellyTokens.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.widthIn(min = 48.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            track()
        }
        Text(
            text = if (duration > 0L) {
                "-" + formatTime((duration - position).coerceAtLeast(0L))
            } else {
                formatTime(duration)
            },
            color = JellyTokens.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.widthIn(min = 48.dp)
        )
    }
}

@Composable
private fun SeekTrack(
    progress: Float,
    bufferedProgress: Float,
    duration: Long,
    chapterMarkers: List<ChapterMarker>,
    isFocused: Boolean,
    showThumb: Boolean,
    bubbleText: String?,
    bubbleCaption: String? = null
) {
    val trackHeight by animateDpAsState(
        targetValue = if (isFocused) 8.dp else 4.dp,
        label = "seekTrackHeight"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(SEEK_BAR_HEIGHT_DP.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val currentTrackHeight = trackHeight.toPx()
            drawSeekTrack(
                progress = progress,
                bufferedProgress = bufferedProgress,
                duration = duration,
                chapterMarkers = chapterMarkers,
                trackHeight = currentTrackHeight,
                trackInset = currentTrackHeight / 2f,
                style = RemoteSeekTrackStyle,
                thumbRadius = if (showThumb) 9.dp.toPx() else null
            )
        }

        AnimatedVisibility(
            visible = bubbleText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints())
                val maxX = (constraints.maxWidth - placeable.width).coerceAtLeast(0)
                val x = (constraints.maxWidth * progress - placeable.width / 2f)
                    .roundToInt()
                    .coerceIn(0, maxX)
                layout(constraints.maxWidth, 0) {
                    placeable.place(x, -placeable.height - 6.dp.roundToPx())
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .background(JellyTokens.PrimaryButtonFill, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = bubbleText.orEmpty(),
                    color = Color.Black,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (bubbleCaption != null) {
                    Text(
                        text = bubbleCaption,
                        color = Color.Black.copy(alpha = 0.53f),
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun progressOf(position: Long, duration: Long): Float =
    if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

@Preview(
    name = "TV Controls - Playing",
    showBackground = true,
    widthDp = 960,
    heightDp = 540,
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
        seasonEpisodeLabel = "S1 \u2022 E3",
        hdrLabel = "HDR10+",
        audioLabel = "English 5.1",
        subtitleLabel = "English",
        aspectRatioLabel = "Fit",
        settingsLabel = "Quality",
        settingsValue = "1080p",
        isPlaying = true,
        currentPosition = 1800000L,
        duration = 8280000L,
        onPlayPause = { },
        onSeek = { },
        isSpatialAudioEnabled = true,
        onShowMediaInfo = { },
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
    name = "TV Controls - Paused",
    showBackground = true,
    widthDp = 960,
    heightDp = 540,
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
        onPlayPause = { },
        onSeek = { },
        isSpatialAudioEnabled = false,
        onShowMediaInfo = { },
        onShowAudioTrackSelection = { },
        onShowSubtitleTrackSelection = { },
        onCycleAspectRatio = { },
        onSeekBackward = { },
        onSeekForward = { }
    )
}

package com.jellycine.app.ui.screens.player

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.jellycine.app.ui.screens.detail.keepHorizontalFocus
import androidx.compose.ui.semantics.semantics
import com.jellycine.ui.screens.player.*
import com.jellycine.ui.theme.JellyTokens

@Composable
fun MediaInfoDialog(
    mediaInfo: MediaMetadataInfo,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    SidePanel(
        title = "Media info",
        scrimAlpha = 0.25f,
        modifier = modifier
            .keepHorizontalFocus()
            .focusRequester(focusRequester)
            .focusable()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
        ) {
            SectionTitle("Stream")
            PrimaryLine(buildStreamLine(mediaInfo))
            SecondaryLine("→ ${mediaInfo.playMethod}")

            SectionTitle("Video")
            PrimaryLine(buildVideoTitle(mediaInfo.videoFormat, mediaInfo.hdrFormat))
            buildVideoDetails(mediaInfo.videoFormat)?.let { PrimaryLine(it) }
            SecondaryLine("→ ${mediaInfo.playMethod}")
            mediaInfo.hardwareAcceleration?.let {
                MixedLine("Renderer", if (it.isHardwareDecoding) "MediaCodec" else "Software")
                buildDisplayMode(mediaInfo.videoFormat)?.let { mode ->
                    MixedLine("Display Mode", mode)
                }
            }

            SectionTitle("Audio")
            PrimaryLine(buildAudioTitle(mediaInfo.audioFormat))
            mediaInfo.audioFormat?.sampleRate?.let { PrimaryLine(it) }
            mediaInfo.audioFormat?.bitrate?.let { PrimaryLine(it) }
            SecondaryLine("→ ${mediaInfo.playMethod}")
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        color = JellyTokens.TextSecondary,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
    )
}

@Composable
private fun PrimaryLine(text: String) {
    if (text.isBlank()) return
    Text(
        text = text,
        color = JellyTokens.TextPrimary,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun SecondaryLine(text: String) {
    Text(
        text = text,
        color = JellyTokens.TextSecondary,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    )
}

@Composable
private fun MixedLine(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.semantics(mergeDescendants = true) {}
    ) {
        Text(
            text = label,
            color = JellyTokens.TextSecondary,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = JellyTokens.TextPrimary,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

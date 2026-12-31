package com.jellycine.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Central design tokens for the Netflix TV + Apple TV+/visionOS glass UI.
 * Glass is a translucent white fill with a 1dp inner stroke over a dark
 * scrim. There is no backdrop blur: Compose blur is API 31+ only and
 * cannot blur what is behind a composable, and many TV boxes run
 * API 28-30 (minSdk is 27), so fill + stroke + scrim is the glass.
 */
object JellyTokens {
    // Canvas and surfaces
    val Canvas = Color(0xFF050507)
    val ElevatedSurface = Color(0xFF121216)
    val RaisedSurface = Color(0xFF1C1C22)

    // Frosted glass
    // Frosted glass (Nv: more blurry, NOT gray): neutral translucent
    // white, raised alpha + stronger scrim below for a frostier,
    // more blurred look. No gray tint. True backdrop blur is not
    // available (Modifier.blur blurs a layer's own content, incl.
    // text, so it cannot be applied to glass containers).
    val GlassFill = Color.White.copy(alpha = 0.17f)
    val GlassFillSoft = Color.White.copy(alpha = 0.13f)
    val GlassFillStrong = Color.White.copy(alpha = 0.21f)
    val GlassStroke = Color.White.copy(alpha = 0.24f)
    val GlassStrokeWidth = 1.dp
    // Dark underlay beneath floating glass over bright posters
    // (same 60% canvas scrim as the phone bottom nav).
    val GlassScrim = Color(0xFF050507).copy(alpha = 0.72f)

    // Buttons
    val PrimaryButtonFill = Color.White
    val PrimaryButtonText = Color(0xFF050507)
    val SecondaryButtonFill = Color.White.copy(alpha = 0.22f)
    val SecondaryButtonText = Color.White

    // Accent: playback progress, subtle badge accents, mini logo only
    val Accent = Color(0xFFE50914)

    // Text hierarchy
    val TextPrimary = Color.White
    val TextSecondary = Color.White.copy(alpha = 0.72f)
    val TextMuted = Color.White.copy(alpha = 0.50f)

    // TV focus
    val FocusStroke = Color.White.copy(alpha = 0.95f)
    val FocusStrokeWidth = 2.dp
    val FocusElevation = 12.dp
    val FocusScale = 1.06f
    val FocusAnimationMillis = 220

    // Spacing
    val CardSpacing = 16.dp
    val CardSpacingTight = 14.dp
    val RowSpacing = 32.dp
    val RowSpacingTight = 28.dp
    val ScreenMarginTv = 32.dp
    val ScreenMarginPhone = 16.dp
    val SectionHeaderBottomSpacing = 16.dp
}

/** Frosted-glass surface: translucent fill plus 1dp inner stroke. */
fun Modifier.glassSurface(
    shape: Shape = JellyShapes.Container,
    fill: Color = JellyTokens.GlassFill,
    stroke: Color = JellyTokens.GlassStroke,
    strokeWidth: Dp = JellyTokens.GlassStrokeWidth
): Modifier = this
    // Scrim underlay first so the translucent white reads frosted
    // over bright posters instead of washing out.
    .background(color = JellyTokens.GlassScrim, shape = shape)
    .background(color = fill, shape = shape)
    .border(width = strokeWidth, color = stroke, shape = shape)

/** TV D-pad focus ring: crisp 2dp white border with a soft glow shadow. */
fun Modifier.focusRing(
    shape: Shape = JellyShapes.PosterCard,
    focused: Boolean
): Modifier = if (focused) {
    this
        .shadow(elevation = JellyTokens.FocusElevation, shape = shape, clip = false)
        .border(width = JellyTokens.FocusStrokeWidth, color = JellyTokens.FocusStroke, shape = shape)
} else {
    this
}

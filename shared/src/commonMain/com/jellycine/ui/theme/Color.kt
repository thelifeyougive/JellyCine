package com.jellycine.ui.theme

import androidx.compose.ui.graphics.Color

// JellyCine glass UI palette: obsidian canvas #050507, elevated #121216,
// white glass/pills, #E50914 only for progress/badges/logo. See DesignTokens.kt.
val md_theme_light_primary = Color(0xFF6750A4)
val md_theme_light_onPrimary = Color.White
val md_theme_light_primaryContainer = Color(0xFFEADDFF)
val md_theme_light_onPrimaryContainer = Color(0xFF21005D)
val md_theme_light_secondary = Color(0xFF625B71)
val md_theme_light_onSecondary = Color.White
val md_theme_light_secondaryContainer = Color(0xFFE8DEF8)
val md_theme_light_onSecondaryContainer = Color(0xFF1D192B)
val md_theme_light_tertiary = Color(0xFF7D5260)
val md_theme_light_onTertiary = Color.White
val md_theme_light_tertiaryContainer = Color(0xFFFFD8E4)
val md_theme_light_onTertiaryContainer = Color(0xFF31111D)
val md_theme_light_error = Color(0xFFBA1A1A)
val md_theme_light_errorContainer = Color(0xFFFFDAD6)
val md_theme_light_onError = Color.White
val md_theme_light_onErrorContainer = Color(0xFF410002)
val md_theme_light_background = Color(0xFFFFFBFE)
val md_theme_light_onBackground = Color(0xFF1C1B1F)
val md_theme_light_surface = Color(0xFFFFFBFE)
val md_theme_light_onSurface = Color(0xFF1C1B1F)
val md_theme_light_surfaceVariant = Color(0xFFE7E0EC)
val md_theme_light_onSurfaceVariant = Color(0xFF49454F)
val md_theme_light_outline = Color(0xFF79747E)
val md_theme_light_inverseOnSurface = Color(0xFFF4EFF4)
val md_theme_light_inverseSurface = Color(0xFF313033)
val md_theme_light_inversePrimary = Color(0xFFD0BCFF)
val md_theme_light_shadow = Color.Black
val md_theme_light_surfaceTint = Color(0xFF6750A4)
val md_theme_light_outlineVariant = Color(0xFFCAC4D0)
val md_theme_light_scrim = Color.Black

val md_theme_dark_primary = Color.White
val md_theme_dark_onPrimary = Color(0xFF050507)
val md_theme_dark_primaryContainer = Color(0xFF26262E)
val md_theme_dark_onPrimaryContainer = Color.White
val md_theme_dark_secondary = Color(0xFFD8D8DE)
val md_theme_dark_onSecondary = Color(0xFF050507)
val md_theme_dark_secondaryContainer = Color(0xFF1C1C22)
val md_theme_dark_onSecondaryContainer = Color.White
val md_theme_dark_tertiary = Color.White
val md_theme_dark_onTertiary = Color(0xFF050507)
val md_theme_dark_tertiaryContainer = Color(0xFF26262E)
val md_theme_dark_onTertiaryContainer = Color.White
val md_theme_dark_error = AppColors.Danger
val md_theme_dark_errorContainer = Color(0xFF8B0000)
val md_theme_dark_onError = Color.Black
val md_theme_dark_onErrorContainer = Color(0xFFFFE6E6)
val md_theme_dark_background = Color(0xFF050507)
val md_theme_dark_onBackground = Color.White
val md_theme_dark_surface = Color(0xFF121216)
val md_theme_dark_onSurface = Color.White
val md_theme_dark_surfaceVariant = Color(0xFF1C1C22)
val md_theme_dark_onSurfaceVariant = Color.White.copy(alpha = 0.72f)
val md_theme_dark_outline = Color.White.copy(alpha = 0.38f)
val md_theme_dark_inverseOnSurface = Color(0xFF050507)
val md_theme_dark_inverseSurface = Color.White
val md_theme_dark_inversePrimary = Color(0xFF050507)
val md_theme_dark_shadow = Color.Black
val md_theme_dark_surfaceTint = Color.Transparent
val md_theme_dark_outlineVariant = Color.White.copy(alpha = 0.16f)
val md_theme_dark_scrim = Color(0xFF050507)
// M3 surface containers from the canvas/elevated/raised tokens, so
// dialogs/menus/sheets are neutral glass tones, not default purple-grey.
val md_theme_dark_surfaceDim = Color(0xFF050507)
val md_theme_dark_surfaceBright = Color(0xFF26262E)
val md_theme_dark_surfaceContainerLowest = Color(0xFF050507)
val md_theme_dark_surfaceContainerLow = Color(0xFF121216)
val md_theme_dark_surfaceContainer = Color(0xFF1C1C22)
val md_theme_dark_surfaceContainerHigh = Color(0xFF1C1C22)
val md_theme_dark_surfaceContainerHighest = Color(0xFF26262E)

val JellyBlue = Color(0xFFE50914)
val JellyRed = Color(0xFFE50914)

object AppColors {
    val SurfaceDim = Color(0xFF050507)
    val Surface = Color(0xFF121216)
    val SurfaceRaised = Color(0xFF1C1C22)
    val SurfaceNavyDim = Color(0xFF050507)
    val SurfaceNavy = Color(0xFF121216)
    val SurfaceNavyRaised = Color(0xFF1C1C22)
    val SurfaceGreen = Color(0xFF173025)
    val TextBright = Color.White
    val TextMuted = Color.White.copy(alpha = 0.50f)
    val Outline = Color.White.copy(alpha = 0.16f)
    val Accent = Color(0xFFE50914)
    val Success = Color(0xFF4CAF50)
    val Danger = Color(0xFFFF6B6B)
    val DangerLight = Color(0xFFFCA5A5)
    val Blue = Color(0xFF3B82F6)
    val BlueLight = Color(0xFF5AA9FA)
    val Sky = Color(0xFF0EA5E9)
    val SkyLight = Color(0xFF38BDF8)
    val CyanDark = Color(0xFF0E7490)
    val Cyan = Color(0xFF06B6D4)
    val CyanLight = Color(0xFF22D3EE)
    val CyanPale = Color(0xFF67E8F9)
    val Teal = Color(0xFF14B8A6)
    val Green = Color(0xFF4FD06B)
    val Mint = Color(0xFF80F3C7)
    val MintPale = Color(0xFFE6FFF3)
    val Amber = Color(0xFFF59E0B)
    val Orange = Color(0xFFF97316)
    val Red = Color(0xFFE50914)
    val Pink = Color(0xFFEC4899)
    val Purple = Color(0xFF8B5CF6)
    val Indigo = Color(0xFF6366F1)
    val DiscordBlurple = Color(0xFF5865F2)
    val SubtitleYellow = Color(0xFFFFE14D)
    val SubtitleGreen = Color(0xFF4EE06A)
    val SubtitleCyan = Color(0xFF4FE3EE)

    val CardSurface = Color.White.copy(alpha = 0.12f)
    val Border = Color.White.copy(alpha = 0.16f)
    val SecondaryText = Color.White.copy(alpha = 0.72f)
}
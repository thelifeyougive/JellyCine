package com.jellycine.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * JellyCine corner radii. No sharp boxy corners anywhere:
 * hero 28dp, floating nav/sidebar/mini-player 32dp or full pill,
 * landscape cards/category tiles 18dp, portrait posters 16dp,
 * buttons/chips/badges full pill.
 */
object JellyShapes {
    val Hero = RoundedCornerShape(28.dp)
    val Container = RoundedCornerShape(28.dp)
    val FloatingBar = RoundedCornerShape(32.dp)
    val Sidebar = RoundedCornerShape(28.dp)
    val MiniPlayer = RoundedCornerShape(32.dp)
    val LandscapeCard = RoundedCornerShape(18.dp)
    val CategoryTile = RoundedCornerShape(18.dp)
    val PosterCard = RoundedCornerShape(16.dp)
    val DetailSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Dialog = RoundedCornerShape(24.dp)
    val Pill = RoundedCornerShape(50)
}

val JellyMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

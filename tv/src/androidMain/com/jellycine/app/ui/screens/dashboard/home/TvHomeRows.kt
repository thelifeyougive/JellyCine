package com.jellycine.app.ui.screens.dashboard.home

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.jellycine.app.ui.screens.dashboard.TvNavInset
import com.jellycine.app.ui.screens.dashboard.rememberTvReturnTarget
import com.jellycine.data.model.BaseItemDto
import com.jellycine.data.repository.MediaRepository
import com.jellycine.shared.R
import com.jellycine.ui.components.common.*
import com.jellycine.ui.screens.dashboard.home.ImageLoader
import com.jellycine.ui.theme.AppColors
import com.jellycine.ui.theme.JellyShapes
import com.jellycine.ui.theme.JellyTokens
import com.jellycine.ui.theme.glassSurface

/**
 * Stage 3 TV home rows built only from data already loaded on the home
 * screen: Top Charts ranks the featured items by community rating,
 * category tiles are the user's libraries, and the resume pill is the
 * first Continue Watching item (there is no background-playback state
 * outside the player, so this is labelled Continue, never Now Playing).
 */

@Composable
internal fun TvTopChartsRow(
    items: List<BaseItemDto>,
    mediaRepository: MediaRepository,
    disablePosterEnhancers: Boolean,
    initialFocusRequester: FocusRequester? = null,
    returnFocusRequester: FocusRequester? = null,
    onReturnTargetChanged: ((FocusRequester) -> Unit)? = null,
    onItemClick: (BaseItemDto) -> Unit
) {
    val rowEntryFocusRequester = remember { FocusRequester() }
    val sortedItems = remember(items) {
        items.sortedByDescending { it.communityRating ?: 0f }.take(10)
    }
    if (sortedItems.isEmpty()) return
    Column(modifier = Modifier.padding(start = TvNavInset)) {
        Text(
            text = "Top Charts",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .focusRestorer(rowEntryFocusRequester)
                .focusGroup()
        ) {
            itemsIndexed(
                items = sortedItems,
                key = { index, item -> "top_chart_${item.id ?: index}_$index" },
                contentType = { _, _ -> "top_chart_card" }
            ) { index, item ->
                val cardFocusRequester = remember(item.id, index) { FocusRequester() }
                val returnTarget = rememberTvReturnTarget("top_chart:${item.id}:$index")
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${index + 1}",
                        color = Color.White,
                        fontSize = 64.sp,
                        lineHeight = 64.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(end = 2.dp, bottom = 52.dp)
                    )
                    LibraryItemCard(
                        item = item,
                        cardModifier = returnTarget.modifier.then(
                            entryCardModifier(
                                cardFocusRequester = cardFocusRequester,
                                initialFocusRequester = if (index == 0) initialFocusRequester else null,
                                returnFocusRequester = if (index == 0) returnFocusRequester else null,
                                rowEntryFocusRequester = if (index == 0) rowEntryFocusRequester else null,
                                onReturnTargetChanged = onReturnTargetChanged
                            )
                        ),
                        mediaRepository = mediaRepository,
                        disableImageEnhancers = disablePosterEnhancers,
                        useLandscapeLayout = true,
                        expandOnFocus = false,
                        onClick = {
                            returnTarget.markSelected()
                            onItemClick(item)
                        }
                    )
                }
            }
        }
    }
}

private val CategoryGradients = listOf(
    listOf(AppColors.Indigo, AppColors.Sky),
    listOf(AppColors.Teal, AppColors.Green),
    listOf(AppColors.Amber, AppColors.Orange),
    listOf(AppColors.Blue, AppColors.Cyan),
    listOf(AppColors.Purple, AppColors.Indigo),
    listOf(AppColors.CyanDark, AppColors.Teal)
)

@Composable
internal fun TvCategoryTilesRow(
    libraries: List<BaseItemDto>,
    isLoading: Boolean,
    error: String? = null,
    initialFocusRequester: FocusRequester? = null,
    returnFocusRequester: FocusRequester? = null,
    onReturnTargetChanged: ((FocusRequester) -> Unit)? = null,
    onLibraryClick: (BaseItemDto) -> Unit
) {
    val rowEntryFocusRequester = remember { FocusRequester() }
    if (libraries.isEmpty() && !isLoading && error == null) return
    Column(modifier = Modifier.padding(start = TvNavInset)) {
        Text(
            text = "Browse by Category",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        if (libraries.isEmpty() && error != null) {
            Text(
                text = stringResource(R.string.dashboard_failed_load_my_media),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            // Vertical padding leaves room for the focused tile's
            // scale so it is not clipped by the row bounds.
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .focusRestorer(rowEntryFocusRequester)
                .focusGroup()
        ) {
            itemsIndexed(
                items = libraries,
                key = { index, library -> "category_${library.id ?: library.name}_$index" },
                contentType = { _, _ -> "category_tile" }
            ) { index, library ->
                val cardFocusRequester = remember(library.id, library.name, index) { FocusRequester() }
                var isFocused by remember(library.id) { mutableStateOf(false) }
                val scale by animateFloatAsState(
                    targetValue = if (isFocused) JellyTokens.FocusScale else 1f,
                    animationSpec = tween(
                        durationMillis = JellyTokens.FocusAnimationMillis,
                        easing = FastOutSlowInEasing
                    ),
                    label = "category_tile_scale"
                )
                val gradient = CategoryGradients[index % CategoryGradients.size]
                val returnTarget = rememberTvReturnTarget("category_tile:${library.id}:$index")
                Box(
                    modifier = returnTarget.modifier.then(entryCardModifier(
                        cardFocusRequester = cardFocusRequester,
                        initialFocusRequester = if (index == 0) initialFocusRequester else null,
                        returnFocusRequester = if (index == 0) returnFocusRequester else null,
                        rowEntryFocusRequester = if (index == 0) rowEntryFocusRequester else null,
                        onReturnTargetChanged = onReturnTargetChanged
                    ))
                        .zIndex(if (isFocused) 1f else 0f)
                        .width(220.dp)
                        .height(112.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .shadow(
                            elevation = if (isFocused) JellyTokens.FocusElevation else 0.dp,
                            shape = JellyShapes.CategoryTile,
                            clip = false
                        )
                        .clip(JellyShapes.CategoryTile)
                        .background(Brush.linearGradient(gradient))
                        .border(
                            width = if (isFocused) JellyTokens.FocusStrokeWidth else 1.dp,
                            color = if (isFocused) JellyTokens.FocusStroke else JellyTokens.GlassStroke,
                            shape = JellyShapes.CategoryTile
                        )
                        .onFocusChanged { state -> isFocused = state.isFocused }
                        .clickable {
                            returnTarget.markSelected()
                            onLibraryClick(library)
                        }
                ) {
                    // Bottom scrim so white text stays readable on the
                    // bright ends of the category gradients.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(72.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.55f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = library.name.orEmpty(),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val typeLabel = when (library.collectionType) {
                            "movies" -> stringResource(R.string.movies)
                            "tvshows" -> stringResource(R.string.search_results_shows)
                            "music" -> stringResource(R.string.music)
                            else -> stringResource(R.string.my_media_library_type_library)
                        }
                        Text(
                            text = typeLabel,
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvResumePill(
    item: BaseItemDto,
    mediaRepository: MediaRepository,
    onResume: () -> Unit,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = item.userData?.playedPercentage
        ?.let { (it.toFloat() / 100f).coerceIn(0f, 1f) }
    val title = item.seriesName?.takeIf { it.isNotBlank() }
        ?: item.name?.takeIf { it.isNotBlank() }
        ?: ""
    val subtitle = item.episodeDisplaySubtitle()
    var playFocused by remember(item.id) { mutableStateOf(false) }
    var infoFocused by remember(item.id) { mutableStateOf(false) }
    val playReturnTarget = rememberTvReturnTarget("resume_pill:${item.id}")
    val infoReturnTarget = rememberTvReturnTarget("resume_pill_info:${item.id}")
    val canResume = item.id != null

    Row(
        modifier = modifier
            .widthIn(max = 560.dp)
            .background(JellyTokens.GlassScrim, JellyShapes.MiniPlayer)
            .glassSurface(shape = JellyShapes.MiniPlayer, fill = JellyTokens.GlassFillStrong)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(14.dp))
        ) {
            ImageLoader(
                itemId = item.id,
                seriesId = null,
                imageType = "Thumb",
                fallbackImageType = "Backdrop",
                extraFallbackImageTypes = listOf("Primary"),
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                cornerRadius = 14,
                crossfadeMillis = 0,
                mediaRepository = mediaRepository,
                imageMetadata = item,
                itemType = item.type,
                hasImageEnhancers = false,
                imageTag = null
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Continue",
                color = JellyTokens.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = JellyTokens.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (progress != null && progress > 0f) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 5.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(percent = 50)),
                    color = JellyTokens.Accent,
                    trackColor = Color.White.copy(alpha = 0.25f)
                )
            }
        }
        Box(
            modifier = playReturnTarget.modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (playFocused) Color.White else JellyTokens.SecondaryButtonFill)
                .border(
                    width = if (playFocused) JellyTokens.FocusStrokeWidth else 1.dp,
                    // Focused fill is white, so the ring must be dark
                    // (the white FocusStroke would vanish on it).
                    color = if (playFocused) JellyTokens.Canvas else JellyTokens.GlassStroke,
                    shape = CircleShape
                )
                .onFocusChanged { state -> playFocused = state.isFocused }
                .clickable(enabled = canResume) {
                    playReturnTarget.markSelected()
                    onResume()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.resume),
                tint = when {
                    !canResume -> Color.White.copy(alpha = 0.4f)
                    playFocused -> JellyTokens.PrimaryButtonText
                    else -> Color.White
                },
                modifier = Modifier.size(24.dp)
            )
        }
        Box(
            modifier = infoReturnTarget.modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (infoFocused) Color.White else Color.Transparent)
                .border(
                    width = if (infoFocused) JellyTokens.FocusStrokeWidth else 1.dp,
                    color = if (infoFocused) JellyTokens.Canvas else JellyTokens.GlassStroke,
                    shape = CircleShape
                )
                .onFocusChanged { state -> infoFocused = state.isFocused }
                .clickable {
                    infoReturnTarget.markSelected()
                    onOpenDetail()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = stringResource(R.string.dashboard_more_info),
                tint = if (infoFocused) JellyTokens.PrimaryButtonText else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

package com.jellycine.app.ui.screens.dashboard.home

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.*
import coil3.imageLoader
import coil3.request.*
import com.jellycine.app.ui.screens.dashboard.TvNavInset
import com.jellycine.app.ui.screens.dashboard.rememberTvReturnTarget
import com.jellycine.shared.R
import com.jellycine.util.image.imageTagFor
import com.jellycine.data.model.*
import com.jellycine.data.repository.*
import com.jellycine.player.core.InlineTrailerPlayer
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import com.jellycine.ui.theme.AppColors
import com.jellycine.ui.theme.JellyShapes
import com.jellycine.ui.theme.JellyTokens
import com.jellycine.ui.theme.glassSurface

private data class FeatureCardImages(
    val lowBackdropUrl: String?,
    val backdropUrl: String?,
    val logoUrl: String?,
    val versionKey: String? = null
)

@Composable
fun FeatureTab(
    modifier: Modifier = Modifier,
    featuredItems: List<BaseItemDto> = emptyList(),
    lastShownItems: List<BaseItemDto> = emptyList(),
    isLoading: Boolean = true,
    error: String? = null,
    selectedCategory: String = HomeCategory.HOME,
    autoplayTrailersEnabled: Boolean = false,
    trailerLanguage: String = "",
    verticalParallaxOffsetPx: Float = 0f,
    onItemClick: (BaseItemDto) -> Unit = {},
    onPlay: (String) -> Unit = {},
    onCategorySelected: (String) -> Unit = {},
    sidebarFocusRequester: FocusRequester? = null,
    initialChipFocusRequester: FocusRequester? = null,
    heroActionFocusRequester: FocusRequester? = null,
    contentFocusRequester: FocusRequester? = null,
    onHeroZoneFocused: (() -> Unit)? = null,
    onFeaturedShown: ((List<BaseItemDto>) -> Unit)? = null
) {
    val context = LocalContext.current
    val mediaRepository = remember { MediaRepositoryProvider.getInstance(context) }
    val resolvedHeroActionFocusRequester = heroActionFocusRequester ?: remember { FocusRequester() }
    val heroReturnTarget = rememberTvReturnTarget("hero", resolvedHeroActionFocusRequester)
    val scope = rememberCoroutineScope()
    val favoriteById = remember { mutableStateMapOf<String, Boolean>() }
    val imageCacheByItemId = remember { mutableStateMapOf<String, FeatureCardImages>() }
    val preloadedItemIds = remember { mutableStateListOf<String>() }
    val seededItems = remember(selectedCategory) { lastShownItems.filter(::hasFeatureHeroAssets) }
    var stableFeaturedItems by remember(selectedCategory) { mutableStateOf(seededItems) }
    var seedWaitExpired by remember(selectedCategory) { mutableStateOf(seededItems.isEmpty()) }
    LaunchedEffect(seededItems) {
        if (seededItems.isEmpty()) return@LaunchedEffect
        delay(1_500L)
        seedWaitExpired = true
    }
    val metadataQualifiedFeaturedItems = remember(featuredItems) {
        derivedStateOf {
            featuredItems.filter(::hasFeatureHeroAssets)
        }
    }
    val currentAssetsReady by remember(metadataQualifiedFeaturedItems.value) {
        derivedStateOf {
            metadataQualifiedFeaturedItems.value.isNotEmpty() &&
                metadataQualifiedFeaturedItems.value.all { candidate ->
                    candidate.id.orEmpty() in preloadedItemIds
                }
        }
    }
    var currentHeroIndex by rememberSaveable(selectedCategory) { mutableStateOf(0) }
    val resolvedFeaturedItems = remember(
        metadataQualifiedFeaturedItems.value,
        stableFeaturedItems,
        preloadedItemIds.size,
        currentHeroIndex
    ) {
        derivedStateOf {
            val targetItems = metadataQualifiedFeaturedItems.value
            if (targetItems.isEmpty()) return@derivedStateOf stableFeaturedItems
            if (stableFeaturedItems.isEmpty()) return@derivedStateOf targetItems
            if (stableFeaturedItems.size != targetItems.size) return@derivedStateOf stableFeaturedItems
            stableFeaturedItems.mapIndexed { index, shown ->
                val target = targetItems[index]
                if (index != currentHeroIndex && target.id.orEmpty() in preloadedItemIds) target else shown
            }
        }
    }

    LaunchedEffect(currentAssetsReady, resolvedFeaturedItems.value) {
        if (stableFeaturedItems.isEmpty()) {
            if (currentAssetsReady) stableFeaturedItems = metadataQualifiedFeaturedItems.value
        } else if (resolvedFeaturedItems.value != stableFeaturedItems) {
            stableFeaturedItems = resolvedFeaturedItems.value
        }
    }

    val featuredKeys = remember(resolvedFeaturedItems.value) {
        resolvedFeaturedItems.value.indices.map { it.toString() }
    }
    val isFeatureAssets = remember(
        isLoading,
        featuredItems,
        metadataQualifiedFeaturedItems.value,
        resolvedFeaturedItems.value
    ) {
        !isLoading &&
            featuredItems.isNotEmpty() &&
            metadataQualifiedFeaturedItems.value.isNotEmpty() &&
            resolvedFeaturedItems.value.isEmpty()
    }
    var autoScroll by rememberSaveable(selectedCategory) { mutableStateOf(false) }
    val configuration = LocalConfiguration.current
    val heroHeight = (configuration.screenHeightDp.dp * 0.62f).coerceIn(380.dp, 620.dp)

    LaunchedEffect(metadataQualifiedFeaturedItems.value) {
        val preloadItems = (seededItems + metadataQualifiedFeaturedItems.value).distinctBy { it.id }
        if (preloadItems.isEmpty()) return@LaunchedEffect

        val imageLoader = context.imageLoader
        coroutineScope {
            preloadItems.forEach { item ->
                val itemId = item.id ?: return@forEach
                val versionKey = listOfNotNull(
                    item.imageTagFor(imageType = "Backdrop", targetItemId = itemId),
                    item.imageTagFor(imageType = "Logo", targetItemId = itemId)
                ).distinct().takeIf { it.isNotEmpty() }?.joinToString("|")
                val cachedImages = imageCacheByItemId[itemId]
                if (cachedImages != null && cachedImages.versionKey == versionKey) return@forEach

                launch(Dispatchers.IO) {
                    val firstId = seededItems.firstOrNull()?.id
                    if (firstId != null && itemId != firstId) {
                        withTimeoutOrNull(2_000L) { snapshotFlow { firstId in preloadedItemIds }.first { it } }
                    }
                    val backdropTag = item.imageTagFor(
                        imageType = "Backdrop",
                        targetItemId = itemId
                    )
                    val logoTag = item.imageTagFor(
                        imageType = "Logo",
                        targetItemId = itemId
                    )
                    val lowBackdropUrl = mediaRepository.getImageUrlString(
                        itemId = itemId,
                        imageType = "Backdrop",
                        width = 640,
                        height = 360,
                        quality = 70,
                        imageTag = backdropTag
                    )
                    val backdropUrl = mediaRepository.getImageUrlString(
                        itemId = itemId,
                        imageType = "Backdrop",
                        width = 1600,
                        height = 900,
                        quality = 90,
                        imageTag = backdropTag
                    )
                    val logoUrl = mediaRepository.getImageUrlString(
                        itemId = itemId,
                        imageType = "Logo",
                        width = 720,
                        height = 320,
                        quality = 90,
                        imageTag = logoTag
                    )

                    withContext(Dispatchers.Main) {
                        imageCacheByItemId[itemId] = FeatureCardImages(
                            lowBackdropUrl = lowBackdropUrl,
                            backdropUrl = backdropUrl,
                            logoUrl = logoUrl,
                            versionKey = versionKey
                        )
                    }

                    var backdropLoaded = lowBackdropUrl.isNullOrBlank()
                    var logoLoaded = logoUrl.isNullOrBlank()

                    if (!lowBackdropUrl.isNullOrBlank()) {
                        val result = imageLoader.execute(
                            ImageRequest.Builder(context)
                                .data(lowBackdropUrl)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .networkCachePolicy(CachePolicy.ENABLED)
                                .crossfade(false)
                                .allowHardware(true)
                                .allowRgb565(true)
                                .build()
                        )
                        backdropLoaded = result is SuccessResult
                    }

                    if (!backdropUrl.isNullOrBlank()) {
                        imageLoader.enqueue(
                            ImageRequest.Builder(context)
                                .data(backdropUrl)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .networkCachePolicy(CachePolicy.ENABLED)
                                .crossfade(false)
                                .allowHardware(true)
                                .allowRgb565(true)
                                .build()
                        )
                    }

                    if (!logoUrl.isNullOrBlank()) {
                        val result = imageLoader.execute(
                            ImageRequest.Builder(context)
                                .data(logoUrl)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .networkCachePolicy(CachePolicy.ENABLED)
                                .crossfade(false)
                                .allowHardware(true)
                                .allowRgb565(true)
                                .build()
                        )
                        logoLoaded = result is SuccessResult
                    }

                    if (backdropLoaded && logoLoaded) {
                        withContext(Dispatchers.Main) {
                            preloadedItemIds.add(itemId)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(featuredKeys) {
        if (featuredKeys.isEmpty()) {
            autoScroll = false
            currentHeroIndex = 0
        } else {
            currentHeroIndex = currentHeroIndex.coerceIn(0, featuredKeys.lastIndex)
        }
    }

    val seedGateActive = !seedWaitExpired &&
        resolvedFeaturedItems.value.getOrNull(currentHeroIndex)?.id.orEmpty() !in preloadedItemIds

    LaunchedEffect(featuredKeys, isLoading, resolvedFeaturedItems.value.size, seedGateActive) {
        if (autoScroll || isLoading || seedGateActive) return@LaunchedEffect
        if (resolvedFeaturedItems.value.isNotEmpty()) {
            autoScroll = true
            try {
                resolvedHeroActionFocusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }

    var trailerCompleted by remember { mutableStateOf(false) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val trailerVisible = lifecycleState.isAtLeast(Lifecycle.State.RESUMED) && verticalParallaxOffsetPx == 0f

    val localizedTrailerUrl by produceState<String?>(
        initialValue = null,
        resolvedFeaturedItems.value.getOrNull(currentHeroIndex)?.id,
        trailerLanguage
    ) {
        value = null
        val active = resolvedFeaturedItems.value.getOrNull(currentHeroIndex) ?: return@produceState
        if (trailerLanguage.isNotBlank()) {
            value = mediaRepository.getLocalizedTrailerUrl(active, trailerLanguage)
        }
    }

    LaunchedEffect(resolvedFeaturedItems.value, currentHeroIndex) {
        val shown = resolvedFeaturedItems.value
        if (shown.isEmpty() || !shown.all { it.id.orEmpty() in preloadedItemIds }) return@LaunchedEffect
        val index = (currentHeroIndex.coerceIn(0, shown.lastIndex) + 1) % shown.size
        onFeaturedShown?.invoke(shown.drop(index) + shown.take(index))
    }

    LaunchedEffect(featuredKeys, stableFeaturedItems, isLoading, autoScroll, autoplayTrailersEnabled, currentHeroIndex, localizedTrailerUrl) {
        trailerCompleted = false
        if (isLoading || !autoScroll) return@LaunchedEffect
        val hasTrailer = autoplayTrailersEnabled && (
            localizedTrailerUrl != null ||
                !resolvedFeaturedItems.value.getOrNull(currentHeroIndex)?.remoteTrailers?.firstOrNull()?.url.isNullOrBlank()
            )
        if (hasTrailer) {
            withTimeoutOrNull(60_000L) { snapshotFlow { trailerCompleted }.first { it } }
        } else {
            delay(10_000L)
        }
        val pendingItems = metadataQualifiedFeaturedItems.value
        if (currentAssetsReady && pendingItems.isNotEmpty() && pendingItems.size != stableFeaturedItems.size) {
            stableFeaturedItems = pendingItems
            currentHeroIndex = 0
        } else if (resolvedFeaturedItems.value.size > 1) {
            currentHeroIndex = (currentHeroIndex + 1) % resolvedFeaturedItems.value.size
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = TvNavInset)
                .height(heroHeight)
        ) {
            when {
                seedGateActive -> FeatureHeroSkeleton(heroHeight = heroHeight)
                resolvedFeaturedItems.value.isNotEmpty() -> {
                    val activeItem = resolvedFeaturedItems.value.getOrNull(currentHeroIndex)
                    if (activeItem != null) {
                        val activeId = activeItem.id
                        LaunchedEffect(activeId) {
                            if (activeId != null && activeId !in favoriteById) {
                                mediaRepository.getItemById(activeId).getOrNull()?.let {
                                    favoriteById[activeId] = it.userData?.isFavorite == true
                                }
                            }
                        }
                        FeatureHeroCard(
                            item = activeItem,
                            isFavorite = activeId?.let { favoriteById[it] }
                                ?: (activeItem.userData?.isFavorite == true),
                            onPlay = {
                                scope.launch {
                                    val playItemId = if (activeItem.type == "Series" && activeId != null) {
                                        mediaRepository.getNextUpItems(seriesId = activeId, limit = 1)
                                            .getOrNull()?.firstOrNull()?.id
                                            ?: mediaRepository.getEpisodes(seriesId = activeId, limit = 1)
                                                .getOrNull()?.firstOrNull()?.id
                                    } else {
                                        activeId
                                    }
                                    playItemId?.let {
                                        heroReturnTarget.markSelected()
                                        onPlay(it)
                                    }
                                }
                            },
                            onToggleFavorite = {
                                if (activeId != null) {
                                    val target = !(favoriteById[activeId] ?: (activeItem.userData?.isFavorite == true))
                                    scope.launch {
                                        if (mediaRepository.setFavoriteStatus(activeId, target).isSuccess) {
                                            favoriteById[activeId] = target
                                        }
                                    }
                                }
                            },
                            trailerUrl = (localizedTrailerUrl ?: activeItem.remoteTrailers?.firstOrNull()?.url)
                                ?.takeIf { autoplayTrailersEnabled && !trailerCompleted },
                            trailerVisible = trailerVisible,
                            onTrailerCompleted = { trailerCompleted = true },
                            verticalParallaxOffsetPx = verticalParallaxOffsetPx,
                            images = activeItem.id?.let { imageCacheByItemId[it] },
                            headerFocusRequester = initialChipFocusRequester,
                            entryActionFocusRequester = resolvedHeroActionFocusRequester,
                            belowContentFocusRequester = contentFocusRequester,
                            onHeroZoneFocused = onHeroZoneFocused,
                            onAdvanceToNextFeature = {
                                if (resolvedFeaturedItems.value.size > 1) {
                                    currentHeroIndex =
                                        (currentHeroIndex + 1) % resolvedFeaturedItems.value.size
                                    resolvedHeroActionFocusRequester.requestFocus()
                                }
                            },
                            onClick = {
                                heroReturnTarget.markSelected()
                                onItemClick(activeItem)
                            },
                            heroHeight = heroHeight,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                isLoading || isFeatureAssets -> FeatureHeroSkeleton(heroHeight = heroHeight)

                !error.isNullOrBlank() -> FeatureHeroError(error = error, heroHeight = heroHeight)

                else -> FeatureHeroError(error = "No featured content available", heroHeight = heroHeight)
            }

            CategoryBubbleTabs(
                selectedCategory = selectedCategory,
                onCategorySelected = onCategorySelected,
                sidebarFocusRequester = sidebarFocusRequester,
                initialChipFocusRequester = initialChipFocusRequester,
                onHeroZoneFocused = onHeroZoneFocused,
                contentFocusRequester = resolvedHeroActionFocusRequester,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 16.dp, top = 84.dp)
            )
        }

    }
}

private fun hasFeatureHeroAssets(item: BaseItemDto): Boolean {
    val hasLogo = item.parentLogoImageTag?.isNotBlank() == true ||
        item.imageTags
            ?.any { (type, tag) -> type.equals("Logo", ignoreCase = true) && tag.isNotBlank() } == true

    val hasBackdrop = item.backdropImageTags?.any { it.isNotBlank() } == true ||
        item.parentBackdropImageTags?.any { it.isNotBlank() } == true ||
        item.imageTags
            ?.any { (type, tag) -> type.equals("Backdrop", ignoreCase = true) && tag.isNotBlank() } == true

    return hasLogo && hasBackdrop
}

@Composable
private fun CategoryBubbleTabs(
    selectedCategory: String,
    onCategorySelected: (String) -> Unit,
    sidebarFocusRequester: FocusRequester? = null,
    initialChipFocusRequester: FocusRequester? = null,
    onHeroZoneFocused: (() -> Unit)? = null,
    contentFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HomeCategory.all.forEachIndexed { index, category ->
            val isSelected = selectedCategory == category
            var isFocused by remember(category) { mutableStateOf(false) }
            val textColor by animateColorAsState(
                targetValue = when {
                    isFocused -> JellyTokens.PrimaryButtonText
                    isSelected -> Color.White
                    else -> Color.White.copy(alpha = 0.75f)
                },
                label = "category_tab_text"
            )
            Column(
                modifier = Modifier
                    .then(
                        if (index == 0 && initialChipFocusRequester != null) {
                            Modifier.focusRequester(initialChipFocusRequester)
                        } else {
                            Modifier
                        }
                    )
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        when {
                            isFocused -> Color.White
                            isSelected -> JellyTokens.GlassFillStrong
                            else -> JellyTokens.GlassFillSoft
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = JellyTokens.GlassStroke,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .focusProperties {
                        if (sidebarFocusRequester != null) {
                            up = sidebarFocusRequester
                        }
                        if (index == 0 && sidebarFocusRequester != null) {
                            left = sidebarFocusRequester
                        }
                        if (contentFocusRequester != null) {
                            down = contentFocusRequester
                        }
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown &&
                            keyEvent.key == Key.DirectionDown &&
                            contentFocusRequester != null
                        ) {
                            runCatching { contentFocusRequester.requestFocus() }
                                .getOrDefault(false)
                        } else {
                            false
                        }
                    }
                    .onFocusChanged { state ->
                        isFocused = state.isFocused
                        if (state.isFocused) {
                            onHeroZoneFocused?.invoke()
                        }
                    }
                    .clickable { onCategorySelected(category) }
                    .focusable()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(HomeCategory.titleRes(category)),
                    color = textColor,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected || isFocused) FontWeight.SemiBold else FontWeight.Normal
                )
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(if (isSelected) 18.dp else 0.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (isSelected) Color.White.copy(alpha = 0.80f) else Color.Transparent
                        )
                )
            }
        }
    }
}

@Composable
private fun FeatureHeroCard(
    item: BaseItemDto,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    trailerUrl: String?,
    trailerVisible: Boolean,
    onTrailerCompleted: () -> Unit,
    verticalParallaxOffsetPx: Float,
    images: FeatureCardImages?,
    headerFocusRequester: FocusRequester?,
    entryActionFocusRequester: FocusRequester?,
    belowContentFocusRequester: FocusRequester?,
    onHeroZoneFocused: (() -> Unit)?,
    onAdvanceToNextFeature: (() -> Unit)?,
    onClick: () -> Unit,
    heroHeight: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val itemName = item.name ?: stringResource(R.string.search_result_unknown_title)
    var contentVisible by remember { mutableStateOf(true) }
    val logoAlpha by animateFloatAsState(
        targetValue = if (contentVisible) 1f else 0f,
        label = "hero_logo_alpha"
    )
    val metaAlpha by animateFloatAsState(
        targetValue = if (contentVisible) 1f else 0f,
        label = "hero_meta_alpha"
    )
    val metaOffset by animateFloatAsState(
        targetValue = if (contentVisible) 0f else 10f,
        label = "hero_meta_offset"
    )

    val lowBackdropUrl = images?.lowBackdropUrl ?: images?.backdropUrl
    val backdropUrl = images?.backdropUrl
    val logoUrl = images?.logoUrl
    var lowResImage by remember(item.id, lowBackdropUrl) { mutableStateOf(false) }
    val backdropParallaxShift = remember(verticalParallaxOffsetPx) { verticalParallaxOffsetPx * 0.4f }
    val localPlayFocusRequester = remember(item.id) { FocusRequester() }
    val playFocusRequester = entryActionFocusRequester ?: localPlayFocusRequester
    val favoriteFocusRequester = remember(item.id) { FocusRequester() }
    val moreInfoFocusRequester = remember(item.id) { FocusRequester() }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight),
        shape = JellyShapes.Hero,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!lowBackdropUrl.isNullOrBlank()) {
                val lowPainter = rememberAsyncImagePainter(
                    model = ImageRequest.Builder(context)
                        .data(lowBackdropUrl)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .networkCachePolicy(CachePolicy.ENABLED)
                        .crossfade(false)
                        .allowHardware(true)
                        .allowRgb565(true)
                        .build()
                )
                val lowState by lowPainter.state.collectAsState()
                LaunchedEffect(lowState) {
                    if (lowState is AsyncImagePainter.State.Success ||
                        lowState is AsyncImagePainter.State.Error
                    ) {
                        lowResImage = true
                    }
                }

                Image(
                    painter = lowPainter,
                    contentDescription = itemName,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            translationY = backdropParallaxShift,
                            scaleX = 1.06f,
                            scaleY = 1.06f
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(JellyTokens.Canvas)
                )
            }

            if (!backdropUrl.isNullOrBlank() && lowResImage) {
                val highPainter = rememberAsyncImagePainter(
                    model = ImageRequest.Builder(context)
                        .data(backdropUrl)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .networkCachePolicy(CachePolicy.ENABLED)
                        .crossfade(true)
                        .allowHardware(true)
                        .allowRgb565(true)
                        .build()
                )
                val highState by highPainter.state.collectAsState()
                val highResImage = highState is AsyncImagePainter.State.Success
                val highAlpha by animateFloatAsState(
                    targetValue = if (highResImage) 1f else 0f,
                    label = "hero_backdrop_high_alpha"
                )

                Image(
                    painter = highPainter,
                    contentDescription = itemName,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            translationY = backdropParallaxShift,
                            alpha = highAlpha,
                            scaleX = 1.06f,
                            scaleY = 1.06f
                        )
                )
            }

            if (!trailerUrl.isNullOrBlank()) {
                key(trailerUrl) {
                    InlineTrailerPlayer(
                        trailerUrl = trailerUrl,
                        isVisible = trailerVisible,
                        showBuiltInMute = false,
                        modifier = Modifier.fillMaxSize(),
                        onPlaybackCompleted = onTrailerCompleted,
                        onError = { onTrailerCompleted() }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to JellyTokens.Canvas.copy(alpha = 0.85f),
                                0.18f to JellyTokens.Canvas.copy(alpha = 0.62f),
                                0.35f to JellyTokens.Canvas.copy(alpha = 0.30f),
                                0.50f to Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.55f to JellyTokens.Canvas.copy(alpha = 0.20f),
                                0.75f to JellyTokens.Canvas.copy(alpha = 0.55f),
                                0.90f to JellyTokens.Canvas.copy(alpha = 0.88f),
                                1.0f to JellyTokens.Canvas
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.42f)
                    .widthIn(max = 460.dp)
                    .padding(start = 32.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Box(
                    modifier = Modifier
                        .glassSurface(shape = JellyShapes.Pill, fill = JellyTokens.GlassFillStrong)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (item.type == "Series") "SERIES" else "MOVIE",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
                if (!logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(logoUrl)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .networkCachePolicy(CachePolicy.ENABLED)
                            .crossfade(false)
                            .allowHardware(true)
                            .allowRgb565(false)
                            .build(),
                        contentDescription = stringResource(
                            R.string.feature_logo_content_description,
                            itemName
                        ),
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        modifier = Modifier
                            .height(56.dp)
                            .fillMaxWidth(0.80f)
                            .graphicsLayer(alpha = logoAlpha)
                    )
                } else {
                    Text(
                        text = itemName,
                        color = Color.White,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        lineHeight = 40.sp,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(0.85f)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer(
                            alpha = metaAlpha,
                            translationY = metaOffset
                        ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val resolvedYear = item.productionYear ?: item.premiereDate
                        ?.take(4)
                        ?.toIntOrNull()

                    resolvedYear?.let { year ->
                        Text(
                            text = year.toString(),
                            color = Color.White.copy(alpha = 0.90f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (item.type == "Series") {
                        val seasonCount = item.childCount
                        if (seasonCount != null && seasonCount > 0) {
                            Text(
                                text = if (seasonCount == 1) "1 Season" else "$seasonCount Seasons",
                                color = Color.White.copy(alpha = 0.90f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        item.runTimeTicks
                            ?.takeIf { it > 0L }
                            ?.let { runtimeTicks ->
                                val totalMinutes = (runtimeTicks / 600_000_000L).toInt()
                                if (totalMinutes > 0) {
                                    val hours = totalMinutes / 60
                                    val minutes = totalMinutes % 60
                                    val runtimeText = if (hours > 0) {
                                        "${hours}h ${minutes}m"
                                    } else {
                                        "${minutes}m"
                                    }
                                    Text(
                                        text = runtimeText,
                                        color = Color.White.copy(alpha = 0.90f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                    }

                    val firstGenre = item.genres.orEmpty().firstOrNull()
                    if (!firstGenre.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(JellyShapes.Pill)
                                .background(JellyTokens.GlassFillStrong)
                                .border(
                                    width = 1.dp,
                                    color = JellyTokens.GlassStroke,
                                    shape = JellyShapes.Pill
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = firstGenre,
                                color = Color.White.copy(alpha = 0.95f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val ratingValue = item.communityRating
                    if (ratingValue != null && ratingValue > 0f) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val fullStars = (ratingValue / 2f).toInt().coerceIn(0, 5)
                            repeat(fullStars) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = AppColors.Amber,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = String.format("%.1f", ratingValue),
                                color = Color.White.copy(alpha = 0.90f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                item.overview
                    ?.takeIf { it.isNotBlank() }
                    ?.let { overview ->
                        Text(
                            text = overview,
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(0.90f)
                        )
                    }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeatureHeroPlayButton(
                        text = stringResource(R.string.play),
                        onFocusChanged = { isFocused ->
                            if (isFocused) onHeroZoneFocused?.invoke()
                        },
                        modifier = Modifier
                            .focusRequester(playFocusRequester)
                            .focusProperties {
                                up = headerFocusRequester ?: FocusRequester.Default
                                right = favoriteFocusRequester
                                down = belowContentFocusRequester ?: FocusRequester.Default
                            },
                        onClick = onPlay
                    )

                    FeatureHeroCircleButton(
                        icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        onFocusChanged = { isFocused ->
                            if (isFocused) onHeroZoneFocused?.invoke()
                        },
                        modifier = Modifier
                            .focusRequester(favoriteFocusRequester)
                            .focusProperties {
                                up = headerFocusRequester ?: FocusRequester.Default
                                left = playFocusRequester
                                right = moreInfoFocusRequester
                                down = belowContentFocusRequester ?: FocusRequester.Default
                            },
                        onClick = onToggleFavorite
                    )

                    FeatureHeroCircleButton(
                        icon = Icons.Rounded.Info,
                        label = stringResource(R.string.dashboard_more_info),
                        contentDescription = stringResource(R.string.dashboard_more_info),
                        onFocusChanged = { isFocused ->
                            if (isFocused) onHeroZoneFocused?.invoke()
                        },
                        onRightPressed = onAdvanceToNextFeature,
                        modifier = Modifier
                            .focusRequester(moreInfoFocusRequester)
                            .focusProperties {
                                up = headerFocusRequester ?: FocusRequester.Default
                                left = favoriteFocusRequester
                                down = belowContentFocusRequester ?: FocusRequester.Default
                            },
                        onClick = onClick
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 28.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val rating = item.communityRating
                if (rating != null && rating > 0f) {
                    Box(
                        modifier = Modifier
                            .glassSurface(shape = JellyShapes.Pill)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "★ " + String.format("%.1f", rating),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                val genre = item.genres.orEmpty().firstOrNull()
                if (!genre.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .glassSurface(shape = JellyShapes.Pill)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = genre,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureHeroPlayButton(
    text: String,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1f,
        label = "play_btn_scale"
    )

    Row(
        modifier = modifier
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .clip(RoundedCornerShape(999.dp))
            .background(if (isFocused) Color.White else Color.White.copy(alpha = 0.95f))
            .border(
                width = if (isFocused) 2.dp else 0.dp,
                // Focused (and unfocused) fill is white, so the focus
                // ring must be dark to be visible on it.
                color = if (isFocused) JellyTokens.Canvas else Color.Transparent,
                shape = RoundedCornerShape(999.dp)
            )
            .onFocusChanged { state ->
                isFocused = state.isFocused
                onFocusChanged?.invoke(state.isFocused)
            }
            .clickable(onClick = onClick)
            .focusable()
            .padding(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = JellyTokens.PrimaryButtonText,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = text,
            color = JellyTokens.PrimaryButtonText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FeatureHeroCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String? = null,
    contentDescription: String,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    onRightPressed: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.12f else 1f,
        label = "circle_btn_scale"
    )

    Row(
        modifier = modifier
            .height(40.dp)
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .clip(JellyShapes.Pill)
            .background(
                if (isFocused) Color.White
                else JellyTokens.SecondaryButtonFill
            )
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                // Focused fill is white; a white FocusStroke ring
                // would vanish on it, so use the dark canvas tone.
                color = if (isFocused) JellyTokens.Canvas else JellyTokens.GlassStroke,
                shape = JellyShapes.Pill
            )
            .onFocusChanged { state ->
                isFocused = state.isFocused
                onFocusChanged?.invoke(state.isFocused)
            }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    keyEvent.key == Key.DirectionRight &&
                    onRightPressed != null
                ) {
                    onRightPressed()
                    true
                } else {
                    false
                }
            }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = if (label != null) 16.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isFocused) JellyTokens.PrimaryButtonText else Color.White,
            modifier = Modifier.size(18.dp)
        )
        if (label != null) {
            Text(
                text = label,
                color = if (isFocused) JellyTokens.PrimaryButtonText else Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FeatureHeroSkeleton(heroHeight: Dp) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight),
        shape = JellyShapes.Hero,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(JellyTokens.Canvas)
        )
    }
}

@Composable
private fun FeatureHeroError(error: String, heroHeight: Dp) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight),
        shape = JellyShapes.Hero,
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.76f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
    }
}
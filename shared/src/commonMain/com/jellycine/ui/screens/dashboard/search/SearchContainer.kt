package com.jellycine.ui.screens.dashboard.search

import androidx.compose.foundation.text.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jellycine.resources.*
import org.jetbrains.compose.resources.stringResource
import com.jellycine.data.model.*
import com.jellycine.data.util.currentTimeMillis
import com.jellycine.data.repository.*
import com.jellycine.ui.components.common.containerHeightDp
import com.jellycine.ui.components.common.containerWidthDp
import com.jellycine.ui.components.common.isTabletScreen
import com.jellycine.ui.theme.JellyShapes
import com.jellycine.ui.theme.JellyTokens
import com.jellycine.util.*
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.*
import coil3.PlatformContext
import coil3.compose.LocalPlatformContext
import coil3.request.*
import kotlinx.coroutines.delay

private class SearchBurstImagePrefetcher {
    private val prefetchedPrimary = ConcurrentCache<String, Boolean>()

    suspend fun preload(
        items: List<BaseItemDto>,
        mediaRepository: MediaRepository,
        context: PlatformContext,
        enableImageEnhancers: Boolean
    ) {
        if (items.isEmpty()) return
        val imageLoader = SingletonImageLoader.get(context)
        val distinctItems = items.asSequence()
            .filter { !it.id.isNullOrBlank() }
            .distinctBy { it.id }
            .toList()
            .take(36)

        suspend fun enqueuePrimary(item: BaseItemDto) {
            val itemId = item.id ?: return
            if (prefetchedPrimary.putIfAbsent(itemId, true) != null) return

            val itemEnhancersEnabled = if (item.type.equals("Episode", ignoreCase = true)) {
                false
            } else {
                enableImageEnhancers
            }

            val primaryUrl = mediaRepository.getImageUrlString(
                itemId = itemId,
                imageType = "Primary",
                width = 300,
                height = 450,
                quality = 80,
                enableImageEnhancers = itemEnhancersEnabled
            )

            if (!primaryUrl.isNullOrBlank()) {
                imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(primaryUrl)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .networkCachePolicy(CachePolicy.ENABLED)
                        .crossfade(false)
                        .platformBitmapConfig(allowRgb565 = true)
                        .build()
                )
            }
        }

        distinctItems.take(10).forEach { item ->
            enqueuePrimary(item)
        }

        if (distinctItems.size > 10) {
            delay(200)
            distinctItems.drop(10).forEach { item ->
                enqueuePrimary(item)
            }
        }
    }
}

@Composable
fun SeerrConnectionEffect(
    viewModel: SearchViewModel,
    authRepository: AuthRepository
) {
    val activeServerId by authRepository.getActiveServerId().collectAsStateWithLifecycle(
        initialValue = authRepository.getActiveSessionSnapshot().activeServerId
    )
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(activeServerId) {
        viewModel.refreshSeerrConnectionState(activeServerId)
    }

    DisposableEffect(lifecycleOwner, activeServerId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSeerrConnectionState(activeServerId)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

@Composable
fun SearchPrefetchEffect(
    uiState: SearchUiState,
    isSearchActive: Boolean,
    mediaRepository: MediaRepository,
    disablePosterEnhancers: Boolean
) {
    val context = LocalPlatformContext.current
    val prefetcher = remember(disablePosterEnhancers) { SearchBurstImagePrefetcher() }
    val burstPrefetchItems = remember(
        isSearchActive,
        uiState.movieResults,
        uiState.showResults,
        uiState.episodeResults
    ) {
        if (isSearchActive) {
            buildList {
                addAll(uiState.movieResults.take(12))
                addAll(uiState.showResults.take(12))
                addAll(uiState.episodeResults.take(12))
            }.filter { it.id != null && !it.name.isNullOrBlank() }
                .distinctBy { it.id }
        } else {
            emptyList()
        }
    }

    LaunchedEffect(burstPrefetchItems.hashCode(), disablePosterEnhancers) {
        if (burstPrefetchItems.isEmpty()) return@LaunchedEffect
        prefetcher.preload(
            items = burstPrefetchItems,
            mediaRepository = mediaRepository,
            context = context,
            enableImageEnhancers = !disablePosterEnhancers
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchContainer(
    mediaRepository: MediaRepository,
    authRepository: AuthRepository,
    disablePosterEnhancers: Boolean,
    modifier: Modifier = Modifier,
    seerr: SearchSeerrSource? = null,
    onNavigateToDetail: (BaseItemDto) -> Unit = {},
    onCancel: () -> Unit = {},
    // Opens real genre browse (ViewAll seeded with the genre), never a
    // title text search. Hosts wire this to their genre destination.
    onGenreClick: (String) -> Unit = {}
) {
    val viewModel: SearchViewModel = viewModel { SearchViewModel(mediaRepository, authRepository, seerr) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedDiscoveryTab by viewModel.selectedDiscoveryTab.collectAsStateWithLifecycle()
    val selectedSearchTypes by viewModel.selectedSearchTypes.collectAsStateWithLifecycle()

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val isSearchActive = searchQuery.isNotEmpty()

    SeerrConnectionEffect(viewModel = viewModel, authRepository = authRepository)

    SearchPrefetchEffect(
        uiState = uiState,
        isSearchActive = isSearchActive,
        mediaRepository = mediaRepository,
        disablePosterEnhancers = disablePosterEnhancers
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(JellyTokens.Canvas)
    ) {
        if (isSearchActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 120.dp)
            ) {
                if (uiState.isSearching) {
                    SearchResultsViewSkeleton()
                } else if (uiState.hasSearchResults) {
                    SearchResultsView(
                        uiState = uiState,
                        mediaRepository = mediaRepository,
                        disablePosterEnhancers = disablePosterEnhancers,
                        onItemClick = onNavigateToDetail,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptySearchState(
                            message = uiState.error ?: stringResource(Res.string.search_no_results)
                        )
                    }
                }
            }
        } else {
            val showSeerrDiscovery = uiState.showsSeerrDiscovery(selectedDiscoveryTab)
            // Genre tiles from already-loaded suggestions (no extra API).
            // Skipped when Seerr discovery tabs occupy the strip (more
            // than the lone Suggestions chip), on tablet layouts whose
            // carousel geometry is absolute, and on short screens where
            // the carousel would be squeezed. Tiles live in normal flow
            // below the search bar, so they cover neither it nor the
            // Suggestions chip (which renders inside the section below).
            val genres = remember(uiState.suggestions) {
                uiState.suggestions
                    .flatMap { it.genres.orEmpty() }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(8)
            }
            val showGenreTiles = genres.isNotEmpty() &&
                uiState.discoveryTabs.size <= 1 &&
                !showSeerrDiscovery &&
                containerHeightDp() >= 600.dp &&
                !isTabletScreen(containerWidthDp(), containerHeightDp())
            Column(modifier = Modifier.fillMaxSize()) {
                if (showGenreTiles) {
                    SearchGenreTiles(
                        genres = genres,
                        onGenreClick = onGenreClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 72.dp, bottom = 4.dp)
                    )
                }
                ImmersiveSection(
                    mediaRepository = mediaRepository,
                    movies = if (showSeerrDiscovery) uiState.seerrDiscoveryItems else uiState.suggestions,
                    isLoading = if (showSeerrDiscovery) uiState.seerrDiscoveryLoading else uiState.SuggestionsLoading,
                    onItemClick = { item ->
                        onNavigateToDetail(item.withJellyfinNavigationId())
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = if (showGenreTiles) 0.dp else 20.dp),
                    discoveryTabs = uiState.discoveryTabs,
                    selectedDiscoveryTab = selectedDiscoveryTab,
                    onDiscoveryTabClick = viewModel::selectDiscoveryTab,
                    fillAvailableHeight = true,
                    compactTopReserve = showGenreTiles
                )
            }
        }

        if (isSearchActive) {
            SearchTypeChips(
                selectedTypes = selectedSearchTypes,
                onToggle = viewModel::toggleSearchType,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 16.dp, top = 72.dp, end = 16.dp)
            )
        }

        SearchBar(
            query = searchQuery,
            onQueryChange = viewModel::updateSearchQuery,
            onCancel = onCancel,
            onSearch = viewModel::executeSearch,
            focusRequester = focusRequester,
            keyboardController = keyboardController,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

private val SearchGenreGradients = listOf(
    listOf(Color(0xFF7C3AED), Color(0xFF2563EB)),
    listOf(Color(0xFFDB2777), Color(0xFFF97316)),
    listOf(Color(0xFF0D9488), Color(0xFF22C55E)),
    listOf(Color(0xFF4F46E5), Color(0xFF9333EA)),
    listOf(Color(0xFF0284C7), Color(0xFF06B6D4)),
    listOf(Color(0xFFBE123C), Color(0xFFEC4899)),
    listOf(Color(0xFFB45309), Color(0xFFF59E0B)),
    listOf(Color(0xFF15803D), Color(0xFF84CC16))
)

/**
 * Vibrant gradient genre tiles (18dp category radius, glass stroke).
 * Tapping opens real genre browse via [onGenreClick]; the genre name is
 * the accessible label, so no extra string resources are needed.
 */
@Composable
private fun SearchGenreTiles(
    genres: List<String>,
    onGenreClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var lastClickMs by remember { mutableLongStateOf(0L) }
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        itemsIndexed(genres, key = { _, genre -> genre }) { index, genre ->
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .height(72.dp)
                    .clip(JellyShapes.CategoryTile)
                    .background(
                        brush = Brush.linearGradient(
                            SearchGenreGradients[index % SearchGenreGradients.size]
                        ),
                        shape = JellyShapes.CategoryTile
                    )
                    .border(
                        width = JellyTokens.GlassStrokeWidth,
                        color = JellyTokens.GlassStroke,
                        shape = JellyShapes.CategoryTile
                    )
                    .clickable(role = Role.Button) {
                        val now = currentTimeMillis()
                        if (now - lastClickMs >= 800L) {
                            lastClickMs = now
                            onGenreClick(genre)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Text(
                    text = genre,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SearchTypeChips(
    selectedTypes: Set<SearchMediaType>,
    onToggle: (SearchMediaType) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SearchMediaType.entries.forEach { type ->
            val selected = type in selectedTypes
            Card(
                modifier = Modifier
                    .clip(JellyShapes.Pill)
                    .clickable { onToggle(type) },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) {
                        JellyTokens.PrimaryButtonFill
                    } else {
                        JellyTokens.GlassFill
                    }
                ),
                shape = JellyShapes.Pill,
                border = BorderStroke(
                    JellyTokens.GlassStrokeWidth,
                    if (selected) Color.Transparent else JellyTokens.GlassStroke
                )
            ) {
                Text(
                    text = type.label(),
                    color = if (selected) JellyTokens.PrimaryButtonText else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SearchMediaType.label(): String = when (this) {
    SearchMediaType.MOVIE -> stringResource(Res.string.movies)
    SearchMediaType.SERIES -> stringResource(Res.string.search_results_shows)
    SearchMediaType.EPISODE -> stringResource(Res.string.search_results_episodes)
}

fun BaseItemDto.withJellyfinNavigationId(): BaseItemDto {
    val jellyfinMediaId = providerIds?.get("jellyfin")?.takeIf { it.isNotBlank() } ?: return this
    return copy(id = jellyfinMediaId)
}

@Composable
fun SearchDiscoveryTab.label(): String = when (this) {
    SearchDiscoveryTab.SUGGESTIONS -> stringResource(Res.string.suggestions)
    SearchDiscoveryTab.TRENDING -> stringResource(Res.string.search_discover_trending)
    SearchDiscoveryTab.POPULAR_MOVIES -> stringResource(Res.string.search_discover_popular_movies)
    SearchDiscoveryTab.POPULAR_SHOWS -> stringResource(Res.string.search_discover_popular_shows)
    SearchDiscoveryTab.UPCOMING_MOVIES -> stringResource(Res.string.search_discover_upcoming_movies)
    SearchDiscoveryTab.UPCOMING_SHOWS -> stringResource(Res.string.search_discover_upcoming_shows)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSearch: () -> Unit,
    focusRequester: FocusRequester,
    keyboardController: SoftwareKeyboardController?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Card(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                // Dark scrim under the glass fill keeps the translucent
                // pill readable over bright posters (same as the nav bar).
                .background(
                    color = JellyTokens.GlassScrim,
                    shape = JellyShapes.Pill
                ),
            colors = CardDefaults.cardColors(
                containerColor = JellyTokens.GlassFill
            ),
            shape = JellyShapes.Pill,
            border = BorderStroke(JellyTokens.GlassStrokeWidth, JellyTokens.GlassStroke)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    // The 48dp clear target below replaces most of the
                    // vertical padding so the bar height does not grow
                    // when the clear button appears.
                    .padding(
                        horizontal = 18.dp,
                        vertical = if (query.isEmpty()) 0.dp else 2.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(Res.string.search),
                    tint = JellyTokens.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Box(
                    modifier = Modifier.weight(1f)
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 16.sp
                        ),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                onSearch()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                    
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.search_hint),
                            color = JellyTokens.TextMuted,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(Res.string.clear_search),
                            tint = JellyTokens.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        TextButton(
            onClick = onCancel,
            colors = ButtonDefaults.textButtonColors(
                contentColor = Color.White
            )
        ) {
            Text(
                text = stringResource(Res.string.cancel),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
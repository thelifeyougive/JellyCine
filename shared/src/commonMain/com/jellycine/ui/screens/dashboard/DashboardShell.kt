package com.jellycine.ui.screens.dashboard

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.jellycine.resources.*
import com.jellycine.ui.components.common.StatusBarScrim
import com.jellycine.ui.theme.JellyShapes
import com.jellycine.ui.theme.JellyTokens
import com.jellycine.ui.theme.glassSurface
import kotlin.math.*
import org.jetbrains.compose.resources.stringResource

class DashboardShellScope internal constructor(
    val currentRoute: String,
    val homeScrollState: LazyListState,
    val navigateTo: (DashboardDestination) -> Unit
)

private val offlineAllowedRoutes = setOf(
    DashboardDestination.Home.route,
    DashboardDestination.Settings.route
)

@Composable
fun DashboardShell(
    isNetworkAvailable: Boolean,
    modifier: Modifier = Modifier,
    overlay: @Composable DashboardShellScope.() -> Unit = {},
    content: @Composable DashboardShellScope.(route: String) -> Unit
) {
    var currentRoute by rememberSaveable { mutableStateOf(DashboardDestination.Home.route) }
    val homeScrollState = rememberLazyListState()
    var homeScrollToTop by remember { mutableIntStateOf(0) }

    val density = LocalDensity.current
    val navigationBarInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val bottomBarHideDistancePx =
        with(density) { (DashboardNavigationBarHeight + 36.dp).toPx() } + navigationBarInsetPx
    val hideThresholdPx = with(density) { 22.dp.toPx() }
    val showThresholdPx = with(density) { 14.dp.toPx() }
    var isBottomBarVisible by remember { mutableStateOf(true) }
    var accumulatedScrollPx by remember { mutableFloatStateOf(0f) }

    val navigateTo: (DashboardDestination) -> Unit = { destination ->
        if (
            destination == DashboardDestination.Home &&
            currentRoute == DashboardDestination.Home.route
        ) {
            homeScrollToTop += 1
        }
        if (currentRoute != destination.route) {
            currentRoute = destination.route
        }
    }

    val bottomBarScrollConnection = remember(hideThresholdPx, showThresholdPx, isNetworkAvailable) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!isNetworkAvailable) return Offset.Zero
                if (source != NestedScrollSource.UserInput) return Offset.Zero

                val deltaY = available.y
                if (deltaY == 0f) return Offset.Zero

                if (abs(available.y) < abs(available.x)) return Offset.Zero

                if (deltaY < 0f) {
                    accumulatedScrollPx = min(0f, accumulatedScrollPx + deltaY)
                    if (isBottomBarVisible && -accumulatedScrollPx >= hideThresholdPx) {
                        isBottomBarVisible = false
                        accumulatedScrollPx = 0f
                    }
                } else {
                    accumulatedScrollPx = max(0f, accumulatedScrollPx + deltaY)
                    if (!isBottomBarVisible && accumulatedScrollPx >= showThresholdPx) {
                        isBottomBarVisible = true
                        accumulatedScrollPx = 0f
                    }
                }

                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!isNetworkAvailable) return Velocity.Zero
                if (available.y < -500f) {
                    isBottomBarVisible = false
                } else if (available.y > 500f) {
                    isBottomBarVisible = true
                }
                accumulatedScrollPx = 0f
                return Velocity.Zero
            }
        }
    }

    LaunchedEffect(currentRoute) {
        isBottomBarVisible = true
        accumulatedScrollPx = 0f
    }
    LaunchedEffect(isNetworkAvailable) {
        if (!isNetworkAvailable) {
            isBottomBarVisible = true
            accumulatedScrollPx = 0f
        }
    }

    val bottomBarTransition = updateTransition(
        targetState = isBottomBarVisible,
        label = "bottom_bar_visibility"
    )
    val bottomBarTranslationPx by bottomBarTransition.animateFloat(
        transitionSpec = {
            tween(
                durationMillis = if (targetState) 440 else 320,
                easing = FastOutSlowInEasing
            )
        },
        label = "bottom_bar_translation"
    ) { visible ->
        if (visible) 0f else bottomBarHideDistancePx
    }
    val bottomBarAlpha by bottomBarTransition.animateFloat(
        transitionSpec = {
            tween(
                durationMillis = if (targetState) 420 else 260,
                easing = LinearOutSlowInEasing
            )
        },
        label = "bottom_bar_alpha"
    ) { visible ->
        if (visible) 1f else 0f
    }

    LaunchedEffect(currentRoute, homeScrollToTop) {
        if (
            currentRoute != DashboardDestination.Home.route ||
            homeScrollToTop == 0
        ) {
            return@LaunchedEffect
        }

        if (
            homeScrollState.firstVisibleItemIndex != 0 ||
            homeScrollState.firstVisibleItemScrollOffset != 0
        ) {
            homeScrollState.animateScrollToItem(0)
        }
        homeScrollToTop = 0
    }

    LaunchedEffect(isNetworkAvailable, currentRoute) {
        if (!isNetworkAvailable && currentRoute !in offlineAllowedRoutes) {
            currentRoute = DashboardDestination.Home.route
        }
    }

    val scope = DashboardShellScope(
        currentRoute = currentRoute,
        homeScrollState = homeScrollState,
        navigateTo = navigateTo
    )
    val stateHolder = rememberSaveableStateHolder()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(JellyTokens.Canvas)
    ) {
        // Tablet / wide-screen: floating glass sidebar replaces the
        // bottom bar. Below 600dp the phone layout is unchanged.
        // Short wide windows (landscape phones) keep the bottom bar:
        // the sidebar needs height for its destinations too.
        val useSidebar = maxWidth >= 600.dp && maxHeight >= 600.dp
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = currentRoute,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (useSidebar) {
                            Modifier.padding(start = 252.dp)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (isNetworkAvailable) {
                            Modifier.nestedScroll(bottomBarScrollConnection)
                        } else {
                            Modifier
                        }
                    )
                    .graphicsLayer(
                        translationY = when (currentRoute) {
                            DashboardDestination.Search.route -> -2f
                            else -> 0f
                        },
                        transformOrigin = TransformOrigin.Center
                    ),
                transitionSpec = {
                    // No crossfade: the outgoing tab must not show
                    // through the incoming one (ghosting). It is
                    // removed at once and the incoming tab fades in
                    // over the opaque canvas below.
                    fadeIn(tween(200, easing = FastOutSlowInEasing)) togetherWith
                        ExitTransition.None
                },
                label = "dashboard_tabs"
            ) { route ->
                // Every destination gets its own opaque canvas fill,
                // so no tab can render semi-transparent over another
                // even if its root layout has no background.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(JellyTokens.Canvas)
                ) {
                    stateHolder.SaveableStateProvider(route) {
                        scope.content(route)
                    }
                }
            }

            // Phone only: keep scrolled content (hero, All/Movies/TV
            // chips, Libraries) from sliding under the status icons.
            // The tablet sidebar layout is unchanged.
            if (!useSidebar) {
                StatusBarScrim()
            }

            scope.overlay()

            if (useSidebar) {
                WideGlassSidebar(
                    currentRoute = currentRoute,
                    isNetworkAvailable = isNetworkAvailable,
                    onNavigate = navigateTo,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 16.dp, top = 16.dp, bottom = 16.dp)
                )
            } else {
                DashboardNavigationBar(
                    currentRoute = currentRoute,
                    isNetworkAvailable = isNetworkAvailable,
                    onNavigate = navigateTo,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer {
                            translationY = bottomBarTranslationPx
                            alpha = bottomBarAlpha
                            clip = false
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                )
            }
        }
    }
}


/**
 * Stage 3 tablet/wide sidebar: 220dp floating frosted-glass panel,
 * 28dp corners, detached 16dp from the edge. Existing destinations
 * only (Home, Library/Discover, My List/Favorites, Settings) plus a
 * Search pill; Shows/Movies/Recently Added have no shared-shell
 * destination to map to without new navigation.
 */
@Composable
private fun WideGlassSidebar(
    currentRoute: String,
    isNetworkAvailable: Boolean,
    onNavigate: (DashboardDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val destinations = if (isNetworkAvailable) {
        listOf(
            DashboardDestination.Home,
            DashboardDestination.MyMedia,
            DashboardDestination.Favorites,
            DashboardDestination.Settings
        )
    } else {
        listOf(
            DashboardDestination.Home,
            DashboardDestination.Settings
        )
    }
    Column(
        modifier = modifier
            .width(220.dp)
            .fillMaxHeight()
            // Dark scrim under the glass fill, same as the bottom nav,
            // so the panel stays readable over bright posters. The
            // scroll modifier sits inside the background/border so
            // only the destinations scroll, not the panel surface.
            .background(JellyTokens.GlassScrim, JellyShapes.Sidebar)
            .glassSurface(shape = JellyShapes.Sidebar)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            // Logo mark (red dot is a logo accent), not a profile avatar.
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(JellyTokens.Accent)
            )
            Text(
                text = "JellyCine",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isNetworkAvailable) {
            val searchSelected = currentRoute == DashboardDestination.Search.route
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(percent = 50))
                    .background(
                        if (searchSelected) Color.White else JellyTokens.GlassFill,
                        RoundedCornerShape(percent = 50)
                    )
                    .selectable(
                        selected = searchSelected,
                        role = Role.Tab,
                        onClick = { onNavigate(DashboardDestination.Search) }
                    )
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = if (searchSelected) {
                        JellyTokens.PrimaryButtonText
                    } else {
                        Color.White.copy(alpha = 0.75f)
                    },
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(Res.string.search),
                    color = if (searchSelected) {
                        JellyTokens.PrimaryButtonText
                    } else {
                        Color.White.copy(alpha = 0.75f)
                    },
                    fontSize = 14.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        destinations.forEach { destination ->
            val isSelected = currentRoute == destination.route
            val contentColor = if (isSelected) {
                JellyTokens.PrimaryButtonText
            } else {
                Color.White.copy(alpha = 0.75f)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(percent = 50))
                    .background(
                        if (isSelected) Color.White else Color.Transparent,
                        RoundedCornerShape(percent = 50)
                    )
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onNavigate(destination) }
                    )
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (isSelected) {
                        destination.selectedIcon
                    } else {
                        destination.unselectedIcon
                    },
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(destination.title),
                    color = contentColor,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) {
                        androidx.compose.ui.text.font.FontWeight.Bold
                    } else {
                        androidx.compose.ui.text.font.FontWeight.SemiBold
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

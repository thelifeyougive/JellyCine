package com.jellycine.app.ui.screens.dashboard

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.jellycine.data.model.PersistedHomeSnapshot
import com.jellycine.data.repository.*
import com.jellycine.shared.R
import com.jellycine.ui.components.common.ProfileImageLoader
import com.jellycine.ui.theme.JellyShapes
import com.jellycine.ui.theme.JellyTokens
import com.jellycine.ui.theme.glassSurface

/**
 * Stage 3: the expanding left rail is replaced by a centered floating
 * top pill nav. The composable name, destination set, entry
 * FocusRequester contract is preserved so DashboardContainer and
 * return-focus plumbing keep working unchanged. D-pad Down moves
 * focus into content via onMoveDown, consumed only when it reports
 * success; onMoveRight remains only as a legacy fallback.
 */
internal val TvNavInset = 32.dp

private val ItemShape = RoundedCornerShape(percent = 50)

internal sealed class DashboardDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Profile : DashboardDestination(
        route = "dashboard_profile",
        labelRes = R.string.profile,
        selectedIcon = Icons.Rounded.Person,
        unselectedIcon = Icons.Rounded.Person
    )

    data object Home : DashboardDestination(
        route = "dashboard_home",
        labelRes = R.string.home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Rounded.Home
    )

    // Shows/Movies are not NavHost destinations: DashboardContainer maps
    // them to the existing ViewAll filtered views (SERIES / MOVIES).
    data object Shows : DashboardDestination(
        route = "dashboard_shows",
        labelRes = R.string.search_results_shows,
        selectedIcon = Icons.Rounded.Tv,
        unselectedIcon = Icons.Rounded.Tv
    )

    data object Movies : DashboardDestination(
        route = "dashboard_movies",
        labelRes = R.string.movies,
        selectedIcon = Icons.Rounded.Movie,
        unselectedIcon = Icons.Rounded.Movie
    )

    data object Library : DashboardDestination(
        route = "dashboard_library",
        labelRes = R.string.dashboard_discover,
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Rounded.Explore
    )

    data object Search : DashboardDestination(
        route = "dashboard_search",
        labelRes = R.string.search,
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Rounded.Search
    )

    data object Favorites : DashboardDestination(
        route = "dashboard_favorites",
        labelRes = R.string.favorites,
        selectedIcon = Icons.Rounded.Favorite,
        unselectedIcon = Icons.Rounded.FavoriteBorder
    )

    data object Memory : DashboardDestination(
        route = "dashboard_memory",
        labelRes = R.string.dashboard_memory,
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Rounded.CalendarMonth
    )

    data object Settings : DashboardDestination(
        route = "dashboard_settings",
        labelRes = R.string.settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Rounded.Settings
    )
}

internal fun onlineDestinations(): List<DashboardDestination> = listOf(
    DashboardDestination.Profile,
    DashboardDestination.Search,
    DashboardDestination.Home,
    DashboardDestination.Shows,
    DashboardDestination.Movies,
    DashboardDestination.Library,
    DashboardDestination.Favorites,
    DashboardDestination.Memory,
    DashboardDestination.Settings
)

internal fun offlineDestinations(): List<DashboardDestination> = listOf(
    DashboardDestination.Profile,
    DashboardDestination.Home,
    DashboardDestination.Settings
)

@Composable
internal fun TvSidebarRail(
    destinations: List<DashboardDestination>,
    currentRoute: String,
    entryFocusRequester: FocusRequester? = null,
    // Legacy fallback, kept so existing callers still compile; new
    // callers pass onMoveDown instead.
    onMoveRight: () -> Unit = {},
    // D-pad Down is consumed only if this returns true (focus
    // actually moved into content).
    onMoveDown: (() -> Boolean)? = null,
    onDestinationSelected: (DashboardDestination) -> Unit,
    onRailFocusChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val moveDown: () -> Boolean = {
        onMoveDown?.invoke() ?: run {
            onMoveRight()
            true
        }
    }
    val currentItemRequester = entryFocusRequester ?: remember { FocusRequester() }
    // Entry focus lands on the selected tab; Shows/Movies open ViewAll
    // outside this NavHost, so fall back to Home when route is unknown.
    val entryRoute = destinations.firstOrNull { it.route == currentRoute }?.route
        ?: DashboardDestination.Home.route

    val item: @Composable (DashboardDestination, Boolean) -> Unit = { destination, iconOnly ->
        TvTopNavItem(
            destination = destination,
            isSelected = currentRoute == destination.route,
            iconOnly = iconOnly,
            focusRequester = currentItemRequester.takeIf { entryRoute == destination.route },
            onMoveDown = moveDown,
            onClick = { onDestinationSelected(destination) }
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TvNavInset, vertical = 16.dp)
            .onFocusChanged { onRailFocusChanged(it.hasFocus) }
            .focusProperties {
                onEnter = {
                    if (requestedFocusDirection == FocusDirection.Left ||
                        requestedFocusDirection == FocusDirection.Right
                    ) {
                        cancelFocusChange()
                    } else {
                        runCatching { currentItemRequester.requestFocus() }
                    }
                }
            }
            .focusGroup()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Far left: circular profile avatar with chevron.
            if (DashboardDestination.Profile in destinations) {
                TvTopNavProfile(
                    focusRequester = currentItemRequester.takeIf {
                        entryRoute == DashboardDestination.Profile.route
                    },
                    onMoveDown = moveDown,
                    onClick = { onDestinationSelected(DashboardDestination.Profile) }
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Centered floating glass pill cluster.
            Row(
                modifier = Modifier
                    .background(JellyTokens.GlassScrim, JellyShapes.Pill)
                    .glassSurface(shape = JellyShapes.Pill)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (DashboardDestination.Search in destinations) {
                    item(DashboardDestination.Search, true)
                }
                if (DashboardDestination.Home in destinations) {
                    item(DashboardDestination.Home, false)
                }
                if (DashboardDestination.Shows in destinations) {
                    item(DashboardDestination.Shows, false)
                }
                if (DashboardDestination.Movies in destinations) {
                    item(DashboardDestination.Movies, false)
                }
                if (DashboardDestination.Library in destinations) {
                    item(DashboardDestination.Library, false)
                }
                // Favorites/Memory stay reachable as icon pills.
                if (DashboardDestination.Favorites in destinations) {
                    item(DashboardDestination.Favorites, true)
                }
                if (DashboardDestination.Memory in destinations) {
                    item(DashboardDestination.Memory, true)
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            if (DashboardDestination.Settings in destinations) {
                TvTopNavItem(
                    destination = DashboardDestination.Settings,
                    isSelected = currentRoute == DashboardDestination.Settings.route,
                    iconOnly = true,
                    standaloneScrim = true,
                    focusRequester = currentItemRequester.takeIf {
                        entryRoute == DashboardDestination.Settings.route
                    },
                    onMoveDown = moveDown,
                    onClick = { onDestinationSelected(DashboardDestination.Settings) }
                )
                Spacer(modifier = Modifier.width(14.dp))
            }

            // Far right: minimalist logo mark (red dot is a logo accent).
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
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
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TvTopNavItem(
    destination: DashboardDestination,
    isSelected: Boolean,
    iconOnly: Boolean,
    standaloneScrim: Boolean = false,
    focusRequester: FocusRequester?,
    onMoveDown: () -> Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember(destination.route) { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) JellyTokens.FocusScale else 1f,
        animationSpec = tween(
            durationMillis = JellyTokens.FocusAnimationMillis,
            easing = FastOutSlowInEasing
        ),
        label = "tv_top_nav_item_scale"
    )
    // Focused is the solid white pill; selected (not focused) is a
    // glass pill with white text, so the two states are distinct.
    val contentColor = when {
        isFocused -> JellyTokens.PrimaryButtonText
        isSelected -> Color.White
        else -> Color.White.copy(alpha = 0.75f)
    }

    Row(
        modifier = Modifier
            .then(
                if (focusRequester != null) {
                    Modifier.focusRequester(focusRequester)
                } else {
                    Modifier
                }
            )
            .height(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(ItemShape)
            .then(
                if (standaloneScrim) {
                    Modifier.background(JellyTokens.GlassScrim, ItemShape)
                } else {
                    Modifier
                }
            )
            .background(
                when {
                    isFocused -> Color.White
                    isSelected -> Color.White.copy(alpha = 0.15f)
                    else -> Color.Transparent
                }
            )
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    keyEvent.key == Key.DirectionDown
                ) {
                    onMoveDown()
                } else {
                    false
                }
            }
            .onFocusChanged { state -> isFocused = state.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = if (iconOnly) 12.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
            contentDescription = stringResource(destination.labelRes),
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        if (!iconOnly) {
            Text(
                text = stringResource(destination.labelRes),
                color = contentColor,
                fontSize = 14.sp,
                fontWeight = if (isFocused || isSelected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TvTopNavProfile(
    focusRequester: FocusRequester?,
    onMoveDown: () -> Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) JellyTokens.FocusScale else 1f,
        animationSpec = tween(
            durationMillis = JellyTokens.FocusAnimationMillis,
            easing = FastOutSlowInEasing
        ),
        label = "tv_top_nav_profile_scale"
    )
    val context = LocalContext.current
    val authRepository = remember { AuthRepositoryProvider.getInstance(context) }
    val mediaRepository = remember { MediaRepositoryProvider.getInstance(context) }
    val session by authRepository.observeActiveSession().collectAsState(
        initial = authRepository.getActiveSessionSnapshot()
    )
    val persistedSnapshot = remember(session.activeServerId) {
        mediaRepository.getPersistedHomeSnapshot()
    }

    Row(
        modifier = Modifier
            .then(
                if (focusRequester != null) {
                    Modifier.focusRequester(focusRequester)
                } else {
                    Modifier
                }
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(ItemShape)
            .background(JellyTokens.GlassScrim, ItemShape)
            .background(
                if (isFocused) Color.White else JellyTokens.GlassFill
            )
            .border(
                width = 1.dp,
                color = if (isFocused) Color.White else JellyTokens.GlassStroke,
                shape = ItemShape
            )
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    keyEvent.key == Key.DirectionDown
                ) {
                    onMoveDown()
                } else {
                    false
                }
            }
            .onFocusChanged { state -> isFocused = state.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .requiredSize(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.1f))
        ) {
            ProfileImageLoader(
                imageUrl = session.profileImageUrl(persistedSnapshot),
                serverTypeRaw = session.serverType,
                modifier = Modifier.fillMaxSize()
            )
        }
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = stringResource(R.string.profile),
            tint = if (isFocused) JellyTokens.PrimaryButtonText
            else Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(18.dp)
        )
    }
}

internal fun ActiveSessionSnapshot.profileImageUrl(persisted: PersistedHomeSnapshot?): String? =
    savedServers.firstOrNull { it.id == activeServerId }?.profileImageUrl
        ?: persisted?.profileImageUrl

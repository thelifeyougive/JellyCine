package com.jellycine.ui.screens.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jellycine.resources.*
import com.jellycine.ui.components.common.containerHeightDp
import com.jellycine.ui.components.common.containerWidthDp
import com.jellycine.ui.theme.JellyShapes
import com.jellycine.ui.theme.JellyTokens
import com.jellycine.ui.theme.glassSurface
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

val DashboardNavigationBarHeight = 60.dp

/**
 * Bottom content clearance for tab screens: floating pill height +
 * its 16dp bottom margin + 16dp breathing room + the gesture-bar
 * inset, so the last row scrolls fully clear of the pill. In the
 * >=600dp sidebar layout (see DashboardShell) there is no bottom
 * pill, so only breathing room + inset remain. Callers that already
 * apply a Scaffold innerPadding (which includes the navigation-bar
 * inset) must subtract that bottom padding to avoid counting the
 * gesture inset twice.
 */
@Composable
fun dashboardBottomClearance(): Dp {
    val useSidebar = containerWidthDp() >= 600.dp && containerHeightDp() >= 600.dp
    val pillClearance = if (useSidebar) 0.dp else DashboardNavigationBarHeight + 16.dp
    return pillClearance + 16.dp +
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
}

/**
 * Stage 4 phone navigation: a floating, full-pill frosted-glass bar
 * hovering 16dp above the gesture bar (below 600dp; the >=600dp glass
 * sidebar in [DashboardShell] is untouched).
 *
 * All five existing destinations stay reachable in one row:
 * Home, Discover (MyMedia route), Search, Memory (Favorites route),
 * Settings. Offline keeps
 * only Home and Settings in a narrower centered pill. A white pill
 * indicator slides behind the selected tab; the active item shows its
 * icon plus label in dark #050507 on white, inactive items are white
 * at 75% with icon only. No red accent and no 3D curved bar.
 */
@Composable
fun DashboardNavigationBar(
    currentRoute: String?,
    isNetworkAvailable: Boolean,
    onNavigate: (DashboardDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val destinations = if (isNetworkAvailable) {
        listOf(
            DashboardDestination.Home,
            DashboardDestination.MyMedia,
            DashboardDestination.Search,
            DashboardDestination.Favorites,
            DashboardDestination.Settings
        )
    } else {
        listOf(
            DashboardDestination.Home,
            DashboardDestination.Settings
        )
    }
    val selectedIndex = destinations.indexOfFirst { it.route == currentRoute }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .then(
                    if (isNetworkAvailable) {
                        Modifier
                            .widthIn(max = 480.dp)
                            .fillMaxWidth()
                    } else {
                        Modifier.width(208.dp)
                    }
                )
                .height(DashboardNavigationBarHeight)
                .shadow(
                    elevation = 18.dp,
                    shape = JellyShapes.Pill,
                    clip = false
                )
                // Dark scrim under the glass fill keeps the translucent
                // pill readable over bright posters scrolling beneath it
                // (no backdrop blur; see DesignTokens).
                .background(
                    color = JellyTokens.GlassScrim,
                    shape = JellyShapes.Pill
                )
                .glassSurface(
                    shape = JellyShapes.Pill,
                    fill = JellyTokens.GlassFill
                )
                .clip(JellyShapes.Pill)
        ) {
            val innerPadding = 6.dp
            val slotWidth = (maxWidth - innerPadding * 2) / destinations.size

            val indicatorOffset by animateDpAsState(
                targetValue = innerPadding +
                    slotWidth * selectedIndex.coerceAtLeast(0),
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "nav_indicator_offset"
            )
            val indicatorAlpha by animateFloatAsState(
                targetValue = if (selectedIndex >= 0) 1f else 0f,
                animationSpec = tween(durationMillis = 180),
                label = "nav_indicator_alpha"
            )

            // Sliding white active pill, behind the tab items. In RTL
            // the row runs right-to-left and CenterStart is the right
            // edge, so the offset must move left (negative x).
            val indicatorSign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (indicatorOffset + 2.dp) * indicatorSign)
                    .width((slotWidth - 4.dp).coerceAtLeast(0.dp))
                    .height(42.dp)
                    .alpha(indicatorAlpha)
                    .background(
                        color = Color.White,
                        shape = JellyShapes.Pill
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DashboardNavigationBarHeight)
                    .padding(horizontal = innerPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { destination ->
                    NavigationItem(
                        modifier = Modifier.weight(1f),
                        slotWidth = slotWidth,
                        destination = destination,
                        isSelected = currentRoute == destination.route,
                        onClick = { onNavigate(destination) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NavigationItem(
    modifier: Modifier = Modifier,
    slotWidth: Dp,
    destination: DashboardDestination,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val title = stringResource(destination.title)
    val haptic = LocalHapticFeedback.current
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            JellyTokens.PrimaryButtonText
        } else {
            Color.White.copy(alpha = 0.75f)
        },
        animationSpec = tween(durationMillis = 220),
        label = "nav_content_color"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            // selectable merges descendants into one Tab node; the
            // label is only drawn when selected, so name the node
            // explicitly and keep the icon decorative (below).
            .semantics(mergeDescendants = true) { contentDescription = title }
            .selectable(
                selected = isSelected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.height(42.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isSelected) {
                    destination.selectedIcon
                } else {
                    destination.unselectedIcon
                },
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            // Label space always reserved (alpha only) so the icon
            // baseline is identical for selected/unselected items.
            val labelAlpha by animateFloatAsState(
                targetValue = if (isSelected) 1f else 0f,
                animationSpec = tween(durationMillis = 180),
                label = "nav_label_alpha"
            )
            Box(modifier = Modifier.height(14.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = title,
                    color = contentColor,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .alpha(labelAlpha)
                        .widthIn(max = (slotWidth - 8.dp).coerceAtLeast(0.dp))
                )
            }
        }
    }
}

sealed class DashboardDestination(
    val route: String,
    val title: StringResource,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    object Home : DashboardDestination(
        "dashboard_home",
        Res.string.home,
        Icons.Filled.Home,
        Icons.Outlined.Home
    )

    object MyMedia : DashboardDestination(
        "my_media",
        Res.string.dashboard_discover,
        Icons.Filled.Explore,
        Icons.Outlined.Explore
    )

    object Search : DashboardDestination(
        "search",
        Res.string.search,
        Icons.Filled.Search,
        Icons.Outlined.Search
    )

    object Favorites : DashboardDestination(
        "favorites",
        Res.string.dashboard_memory,
        Icons.Filled.CalendarMonth,
        Icons.Outlined.CalendarMonth
    )

    object Settings : DashboardDestination(
        "settings",
        Res.string.settings,
        Icons.Filled.Settings,
        Icons.Outlined.Settings
    )
}

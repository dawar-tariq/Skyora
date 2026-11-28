package com.skyora.weather.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skyora.weather.R
import com.skyora.weather.ui.theme.LocalReduceMotion
import com.skyora.weather.ui.theme.Manrope
import com.skyora.weather.ui.theme.SkyoraColors
import com.skyora.weather.ui.theme.SkyoraGlass
import com.skyora.weather.ui.theme.SkyoraRadius

data class SkyoraNavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

/**
 * Home, Saved, Search, Settings — the four places the app can be. Order is
 * Home · Saved · Search · Settings so the two "find a place" tabs sit together.
 */
val SkyoraDestinations = listOf(
    SkyoraNavDestination(
        route = "home",
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    SkyoraNavDestination(
        route = "saved",
        labelRes = R.string.nav_saved,
        selectedIcon = Icons.Filled.Bookmark,
        unselectedIcon = Icons.Outlined.BookmarkBorder,
    ),
    SkyoraNavDestination(
        route = "search",
        labelRes = R.string.nav_search,
        selectedIcon = Icons.Filled.Search,
        unselectedIcon = Icons.Outlined.Search,
    ),
    SkyoraNavDestination(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
)

/**
 * Floating glass navigation bar.
 *
 * It is an overlay rather than a Scaffold slot: the procedural sky runs edge to
 * edge behind it, and screens keep their last row clear via [LocalBottomBarInset].
 * The active tab gets a cyan pill behind the icon plus a short underline, which
 * survives both the bright daylight sky and the night theme.
 */
@Composable
fun SkyoraBottomNavigation(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        GlassBox(
            level = SkyoraGlass.SHEET,
            shape = RoundedCornerShape(SkyoraRadius.sheet),
            border = true,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SkyoraDestinations.forEach { destination ->
                    val selected = destination.route == currentRoute
                    val label = stringResource(destination.labelRes)
                    NavItem(
                        destination = destination,
                        label = label,
                        selected = selected,
                        reduceMotion = reduceMotion,
                        onClick = { onSelect(destination.route) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun NavItem(
    destination: SkyoraNavDestination,
    label: String,
    selected: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val iconTint by animateColorAsState(
        targetValue = if (selected) SkyoraColors.Cyan else SkyoraColors.TextTertiary,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "navIconTint",
    )
    val labelTint by animateColorAsState(
        targetValue = if (selected) SkyoraColors.CyanSoft else SkyoraColors.TextTertiary,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "navLabelTint",
    )
    val pillWidth by animateDpAsState(
        targetValue = if (selected) 46.dp else 0.dp,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "navPill",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(width = pillWidth, height = 30.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SkyoraColors.Cyan.copy(alpha = 0.16f)),
            )
            Icon(
                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontFamily = Manrope,
            fontSize = 10.sp,
            color = labelTint,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.3.sp),
        )
        Spacer(Modifier.height(4.dp))
        // Active underline: a second cue for anyone who cannot rely on colour.
        Box(
            modifier = Modifier
                .width(if (selected) 16.dp else 0.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(if (selected) SkyoraColors.Cyan else Color.Transparent),
        )
    }
}

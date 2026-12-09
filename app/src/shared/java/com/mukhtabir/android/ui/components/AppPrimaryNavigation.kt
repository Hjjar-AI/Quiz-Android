package com.mukhtabir.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.ui.theme.AppShapes

enum class AppPrimaryDestination(val labelRes: Int, val icon: ImageVector, val unselectedIcon: ImageVector) {
    HOME(R.string.home, Icons.Filled.Home, Icons.Outlined.Home),
    LIBRARY(R.string.nav_library_short, Icons.Filled.ListAlt, Icons.Outlined.ListAlt),
    PRACTICE(R.string.nav_practice, Icons.Filled.Quiz, Icons.Outlined.Quiz),
    BOOKMARKS(R.string.bookmarks, Icons.Filled.Bookmark, Icons.Outlined.Bookmark),
}

@Composable
fun AppPrimaryNavBar(
    items: List<AppPrimaryDestination>,
    selected: AppPrimaryDestination?,
    enabled: Boolean,
    onNavigate: (AppPrimaryDestination) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surface) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(NavigationBarDefaults.windowInsets)
                .selectableGroup().padding(horizontal = AppLayoutTokens.bottomNavigationHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap),
        ) {
            items.forEach { item ->
                val isSelected = selected == item
                Column(
                    Modifier.weight(1f).heightIn(min = AppLayoutTokens.bottomNavigationHeight)
                        .selectable(selected = isSelected, enabled = enabled, role = Role.Tab) { onNavigate(item) }
                        .padding(vertical = AppLayoutTokens.secondaryFrameInset)
                        .heightIn(min = AppLayoutTokens.secondaryVisualHeight).padding(AppLayoutTokens.navigationItemInsets),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CompositionLocalProvider(LocalContentColor provides if (isSelected) scheme.primary else scheme.onSurfaceVariant) {
                        AppDestinationIcon(item, isSelected, enabled)
                        Text(stringResource(item.labelRes), style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Same destinations/gates/handlers as bottom tabs, with scrollable labels at large text. */
@Composable
fun AppPrimaryNavRail(items: List<AppPrimaryDestination>, selected: AppPrimaryDestination?, enabled: Boolean,
    scale: Float, onNavigate: (AppPrimaryDestination) -> Unit) {
    NavigationRail(Modifier.width(AppLayoutTokens.navigationRailWidth * scale).fillMaxHeight()
        .verticalScroll(rememberScrollState()), containerColor = MaterialTheme.colorScheme.surface) {
        items.forEach { item ->
            val isSelected = selected == item
            NavigationRailItem(selected = isSelected, enabled = enabled,
                onClick = { if (enabled) onNavigate(item) },
                colors = NavigationRailItemDefaults.colors(
                    indicatorColor = Color.Transparent,
                    selectedTextColor = MaterialTheme.colorScheme.primary),
                icon = { AppDestinationIcon(item, isSelected, enabled) },
                label = { Text(stringResource(item.labelRes), textAlign = TextAlign.Center) })
        }
    }
}

/** Both navigation layouts use the same glyph, selected pill and disabled treatment. */
@Composable
private fun AppDestinationIcon(item: AppPrimaryDestination, selected: Boolean, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val foreground = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant
    Box(Modifier.background(if (selected) scheme.secondaryContainer
        else Color.Transparent, AppShapes.indicator)
        .padding(horizontal = AppLayoutTokens.pagePadding), contentAlignment = Alignment.Center) {
        Icon(if (selected) item.icon else item.unselectedIcon, contentDescription = null,
            tint = foreground.copy(alpha = if (enabled) 1f
                else AppControlTokens.disabledContentAlpha),
            modifier = Modifier.size(AppLayoutTokens.secondaryIconSize))
    }
}

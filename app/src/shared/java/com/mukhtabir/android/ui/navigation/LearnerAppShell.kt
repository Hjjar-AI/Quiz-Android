package com.mukhtabir.android.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.mukhtabir.android.core.AppPreferences
import com.mukhtabir.android.core.MoreDestination
import com.mukhtabir.android.core.ShellNavigation
import com.mukhtabir.android.data.remote.UserDto
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.ui.components.AppBackBar
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppPrimaryDestination
import com.mukhtabir.android.ui.components.AppPrimaryNavBar
import com.mukhtabir.android.ui.components.AppPrimaryNavRail
import com.mukhtabir.android.ui.components.AppTopBar
import com.mukhtabir.android.ui.theme.LocalAppBackground
import kotlinx.coroutines.launch

private const val settingsRoute = "more/settings"
private val primaryRoutes = mapOf(
    AppPrimaryDestination.HOME to "home",
    AppPrimaryDestination.LIBRARY to "more/questions",
    AppPrimaryDestination.PRACTICE to "quizzes",
    AppPrimaryDestination.BOOKMARKS to "bookmarks",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LearnerAppShell(
    title: String,
    user: UserDto,
    preferences: AppPreferences,
    drawerDestinations: List<MoreDestination>,
    currentRoute: String?,
    busy: Boolean,
    sessionActive: Boolean,
    onNavigate: (String) -> Unit,
    menuLabel: String = stringResource(R.string.drawer_open),
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val secondaryDestinations = drawerDestinations.filterNot { it.route in primaryRoutes.values }
    val primaryItems = primaryRoutes.keys.filter { item ->
        item == AppPrimaryDestination.HOME || drawerDestinations.any { it.route == primaryRoutes[item] }
    }
    var selected by rememberSaveable(user.id) { mutableStateOf(AppPrimaryDestination.HOME) }
    LaunchedEffect(currentRoute) {
        val route = currentRoute ?: return@LaunchedEffect
        // A detail can be opened from several tabs. Keep the one the learner came from.
        if (route.startsWith("more/questions/")) return@LaunchedEffect
        selected = primaryRoutes.entries.firstOrNull { it.value == route }?.key ?: when {
            ShellNavigation.matches(route, "more/cases") || ShellNavigation.matches(route, "more/knowledge") ->
                AppPrimaryDestination.LIBRARY
            route.startsWith("more/master") || route == "history" -> AppPrimaryDestination.PRACTICE
            else -> AppPrimaryDestination.HOME
        }
    }

    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val showPrimaryNavigation = !sessionActive && !ShellNavigation.isFocused(currentRoute)
    val canOpenDrawer = !busy && showPrimaryNavigation
    var scrolled by remember(currentRoute) { mutableStateOf(false) }
    val scrollObserver = remember(currentRoute) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0) scrolled = false
                else if (consumed.y < 0) scrolled = true
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(canOpenDrawer) { if (!canOpenDrawer) drawer.close() }
    val navigatePrimary: (AppPrimaryDestination) -> Unit = { if (!busy) onNavigate(primaryRoutes.getValue(it)) }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = canOpenDrawer,
        drawerContent = {
            ModalDrawerSheet {
                AppDrawerContent(title, user.id, user.displayName, secondaryDestinations, currentRoute,
                    enabled = canOpenDrawer, preferences = preferences,
                    role = com.mukhtabir.android.util.roleLabel(user.role)) { route ->
                    if (canOpenDrawer) {
                        if (currentRoute != route) onNavigate(route)
                        scope.launch { drawer.close() }
                    }
                }
            }
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val useRail = showPrimaryNavigation && maxWidth >= AppLayoutTokens.navigationRailBreakpoint * scale
            val background = LocalAppBackground.current
            val surface = if (background != null) Modifier.background(background) else Modifier
            Scaffold(
                modifier = surface.imePadding(),
                containerColor = if (background == null) MaterialTheme.colorScheme.background else Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                topBar = {
                    when {
                        ShellNavigation.base(currentRoute) == "more/offline" -> Unit // Downloads owns Back.
                        currentRoute != null && currentRoute !in primaryRoutes.values -> {
                            val titleRes = drawerDestinations.firstOrNull { it.route == currentRoute }?.labelRes
                                ?: ShellNavigation.title(currentRoute)
                            AppBackBar(stringResource(titleRes), enabled = !busy, scrolled = scrolled) { backDispatcher?.onBackPressed() }
                        }
                        !sessionActive -> AppTopBar(
                            when (currentRoute) {
                                "more/questions" -> stringResource(R.string.question_library)
                                "quizzes" -> stringResource(R.string.nav_practice)
                                "bookmarks" -> stringResource(R.string.bookmarks)
                                else -> title
                            }, enabled = canOpenDrawer, menuLabel = menuLabel, scrolled = scrolled,
                            onMenu = { if (canOpenDrawer) scope.launch { drawer.open() } },
                            onSettings = { if (canOpenDrawer) onNavigate(settingsRoute) })
                    }
                },
                bottomBar = {
                    if (showPrimaryNavigation && !useRail) AppPrimaryNavBar(primaryItems, selected, !busy, navigatePrimary)
                },
                snackbarHost = snackbarHost,
            ) { padding ->
                Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                    if (useRail) AppPrimaryNavRail(primaryItems, selected, !busy, scale, navigatePrimary)
                    Column(Modifier.weight(1f).fillMaxHeight().nestedScroll(scrollObserver), content = content)
                }
            }
        }
        BackHandler(drawer.isOpen) { scope.launch { drawer.close() } }
    }
}

package com.mukhtabir.android.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.mukhtabir.android.ui.components.AppMotion
import com.mukhtabir.android.ui.components.rememberMotionEnabled
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mukhtabir.android.R
import com.mukhtabir.android.core.AppContainer
import com.mukhtabir.android.core.NavigationCatalog
import com.mukhtabir.android.core.QuizPreset
import com.mukhtabir.android.core.ShellNavigation
import com.mukhtabir.android.core.has
import com.mukhtabir.android.data.remote.PublicConfigDto
import com.mukhtabir.android.data.remote.TestMode
import com.mukhtabir.android.data.remote.UserDto
import com.mukhtabir.android.ui.components.AppBanner
import com.mukhtabir.android.ui.components.AppConfirmationDialog
import com.mukhtabir.android.ui.components.AppStatusKind
import com.mukhtabir.android.ui.components.AppTextButton
import com.mukhtabir.android.ui.components.RefreshOnResume
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import kotlinx.coroutines.delay

@Composable
internal fun AuthenticatedAppShell(
    container: AppContainer,
    user: UserDto,
    publicConfig: PublicConfigDto,
    onLogout: () -> Unit,
    onLocalSignOut: () -> Unit,
    onChangeServer: (() -> Unit)?,
    onSelectServerFile: ((Int) -> Unit)?,
    onProfileRefresh: () -> Unit, onProfileApplicationAllowed: (Boolean) -> Unit,
    profileRefreshing: Boolean, profileError: Throwable?,
    snackbarHostState: SnackbarHostState,
    pendingLink: com.mukhtabir.android.core.AppLink?, onConsumeLink: () -> Unit,
) {
    val displayPreferences by container.preferences.display.collectAsLifecycleState()

    val navController = rememberNavController()
    val appContext = androidx.compose.ui.platform.LocalContext.current
    val shareLink: (String,Long) -> Unit = {kind,id ->
        val link=com.mukhtabir.android.core.AppLink(kind,id,container.apiBaseUrl).uri().toString()
        appContext.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND)
            .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,link),null))
    }
    val navigationState = remember { AppNavigationState() }
    var questionActionBusy by navigationState.questionActionBusy
    var quizSessionActive by navigationState.quizSessionActive
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route
    val profileSensitiveRoutes = setOf(AppRoutes.MORE_CATEGORIES, AppRoutes.MORE_ADMIN_SETTINGS, AppRoutes.MORE_ADMIN_PERMISSIONS+"?user={targetUser}")
    DisposableEffect(questionActionBusy,quizSessionActive,currentRoute) {
        onProfileApplicationAllowed(!questionActionBusy && !quizSessionActive && !ShellNavigation.preservesDraft(currentRoute) && currentRoute !in profileSensitiveRoutes &&
            currentRoute?.startsWith("more/master_exams/open/")!=true)
        onDispose { }
    }
    RefreshOnResume { onProfileRefresh() }
    LaunchedEffect(currentRoute) {
        if(!questionActionBusy && !quizSessionActive && !ShellNavigation.preservesDraft(currentRoute)) onProfileRefresh()
    }
    val isOnline by container.networkMonitor.isOnline.collectAsLifecycleState()
    val expiryDays by produceState(user.remainingDays(), user) {
        while (true) { value=user.remainingDays(); delay(60_000) }
    }
    val studyNowLabel = stringResource(R.string.study_now_title)
    val startQuestions: (TestMode, List<Long>, String) -> Unit = { mode, ids, label ->
        if (user.has("tests.start") && ids.isNotEmpty()) {
            container.quizPresetHolder.set(QuizPreset(mode, ids, label))
            navController.navigateTopLevel(AppRoutes.QUIZZES)
        }
    }

    if (pendingLink != null && currentRoute in setOf(AppRoutes.HOME, AppRoutes.MORE) && !questionActionBusy && !quizSessionActive) {
        val sameServer = pendingLink.server == container.apiBaseUrl
        AppConfirmationDialog(onDismissRequest=onConsumeLink,
            title={Text(stringResource(R.string.link_title))},
            text={Text(stringResource(if(sameServer) R.string.link_open_confirm else R.string.link_wrong_server, pendingLink.id))},
            confirmButton={if(sameServer) AppTextButton({
                navController.navigate(pendingLink.route) { launchSingleTop=true }; onConsumeLink()
            }) { Text(stringResource(R.string.notice_open_link)) }},
            dismissButton={AppTextButton(onConsumeLink) {Text(stringResource(R.string.cancel))}})
    }
    LearnerAppShell(
        title = stringResource(R.string.app_name),
        user = user,
        preferences = container.preferences,
        drawerDestinations = NavigationCatalog.visibleFor(user),
        currentRoute = currentRoute,
        busy = questionActionBusy,
        sessionActive = quizSessionActive,
        onNavigate = { navController.navigateTopLevel(it) },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) {
        if (pendingLink != null && currentRoute !in setOf(AppRoutes.HOME, AppRoutes.MORE)) {
            AppBanner(stringResource(R.string.link_pending))
        }
        if (!isOnline) AppBanner(stringResource(R.string.offline_banner), kind = AppStatusKind.WARNING)
        if (expiryDays != null && requireNotNull(expiryDays) <= 7) {
            AppBanner(stringResource(R.string.account_expiry_warning,
                com.mukhtabir.android.util.formatNumber(requireNotNull(expiryDays).coerceAtLeast(0))),
                kind = AppStatusKind.WARNING)
        }
        val motionEnabled = rememberMotionEnabled()
        NavHost(
            navController = navController,
            startDestination = AppRoutes.HOME,
            modifier = Modifier.fillMaxWidth().weight(1f),
            enterTransition = { if (motionEnabled) fadeIn(tween(AppMotion.destinationFadeMillis)) else EnterTransition.None },
            exitTransition = { if (motionEnabled) fadeOut(tween(AppMotion.destinationFadeMillis)) else ExitTransition.None },
        ) {
            registerAppDestinations(
                container = container, user = user, publicConfig = publicConfig,
                navController = navController, displayPreferences = displayPreferences,
                navigationState = navigationState, studyNowLabel = studyNowLabel,
                startQuestions = startQuestions, shareLink = shareLink,
                onLogout = onLogout, onLocalSignOut = onLocalSignOut,
                onChangeServer = onChangeServer, onSelectServerFile = onSelectServerFile,
                onProfileRefresh = onProfileRefresh, profileRefreshing = profileRefreshing, profileError = profileError,
            )
        }
    }
}

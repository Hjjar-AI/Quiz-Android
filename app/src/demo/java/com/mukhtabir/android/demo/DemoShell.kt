@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mukhtabir.android.demo

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.mukhtabir.android.ui.components.AppMotion
import com.mukhtabir.android.ui.components.rememberMotionEnabled
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mukhtabir.android.core.AppDestinationCatalog
import com.mukhtabir.android.core.MaterialIcons
import com.mukhtabir.android.core.MoreDestination
import com.mukhtabir.android.core.MoreSection
import com.mukhtabir.android.core.QuizPreset
import com.mukhtabir.android.data.remote.PublicConfigDto
import com.mukhtabir.android.data.remote.TestMode
import com.mukhtabir.android.ui.about.AboutScreen
import com.mukhtabir.android.ui.about.LearnerInformation
import com.mukhtabir.android.ui.auth.ChangePasswordScreen
import com.mukhtabir.android.ui.knowledge.ClinicalCaseDetailRoute
import com.mukhtabir.android.ui.knowledge.ClinicalCasesRoute
import com.mukhtabir.android.ui.knowledge.KnowledgeDetailRoute
import com.mukhtabir.android.ui.knowledge.KnowledgeMapRoute
import com.mukhtabir.android.ui.masterexams.MasterExamsRoute
import com.mukhtabir.android.ui.notices.NoticesRoute
import com.mukhtabir.android.shared.R as SharedR
import com.mukhtabir.android.ui.analytics.ActivityRoute
import com.mukhtabir.android.ui.analytics.AnalyticsRoute
import com.mukhtabir.android.ui.bookmarks.BookmarksRoute
import com.mukhtabir.android.ui.components.*
import com.mukhtabir.android.ui.fragile.FragileRoute
import com.mukhtabir.android.ui.components.LearnerSectionSwitcher
import com.mukhtabir.android.ui.history.HistoryRoute
import com.mukhtabir.android.ui.home.HomeRoute
import com.mukhtabir.android.ui.mistakes.MistakesRoute
import com.mukhtabir.android.ui.navigation.LearnerAppShell
import com.mukhtabir.android.ui.offline.OfflineStudyRoute
import com.mukhtabir.android.ui.planner.PlannerRoute
import com.mukhtabir.android.ui.profile.ProfileScreen
import com.mukhtabir.android.ui.questions.QuestionDetailRoute
import com.mukhtabir.android.ui.questions.QuestionLibraryRoute
import com.mukhtabir.android.ui.quiz.QuizRoute
import com.mukhtabir.android.ui.settings.LearnerSettings
import com.mukhtabir.android.ui.theme.AppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Keep the demo's saved NavHost routes while using the app's identities in the shared shell.
private enum class Destination(val route: String, val shellRoute: String = route) {
    HOME("home"),
    LIBRARY("library", "more/questions"),
    QUIZZES("quizzes"),
    BOOKMARKS("bookmarks"),
    HISTORY("history"),
    MISTAKES("mistakes", "more/review_notebook"),
    FRAGILE("fragile", "more/fragile"),
    ANALYTICS("analytics", "more/analytics"),
    ACTIVITY("activity", "more/activity"),
    PLANNER("planner", "more/planner"),
    OFFLINE("offline", "more/offline"),
    PROFILE("profile", "more/profile"),
    SETTINGS("settings", "more/settings"),
    CONNECTION("connection"),
    KNOWLEDGE("more/knowledge_map"),
    CASES("more/cases"),
    MASTER_EXAMS("more/master_exams"),
    NOTICES("more/notices"),
    HELP("more/help"),
    PRIVACY("more/privacy"),
    ABOUT("more/about"),
    CHANGE_PASSWORD("more/change_password"),
}

private val destinationsByShellRoute = Destination.entries.associateBy { it.shellRoute }
private fun demoDrawerDestinations(capabilities: Set<String>): List<MoreDestination> =
    AppDestinationCatalog.moreDestinations.mapNotNull { item ->
        when {
            item.route == "more/admin/settings" -> null
            item.route in destinationsByShellRoute && (item.capability == null || item.capability in capabilities) -> item
            item.capability != null || item.section in setOf(MoreSection.AUTHORING, MoreSection.MODERATE, MoreSection.ADMIN, MoreSection.EXAMS) ->
                item.copy(implemented = false)
            else -> null
        }
    } + MoreDestination(Destination.CONNECTION.shellRoute, R.string.demo_connection_title, MaterialIcons.SETTINGS,
        section = MoreSection.ACCOUNT)

@Composable
internal fun DemoShell(runtime: DemoRuntime, onReset: suspend () -> Unit, onLanguageChanged: (String) -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val display by runtime.preferences.display.collectAsLifecycleState()
    val pageSize = display.perPage.takeIf { it > 0 } ?: PublicConfigDto.DEFAULT_ITEMS_PER_PAGE
    val user = runtime.fixtures.user
    val drawer = remember(user.capabilities) { demoDrawerDestinations(user.capabilities.toSet()) }
    var routeBusy by remember { mutableStateOf(false) }
    val go: (Destination) -> Unit = { destination ->
        if (entry?.destination?.route?.substringBefore('?') != destination.route &&
            !nav.popBackStack(destination.route, false)) {
            nav.navigate(destination.route) { launchSingleTop = true }
        }
    }
    var sessionActive by remember { mutableStateOf(false) }
    val screen = entry?.destination?.route?.substringBefore('?')
    val shellRoute = when (screen) {
        "question/{id}" -> "more/questions/{questionId}"
        "more/cases/{caseKey}", "more/knowledge/{knowledgeId}", "more/master_exams/open/{examId}" -> screen
        else -> Destination.entries.firstOrNull { it.route == screen }?.shellRoute
    }
    val back: () -> Unit = { nav.popBackStack() }
    val openQuestion: (Long) -> Unit = { nav.navigate("question/$it") { launchSingleTop = true } }
    val openKnowledge: (Long) -> Unit = { nav.navigate("more/knowledge/$it") { launchSingleTop = true } }
    val openCase: (String) -> Unit = { key ->
        nav.navigate("more/cases/${android.net.Uri.encode(key)}") { launchSingleTop = true }
    }
    val openExam: (Long) -> Unit = { id ->
        if (id == SAMPLE_MASTER_EXAM_ID) nav.navigate("more/master_exams/open/$id") { launchSingleTop = true }
    }
    val openPractice: (TestMode, List<Long>, String) -> Unit = { mode, ids, label ->
        runtime.presets.set(QuizPreset(mode, ids, label))
        go(Destination.QUIZZES)
    }
    val download: (List<Long>) -> Unit = { ids ->
        nav.navigate("offline?ids=${ids.joinToString(",")}") { launchSingleTop = true }
    }

    LearnerAppShell(
        title = stringResource(R.string.demo_app_title),
        user = user,
        preferences = runtime.preferences,
        drawerDestinations = drawer,
        currentRoute = shellRoute,
        busy = routeBusy,
        sessionActive = sessionActive,
        onNavigate = { route ->
            if (route == Destination.HOME.shellRoute || drawer.any { it.route == route && it.implemented }) {
                destinationsByShellRoute[route]?.let(go)
            }
        },
        menuLabel = stringResource(R.string.demo_navigation),
    ) {
        val connection by runtime.store.connection.collectAsLifecycleState()
        if (!connection.connected) AppBanner(stringResource(R.string.demo_disconnected), kind = AppStatusKind.WARNING)
        val motionEnabled = rememberMotionEnabled()
        NavHost(nav, startDestination = Destination.HOME.route, modifier = Modifier.fillMaxWidth().weight(1f),
            enterTransition = { if (motionEnabled) fadeIn(tween(AppMotion.destinationFadeMillis)) else EnterTransition.None },
            exitTransition = { if (motionEnabled) fadeOut(tween(AppMotion.destinationFadeMillis)) else ExitTransition.None }) {
            composable(Destination.LIBRARY.route) {
                QuestionLibraryRoute(runtime.questions, display.difficulty, runtime.categories, runtime.images,
                    canReview = false, canCreate = false, canStartSessions = true, pageSize = pageSize,
                    maxQuestions = SAMPLE_LIMIT, bankRevision = 0, userId = user.id, removedQuestionIds = emptySet(),
                    onOpenQuestion = openQuestion, onCreateQuestion = {}, onStartQuestions = openPractice,
                    onDownloadOffline = download, detailStateOwner = "demo",
                    detailContent = { id, _, onPaneLock ->
                        DemoQuestionDetail(runtime, id, openPractice, openKnowledge, openCase, onPaneLock) { routeBusy = it }
                    })
            }
            composable("question/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { detail ->
                DemoQuestionDetail(runtime, requireNotNull(detail.arguments).getLong("id"), openPractice, openKnowledge, openCase) { routeBusy = it }
            }
            composable(Destination.QUIZZES.route) {
                QuizRoute(runtime.questions, runtime.sessions, runtime.bookmarks, runtime.categories, runtime.blueprints,
                    runtime.images, runtime.presets, canUseBlueprint = false, maxQuizQuestions = SAMPLE_LIMIT,
                    userId = user.id, draftStore = runtime.store, preferences = runtime.preferences, onBack = back,
                    onOpenHistory = { go(Destination.HISTORY) }, onSessionActiveChanged = { sessionActive = it })
            }
            composable(Destination.BOOKMARKS.route) {
                BookmarksRoute(runtime.bookmarks, runtime.images, true, SAMPLE_LIMIT, pageSize, user.id,
                    openQuestion, openPractice, back, download, onBrowseLibrary = { go(Destination.LIBRARY) })
            }
            composable(Destination.HOME.route) {
                val label = stringResource(SharedR.string.study_now_title)
                HomeRoute(user, runtime.bookmarks, runtime.questions, runtime.tips, runtime.analytics, runtime.planner,
                    runtime.notices, runtime.images, onOpenLibrary = { go(Destination.LIBRARY) },
                    onOpenQuestion = openQuestion, onOpenPlanner = { go(Destination.PLANNER) },
                    onOpenActivity = { go(Destination.ACTIVITY) },
                    onOpenExam = openExam, canStartTests = true,
                    maxQuizQuestions = SAMPLE_LIMIT, onStartStudyNow = { openPractice(TestMode.STUDY, it, label) },
                    onOpenQuizzes = { go(Destination.QUIZZES) }, onOpenBookmarks = { go(Destination.BOOKMARKS) },
                    sessionService = runtime.sessions,
                    onContinueQuiz = { target -> runtime.presets.resume(target); go(Destination.QUIZZES) },
                    onOpenMistakes = { go(Destination.MISTAKES) }, onOpenFragile = { go(Destination.FRAGILE) },
                    draftStore = runtime.store,
                    onOpenAssignedExam = { id -> if (id == null) go(Destination.MASTER_EXAMS) else openExam(id) },
                    onOpenOfflineStudy = { go(Destination.OFFLINE) },
                    supplementalContent = {
                        AppActionRow {
                            AppStatusChip(stringResource(R.string.demo_mode_badge), AppStatusKind.INFO)
                            AppOutlinedButton({ go(Destination.CONNECTION) }) {
                                Text(stringResource(R.string.demo_connection_title))
                            }
                        }
                    })
            }
            composable(Destination.HISTORY.route) {
                HistoryRoute(user.id, pageSize = pageSize, service = runtime.history, imageRepository = runtime.images,
                    onBack = back, onOpenQuizzes = { go(Destination.QUIZZES) })
            }
            listOf(Destination.MISTAKES, Destination.FRAGILE).forEach { route ->
                composable(route.route) {
                    LearnerSectionSwitcher(SharedR.string.nav_mistakes, SharedR.string.nav_fragile,
                        initiallySecond = route == Destination.FRAGILE) { fragile ->
                        if (fragile) FragileRoute(runtime.questions, runtime.images, true, SAMPLE_LIMIT, pageSize, user.id, openPractice, openQuestion,
                            onBrowseLibrary = { go(Destination.LIBRARY) })
                        else MistakesRoute(runtime.questions, runtime.images, true, SAMPLE_LIMIT, pageSize, user.id, openPractice, openQuestion,
                            onBrowseLibrary = { go(Destination.LIBRARY) })
                    }
                }
            }
            listOf(Destination.ANALYTICS, Destination.ACTIVITY).forEach { route ->
                composable(route.route) {
                    LearnerSectionSwitcher(SharedR.string.analytics_overview, SharedR.string.activity_title,
                        initiallySecond = route == Destination.ACTIVITY) { activity ->
                        if (activity) ActivityRoute(runtime.analytics, user.id, runtime.preferences)
                        else AnalyticsRoute(runtime.analytics, false, false, user.id, back, onPracticeCategory = { categoryId ->
                            runtime.presets.configure(TestMode.STUDY, categoryId)
                            go(Destination.QUIZZES)
                        })
                    }
                }
            }
            composable(Destination.PLANNER.route) {
                PlannerRoute(runtime.planner, runtime.categories, runtime.questions, user.id, runtime.store, back) { routeBusy = it }
            }
            composable("offline?ids={ids}", arguments = listOf(navArgument("ids") { defaultValue = "" })) { offline ->
                OfflineStudyRoute(runtime.offline, runtime.store, user.id, localOnly = false, canSync = true,
                    maxQuestions = SAMPLE_LIMIT, initialIds = offline.arguments?.getString("ids").orEmpty(),
                    onBack = back, onBusy = { routeBusy = it })
            }
            composable(Destination.PROFILE.route) { DemoProfile(runtime) }
            composable(Destination.SETTINGS.route) {
                LearnerSettings(runtime.preferences, onLanguageChanged)
            }
            composable(Destination.KNOWLEDGE.route) {
                KnowledgeMapRoute(runtime.content, true, user.id, openKnowledge) { ids, label ->
                    openPractice(TestMode.STUDY, ids, label)
                }
            }
            composable("more/knowledge/{knowledgeId}", arguments = listOf(navArgument("knowledgeId") { type = NavType.LongType })) { detail ->
                KnowledgeDetailRoute(requireNotNull(detail.arguments).getLong("knowledgeId"), user.id, runtime.content,
                    true, SAMPLE_LIMIT, openQuestion) { ids, label -> openPractice(TestMode.STUDY, ids, label) }
            }
            composable(Destination.CASES.route) { ClinicalCasesRoute(user.id, runtime.content, pageSize, openCase) }
            composable("more/cases/{caseKey}", arguments = listOf(navArgument("caseKey") { type = NavType.StringType })) { detail ->
                ClinicalCaseDetailRoute(requireNotNull(detail.arguments?.getString("caseKey")), user.id, runtime.content,
                    canStart = true, maxQuestions = SAMPLE_LIMIT, canEditStemAny = false, canEditStemOwn = false,
                    onEditStem = {}, onOpenQuestion = openQuestion) { ids, label -> openPractice(TestMode.STUDY, ids, label) }
            }
            composable(Destination.MASTER_EXAMS.route) {
                MasterExamsRoute(user.id, runtime.masterExams, runtime.images, runtime.store, onBack = back,
                    onSessionActiveChanged = { sessionActive = it })
            }
            composable("more/master_exams/open/{examId}", arguments = listOf(navArgument("examId") { type = NavType.LongType })) { detail ->
                MasterExamsRoute(user.id, runtime.masterExams, runtime.images, runtime.store,
                    initialExamId = requireNotNull(detail.arguments).getLong("examId"), onBack = back,
                    onSessionActiveChanged = { sessionActive = it })
            }
            composable(Destination.NOTICES.route) { NoticesRoute(runtime.notices, user.id, openExam) }
            composable(Destination.HELP.route) { LearnerInformation(privacy = false) }
            composable(Destination.PRIVACY.route) { LearnerInformation(privacy = true) }
            composable(Destination.ABOUT.route) {
                AboutScreen(onHelp = { go(Destination.HELP) }, onPrivacy = { go(Destination.PRIVACY) },
                    appName = stringResource(R.string.demo_app_title), showAccountSecurity = false)
            }
            composable(Destination.CHANGE_PASSWORD.route) {
                Column(Modifier.fillMaxSize()) {
                    AppBanner(stringResource(R.string.demo_password_hint), kind = AppStatusKind.INFO)
                    ChangePasswordScreen(runtime.content, onDone = back, onSignOut = back,
                        onBusyChanged = { routeBusy = it })
                }
            }
            composable(Destination.CONNECTION.route) { DemoConnections(runtime.store, onReset) }
        }
    }
}

@Composable
private fun DemoQuestionDetail(
    runtime: DemoRuntime, id: Long, onPractice: (TestMode, List<Long>, String) -> Unit,
    onOpenKnowledge: (Long) -> Unit, onOpenCase: (String) -> Unit,
    onPaneLock: (Boolean) -> Unit = {}, onBusy: (Boolean) -> Unit,
) {
    QuestionDetailRoute(id, runtime.questions, runtime.bookmarks, runtime.store, runtime.images,
        canStartSessions = true, canEditAny = false, canEditOwn = false, canUploadImageOwn = false,
        canReviewQuestion = true, canDuplicate = false, canDeleteOwn = false, canDeleteAny = false,
        bankRevision = 0, userId = runtime.fixtures.user.id, onStart = onPractice, onEdit = {},
        onManageImage = {}, onOpenKnowledge = onOpenKnowledge, onOpenCase = onOpenCase, onDuplicated = {}, onDeleted = {},
        onMutationBusyChanged = onBusy, onPaneLockChanged = onPaneLock)
}

@Composable
private fun DemoProfile(runtime: DemoRuntime) {
    var user by remember { mutableStateOf(runtime.fixtures.user) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    val scope = rememberCoroutineScope()
    val refresh: () -> Unit = {
        if (!refreshing) {
            refreshing = true
            scope.launch {
                try {
                    user = runtime.analytics.learnerProfile()
                    error = null
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (failure: Exception) {
                    error = failure
                } finally {
                    refreshing = false
                }
            }
        }
    }
    RefreshOnResume(refresh)
    ProfileScreen(user, onChangePassword = null, onAbout = null, onSignOut = null,
        onAdminUsers = {}, onAdminSettings = {}, onAdminPermissions = {},
        onRefresh = refresh, refreshing = refreshing, refreshError = error)
}

@Composable
private fun DemoConnections(store: DemoStore, onReset: suspend () -> Unit) {
    val connection by store.connection.collectAsLifecycleState()
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var resetFailed by remember { mutableStateOf(false) }
    if (confirm) AppConfirmationDialog(
        onDismissRequest = { if (!resetting) confirm = false },
        title = { Text(stringResource(R.string.demo_reset_progress)) },
        text = { Text(stringResource(R.string.demo_reset_progress_message)) },
        confirmButton = {
            AppDangerTextButton({
                resetting = true
                resetFailed = false
                scope.launch {
                    try {
                        onReset()
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        resetting = false
                        confirm = false
                        resetFailed = true
                    }
                }
            }, enabled = !resetting) { Text(stringResource(R.string.demo_reset_progress)) }
        },
        dismissButton = {
            AppTextButton({ confirm = false }, enabled = !resetting) { Text(stringResource(SharedR.string.cancel)) }
        },
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(AppLayoutTokens.pageInsets),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section)) {
        AppPageHeading(stringResource(R.string.demo_connection_title))
        AppSwitchRow(stringResource(if (connection.connected) R.string.demo_connected else R.string.demo_disconnected),
            connection.connected, store::setConnected)
        Text(stringResource(R.string.demo_connection_hint))
        listOf(
            DemoFailure.READ to R.string.demo_lose_read,
            DemoFailure.ANSWER to R.string.demo_lose_answer,
            DemoFailure.FINISH to R.string.demo_lose_finish,
            DemoFailure.UPLOAD to R.string.demo_lose_upload,
        ).forEach { (failure, label) ->
            AppSwitchRow(stringResource(label), failure in connection.armed, { store.arm(failure, it) })
        }
        Text(stringResource(R.string.demo_loss_hint))
        if (resetFailed) AppStatus(stringResource(R.string.demo_reset_failed))
        AppDangerOutlinedButton({ confirm = true }) { Text(stringResource(R.string.demo_reset_progress)) }
    }
}

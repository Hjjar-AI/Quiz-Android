package com.mukhtabir.android.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.core.LearnerStorage
import com.mukhtabir.android.core.QuizResumeTarget
import com.mukhtabir.android.data.remote.LearnerAnalytics
import com.mukhtabir.android.data.remote.LearnerBookmarks
import com.mukhtabir.android.data.remote.LearnerImages
import com.mukhtabir.android.data.remote.LearnerNotices
import com.mukhtabir.android.data.remote.LearnerPlanner
import com.mukhtabir.android.data.remote.LearnerQuestions
import com.mukhtabir.android.data.remote.LearnerSessions
import com.mukhtabir.android.data.remote.StreakHistoryDto
import com.mukhtabir.android.data.remote.TestMode
import com.mukhtabir.android.data.remote.LearnerTips
import com.mukhtabir.android.data.remote.UserDto
import com.mukhtabir.android.ui.components.AppActionRow
import com.mukhtabir.android.ui.components.AppActivityHeatmap
import com.mukhtabir.android.ui.components.AppButton
import com.mukhtabir.android.ui.components.AppButtonIcon
import com.mukhtabir.android.ui.components.AppStatusChip
import com.mukhtabir.android.ui.components.AppBottomSheet
import com.mukhtabir.android.ui.components.AppCard
import com.mukhtabir.android.ui.components.AppCardBody
import com.mukhtabir.android.ui.components.AppNavRow
import com.mukhtabir.android.ui.components.AppSectionHeading
import com.mukhtabir.android.ui.components.AppStatus
import com.mukhtabir.android.ui.components.AppStatusKind
import com.mukhtabir.android.ui.components.AppHero
import com.mukhtabir.android.ui.components.AppHeroRow
import com.mukhtabir.android.ui.components.AppIconButton
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppMetricTile
import com.mukhtabir.android.ui.components.AppProgressRing
import com.mukhtabir.android.ui.components.AppRecoveryPanel
import com.mukhtabir.android.ui.components.AppSection
import com.mukhtabir.android.ui.components.AppTextButton
import com.mukhtabir.android.ui.components.AppTileGrid
import com.mukhtabir.android.ui.components.EmptyState
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.components.PullToRefresh
import com.mukhtabir.android.ui.components.QuestionListCard
import com.mukhtabir.android.ui.components.RefreshOnResume
import com.mukhtabir.android.ui.components.activityCalendarCells
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import com.mukhtabir.android.ui.theme.AppTheme
import com.mukhtabir.android.ui.quiz.quizModeLabel
import com.mukhtabir.android.ui.quiz.SavedSession
import com.mukhtabir.android.util.formatNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeRoute(
    user: UserDto,
    bookmarkService: LearnerBookmarks,
    questionService: LearnerQuestions,
    tipsService: LearnerTips,
    analyticsService: LearnerAnalytics,
    plannerService: LearnerPlanner,
    masterExamService: LearnerNotices,
    imageRepository: LearnerImages,
    onOpenLibrary: () -> Unit,
    onOpenQuestion: (Long) -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenExam: (Long) -> Unit,
    canStartTests: Boolean,
    maxQuizQuestions: Int,
    onStartStudyNow: (List<Long>) -> Unit,
    onOpenQuizzes: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenMistakes: () -> Unit,
    onOpenFragile: () -> Unit,
    draftStore: LearnerStorage,
    onOpenAssignedExam: (Long?) -> Unit,
    onOpenOfflineStudy: () -> Unit,
    sessionService: LearnerSessions,
    onContinueQuiz: (QuizResumeTarget) -> Unit,
    supplementalContent: (@Composable () -> Unit)? = null,
) {
    val viewModel: DashboardViewModel = viewModel(
        key = "dashboard-${user.id}",
        factory = DashboardViewModel.Factory(bookmarkService, questionService, tipsService, analyticsService, plannerService, masterExamService),
    )
    val state by viewModel.state.collectAsLifecycleState()
    var masterRecovery by remember(user.id) { mutableStateOf(draftStore.readMaster(user.id)) }
    var finishRecovery by remember(user.id) { mutableStateOf(draftStore.readFinish(user.id)) }
    val scope = rememberCoroutineScope()
    var answerRecovery by remember(user.id) { mutableStateOf(draftStore.read(user.id)) }
    var localSession by remember(user.id, draftStore) {
        mutableStateOf<com.mukhtabir.android.data.remote.ExamSessionDto?>(null)
    }
    var collectionsCount by remember(user.id, draftStore) { mutableStateOf(0) }
    var pendingStudy by remember(user.id, draftStore) { mutableStateOf(false) }
    var pendingOrdinarySync by remember(user.id, draftStore) { mutableStateOf(false) }
    var savedQuizzes by remember(user.id, sessionService) { mutableStateOf(emptyList<SavedSession>()) }
    var quizReadBusy by remember(user.id, sessionService) { mutableStateOf(canStartTests) }
    var quizReadError by remember(user.id, sessionService) { mutableStateOf<Throwable?>(null) }
    var quizReadJob by remember(user.id, sessionService) { mutableStateOf<Job?>(null) }
    var chooseQuiz by rememberSaveable(user.id) { mutableStateOf(false) }
    val refreshQuizzes: () -> Unit = {
        quizReadJob?.cancel()
        if (canStartTests) {
            quizReadBusy = true
            quizReadJob = scope.launch {
                try {
                    savedQuizzes = coroutineScope {
                        TestMode.values().map { mode ->
                            async { SavedSession(mode, sessionService.status(mode)) }
                        }.awaitAll()
                    }.filter { it.progress.sessionId != null }.distinctBy { it.progress.sessionId }
                    quizReadError = null
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    quizReadError = error
                } finally {
                    if (kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]?.isActive == true) quizReadBusy = false
                }
            }
        }
    }
    var pendingPacks by remember(user.id, draftStore) { mutableStateOf(0) }
    var completionReadError by remember(user.id, draftStore) { mutableStateOf<Throwable?>(null) }
    var completionReadJob by remember(user.id, draftStore) { mutableStateOf<Job?>(null) }
    val refreshCompletions: () -> Unit = {
        completionReadJob?.cancel()
        completionReadJob = scope.launch {
            val (session, packs) = withContext(Dispatchers.IO) {
                val session = draftStore.readDownloadedSession(user.id)
                val packs = draftStore.readOffline(user.id, localOnly = false)
                session to packs
            }
            ensureActive()
            session.onSuccess { saved ->
                localSession = saved?.session?.takeIf { it.isActive }
                pendingStudy = saved != null && saved.locallyFinished && saved.session.mode == TestMode.STUDY.path
                pendingOrdinarySync = saved?.answers?.isNotEmpty() == true
            }
            packs.onSuccess { rows ->
                collectionsCount = rows.size
                pendingPacks = rows.count { row -> row.summary?.let { it.finished && !it.synced }
                    ?: (row.frozenTime != null && row.result == null) }
            }
            completionReadError = session.exceptionOrNull() ?: packs.exceptionOrNull()
        }
    }
    val refreshHome: () -> Unit = {
        viewModel.refresh()
        masterRecovery=draftStore.readMaster(user.id)
        finishRecovery=draftStore.readFinish(user.id)
        answerRecovery=draftStore.read(user.id)
        refreshCompletions()
        refreshQuizzes()
    }
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.load(DashboardSection.TIPS)
        viewModel.setExpanded(DashboardSection.OVERVIEW, true)
    }
    androidx.compose.runtime.LaunchedEffect(viewModel, canStartTests) {
        viewModel.initializeToday(canStartTests)
    }
    androidx.compose.runtime.DisposableEffect(user.id, draftStore, sessionService) {
        onDispose {
            completionReadJob?.cancel()
            quizReadJob?.cancel()
        }
    }
    RefreshOnResume(refreshHome)

    val needsReview = answerRecovery.isFailure || answerRecovery.getOrNull() != null ||
        finishRecovery.isFailure || finishRecovery.getOrNull() != null
    val lastExam = masterRecovery.getOrNull()
    val examNeedsReview = masterRecovery.isFailure || lastExam?.draft != null || lastExam?.finishPending == true
    val localQuiz = localSession?.let { session ->
        TestMode.values().firstOrNull { it.path == session.mode }?.let { mode ->
            SavedSession(mode, com.mukhtabir.android.data.remote.SessionProgressDto(
                sessionId = session.sessionId, questionIds = session.questionIds,
                currentIndex = session.currentIndex, isActive = true))
        }
    }
    val readyQuizzes = if (quizReadError == null) savedQuizzes else listOfNotNull(localQuiz)
    val openQuiz: (SavedSession) -> Unit = { saved ->
        saved.progress.sessionId?.let { id ->
            chooseQuiz = false
            onContinueQuiz(QuizResumeTarget(user.id, saved.mode, id))
        }
    }
    if (chooseQuiz && readyQuizzes.isNotEmpty() && canStartTests && !needsReview && !pendingStudy && !pendingOrdinarySync && !examNeedsReview) {
        AppBottomSheet(stringResource(R.string.quiz_choose_saved), onDismiss = { chooseQuiz = false }) {
            readyQuizzes.forEach { saved ->
                AppButton({ openQuiz(saved) }, Modifier.fillMaxWidth(), enabled = !quizReadBusy) {
                    SavedQuizPosition(saved)
                }
            }
        }
    }
    val ordinaryAction = when {
        !canStartTests -> null
        needsReview -> HomePrimaryAction(R.string.flow_resolve, onOpenQuizzes)
        pendingStudy -> HomePrimaryAction(R.string.home_review_saved_study, onOpenQuizzes)
        pendingOrdinarySync -> HomePrimaryAction(R.string.flow_resolve, onOpenQuizzes)
        readyQuizzes.size > 1 -> HomePrimaryAction(R.string.quiz_choose_saved) { chooseQuiz = true }
        readyQuizzes.size == 1 -> HomePrimaryAction(R.string.quiz_continue_session) { openQuiz(readyQuizzes.single()) }
        else -> null
    }
    val offlineAction = HomePrimaryAction(R.string.home_review_offline_uploads, onOpenOfflineStudy)
    val assignedAction = HomePrimaryAction(R.string.home_review_assigned_exam) { onOpenAssignedExam(lastExam?.examId) }
    val primary = when {
        examNeedsReview -> assignedAction
        ordinaryAction != null -> ordinaryAction
        completionReadError != null -> HomePrimaryAction(R.string.retry, refreshCompletions)
        pendingPacks > 0 -> offlineAction
        !canStartTests -> HomePrimaryAction(R.string.question_library, onOpenLibrary)
        else -> HomePrimaryAction(R.string.study_now_start) {
            scope.launch {
                val ids = viewModel.fetchStudyNow(minOf(20, maxQuizQuestions), canStartTests)
                if (!ids.isNullOrEmpty()) onStartStudyNow(ids)
            }
        }
    }
    val todayFresh = DashboardSection.TODAY in state.loaded && DashboardSection.TODAY !in state.loading &&
        DashboardSection.TODAY !in state.errors && DashboardSection.TODAY !in state.stale
    val plan = state.planner?.takeIf { todayFresh }

    PullToRefresh(state.isLoading, refreshHome, enabled = !state.studyLoading) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(
                if (maxWidth >= AppLayoutTokens.homeColumnMinWidth * scale * 2) 2 else 1),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.pageSection),
            contentPadding = AppLayoutTokens.pageInsets,
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.pageSection),
        ) {
            item(key = "greeting", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.tightGap)) {
                        Text(stringResource(R.string.welcome, user.displayName),
                            style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                        state.currentStreak?.let { streak ->
                            AppStatusChip(stringResource(R.string.home_streak, formatNumber(streak)),
                                AppStatusKind.WARNING, modifier = Modifier.heightIn(min = AppLayoutTokens.touchTarget)
                                    .clickable(role = Role.Button, onClick = onOpenActivity),
                                icon = Icons.Outlined.LocalFireDepartment)
                        }
                        Text(stringResource(R.string.home_intro), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AppIconButton(onClick = refreshHome, enabled = !state.isLoading && !state.studyLoading) {
                        androidx.compose.material3.Icon(Icons.Filled.Refresh, stringResource(R.string.refresh))
                    }
                }
            }
            item(key = "learning-hero", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                AppHero {
                    val introduction: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                            val title = when {
                                examNeedsReview -> R.string.master_exams_title
                                ordinaryAction != null -> R.string.nav_practice
                                completionReadError != null || pendingPacks > 0 -> R.string.offline_title
                                !canStartTests -> R.string.question_library
                                else -> R.string.study_now_title
                            }
                            Text(stringResource(title), style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.semantics { heading() })
                            when {
                                examNeedsReview -> Text(stringResource(if (masterRecovery.isFailure)
                                    R.string.master_recovery_storage else R.string.master_reopen_hint))
                                needsReview && ordinaryAction != null -> Text(stringResource(if (finishRecovery.isFailure || answerRecovery.isFailure)
                                    R.string.quiz_finish_storage_error else R.string.quiz_finish_home_hint))
                                ordinaryAction?.label == R.string.quiz_continue_session ->
                                    readyQuizzes.singleOrNull()?.let { SavedQuizPosition(it) }
                                pendingPacks > 0 -> Text(stringResource(R.string.flow_ready_count, formatNumber(pendingPacks)))
                                ordinaryAction == null && completionReadError == null && canStartTests ->
                                    Text(stringResource(R.string.study_now_description))
                            }
                            plan?.takeIf { it.targetQuestionsPerDay > 0 }?.let {
                                val done = (it.dailyProgress[it.today] ?: 0).coerceAtLeast(0)
                                Text(stringResource(R.string.flow_daily_counts, formatNumber(done),
                                    formatNumber(it.targetQuestionsPerDay),
                                    formatNumber((it.targetQuestionsPerDay - done).coerceAtLeast(0))))
                            }
                        }
                    }
                    if (plan != null && plan.targetQuestionsPerDay > 0) {
                        val done = (plan.dailyProgress[plan.today] ?: 0).coerceAtLeast(0)
                        AppHeroRow(decoration = {
                            AppProgressRing(done.toFloat() / plan.targetQuestionsPerDay,
                                formatNumber(done), stringResource(R.string.flow_daily))
                        }, content = introduction)
                    } else introduction()

                    val readError = completionReadError
                    if (readError != null && !examNeedsReview && ordinaryAction == null) {
                        AppRecoveryPanel(message = stringResource(R.string.home_pending_completion_read_error),
                            throwable = readError, onRetry = refreshCompletions)
                    } else if (canStartTests && quizReadError != null && ordinaryAction == null && !examNeedsReview) {
                        AppRecoveryPanel(stringResource(R.string.quiz_saved_read_failed), throwable = quizReadError,
                            onRetry = refreshQuizzes, retryEnabled = !quizReadBusy)
                        AppTextButton(onOpenQuizzes) { Text(stringResource(R.string.nav_practice)) }
                    } else {
                        AppButton(primary.onClick, Modifier.fillMaxWidth(), enabled = !state.studyLoading &&
                            (!canStartTests || !quizReadBusy || examNeedsReview || needsReview || pendingStudy || pendingOrdinarySync)) {
                            if (primary.label == R.string.study_now_start || primary.label == R.string.quiz_continue_session) {
                                AppButtonIcon(Icons.Filled.PlayArrow)
                            }
                            Text(stringResource(primary.label))
                        }
                    }
                    if (state.studyLoading) AppLoadingIndicator()
                    state.studyError?.let { ErrorState(throwable = it, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                    if (state.studyEmpty) AppStatus(stringResource(R.string.study_now_empty), kind = AppStatusKind.INFO)
                }
            }
            item(key = "learning-details", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.content)) {
                    AppActionRow {
                        if (ordinaryAction != null && primary != ordinaryAction) {
                            AppTextButton(ordinaryAction.onClick) { Text(stringResource(ordinaryAction.label)) }
                        }
                        if (pendingPacks > 0 && primary != offlineAction) {
                            AppTextButton(offlineAction.onClick) { Text(stringResource(offlineAction.label)) }
                        } else if (collectionsCount > 0 && primary != offlineAction) {
                            AppTextButton(onOpenOfflineStudy) { Text(stringResource(R.string.offline_open_cached)) }
                        }
                        if (lastExam != null && !examNeedsReview) {
                            AppTextButton({ onOpenAssignedExam(lastExam.examId) }) { Text(stringResource(R.string.master_reopen_home)) }
                        }
                        AppTextButton(onOpenPlanner) { Text(stringResource(R.string.nav_planner)) }
                    }
                    if (completionReadError != null && (examNeedsReview || ordinaryAction != null)) {
                        AppRecoveryPanel(message = stringResource(R.string.home_pending_completion_read_error),
                            throwable = completionReadError, onRetry = refreshCompletions)
                    }
                    if (todayFresh) {
                        val metrics = buildList {
                            if (canStartTests) {
                                add(HomeMetricData(formatNumber(state.srsDueCount), stringResource(R.string.home_due_reviews_label), Icons.Outlined.EventAvailable))
                                add(HomeMetricData(formatNumber(state.todayAttempts.wrongOpen), stringResource(R.string.nav_mistakes), Icons.Outlined.ErrorOutline, onOpenMistakes))
                                add(HomeMetricData(formatNumber(state.todayAttempts.fragileCorrect), stringResource(R.string.nav_fragile), Icons.Outlined.WarningAmber, onOpenFragile))
                            }
                        }
                        if (metrics.isNotEmpty()) {
                            AppSectionHeading(stringResource(R.string.home_today_heading))
                            HomeMetrics(metrics)
                        }
                    }
                    state.errors[DashboardSection.TODAY]?.let {
                        ErrorState(throwable = it, onRetry = { viewModel.load(DashboardSection.TODAY, force = true) })
                    }
                }
            }
            item(key = "overview") {
                AppCard {
                    AppCardBody {
                        AppSectionHeading(stringResource(R.string.home_overview))
                        if (DashboardSection.OVERVIEW in state.loading) AppLoadingIndicator()
                        state.errors[DashboardSection.OVERVIEW]?.let {
                            ErrorState(throwable = it, onRetry = { viewModel.load(DashboardSection.OVERVIEW, force = true) })
                        }
                        if (DashboardSection.OVERVIEW in state.loaded) HomeMetrics(listOf(
                            HomeMetricData(formatNumber(state.attempts.totalSeen), stringResource(R.string.home_questions_seen), Icons.Outlined.Quiz),
                            HomeMetricData(formatNumber(state.bookmarkCount), stringResource(R.string.bookmarks), Icons.Outlined.BookmarkBorder, onOpenBookmarks),
                        ))
                    }
                }
            }
            supplementalContent?.let { content ->
                item(key = "supplemental", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    content()
                }
            }
            item(key = "exams") {
                DashboardCard(DashboardSection.EXAMS, stringResource(R.string.master_exams_title), state, viewModel) {
                    val exams = state.notices.orEmpty()
                    if (DashboardSection.EXAMS in state.loaded && exams.isEmpty()) EmptyState(stringResource(R.string.master_empty))
                    exams.forEach { exam -> AppNavRow(exam.name, { onOpenExam(exam.id) }) }
                }
            }
            item(key = "recent") {
                DashboardCard(DashboardSection.RECENT, stringResource(R.string.home_recent_questions), state, viewModel,
                    subtitle = stringResource(R.string.home_recent_description)) {
                    val bank = state.bank
                    if (bank != null && bank.items.isEmpty() && DashboardSection.RECENT !in state.loading && DashboardSection.RECENT !in state.errors) EmptyState(stringResource(R.string.no_questions_found))
                    bank?.items?.forEach { question ->
                        QuestionListCard(question, imageRepository,
                            onOpen = { onOpenQuestion(question.id) })
                    }
                    AppTextButton(onOpenLibrary) { Text(stringResource(R.string.all_questions)) }
                }
            }
            item(key = "activity") {
                DashboardCard(DashboardSection.ACTIVITY, stringResource(R.string.activity_title), state, viewModel,
                    subtitle = stringResource(R.string.activity_days, formatNumber(90))) {
                    state.activity?.let { activity ->
                        Text(stringResource(R.string.activity_summary, formatNumber(activity.currentStreak), formatNumber(activity.longestStreak),
                            formatNumber(activity.activeDays), formatNumber(activity.totalQuestions)))
                        HomeActivity(activity)
                    }
                    AppTextButton(onOpenActivity) { Text(stringResource(R.string.home_all_activity)) }
                }
            }
            item(key = "tips") {
                state.currentTip?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.errors[DashboardSection.TIPS]?.let {
                    ErrorState(throwable = it, onRetry = { viewModel.load(DashboardSection.TIPS, force = true) })
                }
            }

        }
        }
    }
}

/** Controlled expansion keeps server reads and image composition behind an explicit open. */
@Composable
private fun DashboardCard(
    section: DashboardSection,
    title: String,
    state: DashboardUiState,
    viewModel: DashboardViewModel,
    subtitle: String? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val expanded = section in state.expanded
    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) {
        val summary = when {
            section in state.loading -> stringResource(R.string.loading)
            section in state.errors || section in state.stale -> stringResource(R.string.ui_summary_unavailable)
            section !in state.loaded -> stringResource(R.string.ui_loading_summary)
            section == DashboardSection.TODAY -> stringResource(R.string.smart_review_counts, com.mukhtabir.android.util.formatNumber(state.srsDueCount), com.mukhtabir.android.util.formatNumber(state.todayAttempts.wrongOpen), com.mukhtabir.android.util.formatNumber(state.todayAttempts.fragileCorrect))
            section == DashboardSection.ACTIVITY -> state.activity?.let { stringResource(R.string.activity_summary,
                formatNumber(it.currentStreak), formatNumber(it.longestStreak), formatNumber(it.activeDays), formatNumber(it.totalQuestions)) }
            section == DashboardSection.RECENT -> state.bank?.items?.size?.let { stringResource(R.string.ui_summary_count, formatNumber(it)) }
            section == DashboardSection.EXAMS -> state.notices?.size?.let { stringResource(R.string.ui_summary_count, formatNumber(it)) }
            section == DashboardSection.TIPS -> stringResource(R.string.ui_summary_count, formatNumber(state.tips.size))
            else -> subtitle
        }
        AppSection(title, subtitle = if (expanded) subtitle else summary, expandedOverride = expanded,
            onExpandedChange = { viewModel.setExpanded(section, it) }, composeCollapsedContent = false) {
            if (section in state.loading) AppLoadingIndicator(Modifier.fillMaxWidth())
            state.errors[section]?.let { error ->
                ErrorState(throwable = error, onRetry = if (section in state.loading) null else ({ viewModel.load(section, force = true) }),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (section in state.loaded) content()
        }
    }
}

private data class HomeMetricData(val value: String, val label: String, val icon: ImageVector, val onClick: (() -> Unit)? = null)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeMetrics(metrics: List<HomeMetricData>) {
    AppTileGrid(metrics.size) { index, tileModifier ->
        val metric=metrics[index]
        AppMetricTile(metric.value, metric.label, tileModifier, onClick = metric.onClick,
            accent = if (metric.onClick == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
            valueStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            icon = metric.icon)
    }
}

@Composable
private fun HomeActivity(activity: StreakHistoryDto) {
    AppActivityHeatmap(
        activityCalendarCells(activity.days))
}

private data class HomePrimaryAction(val label: Int, val onClick: () -> Unit)

@Composable
private fun SavedQuizPosition(saved: SavedSession) {
    Column {
        Text(quizModeLabel(saved.mode))
        val total = saved.progress.questionIds.size
        if (total > 0) Text(stringResource(R.string.session_position,
            formatNumber((saved.progress.currentIndex + 1).coerceIn(1, total)), formatNumber(total)))
    }
}

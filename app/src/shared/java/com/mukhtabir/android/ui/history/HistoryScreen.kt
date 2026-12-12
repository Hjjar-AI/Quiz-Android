package com.mukhtabir.android.ui.history

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.mukhtabir.android.ui.components.AppNavRow
import com.mukhtabir.android.ui.components.AppSectionHeading
import com.mukhtabir.android.ui.components.AppTextButton
import com.mukhtabir.android.util.formatCalendarDate
import com.mukhtabir.android.util.formatDecimal
import com.mukhtabir.android.util.formatNumber
import java.time.OffsetDateTime
import java.time.ZoneId
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.data.remote.LearnerHistory
import com.mukhtabir.android.data.remote.LearnerImages
import com.mukhtabir.android.ui.components.ActiveFilter
import com.mukhtabir.android.ui.components.ActiveFilterSummary
import com.mukhtabir.android.ui.components.AppButton
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppMetadataRow
import com.mukhtabir.android.ui.components.AppPageHeading
import com.mukhtabir.android.ui.components.AppPagination
import com.mukhtabir.android.ui.components.AppSearchRow
import com.mukhtabir.android.ui.components.AppTextField
import com.mukhtabir.android.ui.components.EmptyState
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.components.LearningResultsHeadline
import com.mukhtabir.android.ui.components.PullToRefresh
import com.mukhtabir.android.ui.components.RefreshOnResume
import com.mukhtabir.android.ui.components.ResultReviewFilters
import com.mukhtabir.android.ui.components.ReviewFilter
import com.mukhtabir.android.ui.components.FrozenQuestionReview
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import com.mukhtabir.android.ui.theme.AppTheme
import com.mukhtabir.android.util.formatLocalDateTime

@Composable
fun HistoryRoute(
    signedInUserId: Long,
    scope: HistoryScope = HistoryScope.OWN,
    pageSize: Int,
    service: LearnerHistory,
    imageRepository: LearnerImages,
    @Suppress("UNUSED_PARAMETER") onBack: () -> Unit,
    onOpenQuizzes: (() -> Unit)? = null,
) {
    val viewModel: HistoryViewModel = viewModel(
        key = "history-${scope.name.lowercase()}-$signedInUserId",
        factory = HistoryViewModel.Factory(service, scope, signedInUserId, pageSize),
    )
    val state by viewModel.state.collectAsLifecycleState()
    LaunchedEffect(pageSize) { viewModel.applyPageSize(pageSize) }
    RefreshOnResume(viewModel::retry)
    val showAllUsers = scope == HistoryScope.ALL

    val listState = rememberLazyListState()
    val open = state.items.firstOrNull { it.id == state.expandedId }
    if (open != null) {
        val close = { viewModel.closeDetails() }
        BackHandler(onBack = close)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = AppLayoutTokens.pageInsets,
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section)) {
            item {
                AppPageHeading(stringResource(R.string.results), action = {
                    AppTextButton(close) { Text(stringResource(R.string.back)) }
                })
                val detail = state.detail
                LearningResultsHeadline(detail?.correctCount ?: open.correctCount, detail?.totalQuestions ?: open.totalQuestions,
                    detail?.answeredCount ?: open.answeredCount, detail?.accuracy ?: open.accuracy)
                AppMetadataRow(listOfNotNull(
                    formatLocalDateTime(open.completedAt),
                    open.tag?.let { stringResource(R.string.history_tag, it) },
                    stringResource(R.string.history_duration, formatDuration(open.timeSpent)),
                    stringResource(R.string.history_record_id, open.id),
                ), separated = true)
                open.masterMetadata.weightedScore?.let { score ->
                    AppMetadataRow(listOf(stringResource(R.string.report_weighted_score), "${formatDecimal(score)}%"), separated = true)
                }
                if (state.detailLoading) AppLoadingIndicator()
                state.detailError?.let {
                    ErrorState(throwable = it, onRetry = if (state.detailLoading || state.isLoading) null else viewModel::retryDetails)
                }
            }
            state.detail?.let { detail -> item(key = open.id) {
                val rows = detail.results
                var filter by rememberSaveable(open.id) { mutableStateOf(ReviewFilter.ALL) }
                val matching = rows.withIndex().filter { (_, result) -> filter.includes(result.userAnswer != null, result.isCorrect) }
                ResultReviewFilters(filter, { filter = it }, matching.size, rows.size)
                if (matching.isEmpty()) EmptyState(stringResource(R.string.no_items))
                else FrozenQuestionReview(matching, imageRepository)
            } }
        }
        return
    }

    PullToRefresh(state.isLoading,viewModel::retry,enabled=!state.detailLoading) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(AppLayoutTokens.pageInsets),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section),
    ) {

        if (showAllUsers) {
            AppSearchRow(field = { fieldModifier ->
                AppTextField(state.userFilter, viewModel::setUserFilter, modifier = fieldModifier,
                    label = { Text(stringResource(R.string.filter_user_id)) }, isError = state.invalidUserFilter,
                    supportingText = { if (state.invalidUserFilter) Text(stringResource(R.string.invalid_user_id)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = com.mukhtabir.android.util.ltrInputStyle())
            }, action = {
                AppButton(viewModel::applyUserFilter, enabled = !state.isLoading) { Text(stringResource(R.string.search)) }
            })
            ActiveFilterSummary(
                if (state.appliedUserFilter.isBlank()) emptyList() else listOf(ActiveFilter(
                    "user", stringResource(R.string.history_filter_user, state.appliedUserFilter), viewModel::clearUserFilter)),
                onClear = viewModel::clearUserFilter, enabled = !state.isLoading)

        }

        if (state.isLoading) AppLoadingIndicator()
        state.error?.let {
            ErrorState(throwable = it,
                onRetry = if (state.isLoading) null else viewModel::retry,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        when {
            state.items.isEmpty() && !state.isLoading && state.error == null -> {
                EmptyState(title = stringResource(R.string.history_empty), icon = Icons.Outlined.History,
                    actionLabel = if (onOpenQuizzes != null) stringResource(R.string.nav_practice) else null,
                    onAction = onOpenQuizzes, prominent = true)
            }
            state.items.isNotEmpty() -> LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap),
            ) {
                var previousDay: String? = null
                state.items.forEach { session ->
                    val day = runCatching {
                        OffsetDateTime.parse(session.completedAt).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate().toString()
                    }.getOrNull().orEmpty()
                    if (day != previousDay) {
                        previousDay = day
                        item(key = "day-${session.id}") {
                            AppSectionHeading(if (day.isEmpty()) stringResource(R.string.unknown) else formatCalendarDate(day))
                        }
                    }
                    item(key = session.id) {
                        val mode = when (session.mode.lowercase()) {
                            "study" -> stringResource(R.string.study)
                            "exam" -> stringResource(R.string.exam)
                            "recall" -> stringResource(R.string.recall)
                            "master", "master_exam" -> stringResource(R.string.master_exams_title)
                            else -> session.mode
                        }
                        val meta = buildList {
                            add(mode)
                            add(stringResource(R.string.history_answered,
                                formatNumber(session.answeredCount), formatNumber(session.totalQuestions)))
                            add(formatLocalDateTime(session.completedAt))
                            if (showAllUsers) {
                                val name = session.fullName?.takeIf(String::isNotBlank)
                                    ?: session.username?.takeIf(String::isNotBlank) ?: stringResource(R.string.unknown)
                                add(stringResource(R.string.history_user, name, session.user?.let { formatNumber(it) } ?: stringResource(R.string.unknown)))
                            }
                        }
                        AppNavRow("${formatDecimal(session.accuracy)}%", { viewModel.toggleDetails(session.id) },
                            supportingText = meta.joinToString(" · ") { com.mukhtabir.android.util.bidi(it) },
                            enabled = !state.isLoading)
                    }
                }
                if (state.totalPages > 1) {
                    item {
                        AppPagination(state.page, state.totalPages, onPrevious = viewModel::previousPage, onNext = viewModel::nextPage, previousEnabled = state.page > 1 && !state.isLoading, nextEnabled = state.page < state.totalPages && !state.isLoading, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
    }
}

private fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val remaining = safe % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, remaining)
    else "%02d:%02d".format(minutes, remaining)
}

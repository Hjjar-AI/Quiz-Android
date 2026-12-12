@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mukhtabir.android.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.data.remote.LearnerAnalytics
import com.mukhtabir.android.ui.components.AppActionRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import com.mukhtabir.android.ui.components.AppIconButton
import com.mukhtabir.android.ui.components.PullToRefresh
import com.mukhtabir.android.ui.components.AppMetadataRow
import com.mukhtabir.android.ui.components.AppSectionHeading
import com.mukhtabir.android.ui.components.AppPageHeading
import com.mukhtabir.android.ui.components.AppTextButton
import com.mukhtabir.android.ui.components.AppFilterChip
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppMetricRow
import com.mukhtabir.android.ui.components.AppMetricTile
import com.mukhtabir.android.ui.components.AppProgressBar
import com.mukhtabir.android.ui.components.AppProgressMetric
import com.mukhtabir.android.ui.components.AppSection
import com.mukhtabir.android.ui.components.AppTileGrid
import com.mukhtabir.android.ui.components.EmptyState
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import com.mukhtabir.android.ui.theme.AppTheme
import com.mukhtabir.android.util.bidi
import com.mukhtabir.android.util.formatDecimal
import com.mukhtabir.android.util.formatNumber

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsRoute(
    service: LearnerAnalytics,
    canViewAll: Boolean,
    canViewActiveUsers: Boolean,
    userId: Long,
    @Suppress("UNUSED_PARAMETER") onBack: () -> Unit,
    onPracticeCategory: ((Long) -> Unit)? = null,
) {
    val viewModel: AnalyticsViewModel = viewModel(key = "analytics-$userId-$canViewAll-$canViewActiveUsers", factory = AnalyticsViewModel.Factory(service, canViewAll, canViewActiveUsers, userId))
    val state by viewModel.state.collectAsLifecycleState()

    PullToRefresh(state.isLoading, viewModel::load) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(AppLayoutTokens.pageInsets),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section),
    ) {
        item {
            AppIconButton(viewModel::load, enabled = !state.isLoading) {
                Icon(Icons.Filled.Refresh, stringResource(R.string.refresh))
            }
        }
        if (state.isLoading) item { AppLoadingIndicator() }
        item {
            AppActionRow() {
                listOf(7, 30, 90).forEach { days ->
                    AppFilterChip(selected = state.days == days, onClick = { viewModel.selectDays(days) },
                        label = { Text(stringResource(R.string.activity_days, formatNumber(days))) })
                }
            }
            state.summaryDays?.let { days -> Text(stringResource(R.string.analytics_showing_period, formatNumber(days))) }
        }
        state.errors.forEach { (key, error) -> item(key = "analytics-error-$key") {
            Text(when (key) {
                "summary" -> stringResource(R.string.analytics)
                "mastery" -> stringResource(R.string.category_mastery)
                "streak" -> stringResource(R.string.study_streak)
                "active_users" -> stringResource(R.string.active_users)
                else -> analyticsReportTitle(key)
            }, style = MaterialTheme.typography.titleSmall)
            ErrorState(throwable = error, onRetry = if (key in state.loading) null else ({ viewModel.retry(key) }))
        } }

        val summary = state.summary
        val mastery = state.mastery?.categories.orEmpty()
        val byCategory = buildMap<Long, CategoryInsight> {
            mastery.forEach { category ->
                put(category.categoryId, CategoryInsight(category.categoryId, category.categoryName,
                    category.accuracy.takeIf(Double::isFinite), category.masteryScore.takeIf(Double::isFinite)))
            }
            summary?.weakCategories.orEmpty().forEach { row ->
                val id = row["category_id"]?.toString()?.toLongOrNull() ?: return@forEach
                if (id > 0) {
                    val name = row["category_name"]?.toString()?.trim('"') ?: get(id)?.name.orEmpty()
                    val accuracy = row["accuracy"]?.toString()?.toDoubleOrNull()?.takeIf(Double::isFinite)
                    put(id, CategoryInsight(id, name, accuracy ?: get(id)?.accuracy, get(id)?.masteryScore))
                }
            }
        }
        val categoryRows = byCategory.values.sortedWith(compareBy({ it.accuracy ?: Double.POSITIVE_INFINITY }, { it.name }))
        val candidateIds = summary?.weakCategories.orEmpty().mapNotNull { it["category_id"]?.toString()?.toLongOrNull() }.toSet()
        val weakest = categoryRows.firstOrNull { it.id in candidateIds && it.accuracy != null } ?:
            categoryRows.firstOrNull { row -> row.accuracy != null && mastery.any { it.categoryId == row.id && it.attempts >= 3 } }

        if (summary != null && summary.userPerformance.isNotEmpty()) item {
            AnalyticsCard(stringResource(R.string.performance_trend), expanded = true) {
                AnalyticsChart(summary.userPerformance.map { point ->
                    val detail = if (point.accuracy.isFinite()) stringResource(R.string.analytics_daily_performance,
                        point.accuracy, formatNumber(point.questionsAnswered)) else stringResource(R.string.unknown)
                    AnalyticsChartPoint(point.date, point.accuracy, detail)
                }, AnalyticsChartKind.LINE, percentage = true, primary = true)
            }
        }
        weakest?.let { row -> item {
            AnalyticsCard(stringResource(R.string.analytics_weakest_category), expanded = true) {
                CategoryInsightRow(row, onPracticeCategory, !state.isLoading)
            }
        } }
        if (categoryRows.isNotEmpty()) item {
            AnalyticsCard(stringResource(R.string.category_mastery)) {
                categoryRows.forEach { CategoryInsightRow(it, onPracticeCategory, !state.isLoading) }
            }
        }
        if (summary != null) item {
            val confidence = summary.confidenceStats
            AnalyticsCard(stringResource(R.string.confidence)) {
                AppMetricRow(stringResource(R.string.total_attempted), formatNumber(confidence.totalAttempted))
                AppProgressMetric(stringResource(R.string.confident_correct), confidence.correctConfident, confidence.totalAttempted)
                AppProgressMetric(stringResource(R.string.fragile_answers), confidence.correctFragile, confidence.totalAttempted)
                AppProgressMetric(stringResource(R.string.open_mistakes), confidence.wrongOpen, confidence.totalAttempted)
                AppMetricRow(stringResource(R.string.fragile_ratio), bidi("${formatDecimal(confidence.fragileRatio)}%"))
            }
        }

        val activeUsers = if (canViewActiveUsers) state.activeUsers else if (canViewAll) summary?.activeUsers else null
        activeUsers?.let { points -> item {
            AnalyticsCard(stringResource(R.string.active_users)) {
                val period = if (canViewActiveUsers) state.activeUsersDays else state.summaryDays
                period?.let { Text(stringResource(R.string.analytics_showing_period, formatNumber(it))) }
                if (points.isEmpty() && !state.isLoading && state.errors.isEmpty()) EmptyState(stringResource(R.string.no_items))
                else {
                    AnalyticsChart(points.map { point ->
                        AnalyticsChartPoint(point.date, point.activeUsers.toDouble(),
                            stringResource(R.string.active_users_metric, formatNumber(point.activeUsers),
                                formatNumber(point.newUsers), formatNumber(point.totalSessions)))
                    }, AnalyticsChartKind.LINE)
                }
            }
        } }

        state.streak?.let { streak ->
            item {
                AnalyticsCard(stringResource(R.string.study_streak)) {
                    val labels=listOf(stringResource(R.string.current_streak),stringResource(R.string.longest_streak),
                        stringResource(R.string.active_days))
                    val values=listOf(streak.currentStreak,streak.longestStreak,streak.activeDays)
                    AppTileGrid(values.size) { index,tileModifier ->
                        AppMetricTile(formatNumber(values[index]),labels[index],tileModifier)
                    }
                    AnalyticsChart(streak.days.map { day ->
                        AnalyticsChartPoint(day.date, day.questions.toDouble(),
                            stringResource(R.string.analytics_daily_activity, formatNumber(day.questions), formatNumber(day.sessions)))
                    }, AnalyticsChartKind.BAR)
                    AppMetricRow(stringResource(R.string.sessions), formatNumber(streak.totalSessions))
                    AppMetricRow(stringResource(R.string.questions), formatNumber(streak.totalQuestions))
                    AppMetricRow(stringResource(R.string.unique_questions), formatNumber(streak.uniqueQuestions))
                    AppMetricRow(stringResource(R.string.unique_concepts), formatNumber(streak.uniqueConcepts))
                    AppMetricRow(stringResource(R.string.due_reviews_completed), formatNumber(streak.dueReviews))
                    AppMetricRow(stringResource(R.string.mastery_change), formatDecimal(streak.masteryGain))
                }
            }
        }

        if (canViewAll && summary != null && summary.categoryCoverage.isNotEmpty()) {
            item {
                AnalyticsCard(stringResource(R.string.category_coverage)) {
                    summary.categoryCoverage.forEach { category ->
                        AppProgressMetric(category.categoryName, category.verified, category.total)
                    }
                }
            }
        }
        if (canViewAll && summary != null && summary.tagCoverage.isNotEmpty()) {
            item {
                AnalyticsCard(stringResource(R.string.tag_coverage)) {
                    summary.tagCoverage.forEach { tag ->
                        AppProgressMetric(tag.tagName, tag.verifiedCount, tag.count)
                    }
                }
            }
        }
        if (canViewAll && summary != null && summary.difficultyStats.isNotEmpty()) {
            item {
                AnalyticsCard(stringResource(R.string.difficulty_breakdown)) {
                    summary.difficultyStats.forEach { difficulty ->
                        AppMetricRow(
                            analyticsDifficultyLabel(difficulty.difficulty),
                            stringResource(
                                R.string.difficulty_metric, com.mukhtabir.android.util.formatNumber(difficulty.count),
                                difficulty.averageCorrectRate * 100,
                            ),
                        )
                    }
                }
            }
        }
        if (!state.isLoading && state.errors.isEmpty() && state.summary == null) {
            item { EmptyState(stringResource(R.string.no_items)) }
        }
        if (state.adminReports.isNotEmpty()) {
            item { AppPageHeading(stringResource(R.string.administrative_reports)) }
            state.adminReports.forEach { (name, rows) ->
                item(key = "analytics-report-$name") {
                    AnalyticsCard(analyticsReportTitle(name)) {
                        AnalyticsReport(name, rows, state.duration)
                    }
                }
            }
        }
    }
    }
}

private data class CategoryInsight(val id: Long, val name: String, val accuracy: Double?, val masteryScore: Double?)

@Composable
private fun CategoryInsightRow(row: CategoryInsight, onPractice: ((Long) -> Unit)?, enabled: Boolean) {
    val name = row.name.ifBlank { formatNumber(row.id) }
    AppSectionHeading(name)
    val mastery = row.masteryScore
    if (mastery != null) AppProgressBar((mastery / 100).toFloat(), Modifier.fillMaxWidth(),
        label = stringResource(R.string.analytics_mastery_percent, formatDecimal(mastery)))
    AppMetadataRow(listOfNotNull(
        row.accuracy?.let { stringResource(R.string.analytics_accuracy_percent, formatDecimal(it)) },
        mastery?.let { stringResource(R.string.analytics_mastery_percent, formatDecimal(it)) },
    ), separated = true)
    if (onPractice != null && row.id > 0) AppTextButton({ onPractice(row.id) }, enabled = enabled) {
        Text(stringResource(R.string.analytics_practice_category, name))
    }
}

@Composable
private fun AnalyticsCard(title: String, expanded: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    AppSection(title, initiallyExpanded = expanded, composeCollapsedContent = false, content = content)
}

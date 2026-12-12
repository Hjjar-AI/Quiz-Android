package com.mukhtabir.android.ui.quiz

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.data.remote.LearnerImages
import com.mukhtabir.android.data.remote.SessionResultItemDto
import com.mukhtabir.android.data.remote.SessionResultsDto
import com.mukhtabir.android.data.remote.TestMode
import com.mukhtabir.android.ui.components.*
import kotlinx.coroutines.launch

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun QuizResultsContent(
    results: SessionResultsDto,
    reviewLoading: Boolean,
    reviewFailed: Boolean,
    reviewError: String?,
    onRefreshReview: () -> Unit,
    imageRepository: LearnerImages,
    maximum: Int,
    canPractice: Boolean,
    categories: Set<Long>,
    onPractice: (TestMode, List<Long>, String) -> Unit,
    onCategory: (Long) -> Unit,
) {
    var practiceIds by remember { mutableStateOf<List<Long>?>(null) }
    practiceIds?.let { ids -> PracticeLauncher(stringResource(R.string.results), ids,
        maximum, enabled = canPractice, onDismiss = { practiceIds = null },
        onStart = { mode, selected, label -> practiceIds = null; onPractice(mode, selected, label) }) }
    var reviewFilter by rememberSaveable(results.sourceSessionId, results.historyId) { mutableStateOf(ReviewFilter.ALL) }
    val reviewHeading = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    AppPageHeading(stringResource(R.string.results))
    ResultsOverview(results)
    if (results.reviewWithheld) {
        AppStatus(stringResource(R.string.quiz_review_withheld), kind = AppStatusKind.INFO)
        if (reviewLoading) AppLoadingRow(stringResource(R.string.quiz_review_loading))
        if (reviewFailed) AppStatus(reviewError ?: stringResource(R.string.quiz_review_read_failed))
        AppOutlinedButton(onClick = onRefreshReview, enabled = !reviewLoading,
            modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.quiz_refresh_review)) }
    } else {
        val incorrectRows = remember(results) { results.results.filter { it.userAnswer != null && !it.isCorrect } }
        val incorrect = remember(incorrectRows) { incorrectRows.map { it.questionId }.filter { it > 0 }.distinct() }
        val unanswered = remember(results) { results.results.filter { it.userAnswer == null }.map { it.questionId }.filter { it > 0 }.distinct() }
        val categoryRows = remember(results) {
            results.results.groupBy { item ->
                item.categoryId to if (item.categoryId == null) item.categoryName else null
            }
        }
        val weakest = categoryRows.values.filter { rows ->
            rows.first().categoryId != null || !rows.first().categoryName.isNullOrBlank()
        }.minWithOrNull(
            compareBy<List<SessionResultItemDto>> { rows -> rows.count { it.isCorrect }.toDouble() / rows.size }
                .thenByDescending { it.size },
        )
        weakest?.let {
            AppSectionHeading(stringResource(R.string.analytics_weakest_category))
            CategoryResultRow(it, canPractice, categories, onCategory)
        }
        AppSection(stringResource(R.string.quiz_result_breakdowns), composeCollapsedContent = false) {
            categoryRows.values.filter { it !== weakest }.forEach { CategoryResultRow(it, canPractice, categories, onCategory) }
            ResultDifficultyBreakdown(results.results)
        }
        QuizSelectionRow {
            if (incorrectRows.isNotEmpty()) {
                AppButton({
                    reviewFilter = ReviewFilter.INCORRECT
                    scope.launch { reviewHeading.bringIntoView() }
                }) { Text(stringResource(R.string.review_missed_questions)) }
            }
            if (incorrect.isNotEmpty()) AppOutlinedButton({ practiceIds = incorrect }, enabled = canPractice) { Text(stringResource(R.string.flow_incorrect)) }
            if (unanswered.isNotEmpty()) AppOutlinedButton({ practiceIds = unanswered }, enabled = canPractice) { Text(stringResource(R.string.flow_unanswered)) }
        }
        AppSectionHeading(stringResource(R.string.review_details), modifier = Modifier.bringIntoViewRequester(reviewHeading))
        val reviews = remember(results, reviewFilter) { results.results.withIndex().filter { (_, result) ->
            reviewFilter.includes(result.userAnswer != null, result.isCorrect)
        } }
        ResultReviewFilters(reviewFilter, { reviewFilter = it }, reviews.size, results.results.size)
        if (reviews.isEmpty()) EmptyState(stringResource(R.string.no_items))
        else key(results.sourceSessionId, results.historyId) { FrozenQuestionReview(reviews, imageRepository) }
    }

}

@Composable
private fun CategoryResultRow(
    rows: List<SessionResultItemDto>,
    canPractice: Boolean,
    categories: Set<Long>,
    onCategory: (Long) -> Unit,
) {
    val first = rows.first()
    val category = first.categoryId
    val name = first.categoryName?.takeIf(String::isNotBlank)
        ?: category?.let { com.mukhtabir.android.util.formatNumber(it) }
        ?: stringResource(R.string.unknown)
    AppProgressMetric(name, rows.count { it.isCorrect }, rows.size)
    if (canPractice && category != null && category in categories) {
        AppTextButton({ onCategory(category) }) { Text(stringResource(R.string.results_practice_category, name)) }
    }
}

@Composable
private fun ResultDifficultyBreakdown(results: List<SessionResultItemDto>) {
    val difficulties = remember(results) { results.groupBy { it.difficulty } }
    if (difficulties.isNotEmpty()) {
        AppSectionHeading(stringResource(R.string.breakdown_difficulty))
        difficulties.forEach { (name, items) ->
            AppProgressMetric(difficultyLabel(name), items.count { it.isCorrect }, items.size)
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun QuizResultActions(onNewSession: () -> Unit, onDone: () -> Unit) {
    AppActionPanel(AppActionPanelStyle.ELEVATED) {
        AppActionRow {
            AppButton(onClick = onNewSession) { Text(stringResource(R.string.new_session)) }
            AppTextButton(onClick = onDone) { Text(stringResource(R.string.done)) }
        }
    }
}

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
        AppSection(stringResource(R.string.flow_category)) {
            remember(results) { results.results.filter { it.categoryId != null }.distinctBy { it.categoryId } }.forEach { row ->
                AppOutlinedButton({ row.categoryId?.let(onCategory) }, enabled = canPractice && row.categoryId?.let { it in categories } == true) {
                    Text(row.categoryName ?: com.mukhtabir.android.util.formatNumber(requireNotNull(row.categoryId)))
                }
            }
        }
        AppSectionHeading(stringResource(R.string.review_details), modifier = Modifier.bringIntoViewRequester(reviewHeading))
        val reviews = remember(results, reviewFilter) { results.results.withIndex().filter { (_, result) ->
            reviewFilter.includes(result.userAnswer != null, result.isCorrect)
        } }
        ResultReviewFilters(reviewFilter, { reviewFilter = it }, reviews.size, results.results.size)
        if (reviews.isEmpty()) EmptyState(stringResource(R.string.no_items))
        else key(results.sourceSessionId, results.historyId) { FrozenQuestionReview(reviews, imageRepository) }
        AppSection(stringResource(R.string.quiz_result_breakdowns), composeCollapsedContent = false) {
            ResultBreakdowns(results.results)
        }
    }

}

@Composable
private fun ResultBreakdowns(results: List<SessionResultItemDto>) {
    val categories = remember(results) { results.groupBy { it.categoryName ?: "—" }
        .map { (name, items) -> Triple(name, items.count { it.isCorrect }, items.size) } }
    val difficulties = remember(results) { results.groupBy { it.difficulty }
        .map { (name, items) -> Triple(name, items.count { it.isCorrect }, items.size) } }
    if (categories.isNotEmpty()) {
        AppSectionHeading(stringResource(R.string.breakdown_category))
        categories.forEach { (name, correct, total) ->
            AppProgressMetric(name, correct, total)
        }
    }
    if (difficulties.isNotEmpty()) {
        AppSectionHeading(stringResource(R.string.breakdown_difficulty))
        difficulties.forEach { (name, correct, total) ->
            AppProgressMetric(difficultyLabel(name), correct, total)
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

package com.mukhtabir.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import com.mukhtabir.android.data.remote.ClinicalCaseContextDto
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.util.formatNumber

/** Compose only the content already authorized by the caller's current reading and reveal state. */
@Composable
fun LearningQuestionReader(
    case: ClinicalCaseContextDto?,
    stem: String,
    language: @Composable () -> Unit,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    media: @Composable () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
        language()
        ClinicalCaseContext(case)
        QuestionTextCard(stem, textStyle = textStyle)
        media()
    }
}

@Composable
fun LearningQuestionChoices(choices: List<String>, choice: @Composable (number: Int, label: String) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
        choices.forEachIndexed { index, label -> choice(index + 1, label) }
    }
}

@Composable
fun LearningQuestionMapSheet(
    current: Int, total: Int, answered: Set<Int>, flagged: Set<Int>, enabled: Boolean,
    onDismiss: () -> Unit, onChoose: (Int) -> Unit, showFlags: Boolean = true,
) {
    AppBottomSheet(stringResource(R.string.session_question_navigation), onDismiss, AppSheetSize.FULL) {
        LearningQuestionMapContent(current, total, answered, flagged, enabled, showFlags, onChoose)
    }
}

@Composable
fun LearningQuestionMapContent(
    current: Int, total: Int, answered: Set<Int>, flagged: Set<Int>, enabled: Boolean,
    showFlags: Boolean = true, onChoose: (Int) -> Unit,
) {
    val completed = formatNumber(answered.size)
    val remaining = formatNumber((total - answered.size).coerceAtLeast(0))
    Text(if (showFlags) stringResource(R.string.flow_final_counts, completed, remaining, formatNumber(flagged.size))
        else stringResource(R.string.results_answer_counts, completed, remaining))
    Text(stringResource(if (showFlags) R.string.flow_map_hint else R.string.master_navigation_hint),
        style = MaterialTheme.typography.bodySmall)
    LearningQuestionChips(current, total, answered, flagged, enabled, onChoose)
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LearningFinishSheet(
    title: String, onDismiss: () -> Unit, confirmLabel: String, canFinish: Boolean, onFinish: () -> Unit,
    extraAction: @Composable () -> Unit = {}, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    AppBottomSheet(title, onDismiss, actions = {
        AppActionRow {
            AppButton(onFinish, enabled = canFinish) { Text(confirmLabel) }
            extraAction()
            AppTextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    }, content = content)
}

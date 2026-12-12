package com.mukhtabir.android.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.data.remote.LearnerImages
import com.mukhtabir.android.data.remote.QuestionDto
import com.mukhtabir.android.data.remote.localizedForDisplay

/** Shared list reading order; account-aware bookmark/rating/moderation actions stay with callers. */
@Composable
fun QuestionListCard(question: QuestionDto, imageRepository: LearnerImages, onOpen: () -> Unit,
    selected: Boolean = false, onSelect: (() -> Unit)? = null, selectionEnabled: Boolean = true,
    actions: @Composable ColumnScope.() -> Unit = {}) {
    val display = question.localizedForDisplay()
    AppCard(onClick = onOpen, modifier = Modifier.fillMaxWidth(), quietBorder = true) {
        AppCardBody {
            onSelect?.let { select ->
                AppCheckboxRow(stringResource(R.string.select_question_number,
                    com.mukhtabir.android.util.formatNumber(question.id)), selected,
                    onCheckedChange = { select() }, enabled = selectionEnabled)
            }
            ClinicalCaseContext(display.case)
            Row(horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                MarkdownText(display.question, Modifier.weight(1f), interactive = false, maxLines = 3)
                Icon(Icons.Filled.ChevronRight, null, Modifier.directionalIcon(),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            QuestionImage(question.imageUrl, imageRepository, maxHeight = QuestionListCardGeometry.listImageMaxHeight)
            AppMetadataRow(listOfNotNull(question.categoryName, question.difficulty.takeIf(String::isNotBlank)?.let { difficultyLabel(it) },
                if (question.verified) null else stringResource(R.string.unverified)), separated = true)
            QuestionContext(question)
            actions()
        }
    }
}

private object QuestionListCardGeometry {
    val listImageMaxHeight = 120.dp
}

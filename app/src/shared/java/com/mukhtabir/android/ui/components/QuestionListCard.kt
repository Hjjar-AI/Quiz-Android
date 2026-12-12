package com.mukhtabir.android.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.data.remote.LearnerImages
import com.mukhtabir.android.data.remote.CategoryDto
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
            QuestionListMetadata(question)
            QuestionContext(question)
            actions()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestionListMetadata(question: QuestionDto, category: CategoryDto? = null, showVerified: Boolean = false) {
    AppActionRow {
        (category?.name ?: question.categoryName)?.takeIf(String::isNotBlank)?.let { name ->
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                CategoryIconTile(category?.icon, category?.color ?: question.categoryColor)
                Text(name, style = MaterialTheme.typography.labelSmall)
            }
        }
        question.difficulty.takeIf(String::isNotBlank)?.let {
            AppStatusChip(difficultyLabel(it), icon = Icons.Outlined.Speed)
        }
        if (!question.verified) AppStatusChip(stringResource(R.string.unverified), AppStatusKind.WARNING)
        else if (showVerified) AppStatusChip(stringResource(R.string.verified), AppStatusKind.SUCCESS)
    }
}

private object QuestionListCardGeometry {
    val listImageMaxHeight = 120.dp
}

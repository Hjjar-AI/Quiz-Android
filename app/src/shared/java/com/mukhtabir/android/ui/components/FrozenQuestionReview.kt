package com.mukhtabir.android.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.mukhtabir.android.data.remote.LearnerImages
import com.mukhtabir.android.data.remote.SessionResultItemDto
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.util.formatNumber

/** Uses only result rows already authorized for display by the caller. */
@Composable
fun FrozenQuestionReview(reviews: List<IndexedValue<SessionResultItemDto>>, images: LearnerImages) {
    if (reviews.isEmpty()) return
    var selectedIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var readerOpen by rememberSaveable { mutableStateOf(false) }
    val selectedReview = reviews.firstOrNull { it.index == selectedIndex }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val split = maxWidth >= AppLayoutTokens.detailPaneBreakpoint * scale
        val listHeight = minOf(AppLayoutTokens.reviewListMaxHeight * scale, maxHeight)
        val active = selectedReview ?: reviews.first()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
            LazyColumn(Modifier.weight(if (split) AppLayoutTokens.detailListFraction else 1f)
                .heightIn(max = listHeight)) {
                items(reviews, key = { it.index }) { (index, result) ->
                    val isSelected = split && active.index == index
                    AppListRow(Modifier
                        .clickable(role = Role.Button) { selectedIndex = index; readerOpen = true }
                        .semantics { if (split) selected = isSelected }) {
                        Column(Modifier.weight(1f)) {
                            Text(resultReviewTitle(index + 1, result.userAnswer != null, result.isCorrect),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            Text(stringResource(R.string.your_answer, result.userAnswer?.let(::formatNumber)
                                ?: stringResource(R.string.unanswered)), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    AppDivider()
                }
            }
            if (split) {
                val readerScroll = rememberScrollState()
                LaunchedEffect(active.index) { readerScroll.scrollTo(0) }
                Column(Modifier.weight(1f - AppLayoutTokens.detailListFraction)
                    .heightIn(max = listHeight).verticalScroll(readerScroll)) {
                    key(active.index) { SessionResultReview(active.index + 1, active.value, images) }
                }
            }
        }
        if (!split && readerOpen && selectedReview != null) {
            val (index, row) = selectedReview
            AppBottomSheet(resultReviewTitle(index + 1, row.userAnswer != null, row.isCorrect),
                onDismiss = { readerOpen = false }, size = AppSheetSize.FULL) {
                SessionResultReview(index + 1, row, images, showHeading = false)
            }
        }
    }
}

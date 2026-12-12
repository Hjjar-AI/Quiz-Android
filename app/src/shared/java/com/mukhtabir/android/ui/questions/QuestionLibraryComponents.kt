@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mukhtabir.android.ui.questions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.data.remote.QuestionDto
import com.mukhtabir.android.data.remote.QuestionRatingRowDto
import com.mukhtabir.android.data.remote.localizedForDisplay
import com.mukhtabir.android.ui.components.AppActionRow
import com.mukhtabir.android.ui.components.AppBottomSheet
import com.mukhtabir.android.ui.components.AppButton
import com.mukhtabir.android.ui.components.AppCheckboxRow
import com.mukhtabir.android.ui.components.AppFilterOptions
import com.mukhtabir.android.ui.components.AppChoicePickerRow
import com.mukhtabir.android.ui.components.directionalIcon
import androidx.compose.material.icons.filled.ChevronRight
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppTextButton
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.components.AppDivider
import com.mukhtabir.android.ui.components.AppIconButton
import com.mukhtabir.android.ui.components.AppMenu
import com.mukhtabir.android.ui.components.AppMenuItem
import com.mukhtabir.android.ui.components.AppMetadataRow
import com.mukhtabir.android.ui.components.MarkdownText
import com.mukhtabir.android.ui.components.difficultyLabel
import com.mukhtabir.android.ui.profile.AuthorRank
import com.mukhtabir.android.ui.profile.AuthorRankBadge

@Composable
internal fun LibraryFiltersSheet(
    state: QuestionLibraryUiState,
    defaultPageSize: Int,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onApply: (Long?, String?, String?, Boolean, Int?) -> Unit,
) {
    var category by remember { mutableStateOf(state.categoryId?.toString().orEmpty()) }
    var difficulty by remember { mutableStateOf(state.difficulty.orEmpty()) }
    var tag by remember { mutableStateOf(state.tag.orEmpty()) }
    var verified by remember { mutableStateOf(state.verifiedOnly) }
    var size by remember { mutableStateOf(state.customPageSize?.toString().orEmpty()) }
    LaunchedEffect(state.categories,state.tags,state.optionsLoading,state.optionsError) {
        if(!state.optionsLoading && state.optionsError==null) {
            if(category.isNotEmpty() && state.categories.none {it.id.toString()==category}) category=""
            if(tag.isNotEmpty() && tag !in state.tags) tag=""
        }
    }
    val any = stringResource(R.string.difficulty_any)
    AppBottomSheet(
        title = stringResource(R.string.library_filters), onDismiss = onDismiss,
        actions = {
            AppActionRow {
                AppButton({ onApply(category.toLongOrNull(), difficulty.takeIf(String::isNotBlank),
                    tag.takeIf(String::isNotBlank), verified, size.toIntOrNull()) }) { Text(stringResource(R.string.library_apply)) }
                AppTextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                if (state.optionsLoading) AppLoadingIndicator()
                state.optionsError?.let { ErrorState(throwable = it,
                    onRetry = if (state.optionsLoading) null else onRetry) }
                AppChoicePickerRow(stringResource(R.string.source_categories),
                    listOf("" to any) + state.categories.map { it.id.toString() to it.name },
                    setOf(category), { category = it }, enabled = !state.optionsLoading)
                LibraryFilterChoice(stringResource(R.string.difficulty), difficulty, listOf(
                    "" to any, "easy" to stringResource(R.string.difficulty_easy),
                    "medium" to stringResource(R.string.difficulty_medium),
                    "hard" to stringResource(R.string.difficulty_hard))) { difficulty = it }
                AppChoicePickerRow(stringResource(R.string.source_tags),
                    listOf("" to any) + state.tags.map { it to it },
                    setOf(tag), { tag = it }, enabled = !state.optionsLoading)
                Text(stringResource(R.string.ux_filter_single_tag), style = MaterialTheme.typography.bodySmall)
                AppCheckboxRow(stringResource(R.string.verified_only), verified, { verified = it })
                LibraryFilterChoice(stringResource(R.string.library_page_size), size,
                    listOf("" to stringResource(R.string.library_default_page_size, com.mukhtabir.android.util.formatNumber(defaultPageSize))) +
                        listOf(10, 20, 50, 100).map { it.toString() to it.toString() }) { size = it }
            }
    }

}

@Composable
private fun LibraryFilterChoice(label: String, value: String, options: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    AppFilterOptions(label, options, value,
        onSelect = onSelect)

}

@Composable
internal fun QuestionLibraryRow(
    question: QuestionDto,
    onOpen: () -> Unit,
    openEnabled: Boolean,
    onVerify: (() -> Unit)?,
    verifyEnabled: Boolean,
    selected: Boolean,
    onSelect: (() -> Unit)?,
    selectionEnabled: Boolean,
    rating: QuestionRatingRowDto?,
    ratingLoading: Boolean,
    showVerified: Boolean = false,
    onRating: (() -> Unit)?,
) {
    val display = question.localizedForDisplay()
    val selectionLabel = stringResource(R.string.select_question_number,
        com.mukhtabir.android.util.formatNumber(question.id))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        onSelect?.let { select ->
            Checkbox(checked = selected, onCheckedChange = { select() }, enabled = selectionEnabled,
                modifier = Modifier.heightIn(min = AppLayoutTokens.touchTarget)
                    .semantics { contentDescription = selectionLabel })
        }
        Column(Modifier.weight(1f)
            .clickable(enabled = openEnabled, role = Role.Button, onClick = onOpen)
            .heightIn(min = AppLayoutTokens.touchTarget).padding(AppLayoutTokens.denseCardInsets),
            verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.tightGap)) {
            display.case?.let { case ->
                val title = case.title?.takeIf(String::isNotBlank)
                Text(if (title == null) stringResource(R.string.clinical_case_context) else stringResource(R.string.clinical_case_title, title),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                MarkdownText(display.question, Modifier.weight(1f), interactive = false, maxLines = 2)
                Icon(Icons.Filled.ChevronRight, null, Modifier.directionalIcon(),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AppMetadataRow(listOfNotNull(question.categoryName,
                question.difficulty.takeIf(String::isNotBlank)?.let { difficultyLabel(it) },
                when {
                    !question.verified -> stringResource(R.string.unverified)
                    showVerified -> stringResource(R.string.verified)
                    else -> null
                }), separated = true)
        }
        if (onSelect == null && (onRating != null || onVerify != null)) {
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                AppIconButton({ menuOpen = true }, enabled = openEnabled) {
                    Icon(Icons.Filled.MoreVert, stringResource(R.string.section_question_actions))
                }
                AppMenu(menuOpen, { menuOpen = false }) {
                    question.authoredByUsername?.takeIf(String::isNotBlank)?.let { author ->
                        Row(Modifier.padding(AppLayoutTokens.denseCardInsets),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                            Text(stringResource(R.string.library_question_author, author),
                                style = MaterialTheme.typography.bodySmall)
                            val rank = AuthorRank.fromKey(question.authoredByRank?.key)
                            AuthorRankBadge(rank)
                            if (rank == null) question.authoredByRank?.label?.takeIf(String::isNotBlank)?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    rating?.let {
                        Text(if (it.count == 0) stringResource(R.string.no_ratings)
                            else stringResource(R.string.rating_average, it.average, com.mukhtabir.android.util.formatNumber(it.count)),
                            modifier = Modifier.padding(AppLayoutTokens.denseCardInsets),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    onRating?.let { open -> AppMenuItem(stringResource(R.string.your_rating),
                        { menuOpen = false; open() }, enabled = !ratingLoading && openEnabled) }
                    onVerify?.let { verify -> AppMenuItem(stringResource(R.string.verify_question),
                        { menuOpen = false; verify() }, enabled = verifyEnabled) }
                }
            }
        }
    }
    AppDivider()
}

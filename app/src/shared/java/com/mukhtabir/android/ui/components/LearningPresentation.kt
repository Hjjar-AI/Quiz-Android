@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mukhtabir.android.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.ui.theme.AppShapes
import com.mukhtabir.android.ui.theme.AppTheme
import com.mukhtabir.android.ui.theme.contrastInk
import com.mukhtabir.android.util.bidi
import com.mukhtabir.android.util.formatDecimal
import com.mukhtabir.android.util.formatNumber
import com.mukhtabir.android.util.formatSessionDuration

/** Presentation only: callers retain navigation, deadline, ownership and write guards. */
@Composable
fun LearningSessionHeader(index: Int, total: Int, answered: Int, seconds: Int? = null,
    overtime: Boolean = false, critical: Boolean = false, compact: Boolean = false,
    action: (@Composable () -> Unit)? = null, tools: @Composable () -> Unit = {}) {
    Surface(color = if (critical) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = AppShapes.container) {
        BoxWithConstraints {
            val stacked = AppAdaptiveTokens.stack(maxWidth, AppLayoutTokens.sessionHeaderBreakpoint, LocalDensity.current.fontScale)
            Column(Modifier.fillMaxWidth().padding(horizontal = AppLayoutTokens.pagePadding, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.tightGap)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                    if (index >= 0) Text(stringResource(R.string.session_position, formatNumber(index + 1), formatNumber(total)),
                        style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
                    else Spacer(Modifier.weight(1f))
                    if (seconds != null && !stacked) Column(horizontalAlignment = Alignment.End) {
                        Text(stringResource(if (overtime) R.string.session_clock_additional else R.string.session_clock_remaining),
                            style = MaterialTheme.typography.labelSmall)
                        StableLearningClock(seconds)
                    }
                    tools()
                }
                if (seconds != null && stacked) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(if (overtime) R.string.session_clock_additional else R.string.session_clock_remaining),
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                    StableLearningClock(seconds)
                }
                if (critical) AppStatus(stringResource(R.string.session_time_critical), kind = AppStatusKind.WARNING)
                action?.invoke()
                if (!compact) {
                    val completed = answered.coerceIn(0, total.coerceAtLeast(0))
                    AppProgressBar(
                        progress = if (total > 0) completed.toFloat() / total else 0f,
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(R.string.session_answered_progress, formatNumber(completed), formatNumber(total)),
                        size = AppProgressBarSize.THIN,
                    )
                }
            }
        }
    }
}

@Composable
private fun StableLearningClock(seconds: Int) {
    val style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
    val hours = (seconds.coerceAtLeast(0) / 3600).toString().length.coerceAtLeast(2)
    Box(contentAlignment = Alignment.CenterEnd) {
        (0..9).forEach { value ->
            val digit = formatNumber(value)
            Text("\u2066${digit.repeat(hours)}:${digit.repeat(2)}:${digit.repeat(2)}\u2069",
                Modifier.alpha(0f).clearAndSetSemantics { }, style = style, maxLines = 1, softWrap = false)
        }
        Text(formatSessionDuration(seconds.toLong()), style = style, maxLines = 1, softWrap = false, textAlign = TextAlign.End)
    }
}

@Composable
fun LearningSessionNavigation(onPrevious: () -> Unit, onNext: () -> Unit, previousEnabled: Boolean,
    nextEnabled: Boolean, nextLabel: String, onQuestions: (() -> Unit)? = null) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().padding(horizontal = AppLayoutTokens.pagePadding), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
            AppIconButton(onPrevious, enabled = previousEnabled) {
                Icon(if (rtl) Icons.Filled.ChevronRight else Icons.Filled.ChevronLeft, stringResource(R.string.previous))
            }
            onQuestions?.let { action -> AppIconButton(action) { Icon(Icons.Filled.List, stringResource(R.string.session_question_navigation)) } }
            AppButton(onNext, Modifier.weight(1f), enabled = nextEnabled) { Text(nextLabel) }
        }
    }
}

enum class ReviewFilter {
    ALL, INCORRECT, UNANSWERED;
    fun includes(answered: Boolean, correct: Boolean): Boolean = when (this) {
        ALL -> true
        INCORRECT -> answered && !correct
        UNANSWERED -> !answered
    }
}

@Composable
fun ResultReviewFilters(selected: ReviewFilter, onSelect: (ReviewFilter) -> Unit, shown: Int, total: Int) {
    AppActionRow {
        ReviewFilter.values().forEach { filter ->
            AppFilterChip(selected == filter, { onSelect(filter) }, label = { Text(stringResource(when (filter) {
                ReviewFilter.ALL -> R.string.quiz_review_all
                ReviewFilter.INCORRECT -> R.string.quiz_review_incorrect
                ReviewFilter.UNANSWERED -> R.string.unanswered
            })) })
        }
    }
    Text(stringResource(R.string.quiz_review_count, formatNumber(shown), formatNumber(total)),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (shown == 0) EmptyState(stringResource(R.string.quiz_review_empty))
}


/** Score and review details remain separate so archived and withheld results can share the headline. */
@Composable
fun LearningResultsHeadline(
    correct: Int, total: Int, answered: Int, accuracy: Double?,
    details: @Composable ColumnScope.() -> Unit = {},
) {
    val percent = accuracy?.takeIf(Double::isFinite) ?: if (total > 0) correct * 100.0 / total else 0.0
    val scheme = MaterialTheme.colorScheme
    val band = when {
        percent >= 80 -> Triple(R.string.quiz_score_great, Icons.Outlined.CheckCircle, AppTheme.feedback.success)
        percent >= 50 -> Triple(R.string.quiz_score_ok, Icons.Outlined.Info, AppTheme.feedback.info)
        else -> Triple(R.string.quiz_score_low, Icons.Outlined.WarningAmber, AppTheme.feedback.warning)
    }
    val ink = contrastInk(band.third, listOf(scheme.primaryContainer, scheme.surface), 4.5)
    AppHero {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
            Text(bidi("${formatDecimal(percent)}%"), color = ink,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                textAlign = TextAlign.Center)
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                Icon(band.second, null, tint = ink)
                Text(stringResource(band.first), color = ink, style = MaterialTheme.typography.titleSmall)
            }
            Text(bidi("${formatNumber(correct)} / ${formatNumber(total)}"), style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center)
            Text(stringResource(R.string.results_answer_counts, formatNumber(answered),
                formatNumber((total - answered).coerceAtLeast(0))), textAlign = TextAlign.Center)
            details()
        }
    }
}

@Composable
fun LearningResultsSummary(correct: Int, total: Int, answered: Int, accuracy: Double? = null,
    details: @Composable ColumnScope.() -> Unit = {}) {
    AppCard(Modifier.fillMaxWidth()) {
        AppCardBody {
            val values = listOf(bidi("${formatNumber(correct)} / ${formatNumber(total)}"),
                bidi("${formatDecimal(accuracy ?: if (total > 0) correct * 100.0 / total else 0.0)}%"),
                formatNumber(answered), formatNumber((total - answered).coerceAtLeast(0)))
            val labels = listOf(stringResource(R.string.quiz_metric_score), stringResource(R.string.quiz_metric_accuracy),
                stringResource(R.string.quiz_metric_answered), stringResource(R.string.unanswered))
            AppTileGrid(values.size) { index, tileModifier -> AppMetricTile(values[index], labels[index], tileModifier) }
            details()
        }
    }
}

data class ActiveFilter(val key: String, val label: String, val onRemove: () -> Unit)

@Composable
fun ActiveFilterSummary(filters: List<ActiveFilter>, onClear: () -> Unit, enabled: Boolean = true) {
    if (filters.isEmpty()) return
    AppActionRow {
        filters.forEach { filter -> key(filter.key) {
            val remove = stringResource(R.string.quiz_remove_filter, filter.label)
            AssistChip(
                onClick = filter.onRemove,
                enabled = enabled,
                modifier = Modifier.heightIn(min = AppLayoutTokens.secondaryVisualHeight)
                    .clearAndSetSemantics {
                        contentDescription = remove
                        role = Role.Button
                        if (!enabled) disabled()
                        if (enabled) onClick(remove) { filter.onRemove(); true }
                    },
                label = { Text(filter.label) },
                trailingIcon = { Icon(Icons.Filled.Close, null, Modifier.size(AppIconSize.inline)) },
                shape = AppShapes.chip,
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    trailingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        } }
        AppTextButton(onClear, enabled = enabled) { Text(stringResource(R.string.ui_clear_all)) }
    }
}

enum class LearningSaveState { DEVICE, WAITING, SERVER, REVIEW, SYNCING }

@Composable
fun LearningSaveStatus(state: LearningSaveState, detail: String? = null, actions: @Composable (() -> Unit)? = null) {
    val label = stringResource(when (state) {
        LearningSaveState.DEVICE -> R.string.ui_saved_device
        LearningSaveState.WAITING -> R.string.ui_waiting_sync
        LearningSaveState.SERVER -> R.string.ui_saved_server
        LearningSaveState.REVIEW -> R.string.ui_needs_review
        LearningSaveState.SYNCING -> R.string.quiz_syncing
    })
    AppStatus(detail?.takeIf { it.isNotBlank() } ?: label, kind = when (state) {
        LearningSaveState.REVIEW, LearningSaveState.WAITING -> AppStatusKind.WARNING
        LearningSaveState.SERVER -> AppStatusKind.SUCCESS
        else -> AppStatusKind.INFO
    }, style = MaterialTheme.typography.bodySmall, action = actions)
}

/** Reused by ordinary and master maps without imposing flag controls or write behavior. */
@Composable
fun LearningQuestionChips(current: Int, total: Int, answered: Set<Int>, flagged: Set<Int>, enabled: Boolean,
    onChoose: (Int) -> Unit) {
    AppActionRow {
        (0 until total).forEach { index ->
            val questionLabel = stringResource(R.string.select_question_number, com.mukhtabir.android.util.formatNumber(index + 1))
            val isAnswered = index in answered
            val isFlagged = index in flagged
            val status = stringResource(if (isAnswered) R.string.session_question_answered else R.string.session_question_unanswered) +
                if (isFlagged) " · " + stringResource(R.string.flow_flagged) else ""
            AppFilterChip(selected = index == current, onClick = { onChoose(index) }, enabled = enabled,
                modifier = Modifier.heightIn(min = AppLayoutTokens.touchTarget).semantics {
                    contentDescription = questionLabel
                    stateDescription = status
                },
                label = { Text(formatNumber(index + 1)) },
                leadingIcon = if (isAnswered) ({ Icon(Icons.Filled.Check, contentDescription = null) }) else null,
                trailingIcon = if (isFlagged) ({ Icon(Icons.Filled.Flag, contentDescription = null) }) else null)
        }
    }
}

@Composable
fun AppPracticeFooter(
    count: Int,
    enabled: Boolean,
    onPractice: () -> Unit,
    secondary: @Composable () -> Unit = {},
) {
    AppActionPanel(AppActionPanelStyle.SELECTION, Modifier.fillMaxWidth()) {
        AppActionRow {
            secondary()
            AppButton(onPractice, enabled = enabled) {
                Text(stringResource(R.string.library_practice, formatNumber(count)))
            }
        }
    }
}

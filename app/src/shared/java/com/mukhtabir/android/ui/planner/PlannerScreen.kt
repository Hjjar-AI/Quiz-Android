package com.mukhtabir.android.ui.planner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.mukhtabir.android.ui.components.AppAdaptiveTokens
import com.mukhtabir.android.ui.components.AppChoicePickerRow
import com.mukhtabir.android.ui.components.AppStatusChip
import com.mukhtabir.android.ui.components.AppStatusKind
import com.mukhtabir.android.ui.theme.AppShapes
import com.mukhtabir.android.util.formatCalendarDate
import com.mukhtabir.android.util.formatNumber
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.data.remote.LearnerCategories
import com.mukhtabir.android.data.remote.LearnerPlanner
import com.mukhtabir.android.data.remote.LearnerQuestions
import com.mukhtabir.android.ui.components.AppButton
import com.mukhtabir.android.ui.components.AppCard
import com.mukhtabir.android.ui.components.AppCardBody
import com.mukhtabir.android.ui.components.AppConfirmationDialog
import com.mukhtabir.android.ui.components.AppDangerOutlinedButton
import com.mukhtabir.android.ui.components.AppDangerTextButton
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppPageHeading
import com.mukhtabir.android.ui.components.AppSectionHeading
import com.mukhtabir.android.ui.components.AppMetadataChips
import com.mukhtabir.android.ui.components.AppOutlinedButton
import com.mukhtabir.android.ui.components.AppProgressBar
import com.mukhtabir.android.ui.components.AppStatus
import com.mukhtabir.android.ui.components.AppTextButton
import com.mukhtabir.android.ui.components.AppTextField
import com.mukhtabir.android.ui.components.BlockedBackHandler
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.components.ExactTagEditor
import com.mukhtabir.android.ui.components.ScreenBusyEffect
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import com.mukhtabir.android.ui.components.AppActionRow
import com.mukhtabir.android.ui.theme.AppTheme
import com.mukhtabir.android.ui.theme.appDataColors
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.flow.update

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PlannerRoute(service: LearnerPlanner, categoryService: LearnerCategories, questionService: LearnerQuestions, userId: Long,
    store: com.mukhtabir.android.core.LearnerStorage, onBack: () -> Unit, onBusy: (Boolean) -> Unit) {
    val vm: PlannerViewModel = viewModel(key = "planner-$userId",
        factory = PlannerViewModel.Factory(service, categoryService, questionService, store, userId))
    val state by vm.state.collectAsLifecycleState()
    val pending by vm.hasRecovery.collectAsLifecycleState()
    val storageError by vm.recoveryError.collectAsLifecycleState()
    BlockedBackHandler(enabled = state.loading)
    ScreenBusyEffect(state.loading, onBusy)
    var confirmDiscard by rememberSaveable(userId) { mutableStateOf(false) }
    var confirmDelete by rememberSaveable(userId) { mutableStateOf(false) }
    var editing by rememberSaveable(userId) { mutableStateOf(false) }
    val enabled = state.loaded && !state.loading && !pending
    val canWrite = enabled && !state.conflict && !state.recoveryRequired && storageError == null
    val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
    BackHandler(enabled = editing && !state.loading) { editing = false }
    val overviewScroll = rememberScrollState()
    val editorScroll = rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(if (editing) editorScroll else overviewScroll).padding(AppLayoutTokens.pageInsets),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section)) {
        if (editing) AppPageHeading(
            stringResource(if (state.planner == null) R.string.planner_create_plan else R.string.planner_edit_plan),
            action = { AppTextButton({ editing = false }, enabled = !state.loading) { Text(stringResource(R.string.back)) } },
        )
        if (state.loading) AppLoadingIndicator()
        storageError?.let { ErrorState(throwable = it, onRetry = if(!state.loading) vm::retryStorage else null) }
        if(pending || storageError != null) {
            Text(stringResource(R.string.planner_draft_found))
            if(pending) AppOutlinedButton({ vm.restoreDraft(); editing = true }, enabled = state.loaded && !state.loading) { Text(stringResource(R.string.planner_draft_restore)) }
            AppOutlinedButton({confirmDiscard=true}, enabled = state.loaded && !state.loading) { Text(stringResource(R.string.planner_draft_discard)) }
        }
        state.error?.let { ErrorState(throwable = it, onRetry = if (state.loading) null else vm::load,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        state.actionError?.let { ErrorState(throwable = it, onRetry = if (state.loading) null else vm::load,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        if (state.conflict) {
            val server = requireNotNull(state.planner)
            fun categoryLabel(id: Long) = state.categoryOptions.firstOrNull { it.id == id }?.name ?: formatNumber(id)
            AppCard(Modifier.fillMaxWidth()) {
                AppCardBody {
                    AppStatus(stringResource(R.string.content_conflict), kind = AppStatusKind.WARNING)
                    PlannerValues(stringResource(R.string.planner_draft_values), state.target, state.startDate,
                        state.endDate, state.selectedCategories.map(::categoryLabel), state.tags)
                    PlannerValues(stringResource(R.string.planner_server_values), formatNumber(server.targetQuestionsPerDay),
                        server.startDate, server.endDate.orEmpty(), server.targetCategories.map(::categoryLabel), server.targetTags)
                    AppActionRow {
                        val resolve = enabled && !state.recoveryRequired && storageError == null
                        AppButton({ vm.resolvePlan(true) }, enabled = resolve) { Text(stringResource(R.string.content_keep_draft)) }
                        AppDangerTextButton({ vm.resolvePlan(false) }, enabled = resolve) { Text(stringResource(R.string.planner_use_server_discard)) }
                        AppTextButton(vm::load, enabled = !state.loading) { Text(stringResource(R.string.refresh)) }
                    }
                }
            }
        }
        if (state.recoveryRequired) AppStatus(stringResource(R.string.planner_recovery_required), kind = AppStatusKind.WARNING)
        state.outcome?.let { AppStatus(stringResource(if (it == PlannerOutcome.SAVED) R.string.saved else R.string.planner_deleted),
            kind = AppStatusKind.SUCCESS) }
        state.validationError?.let {
            AppStatus(stringResource(when (it) {
                PlannerValidationError.TARGET -> R.string.planner_invalid_target
                PlannerValidationError.CATEGORIES -> R.string.planner_invalid_categories
                PlannerValidationError.DATE -> R.string.planner_invalid_date
                PlannerValidationError.DATE_ORDER -> R.string.planner_invalid_date_order
            }), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (!editing && state.loaded) {
            val plan = state.planner
            val today = parsePlannerDate(state.serverToday)
            val start = plan?.startDate?.let(::parsePlannerDate)
            val end = plan?.endDate?.let(::parsePlannerDate)
            val status = when {
                plan == null -> R.string.planner_empty
                today != null && start != null && today < start -> R.string.planner_scheduled
                today != null && end != null && today > end -> R.string.planner_ended
                else -> R.string.planner_active
            }
            AppCard(Modifier.fillMaxWidth()) {
                AppCardBody {
                    AppSectionHeading(stringResource(R.string.home_today_heading))
                    AppStatusChip(
                        if (status == R.string.planner_active && end != null)
                            stringResource(R.string.planner_active_until, formatCalendarDate(end.toString()))
                        else stringResource(status),
                        if (status == R.string.planner_active) AppStatusKind.SUCCESS else null,
                    )
                    plan?.let {
                        val done = it.dailyProgress[it.today] ?: 0
                        val target = it.targetQuestionsPerDay
                        val label = stringResource(R.string.today_progress, formatNumber(done), formatNumber(target))
                        Text(label)
                        AppProgressBar(done.toFloat() / target.coerceAtLeast(1), Modifier.fillMaxWidth(), label = label)
                        PlannerValues(stringResource(R.string.planner_server_plan), formatNumber(target), it.startDate,
                            it.endDate.orEmpty(), it.targetCategories.map { id ->
                                state.categoryOptions.firstOrNull { category -> category.id == id }?.name ?: formatNumber(id)
                            }, it.targetTags)
                    }
                }
            }
            plan?.let { PlannerWeek(it, formatter) }
            AppButton({ editing = true }, enabled = enabled && storageError == null) {
                Text(stringResource(if (plan == null) R.string.planner_create_plan else R.string.planner_edit_plan))
            }
        }
        if (editing && state.loaded) {
            val categoryError = if (state.validationError == PlannerValidationError.CATEGORIES) stringResource(R.string.planner_invalid_categories) else null
            AppSectionHeading(stringResource(R.string.section_planner_goal))
            AppTextField(state.target, { vm.update("target", it) }, enabled = enabled,
                label = { Text(stringResource(R.string.daily_target)) }, isError = state.validationError == PlannerValidationError.TARGET,
                supportingText = if (state.validationError == PlannerValidationError.TARGET) { { Text(stringResource(R.string.planner_invalid_target)) } } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                textStyle = com.mukhtabir.android.util.ltrInputStyle())
            val options = state.categoryOptions.map { it.id to it.name } +
                state.selectedCategories.filter { id -> state.categoryOptions.none { it.id == id } }
                    .map { it to stringResource(R.string.planner_category_unavailable, formatNumber(it)) }
            AppChoicePickerRow(stringResource(R.string.select_categories), options, state.selectedCategories,
                vm::toggleCategory, singleChoice = false, enabled = enabled,
                emptyValue = stringResource(R.string.planner_all_categories))
            categoryError?.let { AppStatus(it) }
            if (state.optionsLoading) AppLoadingIndicator()
            state.optionsError?.let { ErrorState(throwable = it, onRetry = if (state.optionsLoading) null else vm::loadOptions) }
            AppSectionHeading(stringResource(R.string.additional_tags))
            ExactTagEditor(state.tags, state.tagInput, { vm.update("tagInput", it) }, vm::addTag, vm::removeTag, enabled,
                validation = state.tagValidation?.let { stringResource(it) },
                suggestions = state.tagOptions.filter { it !in state.tags && it.contains(state.tagInput.trim(), ignoreCase = true) }.take(10),
                suggestionsTitle = stringResource(R.string.planner_tag_suggestions))
            PlannerDateField(R.string.start_date, state.startDate, state.serverToday, enabled, formatter, fieldError = state.validationError?.takeIf { it == PlannerValidationError.DATE || it == PlannerValidationError.DATE_ORDER }?.let { stringResource(if (it == PlannerValidationError.DATE_ORDER) R.string.planner_invalid_date_order else R.string.planner_invalid_date) }) { vm.update("start", it) }
            PlannerDateField(R.string.end_date, state.endDate, state.startDate.ifBlank { state.serverToday }, enabled, formatter, fieldError = state.validationError?.takeIf { it == PlannerValidationError.DATE || it == PlannerValidationError.DATE_ORDER }?.let { stringResource(if (it == PlannerValidationError.DATE_ORDER) R.string.planner_invalid_date_order else R.string.planner_invalid_date) }) { vm.update("end", it) }
            if (state.endDate.isNotBlank()) AppTextButton({ vm.update("end", "") }, enabled = enabled) { Text(stringResource(R.string.planner_clear_end)) }
            AppActionRow {
                AppButton(vm::save, enabled = canWrite) { Text(stringResource(R.string.save)) }
                AppTextButton({ vm.keepDraft(onBack) }, enabled = enabled && storageError == null) { Text(stringResource(R.string.planner_keep_draft)) }
            }
            if (state.planner != null) {
                com.mukhtabir.android.ui.components.AppDivider()
                AppDangerOutlinedButton({ confirmDelete = true }, enabled = canWrite) { Text(stringResource(R.string.ux_delete_plan)) }
            }
        }
    }
    if (confirmDiscard) AppConfirmationDialog(onDismissRequest={confirmDiscard=false},
        title={Text(stringResource(R.string.planner_draft_discard))},
        text={Text(stringResource(R.string.planner_draft_discard_confirm))},
        confirmButton={AppDangerTextButton({confirmDiscard=false;vm.discardStoredDraft()},enabled=state.loaded && !state.loading){Text(stringResource(R.string.planner_draft_discard))}},
        dismissButton={AppTextButton({confirmDiscard=false}){Text(stringResource(R.string.cancel))}})
    if (confirmDelete) AppConfirmationDialog(
        onDismissRequest = { confirmDelete = false }, title = { Text(stringResource(R.string.ux_delete_plan)) },
        text = { Text(stringResource(R.string.planner_delete_confirmation)) },
        confirmButton = { AppDangerTextButton({ confirmDelete = false; vm.delete() }, enabled = canWrite) { Text(stringResource(R.string.ux_delete_plan)) } },
        dismissButton = { AppTextButton({ confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PlannerValues(
    title: String, target: String, start: String, end: String, categories: List<String>, tags: List<String>,
) {
    AppSectionHeading(title)
    Text(stringResource(R.string.planner_server_target, target))
    listOf(start, end).filter(String::isNotBlank).takeIf { it.isNotEmpty() }?.let {
        Text(it.joinToString(" · ", transform = ::formatCalendarDate))
    }
    AppMetadataChips(categories + tags)
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PlannerWeek(plan: com.mukhtabir.android.data.remote.PlannerDto, formatter: DateTimeFormatter) {
    val today = parsePlannerDate(plan.today) ?: return
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val colors = appDataColors()
    val weekday = DateTimeFormatter.ofPattern("EEEEE", Locale.getDefault())
    AppSectionHeading(stringResource(R.string.planner_last_seven_days))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale
        if (AppAdaptiveTokens.stack(maxWidth, PlannerWeekGeometry.minimumWidth, scale)) {
            Column(verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                days.forEach { day ->
                    val count = plan.dailyProgress[day.toString()] ?: 0
                    Text(stringResource(R.string.planner_day_progress, day.format(formatter), formatNumber(count)))
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                days.forEach { day ->
                    val count = plan.dailyProgress[day.toString()] ?: 0
                    val ratio = (count.toFloat() / plan.targetQuestionsPerDay.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val label = stringResource(R.string.planner_day_progress, day.format(formatter), formatNumber(count))
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = label },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(PlannerWeekGeometry.barHeight)
                            .background(colors.track, AppShapes.metadata), contentAlignment = Alignment.BottomCenter) {
                            if (ratio > 0) Box(Modifier.fillMaxWidth().fillMaxHeight(ratio)
                                .background(if (day == today) colors.primary else colors.secondary, AppShapes.metadata))
                        }
                        Text(day.format(weekday), style = MaterialTheme.typography.labelSmall,
                            color = if (day == today) colors.primary else colors.label)
                    }
                }
            }
        }
    }
}

private object PlannerWeekGeometry {
    val barHeight = 48.dp
    val minimumWidth = 280.dp
}

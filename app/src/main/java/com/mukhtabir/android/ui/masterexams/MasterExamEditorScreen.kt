@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mukhtabir.android.ui.masterexams

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mukhtabir.android.R
import com.mukhtabir.android.core.has
import com.mukhtabir.android.data.remote.AdminService
import com.mukhtabir.android.data.remote.CategoryService
import com.mukhtabir.android.data.remote.GroupService
import com.mukhtabir.android.data.remote.MasterExamService
import com.mukhtabir.android.data.remote.QuestionService
import com.mukhtabir.android.data.remote.UserDto
import com.mukhtabir.android.ui.components.AppActionRow
import com.mukhtabir.android.ui.components.AppActionPanel
import com.mukhtabir.android.ui.components.AppActionPanelStyle
import com.mukhtabir.android.ui.components.AppButton
import com.mukhtabir.android.ui.components.AppCard
import com.mukhtabir.android.ui.components.AppConfirmationDialog
import com.mukhtabir.android.ui.components.AppDangerTextButton
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppOutlinedButton
import com.mukhtabir.android.ui.components.AppPageHeading
import com.mukhtabir.android.ui.components.AppSection
import com.mukhtabir.android.ui.components.AppStatus
import com.mukhtabir.android.ui.components.AppTextButton
import com.mukhtabir.android.ui.components.AuthoringRecoveryPrompt
import com.mukhtabir.android.ui.components.EditorSectionsMenu
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.components.RefreshOnResume
import com.mukhtabir.android.ui.components.ScreenBusyEffect
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import com.mukhtabir.android.ui.components.AppRecoveryPanel
import com.mukhtabir.android.ui.components.AppStatusKind
import com.mukhtabir.android.ui.theme.AppTheme
import com.mukhtabir.android.util.formatNumber
import kotlinx.coroutines.launch

@Composable
fun MasterExamEditorRoute(id: Long?, user: UserDto, service: MasterExamService, questions: QuestionService,
    pageSize: Int, admin: AdminService, groups: GroupService, categories: CategoryService, maxChoices: Int, draftStore: com.mukhtabir.android.core.SessionDraftStore, onBack: () -> Unit, onBusyChanged: (Boolean) -> Unit, onDraft: (Long) -> Unit, onPreview: (Long) -> Unit, onResults: (Long) -> Unit) {
    val vm: MasterExamEditorViewModel = viewModel(key = "exam-author-${user.id}-${id ?: "new"}",
        factory = MasterExamEditorViewModel.Factory(id, user, service, questions, pageSize, admin, groups, categories, maxChoices, draftStore))
    val s by vm.state.collectAsLifecycleState()
    val recovery by vm.recovery.collectAsLifecycleState()
    val storageError by vm.recoveryError.collectAsLifecycleState()
    if (recovery != null && s.loaded) AuthoringRecoveryPrompt(vm::restoreDraft, vm::discardRecovery,
        restoreEnabled = !s.busy && !s.denied, discardEnabled = !s.busy)
    RefreshOnResume(vm::refresh)
    var leave by rememberSaveable { mutableStateOf(false) }
    var removeId by remember { mutableStateOf<Long?>(null) }
    var transition by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var deleteMode by remember { mutableStateOf("keep_drafts") }
    val back: () -> Unit = { if (!s.busy) { if (s.dirty || s.needsSync || s.plannedIds != null || s.embedded?.dirty == true || s.embedded?.uncertain == true) leave = true else onBack() } }
    BackHandler(onBack = back)
    ScreenBusyEffect(s.busy, onBusyChanged)
    LaunchedEffect(s.deleted) { if (s.deleted) onBack() }
    val enabled = vm.editable(s)
    if (leave) AppConfirmationDialog(onDismissRequest = { leave = false },
        title = { Text(stringResource(R.string.exam_author_leave_title)) },
        text = { Text(stringResource(if (s.needsSync || s.embedded?.uncertain == true) R.string.author_leave_unknown else R.string.exam_author_leave)) },
        confirmButton = { Column {
            AppTextButton({ leave = false; vm.keepDraft(onBack) }, enabled = !s.busy) { Text(stringResource(R.string.author_save_later)) }
            AppDangerTextButton({ leave = false; vm.discardDraft(onBack) }, enabled = !s.busy) { Text(stringResource(R.string.ux_discard_exam_changes)) }
        } },
        dismissButton = { AppTextButton({ leave = false }) { Text(stringResource(R.string.keep_editing)) } })
    transition?.let { action -> AppConfirmationDialog(onDismissRequest = { transition = null },
        title = { Text(stringResource(examActionLabel(action))) },
        text = { Text(stringResource(examActionWarning(action))) },
        confirmButton = { AppTextButton({ transition = null; vm.transition(action) }, enabled = vm.canTransition(action)) { Text(stringResource(R.string.confirm)) } },
        dismissButton = { AppTextButton({ transition = null }) { Text(stringResource(R.string.cancel)) } }) }
    if (deleting) AppConfirmationDialog(onDismissRequest = { if (!s.busy) deleting = false },
        title = { Text(stringResource(R.string.exam_author_delete)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
            Text(stringResource(R.string.exam_author_delete_warning))
            listOf("keep_drafts" to R.string.exam_delete_keep, "delete_drafts" to R.string.exam_delete_drafts,
                "publish_drafts" to R.string.exam_delete_publish).forEach { (mode, label) ->
                AppOutlinedButton({ deleteMode = mode }, enabled = !s.busy, modifier = Modifier.semantics { selected = deleteMode == mode }) {
                    Text((if (deleteMode == mode) "✓ " else "") + stringResource(label))
                }
            }
        } }, confirmButton = { AppDangerTextButton({ deleting = false; vm.delete(deleteMode) }, enabled = vm.mayDelete(s)) {
            Text(stringResource(R.string.exam_author_delete))
        } }, dismissButton = { AppTextButton({ deleting = false }, enabled = !s.busy) { Text(stringResource(R.string.cancel)) } })
    removeId?.let { questionId -> AppConfirmationDialog(onDismissRequest = { removeId = null },
        title = { Text(stringResource(R.string.exam_author_remove)) },
        text = { Text(stringResource(R.string.exam_author_remove_warning)) },
        confirmButton = { AppTextButton({ removeId = null; vm.removeQuestion(questionId) }, enabled = enabled && !s.dirty) { Text(stringResource(R.string.exam_author_remove)) } },
        dismissButton = { AppTextButton({ removeId = null }) { Text(stringResource(R.string.cancel)) } }) }

    val listState = rememberLazyListState()
    val sectionScope = rememberCoroutineScope()
    val sections = buildMap {
        if (s.loaded) put(R.string.section_exam_details, 1)
        s.exam?.let { exam ->
            val questionsIndex = if (s.loaded) 2 else 1
            put(R.string.exam_author_questions, questionsIndex)
            put(R.string.exam_lifecycle_title, questionsIndex + 1 + exam.questionIds.size)
        }
    }
    var sectionJump by remember(id, user.id) { mutableStateOf<Int?>(null) }
    var jumpCount by remember(id, user.id) { mutableStateOf(0) }
    val saveAction: @Composable () -> Unit = {
        AppActionPanel(AppActionPanelStyle.ELEVATED) {
            AppButton(vm::save, enabled = enabled && (s.exam == null || s.dirty), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.save))
            }
        }
    }
    LaunchedEffect(s.validation) { if (s.validation) listState.scrollToItem(0) }
    BoxWithConstraints(Modifier.fillMaxSize().padding(AppLayoutTokens.pageInsets)) {
    val density = LocalDensity.current
    val pinSave = maxHeight >= AppLayoutTokens.sessionPinnedMinHeight * density.fontScale.coerceAtLeast(1f) &&
        WindowInsets.ime.getBottom(density) == 0
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
    LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section)) {
        item {
            AppPageHeading(stringResource(if (id == null) R.string.exam_author_create else R.string.exam_author_edit), action = {
                if (sections.isNotEmpty()) EditorSectionsMenu(sections.keys.toList(), enabled = !s.busy) { section ->
                    sectionJump = section
                    jumpCount++
                    sectionScope.launch { listState.scrollToItem(sections.getValue(section)) }
                }
            })
            AppActionRow() {
                AppOutlinedButton(back, enabled = !s.busy) { Text(stringResource(R.string.back)) }
                if (s.exam != null || id != null) AppOutlinedButton(vm::refresh, enabled = !s.busy) { Text(stringResource(R.string.refresh)) }
            }
            if (s.busy) AppLoadingIndicator()
            storageError?.let {
                    AppRecoveryPanel(message = stringResource(R.string.author_storage_failed), throwable = it)
                }
            if (s.needsSync && s.exam == null) {
                AppRecoveryPanel(message = stringResource(R.string.author_write_unknown), actions = {
                    AppOutlinedButton(vm::reviewCreation, enabled = !s.busy) { Text(stringResource(R.string.refresh)) }
                    if (s.plannedIds != null) AppOutlinedButton(vm::acknowledgeCreationReview, enabled = !s.busy) { Text(stringResource(R.string.tools_reviewed)) }
                })
            }
            s.error?.let { ErrorState(throwable = it, onRetry = if (!s.busy && (s.exam != null || id != null)) vm::refresh else null,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            s.message?.let { Text(stringResource(it), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            if (s.denied) AppStatus(stringResource(R.string.error_forbidden))
            if (s.needsSync && s.exam != null) Text(stringResource(R.string.exam_author_sync_required))
            if (s.loaded && s.exam?.canEditNow == false) Text(stringResource(R.string.exam_author_frozen))
            if (s.validation) AppStatus(stringResource(R.string.exam_author_invalid))
            if (s.conflict) {
                AppStatus(stringResource(R.string.exam_author_conflict), kind = AppStatusKind.WARNING)
                s.latest?.let { latest ->
                    Text(stringResource(R.string.exam_author_server_revision, formatNumber(latest.version)))
                    // Full server values remain inspectable before keeping or replacing the local draft.
                    ExamMetadataFields(latest.form(), latest, false, change = { })
                }
                AppOutlinedButton({ vm.resolveConflict(false) }, enabled = !s.busy) { Text(stringResource(R.string.use_server_question)) }
                AppOutlinedButton({ vm.resolveConflict(true) }, enabled = !s.busy) { Text(stringResource(R.string.keep_question_draft)) }
                Text(stringResource(R.string.your_question_draft))
            }
            s.plannedIds?.takeIf { !s.needsSync }?.let { planned ->
                Text(stringResource(R.string.exam_author_planned_order, planned.joinToString(", ") { formatNumber(it) }))
                AppOutlinedButton(vm::acknowledgePlan, enabled = !s.busy) { Text(stringResource(R.string.exam_author_reviewed)) }
            }
        }
        if (s.loaded) item {
            AppSection(stringResource(R.string.section_exam_details), initiallyExpanded = true,
                revealError = sectionJump == R.string.section_exam_details, revealRequest = jumpCount) {
                ExamMetadataFields(s.form, s.exam, enabled, vm::edit, vm::canLookUp, vm::openTargets, s.targetNames)
            }
            if (!pinSave) saveAction()
        }
        s.exam?.let { exam ->
            item {
                Text(stringResource(R.string.exam_author_questions), style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.exam_author_composition_hint))
                if (s.dirty) Text(stringResource(R.string.exam_author_save_first))
                AppOutlinedButton(vm::openPicker, enabled = enabled && !s.dirty) { Text(stringResource(R.string.exam_author_add_bank)) }
                AppOutlinedButton(vm::openEmbeddedDraft, enabled = enabled && !s.dirty) { Text(stringResource(R.string.exam_draft_create)) }
                s.questionError?.let { ErrorState(throwable = it, onRetry = if (s.busy) null else vm::retryQuestions) }
                if (exam.questionIds.isEmpty()) Text(stringResource(R.string.exam_author_no_questions))
            }
            items(exam.questionIds, key = { it }) { questionId ->
                val index = exam.questionIds.indexOf(questionId)
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(AppLayoutTokens.denseCardInsets), verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                        Text(stringResource(R.string.exam_author_question_position, formatNumber(index + 1), formatNumber(questionId)))
                        s.questions[questionId]?.let { AuthorQuestionPreview(it) }
                        AppActionRow() {
                            AppOutlinedButton({ vm.moveQuestion(questionId, -1) }, enabled = enabled && !s.dirty && index > 0) { Text(stringResource(R.string.move_choice_up)) }
                            AppOutlinedButton({ vm.moveQuestion(questionId, 1) }, enabled = enabled && !s.dirty && index < exam.questionIds.lastIndex) { Text(stringResource(R.string.move_choice_down)) }
                            AppOutlinedButton({vm.moveQuestion(questionId,-index)},enabled=enabled && !s.dirty && index>0){Text(stringResource(R.string.exam_move_top))}
                            AppOutlinedButton({vm.moveQuestion(questionId,exam.questionIds.lastIndex-index)},enabled=enabled && !s.dirty && index<exam.questionIds.lastIndex){Text(stringResource(R.string.exam_move_bottom))}
                            s.questions[questionId]?.takeIf { it.isDraft && user.has("master_exams.drafts_library") &&
                                (user.has("master_exams.manage_any") || it.draftOwner == user.id) }?.let {
                                AppOutlinedButton({ onDraft(questionId) }, enabled = enabled && !s.dirty && s.embedded == null) { Text(stringResource(R.string.exam_library_edit)) }
                            }
                            AppOutlinedButton({ removeId = questionId }, enabled = enabled && !s.dirty) { Text(stringResource(R.string.exam_author_remove)) }
                        }
                    }
                }
            }
            item {
                AppSection(stringResource(R.string.exam_lifecycle_title),
                    revealError = sectionJump == R.string.exam_lifecycle_title, revealRequest = jumpCount) {
                    Text(masterStatus(exam.status))
                    listOf("publish", "cancel", "publish-to-bank").forEach { action ->
                        if (action != "publish-to-bank" || user.has("master_exams.publish_to_bank"))
                            AppOutlinedButton({ transition = action }, enabled = vm.canTransition(action)) { Text(stringResource(examActionLabel(action))) }
                    }
                    val clean = !s.busy && !s.dirty && !s.needsSync && !s.conflict && s.embedded == null && s.targets == null && s.plannedIds == null
                    if (user.has("master_exams.preview") && vm.mayManage(exam)) AppOutlinedButton({ onPreview(exam.id) }, enabled = clean) { Text(stringResource(R.string.exam_preview_title)) }
                    if (com.mukhtabir.android.data.remote.canViewExamResults(user, exam)) AppOutlinedButton({ onResults(exam.id) }, enabled = clean) { Text(stringResource(R.string.exam_results_title)) }
                }
            }
            item { AppOutlinedButton({ deleting = true }, enabled = vm.mayDelete(s)) { Text(stringResource(R.string.exam_author_delete)) } }
        }
    }
    if (s.loaded && pinSave) saveAction()
    }
    }
    if (s.pickerOpen) ExamBankPicker(s, vm)
    s.targets?.let { ExamTargetPicker(it, s, vm) }
    s.embedded?.let { EmbeddedExamDraftDialog(it, s, vm) }
}

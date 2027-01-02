@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mukhtabir.android.ui.masterexams

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.core.MasterExamStorage
import com.mukhtabir.android.data.remote.LearnerImages
import com.mukhtabir.android.data.remote.LearnerMasterExams
import com.mukhtabir.android.data.remote.QuestionDto
import com.mukhtabir.android.data.remote.localizedForDisplay
import com.mukhtabir.android.ui.components.AnswerChoice
import com.mukhtabir.android.ui.components.AppActionRow
import com.mukhtabir.android.ui.components.AppButton
import com.mukhtabir.android.ui.components.AppCard
import com.mukhtabir.android.ui.components.AppConfirmationButton
import com.mukhtabir.android.ui.components.AppConfirmationDialog
import com.mukhtabir.android.ui.components.AppDangerOutlinedButton
import com.mukhtabir.android.ui.components.AppFilterChip
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppIconButton
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppMenu
import com.mukhtabir.android.ui.components.AppMenuItem
import com.mukhtabir.android.ui.components.AppOutlinedButton
import com.mukhtabir.android.ui.components.AppPageHeading
import com.mukhtabir.android.ui.components.AppSectionHeading
import com.mukhtabir.android.ui.components.AppStatus
import com.mukhtabir.android.ui.components.AppStatusKind
import com.mukhtabir.android.ui.components.AppTextButton
import com.mukhtabir.android.ui.components.AppTextField
import com.mukhtabir.android.ui.components.LearningQuestionReader
import com.mukhtabir.android.ui.components.LearningQuestionChoices
import com.mukhtabir.android.ui.components.LearningQuestionMapSheet
import com.mukhtabir.android.ui.components.LearningFinishSheet
import com.mukhtabir.android.ui.components.PullToRefresh
import com.mukhtabir.android.ui.components.AppCardBody
import com.mukhtabir.android.ui.components.AppStatusChip
import com.mukhtabir.android.ui.components.ConfidenceSelector
import com.mukhtabir.android.ui.components.EmptyState
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.components.LearningResultsSummary
import com.mukhtabir.android.ui.components.LearningSaveState
import com.mukhtabir.android.ui.components.LearningSaveStatus
import com.mukhtabir.android.ui.components.LearningSessionHeader
import com.mukhtabir.android.ui.components.LearningSessionNavigation
import com.mukhtabir.android.ui.components.MarkdownText
import com.mukhtabir.android.ui.components.QuestionImage
import com.mukhtabir.android.ui.components.QuestionLanguageSelector
import com.mukhtabir.android.ui.components.QuestionTextCard
import com.mukhtabir.android.ui.components.RefreshOnResume
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import com.mukhtabir.android.ui.components.AppMetricRow
import com.mukhtabir.android.ui.quiz.KeepSessionScreenOn
import com.mukhtabir.android.ui.theme.AppTheme
import com.mukhtabir.android.util.formatLocalDateTime

@Composable
fun MasterExamsRoute(userId: Long, service: LearnerMasterExams, images: LearnerImages, draftStore: MasterExamStorage, onManage: (() -> Unit)? = null, initialExamId: Long? = null, onShare: ((Long) -> Unit)? = null, onBack: () -> Unit, onSessionActiveChanged: (Boolean) -> Unit = {}) {
    val vm: MasterExamsViewModel = viewModel(key="master-exams-$userId",factory=MasterExamsViewModel.Factory(service,userId,draftStore))
    val s by vm.state.collectAsLifecycleState()
    var readingLocale by androidx.compose.runtime.saveable.rememberSaveable(userId, s.examId, s.status?.sessionId) { mutableStateOf<String?>(null) }
    var requestHandled by remember(initialExamId) { mutableStateOf(initialExamId == null) }
    LaunchedEffect(initialExamId, s.busy, s.examId, s.storageFailed) {
        if (!requestHandled && !s.busy && !s.storageFailed) {
            if (s.examId == initialExamId) requestHandled = true
            else if (s.examId == null) {
                vm.open(requireNotNull(initialExamId)); requestHandled = true
            }
        }
    }
    var confirmation by remember(s.examId) { mutableStateOf<String?>(null) }
    var reportReason by remember(s.examId,s.page?.question?.id) { mutableStateOf("") }
    val listState=rememberLazyListState()
    LaunchedEffect(s.examId,s.page?.question?.id,s.result?.id) { listState.scrollToItem(0) }
    LaunchedEffect(s.result?.id) { if(s.result!=null) confirmation=null }
    RefreshOnResume(vm::refresh)
    val sessionActive = s.status?.isComplete == false
    KeepSessionScreenOn(sessionActive)
    LaunchedEffect(sessionActive) { onSessionActiveChanged(sessionActive) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onSessionActiveChanged(false) }
    }
    val leave: () -> Unit = {
        if(!s.busy) {
            if(s.status?.isComplete==false || s.draft!=null) confirmation="leave"
            else if(s.examId!=null) vm.back() else onBack()
        }
    }
    BackHandler(s.examId!=null || s.busy, onBack=leave)

    val status = s.status
    val active = status?.isComplete == false
    val ids = status?.questionIds.orEmpty()
    val currentIndex = ids.indexOf(s.page?.question?.id)
    val answeredIndices = ids.mapIndexedNotNull { index, id ->
        index.takeIf { id.toString() in status?.answers.orEmpty() }
    }.toSet()
    val canNavigate = !s.busy && !s.finishPending && !s.storageFailed && !s.needsSync && s.draft == null &&
        (s.graceRemainingSeconds ?: 0) > 0
    var showMap by remember(status?.sessionId) { mutableStateOf(false) }
    if (showMap && active) LearningQuestionMapSheet(currentIndex, ids.size, answeredIndices, emptySet(), canNavigate,
        onDismiss = { showMap = false }, onChoose = { index -> vm.goto(ids[index]); showMap = false }, showFlags = false)
    val pageId = s.page?.question?.id
    val draft = s.draft
    val currentDraft = active && !s.draftConflict && draft != null &&
        draft.questionId == pageId && s.draftSessionId == status.sessionId
    val canSaveAnswer = active && draft != null && !s.busy && !s.storageFailed &&
        !s.finishPending && !s.needsSync && !s.draftConflict && s.draftSessionId == status.sessionId &&
        (s.graceRemainingSeconds ?: 0) > 0 && draft.questionId in ids
    val canFinish = active && !s.busy && !s.storageFailed && !s.needsSync &&
        (!s.finishPending || s.finishSessionId == status.sessionId) &&
        (s.draft == null || s.graceRemainingSeconds == 0L)
    val canReport = pageId != null && !s.busy && !s.storageFailed && !s.needsSync &&
        !s.finishPending && pageId !in s.reported
    var showTools by remember(status?.sessionId, active) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(AppLayoutTokens.pageInsets),
        verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
        if (active) {
            val grace = s.remainingSeconds == 0L && (s.graceRemainingSeconds ?: 0) > 0
            val seconds = if (grace) s.graceRemainingSeconds else s.remainingSeconds
            LearningSessionHeader(currentIndex, ids.size, answeredIndices.size,
                seconds = seconds?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt(),
                overtime = grace) {
                Box {
                    AppIconButton({ showTools = true }) {
                        Icon(Icons.Filled.MoreVert, stringResource(R.string.master_attempt_actions))
                    }
                    AppMenu(showTools, { showTools = false }) {
                        AppMenuItem(stringResource(R.string.finish), { showTools = false; confirmation = "finish" },
                            enabled = canFinish)
                        AppMenuItem(stringResource(R.string.refresh), { showTools = false; vm.refresh() },
                            enabled = !s.busy)
                        AppMenuItem(stringResource(R.string.master_report), { showTools = false; confirmation = "report" },
                            enabled = canReport)
                        s.exam?.id?.let { id -> onShare?.let { share ->
                            AppMenuItem(stringResource(R.string.link_share_exam), { showTools = false; share(id) }, enabled = !s.busy)
                        } }
                        if (currentDraft) AppMenuItem(stringResource(R.string.master_discard_draft),
                            { showTools = false; confirmation = "discard" }, enabled = !s.busy)
                    }
                }
            }
        }
        Box(Modifier.weight(1f)) {
        PullToRefresh(s.busy && s.examId == null, vm::refresh, enabled = !active && s.examId == null) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section)) {
        if (!active) {
            item {
                AppPageHeading(s.result?.examName?.takeIf { it.isNotBlank() } ?: s.exam?.name
                    ?: stringResource(R.string.master_exams_title), action = {
                    AppIconButton(vm::refresh, enabled = !s.busy) { Icon(Icons.Filled.Refresh, stringResource(R.string.refresh)) }
                })
                if (s.examId == null && onManage != null) {
                    AppOutlinedButton(onManage, enabled = !s.busy) { Text(stringResource(R.string.exam_author_manage)) }
                }
            }
            s.exam?.id?.let { id -> onShare?.let { share -> item {
                AppOutlinedButton({ share(id) }, enabled = !s.busy) { Text(stringResource(R.string.link_share_exam)) }
            } } }
        }
        if(s.busy && s.page == null) item { AppLoadingIndicator() }
        s.error?.let { item { ErrorState(throwable=it,onRetry=if(s.busy) null else vm::refresh) } }
        s.message?.takeUnless { it == R.string.saved && active && s.page?.savedAnswer != null && draft == null && !s.needsSync }
            ?.let { item { AppStatus(stringResource(it), kind = AppStatusKind.INFO) } }
        if (!requestHandled && s.examId != null && s.examId != initialExamId) item {
            Text(stringResource(R.string.notice_existing_exam))
        }
        if(s.storageFailed) item {
            AppStatus(stringResource(R.string.master_recovery_storage),
                modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite })
            AppOutlinedButton(vm::retryStorage,enabled=!s.busy) { Text(stringResource(R.string.retry)) }
            if(s.draft==null) AppDangerOutlinedButton({confirmation="discard-recovery"},enabled=!s.busy) {
                Text(stringResource(R.string.ux_discard_local_recovery))
            }
        }
        if(s.finishPending && s.status?.isComplete!=true) item {
            AppStatus(stringResource(R.string.master_finish_uncertain),
                modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite }, kind = AppStatusKind.WARNING)
        }
        if(s.restoredNavigation) item {
            Text(stringResource(R.string.master_restored_navigation),modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite })
            AppTextButton(vm::dismissRestorationNotice) { Text(stringResource(R.string.master_restoration_dismiss)) }
        }
        if(s.examId==null) {
            item {
                if(s.notices.isNotEmpty()) Text(stringResource(R.string.master_notices_count, com.mukhtabir.android.util.formatNumber(s.notices.size)))
                AppActionRow() {
                    listOf("all","active","scheduled","completed").forEach { filter ->
                        AppFilterChip(selected=s.statusFilter==filter,onClick={vm.filter(filter)},enabled=!s.busy,
                            label={Text(if(filter=="all") stringResource(R.string.master_list_all) else masterStatus(filter))})
                    }
                }
            }
            s.noticesError?.let { item { ErrorState(throwable=it,title=stringResource(R.string.master_notices_failed),onRetry=if(s.busy) null else vm::refresh) } }
            if(s.exams.none { s.statusFilter=="all" || it.status==s.statusFilter } && !s.busy && s.error==null) item { EmptyState(stringResource(R.string.master_empty)) }
            items(s.exams.filter { s.statusFilter=="all" || it.status==s.statusFilter },key={it.id}) { exam ->
                AppCard(Modifier.fillMaxWidth()) {
                    AppCardBody(dense = true) {
                        val needsNotice = exam.id in s.notices
                        MasterExamSummary(exam, notices = {
                            if (needsNotice) AppStatusChip(stringResource(R.string.master_ack_required), AppStatusKind.WARNING)
                        }, actions = {
                            val label = when {
                                needsNotice -> R.string.master_read_notice
                                exam.myAttempt?.isComplete == true -> R.string.master_result
                                exam.myAttempt != null -> R.string.master_resume
                                else -> R.string.master_open_exam
                            }
                            AppOutlinedButton({ vm.open(exam.id) }, enabled = !s.busy && !s.storageFailed) {
                                Text(stringResource(label))
                            }
                        })
                    }
                }
            }
        } else {
            s.exam?.let { exam ->
                if(s.status==null && s.result==null) {
                    item { MarkdownText(exam.description) }
                    if(exam.instructions.isNotBlank()) item { MarkdownText(exam.instructions) }
                    item { MasterExamSummary(exam, showName = false) }
                    item { Text(stringResource(R.string.master_time_rule)) }
                    if(!exam.hasAcknowledged) item {
                        AppButton(vm::acknowledge,enabled=!s.busy && !s.finishPending && !s.storageFailed && s.draft==null && !s.needsSync) { Text(stringResource(R.string.master_acknowledge)) }
                    } else item { Text(stringResource(R.string.master_acknowledged)) }
                    if(MasterExamsViewModel.canStart(exam)) item {
                        AppButton({confirmation="start"},enabled=!s.busy && !s.storageFailed && !s.needsSync && !s.finishPending && s.draft==null && exam.hasAcknowledged) { Text(stringResource(R.string.master_start)) }
                    }
                }
            }
                if (s.draft != null && !currentDraft) item {
                    if(s.draftConflict) {
                        AppStatus(stringResource(R.string.master_draft_conflict), kind = AppStatusKind.WARNING)
                        Text(stringResource(R.string.master_server_answer,vm.serverDraftAnswer()?.toString() ?: stringResource(R.string.none)))
                        AppButton(vm::rebaseDraft,enabled=!s.busy && !s.storageFailed && !s.needsSync && !s.finishPending && s.status?.sessionId==s.draftSessionId && (s.graceRemainingSeconds ?: 0)>0) {Text(stringResource(R.string.content_keep_draft))}
                    }
                    AppStatus(stringResource(R.string.master_unsaved), kind = AppStatusKind.WARNING)
                    s.draftPage?.let { draftPage ->
                        val pending=QuestionDto(id=draftPage.question.id,question=draftPage.question.text,choices=draftPage.question.choices,
                            translations=draftPage.question.translations,answersHidden=true).localizedForDisplay(readingLocale ?: java.util.Locale.getDefault().toLanguageTag())
                        Text(stringResource(R.string.master_pending_question, com.mukhtabir.android.util.formatNumber(draftPage.index+1)))
                        QuestionTextCard(pending.question)
                        pending.choices.getOrNull(s.draft!!.answer-1)?.let { MarkdownText(it) }
                    }
                    AppButton(vm::saveAnswer, enabled = canSaveAnswer) { Text(stringResource(R.string.master_save_answer)) }
                    AppOutlinedButton({confirmation="discard"},enabled=!s.busy) { Text(stringResource(R.string.master_discard_draft)) }
                }
            s.result?.let { result ->
                item { AppSectionHeading(stringResource(R.string.master_result)) }
                item {
                    LearningSaveStatus(LearningSaveState.SERVER)
                    LearningResultsSummary(result.correctCount, result.totalQuestions,
                        result.answeredCount, result.accuracy) {
                        AppMetricRow(stringResource(R.string.report_weighted_score),
                            com.mukhtabir.android.util.formatDecimal(result.weightedScore) + "%")
                        Text(stringResource(R.string.master_result_dates, formatLocalDateTime(result.startedAt),
                            result.finishedAt?.let(::formatLocalDateTime).orEmpty()))
                    }
                }
                if(result.isMakeup) item { Text(stringResource(R.string.master_makeup)) }
                if(result.forcedFinish) item { Text(stringResource(R.string.master_forced_finish)) }
            }
            if (s.storageFailed || s.needsSync || s.finishPending || s.draftConflict) item {
                LearningSaveStatus(LearningSaveState.REVIEW)
            }
            if(s.status?.isComplete==false) {
                if (s.remainingSeconds == 0L && (s.graceRemainingSeconds ?: 0) > 0) item {
                    Text(stringResource(R.string.master_grace_notice), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                if(s.needsSync) item { AppStatus(stringResource(R.string.master_sync_required), kind = AppStatusKind.WARNING) }
                s.page?.let { page ->
                    val question=QuestionDto(id=page.question.id,question=page.question.text,choices=page.question.choices,
                        translations=page.question.translations,case=page.question.case,answersHidden=true).localizedForDisplay(readingLocale ?: java.util.Locale.getDefault().toLanguageTag())
                    val canEdit=!s.busy && !s.finishPending && !s.storageFailed && !s.needsSync && !s.draftConflict && (s.graceRemainingSeconds ?: 0)>0 &&
                        (s.draft==null || s.draft?.questionId==page.question.id)
                    val displayDraft=s.draft?.takeIf { !s.draftConflict && it.questionId==page.question.id }
                    val selected=displayDraft?.answer ?: page.savedAnswer
                    item {
                        LearningQuestionReader(question.case, question.question, language = {
                            QuestionLanguageSelector(page.question.translations, page.question.choices.size, readingLocale,
                                { readingLocale = it }, hasCase = page.question.case?.stem?.isNotBlank() == true,
                                caseTranslations = page.question.case?.translations ?: kotlinx.serialization.json.JsonObject(emptyMap()))
                        }, media = { QuestionImage(page.question.imageUrl, images) })
                    }
                    item(key = "answer-choices") {
                        LearningQuestionChoices(question.choices) { number, choice ->
                            AnswerChoice(number = number, text = choice, selected = selected == number,
                                enabled = canEdit, neutralSelection = true, onClick = { vm.choose(number) })
                        }
                    }
                    item {
                        androidx.compose.runtime.key(page.question.id) {
                            ConfidenceSelector(displayDraft?.confidence ?: page.savedConfidence ?: 3,
                                vm::confidence, enabled = canEdit && selected != null,
                                hint = stringResource(R.string.confidence_default_help, com.mukhtabir.android.util.formatNumber(3)))
                        }
                    }
                    item {
                        if (currentDraft) AppStatus(stringResource(R.string.master_answer_pending), kind = AppStatusKind.WARNING)
                        else if (page.savedAnswer != null && s.draft == null && !s.needsSync) LearningSaveStatus(LearningSaveState.SERVER)
                        if (page.question.id in s.reported) Text(stringResource(R.string.master_report_attempted))
                    }
                }
            }
        }
        }
        }
        if (s.busy && s.page != null) AppLoadingIndicator(Modifier.align(Alignment.TopEnd), compact = true)
        }
        if (active) {
            val lastQuestion = currentIndex >= 0 && currentIndex == ids.lastIndex
            LearningSessionNavigation(
                onPrevious = { vm.move(-1) },
                previousEnabled = canNavigate && currentIndex > 0,
                onNext = {
                    when {
                        currentDraft -> vm.saveAnswer()
                        lastQuestion -> confirmation = "finish"
                        else -> vm.move(1)
                    }
                },
                nextEnabled = when {
                    currentDraft -> canSaveAnswer
                    lastQuestion -> canFinish
                    else -> canNavigate && currentIndex >= 0
                },
                nextLabel = stringResource(when {
                    currentDraft -> R.string.master_save_answer
                    lastQuestion -> R.string.finish
                    else -> R.string.next
                }),
                onQuestions = { showMap = true },
            )
        }
    }
    if (confirmation == "finish") LearningFinishSheet(
        title = stringResource(R.string.finish),
        onDismiss = { if (!s.busy) confirmation = null },
        confirmLabel = stringResource(R.string.finish_exam_action),
        canFinish = canFinish,
        onFinish = { confirmation = null; vm.finish() },
    ) { Text(stringResource(R.string.master_finish_confirm)) }
    confirmation?.takeUnless { it == "finish" }?.let { action ->
        AppConfirmationDialog(
            onDismissRequest={if(!s.busy) confirmation=null},
            title={Text(stringResource(when(action){"discard-recovery"->R.string.ux_discard_local_recovery;"start"->R.string.master_start;"report"->R.string.master_report;"discard"->R.string.master_discard_draft;else->R.string.back}))},
            text={if(action=="report") AppTextField(reportReason,{reportReason=it},label={Text(stringResource(R.string.master_report_reason))},modifier=Modifier.fillMaxWidth())
                else Text(stringResource(when(action){"discard-recovery"->R.string.master_recovery_discard;"start"->R.string.master_start_confirm;"discard"->R.string.master_discard_confirm;else->R.string.master_leave_confirm}))},
            confirmButton={AppConfirmationButton(
                destructive = action == "discard" || action == "discard-recovery", onClick = {
                confirmation=null
                when(action){"discard-recovery"->vm.discardUnreadableRecovery();"start"->vm.start();"report"->vm.flag(reportReason);"discard"->vm.discardDraft();else->vm.back()}
            },enabled=!s.busy){Text(stringResource(when(action){"discard-recovery"->R.string.ux_discard_local_recovery;"discard"->R.string.master_discard_draft;"start"->R.string.master_start;"report"->R.string.master_report;else->R.string.back_to_exams_action}))}},
            dismissButton={AppTextButton({confirmation=null},enabled=!s.busy){Text(stringResource(R.string.cancel))}},
        )
    }
}

@Composable
fun masterStatus(status: String): String = stringResource(when(status) {
    "active" -> R.string.master_status_active
    "scheduled" -> R.string.master_status_scheduled
    "completed" -> R.string.master_status_completed
    "cancelled" -> R.string.master_status_cancelled
    "draft" -> R.string.master_status_draft
    "published_to_bank" -> R.string.master_status_archived
    else -> R.string.master_status_unavailable
})

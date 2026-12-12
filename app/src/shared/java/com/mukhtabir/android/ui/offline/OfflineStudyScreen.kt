@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mukhtabir.android.ui.offline

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.core.LearnerStorage
import com.mukhtabir.android.data.remote.LearnerOffline
import com.mukhtabir.android.data.remote.localizedForDisplay
import com.mukhtabir.android.data.remote.summaryOnly
import com.mukhtabir.android.ui.components.*
import com.mukhtabir.android.ui.components.AppActionRow
import com.mukhtabir.android.ui.components.AppButton
import com.mukhtabir.android.ui.components.AppCard
import com.mukhtabir.android.ui.components.AppConfirmationDialog
import com.mukhtabir.android.ui.components.AppDangerOutlinedButton
import com.mukhtabir.android.ui.components.AppDangerTextButton
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppLoadingRow
import com.mukhtabir.android.ui.components.AppOutlinedButton
import com.mukhtabir.android.ui.components.AppProgressBar
import com.mukhtabir.android.ui.components.AppStatus
import com.mukhtabir.android.ui.components.AppTextButton
import com.mukhtabir.android.ui.components.AppTextField
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.components.ScreenBusyEffect
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import com.mukhtabir.android.ui.theme.AppTheme

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun OfflineStudyRoute(service: LearnerOffline,store: LearnerStorage,userId: Long,
    localOnly: Boolean,canSync: Boolean,maxQuestions: Int,initialIds: String = "",
    onBack: () -> Unit,onBusy: (Boolean) -> Unit = {}) {
    val vm: OfflineStudyViewModel=viewModel(key="offline-$userId-$localOnly-$canSync",
        factory=OfflineStudyViewModel.Factory(service,store,userId,localOnly,canSync,maxQuestions,initialIds))
    val s by vm.state.collectAsLifecycleState()
    var deleting by remember {mutableStateOf<String?>(null)}
    var leaving by remember {mutableStateOf(false)}
    var confirmBank by remember {mutableStateOf(false)}
    val row=s.current
    var managingDownloads by rememberSaveable(userId, localOnly, initialIds) {
        mutableStateOf(!localOnly && canSync && initialIds.isNotBlank())
    }
    val showDownloadManager = managingDownloads && !localOnly && row == null
    var renameOpen by remember(s.selected) { mutableStateOf(false) }
    var collectionTitle by remember(s.selected) { mutableStateOf("") }
    var renameSubmitted by remember(s.selected) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(row?.displayTitle, s.busy, s.storageFailed, s.pendingStorage) {
        if (renameSubmitted && !s.busy) {
            if (!s.storageFailed && !s.pendingStorage && row?.displayTitle == collectionTitle.trim()) renameOpen = false
            if (s.storageFailed || s.pendingStorage || row?.displayTitle == collectionTitle.trim()) renameSubmitted = false
        }
    }
    if (renameOpen && row != null) AppConfirmationDialog(onDismissRequest = { if (!s.busy && !renameSubmitted) renameOpen = false },
        title = { Text(stringResource(R.string.flow_rename)) },
        text = { Column {
            AppTextField(collectionTitle, { collectionTitle = it.take(120) }, label = { Text(stringResource(R.string.flow_local_title)) }, enabled = !s.busy)
            if (s.storageFailed || s.pendingStorage) {
                AppStatus(stringResource(R.string.offline_storage_error))
                AppTextButton(vm::retryStorage, enabled = !s.busy) { Text(stringResource(R.string.retry)) }
            }
        } },
        confirmButton = { AppTextButton({ renameSubmitted = vm.rename(collectionTitle) }, enabled = !renameSubmitted && collectionTitle.isNotBlank() && !s.busy && !s.storageFailed && !s.pendingStorage && row.pack.id !in s.syncingIds) { Text(stringResource(R.string.save)) } },
        dismissButton = { AppTextButton({ renameOpen = false }, enabled = !s.busy && !renameSubmitted) { Text(stringResource(R.string.cancel)) } })
    var downloadMode by rememberSaveable(userId, initialIds) {
        mutableStateOf(if (initialIds.isNotBlank()) OfflineDownloadMode.IDS else OfflineDownloadMode.WHOLE)
    }
    val focused = downloadMode == OfflineDownloadMode.FOCUSED
    val canDownload = !s.busy && !s.storageFailed && !s.pendingStorage && s.syncingIds.isEmpty()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var reviewToken by remember(s.selected) { mutableStateOf(0) }
    var reviewing by rememberSaveable(s.selected, row?.completionId) { mutableStateOf(false) }
    var reviewFilter by rememberSaveable(s.selected, row?.completionId) { mutableStateOf(ReviewFilter.ALL) }
    var confirmFinish by remember(s.selected) { mutableStateOf(false) }
    var showMap by remember(s.selected) { mutableStateOf(false) }
    if (showMap && row != null) LearningQuestionMapSheet(row.index, row.pack.questions.size,
        row.pack.questions.indices.filter { i -> row.answers.any { it.questionId == row.pack.questions[i].id } }.toSet(),
        row.flaggedIndices, !s.busy && !s.storageFailed, onDismiss = { showMap = false },
        onChoose = { target -> reviewFilter = ReviewFilter.ALL; vm.go(target - row.index); showMap = false })
    val visibleReview = row?.let { material -> material.pack.questions.indices.filter { i ->
        val question = material.pack.questions[i]
        val saved = material.answers.firstOrNull { it.questionId == question.id }
        if (reviewFilter == ReviewFilter.INCORRECT && question.correctAnswer == null) false
        else reviewFilter.includes(saved != null, saved?.answer == question.correctAnswer)
    } }.orEmpty()
    val shownIndex = if (row?.frozenTime != null && reviewing) row.index.takeIf { it in visibleReview } ?: visibleReview.firstOrNull()
        else row?.index
    val q = shownIndex?.let { row?.pack?.questions?.getOrNull(it) }
    androidx.compose.runtime.LaunchedEffect(s.selected, shownIndex, reviewToken, reviewing, reviewFilter, showDownloadManager) { listState.scrollToItem(0) }
    val showQuestion = row?.completionId != null && (row.frozenTime == null || reviewing)
    if (confirmFinish) LearningFinishSheet(
        title = stringResource(R.string.flow_final_review), onDismiss = { if (!s.busy) confirmFinish = false },
        confirmLabel = stringResource(R.string.finish_session_action), canFinish = !s.busy && !s.storageFailed,
        onFinish = { confirmFinish = false; vm.finish() },
    ) {
        Text(stringResource(R.string.ui_finish_offline))
        if (row != null) LearningQuestionMapContent(row.index, row.pack.questions.size,
            row.pack.questions.indices.filter { i -> row.answers.any { it.questionId == row.pack.questions[i].id } }.toSet(),
            row.flaggedIndices, !s.busy && !s.storageFailed) { target ->
                vm.go(target - row.index)
                confirmFinish = false
            }
    }
    var readingLocale by androidx.compose.runtime.saveable.rememberSaveable(userId, row?.completionId) { mutableStateOf<String?>(null) }
    var confidence by remember(row?.completionId,q?.id) {mutableStateOf(3)}
    val back: () -> Unit = {
        if (!s.busy) {
            when {
                s.selected != null -> vm.back()
                showDownloadManager -> managingDownloads = false
                s.pendingStorage -> leaving = true
                else -> onBack()
            }
        }
    }
    BackHandler(onBack=back)
    ScreenBusyEffect(s.busy || s.pendingStorage, onBusy)
    if(leaving) AppConfirmationDialog(onDismissRequest={leaving=false},title={Text(stringResource(R.string.leave_screen_action))},
        text={Text(stringResource(R.string.offline_leave_uncommitted))},
        confirmButton={AppTextButton({leaving=false;onBack()}) {Text(stringResource(R.string.leave_screen_action))}},
        dismissButton={AppTextButton({leaving=false}) {Text(stringResource(R.string.cancel))}})
    if(confirmBank) AppConfirmationDialog(onDismissRequest={confirmBank=false},
        title={Text(stringResource(if(focused) R.string.offline_scoped_download else R.string.offline_bank_download))},
        text={Text(stringResource(if(focused) R.string.offline_scoped_confirm else R.string.offline_bank_confirm))},
        confirmButton={AppTextButton({confirmBank=false;vm.downloadBank(wholeBank = !focused)},enabled=!s.busy && !s.storageFailed && s.bankAllowed) {Text(stringResource(if(focused) R.string.offline_scoped_download else R.string.offline_bank_download))}},
        dismissButton={AppTextButton({confirmBank=false}) {Text(stringResource(R.string.cancel))}})
    deleting?.let {id -> AppConfirmationDialog(onDismissRequest={deleting=null},
        title={Text(stringResource(R.string.ux_delete_download))},text={Text(stringResource(R.string.offline_delete_confirm))},
        confirmButton={AppDangerTextButton({vm.delete(id);deleting=null},enabled=s.canDelete) {Text(stringResource(R.string.ux_delete_download))}},
        dismissButton={AppTextButton({deleting=null}) {Text(stringResource(R.string.cancel))}})}
    val collectionTitleForDisplay = row?.displayTitle?.takeIf(String::isNotBlank)
        ?: row?.summaryOnly()?.summary?.title?.takeIf(String::isNotBlank)
        ?: stringResource(R.string.flow_collection)
    Scaffold(topBar = {
        Column {
        AppBackBar(when {
            row != null -> collectionTitleForDisplay
            showDownloadManager -> stringResource(R.string.offline_manage_downloads)
            else -> stringResource(R.string.offline_title)
        }, enabled = !s.busy, onBack = back)
        if (showQuestion && q != null && row != null) LearningSessionHeader(shownIndex, row.pack.questions.size, row.answers.size,
            tools = {
                if (row.frozenTime == null) AppIconButton({ vm.toggleFlag(shownIndex) }, enabled = !s.busy && !s.storageFailed && !s.pendingStorage) {
                    Icon(Icons.Filled.Flag, stringResource(if (shownIndex in row.flaggedIndices) R.string.flow_unflag else R.string.flow_flag))
                }
                if (row.frozenTime == null && row.answers.size == row.pack.questions.size) AppTextButton({ confirmFinish = true },
                enabled = !s.busy && !s.storageFailed) { Text(stringResource(R.string.finish)) } })
        }
    }, bottomBar = {
        if (showQuestion && q != null && row != null) {
            val i = shownIndex
            val position = visibleReview.indexOf(i)
            val last = if (row.frozenTime != null) position == visibleReview.lastIndex else i == row.pack.questions.lastIndex
            LearningSessionNavigation(onQuestions = { showMap = true },
                onPrevious = { vm.go((if (row.frozenTime != null) visibleReview[position - 1] else i - 1) - row.index) },
                previousEnabled = !s.busy && !s.storageFailed && if (row.frozenTime != null) position > 0 else i > 0,
                nextEnabled = !s.busy && !s.storageFailed && (!last || row.frozenTime != null || row.answers.size == row.pack.questions.size),
                nextLabel = stringResource(if (!last) R.string.next else if (row.frozenTime != null) R.string.results else R.string.finish),
                onNext = { if (last) { if (row.frozenTime != null) reviewing = false else confirmFinish = true }
                    else vm.go((if (row.frozenTime != null) visibleReview[position + 1] else i + 1) - row.index) })
        }
    }) { insets ->
    Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).padding(AppLayoutTokens.pageInsets)) {
    LazyColumn(Modifier.fillMaxSize(),state=listState,verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section)) {
        if (showDownloadManager) item { Text(stringResource(R.string.offline_hint)) }
        if(s.busy && !showQuestion) item {AppLoadingIndicator()}
        val showSaveStatus = row != null &&
            (row.frozenTime != null || row.pack.id in s.syncingIds || s.syncErrors[row.pack.id] != null)
        val message = s.message.takeUnless { it == R.string.offline_synced && row?.result != null }
        if (s.error != null || message != null || s.validation != null || showSaveStatus) item(key = "feedback") {
            Column(verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.tightGap)) {
                if (showSaveStatus && row != null) {
                    LearningSaveStatus(when {
                        row.pack.id in s.syncingIds -> LearningSaveState.SYNCING
                        s.syncErrors[row.pack.id] != null -> LearningSaveState.REVIEW
                        row.result != null -> LearningSaveState.SERVER
                        else -> LearningSaveState.WAITING
                    }, detail = stringResource(when {
                        row.pack.id in s.syncingIds -> R.string.quiz_syncing
                        s.syncErrors[row.pack.id] != null -> R.string.ui_needs_review
                        row.result != null -> R.string.offline_synced
                        else -> R.string.offline_ready
                    }))
                    s.syncErrors[row.pack.id]?.let { AppRecoveryPanel(throwable = it) }
                }
                s.error?.let { ErrorState(throwable = it) }
                message?.let { AppSaveStatus(stringResource(it)) }
                s.validation?.let { AppSaveStatus(stringResource(it), failed = true) }
            }
        }
        if(s.storageFailed) item {
            AppRecoveryPanel(
                message=stringResource(R.string.offline_storage_error),onRetry=vm::retryStorage,retryEnabled=!s.busy)
        }
        if (showDownloadManager) {
            s.bank?.let { progress -> item {
                AppCard(Modifier.fillMaxWidth()) {
                    AppCardBody {
                        val label = stringResource(R.string.offline_bank_progress,
                            com.mukhtabir.android.util.formatNumber(progress.downloaded),
                            com.mukhtabir.android.util.formatNumber(progress.total),
                            com.mukhtabir.android.util.formatNumber(progress.excluded))
                        AppStatusChip(stringResource(when {
                            progress.complete -> R.string.offline_bank_completed
                            s.bankDownloading -> R.string.offline_bank_running
                            else -> R.string.offline_bank_paused
                        }), if (progress.complete) AppStatusKind.SUCCESS else AppStatusKind.INFO)
                        Text(label)
                        AppProgressBar((progress.downloaded + progress.excluded).toFloat() / progress.total.coerceAtLeast(1),
                            Modifier.fillMaxWidth(), label = label)
                        if (progress.complete && progress.downloaded + progress.excluded != progress.total) {
                            AppStatus(stringResource(R.string.offline_bank_changed), kind = AppStatusKind.WARNING)
                        }
                        AppActionRow {
                            if (s.bankDownloading) AppOutlinedButton(vm::pauseBank) { Text(stringResource(R.string.offline_bank_pause)) }
                            else if (s.bankAllowed && !progress.complete) AppButton({ vm.downloadBank() }, enabled = canDownload) {
                                Text(stringResource(R.string.offline_bank_resume))
                            }
                            if (!progress.complete && !s.bankDownloading) AppDangerOutlinedButton(vm::resetBank, enabled = canDownload) {
                                Text(stringResource(R.string.offline_reset_download))
                            }
                        }
                    }
                }
            } }
            item {
                val choices = buildList {
                    if (s.bankAllowed) {
                        add(OfflineDownloadMode.WHOLE to stringResource(R.string.offline_mode_whole))
                        add(OfflineDownloadMode.FOCUSED to stringResource(R.string.offline_mode_focused))
                    }
                    if (canSync) add(OfflineDownloadMode.IDS to stringResource(R.string.offline_mode_ids))
                }
                val mode = downloadMode.takeIf { requested -> choices.any { it.first == requested } } ?: choices.firstOrNull()?.first
                if (mode != null) AppModeSelector(choices, mode, { downloadMode = it }, enabled = !s.busy)
                if (!s.bankAllowed) {
                    Text(stringResource(R.string.offline_bank_permission_required))
                    AppTextButton(vm::refreshDownloadPermission, enabled = !s.busy && !s.pendingStorage) {
                        Text(stringResource(R.string.offline_bank_refresh_permission))
                    }
                }
                if (mode != null) AppCheckboxRow(stringResource(R.string.offline_include_images),
                    checked = s.bank?.takeIf { !it.complete }?.includeImages ?: s.includeImages,
                    onCheckedChange = vm::includeImages, enabled = !s.busy && s.bank?.complete != false)
                when (mode) {
                    OfflineDownloadMode.WHOLE -> Text(stringResource(R.string.offline_bank_hint))
                    OfflineDownloadMode.FOCUSED -> {
                        Text(stringResource(R.string.offline_mode_focused_hint))
                        Text(stringResource(R.string.quiz_filter_matching), style = MaterialTheme.typography.bodySmall)
                        s.filterError?.let { ErrorState(throwable = it, onRetry = if (s.busy) null else vm::refreshDownloadPermission) }
                        s.filterOptions?.takeIf { s.filterError == null }?.let { options ->
                            val selection = s.bank?.takeIf { !it.complete }?.selection ?: s.selection
                            val editable = canDownload && s.bank?.complete != false
                            AppChoicePickerRow(stringResource(R.string.select_source_book),
                                listOf("" to stringResource(R.string.quiz_no_book_restriction)) + options.books.map { it.name to it.name },
                                setOf(selection.book.orEmpty()), { vm.selectBook(it.takeIf(String::isNotBlank)) }, enabled = editable)
                            AppChoicePickerRow(stringResource(R.string.select_categories), options.categories.map { it.id to it.name },
                                selection.categories.toSet(), vm::toggleCategory, singleChoice = false, enabled = editable)
                            AppChoicePickerRow(stringResource(R.string.ux_tags_any), options.tags.map { it.name to it.name },
                                selection.tags.toSet(), vm::toggleTag, singleChoice = false, enabled = editable)
                        }
                    }
                    OfflineDownloadMode.IDS -> {
                        AppTextField(s.ids, vm::ids, label = { Text(stringResource(R.string.offline_ids)) },
                            enabled = !s.busy, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.offline_limits, com.mukhtabir.android.util.formatNumber(maxQuestions.coerceAtMost(200))))
                    }
                    null -> Unit
                }
                if (mode != null) {
                    val bankReady = s.bank?.complete != false && s.bankAllowed &&
                        (mode != OfflineDownloadMode.FOCUSED || (s.filterError == null && s.filterOptions != null &&
                            s.selection != com.mukhtabir.android.data.remote.OfflineSelection()))
                    AppButton({
                        if (mode == OfflineDownloadMode.IDS) vm.download()
                        else {
                            downloadMode = mode
                            confirmBank = true
                        }
                    }, modifier = Modifier.fillMaxWidth(), enabled = canDownload && (mode == OfflineDownloadMode.IDS || bankReady)) {
                        AppButtonIcon(Icons.Filled.Download)
                        Text(stringResource(R.string.offline_download))
                    }
                }
            }
        } else if (row == null) {
            item {
                AppPageHeading(stringResource(R.string.offline_saved_packs), action = {
                    if (!localOnly) AppTextButton({ managingDownloads = true }, enabled = !s.busy) {
                        Text(stringResource(R.string.offline_manage_downloads))
                    }
                })
                if (s.bankDownloading) AppLoadingRow(stringResource(R.string.offline_bank_running))
            }
            if (s.materials.isEmpty() && !s.busy && !s.storageFailed && s.error == null) item {
                EmptyState(stringResource(R.string.offline_empty), icon = Icons.Filled.Download,
                    actionLabel = if (localOnly) null else stringResource(R.string.offline_manage_downloads),
                    onAction = if (localOnly) null else ({ managingDownloads = true }), prominent = true)
            }
            s.materials.forEach {material -> item(key=material.pack.id) {
                AppCard(Modifier.fillMaxWidth()) {Column(Modifier.padding(AppLayoutTokens.denseCardInsets),verticalArrangement=Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                    val summary = material.summary ?: material.summaryOnly().summary
                    Text(summary?.title?.takeIf(String::isNotBlank) ?: stringResource(R.string.flow_collection), style = MaterialTheme.typography.titleMedium)
                    if (summary?.sources.isNullOrEmpty()) Text(stringResource(R.string.flow_source_unknown), style = MaterialTheme.typography.bodySmall)
                    else AppMetadataRow(summary?.sources.orEmpty(), separated = true)
                    Text(summary?.lastStudiedAt?.let { stringResource(R.string.flow_last_studied,
                        com.mukhtabir.android.util.formatLocalDateTime(it)) } ?: stringResource(if ((summary?.answeredCount ?: material.answers.size) > 0 || material.completionId != null)
                        R.string.flow_studied_date_unknown else R.string.flow_not_studied), style = MaterialTheme.typography.bodySmall)
                    val total = summary?.questionCount ?: material.pack.questions.size
                    val done = summary?.answeredCount ?: material.answers.size
                    val count = stringResource(R.string.offline_progress_short,
                        com.mukhtabir.android.util.formatNumber(done), com.mukhtabir.android.util.formatNumber(total))
                    Text(count, style = MaterialTheme.typography.bodySmall)
                    AppProgressBar(if (total > 0) done.toFloat() / total else 0f, Modifier.fillMaxWidth(), label = count)
                    val finished = summary?.finished == true || material.frozenTime != null
                    val synced = summary?.synced == true || material.result != null
                    val pendingUpload = finished && !synced && !localOnly && canSync
                    if (material.pack.id in s.syncingIds || s.syncErrors[material.pack.id] != null || finished) {
                        val status = when {
                            material.pack.id in s.syncingIds -> R.string.quiz_syncing to AppStatusKind.INFO
                            s.syncErrors[material.pack.id] != null -> R.string.quiz_sync_failed to AppStatusKind.WARNING
                            synced -> R.string.offline_synced to AppStatusKind.SUCCESS
                            else -> R.string.offline_ready to AppStatusKind.WARNING
                        }
                        AppStatusChip(stringResource(status.first), status.second)
                    }
                    val action: @Composable () -> Unit = {
                        Text(stringResource(when {
                            pendingUpload -> R.string.offline_review_upload
                            finished -> R.string.results
                            summary?.started == true || material.completionId != null || done > 0 -> R.string.quiz_continue_session
                            else -> R.string.offline_open
                        }))
                    }
                    val open = { vm.open(material.pack.id) }
                    if (pendingUpload) AppButton(open, enabled = !s.busy && !s.pendingStorage) { action() }
                    else AppOutlinedButton(open, enabled = !s.busy && !s.pendingStorage) { action() }
                    s.syncErrors[material.pack.id]?.let { AppRecoveryPanel(throwable = it) }
                } }
            } }
            item {
                AppSection(stringResource(R.string.help_title), composeCollapsedContent = false) {
                    Text(stringResource(R.string.offline_hint))
                }
            }
        } else {
            item {
                AppMetadataRow(row.summaryOnly().summary?.sources.orEmpty())
                AppTextButton({ collectionTitle = row.displayTitle.orEmpty(); renameOpen = true },
                    enabled = !s.busy && !s.storageFailed && !s.pendingStorage && row.pack.id !in s.syncingIds) { Text(stringResource(R.string.flow_rename)) }
            }
            if(!localOnly && canSync) item {
                AppOutlinedButton(vm::refreshPack,enabled=!s.busy && !s.storageFailed && s.syncingIds.isEmpty()) {
                    Text(stringResource(R.string.offline_check_updates))
                }
            }
            if(row.completionId==null) item {AppButton(vm::start,enabled=!s.busy && !s.storageFailed) {Text(stringResource(R.string.offline_start))}}
            if (row.frozenTime != null && reviewing) item {
                ResultReviewFilters(reviewFilter, { reviewFilter = it }, visibleReview.size, row.pack.questions.size)
                AppOutlinedButton({ reviewing = false }) { Text(stringResource(R.string.results)) }
            }
            if(q!=null && showQuestion) {
                val display=q.localizedForDisplay(readingLocale ?: java.util.Locale.getDefault().toLanguageTag())
                val saved=row.answers.firstOrNull {it.questionId==q.id}
                item {
                    LearningQuestionReader(display.case, display.question, language = {
                        QuestionLanguageSelector(q.translations, q.choices.size, readingLocale, { readingLocale = it },
                            hasCase = q.case?.stem?.isNotBlank() == true,
                            caseTranslations = q.case?.translations ?: kotlinx.serialization.json.JsonObject(emptyMap()),
                            explanationAvailable = saved != null && !q.explanation.isNullOrBlank(),
                            explanationTranslated = !display.explanation.isNullOrBlank())
                    }, media = {
                        val image = row.pack.images[q.id.toString()]
                        if (image != null) QuestionImage(url = null, downloadedImage = image)
                        else if (q.id in row.pack.imageQuestionIds) {
                            Text(stringResource(R.string.offline_image_omitted), style = MaterialTheme.typography.bodySmall)
                        }
                    })
                }
                if(saved==null && row.frozenTime==null) item {
                    androidx.compose.runtime.key(q.id) {
                        ConfidenceSelector(confidence, { confidence = it }, enabled = !s.busy && !s.storageFailed,
                            hint = stringResource(R.string.offline_answer_hint) + " " +
                                stringResource(R.string.confidence_default_help, com.mukhtabir.android.util.formatNumber(3)))
                    }
                }
                if (reviewing && saved == null) item { AppSaveStatus(stringResource(R.string.unanswered)) }
                item(key="answer-choices-${q.id}") {
                    LearningQuestionChoices(display.choices) { number, choice ->
                    AnswerChoice(number=number,text=choice,
                        selected=saved?.answer==number, onClick={vm.answer(number,confidence)},
                        answerCorrect=if(q.correctAnswer==null || (saved==null && !(reviewing && row.frozenTime!=null))) null else when(number) {
                            q.correctAnswer -> true
                            saved?.answer -> false
                            else -> null
                        },
                        enabled=saved==null && row.frozenTime==null && !s.busy && !s.storageFailed,
                        interactiveText=row.frozenTime!=null, reviewMode=reviewing && row.frozenTime!=null)
                    }
                }
                item { BilingualQuestionComparison(q, choicesVisible = true, explanationVisible = saved != null || row.frozenTime != null) }
                if(saved!=null) item {
                    display.explanation?.takeIf {it.isNotBlank()}?.let {ExplanationCard(it, title=stringResource(R.string.explanation))}
                }
            }
            if(row.frozenTime!=null && !reviewing) item {
                val correct=row.answers.count {answer -> row.pack.questions.any {it.id==answer.questionId && it.correctAnswer==answer.answer}}
                LearningResultsSummary(row.result?.correctCount ?: correct, row.result?.totalQuestions ?: row.pack.questions.size,
                    row.result?.answeredCount ?: row.answers.size, row.result?.accuracy)
                if (row.pack.questions.any { it.correctAnswer == null }) Text(stringResource(R.string.ui_review_unknown))
                Text(stringResource(R.string.offline_review_hint))
                AppOutlinedButton({ reviewing = true; reviewFilter = ReviewFilter.ALL; vm.review(); reviewToken += 1 },enabled=!s.busy && !s.storageFailed) {Text(stringResource(R.string.offline_review))}
                if(!localOnly && canSync && row.result==null) {
                    Text(stringResource(R.string.offline_sync_hint))
                    AppButton(vm::sync,enabled=!s.busy && !s.storageFailed && row.pack.id !in s.syncingIds) {Text(stringResource(R.string.offline_sync))}
                }
                if(row.result!=null) AppOutlinedButton(vm::restart,enabled=!s.busy && !s.storageFailed) {Text(stringResource(R.string.offline_again))}
            }
            item {AppDangerOutlinedButton({deleting=row.pack.id},enabled=s.canDelete && row.pack.id !in s.syncingIds) {Text(stringResource(R.string.ux_delete_download))}}
        }
    }
    if (s.busy && showQuestion) {
        AppLoadingIndicator(Modifier.align(Alignment.TopEnd), compact = true)
    }
    }
    }
}

private enum class OfflineDownloadMode { WHOLE, FOCUSED, IDS }

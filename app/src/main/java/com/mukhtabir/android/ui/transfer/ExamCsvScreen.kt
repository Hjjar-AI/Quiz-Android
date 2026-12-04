package com.mukhtabir.android.ui.transfer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.selection.selectableGroup
import com.mukhtabir.android.R
import com.mukhtabir.android.data.remote.MasterExamDto
import com.mukhtabir.android.data.remote.MasterExamService
import com.mukhtabir.android.data.remote.QuestionService
import com.mukhtabir.android.data.remote.TransferService
import com.mukhtabir.android.data.remote.UserDto
import com.mukhtabir.android.data.remote.canExportExamResults
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppOutlinedButton
import com.mukhtabir.android.ui.components.AppPageHeading
import com.mukhtabir.android.ui.components.AppTextField
import com.mukhtabir.android.ui.components.BlockedBackHandler
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.components.ExportArtifactActions
import com.mukhtabir.android.ui.components.ScreenBusyEffect
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import com.mukhtabir.android.ui.components.AppActionRow
import com.mukhtabir.android.ui.components.AppRadioRow
import com.mukhtabir.android.ui.components.AppStatus
import com.mukhtabir.android.ui.components.EmptyState
import com.mukhtabir.android.ui.theme.AppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ExamCsvRoute(service: TransferService, questions: QuestionService, exams: MasterExamService, user: UserDto,
    onBusyChanged: (Boolean) -> Unit, initialExamId: Long? = null) {
    if (!canExportExamResults(user)) { Text(stringResource(R.string.error_forbidden)); return }
    val context = LocalContext.current
    val vm: TransferViewModel = viewModel(key = "exam-csv-${user.id}", factory = TransferViewModel.Factory(service, questions, user, context))
    val s by vm.state.collectAsLifecycleState()
    var id by remember { mutableStateOf(initialExamId?.toString().orEmpty()) }
    var rows by remember { mutableStateOf(emptyList<MasterExamDto>()) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var reload by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var loaded by remember(user.id) { mutableStateOf(false) }
    var shareFailed by remember { mutableStateOf(false) }
    LaunchedEffect(user.id, reload) {
        loading = true
        try {
            val response = exams.list()
            ensureActive()
            rows = response.items
            loaded = true
            error = null
        }
        catch (cancel: CancellationException) { throw cancel }
        catch (failure: Exception) { ensureActive(); error = failure }
        finally { loading = false }
    }
    BlockedBackHandler(enabled = s.busy)
    ScreenBusyEffect(s.busy, onBusyChanged)
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { if (it != null) vm.save(it) }
    val chosen = id.trim().toLongOrNull()?.takeIf { it > 0 }
    val selectedExam = rows.firstOrNull { it.id == chosen }
    LazyColumn(Modifier.fillMaxSize().selectableGroup(), contentPadding = AppLayoutTokens.pageInsets,
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section)) {
        item {
            AppPageHeading(stringResource(R.string.transfer_exam_csv))
            if (loading || s.busy) AppLoadingIndicator()
            error?.let { ErrorState(throwable = it, onRetry = if (loading || s.busy) null else ({ reload += 1 })) }
            s.error?.let { ErrorState(throwable = it) }
            s.message?.let { Text(stringResource(it)) }
            Text(stringResource(R.string.transfer_exam_scope))
            AppTextField(id, { id = it }, enabled = !s.busy, modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.transfer_exam_id)) },
                supportingText = { selectedExam?.let { Text(it.name) } })
            AppActionRow {
                AppOutlinedButton({ chosen?.let { vm.exportExam(it, "summary", exams) } }, enabled = chosen != null && !s.busy) {
                    Text(stringResource(R.string.transfer_summary_csv))
                }
                AppOutlinedButton({ chosen?.let { vm.exportExam(it, "matrix", exams) } }, enabled = chosen != null && !s.busy) {
                    Text(stringResource(R.string.transfer_matrix_csv))
                }
            }
            s.download?.let { info ->
                ExportArtifactActions(info.filename, "text/csv", s.savedUri, enabled = !s.busy,
                    onSave = { save.launch(info.filename) }, onShareFailed = { shareFailed = true })
            }
            if (shareFailed) AppStatus(stringResource(R.string.transfer_share_error))
        }
        if (loaded && !loading && error == null && rows.isEmpty()) {
            item { EmptyState(stringResource(R.string.no_items)) }
        }
        items(rows, key = { it.id }) { exam ->
            AppRadioRow(exam.name, selected = chosen == exam.id, onClick = { id = exam.id.toString() }, enabled = !s.busy)
        }
    }
}

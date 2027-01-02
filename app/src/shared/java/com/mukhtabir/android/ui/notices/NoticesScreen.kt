package com.mukhtabir.android.ui.notices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mukhtabir.android.data.remote.LearnerNotices
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.ui.components.AppCard
import com.mukhtabir.android.ui.components.AppCardBody
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppOutlinedButton
import com.mukhtabir.android.ui.components.AppPageHeading
import com.mukhtabir.android.ui.components.EmptyState
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.components.PullToRefresh
import com.mukhtabir.android.ui.components.RefreshOnResume
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import com.mukhtabir.android.ui.masterexams.MasterExamSummary
import com.mukhtabir.android.ui.theme.AppTheme

@Composable
fun NoticesRoute(service: LearnerNotices, userId: Long, onOpenExam: (Long) -> Unit,
    reminder: (@Composable () -> Unit)? = null) {
    val vm: NoticesViewModel = viewModel(key = "notices-$userId", factory = NoticesViewModel.Factory(service))
    val state by vm.state.collectAsLifecycleState()
    RefreshOnResume(vm::refresh)
    PullToRefresh(state.busy, vm::refresh) {
        LazyColumn(Modifier.fillMaxSize().padding(AppLayoutTokens.pageInsets),
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section)) {
            item { AppPageHeading(stringResource(R.string.notices_title)) }
            reminder?.let { content -> item { content() } }
            item { Text(stringResource(R.string.notices_hint)) }
            item { AppOutlinedButton(vm::refresh, enabled = !state.busy) { Text(stringResource(R.string.refresh)) } }
            if (state.busy) item { AppLoadingIndicator() }
            state.error?.let { item { ErrorState(throwable = it, onRetry = if (state.busy) null else vm::refresh) } }
            if (state.loaded && !state.busy && state.error == null && state.items.isEmpty()) {
                item { EmptyState(stringResource(R.string.notices_empty)) }
            }
            items(state.items, key = { it.id }) { exam ->
                AppCard(Modifier.fillMaxWidth()) {
                    AppCardBody {
                        MasterExamSummary(exam, actions = {
                            AppOutlinedButton({ onOpenExam(exam.id) }, enabled = !state.busy) {
                                Text(stringResource(R.string.notice_open_exam))
                            }
                        })
                    }
                }
            }
        }
    }
}

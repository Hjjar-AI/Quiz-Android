package com.mukhtabir.android.ui.masterexams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.mukhtabir.android.R
import com.mukhtabir.android.data.remote.MasterExamDto
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppStatusChip
import com.mukhtabir.android.ui.components.AppStatusKind
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import com.mukhtabir.android.util.formatLocalDateTime
import com.mukhtabir.android.util.formatNumber

/** Shared summary body; clickable containers, capabilities and learner notices are caller-owned. */
@Composable
internal fun MasterExamSummary(exam: MasterExamDto, showName: Boolean = true,
    notices: @Composable ColumnScope.() -> Unit = {},
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
        if (showName) Text(exam.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        AppStatusChip(masterStatus(exam.status), when (exam.status) {
            "active" -> AppStatusKind.INFO
            "completed" -> AppStatusKind.SUCCESS
            else -> null
        })
        notices()
        Text(stringResource(R.string.master_summary, formatNumber(exam.questionCount), formatNumber(exam.durationMinutes)))
        Text(stringResource(R.string.master_window, formatLocalDateTime(exam.opensAt), formatLocalDateTime(exam.closesAt)))
        if (exam.status == "active") {
            val minutes = runCatching {
                val duration = Duration.between(Instant.now(), OffsetDateTime.parse(exam.closesAt).toInstant())
                if (duration.isNegative || duration.isZero) 0L else duration.toMinutes() + 1L
            }.getOrNull()
            if (minutes != null && minutes in 1L..120L) {
                Text(stringResource(R.string.master_closes_soon, formatNumber(minutes)),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        actions()
    }
}

package com.mukhtabir.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.mukhtabir.android.shared.R

/** A bounded lookup surface. Search drafts, result freshness and selection authority stay upstream. */
@Composable
fun AppSearchPicker(title: String, onDismiss: () -> Unit, query: String,
    onQueryChange: (String) -> Unit, onSearch: () -> Unit,
    queryEnabled: Boolean, searchEnabled: Boolean, loading: Boolean,
    error: Throwable?, onRetry: (() -> Unit)?,
    confirmButton: @Composable () -> Unit, dismissButton: (@Composable () -> Unit)? = null,
    beforeSearch: @Composable () -> Unit = {}, status: @Composable () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit) {
    AppConfirmationDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            LazyColumn(Modifier.heightIn(max = AppLayoutTokens.pickerMaxHeight),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                item {
                    beforeSearch()
                    AppSearchRow(field = { modifier ->
                        AppTextField(query, onQueryChange, enabled = queryEnabled, singleLine = true,
                            label = { Text(stringResource(R.string.search)) }, modifier = modifier)
                    }, action = {
                        AppOutlinedButton(onSearch, enabled = searchEnabled) { Text(stringResource(R.string.search)) }
                    })
                    if (loading) AppLoadingIndicator()
                    error?.let { ErrorState(throwable = it, onRetry = onRetry,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                    status()
                }
                content()
            }
        }, confirmButton = confirmButton, dismissButton = dismissButton)
}

/** Displays the selection and opens the common searchable picker for local choices. */
@Composable
fun <T : Any> AppChoicePickerRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: Set<T>,
    onSelect: (T) -> Unit,
    singleChoice: Boolean = true,
    enabled: Boolean = true,
    emptyValue: String = stringResource(R.string.difficulty_any),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val value = when {
        singleChoice -> options.firstOrNull { it.first in selected }?.second ?: emptyValue
        selected.isEmpty() -> emptyValue
        else -> stringResource(R.string.ui_selected_count, com.mukhtabir.android.util.formatNumber(selected.size))
    }
    AppNavRow(title, { open = true }, supportingText = value, enabled = enabled && options.isNotEmpty())
    if (open) {
        var query by rememberSaveable { mutableStateOf("") }
        val search = query.trim()
        var positionedSearch by rememberSaveable { mutableStateOf(search) }
        val listState = rememberLazyListState()
        AppSearchPicker(
            title = title, onDismiss = { open = false }, query = query,
            onQueryChange = { query = it }, onSearch = { query = query.trim() },
            queryEnabled = enabled, searchEnabled = enabled, loading = false, error = null, onRetry = null,
            confirmButton = { AppTextButton({ open = false }) { Text(stringResource(R.string.done)) } },
            listState = listState,
        ) {
            val filter = query.trim()
            val matches = options.filter { (_, label) -> label.contains(filter, ignoreCase = true) }
            if (matches.isEmpty()) item { EmptyState(stringResource(R.string.no_items)) }
            items(matches, key = { (id, _) -> id }) { (id, label) ->
                if (singleChoice) AppRadioRow(label, id in selected, {
                    if (enabled) {
                        onSelect(id)
                        open = false
                    }
                }, enabled = enabled)
                else AppCheckboxRow(label, id in selected, { onSelect(id) }, enabled = enabled)
            }
        }
        // Start each result set at the search field and measure it with the current options.
        LaunchedEffect(search) {
            if (positionedSearch != search) {
                listState.scrollToItem(0)
                positionedSearch = search
            }
        }
    }
}

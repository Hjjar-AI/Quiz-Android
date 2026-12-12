package com.mukhtabir.android.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

/** Keep each learner section's scroll and filters when switching to its sibling. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnerSectionSwitcher(
    @StringRes first: Int,
    @StringRes second: Int,
    initiallySecond: Boolean = false,
    content: @Composable (Boolean) -> Unit,
) {
    var showSecond by rememberSaveable(initiallySecond) { mutableStateOf(initiallySecond) }
    val sections = rememberSaveableStateHolder()
    Column(Modifier.fillMaxSize()) {
        AppModeSelector(listOf(false to stringResource(first), true to stringResource(second)),
            showSecond, { showSecond = it }, Modifier.padding(AppLayoutTokens.pageInsets))
        sections.SaveableStateProvider(showSecond) { content(showSecond) }
    }
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun <T> AppModeSelector(
    options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
) {
    AppActionRow(modifier.selectableGroup()) {
        options.forEach { (mode, label) ->
            AppFilterChip(selected == mode, { onSelect(mode) }, label = { Text(label) },
                enabled = enabled, modifier = Modifier.semantics { role = Role.RadioButton })
        }
    }
}

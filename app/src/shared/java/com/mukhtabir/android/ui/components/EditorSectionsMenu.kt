package com.mukhtabir.android.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.mukhtabir.android.shared.R

@Composable
fun EditorSectionsMenu(sections: List<Int>, enabled: Boolean, onSelect: (Int) -> Unit) {
    var open by remember(enabled) { mutableStateOf(false) }
    Box {
        AppOutlinedButton({ open = true }, enabled = enabled) { Text(stringResource(R.string.editor_sections)) }
        AppMenu(open, { open = false }) {
            sections.forEach { section ->
                AppMenuItem(stringResource(section), { open = false; onSelect(section) })
            }
        }
    }
}

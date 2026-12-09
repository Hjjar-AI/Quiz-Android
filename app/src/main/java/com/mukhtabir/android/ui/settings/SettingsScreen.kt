package com.mukhtabir.android.ui.settings

import android.app.Activity
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mukhtabir.android.R
import com.mukhtabir.android.core.AppPreferences
import com.mukhtabir.android.core.ImportedServerFile
import com.mukhtabir.android.ui.components.AppOutlinedButton
import com.mukhtabir.android.ui.components.AppSection
import com.mukhtabir.android.ui.components.AppSectionHeading
import com.mukhtabir.android.util.formatNumber

@Composable
fun SettingsRoute(
    preferences: AppPreferences,
    serverUrl: String,
    serverAddressHidden: Boolean,
    onChangeServer: (() -> Unit)?,
    savedServerFiles: List<ImportedServerFile> = emptyList(),
    activeFileSlot: Int? = null,
    onSelectServerFile: ((Int) -> Unit)? = null,
) {
    val context = LocalContext.current
    LearnerSettings(preferences, onLanguageChanged = { code ->
        preferences.setLanguage(code)
        (context as? Activity)?.recreate()
    }) {
        AppSection(stringResource(R.string.server_address), subtitle = stringResource(if (serverAddressHidden) R.string.server_file_selected else R.string.ui_manual_connection)) {
            if (serverAddressHidden) Text(stringResource(R.string.server_file_selected), style = MaterialTheme.typography.bodyMedium)
            else SelectionContainer { Text(serverUrl, style = MaterialTheme.typography.bodyMedium) }
            Text(stringResource(R.string.server_saved_files_hint))
            savedServerFiles.forEach { file ->
                AppSectionHeading(stringResource(R.string.server_saved_file_number, formatNumber(file.slot)))
                if (serverAddressHidden && activeFileSlot == file.slot) Text(stringResource(R.string.server_saved_file_current))
                onSelectServerFile?.let { select ->
                    AppOutlinedButton({ select(file.slot) }) {
                        Text(stringResource(R.string.server_use_saved_file, formatNumber(file.slot)))
                    }
                }
            }
            onChangeServer?.let { change ->
                AppOutlinedButton(change) { Text(stringResource(R.string.server_change)) }
            }
        }
    }
}

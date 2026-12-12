package com.mukhtabir.android.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mukhtabir.android.R
import com.mukhtabir.android.core.userMessage
import com.mukhtabir.android.ui.components.AppActionRow
import com.mukhtabir.android.ui.components.AppButton
import com.mukhtabir.android.ui.components.AppDivider
import com.mukhtabir.android.ui.components.AppLaunchLayout
import com.mukhtabir.android.ui.components.AppCard
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppLoadingIndicator
import com.mukhtabir.android.ui.components.AppPasswordField
import com.mukhtabir.android.ui.components.AppStatus
import com.mukhtabir.android.ui.components.AppTextButton
import com.mukhtabir.android.ui.components.AppTextField

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    state: AuthUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onHelp: () -> Unit = {},
    onPrivacy: () -> Unit = {},
    onChangeServer: (() -> Unit)? = null,
    onOffline: (() -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val fieldErrors = (state.loginError as? com.mukhtabir.android.data.remote.ApiException)?.fieldErrors.orEmpty()
    val canSubmit = state.username.isNotBlank() && state.password.isNotBlank() && !state.isLoading
    val submit: () -> Unit = { if (canSubmit) onLogin() }
    AppLaunchLayout {
        Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Image(painterResource(R.drawable.startup_wordmark), stringResource(R.string.app_name),
                Modifier.height(LoginScreenGeometry.brandHeight), colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary))
        }
        Text(stringResource(R.string.launch_practice_tagline), modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                Text(stringResource(R.string.login_title), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() })
                AppTextField(
                    value = state.username,
                    onValueChange = onUsernameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.username)) },
                    isError = fieldErrors.any { it.first == "username" },
                    enabled = !state.isLoading,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(autoCorrect = false, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    textStyle = com.mukhtabir.android.util.ltrInputStyle(),
                )
                AppPasswordField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password)) },
                    isError = fieldErrors.any { it.first == "password" },
                    enabled = !state.isLoading,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrect = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    textStyle = com.mukhtabir.android.util.ltrInputStyle(),
                )
                state.loginError?.let {
                    AppStatus(it.userMessage())
                }
                AppButton(
                    onClick = submit,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = canSubmit,
                ) {
                    if (state.isLoading) {
                        AppLoadingIndicator(compact = true, color = LocalContentColor.current)
                    } else {
                        Text(stringResource(R.string.sign_in))
                    }
                }
            }
        }
        if (onOffline != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                AppDivider(Modifier.weight(1f))
                Text(stringResource(R.string.ui_or), style = MaterialTheme.typography.labelMedium)
                AppDivider(Modifier.weight(1f))
            }
            AppTextButton(onOffline, Modifier.fillMaxWidth(), enabled = !state.isLoading) {
                Text(stringResource(R.string.offline_open_cached))
            }
        }
        AppActionRow {
            AppTextButton(onHelp, enabled = !state.isLoading) { Text(stringResource(R.string.help_title)) }
            AppTextButton(onPrivacy, enabled = !state.isLoading) { Text(stringResource(R.string.privacy_title)) }
            onChangeServer?.let { change ->
                AppTextButton(change, enabled = !state.isLoading) { Text(stringResource(R.string.server_change)) }
            }
        }
    }
}

private object LoginScreenGeometry {
    val brandHeight = 96.dp
}

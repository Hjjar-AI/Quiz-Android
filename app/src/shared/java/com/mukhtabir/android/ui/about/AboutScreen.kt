package com.mukhtabir.android.ui.about

import com.mukhtabir.android.ui.components.AppSectionHeading
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.pm.PackageInfoCompat
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppOutlinedButton
import com.mukhtabir.android.ui.theme.AppTheme

@Composable
@Suppress("DEPRECATION")
fun AboutScreen(onHelp: () -> Unit = {}, onPrivacy: () -> Unit = {},
    appName: String = stringResource(R.string.app_name), showAccountSecurity: Boolean = true) {
    val context = LocalContext.current
    val info = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0) }
    val buildType = if ((context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) "debug" else "release"
    Column(Modifier.fillMaxSize().then(Modifier.verticalScroll(rememberScrollState())).padding(AppLayoutTokens.pageInsets), verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section)) {
        AppSectionHeading(appName)
        Text(stringResource(R.string.about_version, info.versionName.orEmpty()))
        Text(stringResource(R.string.about_build, PackageInfoCompat.getLongVersionCode(info), buildType))
        Text(stringResource(R.string.about_description))
        Text(stringResource(R.string.about_minimum_android))
        if (showAccountSecurity) Text(stringResource(R.string.about_security))
        AppOutlinedButton(onHelp) { Text(stringResource(R.string.help_title)) }
        AppOutlinedButton(onPrivacy) { Text(stringResource(R.string.privacy_title)) }
    }
}

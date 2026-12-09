package com.mukhtabir.android.ui.more

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mukhtabir.android.R
import com.mukhtabir.android.core.NavigationCatalog
import com.mukhtabir.android.data.remote.UserDto
import com.mukhtabir.android.ui.navigation.AppDrawerContent

/** Kept for restored navigation from older app tasks; new navigation uses the drawer. */
@Composable
fun MoreScreen(user: UserDto, onNavigate: (String) -> Unit) {
    AppDrawerContent(stringResource(R.string.app_name), user.id, user.displayName, NavigationCatalog.visibleFor(user),
        currentRoute = "more", enabled = true, onNavigate = onNavigate)
}

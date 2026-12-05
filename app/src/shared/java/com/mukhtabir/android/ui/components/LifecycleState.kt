package com.mukhtabir.android.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow

/** Collects UI state while the lifecycle is started; producers retain their own ownership. */
@Composable
fun <T> StateFlow<T>.collectAsLifecycleState(): State<T> = collectAsStateWithLifecycle()

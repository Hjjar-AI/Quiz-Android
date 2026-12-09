package com.mukhtabir.android.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mukhtabir.android.shared.R

@Composable
fun StartupLogoScreen(onFinished: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(colorResource(R.color.startup_background))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        StartupBrand(onFinished = onFinished)
    }
}

@Composable
fun StartupBrand(modifier: Modifier = Modifier, onFinished: () -> Unit) {
    val motionEnabled = rememberMotionEnabled()
    val duration = integerResource(R.integer.startup_reveal_duration)
    var revealed by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    val finishedCallback by rememberUpdatedState(onFinished)
    val complete: () -> Unit = {
        if (!finished) {
            finished = true
            finishedCallback()
        }
    }
    LaunchedEffect(motionEnabled) {
        revealed = true
        if (!motionEnabled) complete()
    }
    val progress = animateFloatAsState(
        targetValue = if (revealed || !motionEnabled) 1f else 0f,
        animationSpec = tween(durationMillis = if (motionEnabled) duration else 0, easing = LinearEasing),
        label = "Startup logo reveal",
        finishedListener = { if (it >= 1f) complete() },
    )

    Image(
        painter = painterResource(R.mipmap.ic_launcher),
        contentDescription = stringResource(R.string.app_name),
        modifier = modifier.size(176.dp)
            .background(colorResource(R.color.startup_background), MaterialTheme.shapes.large)
            .padding(16.dp)
            .drawWithContent {
                val fraction = if (motionEnabled) progress.value else 1f
                // Use physical coordinates so the reveal always travels from right to left.
                clipRect(left = size.width * (1f - fraction)) { this@drawWithContent.drawContent() }
            },
    )
}

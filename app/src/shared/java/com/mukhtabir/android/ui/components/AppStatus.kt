package com.mukhtabir.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import com.mukhtabir.android.ui.theme.AppShapes
import com.mukhtabir.android.ui.theme.AppTheme
import com.mukhtabir.android.ui.theme.contrastInk

/** Wording conveys the outcome; icon and color provide additional, consistent cues. */
enum class AppStatusKind { INFO, SUCCESS, WARNING, ERROR }

@Composable
fun AppStatus(text: String, modifier: Modifier = Modifier, kind: AppStatusKind = AppStatusKind.ERROR,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    action: (@Composable () -> Unit)? = null) {
    AppStatusContent(text, modifier, kind, style, action, appStatusColor(kind))
}

@Composable
private fun AppStatusContent(text: String, modifier: Modifier, kind: AppStatusKind,
    style: TextStyle, action: (@Composable () -> Unit)?, color: Color) {
    Row(modifier.semantics(mergeDescendants = true) {
        liveRegion = LiveRegionMode.Polite
        if (kind == AppStatusKind.ERROR) error(text)
    },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
        Icon(appStatusIcon(kind), contentDescription = null, tint = color, modifier = Modifier.size(AppIconSize.small))
        Text(text, Modifier.weight(1f, fill = false), style = style, color = color)
        action?.invoke()
    }
}

private fun appStatusIcon(kind: AppStatusKind) = when (kind) {
    AppStatusKind.INFO -> Icons.Outlined.Info
    AppStatusKind.SUCCESS -> Icons.Outlined.CheckCircle
    AppStatusKind.WARNING -> Icons.Outlined.WarningAmber
    AppStatusKind.ERROR -> Icons.Outlined.ErrorOutline
}

/** Persistent status with no action or live-region behavior. */
@Composable
fun AppStatusChip(text: String, kind: AppStatusKind? = null, modifier: Modifier = Modifier,
    icon: ImageVector? = null) {
    val scheme = MaterialTheme.colorScheme
    val ink = kind?.let { appStatusColor(it) } ?: scheme.onSurfaceVariant
    val fill = if (kind == null) scheme.surfaceVariant else lerp(scheme.surface, ink, AppControlTokens.bannerTint)
    Surface(modifier, shape = AppShapes.chip, color = fill, contentColor = contrastInk(ink, listOf(fill), 4.5)) {
        Row(Modifier.padding(AppLayoutTokens.denseCardInsets), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
            (icon ?: kind?.let(::appStatusIcon))?.let { Icon(it, null, Modifier.size(AppIconSize.inline)) }
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun appStatusColor(kind: AppStatusKind): Color = when (kind) {
    AppStatusKind.INFO -> AppTheme.feedback.info
    AppStatusKind.SUCCESS -> AppTheme.feedback.success
    AppStatusKind.WARNING -> AppTheme.feedback.warning
    AppStatusKind.ERROR -> MaterialTheme.colorScheme.error
}

/** Shell notices share icons/live regions and derive contrast against their actual fill. */
@Composable
fun AppBanner(text: String, modifier: Modifier = Modifier, kind: AppStatusKind = AppStatusKind.INFO) {
    val ink = appStatusColor(kind)
    val container = lerp(MaterialTheme.colorScheme.surface, ink, AppControlTokens.bannerTint)
    val foreground = contrastInk(ink, listOf(container), 4.5)
    AppAccentCard(container, foreground, modifier) {
        AppStatusContent(text, Modifier.padding(AppLayoutTokens.pagePadding), kind,
            MaterialTheme.typography.bodyMedium, null, foreground)
    }
}

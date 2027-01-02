package com.mukhtabir.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mukhtabir.android.ui.theme.AppShapes
import com.mukhtabir.android.ui.theme.AppBorders

/** Visual minimums only: every size retains a 48dp target and grows for wrapping text. */
enum class AppButtonSize(val visualHeight: Dp) { SMALL(32.dp), MEDIUM(36.dp), LARGE(48.dp) }
enum class AppButtonStyle { FILLED, SECONDARY, OUTLINED, TEXT }
enum class AppButtonTone { DEFAULT, DANGER }

/** Explicit sizes share geometry across styles; legacy entry points retain their defaults. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppButton(onClick: () -> Unit, size: AppButtonSize, modifier: Modifier = Modifier,
    enabled: Boolean = true, style: AppButtonStyle = AppButtonStyle.FILLED,
    tone: AppButtonTone = AppButtonTone.DEFAULT, content: @Composable RowScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val secondary = style == AppButtonStyle.SECONDARY && tone == AppButtonTone.DEFAULT
    val filled = style == AppButtonStyle.FILLED || style == AppButtonStyle.SECONDARY
    val accent = when {
        tone == AppButtonTone.DANGER -> scheme.error
        secondary -> scheme.surface
        filled -> scheme.primary
        else -> scheme.onSurfaceVariant
    }
    val container = when {
        !filled -> Color.Transparent
        !enabled -> scheme.onSurface.copy(alpha = AppControlTokens.disabledContainerAlpha)
        else -> accent
    }
    val foreground = when {
        !enabled -> scheme.onSurface.copy(alpha = AppControlTokens.disabledContentAlpha)
        !filled -> accent
        tone == AppButtonTone.DANGER -> scheme.onError
        secondary -> scheme.onSurface
        else -> scheme.onPrimary
    }
    val border = if (style == AppButtonStyle.OUTLINED || secondary) BorderStroke(AppLayoutTokens.cardBorderWidth,
        when {
            !enabled -> scheme.onSurface.copy(alpha = AppControlTokens.disabledBorderAlpha)
            tone == AppButtonTone.DANGER -> scheme.error
            else -> AppBorders.strong
        }) else null
    val inset = (AppLayoutTokens.touchTarget - size.visualHeight) / 2
    val padding = if (size == AppButtonSize.LARGE) AppLayoutTokens.primaryContentPadding
        else AppLayoutTokens.secondaryContentPadding
    var focused by remember { mutableStateOf(false) }
    val shape = AppShapes.control
    Surface(onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = AppLayoutTokens.touchTarget)
            .widthIn(min = AppLayoutTokens.touchTarget).onFocusChanged { focused = it.isFocused }
            .then(if (focused && enabled) Modifier.border(2.dp, AppBorders.focus, shape) else Modifier)
            .semantics { role = Role.Button },
        shape = shape, color = Color.Transparent, contentColor = foreground) {
        Box(Modifier.padding(vertical = inset), propagateMinConstraints = true) {
            Surface(shape = shape, color = container, contentColor = foreground, border = border) {
                Row(Modifier.heightIn(min = size.visualHeight).padding(padding),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    ProvideTextStyle(if (size == AppButtonSize.SMALL) MaterialTheme.typography.labelMedium
                        else MaterialTheme.typography.labelLarge) { content() }
                }
            }
        }
    }
}

@Composable
fun AppButtonIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(AppIconSize.small))
    Spacer(Modifier.width(AppLayoutTokens.controlGap))
}

@Composable
fun AppButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) =
    AppButton(onClick, AppButtonSize.LARGE, modifier, enabled, content = content)

/**
 * C4a semantic layer. Each of these delegates to exactly the geometry its legacy counterpart
 * used, so adopting one is a rename and not a redesign — `components.semantic-geometry` fails
 * if a delegation drifts in size, style or tone.
 *
 * Names are by intent; the legacy names were by appearance. Only the three that map one-to-one
 * are here: a destructive action currently has two different appearances (54 sites) and an
 * inline link would have to be chosen per call site out of the 191 `AppTextButton` sites, so
 * those need a decision rather than a rename.
 */
@Composable
fun AppPrimaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) =
    AppButton(onClick, AppButtonSize.LARGE, modifier, enabled, content = content)

@Composable
fun AppSecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) =
    AppButton(onClick, AppButtonSize.MEDIUM, modifier, enabled, AppButtonStyle.OUTLINED, content = content)

@Composable
fun AppDismissButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) =
    AppButton(onClick, AppButtonSize.MEDIUM, modifier, enabled, AppButtonStyle.TEXT, content = content)

@Composable
fun AppDestructiveTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) =
    AppButton(onClick, AppButtonSize.MEDIUM, modifier, enabled, AppButtonStyle.TEXT, AppButtonTone.DANGER, content)

@Composable
fun AppDestructiveOutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) =
    AppButton(onClick, AppButtonSize.MEDIUM, modifier, enabled, AppButtonStyle.OUTLINED, AppButtonTone.DANGER, content)

// AppInlineLink is reserved, not built: it would be drawn from the same 191 AppTextButton sites as
// AppDismissButton with nothing in the code to distinguish them, so its shape has to come from a
// real call site during C4b rather than from a guess here (docs/ui-review.md N.7).

@Composable
fun AppOutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) =
    AppButton(onClick, AppButtonSize.MEDIUM, modifier, enabled, AppButtonStyle.OUTLINED, content = content)

@Composable
fun AppTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) =
    AppButton(onClick, AppButtonSize.MEDIUM, modifier, enabled, AppButtonStyle.TEXT, content = content)

/** Destructive labels stay explicit; color is additional feedback. */
@Composable
fun AppDangerTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) =
    AppButton(onClick, AppButtonSize.MEDIUM, modifier, enabled, AppButtonStyle.TEXT, AppButtonTone.DANGER, content)

@Composable
fun AppDangerOutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) =
    AppButton(onClick, AppButtonSize.MEDIUM, modifier, enabled, AppButtonStyle.OUTLINED, AppButtonTone.DANGER, content)

package com.mukhtabir.android.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import com.mukhtabir.android.shared.R
import com.mukhtabir.android.ui.theme.AppShapes
import com.mukhtabir.android.ui.theme.AppBorders
import com.mukhtabir.android.ui.theme.AppSurfaces
import com.mukhtabir.android.ui.theme.AppTheme
import com.mukhtabir.android.ui.theme.contrastInk

@Composable
private fun appCardBorder() = BorderStroke(AppLayoutTokens.cardBorderWidth, AppBorders.subtle)

@Composable
internal fun AppAccentCard(color: Color, accent: Color, modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = AppShapes.container, color = color,
        contentColor = contrastInk(MaterialTheme.colorScheme.onSurface, listOf(color), 4.5)) {
        Box(Modifier.drawBehind {
            val stripe = 3.dp.toPx()
            val start = if (layoutDirection == LayoutDirection.Rtl) size.width - stripe else 0f
            drawRect(accent, Offset(start, 0f), Size(stripe, size.height))
        }) {
            Column(Modifier.fillMaxWidth().padding(start = 3.dp), content = content)
        }
    }
}

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier, shape = AppShapes.container,
        colors = CardDefaults.cardColors(containerColor = AppSurfaces.container),
        border = appCardBorder(), content = content)
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AppCard(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, quietBorder: Boolean = false,
    content: @Composable ColumnScope.() -> Unit) {
    Card(onClick = onClick, modifier = modifier, enabled = enabled, shape = AppShapes.container,
        colors = CardDefaults.cardColors(containerColor = AppSurfaces.container),
        border = if (quietBorder) appCardBorder()
            else BorderStroke(AppLayoutTokens.cardBorderWidth, AppBorders.strong),
        content = content)
}

@Composable
private fun PageHeadingText(title: String, subtitle: String?, modifier: Modifier = Modifier, titleAnimationDurationMillis: Int = 0) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.tightGap)) {
        if (titleAnimationDurationMillis > 0) {
            AppWritingText(title, MaterialTheme.typography.headlineSmall, titleAnimationDurationMillis)
        } else {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        }
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun AppPageHeading(title: String, subtitle: String? = null, action: @Composable (() -> Unit)? = null, modifier: Modifier = Modifier, keepActionInline: Boolean = false, titleAnimationDurationMillis: Int = 0) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
        val headingMaxWidth = maxWidth
        if (keepActionInline && action != null) {
            Column(verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.tightGap)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap), verticalAlignment = Alignment.CenterVertically) {
                    PageHeadingText(title, null, Modifier.weight(1f), titleAnimationDurationMillis)
                    action()
                }
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        } else if (AppAdaptiveTokens.stack(headingMaxWidth, AppLayoutTokens.headingBreakpoint, fontScale)) {
            Column(verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                PageHeadingText(title, subtitle, titleAnimationDurationMillis = titleAnimationDurationMillis)
                action?.invoke()
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap), verticalAlignment = Alignment.CenterVertically) {
                PageHeadingText(title, subtitle, Modifier.weight(1f), titleAnimationDurationMillis)
                if (action != null) androidx.compose.foundation.layout.Box(Modifier.widthIn(max = headingMaxWidth / 2)) { action() }
            }
        }
    }
}

/**
 * Collapsing presentation never clears the caller's fields or selection.
 *
 * B10 rule: short read-only sections (reference, source, verification, association, up to
 * about three lines) pass `initiallyExpanded = true` so the learner never opens a section to
 * find a single line. Forms, long metadata and operator sections stay collapsed.
 */
@Composable
fun AppSection(title: String, modifier: Modifier = Modifier, initiallyExpanded: Boolean = false,
    subtitle: String? = null, revealError: Boolean = false, revealRequest: Int = 0, expandedOverride: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null, composeCollapsedContent: Boolean = true, enabled: Boolean = true,
    headerModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit) {
    var savedExpanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    val expanded = expandedOverride ?: savedExpanded
    androidx.compose.runtime.LaunchedEffect(revealError, revealRequest) { if (revealError) { savedExpanded = true; onExpandedChange?.invoke(true) } }
    val focusManager = LocalFocusManager.current
    val state = stringResource(if (expanded) R.string.ui_expanded else R.string.ui_collapsed)
    val motionEnabled = rememberMotionEnabled()
    AppCard(modifier.fillMaxWidth().then(if (motionEnabled) Modifier.animateContentSize() else Modifier)) {
        Row(headerModifier.fillMaxWidth().heightIn(min = AppLayoutTokens.touchTarget).clickable(enabled = enabled, role = Role.Button) { if (expanded) focusManager.clearFocus(); savedExpanded = !expanded; onExpandedChange?.invoke(!expanded) }
            .semantics { stateDescription = state }.padding(AppLayoutTokens.cardInsets),
            horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap), verticalAlignment = Alignment.CenterVertically) {
            AppSectionHeading(title,subtitle=subtitle,modifier=Modifier.weight(1f),action={
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
            })
        }
        // Forms retain their composition/state by default. Read-only lazy sections can opt
        // out; their caller owns cached data and in-flight reads. Hidden content is
        // excluded from accessibility in either mode.
        if (expanded || composeCollapsedContent) Layout(
            modifier = Modifier.fillMaxWidth().then(if (expanded) Modifier else Modifier.clearAndSetSemantics { }),
            content = {
                Column(Modifier.fillMaxWidth().padding(start = AppLayoutTokens.cardPadding, end = AppLayoutTokens.cardPadding, bottom = AppLayoutTokens.cardVerticalPadding),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.section), content = content)
            },
        ) { measurables, constraints ->
            val child = measurables.single().measure(constraints.copy(minHeight = 0))
            layout(child.width, if (expanded) child.height else 0) {
                if (expanded) child.placeRelative(0, 0)
            }
        }
    }
}

@Composable
fun AppCardBody(modifier: Modifier = Modifier, dense: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.padding(if (dense) AppLayoutTokens.denseCardInsets else AppLayoutTokens.cardInsets),
        verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap), content = content)
}

@Composable
fun AppDivider(modifier: Modifier = Modifier) {
    Divider(modifier, thickness = AppLayoutTokens.dividerThickness,
        color = MaterialTheme.colorScheme.outlineVariant)
}

enum class AppActionPanelStyle { SELECTION, ELEVATED }

/**
 * The designated panel: the one raised surface a screen is allowed (Appendix H.1).
 *
 * Deliberately not parameterised by style. `AppActionPanel` could be asked for a flat variant,
 * which is exactly what the one-panel rule forbids — a panel that is not raised is a card, and
 * should be `AppCard`. With no style parameter that mistake cannot be expressed.
 *
 * Use it for what the screen exists to show (the question, the hero, the result summary), never
 * for action rows, filters, metadata or navigation.
 */
@Composable
fun AppPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier, color = AppSurfaces.container,
        tonalElevation = AppLayoutTokens.panelElevation) {
        Column(
            Modifier.fillMaxWidth().padding(AppLayoutTokens.cardInsets),
            verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap),
            content = content,
        )
    }
}

@Composable
fun AppActionPanel(
    style: AppActionPanelStyle,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val elevated = style == AppActionPanelStyle.ELEVATED
    Surface(
        modifier = modifier,
        color = if (elevated) AppSurfaces.container else AppSurfaces.muted,
        tonalElevation = if (elevated) AppLayoutTokens.actionPanelElevation else 0.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(AppLayoutTokens.cardInsets),
            verticalArrangement = if (elevated) Arrangement.spacedBy(AppLayoutTokens.controlGap) else Arrangement.Top,
            content = content,
        )
    }
}

@Composable
fun AppToggleRow(modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(AppLayoutTokens.controlGap),
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = AppLayoutTokens.touchTarget), horizontalArrangement = horizontalArrangement,
        verticalAlignment = verticalAlignment, content = content)
}

@Composable
fun AppListRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = AppLayoutTokens.touchTarget)
        .padding(horizontal = AppLayoutTokens.cardPadding, vertical = AppLayoutTokens.denseCardVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap),
        verticalAlignment = Alignment.CenterVertically, content = content)
}

data class AppNavigationItem(
    val label: String,
    val onClick: () -> Unit,
    val destructive: Boolean = false,
)

@Composable
fun AppNavGroup(items: List<AppNavigationItem>, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    AppCard(modifier.fillMaxWidth()) {
        items.forEachIndexed { index, item ->
            if (index > 0) AppDivider()
            AppNavRow(item.label, item.onClick, destructive = item.destructive)
        }
    }
}

@Composable
fun AppNavRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val primary = if (destructive) colors.error else colors.onSurface
    val secondary = colors.onSurfaceVariant
    val alpha = if (enabled) 1f else AppControlTokens.disabledContentAlpha
    AppListRow(modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.tightGap)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = primary.copy(alpha = alpha))
            supportingText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = secondary.copy(alpha = alpha))
            }
        }
        if (!destructive) Icon(Icons.Filled.ChevronRight, null, Modifier.directionalIcon(),
            tint = secondary.copy(alpha = alpha))
    }
}

/** One semantic and touch target for a label and its passive Material control. */
@Composable
fun AppSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true) {
    AppToggleRow(modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch,
        onValueChange = onCheckedChange)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        androidx.compose.material3.Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
fun AppCheckboxRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true) {
    AppCheckboxRow(checked, onCheckedChange, modifier, enabled,
        label = { Text(label, style = MaterialTheme.typography.bodyLarge) })
}

/** One toggle target for the indicator, label and any supporting text. */
@Composable
fun AppCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: @Composable () -> Unit,
    supportingContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    AppToggleRow(modifier.toggleable(value = checked, enabled = enabled, role = Role.Checkbox,
        onValueChange = onCheckedChange)) {
        androidx.compose.material3.Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Column(Modifier.weight(1f)) {
            label()
            supportingContent?.invoke(this)
        }
    }
}

/** Keep the field usable when the action label grows with language or text scaling. */
@Composable
fun AppSearchRow(field: @Composable (Modifier) -> Unit, action: @Composable () -> Unit) {
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (AppAdaptiveTokens.stack(maxWidth, AppLayoutTokens.headingBreakpoint, scale)) {
            Column(verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                field(Modifier.fillMaxWidth())
                action()
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap),
                verticalAlignment = Alignment.CenterVertically) {
                field(Modifier.weight(1f))
                action()
            }
        }
    }
}

/** One labelled single-choice target; callers provide a selectableGroup around related rows. */
@Composable
fun AppRadioRow(label: String, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null) {
    AppToggleRow(modifier.selectable(selected = selected, enabled = enabled,
        role = Role.RadioButton, onClick = onClick).padding(AppLayoutTokens.pagePadding)) {
        androidx.compose.material3.RadioButton(selected, onClick = null, enabled = enabled)
        leadingIcon?.invoke()
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    }
}

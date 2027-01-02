package com.mukhtabir.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.mukhtabir.android.ui.theme.AppShapes
import com.mukhtabir.android.ui.theme.AppSurfaces
import com.mukhtabir.android.ui.theme.AppTheme

@Composable
fun QuestionTextCard(text: String, modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge) {
    Surface(modifier.fillMaxWidth(), shape = AppShapes.container,
        color = AppSurfaces.question, contentColor = MaterialTheme.colorScheme.onSurface) {
        ProvideTextStyle(textStyle) {
            MarkdownText(text, Modifier.padding(horizontal = AppTheme.spacing.card,
                vertical = AppTheme.spacing.cardVertical).fillMaxWidth())
        }
    }
}

/** Explanation content keeps its existing reveal rules and selectable Markdown. */
@Composable
fun ExplanationCard(text: String, modifier: Modifier = Modifier, title: String? = null) {
    if (text.isBlank()) return
    val scheme = MaterialTheme.colorScheme
    AppAccentCard(AppSurfaces.muted, com.mukhtabir.android.ui.theme.contrastInk(scheme.primary,
        listOf(AppSurfaces.muted), 3.0), modifier) {
        Column(Modifier.padding(AppLayoutTokens.cardInsets),
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.content)) {
            if (title != null) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.controlGap)) {
                    Icon(Icons.Outlined.Info, contentDescription = null)
                    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                }
            }
            ProvideTextStyle(MaterialTheme.typography.bodyLarge) {
                MarkdownText(text, Modifier.fillMaxWidth(), navigateHeadings = true, compactBlocks = true)
            }
        }
    }
}

/** Only presentation and whole-choice selection; the caller owns all write guards. */
@Composable
fun QuestionChoiceCard(modifier: Modifier = Modifier, visualState: ChoiceVisualState = ChoiceVisualState.PLAIN,
    enabled: Boolean = true, onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit) {
    val selected = visualState.selected
    val answerCorrect = visualState.correctness
    val neutralSelection = visualState == ChoiceVisualState.NEUTRAL_SELECTED
    val colors = AppTheme.questionSurfaces
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val selection = if (onClick == null) Modifier else Modifier.selectable(
        selected = selected, enabled = enabled, role = Role.RadioButton,
        interactionSource = interactionSource, indication = rememberRipple(), onClick = onClick)
    Surface(modifier.fillMaxWidth(), shape = AppShapes.container,
        color = when (answerCorrect) {
            true -> lerp(colors.choice, AppTheme.feedback.success, AppControlTokens.correctChoiceTint)
            false -> lerp(colors.choice, scheme.error, AppControlTokens.incorrectChoiceTint)
            null -> when {
                neutralSelection -> lerp(colors.choice, scheme.onSurface, AppControlTokens.neutralSelectedChoiceTint)
                selected -> lerp(colors.choice, scheme.primary, AppControlTokens.selectedChoiceTint)
                else -> colors.choice
            }
        },
        contentColor = scheme.onSurface,
        border = BorderStroke(when {
            answerCorrect != null -> AppLayoutTokens.answerFeedbackBorderWidth
            selected -> AppLayoutTokens.selectedBorderWidth
            else -> AppLayoutTokens.cardBorderWidth
        }, when (answerCorrect) {
            true -> AppTheme.feedback.success.saturatedAnswerBorder()
            false -> scheme.error.saturatedAnswerBorder()
            null -> if (selected) { if (neutralSelection) scheme.onSurfaceVariant else scheme.primary } else colors.border
        })) {
        Row(selection.fillMaxWidth().heightIn(min = AppLayoutTokens.touchTarget)
            .padding(horizontal = AppTheme.spacing.card, vertical = AppLayoutTokens.secondaryVerticalPadding),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.content),
            verticalAlignment = Alignment.Top, content = content)
    }
}

/** Richer feedback outlines without changing theme colors or subtle choice fills. */
@Composable
private fun Color.saturatedAnswerBorder(): Color = remember(this) {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    hsv[1] = (hsv[1] + .20f).coerceAtMost(1f)
    Color(android.graphics.Color.HSVToColor(hsv)).copy(alpha = alpha)
}

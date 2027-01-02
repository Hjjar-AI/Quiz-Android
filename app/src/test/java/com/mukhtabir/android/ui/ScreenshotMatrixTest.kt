package com.mukhtabir.android.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.mukhtabir.android.core.DisplayPreferences
import com.mukhtabir.android.core.ThemePreference
import com.mukhtabir.android.ui.components.AnswerChoice
import com.mukhtabir.android.ui.components.AppButton
import com.mukhtabir.android.ui.components.AppCard
import com.mukhtabir.android.ui.components.AppCardBody
import com.mukhtabir.android.ui.components.AppDivider
import com.mukhtabir.android.ui.components.AppHero
import com.mukhtabir.android.ui.components.AppLayoutTokens
import com.mukhtabir.android.ui.components.AppPageHeading
import com.mukhtabir.android.ui.components.AppProgressRing
import com.mukhtabir.android.ui.components.AppSection
import com.mukhtabir.android.ui.components.AppStatus
import com.mukhtabir.android.ui.components.AppStatusChip
import com.mukhtabir.android.ui.components.AppStatusKind
import com.mukhtabir.android.ui.components.EmptyState
import com.mukhtabir.android.ui.components.ErrorState
import com.mukhtabir.android.ui.theme.AppTheme
import com.mukhtabir.android.ui.theme.MukhtabirTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Visual regression matrix for the shared design surfaces (docs/ui-review.md C0 / R1).
 *
 * Record baselines with `./gradlew :app:testDebugUnitTest -Proborazzi.record=true` and inspect
 * `app/build/outputs/roborazzi/`. Later runs compare against the recorded images, so a spacing,
 * type, radius or feedback-tint change that breaks a surface fails here instead of shipping.
 *
 * These render component composites rather than full routes: routes need services and view
 * models, while the surfaces that C1/C2/C3 actually change are all components.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class, qualifiers = "en-rUS-w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotMatrixTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun componentsLight() = capture("components-light", ThemePreference.LIGHT, dark = false)

    @Test
    fun componentsDark() = capture("components-dark", ThemePreference.DARK, dark = true)

    @Test
    fun componentsContrast() = capture("components-contrast", ThemePreference.CONTRAST, dark = false)

    @Test
    fun componentsLightLargeText() =
        capture("components-light-fontscale2", ThemePreference.LIGHT, dark = false, fontScale = 2f)

    @Test
    fun componentsDarkLargeText() =
        capture("components-dark-fontscale2", ThemePreference.DARK, dark = true, fontScale = 2f)

    private fun capture(
        name: String,
        theme: ThemePreference,
        dark: Boolean,
        fontScale: Float = 1f,
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                // font = "device" keeps JVM tests off font fetching, matching ContractTestTheme.
                MukhtabirTheme(
                    darkTheme = dark,
                    preference = theme,
                    display = DisplayPreferences(font = "device"),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ComponentStrip()
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }
}

@Composable
private fun ComponentStrip() {
    Column(
        Modifier.fillMaxWidth().padding(AppLayoutTokens.pageInsets),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.pageSection),
    ) {
        AppPageHeading(
            title = "Page heading",
            subtitle = "Supporting line at body size",
        )
        AppHero {
            Text("Completed today", style = MaterialTheme.typography.headlineSmall)
            Text("Hero supporting copy sits under the title so hierarchy can be compared.")
            AppButton(onClick = {}) { Text("Primary action") }
        }
        AppCard {
            AppCardBody {
                Text("Card body copy")
                AppStatus("Something needs attention", kind = AppStatusKind.WARNING)
                AppDivider()
                AppStatusChip("Verified", AppStatusKind.SUCCESS)
            }
        }
        AppSection(title = "Explanation", initiallyExpanded = true) {
            Text("Collapsible body copy, used to check section padding and gaps.")
        }
        Column(verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.content)) {
            AnswerChoice(
                number = 1,
                text = "Correct answer with a slightly longer label",
                selected = true,
                answerCorrect = true,
            )
            AnswerChoice(
                number = 2,
                text = "Incorrect answer",
                selected = true,
                answerCorrect = false,
            )
            AnswerChoice(number = 3, text = "Unanswered choice")
        }
        AppProgressRing(progress = .62f, value = "62%", label = "Accuracy")
        EmptyState(
            title = "No bookmarks yet",
            message = "Save a question to find it here.",
            actionLabel = "Browse library",
            onAction = {},
            prominent = true,
        )
        ErrorState(message = "We couldn't reach the server.", onRetry = {})
    }
}

package com.mukhtabir.android.ui.components

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.mukhtabir.android.R
import com.mukhtabir.android.core.AppPreferences
import com.mukhtabir.android.core.DisplayPreferences
import com.mukhtabir.android.core.NavigationCatalog
import com.mukhtabir.android.core.ThemePreference
import com.mukhtabir.android.data.remote.ActiveUsersPointDto
import com.mukhtabir.android.data.remote.AnalyticsSummaryDto
import com.mukhtabir.android.data.remote.CategoryMasteryDto
import com.mukhtabir.android.data.remote.ExamDurationReportDto
import com.mukhtabir.android.data.remote.LearnerAnalytics
import com.mukhtabir.android.data.remote.PerformancePointDto
import com.mukhtabir.android.data.remote.ReportRowsDto
import com.mukhtabir.android.data.remote.StreakHistoryDto
import com.mukhtabir.android.data.remote.UserDto
import com.mukhtabir.android.ui.analytics.AnalyticsRoute
import com.mukhtabir.android.ui.navigation.LearnerAppShell
import com.mukhtabir.android.util.formatDecimal
import com.mukhtabir.android.data.remote.LearnerImages
import com.mukhtabir.android.data.remote.QuestionDto
import com.mukhtabir.android.data.remote.StreakDayDto
import com.mukhtabir.android.shared.R as SharedR
import com.mukhtabir.android.testing.ContractTestTheme
import com.mukhtabir.android.testing.singleDisplayed
import com.mukhtabir.android.ui.about.FullContent
import com.mukhtabir.android.ui.theme.LocalReadingComfort
import com.mukhtabir.android.ui.theme.readingMaxWidth
import com.mukhtabir.android.ui.theme.readingParagraphMargin
import com.mukhtabir.android.ui.theme.readingTextStyle
import com.mukhtabir.android.util.formatNumber
import com.mukhtabir.android.util.formatCalendarDate
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class, qualifiers = "en-rUS")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class ScreenPlatformInteractionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun `shared question page distinguishes loading empty failure and content`() {
        var loading by mutableStateOf(true)
        var failure by mutableStateOf<String?>(null)
        var questions by mutableStateOf(emptyList<QuestionDto>())
        var retries = 0
        var practices = 0
        val images = object : LearnerImages {
            override suspend fun load(url: String): ByteArray = error("Unexpected image request")
        }
        fun practice(count: Int) = compose.onNodeWithText(
            compose.activity.getString(SharedR.string.practise_these_n, formatNumber(count)),
        )
        compose.setContent { ContractTestTheme {
            PagedLearningQuestions("Learning history", "Nothing saved", "Save a question to get started",
                questions, 1, 1, loading, failure, false, true, images,
                { practices++ }, { retries++ }, {}, {}, {})
        } }
        compose.onNodeWithContentDescription(compose.activity.getString(SharedR.string.loading)).assertExists()
        compose.onNodeWithText("Nothing saved").assertDoesNotExist()
        practice(0).assertIsNotEnabled()
        compose.runOnIdle { loading = false }
        compose.onNodeWithText("Nothing saved").assertIsDisplayed()
        compose.runOnIdle { failure = "Could not load saved questions" }
        compose.onNodeWithText("Nothing saved").assertDoesNotExist()
        compose.onNodeWithText("Could not load saved questions").assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(SharedR.string.retry)).performClick()
        compose.runOnIdle {
            assertEquals(1, retries)
            failure = null
            questions = listOf(QuestionDto(7, "Saved question"), QuestionDto(7, "Duplicate question"))
        }
        practice(1).assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(1, practices)
            loading = true
        }
        practice(1).assertIsNotEnabled()
    }

    @Config(qualifiers = "en-rUS-w440dp-h900dp")
    @Test fun `theme picker keeps five featured choices and restores selected additional theme`() {
        val preferences = AppPreferences(compose.activity)
        preferences.setTheme(ThemePreference.MIDNIGHT)

        fun label(resource: Int) = compose.activity.getString(resource)
        val selectedTile = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)
        val midnight = label(SharedR.string.theme_midnight)
        val moreThemes = label(SharedR.string.theme_more_options)
        compose.setContent { ContractTestTheme { AppThemePicker(preferences) } }

        compose.onNodeWithText(midnight).performClick()
        compose.onNode(selectedTile and hasContentDescription(midnight)).assertIsSelected()
        compose.onNode(hasText(moreThemes) and hasClickAction()).performScrollTo().performClick()

        val tiles = compose.onAllNodes(selectedTile)
        val featured = listOf(SharedR.string.theme_iris, SharedR.string.system_default,
            SharedR.string.theme_light, SharedR.string.theme_dark, SharedR.string.theme_contrast)
        tiles.assertCountEquals(featured.size)
        featured.forEachIndexed { index, resource ->
            tiles[index].assertContentDescriptionEquals(label(resource))
        }

        compose.onNode(hasText(moreThemes) and hasClickAction()).performScrollTo().performClick()
        compose.onAllNodes(selectedTile).assertCountEquals(ThemePreference.entries.size)
        compose.onNode(selectedTile and hasContentDescription(midnight)).assertIsSelected()
    }

    @Config(qualifiers = "en-rUS-w440dp-h900dp")
    @Test fun `learner shell keeps primary tab labels out of the drawer and titles Library`() {
        val user = UserDto(41, "reader", capabilities = listOf("tests.start"))
        val preferences = AppPreferences(compose.activity)
        var route by mutableStateOf("home")
        compose.setContent { ContractTestTheme {
            LearnerAppShell("Test Mukhtabir", user, preferences, NavigationCatalog.visibleFor(user),
                route, busy = false, sessionActive = false, onNavigate = { route = it }) {
                Text("Learner content")
            }
        } }
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        val library = compose.activity.getString(SharedR.string.nav_library_short)
        val libraryTitle = compose.activity.getString(SharedR.string.question_library)
        val bookmarks = compose.activity.getString(SharedR.string.bookmarks)
        compose.onAllNodesWithText("Test Mukhtabir").singleDisplayed().assertIsDisplayed()
        compose.onNode(tab and hasText(library)).performClick().assertIsSelected()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and hasText(libraryTitle))
            .assertIsDisplayed()
        compose.onNode(tab and hasText(bookmarks)).assertIsDisplayed()
        compose.onNodeWithContentDescription(compose.activity.getString(SharedR.string.drawer_open)).performClick()
        compose.onNodeWithText(compose.activity.getString(SharedR.string.nav_review_notebook)).assertIsDisplayed()
        compose.onNode(hasText(libraryTitle) and hasClickAction() and !tab).assertDoesNotExist()
        compose.onNode(hasText(bookmarks) and hasClickAction() and !tab).assertDoesNotExist()
    }

    @Config(qualifiers = "en-rUS-w440dp-h900dp")
    @Test fun `learner analytics labels the padded accuracy range and offers daily values`() {
        val first = PerformancePointDto("2026-12-01", 60.0, 10)
        val last = PerformancePointDto("2026-12-02", 70.0, 20)
        val service = object : LearnerAnalytics {
            override suspend fun summary(days: Int) = AnalyticsSummaryDto(userPerformance = listOf(first, last))
            override suspend fun categoryMastery(minAttempts: Int?, top: Int?) = CategoryMasteryDto()
            override suspend fun streakHistory(days: Int) = StreakHistoryDto()
            override suspend fun activeUsers(days: Int): List<ActiveUsersPointDto> = error("Unexpected active-user request")
            override suspend fun difficultyCalibration(): ReportRowsDto = error("Unexpected operator request")
            override suspend fun authorFlagRate(): ReportRowsDto = error("Unexpected operator request")
            override suspend fun cohortComparison(): ReportRowsDto = error("Unexpected operator request")
            override suspend fun retention(): ReportRowsDto = error("Unexpected operator request")
            override suspend fun examDuration(): ExamDurationReportDto = error("Unexpected operator request")
        }
        compose.setContent { ContractTestTheme {
            AnalyticsRoute(service, canViewAll = false, canViewActiveUsers = false, userId = 41, onBack = {})
        } }
        val lower = compose.activity.getString(SharedR.string.analytics_chart_axis_percent, formatDecimal(59.0))
        val upper = compose.activity.getString(SharedR.string.analytics_chart_axis_percent, formatDecimal(71.0))
        compose.onNodeWithText(lower).assertIsDisplayed()
        compose.onNodeWithText(upper).assertIsDisplayed()
        compose.onNodeWithText(formatCalendarDate(first.date)).assertIsDisplayed()
        compose.onNodeWithText(formatCalendarDate(last.date)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(SharedR.string.analytics_daily_values))
            .performScrollTo().performClick()
        val detail = compose.activity.getString(SharedR.string.analytics_daily_performance,
            last.accuracy, formatNumber(last.questionsAnswered))
        compose.onNodeWithText(detail).performScrollTo().assertIsDisplayed()
    }

    @Test fun `Arabic at large text retains focus touch target and polite error semantics`() {
        val message = "تعذّر حفظ المسودة"
        val request = FocusRequester()
        compose.setContent { ContractTestTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(1f, 2f)) {
                Column {
                    AppTextField("مسودة", {}, Modifier.focusRequester(request), singleLine = true)
                    AppStatus(message)
                }
            }
        } }
        compose.runOnIdle { request.requestFocus() }
        compose.onNode(hasSetTextAction()).assertIsFocused().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText(message).assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, message))
    }

    @Test fun `section restoration retains expanded state and unsaved draft text`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { ContractTestTheme {
            AppSection("Draft", composeCollapsedContent = false) {
                var draft by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
                AppTextField(draft, { draft = it }, singleLine = true)
            }
        } }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText("Draft").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Unsaved work")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNode(hasSetTextAction()).assertTextContains("Unsaved work")
    }

    @Test fun `reading settings adjust size leading paragraph margin and width independently of system font scale`() {
        var style = TextStyle.Default
        var width = 0.dp
        var margin = 0.dp
        compose.setContent { ContractTestTheme {
            CompositionLocalProvider(LocalReadingComfort provides DisplayPreferences(
                readingSize = 125, readingLeading = 150, readingParagraphs = 200, readingWidth = "focused",
            ), LocalDensity provides Density(1f, 2f)) {
                val adjustedStyle = readingTextStyle(TextStyle(fontSize = 16.sp, lineHeight = 24.sp))
                val adjustedWidth = readingMaxWidth()
                val adjustedMargin = readingParagraphMargin()
                Text("Reading sample", style = adjustedStyle)
                SideEffect {
                    style = adjustedStyle
                    width = adjustedWidth
                    margin = adjustedMargin
                }
            }
        } }
        compose.runOnIdle {
            assertEquals(20.sp, style.fontSize)
            assertEquals(45.sp, style.lineHeight)
            assertEquals(560.dp, width)
            assertEquals(16.dp, margin)
        }
    }

    @Test fun `activity chart describes both recorded sessions and dates with no activity`() {
        val inactive = StreakDayDto("2026-12-03")
        val active = StreakDayDto("2026-12-04", sessions = 2, questions = 15)
        compose.setContent { ContractTestTheme {
            AppActivityHeatmap(activityCalendarCells(listOf(active, inactive)))
        } }
        val context = compose.activity
        val noActivity = context.getString(SharedR.string.activity_no_recorded_day, formatCalendarDate(inactive.date))
        val activity = context.getString(SharedR.string.activity_day, formatCalendarDate(active.date),
            formatNumber(active.sessions), formatNumber(active.questions))
        compose.onNodeWithContentDescription(noActivity).assertIsDisplayed()
        compose.onNodeWithContentDescription(activity).assertIsDisplayed()
    }

    @Test fun `packaged Privacy content is searchable and reports when there are no matches`() {
        val oldLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.ENGLISH)
            compose.setContent { ContractTestTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) { FullContent(privacy = true) }
            } }
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("Data we collect").fetchSemanticsNodes().isNotEmpty()
            }
            val search = compose.onNode(hasSetTextAction())
            search.performTextReplacement("Privacy of minors")
            compose.onNode(hasText("Privacy of minors") and !hasSetTextAction()).assertIsNotEnabled()
            search.performTextReplacement("zz-unmatched-privacy-token-zz")
            compose.onNodeWithText(compose.activity.getString(R.string.content_search_empty)).assertExists()
            search.performTextClearance()
            compose.onNodeWithText("Data we collect").assertIsEnabled()
        } finally {
            Locale.setDefault(oldLocale)
        }
    }

    @Test fun `retained destination refreshes on resume and detaches its observation on disposal`() {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        var visible by mutableStateOf(true)
        var refreshes = 0
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                if (visible) RefreshOnResume { refreshes++ }
            }
        }
        compose.runOnIdle {
            owner.lifecycle.currentState = Lifecycle.State.STARTED
            assertEquals(0, refreshes)
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            assertEquals(1, refreshes)
            owner.lifecycle.currentState = Lifecycle.State.STARTED
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            assertEquals(2, refreshes)
            visible = false
        }
        compose.runOnIdle {
            owner.lifecycle.currentState = Lifecycle.State.STARTED
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            assertEquals(2, refreshes)
            assertEquals(0, owner.lifecycle.observerCount)
        }
    }

    @Test fun `share failure is surfaced without losing the saved document`() {
        var shared = 0
        var failures = 0
        val noShareTarget = object : ContextWrapper(compose.activity) {
            override fun startActivity(intent: Intent) {
                shared++
                throw ActivityNotFoundException()
            }
        }
        compose.setContent { ContractTestTheme {
            CompositionLocalProvider(LocalContext provides noShareTarget) {
                Column {
                    ExportArtifactActions("review.pdf", "application/pdf", Uri.parse("content://documents/review"),
                        true, {}, { failures++ })
                }
            }
        } }
        val share = compose.onNodeWithText(compose.activity.getString(R.string.transfer_share))
        share.performClick()
        share.assertIsEnabled()
        compose.onNodeWithText("review.pdf").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, shared)
            assertEquals(1, failures)
        }
    }
}

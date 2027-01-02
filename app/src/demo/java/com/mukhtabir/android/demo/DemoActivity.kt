package com.mukhtabir.android.demo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mukhtabir.android.core.AppPreferences
import com.mukhtabir.android.core.QuizPresetHolder
import com.mukhtabir.android.core.ThemePreference
import com.mukhtabir.android.data.remote.BlueprintListDto
import com.mukhtabir.android.data.remote.CategoryListDto
import com.mukhtabir.android.data.remote.LearnerBlueprints
import com.mukhtabir.android.data.remote.LearnerCategories
import com.mukhtabir.android.data.remote.LearnerImages
import com.mukhtabir.android.data.remote.LearnerNotices
import com.mukhtabir.android.data.remote.LearnerTips
import com.mukhtabir.android.data.remote.TipsResponseDto
import com.mukhtabir.android.shared.R as SharedR
import com.mukhtabir.android.ui.components.AppLaunchLayout
import com.mukhtabir.android.ui.components.AppPageHeading
import com.mukhtabir.android.ui.components.StartupLogoScreen
import com.mukhtabir.android.ui.components.collectAsLifecycleState
import com.mukhtabir.android.ui.theme.MukhtabirTheme
import com.mukhtabir.android.util.formatCalendarDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DemoActivity : ComponentActivity() {
    private var expired by mutableStateOf(false)
    private val expiryHandler = Handler(Looper.getMainLooper())
    private val expiryCheck = Runnable { refreshExpiry() }
    private val clockChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_TIME_CHANGED) refreshExpiry()
        }
    }
    private val expiredPreferences by lazy { AppPreferences(this) }
    private val runtime by lazy {
        ViewModelProvider(this, viewModelFactory {
            initializer { DemoRuntime(AppPreferences.wrapContext(applicationContext)) }
        })[DemoRuntime::class.java]
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppPreferences.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        expired = DemoExpiry.hasExpired()
        setContent {
            var startupFinished by rememberSaveable { mutableStateOf(false) }
            val showingStartupSplash = !expired && !startupFinished
            val activeRuntime = if (expired) null else runtime
            val preferences = activeRuntime?.preferences ?: expiredPreferences
            val theme by preferences.theme.collectAsLifecycleState()
            val display by preferences.display.collectAsLifecycleState()
            val dark = when (theme) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                else -> theme in AppPreferences.DARK_THEMES
            }
            MukhtabirTheme(darkTheme = dark, preference = theme, display = display) {
                val darkBars = dark || showingStartupSplash
                val barColor = if (showingStartupSplash) colorResource(SharedR.color.startup_background).toArgb()
                    else MaterialTheme.colorScheme.surface.toArgb()
                SideEffect {
                    val transparent = android.graphics.Color.TRANSPARENT
                    enableEdgeToEdge(
                        statusBarStyle = if (darkBars) SystemBarStyle.dark(transparent)
                            else SystemBarStyle.light(transparent, transparent),
                        navigationBarStyle = if (darkBars) SystemBarStyle.dark(barColor)
                            else SystemBarStyle.light(barColor, barColor),
                    )
                }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (activeRuntime == null) {
                        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                            AppLaunchLayout {
                                AppPageHeading(
                                    title = stringResource(R.string.demo_expired_title),
                                    subtitle = stringResource(
                                        R.string.demo_expired_message,
                                        formatCalendarDate(DemoExpiry.lastDay.toString()),
                                    ),
                                )
                            }
                        }
                    } else if (showingStartupSplash) {
                        StartupLogoScreen { startupFinished = true }
                    } else {
                        DemoShell(activeRuntime, onReset = {
                            activeRuntime.reset()
                            restart()
                        }, onLanguageChanged = { language ->
                            if (language != preferences.language.value) {
                                activeRuntime.store.retire()
                                preferences.setLanguage(language)
                                restart()
                            }
                        })
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // This receiver listens only for the protected system clock-change broadcast.
        registerReceiver(clockChangeReceiver, IntentFilter(Intent.ACTION_TIME_CHANGED))
        refreshExpiry()
    }

    override fun onResume() {
        super.onResume()
        refreshExpiry()
    }

    override fun onStop() {
        expiryHandler.removeCallbacks(expiryCheck)
        unregisterReceiver(clockChangeReceiver)
        super.onStop()
    }

    private fun refreshExpiry() {
        val remaining = DemoExpiry.millisRemaining()
        expired = remaining <= 0L
        expiryHandler.removeCallbacks(expiryCheck)
        if (remaining > 0L) expiryHandler.postDelayed(expiryCheck, remaining)
    }

    private fun restart() {
        startActivity(Intent(this, DemoActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}

internal class DemoRuntime(context: Context) : ViewModel() {
    val preferences = AppPreferences(context)
    val fixtures = DemoFixtures(context)
    val store = DemoStore(context, fixtures::seed)
    val presets = QuizPresetHolder()
    val questions = DemoCatalog(store, fixtures)
    val bookmarks = DemoBookmarks(store, fixtures)
    val sessions = DemoSessions(store, fixtures)
    val history = DemoHistory(store)
    val planner = DemoPlanner(store, fixtures)
    val analytics = DemoAnalytics(store, fixtures)
    val offline = DemoOffline(store, fixtures)
    val categories = object : LearnerCategories {
        override suspend fun list() = withContext(Dispatchers.IO) {
            store.readOnline { CategoryListDto(fixtures.categories, fixtures.categories.size) }
        }
    }
    val blueprints = object : LearnerBlueprints {
        override suspend fun list() = BlueprintListDto()
    }
    val images = object : LearnerImages {
        override suspend fun load(url: String): ByteArray = throw demoMissing()
    }
    val content = DemoLearnerContent(store, fixtures)
    val masterExams = DemoMasterExams(store, fixtures, examName = {
        val configuration = android.content.res.Configuration(context.resources.configuration)
        configuration.setLocale(java.util.Locale.getDefault())
        context.createConfigurationContext(configuration).getString(R.string.demo_master_exam_title)
    })
    val notices: LearnerNotices = masterExams
    val tips = object : LearnerTips {
        override suspend fun forLocale(locale: String) = TipsResponseDto(locale = locale)
    }

    suspend fun reset() = withContext(Dispatchers.IO) {
        store.reset(fixtures.seed())
    }
}

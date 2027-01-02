package com.mukhtabir.android.core

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.mukhtabir.android.MainActivity
import com.mukhtabir.android.R
import com.mukhtabir.android.shared.R as SharedR
import com.mukhtabir.android.data.remote.PersistentCookieJar
import com.mukhtabir.android.data.remote.TransportMasterKeysShadow
import com.mukhtabir.android.data.remote.TransportPreferencesShadow
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class,
    shadows = [TransportMasterKeysShadow::class, TransportPreferencesShadow::class])
class PreferencesAndRemindersTest {
    private val originalLocale = Locale.getDefault()
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val alarms get() = shadowOf(context.getSystemService(AlarmManager::class.java))

    @After fun restoreLocale() { Locale.setDefault(originalLocale) }

    @Test fun `preferences recover invalid persisted display values independently`() {
        val persisted = context.getSharedPreferences("mukhtabir_preferences", Context.MODE_PRIVATE)
        persisted.edit()
            .putString("theme", "retired-theme").putInt("per_page", 777).putString("difficulty", "impossible")
            .putString("font", "missing-font").putInt("reading_size", 170).putInt("reading_leading", 90)
            .putInt("reading_paragraphs", 160).putString("reading_width", "narrow")
            .putBoolean("compact", true).commit()
        val restored = AppPreferences(context)
        assertEquals(ThemePreference.SYSTEM, restored.theme.value)
        assertEquals(DisplayPreferences(readingSize = 160), restored.display.value)
        restored.setDisplay(restored.display.value)
        assertFalse(persisted.contains("compact"))
    }

    @Test fun `an unsupported stored language is repaired once and the marker records it`() {
        val persisted = context.getSharedPreferences("mukhtabir_preferences", Context.MODE_PRIVATE)
        persisted.edit().putString("language", "fr").remove("prefs_version").commit()
        val preferences = AppPreferences(context)
        assertEquals(AppPreferences.LANGUAGE_SYSTEM, preferences.language.value)
        assertEquals(AppPreferences.LANGUAGE_SYSTEM, persisted.getString("language", null))
        assertEquals(AppPreferences.PREFS_VERSION, persisted.getInt("prefs_version", 0))
    }

    @Test fun `the migration numbering is append-only and pinned`() {
        // Pinned on purpose: a bump must be a deliberate edit here too, because a renumber
        // silently skips steps for users who already hold the old marker.
        assertEquals(1, AppPreferences.PREFS_VERSION)
        AppPreferences(context)
        val persisted = context.getSharedPreferences("mukhtabir_preferences", Context.MODE_PRIVATE)
        assertEquals(1, persisted.getInt("prefs_version", 0))
    }

    @Test fun `migration preserves a chosen language and a legacy theme name`() {
        val persisted = context.getSharedPreferences("mukhtabir_preferences", Context.MODE_PRIVATE)
        persisted.edit().putString("language", "ar").putString("theme", "FOOD_DELIVERY")
            .remove("prefs_version").commit()
        val preferences = AppPreferences(context)
        assertEquals("ar", preferences.language.value)
        assertEquals(ThemePreference.FOOD_DELIVERY, preferences.theme.value)
        // The legacy name must survive a migration, because the palette consolidation still
        // has to map it; repairing it here would destroy that step's only input.
        assertEquals("FOOD_DELIVERY", persisted.getString("theme", null))
        assertEquals("ar", persisted.getString("language", null))
    }

    @Test fun `migration is idempotent across repeated launches`() {
        val persisted = context.getSharedPreferences("mukhtabir_preferences", Context.MODE_PRIVATE)
        persisted.edit().putString("language", "de").putString("theme", "retired-theme")
            .remove("prefs_version").commit()
        repeat(3) { AppPreferences(context) }
        assertEquals(AppPreferences.LANGUAGE_SYSTEM, persisted.getString("language", null))
        assertEquals("retired-theme", persisted.getString("theme", null))
        assertEquals(AppPreferences.PREFS_VERSION, persisted.getInt("prefs_version", 0))
    }

    @Test fun `display and reading resets preserve the other preference group`() {
        val preferences = AppPreferences(context)
        preferences.setTheme(ThemePreference.MIDNIGHT)
        preferences.setLanguage("en")
        val custom = DisplayPreferences(perPage = 50, difficulty = "hard", font = "cairo",
            autoAdvance = true, readingSize = 140, readingWidth = "focused")
        preferences.setDisplay(custom)
        val reopened = AppPreferences(context)
        assertEquals(custom, reopened.display.value)
        reopened.resetDisplay()
        assertEquals(custom.copy(perPage = 0, difficulty = ""), reopened.display.value)
        reopened.resetReading()
        assertEquals(DisplayPreferences(autoAdvance = true), reopened.display.value)
        assertEquals(ThemePreference.MIDNIGHT, AppPreferences(context).theme.value)
        assertEquals("en", AppPreferences(context).language.value)
    }

    @Test fun `denied notifications and foreign accounts cannot change reminder settings`() {
        val reminders = StudyReminders(context)
        reminders.bind(41)
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(reminders.update(41, true, 8, 30).isFailure)
        assertTrue(reminders.update(42, false, 8, 30).isFailure)
        assertTrue(reminders.update(41, false, 24, 0).isFailure)
        assertFalse(reminders.enabled)
        assertEquals(19, reminders.hour)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test fun `switching language updates localized resources and layout direction`() {
        val preferences = AppPreferences(context)
        preferences.setLanguage("ar")
        val arabic = AppPreferences.wrapContext(context)
        assertEquals("ar", arabic.resources.configuration.locales[0].language)
        assertEquals(View.LAYOUT_DIRECTION_RTL, arabic.resources.configuration.layoutDirection)
        assertEquals("بحث", arabic.getString(SharedR.string.search))

        preferences.setLanguage("en")
        val english = AppPreferences.wrapContext(context)
        assertEquals("en", english.resources.configuration.locales[0].language)
        assertEquals(View.LAYOUT_DIRECTION_LTR, english.resources.configuration.layoutDirection)
        assertEquals("Search", english.getString(SharedR.string.search))
    }

    @Test fun `reminder uses a private localized notification and opens the app`() {
        allowNotifications()
        rememberSession()
        AppPreferences(context).setLanguage("ar")
        val reminders = StudyReminders(context)
        reminders.bind(41)
        reminders.update(41, true, 8, 30).getOrThrow()
        val receiver = StudyReminderReceiver()
        receiver.onReceive(context, Intent(StudyReminders.ACTION_REMIND))
        val notifications = shadowOf(context.getSystemService(NotificationManager::class.java))
        val notification = notifications.allNotifications.single()
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        val localized = AppPreferences.wrapContext(context)
        assertEquals(localized.getString(R.string.reminder_notification_title),
            notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals(localized.getString(R.string.reminder_notification_body),
            notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        assertEquals(MainActivity::class.java.name, shadowOf(notification.contentIntent).savedIntent.component?.className)
        assertEquals(1, alarms.scheduledAlarms.size)

        PersistentCookieJar(context).clear()
        context.getSystemService(NotificationManager::class.java).cancelAll()
        receiver.onReceive(context, Intent(StudyReminders.ACTION_REMIND))
        assertTrue(notifications.allNotifications.isEmpty())
    }

    @Test fun `authenticated reminder schedules once and account change cancels it`() {
        val reminders = StudyReminders(context)
        allowNotifications()
        rememberSession()
        reminders.bind(41)
        val before = Instant.now()
        reminders.update(41, true, 8, 30).getOrThrow()
        val alarm = alarms.scheduledAlarms.single()
        val scheduled = Instant.ofEpochMilli(alarm.triggerAtTime)
        assertTrue(scheduled.isAfter(before))
        val local = scheduled.atZone(ZoneId.systemDefault())
        assertEquals(8, local.hour)
        assertEquals(30, local.minute)
        StudyReminderReceiver().onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        assertEquals(1, alarms.scheduledAlarms.size)
        reminders.bind(42)
        assertFalse(reminders.enabled)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test fun `enabling reminders without a server session stores preference without scheduling`() {
        val reminders = StudyReminders(context)
        allowNotifications()
        PersistentCookieJar(context).clear()
        reminders.bind(41)
        reminders.update(41, true, 20, 15).getOrThrow()
        assertTrue(StudyReminders(context).enabled)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    private fun allowNotifications() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(true)
    }

    private fun rememberSession() {
        val url = "https://quiz.example/api/v1/".toHttpUrl()
        PersistentCookieJar(context).saveFromResponse(url,
            listOf(Cookie.Builder().name("sessionid").value("sample-session").hostOnlyDomain(url.host).path("/").build()))
    }
}

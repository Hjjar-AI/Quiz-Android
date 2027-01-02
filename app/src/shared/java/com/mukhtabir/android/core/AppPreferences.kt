@file:Suppress("DEPRECATION")

package com.mukhtabir.android.core

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.core.content.edit
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemePreference { SYSTEM, LIGHT, DARK, IRIS, BLOSSOM, LAGOON, SLATE, INK, AMBER, RUBY, MIDNIGHT, ONYX, CONTRAST, FOOD_DELIVERY, FITNESS_TRACKER, WEATHER, MATERIAL_YOU_LIGHT, MATERIAL_YOU_DARK }

data class DisplayPreferences(val perPage: Int = 0, val difficulty: String = "",
    val font: String = "default", val autoAdvance: Boolean = false, val sound: Boolean = true,
    val haptics: Boolean = false, val activityHeatmap: Boolean = false,
    val readingSize: Int = 100, val readingLeading: Int = 100,
    val readingParagraphs: Int = 100, val readingWidth: String = "full")

class AppPreferences(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(readTheme())
    val theme = _theme.asStateFlow()

    private val _language = MutableStateFlow(languageChoice(preferences.getString(KEY_LANGUAGE, null)))
    val language = _language.asStateFlow()

    private val _display = MutableStateFlow(DisplayPreferences(
        perPage = preferences.getInt("per_page", 0).takeIf { it in setOf(10, 20, 50, 100) } ?: 0,
        difficulty = preferences.getString("difficulty", "").orEmpty().takeIf { it in setOf("easy", "medium", "hard") }.orEmpty(),
        font = preferences.getString("font", "default").takeIf { it in SUPPORTED_FONTS } ?: "default",
        autoAdvance = preferences.getBoolean("auto_advance", false), sound = preferences.getBoolean("sound", true),
        haptics = preferences.getBoolean("haptics", false),
        activityHeatmap = preferences.getBoolean("activity_heatmap", false),
        readingSize = preferences.getInt("reading_size", 100).coerceIn(90, 160),
        readingLeading = preferences.getInt("reading_leading", 100).coerceIn(100, 160),
        readingParagraphs = preferences.getInt("reading_paragraphs", 100).takeIf { it in setOf(100, 150, 200) } ?: 100,
        readingWidth = preferences.getString("reading_width", "full").takeIf { it in setOf("full", "comfortable", "focused") } ?: "full"))
    val display = _display.asStateFlow()
    fun setDisplay(value: DisplayPreferences) {
        require(value.perPage in setOf(0, 10, 20, 50, 100) && value.difficulty in setOf("", "easy", "medium", "hard") && value.font in SUPPORTED_FONTS)
        require(value.readingSize in 90..160 && value.readingLeading in 100..160 &&
            value.readingParagraphs in setOf(100, 150, 200) && value.readingWidth in setOf("full", "comfortable", "focused"))
        preferences.edit {
            putInt("per_page", value.perPage)
            putString("difficulty", value.difficulty)
            remove("compact")
            putString("font", value.font)
            putBoolean("auto_advance", value.autoAdvance)
            putBoolean("sound", value.sound)
            putBoolean("haptics", value.haptics)
            putBoolean("activity_heatmap", value.activityHeatmap)
            putInt("reading_size", value.readingSize)
            putInt("reading_leading", value.readingLeading)
            putInt("reading_paragraphs", value.readingParagraphs)
            putString("reading_width", value.readingWidth)
        }
        _display.value = value
    }
    fun resetDisplay() = setDisplay(_display.value.copy(perPage = 0, difficulty = ""))
    fun resetReading() = setDisplay(_display.value.copy(font = "default", readingSize = 100,
        readingLeading = 100, readingParagraphs = 100, readingWidth = "full"))

    fun setTheme(value: ThemePreference) {
        preferences.edit { putString(KEY_THEME, value.name) }
        _theme.value = value
    }

    fun setLanguage(value: String) {
        val normalized = languageChoice(value)
        preferences.edit { putString(KEY_LANGUAGE, normalized) }
        _language.value = normalized
    }

    private fun readTheme(): ThemePreference = runCatching {
        ThemePreference.valueOf(preferences.getString(KEY_THEME, null) ?: ThemePreference.IRIS.name)
    }.getOrDefault(ThemePreference.IRIS)

    companion object {
        val DARK_THEMES = setOf(ThemePreference.DARK, ThemePreference.MIDNIGHT, ThemePreference.ONYX, ThemePreference.FITNESS_TRACKER, ThemePreference.WEATHER, ThemePreference.MATERIAL_YOU_DARK)
        val SUPPORTED_FONTS = setOf("default", "system", "noto-arabic", "tajawal", "cairo", "ibm-plex-arabic", "amiri", "inter", "outfit")
        const val LANGUAGE_SYSTEM = "system"
        const val LANGUAGE_ARABIC = "ar"
        val SUPPORTED_LANGUAGES = setOf(LANGUAGE_SYSTEM, "ar", "en")
        private const val PREFERENCES_NAME = "mukhtabir_preferences"
        private const val KEY_THEME = "theme"
        private const val KEY_LANGUAGE = "language"

        private fun languageChoice(value: String?): String =
            value?.takeIf { it in SUPPORTED_LANGUAGES } ?: LANGUAGE_SYSTEM

        internal fun resolveLocale(value: String?, systemLocale: Locale): Locale =
            when (val choice = languageChoice(value)) {
                LANGUAGE_SYSTEM -> if (systemLocale.language in SUPPORTED_LANGUAGES) systemLocale
                    else Locale.forLanguageTag(LANGUAGE_ARABIC)
                else -> Locale.forLanguageTag(choice)
            }

        @SuppressLint("AppBundleLocaleChanges") // Main and Demo both package all locales in their app bundles.
        fun wrapContext(context: Context): Context {
            val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            val locale = resolveLocale(
                preferences.getString(KEY_LANGUAGE, null),
                Resources.getSystem().configuration.locale,
            )
            Locale.setDefault(locale)
            val configuration = Configuration(context.resources.configuration)
            configuration.setLocale(locale)
            configuration.setLayoutDirection(locale)
            return context.createConfigurationContext(configuration)
        }
    }
}

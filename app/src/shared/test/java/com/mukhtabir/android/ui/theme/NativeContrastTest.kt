package com.mukhtabir.android.ui.theme

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.mukhtabir.android.core.ThemePreference
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class NativeContrastTest {
    private fun contrast(ink: Color, surface: Color) = ColorUtils.calculateContrast(ink.toArgb(), surface.toArgb())
    @Test fun `passing seed stays unchanged and opaque`() {
        val result = contrastInk(Color.Black.copy(alpha = .3f), listOf(Color.White), 4.5)
        assertEquals(Color.Black, result); assertEquals(1f, result.alpha, 0f)
    }
    @Test fun `weak ink on light and dark surfaces reaches requested text contrast`() {
        listOf(Color.White, Color.Black).forEach { background ->
            val result = contrastInk(Color.Gray, listOf(background), 7.0)
            assertTrue(contrast(result, background) >= 7.0)
        }
    }
    @Test fun `derived ink passes across every supplied similar surface`() {
        val backgrounds = listOf(Color(0xFFF2E8DC), Color(0xFFE6DAC8))
        val result = contrastInk(Color(0xFFB69E86), backgrounds, 4.5)
        backgrounds.forEach { assertTrue(contrast(result, it) >= 4.5) }
    }
    @Test fun `all palettes keep reading text feedback and boundaries legible`() {
        for (theme in ThemePreference.values()) for (systemDark in listOf(false, true)) {
            val colors = previewThemeColors(theme, systemDark)
            val reading = readingSurfaces(colors)
            val readerBackgrounds = listOf(reading.question, reading.choice)
            val feedbackBackgrounds = listOf(
                colors.background, colors.surface, colors.surfaceVariant,
                colors.primaryContainer, colors.secondaryContainer, colors.tertiaryContainer,
            ) + readerBackgrounds
            val ink = contrastInk(colors.error, feedbackBackgrounds + colors.errorContainer, 4.5)
            val context = "$theme dark=$systemDark"
            for (background in readerBackgrounds) {
                assertEquals(context, 1f, background.alpha, 0f)
                assertTrue("$context reader text", contrast(colors.onSurface, background) >= 4.5)
                assertTrue("$context reader border", contrast(reading.border, background) >= 3.0)
            }
            for (background in feedbackBackgrounds + colors.errorContainer) {
                assertTrue("$context feedback", contrast(ink, background) >= 4.5)
            }
        }
    }

    @Test fun `light reading surfaces move toward card tone and dark keeps its previous blend`() {
        val light = previewThemeColors(ThemePreference.LIGHT, false)
        val lightReading = readingSurfaces(light)
        assertTrue(lightReading.question.luminance() > lightReading.choice.luminance())
        assertTrue(lightReading.choice.luminance() > light.background.luminance())
        assertTrue(lightReading.question.luminance() < light.surface.luminance())

        val dark = previewThemeColors(ThemePreference.DARK, true)
        val darkReading = readingSurfaces(dark)
        assertEquals(lerp(dark.background, dark.onBackground, .11f), darkReading.question)
        assertEquals(lerp(dark.background, dark.onBackground, .055f), darkReading.choice)
    }

    @Test fun `system theme follows light and dark selection while fixed themes stay stable`() {
        assertNotEquals(previewThemeColors(ThemePreference.SYSTEM, false).background, previewThemeColors(ThemePreference.SYSTEM, true).background)
        ThemePreference.values().filter { it != ThemePreference.SYSTEM }.forEach {
            assertEquals(it.name, previewThemeColors(it, false).background, previewThemeColors(it, true).background)
        }
    }

    @Test fun `selected containers follow each palette and keep their text readable`() {
        for (theme in ThemePreference.values()) for (systemDark in listOf(false, true)) {
            val colors = previewThemeColors(theme, systemDark)
            val context = "$theme dark=$systemDark"
            assertEquals(context, lerp(colors.surface, colors.primary, .14f), colors.primaryContainer)
            assertEquals(context, lerp(colors.surface, colors.primary, .09f), colors.secondaryContainer)
            assertEquals(context, lerp(colors.surface, colors.outline, .30f), colors.outlineVariant)
            assertTrue("$context primary container text", contrast(colors.onPrimaryContainer, colors.primaryContainer) >= 4.5)
            assertTrue("$context secondary container text", contrast(colors.onSecondaryContainer, colors.secondaryContainer) >= 4.5)
            assertTrue("$context tertiary container text", contrast(colors.onTertiaryContainer, colors.tertiaryContainer) >= 4.5)
        }
    }

    @Test fun `every palette provides opaque background and native text colors`() {
        for (theme in ThemePreference.values()) for (dark in listOf(false, true)) {
            val colors = previewThemeColors(theme, dark)
            for (color in listOf(colors.background, colors.surface, colors.onBackground, colors.onSurface)) {
                assertEquals("$theme dark=$dark", 1f, color.alpha, 0f)
            }
        }
    }
}

package com.mukhtabir.android.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import com.mukhtabir.android.shared.R
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 33])
class AppFontsTest {
    @Test fun `reading font weights match the bundled variable and static faces`() {
        assertTrue(supportsAppFontWeights("cairo"))
        assertFalse(supportsAppFontWeights("amiri"))
        val cairo = appFontFamily(R.font.cairo, "cairo") as FontListFontFamily
        val amiri = appFontFamily(R.font.amiri, "amiri") as FontListFontFamily
        assertEquals(listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold),
            cairo.map { it.weight })
        assertEquals(listOf(FontWeight.Normal, FontWeight.Bold), amiri.map { it.weight })
        assertEquals(Font(R.font.amiri), amiri.first())
        assertEquals(Font(R.font.amiri_bold, weight = FontWeight.Bold), amiri.last())
        assertEquals(FontFamily.Default, appFontFamily(0, "system"))
    }

    @Config(sdk = [23, 25])
    @Test fun `legacy devices fall back to one static face for a bundled variable font`() {
        assertFalse(supportsAppFontWeights("cairo"))
        val cairo = appFontFamily(R.font.cairo, "cairo") as FontListFontFamily
        val amiri = appFontFamily(R.font.amiri, "amiri") as FontListFontFamily
        assertEquals(listOf(FontWeight.Normal), cairo.map { it.weight })
        assertEquals(amiri.first(), cairo.single())
        assertEquals(Font(R.font.amiri_bold, weight = FontWeight.Bold), amiri.last())
        assertEquals(FontFamily.Default, appFontFamily(0, "system"))
    }
}

package com.mukhtabir.android.core

import com.mukhtabir.android.data.remote.PublicConfigDto
import com.mukhtabir.android.data.remote.StartSessionRequest
import com.mukhtabir.android.data.remote.UserDto
import com.mukhtabir.android.util.QuestionContentLimits
import com.mukhtabir.android.util.arabicSearchKey
import com.mukhtabir.android.util.contentLength
import com.mukhtabir.android.util.formatCalendarDate
import com.mukhtabir.android.util.formatDecimal
import com.mukhtabir.android.util.formatLocalDateTime
import com.mukhtabir.android.util.formatLongDate
import com.mukhtabir.android.util.formatNumber
import com.mukhtabir.android.util.formatSessionDuration
import java.util.Locale
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class LearningPrimitivesTest {
    @Test fun `blueprint use needs both exact grants regardless of the role name`() {
        val use = "tests.use_blueprint"
        val manage = "admin.blueprints"
        val user = UserDto(41, "sample", role = "admin")
        for (grants in listOf(emptyList(), listOf(use), listOf(manage))) {
            assertFalse(user.copy(capabilities = grants).hasAll(use, manage))
        }
        val granted = user.copy(capabilities = listOf(use, manage, ""))
        assertTrue(granted.hasAll(use, manage))
        assertFalse(granted.has(""))
        assertFalse(granted.has("Tests.use_blueprint"))
        assertFalse(granted.hasAny())
        assertTrue(granted.hasAll())
        assertFalse((null as UserDto?).hasOrFalse(use))
    }

    @Test fun `question limits count code points including combining marks`() {
        assertEquals(1, "🧠".contentLength())
        assertEquals(2, "مُ".contentLength())
        assertEquals(QuestionContentLimits.QUESTION, "🧠".repeat(4_000).contentLength())
        assertEquals(QuestionContentLimits.EXPLANATION, 4_000)
        assertEquals(QuestionContentLimits.CASE_STEM, 4_000)
        assertEquals(QuestionContentLimits.CHOICE + 1, "أ".repeat(501).contentLength())
        assertEquals(15, PublicConfigDto().maxChoices)
        assertEquals(QuestionContentLimits.MAX_CHOICES, PublicConfigDto().maxChoices)
    }

    @Test fun `clock formatting isolates digits and rolls over at an hour`() = withLocale(Locale.US) {
        assertEquals("\u206600:00\u2069", formatSessionDuration(-1))
        assertEquals("\u206659:59\u2069", formatSessionDuration(3_599))
        assertEquals("\u206601:00:00\u2069", formatSessionDuration(3_600))
    }

    @Test fun `Arabic output uses localized digits and date errors preserve original text`() =
        withLocale(Locale.forLanguageTag("ar-EG")) {
            assertEquals("٤٢", formatNumber(42))
            assertTrue(formatDecimal(4.5).startsWith("٤"))
            assertTrue(formatSessionDuration(61).contains('١'))
            for (invalid in listOf("broken", "2026-02-29", "")) {
                assertEquals(invalid, formatLongDate(invalid))
                assertEquals(invalid, formatLocalDateTime(invalid))
                assertEquals(invalid, formatCalendarDate(invalid))
            }
            assertNotEquals("2024-02-29", formatCalendarDate("2024-02-29"))
        }

    @Test fun `Arabic search equates vowel marks alef and final ya variants`() {
        assertEquals("الي", "إِلَى".arabicSearchKey())
        assertEquals("اااا", "أإآٱ".arabicSearchKey())
        assertEquals("ID: 42, ح", "ID: 42, ح".arabicSearchKey())
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Test fun `request ids distinguish omitted and explicitly empty even when defaults are encoded`() {
        val json = Json { encodeDefaults = true }
        val request = StartSessionRequest(limit = 3)
        assertFalse("question_ids" in json.encodeToJsonElement(request).jsonObject)
        assertTrue(json.encodeToJsonElement(request.copy(questionIds = emptyList())).jsonObject
            .getValue("question_ids").jsonArray.isEmpty())
    }

    private fun withLocale(locale: Locale, assertions: () -> Unit) {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(locale)
            assertions()
        } finally {
            Locale.setDefault(original)
        }
    }
}

package com.mukhtabir.android.ui.components

import com.mukhtabir.android.data.remote.StreakDayDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownAndChartTest {
    @Test fun `reading scripts accept nested parentheses and preserve surrounding markdown`() {
        val source = "H~(2)~O and x^(n + (1))^, with **bold** and [a~(b)~](https://example.test/a~(c)~)"
        val expected = "H<sub>2</sub>O and x<sup>n + (1)</sup>, with **bold** and [a<sub>b</sub>](https://example.test/a~(c)~)"
        assertEquals(expected, scriptMarkdown(source))
        assertEquals(expected, scriptMarkdown(expected))
    }

    @Test fun `reading scripts leave literal delimiters escapes and code examples intact`() {
        val literal = """
            Escaped \^(2)^ and unclosed ~(1
            <span title="^(2)^">example</span>
            ``code ` with ~(5)~``
            ~~~text
            ^(4)^
            ~~~
                ~(6)~
        """.trimIndent()
        val source = "$literal\nOutside code: a^(7)^"
        assertEquals("$literal\nOutside code: a<sup>7</sup>", scriptMarkdown(source))
    }

    @Test fun `activity chart sorts days and preserves leap day weekday alignment`() {
        val leap = StreakDayDto("2024-02-29", sessions = 1)
        val last = StreakDayDto("2024-03-01", questions = 30)
        assertEquals(listOf(null, null, null, leap, last), activityCalendarCells(listOf(last, leap)))
        assertTrue(activityCalendarCells(emptyList()).isEmpty())
    }

    @Test fun `activity chart includes session-only days and applies question-count thresholds`() {
        val day = StreakDayDto("2024-03-01")
        val days = listOf(day, day.copy(sessions = 1), day.copy(questions = 9),
            day.copy(questions = 10), day.copy(questions = 29), day.copy(questions = 30))
        assertEquals(listOf(0, 1, 1, 2, 2, 3), days.map(ActivityCalendarTokens::levelIndex))
    }
}

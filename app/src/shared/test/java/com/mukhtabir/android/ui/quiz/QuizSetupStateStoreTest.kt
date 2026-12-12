package com.mukhtabir.android.ui.quiz

import android.app.Application
import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import com.mukhtabir.android.core.AppPreferences
import com.mukhtabir.android.core.QuizResumeTarget
import com.mukhtabir.android.data.remote.SessionQuestionDto
import com.mukhtabir.android.data.remote.SessionQuestionPageDto
import com.mukhtabir.android.data.remote.TestMode
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class QuizSetupStateStoreTest {
    private val preferences get() = AppPreferences(RuntimeEnvironment.getApplication())

    @Test fun `restore keeps book setup but excludes private question and answer state`() {
        val handle = SavedStateHandle()
        val store = QuizSetupStateStore(handle, 41, preferences)
        store.persist(QuizUiState(mode = TestMode.RECALL, source = QuizSource.BOOK, selectedBook = "Book A",
            selectedCategoryIds = setOf(7), selectedTags = setOf("tag"), additionalTags = "another",
            verifiedOnly = true, requestedCount = "13", selectionStrategy = "review",
            preAnswer = "Private answer", selectedAnswer = 1,
            questionPage = SessionQuestionPageDto(0, 1, SessionQuestionDto(14, "Private question"))))

        val restored = QuizSetupStateStore(handle, 41, preferences).restore(canUseBlueprint = false)
        assertEquals(TestMode.RECALL, restored.mode)
        assertEquals("Book A", restored.selectedBook)
        assertEquals(setOf(7L), restored.selectedCategoryIds)
        assertEquals(setOf("tag"), restored.selectedTags)
        assertEquals("another", restored.additionalTags)
        assertTrue(restored.verifiedOnly)
        assertEquals("13", restored.requestedCount)
        assertEquals("review", restored.selectionStrategy)
        assertTrue(restored.preAnswer.isEmpty())
        assertNull(restored.selectedAnswer)
        assertNull(restored.questionPage)
    }

    @Test fun `blueprint is read only with permission and another account cannot restore setup`() {
        val handle = SavedStateHandle()
        val original = QuizSetupStateStore(handle, 41, preferences)
        original.persist(QuizUiState(source = QuizSource.BLUEPRINT, selectedBlueprintId = 5, difficulty = "hard"))
        assertEquals(5L, original.restore(canUseBlueprint = true).selectedBlueprintId)
        val revoked = original.restore(canUseBlueprint = false)
        assertEquals(QuizSource.BOOK, revoked.source)
        assertNull(revoked.selectedBlueprintId)
        assertEquals("hard", revoked.difficulty)

        val foreign = QuizSetupStateStore(handle, 42, preferences).restore(canUseBlueprint = true)
        assertNull(foreign.selectedBlueprintId)
        assertNull(foreign.difficulty)
        assertNull(handle.get<Bundle>("quiz_setup"))
    }

    @Test fun `saved finish marker requires a matching session identity`() {
        val handle = SavedStateHandle()
        val store = QuizSetupStateStore(handle, 41, preferences)
        val finishing = QuizUiState(finishPending = true)
        store.persist(finishing)
        assertFalse(store.restore(canUseBlueprint = false).recoveryRequired)
        store.persist(finishing, sessionId = "pending-session")
        val restored = store.restore(canUseBlueprint = false)
        assertTrue(restored.finishPending)
        assertTrue(restored.recoveryRequired)
    }

    @Test fun `pending session check restores its exact identity only for its owner`() {
        val handle = SavedStateHandle()
        val original = QuizSetupStateStore(handle, 41, preferences)
        val target = QuizResumeTarget(41, TestMode.RECALL, "saved-recall")
        original.rememberSessionCheck(target)

        val reopened = QuizSetupStateStore(handle, 41, preferences)
        assertEquals(target, reopened.restoreSessionCheck())
        assertNull(QuizSetupStateStore(handle, 42, preferences).restoreSessionCheck())
        reopened.clearSessionCheck()
        assertNull(original.restoreSessionCheck())
    }
}

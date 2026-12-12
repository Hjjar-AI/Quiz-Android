package com.mukhtabir.android.ui.quiz

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.mukhtabir.android.core.AppPreferences
import com.mukhtabir.android.core.PendingSessionFinish
import com.mukhtabir.android.core.QuizPreset
import com.mukhtabir.android.core.QuizResumeTarget
import com.mukhtabir.android.core.SessionDraftKind
import com.mukhtabir.android.core.SessionDraftStore
import com.mukhtabir.android.data.remote.*
import com.mukhtabir.android.testing.HttpViewModelTest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class,
    shadows = [TransportMasterKeysShadow::class, TransportPreferencesShadow::class])
class QuizEngineTest : HttpViewModelTest() {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val store by lazy { SessionDraftStore(context).also { it.bind(41).getOrThrow() } }
    private val recallSession = "recall-1"
    private val hiddenPage = """{"index":0,"total":2,"question":{"id":13,"text":"Recall this","choices":[],"choices_hidden":true}}"""

    private fun revealPage(preAnswer: String = "My prediction", savedAnswer: Int? = null): String {
        val page = SessionQuestionPageDto(0, 2, SessionQuestionDto(13, "Recall this", listOf("A", "B")),
            savedAnswer = savedAnswer, savedConfidence = 3.takeIf { savedAnswer != null },
            savedPreAnswer = preAnswer, savedIsCorrect = savedAnswer?.let { it == 1 })
        return Json.encodeToString(SessionQuestionPageDto.serializer(), page)
    }

    @Test fun `recall reveal saves the prediction and stays on the same question`() {
        val revealed = AtomicBoolean(false)
        val vm = recall { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/recall/question/" -> envelope(if (revealed.get()) revealPage("My prediction") else hiddenPage)
            "/api/v1/recall/answer/" -> {
                revealed.set(true)
                feedback()
            }
            else -> null
        } }
        assertFalse(vm.state.value.choicesRevealed)
        vm.revealRecallChoices()
        vm.next()
        assertFalse(vm.selectAnswer(1))
        assertTrue(answerWrites().isEmpty())

        vm.updatePreAnswer("My prediction")
        assertEquals(SessionDraftKind.RECALL_TEXT, store.read(41).getOrThrow()?.kind)
        vm.revealRecallChoices()
        await(vm.state) { it.choicesRevealed && !it.isLoading && it.pendingDraft == null }
        val answer = answerWrites().single().bodyObject()
        assertEquals("same", answer.getValue("action").jsonPrimitive.content)
        assertEquals(0, answer.getValue("expected_index").jsonPrimitive.int)
        assertEquals("My prediction", answer.getValue("pre_answer").jsonPrimitive.content)
        assertFalse("answer" in answer)
        assertEquals(0, vm.state.value.questionPage?.index)
        assertNull(store.read(41).getOrThrow())
    }

    @Test fun `busy answer ignores a competing tap and wrong feedback permits one reflection`() {
        val vm = recall()
        val gate = holdResponse(feedback(correct = false))
        assertFalse(vm.selectAnswer(0))
        assertFalse(vm.selectAnswer(3))
        try {
            assertTrue(vm.selectAnswer(2))
            assertTrue(gate.awaitRequest())
            assertEquals(2, store.read(41).getOrThrow()?.answer)
            assertFalse(vm.selectAnswer(1))
            vm.selectConfidence(1)
            assertEquals(3, vm.state.value.confidence)
            assertEquals(1, answerWrites().size)
        } finally {
            gate.release()
        }
        await(vm.state) { it.showFeedback && !it.isLoading && it.pendingDraft == null }
        assertEquals(false, vm.state.value.isCorrect)
        assertFalse(vm.selectAnswer(1))
        vm.selectConfidence(4)
        vm.recordReflection("unsupported")
        assertEquals(1, answerWrites().size)

        respond = { feedback(correct = false) }
        vm.recordReflection("misread")
        await(vm.state) { it.errorReason == "misread" && !it.isLoading && it.pendingDraft == null }
        vm.recordReflection("guessed")
        assertEquals(2, answerWrites().size)
        assertEquals("misread", answerWrites().last().bodyObject().getValue("error_reason").jsonPrimitive.content)
        assertNull(store.read(41).getOrThrow())

        vm.selectConfidence(2)
        await(vm.state) { !it.isLoading && it.pendingDraft == null && it.questionPage?.savedConfidence == 2 }
        assertEquals(2, answerWrites().last().bodyObject().getValue("confidence").jsonPrimitive.int)
    }

    @Test fun `lost answer acknowledgement reconciles from the owned page without another write`() {
        val committed = AtomicBoolean(false)
        val vm = recall { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/recall/question/" -> envelope(revealPage(savedAnswer = 1.takeIf { committed.get() }))
            "/api/v1/recall/status/" -> if (committed.get()) envelope(
                """{"session_id":"$recallSession","question_ids":[13,14],"current_index":0,"is_active":true}""",
            ) else null
            "/api/v1/recall/answer/" -> {
                committed.set(true)
                MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            }
            else -> null
        } }
        assertTrue(vm.selectAnswer(1))
        await(vm.state) { !it.isLoading && it.recoveryRequired && it.pendingDraft != null }
        assertEquals(1, store.read(41).getOrThrow()?.answer)
        assertFalse(vm.selectAnswer(2))
        vm.initialize()
        await(vm.state) { !it.isLoading && !it.recoveryRequired && it.pendingDraft == null && it.selectedAnswer == 1 }
        assertNull(store.read(41).getOrThrow())
        assertEquals(1, answerWrites().size)
    }

    @Test fun `lost finish keeps its marker and recovers the saved receipt without replay`() {
        val finished = AtomicBoolean(false)
        val vm = recall { request -> if (request.requestUrl?.encodedPath != "/api/v1/recall/results/") null
            else if (request.method == "POST") {
                finished.set(true)
                MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            } else if (finished.get()) envelope(
                """{"correct_count":0,"total_questions":2,"accuracy":0,"total_time":15,"answered_count":0,"source_session_id":"$recallSession","history_id":77,"mode":"recall"}""",
            ) else errorResponse(404) }
        vm.finish()
        await(vm.state) { it.finishPending && it.recoveryRequired && !it.isLoading }
        assertEquals(PendingSessionFinish(recallSession, "recall"), store.readFinish(41).getOrThrow())
        vm.finish()
        vm.initialize()
        val result = await(vm.state) { it.results != null && !it.isLoading }
        assertEquals(77L, result.results?.historyId)
        assertNull(result.session)
        assertNull(store.readFinish(41).getOrThrow())
        val calls = requests.filter { it.requestUrl?.encodedPath == "/api/v1/recall/results/" }
        assertEquals(listOf("POST", "GET"), calls.map { it.method })
        assertEquals(recallSession, calls.last().requestUrl?.queryParameter("session_id"))
    }

    @Test fun `confirmed pause exits once and clears the active question`() {
        val vm = recall()
        val gate = holdResponse(envelope("null"))
        val pauseResponse = respond
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/recall/pause/" -> pauseResponse(request)
            "/api/v1/recall/status/" -> envelope(recallProgress(active = false, index = 0))
            else -> errorResponse(404)
        } }
        val exited = CompletableDeferred<Unit>()
        try {
            vm.pauseAndExit { exited.complete(Unit) }
            assertTrue(gate.awaitRequest())
            vm.pauseAndExit { fail("A competing pause must not exit") }
            assertFalse(exited.isCompleted)
        } finally {
            gate.release()
        }
        await(vm.state) { it.session == null && !it.isLoading }
        runBlocking { withTimeout(5_000) { exited.await() } }
        assertNull(vm.state.value.questionPage)
        val pause = requests.single { it.method == "POST" && it.requestUrl?.encodedPath == "/api/v1/recall/pause/" }
        assertEquals(recallSession, pause.bodyObject().getValue("session_id").jsonPrimitive.content)
        val check = requests.single { it.requestUrl?.encodedPath == "/api/v1/recall/status/" &&
            it.requestUrl?.queryParameter("session_id") == recallSession }
        assertTrue(requests.indexOf(check) > requests.indexOf(pause))
    }

    @Test fun `lost resume response is recovered at the chosen question without another resume`() {
        val active = AtomicBoolean(false)
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/recall/status/" -> envelope(recallProgress(active = active.get(), index = 1))
            "/api/v1/recall/resume/" -> {
                active.set(true)
                MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            }
            "/api/v1/recall/question/" -> envelope(
                """{"index":1,"total":2,"question":{"id":14,"text":"Saved question","choices":[],"choices_hidden":true}}""",
            )
            else -> errorResponse(404)
        } }
        val target = QuizResumeTarget(41, TestMode.RECALL, recallSession)
        val vm = own(QuizViewModel(QuestionService(api), TestSessionService(api), BookmarkService(api),
            CategoryService(api), BlueprintService(api), false, 41, SavedStateHandle(), store,
            AppPreferences(context), ImageRepository(api), initialResume = target))
        val failed = await(vm.state) { !it.isLoading && !it.openingSaved && (it.error != null || it.hasUnknownError) }
        assertNull(failed.session)

        vm.initialize()
        val restored = await(vm.state) { !it.isLoading && !it.openingSaved && it.questionPage != null }
        assertEquals(recallSession, restored.session?.sessionId)
        assertEquals(1, restored.questionPage?.index)
        assertEquals(14L, restored.questionPage?.question?.id)
        assertFalse(restored.choicesRevealed)
        val sessionCalls = requests.filter { it.requestUrl?.encodedPath?.startsWith("/api/v1/recall/") == true }
        assertEquals(listOf("status", "resume", "status", "question"),
            sessionCalls.map { it.requestUrl?.pathSegments?.lastOrNull(String::isNotBlank) })
        for (request in sessionCalls) {
            val id = if (request.method == "POST") request.bodyObject().getValue("session_id").jsonPrimitive.content
                else request.requestUrl?.queryParameter("session_id")
            assertEquals(recallSession, id)
        }
        assertFalse(requests.any { it.requestUrl?.encodedPath in setOf("/api/v1/exam/status/", "/api/v1/study/status/") })
    }

    @Test fun `revoking blueprint use cancels its selection but preserves ordinary setup filters`() = runTest {
        val countPath = "/api/v1/questions/available-count/"
        fun countRequests() = requests.filter { it.requestUrl?.encodedPath == countPath }
        val vm = ready(canUseBlueprint = true) { request ->
            val url = request.requestUrl ?: return@ready null
            when (url.encodedPath) {
                "/api/v1/exam/blueprints/" -> envelope("""{"items":[{"id":5,"name":"Active","is_active":true},{"id":6,"name":"Inactive"}]}""")
                countPath -> when {
                    url.queryParameter("blueprint_id") != null -> envelope("""{"count":3}""")
                    url.queryParameter("difficulty") == "hard" -> envelope("""{"count":4}""")
                    else -> envelope("""{"count":2}""")
                }
                else -> null
            }
        }
        fun awaitCount(expected: Int) = runBlocking {
            // The debounce uses virtual time, while MockWebServer responds on a real thread.
            withTimeout(5_000) {
                while (true) {
                    testScheduler.advanceUntilIdle()
                    val state = vm.state.value
                    state.countError?.let { throw AssertionError("Count request failed", it) }
                    if (!state.isCountLoading && state.availableCount == expected) break
                    delay(10)
                }
            }
        }

        awaitCount(2)
        val initialRequests = countRequests().size
        assertEquals(listOf(5L), vm.state.value.blueprints.map { it.id })
        vm.setSource(QuizSource.BLUEPRINT)
        vm.selectBlueprint(6)
        assertNull(vm.state.value.selectedBlueprintId)
        vm.selectBlueprint(5)
        vm.setDifficulty("hard")
        awaitCount(3)
        val blueprintCount = countRequests().drop(initialRequests).single()
        assertEquals("5", blueprintCount.requestUrl?.queryParameter("blueprint_id"))
        assertEquals("hard", blueprintCount.requestUrl?.queryParameter("difficulty"))
        vm.configureBlueprintPermission(false)
        vm.selectBlueprint(5)
        awaitCount(4)
        assertEquals(QuizSource.BOOK, vm.state.value.source)
        assertNull(vm.state.value.selectedBlueprintId)
        assertTrue(vm.state.value.blueprints.isEmpty())
        assertEquals("hard", vm.state.value.difficulty)
        val ordinaryCount = countRequests().drop(initialRequests + 1).single()
        assertNull(ordinaryCount.requestUrl?.queryParameter("blueprint_id"))
        assertEquals("hard", ordinaryCount.requestUrl?.queryParameter("difficulty"))
    }

    @Test fun `changing the selected book invalidates the first in flight filter response`() = runTest {
        val firstArrival = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val vm = ready { request ->
            when (request.requestUrl?.encodedPath) {
                "/api/v1/questions/source-books/" -> envelope("""{"items":[{"name":"Book A"},{"name":"Book B"}]}""")
                "/api/v1/questions/source-book-filters/" -> {
                    if (request.requestUrl?.queryParameter("source_document") == "Book A") {
                        firstArrival.countDown()
                        check(releaseFirst.await(5, TimeUnit.SECONDS))
                        envelope("""{"source_document":"Book A","categories":[{"id":1,"name":"A"}],"tags":[]}""")
                    } else envelope("""{"source_document":"Book B","categories":[{"id":2,"name":"B"}],"tags":[{"name":"new"}]}""")
                }
                else -> null
            }
        }
        vm.selectBook("unknown")
        assertNull(vm.state.value.selectedBook)
        try {
            vm.selectBook("Book A")
            assertTrue(firstArrival.await(2, TimeUnit.SECONDS))
            vm.toggleCategory(1)
            assertTrue(vm.state.value.selectedCategoryIds.isEmpty())
            vm.selectBook("Book B")
            await(vm.state) { it.bookFiltersFor == "Book B" && !it.bookFiltersLoading }
        } finally {
            releaseFirst.countDown()
        }
        vm.toggleCategory(2)
        vm.toggleTag("new")
        testScheduler.advanceUntilIdle()
        await(vm.state) { !it.isCountLoading && it.availableCount == 2 }
        assertEquals(listOf(2L), vm.state.value.bookCategories.map { it.id })
        assertEquals(setOf(2L), vm.state.value.selectedCategoryIds)
        assertEquals(setOf("new"), vm.state.value.selectedTags)
        val count = requests.last { it.requestUrl?.encodedPath == "/api/v1/questions/available-count/" }
        assertEquals("Book B", count.requestUrl?.queryParameter("source_document"))
        assertEquals("[2]", count.requestUrl?.queryParameter("category_ids"))
        assertEquals("""["new"]""", count.requestUrl?.queryParameter("tags_filter"))
    }

    @Test fun `a pending blueprint count cannot restore selection after capability loss`() = runTest {
        val pendingCount = CompletableDeferred<Continuation<Int>>()
        val blueprintJobFinished = CompletableDeferred<Unit>()
        val questions = object : LearnerQuestions by QuestionService(api) {
            override suspend fun availableCount(
                categoryIds: List<Long>, difficulty: String?, verifiedOnly: Boolean, useBookmarks: Boolean,
                useSrs: Boolean, tags: List<String>, blueprintId: Long?, sourceDocument: String?,
            ): Int {
                if (blueprintId == null) return 2
                check(blueprintId == 5L)
                currentCoroutineContext().job.invokeOnCompletion { blueprintJobFinished.complete(Unit) }
                return suspendCoroutine { pendingCount.complete(it) }
            }
        }
        val vm = ready(canUseBlueprint = true, questions = questions) { request ->
            if (request.requestUrl?.encodedPath == "/api/v1/exam/blueprints/") {
                envelope("""{"items":[{"id":5,"name":"Selected","is_active":true}]}""")
            } else null
        }
        vm.setSource(QuizSource.BLUEPRINT)
        vm.selectBlueprint(5)
        val staleResponse = withTimeout(5_000) { pendingCount.await() }
        try {
            vm.configureBlueprintPermission(false)
            withTimeout(5_000) {
                vm.state.first { it.source == QuizSource.BOOK && !it.isCountLoading && it.availableCount == 2 }
            }
        } finally {
            staleResponse.resume(99)
        }
        withTimeout(5_000) { blueprintJobFinished.await() }
        assertNull(vm.state.value.selectedBlueprintId)
        assertNull(vm.state.value.countError)
        assertEquals(2, vm.state.value.availableCount)
    }

    private fun recall(extraResponse: (RecordedRequest) -> MockResponse? = { null }): QuizViewModel {
        val vm = ready(extraResponse = extraResponse)
        vm.startPreset(QuizPreset(TestMode.RECALL, listOf(13L, 14L), "Recall"))
        await(vm.state) { it.session?.sessionId == recallSession && it.questionPage != null && !it.isLoading }
        return vm
    }

    private fun ready(
        canUseBlueprint: Boolean = false,
        questions: LearnerQuestions = QuestionService(api),
        extraResponse: (RecordedRequest) -> MockResponse? = { null },
    ): QuizViewModel {
        respond = { request -> extraResponse(request) ?: when (request.requestUrl?.encodedPath) {
            "/api/v1/recall/start/recall/" -> envelope(
                """{"session_id":"$recallSession","mode":"recall","question_ids":[13,14]}""",
            )
            "/api/v1/recall/question/" -> envelope(revealPage())
            "/api/v1/exam/status/", "/api/v1/study/status/", "/api/v1/recall/status/" -> envelope("{}")
            "/api/v1/questions/categories/", "/api/v1/questions/tags/", "/api/v1/questions/source-books/" ->
                envelope("""{"items":[]}""")
            "/api/v1/questions/bookmarks/count/", "/api/v1/questions/srs-due-count/" -> envelope("""{"count":0}""")
            "/api/v1/questions/available-count/" -> envelope("""{"count":2}""")
            else -> errorResponse(404)
        } }
        val vm = own(QuizViewModel(questions, TestSessionService(api), BookmarkService(api),
            CategoryService(api), BlueprintService(api), canUseBlueprint, 41, SavedStateHandle(), store,
            AppPreferences(context), ImageRepository(api)))
        await(vm.state) { it.setupLoaded && !it.isLoading }
        return vm
    }

    private fun answerWrites() = requests.filter { it.method == "POST" && it.requestUrl?.encodedPath == "/api/v1/recall/answer/" }
    private fun recallProgress(active: Boolean, index: Int) =
        """{"session_id":"$recallSession","question_ids":[13,14],"current_index":$index,"is_active":$active}"""
    private fun RecordedRequest.bodyObject() = Json.parseToJsonElement(body.clone().readUtf8()).jsonObject
    private fun feedback(correct: Boolean = true) = envelope("""{"new_index":0,"is_correct":$correct,"explanation":"Saved"}""")
}

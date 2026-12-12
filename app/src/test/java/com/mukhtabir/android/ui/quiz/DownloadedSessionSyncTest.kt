package com.mukhtabir.android.ui.quiz

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.mukhtabir.android.core.AppPreferences
import com.mukhtabir.android.core.DownloadedSession
import com.mukhtabir.android.core.SessionDraft
import com.mukhtabir.android.core.SessionDraftKind
import com.mukhtabir.android.core.SessionDraftStore
import com.mukhtabir.android.data.remote.*
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class,
    shadows = [TransportMasterKeysShadow::class, TransportPreferencesShadow::class])
class DownloadedSessionSyncTest {
    private lateinit var context: Context
    private lateinit var store: SessionDraftStore
    private lateinit var server: MockWebServer
    private val owners = ViewModelStore()
    private val writes = CopyOnWriteArrayList<JsonObject>()
    @Volatile private var savedAnswer: Int? = null
    @Volatile private var savedConfidence: Int? = null
    private var loseAnswerResponse = false
    private var foreignBundle = false
    @Volatile private var pauseFails = false
    @Volatile private var losePauseResponse = false
    @Volatile private var paused = false
    private val pauseWrites = AtomicInteger()
    private var modelId = 0
    private val draft = SessionDraft("session-1", "study", 13, 0, SessionDraftKind.ANSWER, answer = 1, confidence = 3)
    private fun page() = SessionQuestionPageDto(0, 1,
        SessionQuestionDto(13, "Saved question", listOf("A", "B"), correctAnswer = 1),
        savedAnswer = savedAnswer, savedConfidence = savedConfidence, savedIsCorrect = savedAnswer?.let { it == 1 })
    private fun snapshot(queued: Boolean = true, mode: String = "study") = DownloadedSession(
        ExamSessionDto("session-1", mode, listOf(13)), listOf(page()),
        answers = if (queued) listOf(draft.copy(mode = mode)) else emptyList(), timerDisabled = true)
    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        store = SessionDraftStore(context).also { it.bind(41).getOrThrow() }
        store.writeDownloadedSession(41, snapshot()).getOrThrow()
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty().substringBefore('?')
                return when (path) {
                    "/api/v1/auth/csrf/" -> envelope("""{"token":"csrf"}""")
                    "/api/v1/study/questions/" -> envelope(Json.encodeToString(SessionQuestionBundleDto.serializer(),
                        SessionQuestionBundleDto(if (foreignBundle) "foreign-session" else "session-1", listOf(page()))))
                    "/api/v1/study/question/" -> envelope(Json.encodeToString(SessionQuestionPageDto.serializer(), page()))
                    "/api/v1/study/status/" -> envelope("""{"session_id":"session-1","question_ids":[13],"current_index":0,"is_active":${!paused}}""")
                    "/api/v1/study/answer/" -> {
                        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
                        writes += body
                        savedAnswer = body["answer"]?.jsonPrimitive?.intOrNull
                        savedConfidence = body["confidence"]?.jsonPrimitive?.intOrNull
                        if (loseAnswerResponse) MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
                        else envelope("""{"new_index":0,"is_correct":true,"explanation":"Saved"}""")
                    }
                    "/api/v1/study/pause/" -> {
                        pauseWrites.incrementAndGet()
                        if (pauseFails) MockResponse().setResponseCode(503)
                            .setBody("""{"code":503,"message":"unavailable"}""")
                        else {
                            paused = true
                            if (losePauseResponse) MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
                            else envelope("null")
                        }
                    }
                    "/api/v1/exam/results/" -> envelope(
                        """{"correct_count":0,"total_questions":1,"accuracy":0,"total_time":60,"answered_count":0,"source_session_id":"session-1","history_id":77,"mode":"exam"}""",
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
    }
    @After fun tearDown() { owners.clear(); server.shutdown(); Dispatchers.resetMain() }
    private fun envelope(data: String) = MockResponse().setHeader("Content-Type", "application/json")
        .setBody("""{"code":200,"data":$data}""")
    private fun model(): QuizViewModel {
        val api = ApiClient(context, server.url("/api/v1/").toString())
        val value = QuizViewModel(QuestionService(api), TestSessionService(api), BookmarkService(api),
            CategoryService(api), BlueprintService(api), false, 41, SavedStateHandle(), store,
            AppPreferences(context), ImageRepository(api))
        owners.put("quiz-${modelId++}", value)
        settle(value)
        return value
    }
    private fun settle(vm: QuizViewModel): QuizUiState = runBlocking {
        withTimeout(5_000) { vm.state.first { !it.isLoading && !it.syncing } }
    }
    private fun persisted() = requireNotNull(store.readDownloadedSession(41).getOrThrow())

    @Test fun `restoring a downloaded session shows queued work without automatic requests`() {
        val vm = model()
        assertEquals(0, server.requestCount)
        assertEquals(1, vm.state.value.queuedAnswers)
        assertTrue(vm.state.value.syncRequired)
        assertEquals(1, vm.state.value.selectedAnswer)
        assertEquals(listOf(draft), persisted().answers)
    }
    @Test fun `explicit sync confirms a write with owned reads before dropping its draft`() {
        val vm = model()
        vm.syncDownloadedAnswers(); settle(vm)
        val request = writes.single()
        assertEquals("session-1", request.getValue("session_id").jsonPrimitive.content)
        assertEquals(0, request.getValue("expected_index").jsonPrimitive.int)
        assertEquals("same", request.getValue("action").jsonPrimitive.content)
        assertNotNull(request["expected_slot"])
        assertEquals(0, vm.state.value.queuedAnswers)
        assertFalse(vm.state.value.syncRequired)
        assertTrue(persisted().answers.isEmpty())
        assertEquals(1, persisted().pages.single().savedAnswer)
        assertEquals(3, persisted().pages.single().savedConfidence)
    }
    @Test fun `lost answer response retains the queue and retry reconciles without another write`() {
        val vm = model()
        loseAnswerResponse = true
        vm.syncDownloadedAnswers(); settle(vm)
        assertEquals(1, writes.size)
        assertNotNull(vm.state.value.syncError)
        assertEquals(listOf(draft), persisted().answers)
        val reopened = model()
        assertEquals(1, writes.size)
        loseAnswerResponse = false
        reopened.syncDownloadedAnswers(); settle(reopened)
        assertEquals(1, writes.size)
        assertTrue(persisted().answers.isEmpty())
        assertNull(reopened.state.value.syncError)
    }
    @Test fun `changed server slot stops sync for explicit conflict review without a write`() {
        savedAnswer = 2; savedConfidence = 1
        val vm = model()
        vm.syncDownloadedAnswers(); settle(vm)
        assertTrue(writes.isEmpty())
        assertNotNull(vm.state.value.syncConflict)
        assertEquals(2, vm.state.value.syncConflict?.savedAnswer)
        assertEquals(listOf(draft), persisted().answers)
        val requestCount = server.requestCount
        vm.syncDownloadedAnswers(); settle(vm)
        assertEquals(requestCount, server.requestCount)
    }
    @Test fun `accepting the server answer resolves conflict without replaying the draft`() {
        savedAnswer = 2
        savedConfidence = 1
        val vm = model()
        vm.syncDownloadedAnswers()
        settle(vm)
        assertNotNull(vm.state.value.syncConflict)
        vm.resolveDownloadedConflict(keepDevice = false)
        assertNull(vm.state.value.syncConflict)
        assertEquals(2, vm.state.value.selectedAnswer)
        assertEquals(1, vm.state.value.confidence)
        assertTrue(persisted().answers.isEmpty())
        assertEquals(2, persisted().pages.single().savedAnswer)
        assertTrue(writes.isEmpty())
    }

    @Test fun `keeping a conflicting draft saves the new baseline for explicit retry`() {
        savedAnswer = 2
        savedConfidence = 1
        val vm = model()
        vm.syncDownloadedAnswers()
        settle(vm)
        assertNotNull(vm.state.value.syncConflict)
        vm.resolveDownloadedConflict(keepDevice = true)
        assertTrue(writes.isEmpty())
        val kept = persisted().answers.single()
        assertEquals(1, kept.answer)
        assertEquals(2, kept.baseAnswer)
        assertEquals(1, kept.baseConfidence)
        vm.syncDownloadedAnswers()
        settle(vm)
        val expected = writes.single().getValue("expected_slot").jsonObject
        assertEquals(2, expected.getValue("answer").jsonPrimitive.int)
        assertEquals(1, expected.getValue("confidence").jsonPrimitive.int)
        assertTrue(persisted().answers.isEmpty())
    }
    @Test fun `foreign bundle identity cannot acknowledge or discard queued answers`() {
        foreignBundle = true
        val vm = model()
        vm.syncDownloadedAnswers(); settle(vm)
        assertNotNull(vm.state.value.syncError)
        assertEquals(listOf(draft), persisted().answers)
        assertTrue(writes.isEmpty())
    }
    @Test fun `failed pause preserves the session and does not invoke exit`() {
        store.writeDownloadedSession(41, snapshot(queued = false)).getOrThrow()
        pauseFails = true
        val vm = model()
        var exits = 0
        vm.pauseAndExit { exits++ }; settle(vm)
        assertEquals(0, exits)
        assertEquals("session-1", vm.state.value.session?.sessionId)
        assertEquals("session-1", persisted().session.sessionId)
        assertTrue(writes.isEmpty())
    }

    @Test fun `lost pause response keeps the downloaded copy until an explicit status check`() {
        store.writeDownloadedSession(41, snapshot(queued = false)).getOrThrow()
        losePauseResponse = true
        val vm = model()
        val exits = AtomicInteger()

        vm.pauseAndExit { exits.incrementAndGet() }
        assertTrue(settle(vm).pauseNeedsReview)
        assertEquals(0, exits.get())
        assertEquals("session-1", persisted().session.sessionId)
        assertEquals(1, pauseWrites.get())

        val exited = CompletableDeferred<Unit>()
        vm.pauseAndExit { exits.incrementAndGet(); exited.complete(Unit) }
        runBlocking { withTimeout(5_000) { exited.await() } }
        assertEquals(1, pauseWrites.get())
        assertEquals(1, exits.get())
        assertNull(vm.state.value.session)
        assertNull(store.readDownloadedSession(41).getOrThrow())
    }
    @Test fun `local study finish freezes progress without creating a server result`() {
        val vm = model()
        vm.finishStudyLocally()
        assertTrue(vm.state.value.locallyFinished)
        assertTrue(persisted().locallyFinished)
        assertNull(vm.state.value.results)
        assertEquals(0, server.requestCount)
        val restored = model()
        assertTrue(restored.state.value.locallyFinished)
        assertEquals(0, server.requestCount)
    }
    @Test fun `exam cannot claim a local study completion`() {
        store.writeDownloadedSession(41, snapshot(mode = "exam")).getOrThrow()
        val vm = model()
        vm.finishStudyLocally()
        assertFalse(vm.state.value.locallyFinished)
        assertFalse(persisted().locallyFinished)
        assertEquals(0, server.requestCount)
    }

    @Test fun `downloaded navigation stays local and restores the selected page`() {
        val second = page().copy(index = 1, total = 2,
            question = SessionQuestionDto(14, "Second question", listOf("C", "D"), correctAnswer = 2))
        val initial = snapshot(queued = false)
        store.writeDownloadedSession(41, initial.copy(session = initial.session.copy(questionIds = listOf(13, 14)),
            pages = listOf(page().copy(total = 2), second))).getOrThrow()
        val vm = model()
        vm.previous()
        vm.goTo(2)
        assertEquals(0, vm.state.value.questionPage?.index)
        vm.next()
        assertEquals(14L, vm.state.value.questionPage?.question?.id)
        assertEquals(1, persisted().session.currentIndex)
        val reopened = model()
        assertEquals(14L, reopened.state.value.questionPage?.question?.id)
        reopened.previous()
        assertEquals(13L, reopened.state.value.questionPage?.question?.id)
        reopened.goTo(1)
        assertEquals(1, reopened.state.value.questionPage?.index)
        assertEquals(0, server.requestCount)
    }

    @Test fun `downloaded study stages answer confidence and reflection in order without duplicates`() {
        store.writeDownloadedSession(41, snapshot(queued = false)).getOrThrow()
        val vm = model()
        assertTrue(vm.selectAnswer(2))
        assertEquals(false, vm.state.value.isCorrect)
        assertFalse(vm.selectAnswer(2))
        vm.selectConfidence(4)
        vm.selectConfidence(1)
        vm.selectConfidence(1)
        vm.recordReflection("unsupported")
        vm.recordReflection("misread")
        vm.recordReflection("guessed")

        val queued = persisted().answers
        assertEquals(listOf(SessionDraftKind.ANSWER, SessionDraftKind.ANSWER, SessionDraftKind.REFLECTION), queued.map { it.kind })
        assertEquals(listOf(3, 1, 1), queued.map { it.confidence })
        assertEquals("misread", queued.last().errorReason)
        assertTrue(queued.all { it.answer == 2 && it.questionId == 13L })
        vm.finish()
        assertTrue(vm.state.value.syncRequired)
        assertEquals(queued, persisted().answers)
        assertEquals(0, server.requestCount)
    }

    @Test fun `local study finish freezes accumulated countdown and overtime without network`() {
        val initial = snapshot(queued = false)
        val timed = initial.copy(session = initial.session.copy(accumulatedTime = 75, durationMinutes = 1),
            timerDisabled = false)
        store.writeDownloadedSession(41, timed).getOrThrow()
        val vm = model()
        vm.finishStudyLocally()
        val finished = persisted()
        assertTrue(finished.locallyFinished)
        assertEquals(15, finished.finishedTimerSeconds)
        assertTrue(finished.finishedTimerOvertime)
        assertTrue(model().state.value.locallyFinished)
        assertEquals(0, server.requestCount)
    }

    @Test fun `timed downloaded study freezes remaining seconds before the deadline`() {
        val initial = snapshot(queued = false)
        store.writeDownloadedSession(41, initial.copy(session = initial.session.copy(accumulatedTime = 20,
            durationMinutes = 1), timerDisabled = false)).getOrThrow()
        model().finishStudyLocally()
        val finished = persisted()
        assertEquals(40, finished.finishedTimerSeconds)
        assertFalse(finished.finishedTimerOvertime)
        assertEquals(0, server.requestCount)
    }

    @Test fun `expired downloaded exam finishes once without taking another answer`() {
        val initial = snapshot(queued = false, mode = "exam")
        store.writeDownloadedSession(41, initial.copy(session = initial.session.copy(accumulatedTime = 61,
            durationMinutes = 1), timerDisabled = false)).getOrThrow()
        val vm = model()
        val finished = runBlocking { withTimeout(5_000) { vm.state.first { it.results != null && !it.isLoading } } }
        assertEquals(77L, finished.results?.historyId)
        assertFalse(vm.selectAnswer(1))
        vm.finish()
        assertNull(store.readFinish(41).getOrThrow())
        assertTrue(writes.isEmpty())
        assertEquals(2, server.requestCount)
        assertEquals("/api/v1/auth/csrf/", server.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS)?.path)
        assertEquals("/api/v1/exam/results/", server.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS)?.path)
    }
}

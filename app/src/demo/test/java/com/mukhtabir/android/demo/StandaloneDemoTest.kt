package com.mukhtabir.android.demo

import android.Manifest
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import com.mukhtabir.android.core.AppPreferences
import com.mukhtabir.android.core.DownloadedSession
import com.mukhtabir.android.core.PendingSessionFinish
import com.mukhtabir.android.core.SessionDraft
import com.mukhtabir.android.core.SessionDraftKind
import com.mukhtabir.android.data.remote.ApiException
import com.mukhtabir.android.data.remote.ExamSessionDto
import com.mukhtabir.android.data.remote.OfflineAnswer
import com.mukhtabir.android.data.remote.OfflineSelection
import com.mukhtabir.android.data.remote.PlannerWriteRequest
import com.mukhtabir.android.data.remote.StartSessionRequest
import com.mukhtabir.android.data.remote.SubmitAnswerRequest
import com.mukhtabir.android.data.remote.TestMode
import com.mukhtabir.android.util.QuestionContentLimits
import com.mukhtabir.android.util.contentLength
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-rUS")
class StandaloneDemoTest {
    @get:Rule val storage = TemporaryFolder()

    private val application get() = RuntimeEnvironment.getApplication()
    private val fixtures by lazy { DemoFixtures(application) }
    private val firstQuestionId get() = fixtures.questions.first().id
    private val unbookmarkedQuestionId get() = fixtures.questions.first { it.id !in fixtures.seed().bookmarks }.id
    private val context by lazy {
        val directory = storage.newFolder()
        object : ContextWrapper(application) {
            override fun getFilesDir() = directory
        }
    }

    private fun reopen() = DemoStore(context, fixtures::seed)

    @Test fun `demo app owns its launcher and omits Internet permission`() {
        val packageName = application.packageName
        assertEquals("com.mukhtabir.android.demo", packageName)
        @Suppress("DEPRECATION")
        val info = application.packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        assertFalse(Manifest.permission.INTERNET in info.requestedPermissions.orEmpty())
        val launch = requireNotNull(application.packageManager.getLaunchIntentForPackage(packageName))
        assertEquals(DemoActivity::class.java.name, launch.component?.className)
        assertTrue(launch.hasCategory(Intent.CATEGORY_LAUNCHER))
    }

    @Test fun `packaged question bank has stable unique identities and valid grading material`() {
        val rows = fixtures.questions
        assertEquals(547, rows.size)
        assertEquals(rows.size, rows.map { it.id }.toSet().size)
        assertEquals(7, fixtures.sourceBooks.size)
        assertEquals(rows.size, fixtures.sourceBooks.sumOf { it.count })
        for (row in rows) {
            assertTrue(row.id > 0)
            assertFalse(row.sourceDocument.isNullOrBlank())
            assertTrue(row.question.isNotBlank())
            assertTrue(row.question.contentLength() <= QuestionContentLimits.QUESTION)
            assertTrue(row.explanation.orEmpty().contentLength() <= QuestionContentLimits.EXPLANATION)
            assertTrue(row.choices.size in 2..QuestionContentLimits.MAX_CHOICES)
            assertTrue(requireNotNull(row.correctAnswer) in 1..row.choices.size)
            assertEquals(row.choices.size, row.choices.map(String::trim).toSet().size)
            assertTrue(row.choices.all { it.isNotBlank() && it.contentLength() <= QuestionContentLimits.CHOICE })
            assertTrue(row.tags.isNotEmpty())
        }
    }

    @Test fun `demo quiz includes only selected source questions and rejects explicitly empty ids`() = runBlocking {
        val sessions = DemoSessions(reopen(), fixtures)
        val source = fixtures.sourceBooks.first()
        val session = sessions.start(TestMode.STUDY, StartSessionRequest(3, sourceDocument = source.name))
        assertEquals(minOf(3, source.count), session.questionIds.size)
        assertEquals(setOf(source.name), session.questionIds.map { fixtures.byId.getValue(it).sourceDocument }.toSet())
        val empty = runCatching { sessions.start(TestMode.EXAM, StartSessionRequest(3, questionIds = emptyList())) }
        assertEquals(400, (empty.exceptionOrNull() as? ApiException)?.statusCode)
    }

    @Test fun `source and tag select the same practice pool and downloadable catalogue`() = runBlocking {
        val store = reopen()
        val catalog = DemoCatalog(store, fixtures)
        val offline = DemoOffline(store, fixtures)
        val sample = fixtures.questions.first()
        val book = requireNotNull(sample.sourceDocument)
        val tag = sample.tags.first()
        val expected = fixtures.questions.filter { it.sourceDocument == book && tag in it.tags }
        val selected = OfflineSelection(book = book, tags = listOf(tag))
        assertEquals(expected.size, catalog.availableCount(tags = selected.tags, sourceDocument = book))

        val page = offline.catalog(0, null, selected)
        assertEquals(selected, page.selection)
        assertEquals(expected.map { it.id }, page.questionIds)
        val explicitIds = page.questionIds.take(3).reversed()
        val pack = offline.download(explicitIds, fullBank = false, includeImages = false)
        assertEquals(explicitIds, pack.questions.map { it.id })
        assertFalse(pack.imagesIncluded)
        assertEquals(book, pack.questions.map { it.sourceDocument }.distinct().single())
        val active = DemoSessions(store, fixtures).start(TestMode.STUDY,
            StartSessionRequest(explicitIds.size, questionIds = explicitIds, sourceDocument = book, tagsFilter = selected.tags))
        assertEquals(explicitIds, active.questionIds)
    }

    @Test fun `reopening older demo progress preserves history and packs while retiring old active sessions`() = runBlocking {
        val retiredId = RETIRED_SAMPLE_IDS.first
        assertFalse(retiredId in fixtures.byId)
        val active = ExamSessionDto("retired-study", TestMode.STUDY.path, listOf(retiredId))
        val current = active.copy(sessionId = "current-study", questionIds = listOf(firstQuestionId))
        val seed = fixtures.seed()
        val prior = seed.completions.getValue("sample-study")
        val retained = prior.copy(result = prior.result.copy(
            results = prior.result.results.take(1).map { it.copy(questionId = retiredId) },
            totalQuestions = 1, answeredCount = 1, correctCount = 1, accuracy = 100.0,
        ))
        val material = seed.offline.single().let { original ->
            original.copy(pack = original.pack.copy(questions = listOf(original.pack.questions.first().copy(id = retiredId))),
                completionId = "offline-legacy", answers = listOf(OfflineAnswer(retiredId, 1, 3)), frozenTime = 30)
        }
        reopen().changeLocal { data ->
            data.copy(
                bookmarks = setOf(retiredId, firstQuestionId),
                sessions = mapOf(active.sessionId to DemoSession(active), current.sessionId to DemoSession(current)),
                draft = SessionDraft(active.sessionId, active.mode, retiredId, 0, SessionDraftKind.RECALL_TEXT),
                downloaded = DownloadedSession(active, emptyList()),
                flags = mapOf(active.sessionId to setOf(0), current.sessionId to setOf(0)),
                finish = PendingSessionFinish(active.sessionId, active.mode),
                completions = mapOf("sample-study" to retained), offline = listOf(material),
            )
        }

        val reopened = reopen()
        assertEquals(setOf(current.sessionId), reopened.readLocal { it.sessions.keys })
        assertEquals(setOf(firstQuestionId), reopened.readLocal { it.bookmarks })
        assertNull(reopened.read(SAMPLE_USER_ID).getOrThrow())
        assertNull(reopened.readDownloadedSession(SAMPLE_USER_ID).getOrThrow())
        assertNull(reopened.readFinish(SAMPLE_USER_ID).getOrThrow())
        assertTrue(reopened.readFlags(SAMPLE_USER_ID, active.sessionId).getOrThrow().isEmpty())
        assertEquals(setOf(0), reopened.readFlags(SAMPLE_USER_ID, current.sessionId).getOrThrow())
        assertEquals(retained.result.results, DemoHistory(reopened).detail(1).results)
        assertEquals(material, reopened.readOfflinePack(SAMPLE_USER_ID, true, material.pack.id).getOrThrow())
    }

    @Test fun `one shot read failure clears only after a connected read and offline blocks writes`() = runBlocking {
        val store = reopen()
        val bookmarks = DemoBookmarks(store, fixtures)
        val catalog = DemoCatalog(store, fixtures)
        val initial = catalog.list()
        store.arm(DemoFailure.READ, true)
        store.setConnected(false)
        assertTrue(runCatching { catalog.list() }.exceptionOrNull() is DemoConnectionException)
        assertTrue(DemoFailure.READ in store.connection.value.armed)
        assertTrue(runCatching { bookmarks.set(unbookmarkedQuestionId, true) }.exceptionOrNull() is DemoConnectionException)

        store.setConnected(true)
        assertTrue(runCatching { catalog.list() }.exceptionOrNull() is DemoConnectionException)
        assertEquals(initial, catalog.list())
        assertFalse(bookmarks.state(unbookmarkedQuestionId))
        assertTrue(store.connection.value.armed.isEmpty())
    }

    @Test fun `uncertain answer can be read after reopening and recall and exam keep reveal rules`() = runBlocking {
        val store = reopen()
        val sessions = DemoSessions(store, fixtures)
        val recall = sessions.start(TestMode.RECALL, StartSessionRequest(1, questionIds = listOf(firstQuestionId)))
        val hidden = sessions.question(TestMode.RECALL, recall.sessionId).question
        assertTrue(hidden.choicesHidden)
        assertTrue(hidden.choices.isEmpty())
        assertNull(hidden.correctAnswer)
        val correct = requireNotNull(fixtures.byId.getValue(firstQuestionId).correctAnswer)
        val answer = SubmitAnswerRequest(recall.sessionId, answer = correct, action = "same", expectedIndex = 0, confidence = 3)
        assertEquals(400, (runCatching { sessions.submit(TestMode.RECALL, answer) }.exceptionOrNull() as? ApiException)?.statusCode)

        sessions.submit(TestMode.RECALL, answer.copy(answer = null, preAnswer = "My prediction"))
        assertFalse(sessions.question(TestMode.RECALL, recall.sessionId).question.choicesHidden)
        store.arm(DemoFailure.ANSWER, true)
        assertTrue(runCatching { sessions.submit(TestMode.RECALL, answer) }.exceptionOrNull() is DemoConnectionException)

        val resumed = DemoSessions(reopen(), fixtures)
        val saved = resumed.question(TestMode.RECALL, recall.sessionId)
        assertEquals(correct, saved.savedAnswer)
        assertEquals("My prediction", saved.savedPreAnswer)
        assertEquals(true, saved.savedIsCorrect)

        val exam = resumed.start(TestMode.EXAM, StartSessionRequest(1, questionIds = listOf(firstQuestionId)))
        assertEquals(8, exam.durationMinutes)
        resumed.submit(TestMode.EXAM, answer.copy(sessionId = exam.sessionId))
        val examPage = resumed.questions(TestMode.EXAM, exam.sessionId).questions.single()
        assertEquals(correct, examPage.savedAnswer)
        assertNull(examPage.savedIsCorrect)
        assertNull(examPage.question.correctAnswer)
        assertNull(examPage.question.explanation)
    }

    @Test fun `finish response loss leaves one durable completion and preserves the recovery marker`() = runBlocking {
        val store = reopen()
        val sessions = DemoSessions(store, fixtures)
        val session = sessions.start(TestMode.STUDY, StartSessionRequest(1, questionIds = listOf(firstQuestionId)))
        val marker = PendingSessionFinish(session.sessionId, TestMode.STUDY.path)
        store.writeFinish(SAMPLE_USER_ID, marker).getOrThrow()
        val originalTotal = DemoHistory(store).list().total
        store.arm(DemoFailure.FINISH, true)

        assertTrue(runCatching { sessions.finish(TestMode.STUDY, session.sessionId) }.exceptionOrNull() is DemoConnectionException)
        val reopened = reopen()
        val retained = DemoSessions(reopened, fixtures)
        assertEquals(marker, reopened.readFinish(SAMPLE_USER_ID).getOrThrow())
        assertNull(retained.status(TestMode.STUDY, session.sessionId).sessionId)
        val receipt = retained.completedResult(TestMode.STUDY, session.sessionId)
        assertEquals(session.sessionId, receipt.sourceSessionId)
        assertEquals(receipt, retained.finish(TestMode.STUDY, session.sessionId))
        assertEquals(originalTotal + 1, DemoHistory(reopened).list().total)
    }

    @Test fun `local progress and drafts survive reopening and reset restores the sample but keeps settings`() = runBlocking {
        val first = reopen()
        val preferences = AppPreferences(context)
        preferences.setDisplay(preferences.display.value.copy(compact = true))
        val questionId = unbookmarkedQuestionId
        DemoBookmarks(first, fixtures).set(questionId, true)
        DemoCatalog(first, fixtures).rate(questionId, 4)
        val draft = SessionDraft("demo-session", "recall", questionId, 0, SessionDraftKind.RECALL_TEXT, preAnswer = "Recall")
        first.write(SAMPLE_USER_ID, draft).getOrThrow()

        val second = reopen()
        assertTrue(DemoBookmarks(second, fixtures).state(questionId))
        assertEquals(4, DemoCatalog(second, fixtures).rating(questionId).userRating)
        assertEquals(draft, second.read(SAMPLE_USER_ID).getOrThrow())
        assertTrue(second.read(SAMPLE_USER_ID + 1).isFailure)
        second.arm(DemoFailure.FINISH, true)
        second.setConnected(false)
        second.reset(fixtures.seed())
        assertTrue(second.read(SAMPLE_USER_ID).isFailure)

        val clean = reopen()
        assertFalse(DemoBookmarks(clean, fixtures).state(questionId))
        assertEquals(0, DemoCatalog(clean, fixtures).rating(questionId).userRating)
        assertNull(clean.read(SAMPLE_USER_ID).getOrThrow())
        assertEquals(DemoConnection(), clean.connection.value)
        assertTrue(AppPreferences(context).display.value.compact)
    }

    @Test fun `demo planner rejects stale update and delete without changing the saved plan`() = runBlocking {
        val planner = DemoPlanner(reopen(), fixtures)
        val initial = planner.get()
        val request = PlannerWriteRequest(initial.version, initial.id, 20, startDate = initial.today,
            targetTags = listOf("heart, lung"))
        val first = planner.update(request)
        val saved = planner.update(request.copy(expectedId = first.id, expectedVersion = first.version, targetQuestionsPerDay = 25))
        val stale = request.copy(expectedId = first.id, expectedVersion = first.version)
        val updateFailure = runCatching { planner.update(stale) }.exceptionOrNull()
        val deleteFailure = runCatching { planner.delete(first.id, first.version) }.exceptionOrNull()
        assertEquals(409, (updateFailure as? ApiException)?.statusCode)
        assertEquals(409, (deleteFailure as? ApiException)?.statusCode)
        val reopened = DemoPlanner(reopen(), fixtures)
        val persisted = reopened.get()
        assertEquals(saved.id, persisted.id)
        assertEquals(saved.version, persisted.version)
        assertEquals(25, persisted.targetQuestionsPerDay)
        assertEquals(listOf("heart, lung"), persisted.targetTags)
        reopened.delete(saved.id, saved.version)
        assertEquals(0L, reopened.get().id)
    }

    @Test fun `downloaded practice stays local and a lost upload receipt counts once across learner views`() = runBlocking {
        val store = reopen()
        val planner = DemoPlanner(store, fixtures)
        planner.update(PlannerWriteRequest(0, 0, 10, startDate = LocalDate.now().minusDays(1).toString()))
        val history = DemoHistory(store)
        val analytics = DemoAnalytics(store, fixtures)
        val originalHistory = history.list().total
        val originalAttempts = analytics.summary().confidenceStats.totalAttempted
        val originalProgress = planner.get().dailyProgress.values.sum()

        store.setConnected(false)
        val summary = store.readOffline(SAMPLE_USER_ID, localOnly = true).getOrThrow().single()
        val seeded = store.readOfflinePack(SAMPLE_USER_ID, localOnly = true, summary.pack.id).getOrThrow()
        val completed = seeded.copy(completionId = "demo-upload", frozenTime = 120, completedAt = Instant.now().toString(),
            answers = seeded.pack.questions.map { OfflineAnswer(it.id, requireNotNull(it.correctAnswer), 3) })
        store.writeOffline(SAMPLE_USER_ID, localOnly = true, listOf(completed), null).getOrThrow()
        assertTrue(runCatching { DemoOffline(store, fixtures).upload(completed) }.exceptionOrNull() is DemoConnectionException)

        store.setConnected(true)
        assertEquals(originalHistory, history.list().total)
        store.arm(DemoFailure.UPLOAD, true)
        assertTrue(runCatching { DemoOffline(store, fixtures).upload(completed) }.exceptionOrNull() is DemoConnectionException)

        val reopened = reopen()
        val offline = DemoOffline(reopened, fixtures)
        val result = offline.upload(completed)
        assertEquals(result, offline.upload(completed))
        val conflict = runCatching { offline.upload(completed.copy(frozenTime = 121)) }.exceptionOrNull()
        assertEquals(409, (conflict as? ApiException)?.statusCode)
        assertEquals(originalHistory + 1, DemoHistory(reopened).list().total)
        assertEquals(originalAttempts + completed.answers.size, DemoAnalytics(reopened, fixtures).summary().confidenceStats.totalAttempted)
        assertEquals(originalProgress + completed.answers.size, DemoPlanner(reopened, fixtures).get().dailyProgress.values.sum())
    }
}

package com.mukhtabir.android.demo

import android.Manifest
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import com.mukhtabir.android.core.AppPreferences
import com.mukhtabir.android.core.DownloadedSession
import com.mukhtabir.android.core.MasterExamRecovery
import com.mukhtabir.android.core.PendingSessionFinish
import com.mukhtabir.android.core.SessionDraft
import com.mukhtabir.android.core.SessionDraftKind
import com.mukhtabir.android.data.remote.ApiException
import com.mukhtabir.android.data.remote.ExamSessionDto
import com.mukhtabir.android.data.remote.MasterExamAnswerRequest
import com.mukhtabir.android.data.remote.OfflineAnswer
import com.mukhtabir.android.data.remote.OfflineSelection
import com.mukhtabir.android.data.remote.PlannerWriteRequest
import com.mukhtabir.android.data.remote.StartSessionRequest
import com.mukhtabir.android.data.remote.SubmitAnswerRequest
import com.mukhtabir.android.data.remote.TestMode
import com.mukhtabir.android.data.remote.localizedForDisplay
import com.mukhtabir.android.data.remote.newMaterial
import com.mukhtabir.android.data.remote.questionTranslationApplied
import com.mukhtabir.android.data.remote.translationFor
import com.mukhtabir.android.ui.masterexams.MasterExamsViewModel
import com.mukhtabir.android.util.QuestionContentLimits
import com.mukhtabir.android.util.contentLength
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val PRETEST_BOOK = "Psychiatry: PreTest Self-Assessment and Review — 14th Edition (2016)"
private const val MED_YEAR_5_BOOK = "الطب النفسي – طب سنة 5"
private val aprilBoardSelection = OfflineSelection(
    book = "الاختبار النهائي للبورد السوري في الطب النفسي – نيسان 2026",
    tags = listOf("apr26"),
)
private val addedSourceSelections = mapOf(
    OfflineSelection(book = "علم النفس السلوكي") to 285,
    OfflineSelection(book = "علم النفس السلوكي – دورة 2020") to 3,
    aprilBoardSelection to 95,
    OfflineSelection(
        book = "أسئلة البورد السوري في الطب النفسي (القسم الأول) – كانون الثاني 2026",
        tags = listOf("jan26"),
    ) to 92,
)

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-rUS")
class StandaloneDemoTest {
    @get:Rule val storage = TemporaryFolder()

    private val application get() = RuntimeEnvironment.getApplication()
    private val fixtures by lazy { DemoFixtures(application) }
    private val firstQuestionId get() = fixtures.questions.first().id
    private val pretestQuestions get() = fixtures.questions.filter { it.sourceDocument == PRETEST_BOOK }
    private val unbookmarkedQuestionId get() = fixtures.questions.first { it.id !in fixtures.seed().bookmarks }.id
    private val context by lazy {
        val directory = storage.newFolder()
        object : ContextWrapper(application) {
            override fun getFilesDir() = directory
        }
    }

    private fun reopen() = DemoStore(context, fixtures::seed)

    @Before fun setDemoClock() {
        val openDay = DemoExpiry.lastDay.atTime(12, 0).toInstant(ZoneOffset.ofHours(3))
        SystemClock.setCurrentTimeMillis(openDay.toEpochMilli())
    }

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
        assertEquals(1_995, rows.size)
        assertEquals(rows.size, rows.map { it.id }.toSet().size)
        assertEquals(13, fixtures.sourceBooks.size)
        assertEquals(rows.size, fixtures.sourceBooks.sumOf { it.count })
        assertEquals(500, fixtures.sourceBooks.single { it.name == PRETEST_BOOK }.count)
        assertEquals(473, fixtures.sourceBooks.single { it.name == MED_YEAR_5_BOOK }.count)
        val expectedTagsBySource = addedSourceSelections.keys.associate { it.book to it.tags }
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
            val expectedTags = expectedTagsBySource[row.sourceDocument]
            when {
                expectedTags != null -> assertEquals(expectedTags, row.tags)
                row.sourceDocument != MED_YEAR_5_BOOK -> assertTrue(row.tags.isNotEmpty())
            }
        }
        val pretest = pretestQuestions
        assertEquals(500, pretest.size)
        val pretestCategories = pretest.map { requireNotNull(it.category) }.toSet()
        val medYear5Categories = rows.filter { it.sourceDocument == MED_YEAR_5_BOOK }
            .map { requireNotNull(it.category) }.toSet()
        assertEquals(13, pretestCategories.size)
        assertEquals(6, medYear5Categories.size)
        assertEquals(19, fixtures.categories.size)
        assertEquals(pretestCategories + medYear5Categories, fixtures.categories.map { it.id }.toSet())
        for (row in pretest) {
            assertTrue(questionTranslationApplied(row.translations, row.choices.size, "en-US"))
            val english = row.localizedForDisplay("en-US")
            assertNotEquals(row.question, english.question)
            assertTrue(english.question.contentLength() <= QuestionContentLimits.QUESTION)
            assertTrue(english.choices.all { it.contentLength() <= QuestionContentLimits.CHOICE })
            assertTrue(requireNotNull(english.explanation).contentLength() in 1..QuestionContentLimits.EXPLANATION)
            assertEquals(row.correctAnswer, english.correctAnswer)
        }
        val caseRows = pretest.filter { it.case != null }
        assertEquals(53, caseRows.size)
        val byCase = caseRows.groupBy { requireNotNull(it.case?.id) }
        assertEquals(25, byCase.size)
        for (siblings in byCase.values) {
            assertEquals((1..siblings.size).toList(), siblings.map { requireNotNull(it.caseOrder) }.sorted())
            val original = requireNotNull(siblings.first().case)
            assertTrue(siblings.all { it.case == original })
            val english = original.localizedForDisplay("en-US")
            assertNotEquals(original.stem, english.stem)
            assertTrue(requireNotNull(original.stem).contentLength() in 1..QuestionContentLimits.CASE_STEM)
            assertTrue(requireNotNull(english.stem).contentLength() in 1..QuestionContentLimits.CASE_STEM)
        }
    }

    @Test fun `demo stays available until midnight in Damascus at the end of its last day`() {
        val cutoff = DemoExpiry.lastDay.plusDays(1).atStartOfDay(ZoneOffset.ofHours(3)).toInstant().toEpochMilli()
        assertEquals(1L, DemoExpiry.millisRemaining(cutoff - 1))
        assertFalse(DemoExpiry.hasExpired(cutoff - 1))
        assertTrue(DemoExpiry.hasExpired(cutoff))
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

    @Test fun `demo practice and downloads cap selections at one hundred questions`() = runBlocking {
        val store = reopen()
        val sessions = DemoSessions(store, fixtures)
        val offline = DemoOffline(store, fixtures)
        val ids = pretestQuestions.take(101).map { it.id }
        val capped = sessions.start(TestMode.STUDY, StartSessionRequest(101, sourceDocument = PRETEST_BOOK))
        assertEquals(100, capped.questionIds.size)
        assertTrue(capped.questionIds.all { fixtures.byId.getValue(it).sourceDocument == PRETEST_BOOK })

        val oversized = runCatching { sessions.start(TestMode.EXAM, StartSessionRequest(101, questionIds = ids)) }
        assertEquals(400, (oversized.exceptionOrNull() as? ApiException)?.statusCode)
        val pack = offline.download(ids.take(100), fullBank = false, includeImages = false)
        assertEquals(100, pack.questions.size)
        val oversizedPack = runCatching { offline.download(ids, fullBank = false, includeImages = false) }
        assertEquals(400, (oversizedPack.exceptionOrNull() as? ApiException)?.statusCode)
    }

    @Test fun `added sources select the same practice pools and downloadable catalogues`() = runBlocking {
        val store = reopen()
        val catalog = DemoCatalog(store, fixtures)
        val offline = DemoOffline(store, fixtures)
        val practiceSources = catalog.sourceBooks().items.associate { it.name to it.count }
        val offlineSources = offline.filterOptions().books.associate { it.name to it.count }
        for ((selected, count) in addedSourceSelections) {
            val book = requireNotNull(selected.book)
            assertEquals(count, practiceSources[book])
            assertEquals(count, offlineSources[book])
            assertEquals(count, catalog.availableCount(tags = selected.tags, sourceDocument = book))

            val page = offline.catalog(0, null, selected)
            val expectedIds = fixtures.questions.filter { it.sourceDocument == book }.map { it.id }
            assertEquals(selected, page.selection)
            assertEquals(count, page.total)
            assertEquals(expectedIds, page.questionIds)
        }

        val selected = aprilBoardSelection
        val book = requireNotNull(selected.book)
        val explicitIds = offline.catalog(0, null, selected).questionIds.take(3).reversed()
        val pack = offline.download(explicitIds, fullBank = false, includeImages = false)
        assertEquals(explicitIds, pack.questions.map { it.id })
        assertFalse(pack.imagesIncluded)
        assertEquals(book, pack.questions.map { it.sourceDocument }.distinct().single())
        val active = DemoSessions(store, fixtures).start(TestMode.STUDY,
            StartSessionRequest(explicitIds.size, questionIds = explicitIds, sourceDocument = book, tagsFilter = selected.tags))
        assertEquals(explicitIds, active.questionIds)
    }

    @Test fun `PreTest chapter filters practice and preserves bilingual questions in an offline pack`() = runBlocking {
        val store = reopen()
        val catalog = DemoCatalog(store, fixtures)
        val offline = DemoOffline(store, fixtures)
        val sample = pretestQuestions.first { it.case != null }
        val categoryId = requireNotNull(sample.category)
        val selected = OfflineSelection(book = PRETEST_BOOK, categories = listOf(categoryId))
        val expected = pretestQuestions.filter { it.category == categoryId }.map { it.id }.toSet()
        assertEquals(13, catalog.sourceBookFilters(PRETEST_BOOK).categories.size)
        assertTrue(offline.filterOptions().categories.any { it.id == categoryId })
        assertEquals(expected.size, catalog.availableCount(categoryIds = selected.categories, sourceDocument = selected.book))

        val page = offline.catalog(0, null, selected)
        assertEquals(expected, page.questionIds.toSet())
        assertEquals(expected.size, page.total)
        val session = DemoSessions(store, fixtures).start(TestMode.STUDY,
            StartSessionRequest(expected.size, categoryIds = selected.categories, sourceDocument = selected.book))
        assertEquals(expected, session.questionIds.toSet())

        val pack = offline.download(listOf(sample.id), fullBank = false, includeImages = false)
        val previousPacks = store.readOffline(SAMPLE_USER_ID, localOnly = true).getOrThrow()
        store.writeOffline(SAMPLE_USER_ID, localOnly = true, previousPacks + pack.newMaterial(), null).getOrThrow()
        val reopened = reopen()
        reopened.setConnected(false)
        val saved = reopened.readOfflinePack(SAMPLE_USER_ID, localOnly = true, pack.id).getOrThrow()
        assertEquals(sample, saved.pack.questions.single())
    }

    @Test fun `PreTest study answer returns translated feedback only after submission`() = runBlocking {
        val sample = pretestQuestions.first()
        val sessions = DemoSessions(reopen(), fixtures)
        val session = sessions.start(TestMode.STUDY, StartSessionRequest(1, questionIds = listOf(sample.id)))
        val page = sessions.question(TestMode.STUDY, session.sessionId).question
        assertTrue(questionTranslationApplied(page.translations, page.choices.size, "en"))
        assertNull(translationFor(page.translations, "en")?.get("explanation"))
        assertNull(page.explanation)
        assertNull(page.correctAnswer)

        val feedback = sessions.submit(TestMode.STUDY, SubmitAnswerRequest(
            session.sessionId, answer = requireNotNull(sample.correctAnswer), action = "same", expectedIndex = 0,
        ))
        assertEquals(true, feedback.isCorrect)
        assertEquals(sample.explanation, feedback.explanation)
        val englishFeedback = requireNotNull(translationFor(feedback.feedbackTranslations, "en"))
        assertEquals(setOf("explanation"), englishFeedback.keys)
        assertEquals(translationFor(sample.translations, "en")?.get("explanation"), englishFeedback["explanation"])
        val display = page.localizedForDisplay("en-US", feedback.feedbackTranslations, feedback.explanation, showExplanation = true)
        assertEquals(sample.localizedForDisplay("en-US").explanation, display.explanation)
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
        val sample = pretestQuestions.first()
        val recall = sessions.start(TestMode.RECALL, StartSessionRequest(1, questionIds = listOf(sample.id)))
        val hidden = sessions.question(TestMode.RECALL, recall.sessionId).question
        assertTrue(hidden.choicesHidden)
        assertTrue(hidden.choices.isEmpty())
        assertNull(hidden.correctAnswer)
        assertNull(hidden.explanation)
        val hiddenEnglish = translationFor(hidden.translations, "en")
        assertNull(hiddenEnglish?.get("choices"))
        assertNull(hiddenEnglish?.get("explanation"))
        val correct = requireNotNull(sample.correctAnswer)
        val answer = SubmitAnswerRequest(recall.sessionId, answer = correct, action = "same", expectedIndex = 0, confidence = 3)
        assertEquals(400, (runCatching { sessions.submit(TestMode.RECALL, answer) }.exceptionOrNull() as? ApiException)?.statusCode)

        sessions.submit(TestMode.RECALL, answer.copy(answer = null, preAnswer = "My prediction"))
        val revealed = sessions.question(TestMode.RECALL, recall.sessionId).question
        assertFalse(revealed.choicesHidden)
        assertTrue(questionTranslationApplied(revealed.translations, revealed.choices.size, "en"))
        assertNull(translationFor(revealed.translations, "en")?.get("explanation"))
        store.arm(DemoFailure.ANSWER, true)
        assertTrue(runCatching { sessions.submit(TestMode.RECALL, answer) }.exceptionOrNull() is DemoConnectionException)

        val resumed = DemoSessions(reopen(), fixtures)
        val saved = resumed.question(TestMode.RECALL, recall.sessionId)
        assertEquals(correct, saved.savedAnswer)
        assertEquals("My prediction", saved.savedPreAnswer)
        assertEquals(true, saved.savedIsCorrect)
        assertEquals(sample.localizedForDisplay("en").explanation,
            saved.question.localizedForDisplay("en", showExplanation = true).explanation)

        val exam = resumed.start(TestMode.EXAM, StartSessionRequest(1, questionIds = listOf(sample.id)))
        assertEquals(60, exam.durationMinutes)
        val examFeedback = resumed.submit(TestMode.EXAM, answer.copy(sessionId = exam.sessionId))
        assertNull(examFeedback.isCorrect)
        assertNull(examFeedback.explanation)
        assertTrue(examFeedback.feedbackTranslations.isEmpty())
        val examPage = resumed.questions(TestMode.EXAM, exam.sessionId).questions.single()
        assertEquals(correct, examPage.savedAnswer)
        assertNull(examPage.savedIsCorrect)
        assertNull(examPage.question.correctAnswer)
        assertNull(examPage.question.explanation)
        assertNull(translationFor(examPage.question.translations, "en")?.get("explanation"))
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
        preferences.setDisplay(preferences.display.value.copy(font = "amiri", readingSize = 140))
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
        val display = AppPreferences(context).display.value
        assertEquals("amiri", display.font)
        assertEquals(140, display.readingSize)
    }

    @Test fun `bundled learner content is reachable with the simulated connection off`() = runBlocking {
        val store = reopen().apply { setConnected(false) }
        val content = DemoLearnerContent(store, fixtures)
        val topic = content.knowledgeMap().items.first()
        assertTrue(topic.questionIds.isNotEmpty())
        assertEquals(topic.questionsCount, content.knowledgeDetail(topic.id).questionCount)

        val page = content.cases("", 1, 5)
        assertTrue(page.total > page.items.size)
        val sample = page.items.first()
        val key = requireNotNull(sample.key)
        val detail = content.caseDetail(key)
        assertTrue(detail.questions.isNotEmpty())
        assertTrue(detail.questions.all { it.case?.key == key })
        assertTrue(content.cases(requireNotNull(sample.title), 1, 5).items.any { it.key == key })

        for (locale in listOf("en", "ar")) {
            for (document in listOf("manual", "privacy")) {
                application.assets.open("content/$document.$locale.json").bufferedReader().use {
                    assertTrue(it.readText().contains("\"sections\""))
                }
            }
        }
        assertEquals(SAMPLE_USER_ID, content.currentUser().id)
        content.changePassword("sample", "replacement")
        assertEquals(SAMPLE_USER_ID, content.currentUser().id)
    }

    @Test fun `assigned exam resumes offline and freezes exactly one completion`() = runBlocking {
        val id = SAMPLE_MASTER_EXAM_ID
        val now = Instant.ofEpochMilli(System.currentTimeMillis())
        val initialStore = reopen().apply { setConnected(false) }
        val exams = DemoMasterExams(initialStore, fixtures, { "Sample exam" }) { now }
        assertEquals(id, exams.notices().items.single().id)
        assertTrue(MasterExamsViewModel.canStart(exams.detail(id)))
        assertEquals(409, (runCatching { exams.start(id) }.exceptionOrNull() as ApiException).statusCode)
        exams.acknowledge(id)
        assertTrue(exams.notices().items.isEmpty())
        exams.start(id)
        val baseline = exams.status(id)
        exams.start(id)
        assertEquals(baseline, exams.status(id))

        val page = exams.question(id)
        val questionId = page.question.id
        val correct = requireNotNull(fixtures.byId.getValue(questionId).correctAnswer)
        assertNull(page.question.correctAnswer)
        assertNull(page.question.explanation)
        assertNull(page.savedIsCorrect)
        assertTrue(page.question.translations.values.all { !it.toString().contains("\"explanation\"") })
        val request = MasterExamAnswerRequest(questionId, correct, sessionId = baseline.sessionId)
        exams.answer(id, request)
        assertEquals(409, (runCatching { exams.answer(id, request) }.exceptionOrNull() as ApiException).statusCode)

        val secondId = baseline.questionIds[1]
        assertEquals(409, (runCatching {
            exams.goto(id, secondId, baseline.sessionId, secondId)
        }.exceptionOrNull() as ApiException).statusCode)
        exams.goto(id, secondId, baseline.sessionId, questionId)
        val recovery = MasterExamRecovery(id, baseline.sessionId, finishPending = true)
        initialStore.writeMaster(SAMPLE_USER_ID, recovery).getOrThrow()

        val reopened = reopen()
        val resumed = DemoMasterExams(reopened, fixtures, { "Sample exam" }) { now.plusSeconds(5) }
        assertEquals(recovery, reopened.readMaster(SAMPLE_USER_ID).getOrThrow())
        val status = resumed.status(id)
        assertEquals(baseline.sessionId, status.sessionId)
        assertEquals(baseline.deadlineAt, status.deadlineAt)
        assertEquals(secondId, resumed.question(id).question.id)
        val result = resumed.finish(id)

        val afterRestart = reopen()
        val completed = DemoMasterExams(afterRestart, fixtures, { "Sample exam" }) { now.plusSeconds(10) }
        assertEquals(result, completed.finish(id))
        assertEquals(result, completed.detail(id).myAttempt)
        assertEquals(1, result.correctCount)
        assertEquals(1, result.answeredCount)
        assertEquals(409, (runCatching { completed.answer(id, request) }.exceptionOrNull() as ApiException).statusCode)
        val history = DemoHistory(afterRestart)
        val saved = history.list(1, 20, SAMPLE_USER_ID).items.single { it.tag == "Sample exam" }
        val frozen = history.detail(saved.id).results.first()
        assertEquals(questionId, frozen.questionId)
        assertEquals(correct, frozen.userAnswer)
        assertEquals(correct, frozen.correctAnswer)
    }

    @Test fun `assigned exam deadline completes unfinished answers once after reopening`() = runBlocking {
        val id = SAMPLE_MASTER_EXAM_ID
        val now = Instant.ofEpochMilli(System.currentTimeMillis())
        val initial = DemoMasterExams(reopen(), fixtures, { "Timed sample" }) { now }
        initial.acknowledge(id)
        initial.start(id)
        val deadline = Instant.parse(initial.status(id).deadlineAt)

        val reopened = reopen()
        val expired = DemoMasterExams(reopened, fixtures, { "Timed sample" }) { deadline.plusSeconds(1) }
        val done = expired.status(id)
        assertTrue(done.isComplete)
        val result = expired.finish(id)
        assertTrue(result.forcedFinish)
        assertEquals(deadline.toString(), result.finishedAt)
        assertEquals(0, result.answeredCount)
        assertEquals(1, DemoHistory(reopened).list(1, 20, SAMPLE_USER_ID).items.count { it.tag == "Timed sample" })
    }

    @Test fun `paused quiz retains its exact question across reopening`() = runBlocking {
        val sessions = DemoSessions(reopen(), fixtures)
        val ids = fixtures.questions.take(2).map { it.id }
        val session = sessions.start(TestMode.STUDY, StartSessionRequest(2, questionIds = ids))
        sessions.submit(TestMode.STUDY, SubmitAnswerRequest(session.sessionId, action = "next", expectedIndex = 0))
        sessions.pause(TestMode.STUDY, session.sessionId)

        val reopened = DemoSessions(reopen(), fixtures)
        val paused = reopened.status(TestMode.STUDY, session.sessionId)
        assertEquals(session.sessionId, paused.sessionId)
        assertFalse(paused.isActive)
        assertEquals(1, paused.currentIndex)

        val resumed = reopened.resume(TestMode.STUDY, session.sessionId)
        assertTrue(resumed.isActive)
        assertEquals(paused.accumulatedTime, resumed.accumulatedTime)
        assertEquals(ids[1], reopened.question(TestMode.STUDY, session.sessionId).question.id)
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

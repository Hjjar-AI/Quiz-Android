package com.mukhtabir.android.demo

import com.mukhtabir.android.data.remote.LearnerMasterExams
import com.mukhtabir.android.data.remote.MasterExamAnswerRequest
import com.mukhtabir.android.data.remote.MasterExamAttemptDto
import com.mukhtabir.android.data.remote.MasterExamDto
import com.mukhtabir.android.data.remote.MasterExamListDto
import com.mukhtabir.android.data.remote.MasterExamNoticesDto
import com.mukhtabir.android.data.remote.MasterExamStatusDto
import com.mukhtabir.android.data.remote.QuestionDto
import com.mukhtabir.android.data.remote.SessionAnswerBaseline
import com.mukhtabir.android.data.remote.SessionQuestionDto
import com.mukhtabir.android.data.remote.SessionQuestionPageDto
import com.mukhtabir.android.data.remote.TestMode
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val SAMPLE_MASTER_EXAM_ID = 1L
private const val SAMPLE_MASTER_DURATION = 15
private const val SAMPLE_MASTER_QUESTIONS = 5

@Serializable
internal data class DemoMasterAttempt(
    val sessionId: String,
    val startedAt: String,
    val deadlineAt: String,
    val questions: List<QuestionDto>,
    val currentIndex: Int = 0,
    val answers: Map<Long, SessionAnswerBaseline> = emptyMap(),
    val flagged: Set<Long> = emptySet(),
    val completion: MasterExamAttemptDto? = null,
) {
    val question: QuestionDto get() = questions[currentIndex]
}

internal class DemoMasterExams(
    private val store: DemoStore,
    private val fixtures: DemoFixtures,
    private val examName: () -> String,
    private val clock: () -> Instant = Instant::now,
) : LearnerMasterExams {
    private val sample by lazy {
        fixtures.questions.filter { question -> question.correctAnswer?.let { it in 1..question.choices.size } == true }
            .take(SAMPLE_MASTER_QUESTIONS)
    }

    override suspend fun notices() = withContext(Dispatchers.IO) {
        store.readLocal { data ->
            val notices = if (data.masterAcknowledged) emptyList() else listOf(data.exam())
            MasterExamNoticesDto(notices, notices.size)
        }
    }

    override suspend fun list() = withContext(Dispatchers.IO) {
        store.readLocal { MasterExamListDto(listOf(it.exam()), 1) }
    }

    override suspend fun detail(id: Long) = withContext(Dispatchers.IO) {
        requireExam(id)
        store.readLocal { it.exam() }
    }

    override suspend fun acknowledge(id: Long) = withContext(Dispatchers.IO) {
        requireExam(id)
        store.changeLocal { it.copy(masterAcknowledged = true) }
    }

    override suspend fun start(id: Long) = withContext(Dispatchers.IO) {
        requireExam(id)
        store.changeLocal { data ->
            if (!data.masterAcknowledged) throw demoConflict()
            if (data.masterExam != null) return@changeLocal data
            val start = clock()
            val deadline = minOf(start.plusSeconds(SAMPLE_MASTER_DURATION * 60L), closeAt(start))
            if (!deadline.isAfter(start)) throw demoConflict()
            data.copy(masterExam = DemoMasterAttempt(UUID.randomUUID().toString(), start.toString(),
                deadline.toString(), sample))
        }
    }

    override suspend fun status(id: Long) = withContext(Dispatchers.IO) {
        requireExam(id)
        store.updateLocal { data ->
            val attempt = data.attempt()
            val now = clock()
            val deadlinePassed = !now.isBefore(Instant.parse(attempt.deadlineAt))
            val current = if (attempt.completion == null && deadlinePassed) complete(data, attempt, now, true) else data
            val resolved = current.attempt()
            current to MasterExamStatusDto(
                attemptId = SAMPLE_MASTER_EXAM_ID,
                sessionId = resolved.sessionId,
                isComplete = resolved.completion != null,
                questionIds = resolved.questions.map { it.id },
                answers = resolved.answers.mapKeys { it.key.toString() }.mapValues { (_, answer) -> answer.slot() },
                currentQuestionId = resolved.question.id,
                deadlineAt = resolved.deadlineAt,
                serverNow = now.toString(),
                graceSeconds = 0,
            )
        }
    }

    override suspend fun question(id: Long) = withContext(Dispatchers.IO) {
        requireExam(id)
        store.readLocal { data ->
            val attempt = data.attempt()
            if (attempt.completion != null) throw demoConflict()
            val question = attempt.question
            val saved = attempt.answers[question.id]
            val translations = JsonObject(question.translations.mapValues { (_, value) ->
                JsonObject((value as JsonObject).filterKeys { it == "question" || it == "choices" })
            })
            SessionQuestionPageDto(
                attempt.currentIndex, attempt.questions.size,
                SessionQuestionDto(question.id, question.question, question.choices, translations = translations, case = question.case),
                savedAnswer = saved?.answer, savedConfidence = saved?.confidence,
            )
        }
    }

    override suspend fun answer(id: Long, request: MasterExamAnswerRequest) = withContext(Dispatchers.IO) {
        requireExam(id)
        store.changeLocal { data ->
            val attempt = data.activeAttempt()
            val question = attempt.question
            val previous = attempt.answers[question.id]
            if (request.sessionId != attempt.sessionId || request.questionId != question.id ||
                request.expectedSlot != previous?.slot()) throw demoConflict()
            if (request.answer !in 1..question.choices.size || request.confidence !in 1..3) throw invalidDemoRequest()
            val answer = SessionAnswerBaseline(request.answer, request.confidence)
            data.copy(masterExam = attempt.copy(answers = attempt.answers + (question.id to answer)))
        }
    }

    override suspend fun goto(id: Long, questionId: Long, sessionId: String, currentId: Long?) = withContext(Dispatchers.IO) {
        requireExam(id)
        store.changeLocal { data ->
            val attempt = data.activeAttempt()
            if (sessionId != attempt.sessionId || currentId != attempt.question.id) throw demoConflict()
            val target = attempt.questions.indexOfFirst { it.id == questionId }
            if (target < 0) throw demoMissing()
            data.copy(masterExam = attempt.copy(currentIndex = target))
        }
    }

    override suspend fun finish(id: Long) = withContext(Dispatchers.IO) {
        requireExam(id)
        store.updateLocal { data ->
            val attempt = data.attempt()
            val now = clock()
            val current = if (attempt.completion != null) data
                else complete(data, attempt, now, !now.isBefore(Instant.parse(attempt.deadlineAt)))
            current to requireNotNull(current.attempt().completion)
        }
    }

    override suspend fun flag(id: Long, questionId: Long, reason: String) = withContext(Dispatchers.IO) {
        requireExam(id)
        store.changeLocal { data ->
            val attempt = data.activeAttempt()
            if (attempt.question.id != questionId) throw demoConflict()
            if (reason.isBlank()) throw invalidDemoRequest()
            data.copy(masterExam = attempt.copy(flagged = attempt.flagged + questionId))
        }
    }

    private fun complete(data: DemoData, attempt: DemoMasterAttempt, now: Instant, forced: Boolean): DemoData {
        val finishedAt = minOf(now, Instant.parse(attempt.deadlineAt))
        val elapsed = Duration.between(Instant.parse(attempt.startedAt), finishedAt).seconds
            .coerceIn(0, SAMPLE_MASTER_DURATION * 60L).toInt()
        val name = examName()
        val result = buildDemoResult(attempt.sessionId, data.nextHistoryId, TestMode.EXAM.path,
            attempt.questions, attempt.questions.map { attempt.answers[it.id] }, elapsed)
        val completion = MasterExamAttemptDto(
            id = SAMPLE_MASTER_EXAM_ID, examName = name, sessionId = attempt.sessionId,
            isComplete = true, forcedFinish = forced, correctCount = result.correctCount,
            totalQuestions = result.totalQuestions, answeredCount = result.answeredCount,
            accuracy = result.accuracy, weightedScore = result.accuracy,
            startedAt = attempt.startedAt, finishedAt = finishedAt.toString(),
        )
        return data.copy(masterExam = attempt.copy(completion = completion),
            completions = data.completions + (attempt.sessionId to DemoCompletion(result, attempt.startedAt, finishedAt.toString(), name)),
            nextHistoryId = data.nextHistoryId + 1)
    }

    private fun DemoData.exam(): MasterExamDto {
        val attempt = masterExam
        return MasterExamDto(
            id = SAMPLE_MASTER_EXAM_ID, name = examName(), status = "active", storedStatus = "published",
            opensAt = Instant.parse("2026-01-01T00:00:00Z").toString(), closesAt = closeAt(clock()).toString(),
            durationMinutes = SAMPLE_MASTER_DURATION, questionCount = attempt?.questions?.size ?: sample.size,
            hasAcknowledged = masterAcknowledged,
            myAttempt = attempt?.let {
                it.completion ?: MasterExamAttemptDto(SAMPLE_MASTER_EXAM_ID, examName(), it.sessionId,
                    totalQuestions = it.questions.size, answeredCount = it.answers.size, startedAt = it.startedAt)
            },
        )
    }

    private fun DemoData.attempt() = masterExam ?: throw demoMissing()

    private fun DemoData.activeAttempt(): DemoMasterAttempt = attempt().also {
        if (it.completion != null || !clock().isBefore(Instant.parse(it.deadlineAt))) throw demoConflict()
    }

    private fun requireExam(id: Long) {
        if (id != SAMPLE_MASTER_EXAM_ID) throw demoMissing()
    }

    private fun SessionAnswerBaseline.slot() = JsonObject(mapOf(
        "answer" to JsonPrimitive(requireNotNull(answer)), "confidence" to JsonPrimitive(requireNotNull(confidence)),
    ))

    private fun closeAt(now: Instant) = now.plusMillis(DemoExpiry.millisRemaining(now.toEpochMilli()))
}

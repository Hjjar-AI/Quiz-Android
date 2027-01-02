package com.mukhtabir.android.demo

import android.content.Context
import com.mukhtabir.android.data.remote.*
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

internal class DemoFixtures(private val context: Context) {
    val user = UserDto(
        id = SAMPLE_USER_ID,
        username = "demo",
        fullName = context.getString(R.string.sample_learner),
        role = "member",
        capabilities = listOf("tests.start", "tests.view_own_history"),
    )
    private val reviewedQuestions by lazy { loadQuestions("reviewed_questions.json") }
    val questions by lazy {
        reviewedQuestions + loadQuestions("pretest_psychiatry14.json") +
            loadQuestions("medicine_year_5.json") +
            loadQuestions("behavioral_and_syrian_board_2026.json")
    }
    val categories by lazy {
        questions.mapNotNull { question ->
            val id = question.category ?: return@mapNotNull null
            val name = question.categoryName ?: return@mapNotNull null
            CategoryDto(id = id, name = name)
        }.distinctBy { it.id }
    }

    private fun loadQuestions(asset: String): List<QuestionDto> {
        // The asset retains the export UUID alongside its derived numeric demo ID.
        val json = Json { ignoreUnknownKeys = true }
        return context.assets.open(asset).bufferedReader().use { reader ->
            json.decodeFromString(ListSerializer(QuestionDto.serializer()), reader.readText())
        }.map { question ->
            val case = question.case?.let { context ->
                if (context.key == null && context.id != null) context.copy(key = "demo-case-${context.id}") else context
            }
            question.copy(difficulty = question.difficulty.ifBlank { "medium" }, case = case,
                knowledgeObject = question.category, knowledgeObjectTitle = question.categoryName)
        }
    }
    val byId by lazy { questions.associateBy { it.id } }
    val sourceBooks by lazy {
        questions.groupingBy { requireNotNull(it.sourceDocument) }.eachCount()
            .map { (title, count) -> SourceBookDto(title, count) }
    }

    fun seed(): DemoData {
        val yesterday = Instant.now().minus(1, ChronoUnit.DAYS)
        val first = reviewedQuestions.take(3)
        val wrongAnswer = if (first[1].correctAnswer == 1) 2 else 1
        val answers = listOf(
            SessionAnswerBaseline(first[0].correctAnswer, 3),
            SessionAnswerBaseline(wrongAnswer, 3),
            SessionAnswerBaseline(first[2].correctAnswer, 1),
        )
        val result = buildDemoResult("sample-study", 1, TestMode.STUDY.path, first, answers, 105)
        val completion = DemoCompletion(result, yesterday.minusSeconds(105).toString(), yesterday.toString(),
            first[0].sourceDocument)
        val pack = OfflinePack("sample-pack", "sample", reviewedQuestions.takeLast(4), imagesIncluded = false)
        return DemoData(
            bookmarks = first.map { it.id }.toSet(),
            completions = mapOf("sample-study" to completion),
            nextHistoryId = 2,
            offline = listOf(pack.newMaterial()),
        )
    }
}

internal fun buildDemoResult(
    identity: String,
    historyId: Long,
    mode: String,
    questions: List<QuestionDto>,
    answers: List<SessionAnswerBaseline?>,
    elapsed: Int,
): SessionResultsDto {
    val rows = questions.mapIndexed { index, raw ->
        val question = raw.localizedForDisplay()
        val answer = answers[index]
        SessionResultItemDto(
            questionId = question.id, question = question.question, choices = question.choices,
            correctAnswer = question.correctAnswer, userAnswer = answer?.answer, finalAnswer = answer?.answer,
            isCorrect = answer?.answer != null && answer.answer == question.correctAnswer,
            confidenceScore = answer?.confidence, finalConfidenceScore = answer?.confidence,
            preAnswer = answer?.preAnswer, errorReason = answer?.errorReason,
            explanation = question.explanation, categoryId = question.category, categoryName = question.categoryName,
            categoryColor = question.categoryColor, tagNames = question.tags, difficulty = question.difficulty, case = question.case,
        )
    }
    val correct = rows.count { it.isCorrect }
    return SessionResultsDto(
        results = rows, correctCount = correct, totalQuestions = rows.size,
        accuracy = if (rows.isEmpty()) 0.0 else 100.0 * correct / rows.size,
        totalTime = elapsed, answeredCount = rows.count { it.userAnswer != null },
        confidenceCorrect = rows.count { it.isCorrect && it.confidenceScore == 3 },
        confidenceFragile = rows.count { it.isCorrect && (it.confidenceScore ?: 3) < 3 },
        sourceSessionId = identity, historyId = historyId, mode = mode,
    )
}

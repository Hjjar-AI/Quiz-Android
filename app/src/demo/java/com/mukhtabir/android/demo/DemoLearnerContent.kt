package com.mukhtabir.android.demo

import com.mukhtabir.android.data.remote.ClinicalCaseDetailDto
import com.mukhtabir.android.data.remote.ClinicalCaseListDto
import com.mukhtabir.android.data.remote.KnowledgeDetailDto
import com.mukhtabir.android.data.remote.KnowledgeMapDto
import com.mukhtabir.android.data.remote.KnowledgeMapItemDto
import com.mukhtabir.android.data.remote.KnowledgeMapSummaryDto
import com.mukhtabir.android.data.remote.LearnerAccount
import com.mukhtabir.android.data.remote.LearnerCases
import com.mukhtabir.android.data.remote.LearnerKnowledge
import com.mukhtabir.android.data.remote.localizedForDisplay
import com.mukhtabir.android.util.arabicSearchKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class DemoLearnerContent(
    private val store: DemoStore,
    private val fixtures: DemoFixtures,
) : LearnerKnowledge, LearnerCases, LearnerAccount {
    private val byCategory by lazy { fixtures.questions.filter { it.category != null }.groupBy { it.category } }
    private val byCase by lazy { fixtures.questions.filter { it.case?.key != null }.groupBy { it.case?.key } }

    override suspend fun knowledgeMap() = withContext(Dispatchers.IO) {
        store.readLocal { data ->
            val latest = data.latestAnswers().associateBy { it.questionId }
            val items = fixtures.categories.map { category ->
                val ids = byCategory[category.id].orEmpty().map { it.id }
                val attempted = ids.mapNotNull(latest::get)
                val mastery = if (attempted.isEmpty()) 0.0 else 100.0 * attempted.count { it.isCorrect } / attempted.size
                val status = when {
                    attempted.isEmpty() -> "unstarted"
                    attempted.size == ids.size && mastery >= 80.0 -> "mastered"
                    mastery >= 50.0 -> "developing"
                    else -> "needs_work"
                }
                KnowledgeMapItemDto(category.id, category.name, questionIds = ids, questionsCount = ids.size,
                    attemptedQuestions = attempted.size, coverage = 100 * attempted.size / ids.size,
                    totalAttempts = data.completions.values.sumOf { entry ->
                        entry.result.results.count { it.categoryId == category.id && it.userAnswer != null }
                    },
                    averageConfidence = attempted.mapNotNull { it.confidenceScore }.takeIf { it.isNotEmpty() }?.average(),
                    masteryScore = mastery, status = status)
            }
            val started = items.filter { it.attemptedQuestions > 0 }
            KnowledgeMapDto(
                KnowledgeMapSummaryDto(totalObjects = items.size, startedObjects = started.size,
                    masteredObjects = started.count { it.status == "mastered" },
                    developingObjects = started.count { it.status == "developing" },
                    needsWorkObjects = started.count { it.status == "needs_work" },
                    unstartedObjects = items.size - started.size,
                    averageMastery = started.map { it.masteryScore }.takeIf { it.isNotEmpty() }?.average()?.toInt() ?: 0),
                items,
            )
        }
    }

    override suspend fun knowledgeDetail(id: Long) = withContext(Dispatchers.IO) {
        store.readLocal {
            val category = fixtures.categories.firstOrNull { it.id == id } ?: throw demoMissing()
            val questions = byCategory[id].orEmpty()
            KnowledgeDetailDto(id = id, title = category.name, category = id, questionCount = questions.size,
                tags = questions.flatMap { it.tags }.distinct().sorted())
        }
    }

    override suspend fun cases(search: String, page: Int, size: Int) = withContext(Dispatchers.IO) {
        store.readLocal {
            val pageSize = size.coerceIn(1, 500)
            val term = search.trim().arabicSearchKey()
            val matches = byCase.values.map { requireNotNull(it.first().case).localizedForDisplay() }
                .filter { item -> listOf(item.title, item.stem).any { it.orEmpty().arabicSearchKey().contains(term, ignoreCase = true) } }
            val totalPages = ((matches.size - 1).coerceAtLeast(0) / pageSize) + 1
            val safePage = page.coerceIn(1, totalPages)
            ClinicalCaseListDto(matches.drop((safePage - 1) * pageSize).take(pageSize), matches.size, safePage, totalPages)
        }
    }

    override suspend fun caseDetail(key: String) = withContext(Dispatchers.IO) {
        store.readLocal {
            val questions = byCase[key] ?: throw demoMissing()
            val context = requireNotNull(questions.first().case)
            ClinicalCaseDetailDto(key = key, title = context.title, stem = context.stem,
                translations = context.translations, questions = questions.sortedBy { it.caseOrder ?: Int.MAX_VALUE })
        }
    }

    override suspend fun currentUser() = withContext(Dispatchers.IO) { store.readLocal { fixtures.user } }

    override suspend fun changePassword(currentPassword: String, newPassword: String) {
        // This form demonstrates the interaction with sample inputs. No credential is retained.
        withContext(Dispatchers.IO) {
            store.readLocal {
                if (currentPassword.isBlank() || newPassword.isBlank() || currentPassword == newPassword) {
                    throw invalidDemoRequest()
                }
            }
        }
    }
}

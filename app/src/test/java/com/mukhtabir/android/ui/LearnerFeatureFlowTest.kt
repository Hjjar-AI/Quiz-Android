package com.mukhtabir.android.ui

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.mukhtabir.android.data.remote.*
import com.mukhtabir.android.testing.HttpViewModelTest
import com.mukhtabir.android.ui.analytics.AnalyticsViewModel
import com.mukhtabir.android.ui.groups.GroupsViewModel
import com.mukhtabir.android.ui.home.DashboardSection
import com.mukhtabir.android.ui.home.DashboardViewModel
import com.mukhtabir.android.ui.notices.NoticesViewModel
import com.mukhtabir.android.ui.questions.LibraryRatingsViewModel
import com.mukhtabir.android.ui.questions.QuestionLibraryViewModel
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class,
    shadows = [TransportMasterKeysShadow::class, TransportPreferencesShadow::class])
class LearnerFeatureFlowTest : HttpViewModelTest() {
    @Test fun `Library keeps selected questions across pages and enforces the practice limit`() {
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/questions/" -> questionPage(request.requestUrl?.queryParameter("page")?.toInt() ?: 1)
            "/api/v1/questions/categories/", "/api/v1/questions/tags/" -> envelope("""{"items":[]}""")
            else -> errorResponse(404)
        } }
        val vm = library()
        await(vm.state) { !it.isLoading && it.items.any { q -> q.id == 13L } }
        vm.toggleSelection(13)
        vm.nextPage()
        await(vm.state) { !it.isLoading && it.page == 2 }
        assertEquals(setOf(13L), vm.state.value.selectedIds)
        vm.toggleSelection(14)
        assertEquals(setOf(13L), vm.state.value.selectedIds)
        assertTrue(vm.state.value.selectionLimitReached)
        vm.clearSelection()
        vm.toggleSelection(14)
        assertEquals(setOf(14L), vm.state.value.selectedIds)
    }

    @Test fun `a superseded Library read cannot replace the newer result or surface cancellation as error`() = runTest {
        val firstRead = CompletableDeferred<Continuation<QuestionPageDto>>()
        val firstReadFinished = CompletableDeferred<Unit>()

        fun pageResult(page: Int) = QuestionPageDto(
            items = listOf(QuestionDto(id = 12L + page, question = "Page $page")),
            total = 2, page = page, perPage = 1, totalPages = 2,
        )

        val questions = object : LearnerQuestions by QuestionService(api) {
            override suspend fun tags() = TagListDto()

            override suspend fun list(
                page: Int, perPage: Int, search: String?, categoryId: Long?, difficulty: String?,
                verifiedOnly: Boolean, tag: String?,
            ): QuestionPageDto {
                if (page == 2) return pageResult(2)
                check(page == 1) { "Unexpected page $page" }
                currentCoroutineContext().job.invokeOnCompletion { firstReadFinished.complete(Unit) }
                // Let the stale response arrive even after the ViewModel cancels its read.
                return suspendCoroutine { firstRead.complete(it) }
            }
        }
        val categories = object : LearnerCategories {
            override suspend fun list() = CategoryListDto()
        }
        val vm = own(QuestionLibraryViewModel(questions, categories, 1, 1, false, 41, SavedStateHandle(), ""))
        val staleResponse = withTimeout(5_000) { firstRead.await() }
        try {
            vm.load(2)
            withTimeout(5_000) { vm.state.first { !it.isLoading && it.page == 2 } }
        } finally {
            staleResponse.resume(pageResult(1))
        }
        withTimeout(5_000) { firstReadFinished.await() }
        assertEquals(2, vm.state.value.page)
        assertEquals(14L, vm.state.value.items.single().id)
        assertNull(vm.state.value.error)
    }

    @Test fun `lost rating response retains the draft and requires a read and review before edits`() {
        val committed = AtomicBoolean(false)
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/questions/ratings/" -> envelope(
                """{"items":[{"question_id":13,"user_rating":${if (committed.get()) 4 else 0},"average":4.25,"count":3}]}""",
            )
            "/api/v1/questions/13/rate/" -> {
                committed.set(true)
                MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            }
            else -> errorResponse(404)
        } }
        val vm = own(LibraryRatingsViewModel(QuestionService(api)))
        vm.visible(listOf(13, 13))
        await(vm.state) { !it.loading && 13L in it.rows }
        assertEquals("13", requests.first().requestUrl?.queryParameter("ids"))
        vm.select(13, 4)
        vm.save(13)
        await(vm.state) { it.savingId == null && 13L in it.uncertain }
        vm.select(13, 5)
        vm.save(13)
        assertEquals(4, vm.state.value.drafts[13L])
        vm.refresh()
        await(vm.state) { !it.loading && 13L in it.reviewed }
        assertEquals(4, vm.state.value.rows[13L]?.userRating)
        vm.acknowledge(13)
        vm.save(13)
        assertTrue(vm.state.value.uncertain.isEmpty())
        val posts = requests.filter { it.requestUrl?.encodedPath == "/api/v1/questions/13/rate/" }
        assertEquals(1, posts.size)
        assertEquals(4, Json.parseToJsonElement(posts.single().body.clone().readUtf8()).jsonObject.getValue("rating").jsonPrimitive.int)
    }

    @Test fun `analytics keeps the previous range on error and rejects unavailable admin reports`() {
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/analytics/summary/" -> when (request.requestUrl?.queryParameter("days")) {
                "7" -> errorResponse()
                "90" -> envelope("""{"confidence_stats":{"total_attempted":90}}""")
                else -> envelope("""{"confidence_stats":{"total_attempted":30}}""")
            }
            "/api/v1/analytics/category-mastery/", "/api/v1/analytics/streak-history/" -> envelope("{}")
            else -> errorResponse(404)
        } }
        val handle = SavedStateHandle()
        val vm = own(AnalyticsViewModel(AnalyticsService(api), false, false, handle, 41))
        await(vm.state) { it.loading.isEmpty() && it.summaryDays == 30 }
        vm.retry("active_users")
        vm.retry("retention")
        vm.selectDays(7)
        val failed = await(vm.state) { it.loading.isEmpty() && "summary" in it.errors }
        assertEquals(7, failed.days)
        assertEquals(30, failed.summaryDays)
        assertEquals(30, failed.summary?.confidenceStats?.totalAttempted)
        assertNotNull(failed.streak)
        vm.selectDays(90)
        await(vm.state) { it.loading.isEmpty() && it.summaryDays == 90 }
        assertTrue(vm.state.value.errors.isEmpty())
        assertEquals(90, vm.state.value.summary?.confidenceStats?.totalAttempted)
        assertFalse(requests.any { it.path.orEmpty().contains("/admin/") || it.path.orEmpty().contains("active-users") })
        val restored = own(AnalyticsViewModel(AnalyticsService(api), false, false, handle, 41))
        assertEquals(90, restored.state.value.days)
    }

    @Test fun `closed dashboard card reloads after refresh and a failed reload retains its previous snapshot`() {
        val failActivity = AtomicBoolean(false)
        respond = { request ->
            if (request.requestUrl?.encodedPath == "/api/v1/analytics/streak-history/" && !failActivity.get()) {
                envelope("""{"current_streak":5,"days":[{"date":"2026-12-01","sessions":1,"questions":0}]}""")
            } else errorResponse()
        }
        val vm = own(DashboardViewModel(BookmarkService(api), QuestionService(api), TipsService(api),
            AnalyticsService(api), PlannerService(api), MasterExamService(api)))
        vm.initializeToday(canStartTests = false)
        vm.setExpanded(DashboardSection.TIPS, false)
        vm.setExpanded(DashboardSection.ACTIVITY, true)
        await(vm.state) { DashboardSection.ACTIVITY in it.loaded && it.activity != null }
        assertEquals(5, vm.state.value.activity?.currentStreak)
        assertEquals(1, vm.state.value.activity?.days?.single()?.sessions)
        vm.setExpanded(DashboardSection.ACTIVITY, false)
        vm.refresh()
        assertTrue(DashboardSection.ACTIVITY in vm.state.value.stale)
        assertEquals(1, requests.size)
        failActivity.set(true)
        vm.setExpanded(DashboardSection.ACTIVITY, true)
        await(vm.state) { DashboardSection.ACTIVITY !in it.loading && DashboardSection.ACTIVITY in it.errors }
        assertEquals(5, vm.state.value.activity?.currentStreak)
        assertEquals(2, requests.size)
    }

    @Test fun `Home overview reads learner totals without fetching bank verification counts`() {
        val summaries = setOf("/api/v1/questions/attempt-summary/", "/api/v1/questions/bookmarks/count/")
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/questions/attempt-summary/" -> envelope("""{"total_seen":12}""")
            "/api/v1/questions/bookmarks/count/" -> envelope("""{"count":3}""")
            else -> errorResponse()
        } }
        val vm = own(DashboardViewModel(BookmarkService(api), QuestionService(api), TipsService(api),
            AnalyticsService(api), PlannerService(api), MasterExamService(api)))
        vm.setExpanded(DashboardSection.OVERVIEW, true)
        val overview = await(vm.state) { DashboardSection.OVERVIEW in it.loaded }
        assertEquals(12, overview.attempts.totalSeen)
        assertEquals(3, overview.bookmarkCount)
        assertEquals(summaries, requests.mapNotNull { it.requestUrl?.encodedPath }.toSet())
        assertEquals(2, requests.size)
    }

    @Test fun `notices retain last successful content on failure and clear it on confirmed empty response`() {
        respond = { envelope("""{"items":[{"id":7,"name":"Scheduled exam","opens_at":"2026-12-05T10:00:00Z","closes_at":"2026-12-05T12:00:00Z","duration_minutes":45}],"count":1}""") }
        val vm = own(NoticesViewModel(MasterExamService(api)))
        await(vm.state) { !it.busy && it.loaded }
        assertEquals(7L, vm.state.value.items.single().id)
        respond = { errorResponse() }
        vm.refresh()
        await(vm.state) { !it.busy && it.error != null }
        assertEquals(7L, vm.state.value.items.single().id)
        respond = { envelope("""{"items":[],"count":0}""") }
        vm.refresh()
        await(vm.state) { !it.busy && it.error == null && it.items.isEmpty() }
        assertTrue(vm.state.value.loaded)
    }

    @Test fun `group visibility sends explicit false and leaderboard preserves requested period`() = runBlocking {
        respond = { request -> if (request.method == "GET") envelope(
            """{"group":{"id":7,"name":"Group"},"days":30,"rows":[]}""",
        ) else envelope("{}") }
        val groups = GroupService(api)
        groups.setVisibility(7, false)
        groups.leaderboard(7, 30)
        val write = requests.single { it.method == "POST" }
        assertEquals("/api/v1/study/groups/7/visibility/", write.requestUrl?.encodedPath)
        assertEquals(false, Json.parseToJsonElement(write.body.clone().readUtf8()).jsonObject.getValue("show_in_leaderboard").jsonPrimitive.boolean)
        assertEquals("30", requests.last().requestUrl?.queryParameter("days"))
    }

    @Test fun `group visibility requires a membership read after an uncertain change`() {
        val hidden = AtomicBoolean(false)
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/study/groups/mine/" -> envelope(
                """{"items":[{"id":7,"name":"Group","show_in_leaderboard":${!hidden.get()}}]}""",
            )
            "/api/v1/study/groups/7/leaderboard/" -> envelope("""{"group":{"id":7,"name":"Group"},"days":7}""")
            "/api/v1/study/groups/7/visibility/" -> {
                hidden.set(true)
                MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            }
            else -> errorResponse(404)
        } }
        val vm = own(GroupsViewModel(GroupService(api), 41, SavedStateHandle()))
        await(vm.state) { !it.boardLoading && it.leaderboard != null }
        vm.setVisible(false)
        val uncertain = await(vm.state) { !it.visibilityBusy && it.visibilityNeedsReview }
        assertTrue(uncertain.visible)
        vm.setVisible(false)
        vm.retryVisibility()
        val confirmed = await(vm.state) { !it.loading && !it.boardLoading && !it.visibilityNeedsReview && !it.visible }
        assertNull(confirmed.actionError)
        assertEquals(1, requests.count { it.method == "POST" })
        assertEquals(2, requests.count { it.requestUrl?.encodedPath == "/api/v1/study/groups/mine/" })
    }

    private fun library() = own(QuestionLibraryViewModel(QuestionService(api), CategoryService(api), 1, 1, false,
        41, SavedStateHandle(), ""))

    private fun questionPage(page: Int): MockResponse = envelope(
        """{"items":[{"id":${12 + page},"question":"Page $page"}],"total":2,"page":$page,"per_page":1,"total_pages":2}""",
    )
}

package com.mukhtabir.android.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.mukhtabir.android.core.SessionDraftStore
import com.mukhtabir.android.data.remote.*
import com.mukhtabir.android.testing.HttpViewModelTest
import com.mukhtabir.android.ui.admin.AdminAccountViewModel
import com.mukhtabir.android.ui.admin.ModerationMode
import com.mukhtabir.android.ui.admin.ModerationViewModel
import com.mukhtabir.android.ui.masterexams.ExamDraftLibraryViewModel
import com.mukhtabir.android.ui.masterexams.MasterExamsViewModel
import com.mukhtabir.android.ui.questions.QuestionEditorViewModel
import com.mukhtabir.android.ui.transfer.TransferViewModel
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class,
    shadows = [TransportMasterKeysShadow::class, TransportPreferencesShadow::class])
class OperatorFeatureFlowTest : HttpViewModelTest() {
    @get:Rule val files = TemporaryFolder()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun `draft library filters foreign and published rows and clamps pages`() {
        respond = { request ->
            if (request.requestUrl?.encodedPath == "/api/v1/exam/master/drafts/") {
                envelope("""{"items":[${draft(13)},${draft(14, owner = 42)},${draft(15, draft = false)},${draft(16)}]}""")
            } else errorResponse(404)
        }
        val vm = draftLibrary()
        await(vm.state) { !it.busy && it.rows.isNotEmpty() }
        assertEquals(listOf(13L, 16L), vm.state.value.rows.map { it.id })
        vm.page(99, 1)
        assertEquals(2, vm.state.value.page)
        vm.page(-3, 0)
        assertEquals(1, vm.state.value.page)
    }

    @Test fun `question editor reconciles a lost create response with the original operation receipt`() {
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/questions/categories/" -> envelope("""{"items":[]}""")
            "/api/v1/questions/" -> if (request.method == "POST") {
                MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            } else envelope("""{"id":13,"question":"Edited question","choices":["One","Two"],"correct_answer":2,"owned_by":41}""")
            else -> errorResponse(404)
        } }
        val store = SessionDraftStore(context).also { it.bind(41).getOrThrow() }
        val vm = own(QuestionEditorViewModel(null, QuestionService(api), CategoryService(api), 41,
            canCreate = true, canEditOwn = false, canEditAny = false, store = store))
        val ready = await(vm.state) { it.loaded && !it.loading }
        vm.field("text", "Edited question")
        val (first, second) = ready.choices
        vm.choice(first.id, "One")
        vm.choice(second.id, "Two")
        vm.selectCorrect(second.id)
        vm.save()
        val uncertain = await(vm.state) { !it.loading && it.needsReview }
        val operation = requireNotNull(uncertain.operationId)
        assertTrue(uncertain.dirty)
        vm.save()
        vm.reviewWrite()
        val confirmed = await(vm.state) { !it.loading && it.savedId == 13L }
        assertFalse(confirmed.dirty)
        assertFalse(confirmed.needsReview)
        val calls = requests.filter { it.requestUrl?.encodedPath == "/api/v1/questions/" }
        assertEquals(listOf("POST", "GET"), calls.map { it.method })
        assertEquals(operation, calls.first().bodyJson().getValue("operation_id").jsonPrimitive.content)
        assertEquals(2, calls.first().bodyJson().getValue("correct_answer").jsonPrimitive.int)
        assertEquals(operation, calls.last().requestUrl?.queryParameter("operation_id"))
    }

    @Test fun `draft editor reconciles a committed update by reading it after a lost response`() {
        val committed = AtomicBoolean(false)
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/exam/master/drafts/13/" -> if (request.method == "PUT") {
                committed.set(true)
                MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            } else envelope(if (committed.get()) draft(13, text = "Edited question", version = 3) else draft(13))
            "/api/v1/questions/categories/" -> envelope("""{"items":[]}""")
            else -> errorResponse(404)
        } }
        val vm = draftLibrary(initialId = 13)
        await(vm.state) { !it.busy && it.selected?.id == 13L }
        vm.edit { it.copy(question = "Edited question") }
        vm.save()
        await(vm.state) { !it.busy && it.uncertain == "save" }
        assertEquals("Edited question", vm.state.value.form?.question)
        vm.save()
        assertEquals(1, requests.count { it.method == "PUT" })
        vm.reconcile()
        val state = await(vm.state) { !it.busy && it.uncertain == null && it.selected?.version == 3 }
        assertFalse(state.review)
        assertEquals("Edited question", state.form?.question)
        val write = requests.single { it.method == "PUT" }.bodyJson()
        assertEquals(2, write.getValue("expected_version").jsonPrimitive.int)
        assertEquals("Edited question", write.getValue("question").jsonPrimitive.content)
    }

    @Test fun `master lifecycle and delete flows preserve verbs and distinct query parameters`() = runBlocking {
        val service = MasterExamService(api)
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/exam/master/7/publish/", "/api/v1/exam/master/7/cancel/" -> {
                val status = if (request.path.orEmpty().endsWith("/publish/")) "published" else "cancelled"
                envelope("""{"id":7,"name":"Assessment","primary_attending":41,"opens_at":"2026-12-05T10:00:00Z","closes_at":"2026-12-05T12:00:00Z","duration_minutes":45,"version":3,"stored_status":"$status"}""")
            }
            else -> envelope("null")
        } }
        assertEquals("published", service.lifecycle(7, "publish").storedStatus)
        assertEquals("cancelled", service.lifecycle(7, "cancel").storedStatus)
        service.deleteDraft(13, 2)
        service.deleteExam(7, "keep_drafts")
        val writes = requests.filterNot { it.requestUrl?.encodedPath == "/api/v1/auth/csrf/" }
        assertEquals(listOf("POST", "POST", "DELETE", "DELETE"), writes.map { it.method })
        assertEquals("2", writes[2].requestUrl?.queryParameter("expected_version"))
        assertEquals("keep_drafts", writes[3].requestUrl?.queryParameter("delete_mode"))
        assertEquals(0L, writes[2].bodySize)
        assertEquals(0L, writes[3].bodySize)
    }

    @Test fun `flag moderation retains unresolved selection after partial success and never replays automatically`() {
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/questions/admin/flags/" -> envelope("""{"items":[{"id":8,"question_id":31},{"id":9,"question_id":32}],"total":2}""")
            "/api/v1/questions/ratings/" -> envelope("""{"items":[]}""")
            "/api/v1/questions/admin/flags/8/resolve/" -> envelope("null")
            "/api/v1/questions/admin/flags/9/resolve/" -> errorResponse()
            else -> errorResponse(404)
        } }
        val vm = own(ModerationViewModel(ModerationMode.FLAGS, ModerationService(api), 20, true))
        await(vm.state) { it.loaded && !it.loading }
        vm.selectPage()
        vm.resolve()
        val state = await(vm.state) { !it.busy && it.actionError != null }
        assertEquals(1, state.processed)
        assertEquals(setOf(9L), state.selected)
        assertEquals(listOf(9L), state.flags.map { it.id })
        assertTrue(state.needsReview)
        vm.resolve()
        assertEquals(2, requests.count { it.requestUrl?.encodedPath.orEmpty().endsWith("/resolve/") })
    }

    @Test fun `published exam eligibility follows the server window and permits only unfinished makeup attempts`() {
        val exam = MasterExamDto(7, "Assessment", status = "active", storedStatus = "published",
            opensAt = "2026-12-05T10:00:00Z", closesAt = "2026-12-05T12:00:00Z", durationMinutes = 45)
        assertTrue(MasterExamsViewModel.canStart(exam))
        assertFalse(MasterExamsViewModel.canStart(exam.copy(storedStatus = "cancelled")))
        assertFalse(MasterExamsViewModel.canStart(exam.copy(status = "scheduled", allowMakeup = true)))
        assertFalse(MasterExamsViewModel.canStart(exam.copy(status = "completed")))
        val makeup = exam.copy(status = "completed", allowMakeup = true)
        assertTrue(MasterExamsViewModel.canStart(makeup))
        val finished = MasterExamAttemptDto(8, sessionId = "finished", isComplete = true, startedAt = exam.opensAt)
        assertFalse(MasterExamsViewModel.canStart(makeup.copy(myAttempt = finished)))
    }

    @Test fun `master answers send an explicit empty slot or the reviewed slot for the same session`() = runBlocking {
        respond = { envelope("null") }
        val service = MasterExamService(api)
        val slot = buildJsonObject { put("answer", 1); put("confidence", 2) }
        service.answer(7, MasterExamAnswerRequest(13, 1, 2, sessionId = "sample-session"))
        service.answer(7, MasterExamAnswerRequest(13, 2, 3, slot, "sample-session"))
        val writes = requests.filter { it.requestUrl?.encodedPath == "/api/v1/exam/master/7/attempt/answer/" }
        assertEquals(2, writes.size)
        assertEquals(JsonNull, writes[0].bodyJson().getValue("expected_slot"))
        assertEquals(slot, writes[1].bodyJson().getValue("expected_slot"))
        for (request in writes) {
            assertEquals(13L, request.bodyJson().getValue("question_id").jsonPrimitive.long)
            assertEquals("sample-session", request.bodyJson().getValue("session_id").jsonPrimitive.content)
        }
    }

    @Test fun `account disable records confirmed success even if refreshing the account fails`() {
        val written = AtomicBoolean(false)
        respond = { request -> when (request.requestUrl?.encodedPath) {
            "/api/v1/auth/admin/users/42/" -> if (written.get()) errorResponse() else
                envelope("""{"id":42,"username":"sample","is_active":true}""")
            "/api/v1/auth/admin/users/42/active/" -> {
                written.set(true)
                envelope("""{"id":42,"is_active":false,"changed":true}""")
            }
            else -> errorResponse(404)
        } }
        val vm = own(AdminAccountViewModel(42, 41, AdminService(api), true))
        await(vm.state) { !it.loading && it.user != null }
        vm.field("admin", "sample")
        vm.toggle()
        val state = await(vm.state) { !it.loading && !it.busy && it.success != null && it.error != null }
        assertNull(state.actionError)
        assertTrue(state.adminPassword.isEmpty())
        assertTrue(state.needsReview)
        vm.toggle()
        val write = requests.single { it.requestUrl?.encodedPath == "/api/v1/auth/admin/users/42/active/" }
        assertEquals(false, write.bodyJson().getValue("is_active").jsonPrimitive.boolean)
    }

    @Test fun `lost import unlock response recovers the grant with a read only`() {
        val unlocked = AtomicBoolean(false)
        respond = { request ->
            if (request.method == "POST") {
                unlocked.set(true)
                MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            } else envelope("""{"active":${unlocked.get()},"expires_in":120}""")
        }
        val vm = transfer(database = true)
        vm.unlockImports("sample")
        await(vm.state) { !it.busy && it.importUnlockedUntil > 0 }
        assertNull(vm.state.value.error)
        val calls = requests.filter { it.requestUrl?.encodedPath == "/api/v1/database/import/unlock/" }
        assertEquals(listOf("POST", "GET"), calls.map { it.method })
    }

    @Test fun `state import stages bytes and requires preview before committing`() {
        respond = { request ->
            if (request.body.clone().readUtf8().contains("\r\n\r\ntrue\r\n")) {
                envelope("""{"unknown_authors":[],"conflicts":[]}""")
            } else envelope("""{"imported":3}""")
        }
        val source = files.newFile("questions.json").apply { writeText("""{"sample":"import fixture"}""") }
        val empty = buildJsonObject {}
        val vm = transfer(database = true)
        vm.select(Uri.fromFile(source), "state")
        val staged = requireNotNull(await(vm.state) { !it.busy && it.file != null }.file)
        vm.importFile("state", "merge", "keep_local", false, empty, empty, "")
        assertTrue(requests.isEmpty())
        vm.importFile("state", "merge", "keep_local", true, empty, empty, "")
        await(vm.state) { !it.busy && it.analysis != null }
        assertTrue(staged.isFile)
        vm.importFile("state", "merge", "keep_local", false, empty, empty, "")
        await(vm.state) { !it.busy && it.result != null }
        assertFalse(staged.exists())
        val calls = requests.filter { it.requestUrl?.encodedPath == "/api/v1/database/import/state/" }
        assertEquals(2, calls.size)
        assertTrue(calls.first().getHeader("Content-Type").orEmpty().startsWith("multipart/form-data"))
        assertTrue(calls.all { it.body.clone().readUtf8().contains("import fixture") })
    }

    @Test fun `database export checks permission and keeps a successful artifact for save and share`() {
        val denied = transfer(database = false)
        denied.export("csv", false, false, false, emptyMap(), buildJsonObject {})
        assertTrue(requests.isEmpty())
        respond = { MockResponse().setBody("id,question\n7,sample")
            .setHeader("Content-Disposition", """attachment; filename=questions.csv""") }
        val allowed = transfer(database = true)
        allowed.export("csv", false, false, false, emptyMap(), buildJsonObject {})
        val completed = await(allowed.state) { !it.busy && it.download != null }
        assertEquals("questions.csv", completed.download?.filename)
        assertEquals("id,question\n7,sample", completed.artifact?.readText())
        assertEquals("/api/v1/database/export/csv/", requests.single { it.method == "POST" }.path)
    }

    private fun draftLibrary(initialId: Long? = null): ExamDraftLibraryViewModel {
        val user = UserDto(41, "author", capabilities = listOf("master_exams.drafts_library"))
        val store = SessionDraftStore(context).also { it.bind(41).getOrThrow() }
        return own(ExamDraftLibraryViewModel(user, MasterExamService(api), CategoryService(api), 15, initialId, store))
    }

    private fun draft(id: Long, owner: Long = 41, draft: Boolean = true, text: String = "Question", version: Int = 2) =
        """{"id":$id,"question":"$text","choices":["A","B"],"correct_answer":1,"difficulty":"medium","is_draft":$draft,"draft_owner":$owner,"version":$version}"""

    private fun transfer(database: Boolean) = own(TransferViewModel(TransferService(api), QuestionService(api),
        UserDto(41, "operator", capabilities = if (database) listOf("admin.database") else emptyList()), context))

    private fun RecordedRequest.bodyJson() = Json.parseToJsonElement(body.clone().readUtf8()).jsonObject
}

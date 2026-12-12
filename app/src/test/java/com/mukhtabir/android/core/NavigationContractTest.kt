package com.mukhtabir.android.core

import com.mukhtabir.android.R
import com.mukhtabir.android.data.remote.TestMode
import com.mukhtabir.android.data.remote.UserDto
import org.junit.Assert.*
import org.junit.Test

class NavigationContractTest {
    @Test fun `route matching strips queries and respects segment boundaries`() {
        assertTrue(ShellNavigation.matches("more/questions/13?tab=answers", "more/questions"))
        assertFalse(ShellNavigation.matches("more/questions_extra", "more/questions"))
        assertFalse(ShellNavigation.matches(null, "more/questions"))
    }
    @Test fun `knowledge detail uses the knowledge parent rather than generic more chrome`() {
        assertEquals("more/knowledge_map", ShellNavigation.parent("more/knowledge/7")?.route)
        assertEquals("more/master_exams/manage", ShellNavigation.parent("more/master_exams/manage/7")?.route)
        assertEquals(R.string.edit_question, ShellNavigation.title("more/questions/{questionId}/edit"))
    }
    @Test fun `editor templates preserve drafts and hide shell navigation`() {
        for (route in listOf("more/questions/{questionId}/edit", "more/cases/{caseKey}/stem",
            "more/master_drafts/{draftId}", "more/admin/transfers?verified=true")) {
            assertTrue(route, ShellNavigation.preservesDraft(route))
            assertTrue(route, ShellNavigation.isFocused(route))
        }
        assertFalse(ShellNavigation.isFocused("more/questions"))
        assertTrue(ShellNavigation.isFocused("more/master_exams/open/7"))
    }
    @Test fun `drawer does not infer admin permissions from role labels`() {
        val user = UserDto(41, "reader", role = "admin")
        val routes = NavigationCatalog.visibleFor(user).map { it.route }
        assertFalse("more/admin/users" in routes)
        assertFalse("more/admin/transfers" in routes)
        assertFalse("history" in routes)
        assertTrue("more/questions" in routes)
    }
    @Test fun `drawer permits independently granted learner and operator destinations`() {
        val user = UserDto(41, "reader", role = "member", capabilities = listOf("tests.start", "tests.view_own_history", "admin.users"))
        val routes = NavigationCatalog.visibleFor(user).map { it.route }
        assertTrue("quizzes" in routes)
        assertTrue("history" in routes)
        assertTrue("more/admin/users" in routes)
        assertFalse("more/admin/permissions" in routes)
    }

    @Test fun `catalog destinations have unique identities and consistently resolve their labels`() {
        val routes = NavigationCatalog.moreDestinations
        assertEquals(routes.size, routes.map { it.route }.toSet().size)
        for (destination in routes) {
            assertEquals(destination, ShellNavigation.parent(destination.route + "?example=1"))
            assertEquals(destination.route, destination.labelRes, ShellNavigation.title(destination.route))
        }
    }

    @Test fun `consolidated learner routes use a shared drawer identity and title`() {
        val destinations = NavigationCatalog.visibleFor(UserDto(41, "reader"))
        val notebook = destinations.single { it.route == "more/review_notebook" }
        val analytics = destinations.single { it.route == "more/analytics" }
        listOf("more/mistakes", "more/fragile").forEach { route ->
            assertEquals(notebook, ShellNavigation.parent(route))
            assertEquals(notebook.labelRes, ShellNavigation.title(route))
            assertFalse(destinations.any { it.route == route })
        }
        assertEquals(analytics, ShellNavigation.parent("more/activity"))
        assertEquals(analytics.labelRes, ShellNavigation.title("more/activity"))
        assertFalse(destinations.any { it.route == "more/activity" })
    }

    @Test fun `launch presets and category setup requests can each be consumed only once`() {
        val holder = QuizPresetHolder()
        holder.configure(TestMode.STUDY, categoryId = 24)
        assertEquals(QuizSetupTarget(TestMode.STUDY, 24), holder.consumeSetupTarget())
        assertNull(holder.consumeSetupTarget())
        holder.configure(TestMode.EXAM)
        assertEquals(QuizSetupTarget(TestMode.EXAM, null), holder.setupTarget.value)
        val preset = QuizPreset(TestMode.RECALL, listOf(14, 13), "Practice")
        holder.set(preset)
        assertNull(holder.consumeSetupTarget())
        assertEquals(preset, holder.consume())
        assertNull(holder.consume())
        holder.set(preset)
        holder.configure(TestMode.RECALL)
        assertNull(holder.consume())
        holder.clear()
        assertNull(holder.consumeSetupTarget())
        holder.set(preset)
        holder.clear()
        assertNull(holder.consume())
    }

    @Test fun `continue target replaces a pending quiz launch and is consumed once`() {
        val holder = QuizPresetHolder()
        val target = QuizResumeTarget(41, TestMode.RECALL, "saved-recall")
        holder.set(QuizPreset(TestMode.STUDY, listOf(14), "Practice"))
        holder.resume(target)
        assertNull(holder.consume())
        assertEquals(target, holder.consumeResumeTarget())
        assertNull(holder.consumeResumeTarget())

        holder.resume(target)
        holder.clear()
        assertNull(holder.resumeTarget.value)
    }
}

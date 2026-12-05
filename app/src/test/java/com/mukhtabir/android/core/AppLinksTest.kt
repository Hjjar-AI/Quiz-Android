package com.mukhtabir.android.core

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.mukhtabir.android.MainActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class AppLinksTest {
    private val server = "https://quiz.example/api/v1/"
    private val query = "?server=${Uri.encode(server)}"

    @Test fun `question and exam links keep their server identity and destination`() {
        val question = AppLink("questions", Long.MAX_VALUE, server)
        val exam = AppLink("exams", 12L, server)
        assertEquals(question, AppLink.parse(Intent(Intent.ACTION_VIEW, question.uri())))
        assertEquals(exam, AppLink.parse(Intent(Intent.ACTION_VIEW, exam.uri())))
        assertEquals("more/questions/${Long.MAX_VALUE}", question.route)
        assertEquals("more/master_exams/open/12", exam.route)
    }

    @Test fun `links require one supported destination and a positive canonical id`() {
        val routes = listOf("https://questions/7", "mukhtabir://unknown/7", "mukhtabir://questions/0",
            "mukhtabir://questions/07", "mukhtabir://questions/-7", "mukhtabir://questions/9223372036854775808",
            "mukhtabir://questions/7/detail", "mukhtabir://questions:80/7")
        for (route in routes) {
            assertNull(route, AppLink.parse(Intent(Intent.ACTION_VIEW, Uri.parse(route + query))))
        }
    }

    @Test fun `missing ambiguous or invalid server metadata cannot produce a destination`() {
        val route = "mukhtabir://questions/7"
        val links = listOf(route, route + query + "&server=${Uri.encode(server)}", route + query + "&other=test",
            route + query + "#details", route + "?server=${Uri.encode("ftp://quiz.example/api/v1")}")
        for (link in links) {
            assertNull(link, AppLink.parse(Intent(Intent.ACTION_VIEW, Uri.parse(link))))
        }
        assertNull(AppLink.parse(Intent(Intent.ACTION_SEND, Uri.parse(route + query))))
        assertNull(AppLink.parse(Intent(Intent.ACTION_VIEW)))
    }

    @Test fun `Android resolves the two browsable links to the single-top Main activity`() {
        val context = RuntimeEnvironment.getApplication()
        @Suppress("DEPRECATION")
        fun resolve(uri: Uri) = context.packageManager.queryIntentActivities(
            Intent(Intent.ACTION_VIEW, uri).setPackage(context.packageName).addCategory(Intent.CATEGORY_BROWSABLE),
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        for (host in listOf("questions", "exams")) {
            val activity = resolve(AppLink(host, 7, server).uri()).single().activityInfo
            assertEquals(MainActivity::class.java.name, activity.name)
            assertEquals(android.content.pm.ActivityInfo.LAUNCH_SINGLE_TOP, activity.launchMode)
        }
        assertTrue(resolve(Uri.parse("mukhtabir://unknown/7")).isEmpty())
    }
}

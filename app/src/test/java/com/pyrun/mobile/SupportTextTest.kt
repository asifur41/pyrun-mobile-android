package com.pyrun.mobile

import com.pyrun.mobile.support.BugReport
import com.pyrun.mobile.support.Links
import com.pyrun.mobile.ui.TutorialPages
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SupportTextTest {
    @Test fun `a bug report starts as a template with the device filled in`() {
        val body = BugReport.body(BugReport.Device("1.3.0", "14", 34, "Acme One", "Night", "Split view"))
        for (part in listOf("What happened:", "Steps to make it happen again:", "What I expected instead:",
            "PyRun: 1.3.0", "Android: 14 (API 34)", "Phone: Acme One", "Theme: Night", "Layout: Split view")) {
            assertTrue(part in body, part)
        }
        assertEquals("PyRun bug report (version 1.3.0)", BugReport.subject("1.3.0"))
    }

    @Test fun `links are either blank or secure web addresses`() {
        assertEquals("asifur2580@gmail.com", Links.DEVELOPER_EMAIL)
        val links = listOf(
            Links.DEVELOPER_WEBSITE, Links.COMMUNITY, Links.LATEST_APK, Links.GITHUB_RELEASES, Links.REVIEW, Links.DONATE
        )
        for (link in links) assertTrue(link.isEmpty() || link.startsWith("https://"), link)
    }

    @Test fun `every tutorial page has something to say`() {
        assertTrue(TutorialPages.ALL.size >= 5)
        for (page in TutorialPages.ALL) {
            assertTrue(page.icon.isNotBlank() && page.title.isNotBlank(), page.title)
            assertTrue(page.points.isNotEmpty() && page.points.none { it.isBlank() }, page.title)
        }
    }
}

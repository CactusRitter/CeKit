package com.ce.kit.log

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthTest {
    @Test fun oneLineSaysHowMuchTheAppKeeps() = assertEquals(
        "2026-12-22 databases=31MB files=0.5MB memory=180MB start=640ms mails=805 drafts=2",
        Health.line("2026-12-22", linkedMapOf("databases" to 32_600_000L, "files" to 500_000L), linkedMapOf("mails" to 805, "drafts" to 2), 180, 640),
    )

    @Test fun onlyTheLastDaysStay() {
        val lines = (1..60).map { "d$it" }
        assertEquals(60, Health.added(lines, "new").size)
        assertEquals("d2", Health.added(lines, "new").first())
        assertEquals("new", Health.added(lines, "new").last())
    }
}

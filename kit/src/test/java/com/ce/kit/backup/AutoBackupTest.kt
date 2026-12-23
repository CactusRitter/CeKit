package com.ce.kit.backup

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

/** Which copies stay in the folder; the rest (writing, permissions, a folder that is gone) is tested in Cenotes. */
class AutoBackupTest {
    private fun copy(day: Int, time: String = "0300", app: String = "Cenotes") = "$app-auto-2026-12-%02d-$time.zip".format(day)

    @Test fun theNameCarriesTheMinute() {
        assertEquals("Cenotes-auto-2026-12-03-0905.zip", AutoBackup.fileName("Cenotes", LocalDateTime.of(2026, 12, 3, 9, 5, 59)))
    }

    @Test fun theLastSevenDaysStay() {
        assertEquals(emptySet<String>(), AutoBackup.tooMany("Cenotes", (1..7).map { copy(it) }))
        assertEquals(setOf(copy(1), copy(2)), AutoBackup.tooMany("Cenotes", (1..9).map { copy(it) }.shuffled()))
        // Days without changes have no copy: the seven that stay may go back further than a week.
        assertEquals(setOf(copy(1)), AutoBackup.tooMany("Cenotes", listOf(1, 4, 9, 12, 20, 21, 27, 30).map { copy(it) }))
    }

    @Test fun ofEachDayOnlyTheLastOne() {
        assertEquals(setOf(copy(5, "0100"), copy(5, "1200")), AutoBackup.tooMany("Cenotes", listOf(copy(5, "1200"), copy(5, "2359"), copy(5, "0100"), copy(4))))
        // Many by hand in one day do not push the other days out.
        val today = (10..40).map { copy(8, "12$it") }
        assertEquals(today.dropLast(1).toSet(), AutoBackup.tooMany("Cenotes", (1..7).map { copy(it) }.drop(1) + today))
    }

    @Test fun nothingElseIsTouched() {
        val others = listOf("Cenotes-copia-2026-11-16.zip", "Cenotes-auto-2026-12-01-0300.zip.bak", "Cenotes-auto-2026-12-01-0300 (1).zip", "foto.jpg", "") + (1..9).map { copy(it, app = "Cemail") }
        assertEquals(setOf(copy(1)), AutoBackup.tooMany("Cenotes", others + (1..8).map { copy(it) }))
    }
}

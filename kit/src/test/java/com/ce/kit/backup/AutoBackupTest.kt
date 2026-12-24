package com.ce.kit.backup

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

/** Which copies stay in the folder; the rest (writing, permissions, a folder that is gone) is tested in Cenotes. */
class AutoBackupTest {
    private fun copy(day: Int, time: String = "0300", app: String = "Cenotes") = "$app-auto-2026-12-%02d-$time.zip".format(day)

    private fun many(names: List<String>, months: Int = 0) = AutoBackup.tooMany("Cenotes", names, "S26", months)

    @Test fun theNameCarriesTheMinute() {
        assertEquals("Cenotes-auto-2026-12-03-0905-S26-1a2b.zip", AutoBackup.fileName("Cenotes", LocalDateTime.of(2026, 12, 3, 9, 5, 59), "S26-1a2b"))
    }

    @Test fun theLastSevenDaysStay() {
        assertEquals(emptySet<String>(), many((1..7).map { copy(it) }))
        assertEquals(setOf(copy(1), copy(2)), many((1..9).map { copy(it) }.shuffled()))
        // Days without changes have no copy: the seven that stay may go back further than a week.
        assertEquals(setOf(copy(1)), many(listOf(1, 4, 9, 12, 20, 21, 27, 30).map { copy(it) }))
    }

    @Test fun ofEachDayOnlyTheLastOne() {
        assertEquals(setOf(copy(5, "0100"), copy(5, "1200")), many(listOf(copy(5, "1200"), copy(5, "2359"), copy(5, "0100"), copy(4))))
        // Many by hand in one day do not push the other days out.
        val today = (10..40).map { copy(8, "12$it") }
        assertEquals(today.dropLast(1).toSet(), many((1..7).map { copy(it) }.drop(1) + today))
    }

    @Test fun nothingElseIsTouched() {
        val others = listOf("Cenotes-copia-2026-11-16.zip", "Cenotes-auto-2026-12-01-0300.zip.bak", "Cenotes-auto-2026-12-01-0300 (1).zip", "foto.jpg", "") + (1..9).map { copy(it, app = "Cemail") }
        assertEquals(setOf(copy(1)), many(others + (1..8).map { copy(it) }))
    }

    @Test fun eachDeviceOnlyDeletesItsOwn() {
        fun of(device: String, day: Int) = "Cenotes-auto-2026-12-%02d-0300-$device.zip".format(day)
        assertEquals(setOf(of("S26", 1)), many((1..8).map { of("S26", it) } + (1..9).map { of("Tab", it) }))
    }

    @Test fun oneOfEachMonthStays() {
        val names = (1..12).flatMap { m -> listOf(3, 20).map { "Cenotes-auto-2026-%02d-%02d-0300-S26.zip".format(m, it) } }
        val gone = many(names, months = 12)
        // The last seven days with a copy, and the last one of every month before them.
        assertEquals((1..9).map { "Cenotes-auto-2026-%02d-03-0300-S26.zip".format(it) }.toSet(), gone)
    }
}

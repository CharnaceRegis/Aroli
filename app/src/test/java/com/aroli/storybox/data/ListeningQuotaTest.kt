package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class ListeningQuotaTest {

    @Test
    fun `le temps d'un autre jour ne compte pas`() {
        assertEquals(5_000L, listenedToday("2026-12-10", 5_000L, "2026-12-10"))
        assertEquals(0L, listenedToday("2026-12-09", 5_000L, "2026-12-10"))
        assertEquals(0L, listenedToday(null, 5_000L, "2026-12-10"))
    }

    @Test
    fun `la plage horaire peut passer minuit`() {
        assertTrue(isInWindow(LocalTime.of(23, 0), "21:00", "07:00"))
        assertTrue(isInWindow(LocalTime.of(6, 0), "21:00", "07:00"))
        assertFalse(isInWindow(LocalTime.of(12, 0), "21:00", "07:00"))
        assertFalse(isInWindow(LocalTime.of(23, 0), "21:00", "7h"))
    }

    @Test
    fun `le debut et la fin d'une histoire repartent de zero`() {
        assertEquals(0L, positionToKeep(9_000L, 600_000L))
        assertEquals(60_000L, positionToKeep(60_000L, 600_000L))
        assertEquals(0L, positionToKeep(590_000L, 600_000L))
        assertEquals(60_000L, positionToKeep(60_000L, -1L))
    }

    @Test
    fun `le temps restant est le plus court du quota et de la plage`() {
        val evening = LocalTime.of(20, 50)
        assertEquals(null, remainingMinutes(0, 0L, evening, false, "21:00"))
        assertEquals(30L, remainingMinutes(30, 0L, evening, false, "21:00"))
        assertEquals(10L, remainingMinutes(30, 0L, evening, true, "21:00"))
        assertEquals(5L, remainingMinutes(30, 25 * 60_000L, evening, true, "21:00"))
        assertEquals(1L, remainingMinutes(1, 30_000L, evening, false, "21:00"))
        assertEquals(480L, remainingMinutes(0, 0L, LocalTime.of(23, 0), true, "07:00"))
    }

    @Test
    fun `les annonces suivent les paliers`() {
        assertEquals(null, warningStep(31))
        assertEquals(30, warningStep(30))
        assertEquals(15, warningStep(15))
        assertEquals(5, warningStep(2))
        assertEquals(1, warningStep(1))
    }

    @Test
    fun `bloque a la limite, jamais quand elle vaut zero`() {
        assertFalse(isQuotaReached(30, 30 * 60_000L - 1))
        assertTrue(isQuotaReached(30, 30 * 60_000L))
        assertFalse(isQuotaReached(0, Long.MAX_VALUE))
    }
}

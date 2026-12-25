package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningQuotaTest {
    @Test
    fun bookTimeCountsReadChaptersWholeAndOthersUpToTheirPosition() {
        val book = mapOf("a" to 600L, "b" to 300L, "c" to 100L)
        assertEquals(0L, listenedSeconds(book, emptyMap(), emptySet()))
        assertEquals(618L, listenedSeconds(book, mapOf("b" to 18_900L), setOf("a")))
        // Tout lu, même réécouté en partie : le total, ni plus ni moins.
        assertEquals(1000L, listenedSeconds(book, mapOf("a" to 60_000L), setOf("a", "b", "c", "autre")))
        assertEquals(100L, listenedSeconds(book, mapOf("c" to 999_000L), emptySet()))
    }


    @Test
    fun `le bonus du jour s'ajoute a la limite, celui d'un autre jour non`() {
        assertEquals(75, limitToday(60, "2026-12-25", 15, "2026-12-25"))
        assertEquals(60, limitToday(60, "2026-12-24", 15, "2026-12-25"))
        assertEquals(60, limitToday(60, null, 0, "2026-12-25"))
        // Sans limite, un bonus ne crée pas de limite.
        assertEquals(0, limitToday(0, "2026-12-25", 15, "2026-12-25"))
    }

    @Test
    fun `le temps d'un autre jour ne compte pas`() {
        assertEquals(5_000L, listenedToday("2026-12-10", 5_000L, "2026-12-10"))
        assertEquals(0L, listenedToday("2026-12-09", 5_000L, "2026-12-10"))
        assertEquals(0L, listenedToday(null, 5_000L, "2026-12-10"))
    }

    @Test
    fun `une piste commencee garde son temps, seule la toute fin repart de zero`() {
        assertEquals(1_000L, positionToKeep(1_000L, 600_000L))
        assertEquals(60_000L, positionToKeep(60_000L, 600_000L))
        assertEquals(0L, positionToKeep(590_000L, 600_000L))
        assertEquals(60_000L, positionToKeep(60_000L, -1L))
        // La toute fin vaut « lu » : le temps n'est pas perdu.
        assertEquals(true, nearEnd(590_000L, 600_000L))
        assertEquals(false, nearEnd(60_000L, 600_000L))
    }

    @Test
    fun `le temps restant est le plus court du quota et de la plage`() {
        assertEquals(null, remainingMinutes(0, 0L, null))
        assertEquals(30L, remainingMinutes(30, 0L, null))
        assertEquals(10L, remainingMinutes(30, 0L, 10 * 60_000L))
        assertEquals(5L, remainingMinutes(30, 25 * 60_000L, 10 * 60_000L))
        assertEquals(1L, remainingMinutes(1, 30_000L, null))
        assertEquals(480L, remainingMinutes(0, 0L, 480 * 60_000L))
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

package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ListeningHoursTest {

    private val morning = Slot(7 * 60, 8 * 60)
    private val evening = Slot(17 * 60, 20 * 60)
    private val week = ListeningHours(true, List(7) { emptyList<Slot>() }).withDay(0, listOf(morning, evening))

    /** Le 7 décembre 2026 est un lundi. */
    private fun monday(hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, 7, hour, minute)

    @Test
    fun `autorise dans les deux plages du jour, debut inclus et fin exclue`() {
        assertFalse(week.isBlocked(monday(7)))
        assertTrue(week.isBlocked(monday(8)))
        assertTrue(week.isBlocked(monday(12)))
        assertFalse(week.isBlocked(monday(19, 59)))
        assertTrue(week.isBlocked(monday(20)))
        assertTrue(week.isBlocked(monday(7).plusDays(1)))
        assertFalse(week.copy(enabled = false).isBlocked(monday(12)))
    }

    @Test
    fun `le temps restant va jusqu'a la fin de la plage en cours`() {
        assertEquals(10 * 60_000L, week.msUntilEnd(monday(19, 50)))
        assertNull(week.msUntilEnd(monday(12)))
        assertNull(week.copy(enabled = false).msUntilEnd(monday(19)))
    }

    @Test
    fun `minuit ne coupe pas une plage qui continue le lendemain`() {
        val allDay = ListeningHours(true, List(7) { listOf(Slot(0, 1440)) })
        assertEquals(1445 * 60_000L, allDay.msUntilEnd(monday(23, 55)))
    }

    @Test
    fun `copier sur tous les jours`() {
        val copied = week.copiedToAllDays(listOf(evening))
        assertEquals(List(7) { listOf(evening) }, copied.days)
    }

    @Test
    fun `refuse une fin avant le debut et des plages qui se touchent`() {
        assertTrue(isValidDay(listOf(morning, evening)))
        assertFalse(isValidDay(listOf(Slot(600, 600))))
        assertFalse(isValidDay(listOf(morning, Slot(8 * 60, 9 * 60))))
        assertFalse(isValidDay(listOf(evening, morning)))
        assertFalse(isValidDay(listOf(Slot(0, 1), Slot(2, 3), Slot(4, 5))))
    }

    @Test
    fun `le reglage se relit tel qu'il a ete ecrit`() {
        assertEquals(week, decodeListeningHours(week.encode()))
        assertEquals(week.copy(enabled = false), decodeListeningHours(week.copy(enabled = false).encode()))
    }

    @Test
    fun `un reglage illisible retombe sur l'ancien mode nuit`() {
        for (raw in listOf("", "abc", "1|", "1|1-2", "1|x-y;;;;;;", "1|1-2-3;;;;;;", "1|9-8;;;;;;")) {
            assertNull(raw, decodeListeningHours(raw))
        }
        assertEquals(listOf(Slot(420, 1260)), resolveListeningHours("abc", true, "21:00", "07:00").days[0])
    }

    @Test
    fun `la reprise du mode nuit autorise le complement`() {
        assertEquals(listOf(Slot(420, 1260)), fromNightMode(true, "21:00", "07:00").days[6])
        assertEquals(listOf(Slot(0, 720), Slot(840, 1440)), fromNightMode(true, "12:00", "14:00").days[0])
        assertEquals(listOf(Slot(420, 1440)), fromNightMode(true, "00:00", "07:00").days[0])
        assertEquals(emptyList<Slot>(), fromNightMode(true, "09:00", "09:00").days[0])
        assertFalse(fromNightMode(false, "21:00", "07:00").enabled)
        assertFalse(fromNightMode(true, "7h", "07:00").enabled)
    }

    @Test
    fun `des plages desactivees ne font pas revenir le mode nuit`() {
        val off = week.copy(enabled = false)
        assertEquals(off, resolveListeningHours(off.encode(), true, "21:00", "07:00"))
    }
}

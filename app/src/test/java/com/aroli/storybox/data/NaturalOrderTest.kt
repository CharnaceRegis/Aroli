package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NaturalOrderTest {
    @Test
    fun `les chapitres suivent l'ordre des nombres`() {
        val names = listOf("10 - Fin", "2 - Rose", "01 - Désert", "Chapitre 11", "chapitre 3")
        assertEquals(
            listOf("01 - Désert", "2 - Rose", "10 - Fin", "chapitre 3", "Chapitre 11"),
            names.sortedWith(naturalOrder),
        )
    }
}

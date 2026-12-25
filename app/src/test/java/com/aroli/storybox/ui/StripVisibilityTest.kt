package com.aroli.storybox.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StripVisibilityTest {
    @Test
    fun `l'element en cours hors des cartes visibles est hors ecran`() {
        assertTrue(isCurrentOffScreen(3, listOf(40, 41, 42)))
    }

    @Test
    fun `l'element en cours visible n'est pas hors ecran`() {
        assertFalse(isCurrentOffScreen(41, listOf(40, 41, 42)))
    }

    @Test
    fun `rien en cours ou bande pas encore mesuree, pas hors ecran`() {
        assertFalse(isCurrentOffScreen(-1, listOf(40, 41, 42)))
        assertFalse(isCurrentOffScreen(3, emptyList()))
    }
}

package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresentationTest {
    @Test
    fun `s'affiche quand elle est attendue, l'ouverture finie et la boîte ouverte`() {
        assertTrue(presentationVisible(pending = true, opening = false, blocked = false))
    }

    @Test
    fun `pas de présentation si elle n'est pas attendue`() {
        assertFalse(presentationVisible(pending = false, opening = false, blocked = false))
    }

    @Test
    fun `pas de présentation pendant l'ouverture`() {
        assertFalse(presentationVisible(pending = true, opening = true, blocked = false))
    }

    @Test
    fun `pas de présentation quand la boîte est fermée ou que l'état est inconnu`() {
        assertFalse(presentationVisible(pending = true, opening = false, blocked = true))
        assertFalse(presentationVisible(pending = true, opening = false, blocked = null))
    }

    @Test
    fun `la ligne bibliothèque suit le bouton de l'accueil`() {
        assertTrue(PresentationItem.LIBRARY in presentationItems(hasLibrary = true))
        assertFalse(PresentationItem.LIBRARY in presentationItems(hasLibrary = false))
    }

    @Test
    fun `les autres lignes restent dans l'ordre de l'écran`() {
        assertEquals(
            listOf(PresentationItem.FILTERS, PresentationItem.SEED, PresentationItem.INFO, PresentationItem.SETTINGS),
            presentationItems(hasLibrary = false),
        )
    }
}

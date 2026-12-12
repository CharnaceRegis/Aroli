package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmptyHomeTest {
    @Test
    fun `sans dossier, invite à le choisir`() {
        assertEquals(EmptyHome.CHOOSE_FOLDER, emptyHome(folderChosen = false, hasStories = false, hasError = false))
    }

    @Test
    fun `dossier choisi mais vide, invite à le remplir`() {
        assertEquals(EmptyHome.FILL_FOLDER, emptyHome(folderChosen = true, hasStories = false, hasError = false))
    }

    @Test
    fun `rien à dire quand il y a des histoires`() {
        assertNull(emptyHome(folderChosen = true, hasStories = true, hasError = false))
        assertNull(emptyHome(folderChosen = false, hasStories = true, hasError = false))
    }

    @Test
    fun `rien à dire quand une erreur de chargement s'affiche`() {
        assertNull(emptyHome(folderChosen = false, hasStories = false, hasError = true))
        assertNull(emptyHome(folderChosen = true, hasStories = false, hasError = true))
    }
}

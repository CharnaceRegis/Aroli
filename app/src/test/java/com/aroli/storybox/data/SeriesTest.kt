package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesTest {

    @Test
    fun `le début du titre avant les deux-points nomme la série`() {
        assertEquals("Passion foot", seriesName("Passion foot : Pelé, le roi du football"))
        assertEquals("Les Odyssées du château de Versailles", seriesName("Les Odyssées du château de Versailles 2/5 : Louis XIV"))
        // Espace insécable avant les deux-points, courante dans les titres français.
        assertEquals("Passion foot", seriesName("Passion foot : Kylian Mbappé"))
    }

    @Test
    fun `un titre sans série, une bande-annonce ou un numéro d'épisode n'en font pas`() {
        assertNull(seriesName("L'Île au trésor"))
        assertNull(seriesName("Bande-annonce : la saison 2"))
        assertNull(seriesName("Episode 20 : la fin"))
        assertNull(seriesName("Épisode 3 : la suite"))
        assertNull(seriesName("Rendez-vous à 10:30"))
    }

    @Test
    fun `la recherche ignore accents, majuscules et apostrophes, et veut tous les mots`() {
        assertTrue(matchesQuery("Passion foot : Pelé, le roi", "pele"))
        assertTrue(matchesQuery("L’histoire des États-Unis", "l'histoire etats"))
        assertTrue(matchesQuery("Au cœur de la forêt", "COEUR foret"))
        assertFalse(matchesQuery("Passion foot : Pelé", "pele mbappe"))
    }
}

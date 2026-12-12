package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastBorrowTest {
    private val odyssees = PODCAST_SOURCES.first { it.id == "odyssees" }
    private val frissons = PODCAST_SOURCES.first { it.id == "frissons" }

    @Test
    fun `rien d'enregistré et podcasts activés, les connues non masquées sont empruntées`() {
        val borrowed = borrowedSources(stored = null, enabled = true, hidden = setOf("frissons"), known = PODCAST_SOURCES)

        assertEquals(PODCAST_SOURCES.filter { it.id != "frissons" }, borrowed)
    }

    @Test
    fun `rien d'enregistré et podcasts désactivés, aucune émission empruntée`() {
        assertTrue(borrowedSources(stored = null, enabled = false, hidden = emptySet(), known = PODCAST_SOURCES).isEmpty())
    }

    @Test
    fun `un réglage enregistré l'emporte sur la migration, même vide`() {
        val one = borrowedSources(setOf(odyssees.url), enabled = true, hidden = emptySet(), known = PODCAST_SOURCES)
        val none = borrowedSources(emptySet(), enabled = true, hidden = emptySet(), known = PODCAST_SOURCES)

        assertEquals(listOf(odyssees), one)
        assertTrue(none.isEmpty())
    }

    @Test
    fun `l'ordre suit les connues puis les adresses inconnues`() {
        val stored = setOf("https://example.com/z.xml", frissons.url, "https://example.com/a.xml", odyssees.url)

        val urls = borrowedSources(stored, enabled = true, hidden = emptySet(), known = PODCAST_SOURCES).map { it.url }

        assertEquals(
            listOf(odyssees.url, frissons.url, "https://example.com/a.xml", "https://example.com/z.xml"),
            urls,
        )
    }

    @Test
    fun `byName trie sans tenir compte de la casse, sur le nom donné`() {
        val sources = listOf("https://example.com/b.xml B", "https://example.com/a.xml a", "https://example.com/c.xml C")
            .flatMap { parsePodcastList(it) }

        assertEquals(listOf("a", "B", "C"), sources.byName().map { it.name })
        // Le nom du flux, lu ailleurs, remplace celui de la liste.
        val titles = mapOf("a.xml" to "Z", "b.xml" to "Y", "c.xml" to "X")
        assertEquals(listOf("C", "B", "a"), sources.byName { titles.getValue(it.url.substringAfterLast('/')) }.map { it.name })
    }

    @Test
    fun `une émission ajoutée par podcasts_txt migre avec son identifiant`() {
        val added = parsePodcastList("https://example.com/a.xml Mon émission").single()

        val borrowed = borrowedSources(null, enabled = true, hidden = emptySet(), known = listOf(added))

        assertEquals(listOf(added.id), borrowed.map { it.id })
    }

    @Test
    fun `emprunter est limité à trente`() {
        val full = (1..MAX_BORROWED).map { "https://example.com/$it.xml" }.toSet()

        assertSame(full, borrow(full, "https://example.com/extra.xml"))
        assertEquals(MAX_BORROWED, borrow(full - "https://example.com/1.xml", "https://example.com/extra.xml").size)
        assertSame(full, borrow(full, "https://example.com/1.xml"))
    }

    @Test
    fun `retirer une absente ne change rien`() {
        val borrowed = setOf(odyssees.url)

        assertEquals(borrowed, unborrow(borrowed, frissons.url))
        assertTrue(unborrow(borrowed, odyssees.url).isEmpty())
    }

    @Test
    fun `l'onglet trie par nom, ajoute les empruntées absentes et sans doublon`() {
        val zebre = PodcastSource("zebre", "https://example.org/z", "zèbre")
        val alpha = PodcastSource("alpha", "https://example.org/a", "Alpha")
        val inconnue = PodcastSource("inconnue", "https://example.org/i", "Beta")

        val list = catalogue(known = listOf(zebre, alpha), borrowed = listOf(alpha, inconnue))

        assertEquals(listOf(alpha, inconnue, zebre), list)
    }

    @Test
    fun `les trois émissions de départ sont celles de Radio France`() {
        assertEquals(listOf("odyssees", "frissons", "professeur-caillou"), STARTER_PODCASTS.map { it.id })
    }

    private val fallback = STARTER_PODCASTS

    @Test
    fun `fichier Koofr lu, ses émissions remplacent le repli`() {
        val response = CatalogueResponse.Found("https://example.org/a Alpha\nhttps://example.org/b")

        val known = knownPodcasts(response, fallback)

        assertEquals(listOf("Alpha", "example.org"), known.sources.map { it.name })
        assertNull(known.message)
    }

    @Test
    fun `fichier Koofr absent ou pas de compte, repli local ou intégré sans message`() {
        for (response in listOf(CatalogueResponse.Missing, null)) {
            val known = knownPodcasts(response, fallback)

            assertSame(fallback, known.sources)
            assertNull(known.message)
        }
    }

    @Test
    fun `Koofr en erreur, aucune émission du catalogue et un message`() {
        val known = knownPodcasts(CatalogueResponse.Failed("Pas de Wi-Fi"), fallback)

        assertTrue(known.sources.isEmpty())
        assertEquals("Pas de Wi-Fi", known.message)
    }

    @Test
    fun `fichier Koofr sans adresse valide, aucune émission et un message`() {
        val known = knownPodcasts(CatalogueResponse.Found("http://example.org/a\n# rien\n"), fallback)

        assertTrue(known.sources.isEmpty())
        assertNotNull(known.message)
    }

    @Test
    fun `le catalogue Koofr est limité à cent émissions`() {
        val text = (1..150).joinToString("\n") { "https://example.org/$it" }

        assertEquals(MAX_CATALOGUE, knownPodcasts(CatalogueResponse.Found(text), fallback).sources.size)
    }
}

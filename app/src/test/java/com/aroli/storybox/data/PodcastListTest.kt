package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastListTest {
    @Test
    fun `garde les adresses https et ignore le reste`() {
        val text = "\uFEFF# mes podcasts\n\n  https://example.com/a.xml  \nhttp://example.com/b.xml\n" +
            "file:///sdcard/c.xml\nn'importe quoi\nhttps://example.com/a.xml\r\n"

        val sources = parsePodcastList(text)

        assertEquals(listOf("https://example.com/a.xml"), sources.map { it.url })
        assertEquals("example.com", sources[0].name)
        assertTrue(sources[0].isAdded)
        assertTrue(sources[0].id.matches(Regex("perso-[0-9a-f]{64}")))
    }

    @Test
    fun `une adresse connue garde son identifiant`() {
        val text = PODCAST_SOURCES.reversed().joinToString("\n") { it.url }

        assertEquals(PODCAST_SOURCES.reversed(), parsePodcastList(text))
    }

    @Test
    fun `retient trente adresses au plus`() {
        val text = (1..35).joinToString("\n") { "https://example.com/$it.xml" }

        assertEquals(30, parsePodcastList(text).size)
    }

    @Test
    fun `le plafond est un paramètre`() {
        val text = (1..150).joinToString("\n") { "https://example.com/$it.xml" }

        assertEquals(100, parsePodcastList(text, limit = 100).size)
        assertEquals(3, parsePodcastList(text, limit = 3).size)
    }

    @Test
    fun `un nom facultatif suit l'adresse`() {
        val text = "https://example.com/a.xml Les contes du soir\nhttps://example.com/b.xml\t  Le Tigre \nhttps://example.com/c.xml"

        val sources = parsePodcastList(text)

        assertEquals(listOf("Les contes du soir", "Le Tigre", "example.com"), sources.map { it.name })
    }

    @Test
    fun `l'adresse intégrée garde son identifiant et son nom malgré un autre nom`() {
        val odyssees = PODCAST_SOURCES.first { it.id == "odyssees" }

        val sources = parsePodcastList("${odyssees.url} Autre nom")

        assertEquals(listOf(odyssees), sources)
    }

    @Test
    fun `l'exemple se relit comme les émissions fournies`() {
        assertEquals(STARTER_PODCASTS, parsePodcastList(podcastsSample()))
    }
}

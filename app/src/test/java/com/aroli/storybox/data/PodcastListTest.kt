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
}

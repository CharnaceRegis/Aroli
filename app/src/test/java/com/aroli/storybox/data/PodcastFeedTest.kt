package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PodcastFeedTest {

    private fun feed(items: String, head: String = "") =
        """<?xml version="1.0" encoding="UTF-8"?>$head
        <rss xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd" version="2.0"><channel>
        <title> Oli </title>
        <image><url>https://example.org/oli.jpg</url><title>autre</title></image>
        $items
        </channel></rss>"""

    private fun item(
        id: Int,
        audio: String = "https://example.org/$id.m4a",
        image: String = "https://example.org/$id.jpg",
    ) = """<item><title>Épisode $id</title><guid>g$id</guid>
        <enclosure url="$audio" type="audio/x-m4a"/><itunes:image href="$image"/>
        <pubDate>${"%02d".format(id)} Nov 2026 17:04:00 +0100</pubDate></item>"""

    @Test
    fun `lit le podcast et un épisode`() {
        val parsed = parsePodcastFeed(feed(item(3)))!!

        assertEquals("Oli", parsed.title)
        assertEquals("https://example.org/oli.jpg", parsed.imageUrl)
        val episode = parsed.episodes.single()
        assertEquals("g3", episode.guid)
        assertEquals("Épisode 3", episode.title)
        assertEquals("https://example.org/3.m4a", episode.audioUrl)
        assertEquals("https://example.org/3.jpg", episode.imageUrl)
    }

    @Test
    fun `garde les 20 plus récents, du plus récent au plus ancien`() {
        // Ordre mélangé : le tri ne doit pas dépendre de celui du flux.
        val items = (1..25).shuffled(kotlin.random.Random(1)).joinToString("") { item(it) }

        val guids = parsePodcastFeed(feed(items))!!.episodes.map { it.guid }

        assertEquals((25 downTo 6).map { "g$it" }, guids)
    }

    @Test
    fun `ignore un épisode sans audio ou avec une adresse non HTTPS`() {
        val items = listOf(
            "http://example.org/a.m4a",
            "file:///data/data/com.aroli.storybox/a.m4a",
            "content://media/1",
            "data:audio/mp4;base64,AAAA",
            "",
        ).mapIndexed { i, url -> item(i + 1, audio = url) }.joinToString("") +
            "<item><title>sans audio</title><guid>g9</guid></item>" +
            item(10)

        assertEquals(listOf("g10"), parsePodcastFeed(feed(items))!!.episodes.map { it.guid })
    }

    @Test
    fun `écarte une pochette non HTTPS sans écarter l'épisode`() {
        val parsed = parsePodcastFeed(feed(item(1, image = "file:///sdcard/x.jpg")))!!

        assertNull(parsed.episodes.single().imageUrl)
    }

    @Test
    fun `refuse un DOCTYPE`() {
        val head = """<!DOCTYPE rss [<!ENTITY x "y">]>"""

        assertNull(parsePodcastFeed(feed(item(1), head)))
    }

    @Test
    fun `refuse un XML invalide`() {
        assertNull(parsePodcastFeed("<rss><channel><item>"))
        assertNull(parsePodcastFeed(""))
        assertNull(parsePodcastFeed("<html></html>"))
    }

    @Test
    fun `refuse un XML très imbriqué sans planter`() {
        val deep = "<a>".repeat(200_000) + "</a>".repeat(200_000)

        assertNull(parsePodcastFeed(feed("<item><guid>$deep</guid>" +
            "<enclosure url=\"https://example.org/a.m4a\"/></item>")))
    }

    @Test
    fun `lit la durée sous ses trois formes et ignore le reste`() {
        fun duration(value: String) = parsePodcastFeed(
            "<rss><channel><item><enclosure url=\"https://example.org/1.m4a\"/>" +
                "<itunes:duration>$value</itunes:duration></item></channel></rss>",
        )!!.episodes.single().durationSeconds

        assertEquals(3725L, duration("01:02:05"))
        assertEquals(485L, duration("08:05"))
        assertEquals(485L, duration("485"))
        assertEquals(null, duration("huit minutes"))
    }
}

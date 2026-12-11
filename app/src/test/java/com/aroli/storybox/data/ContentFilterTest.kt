package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ContentFilterTest {
    private fun item(id: String) = StoryItem(id = id, title = id, audioUri = "", isFolder = true)

    private val stories = listOf(item("livre"), item("podcast:oli"), item("conte"))

    private fun places(filter: ContentFilter?, list: List<StoryItem> = stories) =
        visibleStories(list, filter).map { it.index }

    @Test
    fun `sans filtre tout s'affiche`() = assertEquals(listOf(0, 1, 2), places(null))

    @Test
    fun `chaque filtre garde la place dans la liste complète`() {
        assertEquals(listOf(0, 2), places(ContentFilter.BOOKS))
        assertEquals(listOf(1), places(ContentFilter.PODCASTS))
    }

    @Test
    fun `un filtre retenu ne vide pas l'écran quand il n'y a qu'une sorte`() =
        assertEquals(listOf(0), places(ContentFilter.PODCASTS, listOf(item("livre"))))
}

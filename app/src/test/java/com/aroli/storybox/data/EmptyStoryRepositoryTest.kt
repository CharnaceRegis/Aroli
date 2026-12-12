package com.aroli.storybox.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class EmptyStoryRepositoryTest {
    @Test
    fun `ne liste aucune histoire`() {
        assertTrue(runBlocking { EmptyStoryRepository().list() }.isEmpty())
    }

    @Test(expected = IllegalStateException::class)
    fun `refuse de résoudre un média`() {
        val item = StoryItem(id = "x", title = "x", audioUri = "x")
        runBlocking { EmptyStoryRepository().resolvePlayableUri(item) }
    }
}

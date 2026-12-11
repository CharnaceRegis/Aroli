package com.aroli.storybox.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SeedFramesTest {
    @Test
    fun `sur batterie, une seule image du niveau`() {
        assertEquals(listOf(1), seedFrames(20, plugged = false, full = false))
        assertEquals(listOf(4), seedFrames(80, plugged = false, full = false))
    }

    @Test
    fun `sur secteur, la graine pousse depuis son niveau`() {
        assertEquals(listOf(1, 2, 3, 4), seedFrames(20, plugged = true, full = false))
        assertEquals(listOf(3, 4), seedFrames(90, plugged = true, full = false))
    }

    @Test
    fun `pleine et branchée, l'arbre reste fixe`() {
        assertEquals(listOf(4), seedFrames(100, plugged = true, full = true))
    }
}

package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TitlesTest {
    @Test
    fun replacesUnderscores() {
        assertEquals("Jules Raymond Lame Fleury", cleanTitle("Jules_Raymond_Lame__Fleury"))
    }

    @Test
    fun dropsBookNameRepeatedOnEveryChapter() {
        assertEquals(
            listOf("Chap01", "Chap04 et 05"),
            chapterTitles(listOf("Le_chien_Chap01", "Le_chien_Chap04_et_05")),
        )
        assertEquals(
            listOf("01 Les Dieux", "02 Le Palais"),
            chapterTitles(listOf("enfants_L5_01_Les_Dieux", "enfants_L5_02_Le_Palais")),
        )
    }

    @Test
    fun keepsSingleOrUnrelatedNames() {
        assertEquals(listOf("Le chien"), chapterTitles(listOf("Le_chien")))
        assertEquals(listOf("Prologue", "Part 2"), chapterTitles(listOf("Prologue", "Part_2")))
    }
}

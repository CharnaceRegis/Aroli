package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Aventure inventée : deux choix, quatre parcours. */
class AdventureTest {

    private fun choices(
        start: String = "c1",
        links: String = """"c1":"c2","c3a":"c4","c3b":"c4"""",
        first: String = """{"apres":"c2","invite":"Par où ?","options":[
            {"libelle":"Monter","destination":"c3a"},{"libelle":"Descendre","destination":"c3b"}]}""",
        endings: String = """"c5a":"Haut","c5b":"Bas"""",
    ) = """{"titre":"Le phare","start":"$start","liens":{$links},"choix":[$first,
        {"apres":"c4","invite":"Ensuite ?","options":[
            {"libelle":"Oui","destination":"c5a"},{"libelle":"Non","destination":"c5b"}]}],
        "fins":{$endings}}"""

    private val adventure = parseAdventure(choices())!!

    @Test
    fun everyPathReachesAnEnding() {
        val endings = mutableListOf<String>()
        fun walk(progress: AdventureProgress) {
            when (val step = adventure.next(progress.chapter)) {
                is NextStep.Chapter -> walk(progress.goTo(step.id))
                is NextStep.Ask -> step.choice.options.forEach { walk(progress.goTo(it.destination)) }
                is NextStep.End -> endings += step.title
            }
        }
        walk(adventure.restore(null))
        assertEquals(listOf("Haut", "Bas", "Haut", "Bas"), endings)
    }

    @Test
    fun titleIsOptional() {
        assertEquals("Le phare", adventure.title)
        assertNull(parseAdventure("""{"start":"c1","fins":{"c1":"Fin"}}""")!!.title)
    }

    @Test
    fun resumeRestoresChapterAndPath() {
        val saved = AdventureProgress(listOf("c1", "c2", "c3b", "c4"), done = true)
        assertEquals(saved, adventure.restore(saved.encode()))
        assertEquals(saved.copy(done = false), adventure.restore("c1 c2 c3b c4"))
    }

    @Test
    fun invalidSavedPathRestartsFromTheBeginning() {
        val start = AdventureProgress(listOf("c1"))
        listOf(null, "", "!", "c2", "c1 c4", "c1 c2 gone", "c1 c2 c5a", "n'importe quoi").forEach {
            assertEquals(it, start, adventure.restore(it))
        }
    }

    @Test
    fun loopKeepsThePathShort() {
        assertEquals(listOf("c1", "c2"), AdventureProgress(listOf("c1", "c2", "c3a"), done = true).goTo("c2").path)
    }

    @Test
    fun choiceLoopIsAllowed() {
        val back = """{"apres":"c2","invite":"?","options":[{"libelle":"Encore","destination":"c1"},
            {"libelle":"Monter","destination":"c3a"},{"libelle":"Descendre","destination":"c3b"}]}"""
        assertNotNull(parseAdventure(choices(first = back)))
    }

    @Test
    fun brokenFilesGiveNothing() {
        val broken = listOf(
            "",
            "{",
            "[]",
            "[".repeat(60_000),
            choices(start = "nowhere"),
            choices(links = """"c1":"c2","c3a":"c4","c3b":"nowhere""""),
            choices(links = """"c1":"c2","c3a":"c4""""),  // destination sans suite
            choices(links = """"c1":"c2","c3a":"c3b","c3b":"c3a""""),  // liens en rond
            choices(links = """"c1":"c2","c2":"c4","c3a":"c4","c3b":"c4""""),  // lien et choix après c2
            choices(links = """"c1":2,"c3a":"c4","c3b":"c4""""),
            choices(links = """"c1":"c2","c3a":"c4","c3b":"c4","../x":"c4""""),
            choices(first = """{"apres":"c2","invite":"?","options":[]}"""),
            choices(first = """{"apres":"c2","options":[{"libelle":"A","destination":"c3a"}]}"""),
        )
        broken.forEach { assertNull(it.take(80), parseAdventure(it)) }
        assertNull(parseAdventure("""{"titre":12,"start":"c1","fins":{"c1":"Fin"}}"""))
    }

    @Test
    fun longChainDoesNotOverflow() {
        val links = (0 until 3_000).joinToString(",") { "\"n$it\":\"n${it + 1}\"" }
        val long = """{"start":"n0","liens":{$links},"fins":{"n3000":"Fin"}}"""
        assertNotNull(parseAdventure(long))
    }
}

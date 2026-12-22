package com.aroli.storybox.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

internal const val ADVENTURE_CHOICES = "choices.json"
internal const val ADVENTURE_CHAPTERS = "chapters"
internal const val MAX_ADVENTURE_BYTES = 64 * 1024

private const val MAX_TEXT = 200
private const val MAX_OPTIONS = 4

// Un identifiant ne sert qu'à retrouver un fichier par son nom exact et à écrire le parcours.
internal val CHAPTER_ID = Regex("[A-Za-z0-9_-]{1,64}")

data class AdventureOption(val label: String, val destination: String)

data class AdventureChoice(val prompt: String, val options: List<AdventureOption>)

/** Ce qui suit un chapitre. */
sealed interface NextStep {
    data class Chapter(val id: String) : NextStep
    data class Ask(val choice: AdventureChoice) : NextStep
    data class End(val title: String) : NextStep
}

/** Chapitres traversés, le courant en dernier ; [done] : il a été écouté jusqu'au bout. */
data class AdventureProgress(val path: List<String>, val done: Boolean = false) {
    val chapter: String get() = path.last()

    /** Une boucle revient à la première visite : le parcours reste borné par le nombre de chapitres. */
    fun goTo(id: String): AdventureProgress {
        val seen = path.indexOf(id)
        return AdventureProgress(if (seen >= 0) path.take(seen + 1) else path + id)
    }

    fun encode(): String = path.joinToString(" ") + if (done) " !" else ""
}

class Adventure(val title: String?, val start: String, private val steps: Map<String, NextStep>) {

    fun next(chapter: String): NextStep = steps.getValue(chapter)

    private fun leadsTo(from: String, to: String): Boolean = when (val step = steps[from]) {
        is NextStep.Chapter -> step.id == to
        is NextStep.Ask -> step.choice.options.any { it.destination == to }
        else -> false
    }

    /** Un parcours enregistré que l'aventure ne permet plus repart du début. */
    fun restore(saved: String?): AdventureProgress {
        val words = saved?.split(' ').orEmpty()
        val done = words.lastOrNull() == "!"
        val path = if (done) words.dropLast(1) else words
        val valid = path.firstOrNull() == start && path.all { it in steps } &&
            path.zipWithNext().all { (from, to) -> leadsTo(from, to) }
        return if (valid) AdventureProgress(path, done) else AdventureProgress(listOf(start))
    }
}

/** Null si le fichier est illisible ou incohérent. */
fun parseAdventure(choicesJson: String): Adventure? = try {
    buildAdventure(Json.parseToJsonElement(choicesJson).jsonObject)
} catch (e: Exception) {
    null
} catch (e: StackOverflowError) {
    null  // imbrication démesurée
}

private fun buildAdventure(choices: JsonObject): Adventure? {
    fun shown(element: JsonElement?): String = element!!.text().take(MAX_TEXT)

    val steps = mutableMapOf<String, NextStep>()
    fun add(chapter: String, step: NextStep) {
        require(CHAPTER_ID.matches(chapter) && chapter !in steps)
        steps[chapter] = step
    }
    (choices["liens"] as? JsonObject)?.forEach { (from, to) -> add(from, NextStep.Chapter(to.text())) }
    choices["choix"]?.jsonArray?.forEach { element ->
        val choice = element.jsonObject
        val options = choice.getValue("options").jsonArray.map {
            val option = it.jsonObject
            AdventureOption(shown(option["libelle"]), option.getValue("destination").text())
        }
        require(options.size in 1..MAX_OPTIONS)
        add(choice.getValue("apres").text(), NextStep.Ask(AdventureChoice(shown(choice["invite"]), options)))
    }
    (choices["fins"] as? JsonObject)?.forEach { (chapter, title) -> add(chapter, NextStep.End(shown(title))) }

    val start = choices.getValue("start").text()
    val destinations = steps.values.flatMap { step ->
        when (step) {
            is NextStep.Chapter -> listOf(step.id)
            is NextStep.Ask -> step.choice.options.map { it.destination }
            is NextStep.End -> emptyList()
        }
    }
    if (start !in steps || !steps.keys.containsAll(destinations)) return null
    // Des liens qui tournent en rond joueraient sans fin, sans jamais rendre la main à l'enfant.
    val checked = mutableSetOf<String>()
    for (first in steps.keys) {
        val chain = mutableSetOf<String>()
        var id: String? = first
        while (id != null && id !in checked) {
            if (!chain.add(id)) return null
            id = (steps[id] as? NextStep.Chapter)?.id
        }
        checked += chain
    }
    return Adventure(choices["titre"]?.let(::shown), start, steps)
}

private fun JsonElement.text(): String {
    require(this is JsonPrimitive && isString)
    return content
}

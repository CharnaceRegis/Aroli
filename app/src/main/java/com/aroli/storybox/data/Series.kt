package com.aroli.storybox.data

import java.text.Normalizer

// « Série : épisode » ou « Série 2/5 : épisode » : les flux ne portent pas la série ailleurs que dans le titre.
private val SERIES_TITLE = Regex("""^(.+?)(?:\s+\d+/\d+)?\s*:\s+\S""")

// Débuts de titre répétés qui ne nomment pas une série.
private val NOT_A_SERIES = Regex("""bande.annonce|episode\s*\d+""")

private val SPECIAL_SPACES = Regex("[  ]")  // Java ne les compte pas dans \s
private val ACCENTS = Regex("""\p{Mn}+""")

/** Forme comparable d'un texte : sans accents ni majuscules, apostrophes droites. */
internal fun fold(text: String): String =
    Normalizer.normalize(text.lowercase().replace("œ", "oe").replace('’', '\''), Normalizer.Form.NFD)
        .replace(ACCENTS, "")

/** La série qu'annonce un titre d'épisode ; null s'il n'en annonce pas. */
fun seriesName(title: String): String? {
    val name = SERIES_TITLE.find(title.replace(SPECIAL_SPACES, " ").trim())?.groupValues?.get(1)?.trim()
    return name?.takeUnless { NOT_A_SERIES.matches(fold(it)) }
}

/** Vrai si [title] contient chacun des mots de [query]. */
fun matchesQuery(title: String, query: String): Boolean {
    val folded = fold(title)
    return fold(query).split(' ').all { it in folded }
}

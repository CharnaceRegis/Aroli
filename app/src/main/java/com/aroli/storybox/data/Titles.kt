package com.aroli.storybox.data

/** Titre affiché d'un nom de fichier : le fichier n'est jamais renommé, coches et marque-pages restent. */
fun cleanTitle(name: String): String = name.replace('_', ' ').replace(Regex("\\s+"), " ").trim()

/** Titres des chapitres d'un livre, sans le début commun répété ; coupe seulement entre deux mots. */
fun chapterTitles(names: List<String>): List<String> {
    val titles = names.map(::cleanTitle)
    if (titles.size < 2) return titles
    val common = titles.reduce { a, b -> a.commonPrefixWith(b) }
    val cut = common.lastIndexOf(' ') + 1
    return titles.map { it.substring(cut) }
}

package com.aroli.storybox.data

/** Plafond des émissions empruntées : celui qui valait déjà pour podcasts.txt. */
const val MAX_BORROWED = 30

/**
 * Les émissions à l'accueil. Un réglage enregistré (même vide) l'emporte ; sinon on migre :
 * podcasts activés, les [known] non masquées restent affichées, désactivés, aucune.
 * L'ordre suit [known], puis les adresses inconnues par ordre alphabétique.
 */
fun borrowedSources(
    stored: Set<String>?,
    enabled: Boolean,
    hidden: Set<String>,
    known: List<PodcastSource>,
): List<PodcastSource> {
    val urls = stored ?: if (enabled) known.filter { it.id !in hidden }.map { it.url }.toSet() else emptySet()
    val rank = known.map { it.url }
    val ordered = urls.sortedWith(
        compareBy({ rank.indexOf(it).let { index -> if (index < 0) Int.MAX_VALUE else index } }, { it }),
    )
    return parsePodcastList(ordered.joinToString("\n"), MAX_BORROWED)
}

/** Ajoute l'adresse ; au plafond, l'ensemble ne change pas. */
fun borrow(borrowed: Set<String>, url: String): Set<String> =
    if (url in borrowed || borrowed.size >= MAX_BORROWED) borrowed else borrowed + url

/** Retire l'adresse ; une adresse absente ne change rien. */
fun unborrow(borrowed: Set<String>, url: String): Set<String> = borrowed - url

/** Ce que montre l'onglet Podcasts : le catalogue et les empruntées qui n'y sont plus, par nom. */
fun catalogue(known: List<PodcastSource>, borrowed: List<PodcastSource>): List<PodcastSource> =
    (known + borrowed).distinctBy { it.url }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

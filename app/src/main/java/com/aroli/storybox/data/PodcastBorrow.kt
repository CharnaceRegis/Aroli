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

/** L'ordre de l'accueil comme de l'onglet : par nom, sans tenir compte de la casse. */
fun List<PodcastSource>.byName(nameOf: (PodcastSource) -> String = { it.name }): List<PodcastSource> =
    sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, nameOf))

/** Ce que montre l'onglet Podcasts : le catalogue et les empruntées qui n'y sont plus, par nom. */
fun catalogue(known: List<PodcastSource>, borrowed: List<PodcastSource>): List<PodcastSource> =
    (known + borrowed).distinctBy { it.url }.byName()

/** Plafond du catalogue de Koofr : large, car l'accueil, lui, ne garde que [MAX_BORROWED] émissions. */
const val MAX_CATALOGUE = 100

/** Le catalogue proposé, et le message à montrer sous les cartes quand Koofr n'a pas pu le donner. */
class KnownPodcasts(val sources: List<PodcastSource>, val message: String?)

/**
 * Le catalogue selon Koofr : [response] null (pas de compte) ou fichier absent, on garde [fallback] ;
 * erreur ou fichier sans adresse valide, rien (seules les empruntées restent) et un message ;
 * sinon le contenu du fichier. Une panne ne doit pas montrer un catalogue différent du vrai.
 */
fun knownPodcasts(response: CatalogueResponse?, fallback: List<PodcastSource>): KnownPodcasts = when (response) {
    null, CatalogueResponse.Missing -> KnownPodcasts(fallback, null)
    is CatalogueResponse.Failed -> KnownPodcasts(emptyList(), response.message)
    is CatalogueResponse.Found -> parsePodcastList(response.text, MAX_CATALOGUE).let {
        if (it.isEmpty()) KnownPodcasts(emptyList(), "Aucune adresse valide dans podcasts.txt de Koofr")
        else KnownPodcasts(it, null)
    }
}

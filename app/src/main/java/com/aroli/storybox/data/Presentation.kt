package com.aroli.storybox.data

/** Le texte qui s'écrit à l'ouverture de la présentation. */
const val PRESENTATION_WELCOME =
    "Voici Aroli, ta boîte à histoires interactives. " +
        "Choisis un livre ou un podcast, touche, et écoute. Voici comment ça marche…"

/** Ce que la présentation décrit : un élément de l'accueil par ligne, dans l'ordre de l'écran. */
enum class PresentationItem(val description: String) {
    FILTERS("Trie les livres et les podcasts"),
    LIBRARY("Emprunte de nouveaux livres"),
    SEED("L'énergie de la boîte"),
    INFO("Revoir cette présentation"),
    SETTINGS("Réservé aux parents"),
}

/** La ligne « bibliothèque » n'existe que si l'accueil a le bouton : on ne décrit pas ce qui n'y est pas. */
fun presentationItems(hasLibrary: Boolean): List<PresentationItem> =
    PresentationItem.values().filter { hasLibrary || it != PresentationItem.LIBRARY }

/**
 * La présentation prend la place de l'accueil quand elle est attendue, que l'ouverture
 * est finie et que la boîte n'est pas fermée (nuit, quota) ; blocked == null : pas encore su.
 */
fun presentationVisible(pending: Boolean, opening: Boolean, blocked: Boolean?): Boolean =
    pending && !opening && blocked == false

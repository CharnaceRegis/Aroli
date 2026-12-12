package com.aroli.storybox.data

/** Ce que l'accueil vide dit aux parents. */
enum class EmptyHome {
    /** Aucun dossier : un bouton ouvre l'explorateur pour le choisir. */
    CHOOSE_FOLDER,

    /** Dossier choisi mais sans histoire : à remplir, à la main ou par la bibliothèque Koofr. */
    FILL_FOLDER,
}

/**
 * Rien à dire tant qu'il y a des histoires, ou qu'une erreur de chargement s'affiche déjà.
 * [hasStories] vaut vrai aussi à l'intérieur d'un dossier : un dossier vide n'est pas une boîte vide.
 */
fun emptyHome(folderChosen: Boolean, hasStories: Boolean, hasError: Boolean): EmptyHome? = when {
    hasStories || hasError -> null
    !folderChosen -> EmptyHome.CHOOSE_FOLDER
    else -> EmptyHome.FILL_FOLDER
}

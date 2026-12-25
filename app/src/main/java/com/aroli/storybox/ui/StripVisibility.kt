package com.aroli.storybox.ui

/**
 * L'élément en cours est-il sorti de l'écran ? -1 : le filtre le cache ou il est dans un autre dossier.
 * Liste visible vide : la bande n'est pas encore mesurée, on ne sait rien.
 * Une carte à moitié visible compte comme visible.
 */
internal fun isCurrentOffScreen(currentIndex: Int, visibleIndices: List<Int>): Boolean =
    currentIndex >= 0 && visibleIndices.isNotEmpty() && currentIndex !in visibleIndices

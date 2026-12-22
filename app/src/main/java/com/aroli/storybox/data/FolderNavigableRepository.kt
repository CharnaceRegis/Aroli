package com.aroli.storybox.data

/** Implemented by repositories that support folder navigation (real SAF folders or virtual web-mode folders). */
interface FolderNavigableRepository {
    suspend fun navigateInto(folder: StoryItem)
    suspend fun navigateBack()
    fun canNavigateBack(): Boolean

    /** Durée en secondes d'un chapitre du dossier ouvert ; null si elle n'est pas lisible. */
    suspend fun duration(item: StoryItem): Long? = null

    /** Identifiants de toutes les pistes de [folder], pour les remettre à zéro ensemble. */
    // ponytail: les dossiers virtuels du mode web n'en donnent aucun ; à écrire si ce mode sert.
    suspend fun trackIds(folder: StoryItem): List<String> = emptyList()

    /** Durée en secondes de chaque piste lisible de [folder] ; vide pour ce qui n'a pas de temps total. */
    suspend fun trackDurations(folder: StoryItem): Map<String, Long> = emptyMap()

    /** L'aventure que contient [folder] ; null pour un dossier ordinaire. */
    suspend fun adventure(folder: StoryItem): LoadedAdventure? = null
}

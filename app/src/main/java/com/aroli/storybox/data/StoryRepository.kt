package com.aroli.storybox.data

/** A single playable story: id is stable across app restarts (used for per-profile bookmarks and caching). */
data class StoryItem(
    val id: String,
    val title: String,
    val audioUri: String,
    val imageUri: String? = null,
    val isFolder: Boolean = false,  // True if this is a folder containing stories/subfolders
    val durationSeconds: Long? = null,  // Épisodes de podcast, chapitres et total des livres
    val trackDurations: Map<String, Long>? = null,  // Livre : durée de chaque piste, pour le temps écouté
    val episodeIds: List<String>? = null,  // Podcast : ses épisodes, pour le nombre écouté
    val isDownloaded: Boolean? = null,  // null : l'élément ne se télécharge pas
)

/**
 * Common abstraction over where stories come from (local SAF folder, podcasts).
 */
interface StoryRepository {
    suspend fun list(): List<StoryItem>

    /** Resolves a playable URI for [item], downloading/caching it first if needed. */
    suspend fun resolvePlayableUri(item: StoryItem): String
}

/** Boîte sans dossier choisi : aucune histoire, donc rien à lire. */
class EmptyStoryRepository : StoryRepository {
    override suspend fun list(): List<StoryItem> = emptyList()

    override suspend fun resolvePlayableUri(item: StoryItem): String =
        throw IllegalStateException("Aucune histoire à lire : aucun dossier choisi")
}

package com.aroli.storybox.data

/** A single playable story: id is stable across app restarts (used for per-profile bookmarks and caching). */
data class StoryItem(
    val id: String,
    val title: String,
    val audioUri: String,
    val imageUri: String? = null,
    val language: String = "fr",  // ISO 639-1 language code (e.g., "fr", "en")
    val isAiGenerated: Boolean = false,
    val publishedDate: String? = null,
    val ageMin: Int? = null,
    val ageMax: Int? = null,
    val isFolder: Boolean = false,  // True if this is a folder containing stories/subfolders
    val durationSeconds: Long? = null,  // Épisodes de podcast, chapitres et total des livres
    val trackDurations: Map<String, Long>? = null,  // Livre : durée de chaque piste, pour le temps écouté
    val episodeIds: List<String>? = null,  // Podcast : ses épisodes, pour le nombre écouté
    val isDownloaded: Boolean? = null,  // null : l'élément ne se télécharge pas
    val folder: String? = null,  // Web mode virtual folder path (e.g. "Classiques/Animaux"), null = root level
)

/**
 * Common abstraction over where stories come from (local SAF folder or GitHub-hosted content).
 * Implementations: LocalFolderRepository (Phase 2), GitHubContentRepository (Phase 3).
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

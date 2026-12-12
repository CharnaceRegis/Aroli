package com.aroli.storybox

import android.content.Context
import android.net.Uri
import com.aroli.storybox.data.FilteredStoryRepository
import com.aroli.storybox.data.FolderNavigableRepository
import com.aroli.storybox.data.EmptyStoryRepository
import com.aroli.storybox.data.LocalFolderRepository
import com.aroli.storybox.data.PodcastRepository
import com.aroli.storybox.data.StoryRepository
import com.aroli.storybox.data.podcastSources
import java.io.File

// Hors cache et hors sauvegarde Android : le flux survit au manque de place.
val Context.podcastDirectory: File get() = File(noBackupFilesDir, "podcasts")

/** Assemble la source des histoires d'après les réglages : dossier (vide tant qu'il n'est pas choisi), filtres, puis podcasts. */
fun Context.buildRepository(settings: CurrentSettings): StoryRepository {
    val context = applicationContext
    val folderUri = settings.folderUri
    // Sans dossier, l'accueil reste vide : surtout pas de repli vers le contenu du dépôt d'origine.
    val base = if (folderUri != null) LocalFolderRepository(context, Uri.parse(folderUri)) else EmptyStoryRepository()
    val stories = FilteredStoryRepository(base, settings.userAge, settings.storyLanguage)
    if (!settings.podcastsEnabled) return stories
    return PodcastRepository(stories, base as? FolderNavigableRepository, context.podcastDirectory, settings.hiddenPodcasts) {
        podcastSources(context, folderUri)
    }
}

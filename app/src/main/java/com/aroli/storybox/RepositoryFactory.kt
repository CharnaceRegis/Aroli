package com.aroli.storybox

import android.content.Context
import android.net.Uri
import com.aroli.storybox.data.FilteredStoryRepository
import com.aroli.storybox.data.FolderNavigableRepository
import com.aroli.storybox.data.EmptyStoryRepository
import com.aroli.storybox.data.LocalFolderRepository
import com.aroli.storybox.data.PodcastRepository
import com.aroli.storybox.data.PodcastSource
import com.aroli.storybox.data.StoryRepository
import com.aroli.storybox.data.borrowedSources
import com.aroli.storybox.data.byName
import com.aroli.storybox.data.podcastName
import com.aroli.storybox.data.podcastSources
import java.io.File

// Hors cache et hors sauvegarde Android : le flux survit au manque de place.
val Context.podcastDirectory: File get() = File(noBackupFilesDir, "podcasts")

/**
 * Les émissions de l'accueil : celles que l'enfant a empruntées, ou, avant son premier choix, celles qu'il voyait déjà.
 * Triées par nom : le réglage est un ensemble sans ordre, et le catalogue n'est plus lu après la migration.
 */
fun Context.homePodcasts(settings: CurrentSettings): List<PodcastSource> {
    // La liste du dossier ne sert qu'à la migration : on ne la lit pas une fois le choix enregistré.
    val migrating = settings.borrowedPodcasts == null && settings.podcastsEnabled
    val known = if (migrating) podcastSources(applicationContext, settings.folderUri) else emptyList()
    return borrowedSources(settings.borrowedPodcasts, settings.podcastsEnabled, settings.hiddenPodcasts, known)
        .byName { podcastName(podcastDirectory, it) }
}

/** Assemble la source des histoires d'après les réglages : dossier (vide tant qu'il n'est pas choisi), filtres, puis podcasts. */
fun Context.buildRepository(settings: CurrentSettings): StoryRepository {
    val context = applicationContext
    val folderUri = settings.folderUri
    // Sans dossier, l'accueil reste vide : surtout pas de repli vers le contenu du dépôt d'origine.
    val base = if (folderUri != null) LocalFolderRepository(context, Uri.parse(folderUri)) else EmptyStoryRepository()
    val stories = FilteredStoryRepository(base, settings.userAge, settings.storyLanguage)
    if (!settings.podcastsEnabled) return stories
    return PodcastRepository(stories, base as? FolderNavigableRepository, context.podcastDirectory) {
        context.homePodcasts(settings)
    }
}

package com.aroli.storybox

import android.content.Context
import android.net.Uri
import com.aroli.storybox.data.ContentMode
import com.aroli.storybox.data.FilteredStoryRepository
import com.aroli.storybox.data.FolderNavigableRepository
import com.aroli.storybox.data.GitHubContentRepository
import com.aroli.storybox.data.LocalFolderRepository
import com.aroli.storybox.data.PodcastRepository
import com.aroli.storybox.data.StoryRepository
import com.aroli.storybox.data.podcastSources
import java.io.File

// Hors cache et hors sauvegarde Android : le flux survit au manque de place.
val Context.podcastDirectory: File get() = File(noBackupFilesDir, "podcasts")

/** Assemble la source des histoires d'après les réglages : dossier ou web, filtres, puis podcasts. */
fun Context.buildRepository(settings: CurrentSettings): StoryRepository {
    val context = applicationContext
    val folderUri = settings.folderUri
    val base = if (settings.mode == ContentMode.LOCAL && folderUri != null) {
        LocalFolderRepository(context, Uri.parse(folderUri))
    } else {
        GitHubContentRepository(context, settings.contentUrl).apply { setSelectedStoryIds(settings.selectedStoryIds) }
    }
    val stories = FilteredStoryRepository(base, settings.userAge, settings.storyLanguage)
    if (!settings.podcastsEnabled) return stories
    return PodcastRepository(stories, base as? FolderNavigableRepository, context.podcastDirectory, settings.hiddenPodcasts) {
        podcastSources(context, folderUri)
    }
}

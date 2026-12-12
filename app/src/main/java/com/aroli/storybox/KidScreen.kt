package com.aroli.storybox

import androidx.compose.runtime.Composable
import com.aroli.storybox.data.ContentFilter
import com.aroli.storybox.data.emptyHome
import com.aroli.storybox.player.PlayerUiState
import com.aroli.storybox.player.PlayerViewModel
import com.aroli.storybox.ui.StoryBoxScreen

/** Branche l'écran des histoires sur le lecteur. */
@Composable
fun KidScreen(
    uiState: PlayerUiState,
    settings: CurrentSettings,
    readIds: Set<String>,
    savedPositions: Map<String, Long>,
    revealed: Boolean,  // faux tant que l'ouverture du lancement couvre l'écran
    currentTime: String,
    player: PlayerViewModel,
    onInteraction: () -> Unit,  // tout geste de l'enfant repousse la mise en veille
    onOpenParentMenu: () -> Unit,
    onFilterChange: (ContentFilter?) -> Unit,
    onOpenLibrary: (() -> Unit)?,
    onOpenInfo: () -> Unit,
    onPickFolder: () -> Unit,
) {
    // La pastille ne reflète que l'élément affiché, pas un son resté d'un autre dossier.
    val isShownItemLoaded = uiState.loadedId == uiState.stories.getOrNull(uiState.currentIndex)?.id
    StoryBoxScreen(
        positionMs = player::positionMs,
        savedPositions = savedPositions,
        onSeek = { id, ms ->
            onInteraction()
            player.seek(id, ms)
        },
        onResetProgress = { folder ->
            onInteraction()
            player.resetProgress(folder)
        },
        stories = uiState.stories,
        currentIndex = uiState.currentIndex,
        readIds = readIds,
        revealed = revealed,
        unavailableMessage = uiState.unavailableMessage,
        emptyHome = emptyHome(
            folderChosen = settings.folderUri != null,
            hasStories = uiState.stories.isNotEmpty() || uiState.canNavigateBack,
            hasError = uiState.unavailableMessage != null,
        ),
        onPickFolder = {
            onInteraction()
            onPickFolder()
        },
        isPlaying = uiState.isPlaying && isShownItemLoaded,
        isBuffering = uiState.isBuffering && isShownItemLoaded,
        downloadingId = uiState.downloadingId,
        downloadPercent = uiState.downloadPercent,
        onDownload = { index ->
            onInteraction()
            player.download(index)
        },
        onSelectEpisode = { index ->
            onInteraction()
            player.selectEpisode(index)
        },
        // Faire défiler compte comme une activité pour la mise en veille.
        onBrowse = onInteraction,
        onOpenParentMenu = {
            onInteraction()
            onOpenParentMenu()
        },
        onOpenInfo = {
            onInteraction()
            onOpenInfo()
        },
        onOpenLibrary = onOpenLibrary?.let { open ->
            {
                onInteraction()
                open()
            }
        },
        onOpenFolder = { folder ->
            onInteraction()
            player.openFolder(folder)
        },
        onGoBack = {
            onInteraction()
            player.goBack()
        },
        canNavigateBack = uiState.canNavigateBack,
        onSearch = { query ->
            onInteraction()
            player.search(query)
        },
        rootKinds = uiState.rootKinds,
        showBatteryPercentage = settings.showBatteryPercentage,
        showTimeDisplay = settings.showTimeDisplay,
        currentTime = currentTime,
        filter = settings.contentFilter,
        onFilterChange = { filter ->
            onInteraction()
            onFilterChange(filter)
        },
    )
}

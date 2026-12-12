package com.aroli.storybox.ui

import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.aroli.storybox.LibraryBook
import com.aroli.storybox.LibraryUiState
import com.aroli.storybox.PodcastEntry
import com.aroli.storybox.R
import com.aroli.storybox.data.BookState
import com.aroli.storybox.data.PodcastSource
import com.aroli.storybox.data.bookState
import okhttp3.HttpUrl

private enum class LibraryTab(val label: String, val icon: Int) {
    BOOKS("Livres", R.drawable.aroli_livres),
    PODCASTS("Podcasts", R.drawable.aroli_podcasts),
}

/** Les livres en ligne et les podcasts : on fait glisser, on touche pour emprunter. */
@Composable
internal fun LibraryScreen(
    state: LibraryUiState,
    coverRequest: (HttpUrl) -> ImageRequest?,
    onDownload: (LibraryBook) -> Unit,
    onRemove: (LibraryBook) -> Unit,
    onBorrowPodcast: (PodcastSource) -> Unit,
    onReturnPodcast: (PodcastSource) -> Unit,
    onFreePodcast: (PodcastSource) -> Unit,
    onBrowse: () -> Unit,
    onClose: () -> Unit,
) {
    var removing by remember { mutableStateOf<LibraryBook?>(null) }
    var freeing by remember { mutableStateOf<PodcastEntry?>(null) }
    val listState = rememberLazyListState()
    val podcastListState = rememberLazyListState()
    LaunchedEffect(listState.isScrollInProgress, podcastListState.isScrollInProgress) { onBrowse() }
    // Sans compte Koofr, les livres n'ont rien à offrir : on ouvre sur les podcasts.
    var chosenTab by rememberSaveable { mutableStateOf<LibraryTab?>(null) }
    val tab = chosenTab ?: if (state.configured == false) LibraryTab.PODCASTS else LibraryTab.BOOKS
    // Surface : fond et couleur du texte du thème.
    Surface(modifier = Modifier.fillMaxSize()) {
        // Même disposition que l'accueil : bandeau de 64 dp en haut, flèche retour en bas.
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Les médaillons de l'accueil : le même geste, le même dessin.
                    LibraryTab.entries.forEach {
                        FilterButton(it.icon, it.label, selected = tab == it, dimmed = tab != it, enabled = true) { chosenTab = it }
                    }
                }
                state.freeBytes?.let {
                    Text(
                        text = "${Formatter.formatShortFileSize(LocalContext.current, it)} libres",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.Gray,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (tab == LibraryTab.PODCASTS && state.loading && state.podcasts.isEmpty()) {
                    CircularProgressIndicator()
                } else if (tab == LibraryTab.PODCASTS) {
                    LazyRow(
                        state = podcastListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(state.podcasts, key = { it.source.url }) { entry ->
                            PodcastCard(
                                entry = entry,
                                borrowed = entry.source.url in state.borrowedPodcasts,
                                onBorrow = { onBorrowPodcast(entry.source) },
                                onReturn = { onReturnPodcast(entry.source) },
                                onFree = { freeing = entry },
                            )
                        }
                    }
                } else if (state.loading && state.books.isEmpty()) {
                    CircularProgressIndicator()
                } else if (state.configured == false) {
                    Text(
                        text = "Pour emprunter des livres, un parent connecte la bibliothèque Koofr dans les réglages ⚙.",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 48.dp),
                    )
                } else {
                    LazyRow(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(state.books, key = { it.name }) { book ->
                            BookCard(book, state, coverRequest, onDownload, onRemove = { removing = book })
                        }
                    }
                }
            }
            val message = when {
                tab == LibraryTab.PODCASTS -> state.podcastMessage
                state.configured == false -> null
                !state.canWrite && !state.loading -> "Un adulte doit rechoisir le dossier dans le menu parent"
                else -> state.message
            }
            if (message != null) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Red,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
            Image(
                painter = painterResource(R.drawable.aroli_retour_arrow),
                contentDescription = "Retour",
                modifier = Modifier.fillMaxWidth().height(72.dp).clickable(onClick = onClose),
            )
        }
    }
    freeing?.let { entry ->
        FreeSpaceDialog(
            title = entry.source.name,
            size = Formatter.formatShortFileSize(LocalContext.current, entry.downloadedBytes),
            onConfirm = {
                freeing = null
                onFreePodcast(entry.source)
            },
            onDismiss = { freeing = null },
        )
    }
    removing?.let { book ->
        RemoveDialog(
            title = book.title,
            // Sans fichiers en ligne, on ne peut pas promettre de le reprendre.
            staysOnline = book.files.isNotEmpty(),
            onConfirm = {
                removing = null
                onRemove(book)
            },
            onDismiss = { removing = null },
        )
    }
}

@Composable
private fun PodcastCard(
    entry: PodcastEntry,
    borrowed: Boolean,
    onBorrow: () -> Unit,
    onReturn: () -> Unit,
    onFree: () -> Unit,
) {
    // Mêmes dimensions que les livres : l'enfant ne voit pas de différence de forme.
    Card(modifier = Modifier.width(140.dp).heightIn(max = 200.dp).fillMaxHeight()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (entry.imageUrl != null) {
                AsyncImage(model = entry.imageUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
            } else {
                Text(text = entry.source.name.take(1).uppercase(), style = MaterialTheme.typography.displayLarge)
            }
        }
        Text(
            text = entry.source.name,
            style = MaterialTheme.typography.titleSmall,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
        if (entry.downloadedBytes > 0) {
            TextButton(onClick = onFree, contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.fillMaxWidth().height(36.dp)) {
                Text("Libérer ${Formatter.formatShortFileSize(LocalContext.current, entry.downloadedBytes)}", maxLines = 1)
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterEnd) {
            if (borrowed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DownloadButton(done = true, percent = null, busy = false, onDownload = {})
                    TextButton(onClick = onReturn, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Retirer") }
                }
            } else {
                TextButton(onClick = onBorrow, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Emprunter") }
            }
        }
    }
}

@Composable
private fun BookCard(
    book: LibraryBook,
    state: LibraryUiState,
    coverRequest: (HttpUrl) -> ImageRequest?,
    onDownload: (LibraryBook) -> Unit,
    onRemove: () -> Unit,
) {
    val bookState = bookState(book.name, state.folders, state.downloading)
    // Mêmes dimensions que les cartes de l'accueil.
    Card(modifier = Modifier.width(140.dp).heightIn(max = 200.dp).fillMaxHeight()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val request = remember(book.coverUrl) { book.coverUrl?.let(coverRequest) }
            if (request != null) {
                AsyncImage(model = request, contentDescription = null, modifier = Modifier.fillMaxSize())
            } else {
                Text(text = book.title.take(1).uppercase(), style = MaterialTheme.typography.displayLarge)
            }
        }
        Text(
            text = book.title,
            style = MaterialTheme.typography.titleSmall,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Box(modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterEnd) {
            when {
                bookState == BookState.ON_BOX -> Text("Déjà sur la boîte", style = MaterialTheme.typography.labelMedium)
                bookState == BookState.BORROWED -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DownloadButton(done = true, percent = null, busy = false, onDownload = {})
                    if (state.canWrite && !state.loading) {
                        TextButton(onClick = onRemove, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Retirer") }
                    }
                }
                // Pas de flèche tant que l'état de la boîte n'est pas relu, ni sans droit d'écrire.
                state.canWrite && !state.loading -> DownloadButton(
                    done = false,
                    percent = state.percent.takeIf { bookState == BookState.DOWNLOADING },
                    busy = state.downloading != null,
                    onDownload = { onDownload(book) },
                )
            }
        }
    }
}

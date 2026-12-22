package com.aroli.storybox.data

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class PodcastSource(val id: String, val url: String, val name: String = id)

private const val BASE = "https://radiofrance-podcast.net/podcast09"

/** La liste utilisée quand le dossier choisi n'a pas de podcasts.txt. */
val PODCAST_SOURCES = listOf(
    PodcastSource("professeur-caillou", "$BASE/podcast_9cfc0cf4-6d0d-4ffa-a327-0c099c366d3c.xml", "Les aventures du professeur Caillou"),
    PodcastSource("odyssees", "$BASE/podcast_c361798b-d6e3-4282-ba0a-ebb051b9e424.xml", "Les Odyssées"),
    PodcastSource("frissons", "$BASE/podcast_af2281de-45b0-45ae-87ea-7dea20d1cfd6.xml", "Frissons"),
    PodcastSource("salut-info", "$BASE/podcast_9f5486b0-38b5-4544-bf49-e24b18bd022c.xml", "Salut l'info !"),
    PodcastSource("petits-bateaux", "$BASE/podcast_3d680a63-ec3d-11e1-a7b7-782bcb76618d.xml", "Les P'tits Bateaux"),
    PodcastSource("franceinfo-junior", "$BASE/podcast_d8706bf1-54bf-4402-a1dd-85192a374d43.xml", "franceinfo junior"),
    // Hors Radio France : hébergés par Ausha et Audiomeans.
    PodcastSource("curieux-de-sciences", "https://feed.ausha.co/Bqr2pcd8Aaqp", "Curieux de sciences"),
    PodcastSource("betes-de-science", "https://feeds.audiomeans.fr/feed/77ce2d19-11b4-46ce-85b4-078810cb4f4d.xml", "Bêtes de science"),
    PodcastSource("vrai-ou-faux", "$BASE/podcast_39fe108d-8ba1-46f6-b76c-95135f784043.xml", "Le vrai ou faux junior"),
)

/** Les émissions proposées d'office par la bibliothèque, tant que le dossier n'a pas de podcasts.txt. */
val STARTER_PODCASTS = listOf("odyssees", "frissons", "professeur-caillou")
    .mapNotNull { id -> PODCAST_SOURCES.firstOrNull { it.id == id } }

// Les flux pèsent au plus 2,2 Mo (mesuré le 2026-12-10).
private const val MAX_FEED_BYTES = 10L * 1024 * 1024
private const val MAX_ADDED_FEED_BYTES = 5L * 1024 * 1024  // flux de podcasts.txt, non mesurés
private const val MAX_EPISODE_BYTES = 150L * 1024 * 1024
internal const val MIN_FREE_BYTES = 200L * 1024 * 1024  // laissé libre sur le téléphone

private const val FOLDER_PREFIX = "podcast:"
private const val SERIES_MARK = "/serie:"  // un dossier de série, dans le dossier du podcast
private val PART_NUMBER = Regex("""\s(\d+)/\d+\s*:""")

/** Remplace le flux en cache seulement si le nouveau est lisible et contient des épisodes. */
fun saveFeedIfValid(xml: String, file: File): Boolean {
    if (parsePodcastFeed(xml)?.episodes.isNullOrEmpty()) return false
    file.parentFile?.mkdirs()
    val part = File(file.path + ".part")
    part.writeText(xml)
    return part.renameTo(file)
}

private fun feedFile(directory: File, source: PodcastSource) = File(directory, "${source.id}.xml")

private class CachedFeed(val modified: Long, val length: Long, val feed: PodcastFeed?)

// Les flux pèsent plusieurs Mo en tout : chacun n'est analysé qu'à nouveau si son fichier a changé.
private val parsedFeeds = ConcurrentHashMap<String, CachedFeed>()

internal fun readFeed(directory: File, source: PodcastSource): PodcastFeed? = runCatching {
    val file = feedFile(directory, source)
    if (!file.exists()) return@runCatching null
    val modified = file.lastModified()
    val length = file.length()
    val cached = parsedFeeds[file.path]?.takeIf { it.modified == modified && it.length == length }
    (cached ?: CachedFeed(modified, length, parsePodcastFeed(file.readText())).also { parsedFeeds[file.path] = it }).feed
}.getOrNull()  // runCatching couvre aussi le manque de mémoire

class NotEnoughSpaceException : IOException()

internal fun episodeFile(directory: File, sourceId: String, guid: String): File {
    // Le guid vient du flux : seul son hachage entre dans un chemin.
    val hash = MessageDigest.getInstance("SHA-256").digest(guid.toByteArray())
        .joinToString("") { "%02x".format(it) }
    return File(directory, "audio/$sourceId/$hash.audio")
}

/** Écrit [input] dans [file], qui n'apparaît que si la taille reçue égale la taille annoncée. */
internal fun saveEpisode(
    input: InputStream,
    announced: Long,
    file: File,
    freeBytes: Long,
    onProgress: (Int) -> Unit,
) {
    if (announced <= 0 || announced > MAX_EPISODE_BYTES) throw IOException("taille refusée : $announced")
    if (freeBytes - announced < MIN_FREE_BYTES) throw NotEnoughSpaceException()
    val part = File(file.path + ".part")
    try {
        var received = 0L
        var percent = -1
        part.outputStream().use { output ->
            val buffer = ByteArray(64 * 1024)
            while (received <= announced) {
                val read = input.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                received += read
                val now = (received * 100 / announced).toInt().coerceAtMost(100)
                if (now != percent) {
                    percent = now
                    onProgress(now)
                }
            }
        }
        if (received != announced || !part.renameTo(file)) throw IOException("téléchargement incomplet")
    } finally {
        part.delete()  // sans effet après le renommage
    }
}

/** Supprime les fichiers des épisodes que [feed] ne liste plus. */
internal fun purgeEpisodes(directory: File, sourceId: String, feed: PodcastFeed) {
    val keep = feed.episodes.flatMap {
        val name = episodeFile(directory, sourceId, it.guid).name
        listOf(name, "$name.part")  // un téléchargement peut être en cours
    }.toSet()
    File(directory, "audio/$sourceId").listFiles()?.filterNot { it.name in keep }?.forEach { it.delete() }
}

/** Octets des épisodes téléchargés (et des téléchargements en cours) d'une émission. */
internal fun episodesSize(directory: File, sourceId: String): Long =
    File(directory, "audio/$sourceId").listFiles()?.sumOf { it.length() } ?: 0L

/** Efface les épisodes et les `.part` d'une émission ; le flux en cache et les positions d'écoute restent. */
internal fun freeEpisodes(directory: File, sourceId: String) {
    File(directory, "audio/$sourceId").listFiles()?.forEach { it.delete() }
}

private val client by lazy {
    OkHttpClient.Builder()
        .followSslRedirects(false)  // jamais de redirection vers HTTP
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
}

/** Télécharge les flux. Renvoie true si un podcast jusque-là absent est devenu disponible. */
suspend fun refreshPodcastFeeds(
    directory: File,
    sources: List<PodcastSource>,
): Boolean = withContext(Dispatchers.IO) {
    var added = false
    for (source in sources) {
        val file = feedFile(directory, source)
        val isNew = !file.exists()
        val limit = if (source.isAdded) MAX_ADDED_FEED_BYTES else MAX_FEED_BYTES
        val saved = runCatching {
            client.newCall(Request.Builder().url(source.url).build()).execute().use { response ->
                val body = response.body?.source()
                // La taille se mesure à la lecture : Content-Length peut manquer ou mentir.
                response.isSuccessful && body != null && !body.request(limit + 1) &&
                    saveFeedIfValid(body.readUtf8(), file)
            }
        }.getOrDefault(false)  // sans réseau, le cache précédent reste
        if (saved && isNew) added = true
        if (saved) readFeed(directory, source)?.let { purgeEpisodes(directory, source.id, it) }
    }
    added
}

/** Les deux boutons de l'écran enfant. Aucun choisi (null) : tout s'affiche. */
enum class ContentFilter { BOOKS, PODCASTS }

val String.isPodcastId: Boolean get() = startsWith(FOLDER_PREFIX)

val StoryItem.isPodcast: Boolean get() = id.isPodcastId

/** Les sortes d'éléments présentes : livres, podcasts, ou les deux. */
fun kindsOf(stories: List<StoryItem>): Set<ContentFilter> =
    stories.map { if (it.isPodcast) ContentFilter.PODCASTS else ContentFilter.BOOKS }.toSet()

/** Le filtre n'a de sens que s'il y a des livres et des podcasts à départager. */
fun canFilter(stories: List<StoryItem>): Boolean = kindsOf(stories).size > 1

/** Les éléments à montrer, avec leur place dans la liste complète que suit le lecteur. */
fun visibleStories(stories: List<StoryItem>, filter: ContentFilter?): List<IndexedValue<StoryItem>> {
    val all = stories.withIndex().toList()
    if (filter == null || !canFilter(stories)) return all
    return all.filter { it.value.isPodcast == (filter == ContentFilter.PODCASTS) }
}

/**
 * Ajoute les podcasts empruntés à la racine de [delegate], un dossier par flux en cache.
 * [navigation] est celle du dépôt d'histoires, quand il a des dossiers.
 * Les filtres d'âge et de langue ne s'appliquent pas aux podcasts.
 */
class PodcastRepository(
    private val delegate: StoryRepository,
    private val navigation: FolderNavigableRepository?,
    private val directory: File,
    private val loadBorrowed: () -> List<PodcastSource> = { emptyList() },
) : StoryRepository, FolderNavigableRepository {

    private var sources = emptyList<PodcastSource>()
    private var openSource: PodcastSource? = null
    private var openSeries: String? = null  // identifiant du dossier de série ouvert

    override suspend fun list(): List<StoryItem> = withContext(Dispatchers.IO) {
        val source = openSource
        if (source != null) return@withContext openFolderItems(source)
        val stories = delegate.list()
        if (navigation?.canNavigateBack() == true) return@withContext stories
        sources = loadBorrowed()
        stories + sources.mapNotNull(::folder)
    }

    private fun folder(source: PodcastSource): StoryItem? = readFeed(directory, source)?.let {
        StoryItem(
            id = FOLDER_PREFIX + source.id,
            title = it.title.ifBlank { source.name },
            audioUri = "",
            imageUri = it.imageUrl,
            isFolder = true,
            episodeIds = it.episodes.map { episode -> "$FOLDER_PREFIX${source.id}:${episode.guid}" },
        )
    }

    private fun episodes(source: PodcastSource): List<StoryItem> {
        val feed = readFeed(directory, source) ?: return emptyList()
        return feed.episodes.map {
            StoryItem(
                id = "$FOLDER_PREFIX${source.id}:${it.guid}",
                isDownloaded = episodeFile(directory, source.id, it.guid).exists(),
                title = it.title,
                audioUri = it.audioUrl,
                imageUri = it.imageUrl ?: feed.imageUrl,
                durationSeconds = it.durationSeconds,
            )
        }
    }

    /** Ce que fouille la recherche : tout le podcast, séries comprises, ou la série ouverte. */
    suspend fun searchable(): List<StoryItem> {
        val source = openSource ?: return list()
        return withContext(Dispatchers.IO) { if (openSeries == null) episodes(source) else openFolderItems(source) }
    }

    private fun openFolderItems(source: PodcastSource): List<StoryItem> {
        val episodes = episodes(source)
        val series = seriesOf(source, episodes)
        openSeries?.let { return series[it].orEmpty() }
        val folderOf = series.flatMap { (id, members) -> members.map { it.id to id } }.toMap()
        // Une série prend la place de son épisode le plus récent.
        return episodes.map { episode ->
            val id = folderOf[episode.id] ?: return@map episode
            val members = series.getValue(id)
            StoryItem(
                id = id,
                title = seriesName(members.first().title).orEmpty(),
                audioUri = "",
                imageUri = members.first().imageUri,
                isFolder = true,
                episodeIds = members.map { it.id },
            )
        }.distinctBy { it.id }
    }

    /** Les séries d'au moins deux épisodes, par identifiant de dossier. */
    private fun seriesOf(source: PodcastSource, episodes: List<StoryItem>): Map<String, List<StoryItem>> =
        episodes.mapNotNull { episode ->
            seriesName(episode.title)?.let { FOLDER_PREFIX + source.id + SERIES_MARK + fold(it) to episode }
        }
            .groupBy({ it.first }, { it.second })
            .filterValues { it.size > 1 }
            // Numérotées, elles se lisent de 1 à n ; les autres gardent l'ordre du flux.
            .mapValues { (_, members) ->
                members.sortedBy { PART_NUMBER.find(it.title)?.groupValues?.get(1)?.toIntOrNull() ?: 0 }
            }

    override suspend fun resolvePlayableUri(item: StoryItem): String {
        val file = downloadedFile(item) ?: return delegate.resolvePlayableUri(item)
        return if (file.exists()) file.toURI().toString() else item.audioUri
    }

    /** Emplacement local d'un épisode ; null pour ce qui n'est pas un épisode. */
    private fun downloadedFile(item: StoryItem): File? {
        if (!item.id.startsWith(FOLDER_PREFIX) || item.isFolder) return null
        val id = item.id.removePrefix(FOLDER_PREFIX)
        return episodeFile(directory, id.substringBefore(':'), id.substringAfter(':'))
    }

    suspend fun download(item: StoryItem, onProgress: (Int) -> Unit): Unit = withContext(Dispatchers.IO) {
        val file = requireNotNull(downloadedFile(item))
        if (file.exists()) return@withContext
        val folder = requireNotNull(file.parentFile).apply { mkdirs() }
        // Un épisode dure plus longtemps à recevoir qu'un flux : pas de limite globale, seulement sans réponse.
        val downloader = client.newBuilder().callTimeout(0, TimeUnit.SECONDS).build()
        val request = Request.Builder().url(item.audioUri).header("Accept-Encoding", "identity").build()
        downloader.newCall(request).execute().use { response ->
            val body = response.body
            if (!response.isSuccessful || body == null) throw IOException("HTTP ${response.code}")
            saveEpisode(body.byteStream(), body.contentLength(), file, folder.usableSpace) {
                ensureActive()
                onProgress(it)
            }
        }
    }

    override suspend fun navigateInto(folder: StoryItem) {
        val source = sources.firstOrNull { FOLDER_PREFIX + it.id == folder.id }
        when {
            source != null -> openSource = source
            openSource != null -> openSeries = folder.id
            else -> navigation?.navigateInto(folder)
        }
    }

    override suspend fun navigateBack() {
        when {
            openSeries != null -> openSeries = null
            openSource != null -> openSource = null
            else -> navigation?.navigateBack()
        }
    }

    override fun canNavigateBack(): Boolean = openSource != null || navigation?.canNavigateBack() == true

    override suspend fun trackIds(folder: StoryItem): List<String> = withContext(Dispatchers.IO) {
        val source = sources.firstOrNull { FOLDER_PREFIX + it.id == folder.id }
        val open = openSource
        when {
            source != null -> episodes(source).map { it.id }
            open != null -> seriesOf(open, episodes(open))[folder.id].orEmpty().map { it.id }
            else -> navigation?.trackIds(folder).orEmpty()
        }
    }

    // Un podcast n'a pas de temps total sur sa fiche.
    override suspend fun trackDurations(folder: StoryItem): Map<String, Long> =
        if (openSource == null && !folder.isPodcast) navigation?.trackDurations(folder).orEmpty() else emptyMap()

    override suspend fun adventure(folder: StoryItem): LoadedAdventure? =
        if (openSource == null && !folder.isPodcast) navigation?.adventure(folder) else null

    // Les épisodes tiennent leur durée du flux : seuls les chapitres d'un livre se lisent sur place.
    override suspend fun duration(item: StoryItem): Long? = if (openSource == null) navigation?.duration(item) else null
}

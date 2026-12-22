package com.aroli.storybox.data

import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PodcastRepositoryTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val feed = """<rss><channel><title>Oli</title><item><title>E1</title><guid>g1</guid>
        <enclosure url="https://example.org/1.m4a"/></item></channel></rss>"""

    private val story = StoryItem(id = "s", title = "Histoire", audioUri = "content://s")

    private val stories = object : StoryRepository {
        override suspend fun list() = listOf(story)
        override suspend fun resolvePlayableUri(item: StoryItem) = "résolu:${item.id}"
    }

    private val odyssees = PodcastSource("odyssees", "https://example.org/rss")

    private fun repository(borrowed: List<PodcastSource> = listOf(odyssees)) =
        PodcastRepository(stories, null, temp.root) { borrowed }

    @Test
    fun `un flux illisible ou vide ne remplace pas le cache`() {
        val file = File(temp.root, "odyssees.xml")
        assertTrue(saveFeedIfValid(feed, file))

        assertFalse(saveFeedIfValid("", file))
        assertFalse(saveFeedIfValid("<rss><channel><title>Oli</title></channel></rss>", file))

        assertEquals(feed, file.readText())
    }

    @Test
    fun `un flux inchangé n'est analysé qu'une fois, un flux remplacé est relu`() {
        val source = PodcastSource("odyssees", "https://example.org/rss")
        saveFeedIfValid(feed, File(temp.root, "odyssees.xml"))
        val first = readFeed(temp.root, source)
        assertSame(first, readFeed(temp.root, source))

        saveFeedIfValid(feed.replace("Oli", "Les Odyssées"), File(temp.root, "odyssees.xml"))

        assertEquals("Les Odyssées", readFeed(temp.root, source)?.title)
    }

    @Test
    fun `sans cache, l'accueil ne contient que les histoires`() = runBlocking {
        assertEquals(listOf(story), repository().list())
    }

    @Test
    fun `un flux en cache mais non emprunté n'apparaît pas à l'accueil`() = runBlocking {
        saveFeedIfValid(feed, File(temp.root, "odyssees.xml"))

        assertEquals(listOf(story), repository(borrowed = emptyList()).list())
    }

    @Test
    fun `une aventure du dossier s'ouvre aussi quand les podcasts sont activés`() = runBlocking {
        saveFeedIfValid(feed, File(temp.root, "odyssees.xml"))
        val adventure = LoadedAdventure(null, emptyMap(), null)
        val folders = object : FolderNavigableRepository {
            override suspend fun navigateInto(folder: StoryItem) = Unit
            override suspend fun navigateBack() = Unit
            override fun canNavigateBack() = false
            override suspend fun adventure(folder: StoryItem) = adventure
        }
        val repository = PodcastRepository(stories, folders, temp.root) { listOf(odyssees) }
        val podcast = repository.list().last()

        assertSame(adventure, repository.adventure(StoryItem("content://a", "Aventure", "", isFolder = true)))
        assertNull(repository.adventure(podcast))
    }

    @Test
    fun `entre dans un podcast et en revient`() = runBlocking {
        saveFeedIfValid(feed, File(temp.root, "odyssees.xml"))
        val repository = repository()

        val root = repository.list()
        assertEquals(listOf("Histoire", "Oli"), root.map { it.title })

        repository.navigateInto(root[1])
        assertTrue(repository.canNavigateBack())
        val episode = repository.list().single()
        assertEquals("https://example.org/1.m4a", repository.resolvePlayableUri(episode))

        repository.navigateBack()
        assertFalse(repository.canNavigateBack())
        assertEquals(root, repository.list())
        assertEquals("résolu:s", repository.resolvePlayableUri(story))
    }

    @Test
    fun `les épisodes d'une série se rangent dans un sous-dossier, les autres restent en vrac`() = runBlocking {
        // Du plus récent au plus ancien, comme le flux trié.
        val titles = listOf("Seul", "Foot : Pelé", "Louvre 2/2 : La suite", "Foot : Mbappé", "Louvre 1/2 : Le début", "Unique : un")
        val items = titles.mapIndexed { i, title ->
            "<item><title>$title</title><guid>g$i</guid><enclosure url=\"https://example.org/$i.m4a\"/></item>"
        }.joinToString("")
        saveFeedIfValid("<rss><channel><title>Oli</title>$items</channel></rss>", File(temp.root, "odyssees.xml"))
        val repository = repository()
        repository.navigateInto(repository.list()[1])

        val podcast = repository.list()
        assertEquals(listOf("Seul", "Foot", "Louvre", "Unique : un"), podcast.map { it.title })
        assertEquals(listOf("podcast:odyssees:g1", "podcast:odyssees:g3"), podcast[1].episodeIds)
        assertEquals(titles, repository.searchable().map { it.title })

        repository.navigateInto(podcast[2])
        // Une série numérotée se lit dans l'ordre.
        assertEquals(listOf("Louvre 1/2 : Le début", "Louvre 2/2 : La suite"), repository.list().map { it.title })
        assertEquals("podcast:odyssees:g4", repository.list().first().id)
        assertEquals(repository.list(), repository.searchable())
        assertEquals(listOf("podcast:odyssees:g4", "podcast:odyssees:g2"), repository.trackIds(podcast[2]))

        repository.navigateBack()
        assertTrue(repository.canNavigateBack())
        assertEquals(podcast, repository.list())
        repository.navigateBack()
        assertFalse(repository.canNavigateBack())
    }

    @Test
    fun `un téléchargement incomplet, sans taille ou sans place ne laisse rien`() {
        val file = File(temp.root, "e.audio")
        val free = 1L shl 40

        for (announced in listOf(10L, 3L, -1L, 1L shl 30)) {
            assertThrows(IOException::class.java) {
                saveEpisode("abcde".byteInputStream(), announced, file, free) {}
            }
        }
        assertThrows(NotEnoughSpaceException::class.java) {
            saveEpisode("abcde".byteInputStream(), 5, file, 1000) {}
        }
        assertEquals(emptyList<String>(), temp.root.list()!!.toList())

        saveEpisode("abcde".byteInputStream(), 5, file, free) {}
        assertEquals("abcde", file.readText())
        assertEquals(listOf("e.audio"), temp.root.list()!!.toList())
    }

    @Test
    fun `un épisode présent se lit depuis le téléphone, la purge suit le flux`() = runBlocking {
        saveFeedIfValid(feed, File(temp.root, "odyssees.xml"))
        val kept = episodeFile(temp.root, "odyssees", "g1")
        val gone = episodeFile(temp.root, "odyssees", "ancien")
        kept.parentFile!!.mkdirs()
        kept.writeText("a")
        gone.writeText("b")
        val repository = repository()
        repository.navigateInto(repository.list()[1])

        val episode = repository.list().single()
        assertEquals(true, episode.isDownloaded)
        assertEquals(kept.toURI().toString(), repository.resolvePlayableUri(episode))

        purgeEpisodes(temp.root, "odyssees", parsePodcastFeed(feed)!!)
        assertTrue(kept.exists())
        assertFalse(gone.exists())
    }

    @Test
    fun `episodesSize additionne les fichiers de l'émission, 0 sans dossier`() {
        assertEquals(0L, episodesSize(temp.root, "odyssees"))

        val episode = episodeFile(temp.root, "odyssees", "g1")
        episode.parentFile!!.mkdirs()
        episode.writeText("abcde")
        File(episode.path + ".part").writeText("xy")
        episodeFile(temp.root, "frissons", "g1").apply { parentFile!!.mkdirs(); writeText("autre") }

        assertEquals(7L, episodesSize(temp.root, "odyssees"))
    }

    @Test
    fun `freeEpisodes efface les épisodes et les part de l'émission, pas le reste`() {
        val feedFile = File(temp.root, "odyssees.xml")
        saveFeedIfValid(feed, feedFile)
        val episode = episodeFile(temp.root, "odyssees", "g1")
        episode.parentFile!!.mkdirs()
        episode.writeText("abcde")
        val part = File(episode.path + ".part").apply { writeText("xy") }
        val other = episodeFile(temp.root, "frissons", "g1").apply { parentFile!!.mkdirs(); writeText("autre") }

        freeEpisodes(temp.root, "odyssees")

        assertFalse(episode.exists())
        assertFalse(part.exists())
        assertTrue(other.exists())
        assertTrue(feedFile.exists())
        assertEquals(0L, episodesSize(temp.root, "odyssees"))
        freeEpisodes(temp.root, "inconnue")  // sans dossier : rien ne casse
    }
}

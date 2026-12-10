package com.aroli.storybox.data

import java.io.StringReader
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.w3c.dom.Element
import org.xml.sax.InputSource

data class PodcastFeed(val title: String, val imageUrl: String?, val episodes: List<PodcastEpisode>)

data class PodcastEpisode(
    val guid: String,
    val title: String,
    val audioUrl: String,
    val imageUrl: String?,
    val publishedAt: Long,
    val durationSeconds: Long? = null,
)

/** Lit un flux RSS venu d'internet. Renvoie null s'il est refusé ou illisible. */
fun parsePodcastFeed(xml: String): PodcastFeed? {
    // Refus fait ici et pas par le parseur : celui d'Android rejette les réglages
    // de durcissement que la JVM des tests accepte.
    if (xml.contains("<!DOCTYPE", ignoreCase = true)) return null
    return try {
        val source = InputSource(StringReader(xml.removePrefix("\uFEFF")))
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(source)
        val channel = document.documentElement.child("channel") ?: return null
        PodcastFeed(
            title = channel.text("title").orEmpty(),
            imageUrl = httpsOnly(channel.child("image")?.text("url"))
                ?: httpsOnly(channel.child("itunes:image")?.getAttribute("href")),
            episodes = channel.children("item")
                .mapNotNull(::parseEpisode)
                .sortedByDescending { it.publishedAt },
        )
    } catch (e: Exception) {
        null
    } catch (e: StackOverflowError) {
        // XML très imbriqué : la lecture du texte est récursive.
        null
    } catch (e: OutOfMemoryError) {
        // Flux trop gros : un plantage de l'accueil reviendrait à chaque démarrage.
        null
    }
}

private fun parseEpisode(item: Element): PodcastEpisode? {
    val audioUrl = httpsOnly(item.child("enclosure")?.getAttribute("url")) ?: return null
    return PodcastEpisode(
        guid = item.text("guid") ?: audioUrl,
        title = item.text("title").orEmpty(),
        audioUrl = audioUrl,
        imageUrl = httpsOnly(item.child("itunes:image")?.getAttribute("href")),
        publishedAt = item.text("pubDate")?.let(::parseDate) ?: 0L,
        durationSeconds = item.text("itunes:duration")?.let(::parseDuration),
    )
}

// ExoPlayer et Coil ouvrent aussi file:, content: et data:, d'où la liste blanche.
private fun httpsOnly(url: String?): String? =
    url?.trim()?.takeIf { it.toHttpUrlOrNull()?.isHttps == true }

private fun parseDate(value: String): Long? = runCatching {
    ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
}.getOrNull()

// itunes:duration s'écrit « 00:08:05 », « 08:05 » ou en secondes.
private fun parseDuration(value: String): Long? {
    val parts = value.split(":").map { it.toLongOrNull() ?: return null }
    if (parts.size > 3 || parts.any { it !in 0..359_999 }) return null
    return parts.fold(0L) { total, part -> total * 60 + part }.takeIf { it > 0 }
}

private fun Element.children(name: String): List<Element> =
    (0 until childNodes.length)
        .map { childNodes.item(it) }
        .filterIsInstance<Element>()
        .filter { it.tagName == name }

private fun Element.child(name: String): Element? = children(name).firstOrNull()

private fun Element.text(name: String): String? =
    child(name)?.textContent?.trim()?.takeIf { it.isNotEmpty() }

package com.aroli.storybox.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.Objects

/** Default parent PIN (changeable in Parent Settings, not meant as real security - just a kid-proof gate). */
const val DEFAULT_PARENT_CODE = "000000"

/** Backup security code in case user loses their PIN (can be used to access parent menu). */
const val BACKUP_PARENT_CODE = "568749"

private val Context.dataStore by preferencesDataStore(name = "aroli_settings")

enum class ContentMode { LOCAL, WEB }

/**
 * DataStore-backed app settings: content mode, persisted local folder URI, and the
 * last-played story index (reboot-persisted bookmark).
 */
class AppSettings(private val context: Context) {

    private object Keys {
        val MODE = stringPreferencesKey("content_mode")
        val FOLDER_URI = stringPreferencesKey("folder_uri")
        val CONTENT_URL = stringPreferencesKey("content_url")  // Web mode story source
        val LAST_INDEX = intPreferencesKey("last_index")
        val USER_AGE = intPreferencesKey("user_age")
        val PARENT_CODE = stringPreferencesKey("parent_code")
        val STORY_LANGUAGE = stringPreferencesKey("story_language")  // ISO 639-1 code: "fr", "en", etc.
        val SLEEP_TIMEOUT_MINUTES = intPreferencesKey("sleep_timeout_minutes")  // Auto-sleep timeout in minutes (default 10)
        val SHOW_BATTERY_PERCENTAGE = booleanPreferencesKey("show_battery_percentage")  // Show/hide battery percentage (default true)
        val SHOW_PRESENTATION = booleanPreferencesKey("show_presentation")  // Présentation au prochain lancement (défaut true)
        val NIGHT_MODE_ENABLED = booleanPreferencesKey("night_mode_enabled")  // Enable/disable night mode (default false)
        val NIGHT_MODE_START = stringPreferencesKey("night_mode_start")  // Night mode start time (default "21:00")
        val NIGHT_MODE_END = stringPreferencesKey("night_mode_end")  // Night mode end time (default "07:00")
        val LISTENING_HOURS = stringPreferencesKey("listening_hours")  // Voir ListeningHours.encode
        val SHOW_TIME_DISPLAY = booleanPreferencesKey("show_time_display")  // Show/hide time display (default true)
        val MAX_VOLUME_PERCENT = intPreferencesKey("max_volume_percent")  // Parental volume cap, 0-100 (default 100 = no cap)
        val DAILY_LIMIT_MINUTES = intPreferencesKey("daily_limit_minutes")  // 0 = unlimited
        val LISTENED_DATE = stringPreferencesKey("listened_date")
        val LISTENED_MS = longPreferencesKey("listened_ms")
        val HIDDEN_PODCASTS = stringSetPreferencesKey("hidden_podcasts")  // Lu une fois, pour la migration vers BORROWED_PODCASTS
        val BORROWED_PODCASTS = stringSetPreferencesKey("borrowed_podcasts")  // Adresses ; absent : pas encore migré
        val CONTENT_FILTER = stringPreferencesKey("content_filter")  // Absent : tout afficher
        val PODCASTS_ENABLED = booleanPreferencesKey("podcasts_enabled")  // Off by default
        val READ_CHAPTERS = stringSetPreferencesKey("read_chapters")
        val KOOFR_EMAIL = stringPreferencesKey("koofr_email")
        // En clair dans l'espace privé de l'appli (ADR 001) ; allowBackup="false" l'y retient.
        val KOOFR_PASSWORD = stringPreferencesKey("koofr_password")
        val SELECTED_STORY_IDS = stringSetPreferencesKey("selected_story_ids")  // Web mode: parent-picked subset. Key absent = not configured yet (show all).
    }

    val mode: Flow<ContentMode> = context.dataStore.data.map { prefs ->
        prefs[Keys.MODE]?.let { runCatching { ContentMode.valueOf(it) }.getOrNull() } ?: ContentMode.LOCAL
    }

    /** Chapitres de livres écoutés jusqu'au bout. */
    val readChapters: Flow<Set<String>> = context.dataStore.data.map { it[Keys.READ_CHAPTERS].orEmpty() }

    suspend fun markRead(chapterId: String) {
        context.dataStore.edit { it[Keys.READ_CHAPTERS] = it[Keys.READ_CHAPTERS].orEmpty() + chapterId }
    }

    val folderUri: Flow<String?> = context.dataStore.data.map { it[Keys.FOLDER_URI] }

    val contentUrl: Flow<String> = context.dataStore.data.map { it[Keys.CONTENT_URL] ?: DEFAULT_CONTENT_URL }

    val userAge: Flow<Int?> = context.dataStore.data.map { it[Keys.USER_AGE] }

    val parentCode: Flow<String> = context.dataStore.data.map { it[Keys.PARENT_CODE] ?: DEFAULT_PARENT_CODE }

    val storyLanguage: Flow<String> = context.dataStore.data.map { it[Keys.STORY_LANGUAGE] ?: "fr" }  // Default to French

    val sleepTimeoutMinutes: Flow<Int> = context.dataStore.data.map { it[Keys.SLEEP_TIMEOUT_MINUTES] ?: 10 }  // Default to 10 minutes

    val showBatteryPercentage: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_BATTERY_PERCENTAGE] ?: true }  // Default to true

    val showPresentation: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_PRESENTATION] ?: true }  // Une boîte neuve la montre

    /** Les anciennes clés du mode nuit ne servent plus qu'à la reprise. */
    val listeningHours: Flow<ListeningHours> = context.dataStore.data.map {
        resolveListeningHours(
            it[Keys.LISTENING_HOURS],
            it[Keys.NIGHT_MODE_ENABLED] ?: false,
            it[Keys.NIGHT_MODE_START] ?: "21:00",
            it[Keys.NIGHT_MODE_END] ?: "07:00",
        )
    }

    val showTimeDisplay: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_TIME_DISPLAY] ?: true }  // Default to true

    val maxVolumePercent: Flow<Int> = context.dataStore.data.map { it[Keys.MAX_VOLUME_PERCENT] ?: 100 }  // Default to 100 (no cap)

    // Null = parent hasn't configured a selection yet - treat as "show all" (backward compatible default).
    val selectedStoryIds: Flow<Set<String>?> = context.dataStore.data.map { it[Keys.SELECTED_STORY_IDS] }

    val podcastsEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.PODCASTS_ENABLED] ?: false }

    val contentFilter: Flow<ContentFilter?> = context.dataStore.data.map { prefs ->
        ContentFilter.entries.firstOrNull { it.name == prefs[Keys.CONTENT_FILTER] }
    }

    suspend fun setContentFilter(filter: ContentFilter?) {
        context.dataStore.edit {
            if (filter != null) it[Keys.CONTENT_FILTER] = filter.name else it.remove(Keys.CONTENT_FILTER)
        }
    }

    val dailyLimitMinutes: Flow<Int> = context.dataStore.data.map { it[Keys.DAILY_LIMIT_MINUTES] ?: 0 }

    /** Date et temps écouté, tels qu'enregistrés : à lire avec [listenedToday]. */
    val listening: Flow<Pair<String?, Long>> = context.dataStore.data.map { it[Keys.LISTENED_DATE] to (it[Keys.LISTENED_MS] ?: 0L) }

    suspend fun setDailyLimitMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DAILY_LIMIT_MINUTES] = minutes }
    }

    /** Positions de toutes les pistes commencées, pour les afficher sur leurs cartes. */
    val positions: Flow<Map<String, Long>> = context.dataStore.data.map { prefs ->
        prefs.asMap().entries.filter { it.key.name.startsWith("position_") }
            .associate { it.key.name.removePrefix("position_") to it.value as Long }
    }

    // ponytail: une clé par histoire commencée, jamais purgée pour les épisodes disparus.
    suspend fun position(storyId: String): Long =
        context.dataStore.data.first()[longPreferencesKey("position_$storyId")] ?: 0L

    suspend fun setPosition(storyId: String, ms: Long) {
        context.dataStore.edit {
            val key = longPreferencesKey("position_$storyId")
            if (ms > 0) it[key] = ms else it.remove(key)
        }
    }

    suspend fun unmarkRead(ids: Collection<String>) {
        context.dataStore.edit { it[Keys.READ_CHAPTERS] = it[Keys.READ_CHAPTERS].orEmpty() - ids.toSet() }
    }

    /** Reprendre un livre ou un podcast du début : positions, marque-page et coches « lu ». */
    suspend fun resetProgress(folderId: String, trackIds: List<String>) {
        context.dataStore.edit { prefs ->
            trackIds.forEach { prefs.remove(longPreferencesKey("position_$it")) }
            prefs.remove(stringPreferencesKey("bookmark_$folderId"))
            prefs[Keys.READ_CHAPTERS] = prefs[Keys.READ_CHAPTERS].orEmpty() - trackIds.toSet() - folderId
        }
    }

    /** Marque-page d'un livre : le chapitre où l'enfant en était. */
    suspend fun bookmark(bookId: String): String? =
        context.dataStore.data.first()[stringPreferencesKey("bookmark_$bookId")]

    suspend fun setBookmark(bookId: String, chapterId: String?) {
        context.dataStore.edit {
            val key = stringPreferencesKey("bookmark_$bookId")
            if (chapterId != null) it[key] = chapterId else it.remove(key)
        }
    }

    suspend fun addListening(today: String, ms: Long) {
        context.dataStore.edit {
            it[Keys.LISTENED_MS] = listenedToday(it[Keys.LISTENED_DATE], it[Keys.LISTENED_MS] ?: 0L, today) + ms
            it[Keys.LISTENED_DATE] = today
        }
    }

    /** On mémorise les décochés : un podcast ajouté plus tard s'affiche d'office. */
    val hiddenPodcasts: Flow<Set<String>> = context.dataStore.data.map { it[Keys.HIDDEN_PODCASTS].orEmpty() }

    suspend fun setPodcastShown(id: String, shown: Boolean) {
        context.dataStore.edit {
            val hidden = it[Keys.HIDDEN_PODCASTS].orEmpty()
            it[Keys.HIDDEN_PODCASTS] = if (shown) hidden - id else hidden + id
        }
    }

    /** `null` tant que rien n'est enregistré : la migration se fait à la lecture (voir `borrowedSources`). */
    val borrowedPodcasts: Flow<Set<String>?> = context.dataStore.data.map { it[Keys.BORROWED_PODCASTS] }

    suspend fun setBorrowedPodcasts(urls: Set<String>) {
        context.dataStore.edit { it[Keys.BORROWED_PODCASTS] = urls }
    }

    suspend fun setPodcastsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PODCASTS_ENABLED] = enabled }
    }

    suspend fun setMode(mode: ContentMode) {
        context.dataStore.edit { it[Keys.MODE] = mode.name }
    }

    suspend fun setFolderUri(uri: String) {
        context.dataStore.edit { it[Keys.FOLDER_URI] = uri }
    }

    /** Switches story source: the cache and the story selection belong to the previous one. */
    suspend fun setContentUrl(url: String) {
        clearCache()
        context.dataStore.edit {
            it[Keys.CONTENT_URL] = url
            it.remove(Keys.SELECTED_STORY_IDS)
        }
    }

    val lastIndex: Flow<Int> = context.dataStore.data.map { it[Keys.LAST_INDEX] ?: 0 }

    suspend fun setLastIndex(index: Int) {
        context.dataStore.edit { it[Keys.LAST_INDEX] = index }
    }

    suspend fun setUserAge(age: Int?) {
        context.dataStore.edit {
            if (age == null) it.remove(Keys.USER_AGE) else it[Keys.USER_AGE] = age
        }
    }

    suspend fun setParentCode(code: String) {
        context.dataStore.edit { it[Keys.PARENT_CODE] = code }
    }

    suspend fun setStoryLanguage(language: String) {
        context.dataStore.edit { it[Keys.STORY_LANGUAGE] = language }
    }

    suspend fun setSleepTimeoutMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.SLEEP_TIMEOUT_MINUTES] = minutes }
    }

    suspend fun setShowBatteryPercentage(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_BATTERY_PERCENTAGE] = show }
    }

    suspend fun setShowPresentation(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_PRESENTATION] = show }
    }

    suspend fun setListeningHours(hours: ListeningHours) {
        if (!hours.days.all(::isValidDay)) return
        context.dataStore.edit { it[Keys.LISTENING_HOURS] = hours.encode() }
    }

    suspend fun setShowTimeDisplay(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_TIME_DISPLAY] = show }
    }

    suspend fun setMaxVolumePercent(percent: Int) {
        context.dataStore.edit { it[Keys.MAX_VOLUME_PERCENT] = percent.coerceIn(0, 100) }
    }

    suspend fun setSelectedStoryIds(ids: Set<String>) {
        context.dataStore.edit { it[Keys.SELECTED_STORY_IDS] = ids }
    }

    val libraryEmail: Flow<String> = context.dataStore.data.map { it[Keys.KOOFR_EMAIL].orEmpty() }

    val libraryConfigured: Flow<Boolean> = context.dataStore.data.map {
        !it[Keys.KOOFR_EMAIL].isNullOrEmpty() && !it[Keys.KOOFR_PASSWORD].isNullOrEmpty()
    }

    /** Change avec le dossier ou le compte : un téléchargement en cours n'est alors plus le bon. */
    val libraryTarget: Flow<Int> = context.dataStore.data.map {
        Objects.hash(it[Keys.FOLDER_URI], it[Keys.KOOFR_EMAIL], it[Keys.KOOFR_PASSWORD])
    }.distinctUntilChanged()

    suspend fun libraryCredentials(): LibraryCredentials? {
        val prefs = context.dataStore.data.first()
        val email = prefs[Keys.KOOFR_EMAIL]?.takeIf { it.isNotEmpty() } ?: return null
        val password = prefs[Keys.KOOFR_PASSWORD]?.takeIf { it.isNotEmpty() } ?: return null
        return LibraryCredentials(email, password)
    }

    /** Mot de passe vide : celui déjà enregistré est conservé. */
    suspend fun setLibraryAccount(email: String, password: String) {
        context.dataStore.edit {
            it[Keys.KOOFR_EMAIL] = email.trim()
            if (password.isNotBlank()) it[Keys.KOOFR_PASSWORD] = password.trim()
        }
    }

    /** Clears the on-disk manifest + downloaded-audio cache used by GitHubContentRepository. */
    fun clearCache() {
        File(context.cacheDir, "audio").deleteRecursively()
        File(context.cacheDir, "manifest.json").delete()
    }
}

package com.elianiva.jisholens.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class AppTheme {
    SYSTEM,
    LIGHT,
    DARK;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }

    val label: String
        get() = when (this) {
            SYSTEM -> "System"
            LIGHT -> "Light"
            DARK -> "Dark"
        }
}

/** The app's color, after a Project Sekai unit. The app shows only the color: [label] names it for screen readers. */
enum class UnitColor(val label: String) {
    VIRTUAL_SINGER("Soda"),
    LEO_NEED("Blueberry"),
    MORE_MORE_JUMP("Melon"),
    VIVID_BAD_SQUAD("Strawberry"),
    WONDERLANDS_SHOWTIME("Orange"),
    NIGHTCORD("Grape"),
}

/** How large the page is when the OCR looks for lines of text. Half finds them in about a third of the time. */
enum class TextDetection(val scale: Float, val label: String) {
    HALF(0.5f, "Fast"),
    FULL(1f, "Fine"),
}

data class Settings(
    val theme: AppTheme = AppTheme.SYSTEM,
    val fullTextSearch: Boolean = false,
    val dynamicColor: Boolean = false,
    val unitColor: UnitColor = UnitColor.VIRTUAL_SINGER,
    val onboardingComplete: Boolean = false,
    val textDetection: TextDetection = TextDetection.HALF,
    /** The AnkiDroid deck new cards go to, or null for the app's own. */
    val ankiDeck: Long? = null,
)

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore

    val settings: Flow<Settings> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { preferences ->
            Settings(
                theme = runCatching {
                    AppTheme.valueOf(preferences[THEME].orEmpty())
                }.getOrDefault(AppTheme.SYSTEM),
                fullTextSearch = preferences[FULL_TEXT] ?: false,
                dynamicColor = preferences[DYNAMIC_COLOR] ?: false,
                unitColor = runCatching {
                    UnitColor.valueOf(preferences[UNIT_COLOR].orEmpty())
                }.getOrDefault(UnitColor.VIRTUAL_SINGER),
                onboardingComplete = preferences[ONBOARDING] ?: false,
                textDetection = runCatching {
                    TextDetection.valueOf(preferences[TEXT_DETECTION].orEmpty())
                }.getOrDefault(TextDetection.HALF),
                ankiDeck = preferences[ANKI_DECK],
            )
        }
        // Recent searches and known words share this file, and neither is a setting.
        .distinctUntilChanged()

    suspend fun setTheme(theme: AppTheme) {
        dataStore.edit { it[THEME] = theme.name }
    }

    /**
     * Headwords the reader marked as known. Stored as one newline-joined string:
     * the set stays small, and one preferences key needs no migration.
     */
    val knownWords: Flow<Set<String>> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { preferences ->
            preferences[KNOWN_WORDS].orEmpty()
                .split('\n')
                .filter { it.isNotBlank() }
                .toSet()
        }
        .distinctUntilChanged()

    suspend fun setKnown(word: String, known: Boolean) {
        val clean = word.trim().replace('\n', ' ')
        if (clean.isEmpty()) return
        dataStore.edit { preferences ->
            val current = preferences[KNOWN_WORDS].orEmpty()
                .split('\n')
                .filter { it.isNotBlank() }
                .toMutableSet()
            if (known) current.add(clean) else current.remove(clean)
            preferences[KNOWN_WORDS] = current.joinToString("\n")
        }
    }

    /** Latest lookups first, without duplicates. */
    val recentSearches: Flow<List<String>> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { preferences -> preferences[RECENTS].orEmpty().split('\n').filter { it.isNotBlank() } }
        .distinctUntilChanged()

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim().replace('\n', ' ')
        if (clean.isEmpty()) return
        dataStore.edit { preferences ->
            val current = preferences[RECENTS].orEmpty().split('\n').filter { it.isNotBlank() }
            preferences[RECENTS] = (listOf(clean) + current.filter { it != clean })
                .take(MAX_RECENTS)
                .joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        dataStore.edit { it.remove(RECENTS) }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[DYNAMIC_COLOR] = enabled }
    }

    /** Picks a color, which also ends wallpaper colors: they would hide it. */
    suspend fun setUnitColor(unit: UnitColor) {
        dataStore.edit {
            it[UNIT_COLOR] = unit.name
            it[DYNAMIC_COLOR] = false
        }
    }

    suspend fun setFullTextSearch(enabled: Boolean) {
        dataStore.edit { it[FULL_TEXT] = enabled }
    }

    suspend fun setTextDetection(detection: TextDetection) {
        dataStore.edit { it[TEXT_DETECTION] = detection.name }
    }

    suspend fun setAnkiDeck(id: Long?) {
        dataStore.edit { if (id == null) it.remove(ANKI_DECK) else it[ANKI_DECK] = id }
    }

    suspend fun setOnboardingComplete(complete: Boolean) {
        dataStore.edit { it[ONBOARDING] = complete }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val FULL_TEXT = booleanPreferencesKey("full_text_search")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val UNIT_COLOR = stringPreferencesKey("unit_color")
        val RECENTS = stringPreferencesKey("recent_searches")
        const val MAX_RECENTS = 12
        val ONBOARDING = booleanPreferencesKey("onboarding_complete")
        val KNOWN_WORDS = stringPreferencesKey("known_words")
        val ANKI_DECK = longPreferencesKey("anki_deck")
        val TEXT_DETECTION = stringPreferencesKey("text_detection")
    }
}

private val LEGACY_LOOKUPS = stringPreferencesKey("lookups")

internal suspend fun Context.hasLegacyLookups(): Boolean = LEGACY_LOOKUPS in settingsDataStore.data.first()

/** Each word and when it was looked up, newest first, from one `millis<TAB>word` per line. */
internal suspend fun Context.legacyLookups(): List<Pair<String, Long>> =
    settingsDataStore.data.first()[LEGACY_LOOKUPS].orEmpty().lineSequence().mapNotNull { line ->
        val at = line.substringBefore('\t', "").toLongOrNull() ?: return@mapNotNull null
        line.substringAfter('\t').takeIf { it.isNotBlank() }?.let { it to at }
    }.toList()

internal suspend fun Context.removeLegacyLookups() {
    settingsDataStore.edit { it.remove(LEGACY_LOOKUPS) }
}

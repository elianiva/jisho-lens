package com.elianiva.jisholens.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.elianiva.jisholens.domain.Lookup
import com.elianiva.jisholens.domain.MAX_LOOKUPS
import com.elianiva.jisholens.domain.adding
import com.elianiva.jisholens.domain.decodeLookups
import com.elianiva.jisholens.domain.encodeLookups
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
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

/** The Project Sekai unit whose image color tints the accent and the paper. */
enum class UnitColor(val label: String) {
    VIRTUAL_SINGER("Virtual Singer"),
    LEO_NEED("Leo/need"),
    MORE_MORE_JUMP("MORE MORE JUMP!"),
    VIVID_BAD_SQUAD("Vivid BAD SQUAD"),
    WONDERLANDS_SHOWTIME("Wonderlands×Showtime"),
    NIGHTCORD("25-ji, Nightcord de."),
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
            )
        }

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

    /** The last [MAX_LOOKUPS] words looked up anywhere in the app, newest first. */
    val lookups: Flow<List<Lookup>> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { preferences -> decodeLookups(preferences[LOOKUPS].orEmpty()) }

    suspend fun recordLookup(expression: String, now: Long = System.currentTimeMillis()) {
        dataStore.edit { preferences ->
            val history = decodeLookups(preferences[LOOKUPS].orEmpty()).adding(expression, now)
            preferences[LOOKUPS] = encodeLookups(history)
        }
    }

    suspend fun clearRecentSearches() {
        dataStore.edit { it.remove(RECENTS) }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[DYNAMIC_COLOR] = enabled }
    }

    suspend fun setUnitColor(unit: UnitColor) {
        dataStore.edit { it[UNIT_COLOR] = unit.name }
    }

    suspend fun setFullTextSearch(enabled: Boolean) {
        dataStore.edit { it[FULL_TEXT] = enabled }
    }

    suspend fun setTextDetection(detection: TextDetection) {
        dataStore.edit { it[TEXT_DETECTION] = detection.name }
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
        val LOOKUPS = stringPreferencesKey("lookups")
        val TEXT_DETECTION = stringPreferencesKey("text_detection")
    }
}

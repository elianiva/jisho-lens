package com.elianiva.jisholens.data

import android.content.Context
import android.util.Log
import com.elianiva.jisholens.dictionary.DictionaryRecord
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.lookupLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Outlives every screen, for work that must finish once it starts. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database = DictionaryDatabase(appContext)
    val repository = DictionaryRepository(database)
    val settings = SettingsRepository(appContext)
    val notes = NotesRepository(appContext)
    val history = HistoryRepository(appContext, settings)
    val anki = AnkiDroid(appContext)
    val importController = ImportController()
    val ocr = OcrEngine(appContext, settings)
    val headwordFont = HeadwordFont(appContext)
    val components = ComponentManager(listOf(headwordFont), scope)

    /** Null until the first read, so no screen says there is no dictionary before it knows. */
    val dictionaries = MutableStateFlow<List<DictionaryRecord>?>(null)

    /**
     * Common words around the reader's level that are neither known nor looked up yet, shared by
     * the home and search pages. Empty while no frequency dictionary is on.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val commonWords: StateFlow<List<Entry>> =
        combine(settings.knownWords, history.words, dictionaries) { known, words, _ -> known to words }
            .mapLatest { (known, words) ->
                val met = words.mapTo(HashSet(known)) { it.expression }
                repository.commonWords(met, from = lookupLevel(words), limit = COMMON_WORDS)
            }
            // The list is a suggestion; a dictionary that cannot be read shows its error on a search.
            .catch { emit(emptyList()) }
            .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Saved notes, keyed by headword, so every entry card can show its own. */
    val savedNotes: StateFlow<Map<String, String>> =
        notes.notes.stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun saveNote(expression: String, note: String) {
        scope.launch { notes.setNote(expression, note) }
    }

    init {
        // Any activity can be the first one in a process: the app, the lens, or a lookup of
        // text selected in another app.
        scope.launch { refreshDictionaries() }
        // Every part the app needs but does not ship downloads now, in the background,
        // while the reader is still on the first screen.
        components.start()
        // A database from before version 2 keeps glossaries in 4 MiB blocks, and a scan
        // inflated dozens of them at once until the app ran out of memory. One from before
        // version 3 has no part-of-speech or frequency columns.
        scope.launch {
            runCatching { repository.upgradeDatabase() }
                .onFailure { Log.e("JishoLens", "The database could not be upgraded", it) }
        }
        scope.launch(Dispatchers.IO) { deleteOldScans() }
    }

    /** Deletes the photos of earlier scans. Android can bring back a recent scan screen, so a day's worth stays. */
    private fun deleteOldScans() {
        val yesterday = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        File(appContext.cacheDir, "scans").listFiles()?.forEach { if (it.lastModified() < yesterday) it.delete() }
    }

    private val warmed = AtomicBoolean(false)

    /**
     * Loads the OCR model and opens the dictionary and the tokenizer once per process, when the
     * assistant service starts or the gesture is made, so the first lens reads as fast as the rest.
     */
    fun warmUpLens() {
        if (!warmed.compareAndSet(false, true)) return
        scope.launch {
            launch { ocr.warmUp() }
            runCatching { repository.scanAt("日本語を読む", 0) }
        }
    }

    suspend fun refreshDictionaries() {
        runCatching { repository.dictionaries() }
            .onSuccess { dictionaries.value = it }
            .onFailure { error ->
                Log.e("JishoLens", "The dictionaries could not be listed", error)
                dictionaries.compareAndSet(null, emptyList())
            }
    }

    private companion object {
        const val COMMON_WORDS = 10
    }
}

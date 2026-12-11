package com.elianiva.jisholens.data

import android.content.Context
import com.elianiva.jisholens.dictionary.DictionaryRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database = DictionaryDatabase(appContext)
    val repository = DictionaryRepository(database)
    val settings = SettingsRepository(appContext)
    val notes = NotesRepository(appContext)
    val importController = ImportController()
    val ocr = OcrEngine(appContext, settings)
    val headwordFont = HeadwordFont(appContext)
    val components = ComponentManager(listOf(headwordFont), scope)

    val dictionaries = MutableStateFlow<List<DictionaryRecord>>(emptyList())

    init {
        // Every part the app needs but does not ship downloads now, in the background,
        // while the reader is still on the first screen.
        components.start()
        // A database from before version 2 keeps glossaries in 4 MiB blocks, and a scan
        // inflated dozens of them at once until the app ran out of memory. One from before
        // version 3 has no part-of-speech or frequency columns.
        scope.launch { runCatching { repository.upgradeDatabase() } }
    }

    private val warmed = AtomicBoolean(false)

    /**
     * Loads the OCR model and opens the dictionary and the tokenizer once per process, when
     * screen sharing starts, so the first lens of a session reads as fast as the rest.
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
    }

    fun fileSize(): Long = database.fileSize()
}

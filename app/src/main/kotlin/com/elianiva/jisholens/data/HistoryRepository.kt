package com.elianiva.jisholens.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.domain.WordMemory
import com.elianiva.jisholens.domain.isLearned
import com.elianiva.jisholens.domain.lookedUp
import com.elianiva.jisholens.domain.recalled
import com.elianiva.jisholens.domain.wordKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

private object MemorySerializer : Serializer<List<WordMemory>> {
    private val json = Json { ignoreUnknownKeys = true }
    private val format = ListSerializer(WordMemory.serializer())

    override val defaultValue = emptyList<WordMemory>()

    override suspend fun readFrom(input: InputStream): List<WordMemory> = try {
        json.decodeFromString(format, input.readBytes().decodeToString())
    } catch (error: SerializationException) {
        throw CorruptionException("The lookup history could not be read", error)
    }

    override suspend fun writeTo(t: List<WordMemory>, output: OutputStream) {
        output.write(json.encodeToString(format, t).encodeToByteArray())
    }
}

/** Moves the plain list of words that versions up to 2.0.0-rc.16 kept in the settings. */
private class SettingsLookups(private val context: Context) : DataMigration<List<WordMemory>> {
    override suspend fun shouldMigrate(currentData: List<WordMemory>) = context.hasLegacyLookups()

    override suspend fun migrate(currentData: List<WordMemory>): List<WordMemory> {
        val seen = currentData.mapTo(HashSet()) { it.expression }
        val old = context.legacyLookups()
            .groupBy({ it.first }, { it.second })
            .filterKeys { it !in seen }
            // Without a gloss they cannot be asked for, only counted, until they are looked up again.
            .map { (word, times) -> WordMemory(expression = word, times = times, due = Long.MAX_VALUE) }
        return currentData + old
    }

    override suspend fun cleanUp() = context.removeLegacyLookups()
}

private val Context.historyDataStore: DataStore<List<WordMemory>> by dataStore(
    fileName = "history.json",
    serializer = MemorySerializer,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyList() },
    produceMigrations = { context -> listOf(SettingsLookups(context)) },
)

/** The words the reader looked up, with where each was met, most recent first. Kept on the device. */
class HistoryRepository(context: Context, private val settings: SettingsRepository) {
    private val dataStore = context.applicationContext.historyDataStore

    val words: Flow<List<WordMemory>> = dataStore.data.catch { error ->
        if (error is IOException) emit(emptyList()) else throw error
    }

    suspend fun record(entry: Entry, context: WordContext?, now: Long = System.currentTimeMillis()) {
        dataStore.updateData { it.lookedUp(entry, context, now) }
    }

    /** Files a recall. A word recalled across every gap becomes a known word. */
    suspend fun recall(word: WordMemory, remembered: Boolean, now: Long = System.currentTimeMillis()) {
        val result = word.recalled(remembered, now)
        update(word.key) { it.recalled(remembered, now) }
        if (result.isLearned) settings.setKnown(word.expression, true)
    }

    /** The word is in Anki, so Anki asks for it from now on. */
    suspend fun mined(entry: Entry) = update(wordKey(entry.expression, entry.reading)) { it.copy(mined = true) }

    suspend fun clear() {
        dataStore.updateData { emptyList() }
    }

    private suspend fun update(key: String, change: (WordMemory) -> WordMemory) {
        dataStore.updateData { words -> words.map { if (it.key == key) change(it) else it } }
    }
}

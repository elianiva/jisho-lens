package com.elianiva.jisholens.screen

import android.graphics.Bitmap
import android.graphics.Rect
import com.elianiva.jisholens.data.DictionaryRepository
import com.elianiva.jisholens.data.NotesRepository
import com.elianiva.jisholens.data.SettingsRepository
import com.elianiva.jisholens.domain.Coverage
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.ScanWord
import com.elianiva.jisholens.domain.headword
import com.elianiva.jisholens.domain.pageCoverage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Why the lens has nothing to show. Each one has a way forward. */
enum class LensMessage {
    /** No Japanese found on the page. */
    NoText,

    /** The app hides its window from screen sharing. */
    Protected,

    /** The screen could not be captured or read. */
    Failed,
}

data class LensUiState(
    val lines: List<LensLine> = emptyList(),
    val scanning: Boolean = true,
    val message: LensMessage? = null,
    val selectedLine: Int = -1,
    val candidates: List<ScanWord> = emptyList(),
    val selectedCandidate: Int = 0,
    val expanded: Boolean = false,
    val lookingUp: Boolean = false,
    val knownWords: Set<String> = emptySet(),
    /** Notes keyed by headword, so the selected entry can show and edit its own. */
    val notes: Map<String, String> = emptyMap(),
    /** True when the lens draws furigana and marks the words the reader does not know. */
    val study: Boolean = false,
    /** The dictionary words of each line, filled while study mode is on. */
    val lineWords: Map<Int, List<ScanWord>> = emptyMap(),
) {
    val line: LensLine? get() = lines.getOrNull(selectedLine)
    val word: ScanWord? get() = candidates.getOrNull(selectedCandidate)
    val entries: List<Entry> get() = word?.entries.orEmpty()

    /** How much of the page the reader already knows, counted once per headword. */
    val coverage: Coverage get() = pageCoverage(lineWords.values.flatten(), knownWords)

    /** The selected word's box on screen, for the highlight under the entry sheet. */
    val wordBox: Rect?
        get() {
            val word = word ?: return null
            return line?.wordRect(word.start, word.end)
        }
}

/**
 * Holds the lens over one frozen page: the lines recognition found, the word being looked
 * up, and the ten-minute idle stop. The page itself belongs to the caller, which hands a
 * new one to [read] on every rescan.
 */
class LensPresenter(
    private val repository: DictionaryRepository,
    private val settings: SettingsRepository,
    private val notes: NotesRepository,
    private val reader: LensPageReader,
    private val onDismiss: () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(LensUiState())
    val state: StateFlow<LensUiState> = _state.asStateFlow()

    private var readJob: Job? = null
    private var selectionJob: Job? = null
    private var studyJob: Job? = null
    private var idleJob: Job? = null
    private var selectionToken = 0

    init {
        scope.launch {
            settings.knownWords.collect { known -> _state.update { it.copy(knownWords = known) } }
        }
        scope.launch {
            notes.notes.collect { saved -> _state.update { it.copy(notes = saved) } }
        }
    }

    /** Clears the page while a new one is captured. */
    fun capturing() {
        touch()
        readJob?.cancel()
        clearSelection()
        _state.update { it.copy(lines = emptyList(), scanning = true, message = null, lineWords = emptyMap()) }
    }

    /** The capture failed, so there is no page to read. */
    fun failed() {
        readJob?.cancel()
        _state.update { it.copy(lines = emptyList(), scanning = false, message = LensMessage.Failed) }
    }

    fun close() {
        readJob?.cancel()
        selectionJob?.cancel()
        studyJob?.cancel()
        idleJob?.cancel()
        scope.cancel()
    }

    /**
     * Turns furigana and the unknown-word tint on or off. The screen has already been
     * read, so this only looks up the words in the lines it has; it never recognises text again.
     */
    fun toggleStudy() {
        touch()
        val on = !_state.value.study
        _state.update { it.copy(study = on, lineWords = if (on) it.lineWords else emptyMap()) }
        if (on) scanStudyLines() else studyJob?.cancel()
    }

    fun onTap(imageX: Float, imageY: Float) {
        touch()
        val lines = _state.value.lines
        val index = lensLineAt(lines, imageX, imageY)
        if (index < 0) {
            clearSelection()
            return
        }
        val line = lines[index]
        val offset = line.nearestWordOffset(line.characterAt(imageX, imageY))
        val token = ++selectionToken
        selectionJob?.cancel()
        _state.update {
            it.copy(
                selectedLine = index,
                candidates = emptyList(),
                selectedCandidate = 0,
                expanded = false,
                lookingUp = true,
            )
        }
        selectionJob = scope.launch {
            val words = try {
                repository.scanAt(line.text, offset)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            if (token != selectionToken) return@launch
            _state.update {
                it.copy(candidates = words, selectedCandidate = 0, lookingUp = false)
            }
            words.firstOrNull()?.entries?.firstOrNull()?.let { settings.recordLookup(it.expression) }
        }
    }

    fun selectCandidate(index: Int) {
        if (index !in _state.value.candidates.indices) return
        touch()
        _state.update { it.copy(selectedCandidate = index) }
    }

    fun clearSelection() {
        selectionToken++
        selectionJob?.cancel()
        _state.update {
            it.copy(
                selectedLine = -1,
                candidates = emptyList(),
                selectedCandidate = 0,
                expanded = false,
                lookingUp = false,
            )
        }
    }

    fun toggleKnown() {
        val expression = _state.value.word?.headword() ?: return
        touch()
        val known = expression in _state.value.knownWords
        scope.launch { settings.setKnown(expression, !known) }
    }

    fun saveNote(expression: String, note: String) {
        touch()
        scope.launch { notes.setNote(expression, note) }
    }

    fun expand() {
        if (_state.value.entries.isEmpty()) return
        touch()
        _state.update { it.copy(expanded = true) }
    }

    fun collapse() {
        touch()
        _state.update { it.copy(expanded = false) }
    }

    /** Reads [page] and shows its lines. */
    fun read(page: Bitmap) {
        touch()
        readJob?.cancel()
        selectionToken++
        _state.update {
            it.copy(
                scanning = true,
                message = null,
                selectedLine = -1,
                candidates = emptyList(),
                selectedCandidate = 0,
                expanded = false,
                lookingUp = false,
                lines = emptyList(),
            )
        }
        readJob = scope.launch {
            val reading = reader.read(page)
            _state.update {
                when (reading) {
                    is LensReading.Lines -> it.copy(lines = reading.lines, scanning = false, message = null)
                    LensReading.NoText -> it.copy(scanning = false, message = LensMessage.NoText)
                    LensReading.Protected -> it.copy(scanning = false, message = LensMessage.Protected)
                    LensReading.Failed -> it.copy(scanning = false, message = LensMessage.Failed)
                }
            }
            if (_state.value.study) scanStudyLines()
        }
    }

    private fun touch() {
        idleJob?.cancel()
        idleJob = scope.launch {
            delay(IDLE_TIMEOUT_MILLIS)
            onDismiss()
        }
    }

    /** Looks up every line on this page, so study mode can draw the whole page at once. */
    private fun scanStudyLines() {
        studyJob?.cancel()
        val lines = _state.value.lines
        if (lines.isEmpty()) return
        studyJob = scope.launch {
            val words = HashMap<Int, List<ScanWord>>()
            lines.forEachIndexed { index, line ->
                val found = try {
                    repository.scan(line.text)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
                if (found.isNotEmpty()) words[index] = found
            }
            if (_state.value.study) _state.update { it.copy(lineWords = words) }
        }
    }

    private companion object {
        const val IDLE_TIMEOUT_MILLIS = 10 * 60 * 1000L
    }
}

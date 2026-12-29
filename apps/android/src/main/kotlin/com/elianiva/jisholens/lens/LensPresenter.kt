package com.elianiva.jisholens.lens

import android.graphics.Bitmap
import android.graphics.Rect
import com.elianiva.jisholens.data.DictionaryRepository
import com.elianiva.jisholens.data.OcrBoxes
import com.elianiva.jisholens.data.HistoryRepository
import com.elianiva.jisholens.data.NotesRepository
import com.elianiva.jisholens.data.SettingsRepository
import com.elianiva.jisholens.data.orEmptyList
import com.elianiva.jisholens.domain.Coverage
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.ScanWord
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.domain.sentenceAround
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
import kotlin.math.abs

/** Why the lens has nothing to show. */
enum class LensMessage {
    /** No Japanese found on the page. */
    NoText,

    /** The app on screen hides its window from screenshots. */
    Protected,

    /** The reader kept the screen from the assistant, so Android sent no screenshot. */
    NoAccess,

    /** Recognition failed on the page. */
    Failed,

    /** The app may not use the camera. */
    CameraOff,

    /** The camera did not start. */
    NoCamera,
}

data class LensUiState(
    val lines: List<LensLine> = emptyList(),
    /** True while the OCR looks for lines, before any shows. */
    val scanning: Boolean = true,
    /** True while the text of [boxes] is still being read; [lines] holds what is read so far. */
    val reading: Boolean = false,
    /** Every line box on the page, shown while [reading]. */
    val boxes: List<Rect> = emptyList(),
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
    /** The sentence of the selected word after the live camera has turned away from it. */
    val lastContext: WordContext? = null,
) {
    val line: LensLine? get() = lines.getOrNull(selectedLine)
    val word: ScanWord? get() = candidates.getOrNull(selectedCandidate)
    val entries: List<Entry> get() = word?.entries.orEmpty()

    /** The sentence the selected word is in, for the card, the note, and speech. */
    val context: WordContext?
        get() = line?.let { line -> word?.let { sentenceAround(line.text, it.start, it.end) } } ?: lastContext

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
 * up, and the ten-minute idle stop. The page itself belongs to the caller, which hands it
 * to [read].
 */
class LensPresenter(
    private val repository: DictionaryRepository,
    private val settings: SettingsRepository,
    private val notes: NotesRepository,
    private val history: HistoryRepository,
    private val reader: LensPageReader,
    private val onDismiss: () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(LensUiState())
    val state: StateFlow<LensUiState> = _state.asStateFlow()

    private var selectionJob: Job? = null
    private var studyJob: Job? = null
    private var warmJob: Job? = null

    /** Lines already looked up in the background, so a tap on them reads from the caches. */
    private val warmed = HashSet<String>()
    private var idleJob: Job? = null
    private var selectionToken = 0
    private var pendingLine = -1
    private var pendingOffset = -1
    private var recordPending = false

    /** The page being read, to read a line first when a finger lands on it. */
    private var detected: OcrBoxes? = null

    /** A finger on a line whose text is not read yet; it selects once the line comes in. */
    private var pendingTap: PendingTap? = null

    /** Where the selected word is on the live camera's page, also while its line is not read. */
    private var liveWord: Rect? = null

    /** The words of the live camera's lines in study mode, by the text of the line. */
    private val liveWords = HashMap<String, List<ScanWord>>()

    /** Lines that came in during a lookup; they replace the lines once it settles. */
    private var waitingLines: List<LensLine>? = null

    init {
        scope.launch {
            settings.knownWords.collect { known -> _state.update { it.copy(knownWords = known) } }
        }
        scope.launch {
            notes.notes.collect { saved -> _state.update { it.copy(notes = saved) } }
        }
    }

    /** There is no page to read, for the reason [message] gives. */
    fun unavailable(message: LensMessage) {
        _state.update { it.copy(scanning = false, message = message) }
    }

    /** The camera is on its way, so nothing is wrong any more. */
    fun available() {
        touch()
        _state.update { it.copy(scanning = false, message = null) }
    }

    fun close() = scope.cancel()

    /**
     * Turns furigana and the unknown-word underline on or off. The screen has already been
     * read, so this only looks up the words in the lines it has; it never recognises text again.
     */
    fun toggleStudy() {
        touch()
        val on = !_state.value.study
        _state.update { it.copy(study = on, lineWords = if (on) it.lineWords else emptyMap()) }
        // While the page is still being read, the last lines start study mode.
        if (on && !_state.value.reading) scanStudyLines() else studyJob?.cancel()
    }

    fun onTap(imageX: Float, imageY: Float) = select(imageX, imageY, record = true)

    /**
     * A finger sliding across the page selects the word under it as it goes, like hovering
     * with a pop-up dictionary. Only the word it lifts on counts as a lookup.
     */
    fun onScrub(imageX: Float, imageY: Float) = select(imageX, imageY, record = false)

    /** The finger lifted: the word it ended on counts as a lookup. */
    fun onScrubEnd() {
        val word = _state.value.word
        if (_state.value.lookingUp || word == null) {
            recordPending = true
        } else {
            record(word)
        }
    }

    private fun select(imageX: Float, imageY: Float, record: Boolean) {
        touch()
        val current = _state.value
        val lines = current.lines
        val index = lensLineAt(lines, imageX, imageY)
        if (index < 0) {
            // A line not read yet is read next, and selects as soon as it comes in.
            val box = if (current.reading) current.boxes.indexOfFirst { it.contains(imageX.toInt(), imageY.toInt()) } else -1
            if (box >= 0) {
                pendingTap = PendingTap(imageX, imageY, record)
                detected?.prioritize(box)
            } else if (record) {
                clearSelection()
            }
            return
        }
        pendingTap = null
        val line = lines[index]
        val offset = line.nearestWordOffset(line.characterAt(imageX, imageY))
        // A finger still on the selected word, or on the character being looked up, changes nothing.
        val onShownWord = index == current.selectedLine && current.word?.let { offset >= it.start && offset < it.end } == true
        if (onShownWord && !record && !current.lookingUp) return
        if (index == pendingLine && offset == pendingOffset && current.lookingUp) return
        pendingLine = index
        pendingOffset = offset
        selectionToken++
        // The card keeps the last word until the next one is ready, so sliding across the
        // page does not flash the loading pill between words.
        if (current.candidates.isEmpty()) {
            _state.update { it.copy(selectedLine = index, expanded = false, lookingUp = true) }
        } else {
            _state.update { it.copy(lookingUp = true) }
        }
        // A sliding finger lets the running lookup finish and show its word, then that lookup
        // goes on to where the finger is now. Cancelling it instead would show nothing at all
        // while the finger moves faster than a lookup.
        if (!record && selectionJob?.isActive == true) return
        selectionJob?.cancel()
        selectionJob = scope.launch { lookUpPending(record) }
    }

    /** Looks up the pending word until the finger has stopped moving to new words. */
    private suspend fun lookUpPending(record: Boolean) {
        while (true) {
            val token = selectionToken
            val index = pendingLine
            val line = _state.value.lines.getOrNull(index)
            if (line == null) {
                _state.update { it.copy(lookingUp = false) }
                waitingLines?.let(::showLines)
                return
            }
            val words = orEmptyList { repository.scanAt(line.text, pendingOffset) }
            val settled = token == selectionToken
            _state.update {
                it.copy(selectedLine = index, candidates = words, selectedCandidate = 0, expanded = false, lookingUp = !settled, lastContext = null)
            }
            if (!settled) continue
            waitingLines?.let(::showLines)
            // The new lines can hold the one a finger waits on. That selects its word, so look it up next.
            if (token != selectionToken) continue
            val word = words.firstOrNull() ?: return
            if (record || recordPending) record(word)
            return
        }
    }

    private fun record(word: ScanWord) {
        recordPending = false
        val entry = word.entries.firstOrNull() ?: return
        val context = _state.value.context
        scope.launch { history.record(entry, context) }
    }

    fun selectCandidate(index: Int) {
        if (index !in _state.value.candidates.indices) return
        touch()
        _state.update { it.copy(selectedCandidate = index) }
    }

    fun clearSelection() {
        selectionToken++
        selectionJob?.cancel()
        pendingLine = -1
        pendingOffset = -1
        recordPending = false
        pendingTap = null
        _state.update {
            it.copy(
                selectedLine = -1,
                candidates = emptyList(),
                selectedCandidate = 0,
                expanded = false,
                lookingUp = false,
                lastContext = null,
            )
        }
        waitingLines?.let(::showLines)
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

    /**
     * Reads [page]. Its line boxes show as soon as the OCR finds them, and their text fills
     * in line by line, so a finger can pick a word before the whole page is read.
     */
    fun read(page: Bitmap) {
        touch()
        scope.launch {
            val reads = this
            var done = false
            // The reader calls back from its own threads; each call hops to this one in order.
            val reading = reader.read(
                page,
                onBoxes = { boxes ->
                    reads.launch {
                        detected = boxes
                        _state.update { it.copy(scanning = false, reading = true, boxes = boxes.rects) }
                    }
                },
                onLines = { lines -> reads.launch { if (!done) showLines(lines) } },
            )
            done = true
            detected = null
            val lines = (reading as? LensReading.Lines)?.lines.orEmpty()
            val message = when (reading) {
                is LensReading.Lines -> null
                LensReading.NoText -> LensMessage.NoText
                LensReading.Protected -> LensMessage.Protected
                LensReading.Failed -> LensMessage.Failed
            }
            _state.update { it.copy(scanning = false, reading = false, boxes = emptyList(), message = message) }
            showLines(lines)
        }
    }

    /** Puts [lines] on the page, unless a lookup is running, and selects a word waiting for its line. */
    private fun showLines(lines: List<LensLine>) {
        if (_state.value.lookingUp) {
            waitingLines = lines
            return
        }
        waitingLines = null
        _state.update { relocate(it, lines) }
        warm(lines)
        selectPending(lines)
        if (!_state.value.reading && _state.value.study) scanStudyLines()
    }

    /**
     * [state] with [lines] in its place. A line read later can join the selected one, so the
     * selection moves to the line that now holds its text.
     */
    private fun relocate(state: LensUiState, lines: List<LensLine>): LensUiState {
        val old = state.line ?: return state.copy(lines = lines)
        val index = lines.indexOfFirst { old.text in it.text && it.rect.contains(old.rect.centerX(), old.rect.centerY()) }
        if (index < 0) {
            pendingLine = -1
            return state.copy(lines = lines, selectedLine = -1, candidates = emptyList(), selectedCandidate = 0, expanded = false)
        }
        val shift = lines[index].text.indexOf(old.text)
        if (pendingLine == state.selectedLine) {
            pendingLine = index
            pendingOffset += shift
        }
        val candidates = state.candidates.map { it.copy(start = it.start + shift, end = it.end + shift) }
        return state.copy(lines = lines, selectedLine = index, candidates = candidates)
    }

    /**
     * Looks up the words of [lines] before [showLive] shows them, so in study mode the furigana
     * change together with the lines instead of dropping out for a moment.
     */
    internal suspend fun prepareLive(lines: List<LensLine>) {
        if (!_state.value.study) return
        if (liveWords.size > MOST_LIVE_LINES) liveWords.clear()
        for (line in lines) {
            if (line.text !in liveWords) liveWords[line.text] = orEmptyList { repository.scan(line.text, glossaries = false) }
        }
    }

    /**
     * Shows what the live camera read of a page: its [lines], and the [boxes] of every line while
     * some have no text yet. [move] takes the page on screen to this one, and is null when they
     * share no text. Call it while nothing is being looked up.
     */
    internal fun showLive(lines: List<LensLine>, boxes: List<Rect>, move: Homography?) {
        pendingTap = pendingTap?.let { tap -> move?.map(tap.x, tap.y)?.let { PendingTap(it.x, it.y, tap.record) } }
        liveWord = (_state.value.wordBox ?: liveWord)?.let { move?.map(it) }
        _state.update { old ->
            val words = if (old.study) lines.indices.mapNotNull { index -> liveWords[lines[index].text]?.let { index to it } }.toMap() else emptyMap()
            old.follow(lines, liveWord).copy(scanning = false, reading = boxes.isNotEmpty(), boxes = boxes, lineWords = words)
        }
        warm(lines)
        selectPending(lines)
        // Study mode came on after these lines were prepared.
        if (_state.value.study && lines.any { it.text !in liveWords }) scanStudyLines()
    }

    /** Selects the word a finger waits on, once its line is in. */
    private fun selectPending(lines: List<LensLine>) {
        val tap = pendingTap ?: return
        if (lensLineAt(lines, tap.x, tap.y) >= 0) {
            pendingTap = null
            select(tap.x, tap.y, tap.record)
        } else if (!_state.value.reading) {
            pendingTap = null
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
                val found = orEmptyList { repository.scan(line.text, glossaries = false) }
                if (found.isNotEmpty()) words[index] = found
            }
            // The live camera can have changed the lines meanwhile, and the words go by position.
            _state.update { if (it.lines === lines) it.copy(lineWords = words) else it }
        }
    }

    /**
     * Looks up each new line in the background, one line per turn on the dictionary's
     * reader thread, so a tap waits behind at most one line and then finds its tokens,
     * rows, and entries cached. Only the tap reads glossaries.
     */
    private fun warm(lines: List<LensLine>) {
        val fresh = lines.map { it.text }.filter { warmed.add(it) }
        if (fresh.isEmpty()) return
        val previous = warmJob
        warmJob = scope.launch {
            previous?.join()
            for (text in fresh) {
                try {
                    repository.scan(text, glossaries = false)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    warmed.remove(text)
                }
            }
        }
    }

    private class PendingTap(val x: Float, val y: Float, val record: Boolean)

    private companion object {
        const val IDLE_TIMEOUT_MILLIS = 10 * 60 * 1000L
        const val MOST_LIVE_LINES = 300
    }
}

/**
 * This state with the live camera's [lines] in its place. Each pass can join rows differently or
 * correct a character, so this looks for the selected word at [box], where it should be now, not
 * for its line. The card stays without it, because the reader lowers the phone to read the card.
 */
internal fun LensUiState.follow(lines: List<LensLine>, box: Rect?): LensUiState {
    val gone = copy(lines = lines, selectedLine = -1, lastContext = context)
    val word = word ?: return gone
    if (box == null) return gone
    val reach = minOf(box.width(), box.height()) * 0.6f
    lines.forEachIndexed { index, line ->
        var start = line.text.indexOf(word.surface)
        while (start >= 0) {
            val at = line.wordRect(start, start + word.surface.length)
            if (abs(at.exactCenterX() - box.exactCenterX()) < reach && abs(at.exactCenterY() - box.exactCenterY()) < reach) {
                val shift = start - word.start
                val end = line.text.length
                val moved = candidates.map { it.copy(start = (it.start + shift).coerceIn(0, end), end = (it.end + shift).coerceIn(0, end)) }
                return copy(lines = lines, selectedLine = index, candidates = moved, lastContext = null)
            }
            start = line.text.indexOf(word.surface, start + 1)
        }
    }
    return gone
}

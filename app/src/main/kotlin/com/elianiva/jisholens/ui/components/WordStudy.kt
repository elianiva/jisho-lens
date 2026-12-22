package com.elianiva.jisholens.ui.components

import android.app.Activity
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.data.ANKI_PACKAGE
import com.elianiva.jisholens.data.AnkiAccess
import com.elianiva.jisholens.data.AnkiDroid
import com.elianiva.jisholens.data.AnkiNotReadyException
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.data.buildAnkiNote
import com.elianiva.jisholens.data.openAnkiEditor
import com.elianiva.jisholens.domain.EarlierMeeting
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.domain.WordMemory
import com.elianiva.jisholens.domain.earlierMeeting
import com.elianiva.jisholens.domain.wordKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where a word stands with Anki. */
enum class AnkiStatus { Absent, Adding, Added }

/**
 * What an entry card can do with its word beyond the dictionary: keep it in Anki, mark it as
 * known, and recall where the reader met it before. Every card reads the one its activity
 * provides, so the same word shows the same state on every screen.
 */
@Stable
interface WordStudy {
    fun anki(entry: Entry): AnkiStatus

    /** Asks AnkiDroid whether the word is there, when the app may. */
    suspend fun checkAnki(entry: Entry)

    fun addToAnki(entry: Entry, context: WordContext?)

    fun isKnown(expression: String): Boolean

    fun setKnown(expression: String, known: Boolean)

    /** The reader's last meeting with the word before [context], or null the first time. */
    fun earlier(entry: Entry, context: WordContext?): EarlierMeeting?
}

/** Null in previews that show a card on its own; the card then has no Anki or known button. */
val LocalWordStudy = staticCompositionLocalOf<WordStudy?> { null }

@Composable
fun rememberWordStudy(container: AppContainer): WordStudy {
    val activity = LocalContext.current
    val known = container.settings.knownWords.collectAsStateWithLifecycle(initialValue = emptySet())
    val words = container.history.words.collectAsStateWithLifecycle(initialValue = emptyList())
    val study = remember(container, activity) { AppWordStudy(container, activity, known, words) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), study::onPermission)
    study.askPermission = { permission.launch(AnkiDroid.PERMISSION) }
    return study
}

private class AppWordStudy(
    private val container: AppContainer,
    private val activity: Context,
    private val known: State<Set<String>>,
    words: State<List<WordMemory>>,
) : WordStudy {
    private val app = activity.applicationContext
    private val statuses = mutableStateMapOf<String, AnkiStatus>()
    private val memories by derivedStateOf { words.value.associateBy { it.key } }

    /** The card waiting for the reader to answer the permission dialog. */
    private var waiting: Pair<Entry, WordContext?>? = null
    var askPermission: () -> Unit = {}

    override fun anki(entry: Entry): AnkiStatus = statuses[key(entry)] ?: AnkiStatus.Absent

    override suspend fun checkAnki(entry: Entry) {
        val key = key(entry)
        if (container.anki.access() != AnkiAccess.Granted) {
            statuses.remove(key)
            return
        }
        val there = try {
            container.anki.contains(entry)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // AnkiDroid is not set up yet. Adding a card says so; looking at a word need not.
            return
        }
        // A card being added right now settles its own status.
        if (statuses[key] == AnkiStatus.Adding) return
        statuses[key] = if (there) AnkiStatus.Added else AnkiStatus.Absent
        if (there && memories[key]?.mined == false) container.history.mined(entry)
    }

    override fun addToAnki(entry: Entry, context: WordContext?) {
        if (anki(entry) != AnkiStatus.Absent) return
        when (container.anki.access()) {
            AnkiAccess.Granted -> add(entry, context)
            AnkiAccess.NeedsPermission -> {
                waiting = entry to context
                askPermission()
            }
            AnkiAccess.NotInstalled -> openEditor(entry, context)
        }
    }

    fun onPermission(granted: Boolean) {
        val (entry, context) = waiting ?: return
        waiting = null
        if (granted) add(entry, context) else openEditor(entry, context)
    }

    /** Runs in the app's scope: closing the lens right after the tap must not lose the card. */
    private fun add(entry: Entry, context: WordContext?) {
        val key = key(entry)
        statuses[key] = AnkiStatus.Adding
        container.scope.launch {
            try {
                val note = container.notes.notes.first()[entry.expression].orEmpty()
                container.anki.add(buildAnkiNote(entry, context, note), container.settings.settings.first().ankiDeck)
                statuses[key] = AnkiStatus.Added
                container.history.mined(entry)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("JishoLens", "AnkiDroid did not take the card", error)
                statuses[key] = AnkiStatus.Absent
                withContext(Dispatchers.Main) {
                    val setup = error is AnkiNotReadyException && openAnkiDroid()
                    val message = if (setup) "Set up AnkiDroid, then add the word again" else "AnkiDroid could not add the card"
                    Toast.makeText(app, message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun openAnkiDroid(): Boolean {
        val launch = app.packageManager.getLaunchIntentForPackage(ANKI_PACKAGE) ?: return false
        return runCatching { app.startActivity(launch) }.isSuccess
    }

    private fun openEditor(entry: Entry, context: WordContext?) {
        if ((activity as? Activity)?.isFinishing == true) return
        runCatching { activity.openAnkiEditor(entry, context) }
            .onFailure { Toast.makeText(app, "No app can open the card", Toast.LENGTH_SHORT).show() }
    }

    override fun isKnown(expression: String): Boolean = expression in known.value

    override fun setKnown(expression: String, known: Boolean) {
        container.scope.launch { container.settings.setKnown(expression, known) }
    }

    override fun earlier(entry: Entry, context: WordContext?): EarlierMeeting? =
        memories[key(entry)]?.earlierMeeting(context?.text, System.currentTimeMillis())

    private fun key(entry: Entry) = wordKey(entry.expression, entry.reading)
}

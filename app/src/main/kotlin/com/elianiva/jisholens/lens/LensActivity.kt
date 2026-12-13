package com.elianiva.jisholens.lens

import com.elianiva.jisholens.data.UnitColor
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.elianiva.jisholens.JishoLensApp
import com.elianiva.jisholens.MainActivity
import com.elianiva.jisholens.data.TextSpeaker
import com.elianiva.jisholens.data.buildAnkiNote
import com.elianiva.jisholens.data.mineToAnki
import com.elianiva.jisholens.lens.LensOverlayContent
import com.elianiva.jisholens.ui.theme.JishoLensTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The screen lens.
 *
 * [LensSession] hands over Android's assistant screenshot and opens this activity, which
 * draws the lens frozen on that screenshot. Without a screenshot, the translucent window
 * shows the live page under a message that says why.
 */
class LensActivity : ComponentActivity() {
    private val container by lazy { (application as JishoLensApp).container }
    private val started = SystemClock.uptimeMillis()
    private var page by mutableStateOf<Bitmap?>(null)
    private var presenter: LensPresenter? = null
    private var speaker: TextSpeaker? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
        val lens = LensPresenter(
            repository = container.repository,
            settings = container.settings,
            notes = container.notes,
            reader = LensPageReader(container.ocr),
            onDismiss = ::finish,
        )
        presenter = lens
        val voice = TextSpeaker(this)
        speaker = voice
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val state by lens.state.collectAsStateWithLifecycle()
            val voiceAvailable by voice.available.collectAsStateWithLifecycle()
            val headwordTypeface by container.headwordFont.typeface.collectAsStateWithLifecycle()
            val frozen = page
            // Nothing is drawn until the frame is taken, so the frame shows only the page.
            if (frozen == null || frozen.isRecycled) return@setContent
            val image = remember(frozen) { frozen.asImageBitmap() }
            JishoLensTheme(
                darkTheme = settings?.theme?.isDark(isSystemInDarkTheme()) ?: false,
                dynamicColor = settings?.dynamicColor ?: false,
                unitColor = settings?.unitColor ?: UnitColor.VIRTUAL_SINGER,
                headwordTypeface = headwordTypeface,
            ) {
                LensOverlayContent(
                    state = state,
                    screenSize = IntSize(frozen.width, frozen.height),
                    frozen = image,
                    loadMedia = container.repository::media,
                    lookUp = container.repository::linked,
                    onTap = lens::onTap,
                    onScrub = lens::onScrub,
                    onScrubEnd = lens::onScrubEnd,
                    onSelectCandidate = lens::selectCandidate,
                    onToggleKnown = lens::toggleKnown,
                    onExpand = lens::expand,
                    onCollapse = lens::collapse,
                    onClearSelection = lens::clearSelection,
                    onAllowScreen = {
                        requestScreenAccess()
                        finish()
                    },
                    onCopy = ::copy,
                    onMine = { entry ->
                        runCatching { mineToAnki(buildAnkiNote(entry, state.sentence)) }
                            .onFailure { Toast.makeText(this, "No app can open the note", Toast.LENGTH_SHORT).show() }
                    },
                    onToggleStudy = lens::toggleStudy,
                    onClose = ::finish,
                    onSaveNote = lens::saveNote,
                    onSpeak = if (voiceAvailable) ({ word: String -> voice.speak(word) }) else null,
                )
            }
        }
        val handoff = takeHandOff()
        if (savedInstanceState != null || handoff == null) {
            // The frozen page is not kept across recreation; the page may have changed.
            handoff?.page?.recycle()
            finish()
            return
        }
        lifecycleScope.launch { open(handoff) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // The assistant was called over the open lens, so its screenshot shows the lens itself.
        takeHandOff()?.page?.recycle()
    }

    private suspend fun open(handoff: HandOff) {
        // The app keeps the list current while it runs, so only a cold process asks the database.
        if (container.dictionaries.value.isEmpty()) container.refreshDictionaries()
        if (container.dictionaries.value.none { it.enabled }) {
            handoff.page?.recycle()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return
        }
        val frame = handoff.page
        if (frame == null) {
            // A blank lens over the live page still says why and offers Close.
            page = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            presenter?.unavailable(if (handoff.noAccess) LensMessage.NoAccess else LensMessage.Protected)
            return
        }
        page = frame
        val lens = presenter ?: return
        val shown = SystemClock.uptimeMillis()
        Log.i(TAG, "frame ${shown - started} ms after open")
        lens.read(frame)
        lens.state.first { !it.scanning }
        Log.i(TAG, "lines ${SystemClock.uptimeMillis() - started} ms after open, detection ${SystemClock.uptimeMillis() - shown} ms")
        lens.state.first { !it.reading }
        Log.i(TAG, "words ${SystemClock.uptimeMillis() - started} ms after open, OCR ${SystemClock.uptimeMillis() - shown} ms")
    }

    private fun copy(text: String) {
        getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Jisho Lens", text))
    }

    override fun onStop() {
        super.onStop()
        // The lens is a glance: leaving it for another app closes it.
        if (!isChangingConfigurations && page != null) finish()
    }

    override fun onDestroy() {
        presenter?.close()
        presenter = null
        speaker?.close()
        speaker = null
        page?.recycle()
        page = null
        super.onDestroy()
    }

    /** The assistant screenshot on its way to the lens. A null page means Android sent none. */
    private class HandOff(val page: Bitmap?, val noAccess: Boolean)

    companion object {
        private const val TAG = "JishoLens"

        /** Kept in memory only, never on disk, and taken once by the lens it opens. */
        @Volatile
        private var pending: HandOff? = null

        private fun takeHandOff(): HandOff? = synchronized(this) { pending.also { pending = null } }

        /**
         * Gives the lens its page. [noAccess] is true when the reader kept the screen from
         * the assistant, as opposed to an app that hides its window.
         */
        fun handOff(page: Bitmap?, noAccess: Boolean) {
            synchronized(this) {
                pending?.page?.recycle()
                pending = HandOff(page, noAccess)
            }
        }

        fun intent(context: Context): Intent =
            Intent(context, LensActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

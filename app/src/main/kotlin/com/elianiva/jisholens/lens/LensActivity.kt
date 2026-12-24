package com.elianiva.jisholens.lens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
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
import com.elianiva.jisholens.lens.LensOverlayContent
import com.elianiva.jisholens.ui.components.LocalWordStudy
import com.elianiva.jisholens.ui.components.rememberWordStudy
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
            history = container.history,
            reader = LensPageReader(container.ocr),
            onDismiss = ::finish,
        )
        presenter = lens
        val voice = TextSpeaker(this)
        speaker = voice
        setContent {
            val loaded by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val state by lens.state.collectAsStateWithLifecycle()
            val voiceAvailable by voice.available.collectAsStateWithLifecycle()
            val headwordTypeface by container.headwordFont.typeface.collectAsStateWithLifecycle()
            val frozen = page
            // The live page shows through until the settings give the lens its colors.
            val settings = loaded ?: return@setContent
            if (frozen == null || frozen.isRecycled) return@setContent
            val image = remember(frozen) { frozen.asImageBitmap() }
            JishoLensTheme(
                darkTheme = settings.theme.isDark(isSystemInDarkTheme()),
                dynamicColor = settings.dynamicColor,
                unitColor = settings.unitColor,
                headwordTypeface = headwordTypeface,
            ) {
                CompositionLocalProvider(LocalWordStudy provides rememberWordStudy(container)) {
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
                        onExpand = lens::expand,
                        onCollapse = lens::collapse,
                        onClearSelection = lens::clearSelection,
                        onAllowScreen = {
                            requestScreenAccess()
                            finish()
                        },
                        onCopy = ::copy,
                        onToggleStudy = lens::toggleStudy,
                        onClose = ::finish,
                        onSaveNote = lens::saveNote,
                        onSpeak = if (voiceAvailable) ({ word: String -> voice.speak(word) }) else null,
                    )
                }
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
        // The lens shows before it asks the database. In a cold process that answer can wait
        // behind the tokenizer, and a gesture that shows nothing looks like one that did not work.
        val lens = presenter ?: return
        val frame = handoff.page
        val shown = SystemClock.uptimeMillis()
        if (frame == null) {
            // A blank lens over the live page still says why and offers Close.
            page = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            lens.unavailable(if (handoff.noAccess) LensMessage.NoAccess else LensMessage.Protected)
        } else {
            page = frame
            Log.i(TAG, "frame ${shown - started} ms after open")
            pagesRead++
            lens.read(frame)
        }
        // The app keeps the list current while it runs, so only a cold process asks the database.
        if (container.dictionaries.value.isNullOrEmpty()) container.refreshDictionaries()
        if (container.dictionaries.value.orEmpty().none { it.enabled }) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return
        }
        if (frame == null) return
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

        /** How many pages the lens opened on in this process, so the setup knows that the gesture worked. */
        var pagesRead = 0
            private set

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

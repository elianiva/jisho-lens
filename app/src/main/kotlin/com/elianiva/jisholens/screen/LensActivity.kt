package com.elianiva.jisholens.screen

import android.app.Activity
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
import androidx.activity.result.contract.ActivityResultContracts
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
import com.elianiva.jisholens.ui.screens.LensOverlayContent
import com.elianiva.jisholens.ui.theme.JishoLensTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The screen lens.
 *
 * The activity opens with a transparent, empty window, so the page underneath stays in
 * view. Once the window has focus the shade or the consent dialog has left, and the
 * capture service takes one frame of the page. Only then does the lens draw, frozen on
 * that frame, so the frame never contains the lens itself.
 */
class LensActivity : ComponentActivity() {
    private val container by lazy { (application as JishoLensApp).container }
    private val focused = CompletableDeferred<Unit>()
    private val started = SystemClock.uptimeMillis()
    private var page by mutableStateOf<Bitmap?>(null)
    private var presenter: LensPresenter? = null
    private var speaker: TextSpeaker? = null

    private val consent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenCaptureService.start(this, result.resultCode, data)
            lifecycleScope.launch { capture(afterConsent = true) }
        } else {
            finish()
        }
    }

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
                headwordTypeface = headwordTypeface,
            ) {
                LensOverlayContent(
                    state = state,
                    screenSize = IntSize(frozen.width, frozen.height),
                    frozen = image,
                    loadMedia = container.repository::media,
                    onTap = lens::onTap,
                    onSelectCandidate = lens::selectCandidate,
                    onToggleKnown = lens::toggleKnown,
                    onExpand = lens::expand,
                    onCollapse = lens::collapse,
                    onClearSelection = lens::clearSelection,
                    onRescan = ::rescan,
                    onCopy = ::copy,
                    onMine = { entry ->
                        runCatching { mineToAnki(buildAnkiNote(entry, state.line?.text)) }
                            .onFailure { Toast.makeText(this, "No app can open the note", Toast.LENGTH_SHORT).show() }
                    },
                    onToggleStudy = lens::toggleStudy,
                    onClose = ::finish,
                    onSaveNote = lens::saveNote,
                    onSpeak = if (voiceAvailable) ({ word: String -> voice.speak(word) }) else null,
                )
            }
        }
        if (savedInstanceState != null) {
            // The frozen page is not kept across recreation; the page may have changed.
            finish()
            return
        }
        lifecycleScope.launch { open() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) focused.complete(Unit)
    }

    private suspend fun open() {
        // The app keeps the list current while it runs, so only a cold process asks the database.
        if (container.dictionaries.value.isEmpty()) container.refreshDictionaries()
        if (container.dictionaries.value.none { it.enabled }) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return
        }
        val session = ScreenCaptureService.instance
        if (session == null) {
            consent.launch(ScreenCaptureService.consentIntent(this))
        } else {
            container.warmUpLens()
            capture(afterConsent = false)
        }
    }

    /**
     * Takes one frame. The tile collapses the shade as this activity starts; window focus
     * arrives when it has gone. After consent the dialog's exit animation needs longer.
     */
    private suspend fun capture(afterConsent: Boolean) {
        val service = ScreenCaptureService.instance ?: withTimeoutOrNull(SERVICE_TIMEOUT_MILLIS) {
            var found: ScreenCaptureService? = null
            while (found == null) {
                found = ScreenCaptureService.instance
                if (found == null) delay(POLL_MILLIS)
            }
            found
        }
        if (service == null) {
            showFailure()
            return
        }
        service.startMirroring()
        withTimeoutOrNull(FOCUS_TIMEOUT_MILLIS) { focused.await() }
        val frame = service.takeFrame(if (afterConsent) CONSENT_SETTLE_MILLIS else SHADE_SETTLE_MILLIS)
        if (frame == null) {
            showFailure()
            return
        }
        show(frame)
    }

    private fun show(frame: Bitmap) {
        val old = page
        page = frame
        old?.recycle()
        val lens = presenter ?: return
        val shown = SystemClock.uptimeMillis()
        Log.i(TAG, "frame ${shown - started} ms after open")
        lens.read(frame)
        lifecycleScope.launch {
            lens.state.first { !it.scanning }
            Log.i(TAG, "words ${SystemClock.uptimeMillis() - started} ms after open, OCR ${SystemClock.uptimeMillis() - shown} ms")
        }
    }

    private fun showFailure() {
        // A blank lens over the live page still offers Rescan and Close.
        if (page == null) page = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        presenter?.failed()
    }

    private fun rescan() {
        val service = ScreenCaptureService.instance
        presenter?.capturing()
        val old = page
        page = null
        old?.recycle()
        lifecycleScope.launch {
            if (service == null) {
                consent.launch(ScreenCaptureService.consentIntent(this@LensActivity))
                return@launch
            }
            // The lens window is empty now; give it a frame to be composed without the lens.
            service.startMirroring()
            val frame = service.takeFrame(RESCAN_SETTLE_MILLIS)
            if (frame == null) showFailure() else show(frame)
        }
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

    companion object {
        private const val TAG = "JishoLens"
        private const val EXTRA_FROM_SHADE = "fromShade"
        private const val SERVICE_TIMEOUT_MILLIS = 3_000L
        private const val FOCUS_TIMEOUT_MILLIS = 1_500L
        private const val POLL_MILLIS = 20L
        private const val SHADE_SETTLE_MILLIS = 120L
        private const val CONSENT_SETTLE_MILLIS = 450L
        private const val RESCAN_SETTLE_MILLIS = 80L

        /**
         * Only NEW_TASK: a second tap while the lens is open brings its task back as it was.
         * Clearing the top would also clear the consent dialog, and the lens would read that
         * as a refusal and close.
         */
        fun intent(context: Context, fromShade: Boolean = false): Intent =
            Intent(context, LensActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_FROM_SHADE, fromShade)
    }
}

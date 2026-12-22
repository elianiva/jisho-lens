package com.elianiva.jisholens

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.ui.components.LocalWordStudy
import com.elianiva.jisholens.ui.components.rememberWordStudy
import com.elianiva.jisholens.ui.screens.SearchScreen
import com.elianiva.jisholens.ui.theme.JishoLensTheme

class LookupActivity : ComponentActivity() {
    private val container: AppContainer
        get() = (application as JishoLensApp).container
    private var text by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (!read(intent)) return
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            // The window is clear, so waiting shows the app below instead of a flash of the wrong theme.
            val loaded = settings ?: return@setContent
            val headwordTypeface by container.headwordFont.typeface.collectAsStateWithLifecycle()
            JishoLensTheme(
                darkTheme = loaded.theme.isDark(isSystemInDarkTheme()),
                dynamicColor = loaded.dynamicColor,
                unitColor = loaded.unitColor,
                headwordTypeface = headwordTypeface,
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    CompositionLocalProvider(LocalWordStudy provides rememberWordStudy(container)) {
                        SearchScreen(
                            container = container,
                            onOpenDictionaries = null,
                            initialQuery = text,
                            onClose = { finish() },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        read(intent)
    }

    /** Takes the text to look up from [intent], or closes the lookup when it has none. */
    private fun read(intent: Intent): Boolean {
        text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            ?: intent.getStringExtra(EXTRA_LOOKUP_TEXT).orEmpty()
        if (text.isBlank()) finish()
        return text.isNotBlank()
    }

    companion object {
        const val EXTRA_LOOKUP_TEXT = "lookup_text"
    }
}

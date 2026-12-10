package com.elianiva.jisholens.data

import android.content.Context
import android.graphics.Typeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Zen Maru Gothic Bold (OFL), the rounded face for Japanese headwords.
 *
 * It covers the JIS kanji at 3.8 MB, so it downloads on first start instead of growing the
 * APK. Until it arrives, and for kanji it lacks, headwords use the system font. The file is
 * pinned to one Google Fonts commit and checked against its SHA-256 before it is used.
 */
class HeadwordFont(context: Context) : Component {
    override val id = "zen-maru-gothic"
    override val kind = ComponentKind.FONT
    override val title = "Zen Maru Gothic"

    private val file = File(context.filesDir, "fonts/ZenMaruGothic-Bold.ttf")

    private val _typeface = MutableStateFlow<Typeface?>(null)

    /** The loaded face, or null until it is on the device. */
    val typeface: StateFlow<Typeface?> = _typeface.asStateFlow()

    override suspend fun isInstalled(): Boolean = withContext(Dispatchers.IO) { file.isFile && load() }

    override suspend fun install(onProgress: (Int?) -> Unit): Boolean {
        DictionaryDownloader.download(URL, file, onProgress = { bytes, total ->
            onProgress(total?.let { (bytes * 100 / it).toInt() })
        })
        return withContext(Dispatchers.IO) {
            if (sha256(file) != SHA256) {
                file.delete()
                false
            } else {
                load()
            }
        }
    }

    private fun load(): Boolean = runCatching { Typeface.createFromFile(file) }
        .onSuccess { _typeface.value = it }
        .isSuccess

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val URL = "https://raw.githubusercontent.com/google/fonts/" +
            "92503f07b74eab956c1abf4956fbf46170716caa/ofl/zenmarugothic/ZenMaruGothic-Bold.ttf"
        const val SHA256 = "fe24426b9c8b5523a0146a8235c8674eccf0493af354a53ec895c3596d9eb745"
    }
}

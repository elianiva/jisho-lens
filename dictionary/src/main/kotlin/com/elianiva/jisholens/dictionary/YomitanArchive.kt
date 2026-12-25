package com.elianiva.jisholens.dictionary

import kotlinx.serialization.json.Json
import java.io.Closeable
import java.io.File
import java.util.zip.ZipFile

/**
 * Reads a Yomitan dictionary archive. The archive is the interchange format, so
 * nothing here depends on Yomitan's internal IndexedDB files.
 */
class YomitanArchive private constructor(private val zipFile: ZipFile) : Closeable {
    private val entries: List<String> by lazy {
        zipFile.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toList()
    }

    fun readIndex(): YomitanIndex {
        val indexJson = readText("index.json")
            ?: throw YomitanFormatException("index.json is missing")
        return YomitanParsing.index(Json.parseToJsonElement(indexJson), stylesCss())
    }

    /** Bank files for a prefix such as `term_bank_`, ordered by their numeric suffix. */
    fun bankNames(prefix: String): List<String> = entries
        .filter { it.startsWith(prefix) && it.endsWith(".json") }
        .filter { it.substring(prefix.length).removeSuffix(".json").toIntOrNull() != null }
        .sortedBy { it.substring(prefix.length).removeSuffix(".json").toInt() }

    /** Uncompressed bytes of an entry, or 0 when the archive does not say. */
    fun size(name: String): Long = zipFile.getEntry(name)?.size?.coerceAtLeast(0) ?: 0

    /**
     * Streams the rows of one bank file. The file is read whole so the scanner
     * can hand out offsets instead of substrings; the largest Yomitan banks are
     * a few tens of megabytes.
     */
    fun forEachBankRow(name: String, action: (JsonRow) -> Unit) {
        val text = readBytes(name).toString(Charsets.UTF_8)
        JsonArrays.forEachElement(text, JsonRow(text)) { action(it) }
    }

    fun stylesCss(): String? = readText("styles.css")

    fun mediaNames(): List<String> = entries.filter { extension(it) in mediaTypes }

    fun readBytes(name: String): ByteArray {
        val entry = zipFile.getEntry(name) ?: throw YomitanFormatException("$name is missing")
        return zipFile.getInputStream(entry).use { it.readBytes() }
    }

    private fun readText(name: String): String? {
        val entry = zipFile.getEntry(name) ?: return null
        return zipFile.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
    }

    override fun close() {
        zipFile.close()
    }

    companion object {
        /** The file extensions that count as media, each with its MIME type. */
        private val mediaTypes = mapOf(
            "apng" to "image/png",
            "avif" to "image/avif",
            "bmp" to "image/bmp",
            "gif" to "image/gif",
            "ico" to "image/x-icon",
            "jpeg" to "image/jpeg",
            "jpg" to "image/jpeg",
            "png" to "image/png",
            "svg" to "image/svg+xml",
            "tga" to "image/x-tga",
            "tif" to "image/tiff",
            "tiff" to "image/tiff",
            "webp" to "image/webp",
        )

        private fun extension(name: String) = name.substringAfterLast('.', "").lowercase()

        /** The MIME type of [name], one of [mediaNames]. */
        internal fun mediaType(name: String): String = mediaTypes.getValue(extension(name))

        fun open(file: File): YomitanArchive = YomitanArchive(ZipFile(file))
    }
}

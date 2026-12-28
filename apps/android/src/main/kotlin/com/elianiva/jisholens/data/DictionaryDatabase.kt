package com.elianiva.jisholens.data

import android.content.Context
import com.elianiva.jisholens.core.Dictionaries
import java.io.File

/**
 * Owns the two connections to the imported dictionaries. The reader answers lookups while the
 * writer holds a minutes-long import, so the lens and search keep working during one.
 */
class DictionaryDatabase(private val context: Context) {
    private val file: File = context.getDatabasePath("dictionaries.db")

    /** Imports, removals, and settings changes. */
    val writer: Dictionaries by lazy {
        // Versions before 3 kept their dictionaries here, in a layout that the core does not read.
        context.deleteDatabase("jisho.db")
        file.parentFile?.mkdirs()
        Dictionaries(file)
    }

    /** Lookups and listings. */
    val reader: Dictionaries by lazy {
        writer
        Dictionaries(file, model())
    }

    fun fileSize(): Long = file.length()

    /** The tokenizer model as a file, because the core maps it into memory instead of loading it. */
    private fun model(): File {
        val model = File(context.noBackupFilesDir, "ipadic.bin")
        val updated = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        if (model.lastModified() < updated) {
            val part = File(model.path + ".part")
            context.assets.open("ipadic.bin").use { source -> part.outputStream().use(source::copyTo) }
            check(part.renameTo(model)) { "The tokenizer model could not be saved" }
        }
        return model
    }
}

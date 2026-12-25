package com.elianiva.jisholens.data

import android.content.Context
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.elianiva.jisholens.dictionary.DictionarySchema
import com.elianiva.jisholens.dictionary.SqliteDatabase
import java.io.File

/**
 * Owns the two connections to the imported dictionary database. WAL lets the reader run
 * lookups while the writer holds a minutes-long import or a VACUUM, so the lens and
 * search keep answering during both.
 */
class DictionaryDatabase(context: Context) {
    private val file: File = context.getDatabasePath("jisho.db")
    private val driver = BundledSQLiteDriver()

    /** Imports, removals, and settings changes. Opening it creates or upgrades the schema. */
    val sqlite: SqliteDatabase by lazy { open() }

    /** Lookups and listings. It opens after [sqlite], so the schema is in place. */
    val reader: SqliteDatabase by lazy {
        sqlite
        connect().also { it.execute("PRAGMA query_only = 1") }
    }

    private fun open(): SqliteDatabase {
        file.parentFile?.mkdirs()
        return connect().also { database ->
            database.execute("PRAGMA journal_mode = WAL")
            database.execute("PRAGMA synchronous = NORMAL")
            // An import is one transaction, so the WAL grows to the size of everything it
            // wrote. A checkpoint after it truncates the file back to this limit.
            database.execute("PRAGMA journal_size_limit = ${64L * 1024 * 1024}")
            DictionarySchema.ensure(database)
        }
    }

    private fun connect(): SqliteDatabase = BundledSqliteDatabase(driver.open(file.absolutePath)).also { database ->
        database.execute("PRAGMA busy_timeout = 5000")
        database.execute("PRAGMA cache_size = -32000")
        database.execute("PRAGMA temp_store = MEMORY")
    }

    /** Copies the WAL into the database and shrinks it, after an import or a removal. */
    fun checkpoint() {
        sqlite.execute("PRAGMA wal_checkpoint(TRUNCATE)")
    }

    fun fileSize(): Long = file.length()
}

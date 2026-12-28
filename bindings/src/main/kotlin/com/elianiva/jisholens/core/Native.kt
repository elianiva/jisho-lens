package com.elianiva.jisholens.core

import java.nio.ByteBuffer

/** Hears about each step of an import, and answers false to cancel it. */
internal fun interface Progress {
    fun step(message: ByteArray): Boolean
}

/** The methods of `jni.c`. Each answer starts with a status byte. */
internal object Native {
    init {
        // Tests name a file. Android finds the library in the APK.
        System.getProperty("jisho.library")?.let(System::load) ?: System.loadLibrary("jisho")
    }

    @JvmStatic external fun open(path: ByteArray, model: ByteArray): ByteArray
    @JvmStatic external fun call(handle: Long, request: ByteArray, progress: Progress?): ByteArray
    @JvmStatic external fun close(handle: Long)
    @JvmStatic external fun readerOpen(library: ByteArray, det: ByteArray, rec: ByteArray, line: ByteArray, characters: ByteArray, threads: Int): ByteArray
    @JvmStatic external fun readerDetect(handle: Long, rgba: ByteBuffer, width: Int, height: Int, scale: Float): ByteArray
    @JvmStatic external fun readerRead(handle: Long, rgba: ByteBuffer, width: Int, height: Int, left: Int, top: Int, right: Int, bottom: Int): ByteArray
    @JvmStatic external fun readerClose(handle: Long)
}

/** The core refused a call, for the reason in the message. */
open class CoreException(message: String) : Exception(message)

/** The caller stopped the import, and the database holds what it held before. */
class ImportCancelledException : CoreException("Import cancelled")

/** Another version of the core wrote the database, so it needs a new file and a fresh import. */
class OtherLayoutException(message: String) : CoreException(message)

/** What follows the status byte of [answer]. */
internal fun body(answer: ByteArray): ByteArray {
    val body = answer.copyOfRange(1, answer.size)
    when (answer[0].toInt()) {
        0 -> return body
        2 -> throw ImportCancelledException()
        3 -> throw OtherLayoutException(body.decodeToString())
        else -> throw CoreException(body.decodeToString())
    }
}

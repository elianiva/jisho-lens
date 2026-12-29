package com.elianiva.jisholens.core

import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReaderTest {
    private val models = File(System.getProperty("jisho.ocr"))

    private fun open(threads: Int) = Reader(
        runtime,
        File(models, "det.onnx").readBytes(),
        File(models, "rec.onnx").readBytes(),
        File(models, "line.onnx").readBytes(),
        File(models, "dict.txt").readBytes(),
        threads,
    )

    /** The picture as RGBA bytes, the layout that Android's Bitmap.copyPixelsToBuffer writes. */
    private fun Reader.page(name: String, scale: Float): Reader.Page {
        val image = ImageIO.read(File(System.getProperty("jisho.pictures"), name))
        val bytes = ByteBuffer.allocateDirect(image.width * image.height * 4)
        for (argb in image.getRGB(0, 0, image.width, image.height, null, 0, image.width)) {
            bytes.put((argb shr 16).toByte()).put((argb shr 8).toByte()).put(argb.toByte()).put((argb ushr 24).toByte())
        }
        return detect(bytes, image.width, image.height, scale)
    }

    private fun Reader.Page.read(): List<Line?> {
        val lines = arrayOfNulls<Line>(boxes.size)
        recognize { index, line -> lines[index] = line }
        return lines.toList()
    }

    @Test
    fun `four threads read the same lines as one`() {
        val pages = listOf(1, 4).map { threads -> open(threads).use { it.page("vertical.png", 0.5f).read().map { line -> line?.text } } }
        assertTrue(pages[0].size > 1 && pages[0].any { it?.startsWith("吾輩は猫である") == true }, pages[0].toString())
        assertEquals(pages[0], pages[1])
    }

    @Test
    fun `a line put first is read before the lines above it`() = open(threads = 1).use { reader ->
        val page = reader.page("vertical.png", 0.5f)
        val last = page.boxes.lastIndex
        page.prioritize(last)
        val order = ArrayList<Int>()
        page.recognize { index, _ -> order += index }
        assertEquals(listOf(last) + (0 until last), order)
    }

    @Test
    fun `only the selected lines are read, in the order given`() = open(threads = 1).use { reader ->
        val page = reader.page("vertical.png", 0.5f)
        val wanted = listOf(page.boxes.lastIndex, 0)
        page.select(wanted)
        val order = ArrayList<Int>()
        page.recognize { index, _ -> order += index }
        assertEquals(wanted, order)
    }

    private companion object {
        /** The library out of ONNX Runtime's JVM artifact. */
        val runtime: String by lazy {
            val file = Files.createTempFile("onnxruntime", ".so").toFile().apply { deleteOnExit() }
            ReaderTest::class.java.getResourceAsStream("/ai/onnxruntime/native/linux-x64/libonnxruntime.so")!!.use { source ->
                file.outputStream().use(source::copyTo)
            }
            file.path
        }
    }
}

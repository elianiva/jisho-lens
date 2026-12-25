package com.elianiva.jisholens.ocr

import java.awt.image.BufferedImage
import java.io.File
import java.nio.ByteBuffer
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaddleOcrTest {
    private val models = File(System.getProperty("ocr.models"))
    private val ocr = open()

    private fun open(threads: Int = 4) = PaddleOcr(
        File(models, "det.onnx").readBytes(),
        File(models, "rec.onnx").readBytes(),
        File(models, "line.onnx").readBytes(),
        File(models, "dict.txt").readLines(),
        threads,
    )

    @AfterTest
    fun close() = ocr.close()

    private fun read(name: String): List<OcrLine> {
        val img = ImageIO.read(javaClass.getResource("/$name")!!)
        return ocr.detect(rgba(img)).use { page ->
            val lines = arrayOfNulls<OcrLine>(page.boxes.size)
            page.recognize { index, line -> lines[index] = line }
            lines.filterNotNull()
        }
    }

    @Test
    fun `a horizontal line reads in full, with each character's box over that character`() {
        val line = read("horizontal.png").single { "国際" in it.text }
        assertEquals("国際連合安全保障理事会は緊急会合を開いた。", line.text)
        assertEquals(line.text.length, line.characters.size)
        // 保 is drawn from x 279 to 321 in the fixture; its box must sit over it, not an even share.
        val box = line.characters[line.text.indexOf('保')]
        assertTrue((box.left + box.right) / 2 in 279..321, "保 at $box")
        assertTrue(!line.vertical)
    }

    @Test
    fun `boxes on a dense page sort into rows without breaking the sort contract`() {
        // 364 boxes whose tops chain within 10 px of each other, as on a dense page. The
        // old comparator threw "Comparison method violates its general contract" on these.
        val random = java.util.Random(8)
        val count = 50 + random.nextInt(950)
        val boxes = List(count) {
            val left = random.nextInt(1080)
            val top = random.nextInt(count)
            OcrBox(left, top, left + 20, top + 20)
        }.sortedBy { it.top }
        val sorted = readingOrder(boxes)
        assertEquals(boxes.toSet(), sorted.toSet())
        // Two boxes in the same row read left to right; a later row never starts above an earlier one.
        val rows = readingOrder(listOf(OcrBox(50, 4, 60, 20), OcrBox(10, 0, 20, 20), OcrBox(0, 30, 10, 50)))
        assertEquals(listOf(10, 50, 0), rows.map { it.left })
    }

    @Test
    fun `a line put first is read before the lines above it`() {
        open(threads = 1).use { ocr ->
            ocr.detect(rgba(ImageIO.read(javaClass.getResource("/vertical.png")!!)), scale = 0.5f).use { page ->
                assertTrue(page.boxes.size > 1, "boxes ${page.boxes}")
                val last = page.boxes.lastIndex
                page.prioritize(last)
                val order = ArrayList<Int>()
                val lines = arrayOfNulls<OcrLine>(page.boxes.size)
                page.recognize { index, line ->
                    order += index
                    lines[index] = line
                }
                assertEquals(listOf(last) + (0 until last), order)
                // Half scale, the app's default, still reads the line in full.
                assertTrue(lines.any { it?.text?.startsWith("吾輩は猫である") == true }, lines.toList().toString())
            }
        }
    }

    @Test
    fun `a vertical column reads top to bottom, with boxes down the column`() {
        val line = read("vertical.png").single { "吾輩" in it.text }
        assertTrue(line.text.startsWith("吾輩は猫である"), line.text)
        assertTrue(line.vertical)
        // 猫 is drawn from y 172 to 222 in the fixture.
        val box = line.characters[line.text.indexOf('猫')]
        assertTrue((box.top + box.bottom) / 2 in 172..222, "猫 at $box")
    }
}

/** [image] as RGBA bytes, the layout Android's Bitmap.copyPixelsToBuffer writes. */
internal fun rgba(image: BufferedImage): OcrImage {
    val bytes = ByteBuffer.allocateDirect(image.width * image.height * 4)
    for (argb in image.getRGB(0, 0, image.width, image.height, null, 0, image.width)) {
        bytes.put((argb shr 16).toByte()).put((argb shr 8).toByte()).put(argb.toByte()).put((argb ushr 24).toByte())
    }
    bytes.flip()
    return OcrImage(image.width, image.height, bytes)
}

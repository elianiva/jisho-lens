package com.elianiva.jisholens.ocr

import java.io.File
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaddleOcrTest {
    private val models = File(System.getProperty("ocr.models"))
    private val ocr = PaddleOcr(
        File(models, "det.onnx").readBytes(),
        File(models, "rec.onnx").readBytes(),
        File(models, "dict.txt").readLines(),
    )

    @AfterTest
    fun close() = ocr.close()

    private fun read(name: String): List<OcrLine> {
        val img = ImageIO.read(javaClass.getResource("/$name")!!)
        return ocr.read(OcrImage(img.width, img.height, img.getRGB(0, 0, img.width, img.height, null, 0, img.width)))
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
    fun `a vertical column reads top to bottom, with boxes down the column`() {
        val line = read("vertical.png").single { "吾輩" in it.text }
        assertTrue(line.text.startsWith("吾輩は猫である"), line.text)
        assertTrue(line.vertical)
        // 猫 is drawn from y 172 to 222 in the fixture.
        val box = line.characters[line.text.indexOf('猫')]
        assertTrue((box.top + box.bottom) / 2 in 172..222, "猫 at $box")
    }
}

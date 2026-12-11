package com.elianiva.jisholens.dictionary

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TermFrequencyTest {
    @Test
    fun `reads numbers numeric strings and value objects`() {
        assertEquals(TermFrequency(100.0, null), TermFrequency.parse("100"))
        assertEquals(TermFrequency(3.0, null), TermFrequency.parse("\"3\""))
        assertEquals(TermFrequency(5.0, null), TermFrequency.parse("""{"value":5,"displayValue":"five"}"""))
    }

    @Test
    fun `reads a rank limited to one reading`() {
        // BCCWJ writes the number directly; Jiten nests a value object, as Yomitan allows.
        assertEquals(TermFrequency(1.0, "の"), TermFrequency.parse("""{"reading":"の","frequency":1}"""))
        assertEquals(
            TermFrequency(12.0, "の"),
            TermFrequency.parse("""{"reading":"の","frequency":{"value":12,"displayValue":"12㋕"}}"""),
        )
    }

    @Test
    fun `ignores data with no number`() {
        assertNull(TermFrequency.parse("\"three\""))
        assertNull(TermFrequency.parse("not json"))
        assertNull(TermFrequency.parse("""{"reading":"の"}"""))
    }
}

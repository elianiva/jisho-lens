package com.elianiva.jisholens.dictionary

import com.atilika.kuromoji.ipadic.Tokenizer
import kotlin.test.Test
import kotlin.test.assertEquals

class JapaneseTokenizerTest {
    @Test
    fun `a model that failed to load once loads on the next call`() {
        var attempts = 0
        val tokenizer = JapaneseTokenizer { if (++attempts == 1) throw OutOfMemoryError() else Tokenizer() }
        assertEquals(listOf("東", "京"), tokenizer.tokenize("東京").map { it.surface })
        assertEquals(listOf("東京"), tokenizer.tokenize("東京").map { it.surface })
    }
}

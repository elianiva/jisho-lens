package com.elianiva.jisholens.domain

private const val SENTENCE_ENDS = "。！？!?"
private const val CLOSERS = "」』）)】"

/** The sentence of [text] around the word from [start] until [end]. */
fun sentenceAround(text: String, start: Int, end: Int): WordContext {
    var head = start
    while (head > 0 && text[head - 1] !in SENTENCE_ENDS) head--
    // A closing quote or bracket belongs to the sentence before it.
    while (head < start && text[head] in CLOSERS) head++
    while (head < start && text[head].isWhitespace()) head++
    var tail = end
    while (tail < text.length && text[tail - 1] !in SENTENCE_ENDS) tail++
    while (tail < text.length && text[tail] in CLOSERS) tail++
    while (tail > end && text[tail - 1].isWhitespace()) tail--
    return WordContext(text.substring(head, tail), start - head, end - head)
}

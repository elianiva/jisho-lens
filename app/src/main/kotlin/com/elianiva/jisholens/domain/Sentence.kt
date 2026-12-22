package com.elianiva.jisholens.domain

private const val SENTENCE_ENDS = "。！？!?"
private const val CLOSERS = "」』）)】"

/** The sentence of [text] around the word from [start] until [end]. */
fun sentenceAround(text: String, start: Int, end: Int): WordContext {
    val from = start.coerceIn(0, text.length)
    val to = end.coerceIn(from, text.length)
    var head = from
    while (head > 0 && text[head - 1] !in SENTENCE_ENDS) head--
    // A closing quote or bracket belongs to the sentence before it.
    while (head < from && text[head] in CLOSERS) head++
    while (head < from && text[head].isWhitespace()) head++
    var tail = to
    while (tail < text.length && (tail == 0 || text[tail - 1] !in SENTENCE_ENDS)) tail++
    while (tail < text.length && text[tail] in CLOSERS) tail++
    while (tail > to && text[tail - 1].isWhitespace()) tail--
    return WordContext(text.substring(head, tail), from - head, to - head)
}

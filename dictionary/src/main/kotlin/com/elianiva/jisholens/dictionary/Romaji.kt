package com.elianiva.jisholens.dictionary

/** Reads Latin letters as Japanese, so a search for `aimai` finds 曖昧. */
object Romaji {
    /**
     * Every hiragana spelling that [text] can stand for, likeliest first, or none when a part
     * of it cannot be Japanese, as in `hello`. Hepburn writes とう and とお both as `tō`, and
     * ず and づ both as `zu`.
     */
    fun readings(text: String): List<String> {
        val input = text.lowercase()
        val spellings = if ('ō' in input) listOf(input.replace("ō", "ou"), input.replace("ō", "oo")) else listOf(input)
        val kana = spellings.mapNotNull(::toHiragana)
        return (kana + kana.map { it.replace('ず', 'づ').replace("じ", "ぢ") }).distinct()
    }

    /**
     * [text] in hiragana, or null when any part of it cannot be Japanese. Takes Hepburn, the
     * spellings of a Japanese keyboard such as `si` and `ltu`, and long vowels written as `ō`,
     * `ou`, or `o-`.
     */
    fun toHiragana(text: String): String? {
        val input = LONG_VOWELS.entries.fold(text.lowercase()) { line, (long, vowels) -> line.replace(long, vowels) }
        val kana = StringBuilder(input.length)
        var at = 0
        while (at < input.length) {
            val letter = input[at]
            val next = input.getOrNull(at + 1)
            val size = (minOf(4, input.length - at) downTo 1).firstOrNull { input.substring(at, at + it) in SYLLABLES }
            when {
                size != null -> {
                    kana.append(SYLLABLES[input.substring(at, at + size)])
                    at += size
                }
                letter == '-' && kana.isNotEmpty() -> {
                    kana.append('ー')
                    at++
                }
                // `nn` and `n'` are one ん, and so is an n before a consonant or at the end.
                letter == 'n' -> {
                    kana.append('ん')
                    at += if (next == '\'' || next == 'n' && input.getOrNull(at + 2).let { it == null || it !in "aiueoy" }) 2 else 1
                }
                // Older Hepburn writes ん before b and p as m, as in shimbun.
                letter == 'm' && (next == 'b' || next == 'p') -> {
                    kana.append('ん')
                    at++
                }
                // A small っ doubles the next consonant. Hepburn writes it as t before ch.
                letter in 'b'..'z' && letter !in "aiueo" && (letter == next || letter == 't' && next == 'c') -> {
                    kana.append('っ')
                    at++
                }
                else -> return null
            }
        }
        return kana.toString().takeIf { it.isNotEmpty() }
    }

    private val LONG_VOWELS = mapOf("ā" to "aa", "ī" to "ii", "ū" to "uu", "ē" to "ei", "ō" to "ou")

    private val SYLLABLES: Map<String, String> = buildMap {
        fun row(consonant: String, kana: String) = "aiueo".forEachIndexed { index, vowel ->
            val syllable = kana[index]
            if (syllable != '　') put("$consonant$vowel", syllable.toString())
        }
        row("", "あいうえお")
        row("k", "かきくけこ")
        row("g", "がぎぐげご")
        row("s", "さしすせそ")
        row("z", "ざじずぜぞ")
        row("t", "たちつてと")
        row("d", "だぢづでど")
        row("n", "なにぬねの")
        row("h", "はひふへほ")
        row("b", "ばびぶべぼ")
        row("p", "ぱぴぷぺぽ")
        row("m", "まみむめも")
        row("y", "や　ゆ　よ")
        row("r", "らりるれろ")
        row("w", "わ　　　を")
        row("x", "ぁぃぅぇぉ")
        putAll(mapOf("shi" to "し", "chi" to "ち", "tsu" to "つ", "fu" to "ふ", "ji" to "じ", "vu" to "ゔ"))
        putAll(mapOf("xtu" to "っ", "ltu" to "っ", "xtsu" to "っ", "ltsu" to "っ"))
        // Each of these takes a small ゃ, ゅ, or ょ.
        val glides = mapOf(
            "ky" to "き", "gy" to "ぎ", "sh" to "し", "sy" to "し", "j" to "じ", "jy" to "じ", "zy" to "じ", "ch" to "ち", "ty" to "ち",
            "cy" to "ち", "dy" to "ぢ", "ny" to "に", "hy" to "ひ", "by" to "び", "py" to "ぴ", "my" to "み", "ry" to "り",
        )
        for ((consonant, kana) in glides) {
            put("${consonant}a", "${kana}ゃ")
            put("${consonant}u", "${kana}ゅ")
            put("${consonant}o", "${kana}ょ")
        }
        // Loanword sounds.
        for ((consonant, kana) in mapOf("sh" to "し", "ch" to "ち", "j" to "じ")) put("${consonant}e", "${kana}ぇ")
        for ((vowel, small) in mapOf("a" to "ぁ", "i" to "ぃ", "e" to "ぇ", "o" to "ぉ")) {
            put("f$vowel", "ふ$small")
            put("v$vowel", "ゔ$small")
        }
        putAll(mapOf("wi" to "うぃ", "we" to "うぇ", "thi" to "てぃ", "dhi" to "でぃ"))
    }
}

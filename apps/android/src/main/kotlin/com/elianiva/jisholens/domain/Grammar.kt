package com.elianiva.jisholens.domain

/**
 * A word's part-of-speech codes as a reader meets them in the word itself, so the card
 * can show ら り る れ ろ and を instead of "5-dan transitive".
 */
data class Grammar(
    /** For a verb, the kana its ending moves through: ら り る れ ろ for 怒る, only る for 食べる. */
    val endings: List<Char>,
    /** The dictionary form's last kana, one of [endings]. */
    val ending: Char?,
    val noun: Boolean,
    /** What the word takes as a whole: する for a suru noun, の or な for an adjectival noun. */
    val forms: List<String>,
    /** を when the word takes an object, が when it takes none; both when its senses differ. */
    val particles: List<Char>,
) {
    val godan: Boolean get() = endings.size > 1
    val isEmpty: Boolean get() = endings.isEmpty() && !noun && forms.isEmpty() && particles.isEmpty()
}

/** Reads JMdict codes such as `v5r`, `v1`, `vs`, `adj-no`, `vt`, and `vi`. */
fun grammarOf(codes: Collection<String>, reading: String): Grammar {
    val last = reading.lastOrNull()
    val endings = when {
        codes.any { it.startsWith("v5") } -> GodanRows[last].orEmpty()
        codes.any { it == "v1" || it == "v1-s" } -> listOf('る')
        else -> emptyList()
    }
    return Grammar(
        endings = endings,
        ending = last?.takeIf { it in endings },
        noun = "n" in codes,
        forms = buildList {
            if ("vs" in codes) add("する")
            if ("adj-no" in codes) add("の")
            if ("adj-na" in codes) add("な")
        },
        particles = buildList {
            if ("vt" in codes) add('を')
            if ("vi" in codes) add('が')
        },
    )
}

/** The row of kana a godan ending moves through, by the dictionary form's last kana. う uses わ for its negative. */
private val GodanRows: Map<Char, List<Char>> = listOf(
    "わいうえお", "かきくけこ", "がぎぐげご", "さしすせそ", "たちつてと",
    "なにぬねの", "ばびぶべぼ", "まみむめも", "らりるれろ",
).associate { row -> row[2] to row.toList() }

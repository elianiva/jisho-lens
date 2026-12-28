package com.elianiva.jisholens.domain

/** True for the CJK ideograph blocks; kana, Latin, and punctuation are not kanji. */
fun isKanji(codePoint: Int): Boolean = codePoint in 0x3400..0x4DBF ||
    codePoint in 0x4E00..0x9FFF ||
    codePoint in 0xF900..0xFAFF ||
    codePoint in 0x20000..0x3FFFF

/** True for kana, kanji, and the marks that stand in for them, such as 々. */
fun isJapanese(codePoint: Int): Boolean =
    isKanji(codePoint) || codePoint in 0x3040..0x30FF || codePoint in 0xFF66..0xFF9F

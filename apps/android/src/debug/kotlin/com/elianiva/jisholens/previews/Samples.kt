package com.elianiva.jisholens.previews

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.elianiva.jisholens.data.TextLineBox
import com.elianiva.jisholens.core.DictionaryRecord
import com.elianiva.jisholens.core.RubySegment
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.domain.WordMemory
import com.elianiva.jisholens.domain.EntryTag
import com.elianiva.jisholens.domain.KanjiDetail
import com.elianiva.jisholens.domain.KanjiStats
import com.elianiva.jisholens.domain.PitchAccent
import com.elianiva.jisholens.domain.ScanWord
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import java.time.ZoneId
import java.time.ZonedDateTime

// The 411 by 891 dp preview screen at the page's 0.411 scale.
private const val SCREEN_HEIGHT = 2168
private const val SCREEN_TOP = 803f

/** Sample content shared by the previews and the screenshot tests. */
internal object Samples {
    private fun glossary(json: String): JsonArray = Json.parseToJsonElement(json) as JsonArray

    val taberu = Entry(
        termId = 1,
        dictionaryId = 1,
        dictionaryTitle = "Jitendex",
        expression = "食べる",
        reading = "たべる",
        ruby = listOf(RubySegment("食", "た"), RubySegment("べ"), RubySegment("る")),
        tags = listOf(
            EntryTag("v1", "Ichidan verb"),
            EntryTag("vt", "Transitive verb"),
            EntryTag("common", "Common word"),
        ),
        glossary = glossary(
            """
            [{"type":"structured-content","content":[
              {"tag":"ul","content":[
                {"tag":"li","content":"to eat"},
                {"tag":"li","content":"to live on (e.g. a salary), to live off, to subsist on"},
                {"tag":"li","content":["to make a living ","(","see ",{"tag":"a","href":"?query=暮らす&wildcards=off","content":"暮らす"},")"]}
              ]}
            ]}]
            """.trimIndent(),
        ),
        senses = listOf("to eat", "to live on (e.g. a salary), to live off, to subsist on", "to make a living (see 暮らす)"),
        partsOfSpeech = emptyList(),
        frequency = 412.0,
        score = 10.0,
        deinflection = null,
        pitch = listOf(PitchAccent(reading = "たべる", position = 2)),
    )

    val taberareta = taberu.copy(
        termId = 2,
        deinflection = "食べさせられた",
        // The deinflector records reasons as it peels the surface back, so the last
        // one applied, causative, is the last item in this list.
        deinflectionReasons = listOf("past", "(unstressed infinitive)", "passive/potential", "causative"),
        deinflectionForms = listOf("食べさせられた", "食べさせられ", "食べさせられる", "食べさせる", "食べる"),
    )

    /** A suru noun as Jitendex writes it: part-of-speech pills beside each sense group's gloss lists. */
    val gousei = Entry(
        termId = 6,
        dictionaryId = 1,
        dictionaryTitle = "Jitendex",
        expression = "合成",
        reading = "ごうせい",
        ruby = listOf(RubySegment("合成", "ごうせい")),
        tags = emptyList(),
        glossary = glossary(
            """
            [{"type":"structured-content","content":[{"tag":"ol","content":[
              {"tag":"li","data":{"content":"sense-group"},"content":[
                {"tag":"span","data":{"code":"n","content":"part-of-speech-info"},"content":"noun"},
                {"tag":"span","data":{"code":"vs","content":"part-of-speech-info"},"content":"suru"},
                {"tag":"span","data":{"code":"vt","content":"part-of-speech-info"},"content":"transitive"},
                {"tag":"span","data":{"code":"adj-no","content":"part-of-speech-info"},"content":"no-adj"},
                {"tag":"ol","content":[{"tag":"li","data":{"content":"sense"},"content":[
                  {"tag":"ul","data":{"content":"glossary"},"content":[
                    {"tag":"li","content":"composition"},{"tag":"li","content":"synthesis"},
                    {"tag":"li","content":"compounding"},{"tag":"li","content":"combining"}
                  ]}
                ]}]}
              ]},
              {"tag":"li","data":{"content":"sense-group"},"content":[
                {"tag":"span","data":{"code":"n","content":"part-of-speech-info"},"content":"noun"},
                {"tag":"ol","content":[
                  {"tag":"li","data":{"content":"sense"},"content":[{"tag":"ul","data":{"content":"glossary"},"content":[{"tag":"li","content":"composite photo"}]}]},
                  {"tag":"li","data":{"content":"sense"},"content":[{"tag":"ul","data":{"content":"glossary"},"content":[{"tag":"li","content":"(function) composition"}]}]}
                ]}
              ]}
            ]}]}]
            """.trimIndent(),
        ),
        senses = listOf("composition, synthesis, compounding, combining", "composite photo", "(function) composition"),
        partsOfSpeech = listOf("n", "vs", "vt", "adj-no"),
        frequency = 6120.0,
        score = 8.0,
        deinflection = null,
    )

    /**
     * 配る exactly as Jitendex 2026.11 writes it, reached from 配ってる: two sense groups, the
     * second limited to one spelling, a lone gloss list as one object, examples, a note, the
     * forms table, and the attribution links.
     */
    val kubaru = Entry(
        termId = 7,
        dictionaryId = 1,
        dictionaryTitle = "Jitendex",
        expression = "配る",
        reading = "くばる",
        ruby = listOf(RubySegment("配", "くば"), RubySegment("る")),
        tags = listOf(EntryTag("★", "High priority form"), EntryTag("priority form", "High priority form")),
        glossary = glossary(
            """
            [{"type": "structured-content", "content": [{"tag": "ul", "lang": "ja", "data": {"content": "sense-groups"}, "content": [{"tag": "li", "data": {"content": "sense-group"}, "content": [{"tag": "span", "title": "Godan verb with 'ru' ending", "data": {"class": "tag", "code": "v5r", "content": "part-of-speech-info"}, "content": "5-dan"}, {"tag": "span", "title": "transitive verb", "data": {"class": "tag", "code": "vt", "content": "part-of-speech-info"}, "content": "transitive"}, {"tag": "ol", "content": [{"tag": "li", "style": {"listStyleType": "\"①\""}, "data": {"content": "sense"}, "content": [{"tag": "ul", "data": {"content": "glossary"}, "content": [{"tag": "li", "content": "to distribute"}, {"tag": "li", "content": "to hand out"}, {"tag": "li", "content": "to deliver"}, {"tag": "li", "content": "to deal out"}, {"tag": "li", "content": "to serve out"}]}, {"tag": "div", "data": {"content": "extra-info"}, "content": {"tag": "div", "content": [{"tag": "div", "data": {"class": "extra-box", "content": "example-sentence", "sentence-key": "配られる", "source": "213306", "source-type": "tat"}, "content": [{"tag": "div", "data": {"content": "example-sentence-a"}, "content": {"tag": "span", "lang": "ja", "content": ["そのお金は困っている人に", {"tag": "span", "data": {"content": "example-keyword"}, "content": "配られる"}, "べきだ。"]}}, {"tag": "div", "data": {"content": "example-sentence-b"}, "content": [{"tag": "span", "lang": "en", "content": "The money should be distributed to those in need."}, {"tag": "span", "data": {"content": "attribution-footnote"}, "content": "[1]"}]}]}, {"tag": "div", "data": {"class": "extra-box", "content": "example-sentence", "sentence-key": "配った", "source": "141678", "source-type": "tat"}, "content": [{"tag": "div", "data": {"content": "example-sentence-a"}, "content": {"tag": "span", "lang": "ja", "content": ["先生はテスト用紙を", {"tag": "span", "data": {"content": "example-keyword"}, "content": "配った"}, "。"]}}, {"tag": "div", "data": {"content": "example-sentence-b"}, "content": [{"tag": "span", "lang": "en", "content": "The teacher handed out the tests."}, {"tag": "span", "data": {"content": "attribution-footnote"}, "content": "[2]"}]}]}, {"tag": "div", "data": {"class": "extra-box", "content": "example-sentence", "sentence-key": "配っている", "source": "216912", "source-type": "tat"}, "content": [{"tag": "div", "data": {"content": "example-sentence-a"}, "content": {"tag": "span", "lang": "ja", "content": ["サーカスで、", {"tag": "ruby", "content": ["商", {"tag": "rt", "content": "しょう"}]}, {"tag": "ruby", "content": ["品", {"tag": "rt", "content": "ひん"}]}, "としておもちゃを", {"tag": "span", "data": {"content": "example-keyword"}, "content": [{"tag": "ruby", "content": ["配", {"tag": "rt", "content": "くば"}]}, "っている"]}, "。"]}}, {"tag": "div", "data": {"content": "example-sentence-b"}, "content": [{"tag": "span", "lang": "en", "content": "Circuses offer toys for prizes."}, {"tag": "span", "data": {"content": "attribution-footnote"}, "content": "[3]"}]}]}]}}]}, {"tag": "li", "style": {"listStyleType": "\"②\""}, "data": {"content": "sense"}, "content": {"tag": "ul", "data": {"content": "glossary"}, "content": [{"tag": "li", "content": "to allot"}, {"tag": "li", "content": "to allocate"}, {"tag": "li", "content": "to place (staff, soldiers, etc.)"}, {"tag": "li", "content": "to station"}]}}]}]}, {"tag": "li", "data": {"content": "sense-group"}, "content": [{"tag": "span", "title": "Godan verb with 'ru' ending", "data": {"class": "tag", "code": "v5r", "content": "part-of-speech-info"}, "content": "5-dan"}, {"tag": "span", "title": "transitive verb", "data": {"class": "tag", "code": "vt", "content": "part-of-speech-info"}, "content": "transitive"}, {"tag": "span", "title": "valid only for these forms and/or readings", "content": [{"tag": "span", "data": {"class": "form-special"}, "content": "〔"}, {"tag": "span", "lang": "ja", "content": "配る only"}, {"tag": "span", "data": {"class": "form-special"}, "content": "〕"}]}, {"tag": "ol", "content": {"tag": "li", "style": {"listStyleType": "\"③\""}, "data": {"content": "sense"}, "content": [{"tag": "ul", "data": {"content": "glossary"}, "content": [{"tag": "li", "content": "to direct (attention, care, etc.)"}, {"tag": "li", "content": "to pay (attention)"}, {"tag": "li", "content": "to disseminate (warnings)"}]}, {"tag": "div", "data": {"content": "extra-info"}, "content": {"tag": "div", "data": {"class": "extra-box", "content": "sense-note"}, "content": [{"tag": "div", "data": {"class": "extra-label", "content": "sense-note-label"}, "content": "Note"}, {"tag": "div", "data": {"class": "extra-content", "content": "sense-note-content"}, "content": "as 気を〜, 目を〜, etc."}]}}]}}]}, {"tag": "li", "data": {"content": "forms"}, "content": [{"tag": "span", "title": "spelling and reading variants", "data": {"class": "tag", "content": "forms-label"}, "content": "forms"}, {"tag": "table", "content": [{"tag": "tr", "data": {"content": "forms-col-senses-row"}, "content": [{"tag": "th", "rowSpan": 2}, {"tag": "th", "content": {"tag": "span", "title": "form applies to every sense number above", "content": "＊"}}, {"tag": "th", "content": {"tag": "span", "title": "form applies only to these sense numbers", "content": "①②"}}]}, {"tag": "tr", "data": {"content": "forms-header-row"}, "content": [{"tag": "th", "content": "配る"}, {"tag": "th", "content": "賦る"}]}, {"tag": "tr", "content": [{"tag": "th", "content": "くばる"}, {"tag": "td", "data": {"class": "form-pri"}, "content": {"tag": "span", "title": "high priority form"}}, {"tag": "td", "data": {"class": "form-rare"}, "content": {"tag": "span", "title": "rarely used form"}}]}]}]}]}, {"tag": "div", "data": {"content": "attribution"}, "content": [{"tag": "a", "href": "https://www.edrdg.org/jmwsgi/entr.py?svc=jmdict&q=1472990", "content": "JMdict"}, " | Tatoeba ", {"tag": "a", "href": "https://tatoeba.org/en/sentences/show/213306", "content": "[1]"}, {"tag": "a", "href": "https://tatoeba.org/en/sentences/show/141678", "content": "[2]"}, {"tag": "a", "href": "https://tatoeba.org/en/sentences/show/216912", "content": "[3]"}]}]}]
            """.trimIndent(),
        ),
        senses = listOf("to distribute, to hand out, to deliver, to deal out, to serve out", "to allot, to allocate, to place (staff, soldiers, etc.), to station", "to direct (attention, care, etc.), to pay (attention), to disseminate (warnings)"),
        partsOfSpeech = listOf("v5r", "vt"),
        frequency = 3120.0,
        score = 9.0,
        deinflection = "配ってる",
        deinflectionReasons = listOf("teru (teiru)"),
        deinflectionForms = listOf("配ってる", "配る"),
    )

    val tabeta = taberu.copy(
        termId = 5,
        deinflection = "食べた",
        surfaceRuby = listOf(RubySegment("食", "た"), RubySegment("べた")),
        deinflectionReasons = listOf("past"),
        deinflectionForms = listOf("食べた", "食べる"),
    )

    val miru = Entry(
        termId = 3,
        dictionaryId = 2,
        dictionaryTitle = "JMdict",
        expression = "見る",
        reading = "みる",
        ruby = listOf(RubySegment("見", "み"), RubySegment("る")),
        tags = listOf(EntryTag("v1", "Ichidan verb"), EntryTag("vt", "Transitive verb")),
        glossary = glossary(
            """
            [{"type":"structured-content","content":[{"tag":"ol","content":[
              {"tag":"li","content":"to see, to look, to watch, to view"},
              {"tag":"li","content":"to examine, to look over, to check"},
              {"tag":"li","content":"to judge, to consider, to assess"}
            ]}]}]
            """.trimIndent(),
        ),
        senses = listOf("to see, to look, to watch, to view", "to examine, to look over, to check", "to judge, to consider, to assess"),
        partsOfSpeech = emptyList(),
        frequency = 28.0,
        score = 9.0,
        deinflection = null,
        pitch = listOf(PitchAccent(reading = "みる", position = 1)),
    )

    val nihongo = Entry(
        termId = 4,
        dictionaryId = 1,
        dictionaryTitle = "Jitendex",
        expression = "日本語",
        reading = "にほんご",
        ruby = listOf(RubySegment("日本語", "にほんご")),
        tags = listOf(EntryTag("n", "Noun"), EntryTag("common", "Common word")),
        glossary = glossary("""["Japanese (language)"]"""),
        senses = listOf("Japanese (language)"),
        partsOfSpeech = emptyList(),
        frequency = 1204.0,
        score = 9.0,
        deinflection = null,
        pitch = listOf(PitchAccent(reading = "にほんご", position = 0)),
    )

    val dictionaries = listOf(
        DictionaryRecord(1, "Jitendex", "2026-10-01", true, counts = mapOf("terms" to 295_132, "kanji" to 0)),
        DictionaryRecord(2, "JMdict (English)", "2026.10.29", true, counts = mapOf("terms" to 214_880)),
        DictionaryRecord(3, "KANJIDIC", "2026-06", false, counts = mapOf("kanji" to 13_108)),
        DictionaryRecord(
            id = 4,
            title = "Jiten",
            revision = "26-11-01",
            enabled = true,
            counts = mapOf("termMeta" to 591_886),
            modes = setOf("freq"),
        ),
        DictionaryRecord(
            id = 5,
            title = "Wadoku Pitch Accent",
            revision = "20260705.01",
            enabled = true,
            counts = mapOf("termMeta" to 409_568),
            modes = setOf("pitch"),
        ),
    )

    /** The shape of the preview phone, as a screenshot of its whole screen would be. */
    val screenPage: Pair<Bitmap, List<TextLineBox>> by lazy { scanPage(height = SCREEN_HEIGHT, top = SCREEN_TOP) }

    /** The same page in a reader's night mode, for the dark lens previews. */
    val darkScreenPage: Pair<Bitmap, List<TextLineBox>> by lazy { scanPage(dark = true, height = SCREEN_HEIGHT, top = SCREEN_TOP) }

    /** A drawn page of Japanese text, so the scan screen can be shown without a camera. */
    fun scanPage(dark: Boolean = false, height: Int = 1400, top: Float = 420f): Pair<Bitmap, List<TextLineBox>> {
        val bitmap = Bitmap.createBitmap(1000, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(if (dark) Color.rgb(30, 28, 32) else Color.rgb(246, 240, 226))
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) Color.rgb(232, 226, 214) else Color.rgb(40, 36, 40)
            textSize = 78f
        }
        val lines = listOf("昨日、友達と", "ラーメンを食べた。", "とても美味しかった。")
        val boxes = lines.mapIndexed { index, text ->
            val baseline = top + index * 170f
            canvas.drawText(text, 90f, baseline, ink)
            val width = ink.measureText(text).toInt()
            val rect = Rect(90, (baseline - 78).toInt(), 90 + width, (baseline + 18).toInt())
            TextLineBox(text, rect, emptyList())
        }
        return bitmap to boxes
    }

    val ramen = nihongo.copy(
        termId = 7,
        expression = "ラーメン",
        reading = "らーめん",
        ruby = listOf(RubySegment("ラーメン")),
        tags = listOf(EntryTag("n", "Noun")),
        glossary = glossary("""["ramen (Chinese-style noodles)"]"""),
        senses = listOf("ramen (Chinese-style noodles)"),
        partsOfSpeech = emptyList(),
        frequency = 3410.0,
    )

    val oishii = taberu.copy(
        termId = 8,
        expression = "美味しい",
        reading = "おいしい",
        ruby = listOf(RubySegment("美味", "おい"), RubySegment("し"), RubySegment("い")),
        tags = listOf(EntryTag("adj-i", "I-adjective")),
        glossary = glossary("""["delicious", "tasty", "sweet"]"""),
        senses = listOf("delicious", "tasty", "sweet"),
        partsOfSpeech = emptyList(),
        frequency = 980.0,
    )

    val oishikatta = oishii.copy(
        termId = 9,
        deinflection = "美味しかった",
        surfaceRuby = listOf(RubySegment("美味", "おい"), RubySegment("しかった")),
        deinflectionReasons = listOf("past"),
        deinflectionForms = listOf("美味しかった", "美味しい"),
    )

    val scanWords = listOf(
        ScanWord("ラーメン", 0, 4, listOf(ramen)),
        ScanWord("を", 4, 5, emptyList()),
        ScanWord("食べた", 5, 8, listOf(tabeta)),
    )

    val yesterday = taberu.copy(
        termId = 11,
        expression = "昨日",
        reading = "きのう",
        ruby = listOf(RubySegment("昨日", "きのう")),
        surfaceRuby = listOf(RubySegment("昨日", "きのう")),
        tags = listOf(EntryTag("n", "Noun")),
        glossary = glossary("""["yesterday"]"""),
        senses = listOf("yesterday"),
        partsOfSpeech = emptyList(),
        frequency = 620.0,
    )

    val friend = taberu.copy(
        termId = 12,
        expression = "友達",
        reading = "ともだち",
        ruby = listOf(RubySegment("友達", "ともだち")),
        surfaceRuby = listOf(RubySegment("友達", "ともだち")),
        tags = listOf(EntryTag("n", "Noun")),
        glossary = glossary("""["friend", "companion"]"""),
        senses = listOf("friend", "companion"),
        partsOfSpeech = emptyList(),
        frequency = 910.0,
    )

    val food = taberu.copy(
        termId = 13,
        expression = "食べ物",
        reading = "たべもの",
        ruby = listOf(RubySegment("食", "た"), RubySegment("べ"), RubySegment("物", "もの")),
        tags = listOf(EntryTag("n", "Noun")),
        glossary = glossary("""["food", "things to eat"]"""),
        senses = listOf("food", "things to eat"),
        partsOfSpeech = emptyList(),
        frequency = 1720.0,
        pitch = listOf(PitchAccent(reading = "たべもの", position = 0)),
    )

    val kanji = KanjiDetail(
        character = "食",
        onyomi = listOf("ショク", "ジキ"),
        kunyomi = listOf("く.う", "た.べる"),
        meanings = "eat; food",
        tags = listOf(EntryTag("jouyou", "Included in the regular-use list"), EntryTag("freq", "Frequency")),
        dictionaryTitle = "KANJIDIC",
        stats = KanjiStats(grade = 2, jlpt = 4, frequency = 1509, strokes = 9, radical = "食"),
    )

    val kanjiWords = listOf(taberu, food)

    val tokyo: ZoneId = ZoneId.of("Asia/Tokyo")
    val noon: Long = ZonedDateTime.of(2026, 12, 10, 12, 0, 0, 0, tokyo).toInstant().toEpochMilli()

    /** A week of lookups, newest first. The first one is due for recall. */
    val memories: List<WordMemory> = run {
        val hour = 3_600_000L
        fun word(word: String, reading: String, gloss: String, vararg hoursAgo: Int, due: Boolean = false, sentence: String? = null) =
            WordMemory(
                expression = word,
                reading = reading,
                gloss = gloss,
                contexts = listOfNotNull(sentence?.let { WordContext(it, it.indexOf(word), it.indexOf(word) + word.length) }),
                times = hoursAgo.map { noon - it * hour },
                due = if (due) noon else noon + 24 * hour,
            )
        listOf(
            word("食べる", "たべる", "to eat", 1),
            word("友達", "ともだち", "friend, companion", 2, 30, 80),
            word("我慢", "がまん", "patience, endurance, perseverance", 3, 50, 75, 122, due = true, sentence = "もう少しだけ我慢してください。"),
            word("ラーメン", "", "ramen", 4),
            word("昨日", "きのう", "yesterday", 5),
            word("曖昧", "あいまい", "vague, ambiguous, unclear", 26, 74, due = true),
            word("勉強", "べんきょう", "study", 27),
            word("辞書", "じしょ", "dictionary", 28),
            word("雨", "あめ", "rain", 51),
            word("傘", "かさ", "umbrella", 74),
            word("猫", "ねこ", "cat", 98),
        )
    }

    val common: List<Entry> = listOf(
        Triple("影響", "えいきょう", "influence, effect"),
        Triple("状態", "じょうたい", "state, condition, situation"),
        Triple("普段", "ふだん", "usual, everyday, habitual"),
        Triple("結局", "けっきょく", "after all, in the end"),
        Triple("確認", "かくにん", "confirmation, verification"),
        Triple("諦める", "あきらめる", "to give up, to abandon (hope, plans)"),
    ).mapIndexed { index, (word, reading, gloss) ->
        nihongo.copy(termId = 900L + index, expression = word, reading = reading, glossary = glossary("""["$gloss"]"""), senses = listOf(gloss))
    }

    val readerLines = listOf(
        "昨日、友達とラーメンを食べた。",
        "とても美味しかった。",
        "また行きたい。",
    )
}

package com.elianiva.jisholens.dictionary

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Turns Yomitan glossary and meaning JSON into readable text in one pass.
 *
 * The importer runs this over raw bank text, so it works on a range of a string
 * rather than a parsed tree. Keys that carry markup or metadata (`tag`, `type`,
 * `path`, ...) are skipped; everything else contributes text.
 */
object Glossary {
    private val htmlTag = Regex("<[^>]*>")
    private val ignoredKeys = listOf("tag", "type", "style", "path", "lang", "data", "class", "href", "title")
    private val readingTags = setOf("rt", "rp")
    private val droppedSections = setOf("extra-info", "attribution", "attribution-footnote")
    private val blockTags = setOf("li", "div", "p", "tr", "td", "th", "summary", "br")

    fun text(glossary: JsonElement): String = text(glossary.toString())

    /** The sense strings of a glossary: plain strings, or the items of Jitendex's `glossary` lists. */
    fun senses(glossary: JsonElement): List<String> = ArrayList<String>().also { senseItems(glossary, it) }

    private fun senseItems(glossary: JsonElement, out: MutableList<String>) {
        when (glossary) {
            is JsonArray -> glossary.forEach { senseItems(it, out) }
            is JsonPrimitive -> if (glossary.isString) out.add(glossary.content)
            is JsonObject -> collectGlossaryLists(glossary, out)
            else -> Unit
        }
    }

    /**
     * One line per sense, its glosses joined with commas: "composition, synthesis". Only
     * Jitendex's `glossary` lists count, so the part-of-speech pills beside them stay out.
     * Empty for a glossary without those lists.
     */
    fun senseLines(glossary: JsonElement): List<String> = ArrayList<String>().also { out ->
        collectGlossaryLists(glossary, out, joined = true)
    }

    private fun collectGlossaryLists(element: JsonElement, out: MutableList<String>, joined: Boolean = false) {
        when (element) {
            is JsonArray -> element.forEach { collectGlossaryLists(it, out, joined) }
            is JsonObject -> {
                val marker = ((element["data"] as? JsonObject)?.get("content") as? JsonPrimitive)?.contentOrNull
                val content = element["content"]
                when {
                    marker == "glossary" -> {
                        val items = when (content) {
                            is JsonArray -> content.map { text(it) }
                            null -> emptyList()
                            else -> listOf(text(content))
                        }.filter(String::isNotBlank)
                        if (joined) {
                            if (items.isNotEmpty()) out.add(items.joinToString(", "))
                        } else {
                            out.addAll(items)
                        }
                    }
                    marker == "extra-info" || marker == "attribution" -> Unit
                    content != null -> collectGlossaryLists(content, out, joined)
                }
            }
            else -> Unit
        }
    }

    /**
     * The part-of-speech codes that Jitendex puts in its structured content,
     * such as `n`, `vs`, `vt`, or `adj-na`: the `code` of every
     * `"data": {"content": "part-of-speech-info"}` object.
     *
     * JMdict writes those codes into the term's `rules` and `definitionTags`
     * columns, but Jitendex leaves both empty and keeps the tags in the
     * glossary instead. This reads the raw text without building a tree, so
     * the importer can run it over every term.
     */
    fun partOfSpeechTags(json: CharSequence, start: Int = 0, end: Int = json.length): Set<String> {
        val tags = HashSet<String>()
        // One slot per open container, as parallel arrays: whether it is an object, whether it
        // is the value of a `data` key, whether it says part-of-speech-info, its `code`, and
        // which of those keys its next value belongs to.
        var capacity = 16
        var isObject = BooleanArray(capacity)
        var isData = BooleanArray(capacity)
        var isMarked = BooleanArray(capacity)
        var codes = arrayOfNulls<String>(capacity)
        var keys = IntArray(capacity)
        var depth = 0
        var index = start
        while (index < end) {
            when (json[index]) {
                '{', '[' -> {
                    if (depth == capacity) {
                        capacity *= 2
                        isObject = isObject.copyOf(capacity)
                        isData = isData.copyOf(capacity)
                        isMarked = isMarked.copyOf(capacity)
                        codes = codes.copyOf(capacity)
                        keys = keys.copyOf(capacity)
                    }
                    val parentKey = if (depth > 0) keys[depth - 1] else KEY_OTHER
                    if (depth > 0) keys[depth - 1] = KEY_OTHER
                    isObject[depth] = json[index] == '{'
                    isData[depth] = parentKey == KEY_DATA
                    isMarked[depth] = false
                    codes[depth] = null
                    keys[depth] = KEY_OTHER
                    depth++
                    index++
                }
                '}', ']' -> {
                    if (depth > 0) {
                        depth--
                        if (isData[depth] && isMarked[depth]) codes[depth]?.let(tags::add)
                    }
                    index++
                }
                '"' -> {
                    val stringStart = index
                    index = endOfString(json, index, end)
                    if (depth == 0 || !isObject[depth - 1]) continue
                    val slot = depth - 1
                    if (isKey(json, index, end)) {
                        keys[slot] = when {
                            matchesKey(json, stringStart, index, "data") -> KEY_DATA
                            matchesKey(json, stringStart, index, "content") -> KEY_CONTENT
                            matchesKey(json, stringStart, index, "code") -> KEY_CODE
                            else -> KEY_OTHER
                        }
                    } else {
                        when (keys[slot]) {
                            KEY_CONTENT -> if (matchesKey(json, stringStart, index, PART_OF_SPEECH)) isMarked[slot] = true
                            KEY_CODE -> codes[slot] = decode(json, stringStart, index)
                        }
                        keys[slot] = KEY_OTHER
                    }
                }
                else -> index++
            }
        }
        return tags
    }

    private const val KEY_OTHER = 0
    private const val KEY_DATA = 1
    private const val KEY_CONTENT = 2
    private const val KEY_CODE = 3
    private const val PART_OF_SPEECH = "part-of-speech-info"

    fun text(json: CharSequence, start: Int = 0, end: Int = json.length): String {
        val builder = StringBuilder(64)
        scan(json, start, end, builder)
        return collapse(builder)
    }

    private fun scan(json: CharSequence, start: Int, end: Int, output: StringBuilder) {
        val containers = ArrayList<Container>(8)
        var index = start
        while (index < end) {
            when (val character = json[index]) {
                '{', '[' -> {
                    val parent = containers.lastOrNull()
                    val suppressed = parent != null && (parent.suppressed || (parent.isObject && parent.keySuppressed))
                    containers.add(Container(character == '{', suppressed))
                    if (parent != null) {
                        parent.keySuppressed = false
                        parent.tagPending = false
                    }
                    index++
                }
                '}' -> {
                    if (containers.isNotEmpty()) {
                        val closed = containers.removeAt(containers.size - 1)
                        if (closed.tag in blockTags) appendSeparator(output)
                    }
                    index++
                }
                ']' -> {
                    if (containers.isNotEmpty()) containers.removeAt(containers.size - 1)
                    index++
                }
                ',' -> {
                    val container = containers.lastOrNull()
                    if (container != null && container.isObject) {
                        container.keySuppressed = false
                    } else if (containers.size == 1) {
                        appendSeparator(output)
                    }
                    index++
                }
                '"' -> {
                    val stringStart = index
                    index = endOfString(json, index, end)
                    if (isKey(json, index, end)) {
                        val container = containers.lastOrNull()
                        if (container != null && container.isObject) {
                            // A ruby reading repeats the base text, and an example or attribution
                            // block is not a sense, so a plain-text gloss drops their content.
                            val isContent = matchesKey(json, stringStart, index, "content")
                            container.keySuppressed = isIgnoredKey(json, stringStart, index) ||
                                (isContent && (container.tag in readingTags || container.dropContent))
                            container.contentKeyPending = isContent
                            container.tagPending = matchesKey(json, stringStart, index, "tag")
                        }
                    } else {
                        val container = containers.lastOrNull()
                        val suppressed = container != null && (container.suppressed || (container.isObject && container.keySuppressed))
                        if (!suppressed) {
                            appendText(json, stringStart, index, output)
                        }
                        if (container != null && container.isObject) {
                            if (container.tagPending && index - stringStart <= 32) {
                                container.tag = decode(json, stringStart, index)
                            }
                            // `data: {"content": "extra-info"}` marks its parent element, whose own
                            // content follows the data key.
                            if (container.contentKeyPending && containers.size >= 2 && index - stringStart <= 32 &&
                                decode(json, stringStart, index) in droppedSections
                            ) {
                                containers[containers.size - 2].dropContent = true
                            }
                            container.keySuppressed = false
                            container.tagPending = false
                            container.contentKeyPending = false
                        }
                    }
                }
                else -> index++
            }
        }
    }

    private fun isKey(json: CharSequence, index: Int, end: Int): Boolean {
        var position = index
        while (position < end && json[position].isWhitespace()) position++
        return position < end && json[position] == ':'
    }

    private fun isIgnoredKey(json: CharSequence, start: Int, end: Int): Boolean {
        for (key in ignoredKeys) {
            if (matchesKey(json, start, end, key)) return true
        }
        return false
    }

    /** Compares a raw string span with a literal, without decoding it. */
    private fun matchesKey(json: CharSequence, start: Int, end: Int, literal: String): Boolean {
        if (end - start - 2 != literal.length) return false
        var index = 0
        while (index < literal.length) {
            if (json[start + 1 + index] != literal[index]) return false
            index++
        }
        return true
    }

    /** Decoded value of a string span. */
    private fun decode(json: CharSequence, start: Int, end: Int): String {
        val builder = StringBuilder(end - start)
        decodeInto(json, start, end, builder)
        return builder.toString()
    }

    private fun endOfString(json: CharSequence, start: Int, end: Int): Int {
        var index = start + 1
        var escaped = false
        while (index < end) {
            val character = json[index]
            when {
                escaped -> escaped = false
                character == '\\' -> escaped = true
                character == '"' -> return index + 1
            }
            index++
        }
        return end
    }

    /** Appends the decoded string at [start, end), including its quotes. */
    private fun appendText(json: CharSequence, start: Int, end: Int, output: StringBuilder) {
        if (end - start <= 2) return
        var position = start + 1
        val last = end - 1
        var escaped = false
        var hasMarkup = false
        while (position < last) {
            val character = json[position]
            if (character == '\\') {
                escaped = true
                break
            }
            if (character == '<') hasMarkup = true
            position++
        }
        if (!escaped) {
            while (position < last) {
                if (json[position] == '<') {
                    hasMarkup = true
                    break
                }
                position++
            }
        }

        if (!hasMarkup) {
            if (!escaped) {
                output.append(json, start + 1, last)
            } else {
                decodeInto(json, start, end, output)
            }
            output.append(' ')
            return
        }

        val textBuilder = StringBuilder(last - start)
        decodeInto(json, start, end, textBuilder)
        output.append(htmlTag.replace(textBuilder, " "))
        output.append(' ')
    }

    private fun decodeInto(json: CharSequence, start: Int, end: Int, output: StringBuilder) {
        var index = start + 1
        val last = end - 1
        while (index < last) {
            val character = json[index]
            if (character == '\\' && index + 1 < last) {
                index++
                when (val escaped = json[index]) {
                    '"', '\\', '/' -> output.append(escaped)
                    'b' -> output.append('\b')
                    'f' -> output.append('\u000C')
                    'n' -> output.append('\n')
                    'r' -> output.append('\r')
                    't' -> output.append('\t')
                    'u' -> if (index + 4 < last) {
                        output.append(json.substring(index + 1, index + 5).toInt(16).toChar())
                        index += 4
                    } else {
                        output.append(escaped)
                    }
                    else -> output.append(escaped)
                }
            } else {
                output.append(character)
            }
            index++
        }
    }

    private fun appendSeparator(output: StringBuilder) {
        while (output.isNotEmpty() && output.last() == ' ') output.setLength(output.length - 1)
        if (output.isEmpty()) return
        if (output.length >= 2 && output[output.length - 1] == ';') return
        output.append("; ")
    }

    /** Collapses runs of whitespace in place and returns the trimmed text. */
    private fun collapse(builder: StringBuilder): String {
        var write = 0
        var pendingSpace = false
        val length = builder.length
        for (read in 0 until length) {
            val character = builder[read]
            if (character == ' ' || character == '\n' || character == '\r' || character == '\t' ||
                character == '\u0000' || character == '\u000B' || character == '\u000C'
            ) {
                pendingSpace = write > 0
            } else {
                // Each string leaf ends in a space, which would split a sentence that
                // ruby markup cut into pieces. Japanese does not use spaces between words.
                if (pendingSpace && !(FtsText.isJapanese(builder[write - 1].code) && FtsText.isJapanese(character.code))) {
                    builder.setCharAt(write++, ' ')
                }
                pendingSpace = false
                builder.setCharAt(write++, character)
            }
        }
        if (write > 0 && builder[write - 1] == ';') {
            write--
            while (write > 0 && builder[write - 1] == ' ') write--
        }
        return builder.substring(0, write)
    }

    private class Container(val isObject: Boolean, val suppressed: Boolean) {
        var keySuppressed = false
        var tagPending = false
        var contentKeyPending = false
        var dropContent = false
        var tag: String? = null
    }
}

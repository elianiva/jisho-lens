package com.elianiva.jisholens.data

import com.elianiva.jisholens.domain.PitchAccent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

object TermMetaParser {
    /**
     * Reads Yomitan's `pitch` data:
     * `{"reading":"たべる","pitches":[{"position":1,"tags":[]}]}`.
     *
     * The reading is optional; callers fall back to the term's own reading.
     */
    fun pitch(data: String): List<PitchAccent> = runCatching {
        when (val element = Json.parseToJsonElement(data)) {
            is JsonObject -> {
                val reading = (element["reading"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                parseEntries(element["pitches"], reading)
            }
            else -> emptyList()
        }
    }.getOrDefault(emptyList())

    private fun parseEntries(element: JsonElement?, reading: String): List<PitchAccent> {
        val array = element as? JsonArray ?: return emptyList()
        return array.mapNotNull { entry ->
            val position = (entry as? JsonObject)?.get("position") as? JsonPrimitive
            position?.let { it.intOrNull ?: drop(it.contentOrNull.orEmpty()) }?.let { PitchAccent(reading, it) }
        }
    }

    /** The mora after which a pattern of high and low morae drops: 1 for `HLL`, 0 for `LHHH`. */
    private fun drop(pattern: String): Int? =
        if (pattern.isNotEmpty() && pattern.all { it == 'H' || it == 'L' }) pattern.indexOf("HL") + 1 else null
}

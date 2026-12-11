package com.elianiva.jisholens.dictionary

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/** A `freq` row of `term_meta`: the rank, and the one reading it counts for, if the row names one. */
data class TermFrequency(val value: Double, val reading: String?) {
    companion object {
        /**
         * Reads Yomitan's frequency data: a number, a numeric string, `{value, displayValue}`,
         * or any of those under `{reading, frequency}`. BCCWJ also writes a bare
         * `{reading, frequency: 12}`. Returns null when no number is there.
         */
        fun parse(data: String): TermFrequency? {
            val element = runCatching { Json.parseToJsonElement(data) }.getOrNull() ?: return null
            if (element is JsonObject && "frequency" in element) {
                val reading = (element["reading"] as? JsonPrimitive)?.contentOrNull
                return number(element["frequency"])?.let { TermFrequency(it, reading) }
            }
            return number(element)?.let { TermFrequency(it, null) }
        }

        private fun number(element: JsonElement?): Double? = when (element) {
            is JsonPrimitive -> element.doubleOrNull ?: element.contentOrNull?.toDoubleOrNull()
            is JsonObject -> (element["value"] as? JsonPrimitive)?.let(::number)
            else -> null
        }
    }
}

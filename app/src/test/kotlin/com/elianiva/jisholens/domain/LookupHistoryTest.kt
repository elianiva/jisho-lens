package com.elianiva.jisholens.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LookupHistoryTest {
    private val tokyo = ZoneId.of("Asia/Tokyo")
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, tokyo).toInstant().toEpochMilli()

    @Test
    fun `a repeat right away moves the time, a later repeat is a new lookup, and only the newest 500 stay`() {
        val history = emptyList<Lookup>()
            .adding("食べる", 1)
            .adding("食べる", 2)
            .adding("友達", 3)
            .adding("食べる", 4)
        assertEquals(listOf(Lookup("食べる", 4), Lookup("友達", 3), Lookup("食べる", 2)), history)

        val full = (1..MAX_LOOKUPS + 3).fold(emptyList<Lookup>()) { list, n -> list.adding("w$n", n.toLong()) }
        assertEquals(MAX_LOOKUPS, full.size)
        assertEquals("w${MAX_LOOKUPS + 3}", full.first().expression)
        assertEquals("w4", full.last().expression)
    }

    @Test
    fun `history survives encoding, even a word with a tab in it`() {
        val history = emptyList<Lookup>().adding("美味\tしい", 10).adding("ラーメン", 20)
        assertEquals(history, decodeLookups(encodeLookups(history)))
        assertEquals("美味 しい", history[1].expression)
        assertEquals(emptyList<Lookup>(), decodeLookups("garbage\n\tno time\n12\t"))
    }

    @Test
    fun `stats count days in the local zone, not UTC`() {
        // 00:30 in Tokyo on the 10th is still the 9th in UTC.
        val history = listOf(
            Lookup("c", at(10, 0, 30)),
            Lookup("b", at(9, 23, 50)),
            Lookup("a", at(7, 12)),
        )
        val stats = lookupStats(history, now = at(10, 9), zone = tokyo)
        assertEquals(1, stats.today)
        // The 6th, 7th, 8th, 9th, and 10th.
        assertEquals(listOf(false, true, false, true, true), stats.activeDays)
    }
}

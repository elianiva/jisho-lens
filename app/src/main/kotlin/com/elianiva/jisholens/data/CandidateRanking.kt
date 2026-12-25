package com.elianiva.jisholens.data

import com.elianiva.jisholens.domain.Entry

/**
 * Frequency ranks come from the dictionary's `freq` metadata, where a lower number
 * means a more common word. Entries without a rank sort last; the term score and the
 * dictionary order break the remaining ties.
 */
internal fun rankEntries(entries: List<Entry>): List<Entry> = entries
    // A word must not list one entry twice: the full entry keys its list by term and
    // dictionary, and a repeat crashes it. The lookup's first copy carries its best reading.
    .distinctBy { it.termId to it.dictionaryId }
    .sortedWith(
        compareBy<Entry> { it.frequency == null }
            .thenBy { it.frequency ?: Double.MAX_VALUE }
            .thenByDescending { it.score },
    )

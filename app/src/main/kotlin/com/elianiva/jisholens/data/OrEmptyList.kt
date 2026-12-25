package com.elianiva.jisholens.data

import kotlinx.coroutines.CancellationException

/** What [read] returns, or nothing when the dictionary cannot be read. A cancelled lookup stays cancelled. */
inline fun <T> orEmptyList(read: () -> List<T>): List<T> = try {
    read()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    emptyList()
}

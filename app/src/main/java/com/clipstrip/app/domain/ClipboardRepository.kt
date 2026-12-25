package com.clipstrip.app.domain

import kotlinx.coroutines.flow.StateFlow

/** One clipboard entry. Identity == text (duplicates are collapsed, not stacked). */
data class ClipItem(val text: String, val createdAt: Long)

const val MAX_ITEMS = 10
const val MAX_CHARS = 20_000 // hard cap per entry so a giant copy can't bloat memory/DB

interface ClipboardRepository {
    /** Hot cache: always current, newest first, never more than [MAX_ITEMS]. Safe to read on the main thread. */
    val items: StateFlow<List<ClipItem>>

    /** @return true if the list changed (false for blank text or a consecutive duplicate). */
    suspend fun add(text: String): Boolean
    suspend fun delete(text: String)
    suspend fun clear()
}

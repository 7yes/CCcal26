package com.syes.mcal3.domain.history

import kotlinx.coroutines.flow.Flow

data class HistoryEntry(
    val id: Long,
    val calculator: Int,
    val expression: String,
    /** Raw plain number, e.g. "-12.5". */
    val result: String,
    val timestamp: Long,
    val pinned: Boolean = false,
    val note: String = "",
)

interface HistoryRepository {
    /** Pinned entries first, then newest first. A blank [query] matches everything. */
    fun observe(calculator: Int, query: String = ""): Flow<List<HistoryEntry>>

    fun observeCounts(): Flow<List<Int>>

    suspend fun record(calculator: Int, expression: String, result: String, timestamp: Long)

    suspend fun setPinned(id: Long, pinned: Boolean)

    suspend fun setNote(id: Long, note: String)

    suspend fun delete(id: Long)

    /** Puts back an entry removed with [delete] (for "Undo"), keeping its id, pin and note. */
    suspend fun restore(entry: HistoryEntry)

    /** Removes every unpinned entry of [calculator]; pinned ones are kept. */
    suspend fun clearUnpinned(calculator: Int)

    suspend fun all(calculator: Int): List<HistoryEntry>

    companion object {
        /** Unpinned entries kept per calculator; pinned entries never expire. */
        const val LIMIT = 200
    }
}

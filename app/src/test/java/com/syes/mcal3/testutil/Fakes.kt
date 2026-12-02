package com.syes.mcal3.testutil

import com.syes.mcal3.domain.history.HistoryEntry
import com.syes.mcal3.domain.history.HistoryRepository
import com.syes.mcal3.domain.settings.CALCULATOR_COUNT
import com.syes.mcal3.domain.settings.SettingsRepository
import com.syes.mcal3.domain.settings.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class FakeSettingsRepository(initial: UserSettings = UserSettings()) : SettingsRepository {
    val state = MutableStateFlow(initial)
    override val settings: Flow<UserSettings> = state
    override suspend fun update(transform: (UserSettings) -> UserSettings) = state.update(transform)
}

/** In-memory history with the same ordering and limits as the Room implementation. */
class FakeHistoryRepository : HistoryRepository {
    val entries = MutableStateFlow<List<HistoryEntry>>(emptyList())
    private var nextId = 1L

    override fun observe(calculator: Int, query: String): Flow<List<HistoryEntry>> = entries.map { list ->
        list.filter { it.calculator == calculator }
            .filter { query.isBlank() || query in it.expression || query in it.result || it.note.contains(query, true) }
            .sortedWith(compareByDescending<HistoryEntry> { it.pinned }.thenByDescending { it.timestamp }.thenByDescending { it.id })
    }

    override fun observeCounts(): Flow<List<Int>> =
        entries.map { list -> List(CALCULATOR_COUNT) { c -> list.count { it.calculator == c } } }

    override suspend fun record(calculator: Int, expression: String, result: String, timestamp: Long) {
        entries.update { list ->
            val kept = list.filterNot {
                it.calculator == calculator && !it.pinned && it.expression == expression && it.result == result
            }
            val added = kept + HistoryEntry(nextId++, calculator, expression, result, timestamp)
            val unpinned = added.filter { it.calculator == calculator && !it.pinned }
                .sortedByDescending { it.timestamp }
            val dropped = unpinned.drop(HistoryRepository.LIMIT).map { it.id }.toSet()
            added.filterNot { it.id in dropped }
        }
    }

    override suspend fun setPinned(id: Long, pinned: Boolean) =
        entries.update { l -> l.map { if (it.id == id) it.copy(pinned = pinned) else it } }

    override suspend fun setNote(id: Long, note: String) =
        entries.update { l -> l.map { if (it.id == id) it.copy(note = note.trim()) else it } }

    override suspend fun delete(id: Long) = entries.update { l -> l.filterNot { it.id == id } }

    override suspend fun restore(entry: HistoryEntry) = entries.update { l -> l.filterNot { it.id == entry.id } + entry }

    override suspend fun clearUnpinned(calculator: Int) =
        entries.update { l -> l.filterNot { it.calculator == calculator && !it.pinned } }

    override suspend fun all(calculator: Int): List<HistoryEntry> =
        entries.value.filter { it.calculator == calculator }
            .sortedWith(compareByDescending<HistoryEntry> { it.pinned }.thenByDescending { it.timestamp })
}

/** Runs viewModelScope work immediately and deterministically. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

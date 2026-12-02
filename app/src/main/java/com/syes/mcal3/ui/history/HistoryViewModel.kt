package com.syes.mcal3.ui.history

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.syes.mcal3.AppContainer
import com.syes.mcal3.domain.calc.NumberStyle
import com.syes.mcal3.domain.calc.Symbols
import com.syes.mcal3.domain.history.HistoryEntry
import com.syes.mcal3.domain.history.HistoryExport
import com.syes.mcal3.domain.history.HistoryRepository
import com.syes.mcal3.mvi.MviViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

data class HistoryUiState(
    val calculator: Int = 0,
    val query: String = "",
    val entries: List<HistoryEntry> = emptyList(),
    val loading: Boolean = true,
    /** Entry whose note is being edited. */
    val editingNote: HistoryEntry? = null,
    val confirmClear: Boolean = false,
    val style: NumberStyle = NumberStyle.Default,
) {
    val pinned: List<HistoryEntry> get() = entries.filter { it.pinned }
    val recent: List<HistoryEntry> get() = entries.filterNot { it.pinned }
}

enum class ExportFormat { Text, Csv }

sealed interface HistoryIntent {
    data class Open(val calculator: Int, val style: NumberStyle) : HistoryIntent
    data class Search(val query: String) : HistoryIntent
    data class TogglePin(val entry: HistoryEntry) : HistoryIntent
    data class EditNote(val entry: HistoryEntry) : HistoryIntent
    data class SaveNote(val note: String) : HistoryIntent
    data object CancelNote : HistoryIntent
    data class Delete(val entry: HistoryEntry) : HistoryIntent
    data class UndoDelete(val entry: HistoryEntry) : HistoryIntent
    data object RequestClear : HistoryIntent
    data object ConfirmClear : HistoryIntent
    data object DismissClear : HistoryIntent
    data class Export(val format: ExportFormat, val title: String) : HistoryIntent
}

sealed interface HistoryEffect {
    data class Deleted(val entry: HistoryEntry) : HistoryEffect
    data class ShareText(val text: String) : HistoryEffect
    data class ShareCsv(val fileName: String, val csv: String) : HistoryEffect
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val repository: HistoryRepository,
) : MviViewModel<HistoryUiState, HistoryIntent, HistoryEffect>(HistoryUiState()) {

    private val selection = MutableStateFlow(0 to "")

    init {
        viewModelScope.launch {
            selection
                .flatMapLatest { (calc, query) -> repository.observe(calc, query) }
                .collect { entries -> setState { copy(entries = entries, loading = false) } }
        }
    }

    override fun onIntent(intent: HistoryIntent) {
        when (intent) {
            is HistoryIntent.Open -> {
                setState {
                    copy(
                        calculator = intent.calculator, style = intent.style, query = "",
                        loading = loading || calculator != intent.calculator,
                        editingNote = null, confirmClear = false,
                    )
                }
                selection.value = intent.calculator to ""
            }
            is HistoryIntent.Search -> {
                setState { copy(query = intent.query) }
                selection.value = currentState.calculator to normalizeQuery(intent.query, currentState.style)
            }
            is HistoryIntent.TogglePin -> launch { repository.setPinned(intent.entry.id, !intent.entry.pinned) }
            is HistoryIntent.EditNote -> setState { copy(editingNote = intent.entry) }
            is HistoryIntent.SaveNote -> {
                val entry = currentState.editingNote ?: return
                setState { copy(editingNote = null) }
                launch { repository.setNote(entry.id, intent.note.take(MAX_NOTE_LENGTH)) }
            }
            HistoryIntent.CancelNote -> setState { copy(editingNote = null) }
            is HistoryIntent.Delete -> {
                launch { repository.delete(intent.entry.id) }
                sendEffect(HistoryEffect.Deleted(intent.entry))
            }
            is HistoryIntent.UndoDelete -> launch { repository.restore(intent.entry) }
            HistoryIntent.RequestClear -> setState { copy(confirmClear = true) }
            HistoryIntent.DismissClear -> setState { copy(confirmClear = false) }
            HistoryIntent.ConfirmClear -> {
                setState { copy(confirmClear = false) }
                launch { repository.clearUnpinned(currentState.calculator) }
            }
            is HistoryIntent.Export -> launch {
                val entries = repository.all(currentState.calculator)
                if (entries.isEmpty()) return@launch
                sendEffect(
                    when (intent.format) {
                        ExportFormat.Text -> HistoryEffect.ShareText(HistoryExport.text(intent.title, entries, currentState.style))
                        ExportFormat.Csv -> HistoryEffect.ShareCsv(
                            fileName = "mcal3-" + intent.title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-') + ".csv",
                            csv = HistoryExport.csv(entries),
                        )
                    },
                )
            }
        }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        const val MAX_NOTE_LENGTH = 120

        /**
         * Lets people search the way they type: "*" finds "×", "/" finds "÷", and numbers can be
         * written with their own decimal and thousands separators.
         */
        fun normalizeQuery(query: String, style: NumberStyle): String {
            var q = query.trim().replace('*', Symbols.TIMES).replace('/', Symbols.DIVIDE)
            style.grouping?.let { g -> if (g != style.decimal) q = q.replace(g.toString(), "") }
            if (style.decimal != Symbols.POINT) q = q.replace(style.decimal, Symbols.POINT)
            return q
        }

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { HistoryViewModel(container.history) }
        }
    }
}

package com.syes.mcal3.ui.calculator

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.syes.mcal3.AppContainer
import com.syes.mcal3.domain.calc.AngleUnit
import com.syes.mcal3.domain.calc.CalcKey
import com.syes.mcal3.domain.calc.CalcState
import com.syes.mcal3.domain.calc.CalculatorEngine
import com.syes.mcal3.domain.calc.NumberFormatter
import com.syes.mcal3.domain.history.HistoryRepository
import com.syes.mcal3.domain.settings.CALCULATOR_COUNT
import com.syes.mcal3.domain.settings.MAX_NAME_LENGTH
import com.syes.mcal3.domain.settings.SettingsRepository
import com.syes.mcal3.domain.settings.UserSettings
import com.syes.mcal3.mvi.MviViewModel
import kotlinx.coroutines.launch
import java.math.BigDecimal

data class CalculatorUiState(
    /** False until saved settings were read; the splash screen stays up until then. */
    val loaded: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val calculators: List<CalcState> = List(CALCULATOR_COUNT) { CalcState() },
    val historyCounts: List<Int> = List(CALCULATOR_COUNT) { 0 },
    /** Index of the calculator whose rename dialog is open. */
    val renaming: Int? = null,
) {
    val selected: Int get() = settings.selected
    val current: CalcState get() = calculators[selected]
    val memory: String? get() = settings.memory[selected]
}

enum class MemoryOp { Clear, Recall, Add, Subtract }

sealed interface CalculatorIntent {
    data class Press(val key: CalcKey) : CalculatorIntent
    data class MoveCursor(val position: Int) : CalculatorIntent
    data class Select(val index: Int) : CalculatorIntent
    data class StartRename(val index: Int) : CalculatorIntent
    data object CancelRename : CalculatorIntent
    data class Rename(val index: Int, val name: String) : CalculatorIntent
    data object CopyResult : CalculatorIntent
    data class SendResult(val target: Int) : CalculatorIntent
    data class Memory(val op: MemoryOp) : CalculatorIntent
    data object ToggleScientific : CalculatorIntent
    data object ToggleAngle : CalculatorIntent

    /** Inserts a number at the cursor (from history or a tool). */
    data class InsertValue(val raw: String) : CalculatorIntent

    /** Shows a past calculation again, ready to edit. */
    data class Restore(val expression: String, val result: String) : CalculatorIntent
}

sealed interface CalculatorEffect {
    data class CopyToClipboard(val raw: String) : CalculatorEffect
    data class SentTo(val index: Int) : CalculatorEffect
}

class CalculatorViewModel(
    private val settingsRepository: SettingsRepository,
    private val historyRepository: HistoryRepository,
    private val savedState: SavedStateHandle,
    private val clock: () -> Long = System::currentTimeMillis,
    awaitReady: suspend () -> Unit = {},
) : MviViewModel<CalculatorUiState, CalculatorIntent, CalculatorEffect>(
    CalculatorUiState(calculators = List(CALCULATOR_COUNT) { restoreExpression(savedState, it) }),
) {
    private val angle: AngleUnit get() = currentState.settings.angleUnit

    init {
        viewModelScope.launch {
            awaitReady()
            settingsRepository.settings.collect { settings ->
                setState {
                    val angleChanged = settings.angleUnit != this.settings.angleUnit
                    copy(
                        loaded = true,
                        settings = settings,
                        calculators = if (angleChanged) {
                            calculators.map { CalculatorEngine.refresh(it, settings.angleUnit) }
                        } else {
                            calculators
                        },
                    )
                }
            }
        }
        viewModelScope.launch {
            historyRepository.observeCounts().collect { counts -> setState { copy(historyCounts = counts) } }
        }
    }

    override fun onIntent(intent: CalculatorIntent) {
        when (intent) {
            is CalculatorIntent.Press -> press(intent.key)
            is CalculatorIntent.MoveCursor -> updateCurrent { CalculatorEngine.moveCursor(it, intent.position, angle) }
            is CalculatorIntent.Select -> if (intent.index in 0 until CALCULATOR_COUNT) {
                updateSettings { it.copy(selected = intent.index) }
            }
            is CalculatorIntent.StartRename -> setState { copy(renaming = intent.index) }
            CalculatorIntent.CancelRename -> setState { copy(renaming = null) }
            is CalculatorIntent.Rename -> rename(intent.index, intent.name)
            CalculatorIntent.CopyResult -> CalculatorEngine.currentValue(currentState.current, angle)?.let {
                sendEffect(CalculatorEffect.CopyToClipboard(it))
            }
            is CalculatorIntent.SendResult -> sendResult(intent.target)
            is CalculatorIntent.Memory -> memory(intent.op)
            CalculatorIntent.ToggleScientific -> updateSettings { it.copy(scientific = !it.scientific) }
            CalculatorIntent.ToggleAngle -> {
                val next = if (angle == AngleUnit.Degrees) AngleUnit.Radians else AngleUnit.Degrees
                setState {
                    copy(
                        settings = settings.copy(angleUnit = next),
                        calculators = calculators.map { CalculatorEngine.refresh(it, next) },
                    )
                }
                viewModelScope.launch { settingsRepository.update { it.copy(angleUnit = next) } }
            }
            is CalculatorIntent.InsertValue -> updateCurrent { CalculatorEngine.insertValue(it, intent.raw, angle) }
            is CalculatorIntent.Restore -> updateCurrent { CalculatorEngine.restore(intent.expression, intent.result) }
        }
    }

    private fun press(key: CalcKey) {
        val index = currentState.selected
        val old = currentState.calculators[index]
        val new = CalculatorEngine.reduce(old, key, angle)
        updateAt(index, new)
        if (CalculatorEngine.isNewResult(old, new)) {
            val result = new.resultRaw ?: return
            val time = clock()
            viewModelScope.launch { historyRepository.record(index, new.expression, result, time) }
        }
    }

    private fun rename(index: Int, name: String) {
        if (index !in 0 until CALCULATOR_COUNT) return
        val clean = name.trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH)
        setState { copy(renaming = null) }
        updateSettings { s -> s.copy(names = s.names.toMutableList().also { it[index] = clean }) }
    }

    private fun sendResult(target: Int) {
        val source = currentState.selected
        if (target == source || target !in 0 until CALCULATOR_COUNT) return
        val value = CalculatorEngine.currentValue(currentState.current, angle) ?: return
        updateAt(target, CalculatorEngine.insertValue(currentState.calculators[target], value, angle))
        updateSettings { it.copy(selected = target) }
        sendEffect(CalculatorEffect.SentTo(target))
    }

    private fun memory(op: MemoryOp) {
        val index = currentState.selected
        val stored = currentState.memory
        when (op) {
            MemoryOp.Clear -> setMemory(index, null)
            MemoryOp.Recall -> stored?.let { raw -> updateCurrent { CalculatorEngine.insertValue(it, raw, angle) } }
            MemoryOp.Add, MemoryOp.Subtract -> {
                val value = CalculatorEngine.currentValue(currentState.current, angle)?.let(::BigDecimal) ?: return
                val base = stored?.let(::BigDecimal) ?: BigDecimal.ZERO
                val next = if (op == MemoryOp.Add) base.add(value) else base.subtract(value)
                setMemory(index, NumberFormatter.toRaw(next))
            }
        }
    }

    private fun setMemory(index: Int, raw: String?) =
        updateSettings { s -> s.copy(memory = s.memory.toMutableList().also { it[index] = raw }) }

    /** Applies a settings change immediately, then persists it. */
    private fun updateSettings(transform: (UserSettings) -> UserSettings) {
        setState { copy(settings = transform(settings)) }
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    private inline fun updateCurrent(transform: (CalcState) -> CalcState) {
        val index = currentState.selected
        updateAt(index, transform(currentState.calculators[index]))
    }

    private fun updateAt(index: Int, new: CalcState) {
        setState { copy(calculators = calculators.toMutableList().also { it[index] = new }) }
        // Survives rotation and process death, but a fresh launch starts every calculator at 0.
        savedState[expressionKey(index)] = new.expression
    }

    companion object {
        private fun expressionKey(i: Int) = "calc_${i}_expression"

        private fun restoreExpression(savedState: SavedStateHandle, index: Int): CalcState {
            val expression = savedState.get<String>(expressionKey(index)).orEmpty()
            return CalculatorEngine.moveCursor(CalcState(expression = expression), expression.length)
        }

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CalculatorViewModel(
                    settingsRepository = container.settings,
                    historyRepository = container.history,
                    savedState = createSavedStateHandle(),
                    awaitReady = { container.migration.join() },
                )
            }
        }
    }
}

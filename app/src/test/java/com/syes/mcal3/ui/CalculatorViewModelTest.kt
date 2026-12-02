package com.syes.mcal3.ui

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.syes.mcal3.domain.calc.AngleUnit
import com.syes.mcal3.domain.calc.CalcKey
import com.syes.mcal3.domain.calc.Mode
import com.syes.mcal3.domain.calc.Symbols
import com.syes.mcal3.domain.settings.UserSettings
import com.syes.mcal3.testutil.FakeHistoryRepository
import com.syes.mcal3.testutil.FakeSettingsRepository
import com.syes.mcal3.testutil.MainDispatcherRule
import com.syes.mcal3.ui.calculator.CalculatorEffect
import com.syes.mcal3.ui.calculator.CalculatorIntent
import com.syes.mcal3.ui.calculator.CalculatorViewModel
import com.syes.mcal3.ui.calculator.MemoryOp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CalculatorViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val settings = FakeSettingsRepository()
    private val history = FakeHistoryRepository()
    private var now = 1_000L

    private fun viewModel(saved: SavedStateHandle = SavedStateHandle()) =
        CalculatorViewModel(settings, history, saved, clock = { now })

    private fun CalculatorViewModel.type(text: String) = text.forEach { c ->
        onIntent(
            CalculatorIntent.Press(
                when (c) {
                    in '0'..'9' -> CalcKey.Digit(c)
                    '.' -> CalcKey.Decimal
                    '=' -> CalcKey.Equals
                    else -> CalcKey.Operator(c)
                },
            ),
        )
    }

    @Test fun everyCalculatorStartsAtZero() {
        val vm = viewModel()
        assertTrue(vm.state.value.loaded)
        vm.state.value.calculators.forEach { assertEquals("", it.expression) }
    }

    @Test fun waitsForMigrationBeforeLoading() {
        val ready = CompletableDeferred<Unit>()
        val vm = CalculatorViewModel(settings, history, SavedStateHandle(), awaitReady = { ready.await() })
        assertFalse(vm.state.value.loaded)
        ready.complete(Unit)
        assertTrue(vm.state.value.loaded)
    }

    @Test fun expressionSurvivesProcessDeathButNotAFreshLaunch() {
        val saved = SavedStateHandle()
        viewModel(saved).type("12+3")
        assertEquals("12+3", viewModel(saved).state.value.current.expression)
        assertEquals("", viewModel(SavedStateHandle()).state.value.current.expression)
    }

    @Test fun equalsRecordsHistoryForTheSelectedCalculator() {
        val vm = viewModel()
        vm.onIntent(CalculatorIntent.Select(1))
        vm.type("7×6=")
        val entry = history.entries.value.single()
        assertEquals(1, entry.calculator)
        assertEquals("7×6", entry.expression)
        assertEquals("42", entry.result)
        assertEquals(now, entry.timestamp)
        assertEquals(listOf(0, 1, 0), vm.state.value.historyCounts)
    }

    @Test fun plainNumberIsNotRecorded() {
        viewModel().type("42=")
        assertTrue(history.entries.value.isEmpty())
    }

    @Test fun calculatorsAreIndependent() {
        val vm = viewModel()
        vm.type("1+1")
        vm.onIntent(CalculatorIntent.Select(2))
        vm.type("9")
        assertEquals("1+1", vm.state.value.calculators[0].expression)
        assertEquals("9", vm.state.value.calculators[2].expression)
        assertEquals(2, settings.state.value.selected)
    }

    @Test fun selectingOutOfRangeIsIgnored() {
        val vm = viewModel()
        vm.onIntent(CalculatorIntent.Select(7))
        assertEquals(0, vm.state.value.selected)
    }

    @Test fun renameTrimsCollapsesAndLimits() {
        val vm = viewModel()
        vm.onIntent(CalculatorIntent.StartRename(1))
        assertEquals(1, vm.state.value.renaming)
        vm.onIntent(CalculatorIntent.Rename(1, "  Rent    split   for March and April  "))
        assertNull(vm.state.value.renaming)
        assertEquals("Rent split for March", settings.state.value.names[1])
    }

    @Test fun blankNameRestoresDefault() {
        settings.state.value = UserSettings(names = listOf("A", "B", "C"))
        val vm = viewModel()
        vm.onIntent(CalculatorIntent.Rename(0, "   "))
        assertEquals("", settings.state.value.names[0])
    }

    @Test fun sendResultInsertsIntoTargetAndSwitches() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.type("6×7=")
            vm.onIntent(CalculatorIntent.SendResult(2))
            assertEquals(CalculatorEffect.SentTo(2), awaitItem())
        }
        assertEquals(2, vm.state.value.selected)
        assertEquals("42", vm.state.value.calculators[2].expression)
    }

    @Test fun sendWhileEditingUsesTheLiveValue() {
        val vm = viewModel()
        vm.type("2+3")
        vm.onIntent(CalculatorIntent.SendResult(1))
        assertEquals("5", vm.state.value.calculators[1].expression)
    }

    @Test fun sendToSelfOrWithoutValueDoesNothing() {
        val vm = viewModel()
        vm.onIntent(CalculatorIntent.SendResult(1))
        vm.type("3")
        vm.onIntent(CalculatorIntent.SendResult(0))
        assertEquals(0, vm.state.value.selected)
        assertEquals("", vm.state.value.calculators[1].expression)
    }

    @Test fun copyEmitsTheRawValue() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.type("1000÷8=")
            vm.onIntent(CalculatorIntent.CopyResult)
            assertEquals(CalculatorEffect.CopyToClipboard("125"), awaitItem())
        }
    }

    @Test fun memoryAddSubtractRecallClear() {
        val vm = viewModel()
        vm.type("10")
        vm.onIntent(CalculatorIntent.Memory(MemoryOp.Add))
        vm.onIntent(CalculatorIntent.Memory(MemoryOp.Add))
        assertEquals("20", vm.state.value.memory)
        vm.onIntent(CalculatorIntent.Press(CalcKey.Clear))
        vm.type("2.5")
        vm.onIntent(CalculatorIntent.Memory(MemoryOp.Subtract))
        assertEquals("17.5", vm.state.value.memory)
        vm.onIntent(CalculatorIntent.Press(CalcKey.Clear))
        vm.onIntent(CalculatorIntent.Memory(MemoryOp.Recall))
        assertEquals("17.5", vm.state.value.current.expression)
        vm.onIntent(CalculatorIntent.Memory(MemoryOp.Clear))
        assertNull(vm.state.value.memory)
        assertNull(settings.state.value.memory[0])
    }

    @Test fun memoryIsPerCalculatorAndPersisted() {
        val vm = viewModel()
        vm.type("5")
        vm.onIntent(CalculatorIntent.Memory(MemoryOp.Add))
        vm.onIntent(CalculatorIntent.Select(1))
        assertNull(vm.state.value.memory)
        assertEquals(listOf("5", null, null), settings.state.value.memory)
    }

    @Test fun memoryAddWithIncompleteExpressionIsIgnored() {
        val vm = viewModel()
        vm.type("5+")
        vm.onIntent(CalculatorIntent.Memory(MemoryOp.Add))
        assertNull(vm.state.value.memory)
    }

    @Test fun recallInsertsWithMultiplication() {
        settings.state.value = UserSettings(memory = listOf("3", null, null))
        val vm = viewModel()
        vm.type("2")
        vm.onIntent(CalculatorIntent.Memory(MemoryOp.Recall))
        assertEquals("2×3", vm.state.value.current.expression)
    }

    @Test fun toggleScientificPersists() {
        val vm = viewModel()
        vm.onIntent(CalculatorIntent.ToggleScientific)
        assertTrue(vm.state.value.settings.scientific)
        assertTrue(settings.state.value.scientific)
    }

    @Test fun toggleAngleRecomputesPreview() {
        val vm = viewModel()
        vm.onIntent(CalculatorIntent.Press(CalcKey.Function("sin")))
        vm.type("90")
        assertEquals("1", vm.state.value.current.previewRaw)
        vm.onIntent(CalculatorIntent.ToggleAngle)
        assertEquals(AngleUnit.Radians, settings.state.value.angleUnit)
        assertEquals("0.893996663600558", vm.state.value.current.previewRaw)
    }

    @Test fun angleChangedInSettingsAlsoRecomputes() {
        val vm = viewModel()
        vm.onIntent(CalculatorIntent.Press(CalcKey.Function("cos")))
        vm.type("0")
        settings.state.value = settings.state.value.copy(angleUnit = AngleUnit.Radians)
        assertEquals("1", vm.state.value.current.previewRaw)
    }

    @Test fun restoreAndInsertFromHistory() {
        val vm = viewModel()
        vm.onIntent(CalculatorIntent.Restore("7×6", "42"))
        assertEquals(Mode.Result, vm.state.value.current.mode)
        vm.onIntent(CalculatorIntent.Press(CalcKey.Operator(Symbols.PLUS)))
        vm.onIntent(CalculatorIntent.InsertValue("8"))
        assertEquals("42+8", vm.state.value.current.expression)
        assertEquals("50", vm.state.value.current.previewRaw)
    }
}

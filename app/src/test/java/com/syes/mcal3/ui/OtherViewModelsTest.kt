package com.syes.mcal3.ui

import app.cash.turbine.test
import com.syes.mcal3.domain.calc.AngleUnit
import com.syes.mcal3.domain.calc.NumberStyle
import com.syes.mcal3.domain.settings.HapticStrength
import com.syes.mcal3.domain.settings.NumberFormatOption
import com.syes.mcal3.domain.settings.ThemeMode
import com.syes.mcal3.domain.settings.UserSettings
import com.syes.mcal3.domain.tools.PercentMode
import com.syes.mcal3.domain.tools.UnitCategory
import com.syes.mcal3.domain.tools.UnitConverter
import com.syes.mcal3.testutil.FakeHistoryRepository
import com.syes.mcal3.testutil.FakeSettingsRepository
import com.syes.mcal3.testutil.MainDispatcherRule
import com.syes.mcal3.ui.history.ExportFormat
import com.syes.mcal3.ui.history.HistoryEffect
import com.syes.mcal3.ui.history.HistoryIntent
import com.syes.mcal3.ui.history.HistoryViewModel
import com.syes.mcal3.ui.settings.SettingsIntent
import com.syes.mcal3.ui.settings.SettingsViewModel
import com.syes.mcal3.ui.tools.ToolTab
import com.syes.mcal3.ui.tools.ToolsEffect
import com.syes.mcal3.ui.tools.ToolsIntent
import com.syes.mcal3.ui.tools.ToolsViewModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal

class HistoryViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val repo = FakeHistoryRepository()

    private suspend fun seed() {
        repo.record(0, "1+1", "2", 100)
        repo.record(0, "12.5×2", "25", 200)
        repo.record(0, "9÷3", "3", 300)
        repo.record(1, "5×5", "25", 400)
    }

    private fun opened(style: NumberStyle = NumberStyle.Default) =
        HistoryViewModel(repo).apply { onIntent(HistoryIntent.Open(0, style)) }

    @Test fun showsOnlyTheOpenCalculatorNewestFirst() = runTest {
        seed()
        val vm = opened()
        assertFalse(vm.state.value.loading)
        assertEquals(listOf("9÷3", "12.5×2", "1+1"), vm.state.value.entries.map { it.expression })
    }

    @Test fun pinnedComeFirstInTheirOwnSection() = runTest {
        seed()
        val vm = opened()
        val oldest = vm.state.value.entries.last()
        vm.onIntent(HistoryIntent.TogglePin(oldest))
        assertEquals(listOf("1+1"), vm.state.value.pinned.map { it.expression })
        assertEquals(listOf("9÷3", "12.5×2"), vm.state.value.recent.map { it.expression })
        vm.onIntent(HistoryIntent.TogglePin(vm.state.value.pinned.single()))
        assertTrue(vm.state.value.pinned.isEmpty())
    }

    @Test fun searchMatchesExpressionResultAndNote() = runTest {
        seed()
        val vm = opened()
        vm.onIntent(HistoryIntent.Search("25"))
        assertEquals(listOf("12.5×2"), vm.state.value.entries.map { it.expression })
        vm.onIntent(HistoryIntent.EditNote(vm.state.value.entries.single()))
        vm.onIntent(HistoryIntent.SaveNote("  Pizza night "))
        vm.onIntent(HistoryIntent.Search("pizza"))
        assertEquals("Pizza night", vm.state.value.entries.single().note)
        vm.onIntent(HistoryIntent.Search(""))
        assertEquals(3, vm.state.value.entries.size)
    }

    @Test fun searchUnderstandsTypedOperatorsAndLocaleSeparators() {
        assertEquals("12.5×2", HistoryViewModel.normalizeQuery(" 12,5*2 ", NumberStyle(',', '.')))
        assertEquals("1234.5", HistoryViewModel.normalizeQuery("1.234,5", NumberStyle(',', '.')))
        assertEquals("1234.5", HistoryViewModel.normalizeQuery("1,234.5", NumberStyle.Default))
        assertEquals("9÷3", HistoryViewModel.normalizeQuery("9/3", NumberStyle.Default))
    }

    @Test fun noteIsLimitedAndCancelable() = runTest {
        seed()
        val vm = opened()
        val entry = vm.state.value.entries.first()
        vm.onIntent(HistoryIntent.EditNote(entry))
        assertEquals(entry, vm.state.value.editingNote)
        vm.onIntent(HistoryIntent.CancelNote)
        assertNull(vm.state.value.editingNote)
        vm.onIntent(HistoryIntent.EditNote(entry))
        vm.onIntent(HistoryIntent.SaveNote("x".repeat(500)))
        assertEquals(HistoryViewModel.MAX_NOTE_LENGTH, vm.state.value.entries.first().note.length)
    }

    @Test fun deleteEmitsUndoableEffect() = runTest {
        seed()
        val vm = opened()
        val entry = vm.state.value.entries.first()
        vm.effects.test {
            vm.onIntent(HistoryIntent.Delete(entry))
            assertEquals(HistoryEffect.Deleted(entry), awaitItem())
        }
        assertEquals(2, vm.state.value.entries.size)
        vm.onIntent(HistoryIntent.UndoDelete(entry))
        assertEquals(entry, vm.state.value.entries.first())
    }

    @Test fun clearKeepsPinnedAndAsksFirst() = runTest {
        seed()
        val vm = opened()
        vm.onIntent(HistoryIntent.TogglePin(vm.state.value.entries.first()))
        vm.onIntent(HistoryIntent.RequestClear)
        assertTrue(vm.state.value.confirmClear)
        vm.onIntent(HistoryIntent.ConfirmClear)
        assertFalse(vm.state.value.confirmClear)
        assertEquals(listOf("9÷3"), vm.state.value.entries.map { it.expression })
        assertEquals(1, repo.entries.value.count { it.calculator == 1 })
    }

    @Test fun exportsTextAndCsv() = runTest {
        seed()
        val vm = opened()
        vm.effects.test {
            vm.onIntent(HistoryIntent.Export(ExportFormat.Text, "My Calc"))
            val text = awaitItem() as HistoryEffect.ShareText
            assertTrue(text.text.startsWith("My Calc\n\n9÷3 = 3"))
            vm.onIntent(HistoryIntent.Export(ExportFormat.Csv, "My Calc"))
            val csv = awaitItem() as HistoryEffect.ShareCsv
            assertEquals("mcal3-my-calc.csv", csv.fileName)
            assertEquals(4, csv.csv.trim().lines().size)
        }
    }

    @Test fun switchingCalculatorReloads() = runTest {
        seed()
        val vm = opened()
        vm.onIntent(HistoryIntent.Open(1, NumberStyle.Default))
        assertEquals(listOf("5×5"), vm.state.value.entries.map { it.expression })
    }

    @Test fun recordsKeepAtMostTheLimitButNeverDropPinned() = runTest {
        repo.record(0, "0+0", "0", 0)
        repo.setPinned(repo.entries.value.single().id, true)
        repeat(205) { repo.record(0, "1+$it", "${1 + it}", 1L + it) }
        val all = repo.all(0)
        assertEquals(201, all.size)
        assertTrue(all.first().pinned)
    }
}

class ToolsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    @Test fun prefillsFromCalculatorUsingLocaleDecimal() {
        val vm = ToolsViewModel()
        vm.onIntent(ToolsIntent.Open("84.5", NumberStyle(',', '.')))
        assertEquals("84,5", vm.state.value.bill)
        assertEquals("84,5", vm.state.value.percentB)
        assertEquals("84,5", vm.state.value.convertInput)
        assertEquals(BigDecimal("97.18"), vm.state.value.tip?.total)
    }

    @Test fun negativeOrMissingValueDoesNotPrefill() {
        val vm = ToolsViewModel()
        vm.onIntent(ToolsIntent.Open("-3", NumberStyle.Default))
        assertEquals("", vm.state.value.bill)
        vm.onIntent(ToolsIntent.Open(null, NumberStyle.Default))
        assertNull(vm.state.value.tip)
    }

    @Test fun tipUpdatesWithEveryInput() {
        val vm = ToolsViewModel()
        vm.onIntent(ToolsIntent.SetBill("100"))
        vm.onIntent(ToolsIntent.SetTipPercent(20))
        vm.onIntent(ToolsIntent.SetPeople(4))
        assertEquals(BigDecimal("30.00"), vm.state.value.tip?.perPerson)
        vm.onIntent(ToolsIntent.SetPeople(0))
        assertEquals(1, vm.state.value.people)
        vm.onIntent(ToolsIntent.SetTipPercent(500))
        assertEquals(ToolsViewModel.MAX_TIP, vm.state.value.tipPercent)
    }

    @Test fun inputsAreSanitized() {
        val vm = ToolsViewModel()
        vm.onIntent(ToolsIntent.SetBill("1a2.3.4\$"))
        assertEquals("12.34", vm.state.value.bill)
        vm.onIntent(ToolsIntent.SetBill("-5"))
        assertEquals("5", vm.state.value.bill)
        vm.onIntent(ToolsIntent.SetPercentA("-5"))
        assertEquals("-5", vm.state.value.percentA)
    }

    @Test fun percentModesAndUndefined() {
        val vm = ToolsViewModel()
        vm.onIntent(ToolsIntent.SetPercentA("15"))
        vm.onIntent(ToolsIntent.SetPercentB("200"))
        assertEquals("30", vm.state.value.percentResult)
        vm.onIntent(ToolsIntent.SetPercentMode(PercentMode.Change))
        assertEquals("1233.33333333333", vm.state.value.percentResult)
        vm.onIntent(ToolsIntent.SetPercentA("0"))
        assertNull(vm.state.value.percentResult)
        assertTrue(vm.state.value.percentUndefined)
    }

    @Test fun converterCategorySwapAndUnits() {
        val vm = ToolsViewModel()
        vm.onIntent(ToolsIntent.SelectTab(ToolTab.Converter))
        vm.onIntent(ToolsIntent.SetCategory(UnitCategory.Temperature))
        vm.onIntent(ToolsIntent.SetConvertInput("100"))
        assertEquals("212", vm.state.value.convertResult)
        vm.onIntent(ToolsIntent.Swap)
        assertEquals("37.7777777777778", vm.state.value.convertResult)
        vm.onIntent(ToolsIntent.SetTo(UnitConverter.byId("km")!!))
        assertEquals("°F", vm.state.value.from.symbol)
        assertEquals("°C", vm.state.value.to.symbol)
    }

    @Test fun useSendsValueBack() = runTest {
        val vm = ToolsViewModel()
        vm.effects.test {
            vm.onIntent(ToolsIntent.Use("33.24"))
            assertEquals(ToolsEffect.UseValue("33.24"), awaitItem())
        }
    }
}

class SettingsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    @Test fun everySettingIsPersisted() {
        val repo = FakeSettingsRepository(UserSettings(names = listOf("A", "", "C")))
        val vm = SettingsViewModel(repo)
        vm.onIntent(SettingsIntent.SetTheme(ThemeMode.Dark))
        vm.onIntent(SettingsIntent.SetDynamicColor(true))
        vm.onIntent(SettingsIntent.SetNumberFormat(NumberFormatOption.DotComma))
        vm.onIntent(SettingsIntent.SetGrouping(false))
        vm.onIntent(SettingsIntent.SetHaptics(HapticStrength.Strong))
        vm.onIntent(SettingsIntent.SetKeySounds(true))
        vm.onIntent(SettingsIntent.SetAngleUnit(AngleUnit.Radians))
        vm.onIntent(SettingsIntent.ResetNames)
        val expected = UserSettings(
            themeMode = ThemeMode.Dark, dynamicColor = true, numberFormat = NumberFormatOption.DotComma,
            grouping = false, haptics = HapticStrength.Strong, keySounds = true, angleUnit = AngleUnit.Radians,
            names = listOf("", "", ""),
        )
        assertEquals(expected, repo.state.value)
        assertEquals(expected, vm.state.value)
    }

    @Test fun reflectsChangesMadeElsewhere() {
        val repo = FakeSettingsRepository()
        val vm = SettingsViewModel(repo)
        repo.state.value = UserSettings(themeMode = ThemeMode.Light)
        assertEquals(ThemeMode.Light, vm.state.value.themeMode)
    }
}

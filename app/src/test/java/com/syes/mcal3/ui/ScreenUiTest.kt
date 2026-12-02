package com.syes.mcal3.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.syes.mcal3.domain.calc.AngleUnit
import com.syes.mcal3.domain.settings.HapticStrength
import com.syes.mcal3.domain.settings.ThemeMode
import com.syes.mcal3.ui.tools.ToolTab
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalculatorScreenUiTest {
    @get:Rule val rule = createComposeRule()
    private val h = ScreenHarness()

    private fun press(vararg tags: String) = tags.forEach { rule.onNodeWithTag("key_$it").performClick() }

    @Test fun keysBuildTheExpressionAndEqualsRecords() {
        rule.setContent { h.Calculator() }
        press("1", "2", "×", "3", "=")
        assertEquals("36", h.calculator.state.value.current.resultRaw)
        assertEquals("12×3", h.history.entries.value.single().expression)
    }

    @Test fun backspaceAndClear() {
        rule.setContent { h.Calculator() }
        press("4", "5", "backspace")
        assertEquals("4", h.calculator.state.value.current.expression)
        press("AC")
        assertEquals("", h.calculator.state.value.current.expression)
    }

    @Test fun scientificPadToggleAndAngle() {
        rule.setContent { h.Calculator() }
        rule.onNodeWithTag("key_sin").assertDoesNotExist()
        rule.onNodeWithTag("toggle_scientific").performClick()
        rule.onNodeWithTag("key_sin").assertIsDisplayed()
        press("sin", "9", "0")
        assertEquals("1", h.calculator.state.value.current.previewRaw)
        press("angle")
        assertEquals(AngleUnit.Radians, h.settings.state.value.angleUnit)
        assertTrue(h.settings.state.value.scientific)
    }

    @Test fun memoryKeysAndChip() {
        rule.setContent { h.Calculator() }
        rule.onNodeWithTag("memory_chip").assertDoesNotExist()
        press("8")
        rule.onNodeWithTag("mem_add").performClick()
        rule.onNodeWithTag("memory_chip").assertContentDescriptionContains("8", substring = true)
        press("AC")
        rule.onNodeWithTag("mem_recall").performClick()
        assertEquals("8", h.calculator.state.value.current.expression)
        rule.onNodeWithTag("mem_clear").performClick()
        rule.onNodeWithTag("memory_chip").assertDoesNotExist()
    }

    @Test fun tabsSwitchCalculators() {
        rule.setContent { h.Calculator() }
        rule.onNodeWithTag("tab_2").performClick()
        assertEquals(2, h.calculator.state.value.selected)
    }

    @Test fun renameFromTitle() {
        rule.setContent { h.Calculator() }
        rule.onNodeWithTag("title").performClick()
        rule.onNodeWithTag("rename_field").performTextClearance()
        rule.onNodeWithTag("rename_field").performTextInput("Groceries")
        rule.onNodeWithTag("rename_save").performClick()
        assertEquals("Groceries", h.settings.state.value.names[0])
        rule.onNodeWithTag("tab_0").assertTextContains("Groceries", substring = true)
    }

    @Test fun renameFromLongPressOnTab() {
        rule.setContent { h.Calculator() }
        rule.onNodeWithTag("tab_1").performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNodeWithTag("rename_field").performTextClearance()
        rule.onNodeWithTag("rename_field").performTextInput("Trip")
        rule.onNodeWithTag("rename_save").performClick()
        assertEquals("Trip", h.settings.state.value.names[1])
    }

    @Test fun sendResultThroughLongPressMenu() {
        rule.setContent { h.Calculator() }
        press("6", "×", "7", "=")
        rule.onNodeWithTag("result").performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNodeWithTag("menu_send_2").performClick()
        assertEquals(2, h.calculator.state.value.selected)
        assertEquals("42", h.calculator.state.value.calculators[2].expression)
    }
}

@RunWith(AndroidJUnit4::class)
class HistoryUiTest {
    @get:Rule val rule = createComposeRule()
    private val h = ScreenHarness()

    private fun seed() = runBlocking {
        h.history.record(0, "12×3", "36", 1_700_000_000_000)
        h.history.record(0, "50+50", "100", 1_700_000_100_000)
    }

    @Test fun showsEntriesAndSearchFilters() {
        seed()
        rule.setContent { h.History() }
        rule.onNodeWithTag("history_row_1").assertExists()
        rule.onNodeWithTag("history_row_2").assertExists()
        rule.onNodeWithTag("history_search").performTextInput("×")
        rule.waitUntil { h.historyVm.state.value.entries.size == 1 }
        rule.onNodeWithTag("history_row_2").assertDoesNotExist()
    }

    @Test fun pinMovesEntryToPinned() {
        seed()
        rule.setContent { h.History() }
        rule.onNodeWithTag("pin_1").performClick()
        rule.waitUntil { h.historyVm.state.value.pinned.isNotEmpty() }
        assertEquals(1L, h.historyVm.state.value.pinned.single().id)
    }

    @Test fun addNote() {
        seed()
        rule.setContent { h.History() }
        rule.onNodeWithTag("more_2").performClick()
        rule.onNodeWithTag("note_2").performClick()
        rule.onNodeWithTag("note_field").performTextInput("Bus fare")
        rule.onNodeWithTag("note_save").performClick()
        rule.waitUntil { h.history.entries.value.any { it.note == "Bus fare" } }
        rule.onNodeWithText("Bus fare", useUnmergedTree = true).assertExists()
    }

    @Test fun deleteRemovesRow() {
        seed()
        rule.setContent { h.History() }
        rule.onNodeWithTag("more_1").performClick()
        rule.onNodeWithTag("delete_1").performClick()
        rule.waitUntil { h.history.entries.value.size == 1 }
        rule.onNodeWithTag("history_row_1").assertDoesNotExist()
    }

    @Test fun clearAfterConfirmation() {
        seed()
        rule.setContent { h.History() }
        rule.onNodeWithTag("history_clear").performClick()
        rule.onNodeWithTag("confirm_clear").performClick()
        rule.waitUntil { h.history.entries.value.isEmpty() }
    }
}

@RunWith(AndroidJUnit4::class)
class ToolsUiTest {
    @get:Rule val rule = createComposeRule()
    private val h = ScreenHarness()

    @Test fun tipSplit() {
        rule.setContent { h.Tools() }
        rule.onNodeWithTag("bill").performTextInput("84.5")
        rule.onNodeWithText("18%").performClick()
        rule.onNodeWithTag("people_plus").performClick()
        rule.onNodeWithTag("people_plus").performClick()
        rule.onNodeWithTag("people_value").assertTextContains("3", substring = true)
        rule.onNodeWithTag("tip_per_person").assertTextContains("33.24")
    }

    @Test fun prefillFromCalculator() {
        rule.setContent { h.Tools(prefill = "120") }
        rule.waitUntil { h.toolsVm.state.value.bill == "120" }
    }

    @Test fun percentTab() {
        rule.setContent { h.Tools() }
        rule.onNodeWithTag("tab_${ToolTab.Percent.name}").performClick()
        rule.onNodeWithTag("percent_a").performTextInput("15")
        rule.onNodeWithTag("percent_b").performTextInput("80")
        assertEquals("12", h.toolsVm.state.value.percentResult)
    }

    @Test fun converterTabAndSwap() {
        rule.setContent { h.Tools() }
        rule.onNodeWithTag("tab_${ToolTab.Converter.name}").performClick()
        rule.onNodeWithTag("convert_input").performTextClearance()
        rule.onNodeWithTag("convert_input").performTextInput("5")
        rule.onNodeWithTag("convert_result").assertExists()
        val before = h.toolsVm.state.value
        rule.onNodeWithTag("swap").performClick()
        assertEquals(before.from, h.toolsVm.state.value.to)
        assertEquals(before.to, h.toolsVm.state.value.from)
    }
}

@RunWith(AndroidJUnit4::class)
class SettingsUiTest {
    @get:Rule val rule = createComposeRule()
    private val h = ScreenHarness()

    @Test fun themeSelection() {
        rule.setContent { h.Settings() }
        rule.onNodeWithTag("theme_1").performClick()
        assertEquals(ThemeMode.entries[1], h.settings.state.value.themeMode)
    }

    @Test fun switchesPersist() {
        rule.setContent { h.Settings() }
        rule.onNodeWithTag("grouping").performScrollTo().performClick()
        assertFalse(h.settings.state.value.grouping)
        rule.onNodeWithTag("key_sounds").performScrollTo().performClick()
        assertTrue(h.settings.state.value.keySounds)
        rule.onNodeWithTag("key_sounds").assertIsOn()
    }

    @Test fun hapticsAndReset() {
        h.settings.state.value = h.settings.state.value.copy(names = listOf("A", "B", "C"))
        rule.setContent { h.Settings() }
        rule.onNodeWithTag("haptics_0").performScrollTo().performClick()
        assertEquals(HapticStrength.entries[0], h.settings.state.value.haptics)
        rule.onNodeWithTag("reset_names").performScrollTo().performClick()
        assertTrue(h.settings.state.value.names.all { it.isEmpty() })
    }
}

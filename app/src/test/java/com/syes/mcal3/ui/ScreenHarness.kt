package com.syes.mcal3.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.SavedStateHandle
import com.syes.mcal3.domain.settings.UserSettings
import com.syes.mcal3.testutil.FakeHistoryRepository
import com.syes.mcal3.testutil.FakeSettingsRepository
import com.syes.mcal3.ui.calculator.CalculatorScreen
import com.syes.mcal3.ui.calculator.CalculatorViewModel
import com.syes.mcal3.ui.calculator.calculatorTitle
import com.syes.mcal3.ui.history.HistoryIntent
import com.syes.mcal3.ui.history.HistorySheet
import com.syes.mcal3.ui.history.HistoryViewModel
import com.syes.mcal3.ui.settings.SettingsScreen
import com.syes.mcal3.ui.settings.SettingsViewModel
import com.syes.mcal3.ui.theme.LocalNumberStyle
import com.syes.mcal3.ui.theme.LocalPalettes
import com.syes.mcal3.ui.theme.McalTheme
import com.syes.mcal3.ui.tools.ToolsIntent
import com.syes.mcal3.ui.tools.ToolsScreen
import com.syes.mcal3.ui.tools.ToolsViewModel

/** Real screens and ViewModels on top of in-memory repositories, for UI and screenshot tests. */
class ScreenHarness(initial: UserSettings = UserSettings()) {
    val settings = FakeSettingsRepository().apply { state.value = initial }
    val history = FakeHistoryRepository()
    val calculator by lazy { CalculatorViewModel(settings, history, SavedStateHandle(), clock = { 1_700_000_000_000 }) }
    val historyVm by lazy { HistoryViewModel(history) }
    val toolsVm by lazy { ToolsViewModel() }
    val settingsVm by lazy { SettingsViewModel(settings) }

    @Composable
    private fun Themed(content: @Composable () -> Unit) {
        val state by calculator.state.collectAsState()
        McalTheme(state.settings) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
        }
    }

    @Composable
    fun Calculator() = Themed {
        val state by calculator.state.collectAsState()
        val context = LocalContext.current
        CalculatorScreen(
            state = state,
            feedback = KeyFeedback(context, state.settings.haptics, sounds = false),
            onIntent = calculator::onIntent,
            onOpenHistory = {},
            onOpenTools = {},
            onOpenSettings = {},
        )
    }

    @Composable
    fun History() = Themed {
        val state by historyVm.state.collectAsState()
        val calc by calculator.state.collectAsState()
        val style = LocalNumberStyle.current
        androidx.compose.runtime.LaunchedEffect(Unit) { historyVm.onIntent(HistoryIntent.Open(calc.selected, style)) }
        HistorySheet(
            state = state,
            title = calculatorTitle(calc.settings.names, calc.selected),
            totalCount = calc.historyCounts.getOrElse(calc.selected) { 0 },
            palette = LocalPalettes.current[calc.selected],
            onIntent = historyVm::onIntent,
            effects = historyVm.effects,
            onDismiss = {},
            onRestore = {},
            onInsert = {},
        )
    }

    @Composable
    fun Tools(prefill: String? = null) = Themed {
        val state by toolsVm.state.collectAsState()
        val calc by calculator.state.collectAsState()
        val style = LocalNumberStyle.current
        androidx.compose.runtime.LaunchedEffect(Unit) { toolsVm.onIntent(ToolsIntent.Open(prefill, style)) }
        ToolsScreen(state, LocalPalettes.current[calc.selected], toolsVm::onIntent, onBack = {})
    }

    @Composable
    fun Settings() = Themed {
        val state by settingsVm.state.collectAsState()
        val calc by calculator.state.collectAsState()
        SettingsScreen(state, LocalPalettes.current[calc.selected], settingsVm::onIntent, onBack = {})
    }
}

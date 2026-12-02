package com.syes.mcal3.ui

import android.content.ClipData
import android.graphics.Color.TRANSPARENT
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.syes.mcal3.R
import com.syes.mcal3.appContainer
import com.syes.mcal3.domain.calc.CalculatorEngine
import com.syes.mcal3.ui.calculator.CalculatorEffect
import com.syes.mcal3.ui.calculator.CalculatorIntent
import com.syes.mcal3.ui.calculator.CalculatorScreen
import com.syes.mcal3.ui.calculator.CalculatorViewModel
import com.syes.mcal3.ui.calculator.calculatorTitle
import com.syes.mcal3.ui.calculator.tabName
import com.syes.mcal3.ui.history.HistoryIntent
import com.syes.mcal3.ui.history.HistorySheet
import com.syes.mcal3.ui.history.HistoryViewModel
import com.syes.mcal3.ui.settings.SettingsScreen
import com.syes.mcal3.ui.settings.SettingsViewModel
import com.syes.mcal3.ui.theme.LocalNumberStyle
import com.syes.mcal3.ui.theme.LocalPalettes
import com.syes.mcal3.ui.theme.McalTheme
import com.syes.mcal3.ui.theme.isDarkTheme
import com.syes.mcal3.ui.tools.ToolsEffect
import com.syes.mcal3.ui.tools.ToolsIntent
import com.syes.mcal3.ui.tools.ToolsScreen
import com.syes.mcal3.ui.tools.ToolsViewModel
import kotlinx.coroutines.launch

enum class Screen { Calculator, Tools, Settings }

@Composable
fun McalApp(
    calculator: CalculatorViewModel,
    onScreenChange: (Screen) -> Unit = {},
) {
    val container = LocalContext.current.appContainer
    val history: HistoryViewModel = viewModel(factory = HistoryViewModel.factory(container))
    val settingsVm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val tools: ToolsViewModel = viewModel()

    val state by calculator.state.collectAsState()
    var screen by rememberSaveable { mutableStateOf(Screen.Calculator) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    val currentOnScreenChange by rememberUpdatedState(onScreenChange)
    LaunchedEffect(screen) { currentOnScreenChange(screen) }
    BackHandler(enabled = screen != Screen.Calculator) { screen = Screen.Calculator }

    McalTheme(state.settings) {
        val palette = LocalPalettes.current[state.selected]
        val style = LocalNumberStyle.current
        val feedback = rememberKeyFeedback(state.settings.haptics, state.settings.keySounds)
        val snackbar = remember { SnackbarHostState() }
        val clipboard = LocalClipboard.current
        SystemBarsEffect(isDarkTheme(state.settings.themeMode))

        val names = state.settings.names
        val sentMessages = names.indices.map { stringResource(R.string.sent_to, tabName(names, it)) }
        LaunchedEffect(calculator) {
            calculator.effects.collect { effect ->
                when (effect) {
                    is CalculatorEffect.CopyToClipboard ->
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("result", effect.raw)))
                    is CalculatorEffect.SentTo -> launch { snackbar.showSnackbar(sentMessages[effect.index]) }
                }
            }
        }
        LaunchedEffect(tools) {
            tools.effects.collect { effect ->
                when (effect) {
                    is ToolsEffect.UseValue -> {
                        calculator.onIntent(CalculatorIntent.InsertValue(effect.raw))
                        screen = Screen.Calculator
                    }
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    val forward = targetState != Screen.Calculator
                    (slideInHorizontally(tween(320)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(320)))
                        .togetherWith(slideOutHorizontally(tween(320)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(200)))
                },
                label = "screen",
            ) { target ->
                when (target) {
                    Screen.Calculator -> CalculatorScreen(
                        state = state,
                        feedback = feedback,
                        onIntent = calculator::onIntent,
                        onOpenHistory = { showHistory = true },
                        onOpenTools = {
                            val value = CalculatorEngine.currentValue(state.current, state.settings.angleUnit)
                            tools.onIntent(ToolsIntent.Open(value, style))
                            screen = Screen.Tools
                        },
                        onOpenSettings = { screen = Screen.Settings },
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                    Screen.Tools -> {
                        val toolsState by tools.state.collectAsState()
                        ToolsScreen(
                            state = toolsState,
                            palette = palette,
                            onIntent = tools::onIntent,
                            onBack = { screen = Screen.Calculator },
                            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                        )
                    }
                    Screen.Settings -> {
                        val settingsState by settingsVm.state.collectAsState()
                        SettingsScreen(
                            state = settingsState,
                            palette = palette,
                            onIntent = settingsVm::onIntent,
                            onBack = { screen = Screen.Calculator },
                            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                        )
                    }
                }
            }
            SnackbarHost(
                snackbar,
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
            )
        }

        if (showHistory) {
            val historyState by history.state.collectAsState()
            LaunchedEffect(state.selected, style) { history.onIntent(HistoryIntent.Open(state.selected, style)) }
            HistorySheet(
                state = historyState,
                title = calculatorTitle(names, state.selected),
                totalCount = state.historyCounts.getOrElse(state.selected) { 0 },
                palette = palette,
                onIntent = history::onIntent,
                effects = history.effects,
                onDismiss = { showHistory = false },
                onRestore = { calculator.onIntent(CalculatorIntent.Restore(it.expression, it.result)) },
                onInsert = { calculator.onIntent(CalculatorIntent.InsertValue(it.result)) },
            )
        }
    }
}

/** Light or dark status/navigation bar icons to match the app's theme, not only the system's. */
@Composable
private fun SystemBarsEffect(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(dark) {
        val style = if (dark) SystemBarStyle.dark(TRANSPARENT) else SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}

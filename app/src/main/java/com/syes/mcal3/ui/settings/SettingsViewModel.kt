package com.syes.mcal3.ui.settings

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.syes.mcal3.AppContainer
import com.syes.mcal3.domain.calc.AngleUnit
import com.syes.mcal3.domain.settings.HapticStrength
import com.syes.mcal3.domain.settings.NumberFormatOption
import com.syes.mcal3.domain.settings.SettingsRepository
import com.syes.mcal3.domain.settings.ThemeMode
import com.syes.mcal3.domain.settings.UserSettings
import com.syes.mcal3.mvi.MviViewModel
import kotlinx.coroutines.launch

sealed interface SettingsIntent {
    data class SetTheme(val mode: ThemeMode) : SettingsIntent
    data class SetDynamicColor(val enabled: Boolean) : SettingsIntent
    data class SetNumberFormat(val option: NumberFormatOption) : SettingsIntent
    data class SetGrouping(val enabled: Boolean) : SettingsIntent
    data class SetHaptics(val strength: HapticStrength) : SettingsIntent
    data class SetKeySounds(val enabled: Boolean) : SettingsIntent
    data class SetAngleUnit(val unit: AngleUnit) : SettingsIntent
    data object ResetNames : SettingsIntent
}

/** The settings screen has no one-off effects. */
sealed interface SettingsEffect

class SettingsViewModel(
    private val repository: SettingsRepository,
) : MviViewModel<UserSettings, SettingsIntent, SettingsEffect>(UserSettings()) {

    init {
        viewModelScope.launch { repository.settings.collect { s -> setState { s } } }
    }

    override fun onIntent(intent: SettingsIntent) {
        val transform: (UserSettings) -> UserSettings = when (intent) {
            is SettingsIntent.SetTheme -> { s -> s.copy(themeMode = intent.mode) }
            is SettingsIntent.SetDynamicColor -> { s -> s.copy(dynamicColor = intent.enabled) }
            is SettingsIntent.SetNumberFormat -> { s -> s.copy(numberFormat = intent.option) }
            is SettingsIntent.SetGrouping -> { s -> s.copy(grouping = intent.enabled) }
            is SettingsIntent.SetHaptics -> { s -> s.copy(haptics = intent.strength) }
            is SettingsIntent.SetKeySounds -> { s -> s.copy(keySounds = intent.enabled) }
            is SettingsIntent.SetAngleUnit -> { s -> s.copy(angleUnit = intent.unit) }
            SettingsIntent.ResetNames -> { s -> s.copy(names = s.names.map { "" }) }
        }
        setState(transform)
        viewModelScope.launch { repository.update(transform) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(container.settings) }
        }
    }
}

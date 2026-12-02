package com.syes.mcal3.domain.settings

import com.syes.mcal3.domain.calc.AngleUnit
import com.syes.mcal3.domain.calc.NumberStyle
import kotlinx.coroutines.flow.Flow
import java.util.Locale

enum class ThemeMode { System, Light, Dark }

enum class NumberFormatOption {
    /** Follows the phone's language and region. */
    Auto,

    /** 1,234.56 */
    CommaDot,

    /** 1.234,56 */
    DotComma,

    /** 1 234,56 */
    SpaceComma,
}

enum class HapticStrength { Off, Light, Medium, Strong }

const val CALCULATOR_COUNT = 3
const val MAX_NAME_LENGTH = 20

/** Everything the user can configure, plus small per-calculator data that survives restarts. */
data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    val numberFormat: NumberFormatOption = NumberFormatOption.Auto,
    val grouping: Boolean = true,
    val haptics: HapticStrength = HapticStrength.Medium,
    val keySounds: Boolean = false,
    val angleUnit: AngleUnit = AngleUnit.Degrees,
    val scientific: Boolean = false,
    val selected: Int = 0,
    /** Custom calculator names; blank means the default "Calc N". */
    val names: List<String> = List(CALCULATOR_COUNT) { "" },
    /** Memory register per calculator as a raw number, or null when empty. */
    val memory: List<String?> = List(CALCULATOR_COUNT) { null },
) {
    fun numberStyle(locale: Locale = Locale.getDefault()): NumberStyle = when (numberFormat) {
        NumberFormatOption.Auto -> NumberStyle.forLocale(locale, grouping)
        NumberFormatOption.CommaDot -> NumberStyle('.', ','.takeIf { grouping })
        NumberFormatOption.DotComma -> NumberStyle(',', '.'.takeIf { grouping })
        NumberFormatOption.SpaceComma -> NumberStyle(',', ' '.takeIf { grouping })
    }
}

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun update(transform: (UserSettings) -> UserSettings)
}

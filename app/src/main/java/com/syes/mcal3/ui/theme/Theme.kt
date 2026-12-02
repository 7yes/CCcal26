package com.syes.mcal3.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.syes.mcal3.domain.calc.NumberStyle
import com.syes.mcal3.domain.settings.ThemeMode
import com.syes.mcal3.domain.settings.UserSettings

/** The three calculators' palettes for the current light/dark mode and color source. */
val LocalPalettes = staticCompositionLocalOf { DarkPalettes }

/** How numbers are written on screen, from settings and locale. */
val LocalNumberStyle = staticCompositionLocalOf { NumberStyle.Default }

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

/**
 * Applies the palette of the [selected] calculator to Material components, animating the change
 * when switching calculators.
 */
@Composable
fun McalTheme(settings: UserSettings, selected: Int = settings.selected, content: @Composable () -> Unit) {
    val dark = isDarkTheme(settings.themeMode)
    val context = LocalContext.current
    val palettes = remember(dark, settings.dynamicColor, context) {
        when {
            settings.dynamicColor -> dynamicPalettes(context, dark)
            dark -> DarkPalettes
            else -> LightPalettes
        }
    }
    val locale = LocalConfiguration.current.locales[0]
    val style = remember(settings.numberFormat, settings.grouping, locale) { settings.numberStyle(locale) }
    val p = palettes[selected.coerceIn(palettes.indices)]

    val spec = tween<Color>(400)
    val accent by animateColorAsState(p.accent, spec, label = "accent")
    val background by animateColorAsState(p.background, spec, label = "background")
    val surface by animateColorAsState(p.surface, spec, label = "surface")
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = accent,
        onPrimary = p.onAccent,
        primaryContainer = p.operator,
        onPrimaryContainer = p.onOperator,
        secondaryContainer = p.operator,
        onSecondaryContainer = p.onOperator,
        background = background,
        onBackground = p.onSurface,
        surface = background,
        onSurface = p.onSurface,
        surfaceVariant = p.function,
        onSurfaceVariant = p.onSurfaceVariant,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface,
        surfaceContainerHighest = p.function,
        outline = p.onSurfaceVariant,
        outlineVariant = p.function,
        error = p.error,
        inverseSurface = p.onSurface,
        inverseOnSurface = p.background,
        inversePrimary = p.accent,
    )
    CompositionLocalProvider(LocalPalettes provides palettes, LocalNumberStyle provides style) {
        MaterialTheme(colorScheme = scheme, typography = Typography) {
            // Screens draw on plain backgrounds rather than Surfaces, so set the default text color here.
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}

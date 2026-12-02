package com.syes.mcal3.ui.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * One color system per calculator: near-neutral surfaces with a single vivid accent, so number,
 * function and operator keys read as distinct tiers. Every text/background pair is WCAG AA or
 * better (4.5:1); [com.syes.mcal3.ui.theme.PaletteContrastTest] enforces it.
 */
@Immutable
data class CalcPalette(
    val background: Color,
    /** Number keys, tab track and bottom sheet. */
    val surface: Color,
    /** AC, (), %, ⌫ keys. */
    val function: Color,
    val onFunction: Color,
    val operator: Color,
    val onOperator: Color,
    /** "=" key, selected tab, cursor. */
    val accent: Color,
    val onAccent: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val error: Color,
)

private val White = Color(0xFFFFFFFF)
private val DarkError = Color(0xFFFFB4AB)
private val LightError = Color(0xFFBA1A1A)

val DarkPalettes: List<CalcPalette> = listOf(
    // 1 · Sky blue — white on surface 16.5:1, function 9.4:1, operator 7.4:1, "=" 8.2:1, secondary 7.5:1
    CalcPalette(
        background = Color(0xFF0F1115),
        surface = Color(0xFF1C1F26),
        function = Color(0xFF2A2F3A),
        onFunction = Color(0xFFC9D7FF),
        operator = Color(0xFF22304D),
        onOperator = Color(0xFFA8C2FF),
        accent = Color(0xFF8AB4FF),
        onAccent = Color(0xFF0A1A3A),
        onSurface = White,
        onSurfaceVariant = Color(0xFF9AA3B5),
        error = DarkError,
    ),
    // 2 · Mint — white on surface 16.4:1, function 11.1:1, operator 8.9:1, "=" 9.9:1, secondary 7.8:1
    CalcPalette(
        background = Color(0xFF0E1312),
        surface = Color(0xFF1A2120),
        function = Color(0xFF26302E),
        onFunction = Color(0xFFB9F5D9),
        operator = Color(0xFF1A3A2D),
        onOperator = Color(0xFF7EF0BE),
        accent = Color(0xFF4FE3A1),
        onAccent = Color(0xFF00261A),
        onSurface = White,
        onSurfaceVariant = Color(0xFF98ABA4),
        error = DarkError,
    ),
    // 3 · Coral — white on surface 16.9:1, function 10.5:1, operator 8.0:1, "=" 7.3:1, secondary 7.7:1
    CalcPalette(
        background = Color(0xFF141011),
        surface = Color(0xFF221B1C),
        function = Color(0xFF322829),
        onFunction = Color(0xFFFFD3C7),
        operator = Color(0xFF44251F),
        onOperator = Color(0xFFFFB4A1),
        accent = Color(0xFFFF8A6B),
        onAccent = Color(0xFF3A0D02),
        onSurface = White,
        onSurfaceVariant = Color(0xFFB3A19E),
        error = DarkError,
    ),
)

val LightPalettes: List<CalcPalette> = listOf(
    // 1 · Sky blue — text on keys 15.4:1, function 7.6:1, operator 8.1:1, "=" 5.3:1, secondary 5.8:1
    CalcPalette(
        background = Color(0xFFF6F7FB),
        surface = Color(0xFFE9ECF3),
        function = Color(0xFFDCE1EC),
        onFunction = Color(0xFF1F3F86),
        operator = Color(0xFFD6E3FF),
        onOperator = Color(0xFF0B3A8F),
        accent = Color(0xFF2F64D8),
        onAccent = White,
        onSurface = Color(0xFF12151C),
        onSurfaceVariant = Color(0xFF5A6172),
        error = LightError,
    ),
    // 2 · Mint — text on keys 15.5:1, function 6.3:1, operator 7.5:1, "=" 5.4:1, secondary 5.9:1
    CalcPalette(
        background = Color(0xFFF4F8F6),
        surface = Color(0xFFE6EEEB),
        function = Color(0xFFD7E3DF),
        onFunction = Color(0xFF0E5A3C),
        operator = Color(0xFFC9F0DD),
        onOperator = Color(0xFF00532F),
        accent = Color(0xFF0B7A50),
        onAccent = White,
        onSurface = Color(0xFF101614),
        onSurfaceVariant = Color(0xFF56625D),
        error = LightError,
    ),
    // 3 · Coral — text on keys 15.2:1, function 6.2:1, operator 6.8:1, "=" 5.5:1, secondary 6.0:1
    CalcPalette(
        background = Color(0xFFFBF6F5),
        surface = Color(0xFFF1E8E6),
        function = Color(0xFFE6DAD7),
        onFunction = Color(0xFF8A2E14),
        operator = Color(0xFFFFDDD3),
        onOperator = Color(0xFF8A2A0E),
        accent = Color(0xFFB8401F),
        onAccent = White,
        onSurface = Color(0xFF1A1312),
        onSurfaceVariant = Color(0xFF6A5B58),
        error = LightError,
    ),
)

/**
 * Material You: palettes derived from the wallpaper. Each calculator takes a different accent
 * role (primary, tertiary, secondary) so the three stay distinguishable.
 */
fun dynamicPalettes(context: Context, dark: Boolean): List<CalcPalette> {
    val cs = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    return listOf(
        cs.palette(cs.primary, cs.onPrimary, cs.primaryContainer, cs.onPrimaryContainer),
        cs.palette(cs.tertiary, cs.onTertiary, cs.tertiaryContainer, cs.onTertiaryContainer),
        cs.palette(cs.secondary, cs.onSecondary, cs.secondaryContainer, cs.onSecondaryContainer),
    )
}

private fun ColorScheme.palette(accent: Color, onAccent: Color, container: Color, onContainer: Color) = CalcPalette(
    background = surface,
    surface = surfaceContainerHigh,
    function = surfaceContainerHighest,
    onFunction = accent,
    operator = container,
    onOperator = onContainer,
    accent = accent,
    onAccent = onAccent,
    onSurface = onSurface,
    onSurfaceVariant = onSurfaceVariant,
    error = error,
)

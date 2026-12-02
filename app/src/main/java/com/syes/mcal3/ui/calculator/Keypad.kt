package com.syes.mcal3.ui.calculator

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.syes.mcal3.R
import com.syes.mcal3.domain.calc.AngleUnit
import com.syes.mcal3.domain.calc.CalcKey
import com.syes.mcal3.domain.calc.Symbols
import com.syes.mcal3.ui.FeedbackKind
import com.syes.mcal3.ui.KeyFeedback
import com.syes.mcal3.ui.theme.CalcPalette
import com.syes.mcal3.ui.theme.LocalNumberStyle

enum class KeyKind { Number, Function, Operator, Equals }

data class KeySpec(
    val label: String,
    val key: CalcKey?,
    val kind: KeyKind,
    @param:StringRes val description: Int? = null,
    @param:DrawableRes val icon: Int? = null,
    val longPress: CalcKey? = null,
    @param:StringRes val longPressLabel: Int? = null,
    val tag: String = label,
)

private fun digit(c: Char) = KeySpec(c.toString(), CalcKey.Digit(c), KeyKind.Number)
private fun op(c: Char, @StringRes d: Int) = KeySpec(c.toString(), CalcKey.Operator(c), KeyKind.Operator, d)

private fun mainLayout(decimal: Char): List<List<KeySpec>> = listOf(
    listOf(
        KeySpec("AC", CalcKey.Clear, KeyKind.Function, R.string.key_clear, tag = "AC"),
        KeySpec("( )", CalcKey.Parentheses, KeyKind.Function, R.string.key_parens, tag = "parens"),
        KeySpec("%", CalcKey.Percent, KeyKind.Function, R.string.key_percent),
        op(Symbols.DIVIDE, R.string.key_divide),
    ),
    listOf(digit('7'), digit('8'), digit('9'), op(Symbols.TIMES, R.string.key_multiply)),
    listOf(digit('4'), digit('5'), digit('6'), op(Symbols.MINUS, R.string.key_minus)),
    listOf(digit('1'), digit('2'), digit('3'), op(Symbols.PLUS, R.string.key_plus)),
    listOf(
        digit('0'),
        KeySpec(decimal.toString(), CalcKey.Decimal, KeyKind.Number, R.string.key_decimal, tag = "decimal"),
        KeySpec(
            "⌫", CalcKey.Backspace, KeyKind.Function, R.string.key_backspace, R.drawable.ic_backspace,
            longPress = CalcKey.Clear, longPressLabel = R.string.key_backspace_long, tag = "backspace",
        ),
        KeySpec("=", CalcKey.Equals, KeyKind.Equals, R.string.key_equals),
    ),
)

/** Scientific keys; the angle key (key == null) toggles degrees/radians. */
private fun scientificLayout(angle: AngleUnit): List<List<KeySpec>> = listOf(
    listOf(
        KeySpec("sin", CalcKey.Function("sin"), KeyKind.Function, R.string.key_sin),
        KeySpec("cos", CalcKey.Function("cos"), KeyKind.Function, R.string.key_cos),
        KeySpec("tan", CalcKey.Function("tan"), KeyKind.Function, R.string.key_tan),
        KeySpec("ln", CalcKey.Function("ln"), KeyKind.Function, R.string.key_ln),
        KeySpec("log", CalcKey.Function("log"), KeyKind.Function, R.string.key_log),
        KeySpec(
            if (angle == AngleUnit.Degrees) "DEG" else "RAD", null, KeyKind.Operator,
            if (angle == AngleUnit.Degrees) R.string.key_angle_deg else R.string.key_angle_rad, tag = "angle",
        ),
    ),
    listOf(
        KeySpec("√", CalcKey.Function(Symbols.SQRT), KeyKind.Function, R.string.key_sqrt, tag = "sqrt"),
        KeySpec("x²", CalcKey.Square, KeyKind.Function, R.string.key_square, tag = "square"),
        KeySpec("xʸ", CalcKey.Operator(Symbols.POWER), KeyKind.Function, R.string.key_power, tag = "power"),
        KeySpec("x!", CalcKey.Factorial, KeyKind.Function, R.string.key_factorial, tag = "factorial"),
        KeySpec("π", CalcKey.Constant(Symbols.PI), KeyKind.Function, R.string.key_pi, tag = "pi"),
        KeySpec("e", CalcKey.Constant(Symbols.E), KeyKind.Function, R.string.key_e, tag = "e"),
    ),
)

@Composable
fun Keypad(
    palette: CalcPalette,
    feedback: KeyFeedback,
    onKey: (CalcKey) -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
) {
    val decimal = LocalNumberStyle.current.decimal
    val layout = remember(decimal) { mainLayout(decimal) }
    KeyGrid(layout, palette, feedback, onKey, onAngle = {}, modifier, spacing, maxFont = 34.sp)
}

@Composable
fun ScientificPad(
    palette: CalcPalette,
    angle: AngleUnit,
    feedback: KeyFeedback,
    onKey: (CalcKey) -> Unit,
    onToggleAngle: () -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    rowHeight: Dp = 44.dp,
) {
    val layout = remember(angle) { scientificLayout(angle) }
    KeyGrid(
        layout, palette, feedback, onKey, onToggleAngle,
        modifier.height(rowHeight * layout.size + spacing * (layout.size - 1)),
        spacing, maxFont = 20.sp, compact = true,
    )
}

@Composable
private fun KeyGrid(
    layout: List<List<KeySpec>>,
    palette: CalcPalette,
    feedback: KeyFeedback,
    onKey: (CalcKey) -> Unit,
    onAngle: () -> Unit,
    modifier: Modifier,
    spacing: Dp,
    maxFont: TextUnit,
    compact: Boolean = false,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        layout.forEach { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                row.forEach { spec ->
                    CalcKeyButton(
                        spec = spec,
                        palette = palette,
                        feedback = feedback,
                        onKey = onKey,
                        onAngle = onAngle,
                        maxFont = maxFont,
                        compact = compact,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalcKeyButton(
    spec: KeySpec,
    palette: CalcPalette,
    feedback: KeyFeedback,
    onKey: (CalcKey) -> Unit,
    onAngle: () -> Unit,
    maxFont: TextUnit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()

    // Expressive press: the pill morphs to a squircle and settles back with a spring.
    val corner by animateIntAsState(
        targetValue = if (pressed) 28 else 50,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "corner",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "scale",
    )

    val (targetContainer, targetContent) = keyColors(spec.kind, palette)
    val container by animateColorAsState(targetContainer, label = "container")
    val content by animateColorAsState(targetContent, label = "content")
    val shape = RoundedCornerShape(percent = corner)

    val description = spec.description?.let { stringResource(it) }
    val longPressLabel = spec.longPressLabel?.let { stringResource(it) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(container)
            .then(if (focused) Modifier.border(3.dp, palette.onSurface, shape) else Modifier)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(color = content),
                role = Role.Button,
                onLongClickLabel = longPressLabel,
                onLongClick = spec.longPress?.let { lp ->
                    {
                        feedback.perform(FeedbackKind.LongPress)
                        onKey(lp)
                    }
                },
                onClick = {
                    feedback.perform(
                        when (spec.key) {
                            CalcKey.Equals -> FeedbackKind.Confirm
                            CalcKey.Backspace, CalcKey.Clear -> FeedbackKind.Delete
                            else -> FeedbackKind.Key
                        },
                    )
                    val key = spec.key
                    if (key == null) onAngle() else onKey(key)
                },
            )
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .testTag("key_${spec.tag}"),
    ) {
        if (spec.icon != null) {
            Icon(
                painter = painterResource(spec.icon),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(if (compact) 22.dp else 30.dp),
            )
        } else {
            BasicText(
                text = spec.label,
                style = TextStyle(
                    color = content,
                    fontWeight = when {
                        compact -> FontWeight.Medium
                        spec.kind == KeyKind.Function -> FontWeight.Medium
                        else -> FontWeight.Normal
                    },
                ),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = if (compact) 11.sp else 14.sp,
                    maxFontSize = if (spec.kind == KeyKind.Function && !compact) 26.sp else maxFont,
                ),
                modifier = Modifier.padding(horizontal = if (compact) 4.dp else 8.dp),
            )
        }
    }
}

private fun keyColors(kind: KeyKind, palette: CalcPalette): Pair<Color, Color> = when (kind) {
    KeyKind.Number -> palette.surface to palette.onSurface
    KeyKind.Function -> palette.function to palette.onFunction
    KeyKind.Operator -> palette.operator to palette.onOperator
    KeyKind.Equals -> palette.accent to palette.onAccent
}

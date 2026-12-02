package com.syes.mcal3.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.Image
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColor
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.syes.mcal3.MainActivity
import com.syes.mcal3.R
import com.syes.mcal3.domain.calc.CalcError
import com.syes.mcal3.domain.calc.CalcKey
import com.syes.mcal3.domain.calc.CalcState
import com.syes.mcal3.domain.calc.CalculatorEngine
import com.syes.mcal3.domain.calc.Mode
import com.syes.mcal3.domain.calc.NumberFormatter
import com.syes.mcal3.domain.calc.Symbols
import com.syes.mcal3.ui.theme.CalcPalette
import com.syes.mcal3.ui.theme.DarkPalettes
import com.syes.mcal3.ui.theme.LightPalettes

/** A working mini calculator on the home screen, sharing the app's engine. */
class CalculatorWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            WidgetContent(WidgetStore.read(prefs))
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent {
            WidgetContent(CalcState(expression = "12×3+4", cursor = 6, previewRaw = "40"))
        }
    }
}

class CalculatorWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CalculatorWidget()
}

/** Encodes widget keys as short strings for action parameters and stores the widget's state. */
object WidgetStore {
    private val KeyExpression = stringPreferencesKey("expression")
    private val KeyMode = stringPreferencesKey("mode")
    private val KeyResult = stringPreferencesKey("result")
    private val KeyError = stringPreferencesKey("error")

    fun read(prefs: Preferences): CalcState {
        val expression = prefs[KeyExpression].orEmpty()
        val error = prefs[KeyError]?.let { e -> CalcError.entries.firstOrNull { it.name == e } }
        if (prefs[KeyMode] == Mode.Result.name) {
            return CalcState(expression, expression.length, Mode.Result, resultRaw = prefs[KeyResult])
        }
        // The live preview is cheap to recompute, so it is not stored.
        return CalculatorEngine.moveCursor(CalcState(expression = expression), expression.length).copy(error = error)
    }

    fun write(prefs: MutablePreferences, state: CalcState) {
        prefs[KeyExpression] = state.expression
        prefs[KeyMode] = state.mode.name
        if (state.resultRaw != null) prefs[KeyResult] = state.resultRaw else prefs.remove(KeyResult)
        if (state.error != null) prefs[KeyError] = state.error.name else prefs.remove(KeyError)
    }

    fun encode(key: CalcKey): String = when (key) {
        is CalcKey.Digit -> "d${key.digit}"
        is CalcKey.Operator -> "o${key.symbol}"
        CalcKey.Decimal -> "dec"
        CalcKey.Percent -> "pct"
        CalcKey.Parentheses -> "par"
        CalcKey.Backspace -> "bs"
        CalcKey.Clear -> "clr"
        CalcKey.Equals -> "eq"
        else -> error("Key not on the widget: $key")
    }

    fun decode(code: String): CalcKey? = when {
        code.length == 2 && code[0] == 'd' && code[1].isDigit() -> CalcKey.Digit(code[1])
        code.length == 2 && code[0] == 'o' && code[1] in Symbols.binaryOperators -> CalcKey.Operator(code[1])
        code == "dec" -> CalcKey.Decimal
        code == "pct" -> CalcKey.Percent
        code == "par" -> CalcKey.Parentheses
        code == "bs" -> CalcKey.Backspace
        code == "clr" -> CalcKey.Clear
        code == "eq" -> CalcKey.Equals
        else -> null
    }
}

val KeyParam = ActionParameters.Key<String>("key")

class WidgetKeyAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val key = parameters[KeyParam]?.let(WidgetStore::decode) ?: return
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                WidgetStore.write(this, CalculatorEngine.reduce(WidgetStore.read(prefs), key))
            }
        }
        CalculatorWidget().update(context, glanceId)
    }
}

// ------------------------------------------------------------------------------------------------

private enum class WidgetKeyKind { Number, Function, Operator, Equals }

private data class WidgetKey(val label: String, val key: CalcKey?, val kind: WidgetKeyKind, val description: String = label)

private val Clear = WidgetKey("AC", CalcKey.Clear, WidgetKeyKind.Function, "All clear")
private val Back = WidgetKey("⌫", CalcKey.Backspace, WidgetKeyKind.Function, "Backspace")
private val Pct = WidgetKey("%", CalcKey.Percent, WidgetKeyKind.Function, "Percent")
private val Parens = WidgetKey("( )", CalcKey.Parentheses, WidgetKeyKind.Function, "Parentheses")
private val Dot = WidgetKey(".", CalcKey.Decimal, WidgetKeyKind.Number, "Decimal point")
private val Eq = WidgetKey("=", CalcKey.Equals, WidgetKeyKind.Equals, "Equals")
private fun wOp(c: Char, d: String) = WidgetKey(c.toString(), CalcKey.Operator(c), WidgetKeyKind.Operator, d)
private val Div = wOp(Symbols.DIVIDE, "Divide")
private val Mul = wOp(Symbols.TIMES, "Multiply")
private val Sub = wOp(Symbols.MINUS, "Minus")
private val Add = wOp(Symbols.PLUS, "Plus")

/** Portrait keypad, 4 × 5, for widgets stretched tall. */
private val TallRows: List<List<WidgetKey>> = listOf(
    listOf(Clear, Back, Pct, Div),
    listOf(wDigit('7'), wDigit('8'), wDigit('9'), Mul),
    listOf(wDigit('4'), wDigit('5'), wDigit('6'), Sub),
    listOf(wDigit('1'), wDigit('2'), wDigit('3'), Add),
    listOf(Parens, wDigit('0'), Dot, Eq),
)

/** Compact keypad, 5 × 4, for the default short and wide widget. */
private val WideRows: List<List<WidgetKey>> = listOf(
    listOf(wDigit('7'), wDigit('8'), wDigit('9'), Div, Clear),
    listOf(wDigit('4'), wDigit('5'), wDigit('6'), Mul, Back),
    listOf(wDigit('1'), wDigit('2'), wDigit('3'), Sub, Pct),
    listOf(wDigit('0'), Dot, Parens, Add, Eq),
)

/** Every key the widget can send, for tests. */
internal val WidgetKeys: List<CalcKey> get() {
    val tall = TallRows.flatten().mapNotNull { it.key }.toSet()
    val wide = WideRows.flatten().mapNotNull { it.key }.toSet()
    check(tall == wide) { "Widget layouts differ: ${tall - wide} / ${wide - tall}" }
    return tall.toList()
}

private fun wDigit(c: Char) = WidgetKey(c.toString(), CalcKey.Digit(c), WidgetKeyKind.Number)

private val Light: CalcPalette = LightPalettes[0]
private val Dark: CalcPalette = DarkPalettes[0]

/** The same role from the light and the dark palette, so the widget follows the system theme. */
private fun color(role: CalcPalette.() -> Color): GlanceColor = ColorProvider(day = Light.role(), night = Dark.role())

/** Sizes derived from the widget's actual size, so it stays balanced from 3 × 2 cells up. */
private data class WidgetMetrics(
    val rows: List<List<WidgetKey>>,
    val gap: Dp,
    val padding: Dp,
    val big: TextUnit,
    val small: TextUnit,
    val keyFont: TextUnit,
    val showSecondary: Boolean,
)

private fun metricsFor(size: DpSize): WidgetMetrics {
    val rows = if (size.height >= size.width * 1.15f) TallRows else WideRows
    val compact = size.height < 200.dp
    val padding = if (compact) 6.dp else 8.dp
    val gap = if (compact) 3.dp else 5.dp
    val big = if (compact) 20.sp else if (size.height < 300.dp) 26.sp else 32.sp
    val small = if (compact) 12.sp else 14.sp
    // Display is roughly one big line (plus a small one when there is room); the rest is keys.
    val showSecondary = size.height >= 150.dp
    val display = (big.value * 1.3f + if (showSecondary) small.value * 1.4f else 0f).dp
    val keyHeight = (size.height - padding * 2 - display - gap * rows.size) / rows.size
    val keyFont = (keyHeight.value * 0.48f).coerceIn(12f, 20f).sp
    return WidgetMetrics(rows, gap, padding, big, small, keyFont, showSecondary)
}

@Composable
private fun WidgetContent(state: CalcState) {
    val size = LocalSize.current
    val m = metricsFor(size)
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(color { background })
            .padding(m.padding),
    ) {
        Display(state, size, m)
        Spacer(GlanceModifier.height(m.gap))
        Column(GlanceModifier.fillMaxWidth().defaultWeight()) {
            m.rows.forEachIndexed { r, row ->
                if (r > 0) Spacer(GlanceModifier.height(m.gap))
                Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                    row.forEachIndexed { c, k ->
                        if (c > 0) Spacer(GlanceModifier.width(m.gap))
                        Key(k, m.keyFont, GlanceModifier.defaultWeight().fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun Display(state: CalcState, size: DpSize, m: WidgetMetrics) {
    val isResult = state.mode == Mode.Result
    val maxChars = ((size.width.value - 40f) / (m.big.value * 0.62f)).toInt().coerceAtLeast(6)
    val expression = state.expression.ifEmpty { "0" }
    val secondary = when {
        state.error != null -> when (state.error) {
            CalcError.DivideByZero -> "Can't divide by 0"
            CalcError.TooLarge -> "Too large"
            else -> "Error"
        }
        isResult -> state.resultRaw?.let(NumberFormatter::displayRaw).orEmpty()
        else -> state.previewRaw?.let(NumberFormatter::displayRaw).orEmpty()
    }
    val hero = if (isResult) secondary else expression
    val line = if (isResult) expression else secondary

    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = GlanceModifier
                .size(28.dp)
                .cornerRadius(14.dp)
                .background(color { surface })
                .clickable(actionStartActivity<MainActivity>())
                .semantics { contentDescription = "Open mCal3" },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_open_app),
                contentDescription = null,
                modifier = GlanceModifier.size(16.dp),
                colorFilter = ColorFilter.tint(color { onSurfaceVariant }),
            )
        }
        Column(GlanceModifier.defaultWeight().padding(start = 8.dp, end = 4.dp), horizontalAlignment = Alignment.End) {
            if (m.showSecondary) {
                Text(
                    text = ellipsizeStart(line.ifEmpty { " " }, maxChars * 2),
                    maxLines = 1,
                    style = TextStyle(color = color { onSurfaceVariant }, fontSize = m.small, textAlign = TextAlign.End),
                    modifier = GlanceModifier.fillMaxWidth(),
                )
            }
            Text(
                text = ellipsizeStart(hero, maxChars),
                maxLines = 1,
                style = TextStyle(
                    color = if (state.error != null && isResult) color { error } else color { onSurface },
                    fontSize = m.big,
                    textAlign = TextAlign.End,
                ),
                modifier = GlanceModifier.fillMaxWidth(),
            )
        }
    }
}

/** Long expressions show their end, where the user is typing: "…+12×3". */
private fun ellipsizeStart(text: String, max: Int): String = if (text.length <= max) text else "…" + text.takeLast(max - 1)

@Composable
private fun Key(k: WidgetKey, fontSize: TextUnit, modifier: GlanceModifier) {
    val (container, content) = when (k.kind) {
        WidgetKeyKind.Number -> color { surface } to color { onSurface }
        WidgetKeyKind.Function -> color { function } to color { onFunction }
        WidgetKeyKind.Operator -> color { operator } to color { onOperator }
        WidgetKeyKind.Equals -> color { accent } to color { onAccent }
    }
    Box(
        modifier = modifier
            .cornerRadius(100.dp)
            .background(container)
            .clickable(actionRunCallback<WidgetKeyAction>(actionParametersOf(KeyParam to WidgetStore.encode(k.key!!))))
            .semantics { contentDescription = k.description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            k.label,
            style = TextStyle(color = content, fontSize = fontSize, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
        )
    }
}

package com.syes.mcal3.ui.tools

import com.syes.mcal3.domain.calc.NumberFormatter
import com.syes.mcal3.domain.calc.NumberStyle
import com.syes.mcal3.domain.tools.MeasureUnit
import com.syes.mcal3.domain.tools.PercentMode
import com.syes.mcal3.domain.tools.PercentTools
import com.syes.mcal3.domain.tools.TipCalculator
import com.syes.mcal3.domain.tools.TipResult
import com.syes.mcal3.domain.tools.UnitCategory
import com.syes.mcal3.domain.tools.UnitConverter
import com.syes.mcal3.mvi.MviViewModel
import java.math.BigDecimal

enum class ToolTab { Tip, Percent, Converter }

data class ToolsUiState(
    val tab: ToolTab = ToolTab.Tip,
    val style: NumberStyle = NumberStyle.Default,
    // Tip & split
    val bill: String = "",
    val tipPercent: Int = 15,
    val people: Int = 1,
    val roundUp: Boolean = false,
    val tip: TipResult? = null,
    // Percent
    val percentMode: PercentMode = PercentMode.PercentOf,
    val percentA: String = "",
    val percentB: String = "",
    /** Raw result, null when an input is missing. */
    val percentResult: String? = null,
    val percentUndefined: Boolean = false,
    // Converter
    val category: UnitCategory = UnitCategory.Length,
    val from: MeasureUnit = UnitConverter.defaultPair(UnitCategory.Length).first,
    val to: MeasureUnit = UnitConverter.defaultPair(UnitCategory.Length).second,
    val convertInput: String = "1",
    val convertResult: String? = null,
)

sealed interface ToolsIntent {
    /** Opens the tools, optionally filling inputs with the number currently on the calculator. */
    data class Open(val prefillRaw: String?, val style: NumberStyle) : ToolsIntent
    data class SelectTab(val tab: ToolTab) : ToolsIntent
    data class SetBill(val text: String) : ToolsIntent
    data class SetTipPercent(val percent: Int) : ToolsIntent
    data class SetPeople(val people: Int) : ToolsIntent
    data class SetRoundUp(val roundUp: Boolean) : ToolsIntent
    data class SetPercentMode(val mode: PercentMode) : ToolsIntent
    data class SetPercentA(val text: String) : ToolsIntent
    data class SetPercentB(val text: String) : ToolsIntent
    data class SetCategory(val category: UnitCategory) : ToolsIntent
    data class SetFrom(val unit: MeasureUnit) : ToolsIntent
    data class SetTo(val unit: MeasureUnit) : ToolsIntent
    data object Swap : ToolsIntent
    data class SetConvertInput(val text: String) : ToolsIntent

    /** Sends a number back to the calculator. */
    data class Use(val raw: String) : ToolsIntent
}

sealed interface ToolsEffect {
    data class UseValue(val raw: String) : ToolsEffect
}

class ToolsViewModel : MviViewModel<ToolsUiState, ToolsIntent, ToolsEffect>(ToolsUiState().computed()) {

    override fun onIntent(intent: ToolsIntent) {
        when (intent) {
            is ToolsIntent.Open -> update {
                val prefill = intent.prefillRaw
                    ?.takeIf { BigDecimal(it).signum() > 0 }
                    ?.let { NumberFormatter.toRaw(BigDecimal(it)).replace('.', intent.style.decimal) }
                if (prefill == null) {
                    copy(style = intent.style)
                } else {
                    copy(style = intent.style, bill = prefill, percentB = prefill, convertInput = prefill)
                }
            }
            is ToolsIntent.SelectTab -> update { copy(tab = intent.tab) }
            is ToolsIntent.SetBill -> update { copy(bill = sanitize(intent.text)) }
            is ToolsIntent.SetTipPercent -> update { copy(tipPercent = intent.percent.coerceIn(0, MAX_TIP)) }
            is ToolsIntent.SetPeople -> update { copy(people = intent.people.coerceIn(1, MAX_PEOPLE)) }
            is ToolsIntent.SetRoundUp -> update { copy(roundUp = intent.roundUp) }
            is ToolsIntent.SetPercentMode -> update { copy(percentMode = intent.mode) }
            is ToolsIntent.SetPercentA -> update { copy(percentA = sanitize(intent.text, allowMinus = true)) }
            is ToolsIntent.SetPercentB -> update { copy(percentB = sanitize(intent.text, allowMinus = true)) }
            is ToolsIntent.SetCategory -> update {
                val (from, to) = UnitConverter.defaultPair(intent.category)
                copy(category = intent.category, from = from, to = to)
            }
            is ToolsIntent.SetFrom -> update { if (intent.unit.category == category) copy(from = intent.unit) else this }
            is ToolsIntent.SetTo -> update { if (intent.unit.category == category) copy(to = intent.unit) else this }
            ToolsIntent.Swap -> update { copy(from = to, to = from) }
            is ToolsIntent.SetConvertInput -> update { copy(convertInput = sanitize(intent.text, allowMinus = true)) }
            is ToolsIntent.Use -> sendEffect(ToolsEffect.UseValue(intent.raw))
        }
    }

    private fun update(reduce: ToolsUiState.() -> ToolsUiState) = setState { reduce().computed() }

    /** Keeps only characters that can form a number, so pasted text cannot break parsing. */
    private fun ToolsUiState.sanitize(text: String, allowMinus: Boolean = false): String {
        val decimal = style.decimal
        val out = StringBuilder()
        var seenDecimal = false
        text.forEachIndexed { i, c ->
            when {
                c.isDigit() -> out.append(c)
                (c == decimal || c == '.') && !seenDecimal -> {
                    seenDecimal = true
                    out.append(decimal)
                }
                allowMinus && i == 0 && (c == '-' || c == '−') -> out.append('-')
            }
        }
        return out.toString().take(MAX_INPUT)
    }

    companion object {
        const val MAX_TIP = 100
        const val MAX_PEOPLE = 99
        private const val MAX_INPUT = 15

        fun parse(text: String, style: NumberStyle): BigDecimal? =
            text.replace(style.decimal, '.').takeIf { it.isNotEmpty() && it != "." && it != "-" }
                ?.toBigDecimalOrNull()

        /** Derives every result from the inputs — the reducer stays a pure function of state. */
        internal fun ToolsUiState.computed(): ToolsUiState {
            val billValue = parse(bill, style)
            val tip = billValue?.takeIf { it.signum() >= 0 }
                ?.let { TipCalculator.calculate(it, BigDecimal(tipPercent), people, roundUp) }

            val a = parse(percentA, style)
            val b = parse(percentB, style)
            val percent = if (a != null && b != null) PercentTools.calculate(percentMode, a, b) else null

            val input = parse(convertInput, style)
            val converted = input?.let { UnitConverter.convert(it, from, to) }

            return copy(
                tip = tip,
                percentResult = percent?.let(NumberFormatter::toRaw),
                percentUndefined = a != null && b != null && percent == null,
                convertResult = converted?.let(NumberFormatter::toRaw),
            )
        }
    }
}

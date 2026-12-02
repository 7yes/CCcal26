package com.syes.mcal3.domain.calc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * How numbers are written on screen. Expressions are always stored with "." as the decimal
 * point; the style is applied only when displaying.
 */
data class NumberStyle(
    val decimal: Char = '.',
    /** Thousands separator, or null for no grouping. */
    val grouping: Char? = ',',
) {
    companion object {
        val Default = NumberStyle()

        fun forLocale(locale: Locale, grouping: Boolean = true): NumberStyle {
            val symbols = DecimalFormatSymbols.getInstance(locale)
            val decimal = symbols.decimalSeparator.takeIf { it == '.' || it == ',' } ?: '.'
            var group = symbols.groupingSeparator
            // Plain or no-break spaces read best as a narrow no-break space.
            if (group.isWhitespace() || group == ' ') group = NumberFormatter.NARROW_SPACE
            if (group == decimal) group = if (decimal == ',') '.' else ','
            return NumberStyle(decimal, if (grouping) group else null)
        }
    }
}

/** Formats numbers for display (grouped / scientific) and for re-insertion into expressions (raw). */
object NumberFormatter {
    const val NARROW_SPACE = ' '

    private val DISPLAY_MC = MathContext(15, RoundingMode.HALF_EVEN)
    private val SCI_UPPER = BigDecimal.ONE.scaleByPowerOfTen(15)
    private val SCI_LOWER = BigDecimal.ONE.scaleByPowerOfTen(-9)

    fun normalize(value: BigDecimal): BigDecimal {
        val rounded = value.round(DISPLAY_MC)
        return if (rounded.signum() == 0) BigDecimal.ZERO else rounded.stripTrailingZeros()
    }

    /** Plain machine string, e.g. "-1234.5". */
    fun toRaw(value: BigDecimal): String = normalize(value).toPlainString()

    /** Raw value converted into expression syntax, e.g. "−1234.5". */
    fun rawToExpression(raw: String): String = raw.replace('-', Symbols.MINUS)

    fun displayRaw(raw: String, style: NumberStyle = NumberStyle.Default): String =
        display(BigDecimal(raw), style)

    /** Human-friendly string, e.g. "−1,234.5" or "1.5e20". */
    fun display(value: BigDecimal, style: NumberStyle = NumberStyle.Default): String {
        val n = normalize(value)
        val abs = n.abs()
        val body = if (abs.signum() != 0 && (abs >= SCI_UPPER || abs < SCI_LOWER)) {
            scientific(abs, style)
        } else {
            grouped(abs.toPlainString(), style)
        }
        return if (n.signum() < 0) "${Symbols.MINUS}$body" else body
    }

    /** Fixed number of decimals, e.g. money: "1,234.50". */
    fun displayFixed(value: BigDecimal, decimals: Int, style: NumberStyle = NumberStyle.Default): String {
        val v = value.setScale(decimals, RoundingMode.HALF_UP)
        val body = grouped(v.abs().toPlainString(), style)
        return if (v.signum() < 0) "${Symbols.MINUS}$body" else body
    }

    /**
     * An expression as shown on screen: only the decimal point changes, so every character keeps
     * its index and cursor positions stay valid.
     */
    fun displayExpression(expression: String, style: NumberStyle = NumberStyle.Default): String =
        if (style.decimal == Symbols.POINT) expression else expression.replace(Symbols.POINT, style.decimal)

    private fun scientific(abs: BigDecimal, style: NumberStyle): String {
        val exponent = abs.precision() - abs.scale() - 1
        val mantissa = abs.movePointLeft(exponent).stripTrailingZeros().toPlainString()
        return "${mantissa.replace('.', style.decimal)}e$exponent"
    }

    private fun grouped(plain: String, style: NumberStyle): String {
        val dot = plain.indexOf('.')
        val integer = if (dot < 0) plain else plain.substring(0, dot)
        val fraction = if (dot < 0) "" else style.decimal + plain.substring(dot + 1)
        val groupedInt = style.grouping?.let { g ->
            integer.reversed().chunked(3).joinToString(g.toString()).reversed()
        } ?: integer
        return groupedInt + fraction
    }
}

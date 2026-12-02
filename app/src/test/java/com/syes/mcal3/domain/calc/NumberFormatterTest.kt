package com.syes.mcal3.domain.calc

import com.syes.mcal3.domain.settings.NumberFormatOption
import com.syes.mcal3.domain.settings.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class NumberFormatterTest {
    private val nnbsp = NumberFormatter.NARROW_SPACE

    @Test fun groupsThousandsByDefault() = assertEquals("−1,234,567.89", NumberFormatter.displayRaw("-1234567.89"))
    @Test fun scientificForHugeNumbers() = assertEquals("1.5e20", NumberFormatter.displayRaw("150000000000000000000"))
    @Test fun scientificForTinyNumbers() = assertEquals("1.2e-10", NumberFormatter.displayRaw("0.00000000012"))
    @Test fun roundsToFifteenDigits() = assertEquals("0.333333333333333", NumberFormatter.toRaw(BigDecimal("0.3333333333333333333")))
    @Test fun negativeZeroIsZero() = assertEquals("0", NumberFormatter.toRaw(BigDecimal("-0.000")))

    @Test fun dotCommaStyle() =
        assertEquals("1.234.567,89", NumberFormatter.displayRaw("1234567.89", NumberStyle(',', '.')))

    @Test fun spaceCommaStyle() =
        assertEquals("1${nnbsp}234${nnbsp}567,89", NumberFormatter.displayRaw("1234567.89", NumberStyle(',', nnbsp)))

    @Test fun noGrouping() = assertEquals("1234567.89", NumberFormatter.displayRaw("1234567.89", NumberStyle('.', null)))

    @Test fun scientificUsesStyleDecimal() =
        assertEquals("1,5e20", NumberFormatter.displayRaw("150000000000000000000", NumberStyle(',', '.')))

    @Test fun fixedDecimalsForMoney() {
        assertEquals("1,234.50", NumberFormatter.displayFixed(BigDecimal("1234.5"), 2))
        assertEquals("−0.10", NumberFormatter.displayFixed(BigDecimal("-0.099"), 2))
    }

    @Test fun expressionKeepsLengthSoCursorStaysValid() {
        val expr = "12.5×3"
        val shown = NumberFormatter.displayExpression(expr, NumberStyle(',', '.'))
        assertEquals("12,5×3", shown)
        assertEquals(expr.length, shown.length)
    }

    @Test fun localeStyles() {
        assertEquals(NumberStyle('.', ','), NumberStyle.forLocale(Locale.US))
        assertEquals(NumberStyle(',', '.'), NumberStyle.forLocale(Locale.GERMANY))
        assertEquals(NumberStyle(',', nnbsp), NumberStyle.forLocale(Locale.FRANCE))
        assertEquals(NumberStyle('.', null), NumberStyle.forLocale(Locale.US, grouping = false))
    }

    @Test fun settingsMapToStyles() {
        val s = UserSettings()
        assertEquals(NumberStyle('.', ','), s.copy(numberFormat = NumberFormatOption.CommaDot).numberStyle())
        assertEquals(NumberStyle(',', '.'), s.copy(numberFormat = NumberFormatOption.DotComma).numberStyle())
        assertEquals(NumberStyle(',', nnbsp), s.copy(numberFormat = NumberFormatOption.SpaceComma).numberStyle())
        assertEquals(NumberStyle(',', null), s.copy(numberFormat = NumberFormatOption.DotComma, grouping = false).numberStyle())
        assertEquals(NumberStyle(',', '.'), s.numberStyle(Locale.GERMANY))
    }
}

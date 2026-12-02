package com.syes.mcal3.widget

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.syes.mcal3.domain.calc.CalcError
import com.syes.mcal3.domain.calc.CalcKey
import com.syes.mcal3.domain.calc.CalcState
import com.syes.mcal3.domain.calc.CalculatorEngine
import com.syes.mcal3.domain.calc.Mode
import com.syes.mcal3.domain.calc.Symbols
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetStoreTest {

    @Test fun everyWidgetKeyRoundTrips() {
        val keys = ('0'..'9').map { CalcKey.Digit(it) } +
            listOf(Symbols.PLUS, Symbols.MINUS, Symbols.TIMES, Symbols.DIVIDE).map { CalcKey.Operator(it) } +
            listOf(CalcKey.Decimal, CalcKey.Percent, CalcKey.Parentheses, CalcKey.Backspace, CalcKey.Clear, CalcKey.Equals)
        keys.forEach { assertEquals(it, WidgetStore.decode(WidgetStore.encode(it))) }
    }

    @Test fun bothLayoutsOfferTheSameTwentyKeysAndAllEncode() {
        assertEquals(20, WidgetKeys.size)
        WidgetKeys.forEach { assertEquals(it, WidgetStore.decode(WidgetStore.encode(it))) }
    }

    @Test fun unknownCodesAreIgnored() {
        assertNull(WidgetStore.decode("dx"))
        assertNull(WidgetStore.decode("o?"))
        assertNull(WidgetStore.decode(""))
    }

    @Test fun editingStateRoundTripsWithPreview() {
        val prefs = mutablePreferencesOf()
        val typed = listOf(CalcKey.Digit('6'), CalcKey.Operator(Symbols.TIMES), CalcKey.Digit('7'))
            .fold(CalcState()) { s, k -> CalculatorEngine.reduce(s, k) }
        WidgetStore.write(prefs, typed)
        val read = WidgetStore.read(prefs)
        assertEquals("6×7", read.expression)
        assertEquals("42", read.previewRaw)
        assertEquals(Mode.Editing, read.mode)
    }

    @Test fun resultStateRoundTrips() {
        val prefs = mutablePreferencesOf()
        WidgetStore.write(prefs, CalculatorEngine.restore("6×7", "42"))
        val read = WidgetStore.read(prefs)
        assertEquals(Mode.Result, read.mode)
        assertEquals("42", read.resultRaw)
    }

    @Test fun errorRoundTrips() {
        val prefs = mutablePreferencesOf()
        WidgetStore.write(prefs, CalcState(expression = "5÷0", cursor = 3, error = CalcError.DivideByZero))
        assertEquals(CalcError.DivideByZero, WidgetStore.read(prefs).error)
    }

    @Test fun emptyPreferencesStartAtZero() = assertEquals("", WidgetStore.read(mutablePreferencesOf()).expression)
}

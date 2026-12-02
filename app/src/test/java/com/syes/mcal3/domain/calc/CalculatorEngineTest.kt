package com.syes.mcal3.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEngineTest {
    private fun CalcState.press(vararg keys: CalcKey) = keys.fold(this) { s, k -> CalculatorEngine.reduce(s, k) }
    private fun type(text: String): CalcState = CalcState().press(*text.map(::keyFor).toTypedArray())

    private fun keyFor(c: Char): CalcKey = when (c) {
        in '0'..'9' -> CalcKey.Digit(c)
        '.' -> CalcKey.Decimal
        '%' -> CalcKey.Percent
        '(', ')' -> CalcKey.Parentheses
        '=' -> CalcKey.Equals
        '²' -> CalcKey.Square
        '!' -> CalcKey.Factorial
        'π', 'e' -> CalcKey.Constant(c)
        else -> CalcKey.Operator(c)
    }

    @Test fun startsAtZero() {
        val s = CalcState()
        assertEquals("", s.expression)
        assertEquals(Mode.Editing, s.mode)
    }

    @Test fun livePreview() {
        val s = type("12+3")
        assertEquals("12+3", s.expression)
        assertEquals("15", s.previewRaw)
    }

    @Test fun noPreviewForPlainNumber() = assertNull(type("12").previewRaw)

    @Test fun equalsShowsResult() {
        val s = type("12+3=")
        assertEquals(Mode.Result, s.mode)
        assertEquals("15", s.resultRaw)
        assertNull(s.previewRaw)
    }

    @Test fun isNewResultOnlyForOperations() {
        val before = type("12+3")
        assertTrue(CalculatorEngine.isNewResult(before, before.press(CalcKey.Equals)))
        val plain = type("12")
        assertFalse(CalculatorEngine.isNewResult(plain, plain.press(CalcKey.Equals)))
        val result = type("1+1=")
        assertFalse("pressing = twice records once", CalculatorEngine.isNewResult(result, result.press(CalcKey.Equals)))
    }

    @Test fun editingAfterResultInTheMiddle() {
        var s = type("12+3=")
        s = CalculatorEngine.moveCursor(s, 1)
        assertEquals(Mode.Editing, s.mode)
        s = s.press(CalcKey.Digit('0'))
        assertEquals("102+3", s.expression)
        assertEquals("105", s.previewRaw)
        s = s.press(CalcKey.Equals)
        assertEquals("105", s.resultRaw)
    }

    @Test fun insertSignInTheMiddle() {
        var s = CalculatorEngine.moveCursor(type("5×3"), 2)
        s = s.press(CalcKey.Operator(Symbols.MINUS))
        assertEquals("5×−3", s.expression)
        assertEquals("-15", s.previewRaw)
    }

    @Test fun operatorAfterResultContinues() = assertEquals("6+1", type("2×3=+1").expression)
    @Test fun squareAfterResultContinues() = assertEquals("6²", type("2×3=²").expression)
    @Test fun digitAfterResultStartsFresh() = assertEquals("9", type("2×3=9").expression)
    @Test fun functionAfterResultStartsFresh() =
        assertEquals("sin(", type("2×3=").press(CalcKey.Function("sin")).expression)
    @Test fun operatorReplacesPrevious() = assertEquals("5×", type("5+×").expression)
    @Test fun cannotStartWithTimes() = assertEquals("", type("×").expression)
    @Test fun unaryMinusAfterPower() = assertEquals("2^−", type("2^−").expression)
    @Test fun singleDecimalPerNumber() = assertEquals("1.5", type("1.5.").expression)
    @Test fun decimalAddsLeadingZero() = assertEquals("0.", type(".").expression)
    @Test fun leadingZeroReplaced() = assertEquals("5", type("05").expression)
    @Test fun leadingZeroReplacedByConstant() = assertEquals("π", type("0π").expression)
    @Test fun smartParentheses() = assertEquals("(2+3)", type("(2+3)").expression)
    @Test fun equalsClosesParentheses() = assertEquals("(2+3)", type("(2+3=").expression)
    @Test fun parenthesisClosesAfterConstant() = assertEquals("(2π)", type("(2π)").expression)
    @Test fun squareNeedsOperand() = assertEquals("", type("²").expression)
    @Test fun factorialNeedsOperand() = assertEquals("2+", type("2+!").expression)

    @Test fun functionKeyInsertsNameAndParenthesis() {
        val s = CalcState().press(CalcKey.Function("sin"), CalcKey.Digit('3'), CalcKey.Digit('0'))
        assertEquals("sin(30", s.expression)
        assertEquals("0.5", s.previewRaw)
    }

    @Test fun backspaceDeletesWholeFunctionToken() {
        val s = CalcState().press(CalcKey.Digit('2'), CalcKey.Function("log"), CalcKey.Backspace)
        assertEquals("2", s.expression)
    }

    @Test fun cursorNeverLandsInsideFunctionName() {
        val s = CalculatorEngine.moveCursor(CalcState().press(CalcKey.Function("cos"), CalcKey.Digit('0')), 2)
        assertEquals("snapped after \"cos(\"", 4, s.cursor)
    }

    @Test fun backspaceAtCursor() {
        val s = CalculatorEngine.moveCursor(type("123"), 2).press(CalcKey.Backspace)
        assertEquals("13", s.expression)
        assertEquals(1, s.cursor)
    }

    @Test fun errorShownAndClearedOnNextKey() {
        var s = type("5÷0=")
        assertEquals(CalcError.DivideByZero, s.error)
        s = s.press(CalcKey.Backspace)
        assertNull(s.error)
    }

    @Test fun clearResetsToZero() = assertEquals(CalcState(), type("12+3=").press(CalcKey.Clear))

    @Test fun insertValueAddsMultiplication() {
        val s = CalculatorEngine.insertValue(type("2"), "-4")
        assertEquals("2×−4", s.expression)
        assertEquals("-8", s.previewRaw)
    }

    @Test fun insertValueIntoEmptyReplaces() = assertEquals("42", CalculatorEngine.insertValue(CalcState(), "42").expression)

    @Test fun insertValueAfterResultStartsFresh() =
        assertEquals("7", CalculatorEngine.insertValue(type("1+1="), "7").expression)

    @Test fun restore() {
        val s = CalculatorEngine.restore("7×6", "42")
        assertEquals("7×6", s.expression)
        assertEquals("42", s.resultRaw)
        assertEquals(Mode.Result, s.mode)
    }

    @Test fun currentValue() {
        assertNull(CalculatorEngine.currentValue(CalcState()))
        assertEquals("12", CalculatorEngine.currentValue(type("12")))
        assertEquals("15", CalculatorEngine.currentValue(type("(12+3")))
        assertEquals("15", CalculatorEngine.currentValue(type("12+3=")))
        assertNull(CalculatorEngine.currentValue(type("12+")))
    }

    @Test fun refreshRecomputesForNewAngleUnit() {
        val deg = CalcState().press(CalcKey.Function("sin"), CalcKey.Digit('9'), CalcKey.Digit('0'))
        assertEquals("1", deg.previewRaw)
        val rad = CalculatorEngine.refresh(deg, AngleUnit.Radians)
        assertEquals("0.893996663600558", rad.previewRaw)
    }

    @Test fun refreshUpdatesShownResult() {
        val deg = CalculatorEngine.reduce(
            CalcState().press(CalcKey.Function("cos"), CalcKey.Digit('0')), CalcKey.Equals,
        )
        val rad = CalculatorEngine.refresh(CalculatorEngine.restore("cos(π)", "1"), AngleUnit.Radians)
        assertEquals("1", deg.resultRaw)
        assertEquals("-1", rad.resultRaw)
    }

    @Test fun expressionLengthIsLimited() {
        var s = CalcState()
        repeat(CalculatorEngine.MAX_LENGTH + 10) { s = s.press(CalcKey.Digit('1')) }
        assertEquals(CalculatorEngine.MAX_LENGTH, s.expression.length)
    }

    @Test fun hasOperation() {
        assertFalse(CalculatorEngine.hasOperation("12"))
        assertFalse(CalculatorEngine.hasOperation("−12"))
        assertTrue(CalculatorEngine.hasOperation("1+2"))
        assertTrue(CalculatorEngine.hasOperation("π"))
        assertTrue(CalculatorEngine.hasOperation("sin(3)"))
    }
}

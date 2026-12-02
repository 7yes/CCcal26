package com.syes.mcal3.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class EvaluatorTest {
    private fun eval(s: String, angle: AngleUnit = AngleUnit.Degrees): String = when (val r = Evaluator.evaluate(s, angle)) {
        is EvalResult.Success -> NumberFormatter.toRaw(r.value)
        is EvalResult.Failure -> r.error.name
    }

    // Basic arithmetic -------------------------------------------------------------------------

    @Test fun basicPrecedence() = assertEquals("14", eval("2+3×4"))
    @Test fun decimalsAreExact() = assertEquals("0.3", eval("0.1+0.2"))
    @Test fun parentheses() = assertEquals("20", eval("(2+3)×4"))
    @Test fun unclosedParentheses() = assertEquals("20", eval("(2+3)×(4"))
    @Test fun implicitMultiplication() = assertEquals("10", eval("2(5)"))
    @Test fun unaryMinus() = assertEquals("-6", eval("3×−2"))
    @Test fun leadingMinus() = assertEquals("-1", eval("−3+2"))
    @Test fun division() = assertEquals("0.333333333333333", eval("1÷3"))
    @Test fun divideByZero() = assertEquals("DivideByZero", eval("5÷0"))
    @Test fun trailingOperatorIsInvalid() = assertEquals("Invalid", eval("5+"))
    @Test fun emptyIsInvalid() = assertEquals("Invalid", eval(""))
    @Test fun percentAlone() = assertEquals("0.5", eval("50%"))
    @Test fun percentOfLeftOperandOnAdd() = assertEquals("55", eval("50+10%"))
    @Test fun percentOfLeftOperandOnSubtract() = assertEquals("45", eval("50−10%"))
    @Test fun percentOnMultiply() = assertEquals("5", eval("50×10%"))
    @Test fun asciiOperatorsAccepted() = assertEquals("7", eval("1+2*3"))
    @Test fun tooLarge() = assertEquals("TooLarge", eval("99999999999999999999×99999999999999999999×99999999999999"))

    // Scientific ---------------------------------------------------------------------------------

    @Test fun sinDegreesIsExactAtCommonAngles() {
        assertEquals("0.5", eval("sin(30)"))
        assertEquals("1", eval("sin(90)"))
        assertEquals("0", eval("sin(180)"))
        assertEquals("0", eval("cos(90)"))
        assertEquals("-1", eval("cos(180)"))
        assertEquals("1", eval("tan(45)"))
    }

    @Test fun trigInRadians() {
        assertEquals("1", eval("sin(π÷2)", AngleUnit.Radians))
        assertEquals("-1", eval("cos(π)", AngleUnit.Radians))
    }

    @Test fun tanOf90DegreesIsUndefined() = assertEquals("Undefined", eval("tan(90)"))
    @Test fun unclosedFunction() = assertEquals("0.5", eval("sin(30"))
    @Test fun squareRoot() = assertEquals("4", eval("√(16)"))
    @Test fun squareRootOfNegativeIsUndefined() = assertEquals("Undefined", eval("√(−4)"))
    @Test fun naturalLog() = assertEquals("1", eval("ln(e)"))
    @Test fun log10() = assertEquals("3", eval("log(1000)"))
    @Test fun logOfZeroIsUndefined() = assertEquals("Undefined", eval("log(0)"))
    @Test fun piConstant() = assertEquals("3.14159265358979", eval("π"))
    @Test fun implicitMultiplicationWithConstantsAndFunctions() {
        assertEquals("6.28318530717959", eval("2π"))
        assertEquals("1", eval("2sin(30)"))
        assertEquals("8", eval("2√(16)"))
    }

    @Test fun power() = assertEquals("1024", eval("2^10"))
    @Test fun powerIsRightAssociative() = assertEquals("512", eval("2^3^2"))
    @Test fun powerBindsTighterThanUnaryMinus() = assertEquals("-4", eval("−2^2"))
    @Test fun negativeExponent() = assertEquals("0.5", eval("2^−1"))
    @Test fun fractionalExponent() = assertEquals("3", eval("9^0.5"))
    @Test fun negativeBaseFractionalExponentIsUndefined() = assertEquals("Undefined", eval("(−8)^0.5"))
    @Test fun zeroToNegativePowerDividesByZero() = assertEquals("DivideByZero", eval("0^−1"))
    @Test fun hugePowerIsTooLarge() = assertEquals("TooLarge", eval("10^99"))

    @Test fun square() = assertEquals("81", eval("9²"))
    @Test fun squareBeforeTimes() = assertEquals("50", eval("2×5²"))
    @Test fun factorial() = assertEquals("120", eval("5!"))
    @Test fun factorialOfZero() = assertEquals("1", eval("0!"))
    @Test fun factorialOfFractionIsUndefined() = assertEquals("Undefined", eval("2.5!"))
    @Test fun hugeFactorialIsTooLarge() = assertEquals("TooLarge", eval("100!"))
    @Test fun unknownFunctionIsInvalid() = assertEquals("Invalid", eval("foo(2)"))
    @Test fun functionWithoutParenthesisIsInvalid() = assertEquals("Invalid", eval("sin30"))
}

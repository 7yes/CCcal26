package com.syes.mcal3.domain.calc

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs

/** Symbols used in expressions shown to the user. */
object Symbols {
    const val PLUS = '+'
    const val MINUS = '−' // U+2212, typographically correct minus
    const val TIMES = '×'
    const val DIVIDE = '÷'
    const val POWER = '^'
    const val PERCENT = '%'
    const val SQUARE = '²'
    const val FACTORIAL = '!'
    const val OPEN = '('
    const val CLOSE = ')'
    const val POINT = '.'
    const val PI = 'π'
    const val E = 'e'
    const val SQRT = "√"

    val binaryOperators = setOf(PLUS, MINUS, TIMES, DIVIDE, POWER)
    val postfixOperators = setOf(PERCENT, SQUARE, FACTORIAL)
    val constants = setOf(PI, E)

    /** Functions are always written with an opening parenthesis, e.g. "sin(". */
    val functions = listOf("sin", "cos", "tan", "ln", "log", SQRT)

    /** True if [c] can end an operand, so a following number/function is an implicit multiplication. */
    fun endsOperand(c: Char?): Boolean =
        c != null && (c.isDigit() || c == POINT || c == CLOSE || c in postfixOperators || c in constants)
}

enum class AngleUnit { Degrees, Radians }

enum class CalcError { DivideByZero, Invalid, TooLarge, Undefined }

sealed interface EvalResult {
    data class Success(val value: BigDecimal) : EvalResult
    data class Failure(val error: CalcError) : EvalResult
}

/**
 * Recursive-descent evaluator using [BigDecimal] so that `0.1 + 0.2` is exactly `0.3`.
 *
 * Grammar:
 * ```
 * expression := term (('+' | '−') term)*
 * term       := unary (('×' | '÷') unary | implicit-multiply unary)*
 * unary      := ('−' | '+') unary | power
 * power      := postfix ('^' unary)?          // right-associative, binds tighter than unary minus
 * postfix    := primary ('%' | '²' | '!')*
 * primary    := number | constant | function '(' expression ')'? | '(' expression ')'?
 * ```
 * Percent follows the familiar calculator convention: `50 + 10%` is `55`
 * (10% *of the left operand*), while `50 × 10%` is `5`.
 * Trigonometric functions use [AngleUnit]; transcendental functions are computed in double
 * precision and rounded, which is far beyond the 15 digits shown.
 */
object Evaluator {
    private val MC = MathContext(34, RoundingMode.HALF_EVEN)
    private val LIMIT = BigDecimal.ONE.scaleByPowerOfTen(50)
    private val HUNDRED = BigDecimal(100)
    private val PI_VALUE = BigDecimal("3.141592653589793238462643383279503")
    private val E_VALUE = BigDecimal("2.718281828459045235360287471352662")
    private const val MAX_FACTORIAL = 1000

    fun evaluate(input: String, angle: AngleUnit = AngleUnit.Degrees): EvalResult {
        if (input.isBlank()) return EvalResult.Failure(CalcError.Invalid)
        return try {
            val parser = Parser(input, angle)
            val value = parser.parseExpression()
            if (!parser.atEnd()) throw ParseException()
            if (value.abs() >= LIMIT) EvalResult.Failure(CalcError.TooLarge)
            else EvalResult.Success(value)
        } catch (_: DivideByZeroException) {
            EvalResult.Failure(CalcError.DivideByZero)
        } catch (_: UndefinedException) {
            EvalResult.Failure(CalcError.Undefined)
        } catch (_: TooLargeException) {
            EvalResult.Failure(CalcError.TooLarge)
        } catch (_: ParseException) {
            EvalResult.Failure(CalcError.Invalid)
        } catch (_: ArithmeticException) {
            EvalResult.Failure(CalcError.TooLarge)
        } catch (_: NumberFormatException) {
            EvalResult.Failure(CalcError.Invalid)
        }
    }

    private class ParseException : RuntimeException()
    private class DivideByZeroException : RuntimeException()
    private class UndefinedException : RuntimeException()
    private class TooLargeException : RuntimeException()

    private class Term(val value: BigDecimal, val isPercent: Boolean)

    private class Parser(private val s: String, private val angle: AngleUnit) {
        private var pos = 0

        fun atEnd(): Boolean {
            skipWhitespace()
            return pos >= s.length
        }

        private fun skipWhitespace() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? {
            skipWhitespace()
            return s.getOrNull(pos)
        }

        private fun Char.isMinus() = this == Symbols.MINUS || this == '-'
        private fun Char.isTimes() = this == Symbols.TIMES || this == '*'
        private fun Char.isDivide() = this == Symbols.DIVIDE || this == '/'

        private fun functionAt(): String? = Symbols.functions.firstOrNull { s.startsWith(it, pos) }

        /** Whether the next token starts an operand that multiplies implicitly ("2π", "3sin(", "2(4)"). */
        private fun startsImplicitOperand(c: Char): Boolean =
            c == Symbols.OPEN || c.isDigit() || c == Symbols.POINT || c in Symbols.constants || functionAt() != null

        fun parseExpression(): BigDecimal {
            var left = parseTerm().value
            while (true) {
                val c = peek() ?: break
                if (c != Symbols.PLUS && !c.isMinus()) break
                pos++
                val right = parseTerm()
                // "a + b%" means "a + (a × b / 100)".
                val operand = if (right.isPercent) left.multiply(right.value, MC) else right.value
                left = if (c == Symbols.PLUS) left.add(operand, MC) else left.subtract(operand, MC)
                checkRange(left)
            }
            return left
        }

        private fun parseTerm(): Term {
            var term = parseUnary()
            while (true) {
                val c = peek() ?: break
                term = when {
                    c.isTimes() -> {
                        pos++
                        Term(checkRange(term.value.multiply(parseUnary().value, MC)), false)
                    }
                    c.isDivide() -> {
                        pos++
                        val divisor = parseUnary().value
                        if (divisor.signum() == 0) throw DivideByZeroException()
                        Term(checkRange(term.value.divide(divisor, MC)), false)
                    }
                    startsImplicitOperand(c) -> Term(checkRange(term.value.multiply(parseUnary().value, MC)), false)
                    else -> break
                }
            }
            return term
        }

        private fun parseUnary(): Term {
            val c = peek() ?: throw ParseException()
            return when {
                c.isMinus() -> {
                    pos++
                    val inner = parseUnary()
                    Term(inner.value.negate(), inner.isPercent)
                }
                c == Symbols.PLUS -> {
                    pos++
                    parseUnary()
                }
                else -> parsePower()
            }
        }

        private fun parsePower(): Term {
            val base = parsePostfix()
            if (peek() != Symbols.POWER) return base
            pos++
            val exponent = parseUnary().value
            return Term(power(base.value, exponent), false)
        }

        private fun parsePostfix(): Term {
            var value = parsePrimary()
            var percent = false
            while (true) {
                when (peek()) {
                    Symbols.PERCENT -> {
                        value = value.divide(HUNDRED, MC)
                        percent = true
                    }
                    Symbols.SQUARE -> {
                        value = checkRange(value.multiply(value, MC))
                        percent = false
                    }
                    Symbols.FACTORIAL -> {
                        value = factorial(value)
                        percent = false
                    }
                    else -> break
                }
                pos++
            }
            return Term(value, percent)
        }

        private fun parsePrimary(): BigDecimal {
            val c = peek() ?: throw ParseException()
            if (c == Symbols.OPEN) {
                pos++
                return parseGroup()
            }
            if (c == Symbols.PI) {
                pos++
                return PI_VALUE
            }
            if (c == Symbols.E) {
                pos++
                return E_VALUE
            }
            functionAt()?.let { name ->
                pos += name.length
                if (peek() != Symbols.OPEN) throw ParseException()
                pos++
                return applyFunction(name, parseGroup())
            }
            if (c.isDigit() || c == Symbols.POINT) {
                val start = pos
                var seenPoint = false
                while (pos < s.length) {
                    val ch = s[pos]
                    if (ch.isDigit()) {
                        pos++
                    } else if (ch == Symbols.POINT && !seenPoint) {
                        seenPoint = true
                        pos++
                    } else {
                        break
                    }
                }
                val token = s.substring(start, pos)
                if (token == ".") throw ParseException()
                return BigDecimal(token)
            }
            throw ParseException()
        }

        /** Parses the inside of a group whose "(" was consumed; the closing ")" may be omitted at the end. */
        private fun parseGroup(): BigDecimal {
            val inner = parseExpression()
            when (peek()) {
                Symbols.CLOSE -> pos++
                null -> Unit
                else -> throw ParseException()
            }
            return inner
        }

        private fun applyFunction(name: String, x: BigDecimal): BigDecimal = when (name) {
            Symbols.SQRT -> {
                if (x.signum() < 0) throw UndefinedException()
                x.sqrt(MC)
            }
            "ln" -> {
                if (x.signum() <= 0) throw UndefinedException()
                fromDouble(kotlin.math.ln(x.toDouble()))
            }
            "log" -> {
                if (x.signum() <= 0) throw UndefinedException()
                fromDouble(kotlin.math.log10(x.toDouble()))
            }
            "sin", "cos", "tan" -> trig(name, x)
            else -> throw ParseException()
        }

        private fun trig(name: String, x: BigDecimal): BigDecimal {
            if (x.abs() > LIMIT) throw TooLargeException()
            val radians = if (angle == AngleUnit.Degrees) {
                // Reduce in exact decimal first so sin(180) is 0 and not 1.2e-16.
                Math.toRadians(x.remainder(BigDecimal(360)).toDouble())
            } else {
                x.toDouble()
            }
            val sin = kotlin.math.sin(radians)
            val cos = kotlin.math.cos(radians)
            return when (name) {
                "sin" -> fromDouble(sin)
                "cos" -> fromDouble(cos)
                else -> {
                    if (abs(cos) < 1e-12) throw UndefinedException()
                    fromDouble(sin / cos)
                }
            }
        }

        private fun power(base: BigDecimal, exponent: BigDecimal): BigDecimal {
            val stripped = exponent.stripTrailingZeros()
            val isInteger = stripped.scale() <= 0
            if (isInteger && stripped.abs() <= BigDecimal(999)) {
                val n = stripped.toInt()
                if (n < 0 && base.signum() == 0) throw DivideByZeroException()
                if (base.abs() > BigDecimal.ONE && n > 0 && base.abs().precision() - base.abs().scale() > 50 / n + 1) {
                    throw TooLargeException()
                }
                return checkRange(base.pow(n, MC))
            }
            if (base.signum() < 0) throw UndefinedException()
            val result = Math.pow(base.toDouble(), exponent.toDouble())
            if (result.isNaN()) throw UndefinedException()
            if (result.isInfinite()) throw TooLargeException()
            return checkRange(fromDouble(result))
        }

        private fun factorial(x: BigDecimal): BigDecimal {
            val stripped = x.stripTrailingZeros()
            if (x.signum() < 0 || stripped.scale() > 0) throw UndefinedException()
            if (stripped > BigDecimal(MAX_FACTORIAL)) throw TooLargeException()
            var acc = BigInteger.ONE
            for (i in 2..stripped.toInt()) acc = acc.multiply(BigInteger.valueOf(i.toLong()))
            return checkRange(BigDecimal(acc))
        }

        private fun fromDouble(d: Double): BigDecimal {
            if (d.isNaN()) throw UndefinedException()
            if (d.isInfinite()) throw TooLargeException()
            // Snap values like 1e-17 (floating-point noise) to an exact zero.
            return if (abs(d) < 1e-15) BigDecimal.ZERO else BigDecimal(d).round(MathContext(16, RoundingMode.HALF_EVEN))
        }

        private fun checkRange(v: BigDecimal): BigDecimal {
            if (v.abs() >= LIMIT.multiply(LIMIT)) throw TooLargeException()
            return v
        }
    }
}

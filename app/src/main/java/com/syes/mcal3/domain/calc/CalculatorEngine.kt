package com.syes.mcal3.domain.calc

import com.syes.mcal3.domain.calc.Symbols.CLOSE
import com.syes.mcal3.domain.calc.Symbols.DIVIDE
import com.syes.mcal3.domain.calc.Symbols.FACTORIAL
import com.syes.mcal3.domain.calc.Symbols.MINUS
import com.syes.mcal3.domain.calc.Symbols.OPEN
import com.syes.mcal3.domain.calc.Symbols.PERCENT
import com.syes.mcal3.domain.calc.Symbols.POINT
import com.syes.mcal3.domain.calc.Symbols.SQUARE
import com.syes.mcal3.domain.calc.Symbols.TIMES

sealed interface CalcKey {
    data class Digit(val digit: Char) : CalcKey {
        init {
            require(digit in '0'..'9')
        }
    }

    data class Operator(val symbol: Char) : CalcKey {
        init {
            require(symbol in Symbols.binaryOperators)
        }
    }

    /** A scientific function such as "sin"; inserted as "sin(". */
    data class Function(val name: String) : CalcKey {
        init {
            require(name in Symbols.functions)
        }
    }

    data class Constant(val symbol: Char) : CalcKey {
        init {
            require(symbol in Symbols.constants)
        }
    }

    data object Decimal : CalcKey
    data object Percent : CalcKey
    data object Square : CalcKey
    data object Factorial : CalcKey
    data object Parentheses : CalcKey
    data object Backspace : CalcKey
    data object Clear : CalcKey
    data object Equals : CalcKey
}

enum class Mode {
    /** The user is typing; the expression shows a cursor and a live preview. */
    Editing,

    /** "=" was pressed; the result is the hero, the expression stays tappable for edits. */
    Result,
}

/** One calculator's editing state. Numbers are raw machine strings ("-1234.5"); the UI formats them. */
data class CalcState(
    val expression: String = "",
    val cursor: Int = 0,
    val mode: Mode = Mode.Editing,
    val resultRaw: String? = null,
    /** Live result while editing. */
    val previewRaw: String? = null,
    val error: CalcError? = null,
)

/** Pure state reducer for a single calculator. */
object CalculatorEngine {
    const val MAX_LENGTH = 100

    fun reduce(state: CalcState, key: CalcKey, angle: AngleUnit = AngleUnit.Degrees): CalcState =
        when (key) {
            CalcKey.Clear -> CalcState()
            CalcKey.Equals -> evaluate(state, angle)
            else -> {
                val base = if (state.mode == Mode.Result) continueFromResult(state, key) else state
                edit(base.copy(error = null), key).withPreview(angle)
            }
        }

    /** True when going from [old] to [new] produced a result worth keeping in history. */
    fun isNewResult(old: CalcState, new: CalcState): Boolean =
        old.mode != Mode.Result && new.mode == Mode.Result && new.resultRaw != null && hasOperation(new.expression)

    /** Recomputes the preview, e.g. after switching between degrees and radians. */
    fun refresh(state: CalcState, angle: AngleUnit): CalcState = when {
        state.mode == Mode.Result -> {
            val r = Evaluator.evaluate(state.expression, angle)
            if (r is EvalResult.Success) state.copy(resultRaw = NumberFormatter.toRaw(r.value), error = null) else state
        }
        else -> state.withPreview(angle)
    }

    /**
     * Places the cursor (e.g. after a tap on the expression), never inside a function name.
     * Also turns a result back into an editable expression.
     */
    fun moveCursor(state: CalcState, position: Int, angle: AngleUnit = AngleUnit.Degrees): CalcState =
        state.copy(
            cursor = snapToToken(state.expression, position.coerceIn(0, state.expression.length)),
            mode = Mode.Editing,
            resultRaw = null,
            error = null,
        ).withPreview(angle)

    fun restore(expression: String, resultRaw: String): CalcState =
        CalcState(expression = expression, cursor = expression.length, mode = Mode.Result, resultRaw = resultRaw)

    /** Inserts a raw value at the cursor, adding "×" where it would otherwise merge with a number. */
    fun insertValue(state: CalcState, raw: String, angle: AngleUnit = AngleUnit.Degrees): CalcState {
        val value = NumberFormatter.rawToExpression(raw)
        if (state.mode == Mode.Result || state.expression.isEmpty()) return editing(state, value).withPreview(angle)
        val before = state.expression.substring(0, state.cursor)
        val after = state.expression.substring(state.cursor)
        val prev = before.lastOrNull()
        val next = after.firstOrNull()
        val prefix = if (Symbols.endsOperand(prev)) "$TIMES" else ""
        val suffix = if (next != null && (next.isDigit() || next == POINT || next == OPEN || next in Symbols.constants)) "$TIMES" else ""
        return insert(state.copy(error = null), prefix + value + suffix).withPreview(angle)
    }

    /**
     * The number currently on screen: the result, or the expression's value while editing.
     * Null when the expression is empty or incomplete.
     */
    fun currentValue(state: CalcState, angle: AngleUnit = AngleUnit.Degrees): String? {
        if (state.mode == Mode.Result) return state.resultRaw
        if (state.expression.isBlank()) return null
        val r = Evaluator.evaluate(closeParentheses(state.expression), angle)
        return (r as? EvalResult.Success)?.let { NumberFormatter.toRaw(it.value) }
    }

    fun hasOperation(expr: String): Boolean {
        val first = expr.firstOrNull() ?: return false
        val leadingIsOperation = !first.isDigit() && first != POINT && first != MINUS && first != '-'
        return leadingIsOperation || expr.drop(1).any { !it.isDigit() && it != POINT }
    }

    // ---------------------------------------------------------------------------------------------

    private fun evaluate(state: CalcState, angle: AngleUnit): CalcState {
        if (state.mode == Mode.Result || state.expression.isBlank()) return state
        val expression = closeParentheses(state.expression)
        return when (val r = Evaluator.evaluate(expression, angle)) {
            is EvalResult.Failure -> state.copy(error = r.error)
            is EvalResult.Success -> state.copy(
                expression = expression,
                cursor = expression.length,
                mode = Mode.Result,
                resultRaw = NumberFormatter.toRaw(r.value),
                previewRaw = null,
                error = null,
            )
        }
    }

    private fun continueFromResult(state: CalcState, key: CalcKey): CalcState = when (key) {
        is CalcKey.Operator, CalcKey.Percent, CalcKey.Square, CalcKey.Factorial ->
            editing(state, state.resultRaw?.let(NumberFormatter::rawToExpression).orEmpty())
        CalcKey.Backspace -> editing(state, state.expression)
        else -> editing(state, "") // a digit, ".", "(", function or constant starts a fresh calculation
    }

    private fun editing(state: CalcState, expression: String) = state.copy(
        expression = expression,
        cursor = expression.length,
        mode = Mode.Editing,
        resultRaw = null,
        error = null,
    )

    private fun edit(state: CalcState, key: CalcKey): CalcState {
        val before = state.expression.substring(0, state.cursor)
        val prev = before.lastOrNull()
        return when (key) {
            is CalcKey.Digit -> replaceLoneZeroOrInsert(state, "${key.digit}")
            is CalcKey.Constant -> replaceLoneZeroOrInsert(state, "${key.symbol}")
            is CalcKey.Function -> replaceLoneZeroOrInsert(state, "${key.name}$OPEN")
            CalcKey.Decimal -> inputDecimal(state)
            is CalcKey.Operator -> inputOperator(state, key.symbol)
            CalcKey.Percent -> if (Symbols.endsOperand(prev)) insert(state, "$PERCENT") else state
            CalcKey.Square -> if (Symbols.endsOperand(prev)) insert(state, "$SQUARE") else state
            CalcKey.Factorial -> if (Symbols.endsOperand(prev)) insert(state, "$FACTORIAL") else state
            CalcKey.Parentheses -> {
                val open = before.count { it == OPEN } - before.count { it == CLOSE }
                insert(state, if (open > 0 && Symbols.endsOperand(prev)) "$CLOSE" else "$OPEN")
            }
            CalcKey.Backspace -> backspace(state)
            CalcKey.Clear, CalcKey.Equals -> state
        }
    }

    private fun backspace(state: CalcState): CalcState {
        if (state.cursor == 0) return state
        val before = state.expression.substring(0, state.cursor)
        val token = Symbols.functions.firstOrNull { before.endsWith("$it$OPEN") }?.let { "$it$OPEN" }
        val length = token?.length ?: 1
        return replace(state, state.cursor - length, state.cursor, "")
    }

    /** "0" followed by "5" becomes "5" (also for π and functions), but "0.5" and "10" are kept. */
    private fun replaceLoneZeroOrInsert(state: CalcState, text: String): CalcState {
        val (left, right) = numberAround(state)
        if (left == "0" && right.isEmpty()) return replace(state, state.cursor - 1, state.cursor, text)
        return insert(state, text)
    }

    private fun inputDecimal(state: CalcState): CalcState {
        val (left, right) = numberAround(state)
        if (POINT in left || POINT in right) return state
        return insert(state, if (left.isEmpty()) "0$POINT" else "$POINT")
    }

    private fun inputOperator(state: CalcState, op: Char): CalcState {
        val expr = state.expression
        var start = state.cursor
        var end = state.cursor
        // Editing in the middle: an operator right after the cursor gets replaced.
        if (expr.getOrNull(end)?.let { it in Symbols.binaryOperators } == true) end++
        // Collapse the operator run before the cursor (e.g. "3×−" then "+" -> "3+").
        while (start > 0 && expr[start - 1] in Symbols.binaryOperators) start--
        val run = expr.substring(start, state.cursor)
        val anchor = expr.getOrNull(start - 1) // last operand-ish char, or '(' / null

        if (anchor == null || anchor == OPEN) {
            // Only a sign may start an expression or a parenthesised group.
            return if (op == MINUS) replace(state, start, end, "$MINUS") else state
        }
        // Allow a unary minus after ×, ÷ or ^: "3×−2", "2^−1".
        if (op == MINUS && (run == "$TIMES" || run == "$DIVIDE" || run == "${Symbols.POWER}") && end == state.cursor) {
            return insert(state, "$MINUS")
        }
        return replace(state, start, end, "$op")
    }

    /** Digits/point immediately left and right of the cursor. */
    private fun numberAround(state: CalcState): Pair<String, String> {
        val expr = state.expression
        var l = state.cursor
        while (l > 0 && (expr[l - 1].isDigit() || expr[l - 1] == POINT)) l--
        var r = state.cursor
        while (r < expr.length && (expr[r].isDigit() || expr[r] == POINT)) r++
        return expr.substring(l, state.cursor) to expr.substring(state.cursor, r)
    }

    /** Moves a position that falls inside "sin(" (or another function token) to just after it. */
    private fun snapToToken(expr: String, position: Int): Int {
        var i = 0
        while (i < expr.length) {
            val name = Symbols.functions.firstOrNull { expr.startsWith("$it$OPEN", i) }
            if (name != null) {
                val end = i + name.length + 1
                if (position in (i + 1) until end) return end
                i = end
            } else {
                i++
            }
        }
        return position
    }

    private fun insert(state: CalcState, text: String) = replace(state, state.cursor, state.cursor, text)

    private fun replace(state: CalcState, start: Int, end: Int, text: String): CalcState {
        val newExpr = state.expression.substring(0, start) + text + state.expression.substring(end)
        if (newExpr.length > MAX_LENGTH) return state
        return state.copy(expression = newExpr, cursor = start + text.length)
    }

    private fun closeParentheses(expr: String): String {
        val missing = expr.count { it == OPEN } - expr.count { it == CLOSE }
        return if (missing > 0) expr + "$CLOSE".repeat(missing) else expr
    }

    private fun CalcState.withPreview(angle: AngleUnit): CalcState {
        if (mode != Mode.Editing || !hasOperation(expression)) return copy(previewRaw = null)
        val r = Evaluator.evaluate(expression, angle)
        return copy(previewRaw = (r as? EvalResult.Success)?.let { NumberFormatter.toRaw(it.value) })
    }
}

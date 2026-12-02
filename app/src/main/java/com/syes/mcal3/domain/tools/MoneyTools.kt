package com.syes.mcal3.domain.tools

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

data class TipResult(
    val tip: BigDecimal,
    val total: BigDecimal,
    val perPerson: BigDecimal,
    val tipPerPerson: BigDecimal,
)

object TipCalculator {
    private val HUNDRED = BigDecimal(100)

    /**
     * Splits a bill. Each share is rounded *up* to the cent so the group never pays less than the
     * total. With [roundUp] each share is rounded up to a whole unit and the extra goes to the tip.
     */
    fun calculate(bill: BigDecimal, tipPercent: BigDecimal, people: Int, roundUp: Boolean = false): TipResult {
        require(people >= 1) { "people must be at least 1" }
        require(bill.signum() >= 0 && tipPercent.signum() >= 0) { "bill and tip must not be negative" }
        val count = BigDecimal(people)
        val baseTip = bill.multiply(tipPercent).divide(HUNDRED, 2, RoundingMode.HALF_UP)
        val exactTotal = bill.add(baseTip)
        val share = exactTotal.divide(count, if (roundUp) 0 else 2, RoundingMode.CEILING)
        val total = if (roundUp) share.multiply(count) else exactTotal
        val tip = total.subtract(bill)
        return TipResult(
            tip = tip.setScale(2, RoundingMode.HALF_UP),
            total = total.setScale(2, RoundingMode.HALF_UP),
            perPerson = share.setScale(2, RoundingMode.HALF_UP),
            tipPerPerson = tip.divide(count, 2, RoundingMode.HALF_UP),
        )
    }
}

enum class PercentMode {
    /** X% of Y. */
    PercentOf,

    /** Y − X% (discount). */
    Discount,

    /** Y + X% (markup, tax). */
    Increase,

    /** Percent change from A to B. */
    Change,

    /** A is what percent of B. */
    WhatPercent,
}

object PercentTools {
    private val MC = MathContext(34, RoundingMode.HALF_EVEN)
    private val HUNDRED = BigDecimal(100)

    /** Returns null when the answer is undefined (division by zero). */
    fun calculate(mode: PercentMode, a: BigDecimal, b: BigDecimal): BigDecimal? = when (mode) {
        PercentMode.PercentOf -> b.multiply(a, MC).divide(HUNDRED, MC)
        PercentMode.Discount -> b.subtract(b.multiply(a, MC).divide(HUNDRED, MC), MC)
        PercentMode.Increase -> b.add(b.multiply(a, MC).divide(HUNDRED, MC), MC)
        PercentMode.Change ->
            if (a.signum() == 0) null else b.subtract(a, MC).divide(a.abs(), MC).multiply(HUNDRED, MC)
        PercentMode.WhatPercent ->
            if (b.signum() == 0) null else a.divide(b, MC).multiply(HUNDRED, MC)
    }
}

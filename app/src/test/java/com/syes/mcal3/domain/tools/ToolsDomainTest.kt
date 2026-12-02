package com.syes.mcal3.domain.tools

import com.syes.mcal3.domain.calc.NumberFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class UnitConverterTest {
    private fun convert(value: String, from: String, to: String): String =
        NumberFormatter.toRaw(UnitConverter.convert(BigDecimal(value), UnitConverter.byId(from)!!, UnitConverter.byId(to)!!))

    @Test fun kilometersToMiles() = assertEquals("62.1371192237334", convert("100", "km", "mi"))
    @Test fun inchesToCentimeters() = assertEquals("2.54", convert("1", "in", "cm"))
    @Test fun poundsToKilograms() = assertEquals("0.45359237", convert("1", "lb", "kg"))
    @Test fun boilingPointFahrenheit() = assertEquals("212", convert("100", "c", "f"))
    @Test fun freezingPointCelsius() = assertEquals("0", convert("32", "f", "c"))
    @Test fun absoluteZero() = assertEquals("-273.15", convert("0", "k", "c"))
    @Test fun minusFortyIsTheSame() = assertEquals("-40", convert("-40", "c", "f"))
    @Test fun kmhToMs() = assertEquals("10", convert("36", "kmh", "mps"))
    @Test fun gallonsToLiters() = assertEquals("3.785411784", convert("1", "gal", "l"))
    @Test fun acresToSquareMeters() = assertEquals("4046.8564224", convert("1", "ac", "m2"))
    @Test fun gibibyteToBytes() = assertEquals("1073741824", convert("1", "GiB", "B"))
    @Test fun daysToHours() = assertEquals("48", convert("2", "day", "h"))
    @Test fun sameUnitIsIdentity() = assertEquals("7", convert("7", "m", "m"))

    @Test fun roundTripIsStable() {
        UnitConverter.all.groupBy { it.category }.values.forEach { units ->
            units.forEach { a ->
                units.forEach { b ->
                    val there = UnitConverter.convert(BigDecimal("123.456"), a, b)
                    val back = UnitConverter.convert(there, b, a)
                    assertEquals("${a.id}→${b.id}→${a.id}", "123.456", NumberFormatter.toRaw(back))
                }
            }
        }
    }

    @Test fun everyCategoryHasADefaultPairInIt() {
        UnitCategory.entries.forEach { c ->
            val (from, to) = UnitConverter.defaultPair(c)
            assertEquals(c, from.category)
            assertEquals(c, to.category)
        }
    }

    @Test fun idsAreUnique() = assertEquals(UnitConverter.all.size, UnitConverter.all.map { it.id }.toSet().size)

    @Test(expected = IllegalArgumentException::class)
    fun crossCategoryIsRejected() {
        UnitConverter.convert(BigDecimal.ONE, UnitConverter.byId("m")!!, UnitConverter.byId("kg")!!)
    }
}

class TipCalculatorTest {
    private fun tip(bill: String, percent: Int, people: Int, roundUp: Boolean = false) =
        TipCalculator.calculate(BigDecimal(bill), BigDecimal(percent), people, roundUp)

    @Test fun simpleTip() {
        val r = tip("100", 15, 1)
        assertEquals(BigDecimal("15.00"), r.tip)
        assertEquals(BigDecimal("115.00"), r.total)
        assertEquals(BigDecimal("115.00"), r.perPerson)
    }

    @Test fun splitRoundsEachShareUpToTheCent() {
        val r = tip("100", 0, 3)
        assertEquals(BigDecimal("33.34"), r.perPerson)
        assertEquals(BigDecimal("100.00"), r.total)
    }

    @Test fun realisticSplit() {
        val r = tip("84.50", 18, 3)
        assertEquals(BigDecimal("15.21"), r.tip)
        assertEquals(BigDecimal("99.71"), r.total)
        assertEquals(BigDecimal("33.24"), r.perPerson)
        assertEquals(BigDecimal("5.07"), r.tipPerPerson)
    }

    @Test fun roundUpMovesTheExtraIntoTheTip() {
        val r = tip("84.50", 18, 3, roundUp = true)
        assertEquals(BigDecimal("34.00"), r.perPerson)
        assertEquals(BigDecimal("102.00"), r.total)
        assertEquals(BigDecimal("17.50"), r.tip)
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroPeopleIsRejected() {
        tip("10", 10, 0)
    }
}

class PercentToolsTest {
    private fun calc(mode: PercentMode, a: String, b: String) =
        PercentTools.calculate(mode, BigDecimal(a), BigDecimal(b))?.let(NumberFormatter::toRaw)

    @Test fun percentOf() = assertEquals("30", calc(PercentMode.PercentOf, "15", "200"))
    @Test fun discount() = assertEquals("80", calc(PercentMode.Discount, "20", "100"))
    @Test fun increase() = assertEquals("108.25", calc(PercentMode.Increase, "8.25", "100"))
    @Test fun changeUp() = assertEquals("25", calc(PercentMode.Change, "80", "100"))
    @Test fun changeDown() = assertEquals("-20", calc(PercentMode.Change, "100", "80"))
    @Test fun changeFromNegative() = assertEquals("50", calc(PercentMode.Change, "-100", "-50"))
    @Test fun changeFromZeroIsUndefined() = assertNull(calc(PercentMode.Change, "0", "5"))
    @Test fun whatPercent() = assertEquals("12.5", calc(PercentMode.WhatPercent, "25", "200"))
    @Test fun whatPercentOfZeroIsUndefined() = assertNull(calc(PercentMode.WhatPercent, "5", "0"))

    @Test fun discountThenIncreaseIsNotIdentity() {
        val down = PercentTools.calculate(PercentMode.Discount, BigDecimal(10), BigDecimal(100))!!
        val up = PercentTools.calculate(PercentMode.Increase, BigDecimal(10), down)!!
        assertTrue(up < BigDecimal(100))
    }
}

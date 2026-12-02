package com.syes.mcal3.domain.tools

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

enum class UnitCategory { Length, Mass, Temperature, Volume, Area, Speed, Time, Data }

/**
 * A unit converted linearly to its category's base unit: `base = value × factor + offset`.
 * The offset is only non-zero for temperatures.
 */
data class MeasureUnit(
    val id: String,
    val symbol: String,
    val label: String,
    val category: UnitCategory,
    val factor: BigDecimal,
    val offset: BigDecimal = BigDecimal.ZERO,
)

object UnitConverter {
    private val MC = MathContext(34, RoundingMode.HALF_EVEN)

    private fun d(value: String) = BigDecimal(value)
    private fun ratio(a: String, b: String) = BigDecimal(a).divide(BigDecimal(b), MC)

    private fun MutableList<MeasureUnit>.unit(
        category: UnitCategory, id: String, symbol: String, label: String, factor: BigDecimal,
        offset: BigDecimal = BigDecimal.ZERO,
    ) = add(MeasureUnit(id, symbol, label, category, factor, offset))

    val all: List<MeasureUnit> = buildList {
        UnitCategory.Length.let {
            unit(it, "mm", "mm", "Millimeter", d("0.001"))
            unit(it, "cm", "cm", "Centimeter", d("0.01"))
            unit(it, "m", "m", "Meter", d("1"))
            unit(it, "km", "km", "Kilometer", d("1000"))
            unit(it, "in", "in", "Inch", d("0.0254"))
            unit(it, "ft", "ft", "Foot", d("0.3048"))
            unit(it, "yd", "yd", "Yard", d("0.9144"))
            unit(it, "mi", "mi", "Mile", d("1609.344"))
            unit(it, "nmi", "nmi", "Nautical mile", d("1852"))
        }
        UnitCategory.Mass.let {
            unit(it, "mg", "mg", "Milligram", d("0.000001"))
            unit(it, "g", "g", "Gram", d("0.001"))
            unit(it, "kg", "kg", "Kilogram", d("1"))
            unit(it, "t", "t", "Metric ton", d("1000"))
            unit(it, "oz", "oz", "Ounce", d("0.028349523125"))
            unit(it, "lb", "lb", "Pound", d("0.45359237"))
            unit(it, "st", "st", "Stone", d("6.35029318"))
        }
        UnitCategory.Temperature.let {
            unit(it, "c", "°C", "Celsius", d("1"))
            unit(it, "f", "°F", "Fahrenheit", ratio("5", "9"), ratio("-160", "9"))
            unit(it, "k", "K", "Kelvin", d("1"), d("-273.15"))
        }
        UnitCategory.Volume.let {
            unit(it, "ml", "mL", "Milliliter", d("0.001"))
            unit(it, "l", "L", "Liter", d("1"))
            unit(it, "m3", "m³", "Cubic meter", d("1000"))
            unit(it, "tsp", "tsp", "Teaspoon (US)", d("0.00492892159375"))
            unit(it, "tbsp", "tbsp", "Tablespoon (US)", d("0.01478676478125"))
            unit(it, "floz", "fl oz", "Fluid ounce (US)", d("0.0295735295625"))
            unit(it, "cup", "cup", "Cup (US)", d("0.2365882365"))
            unit(it, "pt", "pt", "Pint (US)", d("0.473176473"))
            unit(it, "qt", "qt", "Quart (US)", d("0.946352946"))
            unit(it, "gal", "gal", "Gallon (US)", d("3.785411784"))
            unit(it, "galuk", "gal (UK)", "Gallon (UK)", d("4.54609"))
        }
        UnitCategory.Area.let {
            unit(it, "cm2", "cm²", "Square centimeter", d("0.0001"))
            unit(it, "m2", "m²", "Square meter", d("1"))
            unit(it, "km2", "km²", "Square kilometer", d("1000000"))
            unit(it, "ha", "ha", "Hectare", d("10000"))
            unit(it, "in2", "in²", "Square inch", d("0.00064516"))
            unit(it, "ft2", "ft²", "Square foot", d("0.09290304"))
            unit(it, "yd2", "yd²", "Square yard", d("0.83612736"))
            unit(it, "ac", "ac", "Acre", d("4046.8564224"))
            unit(it, "mi2", "mi²", "Square mile", d("2589988.110336"))
        }
        UnitCategory.Speed.let {
            unit(it, "mps", "m/s", "Meters per second", d("1"))
            unit(it, "kmh", "km/h", "Kilometers per hour", ratio("1000", "3600"))
            unit(it, "mph", "mph", "Miles per hour", d("0.44704"))
            unit(it, "kn", "kn", "Knot", ratio("1852", "3600"))
            unit(it, "fps", "ft/s", "Feet per second", d("0.3048"))
        }
        UnitCategory.Time.let {
            unit(it, "ms", "ms", "Millisecond", d("0.001"))
            unit(it, "s", "s", "Second", d("1"))
            unit(it, "min", "min", "Minute", d("60"))
            unit(it, "h", "h", "Hour", d("3600"))
            unit(it, "day", "d", "Day", d("86400"))
            unit(it, "week", "wk", "Week", d("604800"))
            unit(it, "year", "yr", "Year (365.25 d)", d("31557600"))
        }
        UnitCategory.Data.let {
            unit(it, "bit", "bit", "Bit", d("0.125"))
            unit(it, "B", "B", "Byte", d("1"))
            unit(it, "KB", "KB", "Kilobyte", d("1000"))
            unit(it, "MB", "MB", "Megabyte", d("1000000"))
            unit(it, "GB", "GB", "Gigabyte", d("1000000000"))
            unit(it, "TB", "TB", "Terabyte", d("1000000000000"))
            unit(it, "KiB", "KiB", "Kibibyte", d("1024"))
            unit(it, "MiB", "MiB", "Mebibyte", d("1048576"))
            unit(it, "GiB", "GiB", "Gibibyte", d("1073741824"))
        }
    }

    fun unitsOf(category: UnitCategory): List<MeasureUnit> = all.filter { it.category == category }

    fun byId(id: String): MeasureUnit? = all.firstOrNull { it.id == id }

    /** Sensible starting pair for each category, e.g. km → mi. */
    fun defaultPair(category: UnitCategory): Pair<MeasureUnit, MeasureUnit> {
        val (from, to) = when (category) {
            UnitCategory.Length -> "km" to "mi"
            UnitCategory.Mass -> "kg" to "lb"
            UnitCategory.Temperature -> "c" to "f"
            UnitCategory.Volume -> "l" to "gal"
            UnitCategory.Area -> "m2" to "ft2"
            UnitCategory.Speed -> "kmh" to "mph"
            UnitCategory.Time -> "h" to "min"
            UnitCategory.Data -> "GB" to "MB"
        }
        return byId(from)!! to byId(to)!!
    }

    fun convert(value: BigDecimal, from: MeasureUnit, to: MeasureUnit): BigDecimal {
        require(from.category == to.category) { "Cannot convert ${from.id} to ${to.id}" }
        if (from == to) return value
        val base = value.multiply(from.factor, MC).add(from.offset, MC)
        return base.subtract(to.offset, MC).divide(to.factor, MC)
    }
}

package com.mirabelle.server.video

import java.text.Normalizer
import java.util.BitSet
import kotlin.math.abs

internal object VideoMeasurementEvidence {
    private const val vulgarFractions = "¼½¾⅐⅑⅒⅓⅔⅕⅖⅗⅘⅙⅚⅛⅜⅝⅞"
    private val spaces = Regex("""[\p{Zs}\t]+""")
    private val numberPattern =
        Regex(
            """(?:\d+[\p{Zs}\t]+)?\d+[/⁄]\d+|(?:\d+[\p{Zs}\t]*)?[$vulgarFractions]|\d*[.,]\d+|\d+"""
        )

    class Passage(private val text: String, val offsetMs: Long? = null) {
        private val numericInterior =
            BitSet(text.length).apply {
                for (match in numberPattern.findAll(text)) set(
                    match.range.first + 1,
                    match.range.last + 1,
                )
            }

        fun containsQuote(quote: String): Boolean {
            var start = text.indexOf(quote)
            while (start >= 0) {
                if (isBoundary(start) && isBoundary(start + quote.length)) return true
                start = text.indexOf(quote, start + 1)
            }
            return false
        }

        private fun isBoundary(index: Int): Boolean =
            !numericInterior[index] &&
                !(index in 1 until text.length &&
                    text[index - 1].isLetter() &&
                    text[index].isLetter())
    }

    private val unitGroups =
        listOf(
            listOf("g", "gr", "gram", "grams", "gramme", "grammes"),
            listOf("kg", "kilogram", "kilograms", "kilogramme", "kilogrammes"),
            listOf("mg", "milligram", "milligrams", "milligramme", "milligrammes"),
            listOf("ml", "milliliter", "milliliters", "millilitre", "millilitres"),
            listOf("cl", "centiliter", "centiliters", "centilitre", "centilitres"),
            listOf("dl", "deciliter", "deciliters", "decilitre", "decilitres"),
            listOf("l", "liter", "liters", "litre", "litres"),
            listOf("oz", "ounce", "ounces"),
            listOf("lb", "lbs", "pound", "pounds"),
            listOf("livre", "livres"),
            listOf(
                "tsp",
                "teaspoon",
                "teaspoons",
                "cac",
                "càc",
                "c. à c.",
                "cuillère à café",
                "cuillères à café",
            ),
            listOf(
                "tbsp",
                "tablespoon",
                "tablespoons",
                "cas",
                "càs",
                "c. à s.",
                "cuillère à soupe",
                "cuillères à soupe",
            ),
            listOf("cup", "cups", "tasse", "tasses"),
            listOf("pt", "pint", "pints"),
            listOf("qt", "quart", "quarts"),
            listOf("gal", "gallon", "gallons"),
        )
    private val unitPatterns =
        unitGroups
            .flatMap { aliases ->
                val pattern = unitPattern(aliases)
                aliases.map { unitKey(it) to pattern }
            }
            .toMap()
    private val knownUnitPattern = unitPattern(unitGroups.flatten())
    private val countNounPattern = Regex("^\\s*\\p{L}")
    private val minutesPattern = unitPattern(listOf("min", "mins", "minute", "minutes"))

    fun numbers(text: String): List<Double> =
        numberPattern.findAll(text).mapNotNull { number(it.value) }.toList()

    fun supportsQuantity(value: Double, unit: String, quotes: List<String>): Boolean {
        val pattern =
            if (unit.isBlank()) null else unitPatterns[unitKey(unit)] ?: unitPattern(listOf(unit))
        return supports(value, quotes) { suffix ->
            if (pattern == null)
                countNounPattern.containsMatchIn(suffix) &&
                    !knownUnitPattern.containsMatchIn(suffix)
            else pattern.containsMatchIn(suffix)
        }
    }

    fun supportsMinutes(value: Int, quotes: List<String>): Boolean =
        supports(value.toDouble(), quotes) { minutesPattern.containsMatchIn(it) }

    private fun supports(
        value: Double,
        quotes: List<String>,
        matchesUnit: (String) -> Boolean,
    ): Boolean =
        quotes.any { quote ->
            numberPattern.findAll(quote).any { match ->
                number(match.value)?.let { abs(it - value) < 0.000001 } == true &&
                    matchesUnit(normalize(quote.substring(match.range.last + 1)))
            }
        }

    private fun number(text: String): Double? {
        val expanded =
            if (text.last() in vulgarFractions) text.dropLast(1) + " " + normalize(text.takeLast(1))
            else text
        val parts = expanded.trim().split(spaces)
        val fraction = parts.last().replace('⁄', '/').replace(',', '.')
        if ('/' !in fraction) return fraction.toDoubleOrNull()
        val numerator = fraction.substringBefore('/').toDoubleOrNull() ?: return null
        val denominator = fraction.substringAfter('/').toDoubleOrNull() ?: return null
        if (denominator == 0.0) return null
        val whole = if (parts.size == 1) 0.0 else parts.first().toDoubleOrNull() ?: return null
        return whole + numerator / denominator
    }

    private fun unitPattern(aliases: List<String>): Regex {
        val alternatives =
            aliases
                .map { alias ->
                    normalize(alias)
                        .trim()
                        .split(Regex("[\\s.]+"))
                        .filter(String::isNotEmpty)
                        .joinToString("[.\\s]*", transform = Regex::escape)
                }
                .filter(String::isNotEmpty)
                .distinct()
                .joinToString("|")
        if (alternatives.isEmpty()) return Regex("(?!)")
        return Regex("^\\s*(?:$alternatives)(?![\\p{L}\\p{N}])")
    }

    private fun unitKey(value: String): String = normalize(value).replace(Regex("[\\s.]"), "")

    private fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKD).replace(Regex("\\p{M}+"), "").lowercase()
}

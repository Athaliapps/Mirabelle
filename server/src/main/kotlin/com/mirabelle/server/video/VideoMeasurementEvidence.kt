package com.mirabelle.server.video

import java.text.Normalizer
import kotlin.math.abs

internal object VideoMeasurementEvidence {
    private val numberPattern = Regex("\\d+(?:[.,]\\d+)?(?:/\\d+)?")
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
            val text = normalize(quote)
            numberPattern.findAll(text).any { match ->
                number(match.value)?.let { abs(it - value) < 0.000001 } == true &&
                    matchesUnit(text.substring(match.range.last + 1))
            }
        }

    private fun number(text: String): Double? {
        val parts = text.replace(',', '.').split('/')
        val value = parts[0].toDoubleOrNull() ?: return null
        return if (parts.size == 1) value
        else parts[1].toDoubleOrNull()?.takeIf { it != 0.0 }?.let { value / it }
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

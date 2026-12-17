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
            listOf("kg", "kgs", "kilogram", "kilograms", "kilogramme", "kilogrammes"),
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
                "cc",
                "c. à thé",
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
                "cs",
                "cuillère à soupe",
                "cuillères à soupe",
            ),
            listOf("cup", "cups", "tasse", "tasses"),
            listOf("clove", "cloves", "gousse", "gousses"),
            listOf("packet", "packets", "sachet", "sachets"),
            listOf("pinch", "pinches", "pincée", "pincées"),
            listOf("pot", "pots", "jar", "jars"),
            listOf("glass", "glasses", "verre", "verres"),
            listOf("sprig", "sprigs", "brin", "brins"),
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
    private val words =
        mapOf(
            "one" to "1",
            "two" to "2",
            "three" to "3",
            "four" to "4",
            "five" to "5",
            "six" to "6",
            "seven" to "7",
            "eight" to "8",
            "nine" to "9",
            "ten" to "10",
            "eleven" to "11",
            "twelve" to "12",
            "deux" to "2",
            "trois" to "3",
            "quatre" to "4",
            "cinq" to "5",
            "sept" to "7",
            "huit" to "8",
            "neuf" to "9",
            "dix" to "10",
            "onze" to "11",
            "douze" to "12",
            "half" to "½",
            "demi" to "½",
            "demie" to "½",
            "quarter" to "¼",
            "fifteen" to "15",
            "twenty" to "20",
            "thirty" to "30",
            "forty" to "40",
            "fifty" to "50",
            "quinze" to "15",
            "vingt" to "20",
            "trente" to "30",
            "quarante" to "40",
            "cinquante" to "50",
        )
    private val wordPattern =
        Regex(
            """\b(?:${words.keys.joinToString("|")})(?![- ](?:hundred|thousand|cent|mille))\b""",
            RegexOption.IGNORE_CASE,
        )
    private val article = Regex("""\b(?:a|an|un|une)\s+""", RegexOption.IGNORE_CASE)
    private val halfArticle =
        Regex("""\b(?:half\s+a|(?:one|a)\s+half|un[e]?[- ]demi[e]?)\s+""", RegexOption.IGNORE_CASE)
    private val quarterArticle =
        Regex("""\b(?:(?:one|a)\s+quarter|un\s+quart)\s+""", RegexOption.IGNORE_CASE)
    private val countFoods =
        Regex(
            """^(?:(?:large|small|medium|whole|fresh|gros|petits?|grosses?)\s+)?(?:eggs?|(?:œ|oe)ufs?|apples?|pommes?|onions?|oignons?|lemons?|citrons?|carrots?|carottes?|tomato(?:es)?|tomates?|bananas?|bananes?|potatoes|figs?|figues?|shallots?|échalotes?)\b""",
            RegexOption.IGNORE_CASE,
        )
    private val filler = Regex("""^(?:of |de |d['’])""", RegexOption.IGNORE_CASE)

    private fun spokenNumbers(text: String): String {
        val fractions = quarterArticle.replace(halfArticle.replace(text, "½ "), "¼ ")
        val measures =
            article.replace(fractions) { m ->
                val next =
                    fractions.substring(
                        m.range.last + 1,
                        minOf(fractions.length, m.range.last + 49),
                    )
                if (
                    knownUnitPattern.containsMatchIn(normalize(next)) ||
                        countFoods.containsMatchIn(next)
                )
                    "1 "
                else m.value
            }
        return wordPattern.replace(measures) { words.getValue(it.value.lowercase()) }
    }

    fun hasIngredient(quote: String, unit: String): Boolean {
        val words = numberPattern.replace(spokenNumbers(quote), " ").trim()
        val food = knownUnitPattern.replaceFirst(normalize(words), "").trim()
        return food.any { it.isLetter() } && unitKey(food) != unitKey(unit)
    }

    fun explicitMeasure(name: String, quotes: List<String>): Pair<Double, String>? {
        val raw = quotes.distinct().singleOrNull() ?: return null
        val line = spokenNumbers(raw.trimStart(' ', '-', '•', '\t'))
        val match = numberPattern.matchAt(line, 0) ?: return null
        val amount = number(match.value)?.takeIf { it > 0 && it.isFinite() } ?: return null
        val rest = line.substring(match.range.last + 1).trimStart()
        val unit = knownUnitPattern.find(normalize(rest))?.value.orEmpty()
        if (unit.isEmpty() && !countFoods.containsMatchIn(rest)) return null
        val food = filler.replaceFirst(rest.drop(unit.length).trimStart(), "").trimEnd('.')
        if (!food.equals(name, ignoreCase = true) || numberPattern.findAll(line).count() != 1)
            return null
        return amount to rest.take(unit.length)
    }

    private val stepUnits =
        listOf(
            minutesPattern,
            unitPattern(listOf("s", "sec", "secs", "second", "seconds", "seconde", "secondes")),
            unitPattern(listOf("h", "hr", "hrs", "hour", "hours", "heure", "heures")),
            Regex("""^\s*(?:°|degrees?|degres?)\s*(?:c|celsius)\b"""),
            Regex("""^\s*(?:°|degrees?|degres?)\s*(?:f|fahrenheit)\b"""),
            Regex("""^\s*(?:°|degrees?\b|degres?\b)"""),
        )
    private val rangeEnd = Regex("""^\s*(?:[-–—]|to|a)\s*\d+(?:[.,]\d+)?""")
    private val rangeStart = Regex("""\d\s*(?:[-–—]|to|à|or|ou)\s*$""", RegexOption.IGNORE_CASE)
    private val ambiguousCount =
        Regex("""^\s*(?:or|to|ou|a|and|et|hundred|cent|thousand|mille)\b""")
    private val measurementUnits = unitPatterns.values.distinct()

    private fun stepUnit(suffix: String): Regex? {
        val after = rangeEnd.replaceFirst(normalize(suffix), "")
        return stepUnits.firstOrNull { it.containsMatchIn(after) }
            ?: measurementUnits.firstOrNull { it.containsMatchIn(after) }
    }

    fun supportsStep(step: String, quotes: List<String>): Boolean {
        if (quotes.isEmpty()) return false
        val line = spokenNumbers(step)
        val facts =
            quotes.flatMap { raw ->
                val citation = spokenNumbers(raw)
                numberPattern.findAll(citation).map { m ->
                    number(m.value) to stepUnit(citation.substring(m.range.last + 1))
                }
            }
        return numberPattern.findAll(line).all { m ->
            val value = number(m.value) ?: return@all false
            val unit = stepUnit(line.substring(m.range.last + 1))
            facts.any { (n, u) -> n == value && (unit == null || u == unit) }
        }
    }

    fun numbers(text: String): List<Double> =
        numberPattern.findAll(spokenNumbers(text)).mapNotNull { number(it.value) }.toList()

    fun supportsQuantity(value: Double, unit: String, quotes: List<String>): Boolean {
        val pattern =
            if (unit.isBlank()) null else unitPatterns[unitKey(unit)] ?: unitPattern(listOf(unit))
        return supports(value, quotes) { suffix ->
            if (pattern == null)
                countNounPattern.containsMatchIn(suffix) &&
                    !ambiguousCount.containsMatchIn(suffix) &&
                    stepUnits.none { it.containsMatchIn(suffix) } &&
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
        quotes.any { raw ->
            val quote = spokenNumbers(raw)
            numberPattern.findAll(quote).any { match ->
                number(match.value)?.let { abs(it - value) < 0.000001 } == true &&
                    !rangeStart.containsMatchIn(quote.take(match.range.first)) &&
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

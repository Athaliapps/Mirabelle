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

    class Passage(
        private val text: String,
        val offsetMs: Long? = null,
        val speech: Boolean = false,
    ) {
        private val numericInterior =
            BitSet(text.length).apply {
                for (match in numberPattern.findAll(text)) set(
                    match.range.first + 1,
                    match.range.last + 1,
                )
            }

        fun containsQuote(quote: String, measurement: Boolean = false): Boolean {
            var start = text.indexOf(quote)
            while (start >= 0) {
                if (
                    isBoundary(start) &&
                        isBoundary(start + quote.length) &&
                        (!measurement || !croppedMeasure(start, quote))
                )
                    return true
                start = text.indexOf(quote, start + 1)
            }
            return false
        }

        private fun croppedMeasure(start: Int, quote: String): Boolean {
            val prefix = text.substring(maxOf(start - 64, 0), start)
            if (
                speech &&
                    fusedOvenTime.containsMatchIn(
                        prefix.takeLastWhile { it !in ".!?\n" } + quote
                    ) &&
                    minutesInHundreds.containsMatchIn(quote)
            )
                return true
            val end = start + quote.length
            val suffix = text.substring(end, minOf(text.length, end + 64))
            val value = spokenNumbers(quote.trim())
            if (
                numberPattern.matchAt(value, 0) != null &&
                    rangeStart.containsMatchIn(spokenNumbers(prefix))
            )
                return true
            return value.lastOrNull()?.isDigit() == true &&
                rangeEnd.containsMatchIn(normalize(spokenNumbers(suffix)))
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
            listOf("piece", "pieces", "pièce", "pièces"),
            listOf("can", "cans", "boîte", "boîtes"),
            listOf("bunch", "bunches", "bouquet", "bouquets"),
            listOf("bag", "bags"),
            listOf("stick", "sticks"),
            listOf("block", "blocks"),
            listOf("slice", "slices", "tranche", "tranches"),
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
    private val filler = Regex("""^(?:of |de |d['’])""", RegexOption.IGNORE_CASE)

    private fun spokenNumbers(text: String) = spokenMeasurements(text, knownUnitPattern)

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
            Regex("""^\s*(?:°|degrees?|degres?)?\s*(?:c|celsius)\b"""),
            Regex("""^\s*(?:°|degrees?|degres?)?\s*(?:f|fahrenheit)\b"""),
            Regex("""^\s*(?:°|degrees?\b|degres?\b)"""),
        )
    private val rangeEnd = Regex("""^\s*(?:[-–—]|to|a)\s*\d+(?:[.,]\d+)?""")
    private val rangeStart =
        Regex("""\d\s*(?:[-–—]|to|à|or|ou|and|et)\s*$""", RegexOption.IGNORE_CASE)
    private val ambiguousCount =
        Regex("""^\s*(?:(?:or|to|ou|a|and|et|de|du|des|of|hundred|cent|thousand|mille)\b|d['’])""")
    private val measurementUnits = unitPatterns.values.distinct()
    // Speech can join an oven setting and a duration into one number.
    private val fusedOvenTime =
        Regex(
            """\b(?:bake|roast|enfourne\w*|cuire)\b.{0,32}\b(?:1[3-9]|[2-9]\d)\d\s*min(?:utes?|s)?\b""",
            RegexOption.IGNORE_CASE,
        )

    private val minutesInHundreds = Regex("""\b\d{3}\s*min""", RegexOption.IGNORE_CASE)

    private fun stepUnit(suffix: String): Regex? {
        val after = rangeEnd.replaceFirst(normalize(suffix), "")
        return stepUnits.firstOrNull { it.containsMatchIn(after) }
            ?: measurementUnits.firstOrNull { it.containsMatchIn(after) }
    }

    private val pieceAction =
        Regex("""\b(cut|tear|break|slice)\s+a\s+piece\s+of\b""", RegexOption.IGNORE_CASE)

    fun supportsStep(step: String, quotes: List<String>): Boolean {
        if (quotes.isEmpty()) return false
        val line = spokenNumbers(pieceAction.replace(step, "$1 piece of"))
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

    private val ingredientSeparator =
        Regex("""(?:[;\n•]|,(?!\d)|\s+(?:and|et)\s+)""", RegexOption.IGNORE_CASE)
    private val foodWord = Regex("""\p{L}{3,}""")
    private val sharedMeasure = Regex("""\b(?:each|chacun|chacune)\b""", RegexOption.IGNORE_CASE)
    private val combination = Regex("""\b(?:and|et)\b""", RegexOption.IGNORE_CASE)
    private val packageUnit =
        Regex(
            """^(?:x\s*)?\d+(?:[.,]\d+)?\s*(?:oz|g|ml)\s*(?:cans?|bags?|packets?)$""",
            RegexOption.IGNORE_CASE,
        )
    private val alternative =
        Regex("""\p{L}\s*(?:/|=|\bor\b|\bou\b|\()\s*\d""", RegexOption.IGNORE_CASE)
    private val partOfOne = Regex("""^\s*of\s+an?\s+\p{L}""")
    private val commentStart =
        Regex(
            """^\s*(?:\(|alors\b|soit\b|optionally\b|optional\b|you can\b|vous pouvez\b)""",
            RegexOption.IGNORE_CASE,
        )

    fun equivalentMeasure(quotes: List<String>) =
        quotes.firstOrNull { alternative.containsMatchIn(it) }

    private fun ingredientClauses(name: String, quote: String): List<String> {
        val clauses = ingredientSeparator.split(spokenNumbers(quote)).filter { it.isNotBlank() }
        if (
            clauses.size <= 1 ||
                sharedMeasure.containsMatchIn(quote) ||
                (combination.containsMatchIn(name) &&
                    combination.containsMatchIn(quote) &&
                    numbers(quote).size == 1) ||
                clauses.drop(1).all { commentStart.containsMatchIn(it) }
        )
            return listOf(quote)
        val tokens = foodWord.findAll(normalize(name)).map { it.value }.toSet()
        return clauses.filter { phrase ->
            foodWord.findAll(normalize(phrase)).any { it.value in tokens }
        }
    }

    private val sizeQualifier =
        Regex(
            """(?:whole|small|medium|large)(?:\s*\(\d+(?:[.,]\d+)?\s*(?:g|oz)\))?""",
            RegexOption.IGNORE_CASE,
        )

    fun recognizedUnit(unit: String) =
        unit.isBlank() ||
            unitPatterns.containsKey(unitKey(unit)) ||
            packageUnit.matches(unit) ||
            sizeQualifier.matches(unit)

    fun supportsQuantity(value: Double, unit: String, quotes: List<String>, name: String): Boolean {
        if (unit.isBlank() && value in numbers(name)) return false
        val pattern =
            if (unit.isBlank()) null else unitPatterns[unitKey(unit)] ?: unitPattern(listOf(unit))
        return supports(value, quotes.flatMap { ingredientClauses(name, it) }) { suffix ->
            if (pattern == null)
                countNounPattern.containsMatchIn(suffix) &&
                    (!ambiguousCount.containsMatchIn(suffix) ||
                        (value < 1 && partOfOne.containsMatchIn(suffix))) &&
                    stepUnits.none { it.containsMatchIn(suffix) } &&
                    !knownUnitPattern.containsMatchIn(suffix)
            else pattern.containsMatchIn(suffix)
        }
    }

    private val stageTime = Regex("""\b(?:cuisson|preparation|prep|cook(?:ing)? time)\b""")

    fun supportsMinutes(value: Int, quotes: List<String>): Boolean =
        supports(
            value.toDouble(),
            quotes.filterNot {
                stageTime.containsMatchIn(normalize(it)) && !it.contains("total", ignoreCase = true)
            },
        ) {
            minutesPattern.containsMatchIn(it)
        }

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

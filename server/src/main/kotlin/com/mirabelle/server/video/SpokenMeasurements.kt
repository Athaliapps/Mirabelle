package com.mirabelle.server.video

import java.text.Normalizer

internal val countFoods =
    Regex(
        """^(?:(?:large|small|medium|whole|fresh|gros|petits?|grosses?)\s+)?(?:eggs?|(?:œ|oe)ufs?|apples?|pommes?|onions?|oignons?|lemons?|citrons?|carrots?|carottes?|tomato(?:es)?|tomates?|bananas?|bananes?|potatoes|figs?|figues?|shallots?|échalotes?)\b""",
        RegexOption.IGNORE_CASE,
    )

private val numbers =
    mapOf(
        "one" to 1,
        "two" to 2,
        "three" to 3,
        "four" to 4,
        "five" to 5,
        "six" to 6,
        "seven" to 7,
        "eight" to 8,
        "nine" to 9,
        "ten" to 10,
        "eleven" to 11,
        "twelve" to 12,
        "fifteen" to 15,
        "twenty" to 20,
        "thirty" to 30,
        "forty" to 40,
        "fifty" to 50,
        "sixty" to 60,
        "seventy" to 70,
        "eighty" to 80,
        "ninety" to 90,
        "deux" to 2,
        "trois" to 3,
        "quatre" to 4,
        "cinq" to 5,
        "sept" to 7,
        "huit" to 8,
        "neuf" to 9,
        "dix" to 10,
        "onze" to 11,
        "douze" to 12,
        "quinze" to 15,
        "vingt" to 20,
        "trente" to 30,
        "quarante" to 40,
        "cinquante" to 50,
        "soixante" to 60,
    )
private val numberWord = "(?:${numbers.keys.joinToString("|")}|hundred|thousand|cents?|mille)"
private val numberPhrase =
    Regex(
        """\b$numberWord(?:[\h-]+(?:(?:and|et)[\h-]+)?$numberWord){0,4}\b""",
        RegexOption.IGNORE_CASE,
    )
private val separator = Regex("""[\h-]+(?:(?:and|et)[\h-]+)?""")
private val article = Regex("""\b(?:a|an|un|une)\h+""", RegexOption.IGNORE_CASE)
private val englishAmount =
    Regex(
        """^(?:(?:hours?|minutes?|mins?|seconds?|secs?)\b|(?:and\h+)?(?:[¼½¾]|\d+[/⁄]\d+))""",
        RegexOption.IGNORE_CASE,
    )
private val accents = Regex("""\p{M}+""")

private val half =
    Regex(
        """\b(?:(?:(?:one|a|1)[\h-]+)?half|(?:(?:une?|1)[\h-]+)?demie?)\b""",
        RegexOption.IGNORE_CASE,
    )
private val quarter =
    Regex("""\b(?:(?:(?:one|a|1)[\h-]+)?quarter|un\h+quart)\b""", RegexOption.IGNORE_CASE)
private val threeQuarters =
    Regex("""\b(?:three[\h-]+quarters|trois\h+quarts(?=\h+de\b))\b""", RegexOption.IGNORE_CASE)
private val fractionUnit =
    Regex(
        """([¼½¾⅓⅔⅛⅜⅝⅞]|\d+[/⁄]\d+)(?:\h+(?:(?:of\h+)?an?|de))?[\h-]+(?=\p{L})""",
        RegexOption.IGNORE_CASE,
    )
private val mixedFraction =
    Regex("""\b(\d+|une?)[\h-]+(?:and|et)[\h-]+(?=[¼½¾]|\d+[/⁄]\d+)""", RegexOption.IGNORE_CASE)

internal fun spokenMeasurements(
    text: String,
    knownUnitPattern: Regex,
    convertArticles: Boolean = true,
): String {
    val fractions = threeQuarters.replace(quarter.replace(half.replace(text, "½"), "¼"), "¾")
    val line = fractionUnit.replace(fractions, "$1 ")
    val amounts =
        numberPhrase.replace(line) { m ->
            val words = m.value.lowercase().split(separator)
            if (words.size == 1 && words.first() == "four") {
                val next = following(line, m).trimStart()
                if (!englishAmount.containsMatchIn(next) && !isMeasure(next, knownUnitPattern))
                    return@replace m.value
            }
            wholeNumber(words)?.toString() ?: m.value
        }
    val mixed =
        mixedFraction.replace(amounts) { m ->
            val whole = m.groupValues[1]
            if (whole.first().isDigit()) "$whole " else "1 "
        }
    if (!convertArticles) return mixed
    return article.replace(mixed) { m ->
        if (isMeasure(following(mixed, m), knownUnitPattern)) "1 " else m.value
    }
}

private fun following(text: String, match: MatchResult): String =
    text.substring(match.range.last + 1, minOf(text.length, match.range.last + 49))

private fun isMeasure(text: String, knownUnitPattern: Regex): Boolean {
    val plain = Normalizer.normalize(text, Normalizer.Form.NFKD).replace(accents, "").lowercase()
    return knownUnitPattern.containsMatchIn(plain) || countFoods.containsMatchIn(text)
}

private fun wholeNumber(words: List<String>): Int? {
    val first = numbers[words.first()] ?: return null
    if (words.size == 1) return first
    if (first in 1..9 && words[1] == "hundred") {
        if (words.size == 2) return first * 100
        val remainder = wholeNumber(words.drop(2))?.takeIf { it < 100 } ?: return null
        return first * 100 + remainder
    }
    if (words.size != 2 || first < 20) return null
    val last = numbers[words[1]]?.takeIf { it in 1..9 } ?: return null
    return first + last
}

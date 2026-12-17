package com.mirabelle.server.video

import kotlin.test.Test
import kotlin.test.assertEquals

class SpokenMeasurementsTest {
    @Test
    fun keepsMixedAmountsTogether() {
        for (text in listOf("one and a half cups", "1 and 1/2 cups", "un et demi")) {
            assertNumbers(text, 1.5)
        }
        assertNumbers("two and three quarters", 2.75)
        assertNumbers("four and a half cups", 4.5)
    }

    @Test
    fun keepsArticlesInsideFractions() {
        for (text in listOf("half a cup", "one half", "1 demi càc", "une demi-cuillère à café")) {
            assertNumbers(text, 0.5)
        }
        assertNumbers("a quarter of a cup", 0.25)
        assertNumbers("3/4 of a cup of cream", 0.75)
        assertNumbers("⅓ of a cup", 1.0 / 3)
        assertNumbers("un quart de tasse", 0.25)
        assertNumbers("1 quart of stock", 1.0)
        assertNumbers("an egg and une cuillère à soupe", 1.0, 1.0)
        assertNumbers("a bowl with a name")
    }

    @Test
    fun keepsBakingTemperaturesSeparateFromDurations() {
        assertNumbers("Bake at four hundred for thirty minutes", 400.0, 30.0)
        assertNumbers("four hundred and fifty degrees", 450.0)
        assertNumbers("four fifty for ten minutes", 10.0)
        assertNumbers("Cuire au four pendant trente minutes", 30.0)
        assertNumbers("four eggs and four tablespoons of milk", 4.0, 4.0)
    }

    private fun assertNumbers(text: String, vararg expected: Double) {
        assertEquals(expected.toList(), VideoMeasurementEvidence.numbers(text), text)
    }
}

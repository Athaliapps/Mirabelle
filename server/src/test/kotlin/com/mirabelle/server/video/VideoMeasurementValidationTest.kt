package com.mirabelle.server.video

import com.mirabelle.shared.dto.*
import kotlin.test.*

class VideoMeasurementValidationTest {
    @Test
    fun usesTheCompleteIngredientCitationOnce() {
        val quote = "half a cup of flour"
        val recipe = validateIngredient(quote, 0.5, "cup", quantityQuote = "")
        assertEquals(0.5, recipe.ingredients.single().qty)
        assertEquals("cup", recipe.ingredients.single().unit)
        assertEquals(
            2.0,
            validateIngredient("deux cuillères à soupe de farine", 2.0, "tbsp")
                .ingredients
                .single()
                .qty,
        )
        assertEquals(
            1.0,
            validateIngredient("1 quart of flour", 1.0, "qt").ingredients.single().qty,
        )
    }

    @Test
    fun recoversOnlyAnExplicitAmountForTheCitedFood() {
        val ingredient = validateIngredient("250 g flour", null, "").ingredients.single()
        assertEquals(250.0, ingredient.qty)
        assertEquals("g", ingredient.unit)
        for (quote in listOf("250 g sugar", "250–300 g flour", "1.5kgs, flour", "flour")) {
            assertNull(validateIngredient(quote, null, "").ingredients.single().qty, quote)
        }
        val sound = validateIngredient("1.5kgs. flour", 1.5, "kg", "1.5kgs", "flour")
        assertNull(sound.ingredients.single().qty)
        assertTrue(sound.warnings.any { it.startsWith("missing_quantity") })
    }

    @Test
    fun rejectsRangeEndpointsAndDurationsAsCounts() {
        for (quote in listOf("2 to 3 eggs", "2–3 eggs", "3 minutes")) {
            assertNull(validateIngredient(quote, 3.0, "").ingredients.single().qty)
        }
    }

    @Test
    fun checksStepNumbersWithTheirUnits() {
        fun supported(step: String, vararg quotes: String) =
            VideoMeasurementEvidence.supportsStep(step, quotes.toList())
        assertFalse(supported("Cook for 5 to 7 minutes.", "puissance 5 à 7"))
        assertFalse(supported("Bake for 400 minutes.", "Bake at 400 for 35 minutes."))
        assertFalse(supported("Heat to 180°F.", "Chauffer à 180°C."))
        assertFalse(supported("Wait 5 minutes.", "Level 5", "minutes later"))
        assertTrue(supported("Cook for 5 to 7 minutes.", "Cuire 5 à 7 min."))
        assertTrue(supported("Bake for 30 minutes.", "Bake for thirty minutes."))
    }

    @Test
    fun removesAmountsWithUnsupportedUnits() {
        for ((source, quantity, unit) in
            listOf(
                Triple("200 g flour", 200.0, "kg"),
                Triple("1 tsp flour", 1.0, "tbsp"),
                Triple("200 grammes de farine", 200.0, "mg"),
                Triple("200g flour", 200.0, "kg"),
                Triple("200 g flour and 5 kg sugar", 200.0, "kg"),
                Triple("200 flour", 200.0, "."),
                Triple("2 livres de farine", 2.0, "lb"),
            )) {
            val recipe = validateIngredient(source, quantity, unit)
            assertNull(recipe.ingredients.single().qty, source)
            assertEquals("", recipe.ingredients.single().unit, source)
            assertTrue(recipe.warnings.any { it.startsWith("unsupported_measurement:") }, source)
        }
    }

    @Test
    fun preservesEquivalentUnitSpellingsWithoutConvertingAmounts() {
        for ((source, quantity, unit) in
            listOf(
                Triple("200 grammes de farine", 200.0, "g"),
                Triple("200 grams flour", 200.0, "g"),
                Triple("2 kilograms flour", 2.0, "kg"),
                Triple("20 millilitres water", 20.0, "ml"),
                Triple("1 cuillère à soupe de farine", 1.0, "tbsp"),
                Triple("1 c. à s. de farine", 1.0, "tbsp"),
                Triple("1/2 cup flour", 0.5, "cups"),
                Triple("2 SCOOPS flour", 2.0, "scoops"),
                Triple("200\u00a0g de farine", 200.0, "g"),
                Triple("1,5 litres water", 1.5, "l"),
            )) {
            val ingredient = validateIngredient(source, quantity, unit).ingredients.single()
            assertEquals(quantity, ingredient.qty, source)
            assertEquals(unit, ingredient.unit, source)
        }
    }

    @Test
    fun matchesMixedNumbersAsOneMeasurement() {
        for (source in listOf("1 1/2 cups flour", "1½ cups flour", "1 ½ cups flour")) {
            assertNull(validateIngredient(source, 0.5, "cups").ingredients.single().qty, source)
            assertEquals(
                1.5,
                validateIngredient(source, 1.5, "cups").ingredients.single().qty,
                source,
            )
        }
    }

    @Test
    fun rejectsCitationsCutInsideANumberOrUnit() {
        for ((source, quote, value) in
            listOf(
                Triple("12 g flour", "2 g flour", 2.0),
                Triple("1.2 g flour", "2 g flour", 2.0),
                Triple("1 1/2 g flour", "1/2 g flour", 0.5),
                Triple("1½ g flour", "½ g flour", 0.5),
                Triple("12 gallons flour", "12 g", 12.0),
            )) {
            val recipe = validateIngredient(source, value, "g", quote, "flour")
            assertNull(recipe.ingredients.single().qty, source)
        }
        val valid = validateIngredient("12 g flour; then 2 g flour", 2.0, "g", "2 g flour", "flour")
        assertEquals(2.0, valid.ingredients.single().qty)
    }

    @Test
    fun doesNotCombineAQuantityWithAUnitFromAnotherCitation() {
        val recipe =
            validateIngredient("200 g flour and 5 kg sugar", 200.0, "kg", "200", "5 kg sugar")
        assertNull(recipe.ingredients.single().qty)
        assertEquals("", recipe.ingredients.single().unit)
    }

    @Test
    fun doesNotDropAUnitToTurnAMeasurementIntoACount() {
        val ingredient = validateIngredient("200 g flour", 200.0, "").ingredients.single()
        assertNull(ingredient.qty)
        assertEquals("", ingredient.unit)
    }

    @Test
    fun doesNotTreatACroppedQuantityQuoteAsACount() {
        for (quote in listOf("200", "200 ")) {
            val ingredient =
                validateIngredient("200 g flour", 200.0, "", quote, "flour").ingredients.single()
            assertNull(ingredient.qty, quote)
            assertEquals("", ingredient.unit, quote)
        }
    }

    @Test
    fun preservesUnitlessIngredientCounts() {
        val ingredient = validateIngredient("2 eggs", 2.0, "").ingredients.single()
        assertEquals(2.0, ingredient.qty)
        assertEquals("", ingredient.unit)
    }

    @Test
    fun clearsTheUnitWhenTheQuantityIsUnknown() {
        val ingredient = validateIngredient("flour", null, "kg").ingredients.single()
        assertNull(ingredient.qty)
        assertEquals("", ingredient.unit)
    }

    @Test
    fun doesNotTreatHoursOrSecondsAsMinutes() {
        for (source in listOf("Bake for 2 hours.", "Mix for 2 seconds.")) {
            val recipe = validateTime(source, 2)
            assertNull(recipe.time, source)
            assertTrue("missing_time" in recipe.warnings, source)
        }
    }

    @Test
    fun preservesTimesCitedInMinutes() {
        for (source in listOf("Bake for 20 minutes.", "Cuire 20 min.")) {
            assertEquals(20, validateTime(source, 20).time, source)
        }
    }

    private fun validateIngredient(
        description: String,
        quantity: Double?,
        unit: String,
        quantityQuote: String = description,
        ingredientQuote: String = description,
    ): VideoRecipeDraftDto =
        VideoRecipeExtraction.validate(
                VideoExtractionDto(
                    listOf(
                        VideoRecipeDraftDto(
                            "Bread",
                            ingredients = listOf(VideoIngredientDto("flour", quantity, unit)),
                            evidence =
                                listOf(
                                    VideoEvidenceDto("ingredients.0", ingredientQuote),
                                    VideoEvidenceDto("ingredients.0.qty", quantityQuote),
                                ),
                        )
                    )
                ),
                VideoSourceDto("https://youtu.be/abcdefghijk", "youtube", description = description),
            )
            .recipes
            .single()

    private fun validateTime(description: String, minutes: Int): VideoRecipeDraftDto =
        VideoRecipeExtraction.validate(
                VideoExtractionDto(
                    listOf(
                        VideoRecipeDraftDto(
                            "Bread",
                            time = minutes,
                            steps = listOf(description),
                            evidence =
                                listOf(
                                    VideoEvidenceDto("time", description),
                                    VideoEvidenceDto("steps.0", description),
                                ),
                        )
                    )
                ),
                VideoSourceDto("https://youtu.be/abcdefghijk", "youtube", description = description),
            )
            .recipes
            .single()
}

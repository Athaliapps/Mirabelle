package com.mirabelle.server.video

import com.mirabelle.shared.dto.*
import kotlin.test.*

class VideoMeasurementValidationTest {
    @Test
    fun keepsSpokenSizeQualifiersAndOrdinaryArticles() {
        assertFalse(
            VideoMeasurementEvidence.supportsStep("Add a cup of sugar.", listOf("Add sugar."))
        )
        assertFalse(
            VideoMeasurementEvidence.supportsStep(
                "Add a teaspoon of salt.",
                listOf("Add a tablespoon of salt."),
            )
        )
        assertTrue(
            VideoMeasurementEvidence.supportsStep(
                "Add a cup of sugar.",
                listOf("Add 1 cup of sugar."),
            )
        )
        assertTrue(VideoMeasurementEvidence.recognizedUnit("whole"))
        assertTrue(VideoMeasurementEvidence.recognizedUnit("medium (200g)"))
        assertFalse(VideoMeasurementEvidence.recognizedUnit("hat"))
        assertTrue(
            VideoMeasurementEvidence.supportsStep(
                "Cut a piece of pastry.",
                listOf("Coupez la pâte."),
            )
        )
        assertFalse(
            VideoMeasurementEvidence.supportsStep(
                "Use 2 pieces of pastry.",
                listOf("Coupez la pâte."),
            )
        )
    }

    @Test
    fun recognizesAnEquivalentMeasureInParentheses() {
        val quote = "1 cuillère à café de levure chimique (5 g)"
        assertEquals(quote, VideoMeasurementEvidence.equivalentMeasure(listOf(quote)))
        assertNull(VideoMeasurementEvidence.equivalentMeasure(listOf("1/2 tsp salt")))
    }

    @Test
    fun aShortQuoteCannotTurnAnUnclearSpokenOvenSettingIntoMinutes() {
        val passage = VideoMeasurementEvidence.Passage("Bake it 430 minutes.", 0, true)
        assertTrue(passage.containsQuote("430 minutes"))
        assertFalse(passage.containsQuote("430 minutes", measurement = true))
        assertEquals(
            0.75,
            validateIngredient("3/4 of a cup of cream", 0.75, "cup", name = "cream")
                .ingredients
                .single()
                .qty,
        )
        assertNull(
            validateIngredient("3/4 of a cup of cream", 1.0, "cup", name = "cream")
                .ingredients
                .single()
                .qty
        )
    }

    @Test
    fun keepsOneIngredientForEquivalentMeasuresAndRemapsCitations() {
        val line = "5 tbsp / 75g unsalted butter"
        val ingredients =
            listOf(
                VideoIngredientDto("Butter", 5.0, "tbsp"),
                VideoIngredientDto("Butter", 75.0, "g"),
                VideoIngredientDto("Rice", 2.0, "cups"),
            )
        val evidence =
            listOf(line, line, "2 cups rice").mapIndexed { i, text ->
                VideoEvidenceDto("ingredients.$i", text)
            }
        val draft = VideoRecipeDraftDto("Rice", ingredients = ingredients, evidence = evidence)
        val source = VideoSourceDto("", "device", description = "$line\n2 cups rice")
        val result =
            VideoRecipeExtraction.validate(VideoExtractionDto(listOf(draft)), source)
                .recipes
                .single()
        assertEquals(listOf(ingredients.first(), ingredients.last()), result.ingredients)
        assertEquals("2 cups rice", result.evidence.single { it.field == "ingredients.1" }.quote)
    }

    @Test
    fun preservesSharedMeasuresWithExplicitScope() {
        assertEquals(
            30.0,
            validateIngredient(
                    "30 grammes de sucre, alors soit du sucre roux",
                    30.0,
                    "g",
                    name = "sugar",
                )
                .ingredients
                .single()
                .qty,
        )
        val quote = "1/4 cup each mayo and yogurt"
        assertEquals(
            0.25,
            validateIngredient(quote, 0.25, "cup", name = "yogurt").ingredients.single().qty,
        )
        assertEquals(
            0.5,
            validateIngredient("1/2 of a red onion", 0.5, "", name = "onion")
                .ingredients
                .single()
                .qty,
        )
        assertEquals(
            1.5,
            validateIngredient("one and a half cups flour", 1.5, "cups").ingredients.single().qty,
        )
        assertNull(
            validateIngredient("one and a half cups flour", 0.5, "cups").ingredients.single().qty
        )
        assertNull(
            validateIngredient("a quarter of a cup flour", 1.0, "cup").ingredients.single().qty
        )
    }

    @Test
    fun keepsTheIngredientWithoutTakingANearbyAmount() {
        for (text in listOf("200 g sugar, flour", "200 g sugar and flour", "200 g sugar\nflour")) {
            assertNull(validateIngredient(text, 200.0, "g").ingredients.single().qty, text)
        }
        assertEquals(
            200.0,
            validateIngredient("200 g flour, sugar", 200.0, "g").ingredients.single().qty,
        )
        assertEquals(1.5, validateIngredient("1,5 g de farine", 1.5, "g").ingredients.single().qty)
    }

    @Test
    fun rejectsACroppedRangeEvenIfTheModelLeavesTheQuantityBlank() {
        for (range in listOf("2–3", "2 to 3", "2 à 3")) {
            for (qty in listOf(3.0, null)) {
                val value =
                    validateIngredient("$range eggs", qty, "", "3 eggs", "3 eggs", name = "eggs")
                assertNull(value.ingredients.single().qty)
            }
        }
        assertEquals(
            3.0,
            validateIngredient("3 eggs", null, "", name = "eggs").ingredients.single().qty,
        )
    }

    @Test
    fun rejectsAMissingUnitOrANumberFromTheProductName() {
        val meat =
            validateIngredient("350 d'escalope de poulet", 350.0, "", name = "chicken breast")
        val blend = validateIngredient("mélange de 5 baie", 5.0, "", name = "five-berry mixture")
        assertNull(meat.ingredients.single().qty)
        assertNull(blend.ingredients.single().qty)
        assertEquals(
            0.5,
            validateIngredient("1 demi càc de cumin", 0.5, "tsp", name = "cumin")
                .ingredients
                .single()
                .qty,
        )
    }

    @Test
    fun checksSpokenUnitsAndCookingDurations() {
        val speech = "Add 10 centillites de crème. Bake it 430 minutes."
        val result =
            VideoRecipeExtraction.validate(
                VideoExtractionDto(
                    listOf(
                        VideoRecipeDraftDto(
                            "Cake",
                            ingredients = listOf(VideoIngredientDto("cream", 10.0, "centillites")),
                            steps = listOf("Bake for 430 minutes.", "Bake."),
                            evidence =
                                listOf(
                                    VideoEvidenceDto("ingredients.0", "10 centillites de crème", 0),
                                    VideoEvidenceDto("steps.0", "Bake it 430 minutes.", 0),
                                    VideoEvidenceDto("steps.1", "Bake it 430 minutes.", 0),
                                ),
                        )
                    )
                ),
                VideoSourceDto(
                    "",
                    "device",
                    segments = listOf(VideoTranscriptSegmentDto(speech, 0)),
                ),
            )
        val recipe = result.recipes.single()
        assertNull(recipe.ingredients.single().qty)
        assertEquals(listOf("Bake."), recipe.steps)
        assertFalse(VideoMeasurementEvidence.supportsStep("Heat to 180F.", listOf("Bake at 180C.")))
        assertTrue(VideoMeasurementEvidence.supportsStep("Heat to 180°F.", listOf("Bake at 180F.")))
        assertNull(validateTime("Cuisson 35min à 180", 35).time)
    }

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
        name: String = "flour",
    ): VideoRecipeDraftDto =
        VideoRecipeExtraction.validate(
                VideoExtractionDto(
                    listOf(
                        VideoRecipeDraftDto(
                            "Bread",
                            ingredients = listOf(VideoIngredientDto(name, quantity, unit)),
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

package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.*
import kotlin.test.*

class DrinkPhotoRecognitionDecisionTest {
    private fun candidate(confidence: Double = 0.95, abv: Double? = 40.0) =
        DrinkPhotoRecognitionCandidateDto(
            name = "Gin",
            category = "gin",
            abv = abv,
            confidence = confidence,
        )

    private fun decide(vararg candidates: DrinkPhotoRecognitionCandidateDto) =
        decideDrinkPhotoRecognition(DrinkPhotoRecognitionResponseDto(candidates.toList()))

    @Test
    fun confidentCompleteMatchSavesIncludingZeroAlcohol() {
        assertEquals(DrinkPhotoRecognitionDecisionType.AutoSave, decide(candidate()).type)
        assertEquals(
            DrinkPhotoRecognitionDecisionType.AutoSave,
            decide(candidate(abv = 0.0).copy(category = "non_alcoholic")).type,
        )
    }

    @Test
    fun closeMatchesRequireChoiceEvenWhenSecondIsIncomplete() {
        assertEquals(
            DrinkPhotoRecognitionDecisionType.ShowCandidates,
            decide(candidate(0.9), candidate(0.85, null)).type,
        )
        assertEquals(2, decide(candidate(0.8), candidate(0.75)).candidates.size)
    }

    @Test
    fun incompleteInvalidAndUnreadableResultsNeverSave() {
        for (c in
            listOf(
                candidate(abv = null),
                candidate(abv = 101.0),
                candidate(abv = Double.NaN),
                candidate().copy(category = "wine"),
                candidate().copy(name = " "),
                candidate(0.2),
            )) {
            assertEquals(DrinkPhotoRecognitionDecisionType.Prefill, decide(c).type)
        }
        assertNull(decide().extracted)
    }

    @Test
    fun sanitizerBoundsProviderFactsAndKeepsUnknownStrengthNull() {
        val result =
            candidate()
                .copy(
                    name = " Gin ",
                    abv = null,
                    confidence = 2.0,
                    warnings = List(20) { "warning $it" },
                    notes = "x".repeat(5000),
                )
                .sanitized()
        assertEquals("Gin", result.name)
        assertNull(result.abv)
        assertNull(result.confidence)
        assertEquals(8, result.warnings.size)
        assertEquals(4000, result.notes?.length)
    }
}

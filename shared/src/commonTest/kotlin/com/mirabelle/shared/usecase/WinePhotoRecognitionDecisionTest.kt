package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.WinePhotoRecognitionCandidateDto
import com.mirabelle.shared.dto.WinePhotoRecognitionResponseDto
import kotlin.test.Test
import kotlin.test.assertEquals

class WinePhotoRecognitionDecisionTest {
    @Test
    fun highConfidenceCandidateAutosavesWhenItBeatsSecondMatch() {
        val decision =
            decideWinePhotoRecognition(
                WinePhotoRecognitionResponseDto(
                    candidates =
                        listOf(
                            candidate(confidence = 0.91),
                            candidate(id = "second", name = "Close Label", confidence = 0.74),
                        )
                )
            )

        assertEquals(WinePhotoRecognitionDecisionType.AutoSave, decision.type)
        assertEquals("candidate-1", decision.candidate?.id)
    }

    @Test
    fun closeHighConfidenceCandidatesAreShownForSelection() {
        val decision =
            decideWinePhotoRecognition(
                WinePhotoRecognitionResponseDto(
                    candidates =
                        listOf(
                            candidate(confidence = 0.88),
                            candidate(id = "second", name = "Close Label", confidence = 0.81),
                        )
                )
            )

        assertEquals(WinePhotoRecognitionDecisionType.ShowCandidates, decision.type)
        assertEquals(listOf("candidate-1", "second"), decision.candidates.map { it.id })
    }

    @Test
    fun noPlausibleMatchPrefillsExtractedFacts() {
        val extracted = candidate(id = "facts", name = "Readable Name", confidence = 0.30)

        val decision =
            decideWinePhotoRecognition(
                WinePhotoRecognitionResponseDto(
                    candidates = listOf(candidate(confidence = 0.42)),
                    extracted = extracted,
                )
            )

        assertEquals(WinePhotoRecognitionDecisionType.Prefill, decision.type)
        assertEquals(extracted, decision.extracted)
    }

    @Test
    fun missingRequiredFieldsNeverAutosave() {
        val decision =
            decideWinePhotoRecognition(
                WinePhotoRecognitionResponseDto(
                    candidates =
                        listOf(
                            candidate(confidence = 0.96, producer = ""),
                            candidate(id = "second", confidence = 0.64),
                        )
                )
            )

        assertEquals(WinePhotoRecognitionDecisionType.ShowCandidates, decision.type)
        assertEquals(listOf("second"), decision.candidates.map { it.id })
    }

    private fun candidate(
        id: String = "candidate-1",
        name: String = "Les Hauts de Mirabelle",
        producer: String = "Domaine Mirabelle",
        country: String = "France",
        type: String = "red",
        confidence: Double = 0.80,
    ) =
        WinePhotoRecognitionCandidateDto(
            id = id,
            label = name,
            name = name,
            producer = producer,
            country = country,
            type = type,
            confidence = confidence,
        )
}

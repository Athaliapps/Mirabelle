package com.mirabelle.server.ai

import com.mirabelle.shared.dto.WinePhotoRecognitionResponseDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.Json

class WinePhotoRecognitionSanitizerTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun sanitizesCandidateTypeConfidenceAndPreservesWarnings() {
        val raw =
            """
            {
              "candidates": [
                {
                  "id": " one ",
                  "label": " Label ",
                  "name": " Wine ",
                  "producer": " Producer ",
                  "region": null,
                  "country": "France",
                  "type": "orange",
                  "vintage": null,
                  "organo": { "acidity": 9, "tannin": -2, "body": 3, "fruit": 4, "finish": 5 },
                  "nose": " fruit ",
                  "palate": " fresh ",
                  "pairings": " cheese ",
                  "notes": " estimated ",
                  "confidence": 1.3,
                  "evidence": [" front label ", ""],
                  "warnings": [" type was invalid "]
                }
              ],
              "extracted": null,
              "warnings": [" bottle glare "]
            }
            """

        val sanitized =
            sanitizeWinePhotoRecognitionResponse(
                json.decodeFromString<WinePhotoRecognitionResponseDto>(raw)
            )
        val candidate = sanitized.candidates.first()

        assertEquals("one", candidate.id)
        assertEquals("Label", candidate.label)
        assertNull(candidate.type)
        assertNull(candidate.region)
        assertNull(candidate.vintage)
        assertEquals(1.0, candidate.confidence)
        assertEquals(5, candidate.organo?.acidity)
        assertEquals(0, candidate.organo?.tannin)
        assertEquals(listOf("front label"), candidate.evidence)
        assertEquals(listOf("type was invalid"), candidate.warnings)
        assertEquals(listOf("bottle glare"), sanitized.warnings)
    }

    @Test
    fun keepsExtractedOptionalFactsWithoutCandidate() {
        val raw =
            """
            {
              "candidates": [],
              "extracted": {
                "id": "",
                "label": null,
                "name": "Readable cuvee",
                "producer": null,
                "region": null,
                "country": "Spain",
                "type": "red",
                "vintage": null,
                "organo": null,
                "nose": null,
                "palate": null,
                "pairings": null,
                "notes": null,
                "confidence": 0.34,
                "evidence": ["country visible"],
                "warnings": []
              },
              "warnings": []
            }
            """

        val sanitized =
            sanitizeWinePhotoRecognitionResponse(
                json.decodeFromString<WinePhotoRecognitionResponseDto>(raw)
            )

        assertEquals(emptyList(), sanitized.candidates)
        assertEquals("extracted", sanitized.extracted?.id)
        assertEquals("Readable cuvee", sanitized.extracted?.name)
        assertEquals("red", sanitized.extracted?.type)
        assertEquals(0.34, sanitized.extracted?.confidence)
    }
}

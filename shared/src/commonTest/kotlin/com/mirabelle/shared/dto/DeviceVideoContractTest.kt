package com.mirabelle.shared.dto

import kotlin.test.*
import kotlinx.serialization.json.Json

class DeviceVideoContractTest {
    @Test
    fun acceptsLocalEvidenceWithoutSourceUrlAndDecodesEarlierRequests() {
        val old =
            Json.decodeFromString<VideoImportRequestDto>(
                """{"requestId":"previous","url":"https://youtu.be/abcdefghijk","pastedText":"Mix."}"""
            )
        assertTrue(old.segments.isEmpty())
        val local =
            VideoImportRequestDto(
                requestId = "local-file",
                segments = listOf(VideoTranscriptSegmentDto("Mix.", 300)),
                durationSeconds = 12.0,
            )
        assertEquals("", local.url)
        assertEquals(
            local,
            Json.decodeFromString<VideoImportRequestDto>(Json.encodeToString(local)),
        )
        assertFalse(
            Json.decodeFromString<VideoImportCapabilitiesDto>("""{"enabled":true}""")
                .acceptsDeviceEvidence
        )
    }
}

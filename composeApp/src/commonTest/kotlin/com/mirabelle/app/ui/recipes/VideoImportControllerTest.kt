package com.mirabelle.app.ui.recipes

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.*
import kotlin.test.*
import kotlinx.coroutines.*

class VideoImportControllerTest {
    private class Fixture : VideoImportRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var calls = 0
        var failure = false
        val requests = mutableListOf<VideoImportRequestDto>()
        val controller = VideoImportController(this, scope)

        override suspend fun capabilities() = VideoImportCapabilitiesDto(true)

        override suspend fun create(input: VideoImportRequestDto): VideoImportJobDto {
            calls++
            requests += input
            if (failure) throw VideoImportException("quota_exhausted")
            return VideoImportJobDto(
                input.requestId,
                "ready",
                result = VideoExtractionDto(listOf(VideoRecipeDraftDto("Bread"))),
            )
        }

        override suspend fun get(id: String): VideoImportJobDto =
            error("completed requests do not poll")
    }

    @Test
    fun completedImportRequiresReviewAndReopensWithoutAnotherRequest() {
        val fixture = Fixture()
        try {
            fixture.controller.start("https://youtu.be/abcdefghijk")
            assertTrue(fixture.controller.state.value.review)
            fixture.controller.dismiss()
            assertFalse(fixture.controller.state.value.review)
            fixture.controller.start("https://youtu.be/abcdefghijk")
            assertTrue(fixture.controller.state.value.review)
            assertEquals(1, fixture.calls)
        } finally {
            fixture.scope.cancel()
        }
    }

    @Test
    fun retriesReuseIdAndPreserveActionableErrors() {
        val fixture = Fixture()
        try {
            fixture.failure = true
            fixture.controller.start("https://youtu.be/abcdefghijk")
            assertEquals("quota_exhausted", fixture.controller.state.value.error)
            fixture.failure = false
            fixture.controller.start("https://youtu.be/abcdefghijk")
            assertEquals(fixture.requests[0].requestId, fixture.requests[1].requestId)
            assertTrue(fixture.controller.state.value.review)
        } finally {
            fixture.scope.cancel()
        }
    }
}

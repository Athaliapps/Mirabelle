package com.mirabelle.app.ui.recipes

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.*
import kotlin.test.*
import kotlinx.coroutines.*

class VideoImportControllerTest {
    private class Fixture(var capabilityFailures: Int = 0, var capabilityEnabled: Boolean = true) :
        VideoImportRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var calls = 0
        var failure = false
        var capabilityCalls = 0
        val requests = mutableListOf<VideoImportRequestDto>()
        val controller = VideoImportController(this, scope)

        override suspend fun capabilities(): VideoImportCapabilitiesDto {
            capabilityCalls++
            if (capabilityFailures-- > 0) throw VideoImportException("connection_failed")
            return VideoImportCapabilitiesDto(capabilityEnabled)
        }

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
    fun retriesAvailabilityAfterTransientStartupFailure() {
        val fixture = Fixture(capabilityFailures = 1)
        try {
            assertNull(fixture.controller.state.value.enabled)
            fixture.controller.start("https://www.instagram.com/reel/ABC123/")
            assertTrue(fixture.controller.state.value.review)
            assertEquals(2, fixture.capabilityCalls)
            assertEquals(1, fixture.calls)
        } finally {
            fixture.scope.cancel()
        }
    }

    @Test
    fun rechecksAFeatureEnabledAfterTheFormWasOpened() {
        val fixture = Fixture(capabilityEnabled = false)
        try {
            assertFalse(fixture.controller.state.value.enabled!!)
            fixture.capabilityEnabled = true
            fixture.controller.start("https://www.instagram.com/reel/ABC123/")
            assertTrue(fixture.controller.state.value.review)
            assertTrue(fixture.controller.state.value.enabled!!)
        } finally {
            fixture.scope.cancel()
        }
    }

    @Test
    fun aTransientImportCheckDoesNotBecomeNotConfigured() {
        val fixture = Fixture()
        try {
            fixture.capabilityFailures = 1
            fixture.controller.start("https://www.instagram.com/reel/ABC123/")
            assertEquals("connection_failed", fixture.controller.state.value.error)
            assertEquals(0, fixture.calls)
            fixture.controller.start("https://www.instagram.com/reel/ABC123/")
            assertTrue(fixture.controller.state.value.review)
        } finally {
            fixture.scope.cancel()
        }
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
    fun aNewLanguageGetsItsOwnDraftAndRequestId() {
        val fixture = Fixture()
        try {
            val url = "https://youtu.be/abcdefghijk"
            fixture.controller.start(url)
            fixture.controller.language = "es"
            fixture.controller.start(url)
            assertEquals(listOf("en", "es"), fixture.requests.map { it.language })
            assertEquals(2, fixture.requests.map { it.requestId }.distinct().size)
        } finally {
            fixture.scope.cancel()
        }
    }

    @Test
    fun reopeningTheSamePastedSourceReusesItsCompletedResult() {
        val fixture = Fixture()
        try {
            val url = "https://youtu.be/abcdefghijk"
            fixture.controller.text("Mix the flour and water.")
            fixture.controller.start(url)
            fixture.controller.dismiss()
            fixture.controller.start(url)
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

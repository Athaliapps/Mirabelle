package com.mirabelle.app.ui.recipes

import com.mirabelle.app.video.*
import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.*
import com.mirabelle.shared.usecase.FetchPublicVideoUseCase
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
        val controller = VideoImportController(this, scope).apply { text("Mix flour and water.") }

        override suspend fun capabilities(): VideoImportCapabilitiesDto {
            capabilityCalls++
            if (capabilityFailures-- > 0) throw VideoImportException("connection_failed")
            return VideoImportCapabilitiesDto(capabilityEnabled, acceptsDeviceEvidence = true)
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

    @Test
    fun aLinkNeedsTextOrAFileBeforeSubmission() {
        val fixture = Fixture()
        try {
            fixture.controller.text("")
            fixture.controller.start("https://youtu.be/abcdefghijk")
            assertEquals(0, fixture.calls)
            assertEquals("source_required", fixture.controller.state.value.error)
        } finally {
            fixture.scope.cancel()
        }
    }

    private class Movie(val block: suspend () -> VideoAnalysis) : LocalVideo {
        var closed = 0

        override fun close() {
            closed++
        }

        override suspend fun analyze(onProgress: (Float) -> Unit): VideoAnalysis {
            onProgress(0.5f)
            return block()
        }
    }

    @Test
    fun mobileShareDownloadsOnceAndRetriesOnlyTheTextSubmission() {
        val fixture = Fixture()
        val segment = VideoTranscriptSegmentDto("Mix 2 eggs", 500L)
        val movie = Movie { VideoAnalysis(12.0, listOf(segment)) }
        val link = "https://vm.tiktok.com/abCD/"
        val source = "https://www.tiktok.com/@food/video/1234"
        var downloads = 0
        val public = PublicVideoRepository { url, language, store ->
            assertEquals(link, url)
            assertEquals("fr", language)
            store { append -> append(byteArrayOf(1), 1) }
            PublicVideoEvidence(source, "A simple omelette.")
        }
        val controller =
            VideoImportController(
                fixture,
                fixture.scope,
                fetchPublicVideo = FetchPublicVideoUseCase(public),
                openVideo = { write ->
                    write { _, n -> downloads += n }
                    movie
                },
            )
        try {
            controller.language = "fr"
            fixture.failure = true
            controller.start(link)
            val sent = fixture.requests.single()
            assertEquals(1, movie.closed)
            assertEquals(source, sent.url)
            assertEquals("A simple omelette.", sent.pastedText)
            assertEquals(listOf(segment), sent.segments)
            assertEquals(12.0, sent.durationSeconds)
            fixture.failure = false
            controller.start(link)
            controller.dismiss()
            controller.start(link)
            assertEquals(1, downloads)
            assertEquals(listOf(sent, sent), fixture.requests)
            assertTrue(controller.state.value.review)
        } finally {
            fixture.scope.cancel()
        }
    }

    @Test
    fun publicCaptionsAndTextNeedNoVideoFile() {
        val fixture = Fixture()
        val segment = VideoTranscriptSegmentDto("Mix the flour", 100L)
        val public = PublicVideoRepository { url, _, _ ->
            PublicVideoEvidence(url, "Use one egg.", 3.0, listOf(segment))
        }
        val controller =
            VideoImportController(
                fixture,
                fixture.scope,
                fetchPublicVideo = FetchPublicVideoUseCase(public),
            )
        try {
            controller.start("https://youtu.be/abcdefghijk")
            val sent = fixture.requests.single()
            assertEquals("Use one egg.", sent.pastedText)
            assertEquals(listOf(segment), sent.segments)
            assertEquals(3.0, sent.durationSeconds)
            assertTrue(controller.state.value.review)
        } finally {
            fixture.scope.cancel()
        }
    }

    @Test
    fun cancelledLinkReleasesTheDownloadAndCannotSubmitEvidence() {
        val fixture = Fixture()
        val movie = Movie { error("cancelled before analysis") }
        val public = PublicVideoRepository { _, _, store ->
            store {}
            awaitCancellation()
        }
        val controller =
            VideoImportController(
                fixture,
                fixture.scope,
                fetchPublicVideo = FetchPublicVideoUseCase(public),
                openVideo = { movie },
            )
        try {
            controller.start("https://www.instagram.com/reel/Cook_123/")
            assertTrue(controller.state.value.fetching)
            controller.resetSource()
            assertFalse(controller.state.value.busy)
            assertFalse(controller.state.value.fetching)
            assertEquals(1, movie.closed)
            assertTrue(fixture.requests.isEmpty())
        } finally {
            fixture.scope.cancel()
        }
    }

    @Test
    fun disabledOrInaccessiblePostsDoNotSubmitAndPastedTextSkipsTheLookup() {
        val fixture = Fixture(capabilityEnabled = false)
        var reads = 0
        val public = PublicVideoRepository { _, _, _ ->
            reads++
            throw VideoImportException("video_unavailable")
        }
        val controller =
            VideoImportController(
                fixture,
                fixture.scope,
                fetchPublicVideo = FetchPublicVideoUseCase(public),
            )
        val link = "https://youtu.be/abcdefghijk"
        try {
            controller.start(link)
            assertEquals(0, reads)
            fixture.capabilityEnabled = true
            controller.start(link)
            assertEquals("video_unavailable", controller.state.value.error)
            assertFalse(controller.state.value.fetching)
            assertEquals(1, reads)
            assertTrue(fixture.requests.isEmpty())
            controller.text("Mix the flour and cook.")
            controller.start(link)
            assertEquals(1, reads)
            assertEquals(link, fixture.requests.single().url)
        } finally {
            fixture.scope.cancel()
        }
    }

    @Test
    fun localEvidenceCanBeCombinedWithTextAndRetriedWithoutTheMovie() {
        val fixture = Fixture()
        val segment = VideoTranscriptSegmentDto("200 g flour", 500L, "visual")
        val movie = Movie { VideoAnalysis(2.0, listOf(segment)) }
        try {
            fixture.failure = true
            fixture.controller.start("", movie)
            val request = fixture.requests.single()
            assertEquals("", request.url)
            assertEquals("Mix flour and water.", request.pastedText)
            assertEquals(listOf(segment), request.segments)
            assertEquals(2.0, request.durationSeconds)
            assertEquals(1, movie.closed)
            fixture.failure = false
            fixture.controller.start("")
            assertEquals(listOf(request, request), fixture.requests)
            assertTrue(fixture.controller.state.value.review)
        } finally {
            fixture.scope.cancel()
        }
    }

    @Test
    fun rejectsOversizedAndEmptyMoviesBeforeCallingTheServer() {
        for ((duration, error) in
            listOf(1200.1 to "video_too_long", 1.0 to "insufficient_content")) {
            val fixture = Fixture()
            val movie = Movie { VideoAnalysis(duration, emptyList()) }
            try {
                fixture.controller.text("")
                fixture.controller.start("", movie)
                assertEquals(error, fixture.controller.state.value.error)
                assertEquals(1, movie.closed)
                assertEquals(0, fixture.calls)
            } finally {
                fixture.scope.cancel()
            }
        }
    }

    @Test
    fun cancellationReleasesTheVideoWithoutSendingPartialResults() {
        val fixture = Fixture()
        val movie = Movie { awaitCancellation() }
        try {
            fixture.controller.start("", movie)
            assertEquals(0.5f, fixture.controller.state.value.localProgress)
            fixture.controller.cancelPending()
            assertEquals(1, movie.closed)
            assertNull(fixture.controller.state.value.localProgress)
            assertFalse(fixture.controller.state.value.busy)
            assertEquals(0, fixture.calls)
        } finally {
            fixture.scope.cancel()
        }
    }

    @Test
    fun aShareWithOnlyALinkOrGenericMessageReadsThePost() {
        for (message in listOf("", "Watch this reel!", "Watch #cooking #recipe @chef")) {
            VideoShares.receive("$message https://www.instagram.com/reel/Cook_123/?igsh=abc")
            val id = assertNotNull(VideoShares.pending.value).id
            assertTrue(assertNotNull(VideoShares.take(id)).readLink)
        }
    }

    @Test
    fun sharedContentIsConsumedOnceAndSourceLinksAreKeptOutOfTheRecipeText() {
        val url = "https://www.instagram.com/reel/FOOD/?igsh=abc"
        VideoShares.receive("200 g flour. Mix and bake.\n$url")
        val id = assertNotNull(VideoShares.pending.value).id
        val share = assertNotNull(VideoShares.take(id))
        assertEquals("200 g flour. Mix and bake.", share.text)
        assertEquals(url, share.url)
        assertFalse(share.readLink)
        assertNull(VideoShares.take(id))
        val movie = Movie { error("unused") }
        VideoShares.receive("", movie)
        VideoShares.clear()
        assertEquals(1, movie.closed)
    }
}

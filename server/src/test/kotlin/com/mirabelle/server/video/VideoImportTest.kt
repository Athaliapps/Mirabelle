package com.mirabelle.server.video

import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.shared.dto.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import java.nio.file.Files
import java.time.*
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class VideoImportTest {
    @Test
    fun completeSocialDescriptionsSkipVideoAndPartialDescriptionsUseIt() = runBlocking {
        for (platform in listOf("instagram", "tiktok")) for (complete in listOf(true, false)) {
            val file = Files.createTempFile("description-first", ".db").toFile()
            Database.connect("jdbc:sqlite:${file.absolutePath}", driver = "org.sqlite.JDBC")
            transaction { SchemaUtils.create(VideoImportJobs) }
            var transcripts = 0
            val sourceUrl =
                if (platform == "instagram") "https://www.instagram.com/reel/ABC123/"
                else "https://www.tiktok.com/@chef/video/123456789"
            val description = "200 g flour. Mix flour. Cook in a pan."
            val provider =
                object : VideoSourceProvider {
                    override suspend fun metadata(url: String, requestId: String) =
                        VideoSourceDto(
                            url,
                            platform,
                            description = description,
                            descriptionRecipeComplete = complete,
                        )

                    override suspend fun transcript(
                        url: String,
                        requestId: String,
                        jobId: String?,
                    ): VideoTranscriptResultDto {
                        transcripts++
                        return VideoTranscriptResultDto(
                            segments =
                                listOf(VideoTranscriptSegmentDto("Mix flour. Cook in a pan."))
                        )
                    }
                }
            val result =
                VideoExtractionDto(
                    listOf(
                        VideoRecipeDraftDto(
                            "Flatbread",
                            ingredients = listOf(VideoIngredientDto("flour", 200.0, "g")),
                            steps = listOf("Mix flour.", "Cook in a pan."),
                            evidence =
                                listOf(
                                    VideoEvidenceDto("ingredients.0", "200 g flour."),
                                    VideoEvidenceDto("ingredients.0.qty", "200 g flour."),
                                    VideoEvidenceDto("steps.0", "Mix flour."),
                                    VideoEvidenceDto("steps.1", "Cook in a pan."),
                                ),
                        )
                    )
                )
            HttpClient(
                    MockEngine {
                        respond(
                            buildJsonObject {
                                    putJsonArray("choices") {
                                        add(
                                            buildJsonObject {
                                                putJsonObject("message") {
                                                    put("content", Json.encodeToString(result))
                                                }
                                            }
                                        )
                                    }
                                }
                                .toString(),
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                )
                .use { http ->
                    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                    try {
                        val service =
                            VideoImportService(
                                provider,
                                WineAiEnrichmentService(http, apiKey = "test", model = "test"),
                                null,
                                scope,
                                true,
                            )
                        val id = "description-$platform-$complete"
                        service.create("alice", VideoImportRequestDto(id, sourceUrl))
                        withTimeout(5000) {
                            while (
                                service.get("alice", id)?.stage !in setOf("ready", "failed")
                            ) delay(20)
                        }
                        val job = service.get("alice", id)!!
                        assertEquals("ready", job.stage, job.error)
                        assertEquals(if (complete) 0 else 1, transcripts)
                        assertEquals(complete, "description_only" in job.result!!.warnings)
                    } finally {
                        scope.cancel()
                        file.delete()
                    }
                }
        }
    }

    @Test
    fun retainedFieldsUseTheirOwnEvidenceAfterRemoval() {
        val source = VideoSourceDto(url, "youtube", description = "200 g flour. Mix flour.")
        val recipe =
            VideoRecipeDraftDto(
                "Bread",
                ingredients =
                    listOf(VideoIngredientDto("salt"), VideoIngredientDto("flour", 200.0, "kg")),
                steps = listOf("Bake 90 minutes.", "Mix flour."),
                evidence =
                    listOf(
                        VideoEvidenceDto("ingredients.0.qty", "200"),
                        VideoEvidenceDto("ingredients.1.name", "flour"),
                        VideoEvidenceDto("ingredients.1.qty", "200 g flour"),
                        VideoEvidenceDto("steps.0", "Mix flour."),
                        VideoEvidenceDto("steps.1", "Mix flour."),
                    ),
            )
        val draft =
            VideoRecipeExtraction.validate(VideoExtractionDto(listOf(recipe)), source)
                .recipes
                .single()
        assertEquals(listOf(VideoIngredientDto("flour")), draft.ingredients)
        assertEquals(listOf("Mix flour."), draft.steps)
        assertEquals(
            listOf(
                VideoEvidenceDto("ingredients.0.name", "flour"),
                VideoEvidenceDto("ingredients.0.qty", "200 g flour"),
                VideoEvidenceDto("steps.0", "Mix flour."),
            ),
            draft.evidence,
        )
    }

    @Test
    fun normalizesInstagramReelsWithCreatorPaths() {
        for (path in
            listOf(
                "/hervecuisine/reel/DeWBLJgBEAH/",
                "/chef.name/reels/DeWBLJgBEAH?igsh=tracking",
                "/reel/DeWBLJgBEAH/",
            )) {
            assertEquals(
                "https://www.instagram.com/reel/DeWBLJgBEAH/",
                VideoUrls.normalize("https://www.instagram.com$path"),
            )
        }
        for (path in
            listOf(
                "/hervecuisine/",
                "/hervecuisine/reel/",
                "/a/b/reel/DeWBLJgBEAH/",
                "/hervecuisine/reel/DeWBLJgBEAH/extra",
            )) {
            assertFails { VideoUrls.normalize("https://www.instagram.com$path") }
        }
    }

    @Test
    fun validatesAndNormalizesOnlySupportedVideoUrls() {
        assertEquals(
            "https://www.youtube.com/watch?v=abcdefghijk",
            VideoUrls.normalize("https://youtu.be/abcdefghijk?si=tracking"),
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abcdefghijk",
            VideoUrls.normalize("https://www.youtube.com/shorts/abcdefghijk"),
        )
        assertEquals(
            "https://www.instagram.com/reel/ABC_12/",
            VideoUrls.normalize("https://instagram.com/reels/ABC_12/?igsh=x"),
        )
        assertEquals(
            "https://vm.tiktok.com/Ab123/",
            VideoUrls.normalize("https://vm.tiktok.com/Ab123/"),
        )
        for (url in
            listOf(
                "http://youtu.be/abcdefghijk",
                "https://youtube.com.evil.test/watch?v=abcdefghijk",
                "https://127.0.0.1/",
                "https://youtube.com@127.0.0.1/",
                "https://www.youtube.com:443/watch?v=abcdefghijk",
                "https://www.youtube.com/watch?v=abcdefghijk&list=123",
                "https://www.youtube.com/live/abcdefghijk",
                "https://instagram.com/accounts/login",
                "https://www.tiktok.com/@chef",
                "https://youtu.be/%2f..%2fabc",
            )) assertFails { VideoUrls.normalize(url) }
    }

    @Test
    fun dropsUnsupportedNumbersAndForgedEvidence() {
        val source =
            VideoSourceDto(
                "https://youtu.be/abcdefghijk",
                "youtube",
                description = "200 g flour. Mix flour. Serves 2.",
            )
        val draft =
            VideoRecipeDraftDto(
                "Bread",
                time = 30,
                servings = 2,
                ingredients = listOf(VideoIngredientDto("flour", 300.0, "g")),
                steps = listOf("Mix flour.", "Bake at 220 degrees for 30 minutes."),
                evidence =
                    listOf(
                        VideoEvidenceDto("servings", "Serves 2."),
                        VideoEvidenceDto("ingredients.0", "200 g flour."),
                        VideoEvidenceDto("ingredients.0.qty", "200 g flour."),
                        VideoEvidenceDto("steps.0", "Mix flour."),
                        VideoEvidenceDto("steps.1", "Bake at 220 degrees for 30 minutes."),
                    ),
            )
        val actual =
            VideoRecipeExtraction.validate(VideoExtractionDto(listOf(draft)), source)
                .recipes
                .single()
        assertNull(actual.time)
        assertEquals(2, actual.servings)
        assertNull(actual.ingredients.single().qty)
        assertEquals(listOf("Mix flour."), actual.steps)
        assertTrue(actual.warnings.contains("missing_time"))
    }

    @Test
    fun preservesIngredientsGroundedByNameFieldCitations() {
        val source =
            VideoSourceDto(
                "https://youtu.be/abcdefghijk",
                "youtube",
                description = "200 g flour. Mix flour.",
            )
        val result =
            VideoExtractionDto(
                listOf(
                    VideoRecipeDraftDto(
                        "Bread",
                        ingredients = listOf(VideoIngredientDto("flour", 200.0, "g")),
                        steps = listOf("Mix flour."),
                        evidence =
                            listOf(
                                VideoEvidenceDto("ingredients.0.name", "flour"),
                                VideoEvidenceDto("ingredients.0.qty", "200 g flour"),
                                VideoEvidenceDto("steps.0", "Mix flour."),
                            ),
                    )
                )
            )
        val recipe = VideoRecipeExtraction.validate(result, source).recipes.single()
        assertEquals("flour", recipe.ingredients.single().name)
        assertEquals(200.0, recipe.ingredients.single().qty)
    }

    @Test
    fun preservesFullIngredientCitationsUnderQuantityButRejectsBareAmounts() {
        val source =
            VideoSourceDto(
                "https://www.instagram.com/reel/ABC123/",
                "instagram",
                description = "250 g de farine. Mix flour.",
            )
        for ((citation, expected) in listOf("250 g de farine" to 1, "250 g" to 0, "250" to 0)) {
            val result =
                VideoExtractionDto(
                    listOf(
                        VideoRecipeDraftDto(
                            "Bread",
                            ingredients = listOf(VideoIngredientDto("Flour", 250.0, "g")),
                            steps = listOf("Mix flour."),
                            evidence =
                                listOf(
                                    VideoEvidenceDto("ingredients.0.qty", citation),
                                    VideoEvidenceDto("steps.0", "Mix flour."),
                                ),
                        )
                    )
                )
            val recipe = VideoRecipeExtraction.validate(result, source).recipes.single()
            assertEquals(expected, recipe.ingredients.size)
            if (expected == 1) assertEquals(250.0, recipe.ingredients.single().qty)
        }
    }

    @Test
    fun keepsFractionsAndTimestampedEvidence() {
        val source =
            VideoSourceDto(
                "https://youtu.be/abcdefghijk",
                "youtube",
                segments = listOf(VideoTranscriptSegmentDto("Use 1/2 cup flour. Mix.", 1200)),
            )
        val draft =
            VideoRecipeDraftDto(
                "Bread",
                ingredients = listOf(VideoIngredientDto("flour", 0.5, "cup")),
                steps = listOf("Mix."),
                evidence =
                    listOf(
                        VideoEvidenceDto("ingredients.0", "Use 1/2 cup flour.", 1200),
                        VideoEvidenceDto("ingredients.0.qty", "Use 1/2 cup flour.", 1200),
                        VideoEvidenceDto("steps.0", "Mix.", 1200),
                    ),
            )
        assertEquals(
            0.5,
            VideoRecipeExtraction.validate(VideoExtractionDto(listOf(draft)), source)
                .recipes
                .single()
                .ingredients
                .single()
                .qty,
        )
        assertTrue(
            VideoRecipeExtraction.validate(
                    VideoExtractionDto(
                        listOf(
                            draft.copy(evidence = draft.evidence.map { it.copy(offsetMs = 999) })
                        )
                    ),
                    source,
                )
                .recipes
                .isEmpty()
        )
    }

    @Test
    fun parsesWorkerMetadataAndResumesAsyncTranscript() = runBlocking {
        var submissions = 0
        val http =
            HttpClient(
                MockEngine { request ->
                    assertEquals("Bearer test", request.headers[HttpHeaders.Authorization])
                    val input =
                        Json.parseToJsonElement(
                                (request.body as io.ktor.http.content.TextContent).text
                            )
                            .jsonObject
                    assertEquals(url, input.getValue("url").jsonPrimitive.content)
                    val body =
                        when {
                            request.url.encodedPath == "/metadata" ->
                                """{"url":"https://www.youtube.com/watch?v=abcdefghijk","platform":"youtube","durationSeconds":30}"""
                            input["jobId"] == null -> {
                                submissions++
                                """{"jobId":"job_123","pending":true}"""
                            }
                            else ->
                                """{"jobId":"job_123","pending":false,"segments":[{"text":"200 g flour","offsetMs":2500,"kind":"visual"}]}"""
                        }
                    respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            )
        http.use {
            val provider = WorkerVideoSourceProvider(it, "https://worker.test", "test")
            assertEquals(30.0, provider.metadata(url, "test-id").durationSeconds)
            val first = provider.transcript(url, "test-id")
            assertTrue(first.pending)
            val next = provider.transcript(url, "test-id", first.jobId)
            assertFalse(next.pending)
            assertEquals(2500, next.segments.single().offsetMs)
            assertEquals("visual", next.segments.single().kind)
            assertEquals(1, submissions)
        }
    }

    @Test
    fun workerFailuresPreserveUsefulErrorCodes() = runBlocking {
        for (code in listOf("video_unavailable", "source_too_large", "provider_not_configured")) {
            HttpClient(
                    MockEngine {
                        respond(
                            """{"error":"$code"}""",
                            HttpStatusCode.UnprocessableEntity,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                )
                .use { http ->
                    assertEquals(
                        code,
                        assertFailsWith<VideoImportFailure> {
                                WorkerVideoSourceProvider(http, "https://worker.test", "test")
                                    .transcript(url, "test-id")
                            }
                            .code,
                    )
                }
        }
    }

    @Test
    fun persistsDraftsIsolatesOwnersAndDoesNotRepeatPaidWork() = runBlocking {
        val file = Files.createTempFile("video-import-test", ".db").toFile()
        Database.connect("jdbc:sqlite:${file.absolutePath}", driver = "org.sqlite.JDBC")
        transaction { SchemaUtils.create(VideoImportJobs) }
        val providerCalls = java.util.concurrent.atomic.AtomicInteger()
        val provider =
            object : VideoSourceProvider {
                override suspend fun metadata(url: String, requestId: String): VideoSourceDto {
                    providerCalls.incrementAndGet()
                    return VideoSourceDto(
                        url,
                        "youtube",
                        description = "200 g flour. Mix flour.",
                        durationSeconds = 30.0,
                    )
                }

                override suspend fun transcript(url: String, requestId: String, jobId: String?) =
                    VideoTranscriptResultDto()
            }
        val result =
            VideoExtractionDto(
                listOf(
                    VideoRecipeDraftDto(
                        "Bread",
                        ingredients = listOf(VideoIngredientDto("flour", 200.0, "g")),
                        steps = listOf("Mix flour."),
                        evidence =
                            listOf(
                                VideoEvidenceDto("ingredients.0", "200 g flour."),
                                VideoEvidenceDto("ingredients.0.qty", "200 g flour."),
                                VideoEvidenceDto("steps.0", "Mix flour."),
                            ),
                    )
                )
            )
        HttpClient(
                MockEngine {
                    respond(
                        buildJsonObject {
                                putJsonArray("choices") {
                                    add(
                                        buildJsonObject {
                                            putJsonObject("message") {
                                                put("content", Json.encodeToString(result))
                                            }
                                        }
                                    )
                                }
                            }
                            .toString(),
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            )
            .use { http ->
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                try {
                    val service =
                        VideoImportService(
                            provider,
                            WineAiEnrichmentService(http, apiKey = "test", model = "test"),
                            null,
                            scope,
                            true,
                        )
                    val request = VideoImportRequestDto("request-12345", url)
                    service.create("alice", request)
                    withTimeout(5000) {
                        while (
                            service.get("alice", request.requestId)?.stage !in
                                setOf("ready", "failed")
                        ) delay(20)
                    }
                    assertEquals("ready", service.get("alice", request.requestId)?.stage)
                    assertNull(service.get("bob", request.requestId))
                    assertEquals("ready", service.create("alice", request).stage)
                    assertEquals(1, providerCalls.get())
                    assertFailsWith<VideoImportFailure> { service.create("bob", request) }
                    assertFailsWith<VideoImportFailure> {
                        service.create("alice", request.copy(language = "fr"))
                    }
                } finally {
                    scope.coroutineContext[Job]!!.cancelAndJoin()
                }
            }
        file.delete()
        Unit
    }

    @Test
    fun recoversPersistedProviderJobWithoutResubmitting() = runBlocking {
        val file = Files.createTempFile("video-resume-test", ".db").toFile()
        Database.connect("jdbc:sqlite:${file.absolutePath}", driver = "org.sqlite.JDBC")
        transaction { SchemaUtils.create(VideoImportJobs) }
        val id = "resume-12345"
        val source =
            VideoSourceDto(url, "youtube", description = "Mix flour.", durationSeconds = 10.0)
        val stored =
            StoredVideoImport(
                "alice",
                VideoImportRequestDto(id, url),
                System.currentTimeMillis(),
                VideoImportJobDto(id, "transcribing"),
                source,
                "saved-provider-id",
                true,
            )
        transaction {
            VideoImportJobs.insert {
                it[VideoImportJobs.id] = id
                it[owner] = "alice"
                it[created] = stored.created
                it[expires] = stored.created + 86_400_000
                it[payload] = Json.encodeToString(stored)
            }
        }
        val resumed = CompletableDeferred<String>()
        val provider =
            object : VideoSourceProvider {
                override suspend fun metadata(url: String, requestId: String): VideoSourceDto =
                    error("must not refetch metadata")

                override suspend fun transcript(
                    url: String,
                    requestId: String,
                    jobId: String?,
                ): VideoTranscriptResultDto {
                    resumed.complete(jobId.orEmpty())
                    throw VideoImportFailure("video_unavailable")
                }
            }
        HttpClient(MockEngine { error("must not invoke AI") }).use { http ->
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                VideoImportService(
                    provider,
                    WineAiEnrichmentService(http, apiKey = "test"),
                    null,
                    scope,
                    true,
                )
                assertEquals("saved-provider-id", withTimeout(5000) { resumed.await() })
            } finally {
                scope.coroutineContext[Job]!!.cancelAndJoin()
            }
        }
        file.delete()
        Unit
    }

    @Test
    fun limitsConcurrencyAndRejectsLongVideosBeforeTranscription(): Unit = runBlocking {
        val file = Files.createTempFile("video-limit-test", ".db").toFile()
        Database.connect("jdbc:sqlite:${file.absolutePath}", driver = "org.sqlite.JDBC")
        transaction { SchemaUtils.create(VideoImportJobs) }
        val release = CompletableDeferred<Unit>()
        val provider =
            object : VideoSourceProvider {
                override suspend fun metadata(url: String, requestId: String): VideoSourceDto {
                    release.await()
                    return VideoSourceDto(url, "youtube", durationSeconds = 1201.0)
                }

                override suspend fun transcript(
                    url: String,
                    requestId: String,
                    jobId: String?,
                ): VideoTranscriptResultDto = error("must reject before transcription")
            }
        HttpClient(MockEngine { error("must not call AI") }).use { http ->
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val service =
                    VideoImportService(
                        provider,
                        WineAiEnrichmentService(http, apiKey = "test"),
                        null,
                        scope,
                        true,
                    )
                service.create("alice", VideoImportRequestDto("concurrent-one", url))
                service.create("bob", VideoImportRequestDto("concurrent-two", url))
                assertEquals(
                    "concurrency_limit",
                    assertFailsWith<VideoImportFailure> {
                            service.create("alice", VideoImportRequestDto("concurrent-three", url))
                        }
                        .code,
                )
                release.complete(Unit)
                withTimeout(5000) {
                    while (
                        service.get("alice", "concurrent-one")?.stage != "failed" ||
                            service.get("bob", "concurrent-two")?.stage != "failed"
                    ) delay(20)
                }
                assertEquals("video_too_long", service.get("alice", "concurrent-one")?.error)
            } finally {
                scope.coroutineContext[Job]!!.cancelAndJoin()
            }
        }
        file.delete()
    }

    @Test
    fun expiredExecutionFailsWithoutProviderCallsAndRetentionHidesTheJob(): Unit = runBlocking {
        val file = Files.createTempFile("video-deadline-test", ".db").toFile()
        Database.connect("jdbc:sqlite:${file.absolutePath}", driver = "org.sqlite.JDBC")
        transaction { SchemaUtils.create(VideoImportJobs) }
        val now = Instant.parse("2026-10-16T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)
        val stored =
            StoredVideoImport(
                "alice",
                VideoImportRequestDto("expired-job-123", url),
                clock.millis() - 600001,
                VideoImportJobDto("expired-job-123", "fetching"),
            )
        transaction {
            VideoImportJobs.insert {
                it[id] = stored.job.id
                it[owner] = "alice"
                it[created] = stored.created
                it[expires] = stored.created + 86400000
                it[payload] = Json.encodeToString(stored)
            }
        }
        HttpClient(MockEngine { error("must not call any provider") }).use { http ->
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val service =
                    VideoImportService(
                        null,
                        WineAiEnrichmentService(http, apiKey = "test"),
                        null,
                        scope,
                        true,
                        clock,
                    )
                withTimeout(5000) {
                    while (service.get("alice", stored.job.id)?.stage != "failed") delay(20)
                }
                assertEquals("deadline_exceeded", service.get("alice", stored.job.id)?.error)
                val later =
                    VideoImportService(
                        null,
                        WineAiEnrichmentService(http, apiKey = "test"),
                        null,
                        scope,
                        false,
                        Clock.offset(clock, Duration.ofDays(2)),
                    )
                assertNull(later.get("alice", stored.job.id))
                assertFalse(later.capabilities().enabled)
            } finally {
                scope.coroutineContext[Job]!!.cancelAndJoin()
            }
        }
        file.delete()
    }

    companion object {
        const val url = "https://www.youtube.com/watch?v=abcdefghijk"
    }
}

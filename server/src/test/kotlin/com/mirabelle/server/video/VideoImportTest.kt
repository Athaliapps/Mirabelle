package com.mirabelle.server.video

import com.mirabelle.server.ai.RemoteAiGatewayClient
import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.server.auth.*
import com.mirabelle.server.plugins.configureSerialization
import com.mirabelle.shared.dto.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import java.io.IOException
import java.nio.file.Files
import java.time.*
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class VideoImportTest {
    private val request =
        VideoImportRequestDto("device-video", pastedText = "200 g flour.\nMix flour.")
    private val speech = VideoTranscriptSegmentDto("Mix flour.", 1200)
    private val visual = VideoTranscriptSegmentDto("200 g flour.", 0, "visual")
    private val segments =
        request.copy(pastedText = null, segments = listOf(visual, speech), durationSeconds = 1.2)
    private val result =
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

    private fun withService(
        beforeStart: () -> Unit = {},
        beforeResponse: suspend () -> Unit = {},
        gateway: RemoteAiGatewayClient? = null,
        test: suspend (VideoImportService, List<String>) -> Unit,
    ) = runBlocking {
        val file = Files.createTempFile("device-video", ".db")
        Database.connect("jdbc:sqlite:$file", driver = "org.sqlite.JDBC")
        transaction { SchemaUtils.create(VideoImportJobs) }
        val calls = CopyOnWriteArrayList<String>()
        val engine = MockEngine {
            calls.add((it.body as TextContent).text)
            beforeResponse()
            val content = JsonPrimitive(Json.encodeToString(result))
            respond(
                """{"choices":[{"message":{"content":$content}}]}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            HttpClient(engine).use { http ->
                beforeStart()
                val ai = WineAiEnrichmentService(http, apiKey = "test", model = "test")
                test(VideoImportService(ai, gateway, scope, true), calls)
            }
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            Files.deleteIfExists(file)
        }
    }

    private suspend fun VideoImportService.finished(id: String): VideoImportJobDto =
        withTimeout(5000) {
            while (get("alice", id)?.stage !in setOf("ready", "failed")) delay(20)
            assertNotNull(get("alice", id))
        }

    @Test
    fun keepsInstagramAttributionForFileOrTextFallback() {
        for (path in listOf("share/reel/ABC_123", "share/ABC_123", "p/ABC_123")) {
            assertEquals(
                "https://www.instagram.com/$path/",
                VideoUrls.normalize("https://instagram.com/$path/?igsh=tracking"),
            )
        }
    }

    @Test
    fun supportsPastedTextSpeechAndVisualEvidenceWithOptionalAttribution() =
        withService { service, calls ->
            assertTrue(service.capabilities().enabled)
            assertTrue(service.capabilities().acceptsDeviceEvidence)
            val combined =
                request.copy(
                    url = "https://youtu.be/abcdefghijk?si=tracking",
                    pastedText = "200 g flour.",
                    segments = listOf(speech),
                    durationSeconds = 1200.0,
                )
            for ((expected, input) in
                listOf(
                    "description_only" to request,
                    "sampled_frames_only" to segments,
                    "text_and_speech_only" to combined,
                )) {
                val submission = input.copy(requestId = expected)
                assertEquals("queued", service.create("alice", submission).stage)
                val job = service.finished(expected)
                assertEquals("ready", job.stage, job.error)
                assertTrue(expected in job.result!!.warnings)
                assertEquals(200.0, job.result!!.recipes.single().ingredients.single().qty)
                val source = assertNotNull(job.source)
                assertEquals(if (input.url.isBlank()) "" else url, source.url)
                assertEquals(if (input.url.isBlank()) "device" else "youtube", source.platform)
                assertEquals(input.durationSeconds, source.durationSeconds)
                assertEquals("", source.description)
                assertTrue(source.segments.isEmpty())
                val messages =
                    Json.parseToJsonElement(calls.last()).jsonObject.getValue("messages").jsonArray
                val body = messages.last().jsonObject.getValue("content").jsonPrimitive.content
                assertFalse(body.contains("abcdefghijk"))
                assertTrue(body.contains("Mix flour."))
                if (input.segments.isNotEmpty()) assertTrue(body.contains("1200"))
            }
            assertEquals(3, calls.size)
            transaction {
                for (row in VideoImportJobs.selectAll()) {
                    val stored =
                        Json.decodeFromString<StoredVideoImport>(row[VideoImportJobs.payload])
                    assertNull(stored.request.pastedText)
                    assertTrue(stored.request.segments.isEmpty())
                }
            }
        }

    @Test
    fun rejectsInvalidEvidenceBeforeCreatingOrChargingAnImport() = withService { service, calls ->
        suspend fun reject(input: VideoImportRequestDto, expected: String) {
            assertEquals(
                expected,
                assertFailsWith<VideoImportFailure> { service.create("alice", input) }.code,
            )
            assertNull(service.get("alice", input.requestId))
        }
        reject(request.copy(url = url, pastedText = null), "source_required")
        reject(request.copy(pastedText = " \n"), "source_required")
        reject(segments.copy(durationSeconds = null), "duration_unavailable")
        for (invalid in listOf(0.0, -0.5, Double.NaN, Double.POSITIVE_INFINITY)) reject(
            segments.copy(durationSeconds = invalid),
            "duration_unavailable",
        )
        reject(segments.copy(durationSeconds = 1200.1), "video_too_long")
        for (segment in
            listOf(
                speech.copy(offsetMs = -1),
                speech.copy(offsetMs = 1201),
                speech.copy(kind = "metadata"),
                speech.copy(text = "\n "),
            )) reject(segments.copy(segments = listOf(segment)), "invalid_segment")
        reject(segments.copy(pastedText = "x".repeat(99_999)), "source_too_large")
        reject(segments.copy(segments = List(2001) { speech }), "source_too_large")
        for (link in listOf("https://example.com/", "https://broken url", "https:/invalid")) {
            assertFailsWith<IllegalArgumentException> {
                service.create("alice", request.copy(url = link))
            }
        }
        assertEquals(0L, transaction { VideoImportJobs.selectAll().count() })
        assertTrue(calls.isEmpty())
    }

    private fun Application.installVideoRoutes(service: VideoImportService, http: HttpClient) {
        configureSerialization()
        val config = ServerAuthConfig(ServerAuthMode.Disabled, null, 3600, false, null)
        val auth =
            AuthService(
                config,
                AuthSessionDao(config),
                OidcClient(config, http),
                OidcBearerJwtVerifier(config, HttpOidcJwtMetadataClient(http)),
                ExternalJwtAuthenticator(config, HttpExternalJwksClient(http)),
            )
        routing { videoImportRoutes(service, auth) }
    }

    private fun withGateway(beforeToken: suspend () -> Unit, test: suspend (HttpClient) -> Unit) {
        val engine = MockEngine { request ->
            val body =
                when (request.url.encodedPath) {
                    "/v1/ai/service-token" -> {
                        beforeToken()
                        Json.encodeToString(
                            RemoteAiServiceTokenResponseDto(
                                "token",
                                expiresAt = "2099-01-01T00:00:00Z",
                                scope = "ai:features",
                            )
                        )
                    }
                    "/v1/ai/v1/video/source" -> {
                        val payload =
                            Json.decodeFromString<VideoGatewayRequestDto>(
                                (request.body as TextContent).text
                            )
                        assertEquals("status", payload.action)
                        """{"enabled":true,"acceptsDeviceEvidence":true}"""
                    }
                    else -> error("Unexpected provider call")
                }
            respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        HttpClient(engine) { install(ContentNegotiation) { json() } }
            .use { http ->
                val gateway =
                    RemoteAiGatewayClient(
                        http,
                        RemoteAiGatewayConfig("https://gateway.test", "gateway"),
                        ExternalJwtAuthConfig(
                            "tenant",
                            "issuer",
                            "audience",
                            "https://issuer.test/keys",
                            "origin",
                        ),
                    )
                withService(gateway = gateway) { service, calls ->
                    testApplication {
                        application { installVideoRoutes(service, http) }
                        test(client)
                        assertTrue(calls.isEmpty())
                        assertEquals(0L, transaction { VideoImportJobs.selectAll().count() })
                    }
                }
            }
    }

    private suspend fun HttpClient.checkUnavailable() {
        val response = get("/api/recipe-video-imports/capabilities")
        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
        assertEquals(
            "gateway_unavailable",
            Json.decodeFromString<VideoImportErrorDto>(response.bodyAsText()).code,
        )
    }

    private suspend fun HttpClient.checkRecovery() {
        val response = get("/api/recipe-video-imports/capabilities")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(Json.decodeFromString<VideoImportCapabilitiesDto>(response.bodyAsText()).enabled)
    }

    @Test
    fun stalledTokenExchangeReleasesCapabilityRequestsAndPermitsRecovery() {
        val started = CompletableDeferred<Unit>()
        val healthy = CompletableDeferred<Unit>()
        withGateway(
            beforeToken = {
                started.complete(Unit)
                healthy.await()
            }
        ) { client ->
            try {
                withTimeout(12_000) {
                    val first = async { client.checkUnavailable() }
                    started.await()
                    val second = async { client.checkUnavailable() }
                    val third = async { client.checkUnavailable() }
                    awaitAll(first, second, third)
                }
            } finally {
                healthy.complete(Unit)
            }
            client.checkRecovery()
        }
    }

    @Test
    fun tokenConnectionFailureReturnsUnavailableAndPermitsRecovery() {
        val disconnected = AtomicBoolean(true)
        withGateway(
            beforeToken = {
                if (disconnected.getAndSet(false)) throw IOException("Token server disconnected")
            }
        ) { client ->
            client.checkUnavailable()
            client.checkRecovery()
        }
    }

    @Test
    fun linkWithoutEvidenceReturnsBadRequest() = withService { service, _ ->
        testApplication {
            HttpClient(MockEngine { error("unexpected provider call") }).use { http ->
                application { installVideoRoutes(service, http) }
                val response =
                    client.post("/api/recipe-video-imports") {
                        contentType(ContentType.Application.Json)
                        setBody(
                            Json.encodeToString(
                                VideoImportRequestDto("invalid-input", VideoImportTest.url)
                            )
                        )
                    }
                assertEquals(HttpStatusCode.BadRequest, response.status)
                assertEquals(
                    "source_required",
                    Json.decodeFromString<VideoImportErrorDto>(response.bodyAsText()).code,
                )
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
    fun persistsDraftsIsolatesOwnersAndDoesNotRepeatPaidWork() = withService { service, calls ->
        service.create("alice", segments)
        assertEquals("ready", service.finished(segments.requestId).stage)
        assertNull(service.get("bob", segments.requestId))
        assertEquals("ready", service.create("alice", segments).stage)
        assertFailsWith<VideoImportFailure> { service.create("bob", segments) }
        assertFailsWith<VideoImportFailure> {
            service.create("alice", segments.copy(segments = listOf(speech)))
        }
        assertEquals(1, calls.size)
    }

    private fun insertLegacyJob(id: String, stage: String, text: String?) {
        val legacyRequest =
            """{"requestId":"$id","url":"$url","language":"en","pastedText":${JsonPrimitive(text)}}"""
        val hash =
            java.security.MessageDigest.getInstance("SHA-256")
                .digest(legacyRequest.toByteArray())
                .joinToString("") { "%02x".format(it) }
        val now = System.currentTimeMillis()
        transaction {
            VideoImportJobs.insert {
                it[VideoImportJobs.id] = id
                it[owner] = "alice"
                it[created] = now
                it[expires] = now + 86_400_000
                it[payload] =
                    """{"owner":"alice","created":$now,"request":$legacyRequest,"job":{"id":"$id","stage":"$stage"},"providerJob":"old-id","submitted":true,"fingerprint":"$hash"}"""
            }
        }
    }

    @Test
    fun legacyJobsKeepTheirRequestIdsAndNeverResumeMediaProcessing() =
        withService(
            beforeStart = {
                insertLegacyJob("prior-social", "ready", null)
                insertLegacyJob("prior-text", "ready", request.pastedText)
                insertLegacyJob("prior-pending", "transcribing", null)
                insertLegacyJob("prior-paid", "extracting", request.pastedText)
            }
        ) { service, calls ->
            assertEquals(
                "ready",
                service.create("alice", VideoImportRequestDto("prior-social", url)).stage,
            )
            val prior = request.copy(requestId = "prior-text", url = url)
            assertEquals("ready", service.create("alice", prior).stage)
            assertFailsWith<VideoImportFailure> {
                service.create("alice", prior.copy(language = "fr"))
            }
            assertEquals("source_required", service.finished("prior-pending").error)
            assertEquals("provider_outcome_unknown", service.finished("prior-paid").error)
            assertTrue(calls.isEmpty())
        }

    @Test
    fun limitsConcurrency() {
        val release = CompletableDeferred<Unit>()
        withService(beforeResponse = { release.await() }) { service, _ ->
            service.create("alice", request)
            service.create("bob", request.copy(requestId = "concurrent-two"))
            assertEquals(
                "concurrency_limit",
                assertFailsWith<VideoImportFailure> {
                        service.create("alice", request.copy(requestId = "concurrent-three"))
                    }
                    .code,
            )
            release.complete(Unit)
            assertEquals("ready", service.finished(request.requestId).stage)
        }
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

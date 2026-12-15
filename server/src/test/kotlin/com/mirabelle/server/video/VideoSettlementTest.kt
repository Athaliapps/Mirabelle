package com.mirabelle.server.video

import com.mirabelle.server.ai.RemoteAiGatewayClient
import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.server.auth.ExternalJwtAuthConfig
import com.mirabelle.server.auth.RemoteAiGatewayConfig
import com.mirabelle.shared.dto.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.*
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import java.io.IOException
import java.nio.file.Files
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class VideoSettlementTest {
    @Test
    fun lostSuccessReplyRecoversValidatedDraftAfterRestart() =
        checkRecovery("success", "ready", null)

    @Test
    fun refundedReservationCannotExposeDraftAfterRestart() =
        checkRecovery("success", "failed", "previously_failed")

    @Test fun lostFailureReplyRetriesOnlyTheRefund() = checkRecovery("failure", "failed", null)

    private fun checkRecovery(outcome: String, expectedStage: String, terminalError: String?) =
        runBlocking {
            val database = Files.createTempFile("video-settlement", ".db")
            Database.connect("jdbc:sqlite:$database", driver = "org.sqlite.JDBC")
            transaction { SchemaUtils.create(VideoImportJobs) }
            val firstFinish = CompletableDeferred<Unit>()
            val secondFinish = CompletableDeferred<Unit>()
            val settleIntents = CopyOnWriteArrayList<String>()
            val extractions = AtomicInteger()
            val begins = AtomicInteger()
            val draft =
                VideoRecipeDraftDto(
                    name = "Flatbread",
                    ingredients = listOf(VideoIngredientDto("flour", 200.0, "g")),
                    steps = listOf("Mix flour."),
                    evidence =
                        listOf(
                            VideoEvidenceDto("ingredients.0", "200 g flour."),
                            VideoEvidenceDto("ingredients.0.qty", "200 g flour."),
                            VideoEvidenceDto("steps.0", "Mix flour."),
                        ),
                )
            val engine = MockEngine { request ->
                var status = HttpStatusCode.OK
                val body =
                    when (request.url.encodedPath) {
                        "/v1/ai/service-token" ->
                            Json.encodeToString(
                                RemoteAiServiceTokenResponseDto(
                                    "token",
                                    expiresAt = "2099-01-01T00:00:00Z",
                                    scope = "ai:features",
                                )
                            )
                        "/v1/ai/v1/completions" -> {
                            assertFalse((request.body as TextContent).text.contains("abcdefghijk"))
                            extractions.incrementAndGet()
                            val result =
                                VideoExtractionDto(
                                    if (outcome == "success") listOf(draft) else emptyList()
                                )
                            Json.encodeToString(
                                RemoteAiCompletionResponseDto(
                                    Json.encodeToString(result),
                                    RemoteAiQuotaDto(10, 1, 9, "", ""),
                                )
                            )
                        }
                        "/v1/ai/v1/video/source" -> {
                            val input =
                                Json.decodeFromString<VideoGatewayRequestDto>(
                                    (request.body as TextContent).text
                                )
                            when (input.action) {
                                "status" -> """{"enabled":true,"acceptsDeviceEvidence":true}"""
                                "begin" -> {
                                    assertEquals("", input.url)
                                    begins.incrementAndGet()
                                    "{}"
                                }
                                "finish" -> {
                                    settleIntents.add(requireNotNull(input.outcome))
                                    if (settleIntents.size == 1) {
                                        firstFinish.complete(Unit)
                                        throw IOException("Reply lost")
                                    }
                                    secondFinish.complete(Unit)
                                    if (terminalError == null) "{}"
                                    else {
                                        status = HttpStatusCode.Conflict
                                        Json.encodeToString(VideoImportErrorDto(terminalError))
                                    }
                                }
                                else -> error("Unexpected source action ${input.action}")
                            }
                        }
                        else -> error("Unexpected gateway route ${request.url.encodedPath}")
                    }
                respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
            }
            val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val secondScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            HttpClient(engine) { install(ContentNegotiation) { json() } }
                .use { client ->
                    val gateway =
                        RemoteAiGatewayClient(
                            client,
                            RemoteAiGatewayConfig("https://gateway.test", "gateway"),
                            ExternalJwtAuthConfig(
                                "tenant",
                                "issuer",
                                "audience",
                                "https://issuer.test/keys",
                                "origin",
                            ),
                        )
                    val ai = WineAiEnrichmentService(client, apiKey = null, remoteGateway = gateway)
                    val clock = Clock.fixed(Instant.parse("2026-10-16T12:00:00Z"), ZoneOffset.UTC)
                    val request =
                        VideoImportRequestDto(
                            "lost-reply-123",
                            VideoImportTest.url,
                            pastedText = "200 g flour. Mix flour.",
                        )
                    try {
                        val first = VideoImportService(ai, gateway, firstScope, true, clock)
                        first.create("alice", request)
                        withTimeout(5000) { firstFinish.await() }
                        firstScope.coroutineContext.job.cancelAndJoin()
                        transaction {
                            VideoImportJobs.insert {
                                it[id] = "unreadable-job"
                                it[owner] = "alice"
                                it[created] = clock.millis()
                                it[expires] = clock.millis() + 86_400_000
                                it[payload] = "{"
                            }
                        }
                        val restarted =
                            VideoImportService(
                                ai,
                                gateway,
                                secondScope,
                                true,
                                Clock.offset(clock, Duration.ofMinutes(12)),
                            )
                        withTimeout(5000) {
                            secondFinish.await()
                            while (
                                restarted.get("alice", request.requestId)?.stage != expectedStage
                            ) delay(10)
                        }
                        val job = assertNotNull(restarted.get("alice", request.requestId))
                        if (expectedStage == "ready")
                            assertEquals(draft.name, job.result?.recipes?.single()?.name)
                        else {
                            assertNull(job.result)
                            assertEquals(terminalError ?: "insufficient_content", job.error)
                        }
                        assertEquals(listOf(outcome, outcome), settleIntents.toList())
                        assertEquals(1, begins.get())
                        assertEquals(1, extractions.get())
                        assertNull(restarted.get("bob", request.requestId))
                        val fresh =
                            restarted.create("alice", request.copy(requestId = "fresh-import-123"))
                        assertEquals("queued", fresh.stage)
                    } finally {
                        firstScope.coroutineContext.job.cancelAndJoin()
                        secondScope.coroutineContext.job.cancelAndJoin()
                        Files.deleteIfExists(database)
                    }
                }
        }
}

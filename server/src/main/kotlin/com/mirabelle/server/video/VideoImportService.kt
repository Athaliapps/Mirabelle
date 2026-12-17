package com.mirabelle.server.video

import com.mirabelle.server.ai.RemoteAiGatewayClient
import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.shared.dto.*
import java.sql.SQLException
import java.time.Clock
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory

object VideoImportJobs : Table("video_import_jobs") {
    val id = varchar("id", 100)
    val owner = text("owner")
    val created = long("created_ms")
    val expires = long("expires_ms")
    val payload = text("payload")
    override val primaryKey = PrimaryKey(id)
}

@Serializable
internal data class StoredVideoImport(
    val owner: String,
    val request: VideoImportRequestDto,
    val created: Long,
    val job: VideoImportJobDto,
    val fingerprint: String = "",
    val settlementPending: Boolean = false,
) {
    fun visibleJob(): VideoImportJobDto =
        if (settlementPending && job.stage == "ready") job.copy(stage = "extracting", result = null)
        else job
}

class VideoImportService(
    private val ai: WineAiEnrichmentService,
    private val remote: RemoteAiGatewayClient?,
    private val scope: CoroutineScope,
    private val enabled: Boolean,
    private val clock: Clock = Clock.systemUTC(),
    private val maxDurationSeconds: Int = 1200,
) {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
    private val mutex = Mutex()
    private val running = mutableSetOf<String>()
    private val logger = LoggerFactory.getLogger(VideoImportService::class.java)

    init {
        scope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    mutex.withLock {
                        cleanup()
                        jobs()
                            .filter {
                                it.settlementPending || (enabled && it.job.stage !in terminal)
                            }
                            .forEach { launchJob(it.job.id) }
                    }
                } catch (e: SQLException) {
                    logger.warn("event=video_import_scan outcome=database_unavailable")
                }
                delay(30_000)
            }
        }
    }

    suspend fun capabilities(): VideoImportCapabilitiesDto {
        if (!enabled || ai.readinessCheck().status != "ok")
            return VideoImportCapabilitiesDto(reason = "not_configured")
        if (remote == null)
            return VideoImportCapabilitiesDto(
                enabled = true,
                maxDurationSeconds = maxDurationSeconds,
                acceptsDeviceEvidence = true,
            )
        val status =
            json.decodeFromString<VideoImportCapabilitiesDto>(
                remote.videoRequest(VideoGatewayRequestDto("", "capabilities", "status"))
            )
        return if (status.acceptsDeviceEvidence) status
        else VideoImportCapabilitiesDto(reason = status.reason ?: "not_configured")
    }

    private fun fingerprint(request: VideoImportRequestDto): String {
        val fields = json.encodeToJsonElement(request).jsonObject
        // Keep the original hash for requests made before device evidence was available.
        val encoded =
            if (request.segments.isEmpty() && request.durationSeconds == null)
                JsonObject(fields - "segments" - "durationSeconds")
            else fields
        return java.security.MessageDigest.getInstance("SHA-256")
            .digest(encoded.toString().toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    suspend fun create(owner: String, input: VideoImportRequestDto): VideoImportJobDto =
        mutex.withLock {
            val request = input.validated(maxDurationSeconds)
            val fingerprint = fingerprint(request)
            cleanup()
            val existing = read(input.requestId)
            if (existing != null) {
                if (existing.owner != owner || existing.fingerprint != fingerprint)
                    throw VideoImportFailure("request_conflict")
                return@withLock existing.visibleJob()
            }
            request.requireEvidence()
            if (!capabilities().enabled) throw VideoImportFailure("not_configured")
            val active = jobs().count { it.job.stage !in terminal }
            if (active >= 2) throw VideoImportFailure("concurrency_limit")
            val now = clock.millis()
            val stored =
                StoredVideoImport(
                    owner,
                    request,
                    now,
                    VideoImportJobDto(input.requestId, "queued"),
                    fingerprint = fingerprint,
                )
            transaction {
                VideoImportJobs.insert {
                    it[id] = input.requestId
                    it[VideoImportJobs.owner] = owner
                    it[created] = now
                    it[expires] = now + 86_400_000
                    it[payload] = json.encodeToString(stored)
                }
            }
            launchJob(input.requestId)
            stored.job
        }

    fun get(owner: String, id: String): VideoImportJobDto? =
        read(id)
            ?.takeIf { it.owner == owner && clock.millis() < it.created + 86_400_000 }
            ?.visibleJob()

    private fun jobs(): List<StoredVideoImport> = transaction {
        VideoImportJobs.select(VideoImportJobs.payload).mapNotNull {
            try {
                json.decodeFromString<StoredVideoImport>(it[VideoImportJobs.payload])
            } catch (e: SerializationException) {
                logger.warn("event=video_import_scan outcome=unreadable_job")
                null
            }
        }
    }

    private fun read(id: String): StoredVideoImport? = transaction {
        VideoImportJobs.selectAll()
            .where { VideoImportJobs.id eq id }
            .singleOrNull()
            ?.let { json.decodeFromString<StoredVideoImport>(it[VideoImportJobs.payload]) }
    }

    private fun write(value: StoredVideoImport) {
        transaction {
            VideoImportJobs.update({
                (VideoImportJobs.id eq value.job.id) and
                    (VideoImportJobs.created eq value.created) and
                    (VideoImportJobs.owner eq value.owner)
            }) {
                it[payload] = json.encodeToString(value)
            }
        }
    }

    private fun cleanup() {
        transaction { VideoImportJobs.deleteWhere { expires lessEq clock.millis() } }
    }

    private fun launchJob(id: String) {
        if (!running.add(id)) return
        scope.launch(Dispatchers.IO) {
            try {
                process(id)
            } finally {
                mutex.withLock { running.remove(id) }
            }
        }
    }

    private suspend fun process(id: String) {
        var stored = read(id) ?: return
        if (stored.settlementPending) {
            settle(stored)
            return
        }
        val finalJob =
            try {
                val remaining = stored.created + 600_000 - clock.millis()
                if (remaining <= 0) throw VideoImportFailure("deadline_exceeded")
                withTimeout(remaining) {
                    if (stored.job.stage == "extracting" && remote == null)
                        throw VideoImportFailure("provider_outcome_unknown")
                    val request = stored.request
                    request.requireEvidence()
                    if (stored.job.stage != "extracting")
                        remote?.videoRequest(VideoGatewayRequestDto("", id, "begin"))
                    val source =
                        VideoSourceDto(
                            request.url,
                            VideoUrls.platform(request.url),
                            description = request.pastedText.orEmpty(),
                            durationSeconds = request.durationSeconds,
                            segments = request.segments,
                        )
                    stored =
                        stored.copy(
                            job =
                                stored.job.copy(
                                    stage = "extracting",
                                    source = source.copy(description = "", segments = emptyList()),
                                )
                        )
                    write(stored)
                    val result = ai.extractVideoRecipe(source, stored.request.language, id)
                    if (result.recipes.isEmpty()) throw VideoImportFailure("insufficient_content")
                    stored.job.copy(stage = "ready", result = result)
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                stored.job.copy(stage = "failed", error = "deadline_exceeded")
            } catch (e: Exception) {
                stored.job.copy(
                    stage = "failed",
                    error = (e as? VideoImportFailure)?.code ?: "extraction_failed",
                )
            }
        val finished =
            stored.copy(
                request = stored.request.copy(pastedText = null, segments = emptyList()),
                job = finalJob,
                settlementPending = remote != null,
            )
        write(finished)
        if (finished.settlementPending) settle(finished)
    }

    private suspend fun settle(stored: StoredVideoImport) {
        val gateway = remote ?: return
        val job = stored.job
        val outcome = if (job.stage == "ready") "success" else "failure"
        val settled =
            try {
                gateway.videoRequest(
                    VideoGatewayRequestDto("", job.id, "finish", outcome = outcome)
                )
                job
            } catch (e: CancellationException) {
                throw e
            } catch (e: VideoImportFailure) {
                if (
                    e.code !in
                        setOf("previously_failed", "already_succeeded", "not_found", "expired")
                )
                    return
                if (job.stage == "failed" && e.code != "already_succeeded") job
                else job.copy(stage = "failed", result = null, error = e.code)
            } catch (e: Exception) {
                // Retry the stored outcome on the next scan after a lost reply.
                return
            }
        write(stored.copy(job = settled, settlementPending = false))
        logger.info("event=video_import_settlement id={} stage={}", job.id, settled.stage)
    }

    companion object {
        private val terminal = setOf("ready", "failed")
    }
}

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
import kotlinx.serialization.json.Json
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
    val source: VideoSourceDto? = null,
    val providerJob: String? = null,
    val submitted: Boolean = false,
    val fingerprint: String = "",
    val metadataSubmitted: Boolean = false,
    val settlementPending: Boolean = false,
) {
    fun visibleJob(): VideoImportJobDto =
        if (settlementPending && job.stage == "ready") job.copy(stage = "extracting", result = null)
        else job
}

class VideoImportService(
    private val provider: VideoSourceProvider?,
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
        if (remote != null)
            return json.decodeFromString(
                remote.videoRequest(VideoGatewayRequestDto("", "capabilities", "status"))
            )
        return VideoImportCapabilitiesDto(
            provider != null,
            if (provider == null) "not_configured" else null,
            maxDurationSeconds,
        )
    }

    suspend fun create(owner: String, input: VideoImportRequestDto): VideoImportJobDto =
        mutex.withLock {
            if (!capabilities().enabled) throw VideoImportFailure("not_configured")
            require(input.requestId.matches(Regex("[A-Za-z0-9_-]{8,80}"))) { "invalid_request_id" }
            require(input.language.matches(Regex("[a-zA-Z-]{2,16}"))) { "invalid_language" }
            val url = VideoUrls.normalize(input.url)
            val request = input.copy(url = url)
            val fingerprint =
                java.security.MessageDigest.getInstance("SHA-256")
                    .digest(json.encodeToString(request).toByteArray())
                    .joinToString("") { "%02x".format(it) }
            require(input.pastedText == null || input.pastedText!!.length in 1..100_000) {
                "source_too_large"
            }
            cleanup()
            val existing = read(input.requestId)
            if (existing != null) {
                if (existing.owner != owner || existing.fingerprint != fingerprint)
                    throw VideoImportFailure("request_conflict")
                return@withLock existing.visibleJob()
            }
            val active = jobs().count { it.job.stage !in terminal }
            if (active >= 2) throw VideoImportFailure("concurrency_limit")
            val now = clock.millis()
            val stored =
                StoredVideoImport(
                    owner,
                    request,
                    now,
                    VideoImportJobDto(input.requestId, "fetching"),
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
                    if (stored.source == null) {
                        if (
                            stored.request.pastedText == null &&
                                remote == null &&
                                stored.metadataSubmitted
                        )
                            throw VideoImportFailure("provider_outcome_unknown")
                        stored = stored.copy(metadataSubmitted = true)
                        write(stored)
                        if (stored.request.pastedText != null)
                            remote?.videoRequest(
                                VideoGatewayRequestDto("", id, "begin", stored.request.url)
                            )
                        val source =
                            if (stored.request.pastedText != null)
                                VideoSourceDto(
                                    stored.request.url,
                                    VideoUrls.platform(stored.request.url),
                                    description = stored.request.pastedText!!,
                                )
                            else providerOrRemoteMetadata(stored.request.url, id)
                        if (source.description.length + source.title.length > 100_000)
                            throw VideoImportFailure("source_too_large")
                        if (
                            stored.request.pastedText == null &&
                                (if (source.durationSeconds == null)
                                    source.platform !in setOf("instagram", "tiktok")
                                else
                                    !source.durationSeconds!!.isFinite() ||
                                        source.durationSeconds!! <= 0)
                        )
                            throw VideoImportFailure("duration_unavailable")
                        if ((source.durationSeconds ?: 0.0) > maxDurationSeconds)
                            throw VideoImportFailure("video_too_long")
                        stored =
                            stored.copy(
                                source = source,
                                job =
                                    stored.job.copy(
                                        stage =
                                            if (descriptionSufficient(source)) "extracting"
                                            else "transcribing",
                                        source =
                                            source.copy(description = "", segments = emptyList()),
                                    ),
                            )
                        write(stored)
                    }
                    if (
                        stored.job.stage != "extracting" &&
                            stored.request.pastedText == null &&
                            !descriptionSufficient(stored.source!!)
                    ) {
                        if (stored.submitted && stored.providerJob == null && remote == null)
                            throw VideoImportFailure("provider_outcome_unknown")
                        stored = stored.copy(submitted = true)
                        write(stored)
                        try {
                            var transcript =
                                providerOrRemoteTranscript(
                                    stored.source!!.url,
                                    id,
                                    stored.providerJob,
                                )
                            while (transcript.pending) {
                                stored = stored.copy(providerJob = transcript.jobId)
                                write(stored)
                                delay(3000)
                                transcript =
                                    providerOrRemoteTranscript(
                                        stored.source!!.url,
                                        id,
                                        stored.providerJob,
                                    )
                            }
                            stored =
                                stored.copy(
                                    source =
                                        stored.source!!.copy(
                                            segments = transcript.segments,
                                            language = transcript.language,
                                        )
                                )
                        } catch (e: VideoImportFailure) {
                            if (
                                e.code != "transcript_unavailable" ||
                                    stored.source!!.description.isBlank()
                            )
                                throw e
                        }
                    }
                    val source = stored.source!!
                    if (
                        source.description.length + source.segments.sumOf { it.text.length } >
                            100_000
                    )
                        throw VideoImportFailure("source_too_large")
                    if (source.segments.any { (it.offsetMs ?: 0) > maxDurationSeconds * 1000L })
                        throw VideoImportFailure("video_too_long")
                    if (source.description.isBlank() && source.segments.all { it.text.isBlank() })
                        throw VideoImportFailure("insufficient_content")
                    stored = stored.copy(job = stored.job.copy(stage = "extracting"))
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
                source = null,
                request = stored.request.copy(pastedText = null),
                job = finalJob,
                settlementPending = remote != null,
            )
        write(finished)
        if (finished.settlementPending) settle(finished)
    }

    private fun descriptionSufficient(source: VideoSourceDto): Boolean =
        source.platform in setOf("instagram", "tiktok") &&
            source.descriptionRecipeComplete &&
            source.description.isNotBlank()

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

    private suspend fun providerOrRemoteMetadata(url: String, id: String): VideoSourceDto =
        if (remote != null)
            json.decodeFromString(
                remote.videoRequest(VideoGatewayRequestDto("", id, "metadata", url))
            )
        else requireNotNull(provider).metadata(url, id)

    private suspend fun providerOrRemoteTranscript(
        url: String,
        id: String,
        job: String?,
    ): VideoTranscriptResultDto =
        if (remote != null)
            json.decodeFromString(
                remote.videoRequest(VideoGatewayRequestDto("", id, "transcript", url, job))
            )
        else requireNotNull(provider).transcript(url, id, job)

    companion object {
        private val terminal = setOf("ready", "failed")
    }
}

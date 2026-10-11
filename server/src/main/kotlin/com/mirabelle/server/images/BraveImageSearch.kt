package com.mirabelle.server.images

import com.mirabelle.shared.dto.*
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

object ImageSearchMonths : Table("image_search_months") {
    val period = varchar("period", 7)
    val usedMicros = long("used_micros")
    override val primaryKey = PrimaryKey(period)
}

object ImageSearchRequests : Table("image_search_requests") {
    val id = varchar("id", 64)
    val tenant = varchar("tenant", 64)
    val period = varchar("period", 7)
    val createdAt = long("created_at")
    val fingerprint = varchar("fingerprint", 64)
    val failed = bool("failed")
    override val primaryKey = PrimaryKey(id)

    init {
        index(false, tenant, createdAt)
        index(false, period)
    }
}

class ImageSearchFailure(val code: String, val status: Int = 503) : RuntimeException(code)

class BraveImageSearch(
    private val database: Database? = null,
    private val apiKey: String = System.getenv("MIRABELLE_BRAVE_SEARCH_API_KEY").orEmpty(),
    private val capMicros: Long =
        System.getenv("MIRABELLE_IMAGE_SEARCH_MONTHLY_CAP_MICROS")?.toLongOrNull() ?: 5_000_000L,
    private val storageAllowed: Boolean =
        System.getenv("MIRABELLE_BRAVE_STORAGE_RIGHTS_CONFIRMED") == "true",
    private val clock: Clock = Clock.systemUTC(),
    private val fetch: (String, String) -> String = ::fetchBraveImages,
    private val rowLocks: Boolean = true,
) {
    private data class Cached(
        val fingerprint: String,
        val expires: Long,
        val results: ImageSearchResultsDto,
    )

    private val cache = linkedMapOf<String, Cached>()
    private val lock = Any()

    init {
        require(capMicros >= 0)
    }

    private fun period() = clock.instant().atZone(ZoneOffset.UTC).toString().take(7)

    fun status(): ImageSearchStatusDto =
        transaction(database) {
            val month = period()
            val used =
                ImageSearchMonths.selectAll()
                    .where { ImageSearchMonths.period eq month }
                    .singleOrNull()
                    ?.get(ImageSearchMonths.usedMicros) ?: 0L
            val reason =
                when {
                    apiKey.isBlank() -> "not_configured"
                    !storageAllowed -> "storage_rights_required"
                    capMicros == 0L -> "disabled"
                    used + COST > capMicros -> "budget_exhausted"
                    else -> null
                }
            ImageSearchStatusDto(
                reason == null,
                reason,
                capMicros,
                used,
                ImageSearchRequests.selectAll()
                    .where {
                        (ImageSearchRequests.period eq month) and
                            (ImageSearchRequests.failed eq true)
                    }
                    .count(),
                month,
            )
        }

    suspend fun search(tenant: String, input: ImageSearchRequestDto): ImageSearchResultsDto =
        withContext(Dispatchers.IO) {
            if (
                !input.requestId.matches(Regex("[A-Za-z0-9._:-]{8,96}")) ||
                    input.query.isBlank() ||
                    input.query.length > 400 ||
                    input.query.trim().split(Regex("\\s+")).size > 50 ||
                    input.language !in setOf("en", "fr")
            )
                throw ImageSearchFailure("invalid_request", 400)
            val key = hash("$tenant:${input.requestId}")
            val fingerprint = hash("${input.language}:${input.query.trim()}")
            synchronized(lock) {
                cache.entries.removeIf { it.value.expires <= clock.millis() }
                cache[key]?.let {
                    if (it.fingerprint != fingerprint)
                        throw ImageSearchFailure("request_conflict", 409)
                    return@withContext it.results
                }
                reserve(tenant, key, fingerprint)
            }
            try {
                val query =
                    "q=" +
                        URLEncoder.encode(input.query.trim(), "UTF-8") +
                        "&search_lang=${input.language}&country=ALL&safesearch=strict&count=12"
                val results = parseBraveImages(fetch(apiKey, query))
                synchronized(lock) {
                    if (cache.size >= 1000) cache.remove(cache.keys.first())
                    cache[key] = Cached(fingerprint, clock.millis() + 1_800_000, results)
                }
                results
            } catch (failure: Exception) {
                transaction(database) {
                    ImageSearchRequests.update({ ImageSearchRequests.id eq key }) {
                        it[failed] = true
                    }
                }
                throw ImageSearchFailure("provider_unavailable", 502)
            }
        }

    private fun reserve(tenant: String, key: String, fingerprint: String) =
        transaction(database) {
            if (apiKey.isBlank() || !storageAllowed || capMicros == 0L)
                throw ImageSearchFailure("not_configured")
            val month = period()
            ImageSearchMonths.insertIgnore {
                it[period] = month
                it[usedMicros] = 0L
            }
            val query = ImageSearchMonths.selectAll().where { ImageSearchMonths.period eq month }
            val row = (if (rowLocks) query.forUpdate() else query).single()
            if (ImageSearchRequests.selectAll().where { ImageSearchRequests.id eq key }.any())
                throw ImageSearchFailure("request_already_used", 409)
            val used = row[ImageSearchMonths.usedMicros]
            if (used + COST > capMicros) throw ImageSearchFailure("budget_exhausted", 429)
            if (
                ImageSearchRequests.selectAll()
                    .where {
                        (ImageSearchRequests.tenant eq tenant) and
                            (ImageSearchRequests.createdAt greater (clock.millis() - 60_000))
                    }
                    .count() >= 10
            )
                throw ImageSearchFailure("rate_limited", 429)
            ImageSearchRequests.insert {
                it[id] = key
                it[ImageSearchRequests.tenant] = tenant
                it[period] = month
                it[createdAt] = clock.millis()
                it[ImageSearchRequests.fingerprint] = fingerprint
                it[failed] = false
            }
            ImageSearchMonths.update({ ImageSearchMonths.period eq month }) {
                it[usedMicros] = used + COST
            }
        }

    companion object {
        const val COST = 5_000L
    }
}

private fun hash(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") {
        "%02x".format(it)
    }

internal fun parseBraveImages(body: String): ImageSearchResultsDto {
    val json = Json.parseToJsonElement(body).jsonObject
    val results =
        (json["results"] as? JsonArray)
            .orEmpty()
            .mapNotNull { element ->
                val item = element as? JsonObject ?: return@mapNotNull null
                fun JsonObject.text(name: String) = (get(name) as? JsonPrimitive)?.contentOrNull
                fun publicUrl(value: String?): String? =
                    value
                        ?.takeIf { it.length <= 4096 }
                        ?.takeIf {
                            runCatching {
                                    val uri = URI(it)
                                    uri.scheme in setOf("https", "http") &&
                                        uri.host != null &&
                                        uri.userInfo == null
                                }
                                .getOrDefault(false)
                        }
                val page = publicUrl(item.text("url")) ?: return@mapNotNull null
                val image =
                    publicUrl((item["properties"] as? JsonObject)?.text("url"))
                        ?: return@mapNotNull null
                val thumb = publicUrl((item["thumbnail"] as? JsonObject)?.text("src")) ?: image
                ImageSearchHitDto(item.text("title").orEmpty().take(200), page, image, thumb)
            }
            .distinctBy { it.imageUrl }
            .take(6)
    return ImageSearchResultsDto(results)
}

private fun fetchBraveImages(apiKey: String, query: String): String {
    val client =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()
    val request =
        HttpRequest.newBuilder(URI("https://api.search.brave.com/res/v1/images/search?$query"))
            .timeout(Duration.ofSeconds(20))
            .header("X-Subscription-Token", apiKey)
            .header("Accept", "application/json")
            .GET()
            .build()
    val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
    return response.body().use { body ->
        if (response.statusCode() != 200) throw ImageSearchFailure("provider_unavailable", 502)
        val bytes = body.readNBytes(2_000_001)
        require(bytes.size <= 2_000_000)
        bytes.toString(Charsets.UTF_8)
    }
}

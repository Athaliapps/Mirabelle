package com.mirabelle.shared.repository

import com.mirabelle.shared.di.configurePlatformNetworking
import com.mirabelle.shared.di.providePlatformHttpClient
import com.mirabelle.shared.dto.VideoTranscriptSegmentDto
import io.ktor.client.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.cookies.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.readBuffer
import kotlinx.coroutines.*
import kotlinx.io.readByteArray

typealias VideoDownload = suspend (append: (ByteArray, Int) -> Unit) -> Unit

data class PublicVideoEvidence(
    val url: String,
    val description: String,
    val seconds: Double? = null,
    val segments: List<VideoTranscriptSegmentDto> = emptyList(),
)

fun interface PublicVideoRepository {
    suspend fun read(
        url: String,
        language: String,
        store: suspend (VideoDownload) -> Unit,
    ): PublicVideoEvidence
}

// Each import uses a new guest session with no Mirabelle credentials.
private fun guestClient() =
    HttpClient(providePlatformHttpClient()) {
        configurePlatformNetworking(this)
        followRedirects = false
        install(HttpCookies)
        install(HttpTimeout) {
            requestTimeoutMillis = 180_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 45_000
        }
    }

class KtorPublicVideoRepository
internal constructor(
    private val watchTranscript: suspend (String) -> String?,
    private val createClient: () -> HttpClient,
) : PublicVideoRepository {
    constructor(
        createClient: () -> HttpClient = ::guestClient
    ) : this(::readWatchTranscript, createClient)

    override suspend fun read(
        url: String,
        language: String,
        store: suspend (VideoDownload) -> Unit,
    ) =
        withContext(Dispatchers.Default) {
            val source = PublicVideoLink.parse(url)
            val client = createClient()
            try {
                val (link, page) = client.readPage(source, language)
                val seconds = page.seconds
                if (seconds != null && (!seconds.isFinite() || seconds <= 0)) unavailable()
                if (seconds != null && seconds > 1200) throw VideoImportException("video_too_long")
                val description = page.description.trim()
                if (description.length > 100_000) throw VideoImportException("source_too_large")
                val segments =
                    if (page.captions.isNotEmpty() && seconds != null) {
                        client.readPublishedText(link, page.captions, seconds)
                    } else emptyList()
                val downloaded =
                    page.movie?.let { movie ->
                        optionalSource {
                            store { append -> client.readMovie(link, movie, append) }
                            true
                        }
                    } == true
                if (
                    !downloaded &&
                        segments.isEmpty() &&
                        !VideoImportRepository.hasRecipeText(description)
                )
                    unavailable()
                PublicVideoEvidence(
                    link.url,
                    description,
                    seconds?.takeIf { segments.isNotEmpty() },
                    segments,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: VideoImportException) {
                throw e
            } catch (_: Exception) {
                ensureActive()
                unavailable()
            } finally {
                client.close()
            }
        }

    private suspend fun HttpClient.readPublishedText(
        link: PublicVideoLink,
        tracks: List<String>,
        seconds: Double,
    ): List<VideoTranscriptSegmentDto> {
        val id = link.id ?: return emptyList()
        if (link.site != VideoSite.YouTube) return emptyList()
        val valid =
            tracks.take(8).filter { raw ->
                val url = optionalSource { secureUrl(raw) }
                url != null &&
                    url.host in VideoSite.YouTube.pageHosts &&
                    url.host != "youtu.be" &&
                    url.encodedPath == "/api/timedtext" &&
                    url.parameters.getAll("v") == listOf(id)
            }
        if (valid.isEmpty()) return emptyList()
        for (raw in valid.take(2)) {
            val result = optionalSource {
                prepareGet(raw) {
                        header("Referer", link.url)
                        timeout { requestTimeoutMillis = 8000 }
                    }
                    .execute { response -> publicCaptions(response.textLimited(), seconds) }
            }
            if (!result.isNullOrEmpty()) return result
        }
        val rendered = withTimeoutOrNull(22000) { watchTranscript(id) } ?: return emptyList()
        return publicCaptions(rendered, seconds)
    }
}

private suspend fun <T> optionalSource(read: suspend () -> T): T? =
    try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (e: VideoImportException) {
        if (e.code != "video_unavailable") throw e
        null
    } catch (_: kotlinx.io.IOException) {
        currentCoroutineContext().ensureActive()
        null
    }

private suspend fun HttpClient.readPage(
    source: PublicVideoLink,
    language: String,
): Pair<PublicVideoLink, PublicVideoPage> {
    var link = source
    var target = link.url
    repeat(5) {
        val id = link.id
        if (link.site == VideoSite.Instagram && id != null) {
            val embed = optionalSource { pageText(link.url + "embed/captioned/") }
            val post = embed?.let { instagramPage(it, id) }
            if (post != null) return link to post
        }
        val html =
            prepareGet(target).execute { response ->
                val location = response.redirect()
                if (location == null) return@execute response.textLimited()
                val next = PublicVideoLink.parse(location)
                if (next.site != link.site || (id != null && id != next.id)) unavailable()
                link = next
                target = location
                null
            }
        if (html != null && id != null) {
            val post =
                when (link.site) {
                    VideoSite.Instagram -> instagramDescription(html, id)
                    VideoSite.TikTok -> tiktokPage(html, id)
                    VideoSite.YouTube -> youtubePage(html, id, language)
                } ?: unavailable()
            return link to post
        }
        if (html != null) unavailable()
    }
    unavailable()
}

private fun HttpResponse.redirect(): String? {
    if (status.value !in setOf(301, 302, 303, 307, 308)) return null
    val target = headers[HttpHeaders.Location] ?: unavailable()
    if (target.startsWith("/") && !target.startsWith("//"))
        return "https://" + request.url.host + target
    return target
}

private suspend fun HttpClient.pageText(url: String): String =
    prepareGet(url).execute { it.textLimited() }

private suspend fun HttpResponse.textLimited(): String {
    if (status != HttpStatusCode.OK) unavailable()
    val bytes = bodyAsChannel().readBuffer(4_000_001L).readByteArray()
    if (bytes.size > 4_000_000) unavailable()
    return bytes.decodeToString()
}

private suspend fun HttpClient.readMovie(
    link: PublicVideoLink,
    movie: String,
    append: (ByteArray, Int) -> Unit,
) {
    var target = movie
    repeat(4) {
        if (!link.site.permitsMedia(secureUrl(target))) unavailable()
        val redirect =
            prepareGet(target) {
                    header("Referer", link.url)
                    header(HttpHeaders.Range, "bytes=0-")
                }
                .execute { response ->
                    response.redirect()
                        ?: run {
                            response.streamVideo(append)
                            null
                        }
                } ?: return
        target = redirect
    }
    unavailable()
}

private const val MAX_MEDIA_BYTES = 100_000_000L

private suspend fun HttpResponse.streamVideo(append: (ByteArray, Int) -> Unit) {
    if (status.value !in setOf(200, 206) || contentType()?.contentType != "video") unavailable()
    val size = contentLength()
    val expected =
        if (status.value == 206) {
            val range = headers[HttpHeaders.ContentRange] ?: unavailable()
            val total = range.substringAfter('/').toLongOrNull() ?: unavailable()
            if (range != "bytes 0-" + (total - 1) + "/$total" || (size != null && total != size))
                unavailable()
            total
        } else size
    if (expected != null && expected > MAX_MEDIA_BYTES)
        throw VideoImportException("source_too_large")
    val buffer = ByteArray(64 * 1024)
    val channel = bodyAsChannel()
    var bytes = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        val count = channel.readAvailable(buffer, 0, buffer.size)
        if (count < 0) break
        if (count == 0) continue
        bytes += count
        if (bytes > MAX_MEDIA_BYTES) throw VideoImportException("source_too_large")
        append(buffer, count)
    }
    if (bytes == 0L || (expected != null && bytes != expected)) unavailable()
}

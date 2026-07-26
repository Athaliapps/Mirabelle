package com.mirabelle.server.network

import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Connection
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

object SafeUrlFetcher {
    private const val maxRedirects = 5
    private const val maxHtmlBytes = 2_097_152

    private val httpClient: HttpClient =
        HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build()

    fun fetchHtmlDocument(url: String, userAgent: String): Document {
        var current = OutboundUrlGuard.validateHttpTarget(url)
        repeat(maxRedirects + 1) { redirectCount ->
            current.ensureHostResolutionUnchanged()
            val response =
                Jsoup.connect(current.uri.toString())
                    .userAgent(userAgent)
                    .timeout(12_000)
                    .followRedirects(false)
                    .maxBodySize(maxHtmlBytes)
                    .execute()
            val next = response.redirectLocation(current.uri)
            if (next != null) {
                require(redirectCount < maxRedirects) { "Too many redirects" }
                current = next
                return@repeat
            }
            if (response.statusCode() !in 200..299) {
                throw IllegalArgumentException("Could not fetch URL")
            }
            return response.parse()
        }
        throw IllegalArgumentException("Too many redirects")
    }

    suspend fun downloadBytes(
        url: String,
        userAgent: String,
        accept: String,
        maxBytes: Long,
    ): DownloadedUrlBytes =
        withContext(Dispatchers.IO) {
            var current = OutboundUrlGuard.validateHttpTarget(url)
            repeat(maxRedirects + 1) { redirectCount ->
                current.ensureHostResolutionUnchanged()
                val request =
                    HttpRequest.newBuilder(current.uri)
                        .GET()
                        .header("User-Agent", userAgent)
                        .header("Accept", accept)
                        .header("Referer", current.uri.origin())
                        .build()
                val response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream())
                val location = response.headers().firstValue("location").orElse(null)
                if (response.statusCode() in 300..399 && !location.isNullOrBlank()) {
                    response.body().close()
                    require(redirectCount < maxRedirects) { "Too many redirects" }
                    current =
                        OutboundUrlGuard.validateHttpTarget(
                            current.uri.resolve(location).toString()
                        )
                    return@repeat
                }
                if (response.statusCode() !in 200..299) {
                    response.body().close()
                    throw IllegalArgumentException("Could not download URL")
                }
                val bytes = response.body().use { body -> body.readAtMost(maxBytes) }
                return@withContext DownloadedUrlBytes(
                    finalUrl = current.uri,
                    contentType = response.headers().firstValue("content-type").orElse(""),
                    bytes = bytes,
                )
            }
            throw IllegalArgumentException("Too many redirects")
        }

    private fun Connection.Response.redirectLocation(current: URI): ValidatedHttpTarget? {
        if (statusCode() !in 300..399) return null
        val rawLocation: String? = headers()["Location"]
        val location = rawLocation?.takeIf(String::isNotBlank) ?: return null
        return OutboundUrlGuard.validateHttpTarget(current.resolve(location).toString())
    }

    private fun URI.origin(): String {
        val portSuffix = if (port == -1) "" else ":$port"
        return "$scheme://$host$portSuffix/"
    }

    private fun java.io.InputStream.readAtMost(maxBytes: Long): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) throw IllegalArgumentException("Downloaded file is too large")
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }
}

data class DownloadedUrlBytes(val finalUrl: URI, val contentType: String, val bytes: ByteArray)

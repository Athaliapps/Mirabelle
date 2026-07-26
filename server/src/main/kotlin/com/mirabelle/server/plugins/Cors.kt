package com.mirabelle.server.plugins

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.cors.routing.*
import java.net.URI

fun Application.configureCors(
    allowedOrigins: String? = System.getenv("MIRABELLE_CORS_ALLOWED_ORIGINS")
) {
    val configuredOrigins = configuredAllowedOrigins(allowedOrigins)
    install(CORS) {
        if (configuredOrigins.isEmpty()) {
            allowOrigins { origin -> origin.isAllowedLocalDevOrigin() }
        } else {
            configuredOrigins.forEach { origin ->
                allowHost(origin.host, schemes = listOf(origin.scheme))
            }
        }
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowCredentials = true
    }
}

private data class CorsOrigin(val scheme: String, val host: String)

private fun configuredAllowedOrigins(allowedOrigins: String?): List<CorsOrigin> =
    allowedOrigins
        ?.split(',')
        ?.mapNotNull { it.trim().takeIf(String::isNotBlank)?.toCorsOrigin() }
        .orEmpty()

private fun String.toCorsOrigin(): CorsOrigin? =
    runCatching {
            val uri = URI(this)
            val scheme = uri.scheme?.takeIf { it == "http" || it == "https" } ?: return null
            val host = uri.host ?: return null
            val hostWithPort = if (uri.port == -1) host else "$host:${uri.port}"
            CorsOrigin(scheme = scheme, host = hostWithPort)
        }
        .getOrNull()

private fun String.isAllowedLocalDevOrigin(): Boolean =
    runCatching {
            val uri = URI(this)
            uri.scheme == "http" &&
                uri.port != -1 &&
                uri.host in setOf("localhost", "127.0.0.1", "::1")
        }
        .getOrDefault(false)
